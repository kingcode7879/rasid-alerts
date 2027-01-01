package com.ali.rasidalerts;

/* loaded from: classes.dex */
public class Listing {

    /* renamed from: id */
    public String id = "";
    public String title = "";
    public String url = "";
    public String imageUrl = "";
    public String city = "";
    public String ageText = "";
    public String description = "";
    public int ageMinutes = -1;
    public long price = -1;
    public long seenAt = 0;
    public int edition = 0;
    public String editionSource = "";

    public String priceText() {
        return this.price >= 0 ? this.price + " ريال" : "السعر غير مذكور";
    }

    public String cityText() {
        String str = this.city;
        return (str == null || str.isEmpty()) ? "المدينة غير مذكورة" : this.city;
    }

    public int currentAgeMinutes(long j) {
        int i = this.ageMinutes;
        if (i < 0) {
            return -1;
        }
        long j2 = i;
        long j3 = this.seenAt;
        if (j3 > 0 && j > j3) {
            j2 += (j - j3) / 60000;
        }
        if (j2 > 2147483647L) {
            return Integer.MAX_VALUE;
        }
        return (int) j2;
    }

    public String ageDisplayAt(long j) {
        int iCurrentAgeMinutes = currentAgeMinutes(j);
        if (iCurrentAgeMinutes < 0) {
            String str = this.ageText;
            return (str == null || str.isEmpty()) ? "الوقت غير مذكور" : this.ageText;
        }
        if (iCurrentAgeMinutes == 0) {
            return "الآن";
        }
        if (iCurrentAgeMinutes == 1) {
            return "قبل دقيقة";
        }
        if (iCurrentAgeMinutes == 2) {
            return "قبل دقيقتين";
        }
        if (iCurrentAgeMinutes < 60) {
            return "قبل " + iCurrentAgeMinutes + " دقيقة";
        }
        int i = iCurrentAgeMinutes / 60;
        return i == 1 ? "قبل ساعة" : i == 2 ? "قبل ساعتين" : "قبل " + i + " ساعة";
    }

    public String ageDisplay() {
        return ageDisplayAt(System.currentTimeMillis());
    }

    public String descriptionText() {
        String str = this.description;
        return (str == null || str.trim().isEmpty()) ? "الوصف غير مذكور" : this.description.trim();
    }

    public String notificationBody() {
        return this.title + "\n" + priceText() + " • " + cityText() + " • " + ageDisplay();
    }

    public String notificationLine() {
        return this.title + " — " + priceText();
    }
}
