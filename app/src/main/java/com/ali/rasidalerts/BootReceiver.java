package com.ali.rasidalerts;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/* loaded from: classes.dex */
public class BootReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        if (!"android.intent.action.BOOT_COMPLETED".equals(action) && !"android.intent.action.MY_PACKAGE_REPLACED".equals(action)) {
            return;
        }
        SharedPreferences sharedPreferences = context.getSharedPreferences(MonitorEngine.PREFS, 0);
        if (sharedPreferences.getBoolean(MonitorEngine.KEY_MONITORING, false)) {
            try {
                AlarmReceiver.schedule(context);
                MonitorService.start(context);
            } catch (Exception e) {
                sharedPreferences.edit().putString(MonitorEngine.KEY_LAST_ERROR, "تعذّرت إعادة تشغيل الرصد بعد الإقلاع/التحديث، افتح التطبيق وشغّله يدويًا.").commit();
            }
        }
    }
}
