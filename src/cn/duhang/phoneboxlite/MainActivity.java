package cn.duhang.phoneboxlite;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import org.json.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    static final String APP_VERSION="2.5.0";
    private static final int REQ_NOTIF=2102;
    static final int BG=0xff0d1925,CARD=0xff172b3b,BOX=0xff253f50,FG=0xffeff7fc,
        MUTED=0xffa9bfce,TEAL=0xff50e3c2,BLUE=0xff78b6ff,YELLOW=0xffffc278,RED=0xffff9d8d;
    static final int SCAN=41;
    final Handler ui=new Handler();
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final ExecutorService imageWorker=Executors.newSingleThreadExecutor();
    final ExecutorService weatherWorker=Executors.newSingleThreadExecutor();
    final ExecutorService updateWorker=Executors.newSingleThreadExecutor();
    final ExecutorService discoveryWorker=Executors.newSingleThreadExecutor();
    private PanelAssets panelAssets=new PanelAssets();private boolean imageBusy;
    private final PanelMediaProgress mediaProgress=new PanelMediaProgress();
    private final PanelPomodoro pomodoro=new PanelPomodoro();
    private final java.util.HashSet<String> pomodoroRestored=new java.util.HashSet<String>();
    private final PanelDeskTools deskTools=new PanelDeskTools();
    private PanelWeather.Snapshot weatherData;
    private boolean weatherBusy,weatherFailed;
    private long weatherFailAt;
    private String weatherForKey="";
    private PanelAirQuality.Snapshot airData;
    private boolean airBusy,airFailed;
    private long airFailAt;
    private String airForKey="";
    private JSONObject batteriesData;
    private PanelStocks.Snapshot stocksData;
    private final java.util.HashMap<String,PanelStocks.MinuteSeries> stockMinutesMap=new java.util.HashMap<String,PanelStocks.MinuteSeries>();
    private long lastBatteries=0,lastAppsPoll=0,lastStocks=0,desktopDataRev=1;
    private boolean aodActive;
    private AodClockView aodView;
    private AlertDialog activeDialog;
    private PanelPowerSequence.Gate powerGate;
    private void cancelPower(){if(powerGate!=null)powerGate.cancel();}
    private int pomodoroNotificationId=21001;
    private int updateNotificationId=23001;
    boolean autoCheckUpdates=true;
    private boolean updateBusy=false;
    private long lastUpdateCheckWall=0,lastUpdateFailWall=0;
    private String ignoredUpdateVersion="",remindedUpdateVersion="";
    PanelUpdater.ReleaseInfo latestUpdate;
    boolean autoLanDiscovery=true;
    private boolean lanScanBusy=false;
    private String lastScannedPrefix="";
    private long lastLanScanElapsed=0;
    private PanelLanDiscovery.CancelFlag lanScanCancel;
    private final SimpleDateFormat fmtDay=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
    private final SimpleDateFormat fmtHM=new SimpleDateFormat("HH:mm",Locale.US);
    private final SimpleDateFormat fmtHMS=new SimpleDateFormat("HH:mm:ss",Locale.US);
    private final SimpleDateFormat fmtStamp=new SimpleDateFormat("MM-dd HH:mm:ss",Locale.US);
    private final Date scratchDate=new Date();
    private long todayKeyMinute=-1;
    private String cachedTodayKey="";
    SharedPreferences prefs;
    private String deviceId,model;
    AgentClient.Credentials creds;
    private AgentClient client;
    private JSONObject state,quota,work,config,apps,media,procs,controlState;
    private long lastControl=0,lastControlAt=0,commandFeedbackAt=0;
    private final PanelTelemetry telemetry=new PanelTelemetry();
    private final MonitorArchive archive=new MonitorArchive();
    private final MonitorAlarm hardwareAlarm=new MonitorAlarm();
    private SharedPreferences monitorPrefs;
    private boolean hardwareAlertsEnabled,archiveDirty;private long archiveSavedAt;
    private String archiveOwner="",monitorRun="";
    private final ArrayList<String> hardwareHistory=new ArrayList<String>();
    private int hardwareNotificationId=18001;
    private final ArrayList<String> commandHistory=new ArrayList<String>();private String commandFeedback="";
    private AudioMixerView audioDialogView;
    private final PanelDiagnostics diagnostics=new PanelDiagnostics();
    boolean ecoMode;private boolean aiRefreshPending,quotaFetchFailed,workFetchFailed;
    private long lastQuotaAt,lastStateAt,appStarted,phoneSampleAt=-30000;
    private String phoneSnapshot="";
    private long lastState=0,lastContent=0,lastAi=0,lastWork=0,lastWorkAt=0,lastMedia=0,lastConf=0,lastProcs=0;
    private String error="",aiError="",controlError="",statusText="";
    private boolean online,inFlight,actionBusy,destroyed,visible;boolean pairBusy;
    private int page=0,generation=0,failures=0;
    boolean keepAwake=true;
    private String orientationMode=PanelOrientation.LANDSCAPE;
    int brightness=60;
    private LinearLayout root,body;
    private ScrollView scroll;
    private TextView headerStatus,headerPc,headerClock;TextView settingsConnection;
    private PanelLayout desktopLayout;
    private DesktopPanel desktopPanel;
    private String desktopPage="";
    private boolean scenePinned;
    private volatile boolean comboCancel;
    private boolean comboRunning;
    private final ArrayList<String> comboSteps=new ArrayList<String>();
    private String comboOwner="";
    private boolean dashboardVisible,volumeGesture;boolean confirmAllShortcuts;
    boolean startOnBoot,connectionPaused,followAutomation=true;private boolean networkAvailable=true,receiverReady,focused,layoutValidated;
    private boolean touching,dimmed,wakingTouch;
    boolean aiAlertsEnabled=true;private int aiNotificationId=16001;
    final PanelAi.Tracker aiTracker=new PanelAi.Tracker();
    private final ArrayList<String> aiHistory=new ArrayList<String>();
    long cachedAt;private long lastTouchAt,lastPageAt;
    private int networkEpoch;
    private String networkKind="",shownPage="";
    private float dimLevel=.08f;
    private final BroadcastReceiver networkWatcher=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){refreshNetwork(false);}};
    private TextView dashboardStatus;
    private float swipeX,swipeY;
    private final Runnable ticker=new Runnable(){public void run(){
        if(!visible||destroyed)return;
        tickPomodoro();tickDeskTimers();
        if(aodActive&&aodView!=null){
            aodView.update(desktopLayout!=null&&desktopLayout.hour12,desktopLayout==null?null:desktopLayout.weather,weatherSnapshot());
            pollWeather(false);
        }else{
            header();updateDesktop();tickAutomation();poll(false);pollWeather(false);pollAirQuality(false);maybeAutoCheckUpdate();
        }
        ui.postDelayed(this,1000);
    }};
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);CompatHelper.ensureNotificationChannels(this);prefs=getSharedPreferences("lite",MODE_PRIVATE);
        ecoMode=prefs.getBoolean("ecoMode",true);appStarted=SystemClock.elapsedRealtime();diagnostics.clear(appStarted);
        monitorPrefs=getSharedPreferences("monitor-history",MODE_PRIVATE);
        hardwareAlertsEnabled=prefs.getBoolean("hardwareAlerts",false);
        for(int i=0;i<MonitorAlarm.KEYS.length;i++){int x=prefs.getInt("alarm_"+MonitorAlarm.KEYS[i],MonitorAlarm.DEFAULTS[i]);if(MonitorAlarm.validLimit(i,x))hardwareAlarm.limits[i]=x;}
        deviceId=prefs.getString("device",null);
        if(deviceId==null||!deviceId.matches("[a-zA-Z0-9]{1,32}")){deviceId=UUID.randomUUID().toString().replace("-","");prefs.edit().putString("device",deviceId).apply();}
        model=PairLink.shortName(Build.MANUFACTURER+" "+Build.MODEL+" (Lite)").replaceAll("[^ -~]","_");
        keepAwake=prefs.getBoolean("awake",true);orientationMode=PanelOrientation.restore(prefs.getString("orientationMode",null),prefs.getBoolean("portrait",false));brightness=prefs.getInt("brightness",60);
        try{String raw=prefs.getString("pair",null);if(raw!=null){creds=AgentClient.Credentials.read(raw);client=new AgentClient(creds,deviceId,model);}}
        catch(Exception e){creds=null;client=null;error="配对信息不可用，请重新配对";}
        confirmAllShortcuts=prefs.getBoolean("confirmAllShortcuts",false);
        startOnBoot=prefs.getBoolean("startOnBoot",false);connectionPaused=prefs.getBoolean("connectionPaused",false);
        followAutomation=prefs.getBoolean("followAutomation",true);aiAlertsEnabled=prefs.getBoolean("aiAlertsEnabled",true);
        autoCheckUpdates=prefs.getBoolean("autoCheckUpdates",true);
        autoLanDiscovery=prefs.getBoolean("autoLanDiscovery",true);
        lastUpdateCheckWall=prefs.getLong("lastUpdateCheckWall",0);
        ignoredUpdateVersion=prefs.getString("ignoredUpdateVersion","");
        remindedUpdateVersion=prefs.getString("remindedUpdateVersion","");
        if(creds!=null){
            PanelCache.Entry cached=PanelCache.load(prefs,creds.pin);
            if(cached!=null){config=cached.config;desktopLayout=PanelLayout.parse(config);cachedAt=cached.savedAt;syncWeatherCache();syncAirQualityCache();}
            loadAiMarks();loadMonitorArchive();loadCombo();
        }
        pomodoro.restoreFocusHistory(prefs.getString("focusHistory",null));
        deskTools.restoreAll(prefs.getString("deskToolsState",null),todayKey());
        page=client==null?3:4;lastTouchAt=lastPageAt=SystemClock.elapsedRealtime();
        if(getIntent()!=null&&getIntent().getBooleanExtra("openAi",false))selectAiPage();
        if(getIntent()!=null&&getIntent().getBooleanExtra("openUpdate",false)){
            getIntent().removeExtra("openUpdate");
            ui.postDelayed(new Runnable(){public void run(){if(!destroyed)checkForUpdates(true);}},400);
        }
        setRequestedOrientation(PanelOrientation.request(orientationMode));
        applyDisplay();build();
    }
    @Override protected void onResume(){
        super.onResume();visible=true;touching=false;wakingTouch=false;dimmed=false;lastTouchAt=lastPageAt=SystemClock.elapsedRealtime();
        applyDisplay();online=false;layoutValidated=false;networkEpoch++;lastState=0;lastConf=0;lastWork=0;aiTracker.gap();telemetry.gap();hardwareAlarm.gap();lastControl=lastControlAt=0;
        refreshNetwork(true);
        if(!receiverReady){try{registerReceiver(networkWatcher,new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));receiverReady=true;}catch(Exception ignored){}}ui.removeCallbacks(ticker);ui.post(ticker);
    }
    @Override protected void onPause(){
        visible=false;comboCancel=true;cancelPower();touching=false;wakingTouch=false;ui.removeCallbacks(ticker);
        if(receiverReady){try{unregisterReceiver(networkWatcher);}catch(Exception ignored){}receiverReady=false;}
        hardwareAlarm.gap();saveMonitorArchive(true);super.onPause();
    }
    private void refreshNetwork(boolean force){
        boolean available=true;String kind="unknown";
        try{
            ConnectivityManager manager=(ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo net=manager==null?null:manager.getActiveNetworkInfo();
            available=net!=null&&net.isConnected();kind=available?net.getType()+":"+net.getSubtype():"offline";
        }catch(Exception ignored){}
        boolean changed=available!=networkAvailable||!kind.equals(networkKind);
        networkAvailable=available;networkKind=kind;
        if(changed||force){
            comboCancel=true;cancelPower();networkEpoch++;online=false;layoutValidated=false;lastState=0;lastConf=0;failures=0;lastWork=0;aiTracker.gap();telemetry.gap();hardwareAlarm.gap();lastControl=lastControlAt=0;
            bumpDesktop();header();updateDesktop();
            if(available&&!connectionPaused)poll(true);
        }
    }
    void setConnectionPaused(boolean paused){
        if(connectionPaused==paused)return;comboCancel=true;cancelPower();
        connectionPaused=paused;prefs.edit().putBoolean("connectionPaused",paused).apply();
        networkEpoch++;online=false;layoutValidated=false;lastState=0;lastConf=0;failures=0;lastWork=0;aiTracker.gap();telemetry.gap();hardwareAlarm.gap();lastControl=lastControlAt=0;bumpDesktop();header();updateDesktop();
        toast(paused?"已暂停连接，保留本地布局":"正在重新连接");
        if(!paused){refreshNetwork(true);poll(true);}
    }
    @Override protected void onDestroy(){destroyed=true;cancelPower();comboCancel=true;cancelLanDiscovery();dismissActiveDialog();ui.removeCallbacksAndMessages(null);worker.shutdownNow();imageWorker.shutdownNow();weatherWorker.shutdownNow();updateWorker.shutdownNow();discoveryWorker.shutdownNow();super.onDestroy();}
    boolean isDestroyedSafe(){return destroyed;}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);cancelPower();comboCancel=true;dismissActiveDialog();touching=false;wakingTouch=false;volumeGesture=false;if(aodActive)enterAod();else build();}
    String orientationLabel(){return PanelOrientation.label(orientationMode);}
    void showOrientationPicker(){
        final String[] choices={"自动（随手机传感器旋转）","锁定横屏","锁定竖屏"};
        showTracked(new AlertDialog.Builder(this).setTitle("屏幕方向")
            .setSingleChoiceItems(choices,PanelOrientation.index(orientationMode),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int which){
                d.dismiss();if(which>=0&&which<PanelOrientation.MODES.length)setOrientationMode(PanelOrientation.MODES[which]);
            }}).setNegativeButton("取消",null).create());
    }
    private void setOrientationMode(String mode){
        if(!PanelOrientation.valid(mode)||mode.equals(orientationMode))return;
        orientationMode=mode;
        SharedPreferences.Editor e=prefs.edit().putString("orientationMode",mode);
        // Keep the legacy flag compatible with older builds when a fixed direction is selected.
        if(!PanelOrientation.AUTO.equals(mode))e.putBoolean("portrait",PanelOrientation.PORTRAIT.equals(mode));
        e.apply();
        setRequestedOrientation(PanelOrientation.request(mode));
        // Update the label even when the physical orientation did not change; the configuration
        // callback rebuilds the grid again if Android reports a different aspect ratio.
        if(!aodActive)renderPage(true);
    }
    void dismissActiveDialog(){AlertDialog old=activeDialog;activeDialog=null;if(old!=null){try{if(old.isShowing())old.dismiss();}catch(Exception ignored){}}}
    void showTracked(AlertDialog d){showTracked(d,null);}
    void showTracked(final AlertDialog d,final Runnable cleanup){
        if(isFinishing()||destroyed)return;
        dismissActiveDialog();activeDialog=d;
        d.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface dialog){
            if(activeDialog==d)activeDialog=null;if(cleanup!=null)cleanup.run();
        }});
        d.show();
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);focused=focus;if(focus)immersive();}
    private void immersive(){getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|
        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);}
    void applyDisplay(){
        if(keepAwake)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        applyBrightness();immersive();
    }
    private void applyBrightness(){
        WindowManager.LayoutParams p=getWindow().getAttributes();
        p.screenBrightness=dimmed?Math.max(.02f,Math.min(1f,dimLevel)):Math.max(.10f,Math.min(1f,brightness/100f));
        getWindow().setAttributes(p);
    }
    void undim(){
        lastTouchAt=SystemClock.elapsedRealtime();
        if(dimmed){dimmed=false;applyBrightness();}
    }
    private void tickAutomation(){
        if(!dashboardVisible||page!=4||desktopLayout==null||!focused||touching||actionBusy||pairBusy)return;
        if(!followAutomation){if(dimmed){dimmed=false;applyBrightness();}return;}
        final long now=SystemClock.elapsedRealtime();
        java.util.Calendar c=java.util.Calendar.getInstance();int min=c.get(java.util.Calendar.HOUR_OF_DAY)*60+c.get(java.util.Calendar.MINUTE);
        boolean night=PanelRuntime.night(desktopLayout.nightEnabled,min,desktopLayout.nightStart,desktopLayout.nightEnd);
        boolean idle=PanelRuntime.dimDue(now,lastTouchAt,desktopLayout.idleDimMin);
        boolean shouldDim=idle||(night&&now-lastTouchAt>=20000);
        float level=Math.min(brightness/100f,night?desktopLayout.nightBrightness:.08f);
        if(shouldDim!=dimmed||(shouldDim&&Math.abs(level-dimLevel)>.001f)){dimmed=shouldDim;dimLevel=level;applyBrightness();}
        if(dimmed||scenePinned)return;
        List<String> list=desktopLayout.rotationOrder();String next=PanelRuntime.nextPage(list,desktopPage,now,lastTouchAt,lastPageAt,desktopLayout.rotationSec,desktopLayout.minDwellSec,desktopLayout.touchGraceSec);
        if(next!=null&&!next.equals(desktopPage)){automaticPage(next);return;}
        PanelLayout.Page current=desktopLayout.page(desktopPage),home=desktopLayout.page("");
        if(current!=null&&home!=null&&PanelRuntime.idleDue(now,lastTouchAt,lastPageAt,current.idleSec>=0?current.idleSec:desktopLayout.idleReturnSec,current.id.equals(home.id),list.size()>=2))automaticPage(home.id);
    }
    private void automaticPage(String id){
        if(id.equals(desktopPage))return;desktopPage=id;renderPage(false);poll(online);
    }
    private int dp(float n){return UiKit.dp(this,n);}
    private GradientDrawable bg(int color,int radius){return UiKit.bg(this,color,radius);}
    TextView text(String s,int size,int color,boolean bold){return UiKit.text(this,s,size,color,bold);}
    private LinearLayout column(){return UiKit.column(this);}
    LinearLayout row(){return UiKit.row(this);}
    void gap(LinearLayout l,int dpVal){UiKit.gap(this,l,dpVal);}
    Button btn(String label,int color,View.OnClickListener listener){return UiKit.btn(this,label,color,listener);}
    void addButton(LinearLayout parent,Button b){UiKit.addButton(this,parent,b);}
    void weighted(LinearLayout parent,View v,int h,int right){UiKit.weighted(this,parent,v,h,right);}
    LinearLayout panel(LinearLayout parent,String title){return UiKit.panel(this,parent,title);}
    private void build(){
        dashboardVisible=false;dashboardStatus=null;
        root=column();root.setBackgroundColor(BG);root.setPadding(dp(9),dp(7),dp(9),dp(6));setContentView(root);
        LinearLayout header=row();
        TextView brand=text("PHONEBOX  LITE",17,TEAL,true);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.rightMargin=dp(12);header.addView(brand,bp);
        headerPc=text("",12,MUTED,true);headerPc.setSingleLine(true);headerPc.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(headerPc,new LinearLayout.LayoutParams(0,-2,1));
        headerStatus=text("",11,MUTED,true);headerStatus.setSingleLine(true);header.addView(headerStatus);
        headerClock=text("",13,FG,true);headerClock.setPadding(dp(8),0,0,0);header.addView(headerClock);
        root.addView(header,new LinearLayout.LayoutParams(-1,dp(31)));
        LinearLayout nav=row();
        Button returnButton=btn(page==3?"返回仪表盘":"设置",BOX,new View.OnClickListener(){public void onClick(View v){if(page==3&&client!=null)select(4);else if(page!=3)select(3);}});
        if(page!=3||client!=null){returnButton.setMinimumHeight(dp(34));returnButton.setMinHeight(dp(34));nav.addView(returnButton,new LinearLayout.LayoutParams(-1,dp(34)));root.addView(nav);gap(root,5);}
        scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setClipToPadding(false);
        body=column();scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        header();renderPage(false);
    }
    private void select(int p){undim();page=p==3?3:4;renderPage(false);poll(online);}
    @Override public void onBackPressed(){
        if(aodActive){exitAod();return;}
        if(page==4){select(3);return;} if(page==3&&client!=null){select(4);return;}super.onBackPressed();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            touching=true;lastTouchAt=SystemClock.elapsedRealtime();wakingTouch=dimmed;
            if(dimmed)undim();
        }else if(action==MotionEvent.ACTION_MOVE){lastTouchAt=SystemClock.elapsedRealtime();}
        else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){touching=false;lastTouchAt=SystemClock.elapsedRealtime();}
        if(wakingTouch){if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)wakingTouch=false;return true;}
        if(dashboardVisible){
            if(action==MotionEvent.ACTION_DOWN){volumeGesture=false;swipeX=e.getX();swipeY=e.getY();}
            else if(action==MotionEvent.ACTION_UP){
                float dx=e.getX()-swipeX,dy=e.getY()-swipeY;
                if(!volumeGesture&&Math.abs(dx)>dp(64)&&Math.abs(dx)>1.6f*Math.abs(dy)){
                    MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
                    stepDashboard(dx<0?1:-1);return true;
                }
            }
        }
        return super.dispatchTouchEvent(e);
    }
    private void stepDashboard(int delta){
        if(desktopLayout==null||desktopLayout.pages.isEmpty())return;
        int i=desktopLayout.pages.indexOf(desktopLayout.page(desktopPage)),n=desktopLayout.pages.size();
        desktopPage=desktopLayout.pages.get((i+delta+n)%n).id;renderPage(false);poll(online);
    }
    private void chooseDashboard(){
        if(desktopLayout==null)return;
        final java.util.List<PanelLayout.Page> list=desktopLayout.pages;
        String[] names=new String[list.size()];for(int i=0;i<names.length;i++)names[i]=list.get(i).title;
        showTracked(new AlertDialog.Builder(this).setTitle("选择页面").setItems(names,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){desktopPage=list.get(i).id;renderPage(false);poll(online);}}).setNegativeButton("取消",null).create());
    }
    boolean canDashboardAction(){return online&&layoutValidated&&lastStateAt>0&&SystemClock.elapsedRealtime()-lastStateAt<=12000&&networkAvailable&&!connectionPaused&&!actionBusy&&!pairBusy&&client!=null;}
    void setVolumeGesture(boolean active){volumeGesture=active;}
    void openDashboardPage(String id){if(desktopLayout==null)return;for(PanelLayout.Page p:desktopLayout.pages)if(p.id.equals(id)){desktopPage=id;page=4;renderPage(false);poll(online);return;}}
    String currentDashboardPage(){return desktopPage;}
    void dashboardRefreshAi(){
        if(connectionPaused||client==null){toast("请先连接电脑");return;}
        aiRefreshPending=true;toast("已请求读取 AI 数据");poll(false);
    }
    boolean aiWorkFresh(){return online&&!workFetchFailed&&PanelDiagnostics.recent(lastWorkAt,System.currentTimeMillis(),20000);}
    boolean quotaFresh(JSONObject provider){return provider!=null&&ApiData.str(provider,"error","").isEmpty()&&PanelDiagnostics.quotaFresh(provider.optLong("updatedAt",0),System.currentTimeMillis(),online,quotaFetchFailed,lastQuotaAt);}
    String quotaStatus(JSONObject provider){if(!online)return "离线缓存";if(quotaFetchFailed)return "读取失败 · 缓存";if(provider==null)return "等待数据";if(!ApiData.str(provider,"error","").isEmpty())return "数据源异常";if(quotaFresh(provider))return "源数据有效";return "源数据较旧 / 未知";}
    private String stamp(long wall){if(wall<=0)return "未读取";scratchDate.setTime(wall);return fmtStamp.format(scratchDate);}
    private boolean lowPower(){return ecoMode&&dimmed;}
    int aiAlertCount(){return aiHistory.size();}
    private void selectAiPage(){
        if(desktopLayout==null)return;for(PanelLayout.Page p:desktopLayout.pages)for(PanelLayout.Widget w:p.widgets)
            if(w.type.equals("quotas")||w.type.equals("sessions")||w.type.equals("codexbar")){desktopPage=p.id;page=4;return;}
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);
        if(intent!=null&&intent.getBooleanExtra("openAi",false)){selectAiPage();if(desktopLayout!=null)intent.removeExtra("openAi");renderPage(false);}
        if(intent!=null&&intent.getBooleanExtra("openUpdate",false)){
            intent.removeExtra("openUpdate");
            if(hasAvailableUpdate())PanelUpdateDialog.showUpdateAvailable(this,latestUpdate,true);
            else checkForUpdates(true);
        }
    }
    private String aiSessionName(JSONObject s){return ApiData.str(s,"title",ApiData.str(s,"name",ApiData.str(s,"project","AI 会话")));}
    void showAiDetails(){
        PanelDialogs.showAiDetails(this,work,quota,lastWorkAt,workFetchFailed,lastQuotaAt,quotaFetchFailed);
    }
    void showAiHistory(){
        StringBuilder b=new StringBuilder();for(String item:aiHistory){if(b.length()>0)b.append("\n\n");b.append(item);}
        showTracked(new AlertDialog.Builder(this).setTitle("本次运行 AI 提醒").setMessage(b.length()==0?"暂无提醒。本次运行发现的任务状态变化和额度告警会显示在这里。":b.toString()).setPositiveButton("关闭",null).setNeutralButton("测试提醒",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){publishAiAlert(new PanelAi.Alert(0,"PhoneBox Lite 测试提醒","本机通知测试，不代表真实 AI 任务或额度变化。"));}}).create());
    }
    private void loadAiMarks(){
        aiTracker.marks.clear();try{
            JSONObject x=new JSONObject(prefs.getString("aiQuotaMarks","{}"));
            if(creds==null||!creds.pin.equals(x.optString("owner")))return;
            JSONObject m=x.optJSONObject("marks");if(m==null)return;
            java.util.Iterator<String> keys=m.keys();while(keys.hasNext()&&aiTracker.marks.size()<128){String k=keys.next();int tier=m.optInt(k,0);if(tier>=1&&tier<=3)aiTracker.marks.put(k,tier);}
        }catch(Exception ignored){}
    }
    private void saveAiMarks(){
        if(creds==null)return;try{JSONObject m=new JSONObject();for(java.util.Map.Entry<String,Integer> e:aiTracker.marks.entrySet())m.put(e.getKey(),e.getValue());
            prefs.edit().putString("aiQuotaMarks",new JSONObject().put("owner",creds.pin).put("marks",m).toString()).apply();
        }catch(Exception ignored){}
    }
    private void observeAi(boolean gotWork,boolean gotQuota){
        if(!aiAlertsEnabled||!visible||!online||!layoutValidated){aiTracker.gap();return;}
        long now=System.currentTimeMillis();ArrayList<PanelAi.Alert> alerts=new ArrayList<PanelAi.Alert>();
        if(gotWork&&work!=null){
            ArrayList<PanelAi.Session> sessions=new ArrayList<PanelAi.Session>();JSONArray a=ApiData.arr(work,"sessions");
            for(int i=0;i<Math.min(128,a.length());i++){JSONObject s=a.optJSONObject(i);if(s==null)continue;
                sessions.add(new PanelAi.Session(s.optString("id"),aiSessionName(s),s.optString("status"),s.optBoolean("recent",true),s.optLong("heartbeat",0)));}
            alerts.addAll(aiTracker.sessions(sessions,now));
        }
        if(gotQuota&&quota!=null){
            ArrayList<PanelAi.Limit> limits=new ArrayList<PanelAi.Limit>();JSONArray a=ApiData.arr(quota,"providers");
            for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p==null||!ApiData.str(p,"error","").isEmpty())continue;JSONArray q=ApiData.arr(p,"limits");
                for(int j=0;j<q.length();j++){JSONObject l=q.optJSONObject(j);if(l==null)continue;
                    limits.add(new PanelAi.Limit(ApiData.str(p,"id","AI"),ApiData.str(l,"label","额度"),ApiData.num(l,"percent"),l.optLong("resetsAt",0),p.optLong("updatedAt",0)));}}
            List<PanelAi.Alert> newQuota=aiTracker.quotas(limits,now);if(!newQuota.isEmpty())saveAiMarks();alerts.addAll(newQuota);
        }
        for(PanelAi.Alert a:alerts)publishAiAlert(a);
    }
    private void publishAiAlert(PanelAi.Alert a){
        scratchDate.setTime(System.currentTimeMillis());
        String stamp=fmtHMS.format(scratchDate);aiHistory.add(0,stamp+"  "+a.title+"\n"+a.body);
        while(aiHistory.size()>20)aiHistory.remove(aiHistory.size()-1);
        boolean complete=a.kind==PanelAi.COMPLETE;
        if(!complete||desktopLayout==null||desktopLayout.finishToast)toast(a.title+" · "+a.body);
        try{
            NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            Intent intent=new Intent(this,MainActivity.class);intent.putExtra("openAi",true);intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent open=PendingIntent.getActivity(this,16000,intent,CompatHelper.pendingIntentFlags(PendingIntent.FLAG_UPDATE_CURRENT));
            boolean sound=desktopLayout!=null&&desktopLayout.finishSound,vibrate=desktopLayout!=null&&desktopLayout.vibrate;
            if(!CompatHelper.notificationsEnabled(this))return;
            Notification.Builder b=CompatHelper.newNotificationBuilder(this,CompatHelper.CH_AI,sound,vibrate).setSmallIcon(getApplicationInfo().icon).setContentTitle(a.title).setContentText(a.body).setStyle(new Notification.BigTextStyle().bigText(a.body)).setContentIntent(open).setAutoCancel(true).setWhen(System.currentTimeMillis());
            int defaults=0;if(desktopLayout!=null&&desktopLayout.vibrate)defaults|=Notification.DEFAULT_VIBRATE;if(desktopLayout!=null&&desktopLayout.finishSound)defaults|=Notification.DEFAULT_SOUND;
            if(Build.VERSION.SDK_INT<26)b.setDefaults(defaults);if(nm!=null)nm.notify(aiNotificationId++,b.build());if(aiNotificationId>16030)aiNotificationId=16001;
        }catch(Exception ignored){}
    }
    void ensureNotificationPermission(){
        if(!CompatHelper.notificationsEnabled(this))toast("系统通知未启用，请在设置中打开系统通知权限");
    }
    void dashboardShortcut(String id,boolean hold){
        if(!canDashboardAction()){toast("电脑未连接或正在处理操作");return;}
        JSONObject item=PanelActions.find(ApiData.arr(ApiData.obj(config,"config"),"shortcuts"),id);
        if(item==null){toast("指令已删除或尚未同步");return;}
        if(hold&&!item.optBoolean("hold")){toast("此指令未配置长按动作");return;}
        try{
            String label=ApiData.str(item,"label",id);
            runCommand(label+(hold?"（长按）":""),"/api/run/"+AgentClient.enc(id)+(hold?"?hold=true":""),PanelActions.confirmShortcut(id,hold,confirmAllShortcuts,item.optBoolean("cycle")));
        }catch(Exception ex){toast("无效的快捷指令");}
    }
    PanelMediaProgress mediaProgress(){return mediaProgress;}
    PanelWeather.Snapshot weatherSnapshot(){
        if(desktopLayout==null||!desktopLayout.weather.configured||weatherData==null)return null;
        return desktopLayout.weather.key().equals(weatherData.key)?weatherData:null;
    }
    String weatherStatusText(){
        if(desktopLayout==null||!desktopLayout.weather.configured)return "未配置天气位置";
        if(weatherBusy)return "正在获取天气…";
        if(weatherFailed)return "天气暂不可用 · 点按重试";
        return "正在加载天气…";
    }
    private void syncWeatherCache(){
        if(desktopLayout==null||!desktopLayout.weather.configured){weatherData=null;weatherForKey="";weatherFailed=false;weatherFailAt=0;return;}
        String key=desktopLayout.weather.key();
        if(!key.equals(weatherForKey)){
            weatherForKey=key;weatherFailed=false;weatherFailAt=0;
            weatherData=PanelWeather.decodeCache(prefs.getString("weatherCache",null),key);
        }
    }
    void refreshWeather(boolean force){
        if(desktopLayout==null||!desktopLayout.weather.configured){toast("电脑端未配置天气位置");return;}
        if(connectionPaused||!networkAvailable){toast("网络不可用，无法刷新天气");return;}
        if(force)toast("正在刷新天气");
        pollWeather(force);
    }
    private void pollWeather(boolean force){
        if(!visible||destroyed||desktopLayout==null||!desktopLayout.needsWeather()||!networkAvailable||connectionPaused||weatherBusy)return;
        syncWeatherCache();
        final PanelWeather.Config cfg=desktopLayout.weather;
        final String key=cfg.key();
        long now=System.currentTimeMillis();
        if(!PanelWeather.shouldFetch(weatherData,key,now,weatherFailAt,force))return;
        weatherBusy=true;final int gen=generation;final AgentClient fallback=online?client:null;
        if(force)updateDesktop();
        weatherWorker.execute(new Runnable(){public void run(){
            PanelWeather.Snapshot snap=null;
            try{
                JSONObject raw=WeatherClient.fetch(cfg,fallback);
                snap=PanelWeather.parseForecast(raw,key,System.currentTimeMillis());
            }catch(Exception ignored){}
            final PanelWeather.Snapshot result=snap;
            ui.post(new Runnable(){public void run(){
                if(destroyed||gen!=generation)return;
                weatherBusy=false;
                if(desktopLayout==null||!key.equals(desktopLayout.weather.key())){updateDesktop();return;}
                if(result!=null){
                    weatherData=result;weatherFailed=false;weatherFailAt=0;
                    String encoded=PanelWeather.encodeCache(result);
                    if(encoded!=null)prefs.edit().putString("weatherCache",encoded).apply();
                }else{
                    weatherFailed=true;weatherFailAt=System.currentTimeMillis();
                }
                bumpDesktop();updateDesktop();
            }});
        }});
    }
    private void bumpDesktop(){desktopDataRev++;}
    boolean anyPomodoroRunning(){return pomodoro.anyRunning();}
    boolean anyQuickTimerRunning(){return deskTools.anyTimerRunning();}
    boolean anyStopwatchRunning(){return deskTools.anyStopwatchRunning();}
    List<PanelPomodoro.DayBar> focusHistoryDays(){return pomodoro.lastSevenDays(System.currentTimeMillis());}
    PanelAirQuality.Snapshot airQualitySnapshot(){
        if(desktopLayout==null||!desktopLayout.weather.configured||airData==null)return null;
        return PanelAirQuality.key(desktopLayout.weather).equals(airData.key)?airData:null;
    }
    String airQualityStatusText(){
        if(desktopLayout==null||!desktopLayout.weather.configured)return "未配置位置";
        if(airBusy)return "正在获取空气质量…";
        if(airFailed)return "空气质量暂不可用 · 点按重试";
        return "正在加载空气质量…";
    }
    private void syncAirQualityCache(){
        if(desktopLayout==null||!desktopLayout.weather.configured){airData=null;airForKey="";airFailed=false;airFailAt=0;return;}
        String key=PanelAirQuality.key(desktopLayout.weather);
        if(!key.equals(airForKey)){
            airForKey=key;airFailed=false;airFailAt=0;
            airData=PanelAirQuality.decodeCache(prefs.getString("airQualityCache",null),key);
        }
    }
    void refreshAirQuality(boolean force){
        if(desktopLayout==null||!desktopLayout.weather.configured){toast("电脑端未配置天气位置");return;}
        if(connectionPaused||!networkAvailable){toast("网络不可用，无法刷新空气质量");return;}
        if(force)toast("正在刷新空气质量");
        pollAirQuality(force);
    }
    private void pollAirQuality(boolean force){
        if(!visible||destroyed||desktopLayout==null||!desktopLayout.needsAirQuality()||!networkAvailable||connectionPaused||airBusy)return;
        syncAirQualityCache();
        final PanelWeather.Config cfg=desktopLayout.weather;
        final String key=PanelAirQuality.key(cfg);
        long now=System.currentTimeMillis();
        if(!PanelAirQuality.shouldFetch(airData,key,now,airFailAt,force))return;
        airBusy=true;final int gen=generation;final AgentClient fallback=online?client:null;
        if(force){bumpDesktop();updateDesktop();}
        weatherWorker.execute(new Runnable(){public void run(){
            PanelAirQuality.Snapshot snap=null;
            try{
                JSONObject raw=WeatherClient.fetchAirQuality(cfg,fallback);
                snap=PanelAirQuality.parse(raw,key,System.currentTimeMillis());
            }catch(Exception ignored){}
            final PanelAirQuality.Snapshot result=snap;
            ui.post(new Runnable(){public void run(){
                if(destroyed||gen!=generation)return;
                airBusy=false;
                if(desktopLayout==null||!key.equals(PanelAirQuality.key(desktopLayout.weather))){bumpDesktop();updateDesktop();return;}
                if(result!=null){
                    airData=result;airFailed=false;airFailAt=0;
                    String enc=PanelAirQuality.encodeCache(result);
                    if(enc!=null)prefs.edit().putString("airQualityCache",enc).apply();
                }else{
                    airFailed=true;airFailAt=System.currentTimeMillis();
                }
                bumpDesktop();updateDesktop();
            }});
        }});
    }
    PanelDeskTools.QuickTimer quickTimer(String key,String label){return deskTools.timer(key,label);}
    void quickTimerAction(String key,String label,String op,double minutes){
        PanelDeskTools.QuickTimer qt=deskTools.timer(key,label);
        long now=System.currentTimeMillis();
        if("start".equals(op))qt.startMinutes(minutes,now);
        else if("toggle".equals(op))qt.toggle(now);
        else if("clear".equals(op))qt.clear();
        saveDeskTools();bumpDesktop();updateDesktop();
    }
    PanelDeskTools.StopwatchState stopwatch(String key){return deskTools.stopwatch(key);}
    void stopwatchAction(String key,String op){
        PanelDeskTools.StopwatchState sw=deskTools.stopwatch(key);
        long now=System.currentTimeMillis();
        if("toggle".equals(op))sw.toggle(now);
        else if("lap".equals(op))sw.lapOrReset(now);
        saveDeskTools();bumpDesktop();updateDesktop();
    }
    PanelDeskTools.CounterState counter(String key,JSONObject opts){
        return deskTools.counter(key,opts==null||opts.optBoolean("daily",true),todayKey());
    }
    void counterAction(String key,JSONObject opts,int dir){
        boolean daily=opts==null||opts.optBoolean("daily",true);
        double step=opts==null?1.0:opts.optDouble("step",1.0);
        if(!ApiData.finite(step)||step==0)step=1.0;
        PanelDeskTools.CounterState ct=deskTools.counter(key,daily,todayKey());
        if(dir==0)ct.reset(todayKey());
        else ct.add(dir*step,daily,todayKey());
        saveDeskTools();bumpDesktop();updateDesktop();
    }
    PanelDeskTools.ChecklistState checklist(String key,JSONObject opts){
        return deskTools.checklist(key,opts==null||opts.optBoolean("daily",true),todayKey());
    }
    void checklistToggle(String key,JSONObject opts,int index){
        boolean daily=opts==null||opts.optBoolean("daily",true);
        deskTools.checklist(key,daily,todayKey()).toggle(index,daily,todayKey());
        saveDeskTools();bumpDesktop();updateDesktop();
    }
    private void saveDeskTools(){
        if(prefs!=null)prefs.edit().putString("deskToolsState",deskTools.encode()).apply();
    }
    private void tickDeskTimers(){
        List<String> done=deskTools.tickTimers(System.currentTimeMillis());
        if(done.isEmpty())return;
        saveDeskTools();bumpDesktop();
        for(String name:done)publishLocalTimerNotification(name,"倒计时已结束");
    }
    private void publishLocalTimerNotification(String title,String body){
        toast(title+" · "+body);
        try{
            NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            Intent intent=new Intent(this,MainActivity.class);intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent open=PendingIntent.getActivity(this,21000,intent,CompatHelper.pendingIntentFlags(PendingIntent.FLAG_UPDATE_CURRENT));
            boolean sound=desktopLayout!=null&&desktopLayout.finishSound,vibrate=desktopLayout==null||desktopLayout.vibrate;
            if(!CompatHelper.notificationsEnabled(this))return;
            Notification.Builder b=CompatHelper.newNotificationBuilder(this,CompatHelper.CH_TIMER,sound,vibrate).setSmallIcon(getApplicationInfo().icon)
                .setContentTitle(title).setContentText(body).setContentIntent(open).setAutoCancel(true).setWhen(System.currentTimeMillis());
            int defaults=0;if(desktopLayout==null||desktopLayout.vibrate)defaults|=Notification.DEFAULT_VIBRATE;
            if(desktopLayout!=null&&desktopLayout.finishSound)defaults|=Notification.DEFAULT_SOUND;
            if(Build.VERSION.SDK_INT<26)b.setDefaults(defaults);
            if(nm!=null)nm.notify(pomodoroNotificationId++,b.build());
            if(pomodoroNotificationId>21020)pomodoroNotificationId=21001;
        }catch(Exception ignored){}
    }
    JSONObject batteriesData(){return batteriesData;}
    JSONObject appsData(){return apps;}
    PanelStocks.Snapshot stocksSnapshot(){return stocksData;}
    PanelStocks.MinuteSeries stockMinutes(String code){return code==null?null:stockMinutesMap.get(code);}
    void refreshStocks(boolean force){
        if(connectionPaused||!networkAvailable||client==null){toast("请先连接电脑");return;}
        lastStocks=0;
        if(force)toast("正在刷新股票行情");
        poll(true);
    }
    void dashboardOpenApp(String id,String name,boolean confirm){
        if(!canDashboardAction()){toast("电脑未连接或正在处理操作");return;}
        try{runCommand("打开 "+name,"/api/apps/open?id="+AgentClient.enc(id),confirm);}
        catch(Exception e){toast("无效的应用指令");}
    }
    void dashboardMediaMode(JSONObject opts,String op){
        if(!audioFresh()||!canDashboardAction()){toast("媒体控制暂不可用，请刷新");return;}
        JSONObject pl=PanelControl.mediaPlayer(controlState,opts);
        if(pl==null){toast("未检测到可控制播放器");return;}
        String id=pl.optString("id","");
        int val;String label;
        if("shuffle".equals(op)){
            val=pl.optBoolean("shuffle",false)?0:1;
            label=val==1?"开启随机播放":"关闭随机播放";
        }else{
            String rep=ApiData.str(pl,"repeat","None");
            val="None".equalsIgnoreCase(rep)?1:"Track".equalsIgnoreCase(rep)?2:0;
            label=val==1?"单曲循环":val==2?"列表循环":"关闭循环";
        }
        try{
            String path=PanelControl.mediaModePath(id,op,val);
            if(path!=null)runCommand(label,path,false);
        }catch(Exception e){toast("无法构建播放模式指令");}
    }
    void dashboardDeckAction(String name,String path,boolean confirm){
        if(path==null||path.isEmpty())return;
        if(!canDashboardAction()){toast("电脑未连接或正在处理操作");return;}
        runCommand(name,path,confirm);
    }
    void dashboardPowerControl(final String action){
        if(!canDashboardAction()||!audioFresh()){toast("电脑未连接或控制状态已过期");return;}
        if(!PanelDeckControls.allowPower(controlState)){toast("需在电脑端开启电源控制权限");return;}
        if(PanelDeckControls.powerArmPath(action)==null)return;
        final String label=PanelDeckControls.powerActionLabel(action),version=ApiData.str(config,"version","");
        final AgentClient expected=client;
        if(version.isEmpty())return;
        showTracked(new AlertDialog.Builder(this).setTitle("确认执行电源操作？")
            .setMessage("将在已配对电脑上执行「"+label+"」。请保存工作。确认后至少等待 1.7 秒，可取消尚未发出的执行指令。")
            .setNegativeButton("取消",null)
            .setPositiveButton("确认"+label,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                if(expected!=client||!version.equals(ApiData.str(config,"version",""))||!canDashboardAction()||!audioFresh()||!PanelDeckControls.allowPower(controlState)){
                    toast("连接、配置或授权已变化，请重新确认");return;
                }
                startPower(action,label,version,expected);
            }}).create());
    }
    private void startPower(final String action,final String label,final String version,final AgentClient link){
        final int gen=generation;final PanelPowerSequence.Gate gate=new PanelPowerSequence.Gate();powerGate=gate;
        actionBusy=true;controlError="正在确认："+label;bumpDesktop();updateDesktop();
        final AlertDialog progress=new AlertDialog.Builder(this).setTitle("正在确认电源操作")
            .setMessage("正在验证电脑配置与电源权限，随后等待安全租约。尚未发出的执行指令可以取消。")
            .setNegativeButton("取消",null).setCancelable(false).create();
        showTracked(progress,new Runnable(){public void run(){gate.cancel();}});
        progress.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            progress.setMessage(gate.cancel()?"正在取消，未发送的执行指令不会发出。":"执行指令已经进入发送阶段，无法撤销，等待结果。");v.setEnabled(false);
        }});
        worker.execute(new Runnable(){public void run(){
            final PanelPowerSequence.Result result=PanelPowerSequence.execute(action,gate,new PanelPowerSequence.Transport(){
                public long now(){return SystemClock.elapsedRealtime();}
                public void waitMs(long ms)throws Exception{Thread.sleep(ms);}
                public boolean validate()throws Exception{
                    if(gate.cancelled()||Thread.currentThread().isInterrupted())return false;
                    JSONObject fresh=link.get("/api/config");if(!version.equals(ApiData.str(fresh,"version","")))return false;
                    return !gate.cancelled()&&PanelDeckControls.allowPower(link.get("/api/controls/state"));
                }
                public JSONObject post(String path)throws Exception{return link.post(path);}
            });
            ui.post(new Runnable(){public void run(){
                if(destroyed||gen!=generation||powerGate!=gate)return;
                powerGate=null;actionBusy=false;controlError=result.detail;recordCommand(label,result.detail);
                if(progress.isShowing())progress.dismiss();bumpDesktop();updateDesktop();toast(result.detail);
                lastControl=0;if(visible)poll(true);
            }});
        }});
    }
    private void enterAod(){
        aodActive=true;dashboardVisible=false;
        aodView=new AodClockView(this,new Runnable(){public void run(){exitAod();}});
        setContentView(aodView);
        WindowManager.LayoutParams lp=getWindow().getAttributes();
        float nightLvl=desktopLayout!=null?desktopLayout.nightBrightness:.05f;
        lp.screenBrightness=Math.max(.02f,Math.min(.25f,Math.max(nightLvl,.05f)));
        getWindow().setAttributes(lp);
        immersive();
        aodView.update(desktopLayout!=null&&desktopLayout.hour12,desktopLayout==null?null:desktopLayout.weather,weatherSnapshot());
    }
    private void exitAod(){
        if(!aodActive)return;
        aodActive=false;aodView=null;
        applyBrightness();
        renderPage(false);
    }
    private String todayKey(){
        long min=System.currentTimeMillis()/60000L;
        if(min!=todayKeyMinute||cachedTodayKey.isEmpty()){
            todayKeyMinute=min;scratchDate.setTime(System.currentTimeMillis());cachedTodayKey=fmtDay.format(scratchDate);
        }
        return cachedTodayKey;
    }
    PanelPomodoro.TimerState pomodoroState(JSONObject options){
        String today=todayKey();
        PanelPomodoro.TimerState st=pomodoro.get(options,today);
        if(prefs!=null&&pomodoroRestored.add(st.plan.signature)){
            pomodoro.restoreInto(st,prefs.getString("pomodoroState",null),today);
        }
        return st;
    }
    void pomodoroAction(JSONObject options,String op){
        PanelPomodoro.TimerState st=pomodoroState(options);
        if(st==null)return;
        long now=System.currentTimeMillis();
        if("toggle".equals(op))st.toggle(now);
        else if("reset".equals(op))st.reset();
        else if("skip".equals(op))st.skip();
        prefs.edit().putString("pomodoroState",pomodoro.encode()).apply();
        bumpDesktop();updateDesktop();
    }
    private void tickPomodoro(){
        long now=System.currentTimeMillis();
        List<PanelPomodoro.Event> evs=pomodoro.tickAll(now,todayKey());
        if(evs.isEmpty())return;
        prefs.edit().putString("pomodoroState",pomodoro.encode())
            .putString("focusHistory",pomodoro.encodeFocusHistory(now)).apply();
        bumpDesktop();
        for(PanelPomodoro.Event ev:evs)publishLocalTimerNotification(ev.title,ev.body);
    }
    void dashboardMedia(String op){
        String path=PanelActions.mediaPath(op);if(path==null)return;
        if("playpause".equals(op)&&canDashboardAction()){mediaProgress.optimisticPlayPause(SystemClock.elapsedRealtime());bumpDesktop();updateDesktop();}
        runCommand(PanelActions.mediaLabel(op),path,false);
    }
    void dashboardMediaSeek(long targetMs){
        if(!canDashboardAction()){toast("电脑未连接或正在处理操作");return;}
        String path=mediaProgress.beginSeek(targetMs,SystemClock.elapsedRealtime());
        if(path==null)return;
        updateDesktop();
        runCommand("跳转进度 "+PanelMediaProgress.formatMs(targetMs),path,false);
    }
    void dashboardVolumeLevel(int level){
        runCommand("设置音量 "+PanelLayout.bound(level,0,100)+"%","/api/volume?level="+PanelLayout.bound(level,0,100),false);
    }
    JSONObject audioState(){return controlState;}
    boolean audioFresh(){return online&&lastControlAt>0&&SystemClock.elapsedRealtime()-lastControlAt<=12000;}
    boolean canAudioControl(String kind,String id){
        if(!audioFresh()||!canDashboardAction())return false;
        PanelControl.Target t=PanelControl.find(controlState,kind,id);return t!=null&&t.canControl;
    }
    void dashboardAudio(String kind,String id,Integer level,Boolean mute){
        if(!canAudioControl(kind,id)){toast("音频目标已变化或连接不可用，请刷新");return;}
        PanelControl.Target t=PanelControl.find(controlState,kind,id);
        try{String path=PanelControl.path(kind,id,level,mute);if(path==null){toast("无效的音频操作");return;}
            runCommand(t.name+(level!=null?" 音量 "+level+"%":mute?" 静音":" 取消静音"),path,false);
        }catch(Exception e){toast("无法构建音频指令");}
    }
    void showAudioMixer(){
        final AudioMixerView view=new AudioMixerView(this,"all",null,FG,MUTED,TEAL,CARD);
        LinearLayout host=column();host.setPadding(dp(8),0,dp(8),0);host.addView(view,new LinearLayout.LayoutParams(-1,dp(230)));
        AlertDialog d=new AlertDialog.Builder(this).setTitle("电脑音频").setView(host).setPositiveButton("关闭",null).create();
        view.update(controlState,audioFresh());showTracked(d,new Runnable(){public void run(){if(audioDialogView==view)audioDialogView=null;}});audioDialogView=view;lastControl=0;poll(true);
    }
    private void loadMonitorArchive(){
        archive.clear();archiveDirty=false;archiveSavedAt=0;archiveOwner=creds==null?"":creds.pin;
        if(archiveOwner.isEmpty()||!archiveOwner.equals(monitorPrefs.getString("owner",""))){
            monitorPrefs.edit().clear().apply();return;
        }
        try{archive.decode(android.util.Base64.decode(monitorPrefs.getString("data",""),android.util.Base64.NO_WRAP),System.currentTimeMillis());}catch(Exception ignored){}
    }
    private void saveMonitorArchive(boolean force){
        if(!archiveDirty||archiveOwner.isEmpty())return;long elapsed=SystemClock.elapsedRealtime();
        if(!force&&archiveSavedAt>0&&elapsed-archiveSavedAt<60000)return;
        try{String value=android.util.Base64.encodeToString(archive.encode(System.currentTimeMillis()),android.util.Base64.NO_WRAP);
            monitorPrefs.edit().putString("owner",archiveOwner).putString("data",value).apply();archiveDirty=false;archiveSavedAt=elapsed;
        }catch(Exception ignored){}
    }
    private void publishHardwareAlert(int i,double[] acquired){
        String key=MonitorAlarm.KEYS[i];double value=Double.NaN;
        for(int k=0;k<PanelTelemetry.KEYS.length;k++)if(key.equals(PanelTelemetry.KEYS[k]))value=acquired[k];
        String title=PanelMetrics.label(key)+" 持续高负载";
        if(key.endsWith("temp"))title=PanelMetrics.label(key)+" 持续高温";
        String msg=PanelMetrics.format(key,value)+" · 连续超阈值 "+hardwareAlarm.limits[i]+(i<3?"%":"°C")+" 约30秒";
        scratchDate.setTime(System.currentTimeMillis());
        hardwareHistory.add(0,fmtHMS.format(scratchDate)+"  "+title+"  "+msg);
        while(hardwareHistory.size()>20)hardwareHistory.remove(hardwareHistory.size()-1);toast(title+" · "+msg);
        try{NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            Intent intent=new Intent(this,MainActivity.class);intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent open=PendingIntent.getActivity(this,18000,intent,CompatHelper.pendingIntentFlags(PendingIntent.FLAG_UPDATE_CURRENT));
            if(!CompatHelper.notificationsEnabled(this))return;
            Notification.Builder b=CompatHelper.newNotificationBuilder(this,CompatHelper.CH_HW,false,false).setSmallIcon(getApplicationInfo().icon).setContentTitle(title).setContentText(msg).setContentIntent(open).setAutoCancel(true).setWhen(System.currentTimeMillis());
            if(nm!=null)nm.notify(hardwareNotificationId++,b.build());if(hardwareNotificationId>18020)hardwareNotificationId=18001;
        }catch(Exception ignored){}
    }
    void showHardwareAlertsDialog(){PanelDialogs.showHardwareAlerts(this,hardwareAlertsEnabled,hardwareAlarm,hardwareHistory);}
    void configureHardwareAlertsDialog(){
        PanelDialogs.configureHardwareAlerts(this,hardwareAlertsEnabled,hardwareAlarm,prefs,new Runnable(){public void run(){
            hardwareAlertsEnabled=prefs.getBoolean("hardwareAlerts",false);toast("硬件提醒设置已保存");if(hardwareAlertsEnabled)ensureNotificationPermission();
        }});
    }
    private void showHardwareAlerts(){showHardwareAlertsDialog();}
    void configureHardwareAlerts(){configureHardwareAlertsDialog();}
    PanelTelemetry.Slice telemetrySlice(String key,int span,int count){return telemetry.series(key,span,count);}
    void showMetricHistory(final String key){showMetricHistoryMode(key,false);}
    void showMetricHistoryMode(final String key,final boolean durable){PanelDialogs.showMetricHistory(this,telemetry,archive,online,key,durable);}
    private void showMonitorHistory(){PanelDialogs.showMonitorHistory(this,telemetry,archive,hardwareAlertsEnabled,commandHistory);}
    private void recordCommand(String name,String outcome){
        commandFeedback=outcome;commandFeedbackAt=SystemClock.elapsedRealtime();
        scratchDate.setTime(System.currentTimeMillis());
        commandHistory.add(0,fmtHMS.format(scratchDate)+"  "+outcome+" · "+name);
        while(commandHistory.size()>20)commandHistory.remove(commandHistory.size()-1);header();
    }
    private String timing(long n){return n<0?"—":n+" ms";}
    private String phoneInfo(){
        long now=SystemClock.elapsedRealtime();if(now-phoneSampleAt<10000)return phoneSnapshot;phoneSampleAt=now;
        StringBuilder b=new StringBuilder();b.append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append(" · Android ").append(Build.VERSION.RELEASE);
        try{Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if(battery!=null){int level=battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,-1),scale=battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE,0),plug=battery.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,0),
                temp=battery.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE),mv=battery.getIntExtra(android.os.BatteryManager.EXTRA_VOLTAGE,-1),status=battery.getIntExtra(android.os.BatteryManager.EXTRA_STATUS,0);
                b.append("\n电量 ").append(scale>0&&level>=0?Math.round(100.0*level/scale)+"%":"—").append(plug!=0?" · 已接电源":" · 未接电源");
                if(status==android.os.BatteryManager.BATTERY_STATUS_CHARGING)b.append(" · 正在充电");
                if(status==android.os.BatteryManager.BATTERY_STATUS_FULL)b.append(" · 已充满");
                if(temp!=Integer.MIN_VALUE)b.append("\n电池温度 ").append(String.format(Locale.US,"%.1f°C",temp/10f));
                if(mv>0)b.append(" · ").append(mv).append(" mV");
            }
        }catch(Exception ignored){}
        try{android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);android.app.ActivityManager.MemoryInfo m=new android.app.ActivityManager.MemoryInfo();am.getMemoryInfo(m);
            b.append("\n手机内存可用 ").append(m.availMem/1048576L).append(" / ").append(m.totalMem/1048576L).append(" MB");}
        catch(Exception ignored){}
        try{android.os.StatFs fs=new android.os.StatFs(getFilesDir().getAbsolutePath());b.append("\n内部存储可用 ").append(String.format(Locale.US,"%.2f GB",fs.getAvailableBytes()/1073741824.0));}catch(Exception ignored){}
        phoneSnapshot=b.toString();return phoneSnapshot;
    }
    private String wifiInfo(){
        if(!networkAvailable)return "无可用网络";
        if(!networkKind.startsWith("1:"))return "当前非 Wi-Fi";
        try{android.net.wifi.WifiManager manager=(android.net.wifi.WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);android.net.wifi.WifiInfo w=manager==null?null:manager.getConnectionInfo();
            if(w!=null){int r=w.getRssi(),speed=w.getLinkSpeed();return "Wi-Fi"+(r<0&&r>-127?" · RSSI "+r+" dBm":"")+(speed>0?" · 链路 "+speed+" Mbps":"");}}
        catch(Exception ignored){}
        return "Wi-Fi";
    }
    private String diagnosticText(){
        long now=SystemClock.elapsedRealtime();String link=connectionPaused?"已暂停":client==null?"未配对":!networkAvailable?"网络不可用":online?(layoutValidated?"在线":"配置同步中"):"等待连接";
        StringBuilder b=new StringBuilder("连接状态：").append(link).append("\n").append(wifiInfo());
        if(client!=null)b.append("\n电脑地址 ").append(client.host()).append(":").append(creds.port);
        b.append("\nAPI /api/state · 本次运行").append("\n最近成功 ").append(stamp(diagnostics.lastSuccess)).append("\n最近 ").append(diagnostics.count()).append(" 次成功率 ").append(ApiData.pct(diagnostics.rate()))
            .append(" (").append(diagnostics.successes()).append("/").append(diagnostics.count()).append(")")
            .append("\n最近耗时 ").append(timing(diagnostics.lastDuration)).append(" · P50 ").append(timing(diagnostics.percentile(.5))).append("\nP95 ").append(timing(diagnostics.percentile(.95)))
            .append(" · 累计失败 ").append(diagnostics.failures).append(" · 恢复 ").append(diagnostics.recoveries);
        if(!error.isEmpty())b.append("\n最近连接错误：").append(error);
        JSONObject p=ApiData.obj(state,"ping");double ms=ApiData.num(p,"ms"),loss=ApiData.num(p,"lossPct");
        b.append("\n\n电脑 Agent Ping ").append(ApiData.ms(ms)).append(" · 丢包 ").append(ApiData.pct(loss)).append("\n目标 ").append(ApiData.str(p,"host","未配置"));
        b.append("\n\n").append(phoneInfo()).append("\n手机运行 ").append(PanelAi.duration(1,now+1)).append(" · APP ").append(PanelAi.duration(appStarted+1,now+1))
            .append("\n采样模式 ").append(lowPower()?"低频（约5秒）":"标准（约2秒）").append("\nAI 额度读取 ").append(stamp(lastQuotaAt)).append("\nAI 会话读取 ").append(stamp(lastWorkAt));
        if(desktopLayout!=null&&desktopLayout.needsWeather()){
            PanelWeather.Snapshot wx=weatherSnapshot();
            b.append("\n天气 ").append(desktopLayout.weather.city.isEmpty()?"已配置":desktopLayout.weather.city)
                .append(" · ").append(wx!=null?"更新 "+stamp(wx.fetchedAt):weatherStatusText());
        }
        b.append("\n\nAPI耗时包含 HTTPS 与服务处理，不是 ICMP Ping；成功率仅统计实际请求，不等同网络丢包。");
        return b.toString();
    }
    void showDiagnostics(){
        final TextView data=text(diagnosticText(),14,FG,false);data.setPadding(dp(16),dp(8),dp(16),dp(8));
        ScrollView sc=new ScrollView(this);sc.addView(data);
        final AlertDialog d=new AlertDialog.Builder(this).setTitle("连接与手机诊断").setView(sc).setPositiveButton("关闭",null).setNeutralButton("立即刷新",null).create();
        final Runnable refresh=new Runnable(){public void run(){if(!d.isShowing()||destroyed)return;data.setText(diagnosticText());ui.postDelayed(this,2000);}};
        showTracked(d,new Runnable(){public void run(){ui.removeCallbacks(refresh);}});
        d.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener(){public void onClick(View v){phoneSampleAt=-30000;poll(true);data.setText(diagnosticText());}});
        ui.postDelayed(refresh,2000);
    }
    private void dashboardMenu(){
        final String[] names={"场景切换","夜间极简时钟（AOD）","组合快捷指令","AI 工作台","电脑控制","监控与提醒","连接与维护","设置"};
        showTracked(new AlertDialog.Builder(this).setTitle("PhoneBox Lite "+APP_VERSION).setItems(names,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){
            if(i==0)showScenes();else if(i==1)enterAod();else if(i==2)showCombo();else if(i==3)subMenu("AI 工作台",new String[]{"工作台详情","提醒记录","刷新 AI 数据"},new Runnable[]{new Runnable(){public void run(){showAiDetails();}},new Runnable(){public void run(){showAiHistory();}},new Runnable(){public void run(){dashboardRefreshAi();}}});
            else if(i==4)subMenu("电脑控制",new String[]{"启动电脑应用","电脑音频控制"},new Runnable[]{new Runnable(){public void run(){loadApps();}},new Runnable(){public void run(){showAudioMixer();}}});
            else if(i==5)subMenu("监控与提醒",new String[]{"监控与操作记录","硬件异常提醒"},new Runnable[]{new Runnable(){public void run(){showMonitorHistory();}},new Runnable(){public void run(){showHardwareAlerts();}}});
            else if(i==6){
                String updLabel=hasAvailableUpdate()?"检查在线更新（发现 v"+latestUpdate.version+"）":"检查在线更新（GitHub）";
                subMenu("连接与维护",new String[]{"连接与手机诊断","自动查找局域网电脑","刷新布局和数据",updLabel,connectionPaused?"恢复连接":"暂停连接","无线维护（更新 / 电源）"},new Runnable[]{new Runnable(){public void run(){showDiagnostics();}},new Runnable(){public void run(){startLanDiscovery(true);}},new Runnable(){public void run(){if(connectionPaused){toast("请先恢复连接");return;}lastConf=lastMedia=lastBatteries=lastAppsPoll=0;aiRefreshPending=true;poll(true);pollWeather(true);pollAirQuality(true);toast("正在刷新布局和数据");}},new Runnable(){public void run(){checkForUpdates(true);}},new Runnable(){public void run(){setConnectionPaused(!connectionPaused);}},new Runnable(){public void run(){openMaintenance();}}});
            }
            else select(3);
        }}).setNegativeButton("返回仪表盘",null).create());
    }
    private void subMenu(String title,String[] labels,final Runnable[] actions){
        showTracked(new AlertDialog.Builder(this).setTitle(title).setItems(labels,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){actions[n].run();}}).setNegativeButton("返回",null).create());
    }
    void openMaintenance(){
        try{Intent i=getPackageManager().getLaunchIntentForPackage("cn.duhang.wifiupdate");if(i==null){toast("请先安装无线维护工具");return;}startActivity(i);}catch(Exception e){toast("无线维护工具不可用");}
    }
    boolean hasAvailableUpdate(){return latestUpdate!=null&&PanelUpdater.isNewer(APP_VERSION,latestUpdate.version);}
    void ignoreUpdateVersion(String version){
        ignoredUpdateVersion=PanelUpdater.normalizeVersion(version);
        if(prefs!=null)prefs.edit().putString("ignoredUpdateVersion",ignoredUpdateVersion).apply();
        toast("已忽略 v"+ignoredUpdateVersion+" 自动提醒");
    }
    private void maybeAutoCheckUpdate(){
        if(!autoCheckUpdates||updateBusy||connectionPaused||!networkAvailable||destroyed||!visible)return;
        if(SystemClock.elapsedRealtime()-appStarted<8000L)return;
        long nowWall=System.currentTimeMillis();
        if(!PanelUpdater.shouldAutoCheck(autoCheckUpdates,nowWall,lastUpdateCheckWall,lastUpdateFailWall))return;
        checkForUpdates(false);
    }
    void checkForUpdates(final boolean manual){
        if(updateBusy){if(manual)toast("正在检查更新，请稍候…");return;}
        if(!networkAvailable||connectionPaused){if(manual)toast("网络不可用或已暂停联网");return;}
        updateBusy=true;
        if(manual)toast("正在从 GitHub 检查更新…");
        final int gen=generation;
        updateWorker.execute(new Runnable(){public void run(){
            PanelUpdater.ReleaseInfo info=null;String err=null;
            try{info=UpdateClient.fetchLatest(APP_VERSION);}
            catch(Exception e){err=e.getMessage()==null?"无法连接 GitHub":e.getMessage();}
            final PanelUpdater.ReleaseInfo res=info;final String fail=err;
            ui.post(new Runnable(){public void run(){
                updateBusy=false;
                if(destroyed)return;
                long nowWall=System.currentTimeMillis();
                if(res==null){
                    lastUpdateFailWall=nowWall;
                    if(manual)alert("检查更新失败",fail+"\n\n仓库：https://github.com/"+PanelUpdater.REPO+"/releases");
                    return;
                }
                lastUpdateCheckWall=nowWall;lastUpdateFailWall=0;
                if(prefs!=null)prefs.edit().putLong("lastUpdateCheckWall",nowWall).apply();
                latestUpdate=res;
                boolean newer=PanelUpdater.isNewer(APP_VERSION,res.version);
                if(manual){
                    if(newer)PanelUpdateDialog.showUpdateAvailable(MainActivity.this,res,true);
                    else toast("当前已是最新版本 v"+APP_VERSION);
                    return;
                }
                if(newer&&PanelUpdater.shouldRemind(APP_VERSION,res,ignoredUpdateVersion,remindedUpdateVersion)){
                    remindedUpdateVersion=res.version;
                    if(prefs!=null)prefs.edit().putString("remindedUpdateVersion",remindedUpdateVersion).apply();
                    publishUpdateNotification(res);
                    if(visible&&!aodActive&&activeDialog==null&&gen==generation){
                        PanelUpdateDialog.showUpdateAvailable(MainActivity.this,res,false);
                    }
                }
            }});
        }});
    }
    private void publishUpdateNotification(PanelUpdater.ReleaseInfo info){
        String title="PhoneBox Lite 发现新版本 v"+info.version;
        String body="当前 v"+APP_VERSION+"，点按查看更新内容并在线升级。";
        toast(title);
        try{
            NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            Intent intent=new Intent(this,MainActivity.class);
            intent.putExtra("openUpdate",true);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent open=PendingIntent.getActivity(this,23000,intent,CompatHelper.pendingIntentFlags(PendingIntent.FLAG_UPDATE_CURRENT));
            boolean vibrate=desktopLayout==null||desktopLayout.vibrate;
            Notification.Builder b=CompatHelper.newNotificationBuilder(this,CompatHelper.CH_UPDATE,false,vibrate)
                .setSmallIcon(getApplicationInfo().icon)
                .setContentTitle(title).setContentText(body).setContentIntent(open).setAutoCancel(true).setWhen(System.currentTimeMillis());
            if(Build.VERSION.SDK_INT<26&&vibrate)b.setDefaults(Notification.DEFAULT_VIBRATE);
            if(nm!=null)nm.notify(updateNotificationId,b.build());
        }catch(Exception ignored){}
    }
    private PanelLayout.Page scenePage(String kind){
        if(desktopLayout==null||desktopLayout.pages.isEmpty())return null;
        if("home".equals(kind))return desktopLayout.page("");
        PanelLayout.Page best=null;int value=0;
        for(PanelLayout.Page p:desktopLayout.pages){ArrayList<String> types=new ArrayList<String>();for(PanelLayout.Widget w:p.widgets)types.add(w.type);
             int score=PanelScenes.score(kind,p.id,types);if(score>value){value=score;best=p;}}
        return best;
    }
    private void showScenes(){
        if(desktopLayout==null||desktopLayout.pages.isEmpty()){toast("尚未同步电脑布局");return;}
        LinearLayout content=column();content.setPadding(dp(14),dp(5),dp(14),dp(6));
        final Switch pin=new Switch(this);pin.setText("固定当前场景（暂停自动轮播 / 返回首页）");pin.setTextColor(FG);pin.setChecked(scenePinned);content.addView(pin);
        content.addView(text("不修改电脑配置。夜间调暗仍有效。",11,MUTED,false));
        final AlertDialog d=new AlertDialog.Builder(this).setTitle("场景切换").setPositiveButton("关闭",null).create();
        pin.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton v,boolean checked){scenePinned=checked;lastTouchAt=lastPageAt=SystemClock.elapsedRealtime();header();}});
        LinearLayout line=null;int k=0;for(String kind:PanelScenes.KINDS){if(k%2==0){line=row();content.addView(line);}final PanelLayout.Page p=scenePage(kind);Button b=btn(PanelScenes.title(kind)+(p==null?"\n未配置":"\n"+p.title),p!=null&&p.id.equals(desktopPage)?TEAL:BOX,new View.OnClickListener(){public void onClick(View v){if(p!=null){d.dismiss();openDashboardPage(p.id);}}});b.setEnabled(p!=null);b.setAlpha(p==null?.5f:1f);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(52),1);lp.setMargins(dp(2),dp(3),dp(2),dp(3));line.addView(b,lp);k++;}if(k%2==1)line.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        addButton(content,btn("浏览所有已启用页面",BOX,new View.OnClickListener(){public void onClick(View v){d.dismiss();showPagePicker();}}));
        ScrollView sc=new ScrollView(this);sc.addView(content);d.setView(sc);showTracked(d);
    }
    private void showPagePicker(){
        if(desktopLayout==null)return;final List<PanelLayout.Page> pages=new ArrayList<PanelLayout.Page>(desktopLayout.pages);String[] names=new String[pages.size()];
        for(int n=0;n<names.length;n++)names[n]=pages.get(n).title;showTracked(new AlertDialog.Builder(this).setTitle("全部页面").setItems(names,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){openDashboardPage(pages.get(n).id);}}).setNegativeButton("取消",null).create());
    }
    private void loadCombo(){
        comboSteps.clear();comboOwner=creds==null?"":creds.pin;if(comboOwner.isEmpty())return;
        try{JSONArray a=new JSONArray(prefs.getString("combo_"+comboOwner,"[]"));ArrayList<String> in=new ArrayList<String>();for(int n=0;n<a.length()&&n<6;n++)in.add(a.optString(n));if(PanelScenes.validPlan(in))comboSteps.addAll(in);}catch(Exception ignored){}
    }
    private void saveCombo(){if(!comboOwner.isEmpty()){JSONArray a=new JSONArray();for(String id:comboSteps)a.put(id);prefs.edit().putString("combo_"+comboOwner,a.toString()).apply();}}
    private JSONArray shortcutList(JSONObject envelope){return ApiData.arr(ApiData.obj(envelope,"config"),"shortcuts");}
    private boolean comboEligible(JSONObject item){return item!=null&&PanelScenes.eligible(item.optString("id"),item.optBoolean("toggle"),item.optBoolean("hold"),item.optBoolean("cycle"));}
    private String stepName(String id){JSONObject item=PanelActions.find(shortcutList(config),id);return item==null?id:ApiData.str(item,"label",id);}
    private void showCombo(){
        if(comboRunning){toast("组合正在执行，请在进度窗口取消");return;}
        LinearLayout content=column();content.setPadding(dp(14),dp(6),dp(14),dp(8));content.addView(text("仅限已配置的应用启动快捷项，最多5条。按添加顺序执行，所有步骤需明确确认，不自动重试。",12,MUTED,false));
        final AlertDialog d=new AlertDialog.Builder(this).setTitle("组合快捷指令").setNegativeButton("关闭",null).setPositiveButton("预览并执行",null).create();
        if(comboSteps.isEmpty())content.addView(text("尚未添加指令",14,MUTED,false));
        for(int n=0;n<comboSteps.size();n++){final int index=n;String id=comboSteps.get(n);boolean available=comboEligible(PanelActions.find(shortcutList(config),id));addButton(content,btn((n+1)+". "+stepName(id)+(available?"":" · 不可用")+"   ×",BOX,new View.OnClickListener(){public void onClick(View v){comboSteps.remove(index);saveCombo();d.dismiss();showCombo();}}));}
        Button add=btn("添加下一步",BOX,new View.OnClickListener(){public void onClick(View v){d.dismiss();chooseComboStep();}});add.setEnabled(comboSteps.size()<PanelScenes.MAX_STEPS);add.setAlpha(add.isEnabled()?1f:.45f);addButton(content,add);
        ScrollView sc=new ScrollView(this);sc.addView(content);d.setView(sc);showTracked(d);Button run=d.getButton(DialogInterface.BUTTON_POSITIVE);run.setEnabled(PanelScenes.validPlan(comboSteps)&&canDashboardAction());run.setOnClickListener(new View.OnClickListener(){public void onClick(View v){d.dismiss();confirmCombo();}});
    }
    private void chooseComboStep(){
        final ArrayList<String> ids=new ArrayList<String>();ArrayList<String> labels=new ArrayList<String>();JSONArray a=shortcutList(config);
        for(int n=0;n<a.length();n++){JSONObject item=a.optJSONObject(n);if(comboEligible(item)&&!comboSteps.contains(item.optString("id"))){ids.add(item.optString("id"));labels.add(ApiData.str(item,"label",item.optString("id")));}}
        if(ids.isEmpty()){toast("没有其他可组合的应用启动快捷项");showCombo();return;}
        showTracked(new AlertDialog.Builder(this).setTitle("添加下一步").setItems(labels.toArray(new String[labels.size()]),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(comboSteps.size()<PanelScenes.MAX_STEPS){comboSteps.add(ids.get(n));saveCombo();}showCombo();}}).setNegativeButton("返回",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){showCombo();}}).create());
    }
    private void confirmCombo(){
        if(!canDashboardAction()||!PanelScenes.validPlan(comboSteps)){toast("组合不可执行，请检查连接");return;}
        final ArrayList<String> ids=new ArrayList<String>(comboSteps);final String version=ApiData.str(config,"version","");if(version.isEmpty()){toast("配置版本未知");return;}
        StringBuilder b=new StringBuilder();for(int n=0;n<ids.size();n++){String id=ids.get(n);if(!comboEligible(PanelActions.find(shortcutList(config),id))){toast("组合含已失效的指令");return;}b.append(n+1).append(". ").append(stepName(id)).append("\n");}
        b.append("\n仅发送应用启动请求；Agent 接受不代表应用已成功打开。出错或取消即停止剩余步骤；已经发送的动作不可撤销。");
        showTracked(new AlertDialog.Builder(this).setTitle("确认执行组合？").setMessage(b.toString()).setNegativeButton("取消",null).setPositiveButton("执行",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){startCombo(ids,version);}}).create());
    }
    private String comboResult(String reason){if(reason.equals("complete"))return "全部请求已获 Agent 受理";if(reason.equals("cancelled"))return "已取消剩余步骤";if(reason.equals("stale"))return "电脑配置已变更，停止";if(reason.equals("rejected"))return "Agent 拒绝请求，停止";if(reason.equals("validation_failed"))return "无法验证连接或配置，停止";if(reason.equals("unconfirmed"))return "请求结果未确认，停止且不重试";return "组合无效";}
    private void startCombo(final ArrayList<String> ids,final String version){
        if(!canDashboardAction()||!version.equals(ApiData.str(config,"version",""))||!PanelScenes.validPlan(ids)){toast("连接或配置已变化，请重新确认");return;}
        final AgentClient link=client;final int gen=generation;final java.util.HashMap<String,String> labels=new java.util.HashMap<String,String>();for(String id:ids)labels.put(id,stepName(id));
        comboRunning=true;comboCancel=false;actionBusy=true;
        final TextView progress=text("正在验证配置…",14,FG,false);progress.setPadding(dp(18),dp(12),dp(18),dp(12));
        final AlertDialog d=new AlertDialog.Builder(this).setTitle("组合执行进度").setView(progress).setNegativeButton("停止剩余步骤",null).setCancelable(false).create();
        showTracked(d,new Runnable(){public void run(){if(comboRunning)comboCancel=true;}});
        d.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(new View.OnClickListener(){public void onClick(View v){comboCancel=true;progress.append("\n正在停止，已发出的请求不会撤销。");v.setEnabled(false);}});
        header();updateDesktop();
        worker.execute(new Runnable(){public void run(){
            final PanelScenes.Result result=PanelScenes.execute(ids,new PanelScenes.Executor(){
                public boolean cancelled(){return comboCancel||Thread.currentThread().isInterrupted();}
                public boolean validate(String id)throws Exception{JSONObject fresh=link.get("/api/config");return version.equals(ApiData.str(fresh,"version",""))&&comboEligible(PanelActions.find(shortcutList(fresh),id));}
                public boolean send(String id)throws Exception{JSONObject response=link.post("/api/run/"+AgentClient.enc(id));int ack=PanelScenes.acknowledgement(response.has("ok"),response.optBoolean("ok",false),response.optBoolean("_httpEmpty",false));if(ack<0)throw new java.io.IOException("ack unknown");return ack==1;}
                public void report(final String id,final String msg){ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;String label=labels.get(id);String status=msg.equals("accepted")?"已接受":msg.equals("unconfirmed")?"未确认":msg.equals("stale")?"配置变化":msg.equals("rejected")?"拒绝":"验证失败";progress.append("\n"+label+" · "+status);recordCommand(label,status);}});}
            });
            ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;comboRunning=false;actionBusy=false;String msg=result.accepted+"/"+ids.size()+" · "+comboResult(result.reason);progress.append("\n\n"+msg);recordCommand("组合",result.reason.equals("complete")?"已完成发送":"已停止");if(d.isShowing()){Button close=d.getButton(DialogInterface.BUTTON_NEGATIVE);close.setText("关闭");close.setEnabled(true);close.setOnClickListener(new View.OnClickListener(){public void onClick(View v){d.dismiss();}});}bumpDesktop();header();updateDesktop();lastMedia=lastControl=0;if(visible)poll(true);}});
        }});
    }
    private void showDashboard(){
        PanelLayout.Page current=desktopLayout.page(desktopPage);
        if(current==null)return;
        desktopPage=current.id;if(!shownPage.equals(desktopPage)){shownPage=desktopPage;lastPageAt=SystemClock.elapsedRealtime();}dashboardVisible=true;settingsConnection=null;
        root=column();root.setBackgroundColor(DesktopPanel.themeBackground(desktopLayout.theme));setContentView(root);
        Configuration c=getResources().getConfiguration();
        boolean upright=c.orientation==Configuration.ORIENTATION_PORTRAIT;
        boolean tablet=desktopLayout.moreRows&&Math.min(c.screenWidthDp,c.screenHeightDp)>=600;
        double aspect=(double)Math.max(1,Math.max(c.screenWidthDp,c.screenHeightDp)-28)/Math.max(1,Math.min(c.screenWidthDp,c.screenHeightDp)-27);
        int rows=tablet?PanelLayout.bound((int)Math.round(6*(752.0/333)/aspect),6,18):6;
        PanelLayout.Grid grid=current.grid(upright,rows,tablet?12:6);
        desktopPanel=new DesktopPanel(this,current.id,grid,current.style,desktopLayout);
        bumpDesktop();
        boolean side=!desktopLayout.navSide.equals("bottom");
        root.setOrientation(side?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        LinearLayout nav=buildDashboardNav(current,side);
        if(side&&desktopLayout.navSide.equals("left"))root.addView(nav,new LinearLayout.LayoutParams(dp(desktopLayout.navMode.equals("bar")?84:54),-1));
        root.addView(desktopPanel,side?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));
        if(side&&desktopLayout.navSide.equals("right"))root.addView(nav,new LinearLayout.LayoutParams(dp(desktopLayout.navMode.equals("bar")?84:54),-1));
        if(!side)root.addView(nav,new LinearLayout.LayoutParams(-1,dp(desktopLayout.navMode.equals("bar")?40:36)));
        header();updateDesktop();immersive();
    }
    private LinearLayout buildDashboardNav(PanelLayout.Page current,boolean side){
        LinearLayout nav=side?column():row();nav.setGravity(Gravity.CENTER);nav.setPadding(dp(4),dp(1),dp(4),dp(1));
        boolean hide=desktopLayout.navMode.equals("hidden"),barMode=desktopLayout.navMode.equals("bar");
        LinearLayout items=side?column():row();items.setGravity(Gravity.CENTER);
        int accent=DesktopPanel.color(desktopLayout.accent,TEAL);
        if(!hide){
            if(barMode){
                for(final PanelLayout.Page p:desktopLayout.pages){
                    TextView tab=dashboardNav(p.title,new View.OnClickListener(){public void onClick(View v){openDashboardPage(p.id);}});
                    tab.setPadding(dp(5),0,dp(5),0);tab.setTextSize(11);if(p==current){tab.setBackground(bg(accent,6));tab.setTextColor(0xff071711);}
                    LinearLayout.LayoutParams t=side?new LinearLayout.LayoutParams(-1,dp(43)):new LinearLayout.LayoutParams(-2,-1);
                    t.setMargins(dp(2),dp(2),dp(2),dp(2));items.addView(tab,t);
                }
                if(side){ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);sc.setFillViewport(false);sc.addView(items);nav.addView(sc,new LinearLayout.LayoutParams(-1,0,1));}
                else{HorizontalScrollView sc=new HorizontalScrollView(this);sc.setHorizontalScrollBarEnabled(false);sc.setFillViewport(false);sc.addView(items);nav.addView(sc,new LinearLayout.LayoutParams(0,-1,1));}
            }else{
                if(!side){
                    TextView title=dashboardNav(current.title,new View.OnClickListener(){public void onClick(View v){chooseDashboard();}});
                    title.setTextSize(11);int titleWidth=PanelLayout.bound(getResources().getConfiguration().screenWidthDp/7,38,84);nav.addView(title,new LinearLayout.LayoutParams(dp(titleWidth),-1));
                    title.setContentDescription("当前页面："+current.title+"，点按选择页面");
                }
                View selectedDot=null;
                for(final PanelLayout.Page p:desktopLayout.pages){
                    TextView dot=dashboardNav(p==current?"●":"○",new View.OnClickListener(){public void onClick(View v){openDashboardPage(p.id);}});
                    dot.setContentDescription(p.title);dot.setTextSize(13);dot.setTextColor(p==current?accent:DesktopPanel.themeText(desktopLayout.theme));
                    items.addView(dot,side?new LinearLayout.LayoutParams(-1,dp(30)):new LinearLayout.LayoutParams(dp(23),-1));
                    if(p==current)selectedDot=dot;
                }
                final View selected=selectedDot;
                if(side){
                    final ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);sc.setFillViewport(true);
                    sc.addView(items,new ScrollView.LayoutParams(-1,-2));nav.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
                    if(selected!=null)sc.post(new Runnable(){public void run(){sc.scrollTo(0,Math.max(0,selected.getTop()-(sc.getHeight()-selected.getHeight())/2));}});
                }else{
                    final HorizontalScrollView sc=new HorizontalScrollView(this);sc.setHorizontalScrollBarEnabled(false);sc.setFillViewport(true);
                    sc.addView(items,new HorizontalScrollView.LayoutParams(-2,-1));nav.addView(sc,new LinearLayout.LayoutParams(0,-1,1));
                    if(selected!=null)sc.post(new Runnable(){public void run(){sc.scrollTo(Math.max(0,selected.getLeft()-(sc.getWidth()-selected.getWidth())/2),0);}});
                }
            }
        }else nav.addView(new View(this),side?new LinearLayout.LayoutParams(-1,0,1):new LinearLayout.LayoutParams(0,-1,1));
        dashboardStatus=dashboardNav(online?"在线":"离线",new View.OnClickListener(){public void onClick(View v){showDiagnostics();}});dashboardStatus.setTextSize(11);nav.addView(dashboardStatus,side?new LinearLayout.LayoutParams(-1,dp(25)):new LinearLayout.LayoutParams(dp(46),-1));
        TextView scene=dashboardNav("场景",new View.OnClickListener(){public void onClick(View v){showScenes();}});
        nav.addView(scene,side?new LinearLayout.LayoutParams(-1,dp(33)):new LinearLayout.LayoutParams(dp(40),-1));
        TextView orientation=dashboardNav(orientationLabel(),new View.OnClickListener(){public void onClick(View v){showOrientationPicker();}});
        orientation.setTextColor(accent);orientation.setContentDescription("屏幕方向："+orientationLabel()+"，点按切换自动、横屏或竖屏");
        nav.addView(orientation,side?new LinearLayout.LayoutParams(-1,dp(36)):new LinearLayout.LayoutParams(dp(44),-1));
        TextView menu=dashboardNav("菜单",new View.OnClickListener(){public void onClick(View v){dashboardMenu();}});
        nav.addView(menu,side?new LinearLayout.LayoutParams(-1,dp(40)):new LinearLayout.LayoutParams(dp(48),-1));return nav;
    }
    private TextView dashboardNav(String title,View.OnClickListener listener){
        TextView v=new TextView(this);v.setText(title);v.setTextSize(12);v.setTextColor(DesktopPanel.themeText(desktopLayout.theme));v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);if(listener!=null){v.setOnClickListener(listener);v.setFocusable(true);}return v;
    }
    void header(){
        if(dashboardStatus!=null){
            String status=connectionPaused?"已暂停":online?(layoutValidated?"在线":"待同步"):!networkAvailable?"无网络":"离线";
            if(online&&layoutValidated){if(actionBusy)status="执行中";else if(SystemClock.elapsedRealtime()-commandFeedbackAt<4500&&!commandFeedback.isEmpty())status=commandFeedback;}
            dashboardStatus.setText(status);dashboardStatus.setTextColor(online&&layoutValidated&&!status.equals("失败")&&!status.equals("未确认")?TEAL:YELLOW);
            dashboardStatus.setContentDescription(status+(online&&layoutValidated?"":cachedAt>0?"，本地缓存布局，控制已禁用":"，控制已禁用"));
        }
        if(headerPc==null)return;
        headerPc.setText(creds==null?"未配对":creds.pc);
        String s;int color;
        if(pairBusy){s="● 配对中";color=YELLOW;}
        else if(client==null){s="○ 未连接";color=MUTED;}
        else if(online){s="● 已连接";color=TEAL;}
        else {if(lastContent==0)s="○ 连接中 / 离线";else{scratchDate.setTime(lastContent);s="○ 离线 · "+fmtHM.format(scratchDate);}color=YELLOW;}
        headerStatus.setText(s);headerStatus.setTextColor(color);
        scratchDate.setTime(System.currentTimeMillis());
        headerClock.setText(fmtHM.format(scratchDate));
        if(page==3&&settingsConnection!=null){settingsConnection.setText(connectionPaused?"连接已暂停":!networkAvailable?"无可用网络，等待恢复":pairBusy?"正在安全配对…":client==null?"等待配对":online?"已连接 "+client.host()+":"+creds.port:error.isEmpty()?"正在检查电脑连接…":error);settingsConnection.setTextColor(online?TEAL:MUTED);}
    }
    private void renderPage(boolean keepScroll){
        if(page==4&&desktopLayout!=null&&desktopLayout.page(desktopPage)!=null&&creds!=null){showDashboard();return;}
        if(dashboardVisible){build();return;}
        if(body==null)return;int y=keepScroll?scroll.getScrollY():0;body.removeAllViews();desktopPanel=null;settingsConnection=null;
        if(page==4)desktop();else settings();
        if(keepScroll)scroll.scrollTo(0,y);else scroll.scrollTo(0,0);
    }
    private void desktop(){
        if(requirePair())return;
        final PanelLayout.Page current=desktopLayout==null?null:desktopLayout.page(desktopPage);
        if(current==null){
            empty(body,"正在等待电脑布局","请确认电脑 Agent 已启动并连接同一网络，电脑端至少启用一个页面。",false);
            addButton(body,btn("重新读取布局",BOX,new View.OnClickListener(){public void onClick(View v){lastConf=0;poll(true);}}));return;
        }
        desktopPage=current.id;
        HorizontalScrollView bar=new HorizontalScrollView(this);bar.setHorizontalScrollBarEnabled(false);
        LinearLayout list=row();
        for(final PanelLayout.Page item:desktopLayout.pages){
            Button b=btn(item.title.length()==0?item.id:item.title,item==current?TEAL:BOX,new View.OnClickListener(){
                public void onClick(View v){desktopPage=item.id;renderPage(false);}
            });
            b.setSingleLine(true);b.setMaxWidth(dp(172));b.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,dp(34));bp.rightMargin=dp(5);list.addView(b,bp);
        }
        bar.addView(list);body.addView(bar,new LinearLayout.LayoutParams(-1,dp(36)));gap(body,4);
        Configuration c=getResources().getConfiguration();
        boolean upright=c.orientation==Configuration.ORIENTATION_PORTRAIT;
        boolean tablet=desktopLayout.moreRows&&Math.min(c.screenWidthDp,c.screenHeightDp)>=600;
        double aspect=(double)Math.max(1,Math.max(c.screenWidthDp,c.screenHeightDp)-28)/Math.max(1,Math.min(c.screenWidthDp,c.screenHeightDp)-27);
        int rows=tablet?PanelLayout.bound((int)Math.round(6*(752.0/333)/aspect),6,18):6;
        PanelLayout.Grid grid=current.grid(upright,rows,tablet?12:6);
        if(grid.items.isEmpty()){
            empty(body,"这个页面没有可显示的组件","请检查电脑端对应方向的组件位置。",false);return;
        }
        desktopPanel=new DesktopPanel(this,current.id,grid,current.style,desktopLayout);
        bumpDesktop();
        body.addView(desktopPanel,new LinearLayout.LayoutParams(-1,-2));updateDesktop();
    }
    private void updateDesktop(){
        if(desktopPanel!=null&&page==4&&!aodActive)desktopPanel.update(state,quota,media,work,procs,ApiData.arr(ApiData.obj(config,"config"),"shortcuts"),online,desktopDataRev);
        if(audioDialogView!=null)audioDialogView.update(controlState,audioFresh());
        queuePanelAssets();
    }
    android.graphics.Bitmap panelBitmap(PanelAssets.Request request){return panelAssets.get(request);}
    private void queuePanelAssets(){
        if(page!=4||desktopPanel==null||desktopLayout==null||!online||connectionPaused||client==null||imageBusy||!visible||destroyed)return;
        PanelLayout.Page p=desktopLayout.page(desktopPage);if(p==null)return;
        final java.util.LinkedHashMap<String,PanelAssets.Request> wanted=new java.util.LinkedHashMap<String,PanelAssets.Request>();
        long now=SystemClock.elapsedRealtime();
        PanelAssets.Request wall=PanelAssets.wallpaper(desktopLayout.wallRev);if(panelAssets.needs(wall,now))wanted.put(wall.key,wall);
        JSONArray shortcuts=ApiData.arr(ApiData.obj(config,"config"),"shortcuts");
        for(PanelLayout.Widget w:p.widgets){
            if(w.type.equals("shortcuts")||w.type.equals("button"))for(JSONObject x:PanelActions.selected(shortcuts,w)){
                PanelAssets.Request r=PanelAssets.shortcut(x);if(panelAssets.needs(r,now))wanted.put(r.key,r);
            }
            if(w.type.equals("media")){
                PanelAssets.Request r=PanelAssets.art(ApiData.obj(media!=null?media:state,"media"));if(panelAssets.needs(r,now))wanted.put(r.key,r);
            }
        }
        if(wanted.isEmpty())return;
        final List<PanelAssets.Request> batch=new ArrayList<PanelAssets.Request>();for(PanelAssets.Request r:wanted.values()){if(batch.size()>=4)break;batch.add(r);}
        final int gen=generation;final AgentClient link=client;final PanelAssets cache=panelAssets;imageBusy=true;
        imageWorker.execute(new Runnable(){public void run(){
            for(PanelAssets.Request r:batch){
                android.graphics.Bitmap b=null;try{b=PanelAssets.fetch(link,r);}catch(Exception ignored){}catch(OutOfMemoryError ignored){}
                cache.attempted(r,b,SystemClock.elapsedRealtime());
            }
            ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;imageBusy=false;bumpDesktop();if(desktopPanel!=null&&page==4)updateDesktop();}});
        }});
    }
    private void empty(LinearLayout parent,String title,String detail,boolean setup){
        LinearLayout box=panel(parent,title);box.addView(text(detail,13,MUTED,false));
        if(setup)addButton(box,btn("打开配对设置",TEAL,new View.OnClickListener(){public void onClick(View v){select(3);}}));
    }
    private boolean requirePair(){if(creds!=null)return false;empty(body,"还未连接电脑","打开设置扫描 PhoneBox 电脑端的配对二维码。无需 USB、ADB 或 Root。",true);return true;}
    private void loadApps(){
        if(!canDashboardAction()){toast("电脑未连接或正在处理操作");return;}final int gen=generation;final AgentClient link=client;
        actionBusy=true;bumpDesktop();updateDesktop();toast("正在获取电脑应用…");
        worker.execute(new Runnable(){public void run(){
            JSONObject value=null;String err=null;try{value=link.get("/api/apps");}catch(Exception e){err=error(e);}
            final JSONObject j=value;final String msg=err;
            ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;actionBusy=false;bumpDesktop();updateDesktop();
                if(msg!=null){alert("读取失败",msg);return;}apps=j;
                if(!j.optBoolean("canOpen")){alert("电脑端未允许应用启动","在 PhoneBox 电脑端启用允许启动的应用小组件，或者直接创建快捷指令。");return;}PanelDialogs.appPicker(MainActivity.this,j);
            }});
        }});
    }
    private void runCommand(final String name,final String path,boolean confirm){
        if(!canDashboardAction()){toast("电脑未连接或正在处理其他操作");return;}
        if(confirm){final String expectedVersion=ApiData.str(config,"version","");showTracked(new AlertDialog.Builder(this).setTitle("执行电脑操作？").setMessage(name+"\n将在已配对电脑上执行一次。")
          .setNegativeButton("取消",null).setPositiveButton("执行",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){if(!expectedVersion.equals(ApiData.str(config,"version",""))){toast("电脑配置已更新，请重新点按指令");return;}runCommand(name,path,false);}}).create());return;}
        final AgentClient link=client;final int gen=generation;actionBusy=true;controlError="正在执行："+name;bumpDesktop();updateDesktop();
        worker.execute(new Runnable(){public void run(){
            String msg;boolean ok=false,unknown=false;try{JSONObject r=link.post(path);
                if(path.startsWith("/api/controls/command/")&&!r.optBoolean("ok",false)||r.has("ok")&&!r.optBoolean("ok")){msg="电脑未接受指令";}else{msg=(path.startsWith("/api/controls/command/")?"已确认：":"已发送：")+name;ok=true;}
            }catch(Exception e){unknown=e instanceof AgentClient.UnknownAction;msg=error(e);}
            final String result=msg;final boolean success=ok,uncertain=unknown;
            ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;actionBusy=false;controlError=result;if(!success&&"/api/media/playpause".equals(path))mediaProgress.clearPlayHold();recordCommand(name,success?(path.startsWith("/api/controls/command/")?"已确认":"已发送"):uncertain?"未确认":"失败");bumpDesktop();updateDesktop();toast(result);if(!success)alert("操作未确认",result);lastMedia=lastControl=0;poll(true);if(success&&path.startsWith("/api/media/"))scheduleMediaFollowUp(gen);}});
        }});
    }
    private void scheduleMediaFollowUp(final int gen){
        long[] delays={450L,1200L};
        for(long d:delays){
            ui.postDelayed(new Runnable(){public void run(){
                if(destroyed||gen!=generation||!visible||!online||connectionPaused)return;
                lastMedia=0;poll(true);
            }},d);
        }
    }

    private void settings(){PanelSettingsBuilder.build(this,body);}
    void clearMonitorHistory(){archive.clear();telemetry.clear();archiveDirty=true;saveMonitorArchive(true);toast("监控历史已清除");}
    void reconnectNow(){failures=0;poll(true);}
    void paste(){
        if(pairBusy)return;
        final EditText edit=new EditText(this);edit.setHint("https://ersinkoc.github.io/phonebox/pair/#…");
        edit.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);edit.setMinLines(2);
        showTracked(new AlertDialog.Builder(this).setTitle("粘贴电脑端配对链接").setMessage("在电脑的 Wi-Fi 配对弹窗点击“复制链接”，粘贴完整链接。配对码有效 5 分钟。")
          .setView(edit).setNegativeButton("取消",null).setPositiveButton("检查",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){confirmPair(edit.getText().toString());}}).create());
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==SCAN&&result==RESULT_OK&&data!=null)confirmPair(data.getStringExtra("link"));}
    private void confirmPair(String raw){
        final PairLink link;try{link=PairLink.parse(raw);}catch(Exception e){alert("配对链接无效","请扫描第二个二维码，或粘贴电脑端完整配对链接。");return;}
        String ips=TextUtils.join(", ",link.hosts);
        showTracked(new AlertDialog.Builder(this).setTitle("确认配对电脑").setMessage("电脑："+link.pc+"\n地址："+ips+":"+link.port+"\n核对指纹："+link.check()+"\n\n请确认与电脑配对窗口显示的指纹相同。")
            .setNegativeButton("取消",null).setPositiveButton("一致，配对",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){pair(link);}}).create());
    }
    private void pair(final PairLink link){
        if(pairBusy)return;pairBusy=true;header();final int gen=generation;
        worker.execute(new Runnable(){public void run(){
            AgentClient.Credentials c=null;String failure=null;try{c=AgentClient.claim(link,model);}catch(Exception e){failure=e.getMessage()==null?"配对失败":e.getMessage();}
            final AgentClient.Credentials result=c;final String err=failure;
            ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;pairBusy=false;if(result==null){header();alert("配对失败",err);return;}save(result);}});
        }});
    }
    private void save(AgentClient.Credentials c){
        try{
            AgentClient fresh=new AgentClient(c,deviceId,model);
            if(!prefs.edit().putString("pair",c.json().toString()).commit())throw new java.io.IOException("无法保存");
            generation++;PanelCache.clear(prefs);creds=c;client=fresh;reset();loadAiMarks();connectionPaused=false;prefs.edit().putBoolean("connectionPaused",false).apply();page=4;renderPage(false);header();poll(true);
        }catch(Exception e){alert("保存失败","无法保存本机配对，请重新配对。");}
    }
    private void reset(){
        cancelPower();powerGate=null;
        inFlight=false;actionBusy=false;pairBusy=false;online=false;layoutValidated=false;cachedAt=0;shownPage="";networkEpoch++;panelAssets=new PanelAssets();imageBusy=false;failures=0;lastState=lastContent=lastAi=lastWork=lastWorkAt=lastMedia=lastConf=lastProcs=0;aiTracker.reset();aiHistory.clear();
        state=quota=work=config=apps=media=procs=controlState=batteriesData=null;stocksData=null;stockMinutesMap.clear();mediaProgress.reset();weatherData=null;weatherFailed=false;weatherFailAt=0;weatherForKey="";airData=null;airFailed=false;airFailAt=0;airForKey="";lastBatteries=lastAppsPoll=lastStocks=0;bumpDesktop();comboCancel=true;comboRunning=false;scenePinned=false;loadCombo();diagnostics.clear(SystemClock.elapsedRealtime());lastQuotaAt=lastStateAt=0;quotaFetchFailed=workFetchFailed=false;aiRefreshPending=false;telemetry.clear();hardwareAlarm.reset();monitorRun="";hardwareHistory.clear();loadMonitorArchive();lastControl=lastControlAt=0;commandHistory.clear();commandFeedback="";commandFeedbackAt=0;desktopLayout=null;desktopPage="";error=aiError=controlError="";
    }
    void forget(){
        showTracked(new AlertDialog.Builder(this).setTitle("清除本机配对？").setMessage("本机将删除保存的访问密钥。如果需要撤销所有旧设备，请在电脑端重新生成 Wi-Fi 密钥。")
          .setNegativeButton("取消",null).setPositiveButton("清除",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
              generation++;prefs.edit().remove("pair").remove(PanelCache.KEY).remove("aiQuotaMarks").commit();creds=null;client=null;reset();page=3;renderPage(false);header();
          }}).create());
    }
    void address(){
        if(creds==null||pairBusy)return;LinearLayout v=column();v.setPadding(dp(14),0,dp(14),0);
        final EditText ip=new EditText(this),port=new EditText(this);ip.setSingleLine(true);ip.setText(creds.hosts.get(0));ip.setHint("192.168.x.x");port.setInputType(InputType.TYPE_CLASS_NUMBER);port.setText(String.valueOf(creds.port));v.addView(ip);v.addView(port);
        showTracked(new AlertDialog.Builder(this).setTitle("添加 / 更新电脑地址").setMessage("必须是同一台电脑；仍验证原来的 SHA-256 证书指纹，并保留家/公司历史地址以便换网自动切换。")
          .setView(v).setNegativeButton("取消",null).setPositiveButton("验证并保存",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
            String host=ip.getText().toString().trim();int p;try{p=Integer.parseInt(port.getText().toString());}catch(Exception e){p=0;}
            if(!PairLink.local(host)||p<1||p>65535){alert("无效地址","请输入局域网 IPv4 地址及有效端口。");return;}testAddress(creds.withHost(host,p));
          }}).create());
    }
    void manageSavedHosts(){
        if(creds==null||creds.hosts.isEmpty()){toast("尚未配对电脑");return;}
        final List<String> list=new ArrayList<String>(creds.hosts);
        String[] items=new String[list.size()];
        for(int i=0;i<list.size();i++)items[i]=list.get(i)+":"+creds.port+(i==0?"（优先）":"");
        showTracked(new AlertDialog.Builder(this).setTitle("已记住的电脑地址（最多 8 个）")
            .setItems(items,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int which){
                if(which<0||which>=list.size())return;
                final String target=list.get(which);
                AlertDialog.Builder b=new AlertDialog.Builder(MainActivity.this).setTitle(target+":"+creds.port)
                    .setPositiveButton("设为优先并重连",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d2,int w2){
                        adoptSavedCredentials(creds.promoteHost(target),true);
                    }})
                    .setNegativeButton("关闭",null);
                if(creds.hosts.size()>1){
                    b.setNeutralButton("移除此地址",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d2,int w2){
                        adoptSavedCredentials(creds.removeHost(target),false);
                        toast("已移除 "+target);
                    }});
                }
                showTracked(b.create());
            }}).setNegativeButton("关闭",null).create());
    }
    private void testAddress(final AgentClient.Credentials c){
        if(pairBusy)return;pairBusy=true;header();final int gen=generation;
        worker.execute(new Runnable(){public void run(){
            String failure=null;try{AgentClient a=new AgentClient(c,deviceId,model);a.get("/api/state");}catch(Exception e){failure=error(e);}
            final String err=failure;ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;pairBusy=false;
                if(err==null)adoptSavedCredentials(c,true);else{header();alert("未更新地址",err);}}});
        }});
    }
    private void adoptSavedCredentials(AgentClient.Credentials updated,boolean reconnect){
        if(updated==null)return;
        try{
            AgentClient fresh=new AgentClient(updated,deviceId,model);
            prefs.edit().putString("pair",updated.json().toString()).apply();
            creds=updated;client=fresh;
            if(reconnect){
                failures=0;lastState=0;error="";
                header();if(page==3)renderPage(true);
                poll(true);
                toast("已切换至 "+updated.hosts.get(0)+":"+updated.port);
            }else{
                header();if(page==3)renderPage(true);
            }
        }catch(Exception e){alert("保存地址失败","无法应用新的地址配置。");}
    }
    private void promoteActiveHostIfNeeded(){
        if(creds==null||client==null||creds.hosts.size()<=1)return;
        String active=client.host();
        if(active.equals(creds.hosts.get(0)))return;
        try{
            AgentClient.Credentials promoted=creds.promoteHost(active);
            creds=promoted;
            prefs.edit().putString("pair",promoted.json().toString()).apply();
        }catch(Exception ignored){}
    }
    private void cancelLanDiscovery(){
        PanelLanDiscovery.CancelFlag f=lanScanCancel;
        if(f!=null)f.cancelled=true;
    }
    private void maybeAutoDiscoverLan(){
        if(creds==null||lanScanBusy||pairBusy||connectionPaused||!visible||destroyed)return;
        String selfIp=PanelLanDiscovery.localWifiIpv4(this);
        String prefix=PanelLanDiscovery.subnetPrefix(selfIp);
        long now=SystemClock.elapsedRealtime();
        boolean onWifi=networkKind.startsWith("1:");
        if(!PanelLanDiscovery.shouldAutoScan(autoLanDiscovery,online,networkAvailable,onWifi,failures,prefix,lastScannedPrefix,now,lastLanScanElapsed))return;
        startLanDiscovery(false);
    }
    void startLanDiscovery(final boolean manual){
        if(creds==null){if(manual)toast("请先完成一次配对");return;}
        if(lanScanBusy){if(manual)toast("正在当前局域网查找电脑，请稍候…");return;}
        if(!networkAvailable||connectionPaused){if(manual)toast("网络不可用或已暂停联网");return;}
        final String selfIp=PanelLanDiscovery.localWifiIpv4(this);
        final String prefix=PanelLanDiscovery.subnetPrefix(selfIp);
        if(prefix.isEmpty()){if(manual)alert("无法自动查找","未获取到有效的局域网 IPv4 地址，请确认手机已连接 Wi-Fi。");return;}
        final AgentClient.Credentials snapCreds=creds;
        final int gen=generation;
        final PanelLanDiscovery.CancelFlag cancel=new PanelLanDiscovery.CancelFlag();
        lanScanCancel=cancel;lanScanBusy=true;
        lastScannedPrefix=prefix;lastLanScanElapsed=SystemClock.elapsedRealtime();
        AlertDialog progressDlg=null;
        if(manual){
            LinearLayout box=column();box.setPadding(dp(18),dp(12),dp(18),dp(8));
            box.addView(text("正在当前网段 "+prefix+"x（端口 "+snapCreds.port+"）查找已配对电脑…",13,FG,false));
            gap(box,8);
            ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);pb.setIndeterminate(true);
            box.addView(pb,new LinearLayout.LayoutParams(-1,-2));
            gap(box,6);
            box.addView(text("先通过原 SHA-256 证书指纹验证，匹配后才发送认证令牌。",11,MUTED,false));
            progressDlg=new AlertDialog.Builder(this).setTitle("自动查找局域网电脑").setView(box).setCancelable(false)
                .setNegativeButton("取消",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){cancel.cancelled=true;}}).create();
            showTracked(progressDlg,new Runnable(){public void run(){cancel.cancelled=true;}});
        }else{
            toast("已切换网络，正在 "+prefix+"x 查找电脑…");
        }
        final AlertDialog shownDlg=progressDlg;
        discoveryWorker.execute(new Runnable(){public void run(){
            String foundIp=null;String fail=null;
            try{
                String candidate=PanelLanDiscovery.discoverPinned(selfIp,snapCreds.hosts,manual,snapCreds.port,snapCreds.pin,cancel);
                if(candidate!=null&&!cancel.cancelled){
                    AgentClient verify=new AgentClient(snapCreds.withHost(candidate,snapCreds.port),deviceId,model);
                    verify.get("/api/state");
                    foundIp=candidate;
                }
            }catch(Exception e){fail=error(e);}
            final String hit=foundIp;final String err=fail;
            ui.post(new Runnable(){public void run(){
                lanScanBusy=false;
                if(destroyed||gen!=generation)return;
                if(shownDlg!=null&&shownDlg.isShowing())dismissActiveDialog();
                if(cancel.cancelled){if(manual)toast("已取消查找");return;}
                if(hit!=null){
                    AgentClient.Credentials updated=creds.withHost(hit,creds.port);
                    adoptSavedCredentials(updated,true);
                    toast("已发现并连接电脑 "+hit+"（指纹验证通过）");
                }else if(manual){
                    alert("未找到已配对电脑",err!=null?err:("在 "+prefix+"x 网段（端口 "+snapCreds.port+"）未发现匹配证书指纹的电脑。\n\n请确认电脑已启动 PhoneBox Agent 且与手机在同一局域网（无 AP 隔离）。"));
                }
            }});
        }});
    }
    private static final class Poll {
        JSONObject state,quota,work,config,media,procs,controls,batteries,apps;
        PanelStocks.Snapshot stocks;
        java.util.HashMap<String,PanelStocks.MinuteSeries> stockMinutes;
        PanelLayout desktopLayout;
        boolean aiTried,workTried,mediaTried,configTried,procsTried,controlsTried,batteriesTried,appsTried,stocksTried;
        String stateError="",aiError="",controlError="";long stateMs,stateWall,stateAt;
    }
    private void poll(boolean force){
        if(client==null||connectionPaused||!networkAvailable||inFlight||pairBusy||actionBusy||!visible||destroyed)return;
        long t=SystemClock.elapsedRealtime();final boolean eco=lowPower();long interval=PanelDiagnostics.interval(online,failures,eco);
        if(!force&&!aiRefreshPending&&lastState>0&&t-lastState<interval)return;
        lastState=t;inFlight=true;final int gen=generation,epoch=networkEpoch;final int p=page;final AgentClient link=client;
        final boolean manualAi=aiRefreshPending;aiRefreshPending=false;
        boolean wantAi=false,wantQuota=false,wantMedia=false,wantProcs=false,wantControls=audioDialogView!=null,wantBatteries=false,wantApps=false,wantStocks=false,wantStockCharts=false;
        int stockChartLimit=0;
        if(p==4&&desktopLayout!=null){PanelLayout.Page visiblePage=desktopLayout.page(desktopPage);
            if(visiblePage!=null)for(PanelLayout.Widget w:visiblePage.widgets){
                if(PanelDiagnostics.aiWidget(w.type))wantAi=true;if(PanelDiagnostics.quotaWidget(w.type))wantQuota=true;if(PanelDiagnostics.mediaWidget(w.type))wantMedia=true;
                if(w.type.equals("processes")||w.type.equals("topprocs"))wantProcs=true;if(PanelDiagnostics.controlWidget(w.type))wantControls=true;
                if(PanelDiagnostics.batteriesWidget(w.type))wantBatteries=true;if(PanelDiagnostics.appsWidget(w.type))wantApps=true;
                if(PanelDiagnostics.stocksWidget(w.type)){
                    wantStocks=true;
                    if(PanelStocks.isChartMode(w.options)){
                        wantStockCharts=true;
                        int[] rc=PanelStocks.parseGrid(w.options);
                        stockChartLimit=Math.max(stockChartLimit,Math.min(12,rc[0]*rc[1]));
                    }
                }
            }}
        if(p==4&&desktopLayout==null){wantAi=true;wantQuota=true;wantMedia=true;}
        final boolean doAi=PanelDiagnostics.due(wantQuota||aiAlertsEnabled||manualAi,force||manualAi,t,lastAi,eco?30000:15000),
            doWork=PanelDiagnostics.due(wantAi||aiAlertsEnabled||manualAi,force||manualAi,t,lastWork,eco?8000:4000),
            doMedia=PanelDiagnostics.due(wantMedia,force,t,lastMedia,eco?10000:4000),
            doConf=!online||(!layoutValidated&&t-lastConf>=5000)||lastConf==0||t-lastConf>30000||(force&&p==4);
        final boolean doProcs=wantProcs&&(force||lastProcs==0||t-lastProcs>=4000);
        final boolean doControls=wantControls&&(force||lastControl==0||t-lastControl>=4000);
        final boolean doBatteries=wantBatteries&&(force||lastBatteries==0||t-lastBatteries>=20000);
        final boolean doApps=wantApps&&(force||lastAppsPoll==0||t-lastAppsPoll>=30000);
        final boolean doStocks=wantStocks&&(force||lastStocks==0||t-lastStocks>=60000);
        final boolean fetchStockCharts=wantStockCharts;
        final int chartLimit=stockChartLimit;
        final boolean versionRetryOk=lastConf==0||t-lastConf>=5000;
        final String confVer=config==null?"":ApiData.str(config,"version","");
        worker.execute(new Runnable(){public void run(){
            final Poll r=new Poll();long stateStart=SystemClock.elapsedRealtime();
            try{r.state=link.get("/api/state");if(!r.state.has("pc"))throw new java.io.IOException("电脑响应缺少监控字段");}
            catch(Exception e){r.state=null;r.stateError=error(e);}
            r.stateAt=SystemClock.elapsedRealtime();r.stateMs=Math.max(0,r.stateAt-stateStart);r.stateWall=System.currentTimeMillis();
            if(r.state!=null){
                if(doAi){r.aiTried=true;try{r.quota=link.get("/api/quotas");if(r.quota.optJSONArray("providers")==null)r.quota=null;}catch(Exception e){r.aiError="额度数据暂不可用";}}
                if(doWork){r.workTried=true;try{r.work=link.get("/api/work");if(r.work.optJSONArray("sessions")==null)r.work=null;}catch(Exception e){r.aiError+=(r.aiError.isEmpty()?"":" / ")+"会话数据暂不可用";}}
                if(doControls){r.controlsTried=true;try{r.controls=link.get("/api/controls/state?levels=true");if(r.controls.optJSONObject("audio")==null)r.controls=null;}catch(Exception ignored){}}
                if(doProcs){r.procsTried=true;try{r.procs=link.get("/api/procs?top=25");}catch(Exception e){}}
                if(doMedia){r.mediaTried=true;try{r.media=link.get("/api/media");}catch(Exception e){r.controlError="媒体状态暂不可用";}}
                if(doBatteries){r.batteriesTried=true;try{r.batteries=link.get("/api/batteries");}catch(Exception ignored){}}
                if(doApps){r.appsTried=true;try{r.apps=link.get("/api/apps");}catch(Exception ignored){}}
                if(doStocks){
                    r.stocksTried=true;
                    try{
                        JSONObject rawStocks=link.get("/api/stocks");
                        r.stocks=PanelStocks.parseQuotes(rawStocks);
                        if(fetchStockCharts&&r.stocks!=null&&!r.stocks.quotes.isEmpty()){
                            r.stockMinutes=new java.util.HashMap<String,PanelStocks.MinuteSeries>();
                            int lim=Math.min(chartLimit,r.stocks.quotes.size());
                            for(int i=0;i<lim;i++){
                                String code=r.stocks.quotes.get(i).code;
                                if(!PanelStocks.validCode(code))continue;
                                try{
                                    JSONObject m=link.get("/api/stocks/minutes?code="+AgentClient.enc(code));
                                    r.stockMinutes.put(code,PanelStocks.parseMinutes(code,m));
                                }catch(Exception ignored){
                                    r.stockMinutes.put(code,new PanelStocks.MinuteSeries(code,0,new String[0],new double[0],true));
                                }
                            }
                        }
                    }catch(Exception ignored){}
                }
                String advertised=ApiData.str(r.state,"cfgVersion","");
                if(doConf||(versionRetryOk&&!advertised.isEmpty()&&!advertised.equals(confVer))){r.configTried=true;
                    try{r.config=link.get("/api/config");
                        if(r.config.optJSONObject("config")==null)throw new java.io.IOException("Invalid config");
                        r.desktopLayout=PanelLayout.parse(r.config);
                    }catch(Exception e){r.config=null;r.controlError+=(r.controlError.isEmpty()?"":" / ")+"配置暂不可用";}}
            }
            ui.post(new Runnable(){public void run(){if(destroyed||gen!=generation)return;inFlight=false;if(epoch!=networkEpoch||connectionPaused||!networkAvailable){if(visible&&!connectionPaused&&networkAvailable)poll(true);return;}long now=SystemClock.elapsedRealtime();
                diagnostics.add(r.stateWall,r.stateMs,r.state!=null);
                if(r.state!=null){
                    online=true;failures=0;error="";state=r.state;lastContent=r.stateWall;lastStateAt=r.stateAt;
                    promoteActiveHostIfNeeded();
                    String reportVersion=ApiData.str(state,"cfgVersion","");if(!reportVersion.isEmpty()&&!reportVersion.equals(ApiData.str(config,"version","")))layoutValidated=false;
                    double[] acquired=new double[PanelTelemetry.KEYS.length];for(int i=0;i<acquired.length;i++)acquired[i]=PanelMetrics.sample(state,PanelTelemetry.KEYS[i]);
                    JSONObject telemetryPc=ApiData.obj(state,"pc");String run=telemetryPc.optString("runId","");
                     if(!monitorRun.isEmpty()&&!run.isEmpty()&&!monitorRun.equals(run))hardwareAlarm.gap();monitorRun=run;
                     if(visible&&telemetry.add(run,telemetryPc.optLong("seq",-1),now,acquired)){
                         archive.add(lastContent,acquired);archiveDirty=true;saveMonitorArchive(false);
                         if(hardwareAlertsEnabled)for(Integer idx:hardwareAlarm.add(now,acquired))publishHardwareAlert(idx,acquired);
                     }
                    if(r.controlsTried){lastControl=now;if(r.controls!=null){controlState=r.controls;lastControlAt=now;}else lastControlAt=0;}
                    if(r.aiTried){lastAi=now;aiError=r.aiError;quotaFetchFailed=r.quota==null;if(r.quota!=null){quota=r.quota;lastQuotaAt=System.currentTimeMillis();}}
                    if(r.workTried){lastWork=now;workFetchFailed=r.work==null;if(r.work!=null){work=r.work;lastWorkAt=System.currentTimeMillis();}else aiTracker.gap();}
                    if(r.procsTried){lastProcs=now;if(r.procs!=null)procs=r.procs;}
                    if(r.batteriesTried){lastBatteries=now;if(r.batteries!=null)batteriesData=r.batteries;}
                    if(r.appsTried){lastAppsPoll=now;if(r.apps!=null)apps=r.apps;}
                    if(r.stocksTried){lastStocks=now;if(r.stocks!=null)stocksData=r.stocks;if(r.stockMinutes!=null)stockMinutesMap.putAll(r.stockMinutes);}
                    if(r.mediaTried){lastMedia=now;if(r.media!=null){media=r.media;mediaProgress.ingest(ApiData.obj(media,"media"),now);}}
                    else if(r.state.has("media")){JSONObject sm=r.state.optJSONObject("media");media=null;mediaProgress.ingest(sm,r.stateAt);}
                    if(r.configTried){lastConf=now;if(r.config!=null){layoutValidated=true;
                        boolean changed=config==null||!ApiData.str(config,"version","").equals(ApiData.str(r.config,"version",""));
                        if(!changed)changed=!config.toString().equals(r.config.toString());
                        config=r.config;
                        if((changed||cachedAt==0)&&creds!=null&&PanelCache.save(prefs,creds.pin,config,System.currentTimeMillis()))cachedAt=System.currentTimeMillis();
                        if(changed){desktopLayout=r.desktopLayout;syncWeatherCache();syncAirQualityCache();pollWeather(false);pollAirQuality(false);if(getIntent()!=null&&getIntent().getBooleanExtra("openAi",false)){selectAiPage();getIntent().removeExtra("openAi");}if(page==4)renderPage(true);}
                    }else if(!ApiData.str(state,"cfgVersion","").isEmpty()&&!ApiData.str(state,"cfgVersion","").equals(ApiData.str(config,"version","")))layoutValidated=false;}
                    observeAi(r.workTried&&r.work!=null,r.aiTried&&r.quota!=null);
                    if(!r.controlError.isEmpty())controlError=r.controlError;else if(r.mediaTried||r.configTried)controlError="";
                    bumpDesktop();
                }else {boolean changed=online;cancelPower();online=false;layoutValidated=false;aiTracker.gap();telemetry.gap();hardwareAlarm.gap();lastControlAt=0;failures=Math.min(30,failures+1);error=r.stateError;if(changed)bumpDesktop();maybeAutoDiscoverLan();}
                header();updateDesktop();
                // Only update settings page on manual render; its controls must not be rebuilt by polling.
            }});
        }});
    }
    private static String error(Exception e){
        if(e instanceof AgentClient.UnknownAction)return e.getMessage();
        if(e instanceof AgentClient.HttpError){int s=((AgentClient.HttpError)e).status;if(s==401||s==403)return "电脑拒绝授权，请重新配对或检查设置。";return "电脑响应 HTTP "+s;}
        if(e instanceof javax.net.ssl.SSLException)return "TLS 连接失败或电脑证书变化，请核对证书后重新配对。";
        if(e instanceof java.net.SocketTimeoutException)return "连接超时，请检查 Wi-Fi、电脑端服务和防火墙。";
        return "连接或数据读取失败，请检查电脑地址和 PhoneBox 服务。";
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void alert(String title,String message){if(!isFinishing()&&!destroyed)showTracked(new AlertDialog.Builder(this).setTitle(title).setMessage(message==null?"操作失败":message).setPositiveButton("确定",null).create());}
}
