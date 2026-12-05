package cn.duhang.phoneboxlite;

import java.util.List;
import org.json.JSONObject;

public final class DeskToolsTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}

    public static void main(String[] args)throws Exception{
        // Countdown parsing & formatting
        long t1=PanelDeskTools.parseTargetMillis("2027-01-01");
        check(t1!=Long.MIN_VALUE,"valid date");
        long t2=PanelDeskTools.parseTargetMillis("2027-01-01 12:30:45");
        check(t2!=Long.MIN_VALUE&&t2>t1,"valid datetime");
        check(PanelDeskTools.parseTargetMillis("2027-02-30")==Long.MIN_VALUE,"invalid Feb 30 rejected");
        check(PanelDeskTools.parseTargetMillis("not-a-date")==Long.MIN_VALUE,"invalid string rejected");
        check("2天 3时".equals(PanelDeskTools.formatCountdownDelta(1000000L+(2*86400+3*3600)*1000L,1000000L)),"days+hours");
        check("+1:05".equals(PanelDeskTools.formatCountdownDelta(1000000L,1065000L)),"past delta with +");

        // Quick timer presets & lifecycle
        List<Double> defPresets=PanelDeskTools.parsePresets(null);
        check(defPresets.size()==6&&defPresets.get(0)==1.0,"default presets");
        List<Double> strPresets=PanelDeskTools.parsePresets(new JSONObject("{\"presets\":\"2, 5, 10\"}"));
        check(strPresets.size()==3&&strPresets.get(2)==10.0,"string presets");

        PanelDeskTools tools=new PanelDeskTools();
        PanelDeskTools.QuickTimer qt=tools.timer("p/t1","泡茶");
        check(!qt.active()&&!qt.running(),"timer starts inactive");
        qt.startMinutes(1,1000L);
        check(qt.active()&&qt.running()&&qt.remainingMs(31000L)==30000L,"timer running");
        qt.toggle(31000L);
        check(!qt.running()&&qt.remainingMs(50000L)==30000L,"timer paused");
        qt.toggle(50000L);
        check(tools.tickTimers(81000L).size()==1,"timer finished event");
        check(!qt.running(),"stopped after finish");

        // Stopwatch
        PanelDeskTools.StopwatchState sw=tools.stopwatch("p/s1");
        check("00:00.0".equals(PanelDeskTools.formatStopwatch(0)),"fmt 0");
        sw.toggle(1000L);
        check(sw.running()&&sw.elapsedMs(2500L)==1500L,"sw running");
        sw.lapOrReset(2500L);
        check(sw.laps.size()==1&&sw.laps.get(0)==1500L,"lap recorded");
        sw.toggle(3500L);
        check(!sw.running()&&sw.elapsedMs(9000L)==2500L,"sw paused");
        check("00:02.5".equals(PanelDeskTools.formatStopwatch(sw.elapsedMs(9000L))),"fmt 2.5s");
        sw.lapOrReset(9000L);
        check(sw.elapsedMs(9000L)==0&&sw.laps.isEmpty(),"reset when paused");

        // Counter + daily rollover
        PanelDeskTools.CounterState ct=tools.counter("p/c1",true,"2026-12-05");
        ct.add(2,true,"2026-12-05");
        check("2".equals(ct.displayValue()),"counter +2");
        ct.ensureDay(true,"2026-12-06");
        check("0".equals(ct.displayValue()),"daily rollover resets to 0");

        // Checklist
        List<String> items=PanelDeskTools.parseLines(new JSONObject("{\"items\":\"写代码\\n跑测试\\n发布\"}"),"items");
        check(items.size()==3,"3 checklist items");
        PanelDeskTools.ChecklistState cl=tools.checklist("p/cl1",true,"2026-12-05");
        cl.toggle(0,true,"2026-12-05");
        cl.toggle(2,true,"2026-12-05");
        check(cl.doneCount(3)==2,"2 done");
        cl.toggle(0,true,"2026-12-05");
        check(cl.doneCount(3)==1,"unchecked item 0");

        // Persistence roundtrip
        String enc=tools.encode();
        PanelDeskTools tools2=new PanelDeskTools();
        tools2.restoreAll(enc,"2026-12-05");
        check(tools2.checklist("p/cl1",true,"2026-12-05").doneCount(3)==1,"checklist restored");

        // FocusHistory integration with Pomodoro
        PanelPomodoro pomo=new PanelPomodoro();
        pomo.addFocusMinutes("2026-12-05",25.0);
        PanelPomodoro.TimerState pst=pomo.get(new JSONObject("{\"focus\":10,\"break\":2}"), "2026-12-05");
        pst.toggle(1000L);
        check(Math.abs(pomo.liveFocusMinutes(301000L)-5.0)<0.05,"5m live focus tracked");
        List<PanelPomodoro.DayBar> bars=pomo.lastSevenDays(System.currentTimeMillis());
        check(bars.size()==7&&"今".equals(bars.get(6).label),"7 focus bars with today last");
        String fhEnc=pomo.encodeFocusHistory(System.currentTimeMillis());
        PanelPomodoro pomo2=new PanelPomodoro();
        pomo2.restoreFocusHistory(fhEnc);
        check(pomo2.lastSevenDays(System.currentTimeMillis()).size()==7,"focus history restored");

        // PanelControl media-modes & sortedApps
        JSONObject cs=new JSONObject("{\"media\":[{\"id\":\"p1\",\"name\":\"Spotify\",\"active\":true,\"canShuffle\":true,\"canRepeat\":true,\"shuffle\":false,\"repeat\":\"None\"}]}");
        JSONObject pl=PanelControl.mediaPlayer(cs,new JSONObject());
        check(pl!=null&&"p1".equals(pl.optString("id")),"active player found");
        check("/api/controls/command/media?id=p1&op=shuffle&value=1".equals(PanelControl.mediaModePath("p1","shuffle",1)),"shuffle path");
        check(PanelControl.mediaModePath("p1","shuffle",2)==null,"invalid shuffle rejected");
        check(PanelControl.mediaModePath("p1","repeat",2)!=null,"valid repeat path");

        JSONObject appsJson=new JSONObject("{\"canOpen\":true,\"apps\":[{\"id\":\"1\",\"name\":\"Calc\"},{\"id\":\"2\",\"name\":\"VSCode\"},{\"id\":\"3\",\"name\":\"Edge\"}]}");
        List<JSONObject> sorted=PanelControl.sortedApps(appsJson,new JSONObject("{\"pinned\":\"edge, vscode\"}"));
        check("Edge".equals(sorted.get(0).optString("name"))&&"VSCode".equals(sorted.get(1).optString("name")),"pinned apps sorted first");

        System.out.println("DeskToolsTest: "+passed+" assertions passed");
    }
}
