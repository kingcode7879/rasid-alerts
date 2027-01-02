package com.ali.rasidalerts;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import com.ali.rasidalerts.ListingActions;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.zip.GZIPInputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class MonitorEngine {
    public static final String CHANNEL_ALERTS = "alerts";
    public static final String CHANNEL_MONITOR = "monitoring";
    private static final long DESCRIPTION_RETRY_AFTER_MS = 1800000;
    public static final String EXTRA_LISTING_AGE = "listing_age";
    public static final String EXTRA_LISTING_CITY = "listing_city";
    public static final String EXTRA_LISTING_DESCRIPTION = "listing_description";
    public static final String EXTRA_LISTING_ID = "listing_id";
    public static final String EXTRA_LISTING_IMAGE = "listing_image";
    public static final String EXTRA_LISTING_PRICE = "listing_price";
    public static final String EXTRA_LISTING_SEEN_AT = "listing_seen_at";
    public static final String EXTRA_LISTING_TITLE = "listing_title";
    public static final String EXTRA_LISTING_URL = "listing_url";
    public static final String KEY_ALERTS = "alerts_json";
    public static final String KEY_BASELINE = "baseline_done";
    public static final String KEY_BLOCKED_UNTIL = "blocked_until";
    public static final String KEY_BLOCK_COUNT = "block_count";
    public static final String KEY_CHECK_COUNT = "check_count";
    public static final String KEY_CLASSIFICATIONS = "classifications_json";
    public static final String KEY_DESCRIPTIONS = "descriptions_json";
    public static final String KEY_DESCRIPTION_ATTEMPTS = "description_attempts_json";
    public static final String KEY_EDITIONS = "edition_mask";
    public static final String KEY_EDITION_BASELINE = "edition_baseline_pending";
    public static final String KEY_EDITION_BASELINE_MASK = "edition_baseline_mask";
    public static final String KEY_HIDDEN = "hidden_listings_json";
    public static final String KEY_IMAGE_FP_CACHE = "image_fingerprint_cache_json";
    public static final String KEY_INTERVAL = "interval_minutes";
    public static final String KEY_LAST_CHECK = "last_check_at";
    public static final String KEY_LAST_ERROR = "last_error";
    public static final String KEY_LAST_RESULTS = "last_results_json";
    public static final String KEY_LAST_SUCCESS = "last_success_at";
    public static final String KEY_LAST_WATCHDOG = "last_watchdog_at";
    public static final String KEY_LAST_SERVICE_START = "last_service_start_at";
    public static final String KEY_MONITORING = "monitoring_enabled";
    public static final String KEY_MONITORING_SINCE = "monitoring_since";
    public static final String KEY_NEW_COUNT = "new_count";
    public static final String KEY_NOTIFICATION_LISTING_ID = "notification_listing_id";
    public static final String KEY_NOTIFICATION_LISTING_TITLE = "notification_listing_title";
    public static final String KEY_NOTIFIED = "notified_ids";
    public static final String KEY_NOTIFIED_AT = "notified_at_json";
    public static final String KEY_OVERFLOW = "overflow_json";
    public static final String KEY_PURCHASES = "purchases_json";
    public static final String KEY_RECENT = "recent_json";
    public static final String KEY_RESET_AT = "reset_at";
    public static final String KEY_SEEN = "seen_ids";
    public static final String KEY_ZERO_STREAK = "zero_results_streak";
    private static final int MAX_ATTEMPTS = 300;
    private static final int MAX_CLASSIFICATIONS = 300;
    private static final int MAX_DESCRIPTIONS = 100;
    private static final int MAX_DESCRIPTION_CHARS = 6000;
    private static final int MAX_DESCRIPTION_FETCHES_PER_CHECK = 6;
    private static final int MAX_NOTIFIED = 500;
    private static final int MAX_OVERFLOW = 20;
    private static final int MAX_PAGE_BYTES = 4000000;
    private static final long NOTIFIED_KEEP_MS = 604800000;
    // حدود بصمة إعادة النشر: مرشحون نهائيون فقط، cache، ومهلة قصيرة fail-open.
    private static final int MAX_DUPLICATE_IMAGE_FETCHES_PER_CHECK = 10;
    private static final int MAX_DUPLICATE_SOURCE_FETCHES_PER_CHECK = 3;
    private static final int MAX_DUPLICATE_DESCRIPTION_FETCHES_PER_CHECK = 2;
    private static final int MAX_IMAGE_FP_BYTES = 768000;
    private static final int MAX_IMAGE_FP_CACHE = 500;
    private static final long IMAGE_FP_FAILURE_RETRY_MS = 30L * 60L * 1000L;
    private static final ExecutorService FINGERPRINT_EXECUTOR = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "rasid-fingerprint");
            thread.setDaemon(true);
            return thread;
        }
    });
    public static final String PREFS = "rasid_alerts";
    private static volatile Thread checkOwner;
    private static volatile long checkOwnerSince;
    /** اتصال جلب حراج الجاري؛ يُفصل عند إعلان علوق الفحص لأن المقاطعة وحدها قد لا تقطع قراءة سوكيت. */
    private static volatile HttpURLConnection activeConnection;
    private final Context context;
    private volatile String storageWarning = "";
    private static final Object STORAGE_LOCK = new Object();
    private static final ReentrantLock CHECK_LOCK = new ReentrantLock();
    // حالة البيانات التالفة كلها تحت STORAGE_LOCK فقط (لا قفل ثانٍ أبدًا):
    // ترتيب CORRUPT_REPORTED ثم STORAGE_LOCK كان يفتح deadlock مع من يمسك
    // STORAGE_LOCK ثم يقرأ JSON تالفًا فيطلب القفل الآخر.
    private static final Set<String> CORRUPT_REPORTED = new HashSet<String>();
    private static final Set<String> CORRUPT_UNBACKED_KEYS = new HashSet<String>();
    private static final Map<String, Long> CORRUPT_LAST_ATTEMPT_MS =
            new HashMap<String, Long>();

    public static class Result {
        public int fetched = 0;
        public int matched = 0;
        public int notified = 0;
        public int duplicatesFiltered = 0;
        public boolean blocked = false;
        public long cooldownUntil = 0;
        public boolean skippedBusy = false;
        public boolean zeroSuspect = false;
        public boolean notificationBlocked = false;
        public boolean budgetExceeded = false;
        public String error = "";
        public final List<Listing> matchedListings = new ArrayList();
        public final List<Listing> newListings = new ArrayList();
    }

    public MonitorEngine(Context context) {
        this.context = context.getApplicationContext();
    }

    private String userAgent() {
        return UrlPolicy.asciiUserAgent(AppVersion.versionName(this.context));
    }

    public SharedPreferences prefs() {
        return this.context.getSharedPreferences(PREFS, 0);
    }

    public boolean isMonitoring() {
        return prefs().getBoolean(KEY_MONITORING, false);
    }

    public boolean setMonitoring(boolean z) {
        boolean zCommitEditor;
        synchronized (STORAGE_LOCK) {
            SharedPreferences sharedPreferencesPrefs = prefs();
            boolean z2 = sharedPreferencesPrefs.getBoolean(KEY_MONITORING, false);
            SharedPreferences.Editor editorPutBoolean = sharedPreferencesPrefs.edit().putBoolean(KEY_MONITORING, z);
            if (z) {
                if (!z2 || sharedPreferencesPrefs.getLong(KEY_MONITORING_SINCE, 0L) <= 0) {
                    editorPutBoolean.putLong(KEY_MONITORING_SINCE, System.currentTimeMillis());
                }
            } else {
                editorPutBoolean.remove(KEY_MONITORING_SINCE);
            }
            zCommitEditor = commitEditor(editorPutBoolean, "حالة الرصد");
        }
        return zCommitEditor;
    }

    public long blockedUntil() {
        return prefs().getLong(KEY_BLOCKED_UNTIL, 0L);
    }

    public int editionMask() {
        return ListingFilter.normalizeEditionMask(prefs().getInt(KEY_EDITIONS, 3));
    }

    public int setEditionMask(int i) {
        int iNormalizeEditionMask = ListingFilter.normalizeEditionMask(i);
        synchronized (STORAGE_LOCK) {
            SharedPreferences sharedPreferencesPrefs = prefs();
            int iNormalizeEditionMask2 = ListingFilter.normalizeEditionMask(sharedPreferencesPrefs.getInt(KEY_EDITIONS, 3));
            int i2 = sharedPreferencesPrefs.getInt(KEY_EDITION_BASELINE_MASK, 0) & 7;
            if (i2 == 0 && sharedPreferencesPrefs.getBoolean(KEY_EDITION_BASELINE, false)) {
                i2 = iNormalizeEditionMask2;
            }
            int i3 = (((~iNormalizeEditionMask2) & iNormalizeEditionMask) | i2) & iNormalizeEditionMask;
            SharedPreferences.Editor editorRemove = sharedPreferencesPrefs.edit().putInt(KEY_EDITIONS, iNormalizeEditionMask).remove(KEY_EDITION_BASELINE);
            if (i3 != 0) {
                editorRemove.putInt(KEY_EDITION_BASELINE_MASK, i3);
            } else {
                editorRemove.remove(KEY_EDITION_BASELINE_MASK);
            }
            commitEditor(editorRemove, "اختيار الإصدارات");
        }
        return iNormalizeEditionMask;
    }

    public int intervalMinutes() {
        int i = prefs().getInt(KEY_INTERVAL, 5);
        if (i == 2 || i == 5 || i == 8) {
            return i;
        }
        return 5;
    }

    public static boolean interruptIfStuck(long j) {
        Thread thread = checkOwner;
        if (thread != null && checkOwnerSince > 0 && j - checkOwnerSince > 100000) {
            thread.interrupt();
            HttpURLConnection connection = activeConnection;
            if (connection != null) {
                try {
                    connection.disconnect();
                } catch (Exception ignored) {
                }
            }
            return true;
        }
        return false;
    }

    public Result checkNow() {
        ReentrantLock reentrantLock = CHECK_LOCK;
        boolean zTryLock = reentrantLock.tryLock();
        if (!zTryLock) {
            interruptIfStuck(System.currentTimeMillis());
            try {
                zTryLock = reentrantLock.tryLock(15L, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (!zTryLock) {
            Result result = new Result();
            result.skippedBusy = true;
            result.error = "فحص سابق ما زال جاريًا، سيُعاد الفحص تلقائيًا.";
            return result;
        }
        checkOwner = Thread.currentThread();
        checkOwnerSince = System.currentTimeMillis();
        try {
            return checkNowLocked();
        } finally {
            checkOwner = null;
            checkOwnerSince = 0L;
            CHECK_LOCK.unlock();
        }
    }

    /* JADX WARN: Code restructure failed: missing block: B:45:0x01d7, code lost:
    
        r12.blocked = true;
     */
    /* JADX WARN: Code restructure failed: missing block: B:47:0x01df, code lost:
    
        r43 = r1;
        r34 = blockedErrorText(r12.cooldownUntil);
        r3 = r9;
        r8 = r12;
        r45 = r13;
        r41 = r14;
        r9 = r20;
        r2 = r37;
        r12 = r39;
        r13 = r10;
        r10 = r22;
        r11 = r24;
     */
    /* JADX WARN: Code restructure failed: missing block: B:48:0x01f6, code lost:
    
        r0 = move-exception;
     */
    /* JADX WARN: Code restructure failed: missing block: B:49:0x01f7, code lost:
    
        r4 = r0;
        r43 = r1;
        r1 = true;
        r3 = r9;
        r8 = r12;
        r45 = r13;
        r41 = r14;
        r9 = r20;
        r2 = r37;
        r12 = r39;
     */
    /* JADX WARN: Code restructure failed: missing block: B:512:0x0aeb, code lost:
    
        r43 = r1;
        r2 = r4;
        r3 = r9;
        r8 = r12;
        r45 = r13;
        r41 = r14;
        r9 = r20;
        r12 = r5;
        r13 = r10;
        r10 = r22;
        r11 = r24;
     */
    /* JADX WARN: Code restructure failed: missing block: B:54:0x0234, code lost:
    
        r13 = r10;
        r10 = r22;
        r11 = r24;
     */
    /* JADX WARN: Removed duplicated region for block: B:138:0x03db A[Catch: Exception -> 0x03f8, BudgetExceededException -> 0x0410, BlockedException -> 0x041e, TRY_ENTER, TRY_LEAVE, TryCatch #3 {Exception -> 0x03f8, blocks: (B:130:0x03c0, B:138:0x03db), top: B:755:0x03c0 }] */
    /* JADX WARN: Removed duplicated region for block: B:164:0x0450  */
    /* JADX WARN: Removed duplicated region for block: B:190:0x04e0  */
    /* JADX WARN: Removed duplicated region for block: B:192:0x04e3 A[Catch: Exception -> 0x0760, BudgetExceededException -> 0x0777, BlockedException -> 0x078d, TRY_ENTER, TRY_LEAVE, TryCatch #61 {BlockedException -> 0x078d, BudgetExceededException -> 0x0777, Exception -> 0x0760, blocks: (B:172:0x0470, B:184:0x04c9, B:192:0x04e3), top: B:827:0x0470 }] */
    /* JADX WARN: Removed duplicated region for block: B:245:0x05be  */
    /* JADX WARN: Removed duplicated region for block: B:274:0x0627  */
    /* JADX WARN: Removed duplicated region for block: B:288:0x0666 A[Catch: Exception -> 0x067f, BudgetExceededException -> 0x068b, BlockedException -> 0x0696, TryCatch #56 {BlockedException -> 0x0696, BudgetExceededException -> 0x068b, Exception -> 0x067f, blocks: (B:286:0x065b, B:288:0x0666, B:289:0x066e), top: B:837:0x065b }] */
    /* JADX WARN: Removed duplicated region for block: B:320:0x074a  */
    /* JADX WARN: Removed duplicated region for block: B:345:0x07eb  */
    /* JADX WARN: Removed duplicated region for block: B:493:0x0a57  */
    /* JADX WARN: Removed duplicated region for block: B:515:0x0b12 A[ADDED_TO_REGION] */
    /* JADX WARN: Removed duplicated region for block: B:525:0x0b4b  */
    /* JADX WARN: Removed duplicated region for block: B:527:0x0b57  */
    /* JADX WARN: Removed duplicated region for block: B:558:0x0b9f  */
    /* JADX WARN: Removed duplicated region for block: B:809:0x07b3 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:845:0x0b36 A[ADDED_TO_REGION, EDGE_INSN: B:845:0x0b36->B:522:0x0b36 BREAK  A[LOOP:1: B:23:0x0135->B:521:0x0b1d], REMOVE, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:856:0x0aa6 A[ADDED_TO_REGION, EDGE_INSN: B:856:0x0aa6->B:504:0x0aa6 BREAK  A[LOOP:2: B:26:0x014b->B:503:0x0a8f], REMOVE, SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    // [تعليق مضاف في الاسترجاع] قلب الفحص: يجلب صفحات البحث، يطبق قاعدة
    // الساعتين الصارمة (مجهول العمر لا يظهر)، يصنف الإصدارات، يحفظ النتائج
    // ويرسل الإشعارات. جسمه مفكك من jadx مع تكرار كتل؛ انظر RECOVERY-NOTES.
    private Result checkNowLocked() {
        int i = 0;
        LinkedHashMap<String, Listing> linkedHashMap = null;
        long j = 0L;
        Result result = null;
        LinkedHashMap linkedHashMap2 = null;
        LinkedHashMap linkedHashMap3 = null;
        JSONObject jSONObject = null;
        JSONObject jSONObject2 = null;
        int i2 = 0;
        String str = null;
        boolean z = false;
        Map<String, Long> map = null;
        JSONObject jSONObject3 = null;
        String strAppendWarning = null;
        ArrayList arrayList = null;
        Map<String, Long> map2 = null;
        String strAppendWarning2 = null;
        int i3 = 0;
        ArrayList arrayList2 = null;
        Map<String, Long> map3 = null;
        int i4 = 0;
        Listing listing = null;
        Exception exc = null;
        Map<String, Long> map4 = null;
        int i5 = 0;
        long j2 = 0L;
        List<JSONObject> list = null;
        int i6 = 0;
        HashSet hashSet = null;
        Set<String> set = null;
        JSONObject jSONObject4 = null;
        boolean z2 = false;
        Exception exc2 = null;
        BlockedException blockedException = null;
        String strFetchSearchWithRetry = null;
        long j3 = 0L;
        Result result2 = null;
        boolean z3 = false;
        boolean z4 = false;
        LinkedHashMap linkedHashMap4 = null;
        int iClassifyDescription = 0;
        int i7 = 0;
        int iClassifyDescription2 = 0;
        int i8 = 0;
        boolean z5 = false;
        Exception exc3 = null;
        BlockedException blockedException2 = null;
        String strFetchDescriptionWithinCheck = null;
        long jCurrentTimeMillis = System.currentTimeMillis();
        long j4 = prefs().getLong(KEY_RESET_AT, 0L);
        this.storageWarning = "";
        Result result3 = new Result();
        ensureChannels();
        long jBlockedUntil = blockedUntil();
        if (jBlockedUntil > jCurrentTimeMillis) {
            result3.blocked = true;
            result3.cooldownUntil = jBlockedUntil;
            result3.error = "حراج في فترة تهدئة حتى " + formatTime12(jBlockedUntil) + "، لن يُجلب شيء قبلها وسيعود الرصد تلقائيًا.";
            return result3;
        }
        trimStoredListings();
        List<JSONObject> listLoadAlerts = loadAlerts();
        if (listLoadAlerts.isEmpty()) {
            try {
                JSONObject jSONObject5 = new JSONObject();
                jSONObject5.put("keyword", "سوني 5");
                jSONObject5.put("city", "الدمام");
                jSONObject5.put("edition", "الكل");
                jSONObject5.put("maxPrice", "");
                listLoadAlerts.add(jSONObject5);
            } catch (JSONException e) {
                reportStorageError("تعذّر إنشاء تنبيه افتراضي: " + safeMessage(e));
            }
        }
        int iEditionMask = editionMask();
        int i9 = prefs().getInt(KEY_EDITION_BASELINE_MASK, 0) & 7;
        int i10 = (i9 == 0 && prefs().getBoolean(KEY_EDITION_BASELINE, false)) ? iEditionMask : i9;
        Map<String, Long> mapLoadNotifiedAt = loadNotifiedAt(jCurrentTimeMillis);
        JSONObject jSONObjectLoadClassifications = loadClassifications();
        JSONObject jSONObjectLoadDescriptions = loadDescriptions();
        JSONObject jSONObjectLoadDescriptionAttempts = loadDescriptionAttempts();
        List<Listing> listLoadOverflowListings = loadOverflowListings();
        Set<String> setHiddenKeys = hiddenKeys(jCurrentTimeMillis);
        HashSet hashSet2 = new HashSet();
        Iterator<Listing> it = listLoadOverflowListings.iterator();
        while (it.hasNext()) {
            hashSet2.add(it.next().id);
            mapLoadNotifiedAt = mapLoadNotifiedAt;
        }
        Map<String, Long> map5 = mapLoadNotifiedAt;
        LinkedHashMap<String, Listing> linkedHashMap5 = new LinkedHashMap<String, Listing>();
        HashSet hashSet3 = hashSet2;
        LinkedHashMap linkedHashMap6 = new LinkedHashMap();
        LinkedHashMap linkedHashMap7 = new LinkedHashMap();
        HashSet hashSet4 = new HashSet();
        JSONObject jSONObject6 = jSONObjectLoadDescriptionAttempts;
        String strBlockedErrorText = "";
        int i11 = 0;
        boolean z6 = false;
        boolean interrupted = false;
        int i12 = 0;
        int i13 = 0;
        int i14 = 0;
        boolean z7 = false;
        boolean z8 = false;
        boolean z9 = false;
        int i15 = 0;
        boolean z10 = false;
        int i16 = 0;
        while (true) {
            i = i10;
            if (i11 >= listLoadAlerts.size()) {
                linkedHashMap = linkedHashMap5;
                j = j4;
                result = result3;
                linkedHashMap2 = linkedHashMap6;
                linkedHashMap3 = linkedHashMap7;
                jSONObject = jSONObject6;
                jSONObject2 = jSONObjectLoadClassifications;
                i2 = i15;
                str = strBlockedErrorText;
                break;
            }
            JSONObject jSONObject7 = listLoadAlerts.get(i11);
            Iterator<String> it2 = searchUrls(jSONObject7).iterator();
            while (true) {
                if (!it2.hasNext()) {
                    j2 = jCurrentTimeMillis;
                    list = listLoadAlerts;
                    i6 = iEditionMask;
                    linkedHashMap = linkedHashMap5;
                    result = result3;
                    hashSet = hashSet4;
                    set = setHiddenKeys;
                    linkedHashMap2 = linkedHashMap6;
                    jSONObject2 = jSONObjectLoadClassifications;
                    j = j4;
                    linkedHashMap3 = linkedHashMap7;
                    jSONObject = jSONObject6;
                    break;
                }
                list = listLoadAlerts;
                String next = it2.next();
                if (z6 || z9) {
                    break;
                }
                int i17 = iEditionMask;
                if (result3.blocked) {
                    j2 = jCurrentTimeMillis;
                    linkedHashMap = linkedHashMap5;
                    result = result3;
                    hashSet = hashSet4;
                    set = setHiddenKeys;
                    linkedHashMap2 = linkedHashMap6;
                    i6 = i17;
                    jSONObject2 = jSONObjectLoadClassifications;
                    j = j4;
                    linkedHashMap3 = linkedHashMap7;
                    jSONObject = jSONObject6;
                    break;
                }
                if (Thread.currentThread().isInterrupted()) {
                    j2 = jCurrentTimeMillis;
                    linkedHashMap = linkedHashMap5;
                    result = result3;
                    hashSet = hashSet4;
                    set = setHiddenKeys;
                    linkedHashMap2 = linkedHashMap6;
                    i6 = i17;
                    z6 = true;
                    interrupted = true;
                    jSONObject2 = jSONObjectLoadClassifications;
                    j = j4;
                    linkedHashMap3 = linkedHashMap7;
                    jSONObject = jSONObject6;
                    break;
                }
                JSONObject jSONObject8 = jSONObjectLoadClassifications;
                if (CheckHealth.checkBudgetExceeded(jCurrentTimeMillis, System.currentTimeMillis())) {
                    result3.budgetExceeded = true;
                    j2 = jCurrentTimeMillis;
                    linkedHashMap = linkedHashMap5;
                    result = result3;
                    hashSet = hashSet4;
                    set = setHiddenKeys;
                    linkedHashMap2 = linkedHashMap6;
                    i6 = i17;
                    jSONObject2 = jSONObject8;
                    j = j4;
                    linkedHashMap3 = linkedHashMap7;
                    jSONObject = jSONObject6;
                    break;
                }
                // [إصلاح استرجاع 1.7.8] معالجة استثناءات جلب البحث كما في dex
                // الأصلية: الحظر يسجّل تهدئة ويخرج، الميزانية تخرج، والخطأ
                // العام يُعدّ ويكمل للرابط التالي دون تحليل أي صفحة. النسخة
                // المسترجعة كانت تبتلع الخطأ وتحلّل صفحة null/قديمة.
                strFetchSearchWithRetry = null;
                try {
                    strFetchSearchWithRetry = fetchSearchWithRetry(next, jCurrentTimeMillis);
                } catch (BlockedException e) {
                    j2 = jCurrentTimeMillis;
                    linkedHashMap = linkedHashMap5;
                    result = result3;
                    hashSet = hashSet4;
                    set = setHiddenKeys;
                    linkedHashMap2 = linkedHashMap6;
                    i6 = i17;
                    jSONObject2 = jSONObject8;
                    z2 = true;
                    j = j4;
                    linkedHashMap3 = linkedHashMap7;
                    jSONObject = jSONObject6;
                    jSONObject4 = jSONObject7;
                    blockedException = e;
                    result3.cooldownUntil = recordBlocked(e, j4);
                    result3.blocked = true;
                    strBlockedErrorText = blockedErrorText(result3.cooldownUntil);
                    break;
                } catch (BudgetExceededException e) {
                    j2 = jCurrentTimeMillis;
                    linkedHashMap = linkedHashMap5;
                    result = result3;
                    hashSet = hashSet4;
                    set = setHiddenKeys;
                    linkedHashMap2 = linkedHashMap6;
                    i6 = i17;
                    jSONObject2 = jSONObject8;
                    j = j4;
                    linkedHashMap3 = linkedHashMap7;
                    jSONObject = jSONObject6;
                    jSONObject4 = jSONObject7;
                    result3.budgetExceeded = true;
                    break;
                } catch (Exception e) {
                    if (isInterruption(e) || Thread.currentThread().isInterrupted()) {
                        j2 = jCurrentTimeMillis;
                        linkedHashMap = linkedHashMap5;
                        hashSet = hashSet4;
                        set = setHiddenKeys;
                        linkedHashMap2 = linkedHashMap6;
                        i6 = i17;
                        j = j4;
                        linkedHashMap3 = linkedHashMap7;
                        jSONObject = jSONObject6;
                        jSONObject4 = jSONObject7;
                        result = result3;
                        jSONObject2 = jSONObject8;
                        z6 = true;
                        interrupted = true;
                        break;
                    }
                    i13++;
                    if (strBlockedErrorText.isEmpty()) {
                        String strFriendly = CheckHealth.friendlyFetchError(e);
                        if (strFriendly.isEmpty()) {
                            strFriendly = "تعذّر جلب صفحة البحث: " + safeMessage(e);
                        }
                        strBlockedErrorText = strFriendly;
                    }
                    continue;
                }
                try {
                    if (ListingParser.looksBlocked(strFetchSearchWithRetry)) {
                        try {
                            try {
                                result3.cooldownUntil = recordBlocked(blockedException("حراج طلب تحققًا/حظر الفحص."), j4);
                                result3.blocked = true;
                                strBlockedErrorText = blockedErrorText(result3.cooldownUntil);
                                j2 = jCurrentTimeMillis;
                                linkedHashMap = linkedHashMap5;
                                result = result3;
                                hashSet = hashSet4;
                                set = setHiddenKeys;
                                linkedHashMap2 = linkedHashMap6;
                                i6 = i17;
                                jSONObject2 = jSONObject8;
                                j = j4;
                                linkedHashMap3 = linkedHashMap7;
                                jSONObject = jSONObject6;
                                jSONObject4 = jSONObject7;
                                break;
                            } catch (Exception e5) {
                                j2 = jCurrentTimeMillis;
                                linkedHashMap = linkedHashMap5;
                                hashSet = hashSet4;
                                set = setHiddenKeys;
                                linkedHashMap2 = linkedHashMap6;
                                i6 = i17;
                                exc2 = e5;
                                j = j4;
                                linkedHashMap3 = linkedHashMap7;
                                jSONObject = jSONObject6;
                                jSONObject4 = jSONObject7;
                                result = result3;
                                jSONObject2 = jSONObject8;
                                if (!isInterruption(exc2)) {
                                    break;
                                }
                                break;
                            }
                        } catch (BlockedException e6) {
                            blockedException = e6;
                            j2 = jCurrentTimeMillis;
                            linkedHashMap = linkedHashMap5;
                            result = result3;
                            hashSet = hashSet4;
                            set = setHiddenKeys;
                            linkedHashMap2 = linkedHashMap6;
                            i6 = i17;
                            jSONObject2 = jSONObject8;
                            z2 = true;
                        }
                    } else {
                        List<Listing> list2 = ListingParser.parse(strFetchSearchWithRetry);
                        i12++;
                        result3.fetched += list2.size();
                        if (!list2.isEmpty()) {
                            z7 = true;
                        } else if (ListingParser.isExplicitEmptySearch(strFetchSearchWithRetry)) {
                            i14++;
                        } else if (!ListingParser.looksLikeSearchPage(strFetchSearchWithRetry)) {
                            z8 = true;
                        }
                        // [إصلاح 1.7.9] أعيدت كتابة معالجة إعلانات الصفحة نظيفة على تدفق
                        // dex الأصلية 1.7.7 (0x026b-0x0897). كتل jadx المكررة كانت
                        // تقلب بوابات القبول: جلب الوصف والقبول داخل فرع
                        // classifyDescription!=0 ومحاولة حديثة فقط، فلا يصل أي إعلان
                        // عمليًا إلى matched رغم نجاح الجلب والتحليل.
                        int i18 = i16;
                        for (Listing next2 : list2) {
                            if (z6 || z9) {
                                break;
                            }
                            try {
                                sanitizeListingUrls(next2);
                                if (setHiddenKeys.contains(ListingActions.keyOf(next2))) {
                                    continue;
                                }
                                String strOptString = jSONObject7.optString("keyword", "");
                                String strOptString2 = jSONObject7.optString("city", "");
                                long j5 = parseLong(jSONObject7.optString("maxPrice", ""));
                                if (!ListingFilter.cityMatches(next2.city, strOptString2)
                                        || !ListingFilter.isAgeAllowed(next2.ageMinutes)
                                        || !hashSet4.add(i11 + ":" + next2.id)) {
                                    continue;
                                }
                                if (!ListingFilter.isPs5Keyword(strOptString)) {
                                    int iEditionMaskFromText = ListingFilter.editionMaskFromText(jSONObject7.optString("edition", "الكل"));
                                    next2.edition = ListingFilter.classifyTitle(next2.title);
                                    next2.editionSource = next2.edition != 0 ? "title" : "";
                                    if ((next2.edition == 0 || (next2.edition & iEditionMaskFromText) != 0)
                                            && ListingFilter.accepts(next2, strOptString, iEditionMaskFromText, j5)
                                            && !linkedHashMap5.containsKey(next2.id)) {
                                        linkedHashMap5.put(next2.id, next2);
                                    }
                                    continue;
                                }
                                if (next2.description == null || next2.description.trim().isEmpty()) {
                                    String strStoredDesc0 = jSONObjectLoadDescriptions.optString(next2.id, "");
                                    if (strStoredDesc0 != null && !strStoredDesc0.trim().isEmpty()) {
                                        next2.description = strStoredDesc0.trim();
                                    }
                                }
                                boolean generic;
                                if (ListingFilter.isCandidateDevice(next2, j5)) {
                                    generic = false;
                                } else if (ListingFilter.isGenericConsoleCandidate(next2, j5)) {
                                    generic = true;
                                } else {
                                    continue;
                                }
                                int iClassifyTitle = ListingFilter.classifyTitle(next2.title);
                                int iOptInt = jSONObject8.optInt(next2.id, 0);
                                if (generic && (next2.description == null || next2.description.trim().isEmpty())) {
                                    String strStoredDesc = jSONObjectLoadDescriptions.optString(next2.id, "");
                                    if (strStoredDesc != null && !strStoredDesc.trim().isEmpty()) {
                                        next2.description = strStoredDesc.trim();
                                    }
                                }
                                int iDescClass;
                                if (iClassifyTitle == 0 && iOptInt != 0
                                        && (!generic || ListingFilter.mentionsPs5(next2.description))) {
                                    iDescClass = iOptInt;
                                } else if (iClassifyTitle != 0) {
                                    iDescClass = 0;
                                } else if (!generic && i17 == 7 && i == 0) {
                                    iDescClass = 0;
                                } else {
                                    String strStoredDesc2 = jSONObjectLoadDescriptions.optString(next2.id, "");
                                    if (strStoredDesc2 != null && !strStoredDesc2.trim().isEmpty()) {
                                        next2.description = strStoredDesc2.trim();
                                    }
                                    iDescClass = (next2.description == null || next2.description.trim().isEmpty())
                                            ? 0 : ListingFilter.classifyDescription(next2.description);
                                    {
                                        long jOptLong = jSONObject6.optLong(next2.id, 0L);
                                        long jNow = System.currentTimeMillis();
                                        boolean recentAttempt = jOptLong > 0 && jNow - jOptLong < DESCRIPTION_RETRY_AFTER_MS;
                                        boolean skipFetch = z10 || i18 >= MAX_DESCRIPTION_FETCHES_PER_CHECK
                                                || CheckHealth.descriptionBudgetExceeded(jCurrentTimeMillis, jNow)
                                                || CheckHealth.checkBudgetExceeded(jCurrentTimeMillis, jNow);
                                        if (CheckHealth.shouldFetchDescription(iDescClass, recentAttempt, skipFetch)) {
                                            i18++;
                                            try {
                                                String strFetchedDesc = fetchDescriptionWithinCheck(next2,
                                                        Math.min(15000 + jNow, jCurrentTimeMillis + 90000));
                                                if (strFetchedDesc != null && !strFetchedDesc.trim().isEmpty()) {
                                                    next2.description = strFetchedDesc.trim();
                                                    iDescClass = ListingFilter.classifyDescription(next2.description);
                                                    try {
                                                        jSONObjectLoadDescriptions.put(next2.id, next2.description);
                                                    } catch (JSONException e13) {
                                                        reportStorageError("تعذّر حفظ وصف إعلان: " + safeMessage(e13));
                                                    }
                                                }
                                            } catch (BlockedException e11) {
                                                z9 = true;
                                                z10 = true;
                                                result3.cooldownUntil = recordBlocked(e11, j4);
                                                result3.blocked = true;
                                                if (strBlockedErrorText.isEmpty()) {
                                                    strBlockedErrorText = blockedErrorText(result3.cooldownUntil);
                                                }
                                                putAttempt(jSONObject6, next2.id, jNow);
                                                persistAttempts(jSONObject6, j4);
                                            } catch (Exception e12) {
                                                if (isInterruption(e12) || Thread.currentThread().isInterrupted()) {
                                                    interrupted = true;
                                                    z6 = true;
                                                } else {
                                                    i15++;
                                                    if (strBlockedErrorText.isEmpty()) {
                                                        String strFriendly = CheckHealth.friendlyFetchError(e12);
                                                        if (!strFriendly.isEmpty()) {
                                                            strBlockedErrorText = strFriendly;
                                                        }
                                                    }
                                                    putAttempt(jSONObject6, next2.id, jNow);
                                                    persistAttempts(jSONObject6, j4);
                                                }
                                            }
                                            if (!result3.blocked && !interrupted) {
                                                if (iDescClass == 0) {
                                                    putAttempt(jSONObject6, next2.id, jNow);
                                                    persistAttempts(jSONObject6, j4);
                                                } else {
                                                    jSONObject6.remove(next2.id);
                                                }
                                            }
                                        }
                                    }
                                }
                                if (generic && !ListingFilter.mentionsPs5(next2.description)) {
                                    continue;
                                }
                                if (ListingFilter.isAccessoryOnlyListing(next2)) {
                                    continue;
                                }
                                next2.edition = iClassifyTitle != 0 ? iClassifyTitle : iDescClass;
                                next2.editionSource = iClassifyTitle != 0 ? "title"
                                        : iDescClass != 0 ? "description" : "";
                                if (iClassifyTitle == 0 && next2.edition != 0) {
                                    try {
                                        jSONObject8.put(next2.id, next2.edition);
                                    } catch (JSONException e97) {
                                        reportStorageError("تعذّر حفظ تصنيف إعلان: " + safeMessage(e97));
                                    }
                                }
                                if (next2.edition != 0) {
                                    linkedHashMap6.put(next2.id, Integer.valueOf(next2.edition));
                                    linkedHashMap7.put(next2.id, next2.editionSource);
                                }
                                if (ListingFilter.editionMatches(next2.edition, i17)
                                        && !linkedHashMap5.containsKey(next2.id)) {
                                    linkedHashMap5.put(next2.id, next2);
                                }
                            } catch (BlockedException e) {
                                result3.cooldownUntil = recordBlocked(e, j4);
                                result3.blocked = true;
                                strBlockedErrorText = blockedErrorText(result3.cooldownUntil);
                                break;
                            } catch (BudgetExceededException e) {
                                result3.budgetExceeded = true;
                                break;
                            } catch (Exception e) {
                                if (isInterruption(e) || Thread.currentThread().isInterrupted()) {
                                    interrupted = true;
                                    z6 = true;
                                } else {
                                    i13++;
                                    if (strBlockedErrorText.isEmpty()) {
                                        String strFriendly = CheckHealth.friendlyFetchError(e);
                                        if (strFriendly.isEmpty()) {
                                            strFriendly = "تعذّر جلب صفحة البحث: " + safeMessage(e);
                                        }
                                        strBlockedErrorText = strFriendly;
                                    }
                                }
                                break;
                            }
                        }
                        j2 = jCurrentTimeMillis;
                        linkedHashMap = linkedHashMap5;
                        hashSet = hashSet4;
                        set = setHiddenKeys;
                        linkedHashMap2 = linkedHashMap6;
                        i6 = i17;
                        j = j4;
                        linkedHashMap3 = linkedHashMap7;
                        jSONObject = jSONObject6;
                        jSONObject4 = jSONObject7;
                        result = result3;
                        jSONObject2 = jSONObject8;
                        i16 = i18;
                        iEditionMask = i6;
                        linkedHashMap6 = linkedHashMap2;
                        linkedHashMap7 = linkedHashMap3;
                        jSONObject6 = jSONObject;
                        jSONObjectLoadClassifications = jSONObject2;
                        j4 = j;
                        setHiddenKeys = set;
                        jCurrentTimeMillis = j2;
                        hashSet4 = hashSet;
                        linkedHashMap5 = linkedHashMap;
                        result3 = result;
                        listLoadAlerts = list;
                        jSONObject7 = jSONObject4;
                    }
                } catch (BudgetExceededException e91) {
                    result3.budgetExceeded = true;
                    j2 = jCurrentTimeMillis;
                    linkedHashMap = linkedHashMap5;
                    result = result3;
                    hashSet = hashSet4;
                    set = setHiddenKeys;
                    linkedHashMap2 = linkedHashMap6;
                    i6 = i17;
                    jSONObject2 = jSONObject8;
                    j = j4;
                    linkedHashMap3 = linkedHashMap7;
                    jSONObject = jSONObject6;
                }
            }
            // [إصلاح 1.7.8] كان z6 يُفرض true هنا فيمنع أي تنبيه بعد الأول
            // ويقلب رجوع المقاطعة. الآن: اخرج عند التوقف/الحظر/الميزانية فقط.
            if (z6 || z9 || result == null || result.blocked || result.budgetExceeded) {
                break;
            }
            i11++;
            iEditionMask = i6;
            linkedHashMap6 = linkedHashMap2;
            linkedHashMap7 = linkedHashMap3;
            jSONObject6 = jSONObject;
            jSONObjectLoadClassifications = jSONObject2;
            j4 = j;
            setHiddenKeys = set;
            jCurrentTimeMillis = j2;
            hashSet4 = hashSet;
            linkedHashMap5 = linkedHashMap;
            result3 = result;
            i10 = i;
            listLoadAlerts = list;
        }
        i2 = i15;
        str = strBlockedErrorText;
        if (interrupted) {
            Thread.currentThread().interrupt();
            result.error = "";
            return result;
        }
        boolean z12 = z7 || i14 > 0;
        boolean z13 = i12 > 0 && !z7 && i14 == 0 && i13 == 0 && !result.blocked && !result.budgetExceeded;
        JSONObject jSONObject13 = jSONObject2;
        int i20 = prefs().getInt(KEY_ZERO_STREAK, 0);
        int i21 = z12 ? 0 : z13 ? i20 + 1 : i20;
        if (z13) {
            z = CheckHealth.zeroSuspectDecision(i21, z8, i14);
        } else {
            z = false;
        }
        result.zeroSuspect = z;
        boolean z14 = (!z12 || i13 != 0 || result.blocked || result.zeroSuspect || result.budgetExceeded) ? false : true;
        if (result.zeroSuspect) {
            String str2 = z8 ? "صفر نتائج وبنية الصفحة غير مفهومة، قد تكون بنية حراج تغيّرت؛ لم يُحتسب الفحص ناجحًا." : "صفر نتائج دون تأكيد فراغ صريح للمرة " + i21 + "، لم يُحتسب الفحص ناجحًا.";
            str = str.isEmpty() ? str2 : str + " • " + str2;
        }
        if (result.budgetExceeded) {
            String strBudget = "تجاوز الفحص حدّه الزمني وتوقف عن جلب جديد، ستكمل الدورة التالية.";
            str = str.isEmpty() ? strBudget : str + " • " + strBudget;
        }
        String str3 = (i2 <= 0 || !str.isEmpty()) ? str : "تعذّر جلب وصف " + i2 + " إعلان لتصنيفه، سيُعاد لاحقًا دون حرق الإعلان.";
        long jCurrentTimeMillis3 = System.currentTimeMillis();
        Iterator<Listing> it5 = listLoadOverflowListings.iterator();
        while (it5.hasNext()) {
            Listing next3 = it5.next();
            Iterator<Listing> it6 = it5;
            if (linkedHashMap.containsKey(next3.id)) {
                it5 = it6;
            } else {
                boolean z15 = z12;
                Map<String, Long> map6 = map5;
                if (map6.containsKey(next3.id)) {
                    map5 = map6;
                    it5 = it6;
                    z12 = z15;
                } else if (!ListingFilter.isAccessoryOnlyListing(next3)
                        && ListingFilter.isStillAgeAllowed(next3, jCurrentTimeMillis3)) {
                    refreshOverflowAge(next3, jCurrentTimeMillis3);
                    linkedHashMap.put(next3.id, next3);
                    map5 = map6;
                    it5 = it6;
                    z12 = z15;
                } else {
                    map5 = map6;
                    it5 = it6;
                    z12 = z15;
                }
            }
        }
        boolean z16 = z12;
        Map<String, Long> map7 = map5;
        for (Listing listing2 : linkedHashMap.values()) {
            JSONObject jSONObject14 = jSONObject;
            int i22 = i21;
            if (listing2.seenAt <= 0) {
                listing2.seenAt = jCurrentTimeMillis3;
            }
            i21 = i22;
            jSONObject = jSONObject14;
        }
        JSONObject jSONObject15 = jSONObject;
        int i23 = i21;
        // [1.7.10] منع إعادة نشر إعلان مغلق بتم الشراء أو عدم الشراء: مرشحون نهائيون فقط،
        // قبل matched/new والحفظ والتنبيه، وبحدود شبكة قصيرة fail-open.
        // [1.7.12] أي شيء جانبي يُستبعد قبل matched/new والحفظ والتنبيه وعدّ الجديد.
        Iterator<Listing> accessoryIterator = linkedHashMap.values().iterator();
        while (accessoryIterator.hasNext()) {
            if (ListingFilter.isAccessoryOnlyListing(accessoryIterator.next())) {
                accessoryIterator.remove();
            }
        }
        filterDuplicateReposts(linkedHashMap, result, jCurrentTimeMillis, j);
        // وصف جُلب متأخرًا داخل فلترة إعادة النشر قد يثبت أن المرشح ملحق
        // فقط: إعادة فحص أخيرة قبل matched فلا يدخل القائمة ولا الإشعار
        // ولا overflow (المشتق من matched) ولا يأخذ مكانًا من آخر 5.
        Iterator<Listing> lateAccessoryIterator = linkedHashMap.values().iterator();
        while (lateAccessoryIterator.hasNext()) {
            if (ListingFilter.isAccessoryOnlyListing(lateAccessoryIterator.next())) {
                lateAccessoryIterator.remove();
            }
        }
        result.matchedListings.addAll(linkedHashMap.values());
        result.matched = linkedHashMap.size();
        ArrayList<Listing> arrayList3 = new ArrayList<Listing>();
        boolean z17 = false;
        for (Listing listing3 : linkedHashMap.values()) {
            if (!map7.containsKey(listing3.id)) {
                if (i == 0 || listing3.edition == 0 || (listing3.edition & i) == 0) {
                    arrayList3.add(listing3);
                } else {
                    map7.put(listing3.id, Long.valueOf(jCurrentTimeMillis3));
                    z17 = true;
                }
            }
        }
        RecentListings.sortNewestFirst(arrayList3);
        result.newListings.addAll(arrayList3);
        synchronized (STORAGE_LOCK) {
            if (resetChanged(j)) {
                result.error = appendWarning(str3, "صُفّر المرئي أثناء الفحص، لم تُحفظ نتائجه وسيُعاد الفحص.");
                return result;
            }
            Set<String> setHiddenKeysLocked = hiddenKeysLocked(System.currentTimeMillis());
            filterHiddenInPlace(result.matchedListings, setHiddenKeysLocked);
            filterHiddenInPlace(arrayList3, setHiddenKeysLocked);
            filterHiddenInPlace(result.newListings, setHiddenKeysLocked);
            // إعادة فحص cache-only لالتقاط شراء/بيع حدث أثناء جلب الصور، بلا شبكة.
            // matched هي الأصل؛ نحذف نفس المفاتيح من القائمتين الفرعيتين بدل
            // إعادة بناء ملفات النصوص ثلاث مرات داخل قفل التخزين.
            HashSet<String> matchedKeysBefore = new HashSet<String>();
            for (Listing matchedListing : result.matchedListings) {
                matchedKeysBefore.add(ListingActions.keyOf(matchedListing));
            }
            result.duplicatesFiltered += filterDuplicateListCacheOnly(result.matchedListings);
            HashSet<String> matchedKeysAfter = new HashSet<String>();
            for (Listing matchedListing : result.matchedListings) {
                matchedKeysAfter.add(ListingActions.keyOf(matchedListing));
            }
            matchedKeysBefore.removeAll(matchedKeysAfter);
            if (!matchedKeysBefore.isEmpty()) {
                List<Listing> keptOverflow = ListingActions.withoutHidden(arrayList3, matchedKeysBefore);
                arrayList3.clear();
                arrayList3.addAll(keptOverflow);
                List<Listing> keptNew = ListingActions.withoutHidden(result.newListings, matchedKeysBefore);
                result.newListings.clear();
                result.newListings.addAll(keptNew);
            }
            result.matched = result.matchedListings.size();
            if (z17) {
                map = map7;
                jSONObject3 = jSONObject13;
                strAppendWarning = str3;
                saveNotifiedAt(map7, jCurrentTimeMillis3, j);
            } else {
                map = map7;
                jSONObject3 = jSONObject13;
                strAppendWarning = str3;
            }
            if (!result.matchedListings.isEmpty()) {
                saveRecent(result.matchedListings);
            }
            saveLastResults(result.matchedListings);
            syncStoredClassifications(linkedHashMap2, linkedHashMap3);
            for (Listing listing4 : result.matchedListings) {
                if (listing4.description != null && !listing4.description.trim().isEmpty()) {
                    saveDescription(listing4.id, listing4.description);
                }
            }
            saveOverflow(arrayList3, jCurrentTimeMillis3);
            filterHiddenInPlace(arrayList3, hiddenKeys(System.currentTimeMillis()));
            // قاعدة الساعتين صارمة حتى لحظة التنبيه، لا لحظة التحليل فقط.
            Iterator<Listing> ageIterator = arrayList3.iterator();
            while (ageIterator.hasNext()) {
                if (!ListingFilter.isStillAgeAllowed(ageIterator.next(), System.currentTimeMillis())) {
                    ageIterator.remove();
                }
            }
            ArrayList arrayList4 = new ArrayList();
            if (arrayList3.isEmpty() || notificationsUsable()) {
                // [1.7.13] إشعار إعلان واحد فقط: الأحدث بوقت النشر/العمر يظهر
                // بنفس ID فيستبدل السابق، وعدد الإضافي مدمج فيه. كل الجديد
                // يُعلَّم notified عند نجاح الإشعار الواحد حتى لا يعود أقدم
                // ليستبدل الأحدث؛ overflow لما تعذّر تنبيهه فعلًا فقط.
                ArrayList<Listing> eligible = new ArrayList<Listing>();
                for (Listing listing5 : arrayList3) {
                    if (!isHiddenKey(ListingActions.keyOf(listing5))) {
                        eligible.add(listing5);
                    }
                }
                List<Listing> batch = NotificationPolicy.representedBatch(eligible);
                if (!batch.isEmpty()) {
                    if (resetChanged(j)) {
                        result.notified = 0;
                        result.error = appendWarning(strAppendWarning, "صُفّر المرئي أثناء التنبيه، توقف التنبيه وسيُعاد الفحص.");
                        return result;
                    }
                    try {
                        notifyListing(batch.get(0),
                                NotificationPolicy.additionalCount(batch.size()));
                        long notifiedAt = System.currentTimeMillis();
                        for (Listing listing5 : batch) {
                            map.put(listing5.id, Long.valueOf(notifiedAt));
                        }
                        saveNotifiedAt(map, notifiedAt, j);
                        result.notified = batch.size();
                    } catch (Exception e) {
                        arrayList4.addAll(batch);
                        result.notified = 0;
                        strAppendWarning = appendWarning(strAppendWarning,
                                "تعذّر إرسال إشعار الإعلان، سيُعاد لاحقًا: " + safeMessage(e));
                    }
                }
                arrayList = arrayList3;
                map2 = map;
                strAppendWarning2 = strAppendWarning;
            } else {
                result.notificationBlocked = true;
                arrayList4.addAll(arrayList3);
                strAppendWarning2 = appendWarning(strAppendWarning, "الإشعارات غير مفعّلة، لم يُعلَّم أي إعلان منبَّهًا وسيُعاد تنبيهه عند تفعيلها.");
                arrayList = arrayList3;
                map2 = map;
            }
            Object obj = STORAGE_LOCK;
            synchronized (obj) {
                if (!resetChanged(j)) {
                    saveOverflow(arrayList4, System.currentTimeMillis());
                }
            }
            result.error = appendWarning(strAppendWarning2, this.storageWarning);
            synchronized (obj) {
                if (resetChanged(j)) {
                    return result;
                }
                JSONObject jSONObjectLoadClassifications2 = loadClassifications();
                Iterator<String> itKeys = jSONObjectLoadClassifications2.keys();
                while (itKeys.hasNext()) {
                    String next4 = itKeys.next();
                    JSONObject jSONObject16 = jSONObject3;
                    if (!jSONObject16.has(next4)) {
                        try {
                            jSONObject16.put(next4, jSONObjectLoadClassifications2.optInt(next4, 0));
                        } catch (JSONException e97) {
                            reportStorageError("تعذّر دمج تصنيف محفوظ: " + safeMessage(e97));
                        }
                    }
                    jSONObject3 = jSONObject16;
                }
                JSONObject jSONObject17 = jSONObject3;
                pruneClassifications(jSONObject17);
                pruneAttempts(jSONObject15, System.currentTimeMillis());
                Map<String, Long> map8 = map2;
                pruneNotifiedAt(map8, System.currentTimeMillis());
                Iterator<Listing> it7 = arrayList.iterator();
                int i30 = 0;
                while (it7.hasNext()) {
                    HashSet hashSet5 = hashSet3;
                    if (!hashSet5.contains(it7.next().id)) {
                        i30++;
                    }
                    hashSet3 = hashSet5;
                }
                SharedPreferences sharedPreferencesPrefs = prefs();
                SharedPreferences.Editor editorRemove = sharedPreferencesPrefs.edit().putInt(KEY_ZERO_STREAK, i23).remove(KEY_SEEN).remove(KEY_BASELINE);
                putStoredString(editorRemove, KEY_NOTIFIED_AT, notifiedAtToJson(map8));
                putStoredString(editorRemove, KEY_CLASSIFICATIONS, jSONObject17.toString());
                putStoredString(editorRemove, KEY_DESCRIPTION_ATTEMPTS, jSONObject15.toString());
                removeStoredKey(editorRemove, KEY_NOTIFIED);
                if (z14 && (sharedPreferencesPrefs.getInt(KEY_EDITION_BASELINE_MASK, 0) & 7) == i) {
                    editorRemove.remove(KEY_EDITION_BASELINE_MASK).remove(KEY_EDITION_BASELINE);
                }
                if (z16 && !result.blocked && sharedPreferencesPrefs.getLong(KEY_BLOCKED_UNTIL, 0L) <= System.currentTimeMillis()) {
                    editorRemove.remove(KEY_BLOCKED_UNTIL).putInt(KEY_BLOCK_COUNT, 0);
                }
                if (z16) {
                    editorRemove.putLong(KEY_LAST_SUCCESS, System.currentTimeMillis());
                }
                editorRemove.putLong(KEY_LAST_CHECK, System.currentTimeMillis()).putString(KEY_LAST_ERROR, result.error).putInt(KEY_CHECK_COUNT, sharedPreferencesPrefs.getInt(KEY_CHECK_COUNT, 0) + 1).putInt(KEY_NEW_COUNT, sharedPreferencesPrefs.getInt(KEY_NEW_COUNT, 0) + i30);
                if (!commitEditor(editorRemove, "حالة الفحص")) {
                    result.error = appendWarning(result.error, "تعذّر حفظ حالة الفحص على الجوال.");
                }
                return result;
            }
        }
    }

    private String blockedErrorText(long j) {
        return "حراج طلب تحققًا/حظرًا، تهدئة حتى " + formatTime12(j) + " وسيعود الرصد تلقائيًا دون أي محاولة قبلها.";
    }

    private static String appendWarning(String str, String str2) {
        if (str2 == null || str2.isEmpty()) {
            return str == null ? "" : str;
        }
        if (str == null || str.isEmpty()) {
            return str2;
        }
        return str.contains(str2) ? str : str + " • " + str2;
    }

    private static void refreshOverflowAge(Listing listing, long j) {
        if (listing.seenAt > 0 && j > listing.seenAt && listing.ageMinutes >= 0) {
            long j2 = (j - listing.seenAt) / 60000;
            if (j2 > 0) {
                listing.ageMinutes += (int) j2;
                listing.ageText = "قبل " + listing.ageMinutes + " دقيقة";
                listing.seenAt = j;
            }
        }
    }

    private boolean resetChanged(long j) {
        return prefs().getLong(KEY_RESET_AT, 0L) != j;
    }

    public void resetSeen() {
        synchronized (STORAGE_LOCK) {
            cancelListingNotifications();
            SharedPreferences.Editor resetEditor = prefs().edit().remove(KEY_NOTIFICATION_LISTING_ID).remove(KEY_NOTIFICATION_LISTING_TITLE).remove(KEY_SEEN).remove(KEY_EDITION_BASELINE_MASK).remove(KEY_EDITION_BASELINE).remove(KEY_BASELINE).remove(KEY_BLOCKED_UNTIL).putInt(KEY_BLOCK_COUNT, 0).putInt(KEY_ZERO_STREAK, 0).putLong(KEY_RESET_AT, System.currentTimeMillis()).putInt(KEY_NEW_COUNT, 0).putString(KEY_LAST_ERROR, "");
            // حذف مفتاح تالف لم تُحفظ نسخته يدمّر الأصل: يُمنع حتى نسخ ناجح.
            for (String jsonKey : new String[]{KEY_NOTIFIED, KEY_NOTIFIED_AT, KEY_OVERFLOW,
                    KEY_DESCRIPTION_ATTEMPTS, KEY_CLASSIFICATIONS, KEY_RECENT,
                    KEY_LAST_RESULTS, KEY_DESCRIPTIONS}) {
                removeStoredKey(resetEditor, jsonKey);
            }
            commitEditor(resetEditor, "تصفير المرئي");
        }
    }

    public Set<String> hiddenKeys(long j) {
        Set<String> setHiddenKeysLocked;
        synchronized (STORAGE_LOCK) {
            setHiddenKeysLocked = hiddenKeysLocked(j);
        }
        return setHiddenKeysLocked;
    }

    private Set<String> hiddenKeysLocked(long j) {
        Map<String, Long> mapLoadHiddenMapLocked = loadHiddenMapLocked();
        Map<String, Long> mapPruneHidden = ListingActions.pruneHidden(mapLoadHiddenMapLocked, j);
        if (mapPruneHidden.size() != mapLoadHiddenMapLocked.size()) {
            saveHiddenMapLocked(mapPruneHidden);
        }
        HashSet hashSet = new HashSet(mapPruneHidden.keySet());
        hashSet.addAll(ListingActions.purchaseKeys(loadPurchasesLocked()));
        return hashSet;
    }

    public boolean isHiddenKey(String str) {
        if (str == null || str.trim().isEmpty()) {
            return false;
        }
        return hiddenKeys(System.currentTimeMillis()).contains(str.trim());
    }

    private Map<String, Long> loadHiddenMapLocked() {
        LinkedHashMap linkedHashMap = new LinkedHashMap();
        JSONObject jSONObjectLoadJsonObject = loadJsonObject(KEY_HIDDEN);
        Iterator<String> itKeys = jSONObjectLoadJsonObject.keys();
        while (itKeys.hasNext()) {
            String next = itKeys.next();
            long jOptLong = jSONObjectLoadJsonObject.optLong(next, 0L);
            if (next != null && !next.trim().isEmpty() && jOptLong > 0) {
                linkedHashMap.put(next.trim(), Long.valueOf(jOptLong));
            }
        }
        return linkedHashMap;
    }

    private boolean putHiddenMap(SharedPreferences.Editor editor, Map<String, Long> map) {
        JSONObject jSONObject = new JSONObject();
        for (Map.Entry<String, Long> entry : map.entrySet()) {
            try {
                jSONObject.put(entry.getKey(), entry.getValue().longValue());
            } catch (JSONException e) {
                reportStorageError("تعذّر حفظ إعلان محذوف: " + safeMessage(e));
            }
        }
        return putStoredString(editor, KEY_HIDDEN, jSONObject.toString());
    }

    private boolean saveHiddenMapLocked(Map<String, Long> map) {
        SharedPreferences.Editor editorEdit = prefs().edit();
        if (!putHiddenMap(editorEdit, map)) {
            return false;
        }
        return commitEditor(editorEdit, "الإعلانات المحذوفة");
    }

    public List<ListingActions.Purchase> loadPurchases() {
        List<ListingActions.Purchase> listPrunePurchases;
        synchronized (STORAGE_LOCK) {
            List<ListingActions.Purchase> listLoadPurchasesLocked = loadPurchasesLocked();
            listPrunePurchases = ListingActions.prunePurchases(listLoadPurchasesLocked);
            if (listPrunePurchases.size() != listLoadPurchasesLocked.size()) {
                SharedPreferences.Editor editorEdit = prefs().edit();
                if (putPurchases(editorEdit, listPrunePurchases)) {
                    commitEditor(editorEdit, "سجل الشراء ومنع إعادة النشر");
                }
            }
        }
        return listPrunePurchases;
    }

    private List<ListingActions.Purchase> loadPurchasesLocked() {
        ArrayList arrayList = new ArrayList();
        JSONArray jSONArrayLoadJsonArray = loadJsonArray(KEY_PURCHASES);
        JSONObject jSONObjectLoadDescriptions = loadDescriptions();
        for (int i = 0; i < jSONArrayLoadJsonArray.length(); i++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayLoadJsonArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null) {
                Listing listingListingFromJson = listingFromJson(jSONObjectOptJSONObject, jSONObjectLoadDescriptions);
                long jOptLong = jSONObjectOptJSONObject.optLong("purchasedAt", 0L);
                if (!ListingActions.keyOf(listingListingFromJson).isEmpty()) {
                    // سجلات ما قبل 1.7.10 بلا status/fingerprint: شراء افتراضيًا،
                    // وبصمتها تُستكمل لاحقًا من imageUrl/العنوان/الوصف المحفوظة.
                    arrayList.add(new ListingActions.Purchase(listingListingFromJson, jOptLong,
                            jSONObjectOptJSONObject.optString("status", ListingActions.STATUS_PURCHASED),
                            jSONObjectOptJSONObject.optString("fingerprint", "")));
                }
            }
        }
        return ListingActions.prunePurchases(arrayList);
    }

    private boolean putPurchases(SharedPreferences.Editor editor, List<ListingActions.Purchase> list) {
        JSONArray jSONArray = new JSONArray();
        for (ListingActions.Purchase purchase : ListingActions.prunePurchases(list)) {
            JSONObject json = toJson(purchase.listing);
            try {
                json.put("purchasedAt", purchase.purchasedAt);
                json.put("status", purchase.status);
                json.put("fingerprint", purchase.fingerprint == null ? "" : purchase.fingerprint);
            } catch (JSONException e) {
                reportStorageError("تعذّر حفظ وقت إغلاق إعلان: " + safeMessage(e));
            }
            jSONArray.put(json);
        }
        return putStoredString(editor, KEY_PURCHASES, jSONArray.toString());
    }

    public ListingActions.Purchase findPurchase(String str) {
        String strKeyOfId = ListingActions.keyOfId(str);
        if (strKeyOfId.isEmpty()) {
            return null;
        }
        for (ListingActions.Purchase purchase : loadPurchases()) {
            if (strKeyOfId.equals(ListingActions.keyOf(purchase.listing))) {
                return purchase;
            }
        }
        return null;
    }

    public boolean markPurchased(Listing listing, long j) {
        return markClosed(listing, j, ListingActions.STATUS_PURCHASED);
    }

    public boolean markNotPurchased(Listing listing, long j) {
        return markClosed(listing, j, ListingActions.STATUS_NOT_PURCHASED);
    }

    /**
     * الزرّان القديمّان فقط، «تم الشراء» و«عدم الشراء»: كلاهما يحفظ سجلًا
     * مغلقًا دائمًا (حتى يحذفه المستخدم) لأن الصفقة إما تمت شراءً أو لم تتم؛
     * الشراء وحده يظهر في «سجل الشراء»، وعدم الشراء يبقى داخليًا ببصمته
     * ويخفي الإعلان الأصلي، ثم يلتقط بصمة صورته الرئيسية في الخلفية حتى
     * لا تعود إعادة نشره برقم جديد. لا حظر لحساب البائع.
     */
    private boolean markClosed(Listing listing, long j, String status) {
        boolean zCommitEditor;
        String strKeyOf = ListingActions.keyOf(listing);
        if (strKeyOf.isEmpty()) {
            return false;
        }
        if (j <= 0) {
            j = System.currentTimeMillis();
        }
        synchronized (STORAGE_LOCK) {
            sanitizeListingUrls(listing);
            if (listing.description == null || listing.description.trim().isEmpty()) {
                String stored = loadDescriptions().optString(listing.id, "");
                if (stored != null && !stored.trim().isEmpty()) {
                    listing.description = stored.trim();
                }
            }
            List<ListingActions.Purchase> listAddPurchase =
                    ListingActions.addClosed(loadPurchasesLocked(), listing, j, status);
            Map<String, Long> mapHide = ListingActions.hide(loadHiddenMapLocked(), strKeyOf, j);
            SharedPreferences.Editor editorEdit = prefs().edit();
            if (!putPurchases(editorEdit, listAddPurchase)
                    || !putHiddenMap(editorEdit, mapHide)) {
                // أصل تالف لم تُحفظ نسخته: لا نكتب فوقه ولا ندّعي نجاح
                // الإغلاق؛ يبقى الإعلان ظاهرًا ليُعاد بعد إصلاح التخزين.
                return false;
            }
            putListingsWithout(editorEdit, KEY_RECENT, strKeyOf);
            putListingsWithout(editorEdit, KEY_LAST_RESULTS, strKeyOf);
            putListingsWithout(editorEdit, KEY_OVERFLOW, strKeyOf);
            zCommitEditor = commitEditor(editorEdit, "سجل الشراء ومنع إعادة النشر");
        }
        if (zCommitEditor) {
            cancelDisplayedNotificationIfMatches(listing.id);
            scheduleFingerprintCapture(strKeyOf, listing.imageUrl);
        }
        return zCommitEditor;
    }

    /** التقاط بصمة سجل مغلق خارج خيط الواجهة؛ فشله لا يلغي إغلاق الإعلان. */
    private void scheduleFingerprintCapture(final String listingKey, final String imageUrl) {
        if (listingKey == null || listingKey.isEmpty()
                || imageUrl == null || !UrlPolicy.isAllowedImageUrl(imageUrl)) {
            return;
        }
        try {
            FINGERPRINT_EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    DuplicateGuard.Fingerprint fingerprint = fetchImageFingerprint(
                            imageUrl, System.currentTimeMillis() + 8000L);
                    if (fingerprint == null) {
                        return;
                    }
                    boolean changed = false;
                    synchronized (STORAGE_LOCK) {
                        List<ListingActions.Purchase> purchases = loadPurchasesLocked();
                        for (ListingActions.Purchase purchase : purchases) {
                            if (listingKey.equals(ListingActions.keyOf(purchase.listing))
                                    && DuplicateGuard.normalizeImageKey(purchase.listing.imageUrl)
                                            .equals(fingerprint.imageKey)) {
                                purchase.fingerprint = fingerprint.encode();
                                changed = true;
                            }
                        }
                        if (changed) {
                            SharedPreferences.Editor editor = prefs().edit();
                            if (putPurchases(editor, purchases)) {
                                putImageFingerprintCache(editor, fingerprint);
                                commitEditor(editor, "بصمة إعلان مغلق");
                            }
                        }
                    }
                    if (changed) {
                        // خارج قفل التخزين: قد يجلب صور مرشحين محفوظين بحدود قصيرة.
                        purgeStoredDuplicateReposts();
                    }
                }
            });
        } catch (Exception ignored) {
            // البصمة تُستكمل لاحقًا عند أول مرشح محتمل؛ لا نكسر إجراء المستخدم.
        }
    }

    public boolean hideListing(Listing listing) {
        boolean zCommitEditor;
        String strKeyOf = ListingActions.keyOf(listing);
        if (strKeyOf.isEmpty()) {
            return false;
        }
        long jCurrentTimeMillis = System.currentTimeMillis();
        synchronized (STORAGE_LOCK) {
            Map<String, Long> mapHide = ListingActions.hide(loadHiddenMapLocked(), strKeyOf, jCurrentTimeMillis);
            SharedPreferences.Editor editorEdit = prefs().edit();
            if (!putHiddenMap(editorEdit, mapHide)) {
                return false;
            }
            putListingsWithout(editorEdit, KEY_RECENT, strKeyOf);
            putListingsWithout(editorEdit, KEY_LAST_RESULTS, strKeyOf);
            putListingsWithout(editorEdit, KEY_OVERFLOW, strKeyOf);
            zCommitEditor = commitEditor(editorEdit, "حذف الإعلان");
        }
        if (zCommitEditor) {
            cancelDisplayedNotificationIfMatches(listing.id);
        }
        return zCommitEditor;
    }

    public boolean deletePurchase(String str) {
        boolean zCommitEditor;
        String strKeyOfId = ListingActions.keyOfId(str);
        if (strKeyOfId.isEmpty()) {
            return false;
        }
        long jCurrentTimeMillis = System.currentTimeMillis();
        synchronized (STORAGE_LOCK) {
            List<ListingActions.Purchase> listRemovePurchase = ListingActions.removePurchase(loadPurchasesLocked(), strKeyOfId);
            Map<String, Long> mapHide = ListingActions.hide(loadHiddenMapLocked(), strKeyOfId, jCurrentTimeMillis);
            SharedPreferences.Editor editorEdit = prefs().edit();
            if (!putPurchases(editorEdit, listRemovePurchase)
                    || !putHiddenMap(editorEdit, mapHide)) {
                return false;
            }
            putListingsWithout(editorEdit, KEY_RECENT, strKeyOfId);
            putListingsWithout(editorEdit, KEY_LAST_RESULTS, strKeyOfId);
            putListingsWithout(editorEdit, KEY_OVERFLOW, strKeyOfId);
            zCommitEditor = commitEditor(editorEdit, "حذف سجل وإلغاء منع إعادة النشر");
        }
        if (zCommitEditor) {
            cancelDisplayedNotificationIfMatches(str);
        }
        return zCommitEditor;
    }

    /**
     * إزالة إعادة نشر إعلان اشتراه/باعه المستخدم من المرشحين النهائيين فقط،
     * قبل الحفظ والتنبيه. لا تُضاف إعادة النشر إلى hidden: حذف السجل
     * يلغي البصمة فيعود الإعلان في الفحص التالي إن كان ما زال ضمن ساعتين.
     * أي فشل صورة/وصف fail-open. مرحلة الشبكة قصيرة ومحدودة ولا تبدأ إن
     * اقتربت ميزانية الفحص (90 ثانية) من النفاد.
     */
    private void filterDuplicateReposts(LinkedHashMap<String, Listing> matched,
                                        Result result, long checkStartedAt, long resetAt) {
        if (matched == null || matched.isEmpty()) {
            return;
        }
        List<Listing> candidates = new ArrayList<Listing>(matched.values());
        int before = candidates.size();
        int removed = filterDuplicateList(candidates, true, checkStartedAt, resetAt, result, null);
        // removed يعدّ إعادة النشر فقط؛ ملحق ثبت بوصف متأخر يُزال أيضًا
        // دون تضخيم عدّاد التكرار، لذا إعادة البناء عند أي نقصان.
        if (candidates.size() != before) {
            matched.clear();
            for (Listing listing : candidates) {
                matched.put(listing.id, listing);
            }
            result.duplicatesFiltered += removed;
        }
    }

    /** نسخة cache-only داخل قفل التخزين/عند قراءة القوائم: بلا أي شبكة. */
    private int filterDuplicateListCacheOnly(List<Listing> candidates) {
        return filterDuplicateList(candidates, false, 0L, -1L, null, null);
    }

    private int filterDuplicateList(List<Listing> candidates, boolean allowNetwork,
                                    long checkStartedAt, long resetAt, Result result,
                                    Set<String> removedIds) {
        if (candidates == null || candidates.isEmpty()) {
            return 0;
        }
        List<ListingActions.Purchase> closed = loadPurchases();
        // لا خروج مبكر عند غياب سجلات مغلقة: وصف محفوظ/متأخر يثبت ملحقًا
        // فقط يجب أن يُزيل المرشح من matched/purge/overflow حتى بلا تكرار.
        long phaseDeadline = System.currentTimeMillis() + 8000L;
        if (checkStartedAt > 0) {
            phaseDeadline = Math.min(phaseDeadline, checkStartedAt + 75000L);
            if (System.currentTimeMillis() > checkStartedAt + 70000L) {
                allowNetwork = false;
            }
        }
        List<DuplicateGuard.TextProfile> closedProfiles = new ArrayList<DuplicateGuard.TextProfile>();
        for (ListingActions.Purchase purchase : closed) {
            closedProfiles.add(DuplicateGuard.textProfile(purchase.listing));
        }
        JSONObject storedDescriptions = loadDescriptions();
        JSONObject cache = closed.isEmpty() ? new JSONObject()
                : loadJsonObject(KEY_IMAGE_FP_CACHE);
        boolean cacheChanged = false;
        boolean purchasesChanged = false;
        int imageFetches = 0;
        int sourceFetches = 0;
        int descriptionFetches = 0;
        int removed = 0;
        Iterator<Listing> iterator = candidates.iterator();
        while (iterator.hasNext()) {
            Listing candidate = iterator.next();
            if (candidate != null && (candidate.description == null
                    || candidate.description.trim().isEmpty())) {
                String storedDescription = storedDescriptions.optString(candidate.id, "");
                if (storedDescription != null && !storedDescription.trim().isEmpty()) {
                    candidate.description = storedDescription.trim();
                }
            }
            if (candidate != null && ListingFilter.isAccessoryOnlyListing(candidate)) {
                // الوصف المحفوظ المدمج للتو قد يثبت ملحقًا فقط.
                if (removedIds != null) {
                    removedIds.add(ListingActions.keyOf(candidate));
                }
                iterator.remove();
                continue;
            }
            if (candidate == null || candidate.imageUrl == null
                    || !UrlPolicy.isAllowedImageUrl(candidate.imageUrl)) {
                continue;
            }
            // مصفاة نصية أولًا: لا تنزيل صورة إن كان الإخفاء مستحيلًا نصيًا،
            // إلا عند ضعف دليل النص (وصف غائب) حيث قد يحسمه جلب وصف واحد.
            List<ListingActions.Purchase> potential = new ArrayList<ListingActions.Purchase>();
            List<DuplicateGuard.TextProfile> potentialProfiles = new ArrayList<DuplicateGuard.TextProfile>();
            DuplicateGuard.TextProfile candidateProfile = DuplicateGuard.textProfile(candidate);
            String candidateImageKey = DuplicateGuard.normalizeImageKey(candidate.imageUrl);
            for (int closedIndex = 0; closedIndex < closed.size(); closedIndex++) {
                ListingActions.Purchase purchase = closed.get(closedIndex);
                DuplicateGuard.TextProfile sourceProfile = closedProfiles.get(closedIndex);
                if (ListingActions.keyOf(purchase.listing).equals(ListingActions.keyOf(candidate))) {
                    continue;
                }
                boolean exactUrl = candidateImageKey.equals(
                        DuplicateGuard.normalizeImageKey(purchase.listing.imageUrl));
                double text = DuplicateGuard.textSimilarity(sourceProfile, candidateProfile);
                if (exactUrl || text >= 0.42
                        || (DuplicateGuard.textEvidenceWeak(sourceProfile, candidateProfile) && text >= 0.20)) {
                    potential.add(purchase);
                    potentialProfiles.add(sourceProfile);
                }
            }
            if (potential.isEmpty()) {
                continue;
            }
            DuplicateGuard.Fingerprint candidateFp = cachedFingerprint(cache, candidate.imageUrl);
            if (candidateFp == null && allowNetwork && imageFetches < MAX_DUPLICATE_IMAGE_FETCHES_PER_CHECK
                    && System.currentTimeMillis() < phaseDeadline
                    && !imageFingerprintFailureRecent(cache, candidate.imageUrl)) {
                imageFetches++;
                candidateFp = fetchImageFingerprint(candidate.imageUrl,
                        Math.min(phaseDeadline, System.currentTimeMillis() + 3000L));
                if (candidateFp != null) {
                    putImageFingerprintCache(cache, candidateFp);
                } else {
                    putImageFingerprintFailure(cache, candidate.imageUrl);
                }
                cacheChanged = true;
            }
            if (candidateFp == null) {
                continue; // fail-open
            }
            boolean duplicate = false;
            boolean lateAccessory = false;
            for (int potentialIndex = 0; potentialIndex < potential.size(); potentialIndex++) {
                ListingActions.Purchase purchase = potential.get(potentialIndex);
                DuplicateGuard.TextProfile sourceProfile = potentialProfiles.get(potentialIndex);
                DuplicateGuard.Fingerprint sourceFp = DuplicateGuard.Fingerprint.decode(
                        purchase.listing.imageUrl, purchase.fingerprint);
                if (sourceFp == null) {
                    sourceFp = cachedFingerprint(cache, purchase.listing.imageUrl);
                    if (sourceFp != null) {
                        purchase.fingerprint = sourceFp.encode();
                        purchasesChanged = true;
                    }
                }
                if (sourceFp == null && allowNetwork
                        && sourceFetches < MAX_DUPLICATE_SOURCE_FETCHES_PER_CHECK
                        && imageFetches < MAX_DUPLICATE_IMAGE_FETCHES_PER_CHECK
                        && System.currentTimeMillis() < phaseDeadline
                        && purchase.listing.imageUrl != null
                        && UrlPolicy.isAllowedImageUrl(purchase.listing.imageUrl)
                        && !imageFingerprintFailureRecent(cache, purchase.listing.imageUrl)) {
                    // استكمال سجلات شراء قديمة بلا بصمة، عند وجود مرشح محتمل فقط.
                    sourceFetches++;
                    imageFetches++;
                    sourceFp = fetchImageFingerprint(purchase.listing.imageUrl,
                            Math.min(phaseDeadline, System.currentTimeMillis() + 3000L));
                    if (sourceFp != null) {
                        purchase.fingerprint = sourceFp.encode();
                        purchasesChanged = true;
                        putImageFingerprintCache(cache, sourceFp);
                    } else {
                        putImageFingerprintFailure(cache, purchase.listing.imageUrl);
                    }
                    cacheChanged = true;
                }
                if (sourceFp == null) {
                    continue; // fail-open لهذا السجل
                }
                DuplicateGuard.Match match = DuplicateGuard.compare(
                        purchase.listing, sourceFp, sourceProfile,
                        candidate, candidateFp, candidateProfile);
                boolean candidateDescEmpty = candidate.description == null
                        || candidate.description.trim().isEmpty();
                boolean sourceDescEmpty = purchase.listing.description == null
                        || purchase.listing.description.trim().isEmpty();
                if (!match.duplicate && match.possibleNeedsDescription && allowNetwork
                        && descriptionFetches < MAX_DUPLICATE_DESCRIPTION_FETCHES_PER_CHECK
                        && System.currentTimeMillis() < phaseDeadline
                        && blockedUntil() <= System.currentTimeMillis()
                        && (result == null || !result.blocked)
                        && (candidateDescEmpty || sourceDescEmpty)) {
                    descriptionFetches++;
                    Listing descriptionTarget = candidateDescEmpty ? candidate : purchase.listing;
                    try {
                        String fetched = fetchDescriptionWithinCheck(descriptionTarget,
                                Math.min(phaseDeadline, System.currentTimeMillis() + 5000L));
                        if (fetched != null && !fetched.trim().isEmpty()) {
                            descriptionTarget.description = fetched.trim();
                            saveDescription(descriptionTarget.id, descriptionTarget.description);
                            if (descriptionTarget == candidate
                                    && ListingFilter.isAccessoryOnlyListing(candidate)) {
                                // وصف متأخر أثبت ملحقًا فقط: يُزال قبل
                                // matched/الإشعار، ولا يُحسب إعادة نشر.
                                lateAccessory = true;
                                break;
                            }
                            if (descriptionTarget == candidate) {
                                candidateProfile = DuplicateGuard.textProfile(candidate);
                            } else {
                                sourceProfile = DuplicateGuard.textProfile(purchase.listing);
                            }
                            match = DuplicateGuard.compare(
                                    purchase.listing, sourceFp, sourceProfile,
                                    candidate, candidateFp, candidateProfile);
                        }
                    } catch (BlockedException blocked) {
                        // نحترم حظر حراج للفحوصات التالية، لكن الإعلان الحالي يظهر.
                        long cooldownUntil = recordBlocked(blocked, resetAt);
                        allowNetwork = false;
                        if (result != null) {
                            result.blocked = true;
                            result.cooldownUntil = cooldownUntil;
                            result.error = appendWarning(result.error, blockedErrorText(cooldownUntil));
                        }
                    } catch (Exception ignored) {
                        // fail-open: فشل الوصف لا يخفي إعلانًا ولا يكسر الفحص.
                    }
                }
                if (match.duplicate) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate || lateAccessory) {
                if (removedIds != null) {
                    removedIds.add(ListingActions.keyOf(candidate));
                }
                iterator.remove();
                if (duplicate) {
                    removed++;
                }
            }
        }
        if (cacheChanged || purchasesChanged) {
            synchronized (STORAGE_LOCK) {
                if (resetAt < 0 || !resetChanged(resetAt)) {
                    SharedPreferences.Editor editor = prefs().edit();
                    if (cacheChanged) {
                        JSONObject mergedCache = loadJsonObject(KEY_IMAGE_FP_CACHE);
                        Iterator<String> cacheKeys = cache.keys();
                        while (cacheKeys.hasNext()) {
                            String cacheKey = cacheKeys.next();
                            JSONObject incoming = cache.optJSONObject(cacheKey);
                            JSONObject existing = mergedCache.optJSONObject(cacheKey);
                            long incomingAt = incoming == null ? 0L : incoming.optLong("at", 0L);
                            long existingAt = existing == null ? 0L : existing.optLong("at", 0L);
                            if (incoming != null && incomingAt >= existingAt) {
                                try {
                                    mergedCache.put(cacheKey, incoming);
                                } catch (JSONException e) {
                                    reportStorageError("تعذّر دمج بصمة صورة: " + safeMessage(e));
                                }
                            }
                        }
                        pruneImageFingerprintCache(mergedCache);
                        putStoredString(editor, KEY_IMAGE_FP_CACHE, mergedCache.toString());
                    }
                    if (purchasesChanged) {
                        // لا نكتب لقطة قديمة فوق سجل حُذف/أُضيف أثناء جلب الصور:
                        // ندمج البصمات فقط في السجلات ما زالت موجودة.
                        List<ListingActions.Purchase> current = loadPurchasesLocked();
                        boolean merged = false;
                        for (ListingActions.Purchase updated : closed) {
                            if (updated.fingerprint == null || updated.fingerprint.isEmpty()) {
                                continue;
                            }
                            for (ListingActions.Purchase existing : current) {
                                if (ListingActions.keyOf(existing.listing)
                                        .equals(ListingActions.keyOf(updated.listing))
                                        && (existing.fingerprint == null || existing.fingerprint.isEmpty())) {
                                    existing.fingerprint = updated.fingerprint;
                                    merged = true;
                                }
                            }
                        }
                        if (merged) {
                            putPurchases(editor, current);
                        }
                    }
                    commitEditor(editor, "بصمات إعادة النشر");
                }
            }
        }
        return removed;
    }

    /** بعد التقاط بصمة شراء/بيع: إزالة إعادة نشر موجودة أصلًا في القوائم المحفوظة. */
    private void purgeStoredDuplicateReposts() {
        List<Listing> stored = new ArrayList<Listing>();
        HashSet<String> storedKeys = new HashSet<String>();
        for (String key : new String[]{KEY_RECENT, KEY_LAST_RESULTS, KEY_OVERFLOW}) {
            for (Listing listing : loadListingsRaw(key)) {
                if (storedKeys.add(ListingActions.keyOf(listing))) {
                    stored.add(listing);
                }
            }
        }
        if (stored.isEmpty()) {
            return;
        }
        HashSet<String> removedIds = new HashSet<String>();
        filterDuplicateList(stored, true, 0L, -1L, null, removedIds);
        if (removedIds.isEmpty()) {
            return;
        }
        synchronized (STORAGE_LOCK) {
            SharedPreferences.Editor editor = prefs().edit();
            for (String key : new String[]{KEY_RECENT, KEY_LAST_RESULTS, KEY_OVERFLOW}) {
                List<Listing> current = ListingActions.withoutHidden(loadListingsRaw(key), removedIds);
                putStoredString(editor, key, listingsToJson(current));
            }
            commitEditor(editor, "إزالة إعادة نشر محفوظة");
        }
    }

    private static String imageCacheKey(String imageUrl) {
        String normalized = DuplicateGuard.normalizeImageKey(imageUrl);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(normalized.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                sb.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(normalized.hashCode());
        }
    }

    private DuplicateGuard.Fingerprint cachedFingerprint(JSONObject cache, String imageUrl) {
        if (cache == null || imageUrl == null || imageUrl.isEmpty()) {
            return null;
        }
        JSONObject entry = cache.optJSONObject(imageCacheKey(imageUrl));
        if (entry == null) {
            return null;
        }
        return DuplicateGuard.Fingerprint.decode(imageUrl, entry.optString("fp", ""));
    }

    private boolean imageFingerprintFailureRecent(JSONObject cache, String imageUrl) {
        if (cache == null || imageUrl == null) {
            return false;
        }
        JSONObject entry = cache.optJSONObject(imageCacheKey(imageUrl));
        long failedAt = entry == null ? 0L : entry.optLong("failAt", 0L);
        return failedAt > 0 && System.currentTimeMillis() - failedAt < IMAGE_FP_FAILURE_RETRY_MS;
    }

    private void putImageFingerprintCache(JSONObject cache, DuplicateGuard.Fingerprint fingerprint) {
        if (cache == null || fingerprint == null || fingerprint.imageKey.isEmpty()) {
            return;
        }
        try {
            JSONObject entry = new JSONObject();
            entry.put("fp", fingerprint.encode());
            entry.put("at", System.currentTimeMillis());
            cache.put(imageCacheKey(fingerprint.imageKey), entry);
        } catch (JSONException e) {
            reportStorageError("تعذّر حفظ بصمة صورة: " + safeMessage(e));
        }
    }

    private void putImageFingerprintCache(SharedPreferences.Editor editor,
                                          DuplicateGuard.Fingerprint fingerprint) {
        JSONObject cache = loadJsonObject(KEY_IMAGE_FP_CACHE);
        putImageFingerprintCache(cache, fingerprint);
        pruneImageFingerprintCache(cache);
        putStoredString(editor, KEY_IMAGE_FP_CACHE, cache.toString());
    }

    private void putImageFingerprintFailure(JSONObject cache, String imageUrl) {
        if (cache == null || imageUrl == null || imageUrl.isEmpty()) {
            return;
        }
        try {
            JSONObject entry = new JSONObject();
            entry.put("failAt", System.currentTimeMillis());
            entry.put("at", System.currentTimeMillis());
            cache.put(imageCacheKey(imageUrl), entry);
        } catch (JSONException e) {
            reportStorageError("تعذّر حفظ فشل بصمة صورة: " + safeMessage(e));
        }
    }

    private void pruneImageFingerprintCache(JSONObject cache) {
        if (cache == null) {
            return;
        }
        long now = System.currentTimeMillis();
        List<String> keys = new ArrayList<String>();
        Iterator<String> iterator = cache.keys();
        while (iterator.hasNext()) {
            String key = iterator.next();
            JSONObject entry = cache.optJSONObject(key);
            long at = entry == null ? 0L : entry.optLong("at", 0L);
            if (at <= 0 || now - at > 30L * 24L * 60L * 60L * 1000L) {
                iterator.remove();
            } else {
                keys.add(key);
            }
        }
        if (keys.size() > MAX_IMAGE_FP_CACHE) {
            Collections.sort(keys, new Comparator<String>() {
                @Override
                public int compare(String a, String b) {
                    JSONObject entryA = cache.optJSONObject(a);
                    JSONObject entryB = cache.optJSONObject(b);
                    long atA = entryA == null ? 0L : entryA.optLong("at", 0L);
                    long atB = entryB == null ? 0L : entryB.optLong("at", 0L);
                    return Long.compare(atA, atB);
                }
            });
            for (int i = 0; i < keys.size() - MAX_IMAGE_FP_CACHE; i++) {
                cache.remove(keys.get(i));
            }
        }
    }

    /**
     * تنزيل صورة رئيسية واحدة بحدود صارمة وفكّها مصغرة. أي فشل يعيد null.
     * 403/429 على مضيف الصور لا يفعّل تهدئة رصد حراج.
     */
    private DuplicateGuard.Fingerprint fetchImageFingerprint(String imageUrl, long deadline) {
        if (imageUrl == null || !UrlPolicy.isAllowedImageUrl(imageUrl)) {
            return null;
        }
        String url = imageUrl;
        for (int redirect = 0; redirect <= 3; redirect++) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 250 || Thread.currentThread().isInterrupted()) {
                return null;
            }
            if (!UrlPolicy.isAllowedImageUrl(url)) {
                return null;
            }
            HttpURLConnection connection = null;
            InputStream in = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout((int) Math.min(2000L, remaining));
                connection.setReadTimeout((int) Math.min(3000L, remaining));
                connection.setRequestProperty("User-Agent", userAgent());
                connection.setRequestProperty("Accept", "image/*");
                int responseCode = connection.getResponseCode();
                if (responseCode == 301 || responseCode == 302 || responseCode == 303
                        || responseCode == 307 || responseCode == 308) {
                    if (redirect == 3) {
                        return null;
                    }
                    String location = connection.getHeaderField("Location");
                    if (location == null || location.trim().isEmpty()) {
                        return null;
                    }
                    url = new URL(new URL(url), location.trim()).toString();
                    continue;
                }
                if (responseCode != 200) {
                    return null;
                }
                if (connection.getContentLengthLong() > MAX_IMAGE_FP_BYTES) {
                    return null;
                }
                in = connection.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    if (out.size() + read > MAX_IMAGE_FP_BYTES
                            || System.currentTimeMillis() > deadline
                            || Thread.currentThread().isInterrupted()) {
                        return null;
                    }
                    out.write(buffer, 0, read);
                }
                return fingerprintFromImageBytes(imageUrl, out.toByteArray());
            } catch (Exception e) {
                return null;
            } finally {
                closeQuietly(in);
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
        return null;
    }

    private DuplicateGuard.Fingerprint fingerprintFromImageBytes(String imageUrl, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        Bitmap bitmap = null;
        Bitmap oriented = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth < 32 || bounds.outHeight < 32
                    || bounds.outWidth > 12000 || bounds.outHeight > 12000
                    || (long) bounds.outWidth * bounds.outHeight > 16000000L) {
                return null;
            }
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            if (bitmap == null || bitmap.getWidth() < 8 || bitmap.getHeight() < 8) {
                return null;
            }
            oriented = applyExifOrientation(bitmap, bytes);
            Bitmap source = oriented == null ? bitmap : oriented;
            int width = source.getWidth();
            int height = source.getHeight();
            int[] pixels = new int[width * height];
            source.getPixels(pixels, 0, width, 0, 0, width, height);
            return DuplicateGuard.fromPixels(imageUrl, pixels, width, height);
        } catch (Exception e) {
            return null;
        } finally {
            if (oriented != null && oriented != bitmap) {
                oriented.recycle();
            }
            if (bitmap != null) {
                bitmap.recycle();
            }
        }
    }

    private Bitmap applyExifOrientation(Bitmap bitmap, byte[] bytes) {
        try {
            android.media.ExifInterface exif = new android.media.ExifInterface(
                    new java.io.ByteArrayInputStream(bytes));
            int orientation = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL);
            android.graphics.Matrix matrix = new android.graphics.Matrix();
            switch (orientation) {
                case android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                    matrix.postScale(-1, 1);
                    break;
                case android.media.ExifInterface.ORIENTATION_ROTATE_180:
                    matrix.postRotate(180);
                    break;
                case android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL:
                    matrix.postScale(1, -1);
                    break;
                case android.media.ExifInterface.ORIENTATION_TRANSPOSE:
                    matrix.postRotate(90);
                    matrix.postScale(-1, 1);
                    break;
                case android.media.ExifInterface.ORIENTATION_ROTATE_90:
                    matrix.postRotate(90);
                    break;
                case android.media.ExifInterface.ORIENTATION_TRANSVERSE:
                    matrix.postRotate(270);
                    matrix.postScale(-1, 1);
                    break;
                case android.media.ExifInterface.ORIENTATION_ROTATE_270:
                    matrix.postRotate(270);
                    break;
                default:
                    return null;
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (Exception e) {
            return null;
        }
    }

    private void putListingsWithout(SharedPreferences.Editor editor, String str, String str2) {
        putStoredString(editor, str, listingsToJson(ListingActions.removeByKey(loadListingsRaw(str), str2)));
    }

    private static void filterHiddenInPlace(List<Listing> list, Set<String> set) {
        if (list == null || set == null || set.isEmpty()) {
            return;
        }
        List<Listing> listWithoutHidden = ListingActions.withoutHidden(list, set);
        list.clear();
        list.addAll(listWithoutHidden);
    }

    public List<String> searchUrls(JSONObject jSONObject) {
        ArrayList arrayList = new ArrayList();
        String strTrim = jSONObject.optString("keyword", "سوني 5").trim();
        String strTrim2 = jSONObject.optString("city", "الدمام").trim();
        if (ListingFilter.isPs5Keyword(strTrim) && "الدمام".equals(strTrim2)) {
            for (String str : ListingFilter.ps5SearchQueries(prefs().getInt(KEY_CHECK_COUNT, 0))) {
                arrayList.add(searchUrl(str, strTrim2));
            }
        } else {
            arrayList.add(searchUrl(strTrim, strTrim2));
        }
        return arrayList;
    }

    public static String searchUrl(String str, String str2) {
        if ("الدمام".equals(str2)) {
            return "https://haraj.com.sa/search/" + encode(str) + "/city/" + encode("الشرقيه") + "/" + encode("الدمام");
        }
        return "https://haraj.com.sa/search/" + encode(str + " " + str2);
    }

    private static String encode(String str) {
        try {
            return URLEncoder.encode(str, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return Uri.encode(str);
        }
    }

    private void sanitizeListingUrls(Listing listing) {
        if (listing == null) {
            return;
        }
        if (listing.url != null && !listing.url.isEmpty() && !UrlPolicy.isAllowedListingUrl(listing.id, listing.url)) {
            String strCanonicalListingUrl = (listing.id == null || listing.id.isEmpty()) ? "" : UrlPolicy.canonicalListingUrl(listing.id);
            if (strCanonicalListingUrl == null || !UrlPolicy.isAllowedListingUrl(listing.id, strCanonicalListingUrl)) {
                strCanonicalListingUrl = "";
            }
            listing.url = strCanonicalListingUrl;
        }
        if (listing.imageUrl != null && !listing.imageUrl.isEmpty() && !UrlPolicy.isAllowedImageUrl(listing.imageUrl)) {
            listing.imageUrl = "";
        }
    }

    private static class BlockedException extends RuntimeException {
        final long cooldownMs;

        BlockedException(String str, long j) {
            super(str);
            this.cooldownMs = j;
        }
    }

    private static class HttpStatusException extends Exception {
        HttpStatusException(String str) {
            super(str);
        }
    }

    private static class BudgetExceededException extends RuntimeException {
        BudgetExceededException() {
            super("تجاوز الفحص حدّه الزمني");
        }
    }

    private BlockedException blockedException(String str) {
        return new BlockedException(str, CheckHealth.cooldownMs(prefs().getInt(KEY_BLOCK_COUNT, 0) + 1));
    }

    private long recordBlocked(BlockedException blockedException, long j) {
        long jCurrentTimeMillis = System.currentTimeMillis() + Math.max(0L, blockedException.cooldownMs);
        synchronized (STORAGE_LOCK) {
            if (j >= 0) {
                if (resetChanged(j)) {
                    return jCurrentTimeMillis;
                }
            }
            SharedPreferences sharedPreferencesPrefs = prefs();
            commitEditor(sharedPreferencesPrefs.edit().putLong(KEY_BLOCKED_UNTIL, jCurrentTimeMillis).putInt(KEY_BLOCK_COUNT, sharedPreferencesPrefs.getInt(KEY_BLOCK_COUNT, 0) + 1).putString(KEY_LAST_ERROR, blockedErrorText(jCurrentTimeMillis)), "تهدئة الحظر");
            return jCurrentTimeMillis;
        }
    }

    private String fetchSearchWithRetry(String str, long j) throws Exception {
        int i = 0;
        while (true) {
            long jCurrentTimeMillis = System.currentTimeMillis();
            if (CheckHealth.checkBudgetExceeded(j, jCurrentTimeMillis)) {
                throw new BudgetExceededException();
            }
            try {
                return fetch(str, "حراج ردّ بـ %d (حظر/حد طلبات).", Math.min(jCurrentTimeMillis + 15000, 90000 + j));
            } catch (BlockedException e) {
                throw e;
            } catch (BudgetExceededException e2) {
                throw e2;
            } catch (HttpStatusException e3) {
                throw e3;
            } catch (Exception e4) {
                boolean z = isInterruption(e4) || Thread.currentThread().isInterrupted();
                if (CheckHealth.isCertificateError(e4)) {
                    throw e4;
                }
                if (!CheckHealth.shouldRetry(i, false, z)) {
                    throw e4;
                }
                long jRemainingMs = CheckHealth.remainingMs(j, System.currentTimeMillis());
                if (jRemainingMs < 5000) {
                    throw e4;
                }
                Thread.sleep(Math.min(1500L, jRemainingMs - 3000));
                i++;
            }
        }
    }

    // [تعليق مضاف في الاسترجاع] جلب صفحة حراج واحدة مع إعادة توجيه يدوية
    // محروسة بـUrlPolicy، ومهلة إجمالية، وحد حجم 4MB، وفك gzip.
    private String fetch(String str, String str2, long j) throws Exception {
        int redirects = 0;
        String url = str;
        while (UrlPolicy.isAllowedHarajUrl(url)) {
            long remaining = j - System.currentTimeMillis();
            if (remaining <= 0) {
                throw new IOException("تجاوز جلب الصفحة حدّه الزمني");
            }
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            activeConnection = connection;
            boolean streamClosed = false;
            try {
                connection.setConnectTimeout((int) Math.min(8000L, remaining));
                connection.setReadTimeout((int) Math.min(10000L, remaining));
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("User-Agent", userAgent());
                connection.setRequestProperty("Accept", "text/html");
                connection.setRequestProperty("Accept-Language", "ar-SA,ar;q=0.9");
                connection.setRequestProperty("Accept-Encoding", "gzip");
                int responseCode = connection.getResponseCode();
                if (responseCode == 301 || responseCode == 302 || responseCode == 303
                        || responseCode == 307 || responseCode == 308) {
                    String location = connection.getHeaderField("Location");
                    closeQuietly(connection.getErrorStream());
                    if (location == null || location.trim().isEmpty()) {
                        throw new HttpStatusException("HTTP " + responseCode + " دون وجهة توجيه");
                    }
                    if (redirects >= 3) {
                        throw new IOException("توجيهات كثيرة من حراج، توقف الجلب.");
                    }
                    url = new URL(new URL(url), location.trim()).toString();
                    if (!UrlPolicy.isAllowedHarajUrl(url)) {
                        throw new IOException("توجيه إلى رابط خارج سياسة روابط حراج، رُفض.");
                    }
                    connection.disconnect();
                    redirects++;
                    continue;
                }
                if (responseCode == 403 || responseCode == 429) {
                    closeQuietly(connection.getErrorStream());
                    throw blockedException(String.format(Locale.ROOT, str2, Integer.valueOf(responseCode)));
                }
                if (responseCode < 200 || responseCode >= 300) {
                    closeQuietly(connection.getErrorStream());
                    throw new HttpStatusException("HTTP " + responseCode);
                }
                if (connection.getContentLengthLong() > 4000000) {
                    throw new IOException("صفحة أكبر من الحد (4MB)، لم تُقبل كنجاح.");
                }
                InputStream in = connection.getInputStream();
                if ("gzip".equalsIgnoreCase(connection.getContentEncoding())) {
                    in = new GZIPInputStream(in);
                }
                try {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[16384];
                    int total = 0;
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted()) {
                            throw new InterruptedIOException("thread interrupted");
                        }
                        if (System.currentTimeMillis() > j) {
                            throw new IOException("تجاوز جلب الصفحة حدّه الزمني");
                        }
                        total += read;
                        if (total > MAX_PAGE_BYTES) {
                            throw new IOException("صفحة أكبر من الحد (4MB)، لم تُقبل كنجاح.");
                        }
                        out.write(buffer, 0, read);
                    }
                    return new String(out.toByteArray(), "UTF-8");
                } finally {
                    closeQuietly(in);
                    streamClosed = true;
                }
            } catch (Throwable th) {
                if (!streamClosed) {
                    connection.disconnect();
                }
                throw th;
            } finally {
                if (activeConnection == connection) {
                    activeConnection = null;
                }
            }
        }
        throw new IOException("رابط خارج سياسة روابط حراج، لم يُطلب.");
    }

    private static void closeQuietly(InputStream inputStream) {
        if (inputStream == null) {
            return;
        }
        try {
            inputStream.close();
        } catch (IOException e) {
        }
    }

    private String descriptionUrl(Listing listing) {
        String strCanonicalListingUrl;
        if (listing == null) {
            return "";
        }
        if (listing.url != null && !listing.url.isEmpty() && UrlPolicy.isAllowedListingUrl(listing.id, listing.url)) {
            return listing.url;
        }
        if (listing.id == null || listing.id.isEmpty() || (strCanonicalListingUrl = UrlPolicy.canonicalListingUrl(listing.id)) == null || !UrlPolicy.isAllowedListingUrl(listing.id, strCanonicalListingUrl)) {
            return "";
        }
        return strCanonicalListingUrl;
    }

    public String fetchDescription(Listing listing) throws Exception {
        long jBlockedUntil = blockedUntil();
        if (jBlockedUntil > System.currentTimeMillis()) {
            throw new Exception("حراج في فترة تهدئة حتى " + formatTime12(jBlockedUntil) + "، تعذّر جلب الوصف الآن. افتح الإعلان في حراج أو حاول بعد انتهاء التهدئة.");
        }
        String strDescriptionUrl = descriptionUrl(listing);
        if (strDescriptionUrl.isEmpty()) {
            throw new Exception("لا رابط مسموح لهذا الإعلان لجلب وصفه.");
        }
        long j = prefs().getLong(KEY_RESET_AT, 0L);
        try {
            String strFetch = fetch(strDescriptionUrl, "حراج ردّ بـ %d (حظر/حد طلبات)، تعذّر جلب الوصف الآن.", System.currentTimeMillis() + 15000);
            if (ListingParser.looksBlocked(strFetch)) {
                throw blockedException("حراج طلب تحققًا، تعذّر جلب الوصف الآن.");
            }
            return ListingParser.parseAdDescription(strFetch);
        } catch (BlockedException e) {
            throw new Exception(e.getMessage() + " تهدئة حتى " + formatTime12(recordBlocked(e, j)) + ".");
        } catch (Exception e2) {
            String strFriendlyFetchError = CheckHealth.friendlyFetchError(e2);
            if (strFriendlyFetchError.isEmpty()) {
                throw e2;
            }
            throw new Exception(strFriendlyFetchError);
        }
    }

    private String fetchDescriptionWithinCheck(Listing listing, long j) throws Exception {
        String strDescriptionUrl = descriptionUrl(listing);
        if (strDescriptionUrl.isEmpty()) {
            throw new Exception("لا رابط مسموح لهذا الإعلان لجلب وصفه.");
        }
        String strFetch = fetch(strDescriptionUrl, "حراج ردّ بـ %d (حظر/حد طلبات) على صفحة إعلان.", j);
        if (ListingParser.looksBlocked(strFetch)) {
            throw blockedException("حراج طلب تحققًا على صفحة إعلان.");
        }
        return ListingParser.parseAdDescription(strFetch);
    }

    public void ensureChannels() {
        NotificationManager notificationManager = notificationManager();
        if (notificationManager == null) {
            return;
        }
        NotificationChannel notificationChannel = new NotificationChannel(CHANNEL_ALERTS, "تنبيهات الإعلانات", 4);
        notificationChannel.setDescription("إشعارات الإعلانات الجديدة المطابقة لتنبيهاتك");
        notificationManager.createNotificationChannel(notificationChannel);
        NotificationChannel notificationChannel2 = new NotificationChannel(CHANNEL_MONITOR, "حالة الرصد", 2);
        notificationChannel2.setDescription("إشعار ثابت يوضح أن الرصد شغال وآخر فحص");
        notificationManager.createNotificationChannel(notificationChannel2);
    }

    private NotificationManager notificationManager() {
        return (NotificationManager) this.context.getSystemService("notification");
    }

    public boolean notificationsUsable() {
        ensureChannels();
        NotificationManager notificationManager = notificationManager();
        if (notificationManager == null) {
            return false;
        }
        if ((Build.VERSION.SDK_INT >= 33 && this.context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) || !notificationManager.areNotificationsEnabled()) {
            return false;
        }
        NotificationChannel notificationChannel = notificationManager.getNotificationChannel(CHANNEL_ALERTS);
        return notificationChannel == null || notificationChannel.getImportance() != 0;
    }

    private Notification genericPublicNotification(PendingIntent pendingIntent) {
        return new Notification.Builder(this.context, CHANNEL_ALERTS).setSmallIcon(R.drawable.ic_stat_bell).setContentTitle("راصد الإعلانات").setContentText("افتح التطبيق لعرض التفاصيل").setContentIntent(pendingIntent).setAutoCancel(true).build();
    }

    private PendingIntent openAppPending(int i) {
        Intent intent = new Intent(this.context, (Class<?>) MainActivity.class);
        intent.setFlags(335544320);
        return PendingIntent.getActivity(this.context, i, intent, 201326592);
    }

    /**
     * [1.7.13] إشعار واحد ثابت ID لأحدث إعلان: يُلغى السابق ثم يُرسل الجديد
     * بنفس ID ووقت جديد وonlyAlertOnce=false فينبّه فعليًا لا تحديثًا صامتًا.
     * تُنظَّف إشعارات الإعلانات المتكدسة من الإصدارات السابقة (IDs من 3000
     * على قناة alerts) دون مساس بحالة الرصد 1001 أو التهدئة 2998.
     * PendingIntent بطلب ثابت وبيانات أحدث إعلان وUPDATE_CURRENT فلا يفتح سابقًا.
     * مهلة الاختفاء عند تجاوز ساعتين تلقائية دون فحص إضافي.
     */
    private void notifyListing(Listing listing, int additionalCount) throws Exception {
        // بوابة قبل إلغاء الإشعار السابق: منتهٍ/مجهول/ملحق لا يُرسل ولا
        // يمسح إشعارًا سابقًا ما زال صالحًا. تُعاد لحظة الإرسال أدناه.
        if (!ListingFilter.isStillAgeAllowed(listing, System.currentTimeMillis())
                || ListingFilter.isAccessoryOnlyListing(listing)) {
            throw new Exception("الإعلان تجاوز ساعتين أو ثبت أنه ملحق فقط، لم يُرسل إشعاره");
        }
        NotificationManager notificationManager = notificationManager();
        if (notificationManager == null || !notificationsUsable()) {
            throw new Exception("الإشعارات غير مفعّلة");
        }
        cancelLegacyListingNotifications(notificationManager);
        notificationManager.cancel(NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID);
        Intent intent = new Intent(this.context, (Class<?>) MainActivity.class);
        intent.setFlags(335544320);
        intent.setData(Uri.parse("rasid://listing/" + listing.id));
        intent.putExtra(EXTRA_LISTING_ID, listing.id);
        intent.putExtra(EXTRA_LISTING_TITLE, listing.title);
        intent.putExtra(EXTRA_LISTING_URL, listing.url);
        intent.putExtra(EXTRA_LISTING_IMAGE, listing.imageUrl);
        intent.putExtra(EXTRA_LISTING_CITY, listing.city);
        intent.putExtra(EXTRA_LISTING_AGE, listing.ageText);
        intent.putExtra(EXTRA_LISTING_PRICE, listing.price);
        intent.putExtra(EXTRA_LISTING_SEEN_AT, listing.seenAt);
        intent.putExtra(EXTRA_LISTING_DESCRIPTION, listing.description == null ? "" : listing.description);
        PendingIntent activity = PendingIntent.getActivity(this.context,
                NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID, intent, 201326592);
        String additional = NotificationPolicy.additionalText(additionalCount);
        String title = additionalCount > 0
                ? "🚨 إعلان سوني 5 جديد +" + additionalCount + " إضافية"
                : "🚨 إعلان سوني 5 جديد في حراج";
        String line = listing.notificationLine()
                + (additional.isEmpty() ? "" : " • " + additional);
        String body = listing.notificationBody()
                + (additional.isEmpty() ? "" : "\n" + additional);
        long now = System.currentTimeMillis();
        Notification.Builder builder = new Notification.Builder(this.context, CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_bell)
                .setContentTitle(title)
                .setContentText(line)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(activity)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setWhen(now)
                .setShowWhen(true)
                .setCategory("msg")
                .setVisibility(0)
                .setPublicVersion(genericPublicNotification(activity));
        // بوابة أخيرة لحظة الإرسال: منتهٍ/مجهول العمر/ملحق ثبت بوصف متأخر
        // لا يُرسل أبدًا. العمر 120 بالضبط ما زال مسموحًا (isStillAgeAllowed)
        // ومهلته قد تكون موجبة صغيرة من NotificationPolicy: تُطبَّق كما هي
        // دون أي حد أدنى يتجاهلها، فيختفي الإشعار وحده عند تجاوز الساعتين.
        long sendNow = System.currentTimeMillis();
        if (!ListingFilter.isStillAgeAllowed(listing, sendNow)
                || ListingFilter.isAccessoryOnlyListing(listing)) {
            throw new Exception("الإعلان تجاوز ساعتين أو ثبت أنه ملحق فقط، لم يُرسل إشعاره");
        }
        long timeout = NotificationPolicy.timeoutMillis(listing, sendNow);
        if (timeout <= 0) {
            // حدّ 120 بدقة الدقيقة: عمر رُصد 119 قبل 90 ثانية صار 120 الآن
            // ومهلة السياسة صفر، لكنه لم ينتهِ بعد. مهلة صغيرة حتى يبلغ
            // 121 فلا يبقى الإشعار بلا اختفاء تلقائي أبدًا.
            long until121 = listing.seenAt
                    + (121L - listing.ageMinutes) * 60000L - sendNow;
            if (until121 > 0) {
                timeout = Math.min(60000L, until121);
            }
        }
        if (timeout > 0) {
            builder.setTimeoutAfter(timeout);
        }
        notificationManager.notify(
                NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID, builder.build());
        prefs().edit().putString(KEY_NOTIFICATION_LISTING_ID, listing.id)
                .putString(KEY_NOTIFICATION_LISTING_TITLE, listing.title).apply();
    }

    /** تنظيف المتكدس القديم فقط؛ فشل القراءة لا يمنع إرسال الإشعار الواحد. */
    private void cancelLegacyListingNotifications(NotificationManager notificationManager) {
        try {
            StatusBarNotification[] active = notificationManager.getActiveNotifications();
            if (active == null) {
                return;
            }
            for (StatusBarNotification statusBarNotification : active) {
                if (statusBarNotification == null
                        || statusBarNotification.getNotification() == null) {
                    continue;
                }
                int id = statusBarNotification.getId();
                String channelId = statusBarNotification.getNotification().getChannelId();
                if (NotificationPolicy.shouldCancelLegacyListingNotification(id, channelId)) {
                    String tag = statusBarNotification.getTag();
                    if (tag == null) {
                        notificationManager.cancel(id);
                    } else {
                        notificationManager.cancel(tag, id);
                    }
                }
            }
        } catch (Exception ignored) {
            // الإشعار الواحد ثابت ID سيستبدل ملخصه على الأقل؛ لا نكسر التنبيه.
        }
    }

    /** إلغاء إشعار الإعلان الواحد والمتكدس القديم، دون حالة الرصد/التهدئة. */
    private void cancelListingNotifications() {
        NotificationManager notificationManager = notificationManager();
        if (notificationManager == null) {
            return;
        }
        cancelLegacyListingNotifications(notificationManager);
        notificationManager.cancel(NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID);
    }

    /** إذا أُغلق/حُذف الإعلان الظاهر نفسه لا يبقى إشعاره مضللًا. */
    private void cancelDisplayedNotificationIfMatches(String listingId) {
        String displayedId = prefs().getString(KEY_NOTIFICATION_LISTING_ID, "");
        if (!NotificationPolicy.isDisplayedListing(displayedId, listingId)) {
            return;
        }
        NotificationManager notificationManager = notificationManager();
        if (notificationManager != null) {
            notificationManager.cancel(
                    NotificationPolicy.SINGLE_LISTING_NOTIFICATION_ID);
        }
        prefs().edit().remove(KEY_NOTIFICATION_LISTING_ID)
                .remove(KEY_NOTIFICATION_LISTING_TITLE).apply();
    }

    public void notifyStopped(String str) {
        NotificationManager notificationManager = notificationManager();
        if (notificationManager == null) {
            reportStorageError("تعذّر إرسال إشعار التهدئة: خدمة الإشعارات غير متاحة.");
        } else {
            PendingIntent pendingIntentOpenAppPending = openAppPending(78);
            notificationManager.notify(2998, new Notification.Builder(this.context, CHANNEL_ALERTS).setSmallIcon(R.drawable.ic_stat_bell).setContentTitle("تهدئة مؤقتة للرصد").setContentText(str).setStyle(new Notification.BigTextStyle().bigText(str)).setContentIntent(pendingIntentOpenAppPending).setAutoCancel(true).setVisibility(0).setPublicVersion(genericPublicNotification(pendingIntentOpenAppPending)).build());
        }
    }

    private boolean commitEditor(SharedPreferences.Editor editor, String str) {
        synchronized (STORAGE_LOCK) {
            if (!CORRUPT_UNBACKED_KEYS.isEmpty()) {
                // سباق أخير: فساد اكتُشف بعد تجهيز editor وقبل commit.
                // نعيد محاولة النسخ؛ إن بقي مفتاح بلا نسخة ناجحة لا نلتزم
                // أي كتابة قد تمسّه فوق الأصل التالف.
                for (String key : new ArrayList<String>(CORRUPT_UNBACKED_KEYS)) {
                    Object current = prefs().getAll().get(key);
                    if (current == null) {
                        CORRUPT_UNBACKED_KEYS.remove(key);
                    } else {
                        backupCorrupt(key, current instanceof String
                                ? (String) current : String.valueOf(current), true);
                    }
                }
                if (!CORRUPT_UNBACKED_KEYS.isEmpty()) {
                    reportStorageError("بيانات محفوظة تالفة لم تُحفظ نسختها بعد، "
                            + "أُوقفت الكتابة فوقها حفاظًا على الأصل.");
                    return false;
                }
            }
            boolean zCommit = editor.commit();
            if (!zCommit) {
                reportStorageError("تعذّر حفظ " + str + " على الجوال.");
            }
            return zCommit;
        }
    }

    /** كتابة JSON محروسة: ممنوعة فوق مفتاح تالف لم تُحفظ نسخته بنجاح. */
    private boolean putStoredString(SharedPreferences.Editor editor,
                                    String key, String value) {
        synchronized (STORAGE_LOCK) {
            if (isCorruptWriteBlockedLocked(key)) {
                return false;
            }
            editor.putString(key, value);
            return true;
        }
    }

    private boolean removeStoredKey(SharedPreferences.Editor editor, String key) {
        synchronized (STORAGE_LOCK) {
            if (isCorruptWriteBlockedLocked(key)) {
                return false;
            }
            editor.remove(key);
            return true;
        }
    }

    private boolean commitStoredString(String key, String value, String label) {
        synchronized (STORAGE_LOCK) {
            SharedPreferences.Editor editor = prefs().edit();
            if (!putStoredString(editor, key, value)) {
                return false;
            }
            return commitEditor(editor, label);
        }
    }

    /** يُستدعى وSTORAGE_LOCK ممسوك (قابل لإعادة الدخول). */
    private boolean isCorruptWriteBlockedLocked(String key) {
        if (key == null || !CORRUPT_UNBACKED_KEYS.contains(key)) {
            return false;
        }
        Object current = prefs().getAll().get(key);
        if (current == null) {
            CORRUPT_UNBACKED_KEYS.remove(key);
            return false;
        }
        backupCorrupt(key, current instanceof String
                ? (String) current : String.valueOf(current), true);
        return CORRUPT_UNBACKED_KEYS.contains(key);
    }

    private void reportStorageError(String str) {
        if (str == null || str.isEmpty()) {
            return;
        }
        if (!str.equals(this.storageWarning)) {
            this.storageWarning = appendWarning(this.storageWarning, str);
        }
        prefs().edit().putString(KEY_LAST_ERROR, str).apply();
    }

    static String corruptBackupKey(String key, String raw) {
        return key + "_corrupt_backup_" + sha256Hex(raw).substring(0, 32);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((value == null ? "" : value).getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.format(Locale.ROOT, "%016x%016x",
                    (long) (value == null ? 0 : value.hashCode()),
                    (long) (value == null ? 0 : value.length()));
        }
    }

    private boolean backupCorrupt(String str, String str2) {
        return backupCorrupt(str, str2, false);
    }

    /**
     * نسخ الأصل التالف قبل أي كتابة فوقه. كل مفتاح/محتوى له نسخة فريدة
     * ببصمة المحتوى، فنسخة قديمة لا تحجب نسخ فساد جديد مختلف (كان ذلك
     * يسمح بمسح الأصل الجديد عند أول حفظ لاحق). النجاح يشترط commit
     * ناجحًا وقراءة مطابقة؛ عند الفشل يُسجَّل المفتاح في
     * CORRUPT_UNBACKED_KEYS فتُمنع الكتابة/الحذف فوقه حتى نسخ ناجح.
     * كل الحالة تحت STORAGE_LOCK وحده: لا ترتيب أقفال متعاكس ولا deadlock.
     */
    private boolean backupCorrupt(String str, String str2, boolean force) {
        if (str == null || str2 == null) {
            return false;
        }
        synchronized (STORAGE_LOCK) {
            String backupKey = corruptBackupKey(str, str2);
            String attemptId = str + "\n" + sha256Hex(str2);
            Object existing = prefs().getAll().get(backupKey);
            if (str2.equals(existing)
                    && !CORRUPT_UNBACKED_KEYS.contains(str)) {
                // نسخة مطابقة من عملية سابقة ناجحة.
                return true;
            }
            long now = System.currentTimeMillis();
            Long lastAttempt = CORRUPT_LAST_ATTEMPT_MS.get(str);
            if (!force && CORRUPT_UNBACKED_KEYS.contains(str)
                    && lastAttempt != null && now - lastAttempt.longValue() < 30000L) {
                return false;
            }
            CORRUPT_LAST_ATTEMPT_MS.put(str, Long.valueOf(now));
            String successText = "بيانات محفوظة تالفة في " + str
                    + "، نُسخت نسخة احتياطية ولم تُمسح بصمت.";
            SharedPreferences sharedPreferencesPrefs = prefs();
            SharedPreferences.Editor editor = sharedPreferencesPrefs.edit()
                    .putString(KEY_LAST_ERROR, successText)
                    .putString(backupKey, str2);
            String legacyKey = str + "_corrupt_backup";
            if (!sharedPreferencesPrefs.contains(legacyKey)) {
                editor.putString(legacyKey, str2);
            }
            boolean committed = editor.commit();
            boolean verified = committed
                    && str2.equals(prefs().getAll().get(backupKey));
            if (verified) {
                CORRUPT_UNBACKED_KEYS.remove(str);
                if (CORRUPT_REPORTED.add(attemptId + "\nok")) {
                    this.storageWarning = appendWarning(this.storageWarning, successText);
                }
                return true;
            }
            CORRUPT_UNBACKED_KEYS.add(str);
            String failureText = "بيانات محفوظة تالفة في " + str
                    + " وتعذّر نسخها احتياطيًا، أُبقي الأصل كما هو ومُنعت الكتابة فوقه.";
            if (CORRUPT_REPORTED.add(attemptId + "\nfail")) {
                this.storageWarning = appendWarning(this.storageWarning, failureText);
            }
            prefs().edit().putString(KEY_LAST_ERROR, failureText).apply();
            return false;
        }
    }

    private void clearCorruptKey(String str) {
        synchronized (STORAGE_LOCK) {
            CORRUPT_UNBACKED_KEYS.remove(str);
        }
    }

    private String rawStoredString(String str) {
        Object obj = prefs().getAll().get(str);
        if (obj == null) {
            return null;
        }
        if (obj instanceof String) {
            return (String) obj;
        }
        backupCorrupt(str, String.valueOf(obj));
        return null;
    }

    private JSONObject loadJsonObject(String str) {
        String strRawStoredString = rawStoredString(str);
        if (strRawStoredString == null || strRawStoredString.trim().isEmpty()) {
            if (!prefs().contains(str) || strRawStoredString != null) {
                clearCorruptKey(str);
            }
            return new JSONObject();
        }
        try {
            JSONObject parsed = new JSONObject(strRawStoredString);
            clearCorruptKey(str);
            return parsed;
        } catch (JSONException e) {
            backupCorrupt(str, strRawStoredString);
            return salvageJsonObject(strRawStoredString);
        }
    }

    private JSONArray loadJsonArray(String str) {
        String strRawStoredString = rawStoredString(str);
        if (strRawStoredString == null || strRawStoredString.trim().isEmpty()) {
            if (!prefs().contains(str) || strRawStoredString != null) {
                clearCorruptKey(str);
            }
            return new JSONArray();
        }
        try {
            JSONArray parsed = new JSONArray(strRawStoredString);
            clearCorruptKey(str);
            return parsed;
        } catch (JSONException e) {
            backupCorrupt(str, strRawStoredString);
            return salvageJsonArray(strRawStoredString);
        }
    }

    /**
     * استرجاع آمن بعد نسخ الأصل: سجلات كاملة قابلة للتحليل من مصفوفة
     * تالفة/مقطوعة (كأن يبقى أغلب سجل الشراء ظاهرًا) بدل صفر صامت.
     * الأصل محفوظ في نسخته، والكتابة فوقه ممنوعة إن فشل النسخ.
     */
    private JSONArray salvageJsonArray(String raw) {
        JSONArray salvaged = new JSONArray();
        for (String fragment : salvageObjectFragments(raw)) {
            try {
                salvaged.put(new JSONObject(fragment));
            } catch (JSONException ignored) {
                // سجل تالف وحده يُترك؛ الأصل كله في النسخة الاحتياطية.
            }
        }
        return salvaged;
    }

    private JSONObject salvageJsonObject(String raw) {
        JSONObject salvaged = new JSONObject();
        for (String fragment : salvagePairFragments(raw)) {
            try {
                JSONObject pair = new JSONObject(fragment);
                Iterator<String> keys = pair.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    salvaged.put(key, pair.get(key));
                }
            } catch (JSONException ignored) {
                // زوج تالف وحده يُترك؛ الأصل كله في النسخة الاحتياطية.
            }
        }
        return salvaged;
    }

    /** مقاطع {...} متوازنة الأقواس مع احترام النصوص والهروب. نقي. */
    static List<String> salvageObjectFragments(String raw) {
        ArrayList<String> fragments = new ArrayList<String>();
        if (raw == null) {
            return fragments;
        }
        int limit = Math.min(raw.length(), 2000000);
        int i = 0;
        while (i < limit && fragments.size() < 500) {
            if (raw.charAt(i) != '{') {
                i++;
                continue;
            }
            int close = matchingClose(raw, i, limit);
            if (close < 0) {
                break;
            }
            fragments.add(raw.substring(i, close + 1));
            i = close + 1;
        }
        return fragments;
    }

    /** مقاطع {"key":value} من كائن تالف/مقطوع. نقي. */
    static List<String> salvagePairFragments(String raw) {
        ArrayList<String> fragments = new ArrayList<String>();
        if (raw == null) {
            return fragments;
        }
        int limit = Math.min(raw.length(), 2000000);
        int i = 0;
        while (i < limit && fragments.size() < 500) {
            if (raw.charAt(i) != '"') {
                i++;
                continue;
            }
            int keyEnd = stringEnd(raw, i, limit);
            if (keyEnd < 0) {
                break;
            }
            int colon = skipWhitespace(raw, keyEnd, limit);
            if (colon >= limit || raw.charAt(colon) != ':') {
                i = keyEnd;
                continue;
            }
            int valueStart = skipWhitespace(raw, colon + 1, limit);
            if (valueStart >= limit) {
                break;
            }
            int valueEnd;
            char first = raw.charAt(valueStart);
            if (first == '"') {
                valueEnd = stringEnd(raw, valueStart, limit);
            } else if (first == '{' || first == '[') {
                int close = matchingClose(raw, valueStart, limit);
                valueEnd = close < 0 ? -1 : close + 1;
            } else {
                valueEnd = valueStart;
                while (valueEnd < limit && raw.charAt(valueEnd) != ','
                        && raw.charAt(valueEnd) != '}') {
                    valueEnd++;
                }
            }
            if (valueEnd < 0) {
                break;
            }
            String value = raw.substring(valueStart, valueEnd).trim();
            if (!value.isEmpty()) {
                fragments.add("{" + raw.substring(i, keyEnd) + ":" + value + "}");
            }
            i = Math.max(valueEnd, keyEnd);
        }
        return fragments;
    }

    private static int skipWhitespace(String raw, int i, int limit) {
        while (i < limit && Character.isWhitespace(raw.charAt(i))) {
            i++;
        }
        return i;
    }

    /** نهاية نص JSON بعد علامة الإغلاق، أو -1 إن كان مقطوعًا. */
    private static int stringEnd(String raw, int start, int limit) {
        boolean escaped = false;
        for (int i = start + 1; i < limit; i++) {
            char c = raw.charAt(i);
            if (escaped) {
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                return i + 1;
            }
        }
        return -1;
    }

    /** قوس الإغلاق المطابق مع احترام النصوص، أو -1 إن كان مقطوعًا. */
    private static int matchingClose(String raw, int start, int limit) {
        int depth = 0;
        int i = start;
        while (i < limit) {
            char c = raw.charAt(i);
            if (c == '"') {
                int end = stringEnd(raw, i, limit);
                if (end < 0) {
                    return -1;
                }
                i = end;
                continue;
            }
            if (c == '{' || c == '[') {
                depth++;
            } else if (c == '}' || c == ']') {
                depth--;
                if (depth == 0) {
                    return i;
                }
                if (depth < 0) {
                    return -1;
                }
            }
            i++;
        }
        return -1;
    }

    public List<JSONObject> loadAlerts() {
        ArrayList arrayList = new ArrayList();
        JSONArray jSONArrayLoadJsonArray = loadJsonArray(KEY_ALERTS);
        for (int i = 0; i < jSONArrayLoadJsonArray.length() && arrayList.size() < 5; i++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayLoadJsonArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null) {
                arrayList.add(jSONObjectOptJSONObject);
            }
        }
        return arrayList;
    }

    private Map<String, Long> loadNotifiedAt(long j) {
        LinkedHashMap linkedHashMap = new LinkedHashMap();
        JSONObject jSONObjectLoadJsonObject = loadJsonObject(KEY_NOTIFIED_AT);
        Iterator<String> itKeys = jSONObjectLoadJsonObject.keys();
        while (itKeys.hasNext()) {
            String next = itKeys.next();
            long jOptLong = jSONObjectLoadJsonObject.optLong(next, 0L);
            if (next != null && !next.isEmpty() && jOptLong > 0) {
                linkedHashMap.put(next, Long.valueOf(jOptLong));
            }
        }
        boolean z = false;
        try {
            Set<String> stringSet = prefs().getStringSet(KEY_NOTIFIED, null);
            if (stringSet != null && !stringSet.isEmpty()) {
                for (String str : stringSet) {
                    if (str != null && !str.isEmpty() && !linkedHashMap.containsKey(str)) {
                        linkedHashMap.put(str, Long.valueOf(j));
                    }
                }
                z = true;
            }
        } catch (ClassCastException e) {
            backupCorrupt(KEY_NOTIFIED, String.valueOf(prefs().getAll().get(KEY_NOTIFIED)));
        }
        if (pruneNotifiedAt(linkedHashMap, j) ? true : z) {
            saveNotifiedAt(linkedHashMap, j);
        }
        return linkedHashMap;
    }

    private boolean pruneNotifiedAt(Map<String, Long> map, long j) {
        Iterator<Map.Entry<String, Long>> it = map.entrySet().iterator();
        boolean z = false;
        while (it.hasNext()) {
            Map.Entry<String, Long> next = it.next();
            if (next.getValue() == null || next.getValue().longValue() <= 0 || j - next.getValue().longValue() > 604800000) {
                it.remove();
                z = true;
            }
        }
        if (map.size() > 500) {
            ArrayList arrayList = new ArrayList(map.entrySet());
            Collections.sort(arrayList, new Comparator<Map.Entry<String, Long>>() { // from class: com.ali.rasidalerts.MonitorEngine.1
                @Override // java.util.Comparator
                public int compare(Map.Entry<String, Long> entry, Map.Entry<String, Long> entry2) {
                    return Long.compare(entry2.getValue().longValue(), entry.getValue().longValue());
                }
            });
            for (int i = 500; i < arrayList.size(); i++) {
                map.remove(((Map.Entry) arrayList.get(i)).getKey());
            }
            return true;
        }
        return z;
    }

    private String notifiedAtToJson(Map<String, Long> map) {
        JSONObject jSONObject = new JSONObject();
        for (Map.Entry<String, Long> entry : map.entrySet()) {
            try {
                jSONObject.put(entry.getKey(), entry.getValue().longValue());
            } catch (JSONException e) {
                reportStorageError("تعذّر حفظ وقت تنبيه إعلان: " + safeMessage(e));
            }
        }
        return jSONObject.toString();
    }

    private void saveNotifiedAt(Map<String, Long> map, long j) {
        saveNotifiedAt(map, j, -1L);
    }

    private void saveNotifiedAt(Map<String, Long> map, long j, long j2) {
        synchronized (STORAGE_LOCK) {
            if (j2 >= 0) {
                if (resetChanged(j2)) {
                    return;
                }
            }
            pruneNotifiedAt(map, j);
            SharedPreferences.Editor notifiedEditor = prefs().edit().remove(KEY_SEEN);
            putStoredString(notifiedEditor, KEY_NOTIFIED_AT, notifiedAtToJson(map));
            removeStoredKey(notifiedEditor, KEY_NOTIFIED);
            commitEditor(notifiedEditor, "المنبَّه عنه");
        }
    }

    private JSONObject loadClassifications() {
        return loadJsonObject(KEY_CLASSIFICATIONS);
    }

    private JSONObject loadDescriptions() {
        return loadJsonObject(KEY_DESCRIPTIONS);
    }

    private JSONObject loadDescriptionAttempts() {
        return loadJsonObject(KEY_DESCRIPTION_ATTEMPTS);
    }

    private void putAttempt(JSONObject jSONObject, String str, long j) {
        try {
            jSONObject.put(str, j);
        } catch (JSONException e) {
            reportStorageError("تعذّر حفظ محاولة وصف إعلان: " + safeMessage(e));
        }
    }

    private void persistAttempts(JSONObject jSONObject, long j) {
        synchronized (STORAGE_LOCK) {
            if (resetChanged(j)) {
                return;
            }
            pruneAttempts(jSONObject, System.currentTimeMillis());
            commitStoredString(KEY_DESCRIPTION_ATTEMPTS, jSONObject.toString(), "محاولات الوصف");
        }
    }

    private void pruneAttempts(final JSONObject jSONObject, long j) {
        ArrayList arrayList = new ArrayList();
        Iterator<String> itKeys = jSONObject.keys();
        while (itKeys.hasNext()) {
            arrayList.add(itKeys.next());
        }
        Collections.sort(arrayList, new Comparator<String>() { // from class: com.ali.rasidalerts.MonitorEngine.2
            @Override // java.util.Comparator
            public int compare(String str, String str2) {
                return Long.compare(jSONObject.optLong(str2, 0L), jSONObject.optLong(str, 0L));
            }
        });
        for (int i = 0; i < arrayList.size(); i++) {
            long jOptLong = jSONObject.optLong((String) arrayList.get(i), 0L);
            if (i >= 300 || jOptLong <= 0 || j - jOptLong > 7200000) {
                jSONObject.remove((String) arrayList.get(i));
            }
        }
    }

    private void pruneClassifications(JSONObject jSONObject) {
        ArrayList arrayList = new ArrayList();
        Iterator<String> itKeys = jSONObject.keys();
        while (itKeys.hasNext()) {
            String next = itKeys.next();
            int iOptInt = jSONObject.optInt(next, 0);
            if (iOptInt == 0 || (iOptInt & (-8)) != 0) {
                arrayList.add(next);
            }
        }
        Iterator it = arrayList.iterator();
        while (it.hasNext()) {
            jSONObject.remove((String) it.next());
        }
        while (jSONObject.length() > 300) {
            jSONObject.remove(jSONObject.keys().next());
        }
    }

    private void pruneDescriptionsMap(JSONObject jSONObject) {
        Iterator<String> itKeys = jSONObject.keys();
        ArrayList<String> arrayList = new ArrayList();
        while (itKeys.hasNext()) {
            arrayList.add(itKeys.next());
        }
        for (String str : arrayList) {
            String strOptString = jSONObject.optString(str, "");
            if (strOptString == null || strOptString.trim().isEmpty()) {
                jSONObject.remove(str);
            } else if (strOptString.length() > MAX_DESCRIPTION_CHARS) {
                try {
                    jSONObject.put(str, strOptString.substring(0, MAX_DESCRIPTION_CHARS));
                } catch (JSONException e) {
                    reportStorageError("تعذّر قصّ وصف محفوظ: " + safeMessage(e));
                }
            }
        }
        while (jSONObject.length() > 100) {
            jSONObject.remove(jSONObject.keys().next());
        }
    }

    private void saveRecent(List<Listing> list) {
        synchronized (STORAGE_LOCK) {
            List<Listing> merged = ListingActions.mergeWithoutHidden(list, loadListings(KEY_RECENT),
                    hiddenKeysLocked(System.currentTimeMillis()), System.currentTimeMillis());
            ListingFilter.filterAccessoryListings(merged);
            filterDuplicateListCacheOnly(merged);
            commitStoredString(KEY_RECENT, listingsToJson(merged), "المرصود الأخير");
            pruneDescriptions();
        }
    }

    private void saveLastResults(List<Listing> list) {
        synchronized (STORAGE_LOCK) {
            List<Listing> merged = ListingActions.mergeWithoutHidden(list, loadListings(KEY_LAST_RESULTS),
                    hiddenKeysLocked(System.currentTimeMillis()), System.currentTimeMillis());
            ListingFilter.filterAccessoryListings(merged);
            filterDuplicateListCacheOnly(merged);
            commitStoredString(KEY_LAST_RESULTS, listingsToJson(merged), "آخر النتائج");
            pruneDescriptions();
        }
    }

    private List<Listing> loadOverflowListings() {
        long jCurrentTimeMillis = System.currentTimeMillis();
        ArrayList arrayList = new ArrayList();
        HashSet hashSet = new HashSet();
        for (Listing listing : loadListings(KEY_OVERFLOW)) {
            if (listing.id != null && !listing.id.isEmpty() && hashSet.add(listing.id) && ListingFilter.isStillAgeAllowed(listing, jCurrentTimeMillis)) {
                arrayList.add(listing);
            }
        }
        filterDuplicateListCacheOnly(arrayList);
        RecentListings.sortNewestFirst(arrayList);
        if (arrayList.size() > MAX_OVERFLOW) {
            return new ArrayList(arrayList.subList(0, MAX_OVERFLOW));
        }
        return arrayList;
    }

    private void saveOverflow(List<Listing> list, long j) {
        synchronized (STORAGE_LOCK) {
            Set<String> setHiddenKeysLocked = hiddenKeysLocked(j);
            ArrayList arrayList = new ArrayList();
            HashSet hashSet = new HashSet();
            if (list != null) {
                for (Listing listing : list) {
                    if (listing != null && listing.id != null && !listing.id.isEmpty() && hashSet.add(listing.id) && !ListingFilter.isAccessoryOnlyListing(listing) && ListingFilter.isStillAgeAllowed(listing, j) && !setHiddenKeysLocked.contains(ListingActions.keyOf(listing))) {
                        arrayList.add(listing);
                    }
                }
            }
            RecentListings.sortNewestFirst(arrayList);
            if (arrayList.size() > MAX_OVERFLOW) {
                arrayList = new ArrayList(arrayList.subList(0, MAX_OVERFLOW));
            }
            commitStoredString(KEY_OVERFLOW, listingsToJson(arrayList), "فائض التنبيهات");
        }
    }

    public void trimStoredListings() {
        synchronized (STORAGE_LOCK) {
            hiddenKeysLocked(System.currentTimeMillis());
            loadPurchases();
            List<Listing> listLoadListings = loadListingsRaw(KEY_RECENT);
            List<Listing> listRecentFiltered = new ArrayList<Listing>(listLoadListings);
            ListingFilter.filterAccessoryListings(listRecentFiltered);
            filterDuplicateListCacheOnly(listRecentFiltered);
            List<Listing> listTrim = RecentListings.trim(listRecentFiltered);
            if (!listingsToJson(listTrim).equals(listingsToJson(listLoadListings))) {
                commitStoredString(KEY_RECENT, listingsToJson(listTrim), "المرصود الأخير");
            }
            List<Listing> listLoadListings2 = loadListingsRaw(KEY_LAST_RESULTS);
            List<Listing> listLastFiltered = new ArrayList<Listing>(listLoadListings2);
            ListingFilter.filterAccessoryListings(listLastFiltered);
            filterDuplicateListCacheOnly(listLastFiltered);
            List<Listing> listTrim2 = RecentListings.trim(listLastFiltered);
            if (!listingsToJson(listTrim2).equals(listingsToJson(listLoadListings2))) {
                commitStoredString(KEY_LAST_RESULTS, listingsToJson(listTrim2), "آخر النتائج");
            }
            List<Listing> listLoadListings3 = loadListingsRaw(KEY_OVERFLOW);
            List<Listing> listLoadOverflowListings = loadOverflowListings();
            if (!listingsToJson(listLoadOverflowListings).equals(listingsToJson(listLoadListings3))) {
                commitStoredString(KEY_OVERFLOW, listingsToJson(listLoadOverflowListings), "فائض التنبيهات");
            }
            pruneDescriptions();
        }
    }

    private void pruneDescriptions() {
        JSONObject jSONObjectLoadDescriptions = loadDescriptions();
        if (jSONObjectLoadDescriptions.length() == 0) {
            return;
        }
        HashSet hashSet = new HashSet();
        Iterator<Listing> it = loadListings(KEY_RECENT).iterator();
        while (it.hasNext()) {
            hashSet.add(it.next().id);
        }
        Iterator<Listing> it2 = loadListings(KEY_LAST_RESULTS).iterator();
        while (it2.hasNext()) {
            hashSet.add(it2.next().id);
        }
        Iterator<Listing> it3 = loadListings(KEY_OVERFLOW).iterator();
        while (it3.hasNext()) {
            hashSet.add(it3.next().id);
        }
        Iterator<ListingActions.Purchase> it4 = loadPurchasesLocked().iterator();
        while (it4.hasNext()) {
            hashSet.add(it4.next().listing.id);
        }
        ArrayList arrayList = new ArrayList();
        Iterator<String> itKeys = jSONObjectLoadDescriptions.keys();
        while (itKeys.hasNext()) {
            String next = itKeys.next();
            if (!hashSet.contains(next)) {
                arrayList.add(next);
            }
        }
        Iterator it5 = arrayList.iterator();
        while (it5.hasNext()) {
            jSONObjectLoadDescriptions.remove((String) it5.next());
        }
        pruneDescriptionsMap(jSONObjectLoadDescriptions);
        commitStoredString(KEY_DESCRIPTIONS, jSONObjectLoadDescriptions.toString(), "الأوصاف");
    }

    private String listingsToJson(List<Listing> list) {
        JSONArray jSONArray = new JSONArray();
        if (list != null) {
            Iterator<Listing> it = list.iterator();
            while (it.hasNext()) {
                jSONArray.put(toJson(it.next()));
            }
        }
        return jSONArray.toString();
    }

    public List<Listing> loadListings(String str) {
        List<Listing> listings = ListingActions.withoutHidden(loadListingsRaw(str), hiddenKeys(System.currentTimeMillis()));
        ListingFilter.filterAccessoryListings(listings);
        return listings;
    }

    private List<Listing> loadListingsRaw(String str) {
        ArrayList arrayList = new ArrayList();
        JSONObject jSONObjectLoadDescriptions = loadDescriptions();
        JSONArray jSONArrayLoadJsonArray = loadJsonArray(str);
        for (int i = 0; i < jSONArrayLoadJsonArray.length(); i++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayLoadJsonArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null) {
                arrayList.add(listingFromJson(jSONObjectOptJSONObject, jSONObjectLoadDescriptions));
            }
        }
        return arrayList;
    }

    private Listing listingFromJson(JSONObject jSONObject, JSONObject jSONObject2) {
        Listing listing = new Listing();
        listing.id = jSONObject.optString("id", "");
        listing.title = jSONObject.optString("title", "");
        listing.url = jSONObject.optString("url", "");
        listing.imageUrl = jSONObject.optString("imageUrl", "");
        listing.city = jSONObject.optString("city", "");
        listing.ageText = jSONObject.optString("ageText", "");
        listing.description = jSONObject.optString("description", "");
        if (listing.description.isEmpty() && !listing.id.isEmpty() && jSONObject2 != null) {
            listing.description = jSONObject2.optString(listing.id, "");
        }
        listing.ageMinutes = jSONObject.optInt("ageMinutes", -1);
        listing.edition = jSONObject.optInt("edition", 0);
        listing.editionSource = jSONObject.optString("editionSource", "");
        listing.price = jSONObject.optLong("price", -1L);
        listing.seenAt = jSONObject.optLong("seenAt", 0L);
        sanitizeListingUrls(listing);
        return listing;
    }

    public Listing findListing(String str) {
        if (str == null || str.isEmpty()) {
            return null;
        }
        ListingActions.Purchase purchaseFindPurchase = findPurchase(str);
        if (purchaseFindPurchase != null) {
            return purchaseFindPurchase.listing;
        }
        for (Listing listing : loadListings(KEY_RECENT)) {
            if (str.equals(listing.id)) {
                return listing;
            }
        }
        for (Listing listing2 : loadListings(KEY_LAST_RESULTS)) {
            if (str.equals(listing2.id)) {
                return listing2;
            }
        }
        for (Listing listing3 : loadListings(KEY_OVERFLOW)) {
            if (str.equals(listing3.id)) {
                return listing3;
            }
        }
        return null;
    }

    public void saveDescription(String str, String str2) {
        if (str == null || str.isEmpty() || str2 == null || str2.trim().isEmpty()) {
            return;
        }
        String strTrim = str2.trim();
        if (strTrim.length() > MAX_DESCRIPTION_CHARS) {
            strTrim = strTrim.substring(0, MAX_DESCRIPTION_CHARS);
        }
        synchronized (STORAGE_LOCK) {
            try {
                JSONObject jSONObjectLoadDescriptions = loadDescriptions();
                jSONObjectLoadDescriptions.put(str, strTrim);
                pruneDescriptionsMap(jSONObjectLoadDescriptions);
                commitStoredString(KEY_DESCRIPTIONS, jSONObjectLoadDescriptions.toString(), "وصف الإعلان");
            } catch (JSONException e) {
                reportStorageError("تعذّر حفظ وصف إعلان: " + safeMessage(e));
            }
            updateDescriptionInList(KEY_RECENT, str, strTrim);
            updateDescriptionInList(KEY_LAST_RESULTS, str, strTrim);
            updateDescriptionInList(KEY_OVERFLOW, str, strTrim);
            updateDescriptionInPurchases(str, strTrim);
            int iClassifyDescription = ListingFilter.classifyDescription(strTrim);
            if (iClassifyDescription != 0) {
                try {
                    JSONObject jSONObjectLoadClassifications = loadClassifications();
                    jSONObjectLoadClassifications.put(str, iClassifyDescription);
                    pruneClassifications(jSONObjectLoadClassifications);
                    commitStoredString(KEY_CLASSIFICATIONS, jSONObjectLoadClassifications.toString(), "تصنيف الإعلان");
                } catch (JSONException e2) {
                    reportStorageError("تعذّر حفظ تصنيف إعلان: " + safeMessage(e2));
                }
            }
        }
        // وصف لاحق يكشف أن الظاهر في الإشعار ملحق فقط: لا يبقى مضللًا.
        String displayedId = prefs().getString(KEY_NOTIFICATION_LISTING_ID, "");
        if (NotificationPolicy.isDisplayedListing(displayedId, str)) {
            Listing displayed = new Listing();
            displayed.id = str;
            displayed.title = prefs().getString(KEY_NOTIFICATION_LISTING_TITLE, "");
            displayed.description = strTrim;
            if (ListingFilter.isAccessoryOnlyListing(displayed)) {
                cancelDisplayedNotificationIfMatches(str);
            }
        }
    }

    private void updateDescriptionInPurchases(String str, String str2) {
        List<ListingActions.Purchase> listLoadPurchasesLocked = loadPurchasesLocked();
        boolean z = false;
        for (ListingActions.Purchase purchase : listLoadPurchasesLocked) {
            if (str.equals(purchase.listing.id)) {
                purchase.listing.description = str2;
                z = true;
            }
        }
        if (z) {
            SharedPreferences.Editor editorEdit = prefs().edit();
            if (putPurchases(editorEdit, listLoadPurchasesLocked)) {
                commitEditor(editorEdit, "وصف إعلان مغلق");
            }
        }
    }

    private void syncStoredClassifications(Map<String, Integer> map, Map<String, String> map2) {
        if (map == null || map.isEmpty()) {
            return;
        }
        synchronized (STORAGE_LOCK) {
            syncClassificationsInList(KEY_RECENT, map, map2);
            syncClassificationsInList(KEY_LAST_RESULTS, map, map2);
            syncClassificationsInList(KEY_OVERFLOW, map, map2);
        }
    }

    private void syncClassificationsInList(String str, Map<String, Integer> map, Map<String, String> map2) {
        JSONArray jSONArrayLoadJsonArray = loadJsonArray(str);
        boolean z = false;
        for (int i = 0; i < jSONArrayLoadJsonArray.length(); i++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayLoadJsonArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null) {
                String str2 = "";
                Integer num = map.get(jSONObjectOptJSONObject.optString("id", ""));
                if (num != null && num.intValue() != 0 && jSONObjectOptJSONObject.optInt("edition", 0) != num.intValue()) {
                    try {
                        jSONObjectOptJSONObject.put("edition", num.intValue());
                        String str3 = map2.get(jSONObjectOptJSONObject.optString("id", ""));
                        if (str3 != null) {
                            str2 = str3;
                        }
                        jSONObjectOptJSONObject.put("editionSource", str2);
                        z = true;
                    } catch (JSONException e) {
                        reportStorageError("تعذّر مزامنة تصنيف محفوظ: " + safeMessage(e));
                    }
                }
            }
        }
        if (z) {
            commitStoredString(str, jSONArrayLoadJsonArray.toString(), "تصنيفات القوائم");
        }
    }

    private void updateDescriptionInList(String str, String str2, String str3) {
        JSONArray jSONArrayLoadJsonArray = loadJsonArray(str);
        boolean z = false;
        for (int i = 0; i < jSONArrayLoadJsonArray.length(); i++) {
            JSONObject jSONObjectOptJSONObject = jSONArrayLoadJsonArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null && str2.equals(jSONObjectOptJSONObject.optString("id", ""))) {
                try {
                    jSONObjectOptJSONObject.put("description", str3);
                    z = true;
                } catch (JSONException e) {
                    reportStorageError("تعذّر تحديث وصف محفوظ: " + safeMessage(e));
                }
            }
        }
        if (z) {
            commitStoredString(str, jSONArrayLoadJsonArray.toString(), "وصف القوائم");
        }
    }

    private JSONObject toJson(Listing listing) {
        sanitizeListingUrls(listing);
        JSONObject jSONObject = new JSONObject();
        try {
            jSONObject.put("id", listing.id);
            jSONObject.put("title", listing.title);
            jSONObject.put("url", listing.url);
            jSONObject.put("imageUrl", listing.imageUrl);
            jSONObject.put("city", listing.city);
            jSONObject.put("ageText", listing.ageText);
            String str = "";
            String strSubstring = listing.description == null ? "" : listing.description;
            if (strSubstring.length() > MAX_DESCRIPTION_CHARS) {
                strSubstring = strSubstring.substring(0, MAX_DESCRIPTION_CHARS);
            }
            jSONObject.put("description", strSubstring);
            jSONObject.put("ageMinutes", listing.ageMinutes);
            jSONObject.put("edition", listing.edition);
            if (listing.editionSource != null) {
                str = listing.editionSource;
            }
            jSONObject.put("editionSource", str);
            jSONObject.put("price", listing.price);
            jSONObject.put("seenAt", listing.seenAt);
        } catch (JSONException e) {
            reportStorageError("تعذّر تحويل إعلان للحفظ: " + safeMessage(e));
        }
        return jSONObject;
    }

    private static long parseLong(String str) {
        if (str != null) {
            try {
                if (str.trim().isEmpty()) {
                    return -1L;
                }
                return Long.parseLong(str.trim());
            } catch (NumberFormatException e) {
                return -1L;
            }
        }
        return -1L;
    }

    static boolean isInterruption(Throwable th) {
        while (th != null) {
            if (!(th instanceof InterruptedIOException) && !(th instanceof InterruptedException)) {
                th = th.getCause();
            } else {
                return true;
            }
        }
        return false;
    }

    private static String safeMessage(Exception exc) {
        String message = exc.getMessage();
        return (message == null || message.isEmpty()) ? exc.getClass().getSimpleName() : message;
    }

    public static String formatTime12(long j) {
        if (j <= 0) {
            return "لم يتم بعد";
        }
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("h:mm a", new Locale("ar", "SA"));
        simpleDateFormat.setTimeZone(TimeZone.getTimeZone("Asia/Riyadh"));
        return simpleDateFormat.format(new Date(j));
    }

    public static String formatDateTime12(long j) {
        if (j <= 0) {
            return "غير معروف";
        }
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy/MM/dd h:mm a", new Locale("ar", "SA"));
        simpleDateFormat.setTimeZone(TimeZone.getTimeZone("Asia/Riyadh"));
        return simpleDateFormat.format(new Date(j));
    }
}
