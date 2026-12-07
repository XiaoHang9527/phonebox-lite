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
        check(PanelDisplayGuard.isClockWidget("clock"),"digital clock gets independent ticker");
        check(PanelDisplayGuard.isClockWidget("analog"),"analog clock gets independent ticker");
        check(PanelDisplayGuard.isClockWidget("worldclock"),"world clock gets independent ticker");
        check(!PanelDisplayGuard.isClockWidget("countdown"),"countdown stays on general ticker");
        check(!PanelDisplayGuard.isClockWidget(null),"null is not a clock");
        check(PanelDisplayGuard.millisUntilNextSecond(1000)==1000,"exact boundary");
        check(PanelDisplayGuard.millisUntilNextSecond(1999)==1,"one ms to boundary");
        check(PanelDisplayGuard.millisUntilNextSecond(1234)==766,"arbitrary phase");
        check(PanelDisplayGuard.millisUntilNextSecond(59999)==1,"minute rollover");
        check(PanelDisplayGuard.millisUntilNextSecond(86399999)==1,"day rollover");
        check(PanelDisplayGuard.millisUntilNextSecond(-1)==1,"negative wall timestamp");
        // Start near the end of a second. Relative 1000 ms scheduling plus 45 ms work
        // would jump from 0 straight to 2. Wall-aligned scheduling avoids that drift.
        long old=970L, aligned=970L;
        old+=45L+1000L;
        aligned+=PanelDisplayGuard.millisUntilNextSecond(aligned)+12L;
        check(old/1000L==2L&&aligned/1000L==1L,"reproduces and avoids near-boundary skipped second");
        // Simulate 120 ticks with changing callback work and dispatch latency.
        int[] work={0,45,200,12,80,310};
        int[] latency={0,16,35,110,7,60};
        long wall=1700000000011L;
        for(int i=0;i<120;i++){
            long prev=wall/1000L;
            long done=wall+work[i%work.length];
            wall=done+PanelDisplayGuard.millisUntilNextSecond(done)+latency[i%latency.length];
            check(wall/1000L==prev+1,"no accumulated clock drift tick "+i);
            check(wall%1000L==latency[i%latency.length],"latency remains bounded tick "+i);
        }
        // A real wall-clock correction is followed without catching up stale ticks.
        check(PanelDisplayGuard.millisUntilNextSecond(9203)==797,"re-align after clock moves forward");
        check(PanelDisplayGuard.millisUntilNextSecond(3401)==599,"re-align after clock moves backward");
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
