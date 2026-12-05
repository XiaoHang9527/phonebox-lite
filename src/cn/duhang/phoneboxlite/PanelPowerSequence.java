package cn.duhang.phoneboxlite;

import org.json.JSONObject;

/** Single-use, cancellable power lease protocol. No command is retried. */
final class PanelPowerSequence {
    static final long WAIT_MS=1700, MAX_FROM_REQUEST_MS=5500;
    static final class Gate {
        private boolean cancelled,claimed;
        synchronized boolean cancel(){if(claimed)return false;cancelled=true;return true;}
        synchronized boolean cancelled(){return cancelled;}
        synchronized boolean claimSend(){if(cancelled||claimed)return false;claimed=true;return true;}
    }
    interface Transport {
        long now();
        void waitMs(long ms)throws Exception;
        boolean validate()throws Exception;
        JSONObject post(String path)throws Exception;
    }
    static final class Result {
        final String status,detail;
        Result(String status,String detail){this.status=status;this.detail=detail;}
    }
    private static Result result(String state,String detail){return new Result(state,detail);}
    static Result execute(String action,Gate gate,Transport t){
        String arm=PanelDeckControls.powerArmPath(action);
        if(arm==null)return result("rejected","无效电源操作");
        boolean sending=false;
        try{
            if(gate.cancelled())return result("cancelled","已取消，未发送执行指令");
            if(!t.validate())return gate.cancelled()?result("cancelled","已取消，未发送执行指令"):result("rejected","配置或电源权限已变更，请重新确认");
            if(gate.cancelled())return result("cancelled","已取消，未发送执行指令");
            long requested=t.now();
            JSONObject ack=t.post(arm);
            String exec=PanelDeckControls.powerExecPath(action,ack==null?"":ack.optString("lease",""));
            if(ack==null||!ack.optBoolean("ok",false)||exec==null)return result("rejected",ApiData.str(ack,"error","电脑未授予电源租约"));
            long received=t.now(),notBefore=received+WAIT_MS;
            while(t.now()<notBefore){
                if(gate.cancelled())return result("cancelled","已取消，未发送执行指令");
                if(t.now()-requested>=MAX_FROM_REQUEST_MS)return result("expired","租约剩余时间不足，未执行");
                t.waitMs(Math.max(1,Math.min(100,notBefore-t.now())));
            }
            if(gate.cancelled())return result("cancelled","已取消，未发送执行指令");
            if(t.now()-requested>=MAX_FROM_REQUEST_MS)return result("expired","租约剩余时间不足，未执行");
            // Re-read the server state/version after the cancelable wait. Slow reads consume lease time.
            if(!t.validate())return gate.cancelled()?result("cancelled","已取消，未发送执行指令"):result("rejected","配置或电源权限已变更，未执行");
            if(t.now()-requested>=MAX_FROM_REQUEST_MS)return result("expired","租约剩余时间不足，未执行");
            if(!gate.claimSend())return result("cancelled","已取消，未发送执行指令");
            sending=true;
            JSONObject done=t.post(exec);
            if(done!=null&&done.has("ok"))return done.optBoolean("ok",false)?result("accepted","Agent 已受理"):result("rejected",ApiData.str(done,"error","电脑拒绝执行"));
            return result("unknown","执行响应未确认，不会重试");
        }catch(Exception e){
            if(gate.cancelled()&&!sending)return result("cancelled","已取消，未发送执行指令");
            return sending?result("unknown","执行结果未确认，不会重试"):result("rejected","未发送执行指令，连接或租约验证失败");
        }
    }
}
