# Changelog

All notable changes to PhoneBox Lite are documented in this file.

## [2.5.1] - 2026-12-07
### Fixed
- Clock widgets (digital, analog and world clocks) now redraw on an independent schedule aligned to each real wall-clock second, avoiding cumulative timing drift and missed seconds caused by the general polling loop on older devices.
- Clock refresh callbacks stop when the dashboard is detached or the window is hidden. Network and monitoring refresh rates are unchanged.
- Added boundary and 120-tick deterministic timing regression coverage. All 24 unit suites / 1,326 assertions passed; the user confirmed the fix on their phone.

## [2.5.0] - 2026-12-06
### Added
- **Seamless Home ↔ Office Cross-LAN Auto-Reconnection (Zero Re-Pairing)**:
  - Added `PanelLanDiscovery` for certificate-pinned `/24` private IPv4 subnet discovery: scans outward from the phone's Wi-Fi IP with bounded 24-worker concurrency (`240 ms` TCP connect + `1800 ms` TLS 1.2 handshake using `AgentClient.pinFactory`), verifying the exact paired X.509 SHA-256 fingerprint **before** any HTTP request or Bearer token is sent, and stops immediately upon first match or cancellation.
  - Added automatic per-subnet cooldown (`90 s`, resetting immediately when moving to a new `/24` Wi-Fi subnet) so switching from home Wi-Fi to office Wi-Fi triggers seamless background discovery automatically without user intervention.
  - Enhanced `AgentClient.Credentials` with multi-host memory (`withHost`, `promoteHost`, `removeHost`) retaining up to 8 historical LAN IPs (e.g. home + office) and automatically promoting whichever address connects first on poll success, without wiping cached dashboard layout or 24h monitor archive.
  - Added **自动查找局域网电脑（换网免重配）**, **切换局域网后自动查找已配对电脑** toggle, **添加 / 更新电脑 IP（保留旧地址与证书）**, and **管理已记地址** (promote/remove saved IPs) in Settings and Dashboard Menu.
- Added `LanDiscoveryTest` (52 assertions), expanding automated coverage to **24 unit suites / 1,077 assertions**.

## [2.4.0] - 2026-12-06
### Added
- **GitHub Releases Online Updater & Auto-Reminder**:
  - Added `PanelUpdater` (semver comparison, strict GitHub/CDN HTTPS URL allowlist, release-notes Chinese summary extraction, SHA-256 digest & `SHA256SUMS` parsing, 6-hour auto-check cadence & per-version ignore/dedup policy).
  - Added `UpdateClient` bundling official Root CAs (`Sectigo Root E46`, `USERTrust ECC/RSA`, `DigiCert Global Root G2`, `ISRG Root X1/X2`) alongside the system trust store so Android 5.0/5.1 verifies GitHub API & CDN over full TLS 1.2 without weakening certificate validation.
  - Added `PanelUpdateDialog` (update available dialog with version diff, notes, size, SHA-256 badge, ignore/later/download buttons, live download progress bar with cancel, streaming SHA-256 integrity check before install, Android 8+ unknown-sources guidance, and browser fallback).
  - Added zero-dependency read-only `UpdateFileProvider` (`ContentProvider`) + `REQUEST_INSTALL_PACKAGES` + `phonebox_update` notification channel so overwrite upgrades work cleanly across Android 5.0–15.
  - Added automatic foreground update check & reminder (dialog + notification) with toggle in **Settings → 在线更新 · 本机维护** and manual check entries in both **Menu → 连接与维护** and **Settings**.
- Added `UpdaterTest` (46 assertions), bringing automated coverage to **23 unit suites / 1,025 assertions**.

## [2.3.3] - 2026-12-05
### Fixed
- **Instant play/pause icon response & faster media state sync**:
  - Updated `DesktopPanel` media play/pause button icon to reflect `PanelMediaProgress.isPlaying()` so tapping Play/Pause flips the icon immediately instead of waiting for the next poll cycle.
  - Added a 2.2s `PLAY_HOLD_MS` anti-flicker hold window in `PanelMediaProgress` (cleared early upon server confirmation or immediately via `clearPlayHold()` if the POST fails) so stale pre-toggle SMTC samples do not revert the icon.
  - Added `bumpDesktop()` on optimistic play/pause and scheduled fast follow-up media polls (`+450 ms` and `+1200 ms`) after `/api/media/*` commands so Play/Pause, Previous, and Next converge with Windows SMTC in ~0.5s.
- Expanded `MediaProgressTest` to 30 assertions (**22 unit suites / 979 assertions**).

