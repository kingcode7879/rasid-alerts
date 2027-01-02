#!/usr/bin/env bash
# اختبارات JVM للكلاسات النقية فقط؛ لا تثبت الرصد الحي أو سلوك الجهاز.
set -euo pipefail
cd "$(dirname "$0")"
JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
SRC=app/src/main/java/com/ali/rasidalerts
TEST=app/src/test/java/com/ali/rasidalerts
OUT=build/test-classes
rm -rf "$OUT"
mkdir -p "$OUT"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$OUT" \
  "$SRC/Listing.java" "$SRC/ListingFilter.java" "$SRC/ListingParser.java" \
  "$SRC/UrlPolicy.java" "$SRC/SellerMessage.java" "$SRC/AiSellerMessage.java" \
  "$SRC/EmptyListingsState.java" "$SRC/CheckHealth.java" "$SRC/RecentListings.java" \
  "$SRC/VaultLogic.java" "$SRC/CodeGate.java" "$SRC/ListingActions.java" \
  "$SRC/DuplicateGuard.java" "$SRC/NotificationPolicy.java" "$SRC/CheckScheduler.java" \
  "$TEST/RecoveryTests.java" "$TEST/FilterPolicyTests.java" \
  "$TEST/Batch1ParserFilterTests.java" "$TEST/Batch1MessageTests.java" \
  "$TEST/Batch1SchedulerPolicyTests.java" "$TEST/Batch1EngineTests.java"
for t in RecoveryTests FilterPolicyTests Batch1ParserFilterTests Batch1MessageTests Batch1SchedulerPolicyTests Batch1EngineTests; do
  "$JAVA_HOME/bin/java" -cp "$OUT" "com.ali.rasidalerts.$t"
done
