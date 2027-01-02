package com.ali.rasidalerts;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/* loaded from: classes.dex */
public class AlarmReceiver extends BroadcastReceiver {
    public static final String ACTION_WATCHDOG = "com.ali.rasidalerts.WATCHDOG";
    private static final long COOLDOWN_BUFFER_MS = 1000;
    private static final int REQUEST_CODE = 4242;

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        // لا إحياء إلا بنية watchdog الصريحة؛ أي action آخر/مجهول يُتجاهل
        // تمامًا فلا يُفعَّل الرصد ولا يُجدوَل منبّه بغير قصد.
        if (intent == null || !ACTION_WATCHDOG.equals(intent.getAction())) {
            return;
        }
        SharedPreferences sharedPreferences = context.getSharedPreferences(MonitorEngine.PREFS, 0);
        sharedPreferences.edit().putLong(MonitorEngine.KEY_LAST_WATCHDOG, System.currentTimeMillis()).apply();
        if (sharedPreferences.getBoolean(MonitorEngine.KEY_MONITORING, false)) {
            long j = sharedPreferences.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L);
            long jCurrentTimeMillis = System.currentTimeMillis();
            if (j > jCurrentTimeMillis) {
                scheduleIn(context, (j - jCurrentTimeMillis) + COOLDOWN_BUFFER_MS);
                return;
            }
            schedule(context);
            try {
                Intent intent2 = new Intent(context, (Class<?>) MonitorService.class);
                intent2.setAction(MonitorService.ACTION_ALARM);
                context.startForegroundService(intent2);
            } catch (Exception e) {
                recordError(sharedPreferences, "تعذّرت إعادة إحياء الرصد تلقائيًا، افتح التطبيق وتأكد من استثناء البطارية والتشغيل التلقائي.");
            }
        }
    }

    public static boolean canScheduleExact(Context context) {
        if (Build.VERSION.SDK_INT < 31) {
            return true;
        }
        AlarmManager alarmManager = (AlarmManager) context.getSystemService("alarm");
        return alarmManager != null && alarmManager.canScheduleExactAlarms();
    }

    public static boolean schedule(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(MonitorEngine.PREFS, 0);
        if (!sharedPreferences.getBoolean(MonitorEngine.KEY_MONITORING, false)) {
            return false;
        }
        long j = sharedPreferences.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L);
        long jCurrentTimeMillis = System.currentTimeMillis();
        if (j > jCurrentTimeMillis) {
            return scheduleIn(context, (j - jCurrentTimeMillis) + COOLDOWN_BUFFER_MS);
        }
        return scheduleIn(context, CheckHealth.watchdogDelayMs(sharedPreferences.getInt(MonitorEngine.KEY_INTERVAL, 5)));
    }

    public static boolean scheduleIn(Context context, long j) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(MonitorEngine.PREFS, 0);
        if (!sharedPreferences.getBoolean(MonitorEngine.KEY_MONITORING, false)) {
            return false;
        }
        AlarmManager alarmManager = (AlarmManager) context.getSystemService("alarm");
        if (alarmManager == null) {
            recordError(sharedPreferences, "تعذّرت جدولة منبّه إحياء الرصد: خدمة المنبّهات غير متاحة.");
            return false;
        }
        long jCurrentTimeMillis = System.currentTimeMillis();
        long jMax = Math.max(COOLDOWN_BUFFER_MS, j) + jCurrentTimeMillis;
        long j2 = sharedPreferences.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L);
        if (j2 > jCurrentTimeMillis) {
            jMax = Math.max(jMax, j2 + COOLDOWN_BUFFER_MS);
        }
        PendingIntent pendingIntent = pendingIntent(context);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(0, jMax, pendingIntent);
            } else {
                alarmManager.setExactAndAllowWhileIdle(0, jMax, pendingIntent);
            }
            return true;
        } catch (Exception e) {
            try {
                alarmManager.setAndAllowWhileIdle(0, jMax, pendingIntent);
                return true;
            } catch (Exception e2) {
                recordError(sharedPreferences, "تعذّرت جدولة منبّه إحياء الرصد، افتح التطبيق وتأكد من إذن المنبّهات الدقيقة واستثناء البطارية.");
                return false;
            }
        }
    }

    public static void cancel(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService("alarm");
        if (alarmManager != null) {
            try {
                alarmManager.cancel(pendingIntent(context));
            } catch (Exception e) {
                recordError(context.getSharedPreferences(MonitorEngine.PREFS, 0), "تعذّر إلغاء منبّه إحياء الرصد.");
            }
        }
    }

    private static void recordError(SharedPreferences sharedPreferences, String str) {
        sharedPreferences.edit().putString(MonitorEngine.KEY_LAST_ERROR, str).commit();
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, (Class<?>) AlarmReceiver.class);
        intent.setAction(ACTION_WATCHDOG);
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, 201326592);
    }
}
