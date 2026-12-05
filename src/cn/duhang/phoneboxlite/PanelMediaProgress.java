package cn.duhang.phoneboxlite;

import java.util.Locale;
import org.json.JSONObject;

/**
 * Smooth client-side playback progress tracker with ageMs compensation, playbackRate extrapolation,
 * jitter smoothing, optimistic play/pause, and seek hold window. Pure Java, fully unit-testable.
 */
final class PanelMediaProgress {
    static final long MAX_AGE_MS=5000L;
    static final long SEEK_HOLD_MS=3500L;
    static final long PLAY_HOLD_MS=2200L;

    private String trackKey="";
    private boolean present, playing, canSeek, radio, playExpected;
    private double basePosMs, durMs, playbackRate=1.0;
    private long sampleAtElapsed, seekHoldUntilElapsed, playHoldUntilElapsed;
    private long seekTargetMs=-1;

    void reset(){
        trackKey="";present=false;playing=false;canSeek=false;radio=false;playExpected=false;
        basePosMs=0;durMs=0;playbackRate=1.0;sampleAtElapsed=0;seekHoldUntilElapsed=0;playHoldUntilElapsed=0;seekTargetMs=-1;
    }

    void ingest(JSONObject m,long nowElapsed){
        if(m==null||m.length()==0){reset();return;}
        String app=ApiData.str(m,"app","");
        String title=ApiData.str(m,"title","");
        double dur=ApiData.num(m,"durMs");
        if(!ApiData.finite(dur)||dur<0)dur=0;
        double pos=ApiData.num(m,"posMs");
        if(!ApiData.finite(pos)||pos<0)pos=0;
        double age=ApiData.num(m,"ageMs");
        long clampedAge=ApiData.finite(age)?Math.max(0L,Math.min(MAX_AGE_MS,Math.round(age))):0L;
        double rate=ApiData.num(m,"playbackRate");
        if(!ApiData.finite(rate)||rate<=0||rate>8)rate=1.0;
        boolean nextPlaying=m.optBoolean("playing",false);
        boolean nextCanSeek=m.optBoolean("canSeek",false)&&dur>0;
        boolean nextRadio="Internet Radio".equals(app)&&!(dur>0);
        String nextKey=app+"\n"+title+"\n"+Math.round(dur);
        long nextSampleAt=nowElapsed-clampedAge;
        double sampleNowPos=nextPlaying?pos+Math.max(0L,nowElapsed-nextSampleAt)*rate:pos;
        if(dur>0)sampleNowPos=Math.min(dur,Math.max(0.0,sampleNowPos));

        boolean sameTrack=present&&nextKey.equals(trackKey);
        if(!sameTrack){
            seekHoldUntilElapsed=0;seekTargetMs=-1;playHoldUntilElapsed=0;
        }
        if(sameTrack&&playHoldUntilElapsed>nowElapsed){
            if(nextPlaying==playExpected){
                playHoldUntilElapsed=0;
            }else{
                nextPlaying=playExpected;
            }
        }
        if(sameTrack&&seekHoldUntilElapsed>nowElapsed&&seekTargetMs>=0){
            if(Math.abs(sampleNowPos-seekTargetMs)<=2500.0){
                seekHoldUntilElapsed=0;seekTargetMs=-1;
            }else{
                playing=nextPlaying;canSeek=nextCanSeek;radio=nextRadio;playbackRate=rate;
                return;
            }
        }
        if(sameTrack&&playing&&nextPlaying&&dur>0){
            double predicted=positionMs(nowElapsed);
            double diff=sampleNowPos-predicted;
            if(Math.abs(diff)<=300.0){
                // Within 0.3s: keep local clock to avoid micro-stutter.
                canSeek=nextCanSeek;radio=nextRadio;playbackRate=rate;
                return;
            }
            if(Math.abs(diff)<=1500.0){
                // Gently pull 30% toward server sample.
                double blended=predicted+diff*0.30;
                basePosMs=Math.min(dur,Math.max(0.0,blended));
                sampleAtElapsed=nowElapsed;
                canSeek=nextCanSeek;radio=nextRadio;playbackRate=rate;
                return;
            }
        }
        present=true;trackKey=nextKey;playing=nextPlaying;canSeek=nextCanSeek;radio=nextRadio;
        durMs=dur;playbackRate=rate;basePosMs=pos;sampleAtElapsed=nextSampleAt;
    }

    double positionMs(long nowElapsed){
        if(!present)return Double.NaN;
        double elapsed=playing?Math.max(0L,nowElapsed-sampleAtElapsed)*playbackRate:0.0;
        double p=basePosMs+elapsed;
        if(durMs>0)return Math.min(durMs,Math.max(0.0,p));
        return Math.max(0.0,p);
    }

    double durationMs(){return present?durMs:0;}
    boolean isPresent(){return present;}
    boolean isPlaying(){return present&&playing;}
    boolean hasLength(){return present&&durMs>0;}
    boolean canSeek(){return present&&canSeek&&durMs>0;}
    boolean isLiveRadio(){return present&&radio;}
    String trackKey(){return trackKey;}

    void optimisticPlayPause(long nowElapsed){
        if(!present)return;
        basePosMs=positionMs(nowElapsed);
        sampleAtElapsed=nowElapsed;
        playing=!playing;
        playExpected=playing;
        playHoldUntilElapsed=nowElapsed+PLAY_HOLD_MS;
    }

    void clearPlayHold(){
        playHoldUntilElapsed=0;
    }

    long clampSeek(double targetMs){
        if(!canSeek())return -1;
        return Math.round(Math.max(0.0,Math.min(durMs,targetMs)));
    }

    String beginSeek(long targetMs,long nowElapsed){
        long clamped=clampSeek(targetMs);
        if(clamped<0)return null;
        basePosMs=clamped;
        sampleAtElapsed=nowElapsed;
        seekTargetMs=clamped;
        seekHoldUntilElapsed=nowElapsed+SEEK_HOLD_MS;
        return seekPath(clamped);
    }

    static String seekPath(long ms){
        return ms<0?null:"/api/media/seek?ms="+ms;
    }

    static String formatMs(double ms){
        if(!ApiData.finite(ms)||ms<0)return "—";
        long totalSec=(long)(ms/1000.0);
        long h=totalSec/3600;
        long m=(totalSec%3600)/60;
        long s=totalSec%60;
        if(h>0)return String.format(Locale.US,"%d:%02d:%02d",h,m,s);
        return String.format(Locale.US,"%d:%02d",m,s);
    }
}
