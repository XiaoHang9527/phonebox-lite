package cn.duhang.phoneboxlite;

import java.util.*;
import org.json.*;

/** Narrow command routing; no scripts or arbitrary URLs are taken from page widgets. */
final class PanelActions {
    private static final Set<String> DIRECT = new HashSet<String>(Arrays.asList(
        "terminal","explorer","vscode","browser","spotify","calc","settings","snip","taskmgr","mute"
    ));
    static boolean confirmShortcut(String id,boolean hold,boolean confirmAll,boolean cycle){
        return hold||confirmAll||cycle||!DIRECT.contains(id);
    }
    static JSONObject find(JSONArray a,String id){
        if(a==null||id==null||id.isEmpty())return null;
        for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item!=null&&id.equals(item.optString("id")))return item;}
        return null;
    }
    static List<JSONObject> selected(JSONArray a,PanelLayout.Widget widget) {
        List<JSONObject> out=new ArrayList<JSONObject>();HashSet<String> seen=new HashSet<String>();
        if(widget.type.equals("button")){JSONObject o=find(a,widget.options.optString("id"));if(o!=null)out.add(o);return out;}
        JSONArray ids=widget.options.optJSONArray("ids");
        if(ids!=null&&ids.length()>0){
            for(int i=0;i<ids.length()&&out.size()<60;i++){JSONObject o=find(a,ids.optString(i));if(o!=null&&seen.add(o.optString("id")))out.add(o);}
        }else if(a!=null)for(int i=0;i<a.length()&&out.size()<60;i++){
            JSONObject o=a.optJSONObject(i);if(o!=null&&!o.optString("id","").isEmpty()&&seen.add(o.optString("id")))out.add(o);
        }
        return out;
    }
    static String mediaPath(String op){
        if("prev".equals(op)||"next".equals(op)||"playpause".equals(op))return "/api/media/"+op;
        if("down".equals(op)||"up".equals(op)||"mute".equals(op))return "/api/volume?op="+op;
        return null;
    }
    static String mediaSeekPath(long ms){return PanelMediaProgress.seekPath(ms);}
    static String mediaLabel(String op){
        if("prev".equals(op))return "上一首";if("next".equals(op))return "下一首";if("playpause".equals(op))return "播放 / 暂停";
        if("down".equals(op))return "音量降低";if("up".equals(op))return "音量提高";if("mute".equals(op))return "静音切换";
        return "无效操作";
    }
}
