package cn.duhang.phoneboxlite;

import android.content.pm.ActivityInfo;

/** Persistent dashboard orientation policy, independent of the currently measured screen dimensions. */
final class PanelOrientation {
    static final String AUTO="auto", LANDSCAPE="landscape", PORTRAIT="portrait";
    static final String[] MODES={AUTO,LANDSCAPE,PORTRAIT};
    static boolean valid(String mode){return AUTO.equals(mode)||LANDSCAPE.equals(mode)||PORTRAIT.equals(mode);}
    static String restore(String saved,boolean legacyPortrait){return valid(saved)?saved:legacyPortrait?PORTRAIT:LANDSCAPE;}
    static int request(String mode){
        if(AUTO.equals(mode))return ActivityInfo.SCREEN_ORIENTATION_SENSOR;
        if(PORTRAIT.equals(mode))return ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        return ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
    }
    static int index(String mode){for(int i=0;i<MODES.length;i++)if(MODES[i].equals(mode))return i;return 1;}
    static String label(String mode){return AUTO.equals(mode)?"自动":PORTRAIT.equals(mode)?"竖屏":"横屏";}
}
