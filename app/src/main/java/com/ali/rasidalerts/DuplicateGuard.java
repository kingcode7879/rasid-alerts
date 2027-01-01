package com.ali.rasidalerts;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * بصمة إعادة نشر الإعلان نفسه بعد «تم الشراء» أو «عدم الشراء».
 *
 * القرار محافظ عمدًا: لا تُخفى إعادة النشر بالصورة وحدها أبدًا؛ لا بد من
 * صورة رئيسية قوية التشابه مع تشابه عالٍ في العنوان/الوصف. الصور العامة
 * منخفضة التفاصيل تتطلب نصًا شبه تام. غياب بصمة أي طرف أو فشل جلبها يعني
 * عدم الإخفاء (fail-open) في طبقة الاستدعاء.
 *
 * هذا الكلاس نقي (بلا Android) حتى تُختبر البصمة والعتبات على JVM؛
 * MonitorEngine يحوّل Bitmap إلى مصفوفة بكسلات ويمررها هنا.
 */
public final class DuplicateGuard {
    private DuplicateGuard() {
    }

    public static final class Fingerprint {
        public final String imageKey;
        public final long[] dHash;
        public final long[] dHashCenter;
        public final int[] colorGrid;
        public final int[] colorGridCenter;
        public final int distinctiveness;
        public final int aspectPermille;

        public Fingerprint(String imageKey, long[] dHash, long[] dHashCenter,
                           int[] colorGrid, int[] colorGridCenter,
                           int distinctiveness, int aspectPermille) {
            this.imageKey = imageKey == null ? "" : imageKey;
            this.dHash = dHash;
            this.dHashCenter = dHashCenter;
            this.colorGrid = colorGrid;
            this.colorGridCenter = colorGridCenter;
            this.distinctiveness = distinctiveness;
            this.aspectPermille = aspectPermille;
        }

        public boolean isValid() {
            return dHash != null && dHash.length == 4
                    && dHashCenter != null && dHashCenter.length == 4
                    && colorGrid != null && colorGrid.length == 64
                    && colorGridCenter != null && colorGridCenter.length == 64;
        }

        /** ترميز مضغوط للحفظ في SharedPreferences: dHash|dHashCenter|color|colorCenter|distinct|aspect */
        public String encode() {
            if (!isValid()) {
                return "";
            }
            StringBuilder sb = new StringBuilder(560);
            appendHash(sb, dHash);
            sb.append('|');
            appendHash(sb, dHashCenter);
            sb.append('|');
            appendColor(sb, colorGrid);
            sb.append('|');
            appendColor(sb, colorGridCenter);
            sb.append('|').append(distinctiveness);
            sb.append('|').append(aspectPermille);
            return sb.toString();
        }

        public static Fingerprint decode(String imageKey, String encoded) {
            if (encoded == null || encoded.isEmpty()) {
                return null;
            }
            try {
                String[] parts = encoded.split("\\|", -1);
                if (parts.length != 6) {
                    return null;
                }
                Fingerprint fp = new Fingerprint(normalizeImageKey(imageKey),
                        parseHash(parts[0]), parseHash(parts[1]),
                        parseColor(parts[2]), parseColor(parts[3]),
                        Integer.parseInt(parts[4]), Integer.parseInt(parts[5]));
                return fp.isValid() ? fp : null;
            } catch (Exception e) {
                return null;
            }
        }

        private static void appendHash(StringBuilder sb, long[] hash) {
            for (long value : hash) {
                String hex = Long.toHexString(value);
                for (int i = hex.length(); i < 16; i++) {
                    sb.append('0');
                }
                sb.append(hex);
            }
        }

        private static void appendColor(StringBuilder sb, int[] grid) {
            for (int value : grid) {
                String hex = Integer.toHexString(value & 0xfff);
                for (int i = hex.length(); i < 3; i++) {
                    sb.append('0');
                }
                sb.append(hex);
            }
        }

        private static long[] parseHash(String hex) {
            if (hex.length() != 64) {
                throw new IllegalArgumentException("hash length");
            }
            long[] out = new long[4];
            for (int i = 0; i < 4; i++) {
                out[i] = Long.parseUnsignedLong(hex.substring(i * 16, i * 16 + 16), 16);
            }
            return out;
        }

        private static int[] parseColor(String hex) {
            if (hex.length() != 192) {
                throw new IllegalArgumentException("color length");
            }
            int[] out = new int[64];
            for (int i = 0; i < 64; i++) {
                out[i] = Integer.parseInt(hex.substring(i * 3, i * 3 + 3), 16);
            }
            return out;
        }
    }

