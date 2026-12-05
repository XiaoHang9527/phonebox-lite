package cn.duhang.phoneboxlite;

import org.json.JSONObject;
import java.io.IOException;

/** Fake monotonic clock and transport: never sends a real power command. */
public final class PowerSequenceTest {
    private static int checks;
    static void ok(boolean b,String msg){if(!b)throw new AssertionError(msg);checks++;}
    static final class Fake implements PanelPowerSequence.Transport {
        final PanelPowerSequence.Gate gate=new PanelPowerSequence.Gate();
        long clock,armedAt,execAt=-1,armLatency,validationLatency;
        int arms,execs,validations;
        boolean allow=true,changeAfterArm,cancelDuringWait,cancelDuringValidation,failExec,missingAck,denyArm;
        public long now(){return clock;}
        public void waitMs(long ms){clock+=ms;if(cancelDuringWait)gate.cancel();}
        public boolean validate(){validations++;clock+=validationLatency;if(cancelDuringValidation&&validations==2)gate.cancel();return allow&&!(changeAfterArm&&validations==2);}
        public JSONObject post(String path)throws Exception{
            if(path.contains("power-arm")){arms++;armedAt=clock;clock+=armLatency;return new JSONObject().put("ok",!denyArm).put("lease","mock-lease");}
            execs++;execAt=clock;
            if(failExec)throw new IOException("execution response lost");
            if(missingAck)return new JSONObject();
            return new JSONObject().put("ok",execAt-armedAt>=1500&&execAt-armedAt<=6000);
        }
        PanelPowerSequence.Result run(){return PanelPowerSequence.execute("sleep",gate,this);}
    }
    public static void main(String[] args){
        Fake f=new Fake();ok(f.run().status.equals("accepted"),"lease timing accepted");ok(f.arms==1&&f.execs==1,"one arm and one exec");ok(f.execAt-f.armedAt>=1700,"minimum hold");ok(f.validations==2,"preflight and revalidation");ok(!f.gate.cancel(),"cannot cancel already claimed command");
        f=new Fake();f.gate.cancel();ok(f.run().status.equals("cancelled")&&f.arms==0&&f.execs==0,"cancel before arm");
        f=new Fake();f.cancelDuringWait=true;ok(f.run().status.equals("cancelled")&&f.arms==1&&f.execs==0,"cancel during wait");
        f=new Fake();f.cancelDuringValidation=true;ok(f.run().status.equals("cancelled")&&f.execs==0,"cancel at revalidation");
        f=new Fake();f.allow=false;ok(f.run().status.equals("rejected")&&f.arms==0,"disabled permission");
        f=new Fake();f.changeAfterArm=true;ok(f.run().status.equals("rejected")&&f.execs==0,"permission/config changed");
        f=new Fake();f.denyArm=true;ok(f.run().status.equals("rejected")&&f.execs==0,"arm rejected");
        f=new Fake();f.armLatency=5000;ok(f.run().status.equals("expired")&&f.execs==0,"slow arm does not send expired lease");
        f=new Fake();f.validationLatency=4000;ok(f.run().status.equals("expired")&&f.execs==0,"slow second validation expires lease");
        f=new Fake();f.failExec=true;ok(f.run().status.equals("unknown")&&f.execs==1,"no replay after response lost");
        f=new Fake();f.missingAck=true;ok(f.run().status.equals("unknown")&&f.execs==1,"empty response not success");
        f=new Fake();ok(PanelPowerSequence.execute("format",f.gate,f).status.equals("rejected")&&f.arms==0,"invalid action denied");
        System.out.println("PowerSequenceTest: "+checks+" assertions passed");
    }
}
