package cn.duhang.phoneboxlite;

import java.util.Locale;
import org.json.JSONObject;

/** Open-Meteo Air Quality model (European AQI, PM2.5, PM10, O3, NO2). Pure Java. */
final class PanelAirQuality {
    static final long FRESH_MS=30*60*1000L;
    static final long RETRY_MS=5*60*1000L;

    static final class Snapshot {
        final String key;
        final long fetchedAt;
        final double aqi, pm25, pm10, ozone, no2;
        final JSONObject raw;
        Snapshot(String key,long fetchedAt,double aqi,double pm25,double pm10,double ozone,double no2,JSONObject raw){
            this.key=key;this.fetchedAt=fetchedAt;this.aqi=aqi;this.pm25=pm25;this.pm10=pm10;this.ozone=ozone;this.no2=no2;this.raw=raw;
        }
        boolean fresh(String expectedKey,long now){
            return expectedKey!=null&&!expectedKey.isEmpty()&&expectedKey.equals(key)&&now>=fetchedAt&&now-fetchedAt<FRESH_MS;
        }
    }

    static String key(PanelWeather.Config cfg){
        if(cfg==null||!cfg.configured)return "";
        return "air:"+coord(cfg.lat)+","+coord(cfg.lon);
    }

    static String url(PanelWeather.Config cfg){
        if(cfg==null||!cfg.configured)return null;
        return "https://air-quality-api.open-meteo.com/v1/air-quality?latitude="+coord(cfg.lat)+"&longitude="+coord(cfg.lon)
            +"&current=european_aqi,pm2_5,pm10,ozone,nitrogen_dioxide&timezone=auto";
    }

    static Snapshot parse(JSONObject json,String key,long fetchedAt){
        if(json==null)return null;
        JSONObject cur=json.optJSONObject("current");
        if(cur==null)return null;
        double aqi=ApiData.num(cur,"european_aqi");
        double pm25=ApiData.num(cur,"pm2_5");
        double pm10=ApiData.num(cur,"pm10");
        double ozone=ApiData.num(cur,"ozone");
        double no2=ApiData.num(cur,"nitrogen_dioxide");
        if(!ApiData.finite(aqi)&&!ApiData.finite(pm25)&&!ApiData.finite(pm10))return null;
        return new Snapshot(key,fetchedAt,aqi,pm25,pm10,ozone,no2,json);
    }

    static String category(double aqi){
        if(!ApiData.finite(aqi))return "未知";
        if(aqi<=20)return "优";
        if(aqi<=40)return "良";
        if(aqi<=60)return "轻度污染";
        if(aqi<=80)return "中度污染";
        if(aqi<=100)return "重度污染";
        return "严重污染";
    }

    static int color(double aqi){
        if(!ApiData.finite(aqi))return 0xff969eaa;
        if(aqi<=20)return 0xff22c55e;
        if(aqi<=40)return 0xff84cc16;
        if(aqi<=60)return 0xffeab308;
        if(aqi<=80)return 0xfff97316;
        if(aqi<=100)return 0xffef4444;
        return 0xffa855f7;
    }

    static String encodeCache(Snapshot s){
        if(s==null||s.raw==null)return null;
        try{return new JSONObject().put("key",s.key).put("at",s.fetchedAt).put("data",s.raw).toString();}
        catch(Exception e){return null;}
    }

    static Snapshot decodeCache(String json,String expectedKey){
        if(json==null||json.isEmpty()||expectedKey==null||expectedKey.isEmpty())return null;
        try{
            JSONObject o=new JSONObject(json);
            if(!expectedKey.equals(o.optString("key","")))return null;
            long at=o.optLong("at",0);if(at<=0)return null;
            return parse(o.optJSONObject("data"),expectedKey,at);
        }catch(Exception e){return null;}
    }

    static boolean shouldFetch(Snapshot current,String expectedKey,long now,long lastFailAt,boolean force){
        if(expectedKey==null||expectedKey.isEmpty())return false;
        if(force)return true;
        if(current!=null&&current.fresh(expectedKey,now))return false;
        if(lastFailAt>0&&now>=lastFailAt&&now-lastFailAt<RETRY_MS)return false;
        return true;
    }

    static String fmtUg(double v){
        return ApiData.finite(v)?(v>=100?String.format(Locale.US,"%.0f",v):String.format(Locale.US,"%.1f",v)):"—";
    }

    private static String coord(double v){
        String s=String.format(Locale.US,"%.4f",v);
        while(s.contains(".")&&(s.endsWith("0")||s.endsWith(".")))s=s.substring(0,s.length()-1);
        return s.equals("-0")?"0":s;
    }
}
