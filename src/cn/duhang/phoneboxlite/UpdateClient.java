package cn.duhang.phoneboxlite;

import java.io.*;
import java.net.Proxy;
import java.net.URL;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.*;
import java.util.*;
import javax.net.ssl.*;
import org.json.JSONObject;

/**
 * TLS 1.2 GitHub Releases client with full certificate and hostname verification.
 * Bundles official Root CAs used by GitHub & GitHub CDN (Sectigo Root E46, USERTrust ECC/RSA,
 * DigiCert Global Root G2, ISRG Root X1/X2) alongside the system trust store so Android 5.0/5.1
 * can securely check and download updates without disabling TLS verification.
 */
final class UpdateClient {
    private static final int MAX_JSON_BYTES=512*1024;
    private static final int MAX_SUMS_BYTES=16*1024;
    private static final int MAX_REDIRECTS=5;

    interface ProgressListener {
        void onProgress(long downloaded,long total);
    }

    static final class CancelFlag {
        volatile boolean cancelled;
    }

    // Official Sectigo Public Server Authentication Root E46 (SHA-1: EC8A396C40F02EBC4275D49FAB1C1A5B67BED29A)
    private static final String SECTIGO_ROOT_E46_B64=
        "MIICOjCCAcGgAwIBAgIQQvLM2htpN0RfFf51KBC49DAKBggqhkjOPQQDAzBfMQsw"+
        "CQYDVQQGEwJHQjEYMBYGA1UEChMPU2VjdGlnbyBMaW1pdGVkMTYwNAYDVQQDEy1T"+
        "ZWN0aWdvIFB1YmxpYyBTZXJ2ZXIgQXV0aGVudGljYXRpb24gUm9vdCBFNDYwHhcN"+
        "MjEwMzIyMDAwMDAwWhcNNDYwMzIxMjM1OTU5WjBfMQswCQYDVQQGEwJHQjEYMBYG"+
        "A1UEChMPU2VjdGlnbyBMaW1pdGVkMTYwNAYDVQQDEy1TZWN0aWdvIFB1YmxpYyBT"+
        "ZXJ2ZXIgQXV0aGVudGljYXRpb24gUm9vdCBFNDYwdjAQBgcqhkjOPQIBBgUrgQQA"+
        "IgNiAAR2+pmpbiDt+dd34wc7qNs9Xzjoq1WmVk/WSOrsfy2qw7LFeeyZYX8QeccC"+
        "WvkEN/U0NSt3zn8gj1KjAIns1aeibVvjS5KToID1AZTc8GgHHs3u/iVStSBDHBv+"+
        "6xnOQ6OjQjBAMB0GA1UdDgQWBBTRItpMWfFLXyY4qp3W7usNw/upYTAOBgNVHQ8B"+
        "Af8EBAMCAYYwDwYDVR0TAQH/BAUwAwEB/zAKBggqhkjOPQQDAwNnADBkAjAn7qRa"+
        "qCG76UeXlImldCBteU/IvZNeWBj7LRoAasm4PdCkT0RHlAFWovgzJQxC36oCMB3q"+
        "4S6ILuH5px0CMk7yn2xVdOOurvulGu7t0vzCAxHrRVxgED1cf5kDW21USAGKcw==";

