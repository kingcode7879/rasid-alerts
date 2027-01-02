package com.ali.rasidalerts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public final class ListingFilter {
    public static final int ALL_EDITIONS = 7;
    public static final int DEFAULT_EDITIONS = 3;
    public static final int EDITION_FAT = 1;
    public static final int EDITION_PRO = 4;
    public static final int EDITION_SLIM = 2;
    public static final int MAX_AGE_MINUTES = 120;
    private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern MODEL_NUMBER = Pattern.compile("\\bcfi\\s?(\\d{2})\\d{2}[a-z]?\\b");
    private static final String[] CONSOLE_BASES = {"سوني", "بلايستيشن", "بلاي ستيشن", "بلاستيشن", "بلايستشن", "sony", "playstation", "play station", "ps"};
    private static final String[] FIVE_SUFFIXES = {"5", "٥", "فايف", "خمسة", "خمسه", "five"};
    private static final String[] PS5_PHRASES = buildPs5Phrases();
    private static final String[] GENERIC_CONSOLE = norm("سوني", "بلايستيشن", "بلاي ستيشن", "بلاستيشن", "بلايستشن", "sony", "playstation", "play station", "ps");
    private static final String[] OLDER_GENERATION = norm("سوني 4", "سوني4", "سوني اربعة", "بلايستيشن 4", "بلايستيشن4", "بلاي ستيشن 4", "بلاستيشن 4", "ps4", "ps 4", "sony 4", "playstation 4", "playstation4", "play station 4", "سوني 3", "ps3", "ps 3", "playstation 3");
    private static final String[] ACCESSORY_PRODUCTS = norm(
            "يد", "يدة", "يدتين", "يدين", "ايادي", "ايدي", "كنترول", "يد تحكم", "تحكم", "جهاز تحكم", "وحدة تحكم", "ذراع تحكم", "قير", "دراع", "كنترولر", "controller", "controllers", "dualsense", "دوال سينس", "dualsense edge", "يد ايدج", "قطع يد",
            "سماعة", "سماعات", "هيدسيت", "هيدفون", "نظارة", "كيبورد", "ماوس", "كرسي", "طاولة", "headset", "headphones", "pulse", "مايك", "ميكروفون", "سبيكر",
            "شاحن", "قاعدة شحن", "محطة شحن", "dock", "دوك", "charging dock", "قاعدة", "ستاند", "حامل", "حامل جداري", "stand",
            "غطاء", "اغطية", "كفر", "سكن", "skin", "cover", "غلاف", "حماية شاشة", "ملصق", "استكر", "اضاءة", "ليد", "led",
            "مروحة", "مبرد", "تبريد", "مشتت حراري", "مشتت", "heatsink", "هيت سينك", "فلتر غبار",
            "كيبل", "كابل", "سلك", "hdmi", "محول", "adapter", "شنطة", "حقيبة", "bag", "ريموت", "بطارية",
            "قطع غيار", "ازرار", "انالوج", "منفذ", "منافذ", "موزع منافذ", "موزع", "هب", "hub", "usb hub", "dobe", "باور سبلاي", "power supply", "لوحة", "مذربورد", "عدسة",
            "m.2", "m2", "nvme", "ssd", "hdd", "هارد", "هاردسك", "هارديسك", "قرص تخزين", "قرص", "تخزين", "وحدة تخزين", "ذاكرة تخزين", "توسعة تخزين", "تخزين اضافي", "تخزين خارجي", "ذاكرة", "فلاش", "ترقية تخزين",
            "تلفزيون", "شاشة", "لابتوب", "جوال", "هاتف", "كاميرا", "portal", "بورتال", "vr2", "psvr2", "نظارة واقع افتراضي", "نظارة vr", "واقع افتراضي", "كرسي قيمنق", "طاولة قيمنق",
            "شريط", "اشرطة", "لعبة", "العاب", "حساب", "اشتراك", "بلس", "plus", "نقاط", "كود", "بطاقة هدية",
            "ملحق", "ملحقات", "اكسسوار", "اكسسوارات", "accessory", "accessories", "حماية");
    private static final java.util.Map<String, List<String[]>> ACCESSORY_PHRASES = buildAccessoryPhrases();
    private static final String[] WANTED = norm("مطلوب", "ابحث عن", "أبحث عن", "ابحث", "ادور على", "أدور على", "الي عنده", "اللي عنده", "من عنده", "مين عنده", "ابي اشتري", "أبي اشتري", "ابغى اشتري", "أبغى اشتري", "ابي سوني", "أبي سوني", "ابغى سوني", "أبغى سوني", "ابي بلايستيشن", "ابغى بلايستيشن", "ابي ps5", "ابغى ps5", "اشتري سوني", "اشتري بلايستيشن", "اشتري ps5", "اشتري ps 5", "اشتري sony", "اشتري playstation", "مطلوب ps5", "مطلوب ps 5", "مطلوب sony", "نشتري سوني", "نشتري", "للشراء");
    private static final String[] WANTED_STANDALONE = norm("ابي", "ابغى");
    private static final String[] SELL_INTENT = norm("ابيع", "ابيعه", "ابيعها", "ابيعهم");
    private static final String[] SERVICE_BEFORE = norm("تصليح", "صيانة", "تأجير", "إيجار", "ايجار");
    private static final String[] RENTAL = norm("تأجير", "إيجار", "ايجار");
    private static final String[] RENTAL_ANYWHERE = norm("للإيجار", "للايجار");
    private static final String[] CONTROLLER_PRO = norm("يد برو", "يد البرو", "يد تحكم برو", "كنترولر برو", "كنترولر البرو", "يد كنترولر برو", "pro controller", "controller pro");
    private static final String[] FAT_WORDS = norm("فات", "الفات", "fat", "ps5fat", "playstation5fat");
    private static final String[] SLIM_WORDS = norm("سليم", "slim", "ps5slim", "playstation5slim");
    private static final String[] PRO_WORDS = norm("برو", "البرو", "pro", "ps5pro", "playstation5pro");
    private static final String[] PRO_DESCRIPTION = buildDescriptionPhrases("برو", "البرو", "pro");
    private static final String[] SLIM_DESCRIPTION = buildDescriptionPhrases("سليم", "السليم", "slim");
    private static final String[] FAT_DESCRIPTION = buildDescriptionPhrases("فات", "الفات", "fat");

    private ListingFilter() {
    }

    public static boolean isAgeAllowed(int i) {
        return i >= 0 && i <= 120;
    }

    public static boolean isStillAgeAllowed(Listing listing, long j) {
        return listing != null && listing.ageMinutes >= 0 && listing.seenAt > 0 && listing.currentAgeMinutes(j) <= 120;
    }

    public static int normalizeEditionMask(int i) {
        int i2 = i & 7;
        if (i2 == 0) {
            return 3;
        }
        return i2;
    }

    public static String normalize(String str) {
        if (str == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(str.length());
        for (int i = 0; i < str.length(); i++) {
            char cCharAt = str.charAt(i);
            if (cCharAt >= 1632 && cCharAt <= 1641) {
                cCharAt = (char) ((cCharAt - 1632) + 48);
            } else if (cCharAt >= 1776 && cCharAt <= 1785) {
                cCharAt = (char) ((cCharAt - 1776) + 48);
            } else if (cCharAt == 1573 || cCharAt == 1571 || cCharAt == 1570 || cCharAt == 1649) {
                cCharAt = 1575;
            } else if (cCharAt == 1577) {
                cCharAt = 1607;
            } else if (cCharAt == 1609) {
                cCharAt = 1610;
            } else if (cCharAt == 1572) {
                cCharAt = 1608;
            } else if (cCharAt == 1574) {
                cCharAt = 1610;
            } else if (cCharAt == 1600 || (cCharAt >= 1611 && cCharAt <= 1631)) {
                // [إصلاح 1.7.8] الأصلية تتخطى التطويل والتشكيل؛ الاسترجاع أسقط الحذف.
                continue;
            }
            sb.append(cCharAt);
        }
        return WHITESPACE.matcher(NON_ALNUM.matcher(sb.toString().toLowerCase(Locale.ROOT)).replaceAll(" ")).replaceAll(" ").trim();
    }

    private static String[] norm(String... strArr) {
        String[] strArr2 = new String[strArr.length];
        for (int i = 0; i < strArr.length; i++) {
            strArr2[i] = normalize(strArr[i]);
        }
        return strArr2;
    }

    private static String pad(String str) {
        return " " + str + " ";
    }

    private static boolean startsWithAny(String str, String[] strArr) {
        for (String str2 : strArr) {
            if (!str2.isEmpty() && (str.equals(str2) || str.startsWith(str2 + " "))) {
                return true;
            }
        }
        return false;
    }

    private static boolean has(String str, String[] strArr) {
        return firstIndex(str, strArr) >= 0;
    }

    private static int firstIndex(String str, String[] strArr) {
        int iIndexOf;
        int i = -1;
        for (String str2 : strArr) {
            if (!str2.isEmpty() && (iIndexOf = str.indexOf(" " + str2 + " ")) >= 0 && (i < 0 || iIndexOf < i)) {
                i = iIndexOf;
            }
        }
        return i;
    }

    private static int[] firstSpan(String str, String[] strArr) {
        int iIndexOf;
        int i = -1;
        int length = 0;
        for (String str2 : strArr) {
            if (!str2.isEmpty() && (iIndexOf = str.indexOf(" " + str2 + " ")) >= 0 && (i < 0 || iIndexOf < i)) {
                length = str2.length();
                i = iIndexOf;
            }
        }
        return new int[]{i, length};
    }

    private static String[] buildPs5Phrases() {
        LinkedHashSet linkedHashSet = new LinkedHashSet();
        for (String str : CONSOLE_BASES) {
            for (String str2 : FIVE_SUFFIXES) {
                linkedHashSet.add(normalize(str + " " + str2));
                linkedHashSet.add(normalize(str + str2));
            }
            linkedHashSet.add(normalize(str + " فايف 5"));
            linkedHashSet.add(normalize(str + " five 5"));
        }
        String[] strArr = {"ps", "playstation", "sony"};
        for (int i = 0; i < 3; i++) {
            String str3 = strArr[i];
            String[] strArr2 = {"pro", "slim", "fat"};
            for (int i2 = 0; i2 < 3; i2++) {
                String str4 = strArr2[i2];
                linkedHashSet.add(normalize(str3 + "5" + str4));
                linkedHashSet.add(normalize(str3 + " 5 " + str4));
            }
        }
        return (String[]) linkedHashSet.toArray(new String[linkedHashSet.size()]);
    }

    public static String[] ps5SearchQueries(int i) {
        String[] strArr = new String[][]{new String[]{"بلاي ستيشن 5", "بلاستيشن 5"}, new String[]{"سوني فايف", "سوني خمسة"}, new String[]{"playstation 5", "play station 5"}, new String[]{"ps 5", "سوني ٥"}, new String[]{"بلايستيشن فايف", "بلايستيشن خمسة"}}[((i % 5) + 5) % 5];
        return new String[]{"سوني 5", "sony 5", "ps5", "بلايستيشن 5", strArr[0], strArr[1]};
    }

    public static List<String> allPs5SearchQueries() {
        LinkedHashSet linkedHashSet = new LinkedHashSet();
        for (int i = 0; i < 5; i++) {
            for (String str : ps5SearchQueries(i)) {
                linkedHashSet.add(str);
            }
        }
        return new ArrayList(linkedHashSet);
    }

    public static boolean isPs5Keyword(String str) {
        return has(pad(normalize(str)), PS5_PHRASES);
    }

    public static boolean mentionsPs5(String str) {
        return has(pad(normalize(str)), PS5_PHRASES);
    }

    private static String stripControllerPro(String str) {
        for (String str2 : CONTROLLER_PRO) {
            String str3 = " " + str2 + " ";
            while (str.contains(str3)) {
                str = str.replace(str3, " ");
            }
        }
        return str;
    }

    public static int classifyEdition(String str) {
        String strStripControllerPro = stripControllerPro(pad(normalize(str)));
        if (has(strStripControllerPro, PRO_WORDS)) {
            return 4;
        }
        int iFirstIndex = firstIndex(strStripControllerPro, FAT_WORDS);
        int iFirstIndex2 = firstIndex(strStripControllerPro, SLIM_WORDS);
        if (iFirstIndex < 0) {
            return iFirstIndex2 < 0 ? 0 : 2;
        }
        if (iFirstIndex2 >= 0 && iFirstIndex >= iFirstIndex2) {
            return 2;
        }
        return 1;
    }

    public static int classifyModelNumber(String str) throws NumberFormatException {
        Matcher matcher = MODEL_NUMBER.matcher(normalize(str));
        if (!matcher.find()) {
            return 0;
        }
        int i = Integer.parseInt(matcher.group(1));
        if (i == 10 || i == 11 || i == 12) {
            return 1;
        }
        if (i == 20) {
            return 2;
        }
        return i == 70 ? 4 : 0;
    }

    private static String[] buildDescriptionPhrases(String... strArr) {
        LinkedHashSet linkedHashSet = new LinkedHashSet();
        for (String str : PS5_PHRASES) {
            for (String str2 : strArr) {
                linkedHashSet.add(normalize(str + " " + str2));
            }
        }
        for (String str3 : strArr) {
            linkedHashSet.add(normalize("نسخة " + str3));
            linkedHashSet.add(normalize("النسخة " + str3));
            linkedHashSet.add(normalize("إصدار " + str3));
            linkedHashSet.add(normalize(str3 + " edition"));
            linkedHashSet.add(normalize(str3 + " مدخل"));
            linkedHashSet.add(normalize(str3 + " نسخة"));
        }
        return (String[]) linkedHashSet.toArray(new String[linkedHashSet.size()]);
    }

    public static int classifyDescription(String str) throws NumberFormatException {
        int i = 0;
        if (str == null || str.trim().isEmpty()) {
            return 0;
        }
        int iClassifyModelNumber = classifyModelNumber(str);
        if (iClassifyModelNumber != 0) {
            return iClassifyModelNumber;
        }
        String strStripControllerPro = stripControllerPro(pad(normalize(str)));
        int iFirstIndex = firstIndex(strStripControllerPro, PRO_DESCRIPTION);
        int iFirstIndex2 = firstIndex(strStripControllerPro, SLIM_DESCRIPTION);
        int iFirstIndex3 = firstIndex(strStripControllerPro, FAT_DESCRIPTION);
        if (iFirstIndex >= 0) {
            i = 4;
        } else {
            iFirstIndex = -1;
        }
        if (iFirstIndex2 >= 0 && (iFirstIndex < 0 || iFirstIndex2 < iFirstIndex)) {
            i = 2;
        } else {
            iFirstIndex2 = iFirstIndex;
        }
        if (iFirstIndex3 < 0) {
            return i;
        }
        if (iFirstIndex2 < 0 || iFirstIndex3 < iFirstIndex2) {
            return 1;
        }
        return i;
    }

    public static String editionSource(int i, int i2, int i3) {
        return i != 0 ? "title" : i2 != 0 ? "description" : i3 != 0 ? "image" : "";
    }

    public static int resolveEdition(int i, int i2, int i3) {
        return i != 0 ? i : i2 != 0 ? i2 : i3;
    }

    public static int classifyTitle(String str) throws NumberFormatException {
        int iClassifyModelNumber = classifyModelNumber(str);
        return iClassifyModelNumber != 0 ? iClassifyModelNumber : classifyEdition(str);
    }

    public static int displayEdition(Listing listing) {
        if (listing == null) {
            return 0;
        }
        return listing.edition != 0 ? listing.edition : classifyTitle(listing.title);
    }


    // ---- 1.7.12: المنتج الأساسي جهاز PS5 نفسه، لا أي شيء جانبي متوافق معه ----
    private static java.util.Map<String, List<String[]>> buildAccessoryPhrases() {
        java.util.Map<String, List<String[]>> map = new HashMap<String, List<String[]>>();
        for (String phrase : ACCESSORY_PRODUCTS) {
            String[] tokens = canonicalTokens(phrase);
            if (tokens.length == 0) continue;
            List<String[]> list = map.get(tokens[0]);
            if (list == null) {
                list = new ArrayList<String[]>();
                map.put(tokens[0], list);
            }
            list.add(tokens);
        }
        for (List<String[]> list : map.values()) {
            java.util.Collections.sort(list, new java.util.Comparator<String[]>() {
                public int compare(String[] a, String[] b) { return b.length - a.length; }
            });
        }
        return map;
    }

    private static String canonicalToken(String token) {
        if (token == null) return "";
        String t = token;
        // للسوني/للسوني/لجهاز: حرف الجر ملتصق، والمنتج بعده هو المقصود.
        if ((t.startsWith("للسوني") || t.startsWith("لبلاي") || t.startsWith("للجهاز") || t.startsWith("لجهاز"))
                && t.length() > 2) {
            t = t.substring(t.startsWith("لل") ? 2 : 1);
        }
        if (t.length() > 2 && t.charAt(0) == 'و') {
            String rest = t.substring(1);
            String restNoAl = rest.startsWith("ال") && rest.length() > 3 ? rest.substring(2) : rest;
            if (rest.startsWith("ال") || isKnownCanonicalWord(restNoAl)) t = rest;
        }
        if (t.startsWith("بال") && t.length() > 4) t = t.substring(3);
        if (t.startsWith("ال") && t.length() > 3) t = t.substring(2);
        if ("اغراضه".equals(t) || "اغراضها".equals(t)) return "اغراض";
        if ("ملحقاته".equals(t) || "ملحقاتها".equals(t)) return "ملحقات";
        if ("كرتونه".equals(t) || "كرتونها".equals(t)) return "كرتون";
        if ("يده".equals(t)) return "يد";
        if ("جهازه".equals(t)) return "جهاز";
        return t;
    }

    private static boolean isKnownCanonicalWord(String t) {
        return "جهاز".equals(t) || "سوني".equals(t) || "يد".equals(t) || "يدين".equals(t)
                || "سماعه".equals(t) || "سماعات".equals(t) || "شاحن".equals(t) || "كرتون".equals(t)
                || "اغراض".equals(t) || "ملحقات".equals(t) || "شريط".equals(t) || "حساب".equals(t)
                || "قاعده".equals(t) || "غطاء".equals(t) || "كفر".equals(t) || "شنطه".equals(t)
                || "اغراضه".equals(t) || "ملحقاته".equals(t) || "كرتونه".equals(t);
    }

    private static String[] canonicalTokens(String text) {
        String normalized = normalize(text);
        if (normalized.isEmpty()) return new String[0];
        String[] raw = normalized.split(" ");
        String[] out = new String[raw.length];
        for (int i = 0; i < raw.length; i++) out[i] = canonicalToken(raw[i]);
        return out;
    }

    private static boolean tokenEquals(String[] tokens, int i, String word) {
        return i >= 0 && i < tokens.length && word.equals(tokens[i]);
    }

    private static boolean containsToken(String[] tokens, int from, int to, String... words) {
        for (int i = Math.max(0, from); i < Math.min(tokens.length, to); i++) {
            for (String word : words) if (word.equals(tokens[i])) return true;
        }
        return false;
    }

    private static boolean containsPhrase(String[] tokens, String... phrase) {
        if (phrase.length == 0 || tokens.length < phrase.length) return false;
        for (int i = 0; i <= tokens.length - phrase.length; i++) {
            boolean ok = true;
            for (int j = 0; j < phrase.length; j++) {
                if (!phrase[j].equals(tokens[i + j])) { ok = false; break; }
            }
            if (ok) return true;
        }
        return false;
    }

    private static int[] consoleSpan(String[] tokens, boolean requireFive) {
        String[] bases = {"سوني", "بلايستيشن", "بلاستيشن", "بلايستشن", "sony", "playstation", "ps"};
        String[] suffixes = {"5", "فايف", "خمسه", "five"};
        for (int i = 0; i < tokens.length; i++) {
            String t = tokens[i];
            if (t.matches("^(سوني5|بلايستيشن5|بلاستيشن5|sony5|playstation5|ps5)$")) {
                return new int[]{i, i + 1};
            }
            boolean base = false;
            for (String b : bases) if (b.equals(t)) base = true;
            boolean playStation = "بلاي".equals(t) || "play".equals(t);
            if (playStation && i + 1 < tokens.length
                    && ("ستيشن".equals(tokens[i + 1]) || "station".equals(tokens[i + 1]))) {
                if (!requireFive) return new int[]{i, i + 2};
                if (i + 2 < tokens.length) {
                    for (String suffix : suffixes) {
                        if (suffix.equals(tokens[i + 2])) return new int[]{i, i + 3};
                    }
                }
                continue;
            }
            if (!base) continue;
            if (!requireFive) {
                // في generic لا نلتقط سوني 4/3 بوصفها جهازًا عامًا.
                if (i + 1 < tokens.length && ("4".equals(tokens[i + 1]) || "3".equals(tokens[i + 1]))) continue;
                return new int[]{i, i + 1};
            }
            if (i + 1 < tokens.length) {
                for (String suffix : suffixes) {
                    if (suffix.equals(tokens[i + 1])) return new int[]{i, i + 2};
                }
            }
        }
        return new int[]{-1, -1};
    }

    private static List<int[]> accessorySpans(String[] tokens) {
        List<int[]> spans = new ArrayList<int[]>();
        for (int i = 0; i < tokens.length;) {
            List<String[]> phrases = ACCESSORY_PHRASES.get(tokens[i]);
            int[] found = null;
            if (phrases != null) {
                for (String[] phrase : phrases) {
                    if (i + phrase.length > tokens.length) continue;
                    boolean ok = true;
                    for (int j = 0; j < phrase.length; j++) {
                        if (!phrase[j].equals(tokens[i + j])) { ok = false; break; }
                    }
                    if (ok) { found = new int[]{i, i + phrase.length}; break; }
                }
            }
            if (found == null) { i++; continue; }
            String head = tokens[found[0]];
            // «مدخل شريط/نسخة القرص» وصف لنسخة الجهاز، لا منتج جانبي.
            if (("شريط".equals(head) || "قرص".equals(head))
                    && found[0] > 0 && containsToken(tokens, found[0] - 1, found[0], "مدخل", "نسخه", "اصدار")) {
                i = found[1]; continue;
            }
            // «ذاكرة 825/1 تيرا» قد تكون سعة الجهاز نفسه؛ أما ذاكرة مخصصة/إضافية فملحق.
            if (("ذاكره".equals(head) || "تخزين".equals(head)) && capacityAt(tokens, found[1])
                    && !containsToken(tokens, 0, tokens.length, "مخصصه", "مخصص", "اضافيه", "اضافي", "خارجيه", "خارجي", "متوافقه", "متوافق")) {
                i = found[1]; continue;
            }
            spans.add(found);
            i = found[1];
        }
        return spans;
    }

    private static boolean capacityAt(String[] tokens, int i) {
        if (i < 0 || i >= tokens.length) return false;
        if ("825".equals(tokens[i]) || "1000".equals(tokens[i])) return true;
        return tokens[i].matches("^[0-9]+$")
                && i + 1 < tokens.length
                && containsToken(tokens, i + 1, i + 2, "تيرا", "تيرابايت", "tb", "جيجا", "gb", "قيقا");
    }

    private static boolean hasCapacity(String[] tokens, int from, int to) {
        for (int i = Math.max(0, from); i < Math.min(tokens.length, to); i++) {
            if (capacityAt(tokens, i)) return true;
        }
        return false;
    }

    private static boolean insideSpans(List<int[]> spans, int index) {
        for (int[] span : spans) if (index >= span[0] && index < span[1]) return true;
        return false;
    }

    private static boolean deviceEvidence(String[] tokens, int from, int to, List<int[]> accessorySpans) {
        return deviceEvidence(tokens, from, to, accessorySpans, true);
    }

    // editionCounts=false: الإصدار وحده (سليم/فات/برو) لا يثبت بيع الجهاز؛
    // «سوني 5 سليم سماعة» سماعة للسليم، لا جهاز مع سماعة.
    private static boolean deviceEvidence(String[] tokens, int from, int to, List<int[]> accessorySpans,
                                          boolean editionCounts) {
        for (int i = Math.max(0, from); i < Math.min(tokens.length, to); i++) {
            if (insideSpans(accessorySpans, i)) continue;
            String t = tokens[i];
            if ("جهاز".equals(t) || "كونسول".equals(t) || "console".equals(t)
                    || (editionCounts && ("فات".equals(t) || "سليم".equals(t) || "برو".equals(t)
                    || "fat".equals(t) || "slim".equals(t) || "pro".equals(t)))
                    || "مدخل".equals(t) || "ديجيتال".equals(t) || "رقمي".equals(t) || "سيدي".equals(t)
                    || "اقراص".equals(t) || "مع".equals(t) || "معه".equals(t) || "معاه".equals(t)
                    || "وياه".equals(t) || "شامل".equals(t) || "يشمل".equals(t) || "اغراض".equals(t)
                    || "كرتون".equals(t) || "بدون".equals(t) || t.startsWith("cfi")) {
                return true;
            }
        }
        return hasCapacity(tokens, from, to);
    }

    private static boolean explicitDeviceBundle(String[] tokens) {
        return explicitDeviceBundle(tokens, "");
    }

    private static boolean explicitDeviceBundle(String[] tokens, String rawText) {
        int[] ps5 = consoleSpan(tokens, true);
        int[] generic = consoleSpan(tokens, false);
        int[] span = ps5[0] >= 0 ? ps5 : generic;
        List<int[]> spans = accessorySpans(tokens);
        boolean accessoryBeforeConsole = span[0] >= 0 && !spans.isEmpty() && spans.get(0)[0] < span[0];
        String normalized = " " + normalize(rawText) + " ";
        if (containsPhrase(tokens, "يشمل", "جهاز") || containsPhrase(tokens, "شامل", "جهاز")
                || containsPhrase(tokens, "جهاز", "مشمول") || containsPhrase(tokens, "بيع", "جهاز")
                || containsPhrase(tokens, "للبيع", "جهاز")
                || normalized.contains(" وجهاز ") || normalized.contains(" وجهاز5 ")
                || normalized.contains("+ جهاز") || normalized.contains("+جهاز")) {
            return true;
        }
        for (int i = 0; i < tokens.length; i++) {
            if ("جهاز".equals(tokens[i]) && !insideSpans(spans, i)
                    && (i == 0 || containsToken(tokens, i - 1, i, "للبيع", "بيع"))) {
                return true;
            }
        }
        if (span[0] > 0 && tokenEquals(tokens, span[0] - 1, "جهاز") && !accessoryBeforeConsole) return true;
        if (span[0] >= 0 && !accessoryBeforeConsole
                && containsToken(tokens, span[1], Math.min(tokens.length, span[1] + 4), "مع", "شامل", "يشمل")) {
            return true;
        }
        return false;
    }

    private static boolean compatibilityMarker(String rawText, String[] tokens) {
        String normalized = " " + normalize(rawText) + " ";
        if (normalized.contains(" لسوني ") || normalized.contains(" للسوني ")
                || normalized.contains(" لبلايستيشن ") || normalized.contains(" للبلايستيشن ")
                || normalized.contains(" لps5 ") || normalized.contains(" لps 5 ")) {
            return true;
        }
        return containsToken(tokens, 0, tokens.length,
                "مخصص", "مخصصه", "متوافق", "متوافقه", "مناسب", "مناسبه", "خاص", "خاصه",
                "يركب", "يدعم", "compatible", "for");
    }

    // باقة جهاز تُذكر ملحقاتها بعد الجهاز دون «مع»: «سوني 5 سليم يدين وسماعة»،
    // «سوني 5 فات يد وسماعة»، «سوني 5 سليم يد وحدة»، «سوني 5 نظيف يدين».
    // ضيقة عمدًا: جهاز PS5 أولًا، ثم إصدار/نظيف، ثم يدٌ بصيغة تدل على محتوى
    // باقة (يدين، أو يد وحدة، أو يد يتبعها ملحق آخر). فلا تُنقذ «يد سوني 5»
    // ولا «سوني 5 يد» ولا سماعة/M.2/USB hub وحدها، ولا ما فيه «فقط»/توافق/ملحقات عامة.
    private static boolean consoleFirstControllerBundle(String[] tokens, List<int[]> spans, String rawText) {
        int[] ps5 = consoleSpan(tokens, true);
        if (ps5[0] < 0 || spans.isEmpty()) {
            return false;
        }
        int[] first = spans.get(0);
        if (first[0] < ps5[1]) {
            return false;
        }
        boolean qualifier = containsToken(tokens, ps5[1], first[0],
                "سليم", "فات", "برو", "slim", "fat", "pro", "نظيف", "نضيف");
        if (!qualifier) {
            return false;
        }
        String head = tokens[first[0]];
        boolean controller = containsToken(tokens, first[0], first[0] + 1,
                "يد", "يدين", "يدتين", "ايادي", "ايدي", "كنترول", "كنترولر",
                "controller", "controllers", "dualsense")
                || (("جهاز".equals(head) || "وحده".equals(head))
                        && tokenEquals(tokens, first[0] + 1, "تحكم"));
        if (!controller) {
            return false;
        }
        boolean plural = containsToken(tokens, first[0], first[0] + 1, "يدين", "يدتين", "ايادي");
        boolean quantityAfter = first[1] < tokens.length
                && containsToken(tokens, first[1], first[1] + 1,
                        "وحده", "واحده", "واحد", "اضافيه", "اضافي");
        if (!plural && !quantityAfter && spans.size() < 2) {
            return false;
        }
        if (compatibilityMarker(rawText, tokens)) {
            return false;
        }
        for (int[] span : spans) {
            if (containsToken(tokens, span[0], span[1],
                    "ملحق", "ملحقات", "اكسسوار", "اكسسوارات", "accessory", "accessories")) {
                return false;
            }
            if (span[1] < tokens.length
                    && containsToken(tokens, span[1], span[1] + 1, "فقط", "only")) {
                return false;
            }
        }
        return true;
    }

    public static boolean isAccessoryOnlyTitle(String title) {
        if (title == null || title.trim().isEmpty()) return false;
        String[] tokens = canonicalTokens(title);
        List<int[]> spans = accessorySpans(tokens);
        if (spans.isEmpty()) return false;
        int[] ps5 = consoleSpan(tokens, true);
        int[] generic = consoleSpan(tokens, false);
        int[] console = ps5[0] >= 0 ? ps5 : generic;
        boolean explicitBundle = explicitDeviceBundle(tokens, title);
        boolean genericAccessoryHead = containsToken(tokens, spans.get(0)[0], spans.get(0)[1],
                "ملحق", "ملحقات", "اكسسوار", "اكسسوارات", "accessory", "accessories");
        if (compatibilityMarker(title, tokens) && !explicitBundle) return true;
        if (console[0] < 0) {
            // عنوان ملحق بلا جهاز أصلًا؛ إلا إن صرّح ببيع جهاز.
            return !explicitBundle;
        }
        int[] first = spans.get(0);
        if (first[0] < console[0]) {
            if (explicitBundle && !genericAccessoryHead) return false;
            String normalized = " " + normalize(title) + " ";
            boolean joinedBundle = normalized.contains(" وسوني ") || normalized.contains(" وسوني5 ")
                    || normalized.contains(" وبلايستيشن ") || normalized.contains(" وps5 ");
            if (joinedBundle && deviceEvidence(tokens, console[1], tokens.length, spans)) return false;
            return true;
        }
        // الملحق بعد PS5: يبقى فقط إن دلّ ما بينهما/قبله على بيع جهاز أو باقة معه.
        // الإصدار وحده لا يكفي («سوني 5 سليم سماعة» ملحق)، وباقة اليد بعد الإصدار
        // تمر بقاعدة consoleFirstControllerBundle الضيقة.
        if (deviceEvidence(tokens, 0, first[0], spans, false)) return false;
        if (consoleFirstControllerBundle(tokens, spans, title)) return false;
        if (containsToken(tokens, 0, console[0], "مجموعه", "باقه", "طقم", "كومبو", "bundle", "set")
                && !genericAccessoryHead) {
            return false;
        }
        return true;
    }

    private static boolean descriptionDeviceEvidence(String[] tokens, List<int[]> spans, String rawText) {
        if (explicitDeviceBundle(tokens, rawText)) return true;
        for (int i = 0; i < tokens.length; i++) {
            if (insideSpans(spans, i)) continue;
            String t = tokens[i];
            if ("جهاز".equals(t) || "كونسول".equals(t) || "console".equals(t)
                    || "اغراض".equals(t) || "كرتون".equals(t) || "مدخل".equals(t)
                    || "ديجيتال".equals(t) || t.startsWith("cfi")) return true;
            if ("مع".equals(t) && i + 1 < tokens.length && insideSpans(spans, i + 1)) return true;
        }
        // إصدار بعد PS5 وحده لا ينقذ وصفًا يبدأ بملحق: «يد سوني 5 سليم» يدٌ للسليم.
        return false;
    }

    public static boolean isAccessoryOnlyDescription(String description) {
        if (description == null || description.trim().isEmpty()) return false;
        String[] tokens = canonicalTokens(description);
        List<int[]> spans = accessorySpans(tokens);
        if (spans.isEmpty()) return false;
        if (containsPhrase(tokens, "بدون", "جهاز") || containsPhrase(tokens, "لا", "يشمل", "جهاز")
                || containsPhrase(tokens, "جهاز", "غير", "مشمول") || containsPhrase(tokens, "غير", "شامل", "جهاز")
                || containsPhrase(tokens, "device", "not", "included") || containsPhrase(tokens, "console", "not", "included")) {
            return true;
        }
        for (int[] span : spans) {
            if (span[0] > 0 && containsToken(tokens, Math.max(0, span[0] - 3), span[0], "معروض", "عباره")) {
                return true;
            }
        }
        if (descriptionDeviceEvidence(tokens, spans, description)) return false;
        if (consoleFirstControllerBundle(tokens, spans, description)) return false;
        for (int[] span : spans) {
            // «يد وحده» تعني يدًا واحدة مع الجهاز، لا «اليد وحدها»؛ فلا تُستخدم وحده هنا.
            if (span[1] < tokens.length && containsToken(tokens, span[1], span[1] + 1, "فقط", "only")) {
                return true;
            }
        }
        int[] first = spans.get(0);
        if (first[0] <= 3) return true;
        if (compatibilityMarker(description, tokens)) return true;
        return containsToken(tokens, Math.max(0, first[0] - 4), first[0], "للبيع", "ابيع", "عندي", "متوفر");
    }

    public static boolean isAccessoryOnlyListing(Listing listing) {
        if (listing == null) return false;
        if (isAccessoryOnlyDescription(listing.description)) return true;
        if (!isAccessoryOnlyTitle(listing.title)) return false;
        // وصف محفوظ/مجلوب يثبت أن الباقة تشمل الجهاز نفسه ينقذ عنوانًا يبدأ بملحق.
        String[] descTokens = canonicalTokens(listing.description);
        return !explicitDeviceBundle(descTokens, listing.description);
    }

    public static int filterAccessoryListings(List<Listing> listings) {
        if (listings == null || listings.isEmpty()) return 0;
        int removed = 0;
        Iterator<Listing> it = listings.iterator();
        while (it.hasNext()) {
            if (isAccessoryOnlyListing(it.next())) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public static boolean isCandidateDevice(Listing listing, long j) {
        if (listing == null || listing.title == null || listing.title.trim().isEmpty()) {
            return false;
        }
        if (j > 0 && listing.price >= 0 && listing.price > j) {
            return false;
        }
        String strPad = pad(normalize(listing.title));
        int[] iArrFirstSpan = firstSpan(strPad, PS5_PHRASES);
        if (iArrFirstSpan[0] < 0 || has(strPad, WANTED)) {
            return false;
        }
        if ((has(strPad, WANTED_STANDALONE) && !has(strPad, SELL_INTENT)) || has(strPad, RENTAL_ANYWHERE)) {
            return false;
        }
        int iFirstIndex = firstIndex(strPad, SERVICE_BEFORE);
        if (iFirstIndex >= 0 && iFirstIndex < iArrFirstSpan[0]) {
            return false;
        }
        int iFirstIndex2 = firstIndex(strPad, RENTAL);
        if (iFirstIndex2 >= 0 && iFirstIndex2 <= iArrFirstSpan[0] + iArrFirstSpan[1] + 1) {
            return false;
        }
        if (isAccessoryOnlyListing(listing)) {
            return false;
        }
        return true;
    }

    public static boolean isGenericConsoleCandidate(Listing listing, long j) {
        if (listing == null || listing.title == null || listing.title.trim().isEmpty()) {
            return false;
        }
        if (j > 0 && listing.price >= 0 && listing.price > j) {
            return false;
        }
        String strPad = pad(normalize(listing.title));
        if (has(strPad, PS5_PHRASES) || has(strPad, OLDER_GENERATION)) {
            return false;
        }
        int[] iArrFirstSpan = firstSpan(strPad, GENERIC_CONSOLE);
        if (iArrFirstSpan[0] < 0 || has(strPad, WANTED)) {
            return false;
        }
        if ((has(strPad, WANTED_STANDALONE) && !has(strPad, SELL_INTENT)) || has(strPad, RENTAL_ANYWHERE)) {
            return false;
        }
        int iFirstIndex = firstIndex(strPad, SERVICE_BEFORE);
        if (iFirstIndex >= 0 && iFirstIndex < iArrFirstSpan[0]) {
            return false;
        }
        int iFirstIndex2 = firstIndex(strPad, RENTAL);
        if (iFirstIndex2 >= 0 && iFirstIndex2 <= iArrFirstSpan[0] + iArrFirstSpan[1] + 1) {
            return false;
        }
        if (isAccessoryOnlyListing(listing)) {
            return false;
        }
        return true;
    }

    public static boolean cityMatches(String str, String str2) {
        String strNormalize = normalize(str2);
        if (strNormalize.isEmpty()) {
            return true;
        }
        String strNormalize2 = normalize(str);
        if (strNormalize2.isEmpty()) {
            return true;
        }
        return stripDefinite(strNormalize2).equals(stripDefinite(strNormalize));
    }

    private static String stripDefinite(String str) {
        if (!str.startsWith("ال") || str.length() <= 2) {
            return str;
        }
        return str.substring(2);
    }

    public static int editionMaskFromText(String str) {
        String strNormalize = normalize(str);
        if (strNormalize.isEmpty()) {
            return 3;
        }
        String[] strArrSplit = strNormalize.split(" ");
        int length = strArrSplit.length;
        int i = 0;
        for (int i2 = 0; i2 < length; i2++) {
            String strSubstring = strArrSplit[i2];
            if (strSubstring.length() > 1 && strSubstring.charAt(0) == 1608) {
                strSubstring = strSubstring.substring(1);
            }
            if (strSubstring.equals("الكل") || strSubstring.equals("كل") || strSubstring.equals("all")) {
                return 7;
            }
            if (strSubstring.equals("فات") || strSubstring.equals("الفات") || strSubstring.equals("fat")) {
                i |= 1;
            } else if (strSubstring.equals("سليم") || strSubstring.equals("slim")) {
                i |= 2;
            } else if (strSubstring.equals("برو") || strSubstring.equals("البرو") || strSubstring.equals("pro")) {
                i |= 4;
            }
        }
        if (i == 0) {
            return 3;
        }
        return i;
    }

    public static boolean editionMatches(int i, int i2) {
        int iNormalizeEditionMask = normalizeEditionMask(i2);
        return i == 0 ? (iNormalizeEditionMask & 3) != 0 : (i & iNormalizeEditionMask) != 0;
    }

    public static boolean accepts(Listing listing, String str, int i, long j) {
        if (listing == null || listing.title == null || listing.title.trim().isEmpty()) {
            return false;
        }
        if (j > 0 && listing.price >= 0 && listing.price > j) {
            return false;
        }
        if (isAccessoryOnlyListing(listing)) {
            return false;
        }
        if (!isPs5Keyword(str)) {
            String strPad = pad(normalize(listing.title));
            if (has(strPad, WANTED) || has(strPad, SERVICE_BEFORE) || has(strPad, RENTAL_ANYWHERE)) {
                return false;
            }
            return normalize(listing.title).contains(normalize(str));
        }
        if (!isCandidateDevice(listing, j)) {
            return false;
        }
        return editionMatches(classifyTitle(listing.title), i);
    }

    public static boolean accepts(Listing listing, String str, String str2, long j) {
        int i;
        if ("فات".equals(str2)) {
            i = 1;
        } else if ("سليم".equals(str2)) {
            i = 2;
        } else {
            i = "برو".equals(str2) ? 4 : 3;
        }
        return accepts(listing, str, i, j);
    }
}
