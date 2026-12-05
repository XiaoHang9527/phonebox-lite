package cn.duhang.phoneboxlite;

import org.json.JSONObject;

public final class AirQualityTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}

    public static void main(String[] args)throws Exception{
        PanelWeather.Config cfg=PanelWeather.Config.parse(new JSONObject(
            "{\"city\":\"西安\",\"lat\":34.258,\"lon\":108.929}"));
        String url=PanelAirQuality.url(cfg);
        check(WeatherClient.allowedUrl(url),"air quality URL allowed");
        check(url.startsWith("https://air-quality-api.open-meteo.com/v1/air-quality?"),"air host/path");
        check(!WeatherClient.allowedUrl("https://air-quality-api.open-meteo.com/v1/other?latitude=1"),"reject other path");

        JSONObject sample=new JSONObject(
            "{\"current\":{\"time\":\"2026-12-05T10:00\",\"european_aqi\":134,\"pm2_5\":225.8,\"pm10\":231.0,\"ozone\":21.0,\"nitrogen_dioxide\":54.6}}");
        long t0=1796436000000L;
        String key=PanelAirQuality.key(cfg);
        PanelAirQuality.Snapshot snap=PanelAirQuality.parse(sample,key,t0);
        check(snap!=null&&Math.round(snap.aqi)==134,"parsed aqi");
        check(snap.fresh(key,t0+10*60000L),"fresh within 30m");
        check(!snap.fresh(key,t0+PanelAirQuality.FRESH_MS),"stale after 30m");
        check("严重污染".equals(PanelAirQuality.category(134)),"severe category");
        check("优".equals(PanelAirQuality.category(15)),"good category");
        check("良".equals(PanelAirQuality.category(35)),"fair category");
        check("轻度污染".equals(PanelAirQuality.category(55)),"moderate category");
        check("中度污染".equals(PanelAirQuality.category(75)),"poor category");
        check("重度污染".equals(PanelAirQuality.category(95)),"very poor category");
        check(PanelAirQuality.color(15)==0xff22c55e,"green for good");
        check("226".equals(PanelAirQuality.fmtUg(225.8)),"fmt >=100 integer");
        check("21.0".equals(PanelAirQuality.fmtUg(21.0)),"fmt <100 1 decimal");

        String enc=PanelAirQuality.encodeCache(snap);
        PanelAirQuality.Snapshot dec=PanelAirQuality.decodeCache(enc,key);
        check(dec!=null&&Math.round(dec.pm25)==226,"cache roundtrip");
        check(PanelAirQuality.decodeCache(enc,"air:0,0")==null,"wrong key rejected");
        check(!PanelAirQuality.shouldFetch(snap,key,t0+1000L,0,false),"skip fresh");
        check(!PanelAirQuality.shouldFetch(null,key,t0+60000L,t0,false),"retry backoff");
        check(PanelAirQuality.shouldFetch(null,key,t0+PanelAirQuality.RETRY_MS,t0,false),"retry after backoff");

        // Privacy guard in PanelLayout
        PanelLayout noAir=PanelLayout.parse(new JSONObject(
            "{\"config\":{\"weather\":{\"lat\":34.258,\"lon\":108.929},\"pages\":[{\"id\":\"p\",\"widgets\":[{\"type\":\"clock\",\"x\":0,\"y\":0,\"w\":6,\"h\":4}]}]}}"));
        check(!noAir.needsAirQuality(),"no air widget => false");
        PanelLayout hasAir=PanelLayout.parse(new JSONObject(
            "{\"config\":{\"weather\":{\"lat\":34.258,\"lon\":108.929},\"display\":{\"artTint\":false,\"pixelShift\":true},\"pages\":[{\"id\":\"p\",\"widgets\":[{\"id\":\"a1\",\"type\":\"air\",\"x\":0,\"y\":0,\"w\":4,\"h\":3}]}]}}"));
        check(hasAir.needsAirQuality(),"air widget => true");
        check(!hasAir.artTint&&hasAir.pixelShift,"artTint & pixelShift parsed");
        check("a1".equals(hasAir.pages.get(0).widgets.get(0).id),"widget id preserved");

        System.out.println("AirQualityTest: "+passed+" assertions passed");
    }
}
