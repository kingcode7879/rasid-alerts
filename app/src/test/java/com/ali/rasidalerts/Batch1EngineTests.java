package com.ali.rasidalerts;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * اختبارات دفعة الإصلاح 1 لجزء MonitorEngine: وصف متأخر يثبت ملحقًا فقط،
 * بيانات JSON تالفة، ومهلة إشعار حدّ الساعتين.
 * المنطق النقي يُختبر مباشرة (ListingFilter/NotificationPolicy)، ومسارات
 * MonitorEngine المعتمدة على أندرويد تُثبَّت بفحص مصدر على نمط
 * RecoveryTests القائم. لا تعديل على run-tests.sh.
 * التشغيل من جذر المشروع:
 *   javac -encoding UTF-8 -d /tmp/batch1-test-classes \
 *     app/src/main/java/com/ali/rasidalerts/Listing.java \
 *     app/src/main/java/com/ali/rasidalerts/ListingFilter.java \
 *     app/src/main/java/com/ali/rasidalerts/RecentListings.java \
 *     app/src/main/java/com/ali/rasidalerts/ListingActions.java \
 *     app/src/main/java/com/ali/rasidalerts/NotificationPolicy.java \
 *     app/src/test/java/com/ali/rasidalerts/Batch1EngineTests.java
 *   java -cp /tmp/batch1-test-classes com.ali.rasidalerts.Batch1EngineTests
 */
public final class Batch1EngineTests {
    private static int passed;
    private static int failed;
    private static final long NOW = 1_700_000_000_000L;

    private Batch1EngineTests() {
    }

