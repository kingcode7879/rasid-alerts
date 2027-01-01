package com.ali.rasidalerts;

/* loaded from: classes.dex */
final class EmptyListingsState {
    static final int BLOCKED = 2;
    static final int ERROR = 3;
    static final int NORMAL = 0;
    static final int NOT_CHECKED = 1;
    static final int STALE = 4;

    private EmptyListingsState() {
    }

    static int kind(boolean z, long j, long j2, long j3, long j4, String str, long j5, int i) {
        if (j4 > j5) {
            return 2;
        }
        if (j <= 0 || j2 <= 0) {
            return 1;
        }
        if (str != null && !str.trim().isEmpty()) {
            return 3;
        }
        if (z && CheckHealth.isStale(j2, j3, j5, i)) {
            return 4;
        }
        return NORMAL;
    }

    static String editionsLabel(int i) {
        StringBuilder sb = new StringBuilder();
        appendEdition(sb, i, 1, "فات");
        appendEdition(sb, i, 2, "سليم");
        appendEdition(sb, i, 4, "برو");
        return sb.length() == 0 ? "فات + سليم" : sb.toString();
    }

    private static void appendEdition(StringBuilder sb, int i, int i2, String str) {
        if ((i & i2) == 0) {
            return;
        }
        if (sb.length() > 0) {
            sb.append(" + ");
        }
        sb.append(str);
    }

    static String title(int i) {
        return i == 1 ? "لسا ما صار فحص" : i == 2 ? "الفحص متوقف مؤقتًا" : i == 3 ? "ما اكتمل آخر فحص" : i == 4 ? "الفحص متعثّر" : "ما فيه إعلانات مطابقة الحين";
    }

    static String body(int i, int i2, boolean z) {
        String str;
        String strEditionsLabel = editionsLabel(i2);
        if (i == 0) {
            String str2 = "نرصد سوني 5 في الدمام، ونعرض فقط إعلانًا عمره ساعتين أو أقل وبالإصدارات المختارة: " + strEditionsLabel + ". الإعلان مجهول العمر ما يظهر، وإذا ظهر إعلان مطابق بيطلع هنا.";
            if (!z) {
                return str2 + " الرصد متوقف الحين؛ شغّله أو اضغط «فحص الآن» لتحديث القائمة.";
            }
            return str2;
        }
        if (i == 1) {
            str = "لسا ما اكتمل أول فحص ناجح، فما نقدر نأكد إنه ما فيه إعلانات مطابقة الحين. شغّل الرصد أو اضغط «فحص الآن».";
        } else if (i == 2) {
            str = "الفحص في تهدئة مؤقتة، فما نقدر نأكد إنه ما فيه إعلانات مطابقة الحين. بيستأنف الرصد تلقائيًا بعد انتهاء التهدئة.";
        } else if (i == 4) {
            str = "آخر فحص ناجح صار له وقت والرصد متعثّر، فما نقدر نأكد إنه ما فيه إعلانات مطابقة الحين. شوف حالة الرصد فوق أو اضغط «فحص الآن».";
        } else {
            str = "آخر فحص ما اكتمل بنجاح، فما نقدر نأكد إنه ما فيه إعلانات مطابقة الحين. شوف آخر خطأ في حالة الرصد فوق، ثم جرّب «فحص الآن».";
        }
        return str + " نرصد سوني 5 في الدمام بالإصدارات المختارة: " + strEditionsLabel + "، ونعرض فقط إعلانًا عمره ساعتين أو أقل، والإعلان مجهول العمر ما يظهر.";
    }
}
