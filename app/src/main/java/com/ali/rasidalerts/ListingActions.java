package com.ali.rasidalerts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public final class ListingActions {
    public static final long HIDDEN_KEEP_MS = 604800000;
    public static final int MAX_HIDDEN = 500;
    /** سقف سجل الشراء الظاهر. */
    public static final int MAX_PURCHASES = 100;
    /** سقف سجلات عدم الشراء الداخلية المخفية عن سجل الشراء. */
    public static final int MAX_NOT_PURCHASED = 100;

    private ListingActions() {
    }

    public static final String STATUS_PURCHASED = "purchased";
    public static final String STATUS_NOT_PURCHASED = "not_purchased";
    /** قيمة 1.7.10 القديمة فقط؛ تُرحَّل عند القراءة إلى عدم الشراء. */
    public static final String STATUS_SOLD = "sold";

    /**
     * سجل إعلان مغلق بأحد الزرين القديمين فقط: «تم الشراء» أو «عدم الشراء».
     * الاسم التاريخي Purchase محفوظ لتوافق البيانات والكود؛ وfingerprint
     * بصمة الصورة الرئيسية لمنع إعادة نشر الإعلان نفسه برقم جديد.
     * حذف السجل يلغي أثر البصمة نهائيًا (طريقة التراجع عن إخفاء خاطئ).
     */
    public static final class Purchase {
        public final Listing listing;
        public final long purchasedAt;
        public String status;
        public String fingerprint;

        public Purchase(Listing listing, long j) {
            this(listing, j, STATUS_PURCHASED, "");
        }

        public Purchase(Listing listing, long j, String status, String fingerprint) {
            this.listing = listing;
            this.purchasedAt = j;
            this.status = normalizeStatus(status);
            this.fingerprint = fingerprint == null ? "" : fingerprint;
        }

        public boolean isNotPurchased() {
            return STATUS_NOT_PURCHASED.equals(status);
        }
    }

    public static String normalizeStatus(String status) {
        return STATUS_NOT_PURCHASED.equals(status) || STATUS_SOLD.equals(status)
                ? STATUS_NOT_PURCHASED : STATUS_PURCHASED;
    }

    public static String keyOf(Listing listing) {
        if (listing == null) {
            return "";
        }
        if (listing.id == null || listing.id.trim().isEmpty()) {
            return listing.url == null ? "" : listing.url.trim();
        }
        return listing.id.trim();
    }

    public static String keyOfId(String str) {
        return str == null ? "" : str.trim();
    }

    public static List<Purchase> addPurchase(List<Purchase> list, Listing listing, long j) {
        return addClosed(list, listing, j, STATUS_PURCHASED);
    }

    public static List<Purchase> addClosed(List<Purchase> list, Listing listing, long j, String status) {
        List<Purchase> listPrunePurchases = prunePurchases(list);
        String strKeyOf = keyOf(listing);
        if (strKeyOf.isEmpty() || listing == null) {
            return listPrunePurchases;
        }
        for (Purchase existing : listPrunePurchases) {
            if (strKeyOf.equals(keyOf(existing.listing))) {
                existing.status = normalizeStatus(status);
                return listPrunePurchases;
            }
        }
        if (j <= 0) {
            j = System.currentTimeMillis();
        }
        listPrunePurchases.add(0, new Purchase(listing, j, status, ""));
        return prunePurchases(listPrunePurchases);
    }

    public static List<Purchase> removePurchase(List<Purchase> list, String str) {
        ArrayList arrayList = new ArrayList();
        String strKeyOfId = keyOfId(str);
        if (list != null) {
            for (Purchase purchase : list) {
                if (purchase != null && purchase.listing != null && (strKeyOfId.isEmpty() || !strKeyOfId.equals(keyOf(purchase.listing)))) {
                    arrayList.add(purchase);
                }
            }
        }
        return prunePurchases(arrayList);
    }

    public static List<Purchase> prunePurchases(List<Purchase> list) {
        ArrayList<Purchase> arrayList = new ArrayList<Purchase>();
        if (list == null) {
            return arrayList;
        }
        HashSet hashSet = new HashSet();
        for (Purchase purchase : list) {
            if (purchase != null && purchase.listing != null) {
                String strKeyOf = keyOf(purchase.listing);
                if (!strKeyOf.isEmpty() && hashSet.add(strKeyOf)) {
                    arrayList.add(purchase);
                }
            }
        }
        Collections.sort(arrayList, new Comparator<Purchase>() { // from class: com.ali.rasidalerts.ListingActions.1
            @Override // java.util.Comparator
            public int compare(Purchase purchase2, Purchase purchase3) {
                return Long.compare(purchase3.purchasedAt, purchase2.purchasedAt);
            }
        });
        // [1.7.14] سقفان منفصلان: آخر 100 شراء تظهر في «سجل الشراء»، وآخر
        // 100 عدم شراء تبقى داخليًا لمنع إعادة النشر دون أن تدفع المشتريات
        // خارج سجلها. ترتيب القائمة الكلي بالأحدث كما كان.
        ArrayList<Purchase> pruned = new ArrayList<Purchase>();
        int purchasedCount = 0;
        int notPurchasedCount = 0;
        for (Purchase purchase : arrayList) {
            if (purchase.isNotPurchased()) {
                if (notPurchasedCount < MAX_NOT_PURCHASED) {
                    pruned.add(purchase);
                    notPurchasedCount++;
                }
            } else if (purchasedCount < MAX_PURCHASES) {
                pruned.add(purchase);
                purchasedCount++;
            }
        }
        return pruned;
    }

    /**
     * سجلات «تم الشراء» فقط لعرض صفحة «سجل الشراء». سجلات عدم الشراء
     * (وما رُحّل من sold) تبقى في القائمة الأصلية داخليًا ببصمتها لمنع
     * إعادة النشر، ولا تُحذف ولا تُعدَّل هنا.
     */
    public static List<Purchase> purchasedOnly(List<Purchase> list) {
        ArrayList<Purchase> result = new ArrayList<Purchase>();
        if (list != null) {
            for (Purchase purchase : list) {
                if (purchase != null && purchase.listing != null && !purchase.isNotPurchased()) {
                    result.add(purchase);
                }
            }
        }
        return result;
    }

    public static boolean isPurchased(List<Purchase> list, String str) {
        String strKeyOfId = keyOfId(str);
        if (strKeyOfId.isEmpty() || list == null) {
            return false;
        }
        for (Purchase purchase : list) {
            if (purchase != null && strKeyOfId.equals(keyOf(purchase.listing))) {
                return true;
            }
        }
        return false;
    }

    public static Set<String> purchaseKeys(List<Purchase> list) {
        HashSet hashSet = new HashSet();
        if (list != null) {
            for (Purchase purchase : list) {
                if (purchase != null) {
                    String strKeyOf = keyOf(purchase.listing);
                    if (!strKeyOf.isEmpty()) {
                        hashSet.add(strKeyOf);
                    }
                }
            }
        }
        return hashSet;
    }

    public static Map<String, Long> hide(Map<String, Long> map, String str, long j) {
        Map<String, Long> mapPruneHidden = pruneHidden(map, j);
        String strKeyOfId = keyOfId(str);
        if (!strKeyOfId.isEmpty()) {
            mapPruneHidden.put(strKeyOfId, Long.valueOf(j > 0 ? j : System.currentTimeMillis()));
        }
        return pruneHidden(mapPruneHidden, j);
    }

    public static Map<String, Long> pruneHidden(Map<String, Long> map, long j) {
        LinkedHashMap linkedHashMap = new LinkedHashMap();
        if (map == null) {
            return linkedHashMap;
        }
        if (j <= 0) {
            j = System.currentTimeMillis();
        }
        ArrayList<Map.Entry<String, Long>> arrayList = new ArrayList<Map.Entry<String, Long>>(map.entrySet());
        Collections.sort(arrayList, new Comparator<Map.Entry<String, Long>>() { // from class: com.ali.rasidalerts.ListingActions.2
            @Override // java.util.Comparator
            public int compare(Map.Entry<String, Long> entry, Map.Entry<String, Long> entry2) {
                return Long.compare(entry2.getValue() != null ? entry2.getValue().longValue() : 0L, entry.getValue() == null ? 0L : entry.getValue().longValue());
            }
        });
        for (Map.Entry entry : arrayList) {
            String strKeyOfId = keyOfId((String) entry.getKey());
            long jLongValue = entry.getValue() == null ? 0L : ((Long) entry.getValue()).longValue();
            if (!strKeyOfId.isEmpty() && jLongValue > 0 && j - jLongValue <= HIDDEN_KEEP_MS) {
                if (linkedHashMap.size() >= 500) {
                    break;
                }
                if (!linkedHashMap.containsKey(strKeyOfId)) {
                    linkedHashMap.put(strKeyOfId, Long.valueOf(jLongValue));
                }
            }
        }
        return linkedHashMap;
    }

    public static boolean isHidden(Map<String, Long> map, String str, long j) {
        Long l;
        String strKeyOfId = keyOfId(str);
        if (strKeyOfId.isEmpty() || map == null || (l = map.get(strKeyOfId)) == null || l.longValue() <= 0) {
            return false;
        }
        if (j <= 0) {
            j = System.currentTimeMillis();
        }
        return j - l.longValue() <= HIDDEN_KEEP_MS;
    }

    public static List<Listing> withoutHidden(List<Listing> list, Set<String> set) {
        ArrayList arrayList = new ArrayList();
        if (list == null) {
            return arrayList;
        }
        for (Listing listing : list) {
            if (listing != null) {
                String strKeyOf = keyOf(listing);
                if (strKeyOf.isEmpty() || set == null || !set.contains(strKeyOf)) {
                    arrayList.add(listing);
                }
            }
        }
        return arrayList;
    }

    public static List<Listing> removeByKey(List<Listing> list, String str) {
        HashSet hashSet = new HashSet();
        String strKeyOfId = keyOfId(str);
        if (!strKeyOfId.isEmpty()) {
            hashSet.add(strKeyOfId);
        }
        return withoutHidden(list, hashSet);
    }

    public static List<Listing> mergeWithoutHidden(List<Listing> list, List<Listing> list2, Set<String> set, long j) {
        ArrayList arrayList = new ArrayList();
        arrayList.addAll(withoutHidden(list, set));
        arrayList.addAll(withoutHidden(list2, set));
        return RecentListings.trim(arrayList, j);
    }

    public static List<Purchase> copyPurchases(List<Purchase> list) {
        return prunePurchases(list == null ? null : new ArrayList(list));
    }

    static boolean pruneHiddenInPlace(Map<String, Long> map, long j) {
        if (map == null) {
            return false;
        }
        Map<String, Long> mapPruneHidden = pruneHidden(map, j);
        boolean z = true;
        boolean z2 = mapPruneHidden.size() != map.size();
        if (!z2) {
            for (Map.Entry<String, Long> entry : map.entrySet()) {
                Long l = mapPruneHidden.get(entry.getKey());
                if (l == null || !l.equals(entry.getValue())) {
                    // [إصلاح 1.7.9] الأصلية تعتبر اختلاف المحتوى تغييرًا ولو تساوى الحجم.
                    z2 = true;
                    break;
                }
            }
            z = z2;
        } else {
            z = z2;
        }
        if (z) {
            map.clear();
            map.putAll(mapPruneHidden);
        }
        return z;
    }
}
