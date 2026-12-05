package cn.duhang.phoneboxlite;

import java.net.URI;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.List;

/** Strict parser for upstream v1 pairing links; data stays on the device. */
final class PairLink {
    final String pc, fingerprint, code;
    final int port;
    final List<String> hosts;
    PairLink(String pc,String fingerprint,int port,List<String> hosts,String code){
        this.pc=pc; this.fingerprint=fingerprint; this.port=port;
        this.hosts=new ArrayList<String>(hosts); this.code=code;
    }
    String check(){return (fingerprint.substring(0,4)+" "+fingerprint.substring(4,8)).toUpperCase(Locale.US);}
    static boolean validPin(String fp){return fp!=null&&fp.matches("[a-fA-F0-9]{64}");}
    static boolean local(String host){
        if(host==null)return false;
        String[] p=host.split("\\.",-1); if(p.length!=4)return false;
        int[] a=new int[4];
        for(int i=0;i<4;i++){
            if(!p[i].matches("[0-9]{1,3}"))return false;
            try{a[i]=Integer.parseInt(p[i]);}catch(Exception e){return false;}
            if(a[i]>255 || (p[i].length()>1&&p[i].charAt(0)=='0'))return false;
        }
        return a[0]==10||(a[0]==172&&a[1]>=16&&a[1]<=31)||(a[0]==192&&a[1]==168)
            ||(a[0]==100&&a[1]>=64&&a[1]<=127);
    }
    static PairLink parse(String raw) throws Exception {
        if(raw==null||raw.trim().length()>4096)throw new IllegalArgumentException("链接为空或过长");
        URI u=new URI(raw.trim()); String query;
        if("https".equals(u.getScheme())&&"ersinkoc.github.io".equals(u.getHost())
            &&("/phonebox/pair/".equals(u.getPath())||"/phonebox/pair".equals(u.getPath()))&&u.getRawUserInfo()==null)
            query=u.getRawFragment();
        else if("phonebox".equals(u.getScheme())&&"pair".equals(u.getHost())&&u.getRawUserInfo()==null)
            query=u.getRawQuery();
        else throw new IllegalArgumentException("不是 PhoneBox 配对链接");
        if(query==null||query.isEmpty())throw new IllegalArgumentException("缺少配对数据");
        Map<String,String> q=new LinkedHashMap<String,String>();
        for(String part:query.split("&")){
            int i=part.indexOf('=');if(i<1)throw new IllegalArgumentException("配对数据格式错误");
            String k=part.substring(0,i);if(q.containsKey(k))throw new IllegalArgumentException("配对字段重复");
            q.put(k,URLDecoder.decode(part.substring(i+1),"UTF-8"));
        }
        if(!"1".equals(q.get("v")))throw new IllegalArgumentException("不支持的配对协议版本");
        String fp=q.get("fp"), code=q.get("c"), hostString=q.get("h");
        if(!validPin(fp)||code==null||!code.matches("[A-Za-z0-9_-]{16,64}")||hostString==null)
            throw new IllegalArgumentException("配对指纹或一次性码无效");
        int port=Integer.parseInt(q.get("port"));if(port<1||port>65535)throw new IllegalArgumentException("端口无效");
        List<String> hosts=new ArrayList<String>();
        for(String h:hostString.split(","))if(local(h)&&!hosts.contains(h)&&hosts.size()<8)hosts.add(h);
        if(hosts.isEmpty())throw new IllegalArgumentException("配对链接不含局域网 IPv4 地址");
        return new PairLink(shortName(q.get("pc")),fp.toLowerCase(Locale.US),port,hosts,code);
    }
    static String shortName(String s){
        if(s==null)return "PC";s=s.replaceAll("[\\p{Cntrl}]","").trim();
        if(s.isEmpty())return "PC";return s.length()>64?s.substring(0,64):s;
    }
}
