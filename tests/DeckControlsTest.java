package cn.duhang.phoneboxlite;

import java.util.*;
import org.json.*;

public final class DeckControlsTest {
    private static int checks;
    private static void eq(Object a,Object b,String m){if(a==null?b!=null:!a.equals(b))throw new AssertionError(m+": "+a+" != "+b);checks++;}
    private static void ok(boolean c,String m){if(!c)throw new AssertionError(m);checks++;}

    public static void main(String[] args) throws Exception {
        // Widget type recognition
        for(String t:new String[]{"audio-outputs","audio-inputs","power-plans","brightness","desktops","system-keys","power-controls"}){
            ok(PanelDeckControls.isDeckWidget(t),"deck widget: "+t);
            ok(PanelDiagnostics.controlWidget(t),"diagnostics polls controls for "+t);
        }
        ok(!PanelDeckControls.isDeckWidget("clock"),"clock not deck widget");
        ok(!PanelDeckControls.isDeckWidget(null),"null not deck widget");

        // Label parser
        Map<String,String> labels=PanelDeckControls.parseLabels("Speakers (Realtek) = 音箱\nHeadset=耳机\n#ignored\n = bad\n");
        eq(labels.size(),2,"two valid label overrides");
        eq(labels.get("Speakers (Realtek)"),"音箱","spaced = override");
        eq(labels.get("Headset"),"耳机","compact = override");

        // Audio output & input devices
        JSONObject state=new JSONObject()
            .put("allowPower",false).put("platform","windows")
            .put("audio",new JSONObject()
                .put("available",true)
                .put("defaults",new JSONObject().put("output:1","dev-2"))
                .put("devices",new JSONArray()
                    .put(new JSONObject().put("id","dev-1").put("name","Speakers (Realtek)").put("direction","output").put("default",true).put("canControl",true))
                    .put(new JSONObject().put("id","dev-2").put("name","Headset").put("direction","output").put("default",false).put("canControl",false))
                    .put(new JSONObject().put("id","mic-1").put("name","USB Mic").put("direction","input").put("default",true).put("canControl",true))))
            .put("powerPlans",new JSONArray()
                .put(new JSONObject().put("id","plan-bal").put("name","平衡").put("active",true).put("available",true))
                .put(new JSONObject().put("id","plan-perf").put("name","高性能").put("active",false).put("available",false)))
            .put("monitors",new JSONArray()
                .put(new JSONObject().put("id","\\\\.\\DISPLAY1").put("name","\\\\.\\DISPLAY1 (primary)").put("brightness",65))
                .put(new JSONObject().put("id","\\\\.\\DISPLAY2").put("name","\\\\.\\DISPLAY2").put("brightness",JSONObject.NULL)));

        JSONObject opts=new JSONObject().put("role","media").put("labels","Speakers (Realtek) = 音箱\nHeadset = 耳机");
        List<PanelDeckControls.ChoiceItem> outs=PanelDeckControls.audioDevices(state,false,opts);
        eq(outs.size(),2,"two output devices");
        eq(outs.get(0).label,"音箱","label override applied");
        ok(!outs.get(0).selected,"role=media picks dev-2 not dev-1");
        ok(outs.get(1).selected,"dev-2 selected for media role");
        eq(outs.get(1).actionPath,"/api/controls/command/default?id=dev-2&op=media","default output path");

        List<PanelDeckControls.ChoiceItem> ins=PanelDeckControls.audioDevices(state,true,new JSONObject());
        eq(ins.size(),1,"one input device");
        eq(ins.get(0).label,"USB Mic","mic label");
        ok(ins.get(0).selected,"mic default selected");
        eq(ins.get(0).actionPath,"/api/controls/command/default?id=mic-1&op=all","default input path");

        // Power plans
        List<PanelDeckControls.ChoiceItem> plans=PanelDeckControls.powerPlans(state);
        eq(plans.size(),2,"two power plans");
        ok(plans.get(0).selected&&!plans.get(1).selected,"active power plan marked");
        eq(plans.get(1).actionPath,"/api/controls/command/power-plan?id=plan-perf","power plan path");

        // Monitors & brightness clamping
        List<PanelDeckControls.MonitorItem> mons=PanelDeckControls.monitors(state,new JSONObject());
        eq(mons.size(),2,"two monitors");
        eq(mons.get(0).name,"DISPLAY1 (primary)","cleaned \\\\.\\ prefix");
        ok(mons.get(0).controllable&&mons.get(0).brightness==65,"monitor 0 controllable at 65%");
        ok(!mons.get(1).controllable&&mons.get(1).brightness==-1,"monitor 1 null brightness not controllable");

        List<PanelDeckControls.MonitorItem> filtered=PanelDeckControls.monitors(state,new JSONObject().put("device","\\\\.\\DISPLAY2"));
        eq(filtered.size(),1,"device filter narrows to 1 monitor");
        eq(filtered.get(0).id,"\\\\.\\DISPLAY2","filtered monitor id");

        eq(PanelDeckControls.clampBrightness(95,10),100,"brightness clamp high");
        eq(PanelDeckControls.clampBrightness(5,-10),0,"brightness clamp low");
        eq(PanelDeckControls.clampBrightness(50,-10),40,"brightness step down");
        ok(PanelDeckControls.brightnessCommandPath("m1",80).equals("/api/controls/command/brightness?id=m1&value=80"),"brightness command path");

        // Desktops, system keys, power controls
        eq(PanelDeckControls.desktopCommandPath(-1),"/api/controls/command/desktop?value=-1","prev desktop path");
        eq(PanelDeckControls.desktopCommandPath(1),"/api/controls/command/desktop?value=1","next desktop path");
        eq(PanelDeckControls.systemKeyCommandPath("lock"),"/api/controls/command/lock","lock path");
        eq(PanelDeckControls.systemKeyCommandPath("monitor-off"),"/api/controls/command/monitor-off","monitor-off path");
        ok(PanelDeckControls.systemKeyCommandPath("unknown")==null,"unknown system key rejected");

        ok(!PanelDeckControls.allowPower(state),"allowPower false by default");
        ok(PanelDeckControls.allowPower(new JSONObject().put("allowPower",true)),"allowPower true honored");
        eq(PanelDeckControls.powerArmPath("sleep"),"/api/controls/command/power-arm?id=sleep&op=begin","power-arm sleep");
        eq(PanelDeckControls.powerExecPath("restart","lease-99"),"/api/controls/command/power?id=restart&lease=lease-99","power exec restart");
        ok(PanelDeckControls.powerArmPath("wipe")==null,"invalid power action rejected");
        ok(PanelDeckControls.powerExecPath("shutdown","")==null,"empty lease rejected");
        eq(PanelDeckControls.powerActionLabel("shutdown"),"关机","shutdown Chinese label");

        ok(outs.get(0).available&&!outs.get(1).available,"audio availability preserved");
        ok(plans.get(0).available&&!plans.get(1).available,"plan availability preserved");
        ok(PanelDeckControls.findChoice(outs,"dev-2")==outs.get(1),"stable choice ID");
        ok(PanelDeckControls.findMonitor(mons,mons.get(1).id)==mons.get(1),"stable monitor ID");
        ok(PanelDeckControls.findMonitor(mons,"removed")==null,"removed monitor not selected");
        state.put("hardwareLoading",true);
        ok(!PanelDeckControls.powerPlans(state).get(0).available,"disable loading power plan");
        ok(!PanelDeckControls.monitors(state,new JSONObject()).get(0).controllable,"disable loading DDC");
        state.put("platform","linux");ok(PanelDeckControls.audioDevices(state,false,opts).isEmpty(),"no Windows device switch on Linux");
        System.out.println("DeckControlsTest: "+checks+" assertions passed");
    }
}
