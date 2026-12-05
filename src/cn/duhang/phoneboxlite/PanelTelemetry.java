package cn.duhang.phoneboxlite;

import java.util.*;

/** 15-minute bounded in-memory, monotonic acquisition history shared by all pages. */
final class PanelTelemetry {
    static final String[] KEYS={"cpu","gpu","ram","swap","vram","down","up","ping","cputemp","gputemp","hotspot","cpupower","gpupower","gpuclock","net"};
    static final int MAX=451;
    static final class Frame {final long at;final double[] values;Frame(long at,double[] v){this.at=at;values=v.clone();}}
    static final class Slice {final long[] times;final double[] values;Slice(long[] t,double[] v){times=t;values=v;}
        int count(){int n=0;for(double v:values)if(finite(v))n++;return n;}
        double min(){double a=Double.POSITIVE_INFINITY;for(double v:values)if(finite(v))a=Math.min(a,v);return a==Double.POSITIVE_INFINITY?Double.NaN:a;}
        double max(){double a=Double.NEGATIVE_INFINITY;for(double v:values)if(finite(v))a=Math.max(a,v);return a==Double.NEGATIVE_INFINITY?Double.NaN:a;}
        double average(){double a=0;int n=0;for(double v:values)if(finite(v)){a+=v;n++;}return n==0?Double.NaN:a/n;}
    }
    private final ArrayDeque<Frame> frames=new ArrayDeque<Frame>();private String run="";private long seq=-1,last=-1;private boolean disconnected;
    static boolean finite(double v){return !Double.isNaN(v)&&!Double.isInfinite(v);}
    void gap(){disconnected=true;}
    void clear(){frames.clear();run="";seq=last=-1;disconnected=false;}
    boolean add(String id,long nextSeq,long now,double[] values){
        if(values==null||values.length!=KEYS.length)return false;
        if(!disconnected&&!id.isEmpty()&&id.equals(run)&&nextSeq>=0&&nextSeq==seq)return false;
        if(last>=0&&now<=last)return false;
        boolean jump=last>=0&&(disconnected||now-last>8000||(!id.isEmpty()&&!run.isEmpty()&&!run.equals(id)));
        if(jump){double[] empty=new double[KEYS.length];Arrays.fill(empty,Double.NaN);frames.addLast(new Frame(Math.max(last+1,now-1),empty));}
        frames.addLast(new Frame(now,values));run=id;seq=nextSeq;last=now;disconnected=false;
        while(frames.size()>MAX||(!frames.isEmpty()&&now-frames.peekFirst().at>900000L))frames.removeFirst();
        return true;
    }
    Slice series(String key,int seconds,int count){
        int index=-1;for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(key)){index=i;break;}
        if(index<0||frames.isEmpty())return new Slice(new long[0],new double[0]);
        ArrayList<Frame> list=new ArrayList<Frame>();long cutoff=last-Math.max(1,seconds)*1000L;
        for(Frame f:frames)if(f.at>=cutoff)list.add(f);
        int skip=Math.max(0,list.size()-Math.max(1,count)),n=list.size()-skip;
        long[] t=new long[n];double[] v=new double[n];for(int i=0;i<n;i++){Frame f=list.get(i+skip);t[i]=f.at;v[i]=f.values[index];}
        return new Slice(t,v);
    }
}
