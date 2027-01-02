package com.ali.rasidalerts;

import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public final class SellerMessage {
    private static final String[] NEGATIONS = {"بدون", "ما", "لا", "لم", "غير", "مافيه", "ما فيه", "مو", "ليس", "ولا", "بلا"};
    private static final String[] DEVICE_ONLY = norm("بدون يد", "بدون يده", "ما معه يد", "مافيه يد", "لا يوجد يد", "بدون اغراض", "بدون اغراضه", "ما معه اغراض", "بدون ملحقات", "بدون ملحقاته", "الجهاز فقط", "للجهاز فقط", "جهاز فقط", "البيع للجهاز", "سوني فقط", "بدون كرتون ويد");
    private static final String[] UNOPENED = norm("ما انفتح", "لم يفتح", "غير مفتوح", "مغلف", "بتغليفه", "تغليف المصنع", "جديد بالكرتون", "جديد ما انفتح", "ما فتح", "لم يستخدم", "غير مستخدم");
    private static final String[] OPENED_STATED = norm("مفتوح", "دخل صيانه", "تمت صيانته", "مصلح", "تم اصلاحه", "انفتح قبل", "فك الجهاز", "مفكوك");
    private static final String[] NO_MAINTENANCE = norm("ما دخل صيانه", "لم يدخل صيانه", "بدون صيانه", "ما دخل الصيانه", "لم يدخل الصيانه");
    private static final String[] CLEAN_STATED = norm("نظيف", "نظيفه", "نظافته ممتازه", "نظافته ممتازة");
    private static final String[] ACCESSORIES_COMPLETE = norm("اغراضه كامله", "اغراض كامله", "جميع اغراضه", "كامل اغراضه", "كل اغراضه", "ملحقاته كامله", "كامل ملحقاته", "جميع ملحقاته", "معه يده واغراضه", "اغراضه كاملة");
    private static final String[] BOX_YES = norm("معه الكرتون", "مع الكرتون", "بالكرتون", "كرتونه موجود", "معه كرتونه", "مع كرتونه", "الكرتون موجود", "كرتون موجود");
    private static final String[] BOX_NO = norm("بدون كرتون", "ما معه كرتون", "لا يوجد كرتون", "مافيه كرتون", "الكرتون غير موجود", "بدون كرتونه");
    private static final String[] DEFECT_CONTROLLER = norm("مشكله في اليد", "مشكلة في اليد", "عيب في اليد", "عطل في اليد", "اليد فيها مشكله", "يد فيها مشكله", "اليد ما تشتغل", "يد ما تشتغل", "اليد خربانه", "درفت", "انحراف اليد", "اليد تعلق");
    private static final String[] DEFECT_HEAT = norm("حراره عاليه", "مشكله حراره", "مشكلة حرارة", "يسخن", "يطلع حراره", "يطفي من الحراره", "حرارته عاليه");
    private static final String[] DEFECT_NOISE = norm("صوت المروحه", "صوت عالي", "صوت غريب", "ازعاج", "صوت مزعج", "فيه صوت");
    private static final String[] DEFECT_SCRATCH = norm("خدش", "خدوش", "كسر في", "شرخ");
    private static final String[] DEFECT_PORT = norm("منفذ خربان", "منفذ ما يشتغل", "مشكله في المنفذ", "hdmi ما يشتغل", "منفذ الشحن خربان");
    private static final String[] DEFECT_GENERIC = norm("فيه عطل", "فيه مشكله", "يحتاج صيانه", "ما يشتغل", "يطفي فجاه", "عطلان", "خربان");

    private SellerMessage() {
    }

    public static String build(Listing listing) {
        return listing == null ? build("", "", 0) : build(listing.title, listing.description, listing.edition);
    }

    public static String build(String str, String str2, int i) {
        String strOpenedQuestion;
        String str3;
        StringBuilder sbAppend = new StringBuilder().append(" ");
        StringBuilder sb = new StringBuilder();
        if (str == null) {
            str = "";
        }
        StringBuilder sbAppend2 = sb.append(str).append(" ");
        if (str2 == null) {
            str2 = "";
        }
        String string = sbAppend.append(ListingFilter.normalize(sbAppend2.append(str2).toString())).append(" ").toString();
        boolean zHasAny = hasAny(string, DEVICE_ONLY);
        boolean zIsUnopened = isUnopened(string);
        boolean z = true;
        boolean z2 = !zIsUnopened && hasPositive(string, OPENED_STATED);
        boolean zHasAny2 = hasAny(string, NO_MAINTENANCE);
        String strDefectQuestion = defectQuestion(string);
        ArrayList arrayList = new ArrayList();
        if (zHasAny) {
            if (!hasPositive(string, CLEAN_STATED)) {
                arrayList.add("كيف نظافته");
            }
            if (strDefectQuestion != null) {
                arrayList.add(strDefectQuestion);
                if (!zIsUnopened && !z2) {
                    arrayList.add(openedQuestion(zHasAny2));
                }
            } else if (z2) {
                arrayList.add("وش سبب فتحه أو صيانته");
            } else if (!zIsUnopened) {
                if (zHasAny2) {
                    str3 = "هل الجهاز مفتوح أو فيه أي عطل أو مشكلة";
                } else {
                    str3 = "هل الجهاز مفتوح أو دخل صيانة أو فيه أي عطل أو مشكلة";
                }
                arrayList.add(str3);
            }
        } else {
            if (strDefectQuestion != null) {
                arrayList.add(strDefectQuestion);
            }
            if (z2) {
                arrayList.add("وش سبب فتحه أو صيانته");
            } else if (!zIsUnopened) {
                if (strDefectQuestion != null) {
                    if (zHasAny2) {
                        strOpenedQuestion = "هل الجهاز مفتوح";
                    } else {
                        strOpenedQuestion = "هل الجهاز مفتوح أو دخل صيانة";
                    }
                } else {
                    strOpenedQuestion = openedQuestion(zHasAny2);
                }
                arrayList.add(strOpenedQuestion);
            }
            boolean zHasPositive = hasPositive(string, ACCESSORIES_COMPLETE);
            if (!hasAny(string, BOX_YES) && !hasAny(string, BOX_NO)) {
                z = false;
            }
            if (!zHasPositive) {
                arrayList.add("وش الأغراض اللي معه");
            }
            if (!z) {
                arrayList.add("الكرتون موجود");
            }
        }
        return assemble(i, arrayList);
    }

    static String assemble(int i, List<String> list) {
        StringBuilder sb = new StringBuilder();
        sb.append("السلام عليكم، عارض سوني 5");
        String strEditionLabel = editionLabel(i);
        if (!strEditionLabel.isEmpty()) {
            sb.append(' ').append(strEditionLabel);
        }
        sb.append(". الجهاز باقي موجود");
        if (list != null) {
            for (String str : list) {
                if (str != null && !str.trim().isEmpty()) {
                    String strTrim = str.trim();
                    sb.append("، ");
                    if (!strTrim.startsWith("وش ")) {
                        sb.append((char) 1608);
                    }
                    sb.append(strTrim);
                }
            }
        }
        sb.append((char) 1567);
        return sb.toString();
    }

    static String normalized(String str, String str2) {
        StringBuilder sbAppend = new StringBuilder().append(" ");
        StringBuilder sb = new StringBuilder();
        if (str == null) {
            str = "";
        }
        StringBuilder sbAppend2 = sb.append(str).append(" ");
        if (str2 == null) {
            str2 = "";
        }
        return sbAppend.append(ListingFilter.normalize(sbAppend2.append(str2).toString())).append(" ").toString();
    }

    static boolean explicitDeviceOnly(String str) {
        return hasAny(str, DEVICE_ONLY);
    }

    static boolean explicitNoBox(String str) {
        return hasAny(str, BOX_NO);
    }

    static boolean explicitUnopened(String str) {
        return isUnopened(str);
    }

    static String editionLabel(int i) {
        return i == 1 ? "فات" : i == 2 ? "سليم" : i == 4 ? "برو" : "";
    }

    private static String openedQuestion(boolean z) {
        if (z) {
            return "هل الجهاز مفتوح";
        }
        return "هل الجهاز مفتوح أو دخل صيانة";
    }

    private static String[] norm(String... strArr) {
        String[] strArr2 = new String[strArr.length * 2];
        for (int i = 0; i < strArr.length; i++) {
            String strNormalize = ListingFilter.normalize(strArr[i]);
            int i2 = i * 2;
            strArr2[i2] = " " + strNormalize + " ";
            strArr2[i2 + 1] = " و" + strNormalize + " ";
        }
        return strArr2;
    }

    private static boolean hasAny(String str, String[] strArr) {
        for (String str2 : strArr) {
            if (str.contains(str2)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasPositive(String str, String[] strArr) {
        for (String str2 : strArr) {
            int iIndexOf = str.indexOf(str2);
            while (iIndexOf >= 0) {
                if (!negatedBefore(str, iIndexOf)) {
                    return true;
                }
                iIndexOf = str.indexOf(str2, iIndexOf + 1);
            }
        }
        return false;
    }

    private static boolean negatedBefore(String str, int i) {
        String strTrim = str.substring(0, i).trim();
        if (strTrim.isEmpty()) {
            return false;
        }
        String[] strArrSplit = strTrim.split(" ");
        int iMax = Math.max(0, strArrSplit.length - 3);
        while (iMax < strArrSplit.length) {
            for (String str2 : NEGATIONS) {
                if (strArrSplit[iMax].equals(str2)) {
                    return true;
                }
            }
            int i2 = iMax + 1;
            if (i2 < strArrSplit.length && (strArrSplit[iMax] + " " + strArrSplit[i2]).equals("ما فيه")) {
                return true;
            }
            iMax = i2;
        }
        return false;
    }

    private static boolean isUnopened(String str) {
        if (hasAny(str, UNOPENED)) {
            return true;
        }
        String[] strArrSplit = str.trim().split(" ");
        for (int i = 0; i < strArrSplit.length; i++) {
            if (strArrSplit[i].equals("جديد") || strArrSplit[i].equals("جديده")) {
                if (i != 0) {
                    int i2 = i - 1;
                    if (strArrSplit[i2].equals("شبه") || strArrSplit[i2].equals("كانه") || strArrSplit[i2].equals("كانها") || strArrSplit[i2].equals("يد") || strArrSplit[i2].equals("يده") || strArrSplit[i2].equals("سماعه") || strArrSplit[i2].equals("شريط")) {
                        continue;
                    }
                }
                return true;
            }
        }
        return false;
    }

    private static String defectQuestion(String str) {
        ArrayList arrayList = new ArrayList();
        if (hasPositive(str, DEFECT_CONTROLLER)) {
            arrayList.add("مشكلة اليد");
        }
        if (hasPositive(str, DEFECT_HEAT)) {
            arrayList.add("مشكلة الحرارة");
        }
        if (hasPositive(str, DEFECT_NOISE)) {
            arrayList.add("الصوت اللي فيه");
        }
        if (hasPositive(str, DEFECT_SCRATCH)) {
            arrayList.add("الخدش اللي فيه");
        }
        if (hasPositive(str, DEFECT_PORT)) {
            arrayList.add("مشكلة المنفذ");
        }
        if (arrayList.size() > 1) {
            return "وش العيوب اللي فيه بالضبط";
        }
        if (arrayList.size() == 1) {
            return "وش " + ((String) arrayList.get(0)) + " بالضبط";
        }
        if (hasPositive(str, DEFECT_GENERIC)) {
            return "وش العطل أو المشكلة اللي فيه بالضبط";
        }
        return null;
    }
}
