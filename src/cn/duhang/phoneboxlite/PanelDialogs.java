package cn.duhang.phoneboxlite;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** Modal dialogs extracted from MainActivity: AI details, hardware history, alerts, and app picker. */
final class PanelDialogs {
    static final class MetricTrace extends View {
        final PanelTelemetry.Slice data;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        MetricTrace(Context c,PanelTelemetry.Slice s){super(c);data=s;setBackgroundColor(UiKit.BG);}
        @Override protected void onDraw(Canvas c){
            float l=UiKit.dp(getContext(),8), r=getWidth()-UiKit.dp(getContext(),8),
                t=UiKit.dp(getContext(),8), b=getHeight()-UiKit.dp(getContext(),8);
            p.setColor(UiKit.BOX);p.setStrokeWidth(UiKit.dp(getContext(),1));
            for(int i=0;i<4;i++)c.drawLine(l,t+(b-t)*i/3,r,t+(b-t)*i/3,p);
            if(data.values.length<1)return;
            double min=data.min(), max=data.max();
            if(!ApiData.finite(min)||!ApiData.finite(max))return;
            if(max<=min){min-=1;max+=1;}
            long start=data.times[0], end=data.times[data.times.length-1];
            float span=Math.max(1f,end-start);
            p.setColor(UiKit.TEAL);p.setStrokeWidth(UiKit.dp(getContext(),2));
            for(int i=0;i<data.values.length;i++){
                if(!ApiData.finite(data.values[i]))continue;
                if((i==0||!ApiData.finite(data.values[i-1]))&&(i==data.values.length-1||!ApiData.finite(data.values[i+1]))){
                    float x=end<=start?(l+r)/2:l+(r-l)*(data.times[i]-start)/span;
                    float y=(float)(b-(b-t)*(data.values[i]-min)/(max-min));
                    c.drawCircle(x,y,UiKit.dp(getContext(),2),p);
                }
            }
            for(int i=1;i<data.values.length;i++){
                if(!ApiData.finite(data.values[i-1])||!ApiData.finite(data.values[i]))continue;
                float x1=l+(r-l)*(data.times[i-1]-start)/span, x2=l+(r-l)*(data.times[i]-start)/span;
                float y1=(float)(b-(b-t)*(data.values[i-1]-min)/(max-min)), y2=(float)(b-(b-t)*(data.values[i]-min)/(max-min));
                c.drawLine(x1,y1,x2,y2,p);
            }
        }
    }

    static String stamp(long wall){
        return wall>0?new SimpleDateFormat("MM-dd HH:mm:ss",Locale.US).format(new Date(wall)):"未读取";
    }

