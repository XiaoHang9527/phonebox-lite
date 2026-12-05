package cn.duhang.phoneboxlite;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/**
 * Pure-Java engine for local desk productivity widgets:
 * countdown, quick timer, stopwatch, counter, and checklist.
 */
final class PanelDeskTools {
    private static final Pattern TARGET_RE=Pattern.compile(
        "^(\\d{4})-(\\d{2})-(\\d{2})(?:[ T](\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?$");

    // ---- Countdown ----
    static long parseTargetMillis(String raw){
        if(raw==null)return Long.MIN_VALUE;
        Matcher m=TARGET_RE.matcher(raw.trim());
        if(!m.matches())return Long.MIN_VALUE;
        try{
            int year=Integer.parseInt(m.group(1)), month=Integer.parseInt(m.group(2)), day=Integer.parseInt(m.group(3));
            int hour=m.group(4)!=null?Integer.parseInt(m.group(4)):0;
            int min=m.group(5)!=null?Integer.parseInt(m.group(5)):0;
            int sec=m.group(6)!=null?Integer.parseInt(m.group(6)):0;
            if(month<1||month>12||day<1||day>31||hour>23||min>59||sec>59)return Long.MIN_VALUE;
            Calendar cal=Calendar.getInstance();
            cal.setLenient(false);
            cal.clear();
            cal.set(year,month-1,day,hour,min,sec);
            long ms=cal.getTimeInMillis();
            if(cal.get(Calendar.YEAR)!=year||cal.get(Calendar.MONTH)!=month-1||cal.get(Calendar.DAY_OF_MONTH)!=day)return Long.MIN_VALUE;
            return ms;
        }catch(Exception e){return Long.MIN_VALUE;}
    }

    static String formatCountdownDelta(long targetMs,long nowMs){
        if(targetMs==Long.MIN_VALUE)return "—";
        long d=targetMs-nowMs;
        boolean past=d<0;
        long abs=Math.abs(d);
        long days=abs/86400000L;
        long hrs=(abs%86400000L)/3600000L;
        long mins=(abs%3600000L)/60000L;
        long secs=(abs%60000L)/1000L;
        String prefix=past?"+":"";
        if(days>0)return prefix+days+"天 "+hrs+"时";
        if(hrs>0)return prefix+hrs+"时 "+String.format(Locale.US,"%02d分",mins);
        return prefix+mins+":"+String.format(Locale.US,"%02d",secs);
    }

    static String formatTargetDate(long targetMs){
        if(targetMs==Long.MIN_VALUE)return "请在电脑端设置 YYYY-MM-DD";
        return new SimpleDateFormat("yyyy年MM月dd日 HH:mm",Locale.SIMPLIFIED_CHINESE).format(new Date(targetMs));
    }

    // ---- Quick Timer ----
    static final class QuickTimer {
        final String key, label;
        long endsAt, leftMs, totalMs;
        QuickTimer(String key,String label){this.key=key;this.label=label;}
        boolean active(){return totalMs>0;}
        boolean running(){return endsAt>0;}
        long remainingMs(long now){return endsAt>0?Math.max(0L,endsAt-now):Math.max(0L,leftMs);}
        double progressPercent(long now){
            if(totalMs<=0)return 0;
            return Math.max(0.0,Math.min(100.0,100.0*(1.0-(double)remainingMs(now)/totalMs)));
        }
        void startMinutes(double minutes,long now){
            long ms=Math.max(1000L,Math.round(minutes*60000.0));
            totalMs=ms;leftMs=ms;endsAt=now+ms;
        }
        void toggle(long now){
            if(totalMs<=0)return;
            if(endsAt>0){leftMs=remainingMs(now);endsAt=0;}
            else{if(leftMs<=0)leftMs=totalMs;endsAt=now+leftMs;}
        }
        void clear(){endsAt=0;leftMs=0;totalMs=0;}
        boolean tickFinished(long now){
            if(endsAt>0&&now>=endsAt){endsAt=0;leftMs=0;return true;}
            return false;
        }
        JSONObject toJson()throws JSONException{
            return new JSONObject().put("endsAt",endsAt).put("leftMs",leftMs).put("totalMs",totalMs);
        }
        void restore(JSONObject o){
            if(o==null)return;
            totalMs=Math.max(0L,o.optLong("totalMs",0L));
            leftMs=Math.max(0L,o.optLong("leftMs",0L));
            endsAt=Math.max(0L,o.optLong("endsAt",0L));
        }
    }

