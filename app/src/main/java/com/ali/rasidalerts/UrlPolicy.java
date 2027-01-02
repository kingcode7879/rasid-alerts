package com.ali.rasidalerts;

import java.util.Locale;

/* loaded from: classes.dex */
public final class UrlPolicy {
    private static final String ROOT_HOST = "haraj.com.sa";
    private static final String WWW_HOST = "www.haraj.com.sa";

    private UrlPolicy() {
    }

    /** ASCII-only User-Agent; never use the localized display label in a header. */
    public static String asciiUserAgent(String versionName) {
        String version = versionName == null ? "" : versionName.trim();
        StringBuilder safe = new StringBuilder();
        for (int i = 0; i < version.length() && safe.length() < 32; i++) {
            char c = version.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || c == '.' || c == '-' || c == '_' || c == '+') {
                safe.append(c);
            }
        }
        if (safe.length() == 0) {
            safe.append("unknown");
        }
        return "RasidAlerts/" + safe + " (Android; personal listing monitor)";
    }

    private static final class Parts {
        String host;
        String path;

        private Parts() {
            this.host = "";
            this.path = "";
        }
    }

    private static Parts parseHttps(String str) {
        if (str == null) {
            return null;
        }
        String strTrim = str.trim();
        if (strTrim.length() < 8) {
            return null;
        }
        for (int i = 0; i < strTrim.length(); i++) {
            char cCharAt = strTrim.charAt(i);
            if (cCharAt <= ' ' || cCharAt == 127 || cCharAt == '\\') {
                return null;
            }
        }
        if (!strTrim.regionMatches(true, 0, "https://", 0, 8)) {
            return null;
        }
        String strSubstring = strTrim.substring(8);
        int length = strSubstring.length();
        for (int i2 = 0; i2 < strSubstring.length(); i2++) {
            char cCharAt2 = strSubstring.charAt(i2);
            if (cCharAt2 == '/' || cCharAt2 == '?' || cCharAt2 == '#') {
                length = i2;
                break;
            }
        }
        String strSubstring2 = strSubstring.substring(0, length);
        if (strSubstring2.isEmpty() || strSubstring2.indexOf(64) >= 0 || strSubstring2.indexOf(58) >= 0) {
            return null;
        }
        String lowerCase = strSubstring2.toLowerCase(Locale.ROOT);
        if (!isValidHost(lowerCase)) {
            return null;
        }
        Parts parts = new Parts();
        parts.host = lowerCase;
        parts.path = (length >= strSubstring.length() || strSubstring.charAt(length) != '/') ? "" : strSubstring.substring(length);
        return parts;
    }

    private static boolean isValidHost(String str) {
        if (str.isEmpty() || str.startsWith(".") || str.endsWith(".") || str.contains("..")) {
            return false;
        }
        int i = 0;
        while (true) {
            boolean z = true;
            if (i < str.length()) {
                char cCharAt = str.charAt(i);
                if ((cCharAt < 'a' || cCharAt > 'z') && ((cCharAt < '0' || cCharAt > '9') && cCharAt != '-' && cCharAt != '.')) {
                    z = false;
                }
                if (!z) {
                    return false;
                }
                i++;
            } else {
                for (String str2 : str.split("\\.")) {
                    if (str2.isEmpty() || str2.startsWith("-") || str2.endsWith("-")) {
                        return false;
                    }
                }
                return true;
            }
        }
    }

    private static boolean isHarajHost(String str) {
        return ROOT_HOST.equals(str) || str.endsWith(".haraj.com.sa");
    }

    public static boolean isAllowedHarajUrl(String str) {
        Parts https = parseHttps(str);
        return https != null && isHarajHost(https.host);
    }

    public static boolean isAllowedImageUrl(String str) {
        Parts https = parseHttps(str);
        return https != null && https.host.endsWith(".haraj.com.sa");
    }

    private static boolean isDigits(String str) {
        if (str == null || str.isEmpty()) {
            return false;
        }
        for (int i = 0; i < str.length(); i++) {
            char cCharAt = str.charAt(i);
            if (cCharAt < '0' || cCharAt > '9') {
                return false;
            }
        }
        return true;
    }

    public static String canonicalListingUrl(String str) {
        return !isDigits(str) ? "" : "https://haraj.com.sa/" + str;
    }

    public static boolean isAllowedListingUrl(String str, String str2) {
        Parts https;
        if (!isDigits(str) || (https = parseHttps(str2)) == null) {
            return false;
        }
        if (!ROOT_HOST.equals(https.host) && !WWW_HOST.equals(https.host)) {
            return false;
        }
        String str3 = "/" + str;
        if (!https.path.startsWith(str3)) {
            return false;
        }
        String strSubstring = https.path.substring(str3.length());
        if (strSubstring.isEmpty()) {
            return true;
        }
        char cCharAt = strSubstring.charAt(0);
        return cCharAt == '/' || cCharAt == '?' || cCharAt == '#';
    }

    public static String listingIdFromUrl(String str) {
        char cCharAt;
        char cCharAt2;
        Parts https = parseHttps(str);
        if (https == null) {
            return "";
        }
        if (!ROOT_HOST.equals(https.host) && !WWW_HOST.equals(https.host)) {
            return "";
        }
        String str2 = https.path;
        if (str2.length() < 6 || str2.charAt(0) != '/') {
            return "";
        }
        int i = 1;
        while (i < str2.length() && (cCharAt2 = str2.charAt(i)) >= '0' && cCharAt2 <= '9') {
            i++;
        }
        if (i - 1 < 5) {
            return "";
        }
        if (i < str2.length() && (cCharAt = str2.charAt(i)) != '/' && cCharAt != '?' && cCharAt != '#') {
            return "";
        }
        return str2.substring(1, i);
    }

    public static boolean isAllowedRedirect(String str, String str2) {
        if (!isAllowedHarajUrl(str) || str2 == null) {
            return false;
        }
        String strTrim = str2.trim();
        if (strTrim.isEmpty()) {
            return false;
        }
        for (int i = 0; i < strTrim.length(); i++) {
            char cCharAt = strTrim.charAt(i);
            if (cCharAt <= ' ' || cCharAt == 127 || cCharAt == '\\') {
                return false;
            }
        }
        if (strTrim.startsWith("//")) {
            return isAllowedHarajUrl("https:" + strTrim);
        }
        if (strTrim.startsWith("/")) {
            return true;
        }
        return isAllowedHarajUrl(strTrim);
    }
}
