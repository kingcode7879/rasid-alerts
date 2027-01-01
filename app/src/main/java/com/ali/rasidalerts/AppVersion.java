package com.ali.rasidalerts;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

/* loaded from: classes.dex */
public final class AppVersion {
    private AppVersion() {
    }

    public static String versionName(Context context) {
        try {
            PackageInfo packageInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (packageInfo != null && packageInfo.versionName != null && !packageInfo.versionName.trim().isEmpty()) {
                return packageInfo.versionName.trim();
            }
            return "";
        } catch (Exception e) {
            return "";
        }
    }

    public static String label(String str) {
        if (str == null || str.trim().isEmpty()) {
            return "الإصدار غير معروف";
        }
        return "الإصدار " + str.trim();
    }

    public static String label(Context context) {
        return label(versionName(context));
    }
}
