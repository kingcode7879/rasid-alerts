package com.ali.rasidalerts;

import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/* loaded from: classes.dex */
public class CheckScheduler {
    private boolean executePendingOrRunning;
    private ScheduledExecutorService executor;
    private boolean periodicActive;
    private boolean periodicPending;
    private ScheduledFuture<?> periodicTask;
    private long runningSince;
    private Thread runningThread;

    private ScheduledExecutorService ensureExecutorLocked() {
        ScheduledExecutorService scheduledExecutorService = this.executor;
        if (scheduledExecutorService == null || scheduledExecutorService.isShutdown()) {
            this.executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() { // from class: com.ali.rasidalerts.CheckScheduler.1
                @Override // java.util.concurrent.ThreadFactory
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "rasid-check");
                    thread.setDaemon(true);
                    return thread;
                }
            });
        }
        return this.executor;
    }

    public synchronized void startPeriodic(Runnable runnable, long j, long j2, TimeUnit timeUnit) {
        ScheduledExecutorService scheduledExecutorServiceEnsureExecutorLocked = ensureExecutorLocked();
        ScheduledFuture<?> scheduledFuture = this.periodicTask;
        if (scheduledFuture != null) {
            scheduledFuture.cancel(false);
            this.periodicTask = null;
        }
        this.periodicPending = j <= 0 && (this.runningThread != null || this.executePendingOrRunning);
        this.periodicActive = true;
        this.periodicTask = scheduledExecutorServiceEnsureExecutorLocked.scheduleWithFixedDelay(wrap(runnable, false), Math.max(0L, j), j2, timeUnit);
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

    private Runnable wrap(final Runnable runnable, final boolean z) {
        return new Runnable() { // from class: com.ali.rasidalerts.CheckScheduler.2
            @Override // java.lang.Runnable
            public void run() {
                synchronized (CheckScheduler.this) {
                    CheckScheduler.this.runningThread = Thread.currentThread();
                    CheckScheduler.this.runningSince = System.currentTimeMillis();
                    if (!z) {
                        CheckScheduler.this.periodicPending = false;
                    }
                }
                Thread.interrupted();
                try {
                    runnable.run();
                    synchronized (CheckScheduler.this) {
                        if (CheckScheduler.this.runningThread == Thread.currentThread()) {
                            CheckScheduler.this.runningThread = null;
                            CheckScheduler.this.runningSince = 0L;
                        }
                        if (z) {
                            CheckScheduler.this.executePendingOrRunning = false;
                        }
                    }
                } catch (Throwable th) {
                    synchronized (CheckScheduler.this) {
                        if (CheckScheduler.this.runningThread == Thread.currentThread()) {
                            CheckScheduler.this.runningThread = null;
                            CheckScheduler.this.runningSince = 0L;
                        }
                        if (z) {
                            CheckScheduler.this.executePendingOrRunning = false;
                        }
                        throw th;
                    }
                }
            }
        };
    }

    public synchronized boolean interruptIfStuck(long j) {
        Thread thread = this.runningThread;
        if (thread != null) {
            long j2 = this.runningSince;
            if (j2 > 0 && j - j2 > 100000) {
                thread.interrupt();
                return true;
            }
        }
        return false;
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

    /* JADX WARN: Removed duplicated region for block: B:8:0x000d  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    // [تعليق مضاف في الاسترجاع] الدوال الثلاث التالية أعيدت من تفريغ dex
    // بعد فشل تفكيك jadx لها؛ منطقها مطابق للأصلي.
    public synchronized boolean isRunning() {
        return this.executor != null && !this.executor.isShutdown();
    }

    /* JADX WARN: Removed duplicated region for block: B:10:0x0011  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public synchronized boolean isPeriodicActive() {
        return this.periodicActive && this.periodicTask != null && !this.periodicTask.isCancelled();
    }

    /* JADX WARN: Removed duplicated region for block: B:11:0x0010  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public synchronized boolean isBusy() {
        return this.runningThread != null || this.executePendingOrRunning || this.periodicPending;
    }

    public synchronized long runningSince() {
        return this.runningSince;
    }

    public synchronized void shutdownNow() {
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
