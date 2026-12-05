package cn.duhang.phoneboxlite;

import android.content.SharedPreferences;
import org.json.*;

/** Persist only the public fields the native layout renderer uses; no authentication tokens, executable shortcut commands or live telemetry. */
final class PanelCache {
    static final String KEY="panel_layout_v1";
    static final int MAX=512*1024;
    static final class Entry {
        final JSONObject config;final long savedAt;
        Entry(JSONObject c,long t){config=c;savedAt=t;}
    }
    private static JSONObject subset(JSONObject in,String fields)throws Exception{
        JSONObject out=new JSONObject();
        if(in!=null)for(String k:fields.split(" "))if(in.has(k)&&!in.isNull(k)){
            Object v=in.get(k);
            if(v instanceof String){String x=(String)v;out.put(k,x.length()>512?x.substring(0,512):x);}
            else if(v instanceof Number||v instanceof Boolean)out.put(k,v);
            else if(v instanceof JSONArray){
                JSONArray a=(JSONArray)v,clean=new JSONArray();
                for(int i=0;i<a.length()&&i<72;i++){Object item=a.opt(i);
                    if(item instanceof String){String x=(String)item;clean.put(x.length()>512?x.substring(0,512):x);}
                    else if(item instanceof Number||item instanceof Boolean)clean.put(item);
                }out.put(k,clean);
            }
        }
        return out;
    }
    private static JSONObject style(JSONObject in)throws Exception{return subset(in,"style font fontScale radius gap padding pagePadding border shadow");}
    static JSONObject sanitize(JSONObject envelope)throws Exception{
        JSONObject input=envelope==null?null:envelope.optJSONObject("config");
        if(input==null)throw new IllegalArgumentException("missing config");
        JSONObject cfg=subset(input,"homePage wallpaperRev");
        JSONObject original=ApiData.obj(input,"display");
        JSONObject disp=subset(original,"theme accent pageBar pageBarSide eInk hour12 showSeconds weekStart tabletRows homePage idleReturnSec idleDimMin rotationEnabled rotationSec rotationPages touchGraceSec minDwellSec finishToast vibrate finishSound");
        disp.put("appearance",style(original.optJSONObject("appearance")));disp.put("wallpaper",subset(original.optJSONObject("wallpaper"),"dim"));
        cfg.put("display",disp);cfg.put("night",subset(input.optJSONObject("night"),"enabled start end brightness"));
        JSONArray pages=new JSONArray(),src=ApiData.arr(input,"pages");
        for(int i=0;i<src.length()&&pages.length()<24;i++){
            JSONObject p=src.optJSONObject(i);if(p==null||!p.optBoolean("enabled",true))continue;
            JSONObject page=subset(p,"id title enabled idleSec upright");page.put("appearance",style(p.optJSONObject("appearance")));
            JSONArray ws=new JSONArray(),originalWidgets=ApiData.arr(p,"widgets");
            for(int j=0;j<originalWidgets.length()&&ws.length()<72;j++){
                JSONObject w=originalWidgets.optJSONObject(j);if(w==null)continue;
                JSONObject widget=subset(w,"id type x y w h landscapeHidden");widget.put("upright",subset(w.optJSONObject("upright"),"x y w h"));widget.put("appearance",style(w.optJSONObject("appearance")));
                widget.put("options",subset(w.optJSONObject("options"),"label title metric metrics color background text align status providers date zone numbers seconds zones adapter id ids columns cover showLabel pageSize rotate rotateInterval limit provider"));
                ws.put(widget);
            }
            page.put("widgets",ws);pages.put(page);
        }
        cfg.put("pages",pages);
        JSONArray shortcuts=new JSONArray(),ss=ApiData.arr(input,"shortcuts");
        for(int i=0;i<ss.length()&&shortcuts.length()<60;i++){JSONObject x=ss.optJSONObject(i);if(x!=null)shortcuts.put(subset(x,"id label icon color iconSize toggle hold cycle iconRev iconUpload"));}
        cfg.put("shortcuts",shortcuts);
        return new JSONObject().put("version",envelope.optString("version","")).put("config",cfg);
    }
    static boolean save(SharedPreferences prefs,String pin,JSONObject envelope,long now){
        if(pin==null||pin.isEmpty())return false;
        try{
            JSONObject clean=sanitize(envelope);
            String s=new JSONObject().put("owner",pin).put("savedAt",now).put("envelope",clean).toString();
            if(s.length()>MAX)return false;
            prefs.edit().putString(KEY,s).apply();return true;
        }catch(Exception e){return false;}
    }
    static Entry load(SharedPreferences prefs,String pin){
        try{
            String s=prefs.getString(KEY,null);if(s==null||s.length()>MAX||pin==null)return null;
            JSONObject wrap=new JSONObject(s);
            if(!pin.equalsIgnoreCase(wrap.optString("owner","")))return null;
            JSONObject envelope=wrap.optJSONObject("envelope");if(envelope==null||envelope.optJSONObject("config")==null)return null;
            return new Entry(envelope,wrap.optLong("savedAt",0));
        }catch(Exception e){return null;}
    }
    static void clear(SharedPreferences prefs){prefs.edit().remove(KEY).apply();}
}
