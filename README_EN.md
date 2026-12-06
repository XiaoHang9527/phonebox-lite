# PhoneBox Lite

[中文说明](README.md) | [Download APK](https://github.com/XiaoHang9527/phonebox-lite/releases/latest) | [Changelog](CHANGELOG.md) | [Security](SECURITY.md)

A lightweight, **zero-WebView** native Android client (`minSdk 21` / Android 5.0+) compatible with the [PhoneBox](https://github.com/ersinkoc/phonebox) desktop Agent (`v0.10.10`). Built in pure Java & Android Canvas so old Android phones and tablets can serve as reliable 24/7 desk dashboards without outdated Chromium/WebView crashes.

> **Disclaimer**: PhoneBox Lite is an independent third-party client compatible with the official PhoneBox Agent protocol. It does not modify the desktop Agent and does not aim for pixel-identical parity with the official WebView frontend.

## Highlights

- **Tiny & Fast**: ~400 KB APK, zero third-party UI frameworks, selective 1 Hz redraw gating, cached `LinearGradient` shaders, and reused drawing objects and minute-cached sky calculations; long-run performance still requires measurement.
- **Native Widget Rendering**: Syncs directly with PhoneBox Agent's `Pages` editor (`landscape` & `portrait` grids, themes, wallpapers, icons, fonts, borders):
  - **Time & Ambient**: `clock` (with integrated live weather line), `analog`, `worldclock`, `calendar`, `progress`, pure-black **AOD night clock** with 2-minute anti-burn-in `pixelShift`.
  - **Weather, Sky & Air Quality**: `weather`, `forecast` (7-day daily & hourly adaptive layout), `sun` (solar daylight arc, sunrise/sunset, UV index & moon summary), `moon` (vector lunar phase disc & countdown), `air` / `airquality` (European AQI, PM2.5/PM10/O₃/NO₂). Uses native Canvas vector icons and bundles official ISRG Root X1/X2 alongside the system trust store so Android 5.0/5.1 connects securely to Open-Meteo over TLS 1.2.
  - **PC Monitoring**: `stat`, `chart`, `gauge`, `gpu`, `meters`, `processes` / `topprocs`, `battery`, `batteries` — plus interactive 15-minute live history, 24-hour per-minute local archive, and configurable threshold alerts.
  - **AI Workbench**: `quotas` / `codexbar` / `quotaring`, `sessions`, `github` — with freshness badges, session detail modal, and tiered low-quota / task-completion notifications.
  - **Media & Audio**: `media` (album art + dynamic `artTint` background wash, live 1s progress extrapolation, interactive tap/drag seek bar, ±5% step volume buttons), `media-seek`, `media-modes` (shuffle/repeat), `volume`, `audio-mixer`, `app-volume`, `device-volume`, `audio-meter`.
  - **Stocks**: `stocks` — both price list mode and intraday `rows × cols` chart grid (`red-up` / `green-up`, market-hours X-axis for A-shares/HK, dashed previous-close baseline).
  - **Productivity & Control Deck**: `pomodoro`, `focushistory` (7-day focus chart), `countdown`, `timer`, `stopwatch`, `counter`, `checklist`, `note` / `label` / `text`, `shortcuts`, `button`, `apps`, `pagebuttons`, `audio-outputs`, `audio-inputs`, `power-plans`, `brightness` (DDC/CI monitors), `desktops`, `system-keys` (lock/display off with confirmation), `power-controls` (two-step lease-armed sleep/restart/shutdown with confirmation), plus scene pinning and 5-step combo macros.
- **Security First**: One-time QR/link LAN pairing with exact SHA-256 X.509 certificate pinning over TLS 1.2, Bearer token in private storage, explicit confirmation for sensitive actions, and no automatic `POST` replay.
- **GitHub Online Updater (v2.4.0)**: Automatic background check against GitHub Releases (`XiaoHang9527/phonebox-lite`) with update dialog & notification reminders, bundled official Root CAs for Android 5.0/5.1 TLS 1.2, streaming SHA-256 verification before install, and zero-dependency `UpdateFileProvider` support for Android 5.0–15 overwrite upgrades.
- **Seamless Cross-LAN Auto-Reconnection (v2.5.0)**: Move the same paired laptop between home and office LANs without re-scanning QR codes. Remembers up to 8 historical LAN IPs (auto-promoting the active host) and automatically discovers the paired computer on the current `/24` Wi-Fi subnet using strict TLS 1.2 X.509 SHA-256 certificate pinning — zero HTTP requests or Bearer tokens are ever sent unless the exact certificate pin matches first.

## Compatibility Matrix

| Component | Supported Range | Verified Environment |
| --- | --- | --- |
| Android OS | Designed for Android 5.0–15 (API 21+, `targetSdk 26`); versions other than 5.1 not yet device-verified | Android 5.1 / Flyme 4.5 (ARM64, 1920×1080) |
| PhoneBox Desktop Agent | v0.10.10 (unmodified official binary; other versions not verified) | PhoneBox Agent v0.10.10 (Windows x64) |
| Network | Trusted LAN / Tailscale IPv4 HTTPS | 2.4 GHz Wi-Fi LAN |
| WebView / Root / USB | **Not required** | Standalone Wi-Fi operation |

## Quick Start

1. **Computer**: Run the official PhoneBox Agent and open `http://127.0.0.1:8765` to configure **Pages**, **Shortcuts**, and enable **Wi-Fi & Tailscale** pairing.
2. **Phone**: Download `PhoneBox-Lite-2.5.0.apk` from [Releases](https://github.com/XiaoHang9527/phonebox-lite/releases/latest), install it, open **Settings → Scan Pairing QR Code** (or paste the pairing link), and verify the 8-character SHA-256 fingerprint matches your computer.
3. **Upgrading**: Always overwrite-install an APK signed with the **same signing key** to preserve existing pairing credentials and local archives.

## Building & Testing

### Prerequisites
- JDK 11+ (tested with Temurin JDK 17)
- Android SDK `build-tools` (`aapt`, `d8`, `zipalign`, `apksigner`) and `android.jar` (API 21+)
- Required for full JVM JSON tests: `org.json` (`json-test.jar`) placed in `<ToolchainRoot>`

### Run Unit Tests (Windows PowerShell)
```powershell
.\test-windows.ps1 -ToolchainRoot <path-to-toolchain>
```
Runs 24 unit test suites covering geometry, controls, formatting, runtime automation, AI alerts, telemetry, 24h archive, diagnostics, scenes, SDK-gated compatibility helpers, layout parsing, weather/ISRG TLS, media progress interpolation, pomodoro/focus history, display guard, air quality, desk tools, stocks, sky/moon phase, control deck widgets, simulated power lease timing, orientation preference migration, GitHub online updater verification, and certificate-pinned cross-LAN discovery (1,077 assertions).

### Build Signed APK
```powershell
# Windows
.\build-windows.ps1 -ToolchainRoot <path-to-toolchain>

# Linux / macOS (Bash and Android SDK required; set the paths below)
bash build.sh
```
> Signing keys (`signing/phonebox-lite.p12` and `signing/password.txt`) are generated locally on first build and are git-ignored. Back up your private signing key securely if you want seamless future upgrades.

On Linux/macOS, set `JAVA_HOME`, `SDK_PLATFORM` (the path to `android.jar`), `ANDROID_BUILD_TOOLS` (the directory containing `aapt`, `zipalign`, and `lib/d8.jar`), and `JSON_JAR` (the `org.json` test dependency). Run `bash tests/run-tests.sh` for the JVM suites and a local mock TLS protocol test. The Windows toolchain layout expected by the PowerShell scripts is documented in the build script. A self-signed development APK cannot replace the maintainer-signed release without uninstalling; uninstalling deletes app data.

### Release and stability checks (V2.3.1)

```powershell
.\Publish-Release.ps1 -ToolchainRoot <path-to-toolchain>
.\Measure-PhoneBox-Lite.ps1 -Device <adb-serial> -DurationMinutes 60 -IntervalSeconds 60
```

The release script checks APK version and signatures, generates SHA-256 from the APK, packages an explicit allowlist, and verifies the embedded APK and checksum. The installer requires a matching unique checksum. The read-only measurement script samples process memory, CPU, battery temperature, foreground status and GC log-buffer count; 24/72-hour runs remain to be performed.

Power operations use a cancellable 1.7-second minimum wait after arming, fresh configuration/authorization checks, a conservative expiry budget and no retries. Tests use fake transport only. Solar calculations use weather-city timezone and minute caching. Android 8+ notifications use separate sound/vibration channels; Android 13+ prompts are system-controlled at target SDK 26, with an app notification settings shortcut. Audio device switches are Windows-only and unavailable/stale targets are disabled. Actual new Android versions require device tests.

## Screen orientation (V2.3.2)

Tap the orientation shortcut in the dashboard navigation (or display settings) to select sensor automatic rotation, locked landscape, or locked portrait. Previous fixed-orientation preferences are preserved on upgrade, and the choice is saved locally. The grid is rebuilt from actual display orientation without altering the desktop layout or the system-wide rotation setting.

## Third-Party Notices & License

- **PhoneBox Lite** is licensed under the [MIT License](LICENSE).
- Compatible with [PhoneBox](https://github.com/ersinkoc/phonebox) (MIT License, see [licenses/PhoneBox-MIT.txt](licenses/PhoneBox-MIT.txt)).
- Uses [ZXing Core 3.5.3](https://github.com/zxing/zxing) for QR code scanning (Apache 2.0, see [licenses/ZXing-Apache-2.0.txt](licenses/ZXing-Apache-2.0.txt) and [licenses/THIRD-PARTY-NOTICES.txt](licenses/THIRD-PARTY-NOTICES.txt)).
