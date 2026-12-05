package cn.duhang.phoneboxlite;

import java.io.*;
import java.util.*;

/** Bounded 24h archive of genuine per-minute averages, including missing minutes. */
final class MonitorArchive {
    static final int LIMIT=1440, N=PanelTelemetry.KEYS.length;
    private final TreeMap<Long,Bucket> bins=new TreeMap<Long,Bucket>();
    static final class Bucket {
        final double[] sum=new double[N];final int[] count=new int[N];
    }
    void clear(){bins.clear();}
    void prune(long now){long m=now/60000L;while(!bins.isEmpty()&&bins.firstKey()<m-LIMIT+1)bins.pollFirstEntry();while(!bins.isEmpty()&&bins.lastKey()>m)bins.pollLastEntry();}
    void add(long now,double[] data){
        if(now<=0||data==null||data.length!=N)return;prune(now);
        long minute=now/60000L;Bucket b=bins.get(minute);
        for(int i=0;i<N;i++)if(PanelTelemetry.finite(data[i])&&Math.abs(data[i])<=1e15){
            if(b==null){b=new Bucket();bins.put(minute,b);}
            if(b.count[i]<3600){b.sum[i]+=data[i];b.count[i]++;}
        }
    }
    PanelTelemetry.Slice series(String key,long now,int minutes){
        int k=-1;for(int i=0;i<N;i++)if(PanelTelemetry.KEYS[i].equals(key))k=i;
        prune(now);long end=now/60000L;
        if(k<0||bins.isEmpty())return new PanelTelemetry.Slice(new long[0],new double[0]);
        long start=Math.max(bins.firstKey(),end-Math.max(1,Math.min(LIMIT,minutes))+1);
        if(start>end)return new PanelTelemetry.Slice(new long[0],new double[0]);
        int n=(int)(end-start+1);long[] t=new long[n];double[] v=new double[n];Arrays.fill(v,Double.NaN);
        for(int i=0;i<n;i++){long m=start+i;t[i]=m*60000L;Bucket b=bins.get(m);if(b!=null&&b.count[k]>0)v[i]=b.sum[k]/b.count[k];}
        return new PanelTelemetry.Slice(t,v);
    }
    byte[] encode(long now)throws IOException{
        prune(now);ByteArrayOutputStream out=new ByteArrayOutputStream();DataOutputStream d=new DataOutputStream(out);
        d.writeInt(0x50424d31);d.writeInt(bins.size());
        for(Map.Entry<Long,Bucket> e:bins.entrySet()){d.writeLong(e.getKey());Bucket b=e.getValue();for(int i=0;i<N;i++){d.writeDouble(b.sum[i]);d.writeShort(b.count[i]);}}
        d.flush();return out.toByteArray();
    }
    boolean decode(byte[] raw,long now){
        clear();if(raw==null||raw.length<8||raw.length>8+LIMIT*(8+N*10))return false;
        TreeMap<Long,Bucket> tmp=new TreeMap<Long,Bucket>();
        try{DataInputStream d=new DataInputStream(new ByteArrayInputStream(raw));if(d.readInt()!=0x50424d31)return false;int n=d.readInt();
            if(n<0||n>LIMIT||raw.length!=8+n*(8+N*10))return false;
            for(int x=0;x<n;x++){long m=d.readLong();if(m<0||tmp.containsKey(m))return false;Bucket b=new Bucket();
                for(int i=0;i<N;i++){double sum=d.readDouble();int count=d.readUnsignedShort();if(!PanelTelemetry.finite(sum)||count>3600||Math.abs(sum)>1e15*count)return false;b.sum[i]=sum;b.count[i]=count;}
                tmp.put(m,b);}
            bins.putAll(tmp);prune(now);return true;
        }catch(IOException e){return false;}
    }
}
