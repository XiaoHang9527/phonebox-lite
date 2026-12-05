package cn.duhang.phoneboxlite;

import android.graphics.*;

/**
 * Stateless, zero-allocation Canvas drawing helpers extracted from DesktopPanel.
 * Every method reuses caller-provided scratch RectF/Path objects to prevent per-frame GC.
 */
final class WidgetCanvasDraw {
    static void coverBitmap(Canvas c,Bitmap b,RectF dst,RectF scratch,Paint p,boolean cover){
        if(b==null||dst==null||dst.width()<=0||dst.height()<=0)return;
        float scale=cover?Math.max(dst.width()/b.getWidth(),dst.height()/b.getHeight())
            :Math.min(dst.width()/b.getWidth(),dst.height()/b.getHeight());
        float w=b.getWidth()*scale,h=b.getHeight()*scale,x=dst.centerX()-w/2f,y=dst.centerY()-h/2f;
        scratch.set(x,y,x+w,y+h);
        c.save();c.clipRect(dst);c.drawBitmap(b,null,scratch,p);c.restore();
    }

    static void drawStatArea(Canvas c,Paint p,Path area,long[] times,double[] values,int n,double peak,
                             float x,float y,float width,float height,int col){
        if(n<2||height<2||width<=0)return;
        float span=Math.max(1f,times[n-1]-times[0]);
        area.reset();
        boolean active=false;
        float lastX=x;
        for(int j=0;j<n;j++){
            float xx=x+(times[j]-times[0])*width/span;
            if(!ApiData.finite(values[j])){
                if(active){area.lineTo(lastX,y+height);area.close();active=false;}
                continue;
            }
            float yy=y+height*(1f-(float)(values[j]/peak));
            if(!active){area.moveTo(xx,y+height);area.lineTo(xx,yy);active=true;}
            else area.lineTo(xx,yy);
            lastX=xx;
        }
        if(active){area.lineTo(lastX,y+height);area.close();}
        p.setStyle(Paint.Style.FILL);
        p.setColor((col&0xffffff)|0x26000000);
        c.drawPath(area,p);
    }

    static void drawMediaButtonIcon(Canvas c,Paint m,Path path,RectF rect,String key,boolean playing,
                                    boolean muted,float cx,float cy,float r,int fg,int bg){
        if(r<2)return;
        m.setStyle(Paint.Style.FILL);
        m.setColor("playpause".equals(key)?bg:fg);
        float u=r*.55f;
        path.reset();
        if("down".equals(key)||"up".equals(key)){
            m.setStyle(Paint.Style.STROKE);m.setStrokeCap(Paint.Cap.ROUND);m.setStrokeWidth(Math.max(2f,u*.22f));
            c.drawLine(cx-u,cy,cx+u,cy,m);
            if("up".equals(key))c.drawLine(cx,cy-u,cx,cy+u,m);
            m.setStyle(Paint.Style.FILL);
        }else if("playpause".equals(key)){
            if(playing){
                rect.set(cx-u*.78f,cy-u,cx-u*.18f,cy+u);c.drawRoundRect(rect,u*.16f,u*.16f,m);
                rect.set(cx+u*.18f,cy-u,cx+u*.78f,cy+u);c.drawRoundRect(rect,u*.16f,u*.16f,m);
            }else{
                path.moveTo(cx-u*.62f,cy-u);path.lineTo(cx+u,cy);path.lineTo(cx-u*.62f,cy+u);path.close();
                c.drawPath(path,m);
            }
        }else if("prev".equals(key)||"next".equals(key)){
            float d="prev".equals(key)?-1f:1f;
            path.moveTo(cx+u*d,cy);path.lineTo(cx-u*.50f*d,cy-u);path.lineTo(cx-u*.50f*d,cy+u);path.close();
            c.drawPath(path,m);
            float xx=cx+u*d;
            c.drawRect(xx-u*.12f,cy-u,xx+u*.12f,cy+u,m);
        }else{
            path.moveTo(cx-u,cy-u*.38f);path.lineTo(cx-u*.50f,cy-u*.38f);path.lineTo(cx+u*.16f,cy-u);
            path.lineTo(cx+u*.16f,cy+u);path.lineTo(cx-u*.5f,cy+u*.38f);path.lineTo(cx-u,cy+u*.38f);path.close();
            c.drawPath(path,m);
            m.setStyle(Paint.Style.STROKE);m.setStrokeWidth(Math.max(2f,u*.14f));m.setStrokeCap(Paint.Cap.ROUND);
            if(muted){m.setColor(0xffef7770);c.drawLine(cx-u,cy+u,cx+u,cy-u,m);}
            else{rect.set(cx-u*.15f,cy-u*.82f,cx+u*1.24f,cy+u*.82f);c.drawArc(rect,-55,110,false,m);}
            m.setStyle(Paint.Style.FILL);
        }
    }

