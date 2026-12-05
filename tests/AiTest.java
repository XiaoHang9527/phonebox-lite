package cn.duhang.phoneboxlite;
import java.util.*;
public final class AiTest {
    static int passed;static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);passed++;}
    static PanelAi.Session S(String st,long now){return new PanelAi.Session("s","test",st,true,now);}
    static PanelAi.Limit L(double used,long reset,long now){return new PanelAi.Limit("codex","5-hour",used,reset,now);}
    public static void main(String[] args){
        long now=100000000,reset=now+3600000;
        PanelAi.Tracker t=new PanelAi.Tracker();
        check(t.sessions(Arrays.asList(S("busy",now)),now).isEmpty(),"baseline");
        check(t.sessions(Arrays.asList(S("idle",now)),now).get(0).kind==PanelAi.COMPLETE,"busy idle completed");
        check(t.sessions(Arrays.asList(S("idle",now)),now).isEmpty(),"no repeat");
        t.sessions(Arrays.asList(S("busy",now)),now);
        check(t.sessions(Arrays.asList(S("waiting",now)),now).get(0).kind==PanelAi.WAITING,"waiting");
        t.sessions(Arrays.asList(S("busy",now)),now);
        check(t.sessions(Arrays.asList(S("failed",now)),now).get(0).kind==PanelAi.FAILED,"failed");
        t.sessions(Arrays.asList(S("busy",now)),now);
        check(t.sessions(Arrays.asList(S("stopped",now)),now).get(0).kind==PanelAi.STOPPED,"stopped");
        t.sessions(Arrays.asList(S("busy",now)),now);
        check(t.sessions(Collections.<PanelAi.Session>emptyList(),now).isEmpty(),"missing never done");
        check(t.sessions(Arrays.asList(S("idle",now)),now).isEmpty(),"reappeared idle no done");
        t.sessions(Arrays.asList(S("busy",now)),now);t.gap();
        check(t.sessions(Arrays.asList(S("idle",now)),now).isEmpty(),"offline gap");
        t.sessions(Arrays.asList(S("busy",now)),now);
        check(t.sessions(Arrays.asList(new PanelAi.Session("s","test","idle",false,now)),now).isEmpty(),"stale ignored");
        check(t.quotas(Arrays.asList(L(79,reset,now)),now).isEmpty(),"no low tier");
        check(t.quotas(Arrays.asList(L(80,reset,now)),now).size()==1,"20 remaining");
        check(t.quotas(Arrays.asList(L(89,reset,now)),now).isEmpty(),"same tier dedup");
        check(t.quotas(Arrays.asList(L(90,reset,now)),now).size()==1,"10 remaining");
        check(t.quotas(Arrays.asList(L(100,reset,now)),now).size()==1,"exhausted");
        check(t.quotas(Arrays.asList(L(100,reset,now)),now).isEmpty(),"exhaustion dedup");
        check(t.quotas(Arrays.asList(L(90,reset+3600000,now)),now).size()==1,"new window");
        check(t.quotas(Arrays.asList(L(100,reset+7200000,now-400000)),now).isEmpty(),"stale quota");
        check(t.quotas(Arrays.asList(L(100,now-1,now)),now).isEmpty(),"past reset");
        check(PanelAi.contextPercent(50000,100000)==50,"context");
        check(Double.isNaN(PanelAi.contextPercent(0,100000)),"missing zero input");
        check(Double.isNaN(PanelAi.contextPercent(100,Double.NaN)),"missing window");
        check(PanelAi.duration(now-60000,now).equals("1分钟 0秒"),"duration");
        check(PanelAi.duration(0,now).equals("—"),"unknown duration");
        System.out.println("AiTest: "+passed+" assertions passed");
    }
}
