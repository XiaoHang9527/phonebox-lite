package cn.duhang.phoneboxlite;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared native Android UI primitives and theme palette for dialogs and settings. */
final class UiKit {
    static final int BG=0xff0d1925, CARD=0xff172b3b, BOX=0xff253f50, FG=0xffeff7fc,
        MUTED=0xffa9bfce, TEAL=0xff50e3c2, BLUE=0xff78b6ff, YELLOW=0xffffc278, RED=0xffff9d8d;

    static int dp(Context c,float n){
        return (int)(n*c.getResources().getDisplayMetrics().density+.5f);
    }
    static GradientDrawable bg(Context c,int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;
    }
    static TextView text(Context c,String s,int size,int color,boolean bold){
        TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setLineSpacing(dp(c,2),1f);return t;
    }
    static LinearLayout column(Context c){
        LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    static LinearLayout row(Context c){
        LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    static void gap(Context c,LinearLayout l,int dpVal){
        View v=new View(c);l.addView(v,new LinearLayout.LayoutParams(1,dp(c,dpVal)));
    }
    static Button btn(Context c,String label,int color,View.OnClickListener listener){
        Button b=new Button(c);b.setText(label);b.setTextSize(13);b.setAllCaps(false);b.setTextColor(color==TEAL?BG:FG);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setBackground(bg(c,color,8));
        b.setPadding(dp(c,8),dp(c,6),dp(c,8),dp(c,6));b.setMinHeight(dp(c,43));b.setMinimumHeight(dp(c,43));
        b.setStateListAnimator(null);b.setOnClickListener(listener);return b;
    }
    static void addButton(Context c,LinearLayout parent,Button b){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(c,7);parent.addView(b,lp);
    }
    static void weighted(Context c,LinearLayout parent,View v,int h,int right){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,h<0?h:dp(c,h),1);p.rightMargin=dp(c,right);parent.addView(v,p);
    }
    static LinearLayout panel(Context c,LinearLayout parent,String title){
        LinearLayout box=column(c);box.setPadding(dp(c,12),dp(c,10),dp(c,12),dp(c,10));box.setBackground(bg(c,CARD,12));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(c,8);parent.addView(box,lp);
        if(title!=null){TextView t=text(c,title,15,FG,true);box.addView(t);gap(c,box,5);}return box;
    }
}
