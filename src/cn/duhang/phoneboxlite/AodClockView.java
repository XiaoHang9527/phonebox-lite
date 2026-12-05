package cn.duhang.phoneboxlite;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Pure-black minimal night/AOD desk clock with optional live weather line and 2-minute pixel shift.
 * Designed for 24/7 bedside or desk use on Android 5.0+ with minimal redraw overhead.
 */
final class AodClockView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SimpleDateFormat fmt24=new SimpleDateFormat("HH:mm",Locale.US);
    private final SimpleDateFormat fmt12=new SimpleDateFormat("h:mm",Locale.US);
    private final SimpleDateFormat fmtAp=new SimpleDateFormat("a",Locale.US);
    private final SimpleDateFormat fmtDate=new SimpleDateFormat("MM月dd日  EEEE",Locale.SIMPLIFIED_CHINESE);
    private final Date nowDate=new Date();
    private final Runnable onExit;
    private boolean hour12;
    private PanelWeather.Config wxCfg;
    private PanelWeather.Snapshot wxSnap;
    private long lastMinute=-1;
    private int lastShift=-1;
    private String lastWxKey="";

    AodClockView(Context context,Runnable onExit){
        super(context);
        this.onExit=onExit;
        setBackgroundColor(Color.BLACK);
        setClickable(true);
        setContentDescription("夜间极简时钟，轻触退出");
    }

    void update(boolean hour12,PanelWeather.Config wxCfg,PanelWeather.Snapshot wxSnap){
        this.hour12=hour12;this.wxCfg=wxCfg;this.wxSnap=wxSnap;
        long minute=System.currentTimeMillis()/60000L;
        int shift=PanelDisplayGuard.shiftStep(SystemClock.elapsedRealtime());
        String wxKey=wxSnap==null?"":(wxSnap.key+":"+wxSnap.fetchedAt+":"+(wxCfg!=null&&wxCfg.fahrenheit));
        if(minute!=lastMinute||shift!=lastShift||!wxKey.equals(lastWxKey)){
            lastMinute=minute;lastShift=shift;lastWxKey=wxKey;
            invalidate();
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_UP&&onExit!=null)onExit.run();
        return true;
    }

    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float W=getWidth(), H=getHeight();
        if(W<10||H<10)return;
        float dp=getResources().getDisplayMetrics().density;
        long elapsed=SystemClock.elapsedRealtime();
        float ox=(PanelDisplayGuard.shiftX(elapsed)-1)*dp*3f;
        float oy=(PanelDisplayGuard.shiftY(elapsed)-1)*dp*3f;

        nowDate.setTime(System.currentTimeMillis());
        String timeStr=(hour12?fmt12:fmt24).format(nowDate);
        String ap=hour12?" "+fmtAp.format(nowDate):"";
        String dateStr=fmtDate.format(nowDate);

        float cx=W/2f+ox;
        boolean hasWx=wxSnap!=null&&wxCfg!=null&&wxCfg.configured;
        float clockY=H*(hasWx?.41f:.46f)+oy;

        float clockSize=Math.min(H*.34f,W*.21f);
        paint.setTypeface(Typeface.create("sans-serif-thin",Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(clockSize);
        paint.setColor(0xffcfd8e3);
        c.drawText(timeStr,cx,clockY-(paint.ascent()+paint.descent())/2f,paint);

        if(!ap.isEmpty()){
            float tw=paint.measureText(timeStr);
            paint.setTypeface(Typeface.SANS_SERIF);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTextSize(clockSize*.20f);
            paint.setColor(0xff6b7280);
            c.drawText(ap,cx+tw/2f+dp*4,clockY+clockSize*.20f,paint);
        }

        paint.setTypeface(Typeface.SANS_SERIF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.min(H*.062f,dp*20f));
        paint.setColor(0xff7c8796);
        c.drawText(dateStr,cx,H*(hasWx?.64f:.69f)+oy,paint);

        if(hasWx){
            String line=PanelWeather.tempText(wxSnap.tempC,wxCfg.fahrenheit)+"  ·  "+PanelWeather.summaryLine(wxSnap,wxCfg);
            paint.setTextSize(Math.min(H*.054f,dp*17f));
            paint.setColor(0xff94a3b8);
            c.drawText(line,cx,H*.76f+oy,paint);
        }

        paint.setTextSize(Math.min(H*.036f,dp*12f));
        paint.setColor(0xff334155);
        c.drawText("轻触屏幕退出极简时钟",cx,H*.93f+oy,paint);
    }
}
