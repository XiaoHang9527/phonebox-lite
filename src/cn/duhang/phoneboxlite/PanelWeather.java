package cn.duhang.phoneboxlite;

import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

/** Open-Meteo forecast model, WMO code mapping, and formatting. Pure Java, no WebView. */
final class PanelWeather {
    static final long FRESH_MS=14*60*1000L;
    static final long RETRY_MS=2*60*1000L;

    static final int ICON_SUN=0, ICON_MOON=1, ICON_PARTLY_SUN=2, ICON_PARTLY_MOON=3,
        ICON_CLOUD=4, ICON_FOG=5, ICON_RAIN=6, ICON_SNOW=7, ICON_STORM=8, ICON_UNKNOWN=9;

    static final class Config {
        final String city, model;
        final double lat, lon;
        final boolean fahrenheit, configured;
        Config(String city,double lat,double lon,boolean fahrenheit,String model,boolean configured){
            this.city=city==null?"":city.trim();
            this.lat=lat;this.lon=lon;this.fahrenheit=fahrenheit;
            this.model=validModel(model)?model:"";
            this.configured=configured&&validCoord(lat,lon);
        }
        static Config parse(JSONObject weatherObj){
            if(weatherObj==null)return new Config("",Double.NaN,Double.NaN,false,"",false);
            double lat=ApiData.num(weatherObj,"lat"), lon=ApiData.num(weatherObj,"lon");
            String city=PanelLayout.label(weatherObj,"city","");
            boolean f="fahrenheit".equalsIgnoreCase(weatherObj.optString("unit",""));
            String m=weatherObj.optString("model","");
            return new Config(city,lat,lon,f,m,validCoord(lat,lon));
        }
        String key(){
            if(!configured)return "";
            String base="v3:"+coord(lat)+","+coord(lon);
            return model.isEmpty()?base:base+":"+model;
        }
        String url(){
            if(!configured)return null;
            return "https://api.open-meteo.com/v1/forecast?latitude="+coord(lat)+"&longitude="+coord(lon)
                +"&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,is_day"
                +"&hourly=temperature_2m,weather_code,precipitation_probability,is_day"
                +"&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,uv_index_max"
                +"&timezone=auto&forecast_days=7"
                +(model.isEmpty()?"":"&models="+model);
        }
        private static String coord(double v){
            String s=String.format(Locale.US,"%.4f",v);
            while(s.contains(".")&&(s.endsWith("0")||s.endsWith(".")))s=s.substring(0,s.length()-1);
            return s.equals("-0")?"0":s;
        }
    }

    static final class HourPoint {
        final String time, label;
        final double tempC, rainProb;
        final int code;
        final boolean isDay;
        HourPoint(String time,String label,double tempC,int code,double rainProb,boolean isDay){
            this.time=time;this.label=label;this.tempC=tempC;this.code=code;this.rainProb=rainProb;this.isDay=isDay;
        }
    }

    static final class DayPoint {
        final String date, label, sunrise, sunset;
        final double maxC, minC, rainProb, uvMax;
        final int code;
        DayPoint(String date,String label,double maxC,double minC,int code,double rainProb,double uvMax){
            this(date,label,maxC,minC,code,rainProb,uvMax,"","");
        }
        DayPoint(String date,String label,double maxC,double minC,int code,double rainProb,double uvMax,String sunrise,String sunset){
            this.date=date;this.label=label;this.maxC=maxC;this.minC=minC;this.code=code;this.rainProb=rainProb;this.uvMax=uvMax;
            this.sunrise=sunrise==null?"":sunrise;this.sunset=sunset==null?"":sunset;
        }
    }

