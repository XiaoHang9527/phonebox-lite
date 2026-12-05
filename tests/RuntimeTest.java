package cn.duhang.phoneboxlite;
import java.util.Arrays;
import java.util.List;
public final class RuntimeTest {
    static int passed;
    static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);passed++;}
    public static void main(String[] args){
        check(PanelRuntime.pollInterval(true,7)==2000,"online");
        check(PanelRuntime.pollInterval(false,0)==2000,"first retry");
        check(PanelRuntime.pollInterval(false,1)==4000,"backoff");
        check(PanelRuntime.pollInterval(false,2)==8000,"backoff");
        check(PanelRuntime.pollInterval(false,30)==30000,"bounded");
        check(PanelRuntime.idleDue(90000,0,0,90,false,false),"idle home");
        check(!PanelRuntime.idleDue(89999,0,0,90,false,false),"too soon");
        check(!PanelRuntime.idleDue(999999,0,0,90,true,false),"already home");
        check(!PanelRuntime.idleDue(999999,0,0,90,false,true),"rotation priority");
        check(!PanelRuntime.idleDue(999999,0,0,0,false,false),"idle disabled");
        check(!PanelRuntime.idleDue(99999,50000,0,90,false,false),"touch resets idle");
        List<String> ids=Arrays.asList("home","ai","system");
        check("ai".equals(PanelRuntime.nextPage(ids,"home",6000,0,0,5,0,0)),"next page");
        check("home".equals(PanelRuntime.nextPage(ids,"system",6000,0,0,5,0,0)),"wrap");
        check("home".equals(PanelRuntime.nextPage(ids,"deck",6000,0,0,5,0,0)),"not selected");
        check(PanelRuntime.nextPage(ids,"home",4999,0,0,5,0,0)==null,"interval");
        check(PanelRuntime.nextPage(ids,"home",6000,0,0,5,15,0)==null,"minimum dwell");
        check(PanelRuntime.nextPage(ids,"home",6000,5500,0,5,0,2)==null,"touch guard");
        check(PanelRuntime.nextPage(Arrays.asList("home"),"home",99999,0,0,5,0,0)==null,"one page");
        check(!PanelRuntime.dimDue(59999,0,1),"dim wait");
        check(PanelRuntime.dimDue(60000,0,1),"dim threshold");
        check(!PanelRuntime.dimDue(999999,0,0),"disabled");
        check(PanelRuntime.night(true,30,"22:00","07:00"),"cross midnight");
        check(PanelRuntime.night(true,23*60,"22:00","07:00"),"before midnight");
        check(!PanelRuntime.night(true,12*60,"22:00","07:00"),"day");
        check(PanelRuntime.night(true,300,"00:30","07:30"),"same day");
        check(!PanelRuntime.night(true,450,"00:30","07:30"),"end exclusive");
        check(!PanelRuntime.night(false,30,"22:00","07:00"),"night disabled");
        check(!PanelRuntime.night(true,30,"99:99","07:00"),"bad time");
        check(!PanelRuntime.night(true,30,"00:00","00:00"),"equal time");
        check(PanelRuntime.bootEligible(true,"paired"),"opted in");
        check(!PanelRuntime.bootEligible(false,"paired"),"opted out");
        check(!PanelRuntime.bootEligible(true,null),"unpaired");
        System.out.println("RuntimeTest: "+passed+" assertions passed");
    }
}