## [2.3.2] - 2026-12-05
### Added
- Dashboard orientation shortcut: sensor automatic rotation, locked landscape, locked portrait.
- Legacy orientation preference migration, same settings control, scrollable narrow navigation dots.
- 22 unit suites / 968 assertions.

## [2.3.1] - 2026-12-05
### Fixed
- Release package checksum/version mismatch; unified verified release packaging and strict installer checks.
- Power lease hold/expiry timing, cancellation and latest permission/config verification; explicit acknowledgement only, no replay.
- Notification channel sound/vibration variants, system notification settings and honest Android 6–15 test status.
- Solar timezone/DST and city-day rollover, minute-cached solar/moon calculations.
- Dialog lifecycle cleanup, unavailable devices and stable monitor IDs; added read-only performance sampling.
- 21 unit suites / 956 assertions, including fake power transport.

## [2.3.0] - 2026-12-05
### Added
- **Android 5.0–15 cross-version compatibility (`CompatHelper`)**: Bumped `targetSdkVersion` to `26` (passes Android 14/15 installer checks with zero regression on Android 5.0/5.1), added zero-dependency reflection-based `NotificationChannel` registration on Android 8.0+ (`phonebox_ai`, `phonebox_timer`, `phonebox_hw`), `PendingIntent.FLAG_IMMUTABLE` on Android 6.0+, runtime `CAMERA` permission flow in `ScanActivity`, and `POST_NOTIFICATIONS` declaration/request on Android 13+.
- **9 new native widgets (zero WebView)**:
  - **Sky & Astronomy (`PanelSky`)**: `sun` (solar daylight arc, sunrise/sunset, daylight left, UV index, moon summary — reuses weather snapshot with zero extra network calls) and `moon` (accurate synodic lunar phase Canvas disc, illumination %, age, and next full/new moon — pure local computation).
  - **Control Deck (`PanelDeckControls`)**: `audio-outputs`, `audio-inputs`, `power-plans`, `brightness` (DDC/CI monitor ±10% step controls), `desktops` (virtual desktop switch), `system-keys` (lock / display off with explicit confirmation), and `power-controls` (sleep / restart / shutdown honoring `allowPower` with confirmation + two-step `power-arm` lease execution).
- Added 3 new unit test suites (`CompatTest`, `SkyTest`, `DeckControlsTest`), expanding automated coverage to **20 suites / 906 assertions**.

### Changed & Refactored
- **Zero-allocation draw hot path**: Cached `LinearGradient` shaders for `artTint` and `glass` tiles in `DesktopPanel`, eliminated remaining per-frame `RectF`/`Path` allocations via `WidgetCanvasDraw`, and routed all remaining dialogs (including the dashboard menu with unified `2.3.0` title) through `showTracked()`.
- **Modularization & build hardening**: Extracted `WidgetCanvasDraw.java`, `PanelSettingsBuilder.java`, `PanelSky.java`, `PanelDeckControls.java`, and `CompatHelper.java`; updated Windows/Linux/CI builds to package compiled classes into `classes.jar` before `D8` to avoid Windows command-line length limits.

## [2.2.2] - 2026-12-05
### Improved & Hardened
- **Stocks widget layout polish**: Measured right-aligned columns with explicit spacing in list mode (plus automatic two-line stacked layout for ultra-narrow tiles `< 168 dp`), adaptive chart grid density (`PanelStocks.fitGrid`), and friendlier closed-market fallback text (`休市 / 暂无分时`).
- **Zero-allocation hot paths**: Reused `SimpleDateFormat`, `Date`, `RectF`, and `Path` scratch objects across `DesktopPanel` and `MainActivity` (including minute-cached `todayKey()`) to eliminate 1 Hz GC churn during 24/7 display.
- **Fault isolation & lifecycle safety**: Added per-tile `try/catch (RuntimeException)` rendering guard in `DesktopPanel.Tile.onDraw` so a single widget error degrades locally without crashing the dashboard; preserved active AOD mode across `onConfigurationChanged`; tracked and dismissed active `AlertDialog` instances in `MainActivity.onDestroy()`.
- Expanded `StocksTest` to 33 assertions (17 suites, **799 assertions** total).

## [2.2.1] - 2026-12-05
### Fixed
- Fixed an `IndexOutOfBoundsException` crash on launch when the `stocks` widget in list mode had only 1 configured quote (`PanelStocks.visibleRows` + loop bounds guard + 5 regression assertions).

