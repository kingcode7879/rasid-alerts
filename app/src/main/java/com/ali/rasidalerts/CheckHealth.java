package com.ali.rasidalerts;

import java.util.Locale;

/* loaded from: classes.dex */
final class CheckHealth {
    static final int CONNECT_TIMEOUT_MS = 8000;
    static final long DESCRIPTION_BUDGET_MS = 45000;
    static final long FETCH_DEADLINE_MS = 15000;
    static final int MAX_ALERTS = 5;
    static final int MAX_NOTIFY_PER_CHECK = 10;
    static final int READ_TIMEOUT_MS = 10000;
    static final long STUCK_CHECK_MS = 100000;
    static final long TOTAL_CHECK_BUDGET_MS = 90000;
    static final long WAKE_LOCK_MS = 120000;
    static final long WATCHDOG_GRACE_MS = 90000;

    private CheckHealth() {
    }

    static long watchdogDelayMs(int i) {
        if (i <= 0) {
            i = 5;
        }
        return (i * 60000) + 90000;
    }

    static long staleThresholdMs(int i) {
        if (i <= 0) {
            i = 5;
        }
        return ((i * 2) + 2) * 60000;
    }

    static boolean isStale(long j, long j2, int i) {
        return j > 0 && j2 > j && j2 - j > staleThresholdMs(i);
    }

    static boolean isStale(long j, long j2, long j3, int i) {
        if (j <= 0) {
            j = j2;
        }
        return j > 0 && j3 > j && j3 - j > staleThresholdMs(i);
    }

    static long minutesSince(long j, long j2) {
        if (j <= 0 || j2 <= j) {
            return 0L;
        }
        return (j2 - j) / 60000;
    }

    static boolean fetchDeadlineExceeded(long j, long j2) {
        return j2 - j > FETCH_DEADLINE_MS;
    }

    static boolean descriptionBudgetExceeded(long j, long j2) {
        return j2 - j > DESCRIPTION_BUDGET_MS;
    }

    static boolean checkBudgetExceeded(long j, long j2) {
        return j > 0 && j2 - j > 90000;
    }

    static long remainingMs(long j, long j2) {
        return remainingMs(j, j2, 90000L);
    }

    static long remainingMs(long j, long j2, long j3) {
        if (j <= 0) {
            return j3;
        }
        long j4 = j3 - (j2 - j);
        if (j4 > 0) {
            return j4;
        }
        return 0L;
    }

    static boolean isStuck(long j, long j2) {
        return j > 0 && j2 - j > STUCK_CHECK_MS;
    }

    static boolean shouldRetry(int i, boolean z, boolean z2) {
        return (i != 0 || z || z2) ? false : true;
    }

    static boolean isCertificateError(Throwable th) {
        while (th != null) {
            String name = th.getClass().getName();
            if (name.contains("CertPathValidatorException") || name.contains("CertificateException") || name.contains("SSLHandshakeException") || name.contains("SSLPeerUnverifiedException")) {
                return true;
            }
            String message = th.getMessage();
            if (message != null) {
                String lowerCase = message.toLowerCase(Locale.ROOT);
                if (lowerCase.contains("trust anchor") || lowerCase.contains("certification path") || lowerCase.contains("certificate") || (lowerCase.contains("hostname") && lowerCase.contains("verif"))) {
                    return true;
                }
            }
            if (th.getCause() != th) {
                th = th.getCause();
            } else {
                return false;
            }
        }
        return false;
    }

    static String certificateErrorMessage() {
        return "تعذّر التحقق من شهادة حراج الآمنة؛ تأكد أن تاريخ الجوال ووقته تلقائيان، وأوقف أي VPN، وجرّب شبكة أخرى. هذا ليس حظرًا من حراج.";
    }

    static String friendlyFetchError(Throwable th) {
        if (isCertificateError(th)) {
            return certificateErrorMessage();
        }
        while (th != null) {
            String name = th.getClass().getName();
            if (name.contains("UnknownHostException") || name.contains("ConnectException") || name.contains("NoRouteToHostException")) {
                return "لا اتصال بالإنترنت أو تعذّر الوصول إلى حراج؛ تحقق من الشبكة.";
            }
            if (name.contains("SocketTimeoutException")) {
                return "انتهت مهلة الاتصال بحراج؛ قد تكون الشبكة بطيئة، سيُعاد الفحص في الدورة التالية.";
            }
            if (th.getCause() != th) {
                th = th.getCause();
            } else {
                return "";
            }
        }
        return "";
    }

    static long cooldownMs(int i) {
        if (i <= 0) {
            return 0L;
        }
        return (i == 1 ? 30L : 60L) * 60000;
    }

    static boolean zeroResultsSuspect(int i, boolean z) {
        return !z && i >= 2;
    }

    // [إصلاح 1.7.9] قرارات نقية مستخرجة من checkNowLocked لتُختبر على JVM:
    // جلب الوصف فقط إن لم يصنّف الوصف الحالي الإصدار، ولا محاولة حديثة، ولا مانع.
    static boolean shouldFetchDescription(int descClass, boolean recentAttempt, boolean skipFetch) {
        return descClass == 0 && !recentAttempt && !skipFetch;
    }

    static boolean zeroSuspectDecision(int streak, boolean unrecognizedPage, int explicitEmptyCount) {
        return streak >= 2 || unrecognizedPage || zeroResultsSuspect(streak, explicitEmptyCount > 0);
    }

    static long initialDelayMs(long j, int i, long j2) {
        if (j <= 0) {
            return 0L;
        }
        if (i <= 0) {
            i = 5;
        }
        long j3 = i * 60000;
        long j4 = j2 - j;
        if (j4 >= j3) {
            return 0L;
        }
        long j5 = j3 - j4;
        return j5 > j3 ? j3 : j5;
    }
}
