package cn.duhang.phoneboxlite;

public final class DisplayGuardTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}

    public static void main(String[] args){
        // Pixel shift loop stays within [0,2] and repeats every 8 steps
        for(int i=0;i<16;i++){
            long t=i*PanelDisplayGuard.SHIFT_STEP_MS;
            int sx=PanelDisplayGuard.shiftX(t), sy=PanelDisplayGuard.shiftY(t);
            check(sx>=0&&sx<=2&&sy>=0&&sy<=2,"shift in bounds step "+i);
            check(PanelDisplayGuard.shiftStep(t)==i%8,"step wraps mod 8");
        }
        check(PanelDisplayGuard.shiftX(0)==0&&PanelDisplayGuard.shiftY(0)==0,"step 0 origin");
        check(PanelDisplayGuard.shiftX(PanelDisplayGuard.SHIFT_STEP_MS*2)==2,"step 2 x=2");

        // Art tint extraction prefers vibrant pixels over dark/white background
        int[] mixed={0xff050505,0xff0a0a0a,0xffffffff,0xffe04020,0xffdc3c24};
        int tint=PanelDisplayGuard.extractTint(mixed);
        int r=(tint>>>16)&0xff, g=(tint>>>8)&0xff, b=tint&0xff;
        check(r>180&&g<90&&b<60,"vibrant red extracted: "+Integer.toHexString(tint));
        check(PanelDisplayGuard.extractTint(new int[]{0x00ff0000,0x2000ff00})==0,"transparent ignored");
        check(PanelDisplayGuard.extractTint(null)==0,"null returns 0");
        int mono=PanelDisplayGuard.extractTint(new int[]{0xff404040,0xff606060});
        check(((mono>>>16)&0xff)==0x50,"monochrome fallback average");

        // Second-tick gating avoids redrawing static/poll-only widgets
        check(PanelDisplayGuard.needsSecondTick("clock",false,false,false,false),"clock ticks");
        check(PanelDisplayGuard.needsSecondTick("countdown",false,false,false,false),"countdown ticks");
        check(!PanelDisplayGuard.needsSecondTick("media",false,false,false,false),"paused media skips tick");
        check(PanelDisplayGuard.needsSecondTick("media",true,false,false,false),"playing media ticks");
        check(!PanelDisplayGuard.needsSecondTick("pomodoro",false,false,false,false),"paused pomo skips tick");
        check(PanelDisplayGuard.needsSecondTick("pomodoro",false,true,false,false),"running pomo ticks");
        check(PanelDisplayGuard.needsSecondTick("focushistory",false,true,false,false),"focus history ticks when pomo runs");
        check(!PanelDisplayGuard.needsSecondTick("timer",false,false,false,false),"idle timer skips tick");
        check(PanelDisplayGuard.needsSecondTick("timer",false,false,true,false),"running timer ticks");
        check(!PanelDisplayGuard.needsSecondTick("stopwatch",false,false,false,false),"idle sw skips tick");
        check(PanelDisplayGuard.needsSecondTick("stopwatch",false,false,false,true),"running sw ticks");
        for(String s:new String[]{"stat","chart","gauge","weather","forecast","air","shortcuts","checklist","counter","batteries","apps","note"}){
            check(!PanelDisplayGuard.needsSecondTick(s,true,true,true,true),"static widget skips 1s tick: "+s);
        }

        System.out.println("DisplayGuardTest: "+passed+" assertions passed");
    }
}
