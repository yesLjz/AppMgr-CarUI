#!/bin/bash
# 构建「应用管理（AppMgr）车机风版」
# 依赖：Android SDK build-tools 33.0.2、platform android-33、JDK 8
# 默认使用平台密钥签名（系统签名版，用于车机；可获得 REAL_GET_TASKS / FORCE_STOP_PACKAGES 权限）
# 可用环境变量覆盖：
#   SIGN_MODE=platform|debug（默认 platform）
#   KEYS_DIR 平台密钥目录（默认 ../apk_analysis/keys，含 platform.pk8 / platform.x509.pem）
#   SIGN_KEY / SIGN_CERT 单独指定密钥与证书（platform 模式）
#   ANDROID_BUILD_TOOLS / ANDROID_JAR / JDK8_HOME / KEYSTORE（debug 模式）
set -e
cd "$(dirname "$0")"

BT="${ANDROID_BUILD_TOOLS:-$HOME/Library/Android/sdk/build-tools/33.0.2}"
AJ="${ANDROID_JAR:-$HOME/Library/Android/sdk/platforms/android-33/android.jar}"
JDK8="${JDK8_HOME:-/Library/Java/JavaVirtualMachines/jdk1.8.0_161.jdk/Contents/Home}"
SIGN_MODE="${SIGN_MODE:-platform}"
KEYS_DIR="${KEYS_DIR:-$PWD/../apk_analysis/keys}"
OUT_NAME="AppMgr-1.6.6-车机风.apk"

if [ "$SIGN_MODE" = "platform" ]; then
  KEY_FILE="${SIGN_KEY:-$KEYS_DIR/platform.pk8}"
  CERT_FILE="${SIGN_CERT:-$KEYS_DIR/platform.x509.pem}"
  if [ ! -f "$KEY_FILE" ] || [ ! -f "$CERT_FILE" ]; then
    echo "未找到平台密钥：$KEY_FILE / $CERT_FILE（可用 KEYS_DIR 或 SIGN_KEY/SIGN_CERT 指定）" >&2
    exit 1
  fi
elif [ "$SIGN_MODE" = "debug" ]; then
  KEYSTORE="${KEYSTORE:-$HOME/.android/debug.keystore}"
  KEY_ALIAS="androiddebugkey"
  KEY_PASS="android"
  if [ ! -f "$KEYSTORE" ]; then
    echo "未找到 debug keystore，正在生成：$KEYSTORE"
    mkdir -p "$(dirname "$KEYSTORE")"
    "$JDK8/bin/keytool" -genkeypair -v -keystore "$KEYSTORE" -storepass "$KEY_PASS" \
      -keypass "$KEY_PASS" -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
  fi
else
  echo "未知 SIGN_MODE：$SIGN_MODE（应为 platform 或 debug）" >&2
  exit 1
fi

rm -rf build
mkdir -p build/classes build/dex build/gen

echo "[1/6] aapt2 compile / link"
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$AJ" --manifest AndroidManifest.xml \
  --java build/gen --auto-add-overlay --version-code 13 --version-name "1.6.6-车机风" build/res.zip

echo "[2/6] javac (JDK 8)"
find src build/gen -name "*.java" > build/sources.txt
"$JDK8/bin/javac" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJ" \
  -d build/classes @build/sources.txt

echo "[3/6] d8"
"$BT/d8" --min-api 26 --lib "$AJ" --output build/dex $(find build/classes -name "*.class")
(cd build/dex && zip -q ../base.apk classes.dex)

echo "[4/6] zipalign"
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk

echo "[5/6] apksigner ($SIGN_MODE)"
if [ "$SIGN_MODE" = "platform" ]; then
  "$BT/apksigner" sign --key "$KEY_FILE" --cert "$CERT_FILE" \
    --v1-signing-enabled true --v2-signing-enabled true --out "build/$OUT_NAME" build/aligned.apk
else
  "$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
    --ks-key-alias "$KEY_ALIAS" --v1-signing-enabled true --v2-signing-enabled true \
    --out "build/$OUT_NAME" build/aligned.apk
fi
rm -f "build/$OUT_NAME.idsig"

echo "[6/6] verify"
"$BT/apksigner" verify "build/$OUT_NAME" && echo "SIGNED_OK"
"$BT/apksigner" verify --print-certs "build/$OUT_NAME" | head -3
ls -la "build/$OUT_NAME"
