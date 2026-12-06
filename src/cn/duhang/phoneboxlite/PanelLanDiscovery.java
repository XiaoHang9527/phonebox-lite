package cn.duhang.phoneboxlite;

import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Certificate-pinned LAN discovery for seamless home <-> office switching without re-pairing.
 * Only probes the paired port on the current /24 private IPv4 subnet and verifies the exact
 * SHA-256 X.509 certificate fingerprint via TLS handshake BEFORE sending any Bearer token.
 */
final class PanelLanDiscovery {
    static final long AUTO_SCAN_COOLDOWN_MS=90_000L;
    static final int MAX_CONCURRENT_PROBES=24;
    static final int TCP_PROBE_TIMEOUT_MS=240;
    static final int TLS_VERIFY_TIMEOUT_MS=1800;

    interface HostVerifier {
        boolean matches(String ip,int port);
    }

    static final class CancelFlag {
        volatile boolean cancelled;
    }

    /** Returns "a.b.c." for valid private/CGNAT IPv4 addresses, or "" otherwise. */
    static String subnetPrefix(String ip){
        if(!PairLink.local(ip))return "";
        int lastDot=ip.lastIndexOf('.');
        return lastDot>0?ip.substring(0,lastDot+1):"";
    }

    static boolean sameSubnet(String a,String b){
        String pa=subnetPrefix(a), pb=subnetPrefix(b);
        return !pa.isEmpty()&&pa.equals(pb);
    }

    /**
     * Builds the /24 scan list for the phone's current IPv4 address.
     * Excludes .0, .255, the phone's own IP, and optionally already-checked saved hosts.
     * Orders saved same-subnet hosts first (when includeSaved=true), then radiates outward
     * from the phone's last octet and common router/DHCP ranges.
     */
    static List<String> buildScanOrder(String selfIp,List<String> savedHosts,boolean includeSaved){
        String prefix=subnetPrefix(selfIp);
        if(prefix.isEmpty())return Collections.emptyList();
        int selfOctet=-1;
        try{selfOctet=Integer.parseInt(selfIp.substring(prefix.length()));}catch(Exception ignored){}
        LinkedHashSet<String> out=new LinkedHashSet<String>();
        Set<String> skip=new HashSet<String>();
        skip.add(selfIp);
        if(savedHosts!=null){
            for(String h:savedHosts){
                if(sameSubnet(selfIp,h)){
                    if(includeSaved)out.add(h);
                    else skip.add(h);
                }
            }
        }
        // Radiate outward from selfOctet so nearby DHCP leases are found quickly
        if(selfOctet>=1&&selfOctet<=254){
            for(int delta=1;delta<=254;delta++){
                int up=selfOctet+delta, down=selfOctet-delta;
                if(up<=254){String ip=prefix+up;if(!skip.contains(ip))out.add(ip);}
                if(down>=1){String ip=prefix+down;if(!skip.contains(ip))out.add(ip);}
            }
        }else{
            for(int i=1;i<=254;i++){
                String ip=prefix+i;
                if(!skip.contains(ip))out.add(ip);
            }
        }
        return new ArrayList<String>(out);
    }

    /**
     * Pure gate deciding whether automatic LAN discovery should trigger now.
     * Resets immediately whenever the phone moves to a different /24 subnet.
     */
    static boolean shouldAutoScan(boolean enabled,boolean online,boolean networkAvailable,boolean onWifi,
                                  int failures,String currentPrefix,String lastScannedPrefix,
                                  long nowElapsed,long lastScanElapsed){
        if(!enabled||online||!networkAvailable||!onWifi||failures<1)return false;
        if(currentPrefix==null||currentPrefix.isEmpty())return false;
        if(!currentPrefix.equals(lastScannedPrefix))return true;
        return lastScanElapsed<=0||nowElapsed<lastScanElapsed||(nowElapsed-lastScanElapsed)>=AUTO_SCAN_COOLDOWN_MS;
    }

