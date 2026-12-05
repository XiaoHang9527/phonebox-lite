package cn.duhang.phoneboxlite;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/**
 * Minimal zero-dependency read-only ContentProvider serving only the single verified update APK
 * so Android 7.0-15 PackageInstaller can install without FileUriExposedException or AndroidX.
 */
public final class UpdateFileProvider extends ContentProvider {
    static final String AUTHORITY="cn.duhang.phoneboxlite.updateprovider";
    static final String APK_MIME="application/vnd.android.package-archive";
    static final String APK_PATH="/apk/update.apk";

    static Uri apkUri(){
        return Uri.parse("content://"+AUTHORITY+APK_PATH);
    }

    static File internalApkFile(Context ctx){
        return new File(new File(ctx.getCacheDir(),"updates"),"update.apk");
    }

    static File externalApkFile(Context ctx){
        File ext=ctx.getExternalCacheDir();
        if(ext==null)return null;
        return new File(new File(ext,"updates"),"PhoneBox-Lite-update.apk");
    }

    @Override public boolean onCreate(){return true;}

    @Override public String getType(Uri uri){
        return uri!=null&&APK_PATH.equals(uri.getPath())?APK_MIME:null;
    }

    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] selectionArgs,String sortOrder){
        if(uri==null||!APK_PATH.equals(uri.getPath())||getContext()==null)return null;
        File f=internalApkFile(getContext());
        String[] cols=(projection==null||projection.length==0)?new String[]{"_display_name","_size"}:projection;
        MatrixCursor cursor=new MatrixCursor(cols,1);
        Object[] row=new Object[cols.length];
        for(int i=0;i<cols.length;i++){
            if("_display_name".equals(cols[i]))row[i]="PhoneBox-Lite-update.apk";
            else if("_size".equals(cols[i]))row[i]=f.exists()?f.length():0L;
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(uri==null||!APK_PATH.equals(uri.getPath())||getContext()==null)throw new FileNotFoundException("Invalid update URI");
        if(mode!=null&&!mode.equals("r"))throw new SecurityException("Read-only provider");
        File f=internalApkFile(getContext());
        if(!f.exists()||!f.isFile())throw new FileNotFoundException("Update APK not found");
        return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException("Read-only");}
    @Override public int delete(Uri uri,String selection,String[] selectionArgs){throw new UnsupportedOperationException("Read-only");}
    @Override public int update(Uri uri,ContentValues values,String selection,String[] selectionArgs){throw new UnsupportedOperationException("Read-only");}
}