    // Official USERTrust ECC Certification Authority (SHA-1: D1CBCA5DB2D52A7F693B674DE5F05A1D0C957DF0)
    private static final String USERTRUST_ECC_B64=
        "MIICjzCCAhWgAwIBAgIQXIuZxVqUxdJxVt7NiYDMJjAKBggqhkjOPQQDAzCBiDEL"+
        "MAkGA1UEBhMCVVMxEzARBgNVBAgTCk5ldyBKZXJzZXkxFDASBgNVBAcTC0plcnNl"+
        "eSBDaXR5MR4wHAYDVQQKExVUaGUgVVNFUlRSVVNUIE5ldHdvcmsxLjAsBgNVBAMT"+
        "JVVTRVJUcnVzdCBFQ0MgQ2VydGlmaWNhdGlvbiBBdXRob3JpdHkwHhcNMTAwMjAx"+
        "MDAwMDAwWhcNMzgwMTE4MjM1OTU5WjCBiDELMAkGA1UEBhMCVVMxEzARBgNVBAgT"+
        "Ck5ldyBKZXJzZXkxFDASBgNVBAcTC0plcnNleSBDaXR5MR4wHAYDVQQKExVUaGUg"+
        "VVNFUlRSVVNUIE5ldHdvcmsxLjAsBgNVBAMTJVVTRVJUcnVzdCBFQ0MgQ2VydGlm"+
        "aWNhdGlvbiBBdXRob3JpdHkwdjAQBgcqhkjOPQIBBgUrgQQAIgNiAAQarFRaqflo"+
        "I+d61SRvU8Za2EurxtW20eZzca7dnNYMYf3boIkDuAUU7FfO7l0/4iGzzvfUinng"+
        "o4N+LZfQYcTxmdwlkWOrfzCjtHDix6EznPO/LlxTsV+zfTJ/ijTjeXmjQjBAMB0G"+
        "A1UdDgQWBBQ64QmG1M8ZwpZ2dEl23OA1xmNjmjAOBgNVHQ8BAf8EBAMCAQYwDwYD"+
        "VR0TAQH/BAUwAwEB/zAKBggqhkjOPQQDAwNoADBlAjA2Z6EWCNzklwBBHU6+4WMB"+
        "zzuqQhFkoJ2UOQIReVx7Hfpkue4WQrO/isIJxOzksU0CMQDpKmFHjFJKS04YcPbW"+
        "RNZu9YO6bVi9JNlWSOrvxKJGgYhqOkbRqZtNyWHa0V1Xahg=";

    // Official DigiCert Global Root G2 (SHA-1: DF3C24F9BFD666761B268073FE06D1CC8D4F82A4)
    private static final String DIGICERT_G2_B64=
        "MIIDjjCCAnagAwIBAgIQAzrx5qcRqaC7KGSxHQn65TANBgkqhkiG9w0BAQsFADBh"+
        "MQswCQYDVQQGEwJVUzEVMBMGA1UEChMMRGlnaUNlcnQgSW5jMRkwFwYDVQQLExB3"+
        "d3cuZGlnaWNlcnQuY29tMSAwHgYDVQQDExdEaWdpQ2VydCBHbG9iYWwgUm9vdCBH"+
        "MjAeFw0xMzA4MDExMjAwMDBaFw0zODAxMTUxMjAwMDBaMGExCzAJBgNVBAYTAlVT"+
        "MRUwEwYDVQQKEwxEaWdpQ2VydCBJbmMxGTAXBgNVBAsTEHd3dy5kaWdpY2VydC5j"+
        "b20xIDAeBgNVBAMTF0RpZ2lDZXJ0IEdsb2JhbCBSb290IEcyMIIBIjANBgkqhkiG"+
        "9w0BAQEFAAOCAQ8AMIIBCgKCAQEAuzfNNNx7a8myaJCtSnX/RrohCgiN9RlUyfuI"+
        "2/Ou8jqJkTx65qsGGmvPrC3oXgkkRLpimn7Wo6h+4FR1IAWsULecYxpsMNzaHxmx"+
        "1x7e/dfgy5SDN67sH0NO3Xss0r0upS/kqbitOtSZpLYl6ZtrAGCSYP9PIUkY92eQ"+
        "q2EGnI/yuum06ZIya7XzV+hdG82MHauVBJVJ8zUtluNJbd134/tJS7SsVQepj5Wz"+
        "tCO7TG1F8PapspUwtP1MVYwnSlcUfIKdzXOS0xZKBgyMUNGPHgm+F6HmIcr9g+UQ"+
        "vIOlCsRnKPZzFBQ9RnbDhxSJITRNrw9FDKZJobq7nMWxM4MphQIDAQABo0IwQDAP"+
        "BgNVHRMBAf8EBTADAQH/MA4GA1UdDwEB/wQEAwIBhjAdBgNVHQ4EFgQUTiJUIBiV"+
        "5uNu5g/6+rkS7QYXjzkwDQYJKoZIhvcNAQELBQADggEBAGBnKJRvDkhj6zHd6mcY"+
        "1Yl9PMWLSn/pvtsrF9+wX3N3KjITOYFnQoQj8kVnNeyIv/iPsGEMNKSuIEyExtv4"+
        "NeF22d+mQrvHRAiGfzZ0JFrabA0UWTW98kndth/Jsw1HKj2ZL7tcu7XUIOGZX1NG"+
        "Fdtom/DzMNU+MeKNhJ7jitralj41E6Vf8PlwUHBHQRFXGU7Aj64GxJUTFy8bJZ91"+
        "8rGOmaFvE7FBcf6IKshPECBV1/MUReXgRPTqh5Uykw7+U0b6LJ3/iyK5S9kJRaTe"+
        "pLiaWN0bfVKfjllDiIGknibVb63dDcY3fe0Dkhvld1927jyNxF1WW6LZZm6zNTfl"+
        "MrY=";

