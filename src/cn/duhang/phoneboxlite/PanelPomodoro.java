package cn.duhang.phoneboxlite;

import java.util.*;
import java.util.regex.*;
import org.json.*;

/**
 * Native Pomodoro timer engine compatible with PhoneBox's pomodoro widget options
 * (focus/break/longBreak/longEvery/rounds/sequence). Pure Java, zero WebView.
 */
final class PanelPomodoro {
    static final String KIND_FOCUS="focus", KIND_BREAK="break", KIND_LONG="long";
    private static final Pattern STEP_RE=Pattern.compile(
        "^(?:(focus|work|f|short\\s*break|break|b|long\\s*break|long|l)\\s*(\\d{1,3})\\s*(?:m|min|minutes?)?|(\\d{1,3})\\s*(?:m|min|minutes?)?\\s*(focus|work|f|short\\s*break|break|b|long\\s*break|long|l))$",
        Pattern.CASE_INSENSITIVE);

    static final class Step {
        final String kind;
        final long ms;
        Step(String kind,long ms){this.kind=kind;this.ms=ms;}
    }

    static final class Plan {
        final List<Step> steps;
        final int rounds, focusTotal;
        final String signature, badToken;
        Plan(List<Step> steps,int rounds,String badToken){
            this.steps=Collections.unmodifiableList(steps);
            this.rounds=rounds;
            this.badToken=badToken;
            int ft=0;
            StringBuilder sig=new StringBuilder();
            for(int i=0;i<steps.size();i++){
                Step s=steps.get(i);
                if(KIND_FOCUS.equals(s.kind))ft++;
                if(i>0)sig.append(' ');
                sig.append(s.kind.charAt(0)).append(s.ms/60000L);
            }
            sig.append('/').append(rounds);
            this.focusTotal=ft;
            this.signature=sig.toString();
        }
        static Plan fromOptions(JSONObject opts){
            if(opts==null)opts=new JSONObject();
            int focus=boundMin(opts.optDouble("focus",25),25,180);
            int brk=boundMin(opts.optDouble("break",5),5,60);
            int lng=boundMin(opts.optDouble("longBreak",15),15,120);
            int every=PanelLayout.bound(opts.optInt("longEvery",0),0,12);
            int rounds=PanelLayout.bound(opts.optInt("rounds",0),0,99);
            String seq=opts.optString("sequence","").trim();
            String bad=null;
            List<Step> steps=new ArrayList<Step>();
            if(!seq.isEmpty()){
                bad=parseSequence(seq,steps);
                if(bad!=null)steps.clear();
            }
            if(steps.isEmpty()){
                if(every<=0){
                    steps.add(new Step(KIND_FOCUS,focus*60000L));
                    steps.add(new Step(KIND_BREAK,brk*60000L));
                }else{
                    for(int i=0;i<every;i++){
                        steps.add(new Step(KIND_FOCUS,focus*60000L));
                        steps.add(new Step(i==every-1?KIND_LONG:KIND_BREAK,(i==every-1?lng:brk)*60000L));
                    }
                }
            }
            return new Plan(steps,rounds,bad);
        }
        private static int boundMin(double v,int fallback,int max){
            if(!ApiData.finite(v)||v<=0)return fallback;
            return PanelLayout.bound((int)Math.round(v),1,max);
        }
        private static String parseSequence(String text,List<Step> out){
            String[] parts=text.split("[,;\\n]+");
            for(String raw:parts){
                String part=raw.trim();
                if(part.isEmpty())continue;
                Matcher m=STEP_RE.matcher(part);
                if(!m.matches())return part;
                String kStr=m.group(1)!=null?m.group(1):m.group(4);
                String nStr=m.group(2)!=null?m.group(2):m.group(3);
                int min;try{min=Integer.parseInt(nStr);}catch(Exception e){return part;}
                if(min<1||min>600)return part;
                String low=kStr.toLowerCase(Locale.US);
                String kind=low.startsWith("l")?KIND_LONG:(low.startsWith("b")||low.startsWith("s"))?KIND_BREAK:KIND_FOCUS;
                out.add(new Step(kind,min*60000L));
                if(out.size()>48)return "more than 48 steps";
            }
            return out.isEmpty()?"empty":null;
        }
    }

    static final class Event {
        final String title, body;
        final boolean sequenceFinished;
        final double finishedFocusMin;
        Event(String title,String body,boolean sequenceFinished,double finishedFocusMin){
            this.title=title;this.body=body;this.sequenceFinished=sequenceFinished;this.finishedFocusMin=finishedFocusMin;
        }
    }

