package com.ali.rasidalerts;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/**
 * اختبارات وحدة جديدة كُتبت أثناء استرجاع المشروع من APK (2027-01-01).
 * ليست الاختبارات الأصلية الـ546، فتلك لم تكن في الـAPK ولا يمكن استرجاعها.
 * تغطي القواعد الحرجة: قاعدة الساعتين ومجهول العمر، فلتر الإصدارات،
 * تحليل الإعلانات والعمر، رسالة البائع، وحالة القائمة الفارغة.
 * التشغيل: ./run-tests.sh
 */
public final class RecoveryTests {
    private static int passed;
    private static int failed;

    private RecoveryTests() {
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


    private static int argb(int r, int g, int b) {
        return 0xff000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static int[] syntheticScene(int width, int height, int seed) {
        int[] pixels = new int[width * height];
        long state = seed * 2654435761L + 12345L;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                state = state * 6364136223846793005L + 1442695040888963407L;
                int noise = (int) ((state >>> 59) & 15);
                int r = 35 + ((x + seed * 17) % width) * 180 / width + noise;
                int g = 55 + ((y + seed * 11) % height) * 150 / height + ((x / 18 + y / 14 + seed) % 3) * 22;
                int b = 90 + ((x * (1 + seed % 3) + y + seed * 9) % 70);
                int shift = (seed % 5) * 9;
                if (x > width / 4 + shift && x < width * 3 / 4 + shift && y > height / 5 && y < height * 4 / 5) {
                    r = 225 - y;
                    g = 225 - y;
                    b = 230 - y;
                }
                int circleX = width / 2 + ((seed % 7) - 3) * 11;
                int circleY = height / 2 + ((seed % 5) - 2) * 9;
                if ((x - circleX) * (x - circleX) + (y - circleY) * (y - circleY) < 500) {
                    r = 25;
                    g = 35;
                    b = 55;
                }
                if ((x + seed * 13) % 37 < 4 || (y + seed * 7) % 29 < 3) {
                    r = 150;
                    g = 55;
                    b = 45;
                }
                pixels[y * width + x] = argb(r, g, b);
            }
        }
        return pixels;
    }