    // Official USERTrust RSA Certification Authority (SHA-1: 2B8F1B57330DBBA2D07A6C51F70EE90DDAB9AD8E)
    private static final String USERTRUST_RSA_B64=
        "MIIF3jCCA8agAwIBAgIQAf1tMPyjylGoG7xkDjUDLTANBgkqhkiG9w0BAQwFADCB"+
        "iDELMAkGA1UEBhMCVVMxEzARBgNVBAgTCk5ldyBKZXJzZXkxFDASBgNVBAcTC0pl"+
        "cnNleSBDaXR5MR4wHAYDVQQKExVUaGUgVVNFUlRSVVNUIE5ldHdvcmsxLjAsBgNV"+
        "BAMTJVVTRVJUcnVzdCBSU0EgQ2VydGlmaWNhdGlvbiBBdXRob3JpdHkwHhcNMTAw"+
        "MjAxMDAwMDAwWhcNMzgwMTE4MjM1OTU5WjCBiDELMAkGA1UEBhMCVVMxEzARBgNV"+
        "BAgTCk5ldyBKZXJzZXkxFDASBgNVBAcTC0plcnNleSBDaXR5MR4wHAYDVQQKExVU"+
        "aGUgVVNFUlRSVVNUIE5ldHdvcmsxLjAsBgNVBAMTJVVTRVJUcnVzdCBSU0EgQ2Vy"+
        "dGlmaWNhdGlvbiBBdXRob3JpdHkwggIiMA0GCSqGSIb3DQEBAQUAA4ICDwAwggIK"+
        "AoICAQCAEmUXNg7D2wiz0KxXDXbtzSfTTK1Qg2HiqiBNCS1kCdzOiZ/MPans9s/B"+
        "3PHTsdZ7NygRK0faOca8Ohm0X6a9fZ2jY0K2dvKpOyuR+OJv0OwWIJAJPuLodMkY"+
        "tJHUYmTbf6MG8YgYapAiPLz+E/CHFHv25B+O1ORRxhFnRghRy4YUVD+8M/5+bJz/"+
        "Fp0YvVGONaanZshyZ9shZrHUm3gDwFA66Mzw3LyeTP6vBZY1H1dat//O+T23LLb2"+
        "VN3I5xI6Ta5MirdcmrS3ID3KfyI0rn47aGYBROcBTkZTmzNg95S+UzeQc0PzMsNT"+
        "79uq/nROacdrjGCT3sTHDN/hMq7MkztReJVni+49Vv4M0GkPGw/zJSZrM233bkf6"+
        "c0Plfg6lZrEpfDKEY1WJxA3Bk1QwGROs0303p+tdOmw1XNtB1xLaqUkL39iAigmT"+
        "Yo61Zs8liM2EuLE/pDkP2QKe6xJMlXzzawWpXhaDzLhn4ugTncxbgtNMs+1b/97l"+
        "c6wjOy0AvzVVdAlJ2ElYGn+SNuZRkg7zJn0cTRe8yexDJtC/QV9AqURE9JnnV4ee"+
        "UB9XVKg+/XRjL7FQZQnmWEIuQxpMtPAlR1n6BB6T1CZGSlCBst6+eLf8ZxXhyVeE"+
        "Hg9j1uliutZfVS7qXMYoCAQlObgOK6nyTJccBz8NUvXt7y+CDwIDAQABo0IwQDAd"+
        "BgNVHQ4EFgQUU3m/WqorSs9UgOHYm8Cd8rIDZsswDgYDVR0PAQH/BAQDAgEGMA8G"+
        "A1UdEwEB/wQFMAMBAf8wDQYJKoZIhvcNAQEMBQADggIBAFzUfA3P9wF9QZllDHPF"+
        "Up/L+M+ZBn8b2kMVn54CVVeWFPFSPCeHlCjtHzoBN6J2/FNQwISbxmtOuowhT6KO"+
        "VWKR82kV2LyI48SqC/3vqOlLVSoGIG1VeCkZ7l8wXEskEVX/JJpuXior7gtNn3/3"+
        "ATiUFJVDBwn7YKnuHKsSjKCaXqeYalltiz8I+8jRRa8YFWSQEg9zKC7F4iRO/Fjs"+
        "8PRF/iKz6y+O0tlFYQXBl2+odnKPi4w2r78NBc5xjeambx9spnFixdjQg3IM8WcR"+
        "iQycE0xyNN+81XHfqnHd4blsjDwSXWXavVcStkNr/+XeTWYRUc+ZruwXtuhxkYze"+
        "Sf7dNXGiFSeUHM9h4ya7b6NnJSFd5t0dCy5oGzuCr+yDZ4XUmFF0sbmZgIn/f3gZ"+
        "XHlKYC6SQK5MNyosycdiyA5d9zZbyuAlJQG03RoHnHcAP9Dc1ew91Pq7P8yF1m9/"+
        "qS3fuQL39ZeatTXaw2ewh0qpKJ4jjv9cJ2vhsE/zB+4ALtRZh8tSQZXq9EfX7mRB"+
        "VXyNWQKV3WKdwrnuWih0hKWbt5DHDAff9Yk2dDLWKMGwsAvgnEzDHNb842m1R0aB"+
        "L6KCq9NjRHDEjf8tM7qtj3u1cIiuPhnPQCjY/MiQu12ZIvVS5ljFH4gxQ+6IHdfG"+
        "jjxDah2nGN59PRbxYvnKkKj9";