    static final class Snapshot {
        final String key, currentTime;
        final long fetchedAt;
        final double tempC, apparentC, humidity;
        final int code;
        final boolean isDay;
        final List<HourPoint> hourly;
        final List<DayPoint> daily;
        final JSONObject raw;
        private final PanelSky.SolarCache solar;
        Snapshot(String key,long fetchedAt,String currentTime,double tempC,double apparentC,double humidity,
                 int code,boolean isDay,List<HourPoint> hourly,List<DayPoint> daily,JSONObject raw){
            this.key=key;this.fetchedAt=fetchedAt;this.currentTime=currentTime;
            this.tempC=tempC;this.apparentC=apparentC;this.humidity=humidity;
            this.code=code;this.isDay=isDay;this.hourly=hourly;this.daily=daily;this.raw=raw;
            Integer offset=raw!=null&&!raw.isNull("utc_offset_seconds")&&raw.has("utc_offset_seconds")?raw.optInt("utc_offset_seconds",Integer.MAX_VALUE):null;
            solar=new PanelSky.SolarCache(daily,PanelSky.weatherZone(raw==null?null:raw.optString("timezone",""),offset));
        }
        boolean fresh(String expectedKey,long now){
            return expectedKey!=null&&!expectedKey.isEmpty()&&expectedKey.equals(key)&&now>=fetchedAt&&now-fetchedAt<FRESH_MS;
        }
        double todayHigh(){return daily.isEmpty()?Double.NaN:daily.get(0).maxC;}
        double todayLow(){return daily.isEmpty()?Double.NaN:daily.get(0).minC;}
        PanelSky.SunInfo solarAt(long now){return solar.at(now);}
        String todaySunrise(){return daily.isEmpty()?"":daily.get(0).sunrise;}
        String todaySunset(){return daily.isEmpty()?"":daily.get(0).sunset;}
        double todayUvMax(){return daily.isEmpty()?Double.NaN:daily.get(0).uvMax;}
    }

