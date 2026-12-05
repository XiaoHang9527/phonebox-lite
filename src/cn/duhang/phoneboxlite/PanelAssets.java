package cn.duhang.phoneboxlite;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import org.json.JSONObject;
import java.util.HashMap;

/** Memory-limited images from the paired computer, keyed by its revision. */
final class PanelAssets {
    static final class Request {
        final String key,path; final int maxBytes,maxSide;
        Request(String key,String path,int maxBytes,int maxSide){this.key=key;this.path=path;this.maxBytes=maxBytes;this.maxSide=maxSide;}
    }
    static Request shortcut(JSONObject s){
        if(s==null)return null;String id=s.optString("id","");String rev=s.isNull("iconRev")?"":s.optString("iconRev","");
        if(id.isEmpty()||rev.isEmpty())return null;
        try{String e=AgentClient.enc(id);return new Request("shortcut:"+id+":"+rev,"/api/shortcuts/icon?id="+e+"&v="+AgentClient.enc(rev),512*1024,256);}
        catch(Exception ex){return null;}
    }
    static Request art(JSONObject m){
        String id=ApiData.str(m,"artId","");if(id.isEmpty()||m.optBoolean("phone"))return null;
        try{return new Request("art:"+id,"/api/art?id="+AgentClient.enc(id),2*1024*1024,512);}catch(Exception e){return null;}
    }
    static Request wallpaper(String rev){
        if(rev==null||rev.isEmpty())return null;
        try{return new Request("wallpaper:"+rev,"/api/wallpaper?v="+AgentClient.enc(rev),4*1024*1024,1152);}catch(Exception e){return null;}
    }
    private final LruCache<String,Bitmap> images=new LruCache<String,Bitmap>(10*1024*1024){
        @Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}
    };
    private final HashMap<String,Long> retry=new HashMap<String,Long>();
    synchronized Bitmap get(Request r){return r==null?null:images.get(r.key);}
    synchronized boolean needs(Request r,long now){return r!=null&&images.get(r.key)==null&&(!retry.containsKey(r.key)||retry.get(r.key)<=now);}
    synchronized void attempted(Request r,Bitmap b,long now){
        if(b!=null){images.put(r.key,b);retry.remove(r.key);}else{if(retry.size()>128)retry.clear();retry.put(r.key,now+60000);}
    }
    synchronized void clear(){images.evictAll();retry.clear();}
    static Bitmap fetch(AgentClient client,Request r)throws Exception{
        byte[] bytes=client.image(r.path,r.maxBytes);
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
        if(o.outWidth<=0||o.outHeight<=0||(long)o.outWidth*o.outHeight>80000000L)return null;
        int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>r.maxSide)sample*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=sample;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
        return BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
    }
}