    private static int[] stockScene(int width, int height) {
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int value = 252;
                if (x > width / 3 && x < width * 2 / 3 && y > height / 6 && y < height * 5 / 6) {
                    value = 238;
                }
                pixels[y * width + x] = argb(value, value, value);
            }
        }
        return pixels;
    }

    private static int[] resizePixels(int[] source, int width, int height, int newWidth, int newHeight) {
        int[] out = new int[newWidth * newHeight];
        for (int y = 0; y < newHeight; y++) {
            for (int x = 0; x < newWidth; x++) {
                out[y * newWidth + x] = source[(y * height / newHeight) * width + x * width / newWidth];
            }
        }
        return out;
    }

    private static int[] brightnessAndNoise(int[] source, int brightness, int noise, int seed) {
        int[] out = new int[source.length];
        long state = seed;
        for (int i = 0; i < source.length; i++) {
            state = state * 6364136223846793005L + 1442695040888963407L;
            int delta = brightness + (int) ((state >>> 60) % (noise * 2 + 1)) - noise;
            int pixel = source[i];
            out[i] = argb(((pixel >>> 16) & 255) + delta,
                    ((pixel >>> 8) & 255) + delta, (pixel & 255) + delta);
        }
        return out;
    }

    private static int[] cropPixels(int[] source, int width, int height,
                                    int left, int top, int right, int bottom) {
        int newWidth = right - left;
        int newHeight = bottom - top;
        int[] out = new int[newWidth * newHeight];
        for (int y = 0; y < newHeight; y++) {
            System.arraycopy(source, (top + y) * width + left, out, y * newWidth, newWidth);
        }
        return out;
    }

    private static int[] bottomBar(int[] source, int width, int height, int barHeight) {
        int[] out = Arrays.copyOf(source, source.length);
        for (int y = height - barHeight; y < height; y++) {
            for (int x = 0; x < width; x++) {
                out[y * width + x] = argb(20, 20, 20);
            }
        }
        return out;
    }

    private static DuplicateGuard.Fingerprint manualFingerprint(int flippedBits, int distinctiveness) {
        long[] hash = new long[4];
        for (int i = 0; i < flippedBits; i++) {
            hash[i / 64] |= 1L << (i % 64);
        }
        int[] color = new int[64];
        Arrays.fill(color, 0x888);
        return new DuplicateGuard.Fingerprint(
                flippedBits == 0 ? "https://images.haraj.com.sa/manual/a.jpg"
                        : "https://images.haraj.com.sa/manual/b.jpg",
                hash, Arrays.copyOf(hash, hash.length), color,
                Arrays.copyOf(color, color.length), distinctiveness, 1333);
    }

    public static void main(String[] args) {
        long now = 1_700_000_000_000L;

        // ---- قاعدة الساعتين ومجهول العمر ----
        check("age 0 allowed", ListingFilter.isAgeAllowed(0));
        check("age 120 allowed", ListingFilter.isAgeAllowed(120));
        check("age 121 rejected", !ListingFilter.isAgeAllowed(121));
        check("unknown age (-1) rejected", !ListingFilter.isAgeAllowed(-1));
        check("still allowed at exactly 120",
                ListingFilter.isStillAgeAllowed(listing("1", "سوني 5", 60, now - 60L * 60000), now));
        check("still rejected at 121",
                !ListingFilter.isStillAgeAllowed(listing("1", "سوني 5", 60, now - 61L * 60000), now));
        check("unknown age never still-allowed",
                !ListingFilter.isStillAgeAllowed(listing("1", "سوني 5", -1, now), now));
        check("no seenAt rejected",
                !ListingFilter.isStillAgeAllowed(listing("1", "سوني 5", 10, 0), now));
        check("null listing rejected", !ListingFilter.isStillAgeAllowed(null, now));
        eq("current age grows with time", 90,
                listing("1", "x", 30, now - 60L * 60000).currentAgeMinutes(now));
        eq("unknown current age stays -1", -1,
                listing("1", "x", -1, now).currentAgeMinutes(now));

        // ---- تحويل نص العمر ----
        eq("الآن = 0", 0, ListingParser.ageToMinutes("الآن"));
        eq("قبل لحظات = 0", 0, ListingParser.ageToMinutes("قبل لحظات"));
        eq("قبل دقيقة = 1", 1, ListingParser.ageToMinutes("قبل دقيقة"));
        eq("قبل دقيقتين = 2", 2, ListingParser.ageToMinutes("قبل دقيقتين"));
        eq("قبل 5 دقائق", 5, ListingParser.ageToMinutes("قبل 5 دقائق"));
        eq("قبل ساعة = 60", 60, ListingParser.ageToMinutes("قبل ساعة"));
        eq("قبل ساعتين = 120", 120, ListingParser.ageToMinutes("قبل ساعتين"));
        eq("قبل 3 ساعات = 180", 180, ListingParser.ageToMinutes("قبل 3 ساعات"));
        eq("أمس = 1440", 1440, ListingParser.ageToMinutes("أمس"));
        eq("قبل يومين = 2880", 2880, ListingParser.ageToMinutes("قبل يومين"));
        eq("2 hours ago", 120, ListingParser.ageToMinutes("2 hours ago"));
        eq("half an hour ago", 30, ListingParser.ageToMinutes("half an hour ago"));
        eq("unknown age text = -1", -1, ListingParser.ageToMinutes("غير معروف"));
        eq("null age = -1", -1, ListingParser.ageToMinutes(null));

        // ---- فلتر الإصدارات ----
        eq("default mask", 3, ListingFilter.normalizeEditionMask(0));
        eq("mask kept", 5, ListingFilter.normalizeEditionMask(5));
        eq("mask clipped", 7, ListingFilter.normalizeEditionMask(15));
        eq("classify fat", 1, ListingFilter.classifyTitle("سوني 5 فات للبيع"));
        eq("classify slim", 2, ListingFilter.classifyTitle("سوني 5 سليم"));
        eq("classify pro", 4, ListingFilter.classifyTitle("PS5 Pro"));
        eq("classify unknown", 0, ListingFilter.classifyTitle("سوني 5"));
        eq("model CFI-1200 fat", 1, ListingFilter.classifyModelNumber("CFI-1200"));
        eq("model CFI-2000 slim", 2, ListingFilter.classifyModelNumber("CFI-2000"));
        eq("model CFI-7000 pro", 4, ListingFilter.classifyModelNumber("CFI-7000"));
        check("fat matches default", ListingFilter.editionMatches(1, 3));
        check("pro rejected by default", !ListingFilter.editionMatches(4, 3));
        check("pro matches all", ListingFilter.editionMatches(4, 7));
        check("unknown edition matches default", ListingFilter.editionMatches(0, 3));
        check("unknown edition rejected by pro-only", !ListingFilter.editionMatches(0, 4));

        // ---- قبول الإعلان كجهاز ----
        check("accepts ps5 fat",
                ListingFilter.accepts(listing("1", "سوني 5 فات", 10, now), "سوني 5", 3, 0));
        check("rejects pro under default",
                !ListingFilter.accepts(listing("1", "سوني 5 برو", 10, now), "سوني 5", 3, 0));
        check("accepts pro when selected",
                ListingFilter.accepts(listing("1", "سوني 5 برو", 10, now), "سوني 5", 7, 0));
        check("rejects wanted ad",
                !ListingFilter.accepts(listing("1", "مطلوب سوني 5", 10, now), "سوني 5", 7, 0));
        check("rejects controller ad",
                !ListingFilter.accepts(listing("1", "يد سوني 5", 10, now), "سوني 5", 7, 0));
        check("rejects ps4",
                !ListingFilter.accepts(listing("1", "سوني 4 للبيع", 10, now), "سوني 5", 7, 0));
        Listing priced = listing("1", "سوني 5 فات", 10, now);
        priced.price = 2000;
        check("rejects over max price", !ListingFilter.accepts(priced, "سوني 5", 7, 1500));
        check("accepts under max price", ListingFilter.accepts(priced, "سوني 5", 7, 2500));

        // ---- تحليل الإعلانات من JSON-LD ----
        String html = "<script type=\"application/ld+json\">{\"@type\":\"ItemList\","
                + "\"itemListElement\":[{\"@type\":\"ListItem\",\"item\":{"
                + "\"url\":\"https://haraj.com.sa/12345678/sony-5\","
                + "\"name\":\"سوني 5 سليم\",\"description\":\"نظيف مع الكرتون\","
                + "\"offers\":{\"price\":\"1500\"}}}]} </script>";
        List<Listing> parsed = ListingParser.parse(html);
        eq("parse count", 1, parsed.size());
        if (!parsed.isEmpty()) {
            eq("parse id", "12345678", parsed.get(0).id);
            eq("parse title", "سوني 5 سليم", parsed.get(0).title);
            eq("parse price", 1500L, parsed.get(0).price);
        }
        eq("parse empty", 0, ListingParser.parse("").size());
        eq("parse null", 0, ListingParser.parse(null).size());

        // ---- آخر 5 فقط وإخفاء مجهول العمر/المخفي ----
        List<Listing> many = new ArrayList<Listing>();
        for (int i = 0; i < 8; i++) {
            many.add(listing(String.valueOf(100 + i), "سوني 5", i * 10, now));
        }
        List<Listing> visible = RecentListings.visible(many, Collections.<Listing>emptyList(), 7, now);
        check("visible capped at 5", visible.size() <= 5);
        List<Listing> withUnknown = new ArrayList<Listing>(Arrays.asList(
                listing("201", "سوني 5", -1, now),
                listing("202", "سوني 5", 200, now),
                listing("203", "سوني 5", 30, now)));
        List<Listing> filtered = RecentListings.visible(withUnknown,
                Collections.<Listing>emptyList(), 7, now);
        eq("unknown and old hidden", 1, filtered.size());
        if (!filtered.isEmpty()) {
            eq("only fresh remains", "203", filtered.get(0).id);
        }
        List<Listing> hiddenFiltered = RecentListings.visible(withUnknown,
                Collections.<Listing>emptyList(), 7, now, new HashSet<String>(Arrays.asList("203")));
        eq("hidden key removed", 0, hiddenFiltered.size());

        // ---- رسالة البائع ----
        String msg = SellerMessage.build("سوني 5 فات", "", 1);
        check("message starts with greeting", msg.startsWith("السلام عليكم، عارض سوني 5"));
        check("message asks availability", msg.contains("الجهاز باقي موجود"));
        check("message single question mark at end",
                msg.endsWith("؟") && msg.indexOf('؟') == msg.length() - 1);
        check("message no price talk", !msg.contains("سعر") && !msg.contains("دفع"));
        check("message asks accessories", msg.contains("وش الأغراض اللي معه"));
        check("message asks box", msg.contains("الكرتون موجود"));
        String msgBox = SellerMessage.build("سوني 5", "معه الكرتون واغراضه كامله", 2);
        check("no box question when stated", !msgBox.contains("والكرتون موجود"));
        check("no accessories question when complete", !msgBox.contains("وش الأغراض اللي معه"));
        String msgUnopened = SellerMessage.build("سوني 5", "جديد ما انفتح بالكرتون", 2);
        check("no opened question when unopened", !msgUnopened.contains("هل الجهاز مفتوح"));

        // ---- حالة القائمة الفارغة ----
        eq("kind blocked", EmptyListingsState.BLOCKED,
                EmptyListingsState.kind(true, now - 60000, now - 60000, now - 3600000, now + 60000, "", now, 5));
        eq("kind not checked", EmptyListingsState.NOT_CHECKED,
                EmptyListingsState.kind(true, 0, 0, 0, 0, "", now, 5));
        eq("kind error", EmptyListingsState.ERROR,
                EmptyListingsState.kind(true, now - 60000, now - 60000, now - 3600000, 0, "خطأ", now, 5));
        eq("kind normal", EmptyListingsState.NORMAL,
                EmptyListingsState.kind(true, now - 60000, now - 60000, now - 3600000, 0, "", now, 5));
        eq("editions label default", "فات + سليم", EmptyListingsState.editionsLabel(3));
        eq("editions label all", "فات + سليم + برو", EmptyListingsState.editionsLabel(7));
        eq("editions label empty falls back", "فات + سليم", EmptyListingsState.editionsLabel(0));
        check("normal body mentions two hours",
                EmptyListingsState.body(0, 3, true).contains("ساعتين أو أقل"));
        check("normal body mentions unknown hidden",
                EmptyListingsState.body(0, 3, true).contains("مجهول العمر ما يظهر"));
        check("not-checked title does not claim empty",
                !EmptyListingsState.title(1).contains("ما فيه إعلانات مطابقة"));

        // ---- سياسة الروابط ----
        check("haraj url allowed", UrlPolicy.isAllowedHarajUrl("https://haraj.com.sa/tags/ps5"));
        check("www haraj allowed", UrlPolicy.isAllowedHarajUrl("https://www.haraj.com.sa/12345678"));
        check("http rejected", !UrlPolicy.isAllowedHarajUrl("http://haraj.com.sa/12345678"));
        check("other host rejected", !UrlPolicy.isAllowedHarajUrl("https://example.com/12345678"));
        check("lookalike host rejected", !UrlPolicy.isAllowedHarajUrl("https://haraj.com.sa.evil.com/1"));

        // ---- صحة الفحص والخزنة ----
        check("stale after threshold", CheckHealth.isStale(now - 3600000, now - 3600000, now, 5));
        check("fresh not stale", !CheckHealth.isStale(now - 60000, now - 60000, now, 5));
        check("vault expired at 7 days", VaultLogic.isExpired(now - 604800000L, now));
        check("vault not expired before", !VaultLogic.isExpired(now - 604799999L, now));
        eq("effective savedAt prefers index", 111L, VaultLogic.effectiveSavedAt(111, 222, 333));
        eq("effective savedAt falls back to file", 222L, VaultLogic.effectiveSavedAt(0, 222, 333));
        check("code gate rejects short", !CodeGate.isValid("123"));
        check("code gate rejects letters", !CodeGate.isValid("abcde"));
        check("code gate rejects null", !CodeGate.isValid(null));


        // ---- إصلاح 1.7.8: مسارات حظر/خطأ الجلب (المنطق النقي حولها) ----
        // MonitorEngine نفسه يعتمد على أندرويد ولا يُجمَّع هنا؛ هذه الاختبارات
        // تغطي قرارات الحظر/التهدئة/الخطأ/الميزانية التي يستخدمها مسار الجلب،
        // وبنية catch نفسها موثقة بمقارنة dex في RECOVERY-NOTES.
        check("captcha page looks blocked",
                ListingParser.looksBlocked("<html><form>captcha verify</form></html>"));
        check("arabic verify page looks blocked",
                ListingParser.looksBlocked("<html>أكمل التحقق للمتابعة</html>"));
        check("robot page looks blocked",
                ListingParser.looksBlocked("<html>are you a robot?</html>"));
        check("normal search page not blocked",
                !ListingParser.looksBlocked("<html><a href=\"/12345678\">سوني 5</a> قبل ساعة</html>"));
        check("captcha in script only not blocked",
                !ListingParser.looksBlocked("<html><script>captcha verify</script>سوني 5</html>"));
        check("null page not blocked", !ListingParser.looksBlocked(null));
        eq("first block cooldown 30m", 30L * 60000, CheckHealth.cooldownMs(1));
        eq("repeat block cooldown 60m", 60L * 60000, CheckHealth.cooldownMs(2));
        eq("no block no cooldown", 0L, CheckHealth.cooldownMs(0));
        check("budget exceeded after 90s", CheckHealth.checkBudgetExceeded(now, now + 90001));
        check("budget ok within 90s", !CheckHealth.checkBudgetExceeded(now, now + 90000));
        check("network error has friendly text",
                !CheckHealth.friendlyFetchError(new java.net.UnknownHostException("haraj")).isEmpty());
        check("timeout error has friendly text",
                !CheckHealth.friendlyFetchError(new java.net.SocketTimeoutException()).isEmpty());
        check("certificate error detected",
                CheckHealth.isCertificateError(new javax.net.ssl.SSLHandshakeException("certificate")));
        check("no retry after first generic failure", !CheckHealth.shouldRetry(1, false, false));
        check("retry once on generic failure", CheckHealth.shouldRetry(0, false, false));
        check("no retry when interrupted", !CheckHealth.shouldRetry(0, false, true));

        // ---- إصلاح 1.7.8: تصنيف الوصف والتطبيع ----
        eq("classify description slim", 2, ListingFilter.classifyDescription("سوني 5 سليم ونظيف"));
        eq("classify description fat", 1, ListingFilter.classifyDescription("سوني 5 فات مع يدتين"));
        eq("classify description empty", 0, ListingFilter.classifyDescription(""));
        eq("classify description null", 0, ListingFilter.classifyDescription(null));
        eq("normalize strips diacritics", ListingFilter.normalize("سوني 5"),
                ListingFilter.normalize("سُونِي 5"));
        eq("normalize strips tatweel", ListingFilter.normalize("سوني"),
                ListingFilter.normalize("ســوني"));
        check("candidate device plain", ListingFilter.isCandidateDevice(listing("2", "سوني 5 للبيع", 10, now), 0));
        check("neither candidate nor generic",
                !ListingFilter.isCandidateDevice(listing("3", "طاولة خشب", 10, now), 0)
                        && !ListingFilter.isGenericConsoleCandidate(listing("3", "طاولة خشب", 10, now), 0));

        // ---- إصلاح 1.7.9: بوابات قبول checkNowLocked المقلوبة ----
        check("fetch desc when unclassified, no recent attempt",
                CheckHealth.shouldFetchDescription(0, false, false));
        check("no fetch desc when already classified",
                !CheckHealth.shouldFetchDescription(2, false, false));
        check("no fetch desc after recent attempt",
                !CheckHealth.shouldFetchDescription(0, true, false));
        check("no fetch desc when skip flag set",
                !CheckHealth.shouldFetchDescription(0, false, true));
        check("first zero streak not suspect", !CheckHealth.zeroSuspectDecision(1, false, 0));
        check("second zero streak suspect", CheckHealth.zeroSuspectDecision(2, false, 0));
        check("unrecognized page suspect", CheckHealth.zeroSuspectDecision(1, true, 0));
        check("explicit empty not suspect", !CheckHealth.zeroSuspectDecision(1, false, 1));
        check("generic mentions ps5 gate",
                ListingFilter.mentionsPs5("للبيع سوني 5 نظيف")
                        && !ListingFilter.mentionsPs5("للبيع سوني نظيف"));
        check("title-classified slim accepted by default mask",
                ListingFilter.editionMatches(ListingFilter.classifyTitle("سوني 5 سليم"), 3));
        check("unknown-edition candidate accepted by default mask",
                ListingFilter.isCandidateDevice(listing("4", "سوني 5 للبيع", 10, now), 0)
                        && ListingFilter.editionMatches(0, 3));
        java.util.Map<String, Long> hiddenMap = new java.util.LinkedHashMap<>();
        hiddenMap.put(" 70000003 ", Long.valueOf(now));
        check("pruneHiddenInPlace detects trimmed-key change",
                ListingActions.pruneHiddenInPlace(hiddenMap, now)
                        && hiddenMap.containsKey("70000003"));


        // ---- 1.7.12: جهاز PS5 نفسه فقط، وأي شيء جانبي يُستبعد مباشرة ----
        String[] accessoryTitles = {
                "وحدة M.2 مخصصة لسوني 5", "سوني 5 وحدة M.2", "M2 SSD لسوني 5",
                "سوني 5 NVMe 1 تيرا", "وحدة تخزين سوني 5", "سوني 5 وحدة تخزين اضافية",
                "هاردسك متوافق مع PS5", "سوني 5 هارد خارجي", "ذاكرة تخزين للسوني 5",
                "يد سوني 5", "سوني 5 يد", "قير سوني 5", "سوني 5 كنترولر DualSense",
                "يد برو سوني 5", "سماعة سوني 5", "سوني 5 سماعة Pulse", "هيدسيت خاص بسوني 5",
                "شاحن يد سوني 5", "سوني 5 قاعدة شحن", "قاعدة سوني 5", "سوني 5 ستاند",
                "كفر سوني 5 سليم", "سوني 5 غطاء", "مروحة تبريد سوني 5", "سوني 5 مبرد",
                "شنطة سوني 5", "سوني 5 كيبل HDMI", "محول سوني 5", "ريموت PS5",
                "بطارية يد سوني 5", "قطع غيار سوني 5", "ازرار يد سوني 5", "منفذ شحن سوني 5",
                "شريط سوني 5", "سوني 5 لعبة", "حساب سوني 5", "اشتراك بلس سوني 5",
                "شاشة مناسبة لسوني 5", "كاميرا PS5", "Portal سوني 5", "VR2 سوني 5",
                "ملحقات سوني 5", "سوني 5 اكسسوارات", "طقم ملحقات سوني 5",
                "سوني يد تحكم", "سماعة سوني", "سوني سماعة"
        };
        for (String title : accessoryTitles) {
            check("accessory excluded: " + title,
                    ListingFilter.isAccessoryOnlyTitle(title)
                            && !ListingFilter.isCandidateDevice(listing("a", title, 10, now), 0)
                            && !ListingFilter.isGenericConsoleCandidate(listing("a", title, 10, now), 0));
        }
        String[] deviceTitles = {
                "سوني 5 سليم مع يدين وسماعة", "جهاز سوني 5 مع وحدة M.2 اضافية",
                "سوني 5 سليم 1 تيرا", "سوني 5 825 جيجا", "سوني 5 سليم ذاكرة 1 تيرا",
                "جهاز فقط بدون يد سوني 5", "سوني 5 فات بدون يد", "سوني 5 برو مع قاعدة شحن وسماعة",
                "سوني 5 سليم مدخل شريط مع شريط كورة", "سوني 5 ديجيتال مع حساب",
                "جهاز سوني 5 كامل اغراضه", "سوني 5 سليم + يد اضافية", "باقة سوني 5 سليم ويد وسماعة",
                "يد وجهاز سوني 5 سليم", "سوني 5 سليم بالكرتون واغراضه كاملة"
        };
        for (String title : deviceTitles) {
            check("device bundle kept: " + title,
                    !ListingFilter.isAccessoryOnlyTitle(title)
                            && ListingFilter.isCandidateDevice(listing("d", title, 10, now), 0));
        }
        check("screenshot controller excluded", ListingFilter.isAccessoryOnlyTitle("تحكم بلايستيشن 5"));
        check("screenshot USB hub excluded", ListingFilter.isAccessoryOnlyTitle(
                "موزع منافذ USB أصلي من شركة DOBE لجهاز PS5 Slim (جديد لم يُس"));
        check("screenshot device kept", !ListingFilter.isAccessoryOnlyTitle("سوني فايف نظيف جدًا")
                && ListingFilter.isCandidateDevice(listing("shot", "سوني فايف نظيف جدًا", 120, now), 0));
        Listing descAccessory = listing("desc1", "سوني 5 سليم", 10, now);
        descAccessory.description = "المعروض سماعة فقط متوافقة مع سوني 5، الجهاز غير مشمول";
        check("description accessory-only excluded", ListingFilter.isAccessoryOnlyListing(descAccessory)
                && !ListingFilter.isCandidateDevice(descAccessory, 0));
        Listing descStorage = listing("desc2", "سوني 5", 10, now);
        descStorage.description = "وحدة تخزين M.2 مخصصة لسوني 5 بسعة 1 تيرا";
        check("description M.2-only excluded", ListingFilter.isAccessoryOnlyListing(descStorage));
        Listing descDevice = listing("desc3", "سوني 5 سليم", 10, now);
        descDevice.description = "الجهاز نظيف مع يدين وسماعة وكرتونه واغراضه كاملة";
        check("description device bundle kept", !ListingFilter.isAccessoryOnlyListing(descDevice)
                && ListingFilter.isCandidateDevice(descDevice, 0));
        Listing descOneController = listing("desc5", "سوني 5 سلم", 10, now);
        descOneController.description = "سوني 5 سلم مع يد وحده و سلك سوني السوني نضيف سبب البيع بحاجة الفلوس فقط";
        check("one controller with device kept", !ListingFilter.isAccessoryOnlyListing(descOneController)
                && ListingFilter.isCandidateDevice(descOneController, 0));
        check("controller-head title excluded", ListingFilter.isAccessoryOnlyTitle("تحكم بلايستيشن 5"));
        Listing descEmpty = listing("desc4", "سوني 5 سليم", 10, now);
        descEmpty.description = "";
        check("empty description does not invent accessory deletion",
                !ListingFilter.isAccessoryOnlyListing(descEmpty));
        List<Listing> storedMixed = new ArrayList<Listing>(Arrays.asList(
                listing("s1", "سوني 5 وحدة M.2", 5, now),
                listing("s2", "سوني 5 سليم مع يدين", 6, now),
                listing("s3", "سماعة سوني 5", 7, now)));
        eq("stored accessory filter removes side items", 2, ListingFilter.filterAccessoryListings(storedMixed));
        eq("stored accessory filter keeps device", 1, storedMixed.size());
        check("recent visible excludes stored accessory",
                RecentListings.visible(Arrays.asList(
                        listing("r1", "سوني 5 يد", 5, now),
                        listing("r2", "سوني 5 سليم", 6, now)),
                        Collections.<Listing>emptyList(), 7, now).size() == 1);

        // ---- 1.7.11: بصمة إعادة نشر إعلان أُغلق بالزرين القديمين فقط ----
        Listing dupSource = listing("80000001", "سوني 5 سليم مع يدتين وكرتون حي النزهة", 30, now);
        dupSource.description = "الجهاز نظيف جدا استخدام خفيف مع يدتين اصلية وكرتون وسلك باور وشاحن يد وقاعدة شحن البيع بسبب السفر";
        dupSource.imageUrl = "https://images.haraj.com.sa/a/photo1.jpg?size=large";
        dupSource.edition = 2;
        dupSource.price = 1500;
        int[] scene = syntheticScene(160, 120, 7);
        DuplicateGuard.Fingerprint sceneFp = DuplicateGuard.fromPixels(dupSource.imageUrl, scene, 160, 120);
        check("duplicate fingerprint created", sceneFp != null && sceneFp.isValid());
        check("duplicate fingerprint encode/decode",
                sceneFp != null && DuplicateGuard.Fingerprint.decode(dupSource.imageUrl, sceneFp.encode()) != null
                        && DuplicateGuard.hamming(sceneFp.dHash,
                                DuplicateGuard.Fingerprint.decode(dupSource.imageUrl, sceneFp.encode()).dHash) == 0);
        eq("image key strips query", "https://images.haraj.com.sa/a/photo1.jpg",
                DuplicateGuard.normalizeImageKey("https://IMAGES.haraj.com.sa/a/photo1.jpg?size=large#x"));
        eq("haraj image size and live suffix normalized",
                DuplicateGuard.normalizeImageKey("https://mimg6cdn.haraj.com.sa/userfiles30/2027-01-01/900x1200_ABC_live.jpg"),
                DuplicateGuard.normalizeImageKey("https://mimg6cdn.haraj.com.sa/userfiles30/2027-01-01/1350x1800_ABC.jpg?x=1"));
        check("decoded fingerprint image key normalized for exact-url match",
                sceneFp != null && DuplicateGuard.Fingerprint.decode(
                        "https://mimg6cdn.haraj.com.sa/userfiles30/2027-01-01/1350x1800_ABC_live.jpg?x=1",
                        sceneFp.encode()).imageKey.equals(
                        "https://mimg6cdn.haraj.com.sa/userfiles30/2027-01-01/ABC.jpg"));
        check("corrupt fingerprint decode fail-open",
                DuplicateGuard.Fingerprint.decode(dupSource.imageUrl, "not-a-fingerprint") == null);

        Listing repost = listing("80000002", "سوني 5 سليم يدتين وكرتون النزهة", 5, now);
        repost.description = "استخدام خفيف الجهاز نظيف مع يدتين اصلية والكرتون وسلك الباور وشاحن اليد وقاعدة الشحن سبب البيع السفر";
        repost.imageUrl = "https://images.haraj.com.sa/b/reuploaded.jpg";
        repost.edition = 2;
        repost.price = 1250; // تغيير السعر وحده لا يمنع الإخفاء
        check("same image and description repost hidden despite new id and price",
                DuplicateGuard.compare(dupSource, sceneFp, repost,
                        DuplicateGuard.fromPixels(repost.imageUrl, scene, 160, 120)).duplicate);
        int[] resized = resizePixels(scene, 160, 120, 80, 60);
        check("resized repost image hidden",
                DuplicateGuard.compare(dupSource, sceneFp, repost,
                        DuplicateGuard.fromPixels(repost.imageUrl, resized, 80, 60)).duplicate);
        int[] compressedLike = brightnessAndNoise(scene, 12, 5, 99);
        check("brightness/noise recompressed repost hidden",
                DuplicateGuard.compare(dupSource, sceneFp, repost,
                        DuplicateGuard.fromPixels(repost.imageUrl, compressedLike, 160, 120)).duplicate);
        int[] cropped = cropPixels(scene, 160, 120, 13, 10, 147, 110);
        check("cropped repost image hidden",
                DuplicateGuard.compare(dupSource, sceneFp, repost,
                        DuplicateGuard.fromPixels(repost.imageUrl, cropped, 134, 100)).duplicate);
        int[] watermarked = bottomBar(scene, 160, 120, 10);
        check("bottom watermark bar repost hidden",
                DuplicateGuard.compare(dupSource, sceneFp, repost,
                        DuplicateGuard.fromPixels(repost.imageUrl, watermarked, 160, 120)).duplicate);

        Listing differentListing = listing("80000003", "سوني 5 فات مع شريطين حي الشاطئ", 5, now);
        differentListing.description = "فات نسخة الاقراص مع شريط كورة وشريط سباق وسماعة وشنطة تنقل الحالة جيدة جدا";
        differentListing.imageUrl = "https://images.haraj.com.sa/c/other.jpg";
        differentListing.edition = 1;
        int[] otherScene = syntheticScene(160, 120, 41);
        check("different listing from same seller passes",
                !DuplicateGuard.compare(dupSource, sceneFp, differentListing,
                        DuplicateGuard.fromPixels(differentListing.imageUrl, otherScene, 160, 120)).duplicate);
        Listing sameTextDifferentImage = listing("80000004", dupSource.title, 5, now);
        sameTextDifferentImage.description = dupSource.description;
        sameTextDifferentImage.imageUrl = differentListing.imageUrl;
        sameTextDifferentImage.edition = 2;
        check("copied text with different image passes",
                !DuplicateGuard.compare(dupSource, sceneFp, sameTextDifferentImage,
                        DuplicateGuard.fromPixels(sameTextDifferentImage.imageUrl, otherScene, 160, 120)).duplicate);
        Listing sameImageDifferentText = listing("80000005", "سوني 5 برو مع سماعة وشنطة حي الروضة", 5, now);
        sameImageDifferentText.description = "برو جديد مغلف ضمان سنتين فاتورة شراء هدية سماعة وشنطة واستلام من المحل";
        sameImageDifferentText.imageUrl = repost.imageUrl;
        sameImageDifferentText.edition = 2;
        check("same image alone never hides different text",
                !DuplicateGuard.compare(dupSource, sceneFp, sameImageDifferentText,
                        DuplicateGuard.fromPixels(sameImageDifferentText.imageUrl, scene, 160, 120)).duplicate);
        check("missing fingerprint fail-open",
                !DuplicateGuard.compare(dupSource, sceneFp, repost, null).duplicate
                        && !DuplicateGuard.compare(dupSource, null, repost, sceneFp).duplicate);

        Listing needsDesc = listing("80000006", "سوني 5", 5, now);
        needsDesc.description = "";
        needsDesc.imageUrl = repost.imageUrl;
        needsDesc.edition = 2;
        DuplicateGuard.Match possible = DuplicateGuard.compare(dupSource, sceneFp, needsDesc,
                DuplicateGuard.fromPixels(needsDesc.imageUrl, scene, 160, 120));
        check("strong image with missing description is possible not hidden",
                !possible.duplicate && possible.possibleNeedsDescription);

        int[] stock = stockScene(160, 120);
        DuplicateGuard.Fingerprint stockFp = DuplicateGuard.fromPixels(
                "https://images.haraj.com.sa/stock/ps5.jpg", stock, 160, 120);
        Listing stockSource = listing("80000007", "سوني 5 للبيع", 30, now);
        stockSource.description = "سوني 5 نظيف للبيع";
        stockSource.imageUrl = "https://images.haraj.com.sa/stock/ps5.jpg";
        stockSource.edition = 2;
        Listing stockCandidate = listing("80000008", "سوني 5 للبيع", 5, now);
        stockCandidate.description = "سوني 5 نظيف للبيع";
        stockCandidate.imageUrl = "https://images.haraj.com.sa/stock/ps5-copy.jpg";
        stockCandidate.edition = 2;
        check("generic stock image with generic text passes",
                stockFp != null && !DuplicateGuard.compare(stockSource, stockFp, stockCandidate,
                        DuplicateGuard.fromPixels(stockCandidate.imageUrl, stock, 160, 120)).duplicate);
        stockSource.description = dupSource.description;
        stockCandidate.description = dupSource.description;
        check("generic stock image with near-identical rich description hidden",
                DuplicateGuard.compare(stockSource, stockFp, stockCandidate,
                        DuplicateGuard.fromPixels(stockCandidate.imageUrl, stock, 160, 120)).duplicate);

        Listing editionVeto = listing("80000009", dupSource.title, 5, now);
        editionVeto.description = dupSource.description;
        editionVeto.imageUrl = repost.imageUrl;
        editionVeto.edition = 4;
        check("known different edition vetoes duplicate",
                !DuplicateGuard.compare(dupSource, sceneFp, editionVeto,
                        DuplicateGuard.fromPixels(editionVeto.imageUrl, scene, 160, 120)).duplicate);
        Listing modelSource = listing("80000010", dupSource.title + " CFI-2000", 30, now);
        modelSource.description = dupSource.description + " موديل CFI-2000";
        modelSource.edition = 2;
        Listing modelCandidate = listing("80000011", dupSource.title + " CFI-1200", 5, now);
        modelCandidate.description = dupSource.description + " موديل CFI-1200";
        modelCandidate.imageUrl = repost.imageUrl;
        modelCandidate.edition = 2;
        check("different CFI model vetoes duplicate",
                !DuplicateGuard.compare(modelSource, sceneFp, modelCandidate,
                        DuplicateGuard.fromPixels(modelCandidate.imageUrl, scene, 160, 120)).duplicate);

        // عتبات يدوية دقيقة لمسافة dHash مع نص غني متطابق.
        Listing manualCandidate = listing("80000012", dupSource.title, 5, now);
        manualCandidate.description = dupSource.description;
        manualCandidate.edition = 2;
        check("manual dHash distance 54 still duplicate with identical rich text",
                DuplicateGuard.compare(dupSource, manualFingerprint(0, 80), manualCandidate,
                        manualFingerprint(54, 80)).duplicate);
        check("manual dHash distance 55 passes",
                !DuplicateGuard.compare(dupSource, manualFingerprint(0, 80), manualCandidate,
                        manualFingerprint(55, 80)).duplicate);
        check("manual low-detail exact image with modified text passes",
                !DuplicateGuard.compare(dupSource, manualFingerprint(0, 20), repost,
                        manualFingerprint(0, 20)).duplicate);

        // مراجعة مستقلة: عنوان قالبي لا يتجاوز وصفًا متناقضًا، ولا يُخفي صورة عامة وحده.
        Listing templateSource = listing("80000013", "سوني 5 نسخة القرص يد تحكم النزهة", 30, now);
        templateSource.description = "سماعة محيطية شنطة تنقل شريط سباق بطارية اضافية";
        templateSource.edition = 2;
        Listing templateCandidate = listing("80000014", "سوني 5 نسخة القرص يد تحكم النزهة", 5, now);
        templateCandidate.description = "قاعدة شحن عمودية غطاء حماية ملصقات ملونة منظم اسلاك";
        templateCandidate.edition = 2;
        check("template title cannot override contradictory description",
                !DuplicateGuard.compare(templateSource, sceneFp, templateCandidate,
                        DuplicateGuard.fromPixels(repost.imageUrl, scene, 160, 120)).duplicate);
        Listing lowTitleSource = listing("80000015", "سوني 5 يدتين كرتون ضمان النزهة الشاطئ", 30, now);
        lowTitleSource.description = "";
        lowTitleSource.edition = 2;
        Listing lowTitleCandidate = listing("80000016", "سوني 5 يدتين كرتون ضمان النزهة الشاطئ", 5, now);
        lowTitleCandidate.description = "";
        lowTitleCandidate.edition = 2;
        check("low-detail image with title only passes",
                !DuplicateGuard.compare(lowTitleSource, manualFingerprint(0, 20), lowTitleCandidate,
                        manualFingerprint(0, 20)).duplicate);
        check("definite-article variants tokenize alike",
                DuplicateGuard.textSimilarity(
                        listing("80000017", "السماعة المحيطية الشنطة", 5, now),
                        listing("80000018", "سماعة محيطية شنطة", 5, now)) > 0.8);

        java.util.List<ListingActions.Purchase> purchasedClosed = ListingActions.addClosed(
                null, dupSource, now, ListingActions.STATUS_PURCHASED);
        purchasedClosed.get(0).fingerprint = sceneFp.encode();
        check("purchased record stores fingerprint source",
                purchasedClosed.size() == 1 && !purchasedClosed.get(0).isNotPurchased()
                        && DuplicateGuard.compare(purchasedClosed.get(0).listing,
                                DuplicateGuard.Fingerprint.decode(dupSource.imageUrl,
                                        purchasedClosed.get(0).fingerprint), repost,
                                DuplicateGuard.fromPixels(repost.imageUrl, scene, 160, 120)).duplicate);
        java.util.List<ListingActions.Purchase> notPurchasedClosed = ListingActions.addClosed(
                null, dupSource, now, ListingActions.STATUS_NOT_PURCHASED);
        notPurchasedClosed.get(0).fingerprint = sceneFp.encode();
        check("not-purchased record stores fingerprint source",
                notPurchasedClosed.size() == 1 && notPurchasedClosed.get(0).isNotPurchased()
                        && DuplicateGuard.compare(notPurchasedClosed.get(0).listing,
                                DuplicateGuard.Fingerprint.decode(dupSource.imageUrl,
                                        notPurchasedClosed.get(0).fingerprint), repost,
                                DuplicateGuard.fromPixels(repost.imageUrl, scene, 160, 120)).duplicate);
        ListingActions.Purchase legacySold = new ListingActions.Purchase(
                dupSource, now, ListingActions.STATUS_SOLD, sceneFp.encode());
        check("legacy sold migrates to not-purchased keeping fingerprint",
                legacySold.isNotPurchased() && sceneFp.encode().equals(legacySold.fingerprint));
        check("reclosing same listing updates old-button status",
                !ListingActions.addClosed(notPurchasedClosed, dupSource, now,
                        ListingActions.STATUS_PURCHASED).get(0).isNotPurchased());
        check("deleting closed record removes fingerprint source",
                ListingActions.removePurchase(notPurchasedClosed, dupSource.id).isEmpty());
        check("legacy purchase defaults to purchased status",
                !new ListingActions.Purchase(dupSource, now).isNotPurchased());
        try {
            String mainSource = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("app/src/main/java/com/ali/rasidalerts/MainActivity.java")),
                    java.nio.charset.StandardCharsets.UTF_8);
            String engineSource = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("app/src/main/java/com/ali/rasidalerts/MonitorEngine.java")),
                    java.nio.charset.StandardCharsets.UTF_8);
            check("no blue sold button in UI", !mainSource.contains("buttonSold")
                    && !mainSource.contains("button(\"تم البيع\"")
                    && !mainSource.contains("Color.rgb(37, 99, 235)"));
            check("only old green and red buttons close with fingerprint",
                    mainSource.contains("button(\"تم الشراء\", Color.rgb(20, 128, 74))")
                    && mainSource.contains("button(\"عدم الشراء\", COLOR_DANGER)")
                    && mainSource.contains("engine.markPurchased(listing")
                    && mainSource.contains("engine.markNotPurchased(listing")
                    && engineSource.contains("markClosed(listing, j, ListingActions.STATUS_NOT_PURCHASED)"));
        } catch (Exception e) {
            check("source checks readable", false);
        }


        // 1.7.13: إشعار واحد ثابت ID، الأحدث بوقت النشر لا ترتيب الاكتشاف.
        Listing olderDiscoveredFirst = listing("90000001", "سوني 5 أقدم", 60, now);
        Listing newerDiscoveredSecond = listing("90000002", "سوني 5 أحدث", 5, now);
        Listing middleListing = listing("90000003", "سوني 5 أوسط", 30, now);
        java.util.List<Listing> notifyBatch = NotificationPolicy.representedBatch(
                Arrays.asList(olderDiscoveredFirst, newerDiscoveredSecond, middleListing));
        check("single notification shows newest by age not discovery order",
                notifyBatch.size() == 3 && "90000002".equals(notifyBatch.get(0).id)
                        && "90000003".equals(notifyBatch.get(1).id));
        check("single notification additional count merged",
                NotificationPolicy.additionalCount(notifyBatch.size()) == 2
                        && NotificationPolicy.additionalText(2).contains("إعلانان")
                        && NotificationPolicy.additionalText(0).isEmpty());
        java.util.List<Listing> manyNew = new ArrayList<Listing>();
        for (int i = 0; i < 14; i++) {
            manyNew.add(listing("910000" + (10 + i), "سوني 5 " + i, i + 1, now));
        }
        check("more than ten new all represented and marked by one notification",
                NotificationPolicy.representedBatch(manyNew).size() == 14
                        && NotificationPolicy.additionalCount(14) == 13);
        check("single notification id stable and distinct from foreground",
                NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID == 2999
                        && NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID
                                != NotificationPolicy.FOREGROUND_NOTIFICATION_ID);
        // محاكاة تسلسل قديم ثم أحدث على خريطة إشعارات: نفس ID يستبدل،
        // والمتكدس القديم يُنظَّف، وحالة الرصد تبقى.
        java.util.Map<Integer, String> activeNotifications =
                new java.util.HashMap<Integer, String>();
        activeNotifications.put(1001, "monitoring");
        activeNotifications.put(2998, "alerts");
        activeNotifications.put(4567, "alerts");
        activeNotifications.put(89012, "alerts");
        activeNotifications.put(NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID,
                olderDiscoveredFirst.id);
        java.util.Iterator<java.util.Map.Entry<Integer, String>> activeIt =
                activeNotifications.entrySet().iterator();
        while (activeIt.hasNext()) {
            java.util.Map.Entry<Integer, String> entry = activeIt.next();
            if (NotificationPolicy.shouldCancelLegacyListingNotification(
                    entry.getKey(), entry.getValue())) {
                activeIt.remove();
            }
        }
        activeNotifications.remove(NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID);
        activeNotifications.put(NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID,
                newerDiscoveredSecond.id);
        check("newer replaces older and legacy stack cleaned, foreground kept",
                activeNotifications.size() == 3
                        && newerDiscoveredSecond.id.equals(activeNotifications.get(2999))
                        && "monitoring".equals(activeNotifications.get(1001))
                        && activeNotifications.containsKey(2998));
        check("legacy cleanup spares single cooldown foreground and other channels",
                !NotificationPolicy.shouldCancelLegacyListingNotification(2999, "alerts")
                        && !NotificationPolicy.shouldCancelLegacyListingNotification(2998, "alerts")
                        && !NotificationPolicy.shouldCancelLegacyListingNotification(1001, "monitoring")
                        && !NotificationPolicy.shouldCancelLegacyListingNotification(4567, "monitoring")
                        && NotificationPolicy.shouldCancelLegacyListingNotification(3000, "alerts"));
        check("notification timeout at two hours",
                NotificationPolicy.timeoutMillis(
                        listing("90000004", "سوني 5", 90, now), now) == 30L * 60000L
                        && NotificationPolicy.timeoutMillis(
                                listing("90000005", "سوني 5", 121, now), now) == 0L
                        && NotificationPolicy.timeoutMillis(
                                listing("90000006", "سوني 5", -1, now), now) == 0L);
        check("displayed listing match for close/delete cancellation",
                NotificationPolicy.isDisplayedListing("90000002", "90000002")
                        && !NotificationPolicy.isDisplayedListing("90000002", "90000001")
                        && !NotificationPolicy.isDisplayedListing("", "90000002"));
        try {
            String engineNotifySource = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("app/src/main/java/com/ali/rasidalerts/MonitorEngine.java")),
                    java.nio.charset.StandardCharsets.UTF_8);
            check("replacement re-alerts with fresh time and updated pending intent",
                    engineNotifySource.contains("setOnlyAlertOnce(false)")
                            && engineNotifySource.contains("setWhen(now)")
                            && engineNotifySource.contains("cancel(NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID)")
                            && engineNotifySource.contains("getActiveNotifications()")
                            && engineNotifySource.contains("setTimeoutAfter(timeout)")
                            && !engineNotifySource.contains("notifySummary")
                            && !engineNotifySource.contains("hashCode() % 100000"));
        } catch (Exception e) {
            check("notification source checks readable", false);
        }


        // 1.7.14: «سجل الشراء» يعرض الشراء فقط، وعدم الشراء يبقى داخليًا
        // ببصمته لمنع إعادة النشر، و«لمحة عن التطبيق» صفحة مستقلة.
        java.util.List<ListingActions.Purchase> mixedClosed = new ArrayList<ListingActions.Purchase>();
        mixedClosed.add(new ListingActions.Purchase(
                listing("92000001", "سوني 5 اشتريته", 10, now), now,
                ListingActions.STATUS_PURCHASED, "fp-purchased"));
        mixedClosed.add(new ListingActions.Purchase(
                listing("92000002", "سوني 5 ما اشتريته", 10, now), now - 1000,
                ListingActions.STATUS_NOT_PURCHASED, "fp-not-purchased"));
        mixedClosed.add(new ListingActions.Purchase(
                listing("92000003", "سوني 5 sold قديم", 10, now), now - 2000,
                ListingActions.STATUS_SOLD, "fp-sold"));
        java.util.List<ListingActions.Purchase> purchasedView =
                ListingActions.purchasedOnly(mixedClosed);
        check("purchase log view shows purchased only",
                purchasedView.size() == 1 && "92000001".equals(purchasedView.get(0).listing.id));
        check("not-purchased and legacy sold stay stored for duplicate guard",
                mixedClosed.size() == 3
                        && ListingActions.purchaseKeys(mixedClosed).contains("92000002")
                        && ListingActions.purchaseKeys(mixedClosed).contains("92000003")
                        && "fp-not-purchased".equals(mixedClosed.get(1).fingerprint)
                        && mixedClosed.get(2).isNotPurchased());
        java.util.List<ListingActions.Purchase> hiddenOnly = new ArrayList<ListingActions.Purchase>();
        hiddenOnly.add(new ListingActions.Purchase(
                listing("92000004", "سوني 5 عدم شراء فقط", 10, now), now,
                ListingActions.STATUS_NOT_PURCHASED, "fp-hidden"));
        check("purchase log empty when only not-purchased records exist",
                ListingActions.purchasedOnly(hiddenOnly).isEmpty() && hiddenOnly.size() == 1);
        // سقفان منفصلان: عدم شراء أحدث وأكثر لا يدفع المشتريات خارج سجلها.
        java.util.List<ListingActions.Purchase> capped = new ArrayList<ListingActions.Purchase>();
        for (int i = 0; i < 100; i++) {
            capped.add(new ListingActions.Purchase(
                    listing("92100" + (100 + i), "سوني 5 شراء " + i, 10, now), now - 100000 - i,
                    ListingActions.STATUS_PURCHASED, ""));
        }
        for (int i = 0; i < 105; i++) {
            capped.add(new ListingActions.Purchase(
                    listing("92200" + (100 + i), "سوني 5 عدم شراء " + i, 10, now), now - i,
                    ListingActions.STATUS_NOT_PURCHASED, ""));
        }
        java.util.List<ListingActions.Purchase> prunedCapped = ListingActions.prunePurchases(capped);
        check("separate caps keep 100 purchased plus 100 not-purchased",
                prunedCapped.size() == 200
                        && ListingActions.purchasedOnly(prunedCapped).size() == 100
                        && ListingActions.MAX_PURCHASES == 100
                        && ListingActions.MAX_NOT_PURCHASED == 100);
        try {
            String main714 = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("app/src/main/java/com/ali/rasidalerts/MainActivity.java")),
                    java.nio.charset.StandardCharsets.UTF_8);
            String engine714 = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("app/src/main/java/com/ali/rasidalerts/MonitorEngine.java")),
                    java.nio.charset.StandardCharsets.UTF_8);
            String gradle714 = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("app/build.gradle")),
                    java.nio.charset.StandardCharsets.UTF_8);
            String build714 = new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("build.sh")),
                    java.nio.charset.StandardCharsets.UTF_8);
            check("info page has purchase log and about entry cards in order",
                    main714.contains("buildPurchaseLogEntryCard()")
                            && main714.contains("buildAboutEntryCard()")
                            && main714.contains("\"سجل الشراء\", \"إعلانات تم الشراء المحفوظة\"")
                            && main714.contains("\"لمحة عن التطبيق\", \"شرح التطبيق ورقم الإصدار\"")
                            && main714.indexOf("buildPurchaseLogEntryCard(), matchWrap()")
                                    < main714.indexOf("buildAiEntryCard(), matchWrap()")
                            && main714.indexOf("buildCodeEntryCard(), matchWrap()")
                                    < main714.indexOf("buildAboutEntryCard(), matchWrap()")
                            && main714.contains("\"الكود\", \"دخول واجهة المطور\"")
                            && main714.contains("private void openCodePage()")
                            && main714.contains("private void closeCodePage()")
                            && main714.contains("linearLayoutPageRoot.addView(buildCodeCard(), matchWrap());")
                            && !main714.contains("buildPurchasesCard()"));
            check("purchase log and about pages navigate back to info",
                    main714.contains("private void openPurchaseLog()")
                            && main714.contains("private void closePurchaseLog()")
                            && main714.contains("private void openAbout()")
                            && main714.contains("private void closeAbout()")
                            && main714.contains("if (this.showingPurchaseLog) {\n            closePurchaseLog();")
                            && main714.contains("} else if (this.showingAbout) {\n            closeAbout();"));
            check("purchase log renders purchased only with empty state",
                    main714.contains("ListingActions.purchasedOnly(this.engine.loadPurchases())")
                            && main714.contains("لا إعلانات شراء محفوظة بعد.")
                            && main714.contains("«عدم الشراء» لا يظهر في هذا السجل، لكنه ما زال يمنع إعادة نشر الإعلان نفسه")
                            && main714.contains("if (!this.showingPurchaseLog || linearLayout == null"));
            check("old log and about UI texts are gone",
                    !main714.contains("سجل الشراء وعدم الشراء")
                            && !engine714.contains("سجل الشراء وعدم الشراء")
                            && !main714.contains("حول التطبيق"));
            check("toasts distinguish purchase log from not-purchased guard",
                    main714.contains("تم الشراء، حُفظ في سجل الشراء")
                            && main714.contains("عدم الشراء، سيُمنع ظهور إعادة نشر الإعلان نفسه")
                            && !main714.contains("عدم الشراء، حُفظ في سجل الشراء"));
            check("details opened from purchase log return to purchase log",
                    main714.contains("this.detailsReturnToPurchaseLog = this.showingPurchaseLog;")
                            && main714.contains("boolean returnToPurchaseLog = this.detailsReturnToPurchaseLog;")
                            && main714.contains("if (returnToPurchaseLog) {\n            openPurchaseLog();"));
            check("about page reflects single notification and accessory filter",
                    main714.contains("التنبيه إشعار واحد لأحدث إعلان")
                            && main714.contains("يستبعد تلقائيًا الملحقات والمنتجات الجانبية")
                            && main714.contains("ساعتان أو أقل")
                            && main714.contains("آخر 5 إعلانات"));
            check("version is 1.7.17 code 44 with apk.apk output",
                    gradle714.contains("versionCode 44")
                            && gradle714.contains("versionName '1.7.17'")
                            && build714.contains("--version-code 44 --version-name 1.7.17")
                            && build714.contains("rasid-alerts-1.7.17-bull-description-apk.apk"));
        } catch (Exception e) {
            check("1.7.14 source checks readable", false);
        }

        System.out.println("RecoveryTests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
