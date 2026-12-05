package cn.duhang.phoneboxlite;

import java.util.List;
import org.json.JSONObject;

public final class WeatherTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}

    public static void main(String[] args)throws Exception{
        // Config parsing & validation
        PanelWeather.Config cfg=PanelWeather.Config.parse(new JSONObject(
            "{\"city\":\"西安\",\"lat\":34.258,\"lon\":108.929,\"unit\":\"celsius\",\"model\":\"\"}"));
        check(cfg.configured,"valid config");
        check("西安".equals(cfg.city),"city");
        check(!cfg.fahrenheit,"celsius default");
        check("v3:34.258,108.929".equals(cfg.key()),"key without model: "+cfg.key());
        check(WeatherClient.allowedUrl(cfg.url()),"generated URL allowed");
        check(cfg.url().contains("latitude=34.258&longitude=108.929"),"url coords");
        check(!cfg.url().contains("&models="),"no model param when empty");

        // Model guard against injection
        PanelWeather.Config withModel=PanelWeather.Config.parse(new JSONObject(
            "{\"city\":\"Paris\",\"lat\":48.8566,\"lon\":2.3522,\"unit\":\"fahrenheit\",\"model\":\"meteofrance_seamless\"}"));
        check(withModel.fahrenheit,"fahrenheit");
        check("v3:48.8566,2.3522:meteofrance_seamless".equals(withModel.key()),"key with model");
        check(withModel.url().contains("&models=meteofrance_seamless"),"valid model appended");

        PanelWeather.Config badModel=PanelWeather.Config.parse(new JSONObject(
            "{\"city\":\"X\",\"lat\":10,\"lon\":20,\"model\":\"bad&evil=1\"}"));
        check(badModel.model.isEmpty(),"invalid model stripped");
        check(!badModel.url().contains("evil"),"no model injection");

        // Out-of-range coordinates rejected
        check(!PanelWeather.Config.parse(new JSONObject("{\"lat\":91,\"lon\":0}")).configured,"lat > 90");
        check(!PanelWeather.Config.parse(new JSONObject("{\"lat\":0,\"lon\":-181}")).configured,"lon < -180");
        check(!PanelWeather.Config.parse(null).configured,"null config");

        // URL allowlist
        check(!WeatherClient.allowedUrl("http://api.open-meteo.com/v1/forecast?latitude=1&longitude=1"),"reject http");
        check(!WeatherClient.allowedUrl("https://evil.example/v1/forecast?latitude=1&longitude=1"),"reject other host");
        check(!WeatherClient.allowedUrl("https://api.open-meteo.com:8443/v1/forecast?latitude=1&longitude=1"),"reject custom port");
        check(!WeatherClient.allowedUrl("https://api.open-meteo.com/v1/search?name=x"),"reject other path");
        check(WeatherClient.sslSocketFactory()!=null,"composite ISRG TLS 1.2 factory initializes");

        // Unit conversion & WMO mapping
        check(PanelWeather.convertTemp(0,false)==0,"0C");
        check(PanelWeather.convertTemp(0,true)==32,"0C -> 32F");
        check(PanelWeather.convertTemp(20.4,false)==20,"round C");
        check(PanelWeather.convertTemp(20,true)==68,"20C -> 68F");
        check("晴".equals(PanelWeather.description(0)),"clear");
        check("阴".equals(PanelWeather.description(3)),"overcast");
        check("雷阵雨".equals(PanelWeather.description(95)),"storm");
        check("未知".equals(PanelWeather.description(999)),"unknown wmo");
        check(PanelWeather.iconType(0,true)==PanelWeather.ICON_SUN,"day sun");
        check(PanelWeather.iconType(0,false)==PanelWeather.ICON_MOON,"night moon");
        check(PanelWeather.iconType(2,false)==PanelWeather.ICON_PARTLY_MOON,"night partly cloudy");
        check(PanelWeather.iconType(63,true)==PanelWeather.ICON_RAIN,"rain icon");
        check(PanelWeather.iconType(73,true)==PanelWeather.ICON_SNOW,"snow icon");
        check(PanelWeather.iconType(95,true)==PanelWeather.ICON_STORM,"storm icon");

        // Parse Open-Meteo response
        JSONObject sample=new JSONObject(
            "{\"current\":{\"time\":\"2026-12-05T10:00\",\"temperature_2m\":8.9,\"apparent_temperature\":6.9,\"relative_humidity_2m\":73,\"weather_code\":3,\"is_day\":1},"
            +"\"hourly\":{\"time\":[\"2026-12-05T09:00\",\"2026-12-05T10:00\",\"2026-12-05T11:00\",\"2026-12-05T12:00\",\"2026-12-05T13:00\",\"2026-12-05T14:00\"],"
            +"\"temperature_2m\":[7.5,8.9,10.2,11.6,12.8,13.4],\"weather_code\":[3,3,2,1,0,0],\"precipitation_probability\":[10,15,25,40,5,0],\"is_day\":[1,1,1,1,1,1]},"
            +"\"daily\":{\"time\":[\"2026-12-05\",\"2026-12-06\",\"2026-12-07\",\"2026-12-08\"],"
            +"\"temperature_2m_max\":[15.3,12.1,9.4,null],\"temperature_2m_min\":[4.6,2.2,-1.0,null],\"weather_code\":[45,3,61,0],\"precipitation_probability_max\":[0,20,65,0],\"uv_index_max\":[3.1,2.5,1.2,0]}}");
        long t0=1796436000000L;
        PanelWeather.Snapshot snap=PanelWeather.parseForecast(sample,cfg.key(),t0);
        check(snap!=null,"snapshot parsed");
        check(snap.fresh(cfg.key(),t0+60000L),"fresh within 14m");
        check(!snap.fresh(cfg.key(),t0+PanelWeather.FRESH_MS),"stale after 14m");
        check(!snap.fresh("v3:0,0",t0+1000L),"different location not fresh");
        check("阴 · 西安".equals(PanelWeather.summaryLine(snap,cfg)),"summary line");
        check("↑15° ↓5° · 体感 7°".equals(PanelWeather.rangeLine(snap,cfg,false)),"range without humidity: "+PanelWeather.rangeLine(snap,cfg,false));
        check("↑15° ↓5° · 体感 7° · 湿度 73%".equals(PanelWeather.rangeLine(snap,cfg,true)),"range with humidity");

        // Daily slice stops cleanly before null day
        List<PanelWeather.DayPoint> daily=PanelWeather.sliceDaily(snap,7);
        check(daily.size()==3,"daily stops before null day");
        check("今天".equals(daily.get(0).label),"day 0 label");
        check("明天".equals(daily.get(1).label),"day 1 label");
        check("周一".equals(daily.get(2).label),"day 2 weekday label: "+daily.get(2).label);

        // Hourly slice starts at current hour ("10:00") and steps by 2 when maxCount < 10
        List<PanelWeather.HourPoint> hourly=PanelWeather.sliceHourly(snap,6);
        check(hourly.size()==3,"hourly slice count with step 2");
        check("现在".equals(hourly.get(0).label)&&Math.round(hourly.get(0).tempC)==9,"first hour is Now at 10:00");
        check("12时".equals(hourly.get(1).label)&&Math.round(hourly.get(1).rainProb)==40,"second hour +2h at 12:00");

        // Cache roundtrip & retry backoff
        String enc=PanelWeather.encodeCache(snap);
        check(enc!=null,"encoded cache");
        PanelWeather.Snapshot dec=PanelWeather.decodeCache(enc,cfg.key());
        check(dec!=null&&Math.round(dec.tempC)==9,"decoded cache matches");
        check(PanelWeather.decodeCache(enc,"v3:1,2")==null,"wrong key rejected");
        check(!PanelWeather.shouldFetch(snap,cfg.key(),t0+1000L,0,false),"skip when fresh");
        check(PanelWeather.shouldFetch(snap,cfg.key(),t0+1000L,0,true),"force overrides fresh");
        check(!PanelWeather.shouldFetch(null,cfg.key(),t0+60000L,t0,false),"respect 2m retry backoff");
        check(PanelWeather.shouldFetch(null,cfg.key(),t0+PanelWeather.RETRY_MS,t0,false),"retry after 2m");

        // Privacy guard in PanelLayout: no weather widget => needsWeather() is false
        PanelLayout noWx=PanelLayout.parse(new JSONObject(
            "{\"config\":{\"weather\":{\"city\":\"西安\",\"lat\":34.258,\"lon\":108.929},\"pages\":[{\"id\":\"p\",\"widgets\":[{\"type\":\"clock\",\"x\":0,\"y\":0,\"w\":6,\"h\":4,\"options\":{\"weather\":false}}]}]}}"));
        check(noWx.weather.configured,"layout weather parsed");
        check(!noWx.needsWeather(),"clock with weather:false must not fetch weather");

        PanelLayout withClockWx=PanelLayout.parse(new JSONObject(
            "{\"config\":{\"weather\":{\"city\":\"西安\",\"lat\":34.258,\"lon\":108.929},\"pages\":[{\"id\":\"p\",\"widgets\":[{\"type\":\"clock\",\"x\":0,\"y\":0,\"w\":6,\"h\":4,\"options\":{\"weather\":true}}]}]}}"));
        check(withClockWx.needsWeather(),"clock with weather:true needs weather");

        PanelLayout withForecast=PanelLayout.parse(new JSONObject(
            "{\"config\":{\"weather\":{\"city\":\"西安\",\"lat\":34.258,\"lon\":108.929},\"pages\":[{\"id\":\"p\",\"widgets\":[{\"type\":\"forecast\",\"x\":0,\"y\":0,\"w\":4,\"h\":4}]}]}}"));
        check(withForecast.needsWeather(),"forecast needs weather");

        System.out.println("WeatherTest: "+passed+" assertions passed");
    }
}