    static List<Double> parsePresets(JSONObject opts){
        List<Double> out=new ArrayList<Double>();
        Object raw=opts==null?null:opts.opt("presets");
        if(raw instanceof JSONArray){
            JSONArray a=(JSONArray)raw;
            for(int i=0;i<a.length()&&out.size()<8;i++)addPreset(out,a.optString(i,""));
        }else if(raw instanceof String){
            for(String s:((String)raw).split("[,;\\s\\r\\n]+"))if(out.size()<8)addPreset(out,s);
        }
        if(out.isEmpty()){
            double[] def={1,3,5,10,15,25};
            for(double d:def)out.add(d);
        }
        return out;
    }
    private static void addPreset(List<Double> out,String s){
        if(s==null||s.trim().isEmpty())return;
        try{double v=Double.parseDouble(s.trim());if(ApiData.finite(v)&&v>0&&v<=720)out.add(v);}catch(Exception ignored){}
    }
    static String formatPresetLabel(double min){
        if(Math.abs(min-Math.round(min))<0.01)return Math.round(min)+"分";
        return String.format(Locale.US,"%.1f分",min);
    }

    // ---- Stopwatch ----
    static final class StopwatchState {
        final String key;
        long startAt, accMs;
        final List<Long> laps=new ArrayList<Long>();
        StopwatchState(String key){this.key=key;}
        boolean running(){return startAt>0;}
        long elapsedMs(long now){return accMs+(startAt>0?Math.max(0L,now-startAt):0L);}
        void toggle(long now){
            if(startAt>0){accMs=elapsedMs(now);startAt=0;}
            else startAt=now;
        }
        void lapOrReset(long now){
            if(startAt>0){
                laps.add(elapsedMs(now));
                while(laps.size()>20)laps.remove(0);
            }else{
                accMs=0;startAt=0;laps.clear();
            }
        }
        JSONObject toJson()throws JSONException{
            JSONArray a=new JSONArray();for(Long l:laps)a.put(l);
            return new JSONObject().put("startAt",startAt).put("accMs",accMs).put("laps",a);
        }
        void restore(JSONObject o){
            if(o==null)return;
            startAt=Math.max(0L,o.optLong("startAt",0L));
            accMs=Math.max(0L,o.optLong("accMs",0L));
            laps.clear();
            JSONArray a=o.optJSONArray("laps");
            if(a!=null)for(int i=0;i<a.length()&&i<20;i++)laps.add(Math.max(0L,a.optLong(i,0L)));
        }
    }

    static String formatStopwatch(long ms){
        if(ms<0)ms=0;
        long totalSec=ms/1000L;
        long h=totalSec/3600L;
        long m=(totalSec%3600L)/60L;
        long s=totalSec%60L;
        long tenth=(ms%1000L)/100L;
        if(h>0)return String.format(Locale.US,"%d:%02d:%02d.%d",h,m,s,tenth);
        return String.format(Locale.US,"%02d:%02d.%d",m,s,tenth);
    }

    // ---- Counter ----
    static final class CounterState {
        final String key;
        double value;
        String day;
        CounterState(String key,String today){this.key=key;this.day=today;}
        void ensureDay(boolean daily,String today){
            if(daily&&today!=null&&!today.equals(day)){value=0;day=today;}
        }
        void add(double delta,boolean daily,String today){
            ensureDay(daily,today);
            value+=delta;
            if(today!=null)day=today;
        }
        void reset(String today){
            value=0;if(today!=null)day=today;
        }
        String displayValue(){
            if(Math.abs(value-Math.round(value))<0.0001)return String.valueOf(Math.round(value));
            return String.format(Locale.US,"%.1f",value);
        }
        JSONObject toJson()throws JSONException{
            return new JSONObject().put("v",value).put("day",day==null?"":day);
        }
        void restore(JSONObject o,boolean daily,String today){
            if(o==null)return;
            double v=o.optDouble("v",0);
            value=ApiData.finite(v)?v:0;
            day=o.optString("day",today);
            ensureDay(daily,today);
        }
    }

    // ---- Checklist ----
    static final class ChecklistState {
        final String key;
        final Set<Integer> done=new LinkedHashSet<Integer>();
        String day;
        ChecklistState(String key,String today){this.key=key;this.day=today;}
        void ensureDay(boolean daily,String today){
            if(daily&&today!=null&&!today.equals(day)){done.clear();day=today;}
        }
        void toggle(int index,boolean daily,String today){
            ensureDay(daily,today);
            if(!done.remove(index))done.add(index);
            if(today!=null)day=today;
        }
        int doneCount(int total){
            int n=0;for(Integer i:done)if(i>=0&&i<total)n++;return n;
        }
        JSONObject toJson()throws JSONException{
            JSONArray a=new JSONArray();for(Integer i:done)a.put(i);
            return new JSONObject().put("done",a).put("day",day==null?"":day);
        }
        void restore(JSONObject o,boolean daily,String today){
            if(o==null)return;
            done.clear();
            JSONArray a=o.optJSONArray("done");
            if(a!=null)for(int i=0;i<a.length()&&i<64;i++)done.add(a.optInt(i,-1));
            day=o.optString("day",today);
            ensureDay(daily,today);
        }
    }

