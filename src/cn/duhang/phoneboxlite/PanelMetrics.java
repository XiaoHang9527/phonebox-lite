package cn.duhang.phoneboxlite;

import org.json.*;
final class PanelMetrics {
    static JSONObject gpu(JSONObject state){
        JSONObject pc=ApiData.obj(state,"pc"),g=ApiData.obj(pc,"gpu");
        if(g.length()==0){JSONObject n=ApiData.arr(pc,"gpus").optJSONObject(0);if(n!=null)g=n;}return g;
    }
    static double sample(JSONObject state,String k){
        JSONObject p=ApiData.obj(state,"pc"),g=gpu(state);
        if(k.equals("gpu"))return ApiData.num(g,"util");
        if(k.equals("ram"))return ApiData.ratio(ApiData.num(p,"ramUsedGb"),ApiData.num(p,"ramTotalGb"));
        if(k.equals("swap"))return ApiData.ratio(ApiData.num(p,"swapUsedGb"),ApiData.num(p,"swapTotalGb"));
        if(k.equals("vram"))return ApiData.ratio(ApiData.num(g,"vramUsed"),ApiData.num(g,"vramTotal"));
        if(k.equals("net")||k.equals("down"))return ApiData.num(p,"netDownBps");if(k.equals("up"))return ApiData.num(p,"netUpBps");
        if(k.equals("ping"))return ApiData.num(ApiData.obj(state,"ping"),"ms");
        if(k.equals("cputemp"))return ApiData.num(p,"cpuTemp");if(k.equals("gputemp"))return ApiData.num(g,"temp");if(k.equals("hotspot"))return ApiData.num(g,"hotSpot");
        if(k.equals("cpupower"))return ApiData.num(p,"cpuPower");if(k.equals("gpupower"))return ApiData.num(g,"power");if(k.equals("gpuclock"))return ApiData.num(g,"clock");
        return k.equals("cpu")?ApiData.num(p,"cpu"):Double.NaN;
    }
    static String label(String k){
        if(k.equals("cpu"))return "CPU";if(k.equals("gpu"))return "GPU";if(k.equals("ram"))return "RAM";if(k.equals("swap"))return "Swap";if(k.equals("vram"))return "VRAM";
        if(k.equals("net")||k.equals("down"))return "下载";if(k.equals("up"))return "上传";if(k.equals("ping"))return "延迟";
        if(k.equals("cputemp"))return "CPU 温度";if(k.equals("gputemp"))return "GPU 温度";if(k.equals("hotspot"))return "GPU 热点";
        if(k.equals("cpupower"))return "CPU 功耗";if(k.equals("gpupower"))return "GPU 功耗";if(k.equals("gpuclock"))return "GPU 频率";return k;
    }
    static String format(String k,double n){
        if(k.equals("net")||k.equals("down")||k.equals("up"))return ApiData.rate(n);
        if(k.equals("ping"))return ApiData.ms(n);if(k.endsWith("temp")||k.equals("hotspot"))return ApiData.degree(n);
        if(k.endsWith("power"))return ApiData.finite(n)?Math.round(n)+" W":"—";
        if(k.equals("gpuclock"))return ApiData.finite(n)?Math.round(n)+" MHz":"—";return ApiData.pct(n);
    }
}
