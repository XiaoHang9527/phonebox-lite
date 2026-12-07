package cn.duhang.phoneboxlite;

/**
 * Pure-Java display guard and performance helpers:
 * - 2-minute anti-burn-in pixel shift loop (max 2 px/dp displacement)
 * - Album art ambient color extraction (prefers vibrant mid-tone pixels)
 * - Per-widget 1 Hz redraw gating to minimize CPU/GC on older Android devices
 */
final class PanelDisplayGuard {
    static final long SHIFT_STEP_MS=2*60*1000L;
    private static final int[] SHIFT_X={0,1,2,2,2,1,0,0};
    private static final int[] SHIFT_Y={0,0,0,1,2,2,2,1};

    static int shiftStep(long elapsedMs){
        if(elapsedMs<=0)return 0;
        return (int)((elapsedMs/SHIFT_STEP_MS)%SHIFT_X.length);
    }
    static int shiftX(long elapsedMs){return SHIFT_X[shiftStep(elapsedMs)];}
    static int shiftY(long elapsedMs){return SHIFT_Y[shiftStep(elapsedMs)];}

    /**
     * Extracts a tasteful ambient tint RGB (opaque 0xffRRGGBB) from sampled ARGB pixels,
     * preferring saturated mid-tone pixels over near-black or near-white backgrounds.
     * Returns 0 if no usable pixels exist.
     */
    static int extractTint(int[] argb){
        if(argb==null||argb.length==0)return 0;
        long vr=0,vg=0,vb=0,vn=0;
        long ar=0,ag=0,ab=0,an=0;
        for(int c:argb){
            int alpha=(c>>>24)&0xff;
            if(alpha<128)continue;
            int r=(c>>>16)&0xff, g=(c>>>8)&0xff, b=c&0xff;
            int max=Math.max(r,Math.max(g,b)), min=Math.min(r,Math.min(g,b));
            int spread=max-min;
            ar+=r;ag+=g;ab+=b;an++;
            if(max>=38&&min<=232&&spread>=28){
                int weight=1+(spread/32);
                vr+=(long)r*weight;vg+=(long)g*weight;vb+=(long)b*weight;vn+=weight;
            }
        }
        if(vn>0)return 0xff000000|((int)(vr/vn)<<16)|((int)(vg/vn)<<8)|(int)(vb/vn);
        if(an>0)return 0xff000000|((int)(ar/an)<<16)|((int)(ag/an)<<8)|(int)(ab/an);
        return 0;
    }

    /**
     * Returns true only for widget types that genuinely change on a 1-second tick without new network data.
     */
    static boolean isClockWidget(String type){
        return "clock".equals(type)||"analog".equals(type)||"worldclock".equals(type);
    }

    /** Wall-clock alignment, recomputed on every tick so processing delay never accumulates. */
    static long millisUntilNextSecond(long wallMs){
        long phase=wallMs%1000L;
        if(phase<0)phase+=1000L;
        return 1000L-phase;
    }

    static boolean needsSecondTick(String type,boolean mediaPlaying,boolean pomodoroRunning,boolean timerRunning,boolean stopwatchRunning){
        if(type==null)return false;
        if(isClockWidget(type)
            ||"progress".equals(type)||"countdown".equals(type))return true;
        if(("media".equals(type)||"media-seek".equals(type))&&mediaPlaying)return true;
        if(("pomodoro".equals(type)||"focushistory".equals(type))&&pomodoroRunning)return true;
        if("timer".equals(type)&&timerRunning)return true;
        if("stopwatch".equals(type)&&stopwatchRunning)return true;
        return false;
    }
}
