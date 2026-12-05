package cn.duhang.phoneboxlite;

public final class CompatTest {
    private static int checks;
    private static void eq(Object a,Object b,String m){if(a==null?b!=null:!a.equals(b))throw new AssertionError(m+": "+a+" != "+b);checks++;}
    private static void ok(boolean c,String m){if(!c)throw new AssertionError(m);checks++;}

    public static void main(String[] args){
        // Runtime permission gating by API level
        ok(!CompatHelper.needsRuntimePermission(21,CompatHelper.PERM_CAMERA),"API 21 needs no runtime camera permission");
        ok(!CompatHelper.needsRuntimePermission(22,CompatHelper.PERM_CAMERA),"API 22 needs no runtime camera permission");
        ok(CompatHelper.needsRuntimePermission(23,CompatHelper.PERM_CAMERA),"API 23 requires runtime camera permission");
        ok(CompatHelper.needsRuntimePermission(34,CompatHelper.PERM_CAMERA),"API 34 requires runtime camera permission");

        ok(!CompatHelper.needsRuntimePermission(22,CompatHelper.PERM_POST_NOTIFICATIONS),"API 22 needs no POST_NOTIFICATIONS");
        ok(!CompatHelper.needsRuntimePermission(32,CompatHelper.PERM_POST_NOTIFICATIONS),"API 32 needs no POST_NOTIFICATIONS");
        ok(CompatHelper.needsRuntimePermission(33,CompatHelper.PERM_POST_NOTIFICATIONS),"API 33 requires POST_NOTIFICATIONS");
        ok(CompatHelper.needsRuntimePermission(35,CompatHelper.PERM_POST_NOTIFICATIONS),"API 35 requires POST_NOTIFICATIONS");
        ok(!CompatHelper.needsRuntimePermission(34,""),"empty permission needs no prompt");

        // PendingIntent FLAG_IMMUTABLE compatibility
        int base=0x08000000; // FLAG_UPDATE_CURRENT
        eq(CompatHelper.pendingIntentFlags(base,21),base,"API 21 keeps base PendingIntent flags");
        eq(CompatHelper.pendingIntentFlags(base,22),base,"API 22 keeps base PendingIntent flags");
        eq(CompatHelper.pendingIntentFlags(base,23),base|CompatHelper.FLAG_IMMUTABLE,"API 23+ adds FLAG_IMMUTABLE");
        eq(CompatHelper.pendingIntentFlags(base,34),base|CompatHelper.FLAG_IMMUTABLE,"API 34 adds FLAG_IMMUTABLE");

        // Grant result verification
        ok(!CompatHelper.allGranted(null),"null grant array -> false");
        ok(!CompatHelper.allGranted(new int[0]),"empty grant array -> false");
        ok(CompatHelper.allGranted(new int[]{0}),"single granted -> true");
        ok(CompatHelper.allGranted(new int[]{0,0}),"all granted -> true");
        ok(!CompatHelper.allGranted(new int[]{0,-1}),"partial denied -> false");

        // Channel IDs non-empty and distinct
        ok(!CompatHelper.CH_AI.equals(CompatHelper.CH_TIMER)&&!CompatHelper.CH_TIMER.equals(CompatHelper.CH_HW),"distinct notification channel IDs");

        System.out.println("CompatTest: "+checks+" assertions passed");
    }
}
