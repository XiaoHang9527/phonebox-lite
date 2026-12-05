package cn.duhang.phoneboxlite;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** PhoneBox 0.10.10 public configuration. No scripts or commands are interpreted. */
final class PanelLayout {
    final List<Page> pages=new ArrayList<Page>();
    String home="";
    final boolean moreRows;
    String theme="default", accent="#2dd4bf", navMode="dots", navSide="bottom", wallRev="", weekStart="monday";
    int wallDim=45;boolean eInk;
    int idleReturnSec=90,idleDimMin=0,rotationSec=15,minDwellSec=15,touchGraceSec=20;
    boolean rotationEnabled,nightEnabled;
    boolean finishToast=true,vibrate=true,finishSound=false;
    String nightStart="00:30",nightEnd="07:30";float nightBrightness=.02f;
    final List<String> rotationIds=new ArrayList<String>();
    boolean seconds=true, hour12=false, artTint=true, pixelShift=false;
    PanelWeather.Config weather=new PanelWeather.Config("",Double.NaN,Double.NaN,false,"",false);
    private PanelLayout(boolean moreRows){this.moreRows=moreRows;}
    static PanelLayout parse(JSONObject envelope){
        JSONObject c=envelope==null?null:envelope.optJSONObject("config");
        JSONObject display=ApiData.obj(c,"display");
        PanelLayout out=new PanelLayout(display.optBoolean("tabletRows"));
        if(c==null)return out;
        out.home=label(c,"homePage",label(display,"homePage",""));
        out.finishToast=display.optBoolean("finishToast",true);out.vibrate=display.optBoolean("vibrate",true);out.finishSound=display.optBoolean("finishSound",false);
        out.idleReturnSec=bound(display.optInt("idleReturnSec",90),0,86400);
        out.idleDimMin=bound(display.optInt("idleDimMin",0),0,1440);
        out.rotationEnabled=display.optBoolean("rotationEnabled",false);
        out.rotationSec=bound(display.optInt("rotationSec",15),5,3600);
        out.minDwellSec=bound(display.optInt("minDwellSec",15),0,3600);out.touchGraceSec=bound(display.optInt("touchGraceSec",20),0,3600);
        JSONArray selected=display.optJSONArray("rotationPages");
        if(selected!=null)for(int i=0;i<selected.length()&&out.rotationIds.size()<24;i++){String id=selected.optString(i,"");if(!id.isEmpty()&&!out.rotationIds.contains(id))out.rotationIds.add(id);}
        JSONObject night=ApiData.obj(c,"night");
        out.nightEnabled=night.optBoolean("enabled",false);out.nightStart=label(night,"start","00:30");out.nightEnd=label(night,"end","07:30");
        double nb=night.optDouble("brightness",.02);out.nightBrightness=(float)Math.min(1,Math.max(.02,Double.isNaN(nb)?.02:nb));
        out.theme=label(display,"theme","default");out.accent=label(display,"accent","#2dd4bf");
        out.navMode=label(display,"pageBar","dots");
        if(!out.navMode.matches("dots|bar|auto|hidden"))out.navMode="dots";
        out.navSide=label(display,"pageBarSide","bottom");
        if(!out.navSide.matches("left|right|bottom"))out.navSide="bottom";
        out.weekStart=label(display,"weekStart","monday");out.eInk=display.optBoolean("eInk",false);if(out.eInk){out.theme="white";out.accent="#444444";}
        out.wallRev=c.isNull("wallpaperRev")?"":c.optString("wallpaperRev","");
        out.wallDim=bound(ApiData.obj(display,"wallpaper").optInt("dim",45),0,90);
        out.seconds=display.optBoolean("showSeconds",true);out.hour12=display.optBoolean("hour12",false);
        out.artTint=display.optBoolean("artTint",true);out.pixelShift=display.optBoolean("pixelShift",false);
        out.weather=PanelWeather.Config.parse(c.optJSONObject("weather"));
        JSONArray input=c.optJSONArray("pages");
        if(input==null)return out;
        Style base=new Style(null,display.optJSONObject("appearance"));
        HashSet<String> seen=new HashSet<String>();
        for(int i=0;i<input.length()&&out.pages.size()<24;i++){
            JSONObject p=input.optJSONObject(i);
            if(p==null||!p.optBoolean("enabled",true))continue;
            JSONArray widgets=p.optJSONArray("widgets");
            if(widgets==null)continue;
            String id=label(p,"id","");
            if(id.length()==0||!seen.add(id))continue;
            Page page=new Page(id,label(p,"title",id),p.optBoolean("upright"),new Style(base,p.optJSONObject("appearance")));
            page.idleSec=p.isNull("idleSec")?-1:bound(p.optInt("idleSec",out.idleReturnSec),0,86400);
            for(int j=0;j<widgets.length()&&page.widgets.size()<72;j++){
                JSONObject w=widgets.optJSONObject(j);
                if(w!=null)page.widgets.add(new Widget(w,page.style));
            }
            out.pages.add(page);
        }
        return out;
    }
    List<String> rotationOrder(){
        List<String> ids=new ArrayList<String>();if(!rotationEnabled)return ids;
        if(rotationIds.isEmpty()){for(Page p:pages)ids.add(p.id);}
        else for(String id:rotationIds)for(Page p:pages)if(p.id.equals(id)){ids.add(id);break;}
        return ids;
    }
    Page page(String id){
        for(Page p:pages)if(p.id.equals(id))return p;
        for(Page p:pages)if(p.id.equals(home))return p;
        return pages.isEmpty()?null:pages.get(0);
    }
    static boolean widgetNeedsWeather(Widget w){
        if(w==null)return false;
        if("weather".equals(w.type)||"forecast".equals(w.type)||"sun".equals(w.type))return true;
        return "clock".equals(w.type)&&w.options.optBoolean("weather",true);
    }
    boolean needsWeather(){
        if(!weather.configured)return false;
        for(Page p:pages)for(Widget w:p.widgets)if(widgetNeedsWeather(w))return true;
        return false;
    }
    boolean needsAirQuality(){
        if(!weather.configured)return false;
        for(Page p:pages)for(Widget w:p.widgets)if("air".equals(w.type)||"airquality".equals(w.type))return true;
        return false;
    }
    static String label(JSONObject j,String key,String fallback){
        Object v=j==null?null:j.opt(key);
        if(!(v instanceof String))return fallback;
        String s=((String)v).trim();
        return s.length()>120?s.substring(0,120):s;
    }
    static int bound(int n,int lo,int hi){return Math.min(hi,Math.max(lo,n));}
    static final class Style {
        final String mode,font;
        final int scale,radius,gap,padding,pagePadding;
        final boolean border,shadow;
        Style(Style parent,JSONObject o){
            mode=label(o,"style",parent==null?"default":parent.mode);
            font=label(o,"font",parent==null?"default":parent.font);
            scale=number(o,"fontScale",parent==null?100:parent.scale,50,200);
            radius=number(o,"radius",parent==null?12:parent.radius,0,32);
            gap=number(o,"gap",parent==null?8:parent.gap,0,24);
            padding=number(o,"padding",parent==null?12:parent.padding,0,24);
            pagePadding=number(o,"pagePadding",parent==null?10:parent.pagePadding,0,32);
            border=o!=null?o.optBoolean("border",parent==null||parent.border):parent==null||parent.border;
            shadow=o!=null?o.optBoolean("shadow",parent!=null&&parent.shadow):parent!=null&&parent.shadow;
        }
        private static int number(JSONObject o,String key,int fallback,int lo,int hi){
            return bound(o==null?fallback:o.optInt(key,fallback),lo,hi);
        }
    }
    static final class Geometry {
        final int width,height,cols,rows,padX,padY,gap;
        Geometry(int width,int height,int cols,int rows,int padX,int padY,int gap) {
            this.width=Math.max(1,width);this.height=Math.max(1,height);this.cols=Math.max(1,cols);this.rows=Math.max(1,rows);
            this.padX=Math.min(Math.max(0,padX),this.width/4);this.padY=Math.min(Math.max(0,padY),this.height/4);
            this.gap=Math.max(0,Math.min(gap,Math.min((this.width-2*this.padX-this.cols)/Math.max(1,this.cols-1),(this.height-2*this.padY-this.rows)/Math.max(1,this.rows-1))));
        }
        int start(int n,boolean vertical){
            int p=vertical?padY:padX, count=vertical?rows:cols, size=vertical?height:width;
            return p+Math.round((size-2*p-(count-1)*gap)*(float)n/count)+n*gap;
        }
        int end(int n,boolean vertical){return start(n,vertical)-gap;}
    }
    static final class Rect {
        final int x,y,w,h;
        Rect(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;}
        static Rect upright(JSONObject o){
            if(o==null)return null;
            for(String k:new String[]{"x","y","w","h"})if(!(o.opt(k) instanceof Number))return null;
            int w=bound(o.optInt("w"),1,6),h=bound(o.optInt("h"),1,12);
            return new Rect(bound(o.optInt("x"),0,6-w),bound(o.optInt("y"),0,12-h),w,h);
        }
    }
    static final class Widget {
        final String id,type,title,metric,color,background,copy;
        final JSONObject options;
        final List<String> chartMetrics=new ArrayList<String>();
        final Rect landscape,upright;
        final boolean landscapeHidden;
        final Style style;
        Widget(JSONObject w,Style parent){
            id=label(w,"id","");
            type=label(w,"type","unknown");
            JSONObject opts=w.optJSONObject("options");
            options=opts==null?new JSONObject():opts;
            title=label(opts,"label",label(opts,"title",type));
            metric=label(opts,"metric","cpu");
            JSONArray keys=opts==null?null:opts.optJSONArray("metrics");
            if(keys!=null)for(int i=0;i<keys.length()&&chartMetrics.size()<4;i++){
                Object k=keys.opt(i);if(k instanceof String&&!chartMetrics.contains(k))chartMetrics.add((String)k);
            }
            if(chartMetrics.isEmpty())chartMetrics.add(metric);
            copy=label(opts,"text","");
            color=label(opts,"color","");
            background=label(opts,"background","");
            landscape=new Rect(bound(w.optInt("x"),0,12),bound(w.optInt("y"),0,18),
                bound(w.optInt("w",1),1,12),bound(w.optInt("h",1),1,18));
            upright=Rect.upright(w.optJSONObject("upright"));
            landscapeHidden=w.optBoolean("landscapeHidden");
            style=new Style(parent,w.optJSONObject("appearance"));
        }
    }
    static final class Place {
        final Widget widget;
        final Rect rect;
        Place(Widget widget,Rect rect){this.widget=widget;this.rect=rect;}
    }
    static final class Grid {
        final int cols,rows;
        final List<Place> items;
        Grid(int cols,int rows,List<Place> items){this.cols=cols;this.rows=rows;this.items=items;}
    }
    static final class Page {
        final String id,title;
        int idleSec=-1;
        final boolean explicitUpright;
        final Style style;
        final List<Widget> widgets=new ArrayList<Widget>();
        Page(String id,String title,boolean explicitUpright,Style style){
            this.id=id;this.title=title;this.explicitUpright=explicitUpright;this.style=style;
        }
        Grid grid(boolean portrait,int designRows,int portraitCols){
            List<Place> placed=new ArrayList<Place>();
            if(!portrait){
                for(Widget w:widgets){Rect r=w.landscape;
                    if(!w.landscapeHidden&&r.x<12&&r.y<designRows)
                        placed.add(new Place(w,new Rect(r.x,r.y,Math.min(r.w,12-r.x),Math.min(r.h,designRows-r.y))));
                }
                return new Grid(12,designRows,placed);
            }
            if(explicitUpright){
                for(Widget w:widgets)if(w.upright!=null)placed.add(new Place(w,w.upright));
                if(!placed.isEmpty())return new Grid(6,12,placed);
            }
            List<Widget> sorted=new ArrayList<Widget>(widgets);
            Collections.sort(sorted,new Comparator<Widget>(){
                public int compare(Widget a,Widget b){
                    return a.landscape.y!=b.landscape.y?a.landscape.y-b.landscape.y:a.landscape.x-b.landscape.x;
                }
            });
            int rows=12;
            boolean[][] occupied=new boolean[200][portraitCols];
            for(Widget w:sorted){
                Rect r=w.landscape;
                if(r.x>=12||r.y>=designRows)continue;
                int width=Math.min(r.w,portraitCols),height=(r.w*r.h+width-1)/width;
                search:for(int y=0;y+height<=occupied.length;y++)for(int x=0;x+width<=portraitCols;x++){
                    boolean free=true;
                    for(int row=y;row<y+height&&free;row++)
                        for(int col=x;col<x+width;col++)if(occupied[row][col]){free=false;break;}
                    if(!free)continue;
                    for(int row=y;row<y+height;row++)for(int col=x;col<x+width;col++)occupied[row][col]=true;
                    placed.add(new Place(w,new Rect(x,y,width,height)));
                    rows=Math.max(rows,y+height);
                    break search;
                }
            }
            return new Grid(portraitCols,rows,placed);
        }
    }
}
