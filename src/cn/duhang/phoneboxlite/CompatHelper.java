package cn.duhang.phoneboxlite;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Zero-dependency Android 5.0-15 compatibility helpers.
 * Uses SDK_INT-gated reflection so the project compiles cleanly against both
 * API 22 (Android 5.1) and newer Android SDK platforms without third-party support libraries.
 */
final class CompatHelper {
    static final String CH_AI="phonebox_ai";
    static final String CH_TIMER="phonebox_timer";
    static final String CH_HW="phonebox_hw";

    static final String PERM_CAMERA="android.permission.CAMERA";
    static final String PERM_POST_NOTIFICATIONS="android.permission.POST_NOTIFICATIONS";

    static final int FLAG_IMMUTABLE=0x04000000;
    private static volatile boolean channelsReady=false;

    /** Pure check for whether a permission requires a runtime grant at the given API level. */
    static boolean needsRuntimePermission(int sdkInt,String permission){
        if(permission==null||permission.isEmpty())return false;
        if(PERM_POST_NOTIFICATIONS.equals(permission))return sdkInt>=33;
        if(PERM_CAMERA.equals(permission))return sdkInt>=23;
        return sdkInt>=23;
    }

    /** Adds PendingIntent.FLAG_IMMUTABLE on Android 6.0+ (required on Android 12+ when targetSdk>=31). */
    static int pendingIntentFlags(int baseFlags,int sdkInt){
        return sdkInt>=23?(baseFlags|FLAG_IMMUTABLE):baseFlags;
    }

    static int pendingIntentFlags(int baseFlags){
        return pendingIntentFlags(baseFlags,Build.VERSION.SDK_INT);
    }

    /** Pure check for Activity.onRequestPermissionsResult grant array. */
    static boolean allGranted(int[] grantResults){
        if(grantResults==null||grantResults.length==0)return false;
        for(int r:grantResults)if(r!=0)return false;
        return true;
    }

    static boolean hasPermission(Context ctx,String permission){
        if(ctx==null)return false;
        if(!needsRuntimePermission(Build.VERSION.SDK_INT,permission))return true;
        try{
            Method m=Context.class.getMethod("checkSelfPermission",String.class);
            Object res=m.invoke(ctx,permission);
            return res instanceof Integer&&((Integer)res)==0;
        }catch(Exception ignored){
            return true;
        }
    }

    static void requestPermissions(Activity activity,String[] permissions,int requestCode){
        if(activity==null||permissions==null||permissions.length==0||Build.VERSION.SDK_INT<23)return;
        try{
            Method m=Activity.class.getMethod("requestPermissions",String[].class,int.class);
            m.invoke(activity,permissions,requestCode);
        }catch(Exception ignored){}
    }

    static void ensureNotificationChannels(Context ctx){
        if(ctx==null||Build.VERSION.SDK_INT<26||channelsReady)return;
        try{
            NotificationManager nm=(NotificationManager)ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return;
            Class<?> chClass=Class.forName("android.app.NotificationChannel");
            Constructor<?> ctor=chClass.getConstructor(String.class,CharSequence.class,int.class);
            Method create=NotificationManager.class.getMethod("createNotificationChannel",chClass);
            // IMPORTANCE_HIGH=4, IMPORTANCE_DEFAULT=3
            create.invoke(nm,ctor.newInstance(CH_AI,"AI 任务与额度提醒",4));
            create.invoke(nm,ctor.newInstance(CH_TIMER,"番茄钟与倒计时",4));
            create.invoke(nm,ctor.newInstance(CH_HW,"硬件异常告警",4));
            channelsReady=true;
        }catch(Exception ignored){}
    }

    @SuppressWarnings("deprecation")
    static Notification.Builder newNotificationBuilder(Context ctx,String channelId){
        if(Build.VERSION.SDK_INT>=26&&channelId!=null&&!channelId.isEmpty()){
            ensureNotificationChannels(ctx);
            try{
                Constructor<Notification.Builder> ctor=Notification.Builder.class.getConstructor(Context.class,String.class);
                return ctor.newInstance(ctx,channelId);
            }catch(Exception ignored){}
        }
        return new Notification.Builder(ctx);
    }
}
