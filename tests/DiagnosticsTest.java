package cn.duhang.phoneboxlite;
public final class DiagnosticsTest {
    static int passed;static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);passed++;}
    public static void main(String[] args){
        PanelDiagnostics d=new PanelDiagnostics();d.clear(10);
        check(d.count()==0&&Double.isNaN(d.rate())&&d.percentile(.5)==-1,"no fabricated request stats");
        d.add(1000,10,true);d.add(2000,50,true);d.add(3000,1000,false);d.add(4000,100,true);
        check(d.count()==4&&d.successes()==3&&d.rate()==75,"actual success ratio");
        check(d.percentile(.5)==50&&d.percentile(.95)==100,"latency percentiles exclude failures");
        check(d.lastSuccess==4000&&d.lastDuration==100&&d.failures==1&&d.recoveries==1,"recovery");
        d.add(5000,2000,false);d.add(6000,3000,false);
        check(d.recoveries==1&&d.lastSuccess==4000&&d.lastDuration==3000&&d.lastAttempt==6000,"failed state not success");
        d.add(7000,20,true);check(d.recoveries==2,"recovery once per episode");
        for(int i=0;i<150;i++)d.add(8000+i,5,true);
        check(d.count()==120&&d.rate()==100&&d.attempts==157&&d.failures==3,"bounded history, cumulative totals");
        d.clear(200);check(d.attempts==0&&d.count()==0&&d.lastSuccess<0,"clear on pairing");
        d.add(0,10,true);d.add(1000,-1,true);check(d.count()==0,"reject invalid");
        check(PanelDiagnostics.interval(true,0,false)==2000&&PanelDiagnostics.interval(true,0,true)==5000,"dimmed cadence");
        check(PanelDiagnostics.interval(false,3,true)==16000&&PanelDiagnostics.interval(false,100,true)==30000,"offline backoff");
        check(!PanelDiagnostics.due(false,true,1000,0,4000),"no unnecessary request");
        check(PanelDiagnostics.due(true,false,1000,0,4000),"first request");
        check(PanelDiagnostics.due(true,true,1000,1000,4000),"manual read");
        check(!PanelDiagnostics.due(true,false,4999,1000,4000)&&PanelDiagnostics.due(true,false,5000,1000,4000),"scheduled read");
        check(PanelDiagnostics.quotaWidget("quotas")&&PanelDiagnostics.quotaWidget("codexbar")&&PanelDiagnostics.quotaWidget("quotaring"),"quota widgets");
        check(PanelDiagnostics.aiWidget("sessions")&&!PanelDiagnostics.quotaWidget("sessions")&&!PanelDiagnostics.aiWidget("clock"),"session page only");
        check(PanelDiagnostics.mediaWidget("media")&&PanelDiagnostics.mediaWidget("volume")&&!PanelDiagnostics.mediaWidget("clock"),"media widgets");
        long now=1700000000000L;
        check(PanelDiagnostics.quotaFresh(now-1000,now,true,false,now-100),"fresh both clocks");
        check(!PanelDiagnostics.quotaFresh(now-600000,now,true,false,now-100),"old source despite new fetch");
        check(!PanelDiagnostics.quotaFresh(now-1000,now,true,true,now-100),"new failure not fresh");
        check(!PanelDiagnostics.quotaFresh(now-1000,now,false,false,now-100),"offline");
        check(!PanelDiagnostics.quotaFresh(now-1000,now,true,false,now-90001),"old fetch");
        check(!PanelDiagnostics.quotaFresh(now-1000,now,true,false,now+5),"clock skew on fetch");
        check(!PanelDiagnostics.quotaFresh(0,now,true,false,now),"unknown source time");
        System.out.println("DiagnosticsTest: "+passed+" assertions passed");
    }
}