    /**
     * Verifies a candidate host using strict TLS 1.2 X.509 SHA-256 certificate pinning.
     * Zero HTTP traffic or Bearer token is ever sent if the certificate does not match.
     */
    static boolean verifyPinnedHost(String ip,int port,SSLSocketFactory pinnedFactory){
        if(!PairLink.local(ip)||port<1||port>65535||pinnedFactory==null)return false;
        Socket raw=null;
        SSLSocket ssl=null;
        try{
            raw=new Socket();
            raw.connect(new InetSocketAddress(ip,port),TCP_PROBE_TIMEOUT_MS);
            raw.setSoTimeout(TLS_VERIFY_TIMEOUT_MS);
            ssl=(SSLSocket)pinnedFactory.createSocket(raw,ip,port,true);
            ssl.setSoTimeout(TLS_VERIFY_TIMEOUT_MS);
            ssl.startHandshake();
            return true;
        }catch(Exception ignored){
            return false;
        }finally{
            try{if(ssl!=null)ssl.close();}catch(Exception ignored){}
            try{if(raw!=null)raw.close();}catch(Exception ignored){}
        }
    }

    /**
     * Runs bounded concurrent probing across candidate IPs and stops immediately once
     * a verified matching host is found or cancelled.
     */
    static String discover(List<String> candidates,final int port,final HostVerifier verifier,final CancelFlag cancel){
        if(candidates==null||candidates.isEmpty()||verifier==null||port<1||port>65535)return null;
        int workers=Math.min(MAX_CONCURRENT_PROBES,Math.max(1,candidates.size()));
        final AtomicReference<String> found=new AtomicReference<String>(null);
        final AtomicBoolean done=new AtomicBoolean(false);
        final ConcurrentLinkedQueue<String> queue=new ConcurrentLinkedQueue<String>(candidates);
        ExecutorService pool=Executors.newFixedThreadPool(workers);
        try{
            List<Future<?>> tasks=new ArrayList<Future<?>>(workers);
            for(int i=0;i<workers;i++){
                tasks.add(pool.submit(new Runnable(){
                    public void run(){
                        while(!done.get()&&(cancel==null||!cancel.cancelled)){
                            String ip=queue.poll();
                            if(ip==null)break;
                            if(verifier.matches(ip,port)){
                                if(found.compareAndSet(null,ip))done.set(true);
                                break;
                            }
                        }
                    }
                }));
            }
            for(Future<?> f:tasks){
                try{f.get();}catch(Exception ignored){}
            }
            return found.get();
        }finally{
            done.set(true);
            pool.shutdownNow();
        }
    }

    static String discoverPinned(String selfIp,List<String> savedHosts,boolean includeSaved,
                                 final int port,final String pin,CancelFlag cancel)throws Exception{
        List<String> candidates=buildScanOrder(selfIp,savedHosts,includeSaved);
        if(candidates.isEmpty())return null;
        final SSLSocketFactory factory=AgentClient.pinFactory(pin);
        return discover(candidates,port,new HostVerifier(){
            public boolean matches(String ip,int p){
                return verifyPinnedHost(ip,p,factory);
            }
        },cancel);
    }

    /** Reads the phone's current local Wi-Fi IPv4 address without requiring location/SSID permissions. */
    static String localWifiIpv4(Context ctx){
        String fallback="";
        try{
            Enumeration<NetworkInterface> ifaces=NetworkInterface.getNetworkInterfaces();
            while(ifaces!=null&&ifaces.hasMoreElements()){
                NetworkInterface nif=ifaces.nextElement();
                if(!nif.isUp()||nif.isLoopback())continue;
                String name=nif.getName()==null?"":nif.getName().toLowerCase(Locale.US);
                boolean isWifi=name.startsWith("wlan")||name.startsWith("wifi")||name.startsWith("eth");
                Enumeration<InetAddress> addrs=nif.getInetAddresses();
                while(addrs.hasMoreElements()){
                    InetAddress addr=addrs.nextElement();
                    if(!(addr instanceof Inet4Address)||addr.isLoopbackAddress())continue;
                    String ip=addr.getHostAddress();
                    if(!PairLink.local(ip))continue;
                    if(isWifi)return ip;
                    if(fallback.isEmpty())fallback=ip;
                }
            }
        }catch(Exception ignored){}
        if(!fallback.isEmpty())return fallback;
        if(ctx!=null){
            try{
                WifiManager wm=(WifiManager)ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi=wm==null?null:wm.getConnectionInfo();
                if(wi!=null){
                    int ipInt=wi.getIpAddress();
                    if(ipInt!=0){
                        String ip=(ipInt&0xff)+"."+((ipInt>>8)&0xff)+"."+((ipInt>>16)&0xff)+"."+((ipInt>>24)&0xff);
                        if(PairLink.local(ip))return ip;
                    }
                }
            }catch(Exception ignored){}
        }
        return "";
    }
}
