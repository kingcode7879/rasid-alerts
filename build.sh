#!/usr/bin/env bash
# بناء مباشر بدون Gradle: aapt2 + javac + d8 + zipalign + apksigner
# المتطلبات: JDK 17 وAndroid SDK فيه platforms/android-34 وbuild-tools/34.0.0
# مثال:
#   JAVA_HOME=/path/to/jdk17 ANDROID_SDK=/path/to/android-sdk \
#   KEYSTORE_PASSWORD='...' ./build.sh
# اختياري: KEYSTORE=/path/to/key.jks KEY_PASSWORD='...' (افتراضيًا كلمة سر المخزن)
# الناتج: build/rasid-alerts-1.7.14-purchase-log-pages-apk.apk
# تنبيه: التوقيع بمفتاح جديد (recovered-signing.jks) وليس مفتاح الإصدار الأصلي،
# فلا يثبّت هذا الـAPK فوق النسخة الحالية مع حفظ البيانات.
set -euo pipefail
cd "$(dirname "$0")"

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ] && [ -x "$JAVA_HOME/bin/keytool" ]; then
  JAVAC="$JAVA_HOME/bin/javac"
  KEYTOOL="$JAVA_HOME/bin/keytool"
elif command -v javac >/dev/null 2>&1 && command -v keytool >/dev/null 2>&1; then
  JAVAC="javac"
  KEYTOOL="keytool"
else
  echo "خطأ: لم أجد javac/keytool. عيّن JAVA_HOME أو ثبّت JDK وأضفه إلى PATH." >&2
  exit 1
fi
# أدوات Android SDK مثل d8 تستدعي java من PATH.
export PATH="$(dirname "$JAVAC"):$PATH"

ANDROID_SDK="${ANDROID_SDK:-${ANDROID_HOME:-}}"
if [ -z "$ANDROID_SDK" ]; then
  echo "خطأ: عيّن ANDROID_SDK أو ANDROID_HOME إلى مسار Android SDK." >&2
  exit 1
fi
BT="$ANDROID_SDK/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_SDK/platforms/android-34/android.jar"
for required in "$BT/aapt2" "$BT/d8" "$BT/zipalign" "$BT/apksigner" "$ANDROID_JAR"; do
  if [ ! -e "$required" ]; then
    echo "خطأ: ملف Android SDK المطلوب غير موجود: $required" >&2
    exit 1
  fi
done

if [ -z "${KEYSTORE_PASSWORD:-}" ]; then
  echo "خطأ: عيّن KEYSTORE_PASSWORD في البيئة. لا تكتب كلمة سر التوقيع في الكود أو GitHub." >&2
  exit 1
fi
export KEYSTORE_PASSWORD
KEY_PASSWORD="${KEY_PASSWORD:-$KEYSTORE_PASSWORD}"
export KEY_PASSWORD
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
"$JAVAC" -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$ANDROID_JAR" -cp "$ANDROID_JAR" \
  -d "$OUT/classes" @"$OUT/sources.txt"

find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" @"$OUT/classes.txt"

cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
  echo "إنشاء مفتاح توقيع جديد للتحقق فقط: $KEYSTORE"
  "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" \
    -alias recovered -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass:env KEYSTORE_PASSWORD -keypass:env KEY_PASSWORD \
    -dname "CN=Rasid Alerts Recovered, O=Ali" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASSWORD \
  --key-pass env:KEY_PASSWORD --ks-key-alias recovered \
  --out "$OUT/rasid-alerts-1.7.14-purchase-log-pages-apk.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$OUT/rasid-alerts-1.7.14-purchase-log-pages-apk.apk" | head -3
ls -lh "$OUT/rasid-alerts-1.7.14-purchase-log-pages-apk.apk"