    static final class TimerState {
        final Plan plan;
        int step, round, count;
        long endsAt, leftMs;
        String day;
        TimerState(Plan plan,String today){
            this.plan=plan;this.step=0;this.round=0;this.count=0;
            this.endsAt=0;this.leftMs=plan.steps.get(0).ms;this.day=today;
        }
        boolean running(){return endsAt>0;}
        Step current(){return plan.steps.get(step);}
        long totalMs(){return current().ms;}
        long remainingMs(long now){return endsAt>0?Math.max(0L,endsAt-now):Math.max(0L,leftMs);}
        double progressPercent(long now){
            long tot=totalMs();
            if(tot<=0)return 0;
            return Math.max(0.0,Math.min(100.0,100.0*(1.0-(double)remainingMs(now)/tot)));
        }
        String phaseLabel(){
            Step s=current();
            if(KIND_LONG.equals(s.kind))return "长休息";
            if(KIND_BREAK.equals(s.kind))return "短休息";
            int n=0;for(int i=0;i<=step;i++)if(KIND_FOCUS.equals(plan.steps.get(i).kind))n++;
            return plan.focusTotal>1?"专注 "+n+"/"+plan.focusTotal:"专注";
        }
        void toggle(long now){
            if(endsAt>0){
                leftMs=Math.max(0L,endsAt-now);
                endsAt=0;
            }else{
                if(leftMs<=0)leftMs=totalMs();
                endsAt=now+leftMs;
            }
        }
        void reset(){
            endsAt=0;leftMs=totalMs();
        }
        void skip(){
            advance(true,0);
        }
        Event tick(long now,String today){
            if(today!=null&&!today.equals(day)){count=0;day=today;}
            if(endsAt>0&&now>=endsAt){
                String was=current().kind;
                double focusMin=KIND_FOCUS.equals(was)?current().ms/60000.0:0.0;
                boolean finished=advance(false,now);
                String next=current().kind;
                String msg=finished?"本轮番茄钟全部完成":KIND_LONG.equals(next)?"专注完成，开始长休息"
                    :KIND_BREAK.equals(next)?"专注完成，休息一下":KIND_FOCUS.equals(was)?"进入下一段专注":"休息结束，回到专注";
                return new Event("番茄钟",msg,finished,focusMin);
            }
            return null;
        }
        private boolean advance(boolean manual,long now){
            if(!manual&&KIND_FOCUS.equals(current().kind))count++;
            step++;
            if(step>=plan.steps.size()){step=0;round++;}
            leftMs=totalMs();
            boolean finished=plan.rounds>0&&round>=plan.rounds;
            if(finished)round=0;
            endsAt=(manual||finished)?0:now+leftMs;
            return finished;
        }
        JSONObject toJson()throws JSONException{
            return new JSONObject().put("sig",plan.signature).put("step",step).put("round",round)
                .put("count",count).put("endsAt",endsAt).put("leftMs",leftMs).put("day",day==null?"":day);
        }
        void restore(JSONObject o,String today){
            if(o==null||!plan.signature.equals(o.optString("sig","")))return;
            int s=o.optInt("step",0);
            step=(s>=0&&s<plan.steps.size())?s:0;
            round=Math.max(0,o.optInt("round",0));
            count=Math.max(0,o.optInt("count",0));
            day=o.optString("day",today);
            if(today!=null&&!today.equals(day)){count=0;day=today;}
            endsAt=Math.max(0L,o.optLong("endsAt",0L));
            long lm=o.optLong("leftMs",totalMs());
            leftMs=(lm>0&&lm<=totalMs())?lm:totalMs();
        }
    }

    private final Map<String,TimerState> timers=new LinkedHashMap<String,TimerState>();
    private final Map<String,Double> focusHistory=new LinkedHashMap<String,Double>();

    boolean anyRunning(){
        for(TimerState st:timers.values())if(st.running())return true;
        return false;
    }

    TimerState get(JSONObject options,String today){
        Plan p=Plan.fromOptions(options);
        TimerState st=timers.get(p.signature);
        if(st==null){st=new TimerState(p,today);timers.put(p.signature,st);}
        return st;
    }

    List<Event> tickAll(long now,String today){
        List<Event> out=new ArrayList<Event>();
        for(TimerState st:timers.values()){
            Event e=st.tick(now,today);
            if(e!=null){
                if(e.finishedFocusMin>0&&today!=null&&!today.isEmpty())addFocusMinutes(today,e.finishedFocusMin);
                out.add(e);
            }
        }
        return out;
    }

