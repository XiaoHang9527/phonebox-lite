package cn.duhang.phoneboxlite;

import java.util.List;
import org.json.JSONObject;

public final class PomodoroTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}

    public static void main(String[] args)throws Exception{
        // Default 25/5 plan
        PanelPomodoro.Plan def=PanelPomodoro.Plan.fromOptions(null);
        check(def.steps.size()==2,"default 2 steps");
        check(PanelPomodoro.KIND_FOCUS.equals(def.steps.get(0).kind)&&def.steps.get(0).ms==25*60000L,"25m focus");
        check(PanelPomodoro.KIND_BREAK.equals(def.steps.get(1).kind)&&def.steps.get(1).ms==5*60000L,"5m break");
        check(def.badToken==null,"no bad token");

        // Long break every 2 focus sessions
        PanelPomodoro.Plan longPlan=PanelPomodoro.Plan.fromOptions(new JSONObject(
            "{\"focus\":30,\"break\":5,\"longBreak\":20,\"longEvery\":2,\"rounds\":3}"));
        check(longPlan.steps.size()==4,"4 steps with longEvery=2");
        check(PanelPomodoro.KIND_LONG.equals(longPlan.steps.get(3).kind)&&longPlan.steps.get(3).ms==20*60000L,"long break at step 3");
        check(longPlan.rounds==3,"3 rounds");

        // Custom sequence parsing
        PanelPomodoro.Plan seq=PanelPomodoro.Plan.fromOptions(new JSONObject(
            "{\"sequence\":\"25 focus, 5 break, 25 f, 15 long\"}"));
        check(seq.badToken==null&&seq.steps.size()==4,"custom sequence parsed");
        check(PanelPomodoro.KIND_LONG.equals(seq.steps.get(3).kind),"custom long");

        // Bad sequence falls back gracefully and records badToken
        PanelPomodoro.Plan bad=PanelPomodoro.Plan.fromOptions(new JSONObject(
            "{\"sequence\":\"25 focus, bogus\"}"));
        check("bogus".equals(bad.badToken),"bad token recorded");
        check(bad.steps.size()==2,"fell back to default steps");

        // Timer lifecycle: toggle, tick, complete focus -> break, pause, reset, skip
        PanelPomodoro mgr=new PanelPomodoro();
        JSONObject shortOpts=new JSONObject("{\"focus\":1,\"break\":1,\"rounds\":1}");
        PanelPomodoro.TimerState st=mgr.get(shortOpts,"2026-12-05");
        check(!st.running()&&st.remainingMs(1000L)==60000L,"initial paused 1m");
        check("01:00".equals(PanelPomodoro.formatCountdown(60000L)),"format 01:00");
        check("00:01".equals(PanelPomodoro.formatCountdown(1L)),"ceiling format 1ms -> 00:01");

        st.toggle(1000L);
        check(st.running(),"started");
        check(st.remainingMs(31000L)==30000L,"30s left");
        check(Math.abs(st.progressPercent(31000L)-50.0)<0.5,"50% progress");

        // Pause and resume preserves remaining time
        st.toggle(31000L);
        check(!st.running()&&st.remainingMs(50000L)==30000L,"paused stays at 30s");
        st.toggle(50000L);
        check(st.running()&&st.remainingMs(60000L)==20000L,"resumed counts down");

        // Complete focus step -> advances to break and increments count
        List<PanelPomodoro.Event> evs=mgr.tickAll(80000L,"2026-12-05");
        check(evs.size()==1&&!evs.get(0).sequenceFinished,"focus finished event");
        check(st.count==1,"count incremented");
        check(PanelPomodoro.KIND_BREAK.equals(st.current().kind)&&st.running(),"auto-started break");

        // Complete break step -> finishes 1 round and stops
        evs=mgr.tickAll(140000L,"2026-12-05");
        check(evs.size()==1&&evs.get(0).sequenceFinished,"round finished event");
        check(!st.running()&&PanelPomodoro.KIND_FOCUS.equals(st.current().kind),"stopped back at focus");

        // Persistence roundtrip
        String encoded=mgr.encode();
        PanelPomodoro mgr2=new PanelPomodoro();
        PanelPomodoro.TimerState st2=mgr2.get(shortOpts,"2026-12-05");
        mgr2.restoreInto(st2,encoded,"2026-12-05");
        check(st2.count==1,"restored count");

        // Day rollover clears daily count
        mgr2.tickAll(200000L,"2026-12-06");
        check(st2.count==0,"new day resets count");

        // Manual skip does not count as completed focus
        st2.skip();
        check(PanelPomodoro.KIND_BREAK.equals(st2.current().kind)&&st2.count==0,"manual skip does not add count");
        st2.reset();
        check(!st2.running()&&st2.leftMs==st2.totalMs(),"reset restores full step");

        System.out.println("PomodoroTest: "+passed+" assertions passed");
    }
}
