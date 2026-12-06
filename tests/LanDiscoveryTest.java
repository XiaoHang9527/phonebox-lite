package cn.duhang.phoneboxlite;

import java.net.ServerSocket;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.SSLSocketFactory;

public final class LanDiscoveryTest {
    private static int checks;
    private static void eq(Object a,Object b,String m){if(a==null?b!=null:!a.equals(b))throw new AssertionError(m+": "+a+" != "+b);checks++;}
    private static void ok(boolean c,String m){if(!c)throw new AssertionError(m);checks++;}

    public static void main(String[] args)throws Exception{
        // Subnet prefix & same-subnet validation
        eq(PanelLanDiscovery.subnetPrefix("192.168.50.40"),"192.168.50.","private 192.168 prefix");
        eq(PanelLanDiscovery.subnetPrefix("10.0.12.88"),"10.0.12.","private 10.x prefix");
        eq(PanelLanDiscovery.subnetPrefix("172.16.5.9"),"172.16.5.","private 172.16 prefix");
        eq(PanelLanDiscovery.subnetPrefix("100.64.1.2"),"100.64.1.","CGNAT prefix");
        eq(PanelLanDiscovery.subnetPrefix("8.8.8.8"),"","reject public IP");
        eq(PanelLanDiscovery.subnetPrefix("127.0.0.1"),"","reject loopback");
        eq(PanelLanDiscovery.subnetPrefix("not-an-ip"),"","reject malformed IP");
        ok(PanelLanDiscovery.sameSubnet("192.168.50.40","192.168.50.100"),"same /24 subnet");
        ok(!PanelLanDiscovery.sameSubnet("192.168.50.40","192.168.1.100"),"different /24 subnet");
        ok(!PanelLanDiscovery.sameSubnet("192.168.50.40","8.8.8.8"),"public IP never same subnet");

        // Scan order: includeSaved=false skips self and already-checked saved hosts
        List<String> saved=Arrays.asList("192.168.50.100","10.0.8.20");
        List<String> autoOrder=PanelLanDiscovery.buildScanOrder("192.168.50.40",saved,false);
        eq(autoOrder.size(),252,"254 hosts minus self and 1 same-subnet saved host");
        ok(!autoOrder.contains("192.168.50.40"),"self IP excluded");
        ok(!autoOrder.contains("192.168.50.100"),"already-tried same-subnet saved host skipped when includeSaved=false");
        ok(!autoOrder.contains("192.168.50.0"),"network address excluded");
        ok(!autoOrder.contains("192.168.50.255"),"broadcast address excluded");
        eq(autoOrder.get(0),"192.168.50.41","radiates +1 from self octet first");
        eq(autoOrder.get(1),"192.168.50.39","radiates -1 from self octet second");
        eq(new HashSet<String>(autoOrder).size(),autoOrder.size(),"no duplicate IPs in auto scan order");

        // Scan order: includeSaved=true puts same-subnet saved host first
        List<String> manualOrder=PanelLanDiscovery.buildScanOrder("192.168.50.40",saved,true);
        eq(manualOrder.size(),253,"254 hosts minus self");
        eq(manualOrder.get(0),"192.168.50.100","same-subnet saved host probed first on manual scan");
        eq(manualOrder.get(1),"192.168.50.41","then radiates outward from self");
        ok(!manualOrder.contains("10.0.8.20"),"other-subnet saved host not mixed into current /24 scan");
        eq(PanelLanDiscovery.buildScanOrder("8.8.8.8",saved,true).size(),0,"public self IP produces empty scan list");

        // Auto-scan gate & per-subnet cooldown
        ok(!PanelLanDiscovery.shouldAutoScan(false,false,true,true,2,"10.0.8.","",50_000L,0L),"disabled auto-scan returns false");
        ok(!PanelLanDiscovery.shouldAutoScan(true,true,true,true,2,"10.0.8.","",50_000L,0L),"already online returns false");
        ok(!PanelLanDiscovery.shouldAutoScan(true,false,false,true,2,"10.0.8.","",50_000L,0L),"no network returns false");
        ok(!PanelLanDiscovery.shouldAutoScan(true,false,true,false,2,"10.0.8.","",50_000L,0L),"non-Wi-Fi returns false");
        ok(!PanelLanDiscovery.shouldAutoScan(true,false,true,true,0,"10.0.8.","",50_000L,0L),"zero failures returns false");
        ok(PanelLanDiscovery.shouldAutoScan(true,false,true,true,1,"10.0.8.","",50_000L,0L),"first failure on Wi-Fi triggers scan");
        ok(!PanelLanDiscovery.shouldAutoScan(true,false,true,true,2,"10.0.8.","10.0.8.",80_000L,50_000L),"same subnet within 90s cooldown blocked");
        ok(PanelLanDiscovery.shouldAutoScan(true,false,true,true,2,"10.0.8.","10.0.8.",140_000L,50_000L),"same subnet after 90s cooldown allowed");
        ok(PanelLanDiscovery.shouldAutoScan(true,false,true,true,1,"192.168.50.","10.0.8.",60_000L,50_000L),"switching to a new subnet bypasses old subnet cooldown immediately");

        // Concurrent discovery: finds verified host, returns null on no match, respects cancellation
        List<String> probeList=Arrays.asList("10.0.8.10","10.0.8.11","10.0.8.12","10.0.8.13","10.0.8.14");
        String hit=PanelLanDiscovery.discover(probeList,8766,new PanelLanDiscovery.HostVerifier(){
            public boolean matches(String ip,int port){return "10.0.8.13".equals(ip)&&port==8766;}
        },new PanelLanDiscovery.CancelFlag());
        eq(hit,"10.0.8.13","concurrent discover returns matching pinned host");

        String miss=PanelLanDiscovery.discover(probeList,8766,new PanelLanDiscovery.HostVerifier(){
            public boolean matches(String ip,int port){return false;}
        },new PanelLanDiscovery.CancelFlag());
        eq(miss,null,"discover returns null when no host matches");

        PanelLanDiscovery.CancelFlag preCancel=new PanelLanDiscovery.CancelFlag();
        preCancel.cancelled=true;
        final AtomicInteger calls=new AtomicInteger();
        String cancelledResult=PanelLanDiscovery.discover(probeList,8766,new PanelLanDiscovery.HostVerifier(){
            public boolean matches(String ip,int port){calls.incrementAndGet();return true;}
        },preCancel);
        eq(cancelledResult,null,"cancelled discover returns null");
        eq(calls.get(),0,"pre-cancelled discover does zero probes");

        // Real socket probe fails fast on closed port & rejects public IPs
        String samplePin="0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        SSLSocketFactory factory=AgentClient.pinFactory(samplePin);
        ok(!PanelLanDiscovery.verifyPinnedHost("8.8.8.8",8766,factory),"verifyPinnedHost refuses public IP");
        ServerSocket ss=new ServerSocket(0);
        int closedPort=ss.getLocalPort();
        ss.close();
        ok(!PanelLanDiscovery.verifyPinnedHost("192.0.2.1",closedPort,factory),"verifyPinnedHost refuses non-private IP");
        ok(!PanelLanDiscovery.verifyPinnedHost("127.0.0.1",closedPort,factory),"verifyPinnedHost refuses loopback");

        // Multi-host Credentials retention (home + office) while preserving single-host address()
        String sampleToken="tok_1234567890abcdef";
        AgentClient.Credentials base=new AgentClient.Credentials("MY-LAPTOP",samplePin,8766,Collections.singletonList("192.168.50.100"),sampleToken);
        eq(base.address("10.0.8.55",8766).hosts.size(),1,"address() stays single-host for ProtocolTest compatibility");
        AgentClient.Credentials office=base.withHost("10.0.8.55",8766);
        eq(office.hosts.size(),2,"withHost retains previous home IP alongside new office IP");
        eq(office.hosts.get(0),"10.0.8.55","new office IP promoted to front");
        eq(office.hosts.get(1),"192.168.50.100","home IP preserved as fallback");

        AgentClient.Credentials backHome=office.promoteHost("192.168.50.100");
        eq(backHome.hosts.get(0),"192.168.50.100","promoteHost moves home IP back to primary");
        eq(backHome.hosts.get(1),"10.0.8.55","office IP stays second");
        ok(backHome.promoteHost("192.168.50.100")==backHome,"promoteHost is no-op when already primary");

        // Cap at 8 distinct local hosts
        AgentClient.Credentials many=base;
        for(int i=1;i<=10;i++)many=many.withHost("10.0.8."+i,8766);
        eq(many.hosts.size(),8,"withHost caps saved addresses at 8");
        eq(many.hosts.get(0),"10.0.8.10","most recently added host is primary");

        // Remove host preserves at least 1 host
        AgentClient.Credentials trimmed=office.removeHost("10.0.8.55");
        eq(trimmed.hosts.size(),1,"removeHost deletes selected host");
        eq(trimmed.hosts.get(0),"192.168.50.100","remaining host kept");
        eq(trimmed.removeHost("192.168.50.100").hosts.size(),1,"removeHost refuses to delete last host");

        // Serialization roundtrip keeps multi-host order
        AgentClient.Credentials roundtrip=AgentClient.Credentials.read(office.json().toString());
        eq(roundtrip.hosts,office.hosts,"Credentials JSON roundtrip preserves multi-host list");

        System.out.println("LanDiscoveryTest PASS ("+checks+" assertions)");
    }
}
