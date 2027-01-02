package com.ali.rasidalerts;

import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * مجدول الفحص الدوري: منفّذ واحد بخيط واحد، بلا أي اعتماد على أندرويد
 * فيبقى قابلًا لاختبار JVM مباشرة.
 *
 * <p>ضمانات batch1:
 * <ul>
 *   <li>أي {@link Throwable} (بما فيه {@link Error}) من مهمة الفحص يُسجَّل
 *       في {@link #lastFailure()} ولا يُعاد رميه؛ إعادة الرمي مع
 *       {@code scheduleWithFixedDelay} تلغي كل التشغيلات التالية بصمت.</li>
 *   <li>{@link #isPeriodicActive()} يفحص {@code isDone()} أيضًا، فلا يدّعي
 *       نشاط دورية ماتت فعلًا.</li>
 *   <li>الخيط العالق فوق العتبة يمكن مقاطعته واستبدال منفّذه كله عبر
 *       {@link #restartPeriodicIfStuck} دون انتظار موته، ودون أن تلمس
 *       نهايته المتأخرة حالة المنفّذ الجديد (عزل بـ epoch).</li>
 * </ul>
 */
public class CheckScheduler {
    /** فوق ميزانية الفحص الكلية (90 ثانية) بهامش؛ ما دونها فحص طبيعي لا يُقاطع. */
    public static final long STUCK_THRESHOLD_MS = 100000L;

    private final long stuckThresholdMs;
    private boolean executePendingOrRunning;
    private ScheduledExecutorService executor;
    /** يزيد عند إيقاف المنفّذ أو استبداله؛ مهام epoch قديم لا تلمس الحالة الجديدة. */
    private long epoch;
    private volatile Throwable lastFailure;
    private volatile long failureCount;
    private boolean periodicActive;
    private boolean periodicPending;
    private ScheduledFuture<?> periodicTask;
    private long runningSince;
    private Thread runningThread;

    public CheckScheduler() {
        this(STUCK_THRESHOLD_MS);
    }

    /** للاختبارات: عتبة علوق قصيرة بدل انتظار 100 ثانية حقيقية. */
    CheckScheduler(long stuckThresholdMs) {
        this.stuckThresholdMs = stuckThresholdMs > 0 ? stuckThresholdMs : STUCK_THRESHOLD_MS;
    }

    private ScheduledExecutorService ensureExecutorLocked() {
        ScheduledExecutorService scheduledExecutorService = this.executor;
        if (scheduledExecutorService == null || scheduledExecutorService.isShutdown()) {
            this.executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "rasid-check");
                    thread.setDaemon(true);
                    return thread;
                }
            });
        }
        return this.executor;
    }

    public synchronized void startPeriodic(Runnable runnable, long initialDelay, long period, TimeUnit timeUnit) {
        // إعادة الجدولة (فتح التطبيق/تغيير المعدل/بدء صريح) يجب أن تنقذ
        // الرصد أيضًا: إن كان الفحص الجاري عالقًا فوق العتبة، لا نضع
        // الدورية الجديدة في طابور نفس المنفّذ أحادي الخيط خلفه للأبد،
        // بل نستبدل المنفّذ كما يفعل watchdog تمامًا.
        if (isStuckLocked(System.currentTimeMillis())) {
            replaceExecutorLocked();
        }
        ScheduledExecutorService scheduledExecutorServiceEnsureExecutorLocked = ensureExecutorLocked();
        ScheduledFuture<?> scheduledFuture = this.periodicTask;
        if (scheduledFuture != null) {
            scheduledFuture.cancel(false);
            this.periodicTask = null;
        }
        this.periodicPending = initialDelay <= 0 && (this.runningThread != null || this.executePendingOrRunning);
        this.periodicActive = true;
        this.periodicTask = scheduledExecutorServiceEnsureExecutorLocked.scheduleWithFixedDelay(
                wrap(runnable, false), Math.max(0L, initialDelay), period, timeUnit);
    }

    public synchronized boolean execute(Runnable runnable) {
        ScheduledExecutorService scheduledExecutorService = this.executor;
        if (scheduledExecutorService != null && !scheduledExecutorService.isShutdown()) {
            if (this.runningThread == null && !this.executePendingOrRunning && !this.periodicPending) {
                this.executePendingOrRunning = true;
                try {
                    this.executor.execute(wrap(runnable, true));
                    return true;
                } catch (RejectedExecutionException e) {
                    this.executePendingOrRunning = false;
                    return false;
                }
            }
            return false;
        }
        return false;
    }

    private Runnable wrap(final Runnable runnable, final boolean executeTask) {
        final long taskEpoch = this.epoch;
        return new Runnable() {
            @Override
            public void run() {
                synchronized (CheckScheduler.this) {
                    if (taskEpoch != CheckScheduler.this.epoch) {
                        // مهمة من منفّذ أُوقف/استُبدل: لا تشغيل ولا لمس للحالة.
                        return;
                    }
                    CheckScheduler.this.runningThread = Thread.currentThread();
                    CheckScheduler.this.runningSince = System.currentTimeMillis();
                    if (!executeTask) {
                        CheckScheduler.this.periodicPending = false;
                    }
                }
                Thread.interrupted();
                try {
                    runnable.run();
                } catch (Throwable th) {
                    // لا إعادة رمي أبدًا: مع scheduleWithFixedDelay أي Throwable
                    // يلغي الدورية كلها بصمت. يُسجَّل الفشل ويستمر الجدول.
                    synchronized (CheckScheduler.this) {
                        if (taskEpoch == CheckScheduler.this.epoch) {
                            CheckScheduler.this.lastFailure = th;
                            CheckScheduler.this.failureCount++;
                        }
                    }
                } finally {
                    synchronized (CheckScheduler.this) {
                        if (taskEpoch == CheckScheduler.this.epoch) {
                            if (CheckScheduler.this.runningThread == Thread.currentThread()) {
                                CheckScheduler.this.runningThread = null;
                                CheckScheduler.this.runningSince = 0L;
                            }
                            if (executeTask) {
                                CheckScheduler.this.executePendingOrRunning = false;
                            }
                        }
                    }
                }
            }
        };
    }

    public synchronized boolean interruptIfStuck(long now) {
        Thread thread = this.runningThread;
        if (thread != null) {
            long since = this.runningSince;
            if (since > 0 && now - since > this.stuckThresholdMs) {
                thread.interrupt();
                return true;
            }
        }
        return false;
    }

    /**
     * للـ watchdog: إن كان الفحص الجاري عالقًا فوق العتبة، قاطعه واستبدل
     * المنفّذ كله وابدأ الدورية فورًا على خيط جديد دون انتظار موت العالق
     * (قد يتجاهل المقاطعة داخل شبكة/قفل). الخيط القديم daemon يتيم: لا
     * يلمس حالة الجديد بفضل epoch، ويموت متى عاد من علوقه. الاستبدال لا
     * يحدث إلا فوق العتبة، فالفحص الطبيعي لا يُكسر ولا يتكرر المنفّذون
     * إلا بمعدل نداءات watchdog نفسها.
     *
     * @return true إن استُبدل الخيط العالق وبُدئت دورية جديدة
     */
    private boolean isStuckLocked(long now) {
        return this.runningThread != null && this.runningSince > 0
                && now - this.runningSince > this.stuckThresholdMs;
    }

    /** مقاطعة العالق واستبدال المنفّذ كله؛ نهاية اليتيم لا تلمس الجديد (epoch). */
    private void replaceExecutorLocked() {
        Thread thread = this.runningThread;
        if (thread != null) {
            thread.interrupt();
        }
        this.epoch++;
        ScheduledFuture<?> scheduledFuture = this.periodicTask;
        if (scheduledFuture != null) {
            scheduledFuture.cancel(false);
            this.periodicTask = null;
        }
        ScheduledExecutorService oldExecutor = this.executor;
        this.executor = null;
        if (oldExecutor != null) {
            oldExecutor.shutdownNow();
        }
        this.runningThread = null;
        this.runningSince = 0L;
        this.executePendingOrRunning = false;
    }

    public synchronized boolean restartPeriodicIfStuck(Runnable runnable, long period, TimeUnit timeUnit, long now) {
        if (!isStuckLocked(now)) {
            return false;
        }
        replaceExecutorLocked();
        ScheduledExecutorService newExecutor = ensureExecutorLocked();
        this.periodicPending = true;
        this.periodicActive = true;
        this.periodicTask = newExecutor.scheduleWithFixedDelay(wrap(runnable, false), 0L, period, timeUnit);
        return true;
    }

    public synchronized void stopPeriodic() {
        ScheduledFuture<?> scheduledFuture = this.periodicTask;
        if (scheduledFuture != null) {
            scheduledFuture.cancel(false);
            this.periodicTask = null;
        }
        this.periodicActive = false;
        this.periodicPending = false;
    }

    public synchronized boolean isRunning() {
        return this.executor != null && !this.executor.isShutdown();
    }

    public synchronized boolean isPeriodicActive() {
        ScheduledFuture<?> task = this.periodicTask;
        return this.periodicActive && task != null && !task.isCancelled() && !task.isDone();
    }

    public synchronized boolean isBusy() {
        return this.runningThread != null || this.executePendingOrRunning || this.periodicPending;
    }

    public synchronized long runningSince() {
        return this.runningSince;
    }

    /** آخر Throwable ابتلعه المجدول حمايةً للدورية، أو null إن لم يحدث. */
    public Throwable lastFailure() {
        return this.lastFailure;
    }

    public long failureCount() {
        return this.failureCount;
    }

    public synchronized void shutdownNow() {
        this.epoch++;
        ScheduledFuture<?> scheduledFuture = this.periodicTask;
        if (scheduledFuture != null) {
            scheduledFuture.cancel(false);
            this.periodicTask = null;
        }
        this.periodicActive = false;
        this.periodicPending = false;
        this.executePendingOrRunning = false;
        this.runningThread = null;
        this.runningSince = 0L;
        ScheduledExecutorService scheduledExecutorService = this.executor;
        if (scheduledExecutorService != null) {
            scheduledExecutorService.shutdownNow();
            this.executor = null;
        }
    }
}
