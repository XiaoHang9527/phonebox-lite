package cn.duhang.phoneboxlite;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.net.URL;
import java.net.Proxy;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.net.ssl.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** PhoneBox v0.10.10 protocol. No WebView, no TLS bypass, no secret in query parameters. */
final class AgentClient {
    static final String APP="lite-1.7.0";
    static final HostnameVerifier PINNED_IDENTITY=new HostnameVerifier(){
        public boolean verify(String ignored,SSLSession session){return true;} // only with exact-cert SHA-256 trust below
    };
    static final class Credentials {
        final String pc, pin, token;
        final int port;
        final List<String> hosts;
        Credentials(String pc,String pin,int port,List<String> hosts,String token){
            this.pc=pc;this.pin=pin;this.port=port;this.hosts=new ArrayList<String>(hosts);this.token=token;
        }
        JSONObject json() throws Exception {
            return new JSONObject().put("pc",pc).put("pin",pin).put("port",port).put("hosts",new JSONArray(hosts)).put("token",token);
        }
        static Credentials read(String json) throws Exception {
            JSONObject o=new JSONObject(json);String pin=o.getString("pin"),token=o.getString("token");int port=o.getInt("port");
            List<String> hs=hosts(o.getJSONArray("hosts"));
            if(!PairLink.validPin(pin)||!validToken(token)||port<1||port>65535||hs.isEmpty())throw new IOException("保存的配对信息不完整");
            return new Credentials(PairLink.shortName(o.optString("pc")),pin,port,hs,token);
        }
        Credentials address(String host,int newPort){List<String> hs=new ArrayList<String>();hs.add(host);return new Credentials(pc,pin,newPort,hs,token);}
        /** Prepends/promotes host while keeping up to 8 previous valid local addresses (e.g. home + office). */
        Credentials withHost(String host,int newPort){
            List<String> hs=new ArrayList<String>();
            if(PairLink.local(host))hs.add(host);
            for(String h:hosts)if(PairLink.local(h)&&!hs.contains(h)&&hs.size()<8)hs.add(h);
            if(hs.isEmpty())hs.addAll(hosts);
            return new Credentials(pc,pin,newPort,hs,token);
        }
        Credentials promoteHost(String host){
            if(host==null||hosts.isEmpty()||host.equals(hosts.get(0)))return this;
            return withHost(host,port);
        }
        Credentials removeHost(String host){
            if(host==null||hosts.size()<=1)return this;
            List<String> hs=new ArrayList<String>();
            for(String h:hosts)if(!h.equals(host))hs.add(h);
            if(hs.isEmpty())return this;
            return new Credentials(pc,pin,port,hs,token);
        }
    }
    static List<String> hosts(JSONArray a){
        List<String> list=new ArrayList<String>();if(a!=null)for(int i=0;i<a.length()&&list.size()<8;i++){
            String h=a.optString(i,"");if(PairLink.local(h)&&!list.contains(h))list.add(h);
        }return list;
    }
    static boolean validToken(String token){
        return token!=null&&token.length()>=16&&token.length()<=512&&token.matches("[A-Za-z0-9_+=./~-]+");
    }
    static String hex(byte[] a){
        StringBuilder s=new StringBuilder();for(byte b:a)s.append(String.format(Locale.US,"%02x",b&255));return s.toString();
    }
    static SSLSocketFactory pinFactory(final String pin) throws Exception {
        if(!PairLink.validPin(pin))throw new IllegalArgumentException("TLS 指纹无效");
        X509TrustManager tm=new X509TrustManager(){
            public void checkClientTrusted(X509Certificate[] c,String t)throws CertificateException{throw new CertificateException("No client trust");}
            public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{
                try {
                    if(chain==null||chain.length==0||!MessageDigest.isEqual(
                        hex(MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded())).getBytes("US-ASCII"),
                        pin.toLowerCase(Locale.US).getBytes("US-ASCII")))
                        throw new CertificateException("PC certificate pin mismatch");
                }catch(CertificateException e){throw e;}catch(Exception e){throw new CertificateException("Cannot inspect certificate",e);}
            }
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
        };
        // API 21 supports TLS 1.2; explicitly use it for old Android's HTTPS stacks.
        SSLContext context=SSLContext.getInstance("TLSv1.2");
        context.init(null,new TrustManager[]{tm},new SecureRandom());return context.getSocketFactory();
    }
    static final class HttpError extends IOException{
        final int status;
        HttpError(int code){super("HTTP "+code);status=code;}
    }
    static final class UnknownAction extends IOException{UnknownAction(){super("操作结果未知，请检查电脑，不自动重试");}}
    private final Credentials credentials;
    private final String device, model;
    private final SSLSocketFactory factory;
    private volatile int preferred=0;
    AgentClient(Credentials c,String device,String model)throws Exception{
        if(c.hosts.isEmpty()||!validToken(c.token))throw new IOException("Pair first");
        this.credentials=c;this.device=device;this.model=model;this.factory=pinFactory(c.pin);
    }
    String host(){return credentials.hosts.get(Math.min(preferred,credentials.hosts.size()-1));}
    static String enc(String value)throws Exception{return URLEncoder.encode(value,"UTF-8").replace("+","%20");}
    static Credentials claim(PairLink p,String model)throws Exception{
        SSLSocketFactory f=pinFactory(p.fingerprint);
        Exception last=null;
        for(String host:p.hosts){
            try{
                // Do not replay a claim when a POST may have reached the computer. Connection failures
                // before opening the output stream are safe to try on the next address.
                JSONObject j=exchange(f,host,p.port,"POST","/api/pair/claim",
                    new JSONObject().put("code",p.code).toString(),null,null,model);
                String token=j.optString("token","");
                if(!j.optBoolean("enabled")||!p.fingerprint.equalsIgnoreCase(j.optString("fingerprint",""))||!validToken(token))
                    throw new IllegalStateException("电脑配对响应不完整，请在电脑重新生成配对码");
                int port=j.optInt("port",p.port);if(port<1||port>65535)throw new IllegalStateException("配对响应端口无效");
                List<String> h=new ArrayList<String>();h.add(host);
                for(String x:hosts(j.optJSONArray("hosts")))if(!h.contains(x)&&h.size()<8)h.add(x);
                return new Credentials(p.pc,p.fingerprint,port,h,token);
            }catch(HttpError err){if(err.status==403||err.status==401)throw new IOException("配对码无效、已使用或已过期");throw err;}
            catch(UnknownAction e){throw new IOException("配对响应未收到；请在电脑生成新的二维码");}
            catch(SSLException err){last=err;}
            catch(IOException err){last=err;}
        }
        if(last instanceof SSLException)throw new IOException("证书不匹配或 TLS 连接失败，请核对电脑指纹");
        throw new IOException("无法连接配对电脑，请检查 Wi-Fi、8766 端口与防火墙");
    }
    JSONObject get(String path)throws Exception{
        Exception last=null;
        for(int i=0;i<credentials.hosts.size();i++){
            int ix=(preferred+i)%credentials.hosts.size();
            try{
                JSONObject j=exchange(factory,credentials.hosts.get(ix),credentials.port,"GET",path,null,credentials.token,device,model);
                preferred=ix;return j;
            }catch(HttpError e){throw e;}catch(Exception e){last=e;}
        }
        if(last!=null)throw last;
        throw new IOException("No host");
    }
    /** Bounded, authenticated bitmap reads. Never accept remote URLs from widget options. */
    /** Windows Agent may advertise several JPEG aliases in one header. All entries must be image types. */
    static boolean isImageContentType(String type){
        if(type==null||type.trim().isEmpty())return false;
        for(String item:type.split(",",-1)){
            String mime=item.split(";",2)[0].trim().toLowerCase(Locale.US);
            if(!mime.matches("image/(png|jpeg|jpe|jpg|webp)"))return false;
        }
        return true;
    }
    byte[] image(String path,int cap)throws Exception{
        if(!path.matches("/api/(shortcuts/icon\\?id=|art\\?id=|wallpaper\\?v=)[^\\r\\n]+"))throw new IOException("Unsupported image path");
        HttpsURLConnection c=(HttpsURLConnection)new URL("https",host(),credentials.port,path).openConnection(Proxy.NO_PROXY);
        try{
            c.setSSLSocketFactory(factory);c.setHostnameVerifier(PINNED_IDENTITY);c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(2500);c.setReadTimeout(4000);c.setUseCaches(false);
            c.setRequestMethod("GET");c.setRequestProperty("Accept","image/png,image/jpeg,image/webp");
            c.setRequestProperty("Authorization","Bearer "+credentials.token);
            c.setRequestProperty("X-PhoneBox-Device",device);c.setRequestProperty("X-PhoneBox-Model",model);c.setRequestProperty("X-PhoneBox-Platform","lite");
            int status=c.getResponseCode();if(status<200||status>=300)throw new HttpError(status);
            String type=c.getContentType();if(!isImageContentType(type))throw new IOException("Unsupported image type");
            if(c.getContentLength()>cap)throw new IOException("Image too large");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            InputStream in=c.getInputStream();try{byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>cap)throw new IOException("Image too large");out.write(buf,0,n);}}finally{in.close();}
            return out.toByteArray();
        }finally{c.disconnect();}
    }
    JSONObject post(String path)throws Exception{
        // Never retry an action at another host: duplicate media toggles or macros are unsafe.
        return exchange(factory,host(),credentials.port,"POST",path,"",credentials.token,device,model);
    }
    static JSONObject exchange(SSLSocketFactory f,String host,int port,String method,String path,String body,
        String token,String device,String model)throws Exception{
        if(!path.startsWith("/api/")||path.contains("\r")||path.contains("\n"))throw new IOException("Invalid API path");
        HttpsURLConnection c=(HttpsURLConnection)new URL("https",host,port,path).openConnection(Proxy.NO_PROXY);
        boolean post="POST".equals(method), started=false;
        try {
            c.setSSLSocketFactory(f);c.setHostnameVerifier(PINNED_IDENTITY);
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(3500);c.setReadTimeout(post?12000:5000);
            c.setUseCaches(false);c.setRequestMethod(method);c.setRequestProperty("Accept","application/json");
            c.setRequestProperty("X-PhoneBox-Model",model);
            if(token!=null){
                c.setRequestProperty("Authorization","Bearer "+token);
                // Do not impersonate the official Android app version: a native Lite build is not an official APK.
                c.setRequestProperty("X-PhoneBox-Device",device);
                c.setRequestProperty("X-PhoneBox-Platform","lite");
            }
            if(post){
                byte[] bytes=body==null?new byte[0]:body.getBytes("UTF-8");
                c.setDoOutput(true);c.setFixedLengthStreamingMode(bytes.length);
                c.setRequestProperty("Content-Type","application/json");
                // Establish and verify the pinned TLS session before any sensitive body is sent.
                c.connect();started=true;
                OutputStream out=c.getOutputStream();try{out.write(bytes);}finally{out.close();}
            }
            int status=c.getResponseCode();
            if(status<200||status>=300)throw new HttpError(status);
            InputStream input=c.getInputStream();ByteArrayOutputStream result=new ByteArrayOutputStream();
            try {
                byte[] buf=new byte[4096];int n;
                while((n=input.read(buf))!=-1){if(result.size()+n>4*1024*1024)throw new IOException("响应超过 4 MB");result.write(buf,0,n);}
            }finally{input.close();}
            String data=result.toString("UTF-8").trim();
            if(data.isEmpty())return post&&path.startsWith("/api/run/")?new JSONObject().put("_httpEmpty",true):new JSONObject();
            // All endpoints used by Lite return JSON objects on success (some actions may return empty text).
            if(data.startsWith("{"))return new JSONObject(data);
            if(post)return path.startsWith("/api/run/")?new JSONObject().put("_httpText",true):new JSONObject().put("ok",true);
            throw new IOException("无法解析电脑响应");
        }catch(HttpError e){throw e;}
        catch(SSLException e){if(post&&started)throw new UnknownAction(); throw e;}
        catch(IOException e){if(post&&started)throw new UnknownAction();throw e;}
        finally{c.disconnect();}
    }
}
