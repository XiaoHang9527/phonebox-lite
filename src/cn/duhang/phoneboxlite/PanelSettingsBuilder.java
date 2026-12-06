package cn.duhang.phoneboxlite;

import android.app.AlertDialog;
import android.content.*;
import android.view.View;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Extracted Settings screen builder to keep MainActivity concise and maintainable. */
final class PanelSettingsBuilder {
    static void build(final MainActivity act,LinearLayout body){
        LinearLayout pair=act.panel(body,"安全配对 · Wi-Fi");
        pair.addView(act.text(act.creds==null?"未配对。电脑需启用 PhoneBox Wi-Fi 服务。":"已配对："+act.creds.pc+"  /  "+act.creds.hosts.get(0)+":"+act.creds.port,14,MainActivity.FG,true));
        if(act.creds!=null){
            pair.addView(act.text("证书指纹："+act.creds.pin.substring(0,4).toUpperCase(Locale.US)+" "+act.creds.pin.substring(4,8).toUpperCase(Locale.US),12,MainActivity.MUTED,false));
            if(act.creds.hosts.size()>1){
                StringBuilder hs=new StringBuilder("已记地址（"+act.creds.hosts.size()+" 个）：");
                for(int i=0;i<act.creds.hosts.size();i++){if(i>0)hs.append("、");hs.append(act.creds.hosts.get(i));}
                pair.addView(act.text(hs.toString(),11,MainActivity.MUTED,false));
            }
        }
        act.settingsConnection=act.text("",12,MainActivity.MUTED,false);pair.addView(act.settingsConnection);act.header();act.gap(pair,5);
        LinearLayout r=act.row();
        Button scan=act.btn("扫描配对二维码",MainActivity.TEAL,new View.OnClickListener(){public void onClick(View v){if(!act.pairBusy)act.startActivityForResult(new Intent(act,ScanActivity.class),MainActivity.SCAN);}});
        Button paste=act.btn("手动粘贴配对链接",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.paste();}});
        act.weighted(r,scan,45,6);act.weighted(r,paste,45,0);pair.addView(r);
        if(act.creds!=null){
            act.addButton(pair,act.btn("自动查找局域网电脑（换网免重配）",MainActivity.TEAL,new View.OnClickListener(){public void onClick(View v){act.startLanDiscovery(true);}}));
            Switch autoLan=new Switch(act);autoLan.setText("切换局域网后自动查找已配对电脑");autoLan.setTextColor(MainActivity.FG);autoLan.setChecked(act.autoLanDiscovery);pair.addView(autoLan);
            autoLan.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.autoLanDiscovery=checked;act.prefs.edit().putBoolean("autoLanDiscovery",checked).apply();}});
            act.addButton(pair,act.btn("添加 / 更新电脑 IP（保留旧地址与证书）",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.address();}}));
            act.addButton(pair,act.btn("管理已记地址（"+act.creds.hosts.size()+" 个）",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.manageSavedHosts();}}));
            act.addButton(pair,act.btn("断开并清除本机配对",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.forget();}}));
        }
        pair.addView(act.text("电脑：127.0.0.1:8765 → General → Wi-Fi & Tailscale → 启用、保存、重启 → Pair a phone over Wi-Fi。扫描配对码，核对显示的 8 位指纹。",11,MainActivity.MUTED,false));

        LinearLayout screen=act.panel(body,"桌面显示");
        Switch awake=new Switch(act);awake.setText("面板前台保持屏幕常亮");awake.setTextColor(MainActivity.FG);awake.setChecked(act.keepAwake);screen.addView(awake);
        awake.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.keepAwake=checked;act.prefs.edit().putBoolean("awake",checked).apply();act.applyDisplay();}});
        act.addButton(screen,act.btn("屏幕方向："+act.orientationLabel(),MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.showOrientationPicker();}}));
        screen.addView(act.text("自动模式跟随手机传感器，横屏和竖屏模式固定方向。也可在仪表盘导航直接切换。",11,MainActivity.MUTED,false));
        final TextView light=act.text("面板亮度 "+act.brightness+"%",13,MainActivity.MUTED,false);screen.addView(light);
        SeekBar bar=new SeekBar(act);bar.setMax(90);bar.setProgress(act.brightness-10);screen.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){act.brightness=p+10;light.setText("面板亮度 "+act.brightness+"%");act.applyDisplay();}
            public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){act.prefs.edit().putInt("brightness",act.brightness).apply();}
        });

        LinearLayout runtime=act.panel(body,"常驻模式 · 自动化");
        Switch start=new Switch(act);start.setText("开机后自动启动（需 ROM 允许）");start.setTextColor(MainActivity.FG);start.setChecked(act.startOnBoot);runtime.addView(start);
        start.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.startOnBoot=checked;act.prefs.edit().putBoolean("startOnBoot",checked).apply();}});
        Switch follow=new Switch(act);follow.setText("跟随电脑轮播、闲置返回和夜间亮度");follow.setTextColor(MainActivity.FG);follow.setChecked(act.followAutomation);runtime.addView(follow);
        follow.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.followAutomation=checked;act.prefs.edit().putBoolean("followAutomation",checked).apply();act.undim();}});
        Switch pause=new Switch(act);pause.setText("暂停联网（手动诊断）");pause.setTextColor(MainActivity.FG);pause.setChecked(act.connectionPaused);runtime.addView(pause);
        pause.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.setConnectionPaused(checked);}});
        String cacheText=act.cachedAt>0?"本地布局缓存："+new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(new Date(act.cachedAt)):"尚未保存布局缓存";
        runtime.addView(act.text(cacheText+" · 不保存遥测数据和认证密钥。",11,MainActivity.MUTED,false));
        runtime.addView(act.text("自动恢复连接使用已配对地址；更换电脑 IP 时可在上面手动更新并验证证书。",11,MainActivity.MUTED,false));

        LinearLayout aiPanel=act.panel(body,"AI 提醒");
        Switch aiSwitch=new Switch(act);aiSwitch.setText("任务完成、等待输入及额度提醒");aiSwitch.setTextColor(MainActivity.FG);aiSwitch.setChecked(act.aiAlertsEnabled);aiPanel.addView(aiSwitch);
        aiSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.aiAlertsEnabled=checked;act.prefs.edit().putBoolean("aiAlertsEnabled",checked).apply();act.aiTracker.gap();if(checked)act.ensureNotificationPermission();}});
        aiPanel.addView(act.text("额度剩余 ≤20%、≤10%、0% 时按重置窗口提醒一次；只有应用前台并成功读取 Agent 数据时才检测。",11,MainActivity.MUTED,false));
        aiPanel.addView(act.text("Android 8+ 声音和振动由系统通知类别控制；Android 13+ 的首次授权由系统决定。",11,MainActivity.MUTED,false));
        act.addButton(aiPanel,act.btn("系统通知设置（"+(CompatHelper.notificationsEnabled(act)?"已启用":"未启用")+"）",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){CompatHelper.openNotificationSettings(act);}}));
        act.addButton(aiPanel,act.btn("本次运行提醒记录",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.showAiHistory();}}));

        LinearLayout monitor=act.panel(body,"硬件监控与历史");
        monitor.addView(act.text("最近24小时分钟均值保存在手机内部。仅前台且成功读取时记录；缺测不补值。",11,MainActivity.MUTED,false));
        act.addButton(monitor,act.btn("硬件异常提醒设置",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.configureHardwareAlerts();}}));
        act.addButton(monitor,act.btn("清除本机监控历史",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){
            act.showTracked(new AlertDialog.Builder(act).setTitle("清除监控历史？").setMessage("删除手机中保存的硬件监控历史，不影响电脑和布局。")
                .setNegativeButton("取消",null).setPositiveButton("清除",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                    act.clearMonitorHistory();
                }}).create());
        }}));

        LinearLayout maintenance=act.panel(body,"连接与省电");
        Switch eco=new Switch(act);eco.setText("夜间 / 自动调暗时低频采样");eco.setTextColor(MainActivity.FG);eco.setChecked(act.ecoMode);maintenance.addView(eco);
        eco.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.ecoMode=checked;act.prefs.edit().putBoolean("ecoMode",checked).apply();}});
        maintenance.addView(act.text("正常约2秒采样，自动调暗时约5秒；AI提醒仍持续检查。未显示的媒体组件不再额外轮询。",11,MainActivity.MUTED,false));
        act.addButton(maintenance,act.btn("连接与手机诊断",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.showDiagnostics();}}));

        LinearLayout maintenance2=act.panel(body,"在线更新 · 本机维护");
        Switch autoUpd=new Switch(act);autoUpd.setText("自动检查 GitHub 更新并提醒");autoUpd.setTextColor(MainActivity.FG);autoUpd.setChecked(act.autoCheckUpdates);maintenance2.addView(autoUpd);
        autoUpd.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){act.autoCheckUpdates=checked;act.prefs.edit().putBoolean("autoCheckUpdates",checked).apply();}});
        String updBtn=act.hasAvailableUpdate()?"发现新版本 v"+act.latestUpdate.version+"（点击更新）":"立即检查在线更新（GitHub）";
        act.addButton(maintenance2,act.btn(updBtn,act.hasAvailableUpdate()?MainActivity.TEAL:MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.checkForUpdates(true);}}));
        maintenance2.addView(act.text("更新源：github.com/"+PanelUpdater.REPO+"（HTTPS + SHA-256 校验，覆盖安装保留配对）。",11,MainActivity.MUTED,false));
        act.addButton(maintenance2,act.btn("无线维护（更新 / 电源）",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.openMaintenance();}}));

        LinearLayout about=act.panel(body,"PhoneBox Lite "+MainActivity.APP_VERSION);
        about.addView(act.text("独立原生客户端 · Android 5.0+，5.1 真机验证，其他系统待实测 · 不使用 WebView · 不需要 Root。数据来自 PhoneBox Agent 0.10.10；本地 HTTPS + SHA-256 证书指纹验证。仅支持局域网/Tailscale IPv4。",12,MainActivity.MUTED,false));
        Switch confirm=new Switch(act);confirm.setText("所有快捷指令执行前确认");confirm.setTextColor(MainActivity.FG);confirm.setChecked(act.confirmAllShortcuts);about.addView(confirm);
        confirm.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(CompoundButton b,boolean checked){
            act.confirmAllShortcuts=checked;act.prefs.edit().putBoolean("confirmAllShortcuts",checked).apply();
        }});
        about.addView(act.text("常用快捷键直接执行；锁屏、熄屏、电源控制、长按及未知自定义指令始终确认。",11,MainActivity.MUTED,false));
        act.addButton(about,act.btn("立即重新连接",MainActivity.BOX,new View.OnClickListener(){public void onClick(View v){act.reconnectNow();}}));
    }
}
