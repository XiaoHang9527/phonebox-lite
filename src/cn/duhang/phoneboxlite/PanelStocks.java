package cn.duhang.phoneboxlite;

import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Native Stocks widget model: quotes list, intraday minute series, market-axis mapping, and colors. */
final class PanelStocks {
    static final int RED=0xffef4444, GREEN=0xff22c55e;
    private static final Pattern GRID_RE=Pattern.compile("^\\s*(\\d+)\\s*[*x×X]\\s*(\\d+)\\s*$");

    static final class Quote {
        final String code, name;
        final double price, changePct;
        Quote(String code,String name,double price,double changePct){
            this.code=code;this.name=name;this.price=price;this.changePct=changePct;
        }
        String displayName(){return name!=null&&!name.isEmpty()?name:code;}
    }

    static final class Snapshot {
        final List<Quote> quotes;
        final long updated;
        final String error;
        Snapshot(List<Quote> quotes,long updated,String error){
            this.quotes=Collections.unmodifiableList(quotes);
            this.updated=updated;this.error=error==null?"":error;
        }
    }

    static final class MinuteSeries {
        final String code;
        final double prevClose;
        final String[] times;
        final double[] prices;
        final boolean error;
        MinuteSeries(String code,double prevClose,String[] times,double[] prices,boolean error){
            this.code=code;this.prevClose=prevClose;this.times=times;this.prices=prices;this.error=error;
        }
        int size(){return prices.length;}
    }

    static int[] parseGrid(JSONObject opts){
        if(opts==null)return new int[]{1,2};
        String grid=opts.optString("chartGrid","").trim();
        Matcher m=GRID_RE.matcher(grid);
        if(m.matches()){
            int rows=PanelLayout.bound(Integer.parseInt(m.group(1)),1,5);
            int cols=PanelLayout.bound(Integer.parseInt(m.group(2)),1,5);
            return new int[]{rows,cols};
        }
        int cols=PanelLayout.bound(opts.optInt("chartCount",2),1,4);
        return new int[]{1,cols};
    }

    static boolean isGreenUp(JSONObject opts){
        return opts!=null&&"green-up".equals(opts.optString("colours","red-up"));
    }

    static boolean isChartMode(JSONObject opts){
        return opts!=null&&"chart".equals(opts.optString("mode","list"));
    }

    static int quoteColor(double changePct,boolean greenUp,int muted){
        if(!ApiData.finite(changePct)||Math.abs(changePct)<0.0005)return muted;
        boolean up=changePct>0;
        return up?(greenUp?GREEN:RED):(greenUp?RED:GREEN);
    }

    static int trendColor(double last,double baseline,boolean greenUp){
        boolean up=last>=baseline;
        return up?(greenUp?GREEN:RED):(greenUp?RED:GREEN);
    }

    static String formatPct(double pct){
        if(!ApiData.finite(pct))return "—";
        if(Math.abs(pct)<0.005)return "0.00%";
        return String.format(Locale.US,"%+.2f%%",pct);
    }

    static String formatPrice(double price){
        if(!ApiData.finite(price))return "—";
        double abs=Math.abs(price);
        if(abs>=1000)return String.format(Locale.US,"%.2f",price);
        if(abs>=1)return String.format(Locale.US,"%.2f",price);
        return String.format(Locale.US,"%.4f",price);
    }

    static Snapshot parseQuotes(JSONObject json){
        if(json==null)return new Snapshot(Collections.<Quote>emptyList(),0,"");
        JSONArray a=json.optJSONArray("quotes");
        List<Quote> list=new ArrayList<Quote>();
        if(a!=null){
            for(int i=0;i<a.length()&&list.size()<25;i++){
                JSONObject o=a.optJSONObject(i);
                if(o==null)continue;
                String code=ApiData.str(o,"code","");
                if(code.isEmpty())continue;
                String name=ApiData.str(o,"name",code);
                double price=ApiData.num(o,"price");
                double pct=ApiData.num(o,"changePct");
                list.add(new Quote(code,name,price,pct));
            }
        }
        return new Snapshot(list,json.optLong("updated",0),ApiData.str(json,"error",""));
    }

    static MinuteSeries parseMinutes(String code,JSONObject json){
        if(json==null)return new MinuteSeries(code,0,new String[0],new double[0],true);
        JSONArray pts=json.optJSONArray("points");
        double prev=ApiData.num(json,"prevClose");
        if(!ApiData.finite(prev)||prev<0)prev=0;
        boolean err=!ApiData.str(json,"error","").isEmpty();
        if(pts==null)return new MinuteSeries(code,prev,new String[0],new double[0],true);
        List<String> ts=new ArrayList<String>();
        List<Double> ps=new ArrayList<Double>();
        for(int i=0;i<pts.length()&&ps.size()<600;i++){
            JSONArray pair=pts.optJSONArray(i);
            if(pair==null||pair.length()<2)continue;
            double v=pair.optDouble(1,Double.NaN);
            if(!ApiData.finite(v))continue;
            ts.add(pair.optString(0,""));
            ps.add(v);
        }
        String[] ta=new String[ts.size()];
        double[] pa=new double[ps.size()];
        for(int i=0;i<pa.length;i++){ta[i]=ts.get(i);pa[i]=ps.get(i);}
        return new MinuteSeries(code,prev,ta,pa,err);
    }

    /** Full-day market axis fraction in [0,1] (A-shares 09:15-15:30, HK 09:30-16:00, else index spread). */
    static float xFraction(String code,String hhmm,int index,int count){
        if(count<=1)return 0f;
        if(hhmm!=null&&hhmm.matches("\\d{4}")&&code!=null){
            String low=code.toLowerCase(Locale.US);
            int mins=Integer.parseInt(hhmm.substring(0,2))*60+Integer.parseInt(hhmm.substring(2,4));
            if(low.startsWith("sh")||low.startsWith("sz")){
                return Math.max(0f,Math.min(1f,(mins-555)/375f));
            }
            if(low.startsWith("hk")){
                return Math.max(0f,Math.min(1f,(mins-570)/390f));
            }
        }
        return (float)index/(count-1);
    }

    static boolean validCode(String code){
        return code!=null&&!code.isEmpty()&&code.length()<=32&&code.matches("[A-Za-z0-9._^=-]+");
    }

    static int visibleRows(int quoteCount,float availHeight){
        if(quoteCount<=0)return 0;
        int fit=Math.max(1,(int)(availHeight/22f));
        return Math.min(quoteCount,fit);
    }

    /** Adapts configured rows x cols to actual tile size so small tiles stay readable. */
    static int[] fitGrid(int cfgRows,int cfgCols,int quoteCount,float width,float height){
        if(quoteCount<=0)return new int[]{1,1,0};
        int maxCols=Math.max(1,(int)(width/82f));
        int maxRows=Math.max(1,(int)(height/48f));
        int cols=Math.min(Math.max(1,cfgCols),Math.min(maxCols,quoteCount));
        int rows=Math.min(Math.max(1,cfgRows),Math.min(maxRows,(quoteCount+cols-1)/cols));
        int count=Math.min(quoteCount,rows*cols);
        return new int[]{rows,cols,count};
    }
}
