package cn.duhang.phoneboxlite;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Proxy;
import java.net.URL;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import org.json.JSONObject;

/**
 * Fetches Open-Meteo forecasts over TLS 1.2 with full certificate and hostname verification.
 * Bundles ISRG Root X1 and X2 alongside the system trust store so Android 5.0/5.1 can verify
 * Let's Encrypt chains without weakening TLS security.
 */
final class WeatherClient {
    private static final int MAX_BYTES=512*1024;
    private static final String WEATHER_HOST="api.open-meteo.com";
    private static final String AIR_HOST="air-quality-api.open-meteo.com";

    // Official ISRG Root X1 (SHA-256: 96BCEC06264976F37460779ACF28C5A7CFE8A3C0AAE11A8FFCEE05C0BDDF08C6)
    private static final String ISRG_ROOT_X1_PEM=
        "-----BEGIN CERTIFICATE-----\n"+
        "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\n"+
        "-----END CERTIFICATE-----\n";

    // Official ISRG Root X2 (SHA-256: 69729B8E15A86EFC177A57AFB7171DFC64ADD28C2FCA8CF1507E34453CCB1470)
    private static final String ISRG_ROOT_X2_PEM=
        "-----BEGIN CERTIFICATE-----\n"+
        "MIICGzCCAaGgAwIBAgIQQdKd0XLq7qeAwSxs6S+HUjAKBggqhkjOPQQDAzBPMQsw\n"+
        "CQYDVQQGEwJVUzEpMCcGA1UEChMgSW50ZXJuZXQgU2VjdXJpdHkgUmVzZWFyY2gg\n"+
        "R3JvdXAxFTATBgNVBAMTDElTUkcgUm9vdCBYMjAeFw0yMDA5MDQwMDAwMDBaFw00\n"+
        "MDA5MTcxNjAwMDBaME8xCzAJBgNVBAYTAlVTMSkwJwYDVQQKEyBJbnRlcm5ldCBT\n"+
        "ZWN1cml0eSBSZXNlYXJjaCBHcm91cDEVMBMGA1UEAxMMSVNSRyBSb290IFgyMHYw\n"+
        "EAYHKoZIzj0CAQYFK4EEACIDYgAEzZvVn4CDCuwJSvMWSj5cz3es3mcFDR0HttwW\n"+
        "+1qLFNvicWDEukWVEYmO6gbf9yoWHKS5xcUy4APgHoIYOIvXRdgKam7mAHf7AlF9\n"+
        "ItgKbppbd9/w+kHsOdx1ymgHDB/qo0IwQDAOBgNVHQ8BAf8EBAMCAQYwDwYDVR0T\n"+
        "AQH/BAUwAwEB/zAdBgNVHQ4EFgQUfEKWrt5LSDv6kviejM9ti6lyN5UwCgYIKoZI\n"+
        "zj0EAwMDaAAwZQIwe3lORlCEwkSHRhtFcP9Ymd70/aTSVaYgLXTWNLxBo1BfASdW\n"+
        "tL4ndQavEi51mI38AjEAi/V3bNTIZargCyzuFJ0nN6T5U6VR5CmD1/iQMVtCnwr1\n"+
        "/q4AaOeMSQ+2b1tbFfLn\n"+
        "-----END CERTIFICATE-----\n";

    private static volatile SSLSocketFactory cachedFactory;

    static boolean allowedUrl(String raw){
        if(raw==null||raw.contains("\r")||raw.contains("\n"))return false;
        try{
            URL u=new URL(raw);
            if(!"https".equalsIgnoreCase(u.getProtocol())||u.getPort()!=-1)return false;
            String host=u.getHost(), path=u.getPath();
            return (WEATHER_HOST.equalsIgnoreCase(host)&&"/v1/forecast".equals(path))
                ||(AIR_HOST.equalsIgnoreCase(host)&&"/v1/air-quality".equals(path));
        }catch(Exception e){return false;}
    }