    static List<String> parseLines(JSONObject opts,String field){
        List<String> out=new ArrayList<String>();
        if(opts==null)return out;
        Object raw=opts.opt(field);
        if(raw instanceof JSONArray){
            JSONArray a=(JSONArray)raw;
            for(int i=0;i<a.length()&&out.size()<32;i++){
                String s=a.optString(i,"").trim();
                if(!s.isEmpty())out.add(s);
            }
        }else if(raw instanceof String){
            for(String s:((String)raw).split("\\r?\\n")){
                String t=s.trim();
                if(!t.isEmpty()&&out.size()<32)out.add(t);
            }
        }
        return out;
    }

    // ---- Manager for all desk tool instances ----
    private final Map<String,QuickTimer> timers=new LinkedHashMap<String,QuickTimer>();
    private final Map<String,StopwatchState> stopwatches=new LinkedHashMap<String,StopwatchState>();
    private final Map<String,CounterState> counters=new LinkedHashMap<String,CounterState>();
    private final Map<String,ChecklistState> checklists=new LinkedHashMap<String,ChecklistState>();

    QuickTimer timer(String key,String label){
        QuickTimer t=timers.get(key);
        if(t==null){t=new QuickTimer(key,label);timers.put(key,t);}
        return t;
    }
    StopwatchState stopwatch(String key){
        StopwatchState s=stopwatches.get(key);
        if(s==null){s=new StopwatchState(key);stopwatches.put(key,s);}
        return s;
    }
    CounterState counter(String key,boolean daily,String today){
        CounterState c=counters.get(key);
        if(c==null){c=new CounterState(key,today);counters.put(key,c);}
        c.ensureDay(daily,today);
        return c;
    }
    ChecklistState checklist(String key,boolean daily,String today){
        ChecklistState c=checklists.get(key);
        if(c==null){c=new ChecklistState(key,today);checklists.put(key,c);}
        c.ensureDay(daily,today);
        return c;
    }

    boolean anyTimerRunning(){
        for(QuickTimer t:timers.values())if(t.running())return true;
        return false;
    }
    boolean anyStopwatchRunning(){
        for(StopwatchState s:stopwatches.values())if(s.running())return true;
        return false;
    }

    List<String> tickTimers(long now){
        List<String> done=new ArrayList<String>();
        for(QuickTimer t:timers.values())if(t.tickFinished(now))done.add(t.label==null||t.label.isEmpty()?"倒计时":t.label);
        return done;
    }

    String encode(){
        try{
            JSONObject root=new JSONObject();
            JSONObject tm=new JSONObject();for(Map.Entry<String,QuickTimer> e:timers.entrySet())tm.put(e.getKey(),e.getValue().toJson());
            JSONObject sw=new JSONObject();for(Map.Entry<String,StopwatchState> e:stopwatches.entrySet())sw.put(e.getKey(),e.getValue().toJson());
            JSONObject ct=new JSONObject();for(Map.Entry<String,CounterState> e:counters.entrySet())ct.put(e.getKey(),e.getValue().toJson());
            JSONObject cl=new JSONObject();for(Map.Entry<String,ChecklistState> e:checklists.entrySet())cl.put(e.getKey(),e.getValue().toJson());
            root.put("tm",tm).put("sw",sw).put("ct",ct).put("cl",cl);
            return root.toString();
        }catch(Exception e){return "{}";}
    }

    void restoreAll(String json,String today){
        if(json==null||json.isEmpty())return;
        try{
            JSONObject root=new JSONObject(json);
            JSONObject tm=root.optJSONObject("tm");
            if(tm!=null){Iterator<String> it=tm.keys();while(it.hasNext()){String k=it.next();timer(k,"倒计时").restore(tm.optJSONObject(k));}}
            JSONObject sw=root.optJSONObject("sw");
            if(sw!=null){Iterator<String> it=sw.keys();while(it.hasNext()){String k=it.next();stopwatch(k).restore(sw.optJSONObject(k));}}
            JSONObject ct=root.optJSONObject("ct");
            if(ct!=null){Iterator<String> it=ct.keys();while(it.hasNext()){String k=it.next();counter(k,false,today).restore(ct.optJSONObject(k),false,today);}}
            JSONObject cl=root.optJSONObject("cl");
            if(cl!=null){Iterator<String> it=cl.keys();while(it.hasNext()){String k=it.next();checklist(k,false,today).restore(cl.optJSONObject(k),false,today);}}
        }catch(Exception ignored){}
    }
}
