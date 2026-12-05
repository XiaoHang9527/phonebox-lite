package cn.duhang.phoneboxlite;

import java.text.SimpleDateFormat;
import java.util.*;

/** Pure-Java astronomical moon phase and solar daylight arc calculator for sun & moon widgets. */
final class PanelSky {
    static final double SYNODIC_DAYS=29.530588853;
    // Known new moon epoch: 2000-01-06 18:14 UTC
    static final long REF_NEW_MOON_MS=947182440000L;

    static final class MoonInfo {
        final String name, nextEvent,summary,detail;
        final double ageDays, illumination;
        final boolean waxing, gibbous;
        final int phaseIndex;
        MoonInfo(int phaseIndex,String name,double ageDays,double illumination,boolean waxing,boolean gibbous,String nextEvent){
            this.phaseIndex=phaseIndex;this.name=name;this.ageDays=ageDays;
            this.illumination=illumination;this.waxing=waxing;this.gibbous=gibbous;this.nextEvent=nextEvent;
            summary=name+" · 照度 "+litPercent()+"%";detail="照度 "+litPercent()+"%  ·  月龄 "+String.format(Locale.US,"%.1f天",ageDays);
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
        return computeSun(sunriseIso,sunsetIso,uvMax,nowMillis,TimeZone.getDefault());
    }
    static SunInfo computeSun(String sunriseIso,String sunsetIso,double uvMax,long nowMillis,TimeZone zone){
        return computeSun(parseLocalIso(sunriseIso,zone),parseLocalIso(sunsetIso,zone),hhmm(sunriseIso),hhmm(sunsetIso),uvMax,nowMillis);
    }
    private static SunInfo computeSun(long rise,long set,String sr,String ss,double uvMax,long nowMillis){
        if(rise<=0||set<=rise)return new SunInfo(false,"--:--","--:--",0,false,"暂无日出日落数据","",uvMax);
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

    static long parseLocalIso(String iso){return parseLocalIso(iso,TimeZone.getDefault());}
    static long parseLocalIso(String iso,TimeZone zone){
        if(iso==null||zone==null)return -1L;
        String s=iso.trim();
        if(!s.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2})?"))return -1L;
        try{
            SimpleDateFormat fmt=new SimpleDateFormat(s.length()==19?"yyyy-MM-dd'T'HH:mm:ss":"yyyy-MM-dd'T'HH:mm",Locale.US);
            fmt.setLenient(false);fmt.setTimeZone(zone);
            Date d=fmt.parse(s);
            return d==null?-1L:d.getTime();
        }catch(Exception e){
            return -1L;
        }
    }

    private static final Set<String> ZONES=new HashSet<String>(Arrays.asList(TimeZone.getAvailableIDs()));
    static TimeZone weatherZone(String id,Integer offsetSeconds){
        if(id!=null&&ZONES.contains(id))return TimeZone.getTimeZone(id);
        if(offsetSeconds!=null&&Math.abs((long)offsetSeconds)<=18*3600)return new SimpleTimeZone(offsetSeconds*1000,"Weather fixed offset");
        return null; // never substitute the phone timezone for a remote city
    }
    static final class SolarCache {
        private final List<PanelWeather.DayPoint> days;
        private final TimeZone zone;
        private final SimpleDateFormat dayFmt=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
        private final Date scratch=new Date();
        private long minute=Long.MIN_VALUE,rise=-1,set=-1;
        private String day="",sr="--:--",ss="--:--";
        private double uv=Double.NaN;
        private SunInfo last;
        SolarCache(List<PanelWeather.DayPoint> days,TimeZone zone){this.days=days;this.zone=zone;if(zone!=null)dayFmt.setTimeZone(zone);}
        synchronized SunInfo at(long now){
            long m=now/60000L;if(last!=null&&minute==m)return last;
            minute=m;
            if(zone==null)return last=computeSun(-1,-1,"--:--","--:--",Double.NaN,now);
            scratch.setTime(now);String d=dayFmt.format(scratch);
            if(!d.equals(day)){
                day=d;rise=set=-1;sr=ss="--:--";uv=Double.NaN;
                for(PanelWeather.DayPoint point:days)if(d.equals(point.date)){
                    rise=parseLocalIso(point.sunrise,zone);set=parseLocalIso(point.sunset,zone);sr=hhmm(point.sunrise);ss=hhmm(point.sunset);uv=point.uvMax;break;
                }
            }
            return last=computeSun(rise,set,sr,ss,uv,now);
        }
    }
    static final class MoonCache {
        private long minute=Long.MIN_VALUE;private MoonInfo last;
        synchronized MoonInfo at(long now){long m=now/60000L;if(last==null||minute!=m){minute=m;last=moonPhase(now);}return last;}
    }
    static String hhmm(String iso){
        if(iso==null)return "--:--";
        int t=iso.indexOf('T');
        if(t>=0&&iso.length()>=t+6)return iso.substring(t+1,t+6);
        return "--:--";
    }
}