    void addFocusMinutes(String dayKey,double minutes){
        if(dayKey==null||dayKey.isEmpty()||!ApiData.finite(minutes)||minutes<=0)return;
        Double cur=focusHistory.get(dayKey);
        focusHistory.put(dayKey,(cur==null?0.0:cur)+minutes);
    }

    double liveFocusMinutes(long now){
        double ms=0;
        for(TimerState st:timers.values()){
            if(!KIND_FOCUS.equals(st.current().kind))continue;
            long tot=st.totalMs();
            if(tot<=0)continue;
            long rem=st.remainingMs(now);
            if(st.running()||(rem<tot&&rem>0))ms+=Math.min(tot,Math.max(0L,tot-rem));
        }
        return ms/60000.0;
    }

    static final class DayBar {
        final String dayKey, label;
        final double minutes;
        DayBar(String dayKey,String label,double minutes){this.dayKey=dayKey;this.label=label;this.minutes=minutes;}
    }

    List<DayBar> lastSevenDays(long nowWall){
        List<DayBar> out=new ArrayList<DayBar>(7);
        Calendar cal=Calendar.getInstance();
        cal.setTimeInMillis(nowWall);
        cal.set(Calendar.HOUR_OF_DAY,12);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
        cal.add(Calendar.DAY_OF_MONTH,-6);
        java.text.SimpleDateFormat df=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);
        String[] wk={"","日","一","二","三","四","五","六"};
        double live=liveFocusMinutes(nowWall);
        for(int i=0;i<7;i++){
            String dk=df.format(cal.getTime());
            Double stored=focusHistory.get(dk);
            double mins=(stored==null?0.0:stored)+(i==6?live:0.0);
            int dow=cal.get(Calendar.DAY_OF_WEEK);
            String lbl=i==6?"今":(dow>=1&&dow<=7?wk[dow]:"");
            out.add(new DayBar(dk,lbl,mins));
            cal.add(Calendar.DAY_OF_MONTH,1);
        }
        return out;
    }

    String encodeFocusHistory(long nowWall){
        try{
            Set<String> keep=new HashSet<String>();
            for(DayBar b:lastSevenDays(nowWall))keep.add(b.dayKey);
            JSONObject o=new JSONObject();
            for(Map.Entry<String,Double> e:focusHistory.entrySet()){
                if(keep.contains(e.getKey())&&e.getValue()!=null&&e.getValue()>0)o.put(e.getKey(),e.getValue());
            }
            return o.toString();
        }catch(Exception e){return "{}";}
    }

    void restoreFocusHistory(String json){
        focusHistory.clear();
        if(json==null||json.isEmpty())return;
        try{
            JSONObject o=new JSONObject(json);
            Iterator<String> keys=o.keys();
            while(keys.hasNext()&&focusHistory.size()<14){
                String k=keys.next();
                double v=o.optDouble(k,0);
                if(k.matches("\\d{4}-\\d{2}-\\d{2}")&&ApiData.finite(v)&&v>0)focusHistory.put(k,v);
            }
        }catch(Exception ignored){}
    }

    String encode(){
        try{
            JSONArray a=new JSONArray();
            for(TimerState st:timers.values())a.put(st.toJson());
            return a.toString();
        }catch(Exception e){return "[]";}
    }

    void restoreAll(String json,String today){
        if(json==null||json.isEmpty())return;
        try{
            JSONArray a=new JSONArray(json);
            for(int i=0;i<a.length();i++){
                JSONObject o=a.optJSONObject(i);
                if(o==null)continue;
                String sig=o.optString("sig","");
                TimerState st=timers.get(sig);
                if(st!=null)st.restore(o,today);
            }
        }catch(Exception ignored){}
    }

    void restoreInto(TimerState st,String json,String today){
        if(st==null||json==null||json.isEmpty())return;
        try{
            JSONArray a=new JSONArray(json);
            for(int i=0;i<a.length();i++){
                JSONObject o=a.optJSONObject(i);
                if(o!=null&&st.plan.signature.equals(o.optString("sig",""))){st.restore(o,today);return;}
            }
        }catch(Exception ignored){}
    }

    static String formatCountdown(long ms){
        if(ms<0)ms=0;
        long totalSec=(ms+999L)/1000L;
        long h=totalSec/3600;
        long m=(totalSec%3600)/60;
        long s=totalSec%60;
        if(h>0)return String.format(Locale.US,"%d:%02d:%02d",h,m,s);
        return String.format(Locale.US,"%02d:%02d",m,s);
    }
}
