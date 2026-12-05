package cn.duhang.phoneboxlite;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import java.util.*;
import org.json.JSONObject;

/** Native in-place mixer; no arbitrary command text, no microphone control. */
final class AudioMixerView extends LinearLayout {
    final MainActivity controller;final String mode;final JSONObject options;
    final int foreground,muted,accent,card;
    final TextView heading,status;final LinearLayout rows;
    final LinkedHashMap<String,Channel> channels=new LinkedHashMap<String,Channel>();
    String signature="";
    AudioMixerView(MainActivity context,String mode,JSONObject options,int fg,int muted,int accent,int card){
        super(context);controller=context;this.mode=mode;this.options=options==null?new JSONObject():options;
        foreground=fg;this.muted=muted;this.accent=accent;this.card=card;
        setOrientation(VERTICAL);setPadding(dp(3),dp(2),dp(3),dp(2));
        String fallback=mode.equals("all")?"电脑音频控制":mode.equals("audio-meter")?"输出信号电平":mode.equals("device-volume")?"输出设备音量":mode.equals("app-volume")?"应用音量":"应用混音器";
        heading=label(ApiData.str(this.options,"title",fallback),16,fg,true);addView(heading);
        status=label("等待 Agent 音频数据",11,muted,false);addView(status);
        ScrollView sc=new ScrollView(context);sc.setFillViewport(false);sc.setVerticalScrollBarEnabled(true);
        rows=new LinearLayout(context);rows.setOrientation(VERTICAL);sc.addView(rows,new ScrollView.LayoutParams(-1,-2));
        addView(sc,new LinearLayout.LayoutParams(-1,0,1));
    }
    int dp(float n){return Math.max(1,Math.round(n*getResources().getDisplayMetrics().density));}
    TextView label(String s,int size,int color,boolean bold){TextView v=new TextView(getContext());v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(7));return d;}
    void update(JSONObject data,boolean fresh){
        List<PanelControl.Target> list=PanelControl.targets(data,mode,options);
        StringBuilder key=new StringBuilder();for(PanelControl.Target t:list)key.append(t.kind).append('|').append(t.id).append('|').append(t.name).append(';');
        if(!key.toString().equals(signature)){
            boolean dragging=false;for(Channel c:channels.values())if(c.dragging)dragging=true;
            if(!dragging){
                signature=key.toString();rows.removeAllViews();channels.clear();
                for(PanelControl.Target t:list){Channel c=new Channel(t);channels.put(t.kind+"|"+t.id,c);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(5);rows.addView(c,lp);}
            }
        }
        int n=list.size();
        if(!fresh)status.setText("音频数据尚未更新 · 控制已禁用");
        else if(!ApiData.obj(data,"audio").optBoolean("available"))status.setText("Agent 音频功能不可用");
        else if(n==0)status.setText(mode.equals("app-volume")?"请启动指定应用并播放音频":"暂无匹配音频会话或输出设备");
        else status.setText(n+" 项 · Agent 实时音频数据");
        for(PanelControl.Target t:list){Channel c=channels.get(t.kind+"|"+t.id);if(c!=null)c.refresh(t,fresh);}
        if(!fresh)for(Channel c:channels.values())c.disable();
    }
    final class Channel extends LinearLayout {
        PanelControl.Target target;TextView name,readout;ProgressBar meter;SafeSlider slider;Button mute;
        boolean dragging;
        Channel(final PanelControl.Target t){
            super(AudioMixerView.this.getContext());target=t;setOrientation(VERTICAL);setPadding(dp(8),dp(5),dp(8),dp(5));setBackground(bg(card));
            LinearLayout top=new LinearLayout(getContext());top.setGravity(Gravity.CENTER_VERTICAL);
            name=label((t.kind.equals("session")?"应用 · ":"输出 · ")+t.name,13,foreground,true);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);top.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            readout=label("",11,muted,false);top.addView(readout,new LinearLayout.LayoutParams(-2,-2));addView(top);
            meter=new ProgressBar(getContext(),null,android.R.attr.progressBarStyleHorizontal);meter.setMax(60);meter.setProgressTintList(ColorStateList.valueOf(accent));
            addView(meter,new LinearLayout.LayoutParams(-1,dp(4)));
            if(!mode.equals("audio-meter")){
                LinearLayout bottom=new LinearLayout(getContext());bottom.setGravity(Gravity.CENTER_VERTICAL);slider=new SafeSlider(getContext());slider.setMax(100);slider.setProgressTintList(ColorStateList.valueOf(accent));slider.setThumbTintList(ColorStateList.valueOf(accent));slider.setContentDescription(t.name+" 音量");
                slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    public void onStartTrackingTouch(SeekBar v){dragging=true;controller.setVolumeGesture(true);}
                    public void onStopTrackingTouch(SeekBar v){dragging=false;controller.setVolumeGesture(false);if(!slider.cancelled)controller.dashboardAudio(target.kind,target.id,v.getProgress(),null);}
                    public void onProgressChanged(SeekBar v,int value,boolean user){if(user){readout.setText(value+"%");if(!dragging&&!slider.isPressed())controller.dashboardAudio(target.kind,target.id,value,null);}}
                });
                bottom.addView(slider,new LinearLayout.LayoutParams(0,dp(35),1));
                mute=new Button(getContext());mute.setTextSize(11);mute.setAllCaps(false);mute.setTextColor(foreground);mute.setPadding(dp(4),0,dp(4),0);mute.setMinHeight(0);mute.setMinimumHeight(0);mute.setBackground(bg(DesktopPanel.blend(card,accent,.12f)));
                mute.setOnClickListener(new OnClickListener(){public void onClick(View v){controller.dashboardAudio(target.kind,target.id,null,!target.muted);}});
                bottom.addView(mute,new LinearLayout.LayoutParams(dp(62),dp(30)));addView(bottom);
            }
        }
        void refresh(PanelControl.Target t,boolean fresh){
            target=t;double db=PanelControl.db(t.peak);meter.setProgress(ApiData.finite(db)?(int)Math.round(db+60):0);
            if(!dragging)readout.setText(ApiData.pct(t.level)+" · "+(ApiData.finite(db)?Math.round(db)+" dBFS":"—")+(t.muted?" · 静音":""));
            if(slider!=null){boolean can=fresh&&t.canControl&&controller.canAudioControl(t.kind,t.id);slider.setEnabled(can);mute.setEnabled(can);
                if(!dragging)slider.setProgress(ApiData.finite(t.level)?PanelLayout.bound((int)Math.round(t.level),0,100):0);mute.setText(t.muted?"取消静音":"静音");mute.setAlpha(can?1f:.45f);}
        }
        void disable(){if(slider!=null){slider.setEnabled(false);mute.setEnabled(false);mute.setAlpha(.45f);}}
    }
    final class SafeSlider extends SeekBar {
        boolean cancelled;SafeSlider(Context c){super(c);}
        @Override public boolean onTouchEvent(MotionEvent e){int action=e.getActionMasked();if(action==MotionEvent.ACTION_DOWN){cancelled=false;controller.setVolumeGesture(true);}if(action==MotionEvent.ACTION_CANCEL)cancelled=true;
            boolean handled=super.onTouchEvent(e);if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)controller.setVolumeGesture(false);return handled;}
    }
}
