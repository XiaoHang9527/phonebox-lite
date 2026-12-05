package cn.duhang.phoneboxlite;

import java.net.URLEncoder;
import java.util.*;
import org.json.*;

/**
 * Pure-Java protocol helpers for native PhoneBox Control Deck widgets:
 * audio-outputs, audio-inputs, power-plans, brightness, desktops, system-keys, power-controls.
 */
final class PanelDeckControls {
    static final class ChoiceItem {
        final String id, label, actionPath;
        final boolean selected, confirm, available;
        ChoiceItem(String id,String label,boolean selected,String actionPath,boolean confirm,boolean available){
            this.id=id;this.label=label;this.selected=selected;this.actionPath=actionPath;this.confirm=confirm;this.available=available;
        }
    }

    static final class MonitorItem {
        final String id, name;
        final int brightness; // -1 when unavailable (no DDC/CI)
        final boolean controllable;
        MonitorItem(String id,String name,int brightness,boolean controllable){
            this.id=id;this.name=name;this.brightness=brightness;this.controllable=controllable;
        }
    }

    static boolean isDeckWidget(String type){
        if(type==null)return false;
        return "audio-outputs".equals(type)||"audio-inputs".equals(type)||"power-plans".equals(type)
            ||"brightness".equals(type)||"desktops".equals(type)||"system-keys".equals(type)
            ||"power-controls".equals(type);
    }

    static Map<String,String> parseLabels(String raw){
        Map<String,String> map=new LinkedHashMap<String,String>();
        if(raw==null||raw.trim().isEmpty())return map;
        String[] lines=raw.split("\\r?\\n");
        for(String line:lines){
            int sep=line.lastIndexOf(" = ");
            if(sep>=0)sep+=1;
            else sep=line.indexOf('=');
            if(sep<=0)continue;
            String k=line.substring(0,sep).trim(), v=line.substring(sep+1).trim();
            if(!k.isEmpty()&&!v.isEmpty())map.put(k,v);
        }
        return map;
    }

    static String enc(String value){
        try{return URLEncoder.encode(value==null?"":value,"UTF-8").replace("+","%20");}
        catch(Exception e){return "";}
    }

    static int clampBrightness(int current,int delta){
        return Math.max(0,Math.min(100,current+delta));
    }

    static String brightnessCommandPath(String monitorId,int value){
        return "/api/controls/command/brightness?id="+enc(monitorId)+"&value="+Math.max(0,Math.min(100,value));
    }

    static String desktopCommandPath(int delta){
        return "/api/controls/command/desktop?value="+(delta<0?-1:1);
    }

    static String systemKeyCommandPath(String action){
        if("lock".equals(action))return "/api/controls/command/lock";
        if("monitor-off".equals(action))return "/api/controls/command/monitor-off";
        return null;
    }

    static String powerArmPath(String action){
        if(!"sleep".equals(action)&&!"restart".equals(action)&&!"shutdown".equals(action))return null;
        return "/api/controls/command/power-arm?id="+action+"&op=begin";
    }

    static String powerExecPath(String action,String lease){
        if((!"sleep".equals(action)&&!"restart".equals(action)&&!"shutdown".equals(action))
            ||lease==null||lease.trim().isEmpty())return null;
        return "/api/controls/command/power?id="+action+"&lease="+enc(lease.trim());
    }

    static String defaultDeviceCommandPath(String deviceId,String role){
        String r=validRole(role);
        return "/api/controls/command/default?id="+enc(deviceId)+"&op="+r;
    }

    static String powerPlanCommandPath(String planId){
        return "/api/controls/command/power-plan?id="+enc(planId);
    }

    static String validRole(String role){
        if("console".equals(role)||"media".equals(role)||"communications".equals(role))return role;
        return "all";
    }

