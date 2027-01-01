#!/usr/bin/env bash
# بناء مباشر بدون Gradle: aapt2 + javac + d8 + zipalign + apksigner
# المتطلبات: JDK 17 و Android SDK فيه platforms/android-34 و build-tools/34.0.0
#   JAVA_HOME=/path/to/jdk17 ANDROID_SDK=/path/to/android-sdk ./build.sh
# الناتج: build/rasid-alerts-1.7.14-purchase-log-pages-apk.apk
# تنبيه: التوقيع بمفتاح جديد (recovered-signing.jks) وليس مفتاح الإصدار الأصلي،
# فلا يثبّت هذا الـAPK فوق النسخة الحالية مع حفظ البيانات.
set -euo pipefail
cd "$(dirname "$0")"

JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
ANDROID_SDK="${ANDROID_SDK:-$HOME/workspace/tools/android-sdk}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_SDK/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_SDK/platforms/android-34/android.jar"
KEYSTORE="${KEYSTORE:-$PWD/recovered-signing.jks}"
OUT="build"
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$ANDROID_JAR" \
  --manifest app/src/main/AndroidManifest.xml \
  --rename-manifest-package com.ali.rasidalerts \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 41 --version-name 1.7.14 \
  --java "$OUT/gen" -o "$OUT/base.apk" "$OUT/res.zip"

find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$ANDROID_JAR" -cp "$ANDROID_JAR" \
  -d "$OUT/classes" @"$OUT/sources.txt"

find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" @"$OUT/classes.txt"

cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
  echo "إنشاء مفتاح توقيع جديد للتحقق فقط: $KEYSTORE"
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" \
    -alias recovered -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=Rasid Alerts Recovered, O=Ali" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
  --key-pass pass:android --ks-key-alias recovered \
  --out "$OUT/rasid-alerts-1.7.14-purchase-log-pages-apk.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT/rasid-alerts-1.7.14-purchase-log-pages-apk.apk" | head -3
ls -lh "$OUT/rasid-alerts-1.7.14-purchase-log-pages-apk.apk"
