package cn.duhang.phoneboxlite;

final class PanelFormat {
    static double remaining(double used){
        if(Double.isNaN(used)||Double.isInfinite(used))return Double.NaN;
        return 100-Math.max(0,Math.min(100,used));
    }
    static String countdown(long when,long now){
        if(when<=0)return "重置时间未知";
        if(when<=now)return "等待额度同步";
        long seconds=(when-now+999)/1000,minutes=(seconds+59)/60;
        if(seconds<60)return "不足1分钟后重置";
        if(minutes>=1440)return minutes/1440+"天 "+(minutes%1440)/60+"小时后重置";
        if(minutes>=60)return minutes/60+"小时 "+minutes%60+"分钟后重置";
        return minutes+"分钟后重置";
    }
}
