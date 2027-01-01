package com.ali.rasidalerts;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public final class RecentListings {
    public static final int MAX_RECENT = 5;

    private RecentListings() {
    }

    static long postedAtEstimate(Listing listing) {
        if (listing == null || listing.seenAt <= 0) {
            return 0L;
        }
        return listing.seenAt - ((listing.ageMinutes > 0 ? listing.ageMinutes : 0L) * 60000);
    }

    public static void sortNewestFirst(List<Listing> list) {
        if (list == null || list.size() < 2) {
            return;
        }
        Collections.sort(list, new Comparator<Listing>() { // from class: com.ali.rasidalerts.RecentListings.1
            @Override // java.util.Comparator
            public int compare(Listing listing, Listing listing2) {
                int iCompare = Long.compare(RecentListings.postedAtEstimate(listing2), RecentListings.postedAtEstimate(listing));
                return iCompare != 0 ? iCompare : Long.compare(listing2.seenAt, listing.seenAt);
            }
        });
    }

    public static List<Listing> trim(List<Listing> list) {
        return trim(list, System.currentTimeMillis());
    }

    public static List<Listing> trim(List<Listing> list, long j) {
        ArrayList arrayList = new ArrayList();
        if (list == null) {
            return arrayList;
        }
        HashSet hashSet = new HashSet();
        for (Listing listing : list) {
            if (listing != null && !ListingFilter.isAccessoryOnlyListing(listing)
                    && ListingFilter.isStillAgeAllowed(listing, j)) {
                String str = listing.id == null ? "" : listing.id;
                if (str.isEmpty() || hashSet.add(str)) {
                    arrayList.add(listing);
                }
            }
        }
        sortNewestFirst(arrayList);
        if (arrayList.size() > 5) {
            return new ArrayList(arrayList.subList(0, 5));
        }
        return arrayList;
    }

    public static List<Listing> merge(List<Listing> list, List<Listing> list2) {
        ArrayList arrayList = new ArrayList();
        if (list != null) {
            arrayList.addAll(list);
        }
        if (list2 != null) {
            arrayList.addAll(list2);
        }
        return trim(arrayList);
    }

    public static List<Listing> visible(List<Listing> list, List<Listing> list2, int i, long j) {
        return visible(list, list2, i, j, null);
    }

    public static List<Listing> visible(List<Listing> list, List<Listing> list2, int i, long j, Set<String> set) {
        ArrayList<Listing> arrayList = new ArrayList();
        HashMap map = new HashMap();
        addFreshest(arrayList, map, ListingActions.withoutHidden(list, set));
        addFreshest(arrayList, map, ListingActions.withoutHidden(list2, set));
        ArrayList arrayList2 = new ArrayList();
        for (Listing listing : arrayList) {
            if (!ListingFilter.isAccessoryOnlyListing(listing)
                    && ListingFilter.isStillAgeAllowed(listing, j) && ListingFilter.editionMatches(ListingFilter.displayEdition(listing), i)) {
                arrayList2.add(listing);
            }
        }
        sortNewestFirst(arrayList2);
        if (arrayList2.size() > 5) {
            return new ArrayList(arrayList2.subList(0, 5));
        }
        return arrayList2;
    }

    private static void addFreshest(List<Listing> list, Map<String, Integer> map, List<Listing> list2) {
        if (list2 == null) {
            return;
        }
        for (Listing listing : list2) {
            if (listing != null) {
                String str = listing.id == null ? "" : listing.id;
                if (str.isEmpty()) {
                    list.add(listing);
                } else {
                    Integer num = map.get(str);
                    if (num == null) {
                        map.put(str, Integer.valueOf(list.size()));
                        list.add(listing);
                    } else if (isFresher(listing, list.get(num.intValue()))) {
                        list.set(num.intValue(), listing);
                    }
                }
            }
        }
    }

    private static boolean isFresher(Listing listing, Listing listing2) {
        if (listing.seenAt != listing2.seenAt) {
            return listing.seenAt > listing2.seenAt;
        }
        if (listing.edition == 0 || listing2.edition != 0) {
            return listing.ageMinutes >= 0 && listing2.ageMinutes < 0;
        }
        return true;
    }
}
