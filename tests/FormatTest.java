package cn.duhang.phoneboxlite;
public final class FormatTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}
    public static void main(String[] args){
        check(PanelFormat.remaining(38)==62,"remaining");
        check(PanelFormat.remaining(110)==0,"clamp high");
        check(PanelFormat.remaining(-2)==100,"clamp low");
        check(Double.isNaN(PanelFormat.remaining(Double.NaN)),"unknown");
        check(PanelFormat.countdown(0,1000).equals("重置时间未知"),"missing time");
        check(PanelFormat.countdown(999,1000).equals("等待额度同步"),"past time");
        check(PanelFormat.countdown(2000,1000).equals("不足1分钟后重置"),"seconds");
        check(PanelFormat.countdown(3601000,1000).equals("1小时 0分钟后重置"),"hours");
        check(PanelFormat.countdown(90001000,1000).equals("1天 1小时后重置"),"days");
        check(AgentClient.isImageContentType("image/jpeg,image/jpe,image/jpg"),"Windows Agent JPEG aliases");
        check(AgentClient.isImageContentType("IMAGE/PNG; charset=binary"),"image MIME case and parameters");
        check(AgentClient.isImageContentType("image/webp"),"webp MIME");
        check(!AgentClient.isImageContentType("image/jpeg,text/html"),"mixed unsupported MIME rejected");
        check(!AgentClient.isImageContentType("image/jpeg,"),"empty alias rejected");
        check(!AgentClient.isImageContentType(null),"absent MIME rejected");
        System.out.println("FormatTest: "+passed+" assertions passed");
    }
}
