package cn.duhang.phoneboxlite;

import java.util.*;

/** Pure data/transition policy; never infer completion from a missing or stale session. */
final class PanelAi {
    static final int COMPLETE=1,WAITING=2,FAILED=3,STOPPED=4,QUOTA=5;
    static final class Session {
        final String id,name,status;final boolean recent;final long beat;
        Session(String id,String name,String status,boolean recent,long beat){this.id=id;this.name=name;this.status=status;this.recent=recent;this.beat=beat;}
        boolean fresh(long now){return recent&&(beat<=0||(now-beat<=90000&&beat<=now+120000));}
    }
    static final class Limit {
        final String provider,label;final double used;final long reset,updated;
        Limit(String provider,String label,double used,long reset,long updated){this.provider=provider;this.label=label;this.used=used;this.reset=reset;this.updated=updated;}
    }
    static final class Alert {
        final int kind;final String title,body;
        Alert(int kind,String title,String body){this.kind=kind;this.title=title;this.body=body;}
    }
    static boolean active(String s){return "busy".equals(s)||"shell".equals(s)||"waiting".equals(s);}
    static String status(String s){
        if("busy".equals(s))return "运行中";if("shell".equals(s))return "执行命令";
        if("waiting".equals(s))return "等待输入";if("idle".equals(s))return "空闲";
        if("completed".equals(s))return "已完成";if("stopped".equals(s))return "已停止";if("failed".equals(s))return "失败";
        return "未知";
    }
    static double contextPercent(double lastInput,double size){
        if(Double.isNaN(lastInput)||Double.isNaN(size)||Double.isInfinite(lastInput)||Double.isInfinite(size)||lastInput<=0||size<=0)return Double.NaN;
        return Math.max(0,Math.min(100,lastInput*100/size));
    }
    static String duration(long start,long now){
        if(start<=0||start>now)return "—";long sec=(now-start)/1000;
        if(sec>=86400)return sec/86400+"天 "+sec%86400/3600+"小时";
        if(sec>=3600)return sec/3600+"小时 "+sec%3600/60+"分钟";
        if(sec>=60)return sec/60+"分钟 "+sec%60+"秒";return sec+"秒";
    }
    static int tier(double used){if(Double.isNaN(used)||Double.isInfinite(used)||used<80)return 0;return used>=100?3:used>=90?2:1;}
    static boolean freshQuota(long updated,long now){return updated>0&&updated<=now+120000&&now-updated<=300000;}
    static final class Tracker {
        final Map<String,String> prior=new HashMap<String,String>();boolean loaded;
        final LinkedHashMap<String,Integer> marks=new LinkedHashMap<String,Integer>();
        void gap(){prior.clear();loaded=false;}
        void reset(){gap();marks.clear();}
        List<Alert> sessions(List<Session> list,long now){
            List<Alert> alerts=new ArrayList<Alert>();Map<String,String> next=new HashMap<String,String>();
            for(Session s:list){
                if(s.id==null||s.id.isEmpty()||!s.fresh(now)||next.size()>=128)continue;
                String from=prior.get(s.id);next.put(s.id,s.status);
                if(!loaded||from==null||from.equals(s.status))continue;
                if("waiting".equals(s.status))alerts.add(new Alert(WAITING,"AI 等待输入",s.name));
                else if(active(from)&&"failed".equals(s.status))alerts.add(new Alert(FAILED,"AI 任务失败",s.name));
                else if(active(from)&&"stopped".equals(s.status))alerts.add(new Alert(STOPPED,"AI 任务已停止",s.name));
                else if(active(from)&&("completed".equals(s.status)||("idle".equals(s.status)&&("busy".equals(from)||"shell".equals(from)))))alerts.add(new Alert(COMPLETE,"AI 任务完成",s.name));
            }
            prior.clear();prior.putAll(next);loaded=true;return alerts;
        }
        List<Alert> quotas(List<Limit> limits,long now){
            List<Alert> out=new ArrayList<Alert>();
            for(Limit l:limits){
                int tier=PanelAi.tier(l.used);if(tier==0||!freshQuota(l.updated,now)||l.reset<=now)continue;
                String key=l.provider+"|"+l.label+"|"+(l.reset/60000L);
                Integer old=marks.get(key);if(old!=null&&old>=tier)continue;
                marks.put(key,tier);double rem=Math.max(0,100-Math.min(100,l.used));
                out.add(new Alert(QUOTA,tier==3?"AI 额度已耗尽":"AI 额度提醒",l.provider+" · "+l.label+" · 剩余 "+Math.round(rem)+"%"));
            }
            while(marks.size()>128)marks.remove(marks.keySet().iterator().next());return out;
        }
    }
}
