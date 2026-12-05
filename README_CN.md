# PhoneBox Lite

[English](README.md) | [更新日志](CHANGELOG.md) | [安全说明](SECURITY.md)

面向老旧 Android 设备（`minSdk 21` / Android 5.0+）的轻量级、**零 WebView** 原生 [PhoneBox](https://github.com/ersinkoc/phonebox) 兼容客户端。使用纯 Java 与 Android Canvas 实现全部页面与组件渲染，无需升级系统 WebView，无需 Root，无需改动原版电脑端 PhoneBox Agent（`v0.10.10`）。

> **项目定位**：PhoneBox Lite 是独立第三方兼容客户端，优先保证老旧手机 24/7 桌面常驻的流畅度、稳定性与安全性，不追求与原版网页界面像素级一致。

## 核心特性

- **极致轻量与低功耗**：APK 仅约 400 KB，无重型前端框架；支持按需重绘门控（静态/轮询卡片跳过 1 秒无效刷新）、Shader 缓存与零分配绘图路径，显著降低老设备发热与 GC 压力。
- **直接同步电脑 Pages 编辑器**：原生解析横竖屏网格、主题、壁纸、图标、字体与边框样式：
  - **时间与常驻**：`clock`（支持内嵌实时天气行）、`analog`、`worldclock`、`calendar`、`progress`、纯黑 **夜间极简时钟（AOD）** 与 2 分钟防烧屏像素微移（`pixelShift`）。
  - **天气、天文与空气质量**：`weather`、`forecast`（7 天预报与未来几小时，自适应竖排列表/横排分栏）、`sun`（日出日落日照弧线、剩余日照与 UV）、`moon`（Canvas 矢量月相盘与下次满月/新月倒数）、`air` / `airquality`（欧标 AQI、PM2.5/PM10/O₃/NO₂）。全部采用 Canvas 原生矢量图标，并内置官方 ISRG Root X1/X2 根证书组合系统信任库，让 Android 5.0/5.1 也能安全直连 Open-Meteo（TLS 1.2 + 标准主机名校验）。
  - **电脑硬件监控**：`stat`、`chart`、`gauge`、`gpu`、`meters`、`processes` / `topprocs`、`battery`、`batteries`；点击卡片查看 15 分钟实时曲线与 24 小时本地分钟均值存档，支持持续超限阈值提醒。
  - **AI 工作台**：`quotas` / `codexbar` / `quotaring`、`sessions`、`github`；带数据新鲜度标识、会话详情弹窗、任务状态与低额度分级提醒。
  - **媒体与音频**：`media`（封面 + 动态环境取色 `artTint`、客户端 1 秒平滑进度插值、进度条点按/拖动跳转、±5% 步进音量）、`media-seek`、`media-modes`（随机/循环）、`volume`、`audio-mixer`、`app-volume`、`device-volume`、`audio-meter`。
  - **股票行情**：`stocks`（支持价格列表与 `行×列` 分时图网格、红涨绿跌/绿涨红跌、A股/港股全天时间轴与昨收 0% 虚线基准）。
  - **效率工具与电脑快控**：`pomodoro`、`focushistory`（7 天专注柱状图）、`countdown`、`timer`、`stopwatch`、`counter`、`checklist`、`note` / `label` / `text`、`shortcuts`、`button`、`apps`、`pagebuttons`、`audio-outputs`、`audio-inputs`、`power-plans`、`brightness`（DDC/CI 亮度步进）、`desktops`（虚拟桌面）、`system-keys`（锁屏/熄屏，二次确认）、`power-controls`（睡眠/重启/关机，租约+二次确认），以及场景固定与最多 5 步组合快捷指令。
- **安全边界清晰**：一次性二维码/链接配对，TLS 1.2 + X.509 证书 SHA-256 指纹强绑定，Bearer Token 私有存储，离线/忙碌禁用控制，高风险操作弹窗确认，`POST` 指令绝不自动重放。

## 兼容性矩阵

| 组件 | 支持范围 | 实测环境 |
| --- | --- | --- |
| Android 系统 | Android 5.0–15（API 21+，`targetSdk 26`，自动适配通知通道与运行时权限） | Android 5.1 / Flyme 4.5（1920×1080） |
| 电脑端 Agent | 原版 PhoneBox Agent v0.10.x（无需改动） | PhoneBox Agent v0.10.10（Windows x64） |
| 网络连接 | 可信局域网 / Tailscale IPv4 HTTPS | 2.4 GHz Wi-Fi 局域网 |
| WebView / Root / USB | **均不需要** | 独立无线运行 |

## 快速开始

1. **电脑端**：运行原版 PhoneBox Agent，访问 `http://127.0.0.1:8765` 编辑 **Pages**、**Shortcuts**，并在 **General → Wi-Fi & Tailscale** 中启用无线配对。
2. **手机端**：安装 APK，进入 **设置 → 扫描配对二维码**（或手动粘贴配对链接），核对 8 位证书指纹一致后完成配对。
3. **版本升级**：覆盖安装同包名、同签名 APK 即可保留配对与本地历史记录，请勿先卸载。

## 构建与测试

```powershell
# 运行全部 20 组自动化单元测试（906 项断言）
.\test-windows.ps1 -ToolchainRoot <工具链目录>

# 构建并校验签名 APK（Windows）
.\build-windows.ps1 -ToolchainRoot <工具链目录>
```

Linux / macOS 下可使用 `./build.sh` 与 `./tests/run-tests.sh`。本仓库不含任何私钥与签名密码文件，首次本地构建会在 `signing/`（已加入 `.gitignore`）自动生成签名密钥，请妥善备份以便后续覆盖升级。

## 许可证与第三方声明

- 本项目遵循 [MIT License](LICENSE)。
- 兼容 [PhoneBox](https://github.com/ersinkoc/phonebox)（MIT License，见 [licenses/PhoneBox-MIT.txt](licenses/PhoneBox-MIT.txt)）。
- 二维码扫描使用 ZXing Core 3.5.3（Apache 2.0，见 [licenses/ZXing-Apache-2.0.txt](licenses/ZXing-Apache-2.0.txt) 与 [licenses/THIRD-PARTY-NOTICES.txt](licenses/THIRD-PARTY-NOTICES.txt)）。