    static boolean validCoord(double lat,double lon){
        return ApiData.finite(lat)&&ApiData.finite(lon)&&lat>=-90.0&&lat<=90.0&&lon>=-180.0&&lon<=180.0;
    }
    static boolean validModel(String m){
        return m!=null&&m.matches("[a-z0-9_]{1,40}");
    }
    static long convertTemp(double c,boolean fahrenheit){
        return Math.round(fahrenheit?c*9.0/5.0+32.0:c);
    }
    static String tempText(double c,boolean fahrenheit){
        return ApiData.finite(c)?convertTemp(c,fahrenheit)+"°":"--°";
    }
    static String description(int code){
        switch(code){
            case 0:return "晴";
            case 1:return "大部晴朗";
            case 2:return "多云";
            case 3:return "阴";
            case 45:return "雾";
            case 48:return "冻雾";
            case 51:return "小毛毛雨";
            case 53:return "毛毛雨";
            case 55:return "浓毛毛雨";
            case 56:case 57:return "冻毛毛雨";
            case 61:return "小雨";
            case 63:return "中雨";
            case 65:return "大雨";
            case 66:case 67:return "冻雨";
            case 71:return "小雪";
            case 73:return "中雪";
            case 75:return "大雪";
            case 77:return "米雪";
            case 80:return "小阵雨";
            case 81:return "阵雨";
            case 82:return "强阵雨";
            case 85:return "小阵雪";
            case 86:return "强阵雪";
            case 95:return "雷阵雨";
            case 96:return "雷阵雨伴冰雹";
            case 99:return "强冰雹雷暴";
            default:return "未知";
        }
    }
    static int iconType(int code,boolean isDay){
        if(code==0)return isDay?ICON_SUN:ICON_MOON;
        if(code==1||code==2)return isDay?ICON_PARTLY_SUN:ICON_PARTLY_MOON;
        if(code==3)return ICON_CLOUD;
        if(code==45||code==48)return ICON_FOG;
        if((code>=51&&code<=67)||(code>=80&&code<=82))return ICON_RAIN;
        if((code>=71&&code<=77)||code==85||code==86)return ICON_SNOW;
        if(code==95||code==96||code==99)return ICON_STORM;
        return ICON_UNKNOWN;
    }
    static Snapshot parseForecast(JSONObject json,String key,long fetchedAt){
        if(json==null)return null;
        JSONObject cur=json.optJSONObject("current");
        if(cur==null)return null;
        double temp=ApiData.num(cur,"temperature_2m");
        if(!ApiData.finite(temp))return null;
        double app=ApiData.num(cur,"apparent_temperature");
        double rh=ApiData.num(cur,"relative_humidity_2m");
        int code=cur.optInt("weather_code",-1);
        boolean isDay=cur.optInt("is_day",1)!=0;
        String curTime=cur.optString("time","");

        List<HourPoint> hours=new ArrayList<HourPoint>();
        JSONObject h=json.optJSONObject("hourly");
        if(h!=null){
            JSONArray times=h.optJSONArray("time"), temps=h.optJSONArray("temperature_2m"),
                codes=h.optJSONArray("weather_code"), rain=h.optJSONArray("precipitation_probability"),
                days=h.optJSONArray("is_day");
            if(times!=null&&temps!=null){
                int len=Math.min(times.length(),temps.length());
                for(int i=0;i<len&&i<168;i++){
                    double tc=optDouble(temps,i);
                    if(!ApiData.finite(tc))continue;
                    String ts=times.optString(i,"");
                    int c=codes!=null?codes.optInt(i,-1):-1;
                    double rp=rain!=null?optDouble(rain,i):Double.NaN;
                    boolean d=days==null||days.optInt(i,1)!=0;
                    String lbl=ts.length()>=13?ts.substring(11,13)+"时":ts;
                    hours.add(new HourPoint(ts,lbl,tc,c,rp,d));
                }
            }
        }

        List<DayPoint> days=new ArrayList<DayPoint>();
        JSONObject d=json.optJSONObject("daily");
        if(d!=null){
            JSONArray times=d.optJSONArray("time"), maxs=d.optJSONArray("temperature_2m_max"),
                mins=d.optJSONArray("temperature_2m_min"), codes=d.optJSONArray("weather_code"),
                rain=d.optJSONArray("precipitation_probability_max"), uv=d.optJSONArray("uv_index_max"),
                rises=d.optJSONArray("sunrise"), sets=d.optJSONArray("sunset");
            if(times!=null&&maxs!=null&&mins!=null){
                int len=Math.min(times.length(),Math.min(maxs.length(),mins.length()));
                for(int i=0;i<len&&i<10;i++){
                    double hi=optDouble(maxs,i), lo=optDouble(mins,i);
                    if(!ApiData.finite(hi)||!ApiData.finite(lo))break;
                    String ds=times.optString(i,"");
                    int c=codes!=null?codes.optInt(i,-1):-1;
                    double rp=rain!=null?optDouble(rain,i):Double.NaN;
                    double u=uv!=null?optDouble(uv,i):Double.NaN;
                    String sr=rises!=null?rises.optString(i,""):"";
                    String ss=sets!=null?sets.optString(i,""):"";
                    days.add(new DayPoint(ds,dayLabel(ds,i),hi,lo,c,rp,u,sr,ss));
                }
            }
        }
        return new Snapshot(key,fetchedAt,curTime,temp,app,rh,code,isDay,
            Collections.unmodifiableList(hours),Collections.unmodifiableList(days),json);
    }

    static List<HourPoint> sliceHourly(Snapshot s,int maxCount){
        List<HourPoint> out=new ArrayList<HourPoint>();
        if(s==null||s.hourly.isEmpty()||maxCount<=0)return out;
        int start=0;
        if(s.currentTime!=null&&s.currentTime.length()>=13){
            String target=s.currentTime.substring(0,13)+":00";
            for(int i=0;i<s.hourly.size();i++)if(target.equals(s.hourly.get(i).time)){start=i;break;}
        }
        int step=maxCount>=10?1:2;
        for(int k=0;k<maxCount;k++){
            int idx=start+k*step;
            if(idx>=s.hourly.size())break;
            HourPoint hp=s.hourly.get(idx);
            out.add(k==0?new HourPoint(hp.time,"现在",hp.tempC,hp.code,hp.rainProb,hp.isDay):hp);
        }
        return out;
    }

