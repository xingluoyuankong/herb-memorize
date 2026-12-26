#!/bin/bash
# 记一记 APK 构建脚本（无需 Gradle / Android Studio）
# 默认：Linux 环境（javac + d8 + aapt2 + zipalign + apksigner）
# 兼容说明：原 Windows 路径在注释里保留，Windows 上可以用 build-win.sh 或手动恢复
set -e
cd "$(dirname "$0")"

: "${ANDROID_JAR:=/root/android-build/android.jar}"
: "${R8_JAR:=/root/android-build/r8-8.3.37.jar}"
: "${BUILD_TOOLS:=}"     # 可选：指定 build-tools 目录（含 aapt2）
: "${PYTHON:=python3}"

find_tool() {
  local name="$1"
  if [ -n "$BUILD_TOOLS" ] && [ -x "$BUILD_TOOLS/$name" ]; then echo "$BUILD_TOOLS/$name"; return; fi
  command -v "$name" 2>/dev/null || true
}

AAPT2="$(find_tool aapt2)"
ZIPALIGN="$(find_tool zipalign)"
APKSIGNER="$(find_tool apksigner)"
if [ -z "$AAPT2" ] || [ -z "$ZIPALIGN" ] || [ -z "$APKSIGNER" ] || [ ! -f "$ANDROID_JAR" ] || [ ! -f "$R8_JAR" ]; then
  echo "缺少构建工具：需要 javac / aapt2 / zipalign / apksigner / android.jar / r8.jar" >&2
  exit 1
fi

rm -rf build
mkdir -p build/classes build/apk

echo "[1/6] javac"
find src -name "*.java" > build/sources.txt
javac -encoding UTF-8 --release 8 -cp "$ANDROID_JAR:libs/pdfbox-android-2.0.27.0.jar" \
  -d build/classes @build/sources.txt

echo "[2/6] dex (R8)"
java -cp "$R8_JAR" com.android.tools.r8.D8 --min-api 29 --lib "$ANDROID_JAR" \
  --output build/apk build/classes/com/herb/memorize/*.class libs/pdfbox-android-2.0.27.0.jar

echo "[3/6] aapt2 compile"
"$AAPT2" compile --dir res -o build/res.zip

echo "[4/6] aapt2 link"
"$AAPT2" link -o build/base.apk -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml build/res.zip \
  --min-sdk-version 29 --target-sdk-version 30

echo "[5/6] 打入 dex + assets(STORED) + 对齐"
cp build/base.apk build/withdex.apk
cp build/apk/classes.dex build/classes.dex
(cd build && zip -q withdex.apk classes.dex)
# assets 必须 STORED(不压缩)：Android openFd() 读不了 Deflate 压缩的 asset，会直接无声。
# 用 Python 重写 zip，assets 全部 STORED，其余条目保留（正斜杠路径）
"$PYTHON" pack_assets.py build/withdex.apk assets

"$ZIPALIGN" -f -p 4 build/withdex.apk build/aligned.apk

echo "[6/6] 签名"
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Herb Debug,O=Herb,C=CN" >/dev/null 2>&1
fi
"$APKSIGNER" sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out herb.apk build/aligned.apk

ls -lh herb.apk
echo "OK -> $(pwd)/herb.apk"
