package cn.duhang.phoneboxlite;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Explicit opt-in, only a paired device. No background polling service. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null||!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()))return;
        SharedPreferences p=context.getSharedPreferences("lite",Context.MODE_PRIVATE);
        if(!PanelRuntime.bootEligible(p.getBoolean("startOnBoot",false),p.getString("pair",null)))return;
        try{
            Intent i=new Intent(context,MainActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            context.startActivity(i);
        }catch(Exception ignored){}
    }
}