    static void showAiDetails(final MainActivity act,JSONObject work,JSONObject quota,
                              long lastWorkAt,boolean workFetchFailed,long lastQuotaAt,boolean quotaFetchFailed){
        final long now=System.currentTimeMillis();
        LinearLayout content=UiKit.column(act);content.setPadding(UiKit.dp(act,18),UiKit.dp(act,8),UiKit.dp(act,18),UiKit.dp(act,8));
        content.addView(UiKit.text(act,act.aiWorkFresh()?"Agent 当前会话":"会话数据尚未更新 / 离线",14,UiKit.TEAL,true));
        JSONArray sessions=ApiData.arr(work,"sessions");
        content.addView(UiKit.text(act,"会话读取时间： "+stamp(lastWorkAt)+(workFetchFailed?" · 最近读取失败":""),11,UiKit.MUTED,false));
        if(sessions.length()==0)content.addView(UiKit.text(act,"Agent 当前未报告可用会话。",13,UiKit.MUTED,false));
        ArrayList<JSONObject> sorted=new ArrayList<JSONObject>();
        for(int i=0;i<Math.min(128,sessions.length());i++){JSONObject x=sessions.optJSONObject(i);if(x!=null)sorted.add(x);}
        Collections.sort(sorted,new Comparator<JSONObject>(){public int compare(JSONObject a,JSONObject b){return aiRank(a,now)-aiRank(b,now);}});
        for(int i=0;i<Math.min(16,sorted.size());i++){
            JSONObject s=sorted.get(i);
            String name=ApiData.str(s,"title",ApiData.str(s,"name",ApiData.str(s,"project","AI 会话")));
            LinearLayout group=UiKit.panel(act,content,name);
            boolean fresh=new PanelAi.Session(s.optString("id"),"",s.optString("status"),s.optBoolean("recent",true),s.optLong("heartbeat",0)).fresh(now)&&act.aiWorkFresh();
            group.addView(UiKit.text(act,PanelAi.status(s.optString("status"))+(fresh?"":" · 数据较旧")+"   "+ApiData.str(s,"tool","AI"),13,UiKit.TEAL,true));
            group.addView(UiKit.text(act,"模型  "+ApiData.str(s,"model","—")+"  ·  "+ApiData.str(s,"effort","—"),12,UiKit.FG,false));
            long turn=s.optLong("turnStartedAt",0);
            if(PanelAi.active(s.optString("status")))group.addView(UiKit.text(act,"当前任务运行 "+PanelAi.duration(turn,now),12,UiKit.FG,false));
            group.addView(UiKit.text(act,"会话时长 "+PanelAi.duration(s.optLong("startedAt",0),now)+"  ·  最近活动 "+PanelAi.duration(s.optLong("since",0),now)+" 前",12,UiKit.MUTED,false));
            double last=ApiData.num(s,"lastInputTokens"), context=ApiData.num(s,"contextWindow"), used=PanelAi.contextPercent(last,context);
            group.addView(UiKit.text(act,"最近输入 / 上下文窗口  "+(ApiData.finite(used)?ApiData.tokens(last)+" / "+ApiData.tokens(context)+"  ("+ApiData.pct(used)+")":"—"),12,UiKit.FG,false));
            group.addView(UiKit.text(act,"会话累计 Token  "+ApiData.tokens(ApiData.num(s,"totalTokens"))+"（不等于账号额度）",12,UiKit.MUTED,false));
        }
        JSONArray providers=ApiData.arr(quota,"providers");
        LinearLayout q=UiKit.panel(act,content,"额度数据与重置时间");
        q.addView(UiKit.text(act,"手机读取 "+stamp(lastQuotaAt)+(quotaFetchFailed?" · 最近读取失败":""),12,UiKit.MUTED,false));
        if(providers.length()==0)q.addView(UiKit.text(act,"Agent 尚无额度数据",12,UiKit.MUTED,false));
        for(int i=0;i<Math.min(10,providers.length());i++){
            JSONObject provider=providers.optJSONObject(i);if(provider==null)continue;
            q.addView(UiKit.text(act,ApiData.str(provider,"name",ApiData.str(provider,"id","AI"))+" · "+act.quotaStatus(provider),14,act.quotaFresh(provider)?UiKit.TEAL:UiKit.YELLOW,true));
            q.addView(UiKit.text(act,"数据源更新 "+stamp(provider.optLong("updatedAt",0)),11,UiKit.MUTED,false));
            JSONArray limits=ApiData.arr(provider,"limits");
            for(int j=0;j<Math.min(6,limits.length());j++){
                JSONObject l=limits.optJSONObject(j);if(l==null)continue;
                double used=ApiData.num(l,"percent");long reset=l.optLong("resetsAt",0);
                q.addView(UiKit.text(act,ApiData.str(l,"label","额度")+" · 剩余 "+ApiData.pct(PanelFormat.remaining(used))+" · "+PanelFormat.countdown(reset,now)+(reset>0?" · "+stamp(reset):""),12,UiKit.FG,false));
            }
            JSONObject c=provider.optJSONObject("codex");if(c==null)continue;
            LinearLayout stat=UiKit.panel(act,content,"Codex 最近统计记录");
            stat.addView(UiKit.text(act,"模型 "+ApiData.str(c,"model","—")+" · "+ApiData.str(c,"effort","—"),13,UiKit.FG,false));
            stat.addView(UiKit.text(act,"累计 Token "+ApiData.tokens(ApiData.num(c,"totalTokens"))+" · 缓存输入 "+ApiData.tokens(ApiData.num(c,"totalCached")),12,UiKit.MUTED,false));
            double a=ApiData.num(c,"lastInput"), b=ApiData.num(c,"contextWindow"), percent=PanelAi.contextPercent(a,b);
            stat.addView(UiKit.text(act,"最近输入 / 上下文窗口 "+(ApiData.finite(percent)?ApiData.tokens(a)+" / "+ApiData.tokens(b)+" ("+ApiData.pct(percent)+")":"未知"),12,UiKit.FG,false));
            long t=c.optLong("updatedAt",0);
            stat.addView(UiKit.text(act,"统计时间 "+(t>0?stamp(t):"—")+"；不代表当前正在运行。",11,UiKit.MUTED,false));
        }
        ScrollView scroll=new ScrollView(act);scroll.addView(content);
        act.showTracked(new AlertDialog.Builder(act).setTitle("AI 工作台详情").setView(scroll).setPositiveButton("关闭",null)
            .setNeutralButton("刷新",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){act.dashboardRefreshAi();}}).create());
    }

    private static int aiRank(JSONObject s,long now){
        String st=s.optString("status");
        if(!new PanelAi.Session(s.optString("id"),"",st,s.optBoolean("recent",true),s.optLong("heartbeat",0)).fresh(now))return 4;
        return st.equals("waiting")?0:st.equals("failed")?1:PanelAi.active(st)?2:3;
    }

    static void showMetricHistory(final MainActivity act,PanelTelemetry telemetry,MonitorArchive archive,boolean online,final String key,final boolean durable){
        final PanelTelemetry.Slice s=durable?archive.series(key,System.currentTimeMillis(),1440):telemetry.series(key,900,PanelTelemetry.MAX);
        LinearLayout b=UiKit.column(act);b.setPadding(UiKit.dp(act,14),UiKit.dp(act,6),UiKit.dp(act,14),UiKit.dp(act,8));
        b.addView(UiKit.text(act,(durable?"最近24小时 · 分钟均值 · ":"最近15分钟 · 本次运行 · ")+s.count()+" 个有效样本"+(online?"":" · 离线缓存"),12,UiKit.MUTED,false));
        b.addView(UiKit.text(act,"最低 "+PanelMetrics.format(key,s.min())+"  ·  平均 "+PanelMetrics.format(key,s.average())+"  ·  峰值 "+PanelMetrics.format(key,s.max()),14,UiKit.FG,true));
        b.addView(new MetricTrace(act,s),new LinearLayout.LayoutParams(-1,UiKit.dp(act,145)));
        if(durable&&s.times.length>0)b.addView(UiKit.text(act,stamp(s.times[0])+"  →  "+stamp(s.times[s.times.length-1])+" · 分钟均值",11,UiKit.MUTED,false));
        act.showTracked(new AlertDialog.Builder(act).setTitle(PanelMetrics.label(key)+" 历史").setView(b).setPositiveButton("关闭",null)
            .setNeutralButton(durable?"15分钟":"24小时",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){act.showMetricHistoryMode(key,!durable);}}).create());
    }

    static void showMonitorHistory(final MainActivity act,PanelTelemetry telemetry,MonitorArchive archive,boolean hardwareAlertsEnabled,List<String> commandHistory){
        LinearLayout content=UiKit.column(act);content.setPadding(UiKit.dp(act,12),UiKit.dp(act,4),UiKit.dp(act,12),UiKit.dp(act,4));
        content.addView(UiKit.text(act,"硬件历史 · 15分钟实时 / 24小时本地分钟均值",12,UiKit.MUTED,false));
        for(final String key:PanelTelemetry.KEYS){
            if(key.equals("net"))continue;
            PanelTelemetry.Slice s=telemetry.series(key,900,PanelTelemetry.MAX);
            if(s.count()==0)s=archive.series(key,System.currentTimeMillis(),1440);
            if(s.count()==0)continue;
            UiKit.addButton(act,content,UiKit.btn(act,PanelMetrics.label(key)+"  平均 "+PanelMetrics.format(key,s.average())+"  ·  峰值 "+PanelMetrics.format(key,s.max()),UiKit.BOX,new View.OnClickListener(){public void onClick(View v){act.showMetricHistory(key);}}));
        }
        if(content.getChildCount()==1)content.addView(UiKit.text(act,"尚无可用历史样本",13,UiKit.MUTED,false));
        UiKit.addButton(act,content,UiKit.btn(act,"硬件提醒 · "+(hardwareAlertsEnabled?"已启用":"未启用"),UiKit.BOX,new View.OnClickListener(){public void onClick(View v){act.showHardwareAlertsDialog();}}));
        content.addView(UiKit.text(act,"最近控制记录",15,UiKit.TEAL,true));
        if(commandHistory.isEmpty())content.addView(UiKit.text(act,"暂无本次运行的控制操作",12,UiKit.MUTED,false));
        else for(String x:commandHistory)content.addView(UiKit.text(act,x,12,UiKit.FG,false));
        ScrollView sc=new ScrollView(act);sc.addView(content);
        act.showTracked(new AlertDialog.Builder(act).setTitle("监控与操作记录").setView(sc).setPositiveButton("关闭",null).create());
    }

    static void showHardwareAlerts(final MainActivity act,boolean enabled,MonitorAlarm alarm,List<String> history){
        StringBuilder b=new StringBuilder(enabled?"已启用 · 持续超阈值30秒提醒一次":"未启用 · 可在设置中开启");
        for(int i=0;i<MonitorAlarm.KEYS.length;i++)b.append("\n").append(PanelMetrics.label(MonitorAlarm.KEYS[i])).append(" ≥ ").append(alarm.limits[i]).append(i<3?"%":"°C");
        b.append("\n\n本次运行提醒记录：");if(history.isEmpty())b.append("\n暂无");
        for(String entry:history)b.append("\n").append(entry);
        act.showTracked(new AlertDialog.Builder(act).setTitle("硬件异常提醒").setMessage(b.toString()).setPositiveButton("关闭",null)
            .setNeutralButton("设置",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){act.configureHardwareAlertsDialog();}}).create());
    }

    static void configureHardwareAlerts(final MainActivity act,boolean enabled,final MonitorAlarm alarm,final SharedPreferences prefs,final Runnable onSaved){
        LinearLayout wrap=UiKit.column(act);wrap.setPadding(UiKit.dp(act,16),UiKit.dp(act,4),UiKit.dp(act,16),UiKit.dp(act,8));
        final Switch enable=new Switch(act);enable.setText("启用硬件异常提醒");enable.setTextColor(UiKit.FG);enable.setChecked(enabled);wrap.addView(enable);
        wrap.addView(UiKit.text(act,"连续30秒超限通知；降至阈值以下5个单位后重新布防。没有有效数据时不报警。阈值仅用于提示。",12,UiKit.MUTED,false));
        final EditText[] inputs=new EditText[MonitorAlarm.KEYS.length];
        for(int i=0;i<inputs.length;i++){
            LinearLayout row=new LinearLayout(act);row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(UiKit.text(act,PanelMetrics.label(MonitorAlarm.KEYS[i])+(i<3?" (%)":" (°C)"),14,UiKit.FG,false),new LinearLayout.LayoutParams(0,-2,1));
            EditText field=new EditText(act);field.setTextColor(UiKit.FG);field.setSingleLine(true);field.setInputType(InputType.TYPE_CLASS_NUMBER);
            field.setText(String.valueOf(alarm.limits[i]));
            row.addView(field,new LinearLayout.LayoutParams(UiKit.dp(act,85),-2));inputs[i]=field;wrap.addView(row);
        }
        ScrollView scroll=new ScrollView(act);scroll.addView(wrap);
        final AlertDialog d=new AlertDialog.Builder(act).setTitle("硬件提醒设置").setView(scroll).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        act.showTracked(d);
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            int[] next=new int[inputs.length];
            for(int i=0;i<inputs.length;i++){
                try{next[i]=Integer.parseInt(inputs[i].getText().toString().trim());}catch(Exception e){next[i]=-1;}
                if(!MonitorAlarm.validLimit(i,next[i])){inputs[i].setError(i<3?"范围 50–100":"范围 40–110");return;}
            }
            SharedPreferences.Editor e=prefs.edit();
            e.putBoolean("hardwareAlerts",enable.isChecked());
            for(int i=0;i<next.length;i++){alarm.limits[i]=next[i];e.putInt("alarm_"+MonitorAlarm.KEYS[i],next[i]);}
            e.apply();alarm.reset();d.dismiss();
            if(onSaved!=null)onSaved.run();
        }});
    }

    static void appPicker(final MainActivity act,JSONObject j){
        final JSONArray list=ApiData.arr(j,"apps");
        LinearLayout wrap=UiKit.column(act);wrap.setPadding(UiKit.dp(act,10),UiKit.dp(act,4),UiKit.dp(act,10),UiKit.dp(act,4));
        final EditText search=new EditText(act);search.setSingleLine(true);search.setHint("搜索应用名称...");wrap.addView(search);
        final LinearLayout choices=UiKit.column(act);ScrollView sc=new ScrollView(act);sc.addView(choices);wrap.addView(sc,new LinearLayout.LayoutParams(-1,UiKit.dp(act,200)));
        final AlertDialog dialog=new AlertDialog.Builder(act).setTitle("启动电脑应用").setView(wrap).setNegativeButton("取消",null).create();
        final Runnable filter=new Runnable(){public void run(){
            choices.removeAllViews();String term=search.getText().toString().trim().toLowerCase(Locale.US);int found=0;
            for(int i=0;i<list.length()&&found<60;i++){
                final JSONObject app=list.optJSONObject(i);if(app==null)continue;
                final String name=ApiData.str(app,"name",""), id=ApiData.str(app,"id","");
                if(id.isEmpty()||!name.toLowerCase(Locale.US).contains(term))continue;found++;
                UiKit.addButton(act,choices,UiKit.btn(act,name,UiKit.BOX,new View.OnClickListener(){public void onClick(View v){
                    dialog.dismiss();act.dashboardOpenApp(id,name,true);
                }}));
            }
            if(found==0)choices.addView(UiKit.text(act,"未找到匹配应用",14,UiKit.MUTED,false));
        }};
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){filter.run();}
            public void afterTextChanged(Editable e){}
        });
        filter.run();act.showTracked(dialog);dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }
}
