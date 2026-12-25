#!/bin/bash
# 构建「应用管理（AppMgr）车机风版」
# 依赖：Android SDK build-tools 33.0.2、platform android-33、JDK 8
# 可用环境变量覆盖：ANDROID_BUILD_TOOLS / ANDROID_JAR / JDK8_HOME / KEYSTORE
set -e
cd "$(dirname "$0")"

BT="${ANDROID_BUILD_TOOLS:-$HOME/Library/Android/sdk/build-tools/33.0.2}"
AJ="${ANDROID_JAR:-$HOME/Library/Android/sdk/platforms/android-33/android.jar}"
JDK8="${JDK8_HOME:-/Library/Java/JavaVirtualMachines/jdk1.8.0_161.jdk/Contents/Home}"
KEYSTORE="${KEYSTORE:-$HOME/.android/debug.keystore}"
KEY_ALIAS="androiddebugkey"
KEY_PASS="android"
OUT_NAME="AppMgr-1.6.4-车机风.apk"

if [ ! -f "$KEYSTORE" ]; then
  echo "未找到 debug keystore，正在生成：$KEYSTORE"
  mkdir -p "$(dirname "$KEYSTORE")"
  "$JDK8/bin/keytool" -genkeypair -v -keystore "$KEYSTORE" -storepass "$KEY_PASS" \
    -keypass "$KEY_PASS" -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

rm -rf build
mkdir -p build/classes build/dex build/gen

echo "[1/6] aapt2 compile / link"
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$AJ" --manifest AndroidManifest.xml \
  --java build/gen --auto-add-overlay --version-code 11 --version-name "1.6.4-车机风" build/res.zip

echo "[2/6] javac (JDK 8)"
find src build/gen -name "*.java" > build/sources.txt
"$JDK8/bin/javac" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJ" \
  -d build/classes @build/sources.txt

echo "[3/6] d8"
"$BT/d8" --min-api 26 --lib "$AJ" --output build/dex $(find build/classes -name "*.class")
(cd build/dex && zip -q ../base.apk classes.dex)

echo "[4/6] zipalign"
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk

echo "[5/6] apksigner"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
  --ks-key-alias "$KEY_ALIAS" --v1-signing-enabled true --v2-signing-enabled true \
  --out "build/$OUT_NAME" build/aligned.apk
rm -f "build/$OUT_NAME.idsig"

echo "[6/6] verify"
"$BT/apksigner" verify "build/$OUT_NAME" && echo "SIGNED_OK"
ls -la "build/$OUT_NAME"