## [2.2.0] - 2026-12-05
### Added
- **Native Stocks widget (`stocks`)**: Supports both price list mode and intraday `rows × cols` chart grid, `red-up` / `green-up` palettes, A-share/HK full-day time axis, dashed previous-close baseline, and tap-to-refresh.
- **10 new native widgets**: `air` / `airquality` (Open-Meteo European AQI, PM2.5/PM10/O₃/NO₂), `focushistory` (7-day Pomodoro focus bar chart), `countdown`, `timer`, `stopwatch`, `counter`, `checklist`, `batteries`, `apps`, and `media-modes` (shuffle/repeat).
- **Pure-black AOD night clock** (`AodClockView`) accessible from the dashboard menu with live date, optional weather line, 2-minute anti-burn-in pixel shift, and single-tap exit.
- **Album art ambient tint (`artTint`)** and **anti-burn-in `pixelShift`** respecting desktop display settings.
- Clean open-source repository structure with bilingual docs, `SECURITY.md`, `LICENSE`, and GitHub Actions CI workflow.

### Changed & Refactored
- **Selective 1 Hz redraw gating** (`PanelDisplayGuard.needsSecondTick`) and data-revision tracking so static/poll-only widgets skip unnecessary per-second redraws; eliminated per-frame `SimpleDateFormat`/`Date` allocations in `DesktopPanel`.
- Removed legacy V1.0 unreachable view code (`MetricCard.java` and unused multi-tab fields/methods in `MainActivity`).
- Extracted `UiKit.java`, `PanelDialogs.java`, and `WeatherIcons.java` to reduce `MainActivity` and `DesktopPanel` complexity.
- Expanded automated test suite to 17 test classes (790 assertions).

## [2.1.0] - 2026-12-05
### Added
- **Native Weather engine & widgets**: `weather` (with optional humidity), `forecast` (adaptive 7-day daily and hourly layouts), and `clock` integrated weather row, rendered with crisp Canvas vector icons.
- Bundled official ISRG Root X1/X2 alongside system trust store in `WeatherClient` for full TLS 1.2 verification to Open-Meteo on Android 5.0/5.1, with privacy guard and optional Agent `/api/proxy` fallback.
- **Live media progress interpolation & seek** (`PanelMediaProgress`): 1s extrapolation using `ageMs`/`playbackRate`, jitter smoothing, tap/drag scrubbing (`POST /api/media/seek`), `LIVE` radio badge, and standalone `media-seek` widget.
- **Native Pomodoro timer** (`pomodoro`) with ring progress, Start/Pause/Reset/Skip controls, persistence, and completion alerts; improved multi-line `note` rendering.

## [2.0.3] - 2026-12-05
- Replaced media card volume slider with step `−` / `%` / `+` buttons (5% per step) for better touch ergonomics on older screens.

## [2.0.2] - 2026-12-05
- Fixed multi-alias JPEG MIME headers from Windows Agent, two-line long track titles, and real album art loading.

## [2.0.1] - 2026-12-05
- Refined home clock, media, and stat card visual hierarchy and typography.

## [2.0.0] - 2026-12-05
- Added scene switcher, scene pinning, up to 5-step sequential combo macros, and maintenance menu integration.

## [1.9.0] - 2026-12-04
- Added network/phone diagnostics dialog, AI data freshness badges, and low-frequency dimmed eco polling mode.

## [1.8.0] - 2026-12-04
- Added 24-hour local per-minute hardware monitor archive (1440 buckets) and configurable sustained-threshold hardware alerts.

## [1.7.0] - 2026-12-04
- Added native audio mixer/volume widgets, 15-minute live hardware history curves, and command execution log.

## [1.6.0] - 2026-12-04
- Added AI Workbench session details modal, tiered low-quota alerts (≤20%, ≤10%, 0%), and task transition notifications.

## [1.5.0] - 2026-12-04
- Added offline layout cache, automatic reconnect, page rotation, idle return, night dimming, and optional boot launch.

## [1.4.0] - 2026-12-04
- Added shortcut icons, wallpapers, navigation styles, and additional native widgets (`analog`, `calendar`, `worldclock`, `battery`, `gpu`, `progress`, `meters`, `github`, `processes`).

## [1.3.0] - 2026-12-04
- Enabled in-page direct shortcut, media, and AI refresh execution and unified dashboard navigation.

## [1.2.0] - 2026-12-04
- Added full-screen responsive scaling, themes/appearance styles, and native `quotas` / `sessions` widgets.

## [1.1.0] - 2026-12-04
- Synced desktop `Pages` configuration with landscape/portrait grids and core native widgets.

## [1.0.0] - 2026-12-04
- Initial native Android 5.0+ client with LAN Wi-Fi QR pairing, TLS 1.2 SHA-256 pinning, hardware monitoring, AI quota view, and basic media/shortcut controls.
