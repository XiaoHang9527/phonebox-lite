package cn.duhang.phoneboxlite;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Crisp Canvas vector weather icons for Android 5.0+ (avoids missing emoji glyphs). */
final class WeatherIcons {
    static void drawIcon(Canvas c,Paint p,float cx,float cy,float r,int type,int fg,int muted,int card){
        if(r<2)return;
        int sunCol=0xfffbbf24, cloudCol=DesktopPanel.blend(fg,0xffcbd5e1,.35f), rainCol=0xff38bdf8, snowCol=0xffe0f2fe;
        if(type==PanelWeather.ICON_SUN){
            fill(p,sunCol);c.drawCircle(cx,cy,r*.48f,p);
            for(int i=0;i<8;i++){
                double a=i*Math.PI/4;
                stroke(c,p,cx+(float)Math.cos(a)*r*.68f,cy+(float)Math.sin(a)*r*.68f,
                    cx+(float)Math.cos(a)*r*.96f,cy+(float)Math.sin(a)*r*.96f,Math.max(1.2f,r*.13f),sunCol);
            }
        }else if(type==PanelWeather.ICON_MOON){
            fill(p,sunCol);c.drawCircle(cx,cy,r*.64f,p);
            fill(p,card);c.drawCircle(cx+r*.32f,cy-r*.22f,r*.54f,p);
        }else if(type==PanelWeather.ICON_PARTLY_SUN||type==PanelWeather.ICON_PARTLY_MOON){
            fill(p,sunCol);c.drawCircle(cx+r*.30f,cy-r*.26f,r*.38f,p);
            if(type==PanelWeather.ICON_PARTLY_MOON){fill(p,card);c.drawCircle(cx+r*.48f,cy-r*.38f,r*.31f,p);}
            drawCloud(c,p,cx-r*.08f,cy+r*.14f,r*.78f,cloudCol);
        }else if(type==PanelWeather.ICON_CLOUD){
            drawCloud(c,p,cx,cy+r*.06f,r*.90f,cloudCol);
        }else if(type==PanelWeather.ICON_FOG){
            drawCloud(c,p,cx,cy-r*.14f,r*.76f,cloudCol);
            float sw=Math.max(1.2f,r*.13f);
            stroke(c,p,cx-r*.65f,cy+r*.42f,cx+r*.65f,cy+r*.42f,sw,muted);
            stroke(c,p,cx-r*.48f,cy+r*.70f,cx+r*.52f,cy+r*.70f,sw,muted);
        }else if(type==PanelWeather.ICON_RAIN){
            drawCloud(c,p,cx,cy-r*.16f,r*.78f,cloudCol);
            float sw=Math.max(1.3f,r*.14f);
            stroke(c,p,cx-r*.36f,cy+r*.34f,cx-r*.50f,cy+r*.78f,sw,rainCol);
            stroke(c,p,cx,cy+r*.38f,cx-r*.14f,cy+r*.84f,sw,rainCol);
            stroke(c,p,cx+r*.36f,cy+r*.34f,cx+r*.22f,cy+r*.78f,sw,rainCol);
        }else if(type==PanelWeather.ICON_SNOW){
            drawCloud(c,p,cx,cy-r*.16f,r*.78f,cloudCol);
            fill(p,snowCol);float dr=Math.max(1.2f,r*.13f);
            c.drawCircle(cx-r*.36f,cy+r*.52f,dr,p);
            c.drawCircle(cx,cy+r*.68f,dr,p);
            c.drawCircle(cx+r*.36f,cy+r*.52f,dr,p);
        }else if(type==PanelWeather.ICON_STORM){
            drawCloud(c,p,cx,cy-r*.18f,r*.78f,cloudCol);
            fill(p,sunCol);Path bolt=new Path();
            bolt.moveTo(cx+r*.08f,cy+r*.20f);bolt.lineTo(cx-r*.26f,cy+r*.56f);bolt.lineTo(cx+r*.02f,cy+r*.56f);
            bolt.lineTo(cx-r*.16f,cy+r*.94f);bolt.lineTo(cx+r*.30f,cy+r*.48f);bolt.lineTo(cx+r*.02f,cy+r*.48f);
            bolt.close();c.drawPath(bolt,p);
        }else{
            fill(p,muted);c.drawCircle(cx,cy,r*.35f,p);
        }
    }

    private static void drawCloud(Canvas c,Paint p,float cx,float cy,float r,int col){
        fill(p,col);
        c.drawCircle(cx-r*.38f,cy+r*.08f,r*.36f,p);
        c.drawCircle(cx-r*.02f,cy-r*.14f,r*.46f,p);
        c.drawCircle(cx+r*.40f,cy+r*.08f,r*.34f,p);
        c.drawRoundRect(new RectF(cx-r*.72f,cy-r*.05f,cx+r*.72f,cy+r*.44f),r*.24f,r*.24f,p);
    }

    private static void fill(Paint p,int col){p.setStyle(Paint.Style.FILL);p.setColor(col);}
    private static void stroke(Canvas c,Paint p,float x1,float y1,float x2,float y2,float w,int col){
        p.setColor(col);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x1,y1,x2,y2,p);p.setStyle(Paint.Style.FILL);
    }
}
