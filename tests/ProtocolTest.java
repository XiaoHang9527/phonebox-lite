package cn.duhang.phoneboxlite;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.*;
import org.json.*;
import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.*;

public final class ProtocolTest {
    static int passed;
    static void check(boolean cond,String name){
        if(!cond)throw new AssertionError(name);
        passed++;System.out.println("PASS: "+name);
    }
    interface Trial{void run() throws Exception;}
    static void reject(Trial t,String name){boolean rejected=false;try{t.run();}catch(Exception e){rejected=true;}check(rejected,name);}
    static String pin(String pem)throws Exception {
        try(FileInputStream in=new FileInputStream(pem)){
            X509Certificate c=(X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(in);
            return AgentClient.hex(MessageDigest.getInstance("SHA-256").digest(c.getEncoded()));
        }
    }
    static void unit()throws Exception{
        final String fp=String.join("",Collections.nCopies(64,"a"));
        final String url="https://ersinkoc.github.io/phonebox/pair/#v=1&pc=Desk%20PC&fp="+fp+"&port=8766&h=192.168.0.146,172.16.1.4,8.8.8.8&c=12345678901234567890ab";
        PairLink p=PairLink.parse(url);
        check(p.hosts.size()==2&&p.pc.equals("Desk PC")&&p.port==8766&&p.check().equals("AAAA AAAA"),"upstream v1 link parse and private-host filter");
        check(PairLink.parse("phonebox://pair?v=1&pc=PC&fp="+fp+"&port=8766&h=100.64.1.1&c=12345678901234567890ab").hosts.size()==1,"phonebox:// and Tailscale");
        reject(()->PairLink.parse(url.replace("ersinkoc.github.io","example.com")),"reject foreign URL");
        reject(()->PairLink.parse(url.replace("192.168.0.146,172.16.1.4,8.8.8.8","8.8.8.8")),"reject public-only hosts");
        reject(()->PairLink.parse(url+"&fp="+fp),"reject duplicate fingerprint");
        reject(()->PairLink.parse(url.replace("port=8766","port=70000")),"reject invalid port");
        reject(()->PairLink.parse(url.replace(fp,"abc")),"reject malformed certificate pin");
        check(!PairLink.local("127.0.0.1")&&!PairLink.local("192.168.1.256")&&!PairLink.local("192.168.001.2"),"reject loopback and ambiguous IPv4");
        AgentClient.Credentials c=new AgentClient.Credentials("Desk PC",fp,8766,p.hosts,"test_token_12345678901234");
        AgentClient.Credentials restored=AgentClient.Credentials.read(c.json().toString());
        check(restored.token.equals(c.token)&&restored.hosts.equals(c.hosts),"credentials round-trip");
        check(c.address("192.168.5.5",8766).hosts.equals(Collections.singletonList("192.168.5.5")),"IP verification cannot fall back to old host");
        check(ApiData.pct(Double.NaN).equals("—")&&ApiData.rate(1048576).equals("1.0 MB/s"),"missing metrics and network unit formatting");
        check(ApiData.ratio(8,16)==50&&Double.isNaN(ApiData.ratio(1,0)),"memory ratio null-safe");
        check(ApiData.codex(new JSONObject().put("tool","codex"))&&ApiData.status("busy").equals("运行中"),"Codex session mapping");
        BitMatrix qr=new QRCodeWriter().encode(url,BarcodeFormat.QR_CODE,640,640);
        byte[] y=new byte[640*640];for(int iy=0;iy<640;iy++)for(int ix=0;ix<640;ix++)y[iy*640+ix]=(byte)(qr.get(ix,iy)?0:255);
        PlanarYUVLuminanceSource source=new PlanarYUVLuminanceSource(y,640,640,0,0,640,640,false);
        String decoded=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source)),Collections.singletonMap(DecodeHintType.TRY_HARDER,Boolean.TRUE)).getText();
        check(decoded.equals(url)&&PairLink.parse(decoded).pc.equals("Desk PC"),"ZXing camera luminance decoder reads full pairing QR");
    }
    static void actual(String config,String pem,int port)throws Exception{
        JSONObject cfg=new JSONObject(new String(Files.readAllBytes(Paths.get(config)),"UTF-8"));
        String token=cfg.getJSONObject("lan").getString("token"),fp=pin(pem);
        AgentClient.Credentials creds=new AgentClient.Credentials("test PC",fp,port,Collections.singletonList("127.0.0.1"),token);
        AgentClient a=new AgentClient(creds,"lite-test-local","Test Lite");
        JSONObject state=a.get("/api/state");
        check(state.has("pc")&&state.has("audio")&&state.has("ping"),"official 0.10.10 /api/state over pinned TLS");
        check(a.get("/api/quotas").has("providers"),"official /api/quotas response");
        check(a.get("/api/work").has("sessions"),"official /api/work response");
        check(a.get("/api/config").getJSONObject("config").has("shortcuts"),"official /api/config public shortcuts");
        check(a.get("/api/apps").has("apps"),"official /api/apps response");
        check(a.get("/api/media").has("media"),"official /api/media response");
        JSONObject r=a.post("/api/run/lite-test");
        check(!r.has("ok")||r.optBoolean("ok"),"official no-op shortcut executes");
        AgentClient bad=new AgentClient(new AgentClient.Credentials("test PC",fp,port,creds.hosts,"wrong_token_123456789012"),"lite-bad","test");
        reject(()->bad.get("/api/state"),"official rejects wrong bearer token");
        String wrong=(fp.startsWith("a")?"b":"a")+fp.substring(1);
        AgentClient wrongPin=new AgentClient(new AgentClient.Credentials("test PC",wrong,port,creds.hosts,token),"lite-bad","test");
        reject(()->wrongPin.get("/api/state"),"official connection rejected with wrong TLS pin");
    }
    static void mock(String pem,int port)throws Exception{
        String fp=pin(pem);
        List<String> loop=Collections.singletonList("127.0.0.1");
        // Only test code may construct a loopback pairing record; the production parser disallows it.
        PairLink p=new PairLink("mock",fp,port,loop,"12345678901234567890ab");
        AgentClient.Credentials c=AgentClient.claim(p,"Test Lite");
        check(c.token.equals("mock_token_12345678901234567"),"one-time claim returns bearer over pinned TLS");
        reject(()->AgentClient.claim(p,"Test Lite"),"one-time pairing code cannot be reused");
        AgentClient a=new AgentClient(c,"test","Test Lite");
        check(a.get("/api/state").getJSONObject("pc").getInt("cpu")==37,"mock metric data via same client transport");
        check(a.post("/api/volume?op=up").optBoolean("ok"),"mock authorized control POST");
        boolean unknown=false;try{a.post("/api/run/no-response");}catch(AgentClient.UnknownAction e){unknown=true;}
        check(unknown,"ambiguous POST outcome is explicitly reported, not retried");
        check(a.get("/api/state").getInt("ambiguousCalls")==1,"ambiguous action sent exactly once");
    }
    public static void main(String[] args)throws Exception{
        unit();
        if("actual".equals(args[0]))actual(args[1],args[2],Integer.parseInt(args[3]));
        if("mock".equals(args[0]))mock(args[1],Integer.parseInt(args[2]));
        System.out.println("TOTAL PASS "+passed);
    }
}