    public static final class Match {
        public final boolean duplicate;
        /** صورة قريبة لكن دليل النص ناقص؛ قد يستحق جلب وصف المرشح مرة واحدة. */
        public final boolean possibleNeedsDescription;
        public final boolean exactImageUrl;
        public final int imageDistance;
        public final double colorDistance;
        public final double textSimilarity;
        public final double titleSimilarity;
        public final double descriptionSimilarity;
        public final int distinctiveness;
        public final String reason;

        Match(boolean duplicate, boolean possible, boolean exactUrl, int imageDistance,
              double colorDistance, double textSimilarity, double titleSimilarity,
              double descriptionSimilarity, int distinctiveness, String reason) {
            this.duplicate = duplicate;
            this.possibleNeedsDescription = possible;
            this.exactImageUrl = exactUrl;
            this.imageDistance = imageDistance;
            this.colorDistance = colorDistance;
            this.textSimilarity = textSimilarity;
            this.titleSimilarity = titleSimilarity;
            this.descriptionSimilarity = descriptionSimilarity;
            this.distinctiveness = distinctiveness;
            this.reason = reason;
        }
    }

    /** رموز عنوان/وصف محسوبة مرة واحدة عند مقارنة مرشح بسجلات كثيرة. */
    public static final class TextProfile {
        final Set<String> titleTokens;
        final Set<String> descriptionTokens;

        private TextProfile(Set<String> titleTokens, Set<String> descriptionTokens) {
            this.titleTokens = titleTokens;
            this.descriptionTokens = descriptionTokens;
        }
    }

    public static TextProfile textProfile(Listing listing) {
        if (listing == null) {
            return new TextProfile(new HashSet<String>(), new HashSet<String>());
        }
        return new TextProfile(distinctiveTokens(listing.title),
                distinctiveTokens(listing.description));
    }

    private static final Set<String> GENERIC_TOKENS = new HashSet<String>();
    static {
        String[] generic = {
                "سوني", "بلايستيشن", "بلاي", "ستيشن", "بلاستيشن", "sony", "playstation", "ps", "ps5",
                "5", "٥", "فايف", "five", "للبيع", "بيع", "الدمام", "دمام", "الخبر", "السعودية",
                "فات", "الفات", "fat", "سليم", "السليم", "slim", "برو", "البرو", "pro",
                "جهاز", "الجهاز", "جديد", "مستعمل", "نظيف", "حالة", "الحالة", "ممتاز", "ممتازة",
                "في", "من", "مع", "على", "الى", "إلى", "و", "او", "أو", "ما", "لا", "هو", "هي",
                "هذا", "هذه", "عندي", "عنده", "يوجد", "متوفر", "للتواصل", "تواصل", "واتساب",
                "ريال", "ر", "س", "السعر", "سعر", "قابل", "للتفاوض", "تفاوض", "صامل", "الصامل",
                "يد", "تحكم", "نسخة", "قرص", "كرتون", "ضمان", "استعمال", "استخدام", "خفيف"
        };
        for (String token : generic) {
            GENERIC_TOKENS.add(ListingFilter.normalize(token));
        }
    }

    /** مفتاح رابط الصورة دون query/fragment؛ لا يعتمد عليه وحده أبدًا. */
    public static String normalizeImageKey(String imageUrl) {
        if (imageUrl == null) {
            return "";
        }
        String url = imageUrl.trim();
        if (url.startsWith("//")) {
            url = "https:" + url;
        }
        int query = url.indexOf('?');
        int fragment = url.indexOf('#');
        int cut = url.length();
        if (query >= 0) {
            cut = Math.min(cut, query);
        }
        if (fragment >= 0) {
            cut = Math.min(cut, fragment);
        }
        url = url.substring(0, cut);
        int scheme = url.indexOf("://");
        if (scheme >= 0) {
            int pathStart = url.indexOf('/', scheme + 3);
            if (pathStart >= 0) {
                url = url.substring(0, pathStart).toLowerCase(Locale.ROOT) + url.substring(pathStart);
            } else {
                url = url.toLowerCase(Locale.ROOT);
            }
        }
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        // روابط صور حراج الحالية تحمل أبعاد العرض قبل UUID، وأحيانًا لاحقة
        // _live؛ تجريدهما يجعل نسخ المقاس المختلفة لنفس الرفع مفتاحًا واحدًا.
        int slash = url.lastIndexOf('/');
        if (slash >= 0 && slash + 1 < url.length()) {
            String file = url.substring(slash + 1);
            file = file.replaceFirst("^\\d+x\\d+_", "");
            file = file.replaceFirst("(?i)_live(\\.[a-z0-9]+)$", "$1");
            url = url.substring(0, slash + 1) + file;
        }
        return url;
    }

