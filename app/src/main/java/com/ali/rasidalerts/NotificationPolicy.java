package com.ali.rasidalerts;

import java.util.ArrayList;
import java.util.List;

/**
 * سياسة إشعار الإعلان الواحد (1.7.13): أحدث إعلان فقط يظهر، وبنفس ID
 * دائمًا فيستبدل السابق بدل التكدس بجانبه. كلاس نقي قابل للاختبار.
 */
public final class NotificationPolicy {
    /** نفس ID الملخص القديم؛ إعادة استعماله تستبدل أي ملخص متكدس سابق. */
    public static final int SINGLE_LISTING_NOTIFICATION_ID = 2999;
    /** إشعار التهدئة القديم لا يُلغى عند تنظيف إشعارات الإعلانات. */
    public static final int COOLDOWN_NOTIFICATION_ID = 2998;
    /** إشعار حالة الرصد الثابت في MonitorService؛ لا يُمس أبدًا هنا. */
    public static final int FOREGROUND_NOTIFICATION_ID = 1001;

    private NotificationPolicy() {
    }

    /**
     * يرتّب نسخة بوقت النشر التقديري/العمر (لا ترتيب الاكتشاف) ويعيد كل
     * الجديد: الإشعار الواحد يمثّله كله بعدّ الإضافي، فيُعلَّم كله notified
     * ولا يعود إعلان أقدم ليستبدل الأحدث في فحص لاحق. overflow يبقى لمعناه
     * الأصلي: ما تعذّر تنبيهه فعلًا (إشعارات معطلة/فشل إرسال).
     */
    public static List<Listing> representedBatch(List<Listing> eligible) {
        ArrayList<Listing> sorted = new ArrayList<Listing>();
        if (eligible != null) {
            for (Listing listing : eligible) {
                if (listing != null) {
                    sorted.add(listing);
                }
            }
        }
        RecentListings.sortNewestFirst(sorted);
        return sorted;
    }

    /**
     * مهلة حدّ الساعتين: عمر الإعلان بالدقائق الكاملة، فعمر 120 عند الرصد
     * يعني أنه على الحدّ تمامًا. دقيقة واحدة موجبة صغيرة حتى لا يبقى
     * الإشعار بلا مهلة أبدًا (صفر عند المستدعي = لا setTimeoutAfter)،
     * ودون أن يتجاوز عمليًا حدّ الساعتين بأكثر من دقة قياس العمر نفسه.
     */
    public static final long BOUNDARY_TIMEOUT_MS = 60000L;

    /**
     * مهلة اختفاء الإشعار تلقائيًا عند بلوغ الإعلان ساعتين، دون فحص إضافي.
     * صفر يعني عمرًا مجهولًا/منتهيًا فلا مهلة تُضبط (والمنتهي لا يُنبَّه أصلًا).
     * عند عمر 119 تبقى دقيقة، وعند 120 بالضبط مهلة حدّ موجبة صغيرة
     * ({@link #BOUNDARY_TIMEOUT_MS} من لحظة الرصد، تنقص بما مضى منذها)،
     * وعند 121 صفر لأنه منتهٍ أصلًا ولا يُنبَّه.
     */
    public static long timeoutMillis(Listing listing, long now) {
        if (listing == null || listing.ageMinutes < 0 || listing.ageMinutes > 120
                || listing.seenAt <= 0) {
            return 0L;
        }
        long remaining = listing.seenAt
                + (120L - listing.ageMinutes) * 60000L - now;
        if (remaining > 0) {
            return remaining;
        }
        if (listing.ageMinutes == 120 && remaining > -BOUNDARY_TIMEOUT_MS) {
            // على الحدّ: مهلة موجبة صغيرة من الرصد، لا من الآن إن تأخر
            // الإرسال؛ وبعد انقضائها صفر فلا يُحيا إشعار قديم بمهلة جديدة.
            return remaining + BOUNDARY_TIMEOUT_MS;
        }
        return 0L;
    }

    /** هل الإعلان المغلق/المحذوف هو نفسه الظاهر في الإشعار الواحد؟ */
    public static boolean isDisplayedListing(String displayedId, String listingId) {
        return displayedId != null && !displayedId.trim().isEmpty()
                && listingId != null
                && displayedId.trim().equals(listingId.trim());
    }

    public static int additionalCount(int eligibleCount) {
        return Math.max(0, eligibleCount - 1);
    }

    public static String additionalText(int additionalCount) {
        if (additionalCount <= 0) {
            return "";
        }
        if (additionalCount == 1) {
            return "وإعلان جديد إضافي واحد داخل التطبيق";
        }
        if (additionalCount == 2) {
            return "وإعلانان جديدان إضافيان داخل التطبيق";
        }
        return "و" + additionalCount + " إعلانات جديدة إضافية داخل التطبيق";
    }

    /**
     * إشعارات الإصدارات السابقة: ID مختلف لكل إعلان يبدأ من 3000، على قناة
     * alerts. لا نلغي الإشعار الواحد الحالي ولا التهدئة ولا حالة الرصد.
     */
    public static boolean shouldCancelLegacyListingNotification(
            int notificationId, String channelId) {
        // "alerts" هي MonitorEngine.CHANNEL_ALERTS؛ حرفية هنا لبقاء الكلاس نقيًا.
        return "alerts".equals(channelId)
                && notificationId >= 3000
                && notificationId != SINGLE_LISTING_NOTIFICATION_ID
                && notificationId != COOLDOWN_NOTIFICATION_ID
                && notificationId != FOREGROUND_NOTIFICATION_ID;
    }
}
