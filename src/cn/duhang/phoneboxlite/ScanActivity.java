package cn.duhang.phoneboxlite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.util.EnumMap;
import java.util.Map;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("deprecation")
public final class ScanActivity extends Activity implements SurfaceHolder.Callback {
    private static final int REQ_CAMERA=2101;
    private Camera camera;
    private int width,height;
    private boolean surfaceReady,active,finishing=false,cameraAsked=false;
    private SurfaceHolder holder;
    private TextView tip;
    private final Handler ui=new Handler();
    private final ExecutorService decoder=Executors.newSingleThreadExecutor();
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|WindowManager.LayoutParams.FLAG_FULLSCREEN);
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        SurfaceView view=new SurfaceView(this);holder=view.getHolder();holder.addCallback(this);
        root.addView(view,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout banner=new LinearLayout(this);banner.setOrientation(LinearLayout.VERTICAL);
        banner.setPadding(dp(16),dp(16),dp(16),dp(16));banner.setBackgroundColor(0xdd142533);
        TextView title=new TextView(this);title.setText("扫描电脑配对码");title.setTextColor(Color.WHITE);title.setTextSize(22);banner.addView(title);
        tip=new TextView(this);tip.setText("在电脑 PhoneBox 设置中打开 Wi-Fi 配对，扫描第二个二维码（不是下载码）。");
        tip.setTextColor(0xffbdcddd);tip.setTextSize(14);tip.setPadding(0,dp(8),0,dp(8));banner.addView(tip);
        Button close=new Button(this);close.setText("取消 / 手动输入");close.setOnClickListener(new View.OnClickListener(){
            public void onClick(View v){finish();}
        });banner.addView(close);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);root.addView(banner,p);
        setContentView(root);
    }
    @Override protected void onResume(){super.onResume();active=true;startCamera();}
    @Override protected void onPause(){active=false;stopCamera();super.onPause();}
    @Override protected void onDestroy(){finishing=true;ui.removeCallbacksAndMessages(null);decoder.shutdownNow();stopCamera();super.onDestroy();}
    public void surfaceCreated(SurfaceHolder h){surfaceReady=true;startCamera();}
    public void surfaceChanged(SurfaceHolder h,int fmt,int w,int h2){surfaceReady=true;startCamera();}
    public void surfaceDestroyed(SurfaceHolder h){surfaceReady=false;stopCamera();}
    private void startCamera(){
        if(camera!=null||!surfaceReady||!active||finishing)return;
        if(!CompatHelper.hasPermission(this,CompatHelper.PERM_CAMERA)){
            tip.setText("需要相机权限以扫描配对二维码，或点击下方手动输入配对链接。");
            if(!cameraAsked){
                cameraAsked=true;
                CompatHelper.requestPermissions(this,new String[]{CompatHelper.PERM_CAMERA},REQ_CAMERA);
            }
            return;
        }
        try{
            int index=0;
            Camera.CameraInfo info=new Camera.CameraInfo();
            for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){index=i;break;}}
            Camera.getCameraInfo(index,info);camera=Camera.open(index);
            int rotation=getWindowManager().getDefaultDisplay().getRotation()*90;
            camera.setDisplayOrientation((info.orientation-rotation+360)%360);
            Camera.Parameters p=camera.getParameters();
            List<Camera.Size> sizes=p.getSupportedPreviewSizes();Camera.Size best=p.getPreviewSize();
            if(sizes!=null)for(Camera.Size size:sizes)if(size.width<=1280&&size.width>=640&&
                Math.abs(size.width-960)<Math.abs(best.width-960))best=size;
            p.setPreviewSize(best.width,best.height);List<String> modes=p.getSupportedFocusModes();
            if(modes!=null&&modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            else if(modes!=null&&modes.contains(Camera.Parameters.FOCUS_MODE_AUTO))p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            camera.setParameters(p);width=best.width;height=best.height;
            camera.setPreviewDisplay(holder);camera.startPreview();
            try{camera.autoFocus(null);}catch(Exception ignored){}
            nextFrame();
        }catch(Exception e){stopCamera();tip.setText("摄像头不可用。请返回并使用手动粘贴配对链接。");}
    }
    public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        if(requestCode==REQ_CAMERA){
            if(CompatHelper.allGranted(grantResults)){
                tip.setText("在电脑 PhoneBox 设置中打开 Wi-Fi 配对，扫描第二个二维码（不是下载码）。");
                startCamera();
            }else{
                tip.setText("未授予相机权限。请在系统设置允许相机，或点击下方手动粘贴配对链接。");
            }
        }
    }
    private void stopCamera(){
        Camera c=camera;camera=null;
        if(c!=null){try{c.setOneShotPreviewCallback(null);c.stopPreview();}catch(Exception ignored){}try{c.release();}catch(Exception ignored){}}
    }
    private void nextFrame(){
        if(camera==null||!active||finishing)return;
        try{
            camera.setOneShotPreviewCallback(new Camera.PreviewCallback(){
                public void onPreviewFrame(final byte[] data,Camera c){
                    final int w=width,h=height;
                    if(data==null||data.length<w*h){ui.postDelayed(new Runnable(){public void run(){nextFrame();}},250);return;}
                    decoder.execute(new Runnable(){public void run(){
                        String found=null;
                        try{
                            PlanarYUVLuminanceSource s=new PlanarYUVLuminanceSource(data,w,h,0,0,w,h,false);
                            Map<DecodeHintType,Object> hints=new EnumMap<DecodeHintType,Object>(DecodeHintType.class);
                            hints.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
                            found=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(s)),hints).getText();
                        }catch(Exception ignored){}
                        final String result=found;
                        ui.post(new Runnable(){public void run(){
                            if(!active||finishing)return;
                            if(result!=null){
                                try{
                                    PairLink.parse(result);finishing=true;
                                    setResult(RESULT_OK,new Intent().putExtra("link",result));finish();return;
                                }catch(Exception ignored){tip.setText("这不是配对二维码。请扫描电脑上的“配对手机”二维码。");}
                            }
                            ui.postDelayed(new Runnable(){public void run(){nextFrame();}},140);
                        }});
                    }});
                }
            });
        }catch(Exception e){tip.setText("扫码中断，请返回使用手动配对。");}
    }
}