    static List<ChoiceItem> audioDevices(JSONObject controlState,boolean input,JSONObject options){
        List<ChoiceItem> out=new ArrayList<ChoiceItem>();
        if(controlState==null||!"windows".equalsIgnoreCase(controlState.optString("platform","")))return out;
        JSONObject audio=controlState.optJSONObject("audio");
        if(audio==null||!audio.optBoolean("available",false))return out;
        JSONArray devices=audio.optJSONArray("devices");
        if(devices==null)return out;
        String dir=input?"input":"output";
        String role=validRole(options==null?"all":options.optString("role","all"));
        Map<String,String> labels=parseLabels(options==null?"":options.optString("labels",""));
        String chosenId=null;
        JSONObject defaults=audio.optJSONObject("defaults");
        if(defaults!=null&&!"all".equals(role)){
            int idx="console".equals(role)?0:"media".equals(role)?1:2;
            chosenId=defaults.optString(dir+":"+idx,"");
            if(chosenId.isEmpty())chosenId=null;
        }
        for(int i=0;i<devices.length()&&out.size()<12;i++){
            JSONObject d=devices.optJSONObject(i);
            if(d==null||!dir.equals(d.optString("direction","")))continue;
            String id=d.optString("id",""), name=ApiData.str(d,"name",id);
            if(id.isEmpty())continue;
            boolean sel=chosenId!=null?id.equals(chosenId):d.optBoolean("default",false);
            String label=labels.containsKey(name)?labels.get(name):name;
            out.add(new ChoiceItem(id,label,sel,defaultDeviceCommandPath(id,role),false,d.optBoolean("canControl",false)));
        }
        return out;
    }

    static List<ChoiceItem> powerPlans(JSONObject controlState){
        List<ChoiceItem> out=new ArrayList<ChoiceItem>();
        if(controlState==null)return out;
        JSONArray plans=controlState.optJSONArray("powerPlans");
        if(plans==null)return out;
        for(int i=0;i<plans.length()&&out.size()<8;i++){
            JSONObject p=plans.optJSONObject(i);
            if(p==null)continue;
            String id=p.optString("id",""), name=ApiData.str(p,"name",id);
            if(id.isEmpty())continue;
            boolean sel=p.optBoolean("active",false)||p.optBoolean("default",false)||"Active".equalsIgnoreCase(p.optString("state",""));
            out.add(new ChoiceItem(id,name,sel,powerPlanCommandPath(id),false,p.optBoolean("available",false)&&!controlState.optBoolean("hardwareLoading",false)));
        }
        return out;
    }

    static List<MonitorItem> monitors(JSONObject controlState,JSONObject options){
        List<MonitorItem> out=new ArrayList<MonitorItem>();
        if(controlState==null)return out;
        JSONArray mons=controlState.optJSONArray("monitors");
        if(mons==null)return out;
        String filter=options==null?"":options.optString("device","").trim();
        for(int i=0;i<mons.length()&&out.size()<4;i++){
            JSONObject m=mons.optJSONObject(i);
            if(m==null)continue;
            String id=m.optString("id",""), name=ApiData.str(m,"name",id);
            if(id.isEmpty())continue;
            if(!filter.isEmpty()&&!filter.equals(id))continue;
            int br=-1;boolean ok=false;
            if(!m.isNull("brightness")){
                double v=ApiData.num(m,"brightness");
                if(ApiData.finite(v)&&v>=0&&v<=100&&!controlState.optBoolean("hardwareLoading",false)){br=(int)Math.round(v);ok=true;}
            }
            out.add(new MonitorItem(id,cleanMonitorName(name),br,ok));
        }
        return out;
    }

    static ChoiceItem findChoice(List<ChoiceItem> items,String id){for(ChoiceItem item:items)if(item.id.equals(id))return item;return null;}
    static MonitorItem findMonitor(List<MonitorItem> items,String id){for(MonitorItem item:items)if(item.id.equals(id))return item;return null;}
    static String cleanMonitorName(String raw){
        if(raw==null)return "显示器";
        String s=raw.trim();
        if(s.startsWith("\\\\.\\"))s=s.substring(4);
        return s.isEmpty()?"显示器":s;
    }

    static boolean allowPower(JSONObject controlState){
        return controlState!=null&&controlState.optBoolean("allowPower",false);
    }

    static String powerActionLabel(String action){
        if("sleep".equals(action))return "睡眠";
        if("restart".equals(action))return "重启";
        if("shutdown".equals(action))return "关机";
        return action==null?"":action;
    }
}
