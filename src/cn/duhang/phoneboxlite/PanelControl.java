package cn.duhang.phoneboxlite;

import java.net.URLEncoder;
import java.util.*;
import org.json.*;

final class PanelControl {
    static boolean audioWidget(String type){return "audio-mixer".equals(type)||"app-volume".equals(type)||"device-volume".equals(type)||"audio-meter".equals(type);}
    static final class Target {
        final String kind,id,name;final double level,peak;final boolean muted,canControl,active;
        Target(String kind,JSONObject x,boolean control){
            this.kind=kind;id=x.optString("id","");name=ApiData.str(x,"name",id);level=ApiData.num(x,"volume");peak=ApiData.num(x,"peak");
            muted=x.optBoolean("muted");active=x.optBoolean("active",true);canControl=control&&x.optBoolean("canControl",true)&&ApiData.finite(level)&&!x.isNull("muted");
        }
    }
    static List<Target> targets(JSONObject data,String mode,JSONObject options){
        List<Target> result=new ArrayList<Target>();JSONObject audio=ApiData.obj(data,"audio");if(!audio.optBoolean("available"))return result;
        if(mode.equals("audio-mixer")||mode.equals("app-volume")||mode.equals("all")){
            String filter=ApiData.str(options,"application","").toLowerCase(Locale.ROOT).trim();
            JSONArray a=ApiData.arr(audio,"sessions");for(int i=0;i<a.length()&&result.size()<30;i++){JSONObject x=a.optJSONObject(i);if(x==null||x.optString("id","").isEmpty())continue;
                if(!filter.isEmpty()&&!x.optString("name","").toLowerCase(Locale.ROOT).contains(filter)&&!x.optString("processName","").toLowerCase(Locale.ROOT).contains(filter))continue;
                result.add(new Target("session",x,true));}
        }
        if(mode.equals("device-volume")||mode.equals("audio-meter")||mode.equals("all")){
            String id=ApiData.str(options,"device","");JSONArray a=ApiData.arr(audio,"devices");
            for(int i=0;i<a.length()&&result.size()<40;i++){JSONObject x=a.optJSONObject(i);if(x==null||!x.optString("direction").equals("output")||x.optString("id","").isEmpty())continue;
                if(!id.isEmpty()&&!id.equals(x.optString("id")))continue;
                if(id.isEmpty()&&!mode.equals("all")&&!x.optBoolean("default"))continue;
                result.add(new Target("device",x,!mode.equals("audio-meter")));}
        }
        return result;
    }
    static Target find(JSONObject data,String kind,String id){
        for(Target t:targets(data,"all",null))if(kind.equals(t.kind)&&id.equals(t.id))return t;return null;
    }
    static String path(String kind,String id,Integer level,Boolean mute)throws Exception{
        if(!"session".equals(kind)&&!"device".equals(kind))return null;
        if(id==null||id.isEmpty()||id.length()>512||id.indexOf('\r')>=0||id.indexOf('\n')>=0||(level==null)==(mute==null))return null;
        if(level!=null&&(level<0||level>100))return null;
        return "/api/controls/command/"+kind+"?id="+URLEncoder.encode(id,"UTF-8").replace("+","%20")+(level!=null?"&value="+level:"&muted="+mute);
    }
    static double db(double peak){if(!ApiData.finite(peak)||peak<0)return Double.NaN;if(peak==0)return -60;return Math.max(-60,Math.min(0,20*Math.log10(peak)));}
    static JSONObject mediaPlayer(JSONObject controlState,JSONObject options){
        JSONArray list=ApiData.arr(controlState,"media");
        if(list.length()==0)return null;
        String wanted=ApiData.str(options,"player","");
        if(!wanted.isEmpty()){
            for(int i=0;i<list.length();i++){
                JSONObject p=list.optJSONObject(i);
                if(p!=null&&(wanted.equals(p.optString("id"))||wanted.equalsIgnoreCase(p.optString("name"))))return p;
            }
        }
        for(int i=0;i<list.length();i++){JSONObject p=list.optJSONObject(i);if(p!=null&&p.optBoolean("active"))return p;}
        return list.optJSONObject(0);
    }
    static String mediaModePath(String id,String op,int value)throws Exception{
        if(id==null||id.isEmpty()||id.length()>256||id.indexOf('\r')>=0||id.indexOf('\n')>=0)return null;
        if(!"shuffle".equals(op)&&!"repeat".equals(op))return null;
        if("shuffle".equals(op)&&(value<0||value>1))return null;
        if("repeat".equals(op)&&(value<0||value>2))return null;
        return "/api/controls/command/media?id="+URLEncoder.encode(id,"UTF-8").replace("+","%20")+"&op="+op+"&value="+value;
    }
    static List<JSONObject> sortedApps(JSONObject appsData,JSONObject options){
        List<JSONObject> out=new ArrayList<JSONObject>();
        JSONArray a=ApiData.arr(appsData,"apps");
        for(int i=0;i<a.length()&&out.size()<60;i++){
            JSONObject item=a.optJSONObject(i);
            if(item!=null&&!item.optString("id","").isEmpty())out.add(item);
        }
        final List<String> pinned=new ArrayList<String>();
        String raw=ApiData.str(options,"pinned","");
        if(!raw.isEmpty())for(String s:raw.split(",")){String t=s.trim().toLowerCase(Locale.ROOT);if(!t.isEmpty())pinned.add(t);}
        if(!pinned.isEmpty()){
            Collections.sort(out,new Comparator<JSONObject>(){public int compare(JSONObject x,JSONObject y){
                int ix=pinned.indexOf(x.optString("name","").toLowerCase(Locale.ROOT));
                int iy=pinned.indexOf(y.optString("name","").toLowerCase(Locale.ROOT));
                if(ix<0)ix=pinned.size();if(iy<0)iy=pinned.size();
                return ix-iy;
            }});
        }
        return out;
    }
}
