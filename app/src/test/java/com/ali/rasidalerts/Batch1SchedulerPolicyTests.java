package com.ali.rasidalerts;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * اختبارات batch1 على JVM: NotificationPolicy عند حدّ الساعتين، و
 * CheckScheduler (Error لا يقتل الدورية، استبدال الخيط العالق، عزل
 * epoch). كلها بلا أندرويد.
 *
 * التشغيل اليدوي (لا يعدّل run-tests.sh):
 * javac -encoding UTF-8 -d /tmp/batch1-test-classes \
 *   app/src/main/java/com/ali/rasidalerts/{Listing,ListingFilter,ListingParser,UrlPolicy,SellerMessage,EmptyListingsState,CheckHealth,RecentListings,VaultLogic,CodeGate,ListingActions,DuplicateGuard,NotificationPolicy,CheckScheduler}.java \
 *   app/src/test/java/com/ali/rasidalerts/Batch1SchedulerPolicyTests.java
 * java -cp /tmp/batch1-test-classes com.ali.rasidalerts.Batch1SchedulerPolicyTests
 */
public final class Batch1SchedulerPolicyTests {
    private static int passed;
    private static int failed;
    private static final long NOW = 1_700_000_000_000L;

    private Batch1SchedulerPolicyTests() {
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static Listing listing(int ageMinutes, long seenAt) {
        Listing listing = new Listing();
        listing.id = "x";
        listing.ageMinutes = ageMinutes;
        listing.seenAt = seenAt;
        return listing;
    }

    public static void main(String[] args) throws Exception {
        notificationPolicyTests();
        errorDoesNotKillPeriodic();
        executeErrorClearsPending();
        stuckThreadIsReplaced();
        normalCheckIsNotInterrupted();
        restartAfterShutdownWorks();
        startPeriodicReplacesStuck();
        System.out.println("Batch1SchedulerPolicyTests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ---------------- NotificationPolicy: حدّ الساعتين ----------------
    private static void notificationPolicyTests() {
        check("timeout age 119 is one minute",
                NotificationPolicy.timeoutMillis(listing(119, NOW), NOW) == 60000L);
        long at120 = NotificationPolicy.timeoutMillis(listing(120, NOW), NOW);
        check("timeout age 120 positive small", at120 > 0 && at120 <= 60000L);
        check("timeout age 120 equals boundary", at120 == NotificationPolicy.BOUNDARY_TIMEOUT_MS);
        check("timeout age 120 seen 30s ago shrinks",
                NotificationPolicy.timeoutMillis(listing(120, NOW - 30000L), NOW) == 30000L);
        check("timeout age 120 stale beyond boundary is zero",
                NotificationPolicy.timeoutMillis(listing(120, NOW - 61000L), NOW) == 0L);
        check("timeout age 121 expired is zero",
                NotificationPolicy.timeoutMillis(listing(121, NOW), NOW) == 0L);
        check("timeout age 0 is two hours",
                NotificationPolicy.timeoutMillis(listing(0, NOW), NOW) == 7200000L);
        check("timeout age 60 is one hour",
                NotificationPolicy.timeoutMillis(listing(60, NOW), NOW) == 3600000L);
        check("timeout unknown age zero",
                NotificationPolicy.timeoutMillis(listing(-1, NOW), NOW) == 0L);
        check("timeout null zero", NotificationPolicy.timeoutMillis(null, NOW) == 0L);
        check("timeout zero seenAt zero",
                NotificationPolicy.timeoutMillis(listing(60, 0L), NOW) == 0L);
    }

    // ---------------- CheckScheduler: Error لا يقتل الدورية ----------------
    private static void errorDoesNotKillPeriodic() throws Exception {
        CheckScheduler scheduler = new CheckScheduler();
        final AtomicInteger runs = new AtomicInteger();
        final CountDownLatch threeRuns = new CountDownLatch(3);
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
                int run = runs.incrementAndGet();
                threeRuns.countDown();
                if (run == 1) {
                    throw new AssertionError("boom");
                }
            }
        }, 0L, 30L, TimeUnit.MILLISECONDS);
        check("periodic continues after Error", threeRuns.await(5, TimeUnit.SECONDS));
        check("isPeriodicActive after Error", scheduler.isPeriodicActive());
        check("lastFailure recorded Error", scheduler.lastFailure() instanceof AssertionError);
        check("failureCount recorded", scheduler.failureCount() >= 1);
        scheduler.stopPeriodic();
        check("isPeriodicActive false after stopPeriodic", !scheduler.isPeriodicActive());
        scheduler.shutdownNow();
        check("isPeriodicActive false after shutdown", !scheduler.isPeriodicActive());
    }

