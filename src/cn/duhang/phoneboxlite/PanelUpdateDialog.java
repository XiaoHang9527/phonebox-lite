package cn.duhang.phoneboxlite;

import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.*;
import java.io.File;

/**
 * Native update prompt, download progress bar, SHA-256 verification, and Android 5-15 installer UI.
 */
final class PanelUpdateDialog {
    static void showUpdateAvailable(final MainActivity act,final PanelUpdater.ReleaseInfo info,final boolean manual){
        if(act.isFinishing()||act.isDestroyedSafe()||info==null)return;
        LinearLayout box=UiKit.column(act);
        box.setPadding(UiKit.dp(act,16),UiKit.dp(act,10),UiKit.dp(act,16),UiKit.dp(act,6));
        box.addView(UiKit.text(act,"当前版本：v"+MainActivity.APP_VERSION+"  →  最新版本：v"+info.version,14,MainActivity.TEAL,true));
        String meta="安装包："+info.apkName+"（"+PanelUpdater.formatBytes(info.apkSize)
            +(info.expectedSha256.isEmpty()?"":" · SHA-256 校验")+"）";
        box.addView(UiKit.text(act,meta,12,MainActivity.MUTED,false));
        UiKit.gap(act,box,6);
        if(!info.notes.isEmpty()){
            box.addView(UiKit.text(act,"更新内容：",12,MainActivity.FG,true));
            box.addView(UiKit.text(act,info.notes,12,MainActivity.MUTED,false));
            UiKit.gap(act,box,6);
        }
        box.addView(UiKit.text(act,"将直接覆盖升级并保留原有配对与历史数据，请勿先卸载旧版本。",11,MainActivity.YELLOW,false));
        UiKit.gap(act,box,4);
        UiKit.addButton(act,box,UiKit.btn(act,"浏览器打开 GitHub Release 页面",MainActivity.BOX,new View.OnClickListener(){
            public void onClick(View v){openBrowser(act,info.htmlUrl);}
        }));

        ScrollView sc=new ScrollView(act);
        sc.addView(box);
        AlertDialog.Builder b=new AlertDialog.Builder(act)
            .setTitle("发现新版本 v"+info.version)
            .setView(sc)
            .setPositiveButton("立即下载更新",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){startDownloadFlow(act,info);}
            })
            .setNegativeButton("稍后提醒",null);
        if(!manual){
            b.setNeutralButton("忽略此版本",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){act.ignoreUpdateVersion(info.version);}
            });
        }
        act.showTracked(b.create());
    }

    static void startDownloadFlow(final MainActivity act,final PanelUpdater.ReleaseInfo info){
        if(!CompatHelper.canRequestPackageInstalls(act)){
            act.showTracked(new AlertDialog.Builder(act)
                .setTitle("需要允许安装更新")
                .setMessage("Android 8.0 及以上系统需要先为 PhoneBox Lite 开启「允许安装未知应用」，才能拉起在线升级安装界面。")
                .setPositiveButton("前往开启",new DialogInterface.OnClickListener(){
                    public void onClick(DialogInterface d,int w){CompatHelper.openUnknownSourcesSettings(act);}
                })
                .setNeutralButton("先下载安装包",new DialogInterface.OnClickListener(){
                    public void onClick(DialogInterface d,int w){downloadAndInstall(act,info);}
                })
                .setNegativeButton("取消",null)
                .create());
            return;
        }
        downloadAndInstall(act,info);
    }

    private static void downloadAndInstall(final MainActivity act,final PanelUpdater.ReleaseInfo info){
        if(act.isFinishing()||act.isDestroyedSafe()||info==null)return;
        final UpdateClient.CancelFlag cancel=new UpdateClient.CancelFlag();
        LinearLayout box=UiKit.column(act);
        box.setPadding(UiKit.dp(act,18),UiKit.dp(act,14),UiKit.dp(act,18),UiKit.dp(act,8));
        final TextView status=UiKit.text(act,"正在连接 GitHub 下载 v"+info.version+"…",13,MainActivity.FG,false);
        box.addView(status);
        UiKit.gap(act,box,8);
        final ProgressBar bar=new ProgressBar(act,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(true);
        box.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        UiKit.gap(act,box,6);
        final TextView detail=UiKit.text(act,"来源：github.com/"+PanelUpdater.REPO,11,MainActivity.MUTED,false);
        box.addView(detail);

        final AlertDialog dlg=new AlertDialog.Builder(act)
            .setTitle("正在下载更新")
            .setView(box)
            .setCancelable(false)
            .setNegativeButton("取消",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){cancel.cancelled=true;}
            })
            .create();
        act.showTracked(dlg,new Runnable(){public void run(){cancel.cancelled=true;}});

        final File internalApk=UpdateFileProvider.internalApkFile(act);
        final File externalApk=UpdateFileProvider.externalApkFile(act);
        act.updateWorker.execute(new Runnable(){public void run(){
            try{
                String sha=UpdateClient.downloadApk(info,internalApk,MainActivity.APP_VERSION,cancel,new UpdateClient.ProgressListener(){
                    public void onProgress(final long downloaded,final long total){
                        act.ui.post(new Runnable(){public void run(){
                            if(!dlg.isShowing()||act.isDestroyedSafe())return;
                            if(total>0){
                                int pct=(int)Math.min(100L,(downloaded*100L)/total);
                                bar.setIndeterminate(false);
                                bar.setProgress(pct);
                                status.setText("正在下载 v"+info.version+"（"+pct+"%）");
                                detail.setText(PanelUpdater.formatBytes(downloaded)+" / "+PanelUpdater.formatBytes(total));
                            }else{
                                status.setText("正在下载 v"+info.version+"…");
                                detail.setText("已下载 "+PanelUpdater.formatBytes(downloaded));
                            }
                        }});
                    }
                });
                if(Build.VERSION.SDK_INT<24&&externalApk!=null){
                    UpdateClient.copyFile(internalApk,externalApk);
                }
                final String verifiedSha=sha;
                act.ui.post(new Runnable(){public void run(){
                    if(act.isDestroyedSafe())return;
                    act.dismissActiveDialog();
                    act.toast("校验通过 ("+verifiedSha.substring(0,8)+")，正在启动安装器");
                    try{
                        Intent in=CompatHelper.buildInstallApkIntent(act,internalApk,externalApk);
                        act.startActivity(in);
                    }catch(Exception ex){
                        showDownloadFailed(act,info,"无法启动系统安装器："+ex.getMessage());
                    }
                }});
            }catch(final Exception ex){
                act.ui.post(new Runnable(){public void run(){
                    if(act.isDestroyedSafe())return;
                    act.dismissActiveDialog();
                    if(cancel.cancelled){act.toast("已取消更新下载");return;}
                    String msg=ex.getMessage()==null?"下载失败，请检查手机外网连接":ex.getMessage();
                    showDownloadFailed(act,info,msg);
                }});
            }
        }});
    }

    private static void showDownloadFailed(final MainActivity act,final PanelUpdater.ReleaseInfo info,String msg){
        act.showTracked(new AlertDialog.Builder(act)
            .setTitle("在线更新失败")
            .setMessage(msg+"\n\n若当前网络访问 GitHub 较慢，可点击下方重试或使用浏览器下载。")
            .setPositiveButton("重试",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){downloadAndInstall(act,info);}
            })
            .setNeutralButton("浏览器下载",new DialogInterface.OnClickListener(){
                public void onClick(DialogInterface d,int w){openBrowser(act,info.htmlUrl);}
            })
            .setNegativeButton("关闭",null)
            .create());
    }

    static void openBrowser(MainActivity act,String url){
        try{
            Intent in=new Intent(Intent.ACTION_VIEW,Uri.parse(url));
            in.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(in);
        }catch(Exception e){
            act.toast("未找到可用浏览器");
        }
    }
}
