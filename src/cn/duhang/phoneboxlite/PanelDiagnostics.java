package cn.duhang.phoneboxlite;
import java.util.*;

/** Actual API state requests, not ICMP ping or radio packet loss. */
final class PanelDiagnostics {
    static final int MAX=120;
    static final class Request {final long elapsed;final boolean ok;Request(long elapsed,boolean ok){this.elapsed=elapsed;this.ok=ok;}}
    private final ArrayDeque<Request> records=new ArrayDeque<Request>();
    long lastSuccess=-1,lastAttempt=-1,lastDuration=-1,started;
    int failures,attempts,recoveries;
    boolean failed;
    void clear(long now){records.clear();started=now;lastSuccess=lastAttempt=lastDuration=-1;failures=attempts=recoveries=0;failed=false;}
    void add(long wall,long duration,boolean ok){
        if(wall<=0||duration<0)return;
        records.addLast(new Request(duration,ok));while(records.size()>MAX)records.removeFirst();
        lastAttempt=wall;lastDuration=duration;attempts++;
        if(ok){lastSuccess=wall;if(failed)recoveries++;failed=false;}else{failures++;failed=true;}
    }
    int count(){return records.size();}
    int successes(){int n=0;for(Request r:records)if(r.ok)n++;return n;}
    double rate(){return count()==0?Double.NaN:100.0*successes()/count();}
    long percentile(double q){
        if(q<0||q>1||Double.isNaN(q))return -1;
        ArrayList<Long> lat=new ArrayList<Long>();for(Request r:records)if(r.ok)lat.add(r.elapsed);
        if(lat.isEmpty())return -1;Collections.sort(lat);
        return lat.get(Math.max(0,(int)Math.ceil(q*lat.size())-1));
    }
    static long interval(boolean online,int failures,boolean eco){return online&&eco?5000:PanelRuntime.pollInterval(online,failures);}
    static boolean due(boolean needed,boolean force,long now,long last,long interval){return needed&&(force||last==0||now-last>=interval);}
    static boolean quotaWidget(String type){return "quotas".equals(type)||"codexbar".equals(type)||"quotaring".equals(type);}
    static boolean aiWidget(String type){return quotaWidget(type)||"sessions".equals(type);}
    static boolean mediaWidget(String type){return "media".equals(type)||"volume".equals(type)||"media-seek".equals(type);}
    static boolean weatherWidget(String type){return "weather".equals(type)||"forecast".equals(type);}
    static boolean airWidget(String type){return "air".equals(type)||"airquality".equals(type);}
    static boolean batteriesWidget(String type){return "batteries".equals(type);}
    static boolean appsWidget(String type){return "apps".equals(type);}
    static boolean stocksWidget(String type){return "stocks".equals(type);}
    static boolean controlWidget(String type){return PanelControl.audioWidget(type)||"media-modes".equals(type)||PanelDeckControls.isDeckWidget(type);}
    static boolean recent(long wall,long now,long maxAge){return wall>0&&now>=wall&&now-wall<=maxAge;}
    static boolean quotaFresh(long upstream,long now,boolean online,boolean failed,long received){
        return online&&!failed&&recent(received,now,90000)&&PanelAi.freshQuota(upstream,now);
    }
}
