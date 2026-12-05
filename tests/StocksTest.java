package cn.duhang.phoneboxlite;

import org.json.JSONObject;

public final class StocksTest {
    static int passed;
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);passed++;}

    public static void main(String[] args)throws Exception{
        // Grid parsing ("2*4", "3x2", fallback chartCount, clamping)
        int[] g1=PanelStocks.parseGrid(new JSONObject("{\"chartGrid\":\"2*4\"}"));
        check(g1[0]==2&&g1[1]==4,"2*4 grid");
        int[] g2=PanelStocks.parseGrid(new JSONObject("{\"chartGrid\":\"3×2\"}"));
        check(g2[0]==3&&g2[1]==2,"3x2 grid");
        int[] g3=PanelStocks.parseGrid(new JSONObject("{\"chartGrid\":\"9*9\"}"));
        check(g3[0]==5&&g3[1]==5,"clamped to 5x5");
        int[] g4=PanelStocks.parseGrid(new JSONObject("{\"chartCount\":3}"));
        check(g4[0]==1&&g4[1]==3,"legacy chartCount fallback");
        check(PanelStocks.isChartMode(new JSONObject("{\"mode\":\"chart\"}")),"chart mode");
        check(!PanelStocks.isChartMode(new JSONObject("{\"mode\":\"list\"}")),"list mode");
        check(!PanelStocks.isGreenUp(new JSONObject("{\"colours\":\"red-up\"}")),"red-up default");
        check(PanelStocks.isGreenUp(new JSONObject("{\"colours\":\"green-up\"}")),"green-up");

        // Colors & formatting
        check(PanelStocks.quoteColor(1.5,false,0xff888888)==PanelStocks.RED,"red-up positive -> red");
        check(PanelStocks.quoteColor(-1.5,false,0xff888888)==PanelStocks.GREEN,"red-up negative -> green");
        check(PanelStocks.quoteColor(1.5,true,0xff888888)==PanelStocks.GREEN,"green-up positive -> green");
        check(PanelStocks.quoteColor(0.0,false,0xff888888)==0xff888888,"flat -> muted");
        check("+1.25%".equals(PanelStocks.formatPct(1.25)),"fmt +1.25%");
        check("-0.80%".equals(PanelStocks.formatPct(-0.8)),"fmt -0.80%");
        check("0.00%".equals(PanelStocks.formatPct(0.001)),"fmt 0.00%");
        check("3312.45".equals(PanelStocks.formatPrice(3312.45)),"fmt price");
        check("0.1234".equals(PanelStocks.formatPrice(0.1234)),"fmt small price");

        // Quotes & minute series parsing
        PanelStocks.Snapshot snap=PanelStocks.parseQuotes(new JSONObject(
            "{\"quotes\":[{\"code\":\"sh000001\",\"name\":\"上证指数\",\"price\":3350.12,\"changePct\":0.85},{\"code\":\"hk00700\",\"name\":\"腾讯控股\",\"price\":412.6,\"changePct\":-1.12}],\"updated\":1796436000,\"error\":null}"));
        check(snap.quotes.size()==2&&"上证指数".equals(snap.quotes.get(0).displayName()),"parsed 2 quotes");
        check(snap.error.isEmpty(),"no error");

        PanelStocks.MinuteSeries ms=PanelStocks.parseMinutes("sh000001",new JSONObject(
            "{\"prevClose\":3321.8,\"points\":[[\"0930\",3325.0],[\"1000\",3340.5],[\"1130\",3350.12]]}"));
        check(ms.size()==3&&!ms.error&&Math.abs(ms.prevClose-3321.8)<0.01,"parsed 3 minute points");

        // Market-hours X-axis mapping
        float aStart=PanelStocks.xFraction("sh000001","0915",0,3);
        float aEnd=PanelStocks.xFraction("sh000001","1530",2,3);
        float aMid=PanelStocks.xFraction("sh000001","1130",1,3);
        check(Math.abs(aStart)<0.001f&&Math.abs(aEnd-1f)<0.001f&&aMid>0.3f&&aMid<0.4f,"A-share full-day axis");
        float hkStart=PanelStocks.xFraction("hk00700","0930",0,2);
        float hkEnd=PanelStocks.xFraction("hk00700","1600",1,2);
        check(Math.abs(hkStart)<0.001f&&Math.abs(hkEnd-1f)<0.001f,"HK full-day axis");
        float usMid=PanelStocks.xFraction("AAPL","10:00",1,3);
        check(Math.abs(usMid-0.5f)<0.001f,"other market index fallback");

        // Code validation & visibleRows boundary safety (regression for single-quote list crash)
        check(PanelStocks.validCode("sh000001")&&PanelStocks.validCode("^GSPC")&&!PanelStocks.validCode("bad&x=1"),"code validation");
        check(PanelStocks.visibleRows(0,120f)==0,"0 quotes -> 0 rows");
        check(PanelStocks.visibleRows(1,120f)==1,"1 quote -> never exceeds list size 1");
        check(PanelStocks.visibleRows(1,15f)==1,"1 quote on tiny card -> 1 row");
        check(PanelStocks.visibleRows(10,15f)==1,"many quotes on tiny card -> 1 row");
        check(PanelStocks.visibleRows(10,90f)==4,"10 quotes in 90px -> 4 rows");

        // Adaptive chart grid clamping for small vs large tiles
        int[] smallFit=PanelStocks.fitGrid(2,4,8,185f,95f);
        check(smallFit[0]<=1&&smallFit[1]<=2&&smallFit[2]<=2,"small 3x2 tile caps dense 2x4 grid: "+smallFit[0]+"x"+smallFit[1]);
        int[] largeFit=PanelStocks.fitGrid(2,4,8,500f,240f);
        check(largeFit[0]==2&&largeFit[1]==4&&largeFit[2]==8,"large tile preserves full 2x4 grid");
        int[] singleFit=PanelStocks.fitGrid(2,4,1,500f,240f);
        check(singleFit[0]==1&&singleFit[1]==1&&singleFit[2]==1,"single quote fills 1x1 cell");
        int[] emptyFit=PanelStocks.fitGrid(2,4,0,500f,240f);
        check(emptyFit[2]==0,"empty quotes -> 0 count");

        System.out.println("StocksTest: "+passed+" assertions passed");
    }
}
