package cn.duhang.phoneboxlite;
import java.util.Locale;
import org.json.JSONObject;
import org.json.JSONArray;

/** Null-safe display formatters, independent of Android UI. */
final class ApiData {
    static JSONObject obj(JSONObject j,String key){JSONObject v=j==null?null:j.optJSONObject(key);return v==null?new JSONObject():v;}
    static JSONArray arr(JSONObject j,String key){JSONArray a=j==null?null:j.optJSONArray(key);return a==null?new JSONArray():a;}
    static String str(JSONObject o,String k,String fallback){if(o==null||o.isNull(k))return fallback;String v=o.optString(k,"");return v.isEmpty()?fallback:v;}
    static double num(JSONObject o,String k){return o==null||o.isNull(k)?Double.NaN:o.optDouble(k,Double.NaN);}
    static boolean finite(double n){return !Double.isNaN(n)&&!Double.isInfinite(n);}
    static double ratio(double n,double d){return finite(n)&&finite(d)&&d>0?Math.max(0,Math.min(100,n*100/d)):Double.NaN;}
    static String pct(double d){return finite(d)?String.format(Locale.US,"%.0f%%",d):"—";}
    static String degree(double d){return finite(d)?String.format(Locale.US,"%.0f °C",d):"—";}
    static String gb(double d){return finite(d)?String.format(Locale.US,"%.1f",d):"—";}
    static String rate(double n){
        if(!finite(n)||n<0)return "—";
        if(n>=1024*1024)return String.format(Locale.US,"%.1f MB/s",n/(1024*1024));
        if(n>=1024)return String.format(Locale.US,"%.1f KB/s",n/1024);
        return String.format(Locale.US,"%.0f B/s",n);
    }
    static String ms(double n){return finite(n)&&n>=0?String.format(Locale.US,"%.0f ms",n):"—";}
    static String elapsed(long seconds){
        if(seconds<0)return "—";long h=seconds/3600,m=(seconds%3600)/60;
        return h>=24?(h/24)+"天 "+(h%24)+"小时":h>0?h+"h "+m+"m":m+"m";
    }
    static String tokens(double n){if(!finite(n))return "—";if(n>=1000000)return String.format(Locale.US,"%.2fM",n/1000000);if(n>=1000)return String.format(Locale.US,"%.1fk",n/1000);return String.format(Locale.US,"%.0f",n);}
    static String status(String s){if("busy".equals(s))return "运行中";if("waiting".equals(s))return "等待输入";if("shell".equals(s))return "执行命令";if("idle".equals(s))return "空闲";return "未知";}
    static boolean codex(JSONObject o){String tool=str(o,"tool","");return tool.toLowerCase(Locale.US).startsWith("codex");}
}
