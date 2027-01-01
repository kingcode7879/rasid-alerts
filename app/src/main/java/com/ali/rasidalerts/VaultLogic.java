package com.ali.rasidalerts;

import java.util.Locale;

/* loaded from: classes.dex */
final class VaultLogic {
    static final long DAY_MS = 86400000;
    static final long RETENTION_MS = 604800000;

    static boolean isExpired(long j, long j2) {
        return j > 0 && j2 - j >= 604800000;
    }

    static long effectiveSavedAt(long j, long j2, long j3) {
        return j > 0 ? j : j2 > 0 ? j2 : j3;
    }

    static long remainingDays(long j, long j2) {
        long j3 = (j + 604800000) - j2;
        if (j3 <= 0) {
            return 0L;
        }
        return ((j3 + DAY_MS) - 1) / DAY_MS;
    }

    static String remainingLabel(long j, long j2) {
        long j3 = (604800000 + j) - j2;
        if (j3 <= 0) {
            return "";
        }
        if (j3 < DAY_MS) {
            return "أقل من يوم";
        }
        long jRemainingDays = remainingDays(j, j2);
        return jRemainingDays == 1 ? "يوم" : jRemainingDays == 2 ? "يومان" : jRemainingDays + " أيام";
    }

    static long expiryAt(long j) {
        return j + 604800000;
    }

    private VaultLogic() {
    }

    static boolean isImageMime(String str) {
        if (str == null) {
            return false;
        }
        String lowerCase = str.trim().toLowerCase(Locale.US);
        return lowerCase.startsWith("image/") && lowerCase.length() > "image/".length() && !lowerCase.contains("*");
    }

    static String extensionForMime(String str) {
        if (!isImageMime(str)) {
            return "img";
        }
        String strSubstring = str.trim().toLowerCase(Locale.US).substring("image/".length());
        int iIndexOf = strSubstring.indexOf(59);
        if (iIndexOf >= 0) {
            strSubstring = strSubstring.substring(0, iIndexOf).trim();
        }
        if ("jpeg".equals(strSubstring) || "jpg".equals(strSubstring)) {
            return "jpg";
        }
        if ("png".equals(strSubstring)) {
            return "png";
        }
        if ("webp".equals(strSubstring)) {
            return "webp";
        }
        if ("gif".equals(strSubstring)) {
            return "gif";
        }
        if ("heic".equals(strSubstring)) {
            return "heic";
        }
        if ("heif".equals(strSubstring)) {
            return "heif";
        }
        if ("bmp".equals(strSubstring) || "x-ms-bmp".equals(strSubstring)) {
            return "bmp";
        }
        return "avif".equals(strSubstring) ? "avif" : "img";
    }

    static String uniqueFileName(long j, int i, String str) {
        return "img_" + j + "_" + Math.max(0, i) + "." + extensionForMime(str);
    }

    static boolean isMediaStoreImageUri(String str) {
        int iIndexOf;
        if (str == null) {
            return false;
        }
        String strTrim = str.trim();
        if (!strTrim.startsWith("content://media/") || (iIndexOf = strTrim.indexOf("/images/media/")) < 0) {
            return false;
        }
        String strSubstring = strTrim.substring(iIndexOf + "/images/media/".length());
        if (strSubstring.isEmpty()) {
            return false;
        }
        for (int i = 0; i < strSubstring.length(); i++) {
            char cCharAt = strSubstring.charAt(i);
            if (cCharAt < '0' || cCharAt > '9') {
                return false;
            }
        }
        return true;
    }

    static boolean canRequestOriginalDelete(boolean z, String str) {
        return z && isMediaStoreImageUri(str);
    }

    static String importSummary(int i, int i2, boolean z, boolean z2, int i3) {
        String str;
        StringBuilder sb = new StringBuilder();
        if (i > 0) {
            sb.append("انحفظت ").append(i).append(i == 1 ? " صورة" : " صور").append(" داخل واجهة المطور");
        }
        if (i2 > 0) {
            if (sb.length() > 0) {
                sb.append("، ");
            }
            sb.append("وفشلت ").append(i2).append(i2 != 1 ? " صور" : " صورة").append(" فبقي أصلها في المعرض كما هو");
        }
        if (i == 0 && i2 == 0) {
            return "ما انضافت أي صورة";
        }
        if (z && z2) {
            sb.append("، وانحذفت الأصول من المعرض نهائيًا");
        } else if (z) {
            sb.append("، لكن ما انحذفت من المعرض لأنك رفضت الحذف");
        }
        if (i3 > 0) {
            StringBuilder sbAppend = sb.append("، و").append(i3);
            if (i3 == 1) {
                str = " صورة انحفظت لكن تعذّر حذف أصلها من المعرض";
            } else {
                str = " صور انحفظت لكن تعذّر حذف أصولها من المعرض";
            }
            sbAppend.append(str);
        }
        return sb.toString();
    }
}