    static void drawTimerControlIcon(Canvas c,Paint m,Path path,RectF rect,String key,boolean running,
                                     float cx,float cy,float r,int fg){
        if(r<2)return;
        float u=r*.52f;
        boolean isPrimary="toggle".equals(key);
        m.setColor(isPrimary?0xff071711:fg);
        path.reset();
        if("toggle".equals(key)){
            m.setStyle(Paint.Style.FILL);
            if(running){
                rect.set(cx-u*.72f,cy-u,cx-u*.16f,cy+u);c.drawRoundRect(rect,u*.16f,u*.16f,m);
                rect.set(cx+u*.16f,cy-u,cx+u*.72f,cy+u);c.drawRoundRect(rect,u*.16f,u*.16f,m);
            }else{
                path.moveTo(cx-u*.58f,cy-u);path.lineTo(cx+u,cy);path.lineTo(cx-u*.58f,cy+u);path.close();
                c.drawPath(path,m);
            }
        }else if("clear".equals(key)){
            m.setStyle(Paint.Style.STROKE);m.setStrokeWidth(Math.max(2f,u*.24f));m.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx-u*.68f,cy-u*.68f,cx+u*.68f,cy+u*.68f,m);
            c.drawLine(cx+u*.68f,cy-u*.68f,cx-u*.68f,cy+u*.68f,m);
            m.setStyle(Paint.Style.FILL);
        }else if("lap".equals(key)){
            m.setStyle(Paint.Style.STROKE);m.setStrokeWidth(Math.max(2f,u*.20f));m.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx-u*.45f,cy-u*.78f,cx-u*.45f,cy+u*.82f,m);
            m.setStyle(Paint.Style.FILL);
            path.moveTo(cx-u*.42f,cy-u*.78f);path.lineTo(cx+u*.72f,cy-u*.36f);path.lineTo(cx-u*.42f,cy+u*.08f);path.close();
            c.drawPath(path,m);
        }else if("reset".equals(key)){
            m.setStyle(Paint.Style.STROKE);m.setStrokeWidth(Math.max(2f,u*.22f));m.setStrokeCap(Paint.Cap.ROUND);
            rect.set(cx-u*.85f,cy-u*.85f,cx+u*.85f,cy+u*.85f);c.drawArc(rect,-135,280,false,m);
            m.setStyle(Paint.Style.FILL);
            float ax=cx-u*.62f,ay=cy-u*.62f;
            path.moveTo(ax-u*.34f,ay-u*.02f);path.lineTo(ax+u*.18f,ay-u*.34f);path.lineTo(ax+u*.14f,ay+u*.24f);path.close();
            c.drawPath(path,m);
        }else{
            m.setStyle(Paint.Style.FILL);
            path.moveTo(cx+u*.58f,cy);path.lineTo(cx-u*.68f,cy-u*.85f);path.lineTo(cx-u*.68f,cy+u*.85f);path.close();
            c.drawPath(path,m);
            c.drawRect(cx+u*.58f,cy-u*.85f,cx+u*.84f,cy+u*.85f,m);
        }
    }

    /** Draws the daylight semi-ellipse arc and current sun marker. */
    static void drawSunArc(Canvas c,Paint p,RectF rect,float x,float y,float w,float h,double progress,
                           boolean isDaylight,int trackCol,int activeCol,int sunCol){
        if(w<16||h<10)return;
        float padX=Math.min(10f,w*.06f);
        float rx=(w-padX*2f)/2f, ry=Math.max(8f,h-6f);
        float cx=x+w/2f, baseY=y+h-3f;
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);
        // Horizon line
        p.setColor(trackCol);p.setStrokeWidth(1.0f);
        c.drawLine(x+2f,baseY,x+w-2f,baseY,p);
        // Background arc (180..360 deg = left -> top -> right)
        rect.set(cx-rx,baseY-ry,cx+rx,baseY+ry);
        p.setStrokeWidth(2.4f);
        c.drawArc(rect,180f,180f,false,p);
        // Elapsed arc
        float prog=(float)Math.max(0.0,Math.min(1.0,progress));
        if(prog>0.005f){
            p.setColor(activeCol);p.setStrokeWidth(2.8f);
            c.drawArc(rect,180f,180f*prog,false,p);
        }
        // Sun dot on the ellipse
        double theta=Math.PI*(1.0-prog);
        float sx=cx+(float)(rx*Math.cos(theta));
        float sy=baseY-(float)(ry*Math.sin(theta));
        p.setStyle(Paint.Style.FILL);
        if(isDaylight){
            p.setColor((sunCol&0xffffff)|0x33000000);c.drawCircle(sx,sy,7.5f,p);
            p.setColor(sunCol);c.drawCircle(sx,sy,4.2f,p);
        }else{
            p.setColor(trackCol);c.drawCircle(sx,sy,3.2f,p);
        }
    }

    /** Draws a Canvas vector moon disc accurately shaded for its current synodic phase. */
    static void drawMoonDisc(Canvas c,Paint p,Path path,RectF rect,float cx,float cy,float r,
                             PanelSky.MoonInfo moon,int litCol,int darkCol,int ringCol){
        if(r<4||moon==null)return;
        // Dark base disc
        p.setStyle(Paint.Style.FILL);p.setColor(darkCol);
        c.drawCircle(cx,cy,r,p);
        double illum=Math.max(0.0,Math.min(1.0,moon.illumination));
        if(illum>0.98){
            p.setColor(litCol);c.drawCircle(cx,cy,r,p);
        }else if(illum>0.02){
            // Outer lit semicircle + inner terminator ellipse
            float rx=(float)(Math.abs(Math.cos(2.0*Math.PI*moon.ageDays/PanelSky.SYNODIC_DAYS))*r);
            path.reset();
            rect.set(cx-r,cy-r,cx+r,cy+r);
            if(moon.waxing){
                // Right half lit
                path.arcTo(rect,-90f,180f,true);
            }else{
                // Left half lit
                path.arcTo(rect,90f,180f,true);
            }
            if(rx>0.4f){
                rect.set(cx-rx,cy-r,cx+rx,cy+r);
                if(moon.waxing){
                    path.arcTo(rect,90f,moon.gibbous?180f:-180f,false);
                }else{
                    path.arcTo(rect,-90f,moon.gibbous?180f:-180f,false);
                }
            }
            path.close();
            p.setColor(litCol);c.drawPath(path,p);
        }
        // Subtle outer ring
        p.setStyle(Paint.Style.STROKE);p.setColor(ringCol);p.setStrokeWidth(Math.max(1f,r*.07f));
        c.drawCircle(cx,cy,r,p);
        p.setStyle(Paint.Style.FILL);
    }
}