    public static void main(String[] args) throws Exception {
        lateDescriptionAccessory();
        notificationTimeoutBoundary();
        engineSourceGuards();
        System.out.println("Batch1EngineTests: " + passed + " passed, "
                + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static Listing listing(String id, String title, int age, long seenAt) {
        Listing listing = new Listing();
        listing.id = id;
        listing.title = title;
        listing.ageMinutes = age;
        listing.seenAt = seenAt;
        return listing;
    }

    /** وصف يُجلب متأخرًا: قبل جلبه مرشح جهاز، وبعده ملحق فقط فيُستبعد. */
    private static void lateDescriptionAccessory() {
        Listing candidate = listing("late1", "سوني 5 سليم", 10, NOW);
        candidate.description = "";
        check("console title without description is not accessory",
                !ListingFilter.isAccessoryOnlyListing(candidate));
        candidate.description = "المعروض سماعة فقط متوافقة مع سوني 5، الجهاز غير مشمول";
        check("late description proving accessory-only excludes",
                ListingFilter.isAccessoryOnlyListing(candidate));

        Listing bundle = listing("late2", "سوني 5 سليم", 10, NOW);
        bundle.description = "الجهاز نظيف مع يدين وسماعة وكرتونه واغراضه كاملة";
        check("late description proving console bundle keeps listing",
                !ListingFilter.isAccessoryOnlyListing(bundle));
    }

    /** حدّ الساعتين: 120 مهلة موجبة صغيرة، 121/مجهول صفر ولا إرسال. */
    private static void notificationTimeoutBoundary() {
        long at120 = NotificationPolicy.timeoutMillis(
                listing("t120", "سوني 5", 120, NOW), NOW);
        check("timeout at exactly 120 is small positive",
                at120 > 0 && at120 <= 60000L);
        check("timeout at 121 is zero (expired, engine must not send)",
                NotificationPolicy.timeoutMillis(
                        listing("t121", "سوني 5", 121, NOW), NOW) == 0L);
        check("timeout unknown age is zero",
                NotificationPolicy.timeoutMillis(
                        listing("tunk", "سوني 5", -1, NOW), NOW) == 0L);
        check("age 120 still allowed, 121 and unknown are not",
                ListingFilter.isStillAgeAllowed(listing("a120", "سوني 5", 120, NOW), NOW)
                        && !ListingFilter.isStillAgeAllowed(
                                listing("a121", "سوني 5", 121, NOW), NOW)
                        && !ListingFilter.isStillAgeAllowed(
                                listing("aunk", "سوني 5", -1, NOW), NOW));
        // رُصد بعمر 119 قبل 90 ثانية: صار 120 الآن وما زال مسموحًا،
        // ومهلة المحرك الاحتياطية (until121) تغطي صفر السياسة هنا.
        Listing drifted = listing("drift", "سوني 5", 119, NOW - 90000L);
        check("drifted to exactly 120 remains allowed",
                ListingFilter.isStillAgeAllowed(drifted, NOW)
                        && drifted.currentAgeMinutes(NOW) == 120);
    }

    private static void engineSourceGuards() throws Exception {
        String engine = new String(Files.readAllBytes(Paths.get(
                "app/src/main/java/com/ali/rasidalerts/MonitorEngine.java")),
                StandardCharsets.UTF_8);

        // 3) إعادة فحص ملحق بعد فلترة إعادة النشر وقبل matched.
        int filterAt = engine.indexOf("filterDuplicateReposts(linkedHashMap");
        int recheckAt = engine.indexOf("lateAccessoryIterator");
        int matchedAt = engine.indexOf("result.matchedListings.addAll");
        check("late accessory recheck between duplicate filter and matched",
                filterAt >= 0 && recheckAt > filterAt && matchedAt > recheckAt);
        check("late fetched accessory removed inside duplicate filter",
                engine.contains("lateAccessory = true")
                        && engine.contains("duplicate || lateAccessory"));
        check("accessory-only removal rebuilds matched map without duplicate count",
                engine.contains("candidates.size() != before"));
        check("purge path receives accessory removals via removedIds",
                engine.contains("filterDuplicateList(stored, true, 0L, -1L, null, removedIds)"));

        // 8) فساد JSON: نسخة فريدة، حظر كتابة، استرجاع، لا قفل ثانٍ.
        check("no second corrupt lock (deadlock order removed)",
                !engine.contains("synchronized (CORRUPT_REPORTED)")
                        && !engine.contains("synchronized (set)"));
        check("unique corrupt backup key per content",
                engine.contains("corruptBackupKey")
                        && engine.contains("\"_corrupt_backup_\""));
        check("unbacked corrupt keys tracked and writes guarded",
                engine.contains("CORRUPT_UNBACKED_KEYS")
                        && engine.contains("putStoredString(editor, KEY_PURCHASES")
                        && engine.contains("putStoredString(editor, KEY_HIDDEN")
                        && engine.contains("removeStoredKey"));
        check("no direct destructive JSON puts remain",
                !engine.contains("putString(KEY_PURCHASES")
                        && !engine.contains("putString(KEY_RECENT")
                        && !engine.contains("putString(KEY_LAST_RESULTS")
                        && !engine.contains("putString(KEY_OVERFLOW")
                        && !engine.contains("putString(KEY_DESCRIPTIONS")
                        && !engine.contains("putString(KEY_NOTIFIED_AT"));
        check("salvage recovery for corrupt array and object",
                engine.contains("salvageJsonArray(strRawStoredString)")
                        && engine.contains("salvageJsonObject(strRawStoredString)"));
        check("purchase close aborts instead of overwriting unbacked original",
                engine.contains("if (!putPurchases(editorEdit, listAddPurchase)"));

        // 9) إشعار: بوابة انتهاء قبل إلغاء السابق، مهلة كما هي + احتياط 120.
        int notifyAt = engine.indexOf("private void notifyListing");
        String notify = engine.substring(notifyAt,
                engine.indexOf("private void cancelLegacyListingNotifications", notifyAt));
        check("expiry/accessory gate before cancelling previous notification",
                notify.indexOf("isStillAgeAllowed") >= 0
                        && notify.indexOf("isStillAgeAllowed")
                                < notify.indexOf("cancelLegacyListingNotifications"));
        check("small positive timeout applied verbatim at send time",
                notify.contains("NotificationPolicy.timeoutMillis(listing, sendNow)")
                        && notify.contains("builder.setTimeoutAfter(timeout)"));
        check("boundary fallback timeout until age 121",
                notify.contains("until121")
                        && notify.contains("Math.min(60000L, until121)"));

        List<String> lines = Files.readAllLines(Paths.get(
                "app/src/main/java/com/ali/rasidalerts/MonitorEngine.java"),
                StandardCharsets.UTF_8);
        check("engine source readable", !lines.isEmpty());
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS " + name);
        } else {
            failed++;
            System.out.println("FAIL " + name);
        }
    }
}
