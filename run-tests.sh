#!/usr/bin/env bash
# تشغيل اختبارات المشروع الجديدة (ليست الاختبارات الأصلية الـ546).
# يجمّع الكلاسات النقية فقط (بلا أندرويد) مع مجموعتي الاختبارات ويشغّلهما على JVM.
# لا يغطي MonitorEngine أو MonitorService أو MainActivity، ولا يثبت عمل الرصد الحي.
set -euo pipefail
cd "$(dirname "$0")"

if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/javac" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVAC="$JAVA_HOME/bin/javac"
  JAVA="$JAVA_HOME/bin/java"
elif command -v javac >/dev/null 2>&1 && command -v java >/dev/null 2>&1; then
  JAVAC="javac"
  JAVA="java"
else
  echo "خطأ: لم أجد javac/java. عيّن JAVA_HOME أو ثبّت JDK وأضفه إلى PATH." >&2
  exit 1
fi

SRC=app/src/main/java/com/ali/rasidalerts
OUT=build/test-classes
rm -rf "$OUT"
mkdir -p "$OUT"
"$JAVAC" -encoding UTF-8 -d "$OUT" \
  "$SRC/Listing.java" "$SRC/ListingFilter.java" "$SRC/ListingParser.java" \
  "$SRC/UrlPolicy.java" "$SRC/SellerMessage.java" "$SRC/EmptyListingsState.java" \
  "$SRC/CheckHealth.java" "$SRC/RecentListings.java" "$SRC/VaultLogic.java" \
  "$SRC/CodeGate.java" "$SRC/ListingActions.java" "$SRC/DuplicateGuard.java" \
  "$SRC/NotificationPolicy.java" \
  app/src/test/java/com/ali/rasidalerts/RecoveryTests.java \
  app/src/test/java/com/ali/rasidalerts/FilterPolicyTests.java
"$JAVA" -cp "$OUT" com.ali.rasidalerts.RecoveryTests
"$JAVA" -cp "$OUT" com.ali.rasidalerts.FilterPolicyTests
