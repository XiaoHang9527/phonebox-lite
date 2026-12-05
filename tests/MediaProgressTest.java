package cn.duhang.phoneboxlite;

import org.json.JSONObject;

public final class MediaProgressTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}

    public static void main(String[] args)throws Exception{
        // Time formatting including >= 1 hour
        check("0:00".equals(PanelMediaProgress.formatMs(0)),"0ms");
        check("1:05".equals(PanelMediaProgress.formatMs(65000)),"65s");
        check("9:13".equals(PanelMediaProgress.formatMs(553000)),"553s");
        check("1:02:03".equals(PanelMediaProgress.formatMs(3723000)),"over 1h");
        check("—".equals(PanelMediaProgress.formatMs(-1)),"negative");
        check("—".equals(PanelMediaProgress.formatMs(Double.NaN)),"NaN");

        PanelMediaProgress mp=new PanelMediaProgress();
        check(!mp.isPresent()&&!mp.canSeek(),"initially empty");

        // Playing track with ageMs compensation & 1.0x extrapolation
        JSONObject playing=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":true,\"posMs\":10000,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":1,\"ageMs\":500}");
        mp.ingest(playing,10000L);
        check(mp.isPresent()&&mp.isPlaying()&&mp.hasLength()&&mp.canSeek(),"playing state");
        check(Math.abs(mp.positionMs(10000L)-10500.0)<1.0,"ageMs compensated at ingest");
        check(Math.abs(mp.positionMs(12000L)-12500.0)<1.0,"extrapolated +2s");

        // Micro jitter within 300ms does not stutter local clock
        JSONObject jitter=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":true,\"posMs\":12350,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":1,\"ageMs\":0}");
        mp.ingest(jitter,12000L);
        check(Math.abs(mp.positionMs(12000L)-12500.0)<1.0,"jitter <=300ms ignored");

        // Moderate drift (800ms) pulls gently by 30%
        JSONObject drift=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":true,\"posMs\":14300,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":1,\"ageMs\":0}");
        mp.ingest(drift,13000L); // predicted 13500, sample 14300 -> 13500 + 800*0.3 = 13740
        check(Math.abs(mp.positionMs(13000L)-13740.0)<2.0,"drift blended 30%: "+mp.positionMs(13000L));

        // Seek hold protects optimistic position until server catches up
        String seekPath=mp.beginSeek(60000L,14000L);
        check("/api/media/seek?ms=60000".equals(seekPath),"seek path");
        check(Math.abs(mp.positionMs(14000L)-60000.0)<1.0,"optimistic seek position");
        JSONObject staleOld=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":true,\"posMs\":15000,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":1,\"ageMs\":0}");
        mp.ingest(staleOld,15000L);
        check(mp.positionMs(15000L)>=60500.0,"stale pre-seek sample ignored during hold");
        JSONObject caughtUp=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":true,\"posMs\":62100,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":1,\"ageMs\":0}");
        mp.ingest(caughtUp,16000L);
        check(Math.abs(mp.positionMs(16000L)-62000.0)<300.0,"caught up after seek");

        // Optimistic play/pause freezes position & holds against stale pre-toggle polls
        mp.optimisticPlayPause(16500L);
        check(!mp.isPlaying(),"paused optimistically");
        double frozen=mp.positionMs(16500L);
        check(Math.abs(mp.positionMs(20000L)-frozen)<1.0,"frozen while paused");
        // Stale server sample still reporting playing=true within PLAY_HOLD_MS must not flicker icon back
        JSONObject stalePlay=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":true,\"posMs\":62300,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":1,\"ageMs\":0}");
        mp.ingest(stalePlay,17200L);
        check(!mp.isPlaying(),"stale playing=true suppressed during PLAY_HOLD_MS");
        // Server confirms playing=false -> clears hold early
        JSONObject confirmedPause=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":false,\"posMs\":62300,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":1,\"ageMs\":0}");
        mp.ingest(confirmedPause,17600L);
        check(!mp.isPlaying(),"confirmed pause stays paused");
        // Subsequent play toggle + clearPlayHold (simulating failed POST) yields immediately to server
        mp.optimisticPlayPause(18000L);
        check(mp.isPlaying(),"optimistically resumed");
        mp.clearPlayHold();
        mp.ingest(confirmedPause,18200L);
        check(!mp.isPlaying(),"clearPlayHold yields to server on failed command");
        // Hold expiry honestly adopts server state if PC never changed
        mp.optimisticPlayPause(18500L);
        check(mp.isPlaying(),"optimistically resumed before expiry");
        mp.ingest(confirmedPause,18500L+PanelMediaProgress.PLAY_HOLD_MS+100L);
        check(!mp.isPlaying(),"expired play hold adopts real server state");

        // Clamp at duration end
        JSONObject nearEnd=new JSONObject(
            "{\"app\":\"Edge\",\"title\":\"Video\",\"playing\":true,\"posMs\":119000,\"durMs\":120000,\"canSeek\":true,\"playbackRate\":2,\"ageMs\":0}");
        mp.ingest(nearEnd,21000L);
        check(Math.abs(mp.positionMs(25000L)-120000.0)<1.0,"clamped to durMs");

        // NetEase CloudMusic (durMs=0, canSeek=false)
        JSONObject netease=new JSONObject(
            "{\"app\":\"cloudmusic\",\"title\":\"Song\",\"playing\":true,\"posMs\":0,\"durMs\":0,\"canSeek\":false,\"playbackRate\":1,\"ageMs\":200}");
        mp.ingest(netease,26000L);
        check(mp.isPresent()&&!mp.hasLength()&&!mp.canSeek()&&!mp.isLiveRadio(),"netease no-length");
        check(mp.beginSeek(5000L,26000L)==null,"cannot seek when durMs=0");

        // Internet Radio live stream
        JSONObject radio=new JSONObject(
            "{\"app\":\"Internet Radio\",\"title\":\"FM\",\"playing\":true,\"posMs\":45000,\"durMs\":0,\"canSeek\":false,\"playbackRate\":1,\"ageMs\":0}");
        mp.ingest(radio,27000L);
        check(mp.isLiveRadio()&&mp.isPlaying(),"live radio detected");
        check(Math.abs(mp.positionMs(29000L)-47000.0)<1.0,"radio elapsed advances");

        // Null resets cleanly
        mp.ingest(null,30000L);
        check(!mp.isPresent(),"null resets");

        System.out.println("MediaProgressTest: "+passed+" assertions passed");
    }
}