    private static void executeErrorClearsPending() throws Exception {
        CheckScheduler scheduler = new CheckScheduler();
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
            }
        }, 10L, 10L, TimeUnit.SECONDS);
        check("execute accepted", scheduler.execute(new Runnable() {
            @Override
            public void run() {
                throw new OutOfMemoryError("simulated");
            }
        }));
        long deadline = System.currentTimeMillis() + 5000L;
        while (scheduler.failureCount() == 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(10L);
        }
        check("execute Error recorded", scheduler.lastFailure() instanceof OutOfMemoryError);
        final CountDownLatch ran = new CountDownLatch(1);
        // لو لم يُصفَّر executePendingOrRunning لرفض هذا التنفيذ للأبد.
        boolean accepted = false;
        while (System.currentTimeMillis() < deadline && !accepted) {
            accepted = scheduler.execute(new Runnable() {
                @Override
                public void run() {
                    ran.countDown();
                }
            });
            if (!accepted) {
                Thread.sleep(10L);
            }
        }
        check("execute after Error accepted and ran", accepted && ran.await(5, TimeUnit.SECONDS));
        scheduler.shutdownNow();
    }

    // ---------------- CheckScheduler: watchdog يستبدل العالق ----------------
    private static void stuckThreadIsReplaced() throws Exception {
        CheckScheduler scheduler = new CheckScheduler(80L);
        final AtomicBoolean releaseStuck = new AtomicBoolean(false);
        final AtomicInteger runs = new AtomicInteger();
        final CountDownLatch stuckStarted = new CountDownLatch(1);
        final CountDownLatch replacementRan = new CountDownLatch(1);
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
                if (runs.incrementAndGet() == 1) {
                    stuckStarted.countDown();
                    // علوق يتجاهل المقاطعة تمامًا كشبكة/قفل لا يستجيب.
                    while (!releaseStuck.get()) {
                        try {
                            Thread.sleep(20L);
                        } catch (InterruptedException ignored) {
                        }
                    }
                } else {
                    replacementRan.countDown();
                }
            }
        }, 0L, 10L, TimeUnit.SECONDS);
        check("stuck run started", stuckStarted.await(5, TimeUnit.SECONDS));
        check("not stuck before threshold",
                !scheduler.restartPeriodicIfStuck(new Runnable() {
                    @Override
                    public void run() {
                    }
                }, 10L, TimeUnit.SECONDS, System.currentTimeMillis()));
        Thread.sleep(150L);
        Runnable task = new Runnable() {
            @Override
            public void run() {
                runs.incrementAndGet();
                replacementRan.countDown();
            }
        };
        check("watchdog replaces stuck thread",
                scheduler.restartPeriodicIfStuck(task, 10L, TimeUnit.SECONDS, System.currentTimeMillis()));
        check("replacement check runs while old still stuck",
                replacementRan.await(5, TimeUnit.SECONDS) && !releaseStuck.get());
        check("periodic active on new executor", scheduler.isPeriodicActive());
        check("second watchdog call does not replace again",
                !scheduler.restartPeriodicIfStuck(task, 10L, TimeUnit.SECONDS, System.currentTimeMillis()));
        // نهاية الخيط اليتيم المتأخرة لا تلمس حالة المنفّذ الجديد.
        releaseStuck.set(true);
        Thread.sleep(150L);
        check("stale completion keeps periodic active", scheduler.isPeriodicActive());
        final CountDownLatch afterStale = new CountDownLatch(1);
        long deadline = System.currentTimeMillis() + 5000L;
        boolean accepted = false;
        while (System.currentTimeMillis() < deadline && !accepted) {
            accepted = scheduler.execute(new Runnable() {
                @Override
                public void run() {
                    afterStale.countDown();
                }
            });
            if (!accepted) {
                Thread.sleep(10L);
            }
        }
        check("execute works after stale completion",
                accepted && afterStale.await(5, TimeUnit.SECONDS));
        scheduler.shutdownNow();
    }

    private static void normalCheckIsNotInterrupted() throws Exception {
        CheckScheduler scheduler = new CheckScheduler(10000L);
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch finish = new CountDownLatch(1);
        final AtomicBoolean interrupted = new AtomicBoolean(false);
        final AtomicBoolean completed = new AtomicBoolean(false);
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
                started.countDown();
                try {
                    finish.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    interrupted.set(true);
                    return;
                }
                completed.set(true);
            }
        }, 0L, 10L, TimeUnit.SECONDS);
        check("normal run started", started.await(5, TimeUnit.SECONDS));
        check("watchdog leaves normal check alone",
                !scheduler.restartPeriodicIfStuck(new Runnable() {
                    @Override
                    public void run() {
                    }
                }, 10L, TimeUnit.SECONDS, System.currentTimeMillis()));
        check("interruptIfStuck leaves normal check alone",
                !scheduler.interruptIfStuck(System.currentTimeMillis()));
        finish.countDown();
        Thread.sleep(150L);
        check("normal check completed uninterrupted", completed.get() && !interrupted.get());
        scheduler.shutdownNow();
    }

    private static void restartAfterShutdownWorks() throws Exception {
        CheckScheduler scheduler = new CheckScheduler();
        final CountDownLatch first = new CountDownLatch(1);
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
                first.countDown();
            }
        }, 0L, 10L, TimeUnit.SECONDS);
        check("first periodic ran", first.await(5, TimeUnit.SECONDS));
        scheduler.shutdownNow();
        final CountDownLatch second = new CountDownLatch(1);
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
                second.countDown();
            }
        }, 0L, 10L, TimeUnit.SECONDS);
        check("periodic restarts after shutdown (stop then start)",
                second.await(5, TimeUnit.SECONDS) && scheduler.isPeriodicActive());
        scheduler.shutdownNow();
    }

    // إعادة الجدولة (فتح التطبيق) تستبدل العالق بدل الانتظار خلفه في الطابور.
    private static void startPeriodicReplacesStuck() throws Exception {
        CheckScheduler scheduler = new CheckScheduler(80L);
        final AtomicBoolean releaseStuck = new AtomicBoolean(false);
        final CountDownLatch stuckStarted = new CountDownLatch(1);
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
                stuckStarted.countDown();
                while (!releaseStuck.get()) {
                    try {
                        Thread.sleep(20L);
                    } catch (InterruptedException ignored) {
                    }
                }
            }
        }, 0L, 10L, TimeUnit.SECONDS);
        check("reschedule-stuck run started", stuckStarted.await(5, TimeUnit.SECONDS));
        Thread.sleep(150L);
        final CountDownLatch replacementRan = new CountDownLatch(1);
        scheduler.startPeriodic(new Runnable() {
            @Override
            public void run() {
                replacementRan.countDown();
            }
        }, 0L, 10L, TimeUnit.SECONDS);
        check("startPeriodic runs replacement while old stuck",
                replacementRan.await(5, TimeUnit.SECONDS) && !releaseStuck.get());
        check("startPeriodic replacement periodic active", scheduler.isPeriodicActive());
        releaseStuck.set(true);
        Thread.sleep(150L);
        check("stale completion keeps rescheduled periodic", scheduler.isPeriodicActive());
        scheduler.shutdownNow();
    }
}
