package com.ali.rasidalerts;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import com.ali.rasidalerts.MonitorEngine;
import java.util.concurrent.TimeUnit;

/* loaded from: classes.dex */
public class MonitorService extends Service {
    public static final String ACTION_ALARM = "com.ali.rasidalerts.ALARM_CHECK";
    public static final String ACTION_CHECK_NOW = "com.ali.rasidalerts.CHECK_NOW";
    public static final String ACTION_RESCHEDULE = "com.ali.rasidalerts.RESCHEDULE_MONITOR";
    public static final String ACTION_START = "com.ali.rasidalerts.START_MONITOR";
    public static final String ACTION_STOP = "com.ali.rasidalerts.STOP_MONITOR";
    public static final int FOREGROUND_ID = 1001;
    private MonitorEngine engine;
    private final CheckScheduler scheduler = new CheckScheduler();
    private final Runnable checkTask = new Runnable() { // from class: com.ali.rasidalerts.MonitorService.1
        @Override // java.lang.Runnable
        public void run() {
            MonitorService.this.doCheck();
        }
    };
    private volatile long cooldownNotifiedUntil = 0;
    /**
     * يزيد عند كل إيقاف صريح. فحص بدأ قبل الإيقاف يحمل الجيل القديم،
     * فتُتجاهل نتيجته كاملة (بما فيها blocked) ولا تُحيي الرصد ولا
     * تُجدوِل منبّهًا ولا تمس جلسة بدأت بعد الإيقاف.
     */
    private volatile long sessionGeneration = 0;
    /** يجعل فحص الجلسة وتطبيق النتيجة ذريًا أمام إيقاف صريح متزامن. */
    private final Object sessionLock = new Object();

    public static void start(Context context) {
        Intent intent = new Intent(context, (Class<?>) MonitorService.class);
        intent.setAction(ACTION_START);
        context.startForegroundService(intent);
    }

    public static void stop(Context context) {
        Intent intent = new Intent(context, (Class<?>) MonitorService.class);
        intent.setAction(ACTION_STOP);
        context.startService(intent);
    }

    public static void reschedule(Context context) {
        Intent intent = new Intent(context, (Class<?>) MonitorService.class);
        intent.setAction(ACTION_RESCHEDULE);
        context.startForegroundService(intent);
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        MonitorEngine monitorEngine = new MonitorEngine(this);
        this.engine = monitorEngine;
        monitorEngine.ensureChannels();
    }

