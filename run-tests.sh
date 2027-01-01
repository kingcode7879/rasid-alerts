#!/usr/bin/env bash
# تشغيل اختبارات الاسترجاع الجديدة (ليست الاختبارات الأصلية الـ546).
# يجمّع الكلاسات النقية فقط (بلا أندرويد) مع الاختبارات ويشغّلها على JVM.
set -euo pipefail
cd "$(dirname "$0")"
JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
SRC=app/src/main/java/com/ali/rasidalerts
OUT=build/test-classes
rm -rf "$OUT"
mkdir -p "$OUT"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$OUT" \
  "$SRC/Listing.java" "$SRC/ListingFilter.java" "$SRC/ListingParser.java" \
  "$SRC/UrlPolicy.java" "$SRC/SellerMessage.java" "$SRC/EmptyListingsState.java" \
  "$SRC/CheckHealth.java" "$SRC/RecentListings.java" "$SRC/VaultLogic.java" \
  "$SRC/CodeGate.java" "$SRC/ListingActions.java" "$SRC/DuplicateGuard.java" \
  "$SRC/NotificationPolicy.java" \
  app/src/test/java/com/ali/rasidalerts/RecoveryTests.java
"$JAVA_HOME/bin/java" -cp "$OUT" com.ali.rasidalerts.RecoveryTests
