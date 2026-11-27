#!/bin/bash
# 最小 Car 权限探针 APK 构建（不依赖 Gradle）
# 用法：./build.sh
set -e
W="$(cd "$(dirname "$0")" && pwd)"
SDK=~/Library/Android/sdk
BT=$SDK/build-tools/36.0.0
AJ=$SDK/platforms/android-34/android.jar
# 注意：设备上的 /system/framework/android.car.jar 里只有一个 classes.dex（dex 格式），
# javac 读不了；编译要用 SDK 自带的 optional stub：platforms/<ver>/optional/android.car.jar
CJ=$SDK/platforms/android-34/optional/android.car.jar
JDK=~/jdk21/Contents/Home
OUT=$W/out
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex"

echo "[1/6] javac（bootclasspath = android-34 + android.car.jar）"
"$JDK/bin/javac" -source 8 -target 8 -nowarn \
  -bootclasspath "$AJ:$CJ" -cp "$AJ:$CJ" \
  -d "$OUT/classes" $(find "$W/app/src" -name '*.java')

echo "[2/6] d8 → classes.dex"
"$BT/d8" --lib "$AJ" --min-api 24 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

echo "[3/6] aapt2 compile（本实验无 res，跳过）+ link"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" \
  --manifest "$W/app/AndroidManifest.xml" \
  --min-sdk-version 24 --target-sdk-version 33

echo "[4/6] 塞入 classes.dex"
(cd "$OUT/dex" && zip -q "$OUT/base.apk" classes.dex)

echo "[5/6] zipalign"
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"

echo "[6/6] apksigner（debug keystore）"
"$BT/apksigner" sign --ks ~/.android/debug.keystore \
  --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias androiddebugkey \
  "$OUT/aligned.apk"

echo "OK → $OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT/aligned.apk" | head -3