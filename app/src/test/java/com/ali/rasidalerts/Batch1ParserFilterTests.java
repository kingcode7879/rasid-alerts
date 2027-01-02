package com.ali.rasidalerts;

import java.util.List;

/**
 * اختبارات دفعة الإصلاح 1: العمر المركب (ساعات + دقائق/ربع/نصف)،
 * حماية رقم العمر الضخم من إسقاط التحليل كله، وبقاء باقات الجهاز
 * التي تُذكر ملحقاتها بعد «سوني 5 + إصدار/نظيف» دون «مع».
 * قواعد ثابتة: آخر 5، ساعتان كحد أقصى، مجهول العمر مخفي، جهاز فقط.
 * التشغيل يدويًا بـ javac/java على JVM (المنسق يدمجها في run-tests.sh).
 */
public final class Batch1ParserFilterTests {
    private static int passed;
    private static int failed;

    private Batch1ParserFilterTests() {
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static void eq(String name, int expected, int actual) {
        if (expected != actual) {
            System.out.println("  expected=" + expected + " actual=" + actual);
        }
        check(name, expected == actual);
    }

    private static Listing listing(String title, String description) {
        Listing listing = new Listing();
        listing.id = "12345678";
        listing.title = title;
        listing.description = description;
        listing.ageMinutes = 10;
        listing.city = "الدمام";
        return listing;
    }

    public static void main(String[] args) {
        compoundAgeTests();
        simpleAgePreservedTests();
        hugeAgeTests();
        parseHtmlAgeTests();
        keptBundleDescriptionTests();
        accessoryAloneStillExcludedTests();
        bundleAndCapacityPreservedTests();
        htmlEntityDescriptionTests();
        System.out.println("Batch1ParserFilterTests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            throw new AssertionError("Batch1ParserFilterTests failed: " + failed);
        }
    }

    // ---------------- العمر المركب ----------------
    private static void compoundAgeTests() {
        eq("ساعتين و15 دقيقة = 135", 135, ListingParser.ageToMinutes("ساعتين و15 دقيقة"));
        check("135 لا يمر (أكثر من ساعتين)",
                !ListingFilter.isAgeAllowed(ListingParser.ageToMinutes("قبل ساعتين و15 دقيقة")));
        eq("قبل ساعتين و15 دقيقة = 135", 135,
                ListingParser.ageToMinutes("قبل ساعتين و15 دقيقة"));
        eq("ساعة و45 دقيقة = 105", 105, ListingParser.ageToMinutes("ساعة و45 دقيقة"));
        check("105 يمر", ListingFilter.isAgeAllowed(ListingParser.ageToMinutes("قبل ساعة و45 دقيقة")));
        eq("2 ساعة و15 دقيقة = 135", 135, ListingParser.ageToMinutes("قبل 2 ساعة و15 دقيقة"));
        eq("1 ساعة و45 دقيقة = 105", 105, ListingParser.ageToMinutes("قبل 1 ساعة و45 دقيقة"));
        eq("2 ساعات و15 دقيقة = 135", 135, ListingParser.ageToMinutes("قبل 2 ساعات و15 دقيقة"));
        eq("ساعة و15 دقيقة = 75", 75, ListingParser.ageToMinutes("قبل ساعة و15 دقيقة"));
        eq("ساعتين و45 دقيقة = 165", 165, ListingParser.ageToMinutes("قبل ساعتين و45 دقيقة"));
        eq("ساعة وربع = 75", 75, ListingParser.ageToMinutes("قبل ساعة وربع"));
        eq("ساعتين وربع = 135", 135, ListingParser.ageToMinutes("قبل ساعتين وربع"));
        check("ساعتين وربع لا يمر",
                !ListingFilter.isAgeAllowed(ListingParser.ageToMinutes("قبل ساعتين وربع")));
        eq("ساعة ونصف = 90", 90, ListingParser.ageToMinutes("قبل ساعة ونصف"));
        eq("ساعتين ونصف = 150", 150, ListingParser.ageToMinutes("قبل ساعتين ونصف"));
        eq("2 ساعة وربع = 135", 135, ListingParser.ageToMinutes("قبل 2 ساعة وربع"));
        eq("1 ساعة ونصف = 90", 90, ListingParser.ageToMinutes("قبل 1 ساعة ونصف"));
        eq("أرقام عربية مركبة = 135", 135,
                ListingParser.ageToMinutes("قبل ٢ ساعة و١٥ دقيقة"));
    }

    // ---------------- العمر البسيط لا ينكسر ----------------
    private static void simpleAgePreservedTests() {
        eq("الآن = 0", 0, ListingParser.ageToMinutes("الآن"));
        eq("قبل دقيقة = 1", 1, ListingParser.ageToMinutes("قبل دقيقة"));
        eq("قبل دقيقتين = 2", 2, ListingParser.ageToMinutes("قبل دقيقتين"));
        eq("قبل 5 دقائق = 5", 5, ListingParser.ageToMinutes("قبل 5 دقائق"));
        eq("قبل ساعة = 60", 60, ListingParser.ageToMinutes("قبل ساعة"));
        eq("قبل ساعتين = 120", 120, ListingParser.ageToMinutes("قبل ساعتين"));
        check("120 يمر بالضبط", ListingFilter.isAgeAllowed(120));
        eq("قبل 3 ساعات = 180", 180, ListingParser.ageToMinutes("قبل 3 ساعات"));
        eq("قبل نصف ساعة = 30", 30, ListingParser.ageToMinutes("قبل نصف ساعة"));
        eq("قبل دقيقة ونصف = 2", 2, ListingParser.ageToMinutes("قبل دقيقة ونصف"));
        eq("أمس = 1440", 1440, ListingParser.ageToMinutes("أمس"));
        eq("قبل يومين = 2880", 2880, ListingParser.ageToMinutes("قبل يومين"));
        eq("مجهول = -1", -1, ListingParser.ageToMinutes("غير معروف"));
        eq("null = -1", -1, ListingParser.ageToMinutes(null));
        check("مجهول العمر مخفي", !ListingFilter.isAgeAllowed(-1));
    }

    // ---------------- رقم ضخم لا يرمي ولا يمر ----------------
    private static void hugeAgeTests() {
        String huge = "999999999999999999";
        check("دقائق ضخمة > 120 دون رمي",
                ListingParser.ageToMinutes("قبل " + huge + " دقيقة") > 120);
        check("ساعات ضخمة > 120 دون رمي",
                ListingParser.ageToMinutes("قبل " + huge + " ساعة") > 120);
        check("أيام ضخمة > 120 دون التفاف سالب",
                ListingParser.ageToMinutes("قبل " + huge + " يوم") > 120);
        check("شهور ضخمة > 120 دون التفاف سالب",
                ListingParser.ageToMinutes("قبل " + huge + " شهر") > 120);
        check("ثوانٍ ضخمة > 120",
                ListingParser.ageToMinutes("قبل " + huge + " ثانية") > 120);
        check("مركب بدقائق ضخمة > 120",
                ListingParser.ageToMinutes("قبل ساعة و" + huge + " دقيقة") > 120);
        check("مركب بساعات ضخمة > 120",
                ListingParser.ageToMinutes("قبل " + huge + " ساعة و15 دقيقة") > 120);
        check("عمر ضخم لا يمر",
                !ListingFilter.isAgeAllowed(ListingParser.ageToMinutes("قبل " + huge + " دقيقة")));
    }

    // ---------------- التحليل الكامل من HTML ----------------
    private static void parseHtmlAgeTests() {
        String html = "<a href=\"https://haraj.com.sa/12345678/sony-5\">سوني 5 سليم</a>"
                + "<div>الدمام قبل ساعتين و15 دقيقة</div>"
                + "<a href=\"https://haraj.com.sa/12345679/sony-5\">سوني 5 فات</a>"
                + "<div>الدمام قبل ساعة و45 دقيقة</div>"
                + "<a href=\"https://haraj.com.sa/12345680/sony-5\">سوني 5 سليم</a>"
                + "<div>الدمام قبل 999999999999999999 دقيقة</div>"
                + "<a href=\"https://haraj.com.sa/12345681/sony-5\">سوني 5 سليم</a>"
                + "<div>الدمام قبل 10 دقائق</div>"
                + "<a href=\"https://haraj.com.sa/12345682/sony-5\">سوني 5 سليم</a>"
                + "<div>الدمام قبل ساعتين وربع</div>";
        List<Listing> listings = ListingParser.parse(html);
        eq("parse لا ينهار كله بسبب عمر ضخم/مركب", 5, listings.size());
        if (listings.size() == 5) {
            eq("parse ساعتين و15 = 135", 135, listings.get(0).ageMinutes);
            check("parse 135 لا يمر", !ListingFilter.isAgeAllowed(listings.get(0).ageMinutes));
            eq("parse ساعة و45 = 105", 105, listings.get(1).ageMinutes);
            check("parse عمر ضخم مرفوض", listings.get(2).ageMinutes > 120
                    && !ListingFilter.isAgeAllowed(listings.get(2).ageMinutes));
            eq("parse إعلان سليم بعد الضخم = 10", 10, listings.get(3).ageMinutes);
            eq("parse ساعتين وربع = 135", 135, listings.get(4).ageMinutes);
        }
    }

    // ---------------- رموز HTML في الوصف ----------------
    private static void htmlEntityDescriptionTests() {
        String screenshotLike = "المواصفات والمرفقات:\n"
                + "&bull; السعة: 1 تيرابايت (1TB).\n"
                + "&bull; اليدين: عدد 2 يد تحكم أصلية بحالة ممتازة.\n"
                + "&bull; ضمان مكتبة جرير ساري المفعول.";
        String cleaned = ListingParser.cleanDescription(screenshotLike);
        check("&bull; تتحول إلى نقطة", cleaned.contains("• السعة: 1 تيرابايت (1TB)."));
        check("لا يبقى &bull; في الوصف", !cleaned.contains("&bull;"));
        check("&amp;bull; مزدوج الترميز يتحول إلى نقطة",
                ListingParser.cleanDescription("&amp;bull; ضمان جرير").contains("• ضمان جرير"));
        check("&#8226; الرقمي يتحول إلى نقطة",
                ListingParser.cleanDescription("&#8226; يدين").contains("• يدين"));
        check("&#x2022; الست عشري يتحول إلى نقطة",
                ListingParser.cleanDescription("&#x2022; يدين").contains("• يدين"));
        check("رموز شائعة أخرى تفك",
                ListingParser.cleanDescription("حالة ممتازة &ndash; &quot;وكالة&quot; &hellip;")
                        .contains("– \"وكالة\" …"));
        check("&amp; وحدها تصبح &",
                ListingParser.cleanDescription("يد &amp; سماعة").contains("يد & سماعة"));
        String json = "{\"description\":\"&bull; السعة 1 تيرابايت، يدين أصلية، ضمان جرير ساري\"}";
        String parsed = ListingParser.parseAdDescription(json);
        check("وصف JSON من حراج بلا &bull;",
                parsed.contains("• السعة") && !parsed.contains("&bull;"));
        check("رمز مجهول لا يكسر التنظيف",
                ListingParser.cleanDescription("&unknown; سوني 5").contains("سوني 5"));
    }

    // ---------------- أوصاف باقة الجهاز تبقى ----------------
    private static void keptBundleDescriptionTests() {
        String[] kept = {
                "سوني 5 سليم يدين وسماعة",
                "سوني 5 فات يد وسماعة",
                "سوني 5 سليم يد وحدة",
                "سوني 5 نظيف يدين",
                "سوني 5 سليم يد تحكم وسماعة",
                "سوني 5 سليم يدين وسماعه وشاحن"
        };
        for (String text : kept) {
            check("وصف باقة يبقى: " + text, !ListingFilter.isAccessoryOnlyDescription(text));
            Listing withDesc = listing("سوني 5 سليم", text);
            check("إعلان بوصف باقة يبقى ومرشح: " + text,
                    !ListingFilter.isAccessoryOnlyListing(withDesc)
                            && ListingFilter.isCandidateDevice(withDesc, 0));
            check("نفس النص عنوانًا يبقى ومرشح: " + text,
                    !ListingFilter.isAccessoryOnlyTitle(text)
                            && ListingFilter.isCandidateDevice(listing(text, ""), 0));
        }
    }

    // ---------------- ملحق وحده يبقى مستبعدًا ----------------
    private static void accessoryAloneStillExcludedTests() {
        String[] excludedTitles = {
                "يد سوني 5",
                "سوني 5 يد",
                "يدين سوني 5",
                "سوني 5 يدين",
                "سماعة سوني 5",
                "سوني 5 سماعة",
                "سوني 5 سليم سماعة",
                "سوني 5 سليم يد",
                "وحدة M.2 مخصصة لسوني 5",
                "سوني 5 وحدة M.2",
                "سوني 5 سليم M.2",
                "موزع منافذ USB أصلي من شركة DOBE لجهاز PS5 Slim (جديد لم يُستخدم)",
                "سوني 5 سليم USB hub"
        };
        for (String title : excludedTitles) {
            check("ملحق وحده مستبعد عنوانًا: " + title,
                    ListingFilter.isAccessoryOnlyTitle(title)
                            && !ListingFilter.isCandidateDevice(listing(title, ""), 0));
        }
        String[] excludedDescriptions = {
                "يد سوني 5",
                "يد تحكم سوني 5 فقط",
                "سماعة سوني 5",
                "سوني 5 سليم سماعة",
                "سوني 5 سليم يد",
                "وحدة تخزين M.2 مخصصة لسوني 5 بسعة 1 تيرا",
                "سوني 5 سليم يدين وسماعة فقط",
                "سوني 5 سليم يدين وسماعة، الجهاز غير مشمول"
        };
        for (String description : excludedDescriptions) {
            check("ملحق وحده مستبعد وصفًا: " + description,
                    ListingFilter.isAccessoryOnlyDescription(description));
        }
    }

    // ---------------- الباقات والسعة كما كانت ----------------
    private static void bundleAndCapacityPreservedTests() {
        String[] keptTitles = {
                "سوني 5 سليم مع يدين وسماعة",
                "جهاز سوني 5 مع وحدة M.2 اضافية",
                "سوني 5 سليم 1 تيرا",
                "سوني 5 سليم ذاكرة 1 تيرا",
                "سوني 5 825 جيجا",
                "باقة سوني 5 سليم ويد وسماعة",
                "سوني 5 سليم + يد اضافية",
                "سوني 5 فات بدون يد"
        };
        for (String title : keptTitles) {
            check("باقة/سعة تبقى: " + title,
                    !ListingFilter.isAccessoryOnlyTitle(title)
                            && ListingFilter.isCandidateDevice(listing(title, ""), 0));
        }
        check("وصف باقة مع يدين يبقى",
                !ListingFilter.isAccessoryOnlyDescription("سوني 5 سليم مع يدين وسماعة"));
        check("وصف سعة الجهاز يبقى",
                !ListingFilter.isAccessoryOnlyDescription("سوني 5 سليم ذاكرة 1 تيرا"));
    }
}
