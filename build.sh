#!/bin/bash
# 背中药 APK 构建脚本（无需 Gradle / Android Studio）
set -e
cd "$(dirname "$0")"

SDK="../sdk"
BT="$SDK/bt/android-14"
PLAT="$SDK/plat/android-11/android.jar"
JDK="/c/Program Files/Java/jdk-21.0.11"
JAR="$JDK/bin/jar.exe"
KEYTOOL="$JDK/bin/keytool.exe"
PYTHON="/g/Anaconda3/python.exe"

# 系统 JAVA_HOME 指向了不存在的 jdk-21，这里覆盖
export JAVA_HOME="C:\\Program Files\\Java\\jdk-21.0.11"

rm -rf build
mkdir -p build/classes build/apk

echo "[1/6] javac"
find src -name "*.java" > build/sources.txt
javac -encoding UTF-8 --release 8 -cp "$PLAT" -d build/classes @build/sources.txt

echo "[2/6] dex (r8 8.3.37；build-tools 自带 d8 8.2.2 会 NPE)"
java -cp ../hal/d8.jar com.android.tools.r8.D8 --min-api 29 --lib "$PLAT" \
  --output build/apk build/classes/com/herb/memorize/*.class

echo "[3/6] aapt2 compile"
"$BT/aapt2.exe" compile --dir res -o build/res.zip

echo "[4/6] aapt2 link"
"$BT/aapt2.exe" link -o build/base.apk -I "$PLAT" \
  --manifest AndroidManifest.xml build/res.zip \
  --min-sdk-version 29 --target-sdk-version 30

echo "[5/6] 打入 dex + assets(STORED) + 对齐"
cp build/base.apk build/withdex.apk
"$JAR" uf build/withdex.apk -C build/apk classes.dex
# assets 必须 STORED(不压缩)：Android openFd() 读不了 Deflate 压缩的 asset，会直接无声。
# 用 Python 重写 zip，assets 全部 STORED，其余条目保留（正斜杠路径）
"$PYTHON" pack_assets.py build/withdex.apk assets

"$BT/zipalign.exe" -f 4 build/withdex.apk build/aligned.apk

echo "[6/6] 签名"
if [ ! -f debug.keystore ]; then
  "$KEYTOOL" -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Herb Debug,O=Herb,C=CN" >/dev/null 2>&1
fi
"$BT/apksigner.bat" sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out herb.apk build/aligned.apk

ls -lh herb.apk
echo "OK -> $(pwd)/herb.apk"
