package com.ali.rasidalerts;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * اختبارات إضافية لكلاسات نقية: ListingFilter وNotificationPolicy وRecentListings.
 * توثّق السلوك الحالي كما هو في 1.7.14 (versionCode 41) دون أي تعديل على الكود.
 * ليست بديلًا عن اختبار الرصد الحي؛ لا تلمس MonitorEngine ولا MonitorService.
 * التشغيل: ./run-policy-tests.sh
 */
public final class FilterPolicyTests {
    private static int passed;
    private static int failed;
    private static final long NOW = 1_700_000_000_000L;

    private FilterPolicyTests() {
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static void eq(String name, Object expected, Object actual) {
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (!ok) {
            System.out.println("  expected=" + expected + " actual=" + actual);
        }
        check(name, ok);
    }

    private static Listing listing(String id, String title, int ageMinutes, long seenAt) {
        Listing listing = new Listing();
        listing.id = id;
        listing.title = title;
        listing.ageMinutes = ageMinutes;
        listing.seenAt = seenAt;
        listing.city = "الدمام";
        return listing;
    }

    public static void main(String[] args) {
        listingFilterTests();
        notificationPolicyTests();
        recentListingsTests();
        System.out.println("FilterPolicyTests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ---------------- ListingFilter ----------------
    private static void listingFilterTests() {
        // وصف يثبت أن المعروض ملحق فقط
        check("desc accessory controller only", ListingFilter.isAccessoryOnlyDescription("يد تحكم سوني 5 فقط"));
        check("desc accessory charger only", ListingFilter.isAccessoryOnlyDescription("شاحن سوني 5 فقط"));
        check("desc accessory shown item", ListingFilter.isAccessoryOnlyDescription("المعروض يد تحكم فقط"));
        check("desc accessory compatible controller", ListingFilter.isAccessoryOnlyDescription("معروض يد تحكم اصلية متوافقة مع سوني 5"));
        check("desc accessory controller pro", ListingFilter.isAccessoryOnlyDescription("يد تحكم برو للبيع"));
        check("desc accessory bare controller", ListingFilter.isAccessoryOnlyDescription("يد سوني 5"));
        // وصف جهاز حقيقي مع ملحقاته لا يُستبعد
        check("desc real bundle two controllers", !ListingFilter.isAccessoryOnlyDescription("سوني 5 سليم مع يدين وسماعة"));
        check("desc real bundle controller speaker charger", !ListingFilter.isAccessoryOnlyDescription("سوني 5 سليم للبيع مع يد وسماعة وشاحن"));
        check("desc single controller with console", !ListingFilter.isAccessoryOnlyDescription("سوني 5 مع يد وحدة"));
        check("desc extra controller with box", !ListingFilter.isAccessoryOnlyDescription("سوني 5 نظيف والكرتون موجود مع يد إضافية"));
        check("desc extra M.2 with console", !ListingFilter.isAccessoryOnlyDescription("سوني 5 مع وحدة M.2 إضافية"));
        check("desc empty is not accessory", !ListingFilter.isAccessoryOnlyDescription(""));
        check("desc null is not accessory", !ListingFilter.isAccessoryOnlyDescription(null));

        // isAccessoryOnlyListing يدمج العنوان والوصف
        Listing titleAccessory = listing("1", "يد تحكم سوني 5", 10, NOW);
        titleAccessory.description = "سوني 5 نظيف";
        check("listing accessory title only", ListingFilter.isAccessoryOnlyListing(titleAccessory));
        Listing realWithDesc = listing("2", "سوني 5 سليم مع يد وسماعة", 10, NOW);
        realWithDesc.description = "سوني 5 نظيف مع الكرتون";
        check("listing real bundle kept", !ListingFilter.isAccessoryOnlyListing(realWithDesc));
        Listing nullListing = null;
        check("listing null is not accessory", !ListingFilter.isAccessoryOnlyListing(nullListing));

        // فلترة قائمة كاملة تحذف الملحق فقط
        Listing real = listing("r", "سوني 5 سليم", 10, NOW);
        Listing accessory = listing("a", "يد تحكم سوني 5", 10, NOW);
        List<Listing> list = new ArrayList<Listing>(Arrays.asList(real, accessory));
        eq("filterAccessoryListings removed count", 1, ListingFilter.filterAccessoryListings(list));
        eq("filterAccessoryListings keeps real", 1, list.size());
        eq("filterAccessoryListings real id", "r", list.get(0).id);
        eq("filterAccessoryListings null list", 0, ListingFilter.filterAccessoryListings(null));

        // مطابقة المدينة: «الدمام» و«دمام» نفس المدينة
        check("city definite match", ListingFilter.cityMatches("الدمام", "دمام"));
        check("city exact match", ListingFilter.cityMatches("الدمام", "الدمام"));
        check("city mismatch", !ListingFilter.cityMatches("الدمام", "الخبر"));
        check("city empty listing city matches", ListingFilter.cityMatches("", "الدمام"));
        check("city empty filter city matches", ListingFilter.cityMatches("الدمام", ""));
        check("city null listing city matches", ListingFilter.cityMatches(null, "الدمام"));
        check("city null filter city matches", ListingFilter.cityMatches("الدمام", null));

        // استخراج قناع الإصدارات من نص الإعدادات
        eq("mask all word", 7, ListingFilter.editionMaskFromText("الكل"));
        eq("mask kol word", 7, ListingFilter.editionMaskFromText("كل"));
        eq("mask all english", 7, ListingFilter.editionMaskFromText("all"));
        eq("mask fat slim", 3, ListingFilter.editionMaskFromText("فات وسليم"));
        eq("mask pro", 4, ListingFilter.editionMaskFromText("برو"));
        eq("mask fat pro", 5, ListingFilter.editionMaskFromText("فات برو"));
        eq("mask alfat", 1, ListingFilter.editionMaskFromText("الفات"));
        eq("mask slim", 2, ListingFilter.editionMaskFromText("سليم"));
        eq("mask empty default", 3, ListingFilter.editionMaskFromText(""));
        eq("mask unknown default", 3, ListingFilter.editionMaskFromText("كلام"));

        // استعلامات البحث الدورية: 5 مجموعات ثابتة و14 استعلامًا فريدًا
        eq("query cycle 0", 6, ListingFilter.ps5SearchQueries(0).length);
        eq("query negative wraps like 4", ListingFilter.ps5SearchQueries(4)[4], ListingFilter.ps5SearchQueries(-1)[4]);
        eq("query wraps at 5", ListingFilter.ps5SearchQueries(0)[4], ListingFilter.ps5SearchQueries(5)[4]);
        eq("query wraps at 6", ListingFilter.ps5SearchQueries(1)[4], ListingFilter.ps5SearchQueries(6)[4]);
        eq("all queries unique count", 14, ListingFilter.allPs5SearchQueries().size());
        check("all queries has ps5", ListingFilter.allPs5SearchQueries().contains("ps5"));
        check("all queries has sony 5", ListingFilter.allPs5SearchQueries().contains("سوني 5"));
        check("all queries has arabic five", ListingFilter.allPs5SearchQueries().contains("سوني ٥"));

        // كلمات سوني 5 المفتاحية
        check("keyword ps5", ListingFilter.isPs5Keyword("ps5"));
        check("keyword arabic digit five", ListingFilter.isPs5Keyword("بلايستيشن ٥"));
        check("keyword with space", ListingFilter.isPs5Keyword("بلاي ستيشن 5"));
        check("keyword sony5 joined", ListingFilter.isPs5Keyword("sony5"));
        check("keyword ps4 rejected", !ListingFilter.isPs5Keyword("سوني 4"));
        check("keyword empty rejected", !ListingFilter.isPs5Keyword(""));
        check("keyword null rejected", !ListingFilter.isPs5Keyword(null));

        // مرشح الجهاز: رفض الإيجار والطلب والملحق
        check("candidate plain sale", ListingFilter.isCandidateDevice(listing("1", "سوني 5 للبيع", 10, NOW), 0));
        check("candidate rent rejected", !ListingFilter.isCandidateDevice(listing("1", "سوني 5 للإيجار", 10, NOW), 0));
        check("candidate rent no hamza rejected", !ListingFilter.isCandidateDevice(listing("1", "سوني 5 للايجار", 10, NOW), 0));
        check("candidate wanted rejected", !ListingFilter.isCandidateDevice(listing("1", "مطلوب سوني 5", 10, NOW), 0));
        check("candidate sell intent accepted", ListingFilter.isCandidateDevice(listing("1", "سوني 5 ابي ابيع", 10, NOW), 0));
        check("candidate with controllers accepted", ListingFilter.isCandidateDevice(listing("1", "سوني 5 مع يدين", 10, NOW), 0));

        // المرشح العام: «بلايستيشن» بدون جيل يُقبل، وما فيه 5 أو 4 يُرفض
        check("generic console accepted", ListingFilter.isGenericConsoleCandidate(listing("1", "بلايستيشن للبيع", 10, NOW), 0));
        check("generic console sony accepted", ListingFilter.isGenericConsoleCandidate(listing("1", "سوني للبيع", 10, NOW), 0));
        check("generic ps5 rejected", !ListingFilter.isGenericConsoleCandidate(listing("1", "بلايستيشن 5 للبيع", 10, NOW), 0));
        check("generic ps4 rejected", !ListingFilter.isGenericConsoleCandidate(listing("1", "بلايستيشن 4 للبيع", 10, NOW), 0));
        check("generic wanted rejected", !ListingFilter.isGenericConsoleCandidate(listing("1", "مطلوب بلايستيشن", 10, NOW), 0));
    }

    // ---------------- NotificationPolicy ----------------
    private static void notificationPolicyTests() {
        // مهلة اختفاء الإشعار عند بلوغ الإعلان ساعتين
        eq("timeout age 120 is boundary minute", 60000L, NotificationPolicy.timeoutMillis(listing("a", "x", 120, NOW), NOW));
        eq("timeout age 60 is one hour", 3600000L, NotificationPolicy.timeoutMillis(listing("a", "x", 60, NOW), NOW));
        eq("timeout age 0 is two hours", 7200000L, NotificationPolicy.timeoutMillis(listing("a", "x", 0, NOW), NOW));
        eq("timeout unknown age", 0L, NotificationPolicy.timeoutMillis(listing("a", "x", -1, NOW), NOW));
        eq("timeout null listing", 0L, NotificationPolicy.timeoutMillis(null, NOW));
        eq("timeout expired clamps to zero", 0L, NotificationPolicy.timeoutMillis(listing("a", "x", 60, NOW - 3600000L), NOW));
        eq("timeout zero seenAt", 0L, NotificationPolicy.timeoutMillis(listing("a", "x", 60, 0L), NOW));

        // نص الإعلانات الإضافية: صيغ المفرد والمثنى والجمع
        eq("additional text 1", "وإعلان جديد إضافي واحد داخل التطبيق", NotificationPolicy.additionalText(1));
        eq("additional text 2", "وإعلانان جديدان إضافيان داخل التطبيق", NotificationPolicy.additionalText(2));
        eq("additional text 3", "و3 إعلانات جديدة إضافية داخل التطبيق", NotificationPolicy.additionalText(3));
        eq("additional text negative", "", NotificationPolicy.additionalText(-1));
        eq("additional text zero", "", NotificationPolicy.additionalText(0));
        eq("additional count zero", 0, NotificationPolicy.additionalCount(0));
        eq("additional count one", 0, NotificationPolicy.additionalCount(1));
        eq("additional count five", 4, NotificationPolicy.additionalCount(5));

        // representedBatch يتجاهل الفراغات ويرتب الأحدث أولًا
        eq("batch ignores null entries", 1, NotificationPolicy.representedBatch(
                Arrays.asList(null, listing("a", "x", 5, NOW), null)).size());
        eq("batch null list", 0, NotificationPolicy.representedBatch(null).size());
        List<Listing> batch = NotificationPolicy.representedBatch(Arrays.asList(
                listing("old", "x", 90, NOW),
                listing("new", "x", 5, NOW)));
        eq("batch sorted size", 2, batch.size());
        eq("batch newest first", "new", batch.get(0).id);

        // تنظيف إشعارات النسخ القديمة: قناة alerts وID >= 3000 فقط
        check("legacy 3000 alerts cancelled", NotificationPolicy.shouldCancelLegacyListingNotification(3000, "alerts"));
        check("legacy single id kept", !NotificationPolicy.shouldCancelLegacyListingNotification(2999, "alerts"));
        check("legacy cooldown id kept", !NotificationPolicy.shouldCancelLegacyListingNotification(2998, "alerts"));
        check("legacy foreground id kept", !NotificationPolicy.shouldCancelLegacyListingNotification(1001, "alerts"));
        check("legacy other channel kept", !NotificationPolicy.shouldCancelLegacyListingNotification(4567, "monitoring"));
        check("legacy null channel kept", !NotificationPolicy.shouldCancelLegacyListingNotification(4567, null));
        check("legacy 2999 id constant", NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID == 2999);
        check("legacy cooldown id constant", NotificationPolicy.COOLDOWN_NOTIFICATION_ID == 2998);
        check("legacy foreground id constant", NotificationPolicy.FOREGROUND_NOTIFICATION_ID == 1001);

        // مطابقة الإعلان الظاهر في الإشعار الواحد
        check("displayed trims spaces", NotificationPolicy.isDisplayedListing(" 12 ", "12"));
        check("displayed null id", !NotificationPolicy.isDisplayedListing("12", null));
        check("displayed null displayed", !NotificationPolicy.isDisplayedListing(null, "12"));
        check("displayed blank displayed", !NotificationPolicy.isDisplayedListing("   ", "12"));
    }

    // ---------------- RecentListings ----------------
    private static void recentListingsTests() {
        // نفس الـID يظهر مرة واحدة والأحدث seenAt يفوز
        Listing oldCopy = listing("1", "سوني 5", 10, NOW - 100000L);
        Listing freshCopy = listing("1", "سوني 5", 10, NOW - 1000L);
        List<Listing> deduped = RecentListings.visible(Arrays.asList(oldCopy), Arrays.asList(freshCopy), 3, NOW);
        eq("dedupe same id size", 1, deduped.size());
        eq("dedupe keeps fresher seenAt", NOW - 1000L, deduped.get(0).seenAt);

        // الإصدار المجهول يطابق الإعداد الافتراضي ولا يطابق «برو فقط»
        eq("unknown edition default mask", 1, RecentListings.visible(
                Arrays.asList(listing("a", "سوني 5", 10, NOW)), Collections.<Listing>emptyList(), 3, NOW).size());
        eq("unknown edition pro only", 0, RecentListings.visible(
                Arrays.asList(listing("a", "سوني 5", 10, NOW)), Collections.<Listing>emptyList(), 4, NOW).size());
        // البرو مستبعد من الإعداد الافتراضي
        eq("pro excluded from default", 0, RecentListings.visible(
                Arrays.asList(listing("b", "سوني 5 برو", 10, NOW)), Collections.<Listing>emptyList(), 3, NOW).size());

        // المخفي لا يظهر
        eq("hidden id excluded", 0, RecentListings.visible(
                Arrays.asList(listing("a", "سوني 5", 10, NOW)), Collections.<Listing>emptyList(), 3, NOW,
                new HashSet<String>(Arrays.asList("a"))).size());

        // trim: سقف 5 وقائمة فارغة آمنة
        List<Listing> many = new ArrayList<Listing>();
        for (int i = 0; i < 8; i++) {
            many.add(listing("id" + i, "سوني 5", 5 + i, NOW - i * 1000L));
        }
        eq("trim caps at five", 5, RecentListings.trim(many, NOW).size());
        eq("trim null list", 0, RecentListings.trim(null, NOW).size());

        // merge يستخدم الوقت الحالي: إعلانان جديدان يُدمجان
        long realNow = System.currentTimeMillis();
        List<Listing> merged = RecentListings.merge(
                Arrays.asList(listing("1", "سوني 5", 10, realNow)),
                Arrays.asList(listing("2", "سوني 5", 20, realNow)));
        eq("merge keeps two fresh listings", 2, merged.size());
    }
}