    static List<DayPoint> sliceDaily(Snapshot s,int maxCount){
        List<DayPoint> out=new ArrayList<DayPoint>();
        if(s==null||s.daily.isEmpty()||maxCount<=0)return out;
        int n=Math.min(maxCount,s.daily.size());
        for(int i=0;i<n;i++)out.add(s.daily.get(i));
        return out;
    }

    static String summaryLine(Snapshot s,Config cfg){
        if(s==null)return "";
        String desc=description(s.code);
        return cfg!=null&&!cfg.city.isEmpty()?desc+" · "+cfg.city:desc;
    }

    static String rangeLine(Snapshot s,Config cfg,boolean showHumidity){
        if(s==null)return "";
        boolean f=cfg!=null&&cfg.fahrenheit;
        StringBuilder b=new StringBuilder();
        double hi=s.todayHigh(), lo=s.todayLow();
        if(ApiData.finite(hi)&&ApiData.finite(lo))b.append("↑").append(tempText(hi,f)).append(" ↓").append(tempText(lo,f));
        if(ApiData.finite(s.apparentC)){
            if(b.length()>0)b.append(" · ");
            b.append("体感 ").append(tempText(s.apparentC,f));
        }
        if(showHumidity&&ApiData.finite(s.humidity)){
            if(b.length()>0)b.append(" · ");
            b.append("湿度 ").append(Math.round(s.humidity)).append("%");
        }
        return b.toString();
    }

    static String encodeCache(Snapshot s){
        if(s==null||s.raw==null)return null;
        try{
            return new JSONObject().put("key",s.key).put("at",s.fetchedAt).put("data",s.raw).toString();
        }catch(Exception e){return null;}
    }

    static Snapshot decodeCache(String json,String expectedKey){
        if(json==null||json.isEmpty()||expectedKey==null||expectedKey.isEmpty())return null;
        try{
            JSONObject o=new JSONObject(json);
            if(!expectedKey.equals(o.optString("key","")))return null;
            long at=o.optLong("at",0);if(at<=0)return null;
            return parseForecast(o.optJSONObject("data"),expectedKey,at);
        }catch(Exception e){return null;}
    }

    static boolean shouldFetch(Snapshot current,String expectedKey,long now,long lastFailAt,boolean force){
        if(expectedKey==null||expectedKey.isEmpty())return false;
        if(force)return true;
        if(current!=null&&current.fresh(expectedKey,now))return false;
        if(lastFailAt>0&&now>=lastFailAt&&now-lastFailAt<RETRY_MS)return false;
        return true;
    }

    private static double optDouble(JSONArray a,int i){
        if(a==null||i<0||i>=a.length()||a.isNull(i))return Double.NaN;
        Object v=a.opt(i);
        if(!(v instanceof Number))return Double.NaN;
        double d=((Number)v).doubleValue();
        return ApiData.finite(d)?d:Double.NaN;
    }

    static String dayLabel(String dateStr,int index){
        if(index==0)return "今天";
        if(index==1)return "明天";
        if(dateStr==null||!dateStr.matches("\\d{4}-\\d{2}-\\d{2}"))return dateStr==null?"":dateStr;
        try{
            SimpleDateFormat fmt=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
            fmt.setLenient(false);
            Date d=fmt.parse(dateStr);
            Calendar cal=Calendar.getInstance();cal.setTime(d);
            String[] names={"","周日","周一","周二","周三","周四","周五","周六"};
            int dow=cal.get(Calendar.DAY_OF_WEEK);
            return dow>=1&&dow<=7?names[dow]:dateStr.substring(5);
        }catch(Exception e){return dateStr.length()>=10?dateStr.substring(5):dateStr;}
    }
}
