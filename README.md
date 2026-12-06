# PhoneBox Lite

[English](README_EN.md) | [下载安装包](https://github.com/XiaoHang9527/phonebox-lite/releases/latest) | [更新日志](CHANGELOG.md) | [安全说明](SECURITY.md)

面向老旧 Android 设备（`minSdk 21` / Android 5.0+）的轻量级、**零 WebView** 原生 [PhoneBox](https://github.com/ersinkoc/phonebox) 兼容客户端。使用纯 Java 与 Android Canvas 实现全部页面与组件渲染，无需升级系统 WebView，无需 Root，无需改动原版电脑端 PhoneBox Agent（`v0.10.10`）。

> **项目定位**：PhoneBox Lite 是独立第三方兼容客户端，优先保证老旧手机 24/7 桌面常驻的流畅度、稳定性与安全性，不追求与原版网页界面像素级一致。

## 核心特性

- **轻量与按需渲染**：APK 仅约 400 KB，无重型前端框架；支持按需重绘门控（静态/轮询卡片跳过 1 秒无效刷新）、Shader 缓存、绘图对象复用与天文分钟缓存；长期功耗和 GC 改善仍需实测。
- **直接同步电脑 Pages 编辑器**：原生解析横竖屏网格、主题、壁纸、图标、字体与边框样式：
  - **时间与常驻**：`clock`（支持内嵌实时天气行）、`analog`、`worldclock`、`calendar`、`progress`、纯黑 **夜间极简时钟（AOD）** 与 2 分钟防烧屏像素微移（`pixelShift`）。
  - **天气、天文与空气质量**：`weather`、`forecast`（7 天预报与未来几小时，自适应竖排列表/横排分栏）、`sun`（日出日落日照弧线、剩余日照与 UV）、`moon`（Canvas 矢量月相盘与下次满月/新月倒数）、`air` / `airquality`（欧标 AQI、PM2.5/PM10/O₃/NO₂）。全部采用 Canvas 原生矢量图标，并内置官方 ISRG Root X1/X2 根证书组合系统信任库，让 Android 5.0/5.1 也能安全直连 Open-Meteo（TLS 1.2 + 标准主机名校验）。
  - **电脑硬件监控**：`stat`、`chart`、`gauge`、`gpu`、`meters`、`processes` / `topprocs`、`battery`、`batteries`；点击卡片查看 15 分钟实时曲线与 24 小时本地分钟均值存档，支持持续超限阈值提醒。
  - **AI 工作台**：`quotas` / `codexbar` / `quotaring`、`sessions`、`github`；带数据新鲜度标识、会话详情弹窗、任务状态与低额度分级提醒。
  - **媒体与音频**：`media`（封面 + 动态环境取色 `artTint`、客户端 1 秒平滑进度插值、进度条点按/拖动跳转、±5% 步进音量）、`media-seek`、`media-modes`（随机/循环）、`volume`、`audio-mixer`、`app-volume`、`device-volume`、`audio-meter`。
  - **股票行情**：`stocks`（支持价格列表与 `行×列` 分时图网格、红涨绿跌/绿涨红跌、A股/港股全天时间轴与昨收 0% 虚线基准）。
  - **效率工具与电脑快控**：`pomodoro`、`focushistory`（7 天专注柱状图）、`countdown`、`timer`、`stopwatch`、`counter`、`checklist`、`note` / `label` / `text`、`shortcuts`、`button`、`apps`、`pagebuttons`、`audio-outputs`、`audio-inputs`、`power-plans`、`brightness`（DDC/CI 亮度步进）、`desktops`（虚拟桌面）、`system-keys`（锁屏/熄屏，二次确认）、`power-controls`（睡眠/重启/关机，租约+二次确认），以及场景固定与最多 5 步组合快捷指令。
- **安全边界清晰**：一次性二维码/链接配对，TLS 1.2 + X.509 证书 SHA-256 指纹强绑定，Bearer Token 私有存储，离线/忙碌禁用控制，高风险操作弹窗确认，`POST` 指令绝不自动重放。
- **GitHub 在线更新与自动提醒（v2.4.0）**：内置官方现代根证书（Sectigo E46 / USERTrust / DigiCert G2 / ISRG X1/X2）组合系统信任库，Android 5.0–15 均可安全直连 GitHub Releases 自动检测新版本、弹窗与系统通知提醒、带进度条下载、SHA-256 完整校验并一键拉起覆盖安装。
- **跨局域网换网免重配（v2.5.0）**：同一台电脑在家与公司之间切换局域网时无需重新扫码配对；支持最多记住 8 个历史局域网地址并自动置顶活跃 IP；当已记地址均不可达且设备处于 Wi-Fi 局域网时，自动并发探测当前 `/24` 网段并先通过 **TLS 1.2 X.509 SHA-256 证书指纹强校验**识别目标电脑（未通过指纹校验绝不发送 Bearer Token），识别成功后自动追加新 IP 并无缝续连。

## 兼容性矩阵

| 组件 | 支持范围 | 实测环境 |
| --- | --- | --- |
| Android 系统 | 设计兼容 Android 5.0–15（API 21+，`targetSdk 26`）；除 5.1 外的版本待真机验证 | Android 5.1 / Flyme 4.5（1920×1080） |
| 电脑端 Agent | 原版 PhoneBox Agent v0.10.10（其他版本待验证） | PhoneBox Agent v0.10.10（Windows x64） |
| 网络连接 | 可信局域网 / Tailscale IPv4 HTTPS | 2.4 GHz Wi-Fi 局域网 |
| WebView / Root / USB | **均不需要** | 独立无线运行 |

## 快速开始

1. **电脑端**：运行原版 PhoneBox Agent，访问 `http://127.0.0.1:8765` 编辑 **Pages**、**Shortcuts**，并在 **General → Wi-Fi & Tailscale** 中启用无线配对。
2. **手机端**：从 [Releases](https://github.com/XiaoHang9527/phonebox-lite/releases/latest) 下载 APK，安装后进入 **设置 → 扫描配对二维码**（或手动粘贴配对链接），核对 8 位证书指纹一致后完成配对。
3. **版本升级**：覆盖安装同包名、同签名 APK 即可保留配对与本地历史记录，请勿先卸载。

## 构建与测试

```powershell
# 运行全部 24 组自动化单元测试（1,077 项断言）
.\test-windows.ps1 -ToolchainRoot <工具链目录>

# 构建并校验签名 APK（Windows）
.\build-windows.ps1 -ToolchainRoot <工具链目录>
```

Linux / macOS 下需配置 `JAVA_HOME`、`SDK_PLATFORM`（android.jar 路径）、`ANDROID_BUILD_TOOLS`（构建工具目录）及 `JSON_JAR`（测试依赖），使用 `bash build.sh` 与 `bash tests/run-tests.sh`。本仓库不含任何私钥与签名密码文件，首次本地构建会在 `signing/`（已加入 `.gitignore`）自动生成签名密钥，请妥善备份以便后续覆盖升级。本地自签名 APK 无法覆盖维护者签名的发行版；卸载会清除应用数据。

### V2.3.1 稳定性修复与发布

- 统一生成、验证 APK 版本、签名、校验文件与 ZIP；安装脚本严格校验版本对应哈希。
- 电源租约至少等待 1.7 秒，支持取消，执行前重新验证电脑配置/授权；不自动重试。自动化测试使用模拟传输，不操作真实电脑电源。
- Android 8+ 通知按声振设置创建通道；Android 13+ 在目标 API 26 下由系统决定授权时机，可从设置进入系统通知设置。
- 日照按城市时区和日期更新，分钟缓存；按稳定 ID 验证显示器与设备有效性，所有弹窗统一关闭清理。

```powershell
.\Publish-Release.ps1 -ToolchainRoot <工具链目录>
.\Measure-PhoneBox-Lite.ps1 -Device <ADB设备序列号> -DurationMinutes 60 -IntervalSeconds 60
```

全量单元测试需要 `json-test.jar`；长测脚本只采样，不修改手机设置，尚需完成 24/72 小时运行实测。

## 许可证与第三方声明

- 本项目遵循 [MIT License](LICENSE)。
- 兼容 [PhoneBox](https://github.com/ersinkoc/phonebox)（MIT License，见 [licenses/PhoneBox-MIT.txt](licenses/PhoneBox-MIT.txt)）。
- 二维码扫描使用 ZXing Core 3.5.3（Apache 2.0，见 [licenses/ZXing-Apache-2.0.txt](licenses/ZXing-Apache-2.0.txt) 与 [licenses/THIRD-PARTY-NOTICES.txt](licenses/THIRD-PARTY-NOTICES.txt)）。

## V2.3.2 屏幕方向

仪表盘导航与设置页均提供自动（手机传感器）、锁定横屏和锁定竖屏。覆盖升级保留旧偏好，选择即时生效并持久化，不改变手机系统全局旋转设置。
