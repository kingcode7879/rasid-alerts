package com.ali.rasidalerts;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public final class ListingParser {
    private static final Pattern JSON_LD = Pattern.compile("(?is)<script[^>]*type\\s*=\\s*[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>");
    private static final Pattern LISTING_URL = Pattern.compile("(?:https?:\\\\?/\\\\?/|\\\\?/\\\\?/)(?:www\\.)?haraj\\.com\\.sa\\\\?/(\\d{5,})(?:\\\\?/[^\"'\\s<>]*)?");
    private static final Pattern HREF_LISTING = Pattern.compile("(?i)href\\s*=\\s*([\"'])(?:https?://(?:www\\.)?haraj\\.com\\.sa|//(?:www\\.)?haraj\\.com\\.sa)?/(\\d{5,})(?:/([^\"']*))?\\1");
    private static final Pattern JSON_NAME = Pattern.compile("\"name\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern JSON_PRICE = Pattern.compile("\"price\"\\s*:\\s*\"?([0-9][0-9,]*)\"?");
    private static final Pattern JSON_IMAGE = Pattern.compile("\"image\"\\s*:\\s*(?:\\[\\s*)?\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern JSON_DESCRIPTION = Pattern.compile("\"description\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
    private static final Pattern JSON_CITY = Pattern.compile("availableAtOrFrom[^}]*\"name\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern META_OG_DESCRIPTION = Pattern.compile("(?is)<meta[^>]+(?:property|name)\\s*=\\s*[\"'](?:og:description|description)[\"'][^>]+content\\s*=\\s*\"([^\"]*)\"");
    private static final Pattern META_OG_DESCRIPTION_REV = Pattern.compile("(?is)<meta[^>]+content\\s*=\\s*\"([^\"]*)\"[^>]+(?:property|name)\\s*=\\s*[\"'](?:og:description|description)[\"']");
    private static final Pattern IMG_SRC = Pattern.compile("(?i)<img[^>]+(?:src|data-src)\\s*=\\s*([\"'])([^\"']+)\\1");
    private static final Pattern PRICE_NEAR = Pattern.compile("([0-9][0-9,]{2,})\\s*(?:﷼|ريال|ر\\.س)");
    // العمر المركب جزء من نص العمر نفسه: «ساعتين و15 دقيقة»/«2 ساعة وربع»،
    // حتى لا يُقتطع عند الساعات فيمر إعلان تجاوز ساعتين.
    private static final String AGE_COMPOUND_SUFFIX = "(?:\\s+و\\s*(?:[0-9٠-٩]+\\s*(?:دقيقة|دقائق|دقايق)|دقيقة|دقيقتين|ربع|نصف))?";
    private static final Pattern AGE = Pattern.compile("(?i)((?:قبل|منذ)\\s+(?:نصف\\s+(?:ساعة|دقيقة)|(?:ساعة|ساعتين)" + AGE_COMPOUND_SUFFIX + "|(?:دقيقة|دقيقتين|يوم|يومين|اسبوع|أسبوع|شهر)(?:\\s+ونصف)?|[0-9٠-٩]+\\s*(?:ساعة|ساعات)" + AGE_COMPOUND_SUFFIX + "|[0-9٠-٩]+\\s*(?:ثانية|ثواني|دقيقة|دقائق|دقايق|يوم|ايام|أيام|اسبوع|أسابيع|شهر|شهور)(?:\\s+ونصف)?)|الآن|الان|أمس|امس|قبل\\s+لحظات|منذ\\s+لحظات|just now|(?:two and a half|one and a half|an? hour and a half|half an hour|[0-9]+ and a half)\\s*(?:hours?|minutes?|mins?)?\\s*ago|(?:[0-9]+|an?|one|two)\\s*(?:seconds?|minutes?|mins?|hours?|hrs?|days?|weeks?|months?)\\s+ago|yesterday)");
    // أنماط العمر المركب على النص المطبّع (ساعة=ساعه، دقيقة=دقيقه، دقائق=دقايق).
    private static final Pattern AGE_COMPOUND_NUMERIC = Pattern.compile("(\\d+)\\s*(?:ساعه|ساعات)\\s+و\\s*(\\d+)\\s*(?:دقيقه|دقايق)");
    private static final Pattern AGE_COMPOUND_WORD = Pattern.compile("(?<!نصف )(ساعتين|ساعه)\\s+و\\s*(\\d+)\\s*(?:دقيقه|دقايق)");
    private static final Pattern AGE_COMPOUND_FRACTION = Pattern.compile("(?:(\\d+)\\s*(?:ساعه|ساعات)|(?<!نصف )(ساعتين|ساعه))\\s+و\\s*(ربع|نصف)(?![\\p{L}])");
    private static final Pattern AGE_COMPOUND_WORD_MINUTE = Pattern.compile("(?:(\\d+)\\s*(?:ساعه|ساعات)|(?<!نصف )(ساعتين|ساعه))\\s+و\\s*(دقيقتين|دقيقه)(?![\\p{L}])");
    // سقف رقم العمر: أي رقم أكبر منه عمرٌ ضخم مرفوض (>120) مهما كانت وحدته،
    // دون أن يرمي parseInt أو يلتف الحساب إلى قيمة سالبة/صغيرة تمر.
    private static final long AGE_NUMBER_CAP = 1000000000L;
    private static final Pattern SLUG = Pattern.compile("/\\d{5,}/([^/?#\"'\\s]+)");
    private static final Pattern FIRST_NUMBER = Pattern.compile("(\\d+)");
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#([xX][0-9a-fA-F]+|\\d+);");
    private static final Pattern SCRIPT_OR_STYLE = Pattern.compile("(?is)<script.*?</script>|<style.*?</style>");
    private static final Pattern ANY_TAG = Pattern.compile("<[^>]+>");
    private static final Pattern BR_TAG = Pattern.compile("(?is)<br\\s*/?>");
    private static final Pattern P_CLOSE = Pattern.compile("(?is)</p\\s*>");
    private static final Pattern SPACES_TABS = Pattern.compile("[ \\t]+");
    private static final Pattern AROUND_NEWLINE = Pattern.compile(" *\\n *");
    private static final Pattern MANY_NEWLINES = Pattern.compile("\\n{3,}");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern NON_DIGIT = Pattern.compile("[^0-9]");
    private static final String[] CITIES = {"الدمام", "الخبر", "الرياض", "جدة", "مكة", "المدينة", "الاحساء", "الأحساء", "الجبيل", "القطيف", "سيهات", "عنك", "الظهران", "الطائف", "تبوك", "ابها", "أبها", "خميس مشيط", "حائل", "القصيم", "بريدة", "ينبع", "جازان", "نجران", "المدينة المنورة"};

    private ListingParser() {
    }

    public static List<Listing> parse(String str) {
        LinkedHashMap linkedHashMap = new LinkedHashMap();
        if (str == null || str.isEmpty()) {
            return new ArrayList(linkedHashMap.values());
        }
        parseJsonLd(str, linkedHashMap);
        parseHtmlFallback(str, linkedHashMap);
        return new ArrayList(linkedHashMap.values());
    }

    private static void parseJsonLd(String str, Map<String, Listing> map) {
        Matcher matcher = JSON_LD.matcher(str);
        while (matcher.find()) {
            for (String str2 : matcher.group(1).split("\"@type\"\\s*:\\s*\"ListItem\"")) {
                Matcher matcher2 = LISTING_URL.matcher(str2);
                if (matcher2.find()) {
                    String strGroup = matcher2.group(1);
                    if (!map.containsKey(strGroup)) {
                        Listing listing = new Listing();
                        listing.id = strGroup;
                        listing.url = UrlPolicy.canonicalListingUrl(strGroup);
                        Matcher matcher3 = JSON_NAME.matcher(str2);
                        if (matcher3.find()) {
                            listing.title = unescapeJson(matcher3.group(1)).trim();
                        }
                        Matcher matcher4 = JSON_PRICE.matcher(str2);
                        if (matcher4.find()) {
                            listing.price = parsePrice(matcher4.group(1));
                        }
                        Matcher matcher5 = JSON_IMAGE.matcher(str2);
                        if (matcher5.find()) {
                            listing.imageUrl = allowedImageUrl(unescapeJson(matcher5.group(1)).trim());
                        }
                        Matcher matcher6 = JSON_DESCRIPTION.matcher(str2);
                        if (matcher6.find()) {
                            listing.description = cleanDescription(unescapeJsonText(matcher6.group(1)));
                        }
                        Matcher matcher7 = JSON_CITY.matcher(str2);
                        if (matcher7.find()) {
                            listing.city = unescapeJson(matcher7.group(1)).trim();
                        }
                        if (listing.title.isEmpty()) {
                            listing.title = titleFromSlug(matcher2.group(0));
                        }
                        if (!listing.title.isEmpty()) {
                            map.put(strGroup, listing);
                        }
                    }
                }
            }
        }
    }

    private static String allowedImageUrl(String str) {
        if (str == null) {
            return "";
        }
        String strReplace = str.trim().replace("&amp;", "&");
        if (strReplace.startsWith("//")) {
            strReplace = "https:" + strReplace;
        }
        return UrlPolicy.isAllowedImageUrl(strReplace) ? strReplace : "";
    }

    private static final class Link {
        int end;

        /* renamed from: id */
        String id;
        String slug;
        int start;

        private Link() {
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r8v9, types: [java.lang.String] */
    private static void parseHtmlFallback(String str, Map<String, Listing> map) {
        int i;
        String c00041;
        int i2;
        String str2 = str;
        ArrayList arrayList = new ArrayList();
        Matcher matcher = HREF_LISTING.matcher(str2);
        while (true) {
            i = 2;
            c00041 = null;
            if (!matcher.find()) {
                break;
            }
            Link link = new Link();
            link.id = matcher.group(2);
            link.slug = matcher.group(3);
            link.start = matcher.start();
            link.end = matcher.end();
            arrayList.add(link);
        }
        int[] iArr = new int[arrayList.size()];
        int i3 = -1;
        int i4 = -1;
        for (int size = arrayList.size() - 1; size >= 0; size--) {
            Link link2 = (Link) arrayList.get(size);
            if (c00041 == null) {
                iArr[size] = str.length();
            } else if (!link2.id.equals(c00041)) {
                iArr[size] = i4;
            } else {
                iArr[size] = i3 >= 0 ? i3 : str.length();
            }
            if (c00041 == null || !link2.id.equals(c00041)) {
                int i5 = i4;
                i4 = link2.start;
                c00041 = link2.id;
                i3 = i5;
            } else {
                i4 = link2.start;
            }
        }
        int i6 = 0;
        int i7 = 0;
        while (i7 < arrayList.size()) {
            Link link3 = (Link) arrayList.get(i7);
            String str3 = link3.id;
            Listing listing = map.get(str3);
            int iMin = Math.min(iArr[i7], link3.end + 12000);
            if (iMin < link3.end) {
                iMin = link3.end;
            }
            String strSubstring = str2.substring(link3.start, iMin);
            Listing listing2 = listing != null ? listing : new Listing();
            listing2.id = str3;
            if (listing2.url.isEmpty()) {
                listing2.url = UrlPolicy.canonicalListingUrl(str3);
            }
            if (listing2.title.isEmpty()) {
                listing2.title = anchorText(str2, link3.end);
            }
            if (listing2.title.isEmpty() && link3.slug != null) {
                listing2.title = titleFromSlug("/" + str3 + "/" + link3.slug);
            }
            if (listing2.imageUrl.isEmpty()) {
                int iMax = Math.max(i6, link3.start - 1500);
                Matcher matcher2 = IMG_SRC.matcher(str2.substring(iMax, iMin));
                String str4 = "";
                int i8 = Integer.MAX_VALUE;
                while (matcher2.find()) {
                    String strAllowedImageUrl = allowedImageUrl(matcher2.group(i));
                    if (!strAllowedImageUrl.isEmpty()) {
                        String lowerCase = strAllowedImageUrl.toLowerCase(Locale.ROOT);
                        if (!lowerCase.contains("logo") && !lowerCase.contains("icon") && !lowerCase.contains(".svg")) {
                            int iAbs = Math.abs((matcher2.start() + iMax) - link3.start);
                            if (iAbs < i8) {
                                i8 = iAbs;
                                str4 = strAllowedImageUrl;
                            }
                            i = 2;
                        }
                    }
                    i = 2;
                }
                listing2.imageUrl = str4;
            }
            if (listing2.price < 0) {
                Matcher matcher3 = PRICE_NEAR.matcher(strSubstring);
                if (matcher3.find()) {
                    listing2.price = parsePrice(matcher3.group(1));
                }
            }
            if (!listing2.ageText.isEmpty()) {
                i2 = 0;
            } else {
                Matcher matcher4 = AGE.matcher(strSubstring);
                if (!matcher4.find()) {
                    i2 = 0;
                } else {
                    i2 = 0;
                    listing2.ageText = matcher4.group(0).trim();
                    listing2.ageMinutes = ageToMinutes(listing2.ageText);
                }
            }
            if (listing2.city.isEmpty()) {
                String[] strArr = CITIES;
                int length = strArr.length;
                String str5 = "";
                int i9 = Integer.MAX_VALUE;
                for (int i10 = i2; i10 < length; i10++) {
                    String str6 = strArr[i10];
                    int iIndexOf = strSubstring.indexOf(str6);
                    if (iIndexOf >= 0 && iIndexOf < i9) {
                        i9 = iIndexOf;
                        str5 = str6;
                    }
                }
                listing2.city = str5;
            }
            if (!listing2.title.isEmpty() && listing == null) {
                map.put(str3, listing2);
            }
            i7++;
            str2 = str;
            i6 = i2;
            i = 2;
        }
    }

    private static String anchorText(String str, int i) {
        int iIndexOf;
        int iIndexOf2 = str.indexOf(62, i);
        if (iIndexOf2 < 0 || (iIndexOf = str.indexOf("</a>", iIndexOf2)) < 0 || iIndexOf - iIndexOf2 > 600) {
            return "";
        }
        return stripTags(str.substring(iIndexOf2 + 1, iIndexOf)).trim();
    }

    public static String parseAdDescription(String str) {
        String str2 = "";
        if (str == null || str.isEmpty()) {
            return "";
        }
        Matcher matcher = JSON_DESCRIPTION.matcher(str);
        while (matcher.find()) {
            String strCleanDescription = cleanDescription(unescapeJsonText(matcher.group(1)));
            if (strCleanDescription.length() > str2.length() && isPlausibleDescription(strCleanDescription)) {
                str2 = strCleanDescription;
            }
        }
        Matcher matcher2 = META_OG_DESCRIPTION.matcher(str);
        while (matcher2.find()) {
            String strCleanDescription2 = cleanDescription(decodeEntities(matcher2.group(1)));
            if (strCleanDescription2.length() > str2.length() && isPlausibleDescription(strCleanDescription2)) {
                str2 = strCleanDescription2;
            }
        }
        Matcher matcher3 = META_OG_DESCRIPTION_REV.matcher(str);
        while (matcher3.find()) {
            String strCleanDescription3 = cleanDescription(decodeEntities(matcher3.group(1)));
            if (strCleanDescription3.length() > str2.length() && isPlausibleDescription(strCleanDescription3)) {
                str2 = strCleanDescription3;
            }
        }
        return str2.length() > 5000 ? str2.substring(0, 5000).trim() : str2;
    }

    private static boolean isPlausibleDescription(String str) {
        if (str == null || str.length() < 10) {
            return false;
        }
        if (str.toLowerCase(Locale.ROOT).contains("haraj.com.sa") && str.length() < 120) {
            return false;
        }
        return true;
    }

    static String cleanDescription(String str) {
        if (str == null) {
            return "";
        }
        return MANY_NEWLINES.matcher(AROUND_NEWLINE.matcher(SPACES_TABS.matcher(decodeEntities(ANY_TAG.matcher(P_CLOSE.matcher(BR_TAG.matcher(str).replaceAll("\n")).replaceAll("\n")).replaceAll(" ")).replace("\r\n", "\n").replace('\r', '\n')).replaceAll(" ")).replaceAll("\n")).replaceAll("\n\n").trim();
    }

    static String decodeEntities(String str) throws NumberFormatException {
        if (str == null) {
            return "";
        }
        // حراج قد يرسل الوصف مرمّزًا مرة أو مرتين (مثل &bull; أو &amp;bull;).
        // نفك الترميز حتى يستقر النص، بحد أقصى ثلاث مرات حتى لا ندور بلا نهاية.
        String decoded = str;
        for (int pass = 0; pass < 3; pass++) {
            String next = decodeEntitiesOnce(decoded);
            if (next.equals(decoded)) {
                break;
            }
            decoded = next;
        }
        return decoded;
    }

    private static String decodeEntitiesOnce(String str) {
        String replaced = str
                .replace("&nbsp;", " ").replace("&ensp;", " ").replace("&emsp;", " ")
                .replace("&thinsp;", " ").replace("&zwnj;", "").replace("&zwj;", "")
                .replace("&shy;", "")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&bull;", "•").replace("&middot;", "·")
                .replace("&ndash;", "–").replace("&mdash;", "—").replace("&minus;", "−")
                .replace("&hellip;", "…")
                .replace("&lsquo;", "‘").replace("&rsquo;", "’")
                .replace("&ldquo;", "“").replace("&rdquo;", "”")
                .replace("&laquo;", "«").replace("&raquo;", "»")
                .replace("&copy;", "©").replace("&reg;", "®").replace("&trade;", "™")
                .replace("&deg;", "°").replace("&plusmn;", "±")
                .replace("&times;", "×").replace("&divide;", "÷")
                .replace("&rarr;", "→").replace("&larr;", "←")
                .replace("&check;", "✓").replace("&star;", "★");
        Matcher matcher = NUMERIC_ENTITY.matcher(replaced);
        StringBuffer stringBuffer = new StringBuffer();
        while (matcher.find()) {
            int i;
            String str2;
            try {
                String entity = matcher.group(1);
                i = (entity.startsWith("x") || entity.startsWith("X"))
                        ? Integer.parseInt(entity.substring(1), 16)
                        : Integer.parseInt(entity);
            } catch (NumberFormatException e) {
                i = -1;
            }
            if (i <= 0 || i >= 1114112) {
                str2 = "";
            } else {
                str2 = new String(Character.toChars(i));
            }
            matcher.appendReplacement(stringBuffer, Matcher.quoteReplacement(str2));
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString().replace("&amp;", "&");
    }

    static String unescapeJsonText(String str) {
        int i;
        int i2;
        if (str == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(str.length());
        int i3 = 0;
        while (i3 < str.length()) {
            char cCharAt = str.charAt(i3);
            if (cCharAt == '\\' && (i = i3 + 1) < str.length()) {
                char cCharAt2 = str.charAt(i);
                if (cCharAt2 == 'u' && (i2 = i3 + 5) < str.length()) {
                    try {
                        sb.append((char) Integer.parseInt(str.substring(i3 + 2, i3 + 6), 16));
                        i3 = i2;
                    } catch (NumberFormatException e) {
                    }
                } else if (cCharAt2 == 'n' || cCharAt2 == 'r') {
                    sb.append('\n');
                    i3 = i;
                } else if (cCharAt2 == 't') {
                    sb.append(' ');
                    i3 = i;
                } else {
                    sb.append(cCharAt2);
                    i3 = i;
                }
            } else {
                sb.append(cCharAt);
            }
            i3++;
        }
        return sb.toString();
    }

    public static int ageToMinutes(String str) {
        if (str == null) {
            return -1;
        }
        String strNormalize = ListingFilter.normalize(str);
        int i = 0;
        if (strNormalize.contains("الان") || strNormalize.contains("لحظات") || strNormalize.contains("just now")) {
            return 0;
        }
        if (strNormalize.contains("امس") || strNormalize.contains("yesterday")) {
            return 1440;
        }
        // المركب أولًا: «ساعتين و15 دقيقة» = 135 لا 15، و«ساعة وربع» = 75 لا 60.
        Long compound = compoundAgeMinutes(strNormalize);
        if (compound != null) {
            return clampMinutes(compound.longValue());
        }
        boolean z = strNormalize.contains("نصف") || strNormalize.contains("half");
        Matcher matcher = FIRST_NUMBER.matcher(strNormalize);
        long i2 = matcher.find() ? parseAgeNumber(matcher.group(1)) : -1;
        String str2 = " " + strNormalize + " ";
        if (i2 < 0) {
            if (str2.contains(" two ")) {
                i2 = 2;
            } else if (str2.contains(" one ") || str2.contains(" an ") || str2.contains(" a ")) {
                i2 = 1;
            }
        }
        if (strNormalize.contains("second") || strNormalize.contains("ثانيه") || strNormalize.contains("ثواني")) {
            // ثوانٍ قليلة = 0 كما كان؛ وعدد ضخم منها عمر كبير مرفوض لا 0.
            return i2 >= 0 ? clampMinutes(i2 / 60) : 0;
        }
        if (strNormalize.contains("half an hour")) {
            return 30;
        }
        if (strNormalize.contains("minute") || strNormalize.contains("min")) {
            return clampMinutes(Math.round((i2 >= 0 ? i2 : 1.0d) + (z ? 0.5d : 0.0d)));
        }
        if (strNormalize.contains("hour") || strNormalize.contains("hr")) {
            return clampMinutes(Math.round(((i2 >= 0 ? i2 : 1.0d) + (z ? 0.5d : 0.0d)) * 60.0d));
        }
        if (strNormalize.contains("day")) {
            return clampMinutes((i2 >= 0 ? i2 : 1) * 24L * 60L);
        }
        if (strNormalize.contains("week")) {
            return clampMinutes((i2 >= 0 ? i2 : 1) * 7L * 24L * 60L);
        }
        if (strNormalize.contains("month")) {
            return clampMinutes((i2 >= 0 ? i2 : 1) * 30L * 24L * 60L);
        }
        if (z && !strNormalize.contains("ونصف") && i2 < 0) {
            i = 1;
        }
        if (strNormalize.contains("دقيقتين")) {
            return clampMinutes(Math.round((z ? 0.5d : 0.0d) + 2.0d));
        }
        if (strNormalize.contains("دقيقه") || strNormalize.contains("دقائق") || strNormalize.contains("دقايق")) {
            return clampMinutes(Math.round((i2 >= 0 ? i2 : i ^ 1) + (z ? 0.5d : 0.0d)));
        }
        if (strNormalize.contains("ساعتين")) {
            return clampMinutes(Math.round(((z ? 0.5d : 0.0d) + 2.0d) * 60.0d));
        }
        if (strNormalize.contains("ساعه") || strNormalize.contains("ساعات")) {
            return clampMinutes(Math.round(((i2 >= 0 ? i2 : i ^ 1) + (z ? 0.5d : 0.0d)) * 60.0d));
        }
        if (strNormalize.contains("يومين")) {
            return 2880;
        }
        if (strNormalize.contains("يوم") || strNormalize.contains("ايام")) {
            return clampMinutes((i2 >= 0 ? i2 : 1) * 24L * 60L);
        }
        if (strNormalize.contains("اسبوع") || strNormalize.contains("اسابيع")) {
            return clampMinutes((i2 >= 0 ? i2 : 1) * 7L * 24L * 60L);
        }
        if (strNormalize.contains("شهر") || strNormalize.contains("شهور")) {
            return clampMinutes((i2 >= 0 ? i2 : 1) * 30L * 24L * 60L);
        }
        return -1;
    }

    // «2 ساعة و15 دقيقة»/«ساعتين و15 دقيقة»/«ساعة وربع|ونصف|ودقيقة»؛
    // null إن لم يكن النص مركبًا فيكمل الحساب البسيط كما كان.
    private static Long compoundAgeMinutes(String normalized) {
        Matcher numeric = AGE_COMPOUND_NUMERIC.matcher(normalized);
        if (numeric.find()) {
            return Long.valueOf(parseAgeNumber(numeric.group(1)) * 60L
                    + parseAgeNumber(numeric.group(2)));
        }
        Matcher word = AGE_COMPOUND_WORD.matcher(normalized);
        if (word.find()) {
            return Long.valueOf(wordHours(word.group(1)) * 60L
                    + parseAgeNumber(word.group(2)));
        }
        Matcher fraction = AGE_COMPOUND_FRACTION.matcher(normalized);
        if (fraction.find()) {
            long hours = fraction.group(1) != null
                    ? parseAgeNumber(fraction.group(1)) : wordHours(fraction.group(2));
            return Long.valueOf(hours * 60L + ("ربع".equals(fraction.group(3)) ? 15L : 30L));
        }
        Matcher wordMinute = AGE_COMPOUND_WORD_MINUTE.matcher(normalized);
        if (wordMinute.find()) {
            long hours = wordMinute.group(1) != null
                    ? parseAgeNumber(wordMinute.group(1)) : wordHours(wordMinute.group(2));
            return Long.valueOf(hours * 60L
                    + ("دقيقتين".equals(wordMinute.group(3)) ? 2L : 1L));
        }
        return null;
    }

    private static long wordHours(String word) {
        return "ساعتين".equals(word) ? 2L : 1L;
    }

    // رقم عمر آمن: لا يرمي مهما طال، ويُسقّف عند AGE_NUMBER_CAP
    // فيبقى عمرًا ضخمًا مرفوضًا بقاعدة الساعتين بدل إسقاط parse كله.
    private static long parseAgeNumber(String digits) {
        int start = 0;
        while (start < digits.length() - 1 && digits.charAt(start) == '0') {
            start++;
        }
        String significant = digits.substring(start);
        if (significant.length() > 10) {
            return AGE_NUMBER_CAP;
        }
        try {
            return Math.min(Long.parseLong(significant), AGE_NUMBER_CAP);
        } catch (NumberFormatException e) {
            return AGE_NUMBER_CAP;
        }
    }

    private static int clampMinutes(long minutes) {
        if (minutes < 0) {
            return -1;
        }
        return minutes > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) minutes;
    }

    static long parsePrice(String str) throws NumberFormatException {
        if (str == null) {
            return -1L;
        }
        String strReplaceAll = NON_DIGIT.matcher(str).replaceAll("");
        if (strReplaceAll.isEmpty()) {
            return -1L;
        }
        try {
            long j = Long.parseLong(strReplaceAll);
            if (j <= 0 || j >= 10000000) {
                return -1L;
            }
            return j;
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    static String titleFromSlug(String str) {
        Pattern pattern = SLUG;
        if (str == null) {
            str = "";
        }
        Matcher matcher = pattern.matcher(str);
        if (!matcher.find()) {
            return "";
        }
        String strGroup = matcher.group(1);
        try {
            strGroup = URLDecoder.decode(strGroup, "UTF-8");
        } catch (UnsupportedEncodingException e) {
        } catch (IllegalArgumentException e2) {
        }
        return strGroup.replace('_', ' ').replace('-', ' ').trim();
    }

    static String unescapeJson(String str) {
        int i;
        int i2;
        if (str == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(str.length());
        int i3 = 0;
        while (i3 < str.length()) {
            char cCharAt = str.charAt(i3);
            if (cCharAt == '\\' && (i = i3 + 1) < str.length()) {
                char cCharAt2 = str.charAt(i);
                if (cCharAt2 == 'u' && (i2 = i3 + 5) < str.length()) {
                    try {
                        sb.append((char) Integer.parseInt(str.substring(i3 + 2, i3 + 6), 16));
                        i3 = i2;
                    } catch (NumberFormatException e) {
                    }
                } else if (cCharAt2 == 'n' || cCharAt2 == 't' || cCharAt2 == 'r') {
                    sb.append(' ');
                    i3 = i;
                } else {
                    sb.append(cCharAt2);
                    i3 = i;
                }
            } else {
                sb.append(cCharAt);
            }
            i3++;
        }
        return sb.toString();
    }

    static String stripTags(String str) {
        if (str == null) {
            return "";
        }
        return WHITESPACE.matcher(decodeEntities(ANY_TAG.matcher(SCRIPT_OR_STYLE.matcher(str).replaceAll(" ")).replaceAll(" "))).replaceAll(" ").trim();
    }

    public static boolean looksBlocked(String str) {
        if (str == null) {
            return false;
        }
        String strReplaceAll = SCRIPT_OR_STYLE.matcher(str).replaceAll(" ");
        String lowerCase = strReplaceAll.toLowerCase(Locale.ROOT);
        if (lowerCase.contains("cf-challenge") || lowerCase.contains("verify you are human") || lowerCase.contains("are you a robot") || strReplaceAll.contains("تحقق من أنك لست روبوت") || strReplaceAll.contains("تحقق روبوت") || strReplaceAll.contains("أكمل التحقق") || strReplaceAll.contains("اكمل التحقق")) {
            return true;
        }
        if (lowerCase.contains("captcha")) {
            return lowerCase.contains("challenge") || lowerCase.contains("verify") || lowerCase.contains("<form") || lowerCase.contains("robot") || strReplaceAll.contains("تحقق");
        }
        return false;
    }

    public static boolean isExplicitEmptySearch(String str) {
        if (str == null || str.isEmpty() || HREF_LISTING.matcher(str).find()) {
            return false;
        }
        String strNormalize = ListingFilter.normalize(stripTags(str));
        String lowerCase = str.toLowerCase(Locale.ROOT);
        return strNormalize.contains("لا توجد نتايج") || strNormalize.contains("لا نتايج") || strNormalize.contains("لم يتم العثور على نتايج") || strNormalize.contains("لا توجد اعلانات") || lowerCase.contains("no results") || lowerCase.contains("no listings found");
    }

    public static boolean looksLikeSearchPage(String str) {
        if (str == null || str.isEmpty()) {
            return false;
        }
        if (HREF_LISTING.matcher(str).find() || isExplicitEmptySearch(str)) {
            return true;
        }
        String lowerCase = str.toLowerCase(Locale.ROOT);
        return lowerCase.contains("post-item") || lowerCase.contains("post-title-link") || lowerCase.contains("search-results") || str.contains("نتائج البحث");
    }
}