    /**
     * بصمة من بكسلات ARGB. تُحسب بصمة الصورة كاملة وبصمة مركزها (84%)
     * حتى تنجو إعادة النشر من قصّ بسيط من الحواف، وشبكتا لون 8×8،
     * ودرجة تميّز تقيس تفاصيل الصورة مقابل صورة منتج عامة على خلفية بيضاء.
     */
    public static Fingerprint fromPixels(String imageUrl, int[] argb, int width, int height) {
        if (argb == null || width < 8 || height < 8 || argb.length < width * height) {
            return null;
        }
        int[][] grayWhole = grayGrid(argb, width, height, 0, 0, width, height, 17, 16);
        int marginX = Math.max(1, (int) Math.round(width * 0.08));
        int marginY = Math.max(1, (int) Math.round(height * 0.08));
        int[][] grayCenter = grayGrid(argb, width, height, marginX, marginY,
                width - marginX, height - marginY, 17, 16);
        int[] colorWhole = colorGrid(argb, width, height, 0, 0, width, height);
        int[] colorCenter = colorGrid(argb, width, height, marginX, marginY,
                width - marginX, height - marginY);
        int distinctiveness = distinctiveness(argb, width, height);
        int aspect = (int) Math.round(1000.0 * width / Math.max(1, height));
        return new Fingerprint(normalizeImageKey(imageUrl),
                dHash(grayWhole), dHash(grayCenter), colorWhole, colorCenter,
                distinctiveness, aspect);
    }

