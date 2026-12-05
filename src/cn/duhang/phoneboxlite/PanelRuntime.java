package cn.duhang.phoneboxlite;
import java.util.List;

/** Monotonic, side-effect free scheduling rules. */
final class PanelRuntime {
    static long pollInterval(boolean online,int failures){
        if(online)return 2000;
        return Math.min(30000L,2000L*(1L<<Math.min(4,Math.max(0,failures))));
    }
    static boolean idleDue(long now,long lastTouch,long lastPage,int seconds,boolean home,boolean rotation){
        return seconds>0&&!home&&!rotation&&now-Math.max(lastTouch,lastPage)>=seconds*1000L;
    }
    static String nextPage(List<String> ids,String current,long now,long lastTouch,long lastPage,int seconds,int minDwell,int touchGrace){
        if(ids==null||ids.size()<2)return null;
        long period=Math.max(Math.max(5,seconds),Math.max(0,minDwell))*1000L;
        if(now-lastPage<period||now-lastTouch<Math.max(0,touchGrace)*1000L)return null;
        int index=ids.indexOf(current);return ids.get((index+1)%ids.size());
    }
    static boolean dimDue(long now,long lastTouch,int min){return min>0&&now-lastTouch>=min*60000L;}
    static int timeMinutes(String s){
        if(s==null||!s.matches("[0-9]{2}:[0-9]{2}"))return -1;
        int h=Integer.parseInt(s.substring(0,2)),m=Integer.parseInt(s.substring(3));
        return h<=23&&m<=59?h*60+m:-1;
    }
    static boolean night(boolean enabled,int minute,String start,String end){
        int a=timeMinutes(start),b=timeMinutes(end);
        if(!enabled||a<0||b<0||a==b||minute<0||minute>=1440)return false;
        return a<b?minute>=a&&minute<b:minute>=a||minute<b;
    }
    static boolean bootEligible(boolean enabled,String pair){return enabled&&pair!=null&&!pair.trim().isEmpty();}
}
