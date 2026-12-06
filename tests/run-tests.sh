#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
JAVA_HOME="${JAVA_HOME:-../toolchain/jdk}"
JSON_JAR="${JSON_JAR:-../toolchain/json-test.jar}"
ANDROID_JAR="${SDK_PLATFORM:-../toolchain/platform/android-5.1.1/android.jar}"
[[ -f "$ANDROID_JAR" && -f "$JSON_JAR" ]] || { echo 'Set SDK_PLATFORM and JSON_JAR to existing jar files.' >&2; exit 1; }
mkdir -p build/test-classes build/mock
CP="$JSON_JAR:$ANDROID_JAR:lib/zxing-core-3.5.3.jar"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -cp "$CP" -d build/test-classes src/cn/duhang/phoneboxlite/*.java tests/*.java
for T in GeometryTest ControlTest FormatTest RuntimeTest AiTest AdvancedTest MonitorTest DiagnosticsTest ScenesTest CompatTest OrientationTest LayoutTest WeatherTest MediaProgressTest PomodoroTest DisplayGuardTest AirQualityTest DeskToolsTest StocksTest SkyTest DeckControlsTest PowerSequenceTest UpdaterTest LanDiscoveryTest; do
    "$JAVA_HOME/bin/java" -cp "build/test-classes:$CP" "cn.duhang.phoneboxlite.$T"
done
openssl req -x509 -newkey rsa:2048 -nodes -keyout build/mock/key.pem -out build/mock/cert.pem -days 2 -subj /CN=PhoneBox-Lite-test >/dev/null 2>&1
python3 tests/mock_agent.py 19443 build/mock/cert.pem build/mock/key.pem >build/mock/server.log 2>&1 &
PID=$!
trap 'kill "$PID" 2>/dev/null || true' EXIT
sleep 1
"$JAVA_HOME/bin/java" -cp "build/test-classes:$CP" cn.duhang.phoneboxlite.ProtocolTest mock build/mock/cert.pem 19443
