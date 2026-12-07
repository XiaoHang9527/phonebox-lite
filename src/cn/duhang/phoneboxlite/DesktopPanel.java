package cn.duhang.phoneboxlite;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.graphics.*;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.widget.TextView;
import android.widget.SeekBar;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.text.TextPaint;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** Full-screen native renderer. All dimensions derive from the actual viewport. */
final class DesktopPanel extends ViewGroup {
    final PanelLayout.Grid grid;
    final PanelLayout.Style style;
    final PanelLayout layout;
    final String pageId;
    final int bg,fg,accent,muted,card,line;
    private JSONObject state,quota,media,work,procs;
    private JSONArray shortcuts;
    private boolean online;
    private long lastDataRevision=-1,lastSkyMinute=Long.MIN_VALUE;
    private final PanelSky.MoonCache moonCache=new PanelSky.MoonCache();
    private int lastShiftStep=-1;
    private Bitmap lastWallBitmap,lastArtBitmap;
    private int lastArtTint;
    private final SimpleDateFormat fmt24H=new SimpleDateFormat("HH",Locale.US);
    private final SimpleDateFormat fmt12H=new SimpleDateFormat("h",Locale.US);
    private final SimpleDateFormat fmtMM=new SimpleDateFormat("mm",Locale.US);
    private final SimpleDateFormat fmtSS=new SimpleDateFormat("ss",Locale.US);
    private final SimpleDateFormat fmtAp=new SimpleDateFormat("a",Locale.US);
    private final SimpleDateFormat fmtDateCn=new SimpleDateFormat("MM月dd日  EEEE",Locale.SIMPLIFIED_CHINESE);
    private final SimpleDateFormat fmtMonthCn=new SimpleDateFormat("yyyy年 MM月",Locale.SIMPLIFIED_CHINESE);
    private final SimpleDateFormat fmtHM=new SimpleDateFormat("HH:mm",Locale.US);
    private final SimpleDateFormat fmtHMS=new SimpleDateFormat("HH:mm:ss",Locale.US);
    private final SimpleDateFormat fmtMonthDayHM=new SimpleDateFormat("MM-dd HH:mm",Locale.US);
    private final SimpleDateFormat fmtWorld24=new SimpleDateFormat("HH:mm",Locale.US);
    private final SimpleDateFormat fmtWorld12=new SimpleDateFormat("hh:mm",Locale.US);
    private final Date scratchDate=new Date();
    private final RectF scratchRect=new RectF();
    private final RectF scratchRect2=new RectF();
    private final RectF boundsScratch=new RectF();
    private final Path scratchPath=new Path();
    private final Path scratchPath2=new Path();
    // Keep wall-clock animation independent of network/data refresh and maintenance work.
    // Every tick re-aligns to a real wall-clock second rather than adding 1000 ms to its end.
    private final Runnable clockTicker=new Runnable(){public void run(){
        if(!isAttachedToWindow()||getWindowVisibility()!=VISIBLE)return;
        boolean hasClock=false;
        for(int i=0;i<getChildCount();i++){
            Tile tile=(Tile)getChildAt(i);
            if(PanelDisplayGuard.isClockWidget(tile.w.type)){
                hasClock=true;tile.invalidate();
            }
        }
        if(hasClock)postDelayed(this,PanelDisplayGuard.millisUntilNextSecond(System.currentTimeMillis()));
    }};

