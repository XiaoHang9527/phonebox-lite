package cn.duhang.phoneboxlite;

import android.content.pm.ActivityInfo;

/** Pure JVM tests for legacy preference migration and explicit sensor/locked modes. */
public final class OrientationTest {
    private static int checks;
    private static void ok(boolean b,String name){if(!b)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        ok(PanelOrientation.restore(null,false).equals(PanelOrientation.LANDSCAPE),"default landscape");
        ok(PanelOrientation.restore(null,true).equals(PanelOrientation.PORTRAIT),"legacy portrait preserved");
        ok(PanelOrientation.restore("bad",true).equals(PanelOrientation.PORTRAIT),"unknown preference fallback");
        ok(PanelOrientation.restore(PanelOrientation.AUTO,true).equals(PanelOrientation.AUTO),"auto survives restart");
        ok(PanelOrientation.restore(PanelOrientation.LANDSCAPE,true).equals(PanelOrientation.LANDSCAPE),"explicit landscape wins");
        ok(PanelOrientation.restore(PanelOrientation.PORTRAIT,false).equals(PanelOrientation.PORTRAIT),"explicit portrait wins");
        ok(PanelOrientation.request(PanelOrientation.AUTO)==ActivityInfo.SCREEN_ORIENTATION_SENSOR,"sensor-driven automatic rotation");
        ok(PanelOrientation.request(PanelOrientation.LANDSCAPE)==ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,"locked landscape");
        ok(PanelOrientation.request(PanelOrientation.PORTRAIT)==ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,"locked portrait");
        ok(PanelOrientation.index(PanelOrientation.AUTO)==0&&PanelOrientation.index(PanelOrientation.LANDSCAPE)==1&&PanelOrientation.index(PanelOrientation.PORTRAIT)==2,"dialog indexes");
        ok(!PanelOrientation.valid(null)&&!PanelOrientation.valid("bad"),"invalid modes rejected");
        ok(PanelOrientation.label(PanelOrientation.AUTO).equals("自动")&&PanelOrientation.label(PanelOrientation.PORTRAIT).equals("竖屏")&&PanelOrientation.label(PanelOrientation.LANDSCAPE).equals("横屏"),"mode labels");
        System.out.println("OrientationTest: "+checks+" assertions passed");
    }
}
