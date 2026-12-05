package cn.duhang.phoneboxlite;

import org.json.*;

public final class SkyTest {
    private static int checks;
    private static void eq(Object a,Object b,String m){if(a==null?b!=null:!a.equals(b))throw new AssertionError(m+": "+a+" != "+b);checks++;}
    private static void ok(boolean c,String m){if(!c)throw new AssertionError(m);checks++;}

    public static void main(String[] args) throws Exception {
        // Known New Moon epoch (2000-01-06 18:14 UTC)
        PanelSky.MoonInfo nm=PanelSky.moonPhase(PanelSky.REF_NEW_MOON_MS);
        eq(nm.name,"新月","new moon epoch name");
        ok(nm.litPercent()<=1,"new moon lit <= 1%");
        ok(nm.waxing,"new moon starts waxing");
        ok(nm.nextEvent.contains("满月"),"next event is full moon");

        // Half synodic month -> Full Moon
        long fullMs=PanelSky.REF_NEW_MOON_MS+(long)(PanelSky.SYNODIC_DAYS/2.0*86400000.0);
        PanelSky.MoonInfo fm=PanelSky.moonPhase(fullMs);
        eq(fm.name,"满月","full moon name");
        ok(fm.litPercent()>=99,"full moon lit >= 99%");
        ok(fm.gibbous,"full moon is gibbous");

        // Quarter moon (~7.38 days -> First Quarter)
        long fqMs=PanelSky.REF_NEW_MOON_MS+(long)(PanelSky.SYNODIC_DAYS/4.0*86400000.0);
        PanelSky.MoonInfo fq=PanelSky.moonPhase(fqMs);
        eq(fq.name,"上弦月","first quarter name");
        ok(fq.litPercent()>=45&&fq.litPercent()<=55,"first quarter ~50% lit");

        // Sun daylight computation: sunrise 07:00, sunset 17:00 (10 hours)
        long rise=PanelSky.parseLocalIso("2026-12-05T07:00");
        long noon=PanelSky.parseLocalIso("2026-12-05T12:00");
        long before=PanelSky.parseLocalIso("2026-12-05T06:00");
        long after=PanelSky.parseLocalIso("2026-12-05T19:00");
        ok(rise>0&&noon>rise,"valid local ISO timestamps");

        PanelSky.SunInfo sMid=PanelSky.computeSun("2026-12-05T07:00","2026-12-05T17:00",3.2,noon);
        ok(sMid.valid&&sMid.isDaylight,"midday is daylight");
        eq(sMid.sunriseText,"07:00","sunrise text");
        eq(sMid.sunsetText,"17:00","sunset text");
        ok(Math.abs(sMid.progress-0.5)<0.01,"midday progress ~0.5");
        eq(sMid.daylightLeftText,"日落还剩 5小时","daylight left 5h");
        eq(sMid.totalDaylightText,"日照 10小时","total daylight 10h");

        PanelSky.SunInfo sPre=PanelSky.computeSun("2026-12-05T07:00","2026-12-05T17:00",3.2,before);
        ok(sPre.valid&&!sPre.isDaylight,"before sunrise not daylight");
        eq(sPre.progress,0.0,"before sunrise progress 0");
        eq(sPre.daylightLeftText,"距日出 1小时","1h until sunrise");

        PanelSky.SunInfo sPost=PanelSky.computeSun("2026-12-05T07:00","2026-12-05T17:00",3.2,after);
        ok(sPost.valid&&!sPost.isDaylight,"after sunset not daylight");
        eq(sPost.progress,1.0,"after sunset progress 1");
        eq(sPost.daylightLeftText,"已日落","after sunset label");

        PanelSky.SunInfo sBad=PanelSky.computeSun("invalid","",Double.NaN,noon);
        ok(!sBad.valid,"invalid sunrise/sunset returns valid=false");

        // UV & minute formatting
        eq(PanelSky.uvLabel(1.4),"UV 1 弱","uv weak");
        eq(PanelSky.uvLabel(5.0),"UV 5 中","uv moderate");
        eq(PanelSky.uvLabel(8.2),"UV 8 很强","uv very high");
        eq(PanelSky.uvLabel(Double.NaN),"","uv NaN empty");
        eq(PanelSky.formatMinutes(75),"1小时15分","75m formatting");
        eq(PanelSky.formatMinutes(45),"45分钟","45m formatting");

        // Weather snapshot exposes todaySunrise/todaySunset/todayUvMax + PanelLayout.widgetNeedsWeather for sun
        JSONObject raw=new JSONObject()
            .put("current",new JSONObject().put("temperature_2m",12.0).put("weather_code",0).put("is_day",1).put("time","2026-12-05T12:00"))
            .put("daily",new JSONObject()
                .put("time",new JSONArray().put("2026-12-05"))
                .put("temperature_2m_max",new JSONArray().put(15.0))
                .put("temperature_2m_min",new JSONArray().put(5.0))
                .put("weather_code",new JSONArray().put(0))
                .put("uv_index_max",new JSONArray().put(4.0))
                .put("sunrise",new JSONArray().put("2026-12-05T07:24"))
                .put("sunset",new JSONArray().put("2026-12-05T17:38")));
        PanelWeather.Snapshot snap=PanelWeather.parseForecast(raw,"k",1000L);
        ok(snap!=null,"weather snapshot parsed");
        eq(snap.todaySunrise(),"2026-12-05T07:24","todaySunrise");
        eq(snap.todaySunset(),"2026-12-05T17:38","todaySunset");
        eq(snap.todayUvMax(),4.0,"todayUvMax");

        JSONObject cfg=new JSONObject()
            .put("config",new JSONObject()
                .put("weather",new JSONObject().put("lat",34.26).put("lon",108.94).put("city","西安"))
                .put("pages",new JSONArray().put(new JSONObject().put("id","sky").put("title","Sky").put("enabled",true)
                    .put("widgets",new JSONArray().put(new JSONObject().put("id","w1").put("type","sun"))))));
        PanelLayout layout=PanelLayout.parse(cfg);
        ok(layout.needsWeather(),"sun widget triggers weather fetch");

        JSONObject cfgMoon=new JSONObject()
            .put("config",new JSONObject()
                .put("weather",new JSONObject().put("lat",34.26).put("lon",108.94).put("city","西安"))
                .put("pages",new JSONArray().put(new JSONObject().put("id","sky").put("title","Sky").put("enabled",true)
                    .put("widgets",new JSONArray().put(new JSONObject().put("id","w1").put("type","moon"))))));
        PanelLayout moonLayout=PanelLayout.parse(cfgMoon);
        ok(!moonLayout.needsWeather(),"moon widget does not require network weather fetch");

        java.util.TimeZone china=java.util.TimeZone.getTimeZone("Asia/Shanghai"),london=java.util.TimeZone.getTimeZone("Europe/London");
        long localNoon=PanelSky.parseLocalIso("2026-07-05T12:00",london);
        ok(PanelSky.parseLocalIso("2026-07-05T12:00",china)!=localNoon,"different city zones differ");
        ok(PanelSky.parseLocalIso("2026-07-05T12:00",java.util.TimeZone.getTimeZone("UTC"))-localNoon==3600000L,"London daylight saving");
        ok(PanelSky.parseLocalIso("2026-12-05T12:00",london)==PanelSky.parseLocalIso("2026-12-05T12:00",java.util.TimeZone.getTimeZone("UTC")),"London winter UTC");
        ok(PanelSky.weatherZone("not-a-timezone",null)==null,"unknown zone never uses phone zone");
        ok(PanelSky.weatherZone("not-a-timezone",28800).getRawOffset()==28800000,"server offset fallback");
        ok(PanelSky.weatherZone("not-a-timezone",999999)==null,"bad offset rejected");
        PanelSky.SunInfo cross=PanelSky.computeSun("2026-07-05T07:00","2026-07-05T17:00",4,localNoon,london);
        ok(cross.valid&&cross.isDaylight&&Math.abs(cross.progress-.5)<.01,"cross-zone sunset progress");
        raw.put("timezone","Europe/London");PanelWeather.Snapshot remote=PanelWeather.parseForecast(raw,"k",1000L);
        long mid=PanelSky.parseLocalIso("2026-12-05T12:00",london);
        ok(remote.solarAt(mid).valid&&remote.solarAt(mid).isDaylight,"snapshot uses weather timezone");
        ok(remote.solarAt(mid)==remote.solarAt(mid+1000),"solar minute cache reuses result");
        ok(!remote.solarAt(mid+86400000L).valid,"no previous-day data after rollover");
        PanelSky.MoonCache mc=new PanelSky.MoonCache();ok(mc.at(mid)==mc.at(mid+1000),"moon minute cache");
        ok(mc.at(mid)!=mc.at(mid+60000),"moon minute refresh");
        System.out.println("SkyTest: "+checks+" assertions passed");
    }
}