    private static long[] dHash(int[][] gray) {
        long[] hash = new long[4];
        int bit = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (gray[y][x] > gray[y][x + 1]) {
                    hash[bit / 64] |= 1L << (bit % 64);
                }
                bit++;
            }
        }
        return hash;
    }

    private static int[][] grayGrid(int[] argb, int width, int height,
                                    int left, int top, int right, int bottom,
                                    int cols, int rows) {
        int[][] out = new int[rows][cols];
        for (int row = 0; row < rows; row++) {
            int y0 = top + (bottom - top) * row / rows;
            int y1 = Math.max(y0 + 1, top + (bottom - top) * (row + 1) / rows);
            for (int col = 0; col < cols; col++) {
                int x0 = left + (right - left) * col / cols;
                int x1 = Math.max(x0 + 1, left + (right - left) * (col + 1) / cols);
                long sum = 0;
                int count = 0;
                for (int y = y0; y < y1 && y < height; y++) {
                    int base = y * width;
                    for (int x = x0; x < x1 && x < width; x++) {
                        sum += luminance(argb[base + x]);
                        count++;
                    }
                }
                out[row][col] = count == 0 ? 0 : (int) (sum / count);
            }
        }
        return out;
    }

    private static int[] colorGrid(int[] argb, int width, int height,
                                   int left, int top, int right, int bottom) {
        int[] out = new int[64];
        for (int row = 0; row < 8; row++) {
            int y0 = top + (bottom - top) * row / 8;
            int y1 = Math.max(y0 + 1, top + (bottom - top) * (row + 1) / 8);
            for (int col = 0; col < 8; col++) {
                int x0 = left + (right - left) * col / 8;
                int x1 = Math.max(x0 + 1, left + (right - left) * (col + 1) / 8);
                long r = 0;
                long g = 0;
                long b = 0;
                int count = 0;
                for (int y = y0; y < y1 && y < height; y++) {
                    int base = y * width;
                    for (int x = x0; x < x1 && x < width; x++) {
                        int pixel = argb[base + x];
                        r += red(pixel);
                        g += green(pixel);
                        b += blue(pixel);
                        count++;
                    }
                }
                if (count == 0) {
                    count = 1;
                }
                int qr = (int) Math.min(15, (r / count) / 16);
                int qg = (int) Math.min(15, (g / count) / 16);
                int qb = (int) Math.min(15, (b / count) / 16);
                out[row * 8 + col] = (qr << 8) | (qg << 4) | qb;
            }
        }
        return out;
    }

    private static int distinctiveness(int[] argb, int width, int height) {
        int[][] gray = grayGrid(argb, width, height, 0, 0, width, height, 32, 32);
        double mean = 0;
        int white = 0;
        for (int[] row : gray) {
            for (int value : row) {
                mean += value;
                if (value >= 242) {
                    white++;
                }
            }
        }
        mean /= 1024.0;
        double variance = 0;
        double edgeSum = 0;
        int edgeCount = 0;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                double diff = gray[y][x] - mean;
                variance += diff * diff;
                if (x + 1 < 32) {
                    edgeSum += Math.abs(gray[y][x] - gray[y][x + 1]);
                    edgeCount++;
                }
                if (y + 1 < 32) {
                    edgeSum += Math.abs(gray[y][x] - gray[y + 1][x]);
                    edgeCount++;
                }
            }
        }
        double stdDev = Math.sqrt(variance / 1024.0);
        double edgeMean = edgeCount == 0 ? 0 : edgeSum / edgeCount;
        double whiteFraction = white / 1024.0;
        int score = (int) Math.round(Math.min(45, stdDev * 0.9)
                + Math.min(40, edgeMean * 2.2)
                + Math.min(15, (1.0 - whiteFraction) * 18));
        if (whiteFraction > 0.60) {
            // صورة منتج رسمية على خلفية بيضاء قد تبدو حادة الحواف؛ تعامل
            // كمنخفضة التفاصيل فتتطلب وصفًا شبه تام، لا نصًا قالبيًا.
            score = Math.min(score, 34);
        }
        if (whiteFraction > 0.72 && edgeMean < 7) {
            score = Math.min(score, 28);
        }
        return Math.max(0, Math.min(100, score));
    }

    private static int alpha(int pixel) {
        return (pixel >>> 24) & 0xff;
    }

    private static int red(int pixel) {
        int a = alpha(pixel);
        int r = (pixel >>> 16) & 0xff;
        return (r * a + 255 * (255 - a)) / 255;
    }

    private static int green(int pixel) {
        int a = alpha(pixel);
        int g = (pixel >>> 8) & 0xff;
        return (g * a + 255 * (255 - a)) / 255;
    }

    private static int blue(int pixel) {
        int a = alpha(pixel);
        int b = pixel & 0xff;
        return (b * a + 255 * (255 - a)) / 255;
    }

    private static int luminance(int pixel) {
        return (299 * red(pixel) + 587 * green(pixel) + 114 * blue(pixel)) / 1000;
    }

    public static int hamming(long[] a, long[] b) {
        if (a == null || b == null || a.length != 4 || b.length != 4) {
            return 256;
        }
        int distance = 0;
        for (int i = 0; i < 4; i++) {
            distance += Long.bitCount(a[i] ^ b[i]);
        }
        return distance;
    }

    public static double colorDistance(int[] a, int[] b) {
        if (a == null || b == null || a.length != 64 || b.length != 64) {
            return 1.0;
        }
        double sum = 0;
        for (int i = 0; i < 64; i++) {
            sum += Math.abs(((a[i] >>> 8) & 15) - ((b[i] >>> 8) & 15));
            sum += Math.abs(((a[i] >>> 4) & 15) - ((b[i] >>> 4) & 15));
            sum += Math.abs((a[i] & 15) - (b[i] & 15));
        }
        return sum / (64.0 * 3.0 * 15.0);
    }

    static Set<String> distinctiveTokens(String text) {
        Set<String> out = new HashSet<String>();
        String normalized = ListingFilter.normalize(text == null ? "" : text);
        if (normalized.isEmpty()) {
            return out;
        }
        for (String token : normalized.split(" ")) {
            if (token.length() > 4 && token.startsWith("ال")) {
                token = token.substring(2);
            }
            if (token.length() < 2 || GENERIC_TOKENS.contains(token)) {
                continue;
            }
            if (isPureNumber(token)) {
                long value;
                try {
                    value = Long.parseLong(token);
                } catch (NumberFormatException e) {
                    continue;
                }
                // أرقام السعر/الجوال تتغير ولا تميّز الإعلان؛ السعة/الموديل الصغير يبقى.
                if (value > 300) {
                    continue;
                }
            }
            out.add(token);
        }
        return out;
    }

    private static boolean isPureNumber(String token) {
        for (int i = 0; i < token.length(); i++) {
            if (!Character.isDigit(token.charAt(i))) {
                return false;
            }
        }
        return !token.isEmpty();
    }

    public static double tokenSimilarity(Set<String> a, Set<String> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        int intersection = 0;
        for (String token : a) {
            if (b.contains(token)) {
                intersection++;
            }
        }
        double dice = 2.0 * intersection / (a.size() + b.size());
        double containment = (double) intersection / Math.min(a.size(), b.size());
        return Math.max(dice, containment * 0.88);
    }

    /** تشابه نصي تقريبي لتصفية ما يستحق تنزيل صورة أصلًا؛ لا يكفي وحده للإخفاء. */
    public static double textSimilarity(Listing source, Listing candidate) {
        return textSimilarity(textProfile(source), textProfile(candidate));
    }

    public static double textSimilarity(TextProfile source, TextProfile candidate) {
        if (source == null || candidate == null) {
            return 0;
        }
        double titleSim = tokenSimilarity(source.titleTokens, candidate.titleTokens);
        double descSim = tokenSimilarity(source.descriptionTokens, candidate.descriptionTokens);
        if (Math.min(source.descriptionTokens.size(), candidate.descriptionTokens.size()) >= 6) {
            return Math.min(source.titleTokens.size(), candidate.titleTokens.size()) >= 1
                    ? 0.70 * descSim + 0.30 * titleSim : descSim;
        }
        return Math.max(titleSim, descSim);
    }

    public static boolean textEvidenceWeak(Listing source, Listing candidate) {
        return textEvidenceWeak(textProfile(source), textProfile(candidate));
    }

    public static boolean textEvidenceWeak(TextProfile source, TextProfile candidate) {
        if (source == null || candidate == null) {
            return true;
        }
        int titleEvidence = Math.min(source.titleTokens.size(), candidate.titleTokens.size());
        int descEvidence = Math.min(source.descriptionTokens.size(), candidate.descriptionTokens.size());
        return descEvidence < 6 && titleEvidence < 3;
    }

    private static Set<String> modelTokens(Listing listing) {
        Set<String> out = new HashSet<String>();
        String text = ListingFilter.normalize((listing.title == null ? "" : listing.title)
                + " " + (listing.description == null ? "" : listing.description));
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\bcfi\\s?(\\d{4})[a-z]?\\b").matcher(text);
        while (matcher.find()) {
            out.add("cfi" + matcher.group(1));
        }
        return out;
    }

    /**
     * مقارنة مرشح نهائي بسجل شراء/بيع واحد. السعر لا يدخل القرار إطلاقًا.
     * لا معرف بائع هنا: التطبيق لا يستخرجه حاليًا، ولا يُحظر حساب أصلًا.
     */
    public static Match compare(Listing source, Fingerprint sourceFp,
                                Listing candidate, Fingerprint candidateFp) {
        return compare(source, sourceFp, textProfile(source),
                candidate, candidateFp, textProfile(candidate));
    }

    public static Match compare(Listing source, Fingerprint sourceFp, TextProfile sourceText,
                                Listing candidate, Fingerprint candidateFp, TextProfile candidateText) {
        if (source == null || candidate == null || sourceFp == null || candidateFp == null
                || !sourceFp.isValid() || !candidateFp.isValid()) {
            return new Match(false, false, false, 256, 1, 0, 0, 0, 0, "missing-fingerprint");
        }
        boolean exactUrl = !sourceFp.imageKey.isEmpty()
                && sourceFp.imageKey.equals(candidateFp.imageKey);
        // كل محاذاة تُقيَّم بمسافة صورتها ولونها معًا؛ لا نخلط أفضل مسافة
        // من محاذاة مع أفضل لون من محاذاة أخرى.
        int[] pairDistances = {
                hamming(sourceFp.dHash, candidateFp.dHash),
                hamming(sourceFp.dHashCenter, candidateFp.dHash),
                hamming(sourceFp.dHash, candidateFp.dHashCenter)
        };
        double[] pairColors = {
                colorDistance(sourceFp.colorGrid, candidateFp.colorGrid),
                colorDistance(sourceFp.colorGridCenter, candidateFp.colorGrid),
                colorDistance(sourceFp.colorGrid, candidateFp.colorGridCenter)
        };
        int bestPair = 0;
        double bestPairScore = Double.MAX_VALUE;
        for (int i = 0; i < pairDistances.length; i++) {
            double pairScore = Math.max(pairDistances[i] / 54.0, pairColors[i] / 0.23);
            if (pairScore < bestPairScore) {
                bestPairScore = pairScore;
                bestPair = i;
            }
        }
        int imageDistance = pairDistances[bestPair];
        double color = pairColors[bestPair];
        if (exactUrl) {
            imageDistance = Math.min(imageDistance, 0);
            color = Math.min(color, 0);
        }

        TextProfile sourceProfile = sourceText == null ? textProfile(source) : sourceText;
        TextProfile candidateProfile = candidateText == null ? textProfile(candidate) : candidateText;
        Set<String> sourceTitle = sourceProfile.titleTokens;
        Set<String> candidateTitle = candidateProfile.titleTokens;
        Set<String> sourceDesc = sourceProfile.descriptionTokens;
        Set<String> candidateDesc = candidateProfile.descriptionTokens;
        double titleSim = tokenSimilarity(sourceTitle, candidateTitle);
        double descSim = tokenSimilarity(sourceDesc, candidateDesc);
        int titleEvidence = Math.min(sourceTitle.size(), candidateTitle.size());
        int descEvidence = Math.min(sourceDesc.size(), candidateDesc.size());
        double textSim;
        boolean weakTextEvidence;
        if (descEvidence >= 6) {
            textSim = titleEvidence >= 1 ? 0.70 * descSim + 0.30 * titleSim : descSim;
            weakTextEvidence = false;
        } else if (titleEvidence >= 3) {
            textSim = Math.min(titleSim, titleEvidence >= 5 ? 0.96 : 0.86);
            if (descEvidence >= 3) {
                // وصف موجود لكنه متناقض لا يجوز أن يتجاوزه عنوان قالبي.
                textSim = Math.min(textSim, 0.45 + 0.55 * descSim);
            }
            weakTextEvidence = descEvidence < 3;
        } else {
            textSim = Math.max(titleSim, descSim) * 0.55;
            weakTextEvidence = true;
        }

        // فيتو صريح: إصدار معروف مختلف أو موديل CFI مختلف يعني جهازًا آخر
        // حتى لو تشابهت الصورة العامة والنص.
        boolean editionVeto = source.edition != 0 && candidate.edition != 0
                && source.edition != candidate.edition;
        Set<String> sourceModels = modelTokens(source);
        Set<String> candidateModels = modelTokens(candidate);
        boolean modelVeto = !sourceModels.isEmpty() && !candidateModels.isEmpty()
                && tokenSimilarity(sourceModels, candidateModels) == 0;
        if (editionVeto || modelVeto) {
            return new Match(false, false, exactUrl, imageDistance, color,
                    textSim, titleSim, descSim,
                    Math.min(sourceFp.distinctiveness, candidateFp.distinctiveness),
                    editionVeto ? "edition-veto" : "model-veto");
        }

        int distinctiveness = Math.min(sourceFp.distinctiveness, candidateFp.distinctiveness);
        boolean lowDetail = distinctiveness < 35;
        boolean veryStrongImage = exactUrl || (imageDistance <= 14 && color <= 0.08);
        boolean strongImage = exactUrl || (imageDistance <= 22 && color <= 0.11);
        boolean closeImage = imageDistance <= 38 && color <= 0.17;
        boolean moderateImage = imageDistance <= 54 && color <= 0.23;

        boolean duplicate;
        String reason;
        if (lowDetail) {
            duplicate = veryStrongImage && descEvidence >= 8
                    && descSim >= 0.92 && textSim >= 0.70;
            reason = duplicate ? "low-detail-near-identical-text" : "low-detail-insufficient-text";
        } else if (strongImage && textSim >= 0.62 && !weakTextEvidence) {
            duplicate = true;
            reason = exactUrl ? "exact-image-high-text" : "strong-image-high-text";
        } else if (closeImage && textSim >= 0.74 && descEvidence >= 5) {
            duplicate = true;
            reason = "close-image-very-high-text";
        } else if (moderateImage && textSim >= 0.86 && descEvidence >= 8) {
            duplicate = true;
            reason = "cropped-image-near-identical-text";
        } else {
            duplicate = false;
            reason = "below-threshold";
        }

        boolean possible = !duplicate && (strongImage || closeImage)
                && (weakTextEvidence || textSim >= 0.42
                || (lowDetail && descEvidence < 8))
                && (candidate.description == null || candidate.description.trim().isEmpty()
                || source.description == null || source.description.trim().isEmpty());
        return new Match(duplicate, possible, exactUrl, imageDistance, color,
                textSim, titleSim, descSim, distinctiveness, reason);
    }
}