    private static volatile SSLSocketFactory cachedFactory;

    static SSLSocketFactory sslSocketFactory() throws Exception {
        SSLSocketFactory f=cachedFactory;
        if(f!=null)return f;
        synchronized(UpdateClient.class){
            if(cachedFactory!=null)return cachedFactory;
            final X509TrustManager systemTm=defaultTrustManager(null);
            KeyStore extra=KeyStore.getInstance(KeyStore.getDefaultType());
            extra.load(null,null);
            CertificateFactory cf=CertificateFactory.getInstance("X.509");
            addPem(extra,cf,"sectigo-e46",wrapPem(SECTIGO_ROOT_E46_B64));
            addPem(extra,cf,"usertrust-ecc",wrapPem(USERTRUST_ECC_B64));
            addPem(extra,cf,"digicert-g2",wrapPem(DIGICERT_G2_B64));
            addPem(extra,cf,"usertrust-rsa",wrapPem(USERTRUST_RSA_B64));
            addPem(extra,cf,"isrg-x1",WeatherClient.ISRG_ROOT_X1_PEM);
            addPem(extra,cf,"isrg-x2",WeatherClient.ISRG_ROOT_X2_PEM);
            final X509TrustManager extraTm=defaultTrustManager(extra);
            X509TrustManager composite=new X509TrustManager(){
                public void checkClientTrusted(X509Certificate[] chain,String authType)throws CertificateException{
                    systemTm.checkClientTrusted(chain,authType);
                }
                public void checkServerTrusted(X509Certificate[] chain,String authType)throws CertificateException{
                    try{systemTm.checkServerTrusted(chain,authType);return;}
                    catch(CertificateException first){
                        try{extraTm.checkServerTrusted(chain,authType);}
                        catch(CertificateException second){throw first;}
                    }
                }
                public X509Certificate[] getAcceptedIssuers(){
                    List<X509Certificate> all=new ArrayList<X509Certificate>();
                    if(systemTm.getAcceptedIssuers()!=null)all.addAll(Arrays.asList(systemTm.getAcceptedIssuers()));
                    if(extraTm.getAcceptedIssuers()!=null)all.addAll(Arrays.asList(extraTm.getAcceptedIssuers()));
                    return all.toArray(new X509Certificate[all.size()]);
                }
            };
            SSLContext ctx=SSLContext.getInstance("TLSv1.2");
            ctx.init(null,new TrustManager[]{composite},new SecureRandom());
            cachedFactory=ctx.getSocketFactory();
            return cachedFactory;
        }
    }