    private void restartClockTicker(){
        removeCallbacks(clockTicker);
        if(isAttachedToWindow()&&getWindowVisibility()==VISIBLE)post(clockTicker);
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();restartClockTicker();}
    @Override protected void onDetachedFromWindow(){removeCallbacks(clockTicker);super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);restartClockTicker();
    }
    DesktopPanel(Context c,String pageId,PanelLayout.Grid grid,PanelLayout.Style style,PanelLayout layout) {
        super(c);this.pageId=pageId==null?"":pageId;this.grid=grid;this.style=style;this.layout=layout;
        bg=themeBackground(layout.theme);fg=themeText(layout.theme);accent=color(layout.accent,0xff2dd4bf);
        boolean light=layout.theme.equals("white")||layout.theme.equals("light")||layout.theme.equals("paper");
        muted=light?0xff56616b:0xff969eaa;card=blend(bg,fg,0.047f);line=blend(bg,fg,0.10f);
        setBackgroundColor(bg);setClipChildren(true);setWillNotDraw(false);
        for(PanelLayout.Place p:grid.items)addView(new Tile(c,p.widget));
    }
    static int themeBackground(String t){
        if("amoled".equals(t))return 0xff000000;if("midnight".equals(t))return 0xff060a17;
        if("warm".equals(t))return 0xff160e0b;if("graphite".equals(t))return 0xff16181c;
        if("white".equals(t)||"light".equals(t)||"paper".equals(t))return 0xffeef1f5;return 0xff090c11;
    }
    static int themeText(String t){return ("white".equals(t)||"light".equals(t)||"paper".equals(t))?0xff26313d:0xffeef2f6;}
    static int color(String s,int fallback){try{if(s!=null&&s.matches("#[0-9a-fA-F]{6}"))return Color.parseColor(s);}catch(Exception e){}return fallback;}
    static int blend(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
    private float scale(int w,int h){return Math.max(.1f,Math.min(w/(grid.cols==6?360f:780f),h/(grid.cols==6?720f:334f)));}
    private PanelLayout.Geometry geometry(int w,int h){
        float s=scale(w,h);int p=Math.round(style.pagePadding*s);
        return new PanelLayout.Geometry(w,h,grid.cols,grid.rows,p,p,Math.round(style.gap*s));
    }
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);
        if(MeasureSpec.getMode(hs)==MeasureSpec.UNSPECIFIED)h=Math.round(w*.44f);
        setMeasuredDimension(w,h);PanelLayout.Geometry g=geometry(w,h);
        for(int i=0;i<getChildCount();i++){
            PanelLayout.Rect r=grid.items.get(i).rect;
            int cw=Math.max(1,g.end(r.x+r.w,false)-g.start(r.x,false)),ch=Math.max(1,g.end(r.y+r.h,true)-g.start(r.y,true));
            Tile t=(Tile)getChildAt(i);t.unit=scale(w,h);
            t.measure(MeasureSpec.makeMeasureSpec(cw,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(ch,MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        PanelLayout.Geometry g=geometry(r-l,b-t);
        for(int i=0;i<getChildCount();i++){
            PanelLayout.Rect rect=grid.items.get(i).rect;View v=getChildAt(i);int x=g.start(rect.x,false),y=g.start(rect.y,true);
            v.layout(x,y,x+v.getMeasuredWidth(),y+v.getMeasuredHeight());
        }
    }
    void update(JSONObject state,JSONObject quota,JSONObject media,JSONObject work,JSONObject procs,JSONArray shortcuts,boolean online,long dataRevision){
        boolean newState=this.state!=state;
        boolean dataChanged=newState||dataRevision!=lastDataRevision||this.online!=online||this.quota!=quota||this.media!=media||this.work!=work||this.procs!=procs||this.shortcuts!=shortcuts;
        this.state=state;this.quota=quota;this.media=media;this.work=work;this.procs=procs;this.shortcuts=shortcuts;this.online=online;
        lastDataRevision=dataRevision;
        if(layout.pixelShift){
            long elapsed=android.os.SystemClock.elapsedRealtime();
            int step=PanelDisplayGuard.shiftStep(elapsed);
            if(step!=lastShiftStep){
                lastShiftStep=step;
                float dp=getResources().getDisplayMetrics().density;
                setTranslationX((PanelDisplayGuard.shiftX(elapsed)-1)*dp);
                setTranslationY((PanelDisplayGuard.shiftY(elapsed)-1)*dp);
            }
        }else if(lastShiftStep!=-1){
            lastShiftStep=-1;setTranslationX(0);setTranslationY(0);
        }
        MainActivity ma=(MainActivity)getContext();
        boolean mediaPlaying=ma.mediaProgress().isPlaying();
        boolean pomoRunning=ma.anyPomodoroRunning();
        boolean timerRunning=ma.anyQuickTimerRunning();
        boolean swRunning=ma.anyStopwatchRunning();
        long skyMinute=System.currentTimeMillis()/60000L;boolean skyChanged=skyMinute!=lastSkyMinute;lastSkyMinute=skyMinute;
        for(int i=0;i<getChildCount();i++){
            Tile v=(Tile)getChildAt(i);
            if(dataChanged){
                if(newState&&state!=null)v.sampleState();
                v.configureControls();
                v.invalidate();
            }else if((skyChanged&&(v.w.type.equals("sun")||v.w.type.equals("moon")))||(!PanelDisplayGuard.isClockWidget(v.w.type)&&PanelDisplayGuard.needsSecondTick(v.w.type,mediaPlaying,pomoRunning,timerRunning,swRunning))){
                if("timer".equals(v.w.type)||"stopwatch".equals(v.w.type))v.configureControls();
                v.invalidate();
            }
        }
        Bitmap wall=asset(PanelAssets.wallpaper(layout.wallRev));
        if(wall!=lastWallBitmap){lastWallBitmap=wall;invalidate();}
    }
    private int artTintColor(Bitmap art){
        if(!layout.artTint||layout.eInk||art==null)return 0;
        if(art==lastArtBitmap)return lastArtTint;
        int w=art.getWidth(), h=art.getHeight();
        if(w<2||h<2){lastArtBitmap=art;lastArtTint=0;return 0;}
        int[] samples=new int[64];
        int k=0;
        for(int y=0;y<8;y++){
            int py=Math.min(h-1,(y*h)/8+h/16);
            for(int x=0;x<8;x++){
                int px=Math.min(w-1,(x*w)/8+w/16);
                samples[k++]=art.getPixel(px,py);
            }
        }
        lastArtBitmap=art;
        lastArtTint=PanelDisplayGuard.extractTint(samples);
        return lastArtTint;
    }
    private final Paint assetPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private long batteryAt=-60000;private Intent batteryStatus;
    private Bitmap asset(PanelAssets.Request r){return ((MainActivity)getContext()).panelBitmap(r);}
    private Intent battery(){
        long t=android.os.SystemClock.elapsedRealtime();
        if(t-batteryAt>=30000){batteryAt=t;try{batteryStatus=getContext().registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));}catch(Exception e){}}
        return batteryStatus;
    }
    void coverBitmap(Canvas c,Bitmap b,RectF dst,Paint p,boolean cover){
        WidgetCanvasDraw.coverBitmap(c,b,dst,scratchRect2,p,cover);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);Bitmap wall=asset(PanelAssets.wallpaper(layout.wallRev));
        if(wall!=null){
            scratchRect.set(0,0,getWidth(),getHeight());
            coverBitmap(c,wall,scratchRect,assetPaint,true);
            c.drawColor(Color.argb(Math.round(layout.wallDim*2.55f),0,0,0));
        }
    }
    private JSONObject pc(){return ApiData.obj(state,"pc");}
    private JSONObject gpu(){JSONObject g=ApiData.obj(pc(),"gpu");if(g.length()==0){JSONObject n=ApiData.arr(pc(),"gpus").optJSONObject(0);if(n!=null)g=n;}return g;}
    private static String label(String k){
        if(k.equals("cpu"))return "CPU";if(k.equals("gpu"))return "GPU";if(k.equals("ram"))return "RAM";if(k.equals("swap"))return "Swap";
        if(k.equals("net")||k.equals("down"))return "下载";if(k.equals("up"))return "上传";if(k.equals("ping"))return "延迟";
        if(k.equals("vram"))return "VRAM";if(k.equals("cputemp"))return "CPU 温度";if(k.equals("gputemp"))return "GPU 温度";
        if(k.equals("hotspot"))return "GPU 热点";if(k.equals("gpupower"))return "GPU 功耗";if(k.equals("cpupower"))return "CPU 功耗";
        if(k.equals("gpuclock"))return "GPU 频率";return k;}
    private int metricColor(String k){
        if(k.equals("cpu"))return accent;if(k.equals("gpu"))return 0xff84cc16;if(k.equals("ram")||k.equals("vram"))return 0xffa78bfa;
        if(k.equals("swap"))return 0xfff472b6;if(k.equals("down")||k.equals("net"))return 0xfff59e0b;if(k.equals("up"))return 0xff60a5fa;
        if(k.endsWith("temp"))return 0xfffb7185;return 0xff38bdf8;
    }
    private double sample(String k){JSONObject p=pc(),g=gpu();
        if(k.equals("gpu"))return ApiData.num(g,"util");
        if(k.equals("ram"))return ApiData.ratio(ApiData.num(p,"ramUsedGb"),ApiData.num(p,"ramTotalGb"));
        if(k.equals("swap"))return ApiData.ratio(ApiData.num(p,"swapUsedGb"),ApiData.num(p,"swapTotalGb"));
        if(k.equals("vram"))return ApiData.ratio(ApiData.num(g,"vramUsed"),ApiData.num(g,"vramTotal"));
        if(k.equals("net")||k.equals("down"))return ApiData.num(p,"netDownBps");if(k.equals("up"))return ApiData.num(p,"netUpBps");
        if(k.equals("ping"))return ApiData.num(ApiData.obj(state,"ping"),"ms");
        if(k.equals("cputemp"))return ApiData.num(p,"cpuTemp");if(k.equals("gputemp"))return ApiData.num(g,"temp");if(k.equals("hotspot"))return ApiData.num(g,"hotSpot");
        if(k.equals("cpupower"))return ApiData.num(p,"cpuPower");if(k.equals("gpupower"))return ApiData.num(g,"power");if(k.equals("gpuclock"))return ApiData.num(g,"clock");
        return k.equals("cpu")?ApiData.num(p,"cpu"):Double.NaN;
    }
    private String value(String k){
        double n=sample(k);if(k.equals("net")||k.equals("down")||k.equals("up"))return ApiData.rate(n);
        if(k.equals("ping"))return ApiData.ms(n);if(k.endsWith("temp")||k.equals("hotspot"))return ApiData.degree(n);
        if(k.endsWith("power"))return ApiData.finite(n)?Math.round(n)+" W":"—";
        if(k.equals("gpuclock"))return ApiData.finite(n)?Math.round(n)+" MHz":"—";return ApiData.pct(n);
    }
    private static boolean percent(String k){return k.equals("cpu")||k.equals("gpu")||k.equals("ram")||k.equals("swap")||k.equals("vram");}
    private static float fraction(double n){return ApiData.finite(n)?(float)Math.max(0,Math.min(1,n/100)):0;}
    private final class Tile extends ViewGroup {
        final PanelLayout.Widget w;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final double[][] history;
        final long[] historyTimes=new long[46];
        AudioMixerView mixer;
        final MainActivity controller;
        float unit=1, contentW, contentH, fontScale;
        int n;
        Canvas canvas;
        final List<ActionCell> buttons=new ArrayList<ActionCell>();
        SeekBar slider;
        boolean sliderDragging,sliderCancelled;
        boolean mediaScrubbing;
        double mediaScrubMs;
        String controlSignature="";
        private LinearGradient cachedShader;
        private String cachedShaderKey="";
        Tile(Context ctx,final PanelLayout.Widget w){
            super(ctx);this.w=w;
            controller=(MainActivity)ctx;
            history=new double[w.type.equals("chart")?w.chartMetrics.size():1][46];
            setWillNotDraw(false);setClipChildren(true);
            setContentDescription(w.title);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            if(w.type.equals("stat")||w.type.equals("gauge")||w.type.equals("chart")){
                setOnClickListener(new OnClickListener(){public void onClick(View v){controller.showMetricHistory(w.type.equals("chart")?w.chartMetrics.get(0):w.metric);}});
                setContentDescription(w.title+"，点按查看历史");
            }else if(w.type.equals("weather")||w.type.equals("forecast")||w.type.equals("sun")){
                setOnClickListener(new OnClickListener(){public void onClick(View v){controller.refreshWeather(true);}});
                setContentDescription(w.title+"，点按刷新天气");
            }else if(PanelDiagnostics.airWidget(w.type)){
                setOnClickListener(new OnClickListener(){public void onClick(View v){controller.refreshAirQuality(true);}});
                setContentDescription(w.title+"，点按刷新空气质量");
            }else if(PanelDiagnostics.stocksWidget(w.type)){
                setOnClickListener(new OnClickListener(){public void onClick(View v){controller.refreshStocks(true);}});
                setContentDescription(w.title+"，点按刷新股票行情");
            }
        }
        String widgetKey(){return pageId+"/"+(w.id.isEmpty()?w.type:w.id);}
        boolean isShortcut(){return w.type.equals("shortcuts")||w.type.equals("button");}
        boolean isPageButtons(){return w.type.equals("pagebuttons");}
        boolean isRefresh(){return w.type.equals("quotas")||w.type.equals("codexbar")||w.type.equals("sessions");}
        class ActionCell extends TextView {
            final String key,label,kind;final int tint;boolean painted,lastActive,lastEnabled;JSONObject iconData;
            ActionCell(String key,String label,String kind,int tint){
                super(Tile.this.getContext());this.key=key;this.label=label;this.kind=kind;this.tint=tint;
                setText(label);setTextColor(fg);setTypeface(Typeface.DEFAULT,Typeface.BOLD);
                setGravity(Gravity.CENTER);setMaxLines(2);setEllipsize(TextUtils.TruncateAt.END);
                setPadding(3,0,3,0);setClickable(true);setFocusable(true);
                setContentDescription(label);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            }
            final Paint iconPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            @Override protected void onDraw(Canvas c){
                if(kind.equals("media")&&w.type.equals("media")){drawMediaIcon(c);return;}
                if(kind.equals("pomodoro")||kind.equals("timer_btn")||kind.equals("sw_btn")){drawTimerControlIcon(c);return;}
                if(kind.equals("check")){drawCheckRow(c);return;}
                if(!kind.equals("shortcut")||iconData==null){super.onDraw(c);return;}
                float W=getWidth(),H=getHeight();if(W<4||H<4)return;
                boolean big=w.type.equals("button"),show=!big||w.options.optBoolean("showLabel",true);
                Bitmap b=asset(PanelAssets.shortcut(iconData));
                boolean cover=big&&w.options.optBoolean("cover",false)&&iconData.optBoolean("iconUpload")&&b!=null;
                float f=iconData.optString("iconSize","").equals("max")?.70f:iconData.optString("iconSize","").equals("l")?.52f:.40f;
                float iconSide=Math.min(W*.75f,H*f);float cy=show?H*.36f:H*.5f;
                if(cover){scratchRect.set(0,0,W,H);coverBitmap(c,b,scratchRect,iconPaint,true);if(show)c.drawRect(0,H*.66f,W,H,shade(iconPaint,0xaa000000));}
                else if(b!=null){scratchRect.set(W/2-iconSide/2,cy-iconSide/2,W/2+iconSide/2,cy+iconSide/2);coverBitmap(c,b,scratchRect,iconPaint,false);}
                else{
                    String glyph=ApiData.str(iconData,"icon","");if(glyph.isEmpty())glyph=label.isEmpty()?"?":label.substring(0,1);
                    iconPaint.setTypeface(Typeface.DEFAULT);iconPaint.setTextAlign(Paint.Align.CENTER);iconPaint.setColor(fg);iconPaint.setTextSize(iconSide*.86f);
                    c.drawText(glyph,W/2,cy-(iconPaint.ascent()+iconPaint.descent())/2,iconPaint);
                }
                if(show){
                    iconPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF,Typeface.BOLD));iconPaint.setColor(cover?Color.WHITE:fg);iconPaint.setTextAlign(Paint.Align.CENTER);
                    float size=Math.max(9,Math.min(16*unit,H*.22f)*w.style.scale/100f);iconPaint.setTextSize(size);
                    float measured=iconPaint.measureText(label);if(measured>W-8)iconPaint.setTextSize(size*(W-8)/Math.max(1,measured));
                    c.drawText(label,W/2,H*.79f-(iconPaint.ascent()+iconPaint.descent())/2,iconPaint);
                }
            }
            void drawMediaIcon(Canvas c){
                PanelMediaProgress mp=controller.mediaProgress();
                boolean playing=mp.isPresent()?mp.isPlaying():ApiData.obj(media!=null?media:state,"media").optBoolean("playing");
                boolean muted=ApiData.obj(state,"audio").optBoolean("muted");
                WidgetCanvasDraw.drawMediaButtonIcon(c,iconPaint,scratchPath,scratchRect,key,playing,muted,getWidth()/2f,getHeight()/2f,Math.min(getWidth(),getHeight())*.38f,fg,bg);
            }
            void drawTimerControlIcon(Canvas c){
                boolean running=false;
                if(kind.equals("pomodoro")){PanelPomodoro.TimerState st=controller.pomodoroState(w.options);running=st!=null&&st.running();}
                else if(kind.equals("timer_btn")){PanelDeskTools.QuickTimer qt=controller.quickTimer(widgetKey(),w.title);running=qt!=null&&qt.running();}
                else if(kind.equals("sw_btn")){PanelDeskTools.StopwatchState sw=controller.stopwatch(widgetKey());running=sw!=null&&sw.running();}
                WidgetCanvasDraw.drawTimerControlIcon(c,iconPaint,scratchPath,scratchRect,key,running,getWidth()/2f,getHeight()/2f,Math.min(getWidth(),getHeight())*.37f,fg);
            }
            void drawCheckRow(Canvas c){
                float W=getWidth(),H=getHeight();if(W<8||H<8)return;
                float box=Math.min(H*.56f,20*unit), left=8*unit, cy=H/2f;
                Paint m=iconPaint;
                scratchRect.set(left,cy-box/2,left+box,cy+box/2);
                if(lastActive){
                    m.setStyle(Paint.Style.FILL);m.setColor(accent);
                    c.drawRoundRect(scratchRect,box*.24f,box*.24f,m);
                    m.setStyle(Paint.Style.STROKE);m.setColor(0xff071711);m.setStrokeWidth(Math.max(1.8f,box*.14f));m.setStrokeCap(Paint.Cap.ROUND);
                    c.drawLine(left+box*.22f,cy+box*.02f,left+box*.44f,cy+box*.26f,m);
                    c.drawLine(left+box*.44f,cy+box*.26f,left+box*.80f,cy-box*.22f,m);
                }else{
                    m.setStyle(Paint.Style.STROKE);m.setColor(muted);m.setStrokeWidth(Math.max(1.2f,unit));
                    c.drawRoundRect(scratchRect,box*.24f,box*.24f,m);
                }
                m.setStyle(Paint.Style.FILL);
                float tx=left+box+8*unit, avail=Math.max(1,W-tx-6*unit);
                mediaPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF,Typeface.NORMAL));
                mediaPaint.setTextSize(Math.max(10,Math.min(15*unit,H*.48f)));
                mediaPaint.setColor(lastActive?muted:fg);
                mediaPaint.setStrikeThruText(lastActive);
                String line=TextUtils.ellipsize(label,mediaPaint,avail,TextUtils.TruncateAt.END).toString();
                c.drawText(line,tx,cy-(mediaPaint.ascent()+mediaPaint.descent())/2f,mediaPaint);
                mediaPaint.setStrikeThruText(false);
            }
            Paint shade(Paint p,int color){p.setColor(color);return p;}
            void paint(boolean active,boolean enabled){
                boolean dynamic=kind.equals("pomodoro")||kind.equals("timer_btn")||kind.equals("sw_btn")||kind.equals("check");
                if(painted&&active==lastActive&&enabled==lastEnabled&&!dynamic)return;painted=true;lastActive=active;lastEnabled=enabled;
                if(kind.equals("media")&&w.type.equals("media")){
                    StateListDrawable m=new StateListDrawable();int base=key.equals("playpause")?fg:(key.equals("up")||key.equals("down"))?blend(card,fg,.14f):active?blend(card,accent,.18f):Color.TRANSPARENT;
                    m.addState(new int[]{android.R.attr.state_pressed},mediaShape(blend(card,fg,.2f)));m.addState(new int[]{},mediaShape(base));setBackground(m);setEnabled(enabled);setAlpha(enabled?1f:.4f);invalidate();return;
                }
                if(kind.equals("pomodoro")||kind.equals("timer_btn")||kind.equals("sw_btn")){
                    StateListDrawable m=new StateListDrawable();
                    int phaseTint=tint;
                    if(kind.equals("pomodoro")){
                        PanelPomodoro.TimerState st=controller.pomodoroState(w.options);
                        phaseTint=st!=null&&PanelPomodoro.KIND_LONG.equals(st.current().kind)?0xff38bdf8:st!=null&&PanelPomodoro.KIND_BREAK.equals(st.current().kind)?0xff22c55e:accent;
                    }
                    int base=key.equals("toggle")?phaseTint:blend(card,fg,.14f);
                    m.addState(new int[]{android.R.attr.state_pressed},mediaShape(blend(base,fg,.25f)));
                    m.addState(new int[]{},mediaShape(base));setBackground(m);setEnabled(true);setAlpha(1f);invalidate();return;
                }
                if(kind.equals("check")){
                    StateListDrawable d=new StateListDrawable();
                    d.addState(new int[]{android.R.attr.state_pressed},shape(blend(card,accent,.20f),accent));
                    d.addState(new int[]{},shape(active?blend(card,accent,.08f):blend(card,fg,.04f),Color.TRANSPARENT));
                    setBackground(d);setEnabled(true);setAlpha(1f);invalidate();return;
                }
                int base=blend(card,layout.eInk?fg:tint,active?.38f:.16f);
                StateListDrawable d=new StateListDrawable();
                d.addState(new int[]{android.R.attr.state_pressed},shape(blend(card,tint,.48f),tint));
                d.addState(new int[]{},shape(base,active?tint:line));
                setBackground(d);setEnabled(enabled);setAlpha(enabled?1f:.45f);
            }
            GradientDrawable mediaShape(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setShape(GradientDrawable.OVAL);return d;}
            GradientDrawable shape(int background,int rim){
                GradientDrawable d=new GradientDrawable();d.setColor(background);
                d.setCornerRadius(Math.max(2,unit*Math.min(w.style.radius,11)));d.setStroke(Math.max(1,Math.round(unit*.7f)),rim);return d;
            }
        }
        void addAction(String key,String label,String kind,int color,OnClickListener listener){
            ActionCell v=new ActionCell(key,label,kind,color);v.setOnClickListener(listener);if(w.style.shadow)v.setElevation(unit*2);buttons.add(v);addView(v);
        }
        private List<PanelDeckControls.MonitorItem> paintMonitors=Collections.emptyList();
        void configureControls(){
            List<JSONObject> selected=isShortcut()?PanelActions.selected(shortcuts,w):Collections.<JSONObject>emptyList();
            List<JSONObject> appList=w.type.equals("apps")?PanelControl.sortedApps(controller.appsData(),w.options):Collections.<JSONObject>emptyList();
            List<String> checkItems=w.type.equals("checklist")?PanelDeskTools.parseLines(w.options,"items"):Collections.<String>emptyList();
            List<PanelDeckControls.ChoiceItem> deckChoices=(w.type.equals("audio-outputs")||w.type.equals("audio-inputs"))
                ?PanelDeckControls.audioDevices(controller.audioState(),w.type.equals("audio-inputs"),w.options)
                :w.type.equals("power-plans")?PanelDeckControls.powerPlans(controller.audioState())
                :Collections.<PanelDeckControls.ChoiceItem>emptyList();
            List<PanelDeckControls.MonitorItem> monItems=w.type.equals("brightness")
                ?PanelDeckControls.monitors(controller.audioState(),w.options)
                :Collections.<PanelDeckControls.MonitorItem>emptyList();
            paintMonitors=monItems;
            String sig=w.type;
            if(isShortcut())for(JSONObject o:selected)sig+="|"+o.toString();
            else if(w.type.equals("apps")){for(int i=0;i<Math.min(16,appList.size());i++)sig+="|"+appList.get(i).optString("id");}
            else if(w.type.equals("checklist")){for(String it:checkItems)sig+="|"+it;}
            else if(w.type.equals("timer")){PanelDeskTools.QuickTimer qt=controller.quickTimer(widgetKey(),w.title);sig+="|"+(qt!=null&&qt.active()?"run":"pre");}
            else if(w.type.equals("stopwatch")){PanelDeskTools.StopwatchState sw=controller.stopwatch(widgetKey());sig+="|"+(sw!=null&&sw.running()?"run":"idle");}
            else if(w.type.equals("audio-outputs")||w.type.equals("audio-inputs")||w.type.equals("power-plans")){
                for(PanelDeckControls.ChoiceItem ci:deckChoices)sig+="|"+ci.id+":"+ci.label+":"+ci.actionPath;
            }else if(w.type.equals("brightness")){
                for(PanelDeckControls.MonitorItem mi:monItems)sig+="|"+mi.id+":"+mi.controllable;
            }
            if(!sig.equals(controlSignature)){
                controlSignature=sig;removeAllViews();buttons.clear();slider=null;mixer=null;
                if(isShortcut()){
                    for(final JSONObject item:selected){
                        final String id=item.optString("id");String label=ApiData.str(item,"label",id);
                        addAction(id,label,"shortcut",color(item.optString("color"),accent),new OnClickListener(){public void onClick(View v){controller.dashboardShortcut(id,false);}});
                        buttons.get(buttons.size()-1).iconData=item;
                        if(item.optBoolean("hold")){
                            ActionCell v=buttons.get(buttons.size()-1);v.setOnLongClickListener(new OnLongClickListener(){public boolean onLongClick(View v){controller.dashboardShortcut(id,true);return true;}});
                            v.setContentDescription(label+"，支持长按");
                        }
                    }
                }else if(PanelControl.audioWidget(w.type)){
                    mixer=new AudioMixerView(controller,w.type,w.options,fg,muted,accent,blend(card,fg,.04f));addView(mixer);
                }else if(w.type.equals("media")||w.type.equals("volume")){
                    String[] ops=w.type.equals("media")?new String[]{"prev","playpause","next","mute","down","up"}:new String[]{"down","mute","up"};
                    String[] labels=w.type.equals("media")?new String[]{"上一首","播放 / 暂停","下一首","静音","音量降低","音量提高"}:new String[]{"−","静音","+"};
                    for(int i=0;i<ops.length;i++){final String op=ops[i];addAction(op,labels[i],"media",accent,new OnClickListener(){public void onClick(View v){controller.dashboardMedia(op);}});}
                    if(w.type.equals("volume")){
                        slider=new SeekBar(getContext());slider.setMax(100);slider.setPadding(0,0,0,0);
                        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
                        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));slider.setContentDescription("电脑音量");slider.setOnTouchListener(new View.OnTouchListener(){public boolean onTouch(View v,android.view.MotionEvent e){if(e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN)sliderCancelled=false;else if(e.getActionMasked()==android.view.MotionEvent.ACTION_CANCEL)sliderCancelled=true;return false;}});
                        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                            public void onStartTrackingTouch(SeekBar b){sliderDragging=true;controller.setVolumeGesture(true);}
                            public void onStopTrackingTouch(SeekBar b){sliderDragging=false;controller.setVolumeGesture(false);if(!sliderCancelled)controller.dashboardVolumeLevel(b.getProgress());}
                            public void onProgressChanged(SeekBar b,int value,boolean user){if(user&&!sliderDragging)controller.dashboardVolumeLevel(value);if(user)invalidate();}
                        });addView(slider);
                    }
                }else if(isPageButtons()){
                    JSONArray ids=w.options.optJSONArray("ids");
                    for(final PanelLayout.Page page:layout.pages){
                        boolean allowed=ids==null||ids.length()==0;if(ids!=null)for(int j=0;j<ids.length();j++)if(page.id.equals(ids.optString(j)))allowed=true;
                        if(!allowed)continue;
                        addAction(page.id,page.title,"page",accent,new OnClickListener(){public void onClick(View v){controller.openDashboardPage(page.id);}});
                    }
                }else if(isRefresh()){
                    addAction("details","详情","refresh",accent,new OnClickListener(){public void onClick(View v){controller.showAiDetails();}});
                    addAction("refresh","刷新","refresh",accent,new OnClickListener(){public void onClick(View v){controller.dashboardRefreshAi();}});
                }else if(w.type.equals("pomodoro")){
                    addAction("reset","重置","pomodoro",accent,new OnClickListener(){public void onClick(View v){controller.pomodoroAction(w.options,"reset");}});
                    addAction("toggle","开始 / 暂停","pomodoro",accent,new OnClickListener(){public void onClick(View v){controller.pomodoroAction(w.options,"toggle");}});
                    addAction("skip","跳过","pomodoro",accent,new OnClickListener(){public void onClick(View v){controller.pomodoroAction(w.options,"skip");}});
                }else if(w.type.equals("timer")){
                    PanelDeskTools.QuickTimer qt=controller.quickTimer(widgetKey(),w.title);
                    int tc=color(w.color,0xfff59e0b);
                    if(qt!=null&&qt.active()){
                        addAction("clear","清除","timer_btn",tc,new OnClickListener(){public void onClick(View v){controller.quickTimerAction(widgetKey(),w.title,"clear",0);}});
                        addAction("toggle","开始 / 暂停","timer_btn",tc,new OnClickListener(){public void onClick(View v){controller.quickTimerAction(widgetKey(),w.title,"toggle",0);}});
                    }else{
                        for(final Double min:PanelDeskTools.parsePresets(w.options)){
                            addAction("p"+min,PanelDeskTools.formatPresetLabel(min),"preset",tc,new OnClickListener(){public void onClick(View v){controller.quickTimerAction(widgetKey(),w.title,"start",min);}});
                        }
                    }
                }else if(w.type.equals("stopwatch")){
                    PanelDeskTools.StopwatchState sw=controller.stopwatch(widgetKey());
                    boolean running=sw!=null&&sw.running();
                    addAction(running?"lap":"reset",running?"计次":"重置","sw_btn",accent,new OnClickListener(){public void onClick(View v){controller.stopwatchAction(widgetKey(),"lap");}});
                    addAction("toggle","开始 / 暂停","sw_btn",accent,new OnClickListener(){public void onClick(View v){controller.stopwatchAction(widgetKey(),"toggle");}});
                }else if(w.type.equals("counter")){
                    int cc=color(w.color,accent);
                    addAction("dec","−","counter",cc,new OnClickListener(){public void onClick(View v){controller.counterAction(widgetKey(),w.options,-1);}});
                    addAction("rst","重置","counter",muted,new OnClickListener(){public void onClick(View v){controller.counterAction(widgetKey(),w.options,0);}});
                    addAction("inc","+","counter",cc,new OnClickListener(){public void onClick(View v){controller.counterAction(widgetKey(),w.options,1);}});
                }else if(w.type.equals("checklist")){
                    for(int i=0;i<Math.min(10,checkItems.size());i++){
                        final int idx=i;
                        addAction("c"+i,checkItems.get(i),"check",accent,new OnClickListener(){public void onClick(View v){controller.checklistToggle(widgetKey(),w.options,idx);}});
                    }
                }else if(w.type.equals("apps")){
                    final boolean confirm=w.options.optBoolean("confirm",true);
                    for(int i=0;i<Math.min(16,appList.size());i++){
                        final JSONObject item=appList.get(i);
                        final String id=item.optString("id"), name=ApiData.str(item,"name",id);
                        addAction(id,name,"app",accent,new OnClickListener(){public void onClick(View v){controller.dashboardOpenApp(id,name,confirm);}});
                    }
                }else if(w.type.equals("media-modes")){
                    addAction("shuffle","随机","mmode",accent,new OnClickListener(){public void onClick(View v){controller.dashboardMediaMode(w.options,"shuffle");}});
                    addAction("repeat","循环","mmode",accent,new OnClickListener(){public void onClick(View v){controller.dashboardMediaMode(w.options,"repeat");}});
                }else if(w.type.equals("audio-outputs")||w.type.equals("audio-inputs")||w.type.equals("power-plans")){
                    for(final PanelDeckControls.ChoiceItem ci:deckChoices){
                        addAction(ci.id,ci.label,"deck_choice",accent,new OnClickListener(){public void onClick(View v){if(!controller.audioFresh())return;List<PanelDeckControls.ChoiceItem> latest=w.type.equals("power-plans")?PanelDeckControls.powerPlans(controller.audioState()):PanelDeckControls.audioDevices(controller.audioState(),w.type.equals("audio-inputs"),w.options);PanelDeckControls.ChoiceItem cur=PanelDeckControls.findChoice(latest,ci.id);if(cur!=null&&cur.available)controller.dashboardDeckAction(cur.label,cur.actionPath,cur.confirm);}});
                    }
                }else if(w.type.equals("brightness")){
                    for(int i=0;i<monItems.size();i++){
                        final PanelDeckControls.MonitorItem mi=monItems.get(i);
                        addAction("bdec_"+i,"−10%","deck_bright",accent,new OnClickListener(){public void onClick(View v){
                            if(!controller.audioFresh())return;
                            PanelDeckControls.MonitorItem cur=PanelDeckControls.findMonitor(PanelDeckControls.monitors(controller.audioState(),w.options),mi.id);
                            if(cur!=null&&cur.controllable){
                                int next=PanelDeckControls.clampBrightness(cur.brightness,-10);
                                controller.dashboardDeckAction(cur.name+" 亮度 "+next+"%",PanelDeckControls.brightnessCommandPath(cur.id,next),false);
                            }
                        }});
                        addAction("binc_"+i,"+10%","deck_bright",accent,new OnClickListener(){public void onClick(View v){
                            if(!controller.audioFresh())return;
                            PanelDeckControls.MonitorItem cur=PanelDeckControls.findMonitor(PanelDeckControls.monitors(controller.audioState(),w.options),mi.id);
                            if(cur!=null&&cur.controllable){
                                int next=PanelDeckControls.clampBrightness(cur.brightness,10);
                                controller.dashboardDeckAction(cur.name+" 亮度 "+next+"%",PanelDeckControls.brightnessCommandPath(cur.id,next),false);
                            }
                        }});
                        if(!mi.controllable){buttons.get(buttons.size()-2).setEnabled(false);buttons.get(buttons.size()-1).setEnabled(false);}
                    }
                }else if(w.type.equals("desktops")){
                    addAction("dprev","← 上一桌面","deck_cmd",accent,new OnClickListener(){public void onClick(View v){controller.dashboardDeckAction("上一虚拟桌面",PanelDeckControls.desktopCommandPath(-1),false);}});
                    addAction("dnext","下一桌面 →","deck_cmd",accent,new OnClickListener(){public void onClick(View v){controller.dashboardDeckAction("下一虚拟桌面",PanelDeckControls.desktopCommandPath(1),false);}});
                }else if(w.type.equals("system-keys")){
                    addAction("lock","锁屏","deck_sys",0xfff59e0b,new OnClickListener(){public void onClick(View v){controller.dashboardDeckAction("锁定电脑",PanelDeckControls.systemKeyCommandPath("lock"),true);}});
                    addAction("monoff","关闭显示器","deck_sys",0xfff59e0b,new OnClickListener(){public void onClick(View v){controller.dashboardDeckAction("关闭电脑显示器",PanelDeckControls.systemKeyCommandPath("monitor-off"),true);}});
                }else if(w.type.equals("power-controls")){
                    addAction("sleep","睡眠","deck_pwr",0xfff59e0b,new OnClickListener(){public void onClick(View v){controller.dashboardPowerControl("sleep");}});
                    addAction("restart","重启","deck_pwr",0xffef7770,new OnClickListener(){public void onClick(View v){controller.dashboardPowerControl("restart");}});
                    addAction("shutdown","关机","deck_pwr",0xffef7770,new OnClickListener(){public void onClick(View v){controller.dashboardPowerControl("shutdown");}});
                }
                requestLayout();
            }
            JSONObject audio=ApiData.obj(state,"audio"),toggles=ApiData.obj(state,"toggles");boolean can=controller.canDashboardAction();
            PanelDeskTools.ChecklistState cl=w.type.equals("checklist")?controller.checklist(widgetKey(),w.options):null;
            JSONObject mpPlayer=w.type.equals("media-modes")?PanelControl.mediaPlayer(controller.audioState(),w.options):null;
            for(int i=0;i<buttons.size();i++){
                ActionCell b=buttons.get(i);
                boolean local=b.kind.equals("page")||b.kind.equals("refresh")||b.kind.equals("pomodoro")
                    ||b.kind.equals("timer_btn")||b.kind.equals("preset")||b.kind.equals("sw_btn")
                    ||b.kind.equals("counter")||b.kind.equals("check");
                boolean active=b.kind.equals("shortcut")?toggles.optBoolean(b.key,false):b.kind.equals("page")?b.key.equals(controller.currentDashboardPage()):b.kind.equals("media")&&b.key.equals("mute")&&audio.optBoolean("muted");
                if(b.kind.equals("pomodoro")&&b.key.equals("toggle")){PanelPomodoro.TimerState st=controller.pomodoroState(w.options);active=st!=null&&st.running();}
                else if(b.kind.equals("check")&&cl!=null){active=cl.done.contains(i);}
                else if(b.kind.equals("mmode")&&mpPlayer!=null){
                    if(b.key.equals("shuffle")){active=mpPlayer.optBoolean("shuffle",false);b.setText(active?"随机：开":"随机：关");}
                    else{String rep=ApiData.str(mpPlayer,"repeat","None");active=!"None".equalsIgnoreCase(rep);b.setText("Track".equalsIgnoreCase(rep)?"单曲循环":"List".equalsIgnoreCase(rep)?"列表循环":"循环：关");}
                }
                boolean enabled=local||can;
                if(b.kind.equals("media")&&(b.key.equals("down")||b.key.equals("up")||b.key.equals("mute")))enabled=can&&audio.optBoolean("canControl");
                else if(b.kind.equals("mmode")){
                    boolean fresh=controller.audioFresh()&&can&&mpPlayer!=null;
                    enabled=fresh&&(b.key.equals("shuffle")?mpPlayer.optBoolean("canShuffle",false):mpPlayer.optBoolean("canRepeat",false));
                }else if(b.kind.equals("app")){
                    enabled=can&&ApiData.obj(controller.appsData(),"").optBoolean("canOpen",controller.appsData()!=null&&controller.appsData().optBoolean("canOpen",false));
                }else if(b.kind.equals("deck_choice")){
                    enabled=can&&controller.audioFresh();
                    PanelDeckControls.ChoiceItem ci=PanelDeckControls.findChoice(deckChoices,b.key);enabled=enabled&&ci!=null&&ci.available;active=ci!=null&&ci.selected;
                }else if(b.kind.equals("deck_bright")){
                    int miIdx=i/2;
                    enabled=can&&controller.audioFresh()&&miIdx<monItems.size()&&monItems.get(miIdx).controllable;
                }else if(b.kind.equals("deck_pwr")){
                    enabled=can&&controller.audioFresh()&&PanelDeckControls.allowPower(controller.audioState());
                }
                b.paint(active,enabled);if(b.kind.equals("shortcut")||b.kind.equals("media")||b.kind.equals("pomodoro")||b.kind.equals("timer_btn")||b.kind.equals("sw_btn")||b.kind.equals("check"))b.invalidate();
            }
            if(slider!=null){slider.setEnabled(can&&audio.optBoolean("canControl"));if(!sliderDragging)slider.setProgress(PanelLayout.bound(audio.optInt("volume"),0,100));}
            if(mixer!=null)mixer.update(controller.audioState(),controller.audioFresh());
        }
        RectF bounds(int index,int width,int height){
            float W=width/unit,H=height/unit,pad=Math.min(w.style.padding,Math.min(W,H)*.17f);
            float cw=Math.max(1,W-pad*2),ch=Math.max(1,H-pad*2);
            float x=0,y=0,ww=cw,hh=ch;
            if(isShortcut()||isPageButtons()||w.type.equals("apps")){
                int defCols=w.type.equals("apps")?Math.min(4,Math.max(2,(int)(cw/68))):isPageButtons()?Math.min(4,Math.max(1,buttons.size())):4;
                int cols=w.type.equals("button")?1:PanelLayout.bound(w.options.optInt("columns",defCols),1,8);
                cols=Math.min(cols,Math.max(1,buttons.size()));
                int rows=Math.max(1,(buttons.size()+cols-1)/cols);
                float top=w.type.equals("button")?0:Math.min(21,ch*.17f);
                float cellW=cw/cols,cellH=(ch-top)/rows;
                x=index%cols*cellW+2;y=top+index/cols*cellH+2;ww=Math.max(1,cellW-4);hh=Math.max(1,cellH-4);
            }else if(w.type.equals("media")){
                PanelMediaControls g=new PanelMediaControls(cw,ch);
                x=g.x(index);y=g.y(index);ww=hh=g.size;
                if(index>=4){x+=g.size*.09f;y+=g.size*.09f;ww=hh=g.size*.82f;}
            }else if(w.type.equals("volume")){
                if(index==buttons.size()){y=ch*.38f;hh=ch*.28f;}
                else{float cellW=cw/3;x=index*cellW+1;y=ch*.70f;ww=Math.max(1,cellW-2);hh=ch*.30f;}
            }else if(isRefresh()){
                ww=Math.min(cw*.24f,64);hh=Math.min(ch*.16f,24);
                x=cw-(buttons.size()-index)*ww-(buttons.size()-index-1)*4;y=w.type.equals("sessions")?0:ch-hh;
            }else if(w.type.equals("pomodoro")){
                float main=Math.max(18,Math.min(ch*.17f,cw*.24f)),side=main*.80f,gap=Math.min(18,cw*.07f);
                float total=side*2+main+gap*2,start=(cw-total)/2f,cy=ch*.88f;
                if(index==0){ww=hh=side;x=start;y=cy-side/2f;}
                else if(index==1){ww=hh=main;x=start+side+gap;y=cy-main/2f;}
                else{ww=hh=side;x=start+side+gap+main+gap;y=cy-side/2f;}
            }else if(w.type.equals("timer")){
                if(buttons.size()==2&&buttons.get(0).kind.equals("timer_btn")){
                    float main=Math.max(18,Math.min(ch*.18f,cw*.25f)),side=main*.82f,gap=Math.min(20,cw*.09f);
                    float total=side+main+gap,start=(cw-total)/2f,cy=ch*.85f;
                    if(index==0){ww=hh=side;x=start;y=cy-side/2f;}
                    else{ww=hh=main;x=start+side+gap;y=cy-main/2f;}
                }else{
                    int cols=Math.min(3,Math.max(1,buttons.size())), rows=Math.max(1,(buttons.size()+cols-1)/cols);
                    float top=Math.max(24,ch*.34f), cellW=cw/cols, cellH=(ch-top)/rows;
                    x=index%cols*cellW+2;y=top+index/cols*cellH+2;ww=Math.max(1,cellW-4);hh=Math.max(1,cellH-4);
                }
            }else if(w.type.equals("stopwatch")){
                float main=Math.max(18,Math.min(ch*.18f,cw*.24f)),side=main*.84f,gap=Math.min(20,cw*.09f);
                float total=side+main+gap,start=(cw-total)/2f,cy=ch*.58f;
                if(index==0){ww=hh=side;x=start;y=cy-side/2f;}
                else{ww=hh=main;x=start+side+gap;y=cy-main/2f;}
            }else if(w.type.equals("counter")){
                float cellW=cw/3f;
                x=index*cellW+2;y=ch*.70f;ww=Math.max(1,cellW-4);hh=Math.max(18,ch*.28f);
            }else if(w.type.equals("checklist")){
                float top=22, rowH=Math.max(18,(ch-top)/Math.max(1,buttons.size()));
                x=0;y=top+index*rowH+1;ww=cw;hh=Math.max(14,rowH-3);
            }else if(w.type.equals("media-modes")||w.type.equals("desktops")||w.type.equals("system-keys")){
                float cellW=cw/2f;
                x=index*cellW+2;y=Math.max(22,ch*.42f);ww=Math.max(1,cellW-4);hh=Math.max(20,ch-y-2);
            }else if(w.type.equals("power-controls")){
                float cellW=cw/3f;
                x=index*cellW+2;y=Math.max(22,ch*.46f);ww=Math.max(1,cellW-4);hh=Math.max(20,ch-y-2);
            }else if(w.type.equals("audio-outputs")||w.type.equals("audio-inputs")||w.type.equals("power-plans")){
                String lay=w.options.optString("layout","vertical");
                int cols="horizontal".equals(lay)?Math.max(1,buttons.size()):"grid".equals(lay)?Math.min(3,Math.max(2,(int)(cw/84))):1;
                cols=Math.min(cols,Math.max(1,buttons.size()));
                int rows=Math.max(1,(buttons.size()+cols-1)/cols);
                float top=Math.min(22,ch*.20f);
                float cellW=cw/cols, cellH=(ch-top)/rows;
                x=index%cols*cellW+2;y=top+index/cols*cellH+2;ww=Math.max(1,cellW-4);hh=Math.max(14,cellH-4);
            }else if(w.type.equals("brightness")){
                int monCount=Math.max(1,buttons.size()/2);
                int row=index/2;boolean isInc=(index%2)==1;
                float top=20, rowH=(ch-top)/monCount;
                float btnW=Math.min(46,cw*.22f), btnH=Math.min(26,rowH*.58f);
                y=top+row*rowH+(rowH-btnH)/2f;
                x=isInc?cw-btnW:cw-btnW*2-4;ww=btnW;hh=Math.max(14,btnH);
            }
            boundsScratch.set((x+pad)*unit,(y+pad)*unit,(x+pad+ww)*unit,(y+pad+hh)*unit);
            return boundsScratch;
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            if((w.type.equals("media")||w.type.equals("media-seek"))&&getWidth()>4&&getHeight()>4){
                PanelMediaProgress mp=controller.mediaProgress();
                float W=getWidth()/unit,H=getHeight()/unit,pad=Math.min(w.style.padding,Math.min(W,H)*.17f);
                float cw=Math.max(1,W-pad*2),ch=Math.max(1,H-pad*2);
                float barY=w.type.equals("media-seek")?ch*.56f:ch*(new PanelMediaControls(cw,ch).split?.40f:.615f);
                float localX=e.getX()/unit-pad, localY=e.getY()/unit-pad;
                int act=e.getActionMasked();
                if(act==android.view.MotionEvent.ACTION_DOWN){
                    boolean inStrip=localY>=barY-14&&localY<=barY+18&&localX>=-6&&localX<=cw+6;
                    if(inStrip&&mp.canSeek()&&controller.canDashboardAction()){
                        mediaScrubbing=true;controller.setVolumeGesture(true);
                        mediaScrubMs=Math.max(0.0,Math.min(1.0,localX/cw))*mp.durationMs();
                        invalidate();return true;
                    }
                }else if(act==android.view.MotionEvent.ACTION_MOVE&&mediaScrubbing){
                    mediaScrubMs=Math.max(0.0,Math.min(1.0,localX/cw))*mp.durationMs();
                    invalidate();return true;
                }else if(act==android.view.MotionEvent.ACTION_UP&&mediaScrubbing){
                    mediaScrubbing=false;controller.setVolumeGesture(false);
                    mediaScrubMs=Math.max(0.0,Math.min(1.0,localX/cw))*mp.durationMs();
                    controller.dashboardMediaSeek(Math.round(mediaScrubMs));
                    invalidate();return true;
                }else if(act==android.view.MotionEvent.ACTION_CANCEL&&mediaScrubbing){
                    mediaScrubbing=false;controller.setVolumeGesture(false);
                    invalidate();return true;
                }
            }
            return super.onTouchEvent(e);
        }
        @Override protected void onMeasure(int ws,int hs){
            int W=MeasureSpec.getSize(ws),H=MeasureSpec.getSize(hs);setMeasuredDimension(W,H);
            for(int i=0;i<getChildCount();i++){View v=getChildAt(i);RectF r=bounds(i,W,H);
                if(v instanceof ActionCell)((ActionCell)v).setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,Math.max(9,Math.min(17*unit,r.height()*.34f)));
                v.measure(MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(r.width())),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.max(1,Math.round(r.height())),MeasureSpec.EXACTLY));
            }
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            for(int i=0;i<getChildCount();i++){View v=getChildAt(i);RectF z=bounds(i,r-l,b-t);int x=Math.round(z.left),y=Math.round(z.top);v.layout(x,y,x+v.getMeasuredWidth(),y+v.getMeasuredHeight());}
        }
        void sampleState(){
            if(!w.type.equals("chart")&&!w.type.equals("stat")&&!w.type.equals("gauge"))return;
            n=0;
            for(int i=0;i<history.length;i++){
                String key=w.type.equals("chart")?w.chartMetrics.get(i):w.metric;
                PanelTelemetry.Slice data=controller.telemetrySlice(key,90,history[i].length);
                java.util.Arrays.fill(history[i],Double.NaN);
                System.arraycopy(data.values,0,history[i],0,data.values.length);
                if(i==0){n=data.values.length;System.arraycopy(data.times,0,historyTimes,0,n);}
            }
        }
        void fill(int c){p.setStyle(Paint.Style.FILL);p.setColor(c);}
        void rounded(float x,float y,float width,float h,float r,int c){if(width<=0||h<=0)return;fill(c);scratchRect.set(x,y,x+width,y+h);canvas.drawRoundRect(scratchRect,r,r,p);}
        void stroke(float x1,float y1,float x2,float y2,float size,int c){p.setColor(c);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(size);p.setStrokeCap(Paint.Cap.ROUND);canvas.drawLine(x1,y1,x2,y2,p);p.setStyle(Paint.Style.FILL);}
        void txt(String text,float x,float y,float size,int c,boolean bold,float maxWidth,boolean center){
            if(maxWidth<=1||text==null)return;size=Math.max(4,size*fontScale);fill(c);
            String f=w.style.font;Typeface type=f.equals("mono")?Typeface.MONOSPACE:f.equals("serif")?Typeface.SERIF:f.equals("condensed")?Typeface.create("sans-serif-condensed",0):Typeface.SANS_SERIF;
            p.setTypeface(Typeface.create(type,bold?Typeface.BOLD:Typeface.NORMAL));p.setTextSize(size);
            float width=p.measureText(text);if(width>maxWidth)p.setTextSize(Math.max(4,size*maxWidth/width));
            p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);
            canvas.drawText(text,x,y-(p.ascent()+p.descent())/2,p);p.setTextAlign(Paint.Align.LEFT);
        }
        void heading(String t){txt(t,0,9,12,muted,true,contentW,false);}
        void bar(float x,float y,float width,float h,double percent,int c){rounded(x,y,width,h,h/2,line);if(ApiData.finite(percent))rounded(x,y,width*fraction(percent),h,h/2,c);}
        void ring(float cx,float cy,float radius,double percent,int c,float sw){
            if(radius<=0)return;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(sw);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(line);
            scratchRect.set(cx-radius,cy-radius,cx+radius,cy+radius);canvas.drawArc(scratchRect,-90,360,false,p);p.setColor(c);
            if(ApiData.finite(percent)&&percent>0)canvas.drawArc(scratchRect,-90,360*fraction(percent),false,p);p.setStyle(Paint.Style.FILL);
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);if(getWidth()<2||getHeight()<2)return;canvas=c;
            c.save();c.scale(unit,unit);
            float W=getWidth()/unit,H=getHeight()/unit;
            float pad=Math.min(w.style.padding,Math.min(W,H)*.17f);fontScale=w.style.scale/100f;
            String t=w.type;boolean clear=w.style.mode.equals("borderless")||w.style.mode.equals("seamless")||(t.equals("clock")&&w.style.mode.equals("default")&&w.background.isEmpty());
            int base=color(w.background,clear?Color.TRANSPARENT:w.style.mode.equals("flat")?blend(bg,fg,.09f):card);
            boolean wall=asset(PanelAssets.wallpaper(layout.wallRev))!=null;
            if(!clear||base!=Color.TRANSPARENT){
                int mediaAmbient=(t.equals("media")&&w.background.isEmpty()&&!w.style.mode.equals("flat"))?artTintColor(asset(PanelAssets.art(ApiData.obj(media!=null?media:state,"media")))):0;
                if(mediaAmbient!=0){
                    String sk="m:"+mediaAmbient+":"+base+":"+Math.round(W)+":"+Math.round(H);
                    if(cachedShader==null||!sk.equals(cachedShaderKey)){
                        int topCol=blend(base,mediaAmbient,.22f), midCol=blend(base,mediaAmbient,.08f);
                        cachedShader=new LinearGradient(0,0,W,H,new int[]{topCol,midCol,base},null,Shader.TileMode.CLAMP);
                        cachedShaderKey=sk;
                    }
                    p.setStyle(Paint.Style.FILL);p.setShader(cachedShader);
                    scratchRect.set(0,0,W,H);c.drawRoundRect(scratchRect,w.style.radius,w.style.radius,p);p.setShader(null);
                }else if(w.style.mode.equals("glass")&&!layout.eInk){
                    String sk="g:"+base+":"+fg+":"+accent+":"+Math.round(W)+":"+Math.round(H);
                    if(cachedShader==null||!sk.equals(cachedShaderKey)){
                        cachedShader=new LinearGradient(0,0,W,H,new int[]{blend(base,fg,.14f),base,blend(base,accent,.08f)},null,Shader.TileMode.CLAMP);
                        cachedShaderKey=sk;
                    }
                    p.setStyle(Paint.Style.FILL);p.setShader(cachedShader);
                    scratchRect.set(0,0,W,H);c.drawRoundRect(scratchRect,w.style.radius,w.style.radius,p);p.setShader(null);
                }else{
                    if(wall&&!w.style.mode.equals("flat")&&w.background.isEmpty())base=(base&0x00ffffff)|0xd9000000;
                    rounded(0,0,W,H,w.style.radius,base);
                }
            }
            if(w.style.border&&!clear){p.setColor(line);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);scratchRect.set(.5f,.5f,W-.5f,H-.5f);c.drawRoundRect(scratchRect,w.style.radius,w.style.radius,p);p.setStyle(Paint.Style.FILL);}
            c.translate(pad,pad);contentW=W-pad*2;contentH=H-pad*2;c.clipRect(0,0,contentW,contentH);
            try{
                if(PanelControl.audioWidget(t)){}
                else if(t.equals("clock"))clock();
                else if(t.equals("media"))media();
                else if(t.equals("media-seek"))mediaSeekTile();
                else if(t.equals("media-modes"))mediaModesTile();
                else if(t.equals("weather"))weatherTile();
                else if(t.equals("forecast"))forecastTile();
                else if(t.equals("sun"))sunTile();
                else if(t.equals("moon"))moonTile();
                else if(PanelDiagnostics.airWidget(t))airQualityTile();
                else if(PanelDeckControls.isDeckWidget(t))deckTile();
                else if(t.equals("pomodoro"))pomodoroTile();
                else if(t.equals("focushistory"))focusHistoryTile();
                else if(t.equals("countdown"))countdownTile();
                else if(t.equals("timer"))timerTile();
                else if(t.equals("stopwatch"))stopwatchTile();
                else if(t.equals("counter"))counterTile();
                else if(t.equals("checklist"))checklistTile();
                else if(t.equals("batteries"))batteriesTile();
                else if(t.equals("apps"))appsTile();
                else if(t.equals("stocks"))stocksTile();
                else if(t.equals("analog"))analog();
                else if(t.equals("calendar"))calendar();
                else if(t.equals("worldclock"))worldclock();
                else if(t.equals("battery"))batteryTile();
                else if(t.equals("gpu"))gpuTile();
                else if(t.equals("progress"))timeProgress();
                else if(t.equals("stat")||t.equals("chart")||t.equals("gauge"))metric();
                else if(t.equals("quotas")||t.equals("codexbar")||t.equals("quotaring"))quotas();
                else if(t.equals("meters"))meters();
                else if(t.equals("sessions"))sessions();
                else if(t.equals("github"))github();
                else if(t.equals("processes")||t.equals("topprocs"))processes();
                else if(t.equals("note")||((t.equals("label")||t.equals("text"))&&w.copy.indexOf('\n')>=0))noteTile();
                else if(t.equals("label")||t.equals("text"))txt(w.copy,contentW/2,contentH/2,Math.min(23,contentH*.65f),color(w.color,fg),true,contentW,true);
                else if(t.equals("volume")){heading("音量");double n=sliderDragging&&slider!=null?slider.getProgress():ApiData.num(ApiData.obj(state,"audio"),"volume");txt(ApiData.pct(n),contentW/2,contentH*.26f,Math.min(26,contentH*.24f),fg,true,contentW,true);}
                else if(t.equals("shortcuts")||t.equals("button"))shortcutGrid();
                else if(t.equals("pagebuttons")){heading(ApiData.str(w.options,"title","页面"));if(buttons.isEmpty())txt("暂无可用页面",contentW/2,contentH/2,15,muted,false,contentW,true);}
                else {heading(t);txt("此组件暂未适配",contentW/2,contentH/2,15,muted,false,contentW,true);}
            }catch(RuntimeException ex){
                android.util.Log.w("PhoneBoxLite","Widget render error ("+t+")",ex);
                heading(t);txt("组件渲染异常",contentW/2,contentH*.56f,13,muted,false,contentW,true);
            }
            c.restore();
        }
        void clock(){
            boolean center="center".equals(w.options.optString("align"));float x=center?contentW/2:0;
            scratchDate.setTime(System.currentTimeMillis());
            String hh=(layout.hour12?fmt12H:fmt24H).format(scratchDate);
            String mm=fmtMM.format(scratchDate),sec=layout.seconds?fmtSS.format(scratchDate):"";
            String ap=layout.hour12?fmtAp.format(scratchDate):"";
            boolean showStatus=w.options.optBoolean("status",true)&&contentH>48,showDate=w.options.optBoolean("date",true);
            boolean showWx=w.options.optBoolean("weather",true)&&layout.weather.configured&&contentH>=86;
            float y=contentH*(showWx?(showStatus?.38f:.33f):(showStatus?.53f:.46f));
            float size=Math.min(contentH*(showWx?.44f:.58f),contentW*.235f)*fontScale;
            Typeface tf=Typeface.create(w.style.font.equals("mono")?"monospace":"sans-serif-light",Typeface.NORMAL);
            p.setTypeface(tf);p.setTextSize(size);
            float main=p.measureText(hh+":"+mm),small=size*.24f; p.setTextSize(small);
            float extra=sec.isEmpty()?0:p.measureText(sec)+size*.095f;float apW=ap.isEmpty()?0:p.measureText(ap)+size*.07f;
            float total=main+extra+apW;if(total>contentW){size*=contentW/total;small=size*.24f;}
            p.setTextSize(size);float hw=p.measureText(hh),colon=p.measureText(":"),mw=p.measureText(mm);
            p.setTextSize(small);extra=sec.isEmpty()?0:p.measureText(sec)+size*.095f;apW=ap.isEmpty()?0:p.measureText(ap)+size*.07f;
            float start=center?(contentW-(hw+colon+mw+extra+apW))/2:0;
            p.setTextSize(size);float baseline=y-(p.ascent()+p.descent())/2;
            fill(color(w.color,fg));canvas.drawText(hh,start,baseline,p);fill(blend(bg,fg,.56f));canvas.drawText(":",start+hw,baseline,p);
            fill(color(w.color,fg));canvas.drawText(mm,start+hw+colon,baseline,p);
            p.setTypeface(Typeface.SANS_SERIF);p.setTextSize(small);fill(muted);
            float tail=start+hw+colon+mw;if(!sec.isEmpty()){canvas.drawText(sec,tail+size*.095f,baseline-size*.43f,p);tail+=extra;}
            if(!ap.isEmpty())canvas.drawText(ap,tail+size*.07f,baseline-size*.03f,p);
            if(showStatus){
                float sy=contentH*(showWx?.085f:.13f);
                String status=(online?"已连接":"离线缓存")+"  ·  CPU "+value("cpu")+"  ·  RAM "+value("ram");
                float left=center?contentW*.5f:11;fill(online?0xff22c55e:0xffef7770);if(!center)canvas.drawCircle(4,sy,3.2f,p);
                txt(center?(online?"● ":"○ ")+status:status,left,sy,Math.min(12,contentH*(showWx?.10f:.13f)),muted,false,contentW-(center?0:11),center);
            }
            if(showDate)txt(fmtDateCn.format(scratchDate),x,contentH*(showWx?.66f:.88f),Math.min(showWx?15:18,contentH*(showWx?.115f:.15f)),fg,false,contentW,center);
            if(showWx){
                PanelWeather.Snapshot wx=controller.weatherSnapshot();
                float wy=contentH*.87f;
                if(wx!=null){
                    float ir=Math.min(11,contentH*.085f);
                    String temp=PanelWeather.tempText(wx.tempC,layout.weather.fahrenheit);
                    String desc=PanelWeather.summaryLine(wx,layout.weather);
                    String range=PanelWeather.rangeLine(wx,layout.weather,false);
                    String tailText=range.isEmpty()?desc:(contentW>=220?desc+"  ·  "+range:desc);
                    mediaFont(Math.min(18,contentH*.13f),fg,true);
                    float tw=mediaPaint.measureText(temp);
                    float iconX=center?Math.max(ir,contentW*.14f):ir+1;
                    drawWeatherIcon(iconX,wy,ir,PanelWeather.iconType(wx.code,wx.isDay));
                    float tx=iconX+ir+6;
                    mediaLine(temp,tx,wy,Math.min(18,contentH*.13f),fg,true,Math.min(54,contentW-tx));
                    float dx=tx+tw+8;
                    if(dx<contentW-10)mediaLine(tailText,dx,wy,Math.min(12,contentH*.095f),muted,false,contentW-dx);
                }else{
                    txt(controller.weatherStatusText(),x,wy,Math.min(12,contentH*.095f),muted,false,contentW,center);
                }
            }
        }
        String duration(double ms){return PanelMediaProgress.formatMs(ms);}
        final TextPaint mediaPaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        void mediaFont(float size,int col,boolean bold){
            mediaPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF,bold?Typeface.BOLD:Typeface.NORMAL));
            mediaPaint.setTextSize(Math.max(4,size*fontScale));mediaPaint.setColor(col);mediaPaint.setTextAlign(Paint.Align.LEFT);
        }
        void mediaLine(String value,float x,float cy,float size,int col,boolean bold,float width){
            if(width<=1)return;mediaFont(size,col,bold);
            String line=TextUtils.ellipsize(value,mediaPaint,width,TextUtils.TruncateAt.END).toString();
            canvas.drawText(line,x,cy-(mediaPaint.ascent()+mediaPaint.descent())/2,mediaPaint);
        }
        void mediaTitle(String value,float x,float cy,float size,float width){
            if(width<=1)return;mediaFont(size,fg,true);
            value=value.replace('\n',' ').replace('\r',' ');
            if(mediaPaint.measureText(value)<=width){canvas.drawText(value,x,cy-(mediaPaint.ascent()+mediaPaint.descent())/2,mediaPaint);return;}
            int n=mediaPaint.breakText(value,true,width,null);
            if(n>0&&n<value.length()&&Character.isLowSurrogate(value.charAt(n)))n--;
            if(n<=0){mediaLine(value,x,cy,size,fg,true,width);return;}
            int space=value.lastIndexOf(' ',n-1);if(space>n*2/3)n=space;
            String first=value.substring(0,n).trim(),second=TextUtils.ellipsize(value.substring(n).trim(),mediaPaint,width,TextUtils.TruncateAt.END).toString();
            float step=mediaPaint.getTextSize()*1.13f,base=cy-(mediaPaint.ascent()+mediaPaint.descent())/2;
            canvas.drawText(first,x,base-step/2,mediaPaint);canvas.drawText(second,x,base+step/2,mediaPaint);
        }
        void media(){
            JSONObject m=ApiData.obj(media!=null?media:state,"media");boolean present=m.length()>0;
            PanelMediaControls g=new PanelMediaControls(contentW,contentH);
            float side=Math.min(contentH*(g.split?.36f:.55f),contentW*.32f),top=contentH*.025f;
            Bitmap art=asset(PanelAssets.art(m));rounded(0,top,side,side,10,blend(card,accent,.17f));
            if(art!=null){canvas.save();scratchPath.reset();scratchRect.set(0,top,side,top+side);scratchPath.addRoundRect(scratchRect,10,10,Path.Direction.CW);canvas.clipPath(scratchPath);coverBitmap(canvas,art,scratchRect,assetPaint,true);canvas.restore();}
            else txt("♫",side/2,top+side/2,side*.48f,accent,false,side,true);
            float x=side+Math.min(12,contentW*.035f),avail=contentW-x;
            String app=ApiData.str(m,"app","电脑媒体");if(app.equalsIgnoreCase("cloudmusic"))app="网易云音乐";
            int secondary=blend(muted,fg,.27f);
            mediaLine(app,x,top+side*.12f,Math.min(13,side*.14f),accent,true,avail);
            mediaTitle(present?ApiData.str(m,"title","未知曲目"):!online&&state==null?"媒体状态未读取":"暂无播放",x,top+side*.48f,Math.min(23,side*.22f),avail);
            mediaLine(present?ApiData.str(m,"artist","未知艺术家"):"可使用播放控制",x,top+side*.87f,Math.min(15,side*.16f),secondary,false,avail);
            PanelMediaProgress mp=controller.mediaProgress();
            double dur=mp.hasLength()?mp.durationMs():ApiData.num(m,"durMs");
            double pos=mediaScrubbing?mediaScrubMs:(mp.isPresent()?mp.positionMs(android.os.SystemClock.elapsedRealtime()):ApiData.num(m,"posMs"));
            float y=contentH*(g.split?.40f:.615f);
            if(ApiData.finite(dur)&&dur>0&&ApiData.finite(pos)&&pos>=0){
                double pct=Math.max(0,Math.min(100,pos*100/dur));
                int barCol=mediaScrubbing?accent:fg;
                bar(0,y,contentW,mediaScrubbing?4.5f:3.2f,pct,barCol);
                if(mp.canSeek()&&online){
                    float kx=Math.max(4,Math.min(contentW-4,(float)(contentW*pct/100.0)));
                    fill(barCol);canvas.drawCircle(kx,y+(mediaScrubbing?2.2f:1.6f),mediaScrubbing?5.4f:3.8f,p);
                }
                mediaLine(duration(pos),0,y+11,10,mediaScrubbing?accent:secondary,mediaScrubbing,contentW/2);
                String total=duration(dur);mediaFont(10,secondary,false);mediaLine(total,Math.max(0,contentW-mediaPaint.measureText(total)),y+11,10,secondary,false,contentW/2);
            }else if(mp.isLiveRadio()){
                if(mp.isPlaying())bar(0,y,contentW,3,100,accent);else rounded(0,y,contentW,2,1,line);
                mediaLine(duration(pos),0,y+11,10,secondary,false,contentW/2);
                String live=mp.isPlaying()?"LIVE":"0:00";mediaFont(10,mp.isPlaying()?accent:secondary,mp.isPlaying());
                mediaLine(live,Math.max(0,contentW-mediaPaint.measureText(live)),y+11,10,mp.isPlaying()?accent:secondary,mp.isPlaying(),contentW/2);
            }else{
                rounded(0,y,contentW,2,1,line);
                if(present&&contentH>=100)mediaLine("播放源未提供进度",0,y+11,10,secondary,false,contentW);
            }
            double vol=ApiData.num(ApiData.obj(state,"audio"),"volume");
            String level=ApiData.pct(vol);float room=g.size*1.20f,center=g.volumeCenter();
            float font=Math.min(15,g.size*.36f);mediaFont(font,fg,true);
            float textW=Math.min(room,mediaPaint.measureText(level));
            mediaLine(level,center-textW/2,g.volumeY(),font,fg,true,room);
        }
        void mediaSeekTile(){
            JSONObject m=ApiData.obj(media!=null?media:state,"media");
            PanelMediaProgress mp=controller.mediaProgress();
            heading("播放进度");
            String title=m.length()>0?ApiData.str(m,"title","未知曲目"):"暂无播放";
            mediaLine(title,0,contentH*.28f,Math.min(15,contentH*.19f),fg,true,contentW);
            float y=contentH*.56f;
            double dur=mp.hasLength()?mp.durationMs():ApiData.num(m,"durMs");
            double pos=mediaScrubbing?mediaScrubMs:(mp.isPresent()?mp.positionMs(android.os.SystemClock.elapsedRealtime()):ApiData.num(m,"posMs"));
            if(ApiData.finite(dur)&&dur>0&&ApiData.finite(pos)&&pos>=0){
                double pct=Math.max(0,Math.min(100,pos*100/dur));
                int barCol=mediaScrubbing?accent:fg;
                bar(0,y,contentW,mediaScrubbing?6:4,pct,barCol);
                if(mp.canSeek()&&online){
                    float kx=Math.max(5,Math.min(contentW-5,(float)(contentW*pct/100.0)));
                    fill(barCol);canvas.drawCircle(kx,y+(mediaScrubbing?3:2),mediaScrubbing?6.5f:4.8f,p);
                }
                mediaLine(duration(pos),0,y+16,12,mediaScrubbing?accent:muted,mediaScrubbing,contentW/2);
                String total=duration(dur);mediaFont(12,muted,false);mediaLine(total,Math.max(0,contentW-mediaPaint.measureText(total)),y+16,12,muted,false,contentW/2);
            }else{
                rounded(0,y,contentW,3,1.5f,line);
                mediaLine(mp.isLiveRadio()?"LIVE 直播流":"播放源未提供进度",0,y+16,12,muted,false,contentW);
            }
        }
        void drawWeatherIcon(float cx,float cy,float r,int type){
            WeatherIcons.drawIcon(canvas,p,cx,cy,r,type,fg,muted,card);
        }
        void weatherTile(){
            PanelWeather.Snapshot wx=controller.weatherSnapshot();
            boolean showHum=w.options.optBoolean("humidity",false);
            if(wx==null){
                heading(layout.weather.city.isEmpty()?"天气":"天气 · "+layout.weather.city);
                txt(controller.weatherStatusText(),contentW/2,contentH*.54f,Math.min(15,contentH*.16f),muted,false,contentW,true);
                return;
            }
            boolean wide=contentW>contentH*1.35f;
            float ir=Math.min(wide?contentH*.28f:contentW*.20f,34);
            if(wide){
                drawWeatherIcon(ir+4,contentH*.38f,ir,PanelWeather.iconType(wx.code,wx.isDay));
                float tx=ir*2+14;
                String temp=PanelWeather.tempText(wx.tempC,layout.weather.fahrenheit);
                mediaFont(Math.min(44,contentH*.42f),fg,true);
                float tw=mediaPaint.measureText(temp);
                mediaLine(temp,tx,contentH*.38f,Math.min(44,contentH*.42f),fg,true,Math.min(contentW-tx,110));
                float mx=tx+tw+12;
                if(contentW-mx>65){
                    mediaLine(PanelWeather.summaryLine(wx,layout.weather),mx,contentH*.28f,Math.min(15,contentH*.16f),fg,true,contentW-mx);
                    mediaLine(PanelWeather.rangeLine(wx,layout.weather,showHum),mx,contentH*.52f,Math.min(12,contentH*.13f),muted,false,contentW-mx);
                }else{
                    mediaLine(PanelWeather.summaryLine(wx,layout.weather),4,contentH*.72f,Math.min(14,contentH*.14f),fg,true,contentW-8);
                    mediaLine(PanelWeather.rangeLine(wx,layout.weather,showHum),4,contentH*.90f,Math.min(11,contentH*.11f),muted,false,contentW-8);
                    return;
                }
                scratchDate.setTime(wx.fetchedAt);
                String foot="更新 "+fmtHM.format(scratchDate)+" · 点按刷新";
                mediaLine(foot,4,contentH*.88f,Math.min(10.5f,contentH*.11f),muted,false,contentW-8);
            }else{
                drawWeatherIcon(contentW*.28f,contentH*.26f,ir,PanelWeather.iconType(wx.code,wx.isDay));
                txt(PanelWeather.tempText(wx.tempC,layout.weather.fahrenheit),contentW*.68f,contentH*.26f,Math.min(38,contentH*.24f),fg,true,contentW*.52f,true);
                txt(PanelWeather.summaryLine(wx,layout.weather),contentW/2,contentH*.56f,Math.min(15,contentH*.11f),fg,true,contentW,true);
                txt(PanelWeather.rangeLine(wx,layout.weather,showHum),contentW/2,contentH*.74f,Math.min(12,contentH*.095f),muted,false,contentW,true);
                scratchDate.setTime(wx.fetchedAt);
                String foot="更新 "+fmtHM.format(scratchDate)+" · 点按刷新";
                txt(foot,contentW/2,contentH*.91f,Math.min(10.5f,contentH*.08f),muted,false,contentW,true);
            }
        }
        void forecastTile(){
            boolean daily="daily".equals(w.options.optString("mode","hourly"));
            String title=daily?"7天预报":"未来几小时";
            heading(title);
            if(!layout.weather.city.isEmpty()){
                mediaFont(11,muted,false);
                float cw=mediaPaint.measureText(layout.weather.city);
                mediaLine(layout.weather.city,Math.max(contentW*.48f,contentW-cw),9,11,muted,false,contentW*.52f);
            }
            PanelWeather.Snapshot wx=controller.weatherSnapshot();
            if(wx==null){
                txt(controller.weatherStatusText(),contentW/2,contentH*.55f,Math.min(14,contentH*.14f),muted,false,contentW,true);
                return;
            }
            boolean vertical=contentH>contentW*.88f;
            float top=21, availH=Math.max(10,contentH-top);
            boolean fah=layout.weather.fahrenheit;
            if(vertical){
                int maxN=Math.max(3,Math.min(daily?7:8,(int)(availH/24f)));
                if(daily){
                    List<PanelWeather.DayPoint> list=PanelWeather.sliceDaily(wx,maxN);
                    if(list.isEmpty()){txt("暂无预报数据",contentW/2,contentH*.55f,13,muted,false,contentW,true);return;}
                    float rowH=availH/list.size();
                    for(int i=0;i<list.size();i++){
                        PanelWeather.DayPoint d=list.get(i);
                        float cy=top+(i+.5f)*rowH;
                        txt(d.label,0,cy,Math.min(13,rowH*.46f),i==0?fg:muted,i==0,contentW*.26f,false);
                        drawWeatherIcon(contentW*.36f,cy,Math.min(9.5f,rowH*.34f),PanelWeather.iconType(d.code,true));
                        if(ApiData.finite(d.rainProb)&&d.rainProb>=20){
                            txt(Math.round(d.rainProb)+"%",contentW*.52f,cy,Math.min(11,rowH*.38f),0xff38bdf8,false,contentW*.18f,true);
                        }
                        String hi=PanelWeather.tempText(d.maxC,fah), lo=PanelWeather.tempText(d.minC,fah);
                        txt(hi,contentW*.74f,cy,Math.min(13,rowH*.46f),fg,true,contentW*.15f,true);
                        txt(lo,contentW*.91f,cy,Math.min(12,rowH*.42f),muted,false,contentW*.15f,true);
                        if(i<list.size()-1)stroke(0,top+(i+1)*rowH,contentW,top+(i+1)*rowH,.5f,line);
                    }
                }else{
                    List<PanelWeather.HourPoint> list=PanelWeather.sliceHourly(wx,maxN);
                    if(list.isEmpty()){txt("暂无预报数据",contentW/2,contentH*.55f,13,muted,false,contentW,true);return;}
                    float rowH=availH/list.size();
                    for(int i=0;i<list.size();i++){
                        PanelWeather.HourPoint h=list.get(i);
                        float cy=top+(i+.5f)*rowH;
                        txt(h.label,0,cy,Math.min(13,rowH*.46f),i==0?accent:muted,i==0,contentW*.30f,false);
                        drawWeatherIcon(contentW*.44f,cy,Math.min(9.5f,rowH*.34f),PanelWeather.iconType(h.code,h.isDay));
                        if(ApiData.finite(h.rainProb)&&h.rainProb>=20){
                            txt(Math.round(h.rainProb)+"%",contentW*.64f,cy,Math.min(11,rowH*.38f),0xff38bdf8,false,contentW*.18f,true);
                        }
                        txt(PanelWeather.tempText(h.tempC,fah),contentW*.88f,cy,Math.min(14,rowH*.48f),fg,true,contentW*.22f,true);
                        if(i<list.size()-1)stroke(0,top+(i+1)*rowH,contentW,top+(i+1)*rowH,.5f,line);
                    }
                }
            }else{
                int maxN=Math.max(3,Math.min(daily?7:10,(int)(contentW/44f)));
                if(daily){
                    List<PanelWeather.DayPoint> list=PanelWeather.sliceDaily(wx,maxN);
                    if(list.isEmpty()){txt("暂无预报数据",contentW/2,contentH*.55f,13,muted,false,contentW,true);return;}
                    float colW=contentW/list.size();
                    for(int i=0;i<list.size();i++){
                        PanelWeather.DayPoint d=list.get(i);
                        float cx=(i+.5f)*colW;
                        txt(d.label,cx,top+availH*.13f,Math.min(12,colW*.24f),i==0?fg:muted,i==0,colW-4,true);
                        drawWeatherIcon(cx,top+availH*.40f,Math.min(Math.min(colW*.24f,availH*.16f),15),PanelWeather.iconType(d.code,true));
                        txt(PanelWeather.tempText(d.maxC,fah),cx,top+availH*.67f,Math.min(15,colW*.28f),fg,true,colW-4,true);
                        txt(PanelWeather.tempText(d.minC,fah),cx,top+availH*.82f,Math.min(12,colW*.22f),muted,false,colW-4,true);
                        if(ApiData.finite(d.rainProb)&&d.rainProb>=20)
                            txt(Math.round(d.rainProb)+"%",cx,top+availH*.94f,Math.min(10,colW*.20f),0xff38bdf8,false,colW-4,true);
                    }
                }else{
                    List<PanelWeather.HourPoint> list=PanelWeather.sliceHourly(wx,maxN);
                    if(list.isEmpty()){txt("暂无预报数据",contentW/2,contentH*.55f,13,muted,false,contentW,true);return;}
                    float colW=contentW/list.size();
                    for(int i=0;i<list.size();i++){
                        PanelWeather.HourPoint h=list.get(i);
                        float cx=(i+.5f)*colW;
                        txt(h.label,cx,top+availH*.14f,Math.min(12,colW*.24f),i==0?accent:muted,i==0,colW-4,true);
                        drawWeatherIcon(cx,top+availH*.44f,Math.min(Math.min(colW*.24f,availH*.17f),15),PanelWeather.iconType(h.code,h.isDay));
                        txt(PanelWeather.tempText(h.tempC,fah),cx,top+availH*.73f,Math.min(15,colW*.28f),fg,true,colW-4,true);
                        if(ApiData.finite(h.rainProb)&&h.rainProb>=20)
                            txt(Math.round(h.rainProb)+"%",cx,top+availH*.91f,Math.min(10.5f,colW*.21f),0xff38bdf8,false,colW-4,true);
                    }
                }
            }
        }
        void pomodoroTile(){
            PanelPomodoro.TimerState st=controller.pomodoroState(w.options);
            if(st==null)return;
            long now=System.currentTimeMillis();
            int ringCol=PanelPomodoro.KIND_LONG.equals(st.current().kind)?0xff38bdf8:PanelPomodoro.KIND_BREAK.equals(st.current().kind)?0xff22c55e:accent;
            float r=Math.max(12,Math.min(contentW*.35f,contentH*.27f)), cx=contentW/2f, cy=contentH*.34f;
            ring(cx,cy,r,st.progressPercent(now),ringCol,Math.max(3.5f,r*.11f));
            txt(PanelPomodoro.formatCountdown(st.remainingMs(now)),cx,cy,Math.min(28,r*.52f),fg,true,r*1.75f,true);
            txt(st.phaseLabel(),cx,contentH*.64f,Math.min(14,contentH*.075f),ringCol,true,contentW,true);
            String sub;
            if(st.plan.badToken!=null)sub="序列格式有误: "+st.plan.badToken;
            else if(st.plan.rounds>1)sub="第 "+(st.round+1)+"/"+st.plan.rounds+" 轮 · 今日 "+st.count+" 次";
            else sub=st.count>0?"今日完成 "+st.count+" 次专注":"点击开始专注";
            txt(sub,cx,contentH*.74f,Math.min(11.5f,contentH*.062f),muted,false,contentW,true);
        }
        void noteTile(){
            String title=ApiData.str(w.options,"title","");
            float top=0;
            if(!title.isEmpty()){heading(title);top=22;}
            String body=w.copy==null?"":w.copy;
            if(body.trim().isEmpty()){txt("空白便签",contentW/2,top+(contentH-top)/2,14,muted,false,contentW,true);return;}
            float fontSize=Math.min(16,Math.max(11,contentH*.11f));
            mediaFont(fontSize,color(w.color,fg),false);
            float lineH=mediaPaint.getTextSize()*1.35f, y=top+lineH*.65f;
            for(String para:body.split("\\r?\\n",-1)){
                String rest=para;
                if(rest.isEmpty()){y+=lineH*.65f;continue;}
                while(!rest.isEmpty()&&y<=contentH-lineH*.2f){
                    int count=mediaPaint.breakText(rest,true,contentW,null);
                    if(count<=0)break;
                    String seg=rest.substring(0,count);
                    canvas.drawText(seg,0,y,mediaPaint);
                    rest=rest.substring(count);
                    y+=lineH;
                }
                if(y>contentH-lineH*.2f)break;
            }
        }
        void airQualityTile(){
            heading(layout.weather.city.isEmpty()?"空气质量":"空气质量 · "+layout.weather.city);
            PanelAirQuality.Snapshot aq=controller.airQualitySnapshot();
            if(aq==null){
                txt(controller.airQualityStatusText(),contentW/2,contentH*.55f,Math.min(14,contentH*.14f),muted,false,contentW,true);
                return;
            }
            int col=PanelAirQuality.color(aq.aqi);
            String val=ApiData.finite(aq.aqi)?String.valueOf(Math.round(aq.aqi)):"—";
            String cat=PanelAirQuality.category(aq.aqi);
            txt(val,0,contentH*.38f,Math.min(36,contentH*.34f),col,true,contentW*.45f,false);
            txt(cat,contentW*.48f,contentH*.32f,Math.min(15,contentH*.15f),col,true,contentW*.52f,false);
            txt("欧标 AQI",contentW*.48f,contentH*.47f,Math.min(10.5f,contentH*.10f),muted,false,contentW*.52f,false);
            String m1="PM2.5 "+PanelAirQuality.fmtUg(aq.pm25)+"  ·  PM10 "+PanelAirQuality.fmtUg(aq.pm10);
            String m2="O₃ "+PanelAirQuality.fmtUg(aq.ozone)+"  ·  NO₂ "+PanelAirQuality.fmtUg(aq.no2)+" μg/m³";
            mediaLine(m1,0,contentH*.72f,Math.min(12,contentH*.12f),fg,false,contentW);
            mediaLine(m2,0,contentH*.89f,Math.min(10.5f,contentH*.10f),muted,false,contentW);
        }
        void sunTile(){
            heading(layout.weather.city.isEmpty()?"日出日落":"日出日落 · "+layout.weather.city);
            PanelWeather.Snapshot wx=controller.weatherSnapshot();
            long now=System.currentTimeMillis();
            PanelSky.MoonInfo moon=moonCache.at(now);
            if(wx==null){
                txt(controller.weatherStatusText(),contentW/2,contentH*.52f,Math.min(13,contentH*.13f),muted,false,contentW,true);
                txt(moon.summary,contentW/2,contentH*.84f,Math.min(11,contentH*.11f),muted,false,contentW,true);
                return;
            }
            PanelSky.SunInfo sun=wx.solarAt(now);
            if(!sun.valid){txt(sun.daylightLeftText,contentW/2,contentH*.52f,Math.min(13,contentH*.13f),muted,false,contentW,true);txt(moon.summary,contentW/2,contentH*.84f,Math.min(11,contentH*.11f),muted,false,contentW,true);return;}
            String uv=PanelSky.uvLabel(sun.uvMax);
            if(!uv.isEmpty()){
                mediaFont(11,0xfff59e0b,true);float uw=mediaPaint.measureText(uv);
                mediaLine(uv,Math.max(contentW*.55f,contentW-uw),9,11,0xfff59e0b,true,contentW*.45f);
            }
            float arcTop=Math.min(22,contentH*.18f), arcH=Math.max(24,contentH*.40f);
            WidgetCanvasDraw.drawSunArc(canvas,p,scratchRect,0,arcTop,contentW,arcH,sun.progress,sun.isDaylight,line,0xfff59e0b,0xfffbbf24);
            float rowY=arcTop+arcH+Math.min(14,contentH*.12f);
            mediaLine("↑ "+sun.sunriseText,0,rowY,Math.min(12,contentH*.11f),fg,true,contentW*.36f);
            txt(sun.daylightLeftText,contentW/2,rowY,Math.min(11.5f,contentH*.10f),muted,false,contentW*.42f,true);
            String ssTxt="↓ "+sun.sunsetText;mediaFont(Math.min(12,contentH*.11f),fg,true);
            float sw=mediaPaint.measureText(ssTxt);
            mediaLine(ssTxt,Math.max(contentW*.64f,contentW-sw),rowY,Math.min(12,contentH*.11f),fg,true,contentW*.36f);
            float footY=Math.min(contentH-8,rowY+Math.max(16,contentH*.16f));
            String foot=sun.totalDaylightText+(sun.totalDaylightText.isEmpty()?"":"  ·  ")+moon.name+" "+moon.litPercent()+"%";
            mediaLine(foot,0,footY,Math.min(10.5f,contentH*.095f),muted,false,contentW);
        }
        void moonTile(){
            heading("月相");
            PanelSky.MoonInfo moon=moonCache.at(System.currentTimeMillis());
            float top=Math.min(22,contentH*.22f), availH=Math.max(24,contentH-top);
            float r=Math.max(12,Math.min(availH*.40f,contentW*.20f));
            float cx=r+6, cy=top+availH*.50f;
            WidgetCanvasDraw.drawMoonDisc(canvas,p,scratchPath,scratchRect,cx,cy,r,moon,0xfffef3c7,blend(bg,fg,.10f),muted);
            float tx=cx+r+12, tw=Math.max(20,contentW-tx);
            mediaLine(moon.name,tx,top+availH*.26f,Math.min(18,availH*.28f),fg,true,tw);
            mediaLine(moon.detail,tx,top+availH*.56f,Math.min(12,availH*.18f),accent,false,tw);
            mediaLine(moon.nextEvent,tx,top+availH*.82f,Math.min(11,availH*.16f),muted,false,tw);
        }
        void deckTile(){
            String title=ApiData.str(w.options,"title","");
            if(title.isEmpty()){
                if(w.type.equals("audio-outputs"))title="音频输出";
                else if(w.type.equals("audio-inputs"))title="麦克风输入";
                else if(w.type.equals("power-plans"))title="电源计划";
                else if(w.type.equals("brightness"))title="显示器亮度";
                else if(w.type.equals("desktops"))title="虚拟桌面";
                else if(w.type.equals("system-keys"))title="锁定与熄屏";
                else title="电源控制";
            }
            heading(title);
            if(w.type.equals("audio-outputs")||w.type.equals("audio-inputs")||w.type.equals("power-plans")){
                if(buttons.isEmpty()){
                    txt(!online?"电脑未连接":!controller.audioFresh()?"正在读取设备列表…":"未检测到可切换设备",contentW/2,contentH*.56f,Math.min(13,contentH*.14f),muted,false,contentW,true);
                }
                return;
            }
            if(w.type.equals("brightness")){
                List<PanelDeckControls.MonitorItem> mons=paintMonitors;
                if(mons.isEmpty()){
                    txt(!online?"电脑未连接":!controller.audioFresh()?"正在读取显示器…":"未检测到显示器",contentW/2,contentH*.56f,Math.min(13,contentH*.14f),muted,false,contentW,true);
                    return;
                }
                float top=20, rowH=(contentH-top)/mons.size();
                float btnW=Math.min(46,contentW*.22f), textW=Math.max(24,contentW-btnW*2-10);
                for(int i=0;i<mons.size();i++){
                    PanelDeckControls.MonitorItem mi=mons.get(i);
                    float y0=top+i*rowH;
                    String right=mi.controllable?(mi.brightness+"%"):"不支持 DDC/CI";
                    mediaLine(mi.name+"  "+right,0,y0+rowH*.34f,Math.min(12,rowH*.34f),mi.controllable?fg:muted,mi.controllable,textW);
                    bar(0,y0+rowH*.66f,textW,Math.min(5,rowH*.16f),mi.controllable?mi.brightness:0,mi.controllable?accent:line);
                }
                return;
            }
            if(w.type.equals("power-controls")){
                boolean allowed=PanelDeckControls.allowPower(controller.audioState());
                txt(allowed?"点按后弹窗二次确认执行":"需在电脑端开启电源控制权限",0,Math.max(24,contentH*.31f),Math.min(11,contentH*.12f),allowed?muted:0xfff59e0b,false,contentW,false);
            }else if(w.type.equals("system-keys")){
                txt("执行前弹窗确认",0,Math.max(24,contentH*.28f),Math.min(11,contentH*.12f),muted,false,contentW,false);
            }
        }
        void focusHistoryTile(){
            heading("专注历史");
            List<PanelPomodoro.DayBar> days=controller.focusHistoryDays();
            double total=0, max=15;
            for(PanelPomodoro.DayBar d:days){total+=d.minutes;if(d.minutes>max)max=d.minutes;}
            String totStr="本周 "+Math.round(total)+" 分钟";
            mediaFont(11,muted,false);
            float tw=mediaPaint.measureText(totStr);
            mediaLine(totStr,Math.max(contentW*.42f,contentW-tw),9,11,muted,false,contentW*.58f);
            float top=26, bottom=contentH-18, chartH=Math.max(12,bottom-top);
            float colW=contentW/Math.max(1,days.size());
            for(int i=0;i<days.size();i++){
                PanelPomodoro.DayBar d=days.get(i);
                float cx=(i+.5f)*colW;
                float bw=Math.max(6,Math.min(24,colW*.52f));
                float bh=d.minutes>0?Math.max(4,(float)(chartH*Math.min(1.0,d.minutes/max))):2;
                int barCol=i==days.size()-1?accent:(d.minutes>0?blend(card,accent,.48f):line);
                rounded(cx-bw/2,bottom-bh,bw,bh,Math.min(5,bw/2),barCol);
                if(d.minutes>=1)txt(String.valueOf(Math.round(d.minutes)),cx,Math.max(top,bottom-bh-8),10,i==days.size()-1?accent:muted,i==days.size()-1,colW-2,true);
                txt(d.label,cx,contentH-7,11,i==days.size()-1?fg:muted,i==days.size()-1,colW-2,true);
            }
        }
        void countdownTile(){
            heading(ApiData.str(w.options,"label","倒计时"));
            long target=PanelDeskTools.parseTargetMillis(ApiData.str(w.options,"target",""));
            long now=System.currentTimeMillis();
            boolean past=target!=Long.MIN_VALUE&&target<now;
            int col=past?0xfff59e0b:color(w.color,accent);
            txt(PanelDeskTools.formatCountdownDelta(target,now),contentW/2,contentH*.50f,Math.min(34,contentH*.32f),col,true,contentW,true);
            txt(PanelDeskTools.formatTargetDate(target),contentW/2,contentH*.84f,Math.min(12,contentH*.12f),muted,false,contentW,true);
        }
        void timerTile(){
            String title=ApiData.str(w.options,"label","倒计时器");
            heading(title);
            PanelDeskTools.QuickTimer qt=controller.quickTimer(widgetKey(),title);
            if(qt==null||!qt.active()){
                txt("选择预设时长开始",contentW/2,Math.max(22,contentH*.23f),Math.min(12,contentH*.11f),muted,false,contentW,true);
                return;
            }
            long now=System.currentTimeMillis();
            int tc=color(w.color,0xfff59e0b);
            float r=Math.max(12,Math.min(contentW*.32f,contentH*.27f)), cx=contentW/2f, cy=contentH*.44f;
            ring(cx,cy,r,qt.progressPercent(now),tc,Math.max(3.5f,r*.11f));
            txt(PanelPomodoro.formatCountdown(qt.remainingMs(now)),cx,cy,Math.min(26,r*.52f),fg,true,r*1.7f,true);
        }
        void stopwatchTile(){
            heading("秒表");
            PanelDeskTools.StopwatchState sw=controller.stopwatch(widgetKey());
            if(sw==null)return;
            long now=System.currentTimeMillis();
            txt(PanelDeskTools.formatStopwatch(sw.elapsedMs(now)),contentW/2,contentH*.30f,Math.min(32,contentH*.22f),sw.running()?accent:fg,true,contentW,true);
            if(!sw.laps.isEmpty()&&contentH>=110){
                int show=Math.min(3,sw.laps.size());
                float top=contentH*.74f, rowH=(contentH-top)/show;
                for(int i=0;i<show;i++){
                    int idx=sw.laps.size()-1-i;
                    float y=top+(i+.5f)*rowH;
                    txt("#"+(idx+1),4,y,Math.min(11,rowH*.68f),muted,false,contentW*.3f,false);
                    String t=PanelDeskTools.formatStopwatch(sw.laps.get(idx));
                    txt(t,contentW*.66f,y,Math.min(11,rowH*.68f),fg,false,contentW*.64f,true);
                }
            }
        }
        void counterTile(){
            heading(ApiData.str(w.options,"label","计数器"));
            PanelDeskTools.CounterState ct=controller.counter(widgetKey(),w.options);
            if(ct==null)return;
            txt(ct.displayValue(),contentW/2,contentH*.43f,Math.min(44,contentH*.36f),color(w.color,fg),true,contentW,true);
        }
        void checklistTile(){
            heading(ApiData.str(w.options,"title","今日清单"));
            List<String> items=PanelDeskTools.parseLines(w.options,"items");
            PanelDeskTools.ChecklistState cl=controller.checklist(widgetKey(),w.options);
            int done=cl==null?0:cl.doneCount(items.size());
            String sub=done+" / "+items.size();
            mediaFont(11,done==items.size()&&items.size()>0?0xff22c55e:muted,true);
            float sw=mediaPaint.measureText(sub);
            mediaLine(sub,Math.max(contentW*.55f,contentW-sw),9,11,done==items.size()&&items.size()>0?0xff22c55e:muted,true,contentW*.45f);
            if(items.isEmpty())txt("请在电脑端添加清单项",contentW/2,contentH*.56f,13,muted,false,contentW,true);
        }
        void batteriesTile(){
            heading(ApiData.str(w.options,"title","设备电量"));
            int low=PanelLayout.bound(w.options.optInt("low",20),5,50);
            List<String> names=new ArrayList<String>();
            List<Integer> levels=new ArrayList<Integer>();
            List<Boolean> charges=new ArrayList<Boolean>();
            JSONArray devs=ApiData.arr(controller.batteriesData(),"devices");
            for(int i=0;i<devs.length()&&names.size()<6;i++){
                JSONObject d=devs.optJSONObject(i);if(d==null)continue;
                int lv=d.optInt("level",-1);if(lv<0)continue;
                names.add(ApiData.str(d,"name","设备"));levels.add(PanelLayout.bound(lv,0,100));charges.add(d.optBoolean("charging",false));
            }
            if(w.options.optBoolean("phone",true)){
                Intent b=battery();
                int lv=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1), sc=b==null?0:b.getIntExtra(BatteryManager.EXTRA_SCALE,0);
                if(sc>0&&lv>=0){
                    names.add("本机");levels.add(PanelLayout.bound(Math.round(lv*100f/sc),0,100));
                    charges.add(b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0);
                }
            }
            if(names.isEmpty()){txt("暂无无线设备电量数据",contentW/2,contentH*.56f,13,muted,false,contentW,true);return;}
            float top=22, rowH=(contentH-top)/names.size();
            for(int i=0;i<names.size();i++){
                int lv=levels.get(i);boolean chg=charges.get(i);
                int col=lv<=low?0xffef4444:lv<=low*2?0xfff59e0b:0xff22c55e;
                float cy=top+(i+.5f)*rowH;
                txt(names.get(i),0,cy,Math.min(13,rowH*.48f),fg,false,contentW*.32f,false);
                bar(contentW*.34f,cy-Math.max(2,rowH*.14f),contentW*.44f,Math.max(4,rowH*.28f),lv,col);
                txt((chg?"⚡":"")+lv+"%",contentW*.82f,cy,Math.min(12.5f,rowH*.48f),col,true,contentW*.18f,false);
            }
        }
        void appsTile(){
            heading(ApiData.str(w.options,"title","应用启动"));
            if(buttons.isEmpty()){
                JSONObject ad=controller.appsData();
                String msg=ad==null?"正在读取电脑应用…":!ad.optBoolean("canOpen",false)?"需在电脑端保存应用组件以启用":"暂无可启动应用";
                txt(msg,contentW/2,contentH*.56f,13,muted,false,contentW,true);
            }
        }
        void mediaModesTile(){
            heading(ApiData.str(w.options,"title","播放模式"));
            JSONObject pl=PanelControl.mediaPlayer(controller.audioState(),w.options);
            String name=pl==null?"未检测到可控制播放器":ApiData.str(pl,"title",ApiData.str(pl,"name","当前播放器"));
            mediaLine(name,0,contentH*.36f,Math.min(13.5f,contentH*.18f),pl==null?muted:fg,pl!=null,contentW);
        }
        void stocksTile(){
            PanelStocks.Snapshot snap=controller.stocksSnapshot();
            boolean greenUp=PanelStocks.isGreenUp(w.options);
            boolean chartMode=PanelStocks.isChartMode(w.options);
            if(snap==null){
                heading("股票");
                txt(online?"正在读取股票行情…":"离线 · 等待连接",contentW/2,contentH*.56f,Math.min(13,contentH*.16f),muted,false,contentW,true);
                return;
            }
            if(snap.quotes.isEmpty()){
                heading("股票");
                String msg=!snap.error.isEmpty()?"行情暂不可用 · 点按重试":"请在电脑端配置自选股";
                txt(msg,contentW/2,contentH*.56f,Math.min(13,contentH*.16f),muted,false,contentW,true);
                return;
            }
            if(chartMode){
                int[] rc=PanelStocks.parseGrid(w.options);
                float top=snap.error.isEmpty()?0f:14f;
                int[] fit=PanelStocks.fitGrid(rc[0],rc[1],snap.quotes.size(),contentW,Math.max(12f,contentH-top));
                int rows=fit[0], cols=fit[1], n=fit[2];
                float gap=n>1?Math.min(5f,Math.min(contentW,contentH)*.03f):0f;
                if(!snap.error.isEmpty())txt("部分行情可能非最新",0,6,10,0xfff59e0b,false,contentW,false);
                float cellW=(contentW-gap*(cols-1))/cols;
                float cellH=(contentH-top-gap*(rows-1))/rows;
                for(int i=0;i<n;i++){
                    PanelStocks.Quote q=snap.quotes.get(i);
                    float x=(i%cols)*(cellW+gap), y=top+(i/cols)*(cellH+gap);
                    if(n>1){
                        rounded(x,y,cellW,cellH,6,blend(card,fg,.04f));
                        p.setColor(line);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.6f);
                        scratchRect.set(x+.3f,y+.3f,x+cellW-.3f,y+cellH-.3f);
                        canvas.drawRoundRect(scratchRect,6,6,p);
                        p.setStyle(Paint.Style.FILL);
                    }
                    float padIn=Math.min(5f,cellW*.06f);
                    float headH=Math.max(13f,Math.min(18f,cellH*.28f));
                    int qCol=PanelStocks.quoteColor(q.changePct,greenUp,muted);
                    String pctStr=PanelStocks.formatPct(q.changePct);
                    float headFont=Math.max(8f,Math.min(12f,headH*.68f));
                    mediaFont(headFont,qCol,true);
                    float pw=Math.min(cellW*.48f,mediaPaint.measureText(pctStr));
                    mediaLine(q.displayName(),x+padIn,y+headH*.55f,headFont,fg,true,Math.max(8f,cellW-padIn*2-pw-4));
                    mediaLine(pctStr,x+cellW-padIn-pw,y+headH*.55f,headFont,qCol,true,pw+2);

                    float gx=x+padIn, gy=y+headH+2, gw=Math.max(6f,cellW-padIn*2), gh=Math.max(6f,cellH-headH-padIn-2);
                    PanelStocks.MinuteSeries ms=controller.stockMinutes(q.code);
                    if(ms==null||ms.size()<2){
                        String priceStr=PanelStocks.formatPrice(q.price);
                        txt(priceStr,gx+gw/2,gy+gh*.45f,Math.min(20,gh*.44f),qCol,true,gw,true);
                        if(gh>=26)txt(ms!=null&&ms.error?"休市 / 暂无分时":"分时加载中…",gx+gw/2,gy+gh*.82f,Math.min(10,gh*.22f),muted,false,gw,true);
                        continue;
                    }
                    double prev=ms.prevClose>0?ms.prevClose:ms.prices[0];
                    double last=ms.prices[ms.size()-1];
                    double lo=prev, hi=prev;
                    for(int k=0;k<ms.size();k++){if(ms.prices[k]<lo)lo=ms.prices[k];if(ms.prices[k]>hi)hi=ms.prices[k];}
                    double span=(hi-lo);if(span<=0)span=Math.max(Math.abs(hi)*0.001,1.0);
                    float padY=gh*.10f, plotH=Math.max(2f,gh-padY*2);
                    int lineCol=PanelStocks.trendColor(last,prev,greenUp);
                    float baseY=gy+padY+plotH*(float)(1.0-(prev-lo)/span);
                    for(float dx=0;dx<gw;dx+=6f)stroke(gx+dx,baseY,Math.min(gx+gw,gx+dx+3f),baseY,.7f,blend(bg,fg,.35f));
                    scratchPath.reset();scratchPath2.reset();
                    float firstX=gx+PanelStocks.xFraction(q.code,ms.times[0],0,ms.size())*gw;
                    float lastX=firstX;
                    for(int k=0;k<ms.size();k++){
                        float px=gx+PanelStocks.xFraction(q.code,ms.times[k],k,ms.size())*gw;
                        float py=gy+padY+plotH*(float)(1.0-(ms.prices[k]-lo)/span);
                        if(k==0){scratchPath.moveTo(px,py);scratchPath2.moveTo(px,baseY);scratchPath2.lineTo(px,py);}
                        else{scratchPath.lineTo(px,py);scratchPath2.lineTo(px,py);}
                        lastX=px;
                    }
                    scratchPath2.lineTo(lastX,baseY);scratchPath2.close();
                    fill((lineCol&0x00ffffff)|0x2e000000);canvas.drawPath(scratchPath2,p);
                    p.setColor(lineCol);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1.2f,1.5f));p.setStrokeJoin(Paint.Join.ROUND);
                    canvas.drawPath(scratchPath,p);p.setStyle(Paint.Style.FILL);
                    String lastStr=PanelStocks.formatPrice(last);
                    float pf=Math.max(8f,Math.min(11f,gh*.22f));
                    mediaFont(pf,lineCol,true);
                    float lw=Math.min(gw,mediaPaint.measureText(lastStr));
                    mediaLine(lastStr,gx+gw-lw,gy+gh-pf*.45f,pf,lineCol,true,lw+1);
                }
            }else{
                heading("股票");
                if(!snap.error.isEmpty()){
                    mediaFont(10,0xfff59e0b,false);
                    String st="可能非最新";float sw=mediaPaint.measureText(st);
                    mediaLine(st,Math.max(contentW*.5f,contentW-sw),9,10,0xfff59e0b,false,contentW*.5f);
                }
                float top=21, avail=Math.max(12,contentH-top);
                int maxRows=PanelStocks.visibleRows(snap.quotes.size(),avail);
                float rowH=avail/Math.max(1,maxRows);
                for(int i=0;i<maxRows&&i<snap.quotes.size();i++){
                    PanelStocks.Quote q=snap.quotes.get(i);
                    float cy=top+(i+.5f)*rowH;
                    int qCol=PanelStocks.quoteColor(q.changePct,greenUp,muted);
                    String priceStr=PanelStocks.formatPrice(q.price);
                    String pctStr=PanelStocks.formatPct(q.changePct);
                    boolean stacked=contentW<168&&rowH>=34;
                    if(stacked){
                        float nameF=Math.min(14.5f,rowH*.34f), numF=Math.min(13f,rowH*.30f);
                        mediaFont(numF,fg,true);
                        float rw=Math.max(mediaPaint.measureText(priceStr),mediaPaint.measureText(pctStr));
                        float rightCol=Math.min(contentW*.48f,rw+4);
                        mediaLine(q.displayName(),0,cy,nameF,fg,true,Math.max(10f,contentW-rightCol-6));
                        mediaFont(numF,fg,true);
                        float pw=mediaPaint.measureText(priceStr);
                        mediaLine(priceStr,Math.max(0,contentW-pw),cy-rowH*.20f,numF,fg,true,rightCol);
                        mediaFont(numF*.92f,qCol,true);
                        float cw=mediaPaint.measureText(pctStr);
                        mediaLine(pctStr,Math.max(0,contentW-cw),cy+rowH*.21f,numF*.92f,qCol,true,rightCol);
                    }else{
                        float f=Math.min(13.5f,rowH*.46f);
                        mediaFont(f,qCol,true);
                        float pctW=Math.min(contentW*.30f,mediaPaint.measureText(pctStr)+2);
                        mediaFont(f,fg,false);
                        float priceW=Math.min(contentW*.32f,mediaPaint.measureText(priceStr)+2);
                        float colGap=Math.max(8f,contentW*.045f);
                        float pctX=contentW-pctW;
                        float priceX=Math.max(contentW*.36f,pctX-colGap-priceW);
                        float nameW=Math.max(12f,priceX-colGap);
                        mediaLine(q.displayName(),0,cy,f,fg,true,nameW);
                        mediaLine(priceStr,priceX,cy,f,fg,false,priceW);
                        mediaLine(pctStr,pctX,cy,f,qCol,true,pctW);
                    }
                    if(i<maxRows-1)stroke(0,top+(i+1)*rowH,contentW,top+(i+1)*rowH,.5f,line);
                }
            }
        }
        String statMeta(String k){
            JSONObject pc=ApiData.obj(state,"pc"),g=PanelMetrics.gpu(state);
            if(k.equals("cpu")){double t=ApiData.num(pc,"cpuTemp");return ApiData.finite(t)?ApiData.degree(t):"";}
            if(k.equals("gpu")){double t=ApiData.num(g,"temp");return ApiData.finite(t)?ApiData.degree(t):"";}
            if(k.equals("ram")){double a=ApiData.num(pc,"ramUsedGb"),b=ApiData.num(pc,"ramTotalGb");return ApiData.finite(a)&&ApiData.finite(b)?ApiData.gb(a)+" / "+ApiData.gb(b)+" GB":"";}
            if(k.equals("net")||k.equals("down"))return "上传 "+ApiData.rate(ApiData.num(pc,"netUpBps"));
            return "";
        }
        void metric(){
            String k=w.metric;if(w.type.equals("gauge")){
                float r=Math.max(1,Math.min(contentW*.36f,contentH*.30f)),cy=contentH*.52f;
                double n=sample(k),pct=percent(k)?n:k.endsWith("temp")||k.equals("hotspot")?n:Double.NaN;
                if(!ApiData.finite(pct)&&ApiData.finite(n)){double max=1;for(int i=0;i<this.n;i++)if(ApiData.finite(history[0][i]))max=Math.max(max,history[0][i]*1.2);pct=n*100/max;}
                heading(label(k));ring(contentW/2,cy,r,pct,color(w.color,metricColor(k)),Math.max(3,r*.13f));
                txt(value(k),contentW/2,cy,Math.min(23,r*.64f),fg,true,2*r-4,true);return;
            }
            if(w.type.equals("chart")){
                float each=contentW/w.chartMetrics.size();for(int i=0;i<w.chartMetrics.size();i++){
                    String key=w.chartMetrics.get(i);txt(label(key),i*each,8,11,metricColor(key),true,each-2,false);
                    txt(value(key),i*each,27,17,fg,true,each-2,false);}
                graph(0,Math.min(43,contentH*.45f),contentW,Math.max(4,contentH-Math.min(43,contentH*.45f)),true);
            }else{
                txt(w.title.equals(w.type)?label(k):w.title,0,contentH*.14f,Math.min(12,contentH*.17f),metricColor(k),true,contentW,false);
                String meta=statMeta(k); boolean hasMeta=!meta.isEmpty()&&contentH>40; float chartTop=contentH*(hasMeta?.73f:.57f); graph(0,chartTop,contentW,contentH-chartTop,false);
                txt(value(k),0,contentH*.40f,Math.min(30,contentH*.37f),fg,true,contentW,false);
                if(hasMeta)txt(meta,0,contentH*.61f,Math.min(11,contentH*.14f),muted,false,contentW,false);
            }
        }
        void graph(float x,float y,float width,float height,boolean gridlines){
            if(n<2||height<2)return;if(gridlines)for(int i=0;i<3;i++)stroke(x,y+height*i/2,x+width,y+height*i/2,.5f,line);
            for(int i=0;i<history.length;i++){
                String k=w.type.equals("chart")?w.chartMetrics.get(i):w.metric;double[] a=history[i];double peak=percent(k)||k.endsWith("temp")?100:1;
                for(int j=0;j<n;j++)if(ApiData.finite(a[j]))peak=Math.max(peak,a[j]*1.05);
                int col=color(w.color,metricColor(k));
                if(w.type.equals("stat")){
                    WidgetCanvasDraw.drawStatArea(canvas,p,scratchPath,historyTimes,a,n,peak,x,y,width,height,col);
                }
                for(int j=1;j<n;j++)if(ApiData.finite(a[j-1])&&ApiData.finite(a[j])){
                    float span=Math.max(1f,historyTimes[n-1]-historyTimes[0]);
                    float x1=x+(historyTimes[j-1]-historyTimes[0])*width/span,x2=x+(historyTimes[j]-historyTimes[0])*width/span;
                    stroke(x1,y+height*(1-(float)(a[j-1]/peak)),x2,y+height*(1-(float)(a[j]/peak)),1.5f,col);
                }
            }
        }
        List<JSONObject> providers(){
            List<JSONObject> out=new ArrayList<JSONObject>();JSONArray a=ApiData.arr(quota,"providers"), allow=w.options.optJSONArray("providers");
            for(int i=0;i<a.length();i++){JSONObject v=a.optJSONObject(i);if(v==null)continue;String id=v.optString("id");
                boolean include=allow==null||allow.length()==0; if(allow!=null)for(int j=0;j<allow.length();j++)if(id.equals(allow.optString(j)))include=true;
                if(w.type.equals("quotaring"))include=id.equals(w.options.optString("provider","claude"));
                if(include)out.add(v);
            }return out;
        }
        String reset(JSONObject limit){
            long when=limit.optLong("resetsAt",0);
            if(when<=0)return ApiData.str(limit,"resetDescription","—");
            scratchDate.setTime(when);return fmtMonthDayHM.format(scratchDate);
        }
        String remainTime(JSONObject q){long when=q==null?0:q.optLong("resetsAt",0);return PanelFormat.countdown(when,System.currentTimeMillis());}
        int quotaColor(double used){return !ApiData.finite(used)?muted:used>=90?0xffef7770:used>=75?0xfff59e0b:accent;}
        void quotas(){
            List<JSONObject> list=providers();if(list.isEmpty()){heading("AI 额度");txt("暂无可用额度数据",contentW/2,contentH/2,18,muted,false,contentW,true);return;}
            if(w.type.equals("quotaring")){
                JSONObject v=list.get(0);JSONObject q=ApiData.arr(v,"limits").optJSONObject(w.options.optInt("limit",0));
                heading(ApiData.str(v,"name","AI")+" · "+ApiData.str(q,"label","额度"));double used=ApiData.num(q,"percent"),left=PanelFormat.remaining(used);
                float r=Math.min(contentW*.35f,contentH*.29f),cy=contentH*.50f;
                ring(contentW/2,cy,r,left,quotaColor(used),Math.max(3,r*.14f));
                txt(ApiData.pct(left),contentW/2,cy,Math.min(24,r*.64f),fg,true,r*2,true);
                 if(q!=null)txt(controller.quotaStatus(v)+" · "+remainTime(q),contentW/2,contentH*.92f,10,muted,false,contentW,true);return;
            }
            int configured=w.options.optInt("pageSize",2),count=Math.min(list.size(),configured<=0?Math.min(6,list.size()):Math.max(1,configured));
            int start=0;if(w.options.optBoolean("rotate",true)&&list.size()>count)start=(int)((System.currentTimeMillis()/Math.max(2,w.options.optInt("rotateInterval",8))/1000L)*count%list.size());
            boolean summary=count==1&&contentW>270&&contentH>=145;
            float cw=contentW/count;
            for(int i=0;i<count;i++){
                JSONObject v=list.get((start+i)%list.size());float x=i*cw+3,ww=cw-6;
                txt(ApiData.str(v,"name","AI")+"  "+ApiData.str(v,"plan",""),x,contentH*.09f,Math.min(23,contentH*.13f),fg,true,ww,false);
                JSONArray limits=ApiData.arr(v,"limits");int m=Math.min(limits.length(),5);
                int cols=count==1&&m==2&&ww>270?2:1,rows=Math.max(1,(m+cols-1)/cols);
                float top=contentH*.18f, available=contentH*(summary?.51f:.66f), slot=available/rows, cardW=ww/cols;
                for(int j=0;j<m;j++){JSONObject q=limits.optJSONObject(j);if(q==null)continue;
                    double used=ApiData.num(q,"percent"),left=PanelFormat.remaining(used);int color=quotaColor(used);
                    float xx=x+(j%cols)*cardW+3,yy=top+(j/cols)*slot+3,ch=slot-6,wi=cardW-6,pad=Math.min(12,wi*.06f);
                    if(ch<=4||wi<=6)continue;
                    rounded(xx,yy,wi,ch,10,blend(card,fg,.055f));float ix=xx+pad,max=wi-2*pad;
                    if(ch>=62){
                        txt(ApiData.str(q,"label","额度")+" · 剩余",ix,yy+ch*.15f,Math.min(14,ch*.14f),muted,true,max,false);
                        txt(ApiData.pct(left),ix,yy+ch*.38f,Math.min(48,ch*.29f),color,true,max,false);
                        bar(ix,yy+ch*.56f,max,Math.max(3,Math.min(9,ch*.075f)),left,color);
                        txt("已用 "+ApiData.pct(used),ix,yy+ch*.72f,Math.min(13,ch*.13f),muted,false,max,false);
                        txt(remainTime(q)+(q.optLong("resetsAt",0)>0?" · "+reset(q):""),ix,yy+ch*.88f,Math.min(12,ch*.12f),fg,false,max,false);
                    }else{
                        txt(ApiData.str(q,"label","额度")+" 剩余 "+ApiData.pct(left),ix,yy+ch*.22f,Math.min(15,ch*.34f),color,true,max,false);
                        bar(ix,yy+ch*.46f,max,Math.max(2,ch*.12f),left,color);
                        txt(remainTime(q),ix,yy+ch*.82f,Math.min(11,ch*.26f),muted,false,max,false);
                    }
                }
                long ts=v.optLong("updatedAt",0);String dt="—";if(ts>0){scratchDate.setTime(ts);dt=fmtHMS.format(scratchDate);}
                 String prefix=controller.quotaStatus(v)+" · ";
                txt(prefix+"更新 "+dt+(ApiData.str(v,"error","").isEmpty()?"":" · 数据源异常"),x,contentH*.93f,12,muted,false,ww*(count==1?.60f:1f),false);
            }
            if(summary)aiSummary();
        }
        void aiSummary(){
            JSONArray sessions=ApiData.arr(work,"sessions");long now=System.currentTimeMillis();int busy=0,wait=0;
            for(int i=0;i<sessions.length();i++){JSONObject x=sessions.optJSONObject(i);if(x==null)continue;String st=x.optString("status");boolean fresh=new PanelAi.Session(x.optString("id"),"",st,x.optBoolean("recent",true),x.optLong("heartbeat",0)).fresh(now);if(!fresh)continue;if(st.equals("waiting"))wait++;else if(PanelAi.active(st))busy++;}
            float y=contentH*.71f,h=contentH*.13f;rounded(3,y,contentW-6,h,7,blend(card,fg,.045f));
            String first=controller.aiWorkFresh()?("AI 会话  "+busy+" 运行 · "+wait+" 等待"+(sessions.length()==0?" · Agent 暂无会话":"")):"AI 会话 · 数据未更新";
            txt(first,13,y+h*.34f,Math.min(13,h*.36f),wait>0&&controller.aiWorkFresh()?0xfff59e0b:fg,true,contentW-26,false);
            JSONObject codex=null;for(int i=0;i<providers().size();i++){JSONObject c=providers().get(i).optJSONObject("codex");if(c!=null){codex=c;break;}}
            String line2=codex!=null?("最近记录："+ApiData.str(codex,"model","—")+" · 上下文 "+ApiData.pct(PanelAi.contextPercent(ApiData.num(codex,"lastInput"),ApiData.num(codex,"contextWindow")))):"点详情查看会话与 Token";
            txt(line2,13,y+h*.75f,Math.min(11,h*.30f),muted,false,contentW-26,false);
        }
        void analog(){
            String zone=w.options.optString("zone",""),name=w.options.optString("label","");Calendar time=Calendar.getInstance(zone.isEmpty()?TimeZone.getDefault():TimeZone.getTimeZone(zone));
            if(!name.isEmpty())heading(name);
            float radius=Math.min(contentW*.42f,contentH*.42f),cx=contentW/2,cy=contentH*.54f;ring(cx,cy,radius,0,line,1.3f);
            for(int i=0;i<60;i++){double a=i*Math.PI/30;float r1=radius*(i%5==0?.85f:.94f);
                stroke(cx+(float)Math.sin(a)*r1,cy-(float)Math.cos(a)*r1,cx+(float)Math.sin(a)*radius,cy-(float)Math.cos(a)*radius,i%5==0?2f:.6f,muted);}
            if(w.options.optBoolean("numbers"))for(int i=3;i<=12;i+=3){double a=i*Math.PI/6;txt(""+i,cx+(float)Math.sin(a)*radius*.66f,cy-(float)Math.cos(a)*radius*.66f,Math.min(14,radius*.17f),fg,true,radius*.5f,true);}
            double seconds=time.get(Calendar.SECOND),mins=time.get(Calendar.MINUTE)+seconds/60,hours=time.get(Calendar.HOUR)+mins/60;
            hand(cx,cy,radius*.48f,hours/12,fg,4);hand(cx,cy,radius*.68f,mins/60,fg,2.5f);
            if(w.options.optBoolean("seconds",true))hand(cx,cy,radius*.77f,seconds/60,accent,1.1f);
            fill(accent);canvas.drawCircle(cx,cy,3,p);
        }
        void hand(float x,float y,float r,double f,int color,float width){double a=f*Math.PI*2;stroke(x,y,x+(float)Math.sin(a)*r,y-(float)Math.cos(a)*r,width,color);}
        void calendar(){
            Calendar now=Calendar.getInstance(),first=(Calendar)now.clone();int today=now.get(Calendar.DAY_OF_MONTH);
            first.set(Calendar.DAY_OF_MONTH,1);int start=layout.weekStart.equals("sunday")?Calendar.SUNDAY:Calendar.MONDAY;
            int offset=(first.get(Calendar.DAY_OF_WEEK)-start+7)%7,days=first.getActualMaximum(Calendar.DAY_OF_MONTH);
            heading(fmtMonthCn.format(now.getTime()));
            String[] weekdays=layout.weekStart.equals("sunday")?new String[]{"日","一","二","三","四","五","六"}:new String[]{"一","二","三","四","五","六","日"};
            float cell=contentW/7f,h=(contentH-18)/7f;
            for(int j=0;j<7;j++)txt(weekdays[j],(j+.5f)*cell,18+h*.5f,Math.min(11,h*.65f),muted,true,cell,true);
            for(int d=1;d<=days;d++){int k=offset+d-1;float x=(k%7+.5f)*cell,y=18+(1+k/7+.5f)*h;
                if(d==today){float r=Math.min(cell,h)*.40f;fill(accent);canvas.drawCircle(x,y,r,p);}
                txt(""+d,x,y,Math.min(13,h*.68f),d==today?0xff071711:fg,d==today,cell,true);}
        }
        void worldclock(){
            heading("世界时钟");JSONArray zones=w.options.optJSONArray("zones");
            if(zones==null)zones=new JSONArray(Arrays.asList("London=Europe/London","New York=America/New_York","Tokyo=Asia/Tokyo","Beijing=Asia/Shanghai"));
            int n=Math.min(8,zones.length());if(n==0)return;int cols=contentW>240?Math.min(4,n):Math.min(2,n),rows=(n+cols-1)/cols;
            float cw=contentW/cols,ch=(contentH-20)/rows;
            scratchDate.setTime(System.currentTimeMillis());
            SimpleDateFormat wf=layout.hour12?fmtWorld12:fmtWorld24;
            for(int i=0;i<n;i++){String raw=zones.optString(i),name=raw,zone=raw;int at=raw.indexOf('=');if(at>=0){name=raw.substring(0,at);zone=raw.substring(at+1);}
                TimeZone tz=TimeZone.getTimeZone(zone.trim());boolean valid=!tz.getID().equals("GMT")||zone.equals("GMT")||zone.startsWith("GMT")||zone.equals("UTC")||zone.equals("Etc/GMT");
                wf.setTimeZone(tz);
                float x=(i%cols+.5f)*cw,y=20+(i/cols)*ch;
                txt(name,x,y+ch*.24f,Math.min(13,ch*.23f),muted,true,cw-4,true);
                txt(valid?wf.format(scratchDate):"—",x,y+ch*.64f,Math.min(28,ch*.36f),fg,true,cw-4,true);
            }
        }
        void batteryTile(){
            Intent b=battery();heading("手机电量");int level=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b==null?0:b.getIntExtra(BatteryManager.EXTRA_SCALE,0);
            double pct=scale>0&&level>=0?level*100.0/scale:Double.NaN;
            int c=ApiData.finite(pct)&&pct<20?0xffef7770:accent;float r=Math.min(contentW*.34f,contentH*.26f),cy=contentH*.49f;
            ring(contentW/2,cy,r,pct,c,Math.max(3,r*.13f));txt(ApiData.pct(pct),contentW/2,cy,Math.min(26,r*.66f),fg,true,r*2,true);
            int plugged=b==null?0:b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0),temp=b==null?0:b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0);
            txt((plugged!=0?"已接电源":"未接电源")+(temp>0?" · "+String.format(Locale.US,"%.1f°C",temp/10f):""),contentW/2,contentH*.89f,11,muted,false,contentW,true);
        }
        void gpuTile(){
            int adapter=w.options.optInt("adapter",0);JSONObject g=ApiData.arr(pc(),"gpus").optJSONObject(adapter);
            if(g==null&&adapter==0)g=gpu();if(g==null)g=new JSONObject();
            heading(ApiData.str(g,"name","GPU"));String[] labels={"负载","温度","功耗","显存","频率","风扇"};
            String[] vals={ApiData.pct(ApiData.num(g,"util")),ApiData.degree(ApiData.num(g,"temp")),number(ApiData.num(g,"power")," W"),ApiData.pct(ApiData.ratio(ApiData.num(g,"vramUsed"),ApiData.num(g,"vramTotal"))),number(ApiData.num(g,"clock")," MHz"),ApiData.pct(ApiData.num(g,"fan"))};
            int cols=contentW>150?2:1,rows=(labels.length+cols-1)/cols;float cw=contentW/cols,ch=(contentH-22)/rows;
            for(int i=0;i<labels.length;i++){float x=i%cols*cw,y=22+i/cols*ch;txt(labels[i],x,y+ch*.2f,Math.min(11,ch*.30f),muted,false,cw-6,false);txt(vals[i],x,y+ch*.68f,Math.min(20,ch*.44f),i==0?accent:fg,true,cw-6,false);}
        }
        String number(double v,String suffix){return ApiData.finite(v)?Math.round(v)+suffix:"—";}
        void timeProgress(){
            heading("时间进度");Calendar now=Calendar.getInstance();double day=(now.get(Calendar.HOUR_OF_DAY)*3600+now.get(Calendar.MINUTE)*60+now.get(Calendar.SECOND))/86400.0;
            int start=layout.weekStart.equals("sunday")?Calendar.SUNDAY:Calendar.MONDAY;
            double week=((now.get(Calendar.DAY_OF_WEEK)-start+7)%7+day)/7;
            double month=(now.get(Calendar.DAY_OF_MONTH)-1+day)/now.getActualMaximum(Calendar.DAY_OF_MONTH),year=(now.get(Calendar.DAY_OF_YEAR)-1+day)/now.getActualMaximum(Calendar.DAY_OF_YEAR);
            String[] names={"今天","本周","本月","今年"};double[] vals={day*100,week*100,month*100,year*100};float row=(contentH-20)/4;
            for(int i=0;i<4;i++){float y=20+i*row;txt(names[i],0,y+row*.25f,Math.min(12,row*.45f),muted,false,contentW*.21f,false);bar(contentW*.25f,y+row*.12f,contentW*.52f,Math.max(2,row*.3f),vals[i],accent);txt(ApiData.pct(vals[i]),contentW*.81f,y+row*.25f,Math.min(12,row*.45f),fg,true,contentW*.19f,false);}
        }
        void meters(){
            heading("内存与磁盘");
            List<String> names=new ArrayList<String>();List<Double> values=new ArrayList<Double>();
            for(String k:new String[]{"ram","swap","vram"}){double a=sample(k);if(ApiData.finite(a)){names.add(label(k));values.add(a);}}
            JSONArray disks=ApiData.arr(pc(),"disks");for(int i=0;i<Math.min(disks.length(),4);i++){JSONObject d=disks.optJSONObject(i);if(d==null)continue;double a=ApiData.ratio(ApiData.num(d,"usedGb"),ApiData.num(d,"totalGb"));names.add(ApiData.str(d,"name","Disk"));values.add(a);}
            float row=(contentH-22)/Math.max(1,names.size());
            for(int i=0;i<names.size();i++){float y=22+i*row;txt(names.get(i),0,y+row*.25f,Math.min(12,row*.5f),fg,false,contentW*.2f,false);bar(contentW*.24f,y+row*.12f,contentW*.55f,Math.max(2,row*.32f),values.get(i),metricColor(i==0?"ram":"down"));txt(ApiData.pct(values.get(i)),contentW*.83f,y+row*.25f,Math.min(12,row*.5f),fg,true,contentW*.17f,false);}
        }

        void github(){
            heading("GitHub");JSONObject g=ApiData.obj(work,"github");
            String user=ApiData.str(g,"user","");
            if(user.isEmpty()){txt("GitHub 尚未连接",contentW/2,contentH*.46f,17,muted,false,contentW,true);return;}
            txt(user,0,contentH*.23f,18,fg,true,contentW,false);
            txt("通知  "+ApiData.str(g,"notifications","—"),0,contentH*.45f,15,fg,false,contentW,false);
            txt("待审查  "+ApiData.arr(g,"reviewRequests").length(),0,contentH*.65f,15,fg,false,contentW,false);
            txt("我的 PR  "+ApiData.arr(g,"myPrs").length(),0,contentH*.83f,15,fg,false,contentW,false);
        }
        void processes(){
            final boolean byMem=w.options.optString("sort","cpu").equals("mem");
            heading("进程监控 · "+(byMem?"内存":"CPU")+" 排序 · 只读");
            JSONArray a=ApiData.arr(procs,"groups");List<JSONObject> groups=new ArrayList<JSONObject>();
            for(int i=0;i<Math.min(a.length(),150);i++){JSONObject g=a.optJSONObject(i);if(g!=null)groups.add(g);}
            if(groups.isEmpty()){txt("Agent 暂无进程数据",contentW/2,contentH*.48f,17,muted,false,contentW,true);return;}
            Collections.sort(groups,new Comparator<JSONObject>(){public int compare(JSONObject a,JSONObject b){
                double x=ApiData.num(a,byMem?"memMb":"cpu"),y=ApiData.num(b,byMem?"memMb":"cpu");return Double.compare(ApiData.finite(y)?y:-1,ApiData.finite(x)?x:-1);}});
            int count=Math.min(groups.size(),Math.max(1,(int)(contentH-26)/28));float row=(contentH-24)/count;
            for(int i=0;i<count;i++){JSONObject g=groups.get(i);float y=24+i*row;
                txt(ApiData.str(g,"name","—"),0,y+row*.37f,14,fg,true,contentW*.45f,false);
                txt("CPU "+ApiData.pct(ApiData.num(g,"cpu")),contentW*.5f,y+row*.37f,13,accent,false,contentW*.24f,false);
                double mem=ApiData.num(g,"memMb");txt(ApiData.finite(mem)?Math.round(mem)+" MB":"—",contentW*.77f,y+row*.37f,13,muted,false,contentW*.23f,false);
                if(i<count-1)stroke(0,y+row,contentW,y+row,.5f,line);
            }
        }
        void shortcutGrid(){
            if(!w.type.equals("button"))heading("快捷控制");
            if(buttons.isEmpty())txt("尚未配置快捷指令",contentW/2,contentH/2,15,muted,false,contentW,true);
        }
        void sessions(){
            heading("AI 会话 · "+(controller.aiWorkFresh()?"实时读取":"数据未更新"));JSONArray all=ApiData.arr(work,"sessions");List<JSONObject> list=new ArrayList<JSONObject>();
            for(int i=0;i<Math.min(all.length(),12);i++){JSONObject s=all.optJSONObject(i);if(s!=null)list.add(s);}
            Collections.sort(list,new Comparator<JSONObject>(){public int compare(JSONObject a,JSONObject b){return rank(a.optString("status"))-rank(b.optString("status"));}});
            if(list.isEmpty()){txt(controller.aiWorkFresh()?"Agent 暂无可用会话":"尚未读取会话数据",contentW/2,contentH*.48f,Math.min(18,contentH*.18f),muted,false,contentW,true);txt("点详情查看最近 Codex 统计",contentW/2,contentH*.62f,11,muted,false,contentW,true);return;}
            int cols=w.options.optString("layout","grid").equals("grid")&&contentW>270&&list.size()>1?2:1;
            int count=Math.min(list.size(),cols*(contentH>180?3:2)),rows=(count+cols-1)/cols;
            float cw=contentW/cols,ch=(contentH-24)/rows;long now=System.currentTimeMillis();
            for(int i=0;i<count;i++){
                JSONObject s=list.get(i);float x=i%cols*cw+2,y=24+i/cols*ch+2,ww=cw-4,hh=ch-4,pad=Math.min(9,ww*.05f);
                if(hh<8)continue;rounded(x,y,ww,hh,9,blend(card,fg,.05f));
                String st=s.optString("status");boolean fresh=controller.aiWorkFresh()&&new PanelAi.Session(s.optString("id"),"",st,s.optBoolean("recent",true),s.optLong("heartbeat",0)).fresh(now);int col=!fresh?muted:st.equals("waiting")?0xfff59e0b:st.equals("failed")?0xffef7770:PanelAi.active(st)?accent:fg;
                float xx=x+pad,max=ww-2*pad;String name=ApiData.str(s,"title",ApiData.str(s,"name",ApiData.str(s,"project","AI 会话")));
                txt(PanelAi.status(st)+(fresh?"":" · 较旧")+" · "+ApiData.str(s,"tool","AI"),xx,y+hh*.14f,Math.min(12,hh*.16f),col,true,max,false);
                txt(name,xx,y+hh*.33f,Math.min(18,hh*.19f),fg,true,max,false);
                String model=ApiData.str(s,"model","—")+(PanelAi.active(st)?" · "+PanelAi.duration(s.optLong("turnStartedAt",0),now):"");
                txt(model,xx,y+hh*.51f,Math.min(12,hh*.14f),muted,false,max,false);
                double context=PanelAi.contextPercent(ApiData.num(s,"lastInputTokens"),ApiData.num(s,"contextWindow"));
                txt("上下文 "+ApiData.pct(context)+" · Token "+ApiData.tokens(ApiData.num(s,"totalTokens")),xx,y+hh*.69f,Math.min(12,hh*.13f),muted,false,max,false);
                if(ApiData.finite(context))bar(xx,y+hh*.80f,max,Math.max(2,Math.min(6,hh*.07f)),context,col);
            }
        }
        int rank(String status){if(status.equals("waiting"))return 0;if(status.equals("failed"))return 1;if(PanelAi.active(status))return 2;return 3;}
    }
}
