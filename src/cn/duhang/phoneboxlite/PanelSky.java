package cn.duhang.phoneboxlite;

import java.text.SimpleDateFormat;
import java.util.*;

/** Pure-Java astronomical moon phase and solar daylight arc calculator for sun & moon widgets. */
final class PanelSky {
    static final double SYNODIC_DAYS=29.530588853;
    // Known new moon epoch: 2000-01-06 18:14 UTC
    static final long REF_NEW_MOON_MS=947182440000L;

    static final class MoonInfo {
        final String name, nextEvent;
        final double ageDays, illumination;
        final boolean waxing, gibbous;
        final int phaseIndex;
        MoonInfo(int phaseIndex,String name,double ageDays,double illumination,boolean waxing,boolean gibbous,String nextEvent){
            this.phaseIndex=phaseIndex;this.name=name;this.ageDays=ageDays;
            this.illumination=illumination;this.waxing=waxing;this.gibbous=gibbous;this.nextEvent=nextEvent;
        }
        int litPercent(){return (int)Math.round(Math.max(0.0,Math.min(1.0,illumination))*100.0);}
    }

    static final class SunInfo {
        final String sunriseText, sunsetText, daylightLeftText, totalDaylightText;
        final double progress, uvMax;
        final boolean valid, isDaylight;
        SunInfo(boolean valid,String sunriseText,String sunsetText,double progress,boolean isDaylight,
                String daylightLeftText,String totalDaylightText,double uvMax){
            this.valid=valid;this.sunriseText=sunriseText;this.sunsetText=sunsetText;
            this.progress=progress;this.isDaylight=isDaylight;
            this.daylightLeftText=daylightLeftText;this.totalDaylightText=totalDaylightText;this.uvMax=uvMax;
        }
    }

    private static final String[] PHASE_NAMES={
        "新月","蛾眉月","上弦月","盈凸月","满月","亏凸月","下弦月","残月"
    };

    static MoonInfo moonPhase(long wallMillis){
        double diffDays=(wallMillis-REF_NEW_MOON_MS)/86400000.0;
        double age=((diffDays%SYNODIC_DAYS)+SYNODIC_DAYS)%SYNODIC_DAYS;
        double illum=(1.0-Math.cos(2.0*Math.PI*age/SYNODIC_DAYS))/2.0;
        int idx=((int)Math.floor(((age+SYNODIC_DAYS/16.0)%SYNODIC_DAYS)/(SYNODIC_DAYS/8.0)))&7;
        boolean waxing=age<SYNODIC_DAYS/2.0;
        boolean gibbous=illum>0.5;
        double half=SYNODIC_DAYS/2.0;
        String next;
        if(age<half){
            long days=Math.max(0L,Math.round(half-age));
            next=days==0?"今日满月":"距满月约 "+days+" 天";
        }else{
            long days=Math.max(0L,Math.round(SYNODIC_DAYS-age));
            next=days==0?"今日新月":"距新月约 "+days+" 天";
        }
        return new MoonInfo(idx,PHASE_NAMES[idx],age,illum,waxing,gibbous,next);
    }

    static SunInfo computeSun(String sunriseIso,String sunsetIso,double uvMax,long nowMillis){
        long rise=parseLocalIso(sunriseIso), set=parseLocalIso(sunsetIso);
        if(rise<=0||set<=rise)return new SunInfo(false,"--:--","--:--",0,false,"暂无日出日落数据","",uvMax);
        String sr=hhmm(sunriseIso), ss=hhmm(sunsetIso);
        long totalMin=Math.max(1L,(set-rise)/60000L);
        String totalTxt="日照 "+formatMinutes(totalMin);
        if(nowMillis<rise){
            long until=Math.max(1L,(rise-nowMillis+59999L)/60000L);
            return new SunInfo(true,sr,ss,0.0,false,"距日出 "+formatMinutes(until),totalTxt,uvMax);
        }
        if(nowMillis>=set){
            return new SunInfo(true,sr,ss,1.0,false,"已日落",totalTxt,uvMax);
        }
        double prog=(double)(nowMillis-rise)/(double)(set-rise);
        long leftMin=Math.max(1L,(set-nowMillis+59999L)/60000L);
        return new SunInfo(true,sr,ss,Math.max(0.0,Math.min(1.0,prog)),true,"日落还剩 "+formatMinutes(leftMin),totalTxt,uvMax);
    }

    static String uvLabel(double uv){
        if(!ApiData.finite(uv)||uv<0)return "";
        int v=(int)Math.round(uv);
        String lvl=v<=2?"弱":v<=5?"中":v<=7?"强":v<=10?"很强":"极强";
        return "UV "+v+" "+lvl;
    }

    static String formatMinutes(long minutes){
        if(minutes<=0)return "0分钟";
        long h=minutes/60L, m=minutes%60L;
        if(h>0&&m>0)return h+"小时"+m+"分";
        if(h>0)return h+"小时";
        return m+"分钟";
    }

    static long parseLocalIso(String iso){
        if(iso==null)return -1L;
        String s=iso.trim();
        if(!s.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2})?"))return -1L;
        try{
            SimpleDateFormat fmt=new SimpleDateFormat(s.length()==19?"yyyy-MM-dd'T'HH:mm:ss":"yyyy-MM-dd'T'HH:mm",Locale.US);
            fmt.setLenient(false);
            Date d=fmt.parse(s);
            return d==null?-1L:d.getTime();
        }catch(Exception e){
            return -1L;
        }
    }

    static String hhmm(String iso){
        if(iso==null)return "--:--";
        int t=iso.indexOf('T');
        if(t>=0&&iso.length()>=t+6)return iso.substring(t+1,t+6);
        return "--:--";
    }
}
