package cn.duhang.phoneboxlite;
import java.util.*;
public final class ScenesTest {
 static int n;static void check(boolean b,String m){if(!b)throw new AssertionError(m);n++;}
 static class Fake implements PanelScenes.Executor {
  boolean cancelled,stale,failValidation,rejected,failSend,cancelAfterValidation;
  int sent,validated;List<String> events=new ArrayList<String>();
  public boolean cancelled(){return cancelled;}
  public boolean validate(String id)throws Exception{validated++;if(failValidation)throw new Exception();if(cancelAfterValidation)cancelled=true;return !stale;}
  public boolean send(String id)throws Exception{sent++;if(failSend)throw new Exception();return !rejected;}
  public void report(String id,String result){events.add(id+":"+result);}
 }
 public static void main(String[] args){
  check(PanelScenes.score("ai","ai",Arrays.asList("quotas"))>PanelScenes.score("ai","home",Arrays.asList("clock","quotas")),"preferred actual page");
  check(PanelScenes.score("ai","ai",Arrays.asList("clock"))==0,"label alone insufficient");
  check(PanelScenes.score("media","home",Arrays.asList("clock","media"))>0,"media existing page");
  check(PanelScenes.score("system","system",Arrays.asList("chart"))>PanelScenes.score("system","home",Arrays.asList("stat","stat")),"system target");
  check(PanelScenes.score("deck","deck",Arrays.asList("shortcuts"))>0,"shortcut scene");
  check(PanelScenes.eligible("calc",false,false,false),"launch");
  check(!PanelScenes.eligible("lock",false,false,false)&&!PanelScenes.eligible("mute",false,false,false)&&!PanelScenes.eligible("monitoroff",false,false,false),"high impact rejected");
  check(!PanelScenes.eligible("calc",true,false,false)&&!PanelScenes.eligible("calc",false,true,false)&&!PanelScenes.eligible("calc",false,false,true),"toggle hold cycle rejected");
  check(PanelScenes.acknowledgement(false,false,true)==1,"known HTTP empty success");
  check(PanelScenes.acknowledgement(true,false,true)==0,"explicit refusal wins");
  check(PanelScenes.acknowledgement(false,false,false)==-1,"unknown body not accepted");
  check(PanelScenes.acknowledgement(true,true,false)==1,"explicit acknowledgement");
  List<String> plan=Arrays.asList("calc","explorer","browser");
  check(PanelScenes.validPlan(plan)&&!PanelScenes.validPlan(Arrays.asList("calc","calc"))&&!PanelScenes.validPlan(Arrays.asList("custom")),"plan validation");
  check(!PanelScenes.validPlan(Collections.<String>emptyList())&&!PanelScenes.validPlan(Arrays.asList("calc","explorer","browser","terminal","vscode","settings")),"bounded");
  Fake f=new Fake();PanelScenes.Result r=PanelScenes.execute(plan,f);
  check(r.accepted==3&&r.reason.equals("complete")&&f.sent==3&&f.validated==3,"order success");
  check(f.events.equals(Arrays.asList("calc:accepted","explorer:accepted","browser:accepted")),"ordered reports");
  f=new Fake();f.stale=true;r=PanelScenes.execute(plan,f);check(r.accepted==0&&r.reason.equals("stale")&&f.sent==0,"stale stops before send");
  f=new Fake();f.failValidation=true;r=PanelScenes.execute(plan,f);check(r.reason.equals("validation_failed")&&f.sent==0,"validation error stops");
  f=new Fake();f.cancelled=true;r=PanelScenes.execute(plan,f);check(r.reason.equals("cancelled")&&f.validated==0,"cancel before validation");
  f=new Fake();f.cancelAfterValidation=true;r=PanelScenes.execute(plan,f);check(r.reason.equals("cancelled")&&f.sent==0,"cancel before send");
  f=new Fake();f.rejected=true;r=PanelScenes.execute(plan,f);check(r.reason.equals("rejected")&&f.sent==1,"rejected no subsequent steps");
  f=new Fake();f.failSend=true;r=PanelScenes.execute(plan,f);check(r.reason.equals("unconfirmed")&&f.sent==1,"uncertain no retry");
  f=new Fake(){public boolean send(String id){sent++;return sent==1;}};r=PanelScenes.execute(plan,f);check(r.accepted==1&&f.sent==2&&r.reason.equals("rejected"),"partial result");
  System.out.println("ScenesTest: "+n+" assertions passed");
 }
}
