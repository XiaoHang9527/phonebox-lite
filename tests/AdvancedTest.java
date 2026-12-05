package cn.duhang.phoneboxlite;
import java.util.*;
public final class AdvancedTest {
    static int passed;static void check(boolean c,String m){if(!c)throw new AssertionError(m);passed++;}
    static double[] data(double cpu){double[] d=new double[PanelTelemetry.KEYS.length];Arrays.fill(d,Double.NaN);d[0]=cpu;return d;}
    public static void main(String[] args)throws Exception{
        PanelTelemetry h=new PanelTelemetry();
        h.add("a",1,1000,data(10));h.add("a",1,2000,data(80));check(h.series("cpu",900,451).count()==1,"duplicate sequence");
        h.add("a",2,3000,data(30));PanelTelemetry.Slice d=h.series("cpu",900,451);
        check(d.count()==2&&d.min()==10&&d.max()==30&&d.average()==20,"real summary");
        check(h.series("gpu",900,451).count()==0,"unknown sensors");
        h.gap();h.add("a",3,10000,data(40));d=h.series("cpu",900,451);
        check(d.values.length==4&&Double.isNaN(d.values[2])&&d.count()==3,"gap marker");
        h.add("b",1,12000,data(60));d=h.series("cpu",900,451);check(Double.isNaN(d.values[d.values.length-2]),"agent restart gap");
        for(int i=2;i<550;i++)h.add("b",i,12000+i*2000,data(i%100));
        check(h.series("cpu",900,1000).values.length<=451,"bounded");
        check(h.series("cpu",10,451).values.length<=6,"time window");
        h.clear();check(h.series("cpu",900,451).count()==0,"clear on pairing");
        check("/api/controls/command/session?id=application%3Asystem%20sounds&value=75".equals(PanelControl.path("session","application:system sounds",75,null)),"encode session");
        check("/api/controls/command/device?id=x%26y&muted=true".equals(PanelControl.path("device","x&y",null,true)),"encode device");
        check(PanelControl.path("power","x",50,null)==null,"reject unauthorized type");
        check(PanelControl.path("session","x",101,null)==null,"level range");
        check(PanelControl.path("session","x",50,true)==null,"ambiguous");
        check(PanelControl.path("session","x",null,null)==null,"no action");
        check(PanelControl.path("session","x\nfoo",25,null)==null,"control chars");
        check(PanelControl.db(0)==-60&&PanelControl.db(1)==0,"meter edges");
        check(Math.abs(PanelControl.db(.1)+20)<.001,"meter db");
        check(Double.isNaN(PanelControl.db(Double.NaN)),"unknown meter");
        System.out.println("AdvancedTest: "+passed+" assertions passed");
    }
}
