#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
JAVA_HOME="${JAVA_HOME:-../toolchain/jdk}"
JSON_JAR="${JSON_JAR:-../toolchain/json-test.jar}"
mkdir -p build/test-classes build/mock
"$JAVA_HOME/bin/javac" -encoding UTF-8 -cp "$JSON_JAR:lib/zxing-core-3.5.3.jar" -d build/test-classes src/cn/duhang/phoneboxlite/{PairLink,AgentClient,ApiData,PanelLayout}.java tests/{ProtocolTest,LayoutTest}.java
"$JAVA_HOME/bin/java" -cp "build/test-classes:$JSON_JAR" cn.duhang.phoneboxlite.LayoutTest
openssl req -x509 -newkey rsa:2048 -nodes -keyout build/mock/key.pem -out build/mock/cert.pem -days 2 -subj /CN=PhoneBox-Lite-test >/dev/null 2>&1
python3 tests/mock_agent.py 19443 build/mock/cert.pem build/mock/key.pem >build/mock/server.log 2>&1 &
PID=$!
trap 'kill "$PID" 2>/dev/null || true' EXIT
sleep 1
"$JAVA_HOME/bin/java" -cp "build/test-classes:$JSON_JAR:lib/zxing-core-3.5.3.jar" cn.duhang.phoneboxlite.ProtocolTest mock build/mock/cert.pem 19443
