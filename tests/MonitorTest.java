package cn.duhang.phoneboxlite;
import java.util.*;
public final class MonitorTest {
    static int n;static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);n++;}
    static double[] data(double v){double[] d=new double[PanelTelemetry.KEYS.length];Arrays.fill(d,Double.NaN);d[0]=v;return d;}
    public static void main(String[] args)throws Exception{
        long t=1700000040000L;MonitorArchive a=new MonitorArchive();
        a.add(t,data(10));a.add(t+2000,data(30));a.add(t+120000,data(60));
        PanelTelemetry.Slice s=a.series("cpu",t+120000,1440);
        check(s.count()==2&&s.values.length==3&&s.values[0]==20&&Double.isNaN(s.values[1])&&s.values[2]==60,"minute averages and missing minute");
        check(a.series("gpu",t+120000,1440).count()==0,"unknown metrics not zero");
        byte[] encoded=a.encode(t+120000);MonitorArchive b=new MonitorArchive();
        check(b.decode(encoded,t+120000),"roundtrip");
        check(b.series("cpu",t+120000,1440).average()==40,"preserve values");
        b.add(t+121000,data(100));check(b.series("cpu",t+122000,1440).values[2]==80,"preserve counts within minute");
        check(!b.decode(Arrays.copyOf(encoded,encoded.length-1),t+120000),"reject truncated");
        check(b.series("cpu",t+120000,1440).count()==0,"reject leaves empty");
        check(b.decode(encoded,t+86400000L),"prune older than 24h");
        check(b.series("cpu",t+86520000L,1440).count()==0,"expire all");
        for(int i=0;i<1500;i++)a.add(t+i*60000L,data(i%100));
        check(a.series("cpu",t+1499*60000L,1440).count()==1440,"bounded minutes");
        check(a.encode(t+1499*60000L).length<=8+1440*(8+PanelTelemetry.KEYS.length*10),"bounded archive bytes");
        check(a.series("cpu",t,1440).count()==0,"future samples removed after clock change");
        MonitorAlarm alarm=new MonitorAlarm();
        check(!MonitorAlarm.validLimit(0,101)&&MonitorAlarm.validLimit(0,95)&&MonitorAlarm.validLimit(4,85)&&!MonitorAlarm.validLimit(4,39),"validate limits");
        for(int j=0;j<15;j++)check(alarm.add(j*2000,data(98)).isEmpty(),"no early alarm");
        check(alarm.add(30000,data(98)).equals(Arrays.asList(0)),"sustained threshold");
        check(alarm.add(32000,data(99)).isEmpty(),"no repeated alarm");
        check(alarm.add(34000,data(92)).isEmpty(),"hysteresis");
        check(alarm.add(36000,data(97)).isEmpty(),"still same episode");
        alarm.add(38000,data(89));
        for(int j=0;j<15;j++)check(alarm.add(40000+j*2000,data(99)).isEmpty(),"new dwell");
        check(alarm.add(70000,data(99)).equals(Arrays.asList(0)),"rearmed");
        alarm.reset();alarm.add(0,data(99));check(alarm.add(31000,data(99)).isEmpty(),"gap cannot trigger");
        alarm.add(33000,data(Double.NaN));check(alarm.add(34000,data(99)).isEmpty(),"missing data resets dwell");
        check(alarm.add(34000,data(100)).isEmpty(),"duplicate time");
        alarm.reset();alarm.add(0,data(99));alarm.gap();check(alarm.add(30000,data(99)).isEmpty(),"disconnect resets dwell");
        System.out.println("MonitorTest: "+n+" assertions passed");
    }
}
