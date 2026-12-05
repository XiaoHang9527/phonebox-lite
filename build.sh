#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK_PLATFORM="${SDK_PLATFORM:-../toolchain/platform/android-5.1.1/android.jar}"
ANDROID_BUILD_TOOLS="${ANDROID_BUILD_TOOLS:-$(find ../toolchain/build-tools -name aapt -type f -printf '%h\n' | head -1)}"
JAVA_HOME="${JAVA_HOME:-../toolchain/jdk}"
SDK_PLATFORM=$(realpath "$SDK_PLATFORM")
ANDROID_BUILD_TOOLS=$(realpath "$ANDROID_BUILD_TOOLS")
JAVA_HOME=$(realpath "$JAVA_HOME")
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"
mkdir -p build/classes build/dex dist signing
if [[ ! -f signing/phonebox-lite.p12 ]]; then
    umask 077
    openssl rand -hex 24 > signing/password.txt
    "$JAVA_HOME/bin/keytool" -genkeypair -keystore signing/phonebox-lite.p12 -storetype PKCS12 -alias phonebox-lite -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=PhoneBox Lite, O=Personal Utilities' -storepass:file signing/password.txt -keypass:file signing/password.txt
fi
[[ -s signing/password.txt ]]
mapfile -t SRC < <(find src -name '*.java' -type f | sort)
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 7 -target 7 -bootclasspath "$SDK_PLATFORM" -cp lib/zxing-core-3.5.3.jar -d build/classes "${SRC[@]}"
mapfile -t CLASS < <(find build/classes -name '*.class' -type f | sort)
"$JAVA_HOME/bin/java" -cp "$ANDROID_BUILD_TOOLS/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 21 --lib "$SDK_PLATFORM" --output build/dex "${CLASS[@]}" lib/zxing-core-3.5.3.jar
"$ANDROID_BUILD_TOOLS/aapt" package -f -M AndroidManifest.xml -S res -I "$SDK_PLATFORM" -F build/unsigned.apk
abs=$(realpath build/unsigned.apk)
(cd build/dex; "$ANDROID_BUILD_TOOLS/aapt" add "$abs" classes.dex)
"$ANDROID_BUILD_TOOLS/zipalign" -f 4 build/unsigned.apk build/aligned.apk
"$JAVA_HOME/bin/java" -jar "$ANDROID_BUILD_TOOLS/lib/apksigner.jar" sign --ks signing/phonebox-lite.p12 --ks-key-alias phonebox-lite --ks-pass file:signing/password.txt --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true --v4-signing-enabled false --out dist/PhoneBox-Lite-2.2.2.apk build/aligned.apk
"$JAVA_HOME/bin/java" -jar "$ANDROID_BUILD_TOOLS/lib/apksigner.jar" verify --verbose --min-sdk-version 21 dist/PhoneBox-Lite-2.2.2.apk
"$ANDROID_BUILD_TOOLS/aapt" dump badging dist/PhoneBox-Lite-2.2.2.apk
(cd dist; sha256sum PhoneBox-Lite-2.2.2.apk > SHA256SUMS.txt)