    /**
     * بوابة النيات: ACTION_START الصريح وحده يُفعِّل الرصد (زر التشغيل،
     * وBootReceiver بعد تحققه من أن الرصد كان مفعّلًا). بقية النيات
     * المشروعة (ALARM/CHECK_NOW/RESCHEDULE وإعادة التشغيل اللاصقة بنية
     * null) تستأنف فقط إن كان الرصد مفعّلًا أصلًا؛ فإن وصلت بعد إيقاف
     * صريح فالإيقاف يفوز ولا تُحييه. أي action مجهول/فارغ يُتجاهل فلا
     * يُفعِّل ولا يبدأ فحصًا.
     */
    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            synchronized (this.sessionLock) {
                this.sessionGeneration++;
                this.engine.setMonitoring(false);
            }
            AlarmReceiver.cancel(this);
            this.scheduler.shutdownNow();
            stopForeground(true);
            // برقم البدء: إن كانت نية تشغيل أحدث في الطابور فهي التي تفوز.
            stopSelf(i2);
            return START_NOT_STICKY;
        }
        boolean explicitStart = ACTION_START.equals(action);
        boolean stickyRestart = intent == null;
        boolean knownAction = explicitStart || stickyRestart
                || ACTION_CHECK_NOW.equals(action)
                || ACTION_RESCHEDULE.equals(action)
                || ACTION_ALARM.equals(action);
        if (!knownAction) {
            if (this.engine.isMonitoring() && this.scheduler.isPeriodicActive()) {
                // خدمة عاملة أصلًا: تجاهل النية الغريبة دون كسر الرصد.
                return START_STICKY;
            }
            stopWithoutEnabling(i2);
            return START_NOT_STICKY;
        }
        if (explicitStart) {
            this.engine.setMonitoring(true);
        } else if (!this.engine.isMonitoring()) {
            // منبّه/فحص/إعادة جدولة/إحياء لاصق وصل بعد إيقاف صريح.
            stopWithoutEnabling(i2);
            return START_NOT_STICKY;
        }
        long j;
        long jCurrentTimeMillis = System.currentTimeMillis();
        this.engine.prefs().edit().putLong(MonitorEngine.KEY_LAST_SERVICE_START, jCurrentTimeMillis).apply();
        long jBlockedUntil = this.engine.blockedUntil();
        if (ACTION_CHECK_NOW.equals(action)) {
            startForegroundWith(buildStatusNotification(jBlockedUntil > jCurrentTimeMillis ? cooldownStatus(jBlockedUntil) : "يبدأ الفحص الآن…"));
            if (this.scheduler.restartPeriodicIfStuck(this.checkTask, this.engine.intervalMinutes(), TimeUnit.MINUTES, jCurrentTimeMillis)) {
                // «فحص الآن» ينقذ الرصد بنفسه: خيط عالق استُبدل وبدأ فحص جديد فورًا.
                MonitorEngine.interruptIfStuck(jCurrentTimeMillis);
                AlarmReceiver.schedule(this);
                return START_STICKY;
            }
            this.scheduler.interruptIfStuck(jCurrentTimeMillis);
            MonitorEngine.interruptIfStuck(jCurrentTimeMillis);
            if (this.scheduler.isRunning()) {
                this.scheduler.execute(this.checkTask);
            } else {
                this.scheduler.startPeriodic(this.checkTask, 0L, this.engine.intervalMinutes(), TimeUnit.MINUTES);
            }
            AlarmReceiver.schedule(this);
            return START_STICKY;
        }
        if (ACTION_RESCHEDULE.equals(action)) {
            int iIntervalMinutes = this.engine.intervalMinutes();
            long jInitialDelayMs = CheckHealth.initialDelayMs(this.engine.prefs().getLong(MonitorEngine.KEY_LAST_CHECK, 0L), iIntervalMinutes, jCurrentTimeMillis);
            if (jBlockedUntil <= jCurrentTimeMillis) {
                startForegroundWith(buildStatusNotification(jInitialDelayMs > 0 ? "طُبّق معدل الفحص الجديد، الفحص التالي بعد " + Math.max(1L, (59999 + jInitialDelayMs) / 60000) + " دقيقة تقريبًا." : "يبدأ الفحص الآن…"));
                j = jInitialDelayMs;
            } else {
                long jMax = Math.max(jInitialDelayMs, (jBlockedUntil - jCurrentTimeMillis) + 1000);
                startForegroundWith(buildStatusNotification(cooldownStatus(jBlockedUntil)));
                j = jMax;
            }
            this.scheduler.startPeriodic(this.checkTask, j, iIntervalMinutes * 60000, TimeUnit.MILLISECONDS);
            AlarmReceiver.schedule(this);
            return START_STICKY;
        }
        if (explicitStart || stickyRestart) {
            if (jBlockedUntil <= jCurrentTimeMillis) {
                startForegroundWith(buildStatusNotification("يبدأ الفحص الآن…"));
                this.scheduler.startPeriodic(this.checkTask, 0L, this.engine.intervalMinutes(), TimeUnit.MINUTES);
                AlarmReceiver.schedule(this);
                return START_STICKY;
            }
            this.scheduler.stopPeriodic();
            startForegroundWith(buildStatusNotification(cooldownStatus(jBlockedUntil)));
            AlarmReceiver.scheduleIn(this, (jBlockedUntil - jCurrentTimeMillis) + 1000);
            return START_STICKY;
        }
        // ACTION_ALARM: watchdog الإحياء.
        if (jBlockedUntil > jCurrentTimeMillis) {
            this.scheduler.stopPeriodic();
            startForegroundWith(buildStatusNotification(cooldownStatus(jBlockedUntil)));
            AlarmReceiver.scheduleIn(this, (jBlockedUntil - jCurrentTimeMillis) + 1000);
            return START_STICKY;
        }
        long j2 = this.engine.prefs().getLong(MonitorEngine.KEY_LAST_SUCCESS, this.engine.prefs().getLong(MonitorEngine.KEY_LAST_CHECK, 0L));
        startForegroundWith(buildStatusNotification("يبدأ الفحص الآن…"));
        if (this.scheduler.restartPeriodicIfStuck(this.checkTask, this.engine.intervalMinutes(), TimeUnit.MINUTES, jCurrentTimeMillis)) {
            // خيط عالق فوق العتبة: قوطع واستُبدل منفّذه وبدأ فحص جديد فورًا.
            MonitorEngine.interruptIfStuck(jCurrentTimeMillis);
            AlarmReceiver.schedule(this);
        } else if (this.scheduler.isBusy() && this.scheduler.isPeriodicActive()) {
            // فحص طبيعي جارٍ ضمن العتبة: لا مقاطعة ولا فحص مكرر في الطابور.
            AlarmReceiver.schedule(this);
        } else if (this.scheduler.isPeriodicActive() && j2 > 0 && jCurrentTimeMillis - j2 < 60000) {
            AlarmReceiver.schedule(this);
        } else {
            this.scheduler.startPeriodic(this.checkTask, 0L, this.engine.intervalMinutes(), TimeUnit.MINUTES);
            AlarmReceiver.schedule(this);
        }
        return START_STICKY;
    }

    /**
     * إيقاف ذاتي دون تفعيل الرصد ودون لمس المنبّه. الظهور الوجيز في
     * المقدمة وفاء بالتزام startForegroundService إن بدئت الخدمة به،
     * حتى لا ينهار التطبيق بخطأ عدم بدء المقدمة في الوقت المحدد.
     */
    private void stopWithoutEnabling(int startId) {
        startForegroundWith(buildStatusNotification(
                this.engine.isMonitoring() ? "الرصد مفعّل" : "الرصد متوقف"));
        stopForeground(true);
        stopSelf(startId);
    }

    private boolean isCurrentSession(long generation) {
        return generation == this.sessionGeneration && this.engine.isMonitoring();
    }

    private String cooldownStatus(long j) {
        return "تهدئة مؤقتة: حراج طلب تحققًا/حدّ طلبات. الرصد مفعّل وسيعود تلقائيًا الساعة " + MonitorEngine.formatTime12(j) + " دون أي محاولة قبلها.";
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void doCheck() {
        long generation = this.sessionGeneration;
        if (!isCurrentSession(generation)) {
            return;
        }
        try {
            VaultStore.cleanupExpired(getFilesDir(), System.currentTimeMillis());
        } catch (Exception e) {
        }
        PowerManager.WakeLock wakeLock = null;
        try {
            PowerManager powerManager = (PowerManager) getSystemService("power");
            if (powerManager != null) {
                wakeLock = powerManager.newWakeLock(1, "RasidAlerts:check");
                wakeLock.setReferenceCounted(false);
                wakeLock.acquire(120000L);
            }
            MonitorEngine.Result resultCheckNow = this.engine.checkNow();
            applyResult(resultCheckNow, generation);
        } catch (Throwable e2) {
            // Error أيضًا: يُسجَّل ويُجدوَل الإحياء بدل قتل الدورية بصمت،
            // والمجدول نفسه شبكة أمان أخيرة إن فشل هذا المسار.
            applyFailure(e2, generation);
        } finally {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        }
    }


    /**
     * تطبيق نتيجة الفحص تحت sessionLock: إما يسبق الإيقاف الصريح فيُلغيه
     * الإيقاف بعده كاملًا (إلغاء منبّه + إيقاف مجدول)، أو يليه فيرى جيلًا
     * قديمًا ويُتجاهل كاملًا بما فيه blocked.
     */
    private void applyResult(MonitorEngine.Result resultCheckNow, long generation) {
        synchronized (this.sessionLock) {
            if (!isCurrentSession(generation)) {
                return;
            }
            if (Thread.currentThread().isInterrupted()) {
                AlarmReceiver.schedule(this);
                return;
            }
            if (resultCheckNow.skippedBusy) {
                updateStatus("فحص سابق ما زال جاريًا، سيُعاد الفحص تلقائيًا.");
                AlarmReceiver.schedule(this);
                return;
            }
            if (!resultCheckNow.blocked) {
                this.cooldownNotifiedUntil = 0L;
                String str2 = "آخر فحص " + MonitorEngine.formatTime12(System.currentTimeMillis()) + " • جديد: " + resultCheckNow.newListings.size() + " • مطابق: " + resultCheckNow.matched;
                if (!resultCheckNow.error.isEmpty()) {
                    str2 = str2 + "\n" + resultCheckNow.error;
                }
                updateStatus(str2);
                AlarmReceiver.schedule(this);
                return;
            }
            long jBlockedUntil = resultCheckNow.cooldownUntil > 0 ? resultCheckNow.cooldownUntil : this.engine.blockedUntil();
            // لا setMonitoring(true) هنا: الرصد مفعّل أصلًا في جلسة حالية،
            // وإعادة التفعيل كانت تُلغي إيقافًا صريحًا حدث أثناء الفحص.
            this.scheduler.stopPeriodic();
            String strCooldownStatus = cooldownStatus(jBlockedUntil);
            updateStatus(strCooldownStatus);
            AlarmReceiver.scheduleIn(this, Math.max(1000L, (jBlockedUntil - System.currentTimeMillis()) + 1000));
            if (jBlockedUntil != this.cooldownNotifiedUntil) {
                this.cooldownNotifiedUntil = jBlockedUntil;
                this.engine.notifyStopped(strCooldownStatus);
            }
        }
    }

    private void applyFailure(Throwable e2, long generation) {
        synchronized (this.sessionLock) {
            if (!isCurrentSession(generation)) {
                return;
            }
            if (!Thread.currentThread().isInterrupted() && !MonitorEngine.isInterruption(e2)) {
                String str = "تعذّر إكمال الفحص: " + ((e2.getMessage() == null || e2.getMessage().isEmpty()) ? e2.getClass().getSimpleName() : e2.getMessage());
                this.engine.prefs().edit().putString(MonitorEngine.KEY_LAST_ERROR, str).commit();
                updateStatus(str);
                AlarmReceiver.schedule(this);
            } else {
                AlarmReceiver.schedule(this);
            }
        }
    }

    private void updateStatus(String str) {
        NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
        if (notificationManager != null) {
            notificationManager.notify(FOREGROUND_ID, buildStatusNotification(str));
        }
    }

    private Notification buildStatusNotification(String str) {
        Intent intent = new Intent(this, (Class<?>) MainActivity.class);
        intent.setFlags(335544320);
        PendingIntent activity = PendingIntent.getActivity(this, 10, intent, 201326592);
        Intent intent2 = new Intent(this, (Class<?>) MonitorService.class);
        intent2.setAction(ACTION_STOP);
        return new Notification.Builder(this, MonitorEngine.CHANNEL_MONITOR).setSmallIcon(R.drawable.ic_stat_bell).setContentTitle("الرصد شغال — راصد الإعلانات • " + AppVersion.label(this)).setContentText(str).setStyle(new Notification.BigTextStyle().bigText(str)).setContentIntent(activity).setOngoing(true).setOnlyAlertOnce(true).setVisibility(0).setPublicVersion(new Notification.Builder(this, MonitorEngine.CHANNEL_MONITOR).setSmallIcon(R.drawable.ic_stat_bell).setContentTitle("راصد الإعلانات").setContentText("الرصد مفعّل").setContentIntent(activity).build()).addAction(new Notification.Action.Builder(null, "إيقاف الرصد", PendingIntent.getService(this, 11, intent2, 201326592)).build()).build();
    }

    private void startForegroundWith(Notification notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(FOREGROUND_ID, notification, 1073741824);
        } else {
            startForeground(FOREGROUND_ID, notification);
        }
    }

    @Override // android.app.Service
    public void onTaskRemoved(Intent intent) {
        MonitorEngine monitorEngine = this.engine;
        if (monitorEngine != null && monitorEngine.isMonitoring()) {
            AlarmReceiver.scheduleIn(this, 5000L);
        }
        super.onTaskRemoved(intent);
    }

    @Override // android.app.Service
    public void onDestroy() {
        MonitorEngine monitorEngine = this.engine;
        boolean z = monitorEngine != null && monitorEngine.isMonitoring();
        this.scheduler.shutdownNow();
        if (z) {
            AlarmReceiver.scheduleIn(this, 5000L);
        }
        super.onDestroy();
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }
}
