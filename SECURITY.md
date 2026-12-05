# Security Policy

## Security Model

PhoneBox Lite is designed for trusted LAN / Tailscale desk-panel usage with strict defense-in-depth:

1. **Zero WebView & Zero Arbitrary Script Execution**: All widgets are rendered natively in Java / Canvas. No HTML, JavaScript, or arbitrary remote URLs from layout JSON are executed or loaded.
2. **Exact TLS Certificate Pinning**: LAN pairing binds the phone to the computer Agent's exact X.509 certificate SHA-256 fingerprint over TLS 1.2. Self-signed certificates are verified against the pinned fingerprint — never accepted blindly.
3. **Private Credential Storage**: Pairing tokens and cached configurations are stored in Android app-private `SharedPreferences` (`MODE_PRIVATE`, `android:allowBackup="false"`). Tokens are transmitted only in the `Authorization: Bearer` header, never in URL query parameters.
4. **Safe Action Policy**:
   - Control buttons are disabled when offline, unvalidated, or busy.
   - `POST` actions are never automatically retried or replayed across hosts.
   - Destructive, hold, cycle, and custom shortcuts require explicit confirmation.
5. **Privacy-by-Default External Feeds**:
   - Open-Meteo weather and air-quality requests are sent **only** when an enabled dashboard page contains a widget that explicitly needs them (including `weather`, `forecast`, `sun`, `air`, or `clock` with `weather: true`).
   - External HTTPS endpoints are strictly allowlisted (`api.open-meteo.com/v1/forecast` and `air-quality-api.open-meteo.com/v1/air-quality`) with full TLS 1.2 certificate chain verification (system trust store + official ISRG Root X1/X2 for Android 5.0/5.1 compatibility) and default hostname verification.
6. **Signing Hygiene**:
   - Release source archives and this repository never contain `signing/`, `.p12`/`.jks` keystores, or `password.txt`.

## Reporting a Vulnerability

Please open a private security advisory on GitHub (or contact the repository maintainer directly) rather than posting exploit details in public issues.