    static SSLSocketFactory sslSocketFactory() throws Exception {
        SSLSocketFactory f=cachedFactory;
        if(f!=null)return f;
        synchronized(WeatherClient.class){
            if(cachedFactory!=null)return cachedFactory;
            final X509TrustManager systemTm=defaultTrustManager(null);
            KeyStore extra=KeyStore.getInstance(KeyStore.getDefaultType());
            extra.load(null,null);
            CertificateFactory cf=CertificateFactory.getInstance("X.509");
            Certificate x1=cf.generateCertificate(new ByteArrayInputStream(ISRG_ROOT_X1_PEM.getBytes("US-ASCII")));
            Certificate x2=cf.generateCertificate(new ByteArrayInputStream(ISRG_ROOT_X2_PEM.getBytes("US-ASCII")));
            extra.setCertificateEntry("isrg-root-x1",x1);
            extra.setCertificateEntry("isrg-root-x2",x2);
            final X509TrustManager isrgTm=defaultTrustManager(extra);
            X509TrustManager composite=new X509TrustManager(){
                public void checkClientTrusted(X509Certificate[] chain,String authType)throws CertificateException{
                    systemTm.checkClientTrusted(chain,authType);
                }
                public void checkServerTrusted(X509Certificate[] chain,String authType)throws CertificateException{
                    try{systemTm.checkServerTrusted(chain,authType);return;}
                    catch(CertificateException first){
                        try{isrgTm.checkServerTrusted(chain,authType);}
                        catch(CertificateException second){throw first;}
                    }
                }
                public X509Certificate[] getAcceptedIssuers(){
                    List<X509Certificate> all=new ArrayList<X509Certificate>();
                    if(systemTm.getAcceptedIssuers()!=null)all.addAll(Arrays.asList(systemTm.getAcceptedIssuers()));
                    if(isrgTm.getAcceptedIssuers()!=null)all.addAll(Arrays.asList(isrgTm.getAcceptedIssuers()));
                    return all.toArray(new X509Certificate[all.size()]);
                }
            };
            SSLContext ctx=SSLContext.getInstance("TLSv1.2");
            ctx.init(null,new TrustManager[]{composite},new SecureRandom());
            cachedFactory=ctx.getSocketFactory();
            return cachedFactory;
        }
    }

    private static X509TrustManager defaultTrustManager(KeyStore ks)throws Exception{
        TrustManagerFactory tmf=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ks);
        for(TrustManager tm:tmf.getTrustManagers())if(tm instanceof X509TrustManager)return (X509TrustManager)tm;
        throw new IllegalStateException("Missing X509TrustManager");
    }

    static JSONObject fetch(PanelWeather.Config cfg,AgentClient fallbackAgent)throws Exception{
        return fetchUrl(cfg==null?null:cfg.url(),fallbackAgent);
    }

    static JSONObject fetchAirQuality(PanelWeather.Config cfg,AgentClient fallbackAgent)throws Exception{
        return fetchUrl(PanelAirQuality.url(cfg),fallbackAgent);
    }

    private static JSONObject fetchUrl(String url,AgentClient fallbackAgent)throws Exception{
        if(!allowedUrl(url))throw new IOException("Invalid Open-Meteo URL");
        try{
            return fetchDirect(url);
        }catch(Exception directErr){
            if(fallbackAgent!=null){
                try{
                    return fallbackAgent.get("/api/proxy?url="+AgentClient.enc(url));
                }catch(Exception ignored){}
            }
            throw directErr;
        }
    }

    static JSONObject fetchDirect(String rawUrl)throws Exception{
        if(!allowedUrl(rawUrl))throw new IOException("Disallowed weather URL");
        HttpsURLConnection c=(HttpsURLConnection)new URL(rawUrl).openConnection(Proxy.NO_PROXY);
        try{
            c.setSSLSocketFactory(sslSocketFactory());
            c.setHostnameVerifier(HttpsURLConnection.getDefaultHostnameVerifier());
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(6000);
            c.setReadTimeout(8000);
            c.setUseCaches(false);
            c.setRequestMethod("GET");
            c.setRequestProperty("Accept","application/json");
            c.setRequestProperty("User-Agent","PhoneBoxLite/2.1");
            int status=c.getResponseCode();
            if(status<200||status>=300)throw new IOException("Weather HTTP "+status);
            InputStream in=c.getInputStream();
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try{
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){
                    if(out.size()+n>MAX_BYTES)throw new IOException("Weather response too large");
                    out.write(buf,0,n);
                }
            }finally{in.close();}
            String text=out.toString("UTF-8").trim();
            if(!text.startsWith("{"))throw new IOException("Invalid weather JSON");
            return new JSONObject(text);
        }finally{c.disconnect();}
    }
}
