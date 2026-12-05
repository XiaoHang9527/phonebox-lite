#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
VERSION=$(sed -n 's/.*android:versionName="\([0-9.]*\)".*/\1/p' AndroidManifest.xml)
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
APK="PhoneBox-Lite-$VERSION.apk"
SDK_PLATFORM="${SDK_PLATFORM:-../toolchain/platform/android-5.1.1/android.jar}"
if [[ -z "${ANDROID_BUILD_TOOLS:-}" ]]; then
    AAPT_PATH=$(find ../toolchain/build-tools -name aapt -type f | head -1)
    [[ -n "$AAPT_PATH" ]] || { echo 'Set ANDROID_BUILD_TOOLS to the SDK build-tools directory.' >&2; exit 1; }
    ANDROID_BUILD_TOOLS=$(dirname "$AAPT_PATH")
fi
JAVA_HOME="${JAVA_HOME:-../toolchain/jdk}"
SDK_PLATFORM=$(cd "$(dirname "$SDK_PLATFORM")" && printf '%s/%s\n' "$(pwd -P)" "$(basename "$SDK_PLATFORM")")
ANDROID_BUILD_TOOLS=$(cd "$ANDROID_BUILD_TOOLS" && pwd -P)
JAVA_HOME=$(cd "$JAVA_HOME" && pwd -P)
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"
mkdir -p build/classes build/dex dist signing
if [[ ! -f signing/phonebox-lite.p12 ]]; then
    umask 077
    openssl rand -hex 24 > signing/password.txt
    "$JAVA_HOME/bin/keytool" -genkeypair -keystore signing/phonebox-lite.p12 -storetype PKCS12 -alias phonebox-lite -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=PhoneBox Lite, O=Personal Utilities' -storepass:file signing/password.txt -keypass:file signing/password.txt
fi
[[ -s signing/password.txt ]]
SRC=(src/cn/duhang/phoneboxlite/*.java)
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 7 -target 7 -bootclasspath "$SDK_PLATFORM" -cp lib/zxing-core-3.5.3.jar -d build/classes "${SRC[@]}"
"$JAVA_HOME/bin/jar" cf build/classes.jar -C build/classes .
"$JAVA_HOME/bin/java" -cp "$ANDROID_BUILD_TOOLS/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 21 --lib "$SDK_PLATFORM" --output build/dex build/classes.jar lib/zxing-core-3.5.3.jar
"$ANDROID_BUILD_TOOLS/aapt" package -f -M AndroidManifest.xml -S res -I "$SDK_PLATFORM" -F build/unsigned.apk
abs="$(pwd -P)/build/unsigned.apk"
(cd build/dex; "$ANDROID_BUILD_TOOLS/aapt" add "$abs" classes.dex)
"$ANDROID_BUILD_TOOLS/zipalign" -f 4 build/unsigned.apk build/aligned.apk
"$JAVA_HOME/bin/java" -jar "$ANDROID_BUILD_TOOLS/lib/apksigner.jar" sign --ks signing/phonebox-lite.p12 --ks-key-alias phonebox-lite --ks-pass file:signing/password.txt --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true --v4-signing-enabled false --out "dist/$APK" build/aligned.apk
"$JAVA_HOME/bin/java" -jar "$ANDROID_BUILD_TOOLS/lib/apksigner.jar" verify --verbose --min-sdk-version 21 "dist/$APK"
"$ANDROID_BUILD_TOOLS/aapt" dump badging "dist/$APK"
(cd dist; if command -v sha256sum >/dev/null 2>&1; then sha256sum "$APK" > SHA256SUMS.txt; else shasum -a 256 "$APK" > SHA256SUMS.txt; fi)
