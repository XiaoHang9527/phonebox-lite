package cn.duhang.phoneboxlite;

import java.util.*;

/** Sustained threshold alerts; gaps reset continuity, hysteresis prevents repeats. */
final class MonitorAlarm {
    static final String[] KEYS={"cpu","gpu","ram","cputemp","gputemp"};
    static final int[] DEFAULTS={95,95,90,85,85};
    static final long HOLD=30000L, MAX_GAP=8000L;
    final int[] limits=DEFAULTS.clone();
    private final long[] since=new long[KEYS.length];private final boolean[] active=new boolean[KEYS.length];
    private long last=-1;
    MonitorAlarm(){Arrays.fill(since,-1);}
    void gap(){Arrays.fill(since,-1);last=-1;}
    void reset(){gap();Arrays.fill(active,false);}
    static boolean validLimit(int i,int value){return i>=0&&i<KEYS.length&&value>= (i<3?50:40)&&value<= (i<3?100:110);}
    List<Integer> add(long now,double[] data){
        ArrayList<Integer> fired=new ArrayList<Integer>();if(data==null||data.length!=PanelTelemetry.KEYS.length)return fired;
        if(last>=0&&now<=last)return fired;if(last>=0&&now-last>MAX_GAP)gap();last=now;
        for(int i=0;i<KEYS.length;i++){int index=Arrays.asList(PanelTelemetry.KEYS).indexOf(KEYS[i]);double v=data[index];
            if(!PanelTelemetry.finite(v)||v<0||v>(i<3?100:150)){since[i]=-1;continue;}
            if(active[i]){if(v<=limits[i]-5){active[i]=false;since[i]=-1;}continue;}
            if(v<limits[i]){since[i]=-1;continue;}
            if(since[i]<0)since[i]=now;
            if(now-since[i]>=HOLD){active[i]=true;since[i]=-1;fired.add(i);}
        }
        return fired;
    }
}
