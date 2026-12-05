package cn.duhang.phoneboxlite;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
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
    static final String CH_UPDATE="phonebox_update";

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
            return false;
        }
    }

    static void requestPermissions(Activity activity,String[] permissions,int requestCode){
        if(activity==null||permissions==null||permissions.length==0||Build.VERSION.SDK_INT<23)return;
        try{
            Method m=Activity.class.getMethod("requestPermissions",String[].class,int.class);
            m.invoke(activity,permissions,requestCode);
        }catch(Exception ignored){}
    }

    static boolean notificationsEnabled(Context ctx){
        if(ctx==null||!hasPermission(ctx,PERM_POST_NOTIFICATIONS))return false;
        if(Build.VERSION.SDK_INT<24)return true;
        try{
            Object nm=ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm!=null&&Boolean.TRUE.equals(NotificationManager.class.getMethod("areNotificationsEnabled").invoke(nm));
        }catch(Exception ignored){return false;}
    }
    static void openNotificationSettings(Activity act){
        try{
            Intent in=new Intent("android.settings.APP_NOTIFICATION_SETTINGS");
            in.putExtra("android.provider.extra.APP_PACKAGE",act.getPackageName());
            in.putExtra("app_package",act.getPackageName());in.putExtra("app_uid",act.getApplicationInfo().uid);act.startActivity(in);
        }catch(Exception ignored){try{act.startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS",Uri.parse("package:"+act.getPackageName())));}catch(Exception ignored2){}}
    }
    static String channelId(String base,boolean sound,boolean vibrate){return base+"_v2_"+(sound?"s":"q")+(vibrate?"v":"n");}
    static String channelName(String base){return CH_AI.equals(base)?"AI 任务与额度提醒":CH_TIMER.equals(base)?"番茄钟与倒计时":CH_UPDATE.equals(base)?"应用在线更新":"硬件异常告警";}
    // The system owns the permission prompt for target SDK 26. Create quiet channels once at launch.
    static void ensureNotificationChannels(Context ctx){
        if(ctx==null||Build.VERSION.SDK_INT<26||channelsReady)return;
        try{for(String base:new String[]{CH_AI,CH_TIMER,CH_HW,CH_UPDATE})ensureChannel(ctx,base,false,false);channelsReady=true;}catch(Exception ignored){}
    }
    static void ensureChannel(Context ctx,String base,boolean sound,boolean vibrate)throws Exception{
        Object nm=ctx.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)throw new IllegalStateException("notification manager unavailable");
        Class<?> ch=Class.forName("android.app.NotificationChannel");
        Method get=NotificationManager.class.getMethod("getNotificationChannel",String.class);
        String id=channelId(base,sound,vibrate);if(get.invoke(nm,id)!=null)return; // never override user's channel settings
        Object obj=ch.getConstructor(String.class,CharSequence.class,int.class).newInstance(id,channelName(base)+(sound?" · 声音":" · 静音")+(vibrate?" · 振动":""),4);
        ch.getMethod("enableVibration",boolean.class).invoke(obj,vibrate);
        AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build();
        ch.getMethod("setSound",Uri.class,AudioAttributes.class).invoke(obj,sound?RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION):null,sound?attrs:null);
        NotificationManager.class.getMethod("createNotificationChannel",ch).invoke(nm,obj);
    }
    @SuppressWarnings("deprecation")
    static Notification.Builder newNotificationBuilder(Context ctx,String base,boolean sound,boolean vibrate)throws Exception{
        if(Build.VERSION.SDK_INT>=26){
            Object nm=ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            Object old=NotificationManager.class.getMethod("getNotificationChannel",String.class).invoke(nm,base);
            // Preserve an explicitly blocked legacy category during migration.
            if(old!=null&&Integer.valueOf(0).equals(old.getClass().getMethod("getImportance").invoke(old)))throw new IllegalStateException("legacy category disabled");
            ensureChannel(ctx,base,sound,vibrate);
            Constructor<Notification.Builder> ctor=Notification.Builder.class.getConstructor(Context.class,String.class);
            return ctor.newInstance(ctx,channelId(base,sound,vibrate));
        }
        return new Notification.Builder(ctx);
    }

    static boolean canRequestPackageInstalls(Context ctx){
        if(ctx==null||Build.VERSION.SDK_INT<26)return true;
        try{
            Object pm=ctx.getPackageManager();
            Object res=pm.getClass().getMethod("canRequestPackageInstalls").invoke(pm);
            return Boolean.TRUE.equals(res);
        }catch(Exception ignored){return true;}
    }

    static void openUnknownSourcesSettings(Activity act){
        if(act==null)return;
        try{
            Intent in=new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES",Uri.parse("package:"+act.getPackageName()));
            act.startActivity(in);
        }catch(Exception ignored){
            try{act.startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS",Uri.parse("package:"+act.getPackageName())));}catch(Exception ignored2){}
        }
    }

    static Intent buildInstallApkIntent(Context ctx,java.io.File internalApk,java.io.File externalApk){
        Intent in=new Intent(Intent.ACTION_VIEW);
        in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if(Build.VERSION.SDK_INT>=24){
            in.setDataAndType(UpdateFileProvider.apkUri(),UpdateFileProvider.APK_MIME);
            in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }else{
            java.io.File target=(externalApk!=null&&externalApk.exists())?externalApk:internalApk;
            in.setDataAndType(Uri.fromFile(target),UpdateFileProvider.APK_MIME);
        }
        return in;
    }
}
