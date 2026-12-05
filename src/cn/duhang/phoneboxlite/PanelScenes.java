package cn.duhang.phoneboxlite;
import java.util.*;
/** Local scene selection and sequential execution policy. Never accepts arbitrary routes. */
final class PanelScenes {
    static final int MAX_STEPS=5;
    static final Set<String> LAUNCH_IDS=Collections.unmodifiableSet(new HashSet<String>(Arrays.asList("terminal","explorer","vscode","browser","spotify","calc","settings","snip","taskmgr")));
    static final String[] KINDS={"home","ai","media","system","deck"};
    static String title(String k){if("home".equals(k))return "主页";if("ai".equals(k))return "AI 开发";if("media".equals(k))return "影音控制";if("system".equals(k))return "系统监控";return "快捷操作";}
    static int score(String kind,String id,List<String> types){
        if("home".equals(kind))return "home".equals(id)?100:0;
        int n=0;
        for(String t:types){
            if("ai".equals(kind)&&(PanelDiagnostics.aiWidget(t)))n+=20;
            if("media".equals(kind)&&"media".equals(t))n+=25;
            if("system".equals(kind)){if("stat".equals(t)||"chart".equals(t)||"meters".equals(t)||"gauge".equals(t)||"gpu".equals(t))n+=5;if("processes".equals(t)||"topprocs".equals(t))n+=8;}
            if("deck".equals(kind)&&("shortcuts".equals(t)||"button".equals(t)))n+=20;
        }
        if(kind.equals(id)&&n>0)n+=100;
        return n;
    }
    static boolean eligible(String id,boolean toggle,boolean hold,boolean cycle){return LAUNCH_IDS.contains(id)&&!toggle&&!hold&&!cycle;}
    static boolean validPlan(List<String> ids){
        if(ids==null||ids.isEmpty()||ids.size()>MAX_STEPS)return false;
        Set<String> seen=new HashSet<String>();for(String id:ids)if(!LAUNCH_IDS.contains(id)||!seen.add(id))return false;return true;
    }
    static int acknowledgement(boolean hasOk,boolean ok,boolean knownEmpty){return hasOk?(ok?1:0):knownEmpty?1:-1;}
    interface Executor {
        boolean cancelled();
        boolean validate(String id)throws Exception;
        boolean send(String id)throws Exception;
        void report(String id,String result);
    }
    static final class Result {final int accepted;final String reason;Result(int a,String r){accepted=a;reason=r;}}
    static Result execute(List<String> ids,Executor x){
        if(!validPlan(ids))return new Result(0,"invalid");
        int n=0;
        for(String id:ids){
            if(x.cancelled())return new Result(n,"cancelled");
            try{if(!x.validate(id)){x.report(id,"stale");return new Result(n,"stale");}}
            catch(Exception e){x.report(id,"validation_failed");return new Result(n,"validation_failed");}
            if(x.cancelled())return new Result(n,"cancelled");
            try{if(!x.send(id)){x.report(id,"rejected");return new Result(n,"rejected");}
                n++;x.report(id,"accepted");}
            catch(Exception e){x.report(id,"unconfirmed");return new Result(n,"unconfirmed");}
        }
        return new Result(n,"complete");
    }
}