    private static String wrapPem(String b64){
        return "-----BEGIN CERTIFICATE-----\n"+b64+"\n-----END CERTIFICATE-----\n";
    }

    private static void addPem(KeyStore ks,CertificateFactory cf,String alias,String pem)throws Exception{
        Certificate c=cf.generateCertificate(new ByteArrayInputStream(pem.getBytes("US-ASCII")));
        ks.setCertificateEntry(alias,c);
    }

    private static X509TrustManager defaultTrustManager(KeyStore ks)throws Exception{
        TrustManagerFactory tmf=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);
        for(TrustManager tm:tmf.getTrustManagers())if(tm instanceof X509TrustManager)return (X509TrustManager)tm;
        throw new IOException("No X509TrustManager");
    }

    private static HttpsURLConnection openAllowlisted(String rawUrl,String accept,String userAgent,int connectMs,int readMs)throws Exception{
        String current=rawUrl;
        for(int hop=0;hop<=MAX_REDIRECTS;hop++){
            if(!PanelUpdater.allowedApiUrl(current)&&!PanelUpdater.allowedDownloadUrl(current)){
                throw new IOException("不允许的更新地址");
            }
            HttpsURLConnection c=(HttpsURLConnection)new URL(current).openConnection(Proxy.NO_PROXY);
            c.setSSLSocketFactory(sslSocketFactory());
            c.setHostnameVerifier(HttpsURLConnection.getDefaultHostnameVerifier());
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(connectMs);
            c.setReadTimeout(readMs);
            c.setUseCaches(false);
            c.setRequestMethod("GET");
            c.setRequestProperty("Accept",accept);
            c.setRequestProperty("User-Agent",userAgent);
            int code=c.getResponseCode();
            if(code==301||code==302||code==303||code==307||code==308){
                String loc=c.getHeaderField("Location");
                c.disconnect();
                if(loc==null||loc.trim().isEmpty())throw new IOException("下载重定向地址为空");
                current=new URL(new URL(current),loc.trim()).toString();
                continue;
            }
            if(code<200||code>=300){
                c.disconnect();
                throw new IOException("GitHub 响应异常 ("+code+")");
            }
            return c;
        }
        throw new IOException("下载重定向次数过多");
    }

    static PanelUpdater.ReleaseInfo fetchLatest(String appVersion)throws Exception{
        String ua="PhoneBox-Lite/"+(appVersion==null?"2.4.0":appVersion);
        HttpsURLConnection c=openAllowlisted(PanelUpdater.LATEST_API_URL,"application/vnd.github+json",ua,8000,12000);
        String body;
        try{
            body=readText(c.getInputStream(),MAX_JSON_BYTES);
        }finally{c.disconnect();}
        PanelUpdater.ReleaseInfo info=PanelUpdater.parseLatestRelease(new JSONObject(body));
        if(info==null)throw new IOException("未找到可用的正式版 APK");
        if(info.expectedSha256.isEmpty()&&!info.checksumUrl.isEmpty()){
            try{
                HttpsURLConnection sc=openAllowlisted(info.checksumUrl,"text/plain",ua,6000,8000);
                try{
                    String sums=readText(sc.getInputStream(),MAX_SUMS_BYTES);
                    String parsed=PanelUpdater.parseSha256Sums(sums,info.apkName);
                    if(!parsed.isEmpty())info=info.withSha256(parsed);
                }finally{sc.disconnect();}
            }catch(Exception ignored){}
        }
        return info;
    }

    static String downloadApk(PanelUpdater.ReleaseInfo info,File destFile,String appVersion,
                              CancelFlag cancel,ProgressListener listener)throws Exception{
        if(info==null||!PanelUpdater.allowedDownloadUrl(info.apkUrl))throw new IOException("无效的下载链接");
        File parent=destFile.getParentFile();
        if(parent!=null&&!parent.exists())parent.mkdirs();
        File tmp=new File(destFile.getAbsolutePath()+".tmp");
        if(tmp.exists())tmp.delete();

        String ua="PhoneBox-Lite/"+(appVersion==null?"2.4.0":appVersion);
        HttpsURLConnection c=openAllowlisted(info.apkUrl,"application/octet-stream",ua,10000,20000);
        try{
            long total=c.getContentLength();
            if(total<=0)total=info.apkSize;
            if(total>PanelUpdater.MAX_APK_BYTES)throw new IOException("安装包体积超出安全限制");
            MessageDigest md=MessageDigest.getInstance("SHA-256");
            InputStream in=c.getInputStream();
            FileOutputStream out=new FileOutputStream(tmp);
            long downloaded=0;
            try{
                byte[] buf=new byte[8192];
                int n;
                long lastNotify=0;
                while((n=in.read(buf))!=-1){
                    if(cancel!=null&&cancel.cancelled)throw new IOException("已取消下载");
                    downloaded+=n;
                    if(downloaded>PanelUpdater.MAX_APK_BYTES)throw new IOException("安装包体积超出安全限制");
                    md.update(buf,0,n);
                    out.write(buf,0,n);
                    long now=System.currentTimeMillis();
                    if(listener!=null&&(now-lastNotify>=120||downloaded==total)){
                        lastNotify=now;
                        listener.onProgress(downloaded,total);
                    }
                }
                out.flush();
            }finally{
                try{out.close();}catch(Exception ignored){}
                try{in.close();}catch(Exception ignored){}
            }
            if(downloaded<1024)throw new IOException("下载的安装包不完整");
            String actualSha=toHex(md.digest());
            if(!info.expectedSha256.isEmpty()&&!info.expectedSha256.equalsIgnoreCase(actualSha)){
                throw new IOException("安装包 SHA-256 校验失败，已拒绝安装");
            }
            if(destFile.exists())destFile.delete();
            if(!tmp.renameTo(destFile)){
                copyFile(tmp,destFile);
                tmp.delete();
            }
            return actualSha;
        }catch(Exception e){
            if(tmp.exists())tmp.delete();
            throw e;
        }finally{
            c.disconnect();
        }
    }

    static void copyFile(File src,File dst)throws IOException{
        File parent=dst.getParentFile();
        if(parent!=null&&!parent.exists())parent.mkdirs();
        FileInputStream in=new FileInputStream(src);
        FileOutputStream out=new FileOutputStream(dst);
        try{
            byte[] buf=new byte[8192];
            int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
            out.flush();
        }finally{
            try{out.close();}catch(Exception ignored){}
            try{in.close();}catch(Exception ignored){}
        }
    }

    private static String readText(InputStream in,int maxBytes)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try{
            byte[] buf=new byte[4096];
            int n;
            while((n=in.read(buf))!=-1){
                if(out.size()+n>maxBytes)throw new IOException("响应内容超出大小限制");
                out.write(buf,0,n);
            }
        }finally{
            try{in.close();}catch(Exception ignored){}
        }
        return out.toString("UTF-8");
    }

    private static String toHex(byte[] bytes){
        StringBuilder sb=new StringBuilder(bytes.length*2);
        for(byte b:bytes)sb.append(String.format(Locale.US,"%02x",b&0xff));
        return sb.toString();
    }
}
