package com.ali.rasidalerts;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.text.InputFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.ali.rasidalerts.ListingActions;
import com.ali.rasidalerts.MonitorEngine;
import com.ali.rasidalerts.UiTheme;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/* loaded from: classes.dex */
public class MainActivity extends Activity {
    private static int COLOR_ACCENT;
    private static int COLOR_ACCENT2;
    private static int COLOR_BG;
    private static int COLOR_BLUE_TEXT;
    private static int COLOR_CARD;
    private static int COLOR_DANGER;
    private static int COLOR_ERROR;
    private static int COLOR_FIELD;
    private static int COLOR_GREEN;
    private static int COLOR_HEADER_ON_BG;
    private static int COLOR_MUTED;
    private static int COLOR_STROKE;
    private static int COLOR_SWITCH_THUMB_OFF;
    private static int COLOR_SWITCH_TRACK_OFF;
    private static int COLOR_SWITCH_TRACK_ON;
    private static int COLOR_TEXT;

    // حقول UiTheme.Palette الجديدة (تُقرأ مباشرة دون ألوان hardcoded)
    private static int COLOR_ACCENT_DEEP;
    private static int COLOR_CYAN;
    private static int COLOR_CYAN_BG;
    private static int COLOR_CYAN_BORDER;
    private static int COLOR_DIVIDER;
    private static int COLOR_GREEN_TINT;
    private static int COLOR_NEUTRAL;
    private static int COLOR_NEUTRAL_TINT;
    private static int COLOR_ON_ACCENT;

    private static final int RADIUS_CARD_DP = UiTheme.RADIUS_CARD;
    private static final int RADIUS_BTN_DP = UiTheme.RADIUS_BUTTON;
    private static final int RADIUS_PILL_DP = UiTheme.RADIUS_PILL;

    private static final int TAB_RADAR = 0;
    private static final int TAB_HISTORY = 1;
    private static final int TAB_SETTINGS = 2;

    private static final long IMAGE_CACHE_MAX_BYTES = 8388608;
    private static final int IMAGE_DOWNLOAD_MAX_BYTES = 1572864;
    private static final ExecutorService IMAGE_EXECUTOR;
    private static final int REQ_POST_NOTIFICATIONS = 1001;

    private LinearLayout advancedContainer;
    private EditText aiKeyInput;
    private TextView aiStatusView;
    private LinearLayout alertsContainer;
    private EditText cityInput;
    private EditText codeInput;
    private MonitorEngine engine;
    private TextView headerStatusText;
    private View homeScroll;
    private View homeView;
    private View infoScroll;
    private EditText keywordInput;
    private EditText maxPriceInput;
    private View monitorBar;
    private TextView monitorStatus;
    private TextView monitorSubtitleText;
    private Switch monitorSwitch;
    private TextView monitorTitleText;
    private View navHomeDot;
    private TextView navHomeLabel;
    private LinearLayout navHomeTab;
    private View navHistoryDot;
    private TextView navHistoryLabel;
    private LinearLayout navHistoryTab;
    private View navInfoDot;
    private TextView navInfoLabel;
    private LinearLayout navInfoTab;
    private LinearLayout purchasesContainer;
    private TextView purchaseTotalText;
    private TextView purchaseCountText;
    private TextView purchaseAvgText;
    private TextView purchaseHeroSubText;
    private LinearLayout recentContainer;
    private TextView recentCountText;
    private View recentProgressFill;
    private View recentProgressTrack;
    private TextView statusLastCheckText;
    private TextView statusStateText;
    private Handler uiHandler;

    private final List<JSONObject> alerts = new ArrayList<>();
    private final Map<String, Bitmap> imageCache = new LinkedHashMap<>(16, 0.75f, true);
    private long imageCacheBytes = 0;
    private final Map<Integer, TextView> editionNames = new HashMap<>();
    private boolean switchUiReady = false;
    private final Map<Integer, View> editionCards = new HashMap<>();
    private final Map<Integer, TextView> editionBadges = new HashMap<>();
    private final Map<Integer, TextView> intervalPills = new HashMap<>();
    private boolean showingInfo = false;
    private String lastRecentSignature = "";
    private String lastRecentCheapSignature = "";
    private long lastReviveAt = 0;
    private boolean showingDetails = false;
    private boolean showingAiSettings = false;
    private boolean showingPurchaseLog = false;
    private boolean showingAbout = false;
    private boolean detailsReturnToPurchaseLog = false;
    private boolean purchaseLogReturnToInfo = false;
    private boolean darkMode = UiTheme.DEFAULT_DARK;
    private int detailsToken = 0;

    private final Runnable statusTicker = new Runnable() {
        @Override
        public void run() {
            MainActivity.this.refreshMonitorStatus();
            if (!MainActivity.this.showingDetails) {
                MainActivity.this.renderRecent();
            }
            if (MainActivity.this.uiHandler != null) {
                MainActivity.this.uiHandler.postDelayed(this, 30000L);
            }
        }
    };

    static {
        applyPalette(UiTheme.DEFAULT_DARK);
        IMAGE_EXECUTOR = Executors.newFixedThreadPool(2);
    }

    private static void applyPalette(boolean isDark) {
        UiTheme.Palette palette = UiTheme.of(isDark);
        COLOR_BG = palette.bg;
        COLOR_CARD = palette.card;
        COLOR_FIELD = palette.field;
        COLOR_ACCENT = palette.accent;
        COLOR_ACCENT2 = palette.accent2;
        COLOR_GREEN = palette.green;
        COLOR_DANGER = palette.danger;
        COLOR_TEXT = palette.text;
        COLOR_MUTED = palette.muted;
        COLOR_BLUE_TEXT = palette.accentText;
        COLOR_ERROR = palette.error;
        COLOR_STROKE = palette.stroke;
        COLOR_SWITCH_THUMB_OFF = palette.switchThumbOff;
        COLOR_SWITCH_TRACK_ON = palette.switchTrackOn;
        COLOR_SWITCH_TRACK_OFF = palette.switchTrackOff;
        COLOR_HEADER_ON_BG = palette.headerOnBg;
        COLOR_ACCENT_DEEP = palette.accentDeep;
        COLOR_CYAN = palette.cyan;
        COLOR_CYAN_BG = withAlpha(palette.cyan, isDark ? 28 : 20);
        COLOR_CYAN_BORDER = withAlpha(palette.cyan, isDark ? 92 : 76);
        COLOR_DIVIDER = palette.divider;
        COLOR_GREEN_TINT = palette.greenTint;
        COLOR_NEUTRAL = palette.neutral;
        COLOR_NEUTRAL_TINT = palette.neutralTint;
        COLOR_ON_ACCENT = palette.onAccent;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    @Override
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        MonitorEngine monitorEngine = new MonitorEngine(this);
        this.engine = monitorEngine;
        monitorEngine.ensureChannels();
        boolean isDark = this.engine.prefs().getBoolean(UiTheme.KEY_DARK_MODE, UiTheme.DEFAULT_DARK);
        this.darkMode = isDark;
        applyPalette(isDark);
        applyWindowBars();
        this.engine.trimStoredListings();
        new Thread(new Runnable() {
            @Override
            public void run() {
                VaultStore.cleanupExpired(MainActivity.this.getFilesDir(), System.currentTimeMillis());
            }
        }).start();
        this.uiHandler = new Handler(Looper.getMainLooper());
        loadAlerts();
        View root = buildUi();
        this.homeView = root;
        setContentView(root);
        refreshMonitorStatus();
        renderAlerts();
        renderRecent();
        renderPurchases();
        reviveMonitoringIfEnabled();
        handleListingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleListingIntent(intent);
    }

    private void handleListingIntent(Intent intent) {
        String listingId;
        if (intent == null || (listingId = intent.getStringExtra(MonitorEngine.EXTRA_LISTING_ID)) == null || listingId.isEmpty()) {
            return;
        }
        ListingActions.Purchase purchase = this.engine.findPurchase(listingId);
        if (purchase != null) {
            openDetails(purchase.listing, purchase.purchasedAt, purchase.status);
            return;
        }
        Listing listing = this.engine.findListing(listingId);
        if (listing == null) {
            return;
        }
        openDetails(listing);
    }

    private void reviveMonitoringIfEnabled() {
        if (this.engine == null || !isMonitoring()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastReviveAt < 60000) {
            return;
        }
        this.lastReviveAt = now;
        try {
            AlarmReceiver.schedule(this);
        } catch (Exception e) {
        }
        sendMonitorServiceAction(MonitorService.ACTION_RESCHEDULE);
    }

    private void sendMonitorServiceAction(String action) {
        try {
            Intent intent = new Intent(this, MonitorService.class);
            intent.setAction(action);
            startForegroundService(intent);
        } catch (Exception e) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        reviveMonitoringIfEnabled();
        refreshMonitorStatus();
        if (!this.showingDetails) {
            renderRecent();
        }
        Handler handler = this.uiHandler;
        if (handler != null) {
            handler.removeCallbacks(this.statusTicker);
            this.uiHandler.postDelayed(this.statusTicker, 30000L);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        Handler handler = this.uiHandler;
        if (handler != null) {
            handler.removeCallbacks(this.statusTicker);
        }
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackground(pageBackground());
        this.homeScroll = buildHomePage();
        View infoPage = buildInfoPage();
        this.infoScroll = infoPage;
        infoPage.setVisibility(View.GONE);
        root.addView(this.homeScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        root.addView(this.infoScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        root.addView(buildBottomNav(), matchWrap());
        updateNav();
        return root;
    }

    private ScrollView pageScroll() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scrollView.setFillViewport(true);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        return scrollView;
    }

    private LinearLayout pageRoot() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        layout.setPadding(dp(16), dp(18), dp(16), dp(28));
        return layout;
    }

    private View buildHomePage() {
        ScrollView scroll = pageScroll();
        LinearLayout root = pageRoot();
        scroll.addView(root, matchWrap());

        // رأس الرادار
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView appTitle = text("راصد الإعلانات", 24, COLOR_TEXT, true);
        titleCol.addView(appTitle, matchWrap());

        LinearLayout badgeRow = new LinearLayout(this);
        badgeRow.setOrientation(LinearLayout.HORIZONTAL);
        badgeRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        badgeRow.setGravity(Gravity.CENTER_VERTICAL);
        badgeRow.setPadding(0, dp(8), 0, 0);

        TextView statusBadge = text("", 12, COLOR_MUTED, true);
        this.headerStatusText = statusBadge;
        statusBadge.setPadding(dp(12), dp(5), dp(12), dp(5));
        badgeRow.addView(statusBadge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView verText = text(AppVersion.label(this), 11, COLOR_MUTED, false);
        LinearLayout.LayoutParams verLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        verLp.setMarginStart(dp(10));
        badgeRow.addView(verText, verLp);

        titleCol.addView(badgeRow, matchWrap());
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView themeBtn = text(this.darkMode ? "☀" : "☾", 18, COLOR_TEXT, true);
        themeBtn.setGravity(Gravity.CENTER);
        themeBtn.setBackground(rounded(COLOR_CARD, RADIUS_BTN_DP, COLOR_STROKE));
        themeBtn.setContentDescription(this.darkMode ? "الوضع الفاتح" : "الوضع الليلي");
        themeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.setDarkMode(!MainActivity.this.darkMode);
            }
        });
        LinearLayout.LayoutParams themeLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        themeLp.gravity = Gravity.TOP;
        themeLp.setMarginEnd(dp(8));
        header.addView(themeBtn, themeLp);

        TextView settingsBtn = text("⚙", 19, COLOR_TEXT, true);
        settingsBtn.setGravity(Gravity.CENTER);
        settingsBtn.setBackground(rounded(COLOR_CARD, RADIUS_BTN_DP, COLOR_STROKE));
        settingsBtn.setContentDescription("الإعدادات والمعلومات");
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.showInfo(true);
            }
        });
        LinearLayout.LayoutParams settingsLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        settingsLp.gravity = Gravity.TOP;
        header.addView(settingsBtn, settingsLp);

        root.addView(header, matchWrap());
        root.addView(spacer(14), matchWrap());

        // شريط اختيار الإصدار
        root.addView(buildEditionsCard(), matchWrap());
        root.addView(spacer(12), matchWrap());

        // معدل الفحص (Segmented Control)
        root.addView(buildIntervalCard(), matchWrap());
        root.addView(spacer(12), matchWrap());

        // مفتاح تشغيل الرصد
        root.addView(buildMonitorSwitchCard(), matchWrap());
        root.addView(spacer(12), matchWrap());

        // بطاقة حالة الرصد والأزرار
        root.addView(buildStatusCard(), matchWrap());
        root.addView(spacer(18), matchWrap());

        // عنوان قائمة أحدث 5 إعلانات مع مؤشر التقدم السماوي
        LinearLayout listHeader = new LinearLayout(this);
        listHeader.setOrientation(LinearLayout.HORIZONTAL);
        listHeader.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        listHeader.setGravity(Gravity.CENTER_VERTICAL);
        listHeader.setPadding(dp(2), dp(2), dp(2), dp(2));

        listHeader.addView(text("أحدث 5 أجهزة", 18, COLOR_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView countBadge = text("0 من 5", 11, COLOR_CYAN, true);
        this.recentCountText = countBadge;
        countBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        countBadge.setBackground(rounded(COLOR_CYAN_BG, RADIUS_PILL_DP, COLOR_CYAN_BORDER));
        listHeader.addView(countBadge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(listHeader, matchWrap());

        // شريط تقدم رفيع يوضح الامتلاء من 5
        LinearLayout progressTrack = new LinearLayout(this);
        progressTrack.setOrientation(LinearLayout.HORIZONTAL);
        progressTrack.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        progressTrack.setBackground(rounded(COLOR_STROKE, RADIUS_PILL_DP, Color.TRANSPARENT));
        this.recentProgressTrack = progressTrack;

        View progressFill = new View(this);
        progressFill.setBackground(rounded(COLOR_CYAN, RADIUS_PILL_DP, Color.TRANSPARENT));
        this.recentProgressFill = progressFill;
        progressTrack.addView(progressFill, new LinearLayout.LayoutParams(0, dp(4), 0f));
        View progressRest = new View(this);
        progressRest.setTag("rest");
        progressTrack.addView(progressRest, new LinearLayout.LayoutParams(0, dp(4), 5f));

        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        trackLp.topMargin = dp(8);
        trackLp.bottomMargin = dp(12);
        root.addView(progressTrack, trackLp);

        LinearLayout listContainer = new LinearLayout(this);
        this.recentContainer = listContainer;
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(this.recentContainer, matchWrap());

        return scroll;
    }

    private View buildEditionsCard() {
        LinearLayout wrapper = card();
        wrapper.setPadding(dp(14), dp(12), dp(14), dp(14));

        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        labelRow.addView(text("الإصدار المطلوب", 13, COLOR_MUTED, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        labelRow.addView(text("اختر واحدًا أو أكثر", 11, COLOR_MUTED, false), wrapWrap());
        wrapper.addView(labelRow, matchWrap());

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams rowLp = matchWrap();
        rowLp.topMargin = dp(10);
        wrapper.addView(row, rowLp);

        row.addView(editionCard("فات", 1), editionCardParams(false));
        row.addView(editionCard("سليم", 2), editionCardParams(true));
        row.addView(editionCard("برو", 4), editionCardParams(true));
        updateEditionCards();
        return wrapper;
    }

    private LinearLayout.LayoutParams editionCardParams(boolean withStartMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        if (withStartMargin) {
            lp.setMarginStart(dp(8));
        }
        return lp;
    }

    private View editionCard(String title, final int maskBit) {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        pill.setGravity(Gravity.CENTER);
        pill.setMinimumHeight(dp(42));
        pill.setPadding(dp(10), dp(9), dp(10), dp(9));
        pill.setContentDescription("إصدار " + title);

        TextView name = text(title, 14, COLOR_TEXT, true);
        name.setGravity(Gravity.CENTER);
        pill.addView(name, wrapWrap());
        this.editionNames.put(Integer.valueOf(maskBit), name);

        TextView check = text("", 12, Color.WHITE, true);
        check.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        checkLp.setMarginStart(dp(6));
        pill.addView(check, checkLp);

        this.editionCards.put(Integer.valueOf(maskBit), pill);
        this.editionBadges.put(Integer.valueOf(maskBit), check);

        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                int current = MainActivity.this.engine.editionMask();
                int next = (current & maskBit) != 0 ? current & (~maskBit) : current | maskBit;
                if (next == 0) {
                    MainActivity.this.toast("اختر إصدارًا واحدًا على الأقل");
                    return;
                }
                MainActivity.this.engine.setEditionMask(next);
                MainActivity.this.updateEditionCards();
                MainActivity.this.lastRecentSignature = "";
                MainActivity.this.lastRecentCheapSignature = "";
                MainActivity.this.renderRecent();
                MainActivity.this.refreshMonitorStatus();
            }
        });
        return pill;
    }

    private void updateEditionCards() {
        int mask = this.engine.editionMask();
        for (Map.Entry<Integer, View> entry : this.editionCards.entrySet()) {
            boolean selected = (entry.getKey().intValue() & mask) != 0;
            View pill = entry.getValue();
            if (selected) {
                pill.setBackground(rounded(COLOR_ACCENT, RADIUS_PILL_DP, COLOR_ACCENT));
            } else {
                pill.setBackground(rounded(COLOR_FIELD, RADIUS_PILL_DP, COLOR_STROKE));
            }
            TextView name = this.editionNames.get(entry.getKey());
            if (name != null) {
                name.setTextColor(selected ? Color.WHITE : COLOR_TEXT);
            }
            TextView check = this.editionBadges.get(entry.getKey());
            if (check != null) {
                if (selected) {
                    check.setVisibility(View.VISIBLE);
                    check.setText("✓");
                    check.setBackground(oval(withAlpha(COLOR_ON_ACCENT, 51), withAlpha(COLOR_ON_ACCENT, 102), 1));
                    check.setTextColor(COLOR_ON_ACCENT);
                } else {
                    check.setVisibility(View.GONE);
                    check.setText("");
                }
            }
        }
    }

    private View buildIntervalCard() {
        LinearLayout wrapper = card();
        wrapper.setPadding(dp(14), dp(12), dp(14), dp(12));

        wrapper.addView(text("معدل الفحص", 13, COLOR_MUTED, true), matchWrap());

        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        track.setPadding(dp(4), dp(4), dp(4), dp(4));
        track.setBackground(rounded(COLOR_FIELD, RADIUS_BTN_DP, COLOR_STROKE));
        LinearLayout.LayoutParams trackLp = matchWrap();
        trackLp.topMargin = dp(10);
        wrapper.addView(track, trackLp);

        track.addView(intervalPill(2, "كل دقيقتين"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        track.addView(intervalPill(5, "كل 5 دقائق"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        track.addView(intervalPill(8, "كل 8 دقائق"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        updateIntervalPills();
        return wrapper;
    }

    private TextView intervalPill(final int minutes, String labelText) {
        TextView pill = text(labelText, 13, COLOR_TEXT, true);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(6), dp(10), dp(6), dp(10));
        pill.setSingleLine(true);
        pill.setEllipsize(TextUtils.TruncateAt.END);
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (MainActivity.this.engine.intervalMinutes() == minutes) {
                    return;
                }
                boolean committed = MainActivity.this.engine.prefs().edit().putInt(MonitorEngine.KEY_INTERVAL, minutes).commit();
                MainActivity.this.updateIntervalPills();
                if (!committed) {
                    MainActivity.this.toast("تعذّر حفظ معدل الفحص");
                } else if (MainActivity.this.isMonitoring()) {
                    MainActivity.this.sendMonitorServiceAction(MonitorService.ACTION_RESCHEDULE);
                    MainActivity.this.toast("طُبّق فاصل الفحص الجديد");
                } else {
                    MainActivity.this.toast("حُفظ فاصل الفحص، وسيُطبَّق عند تشغيل الرصد");
                }
                MainActivity.this.refreshMonitorStatus();
            }
        });
        this.intervalPills.put(Integer.valueOf(minutes), pill);
        return pill;
    }

    private void updateIntervalPills() {
        int current = this.engine.intervalMinutes();
        for (Map.Entry<Integer, TextView> entry : this.intervalPills.entrySet()) {
            boolean selected = entry.getKey().intValue() == current;
            TextView pill = entry.getValue();
            pill.setTextColor(selected ? Color.WHITE : COLOR_MUTED);
            if (selected) {
                pill.setBackground(rounded(COLOR_ACCENT, 10, COLOR_ACCENT));
            } else {
                pill.setBackground(null);
            }
        }
    }

    private View buildMonitorSwitchCard() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(14), dp(16), dp(14));
        bar.setBackground(rounded(COLOR_CARD, RADIUS_CARD_DP, COLOR_STROKE));
        this.monitorBar = bar;

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        infoCol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = text("تشغيل الرصد", 17, COLOR_TEXT, true);
        this.monitorTitleText = title;
        infoCol.addView(title, matchWrap());

        TextView sub = text("جاهز لمراقبة الإعلانات…", 12, COLOR_MUTED, false);
        this.monitorSubtitleText = sub;
        sub.setPadding(0, dp(3), 0, 0);
        infoCol.addView(sub, matchWrap());

        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        colLp.setMarginEnd(dp(12));
        bar.addView(infoCol, colLp);

        Switch sw = new Switch(this);
        this.monitorSwitch = sw;
        sw.setShowText(false);
        sw.setThumbTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                new int[]{COLOR_ON_ACCENT, COLOR_SWITCH_THUMB_OFF}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                new int[]{COLOR_ACCENT, COLOR_SWITCH_TRACK_OFF}));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton compoundButton, boolean checked) {
                if (MainActivity.this.switchUiReady && checked != MainActivity.this.isMonitoring()) {
                    MainActivity.this.toggleMonitoring();
                }
            }
        });
        bar.addView(sw, wrapWrap());

        bar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.toggleMonitoring();
            }
        });
        return bar;
    }

    private View buildStatusCard() {
        LinearLayout statusCard = card();
        statusCard.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        metrics.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        metrics.setGravity(Gravity.CENTER_VERTICAL);
        metrics.setPadding(dp(6), dp(10), dp(6), dp(10));
        metrics.setBackground(rounded(COLOR_FIELD, RADIUS_BTN_DP, COLOR_STROKE));

        metrics.addView(statusColumn("المدينة", "الدمام", COLOR_TEXT), weightParams());
        metrics.addView(divider(), new LinearLayout.LayoutParams(dp(1), dp(34)));

        TextView lastCheckVal = statusColumnValue();
        this.statusLastCheckText = lastCheckVal;
        metrics.addView(statusColumnWithValue("آخر فحص", lastCheckVal), weightParams());
        metrics.addView(divider(), new LinearLayout.LayoutParams(dp(1), dp(34)));

        TextView stateVal = statusColumnValue();
        this.statusStateText = stateVal;
        metrics.addView(statusColumnWithValue("الحالة", stateVal), weightParams());
        statusCard.addView(metrics, matchWrap());

        TextView detailText = text("", 12, COLOR_MUTED, false);
        this.monitorStatus = detailText;
        detailText.setLineSpacing(0.0f, 1.38f);
        detailText.setPadding(dp(2), dp(10), dp(2), 0);
        statusCard.addView(detailText, matchWrap());

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams actionsLp = matchWrap();
        actionsLp.topMargin = dp(12);
        statusCard.addView(actions, actionsLp);

        Button checkBtn = button("فحص الآن", COLOR_ACCENT);
        checkBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.checkNow();
            }
        });
        actions.addView(checkBtn, weightParams());

        Button batteryBtn = secondaryButton("استثناء البطارية");
        LinearLayout.LayoutParams batLp = weightParams();
        batLp.setMarginStart(dp(10));
        batteryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.requestBatteryExemption();
            }
        });
        actions.addView(batteryBtn, batLp);

        return statusCard;
    }

    private LinearLayout.LayoutParams weightParams() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
    }

    private View divider() {
        View view = new View(this);
        view.setBackgroundColor(COLOR_DIVIDER);
        return view;
    }

    private TextView statusColumnValue() {
        TextView tv = text("", 13, COLOR_GREEN, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(2), dp(4), dp(2), 0);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private View statusColumn(String title, String value, int valueColor) {
        TextView tv = statusColumnValue();
        tv.setText(value);
        tv.setTextColor(valueColor);
        return statusColumnWithValue(title, tv);
    }

    private View statusColumnWithValue(String title, TextView valueView) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView label = text(title, 11, COLOR_MUTED, false);
        label.setGravity(Gravity.CENTER);
        col.addView(label, matchWrap());
        col.addView(valueView, matchWrap());
        return col;
    }

    private View buildInfoPage() {
        ScrollView scroll = pageScroll();
        LinearLayout root = pageRoot();
        scroll.addView(root, matchWrap());

        root.addView(text("الإعدادات والفلاتر", 24, COLOR_TEXT, true), matchWrap());
        TextView subtitle = text("مراقبة حراج الدمام • أجهزة PS5 • " + AppVersion.label(this), 13, COLOR_MUTED, false);
        subtitle.setPadding(0, dp(6), 0, dp(16));
        root.addView(subtitle, matchWrap());

        root.addView(buildThemeCard(), matchWrap());
        root.addView(spacer(12), matchWrap());
        root.addView(buildPurchaseLogEntryCard(), matchWrap());
        root.addView(spacer(12), matchWrap());
        root.addView(buildAiEntryCard(), matchWrap());
        root.addView(spacer(12), matchWrap());
        root.addView(buildCodeCard(), matchWrap());
        root.addView(spacer(12), matchWrap());
        root.addView(buildAboutEntryCard(), matchWrap());
        root.addView(spacer(14), matchWrap());

        final Button advancedBtn = secondaryButton("خيارات إضافية");
        root.addView(advancedBtn, matchWrap());

        LinearLayout adv = new LinearLayout(this);
        this.advancedContainer = adv;
        adv.setOrientation(LinearLayout.VERTICAL);
        adv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        adv.setVisibility(View.GONE);

        advancedBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                boolean show = MainActivity.this.advancedContainer.getVisibility() != View.VISIBLE;
                MainActivity.this.advancedContainer.setVisibility(show ? View.VISIBLE : View.GONE);
                advancedBtn.setText(show ? "إخفاء الخيارات الإضافية" : "خيارات إضافية");
            }
        });

        adv.addView(spacer(14), matchWrap());
        adv.addView(buildFormCard(), matchWrap());
        adv.addView(spacer(14), matchWrap());

        TextView savedTitle = text("تنبيهاتي المحفوظة", 18, COLOR_TEXT, true);
        savedTitle.setPadding(dp(2), dp(4), dp(2), dp(10));
        adv.addView(savedTitle, matchWrap());

        LinearLayout alertsList = new LinearLayout(this);
        this.alertsContainer = alertsList;
        alertsList.setOrientation(LinearLayout.VERTICAL);
        alertsList.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        adv.addView(this.alertsContainer, matchWrap());

        Button resetBtn = button("تصفير المرئي (للاختبار)", COLOR_DANGER);
        LinearLayout.LayoutParams resetLp = matchWrap();
        resetLp.topMargin = dp(14);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.confirmResetSeen();
            }
        });
        adv.addView(resetBtn, resetLp);
        root.addView(this.advancedContainer, matchWrap());

        return scroll;
    }

    /** بطاقة دخول قابلة للضغط بنفس أسلوب تصميم راصد الإعلانات. */
    private View buildEntryCard(String icon, int iconBg, int iconColor, String title, String subtitle, View.OnClickListener listener) {
        LinearLayout cardView = card();
        cardView.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView iconBox = text(icon, 16, iconColor, true);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(rounded(iconBg, RADIUS_BTN_DP, COLOR_STROKE));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        iconLp.setMarginEnd(dp(12));
        row.addView(iconBox, iconLp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        textCol.addView(text(title, 15, COLOR_TEXT, true), matchWrap());
        TextView sub = text(subtitle, 12, COLOR_MUTED, false);
        sub.setPadding(0, dp(3), 0, 0);
        textCol.addView(sub, matchWrap());
        row.addView(textCol, weightParams());

        TextView chevron = text("‹", 22, COLOR_MUTED, true);
        chevron.setGravity(Gravity.CENTER);
        chevron.setPadding(dp(8), 0, dp(2), 0);
        row.addView(chevron, wrapWrap());

        cardView.addView(row, matchWrap());
        cardView.setContentDescription(title);
        cardView.setOnClickListener(listener);
        return cardView;
    }

    private View buildPurchaseLogEntryCard() {
        return buildEntryCard("✓", COLOR_GREEN_TINT, COLOR_GREEN, "سجل الشراء", "إعلانات تم الشراء المحفوظة", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.openPurchaseLog();
            }
        });
    }

    private View buildAboutEntryCard() {
        return buildEntryCard("i", COLOR_ACCENT2, COLOR_CYAN, "لمحة عن التطبيق", "شرح التطبيق ورقم الإصدار", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.openAbout();
            }
        });
    }

    private void openPurchaseLog() {
        this.purchaseLogReturnToInfo = this.showingInfo;
        this.showingPurchaseLog = true;
        this.showingAbout = false;
        this.showingAiSettings = false;

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        shell.setBackground(pageBackground());

        ScrollView scroll = pageScroll();
        LinearLayout root = pageRoot();
        scroll.addView(root, matchWrap());

        root.addView(buildTopBar("سجل الشراء", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.closePurchaseLog();
            }
        }), matchWrap());

        TextView sub = text("الأجهزة التي اشتريتها فقط (آخر 100 شراء)", 12, COLOR_MUTED, false);
        sub.setPadding(dp(2), dp(8), dp(2), dp(14));
        root.addView(sub, matchWrap());

        root.addView(buildPurchaseLogCard(), matchWrap());

        shell.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        shell.addView(buildBottomNavFor(TAB_HISTORY), matchWrap());
        setContentView(shell);
        renderPurchases();
    }

    private void closePurchaseLog() {
        this.showingPurchaseLog = false;
        this.purchasesContainer = null;
        this.purchaseTotalText = null;
        this.purchaseCountText = null;
        this.purchaseAvgText = null;
        this.purchaseHeroSubText = null;
        View home = this.homeView;
        if (home != null) {
            setContentView(home);
        }
        showInfo(this.purchaseLogReturnToInfo);
    }

    private void openAbout() {
        this.showingAbout = true;
        this.showingPurchaseLog = false;
        this.purchasesContainer = null;

        ScrollView scroll = pageScroll();
        scroll.setBackground(pageBackground());
        LinearLayout root = pageRoot();
        scroll.addView(root, matchWrap());

        root.addView(buildTopBar("لمحة عن التطبيق", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.closeAbout();
            }
        }), matchWrap());

        root.addView(spacer(16), matchWrap());
        root.addView(buildAboutCard(), matchWrap());
        setContentView(scroll);
    }

    private void closeAbout() {
        this.showingAbout = false;
        View home = this.homeView;
        if (home != null) {
            setContentView(home);
        }
        showInfo(true);
    }

    private View buildPurchaseLogCard() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        // بطاقة إجمالي المشتريات (لون بلايستيشن الأساسي)
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        hero.setPadding(dp(18), dp(18), dp(18), dp(18));
        hero.setBackground(rounded(COLOR_ACCENT, RADIUS_CARD_DP, COLOR_ACCENT_DEEP));

        TextView heroLabel = text("إجمالي المشتريات", 13, withAlpha(COLOR_ON_ACCENT, 217), true);
        hero.addView(heroLabel, matchWrap());

        TextView heroTotal = text("0 ر.س", 28, COLOR_ON_ACCENT, true);
        heroTotal.setPadding(0, dp(6), 0, dp(4));
        this.purchaseTotalText = heroTotal;
        hero.addView(heroTotal, matchWrap());

        TextView heroSub = text("0 أجهزة مشتراة", 12, withAlpha(COLOR_ON_ACCENT, 204), false);
        this.purchaseHeroSubText = heroSub;
        hero.addView(heroSub, matchWrap());

        container.addView(hero, matchWrap());
        container.addView(spacer(12), matchWrap());

        // صف إحصائيات سريعة
        LinearLayout statsRow = new LinearLayout(this);
        statsRow.setOrientation(LinearLayout.HORIZONTAL);
        statsRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout countCard = card();
        countCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView countVal = text("0", 20, COLOR_TEXT, true);
        this.purchaseCountText = countVal;
        countCard.addView(countVal, matchWrap());
        TextView countLbl = text("أجهزة تم شراؤها", 11, COLOR_MUTED, false);
        countLbl.setPadding(0, dp(4), 0, 0);
        countCard.addView(countLbl, matchWrap());
        statsRow.addView(countCard, weightParams());

        LinearLayout avgCard = card();
        avgCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        TextView avgVal = text("—", 20, COLOR_TEXT, true);
        this.purchaseAvgText = avgVal;
        avgCard.addView(avgVal, matchWrap());
        TextView avgLbl = text("متوسط السعر", 11, COLOR_MUTED, false);
        avgLbl.setPadding(0, dp(4), 0, 0);
        avgCard.addView(avgLbl, matchWrap());
        LinearLayout.LayoutParams avgLp = weightParams();
        avgLp.setMarginStart(dp(10));
        statsRow.addView(avgCard, avgLp);

        container.addView(statsRow, matchWrap());
        container.addView(spacer(14), matchWrap());

        // قائمة الإعلانات المشتراة
        LinearLayout list = new LinearLayout(this);
        this.purchasesContainer = list;
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        container.addView(this.purchasesContainer, matchWrap());

        container.addView(spacer(14), matchWrap());

        // ملاحظة توضيحية محفوظة بنفس الدقة
        LinearLayout noteCard = card();
        noteCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView note = text("إعلانات «تم الشراء» فقط (آخر 100 شراء)، محفوظة في جوالك فقط. إعادة نشر الإعلان نفسه بصورته ووصفه تُخفى حتى تحذف سجل شرائه من هنا أو يخرج من آخر 100 شراء؛ إعلان مختلف من نفس الشخص يظهر عادي. «عدم الشراء» لا يظهر في هذا السجل، لكنه ما زال يمنع إعادة نشر الإعلان نفسه.", 12, COLOR_MUTED, false);
        note.setLineSpacing(0.0f, 1.4f);
        noteCard.addView(note, matchWrap());
        container.addView(noteCard, matchWrap());

        return container;
    }

    private void renderPurchases() {
        LinearLayout linearLayout = this.purchasesContainer;
        if (!this.showingPurchaseLog || linearLayout == null || this.engine == null) {
            return;
        }
        linearLayout.removeAllViews();

        // العرض للشراء فقط؛ سجلات عدم الشراء تبقى محفوظة داخليًا ببصمتها
        // لمنع إعادة النشر ولا تُحذف ولا تظهر هنا.
        List<ListingActions.Purchase> purchased = ListingActions.purchasedOnly(this.engine.loadPurchases());

        long totalPrice = 0;
        int pricedCount = 0;
        for (ListingActions.Purchase p : purchased) {
            if (p.listing != null && p.listing.price >= 0) {
                totalPrice += p.listing.price;
                pricedCount++;
            }
        }
        int totalCount = purchased.size();
        if (this.purchaseTotalText != null) {
            this.purchaseTotalText.setText(String.format(Locale.US, "%,d", Long.valueOf(totalPrice)) + " ر.س");
        }
        if (this.purchaseHeroSubText != null) {
            this.purchaseHeroSubText.setText(devicesCountLabel(totalCount));
        }
        if (this.purchaseCountText != null) {
            this.purchaseCountText.setText(String.valueOf(totalCount));
        }
        if (this.purchaseAvgText != null) {
            if (pricedCount > 0) {
                long avg = Math.round((double) totalPrice / (double) pricedCount);
                this.purchaseAvgText.setText(String.format(Locale.US, "%,d", Long.valueOf(avg)) + " ر.س");
            } else {
                this.purchaseAvgText.setText("—");
            }
        }

        if (purchased.isEmpty()) {
            LinearLayout empty = card();
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(dp(20), dp(28), dp(20), dp(28));
            TextView icon = text("✓", 22, COLOR_GREEN, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(oval(COLOR_GREEN_TINT, withAlpha(COLOR_GREEN, 96), 1));
            empty.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
            TextView emptyTitle = text("لا إعلانات شراء محفوظة بعد.", 16, COLOR_TEXT, true);
            emptyTitle.setGravity(Gravity.CENTER);
            emptyTitle.setPadding(0, dp(12), 0, dp(6));
            empty.addView(emptyTitle, matchWrap());
            TextView emptyBody = text("عندما تضغط «تم الشراء» داخل تفاصيل أي إعلان سيظهر هنا مع الإجمالي ومتوسط السعر.", 13, COLOR_MUTED, false);
            emptyBody.setGravity(Gravity.CENTER);
            emptyBody.setLineSpacing(0.0f, 1.38f);
            empty.addView(emptyBody, matchWrap());
            linearLayout.addView(empty, matchWrap());
            return;
        }

        for (int i = 0; i < purchased.size(); i++) {
            final ListingActions.Purchase purchase = purchased.get(i);
            final Listing listing = purchase.listing;

            LinearLayout itemCard = card();
            itemCard.setPadding(dp(12), dp(12), dp(12), dp(12));
            if (i > 0) {
                LinearLayout.LayoutParams cardLp = matchWrap();
                cardLp.topMargin = dp(10);
                itemCard.setLayoutParams(cardLp);
            }

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            View thumb = listingThumbnail(listing.imageUrl, 58, 12, 240);
            LinearLayout.LayoutParams thumbLp = new LinearLayout.LayoutParams(dp(58), dp(58));
            thumbLp.setMarginEnd(dp(12));
            topRow.addView(thumb, thumbLp);

            LinearLayout infoCol = new LinearLayout(this);
            infoCol.setOrientation(LinearLayout.VERTICAL);
            infoCol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

            TextView titleView = text(listing.title, 15, COLOR_TEXT, true);
            titleView.setMaxLines(2);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            infoCol.addView(titleView, matchWrap());

            TextView priceView = text(priceLabel(listing), 15, COLOR_TEXT, true);
            priceView.setPadding(0, dp(4), 0, 0);
            infoCol.addView(priceView, matchWrap());

            TextView metaView = text(listing.cityText() + " • " + MonitorEngine.formatDateTime12(purchase.purchasedAt), 12, COLOR_MUTED, false);
            metaView.setPadding(0, dp(3), 0, 0);
            infoCol.addView(metaView, matchWrap());

            topRow.addView(infoCol, weightParams());
            itemCard.addView(topRow, matchWrap());

            LinearLayout bottomRow = new LinearLayout(this);
            bottomRow.setOrientation(LinearLayout.HORIZONTAL);
            bottomRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            bottomRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams brLp = matchWrap();
            brLp.topMargin = dp(10);

            TextView boughtBadge = pill("تم الشراء", COLOR_GREEN_TINT, withAlpha(COLOR_GREEN, 96), COLOR_GREEN);
            bottomRow.addView(boughtBadge, wrapWrap());

            View gap = new View(this);
            bottomRow.addView(gap, new LinearLayout.LayoutParams(0, 1, 1.0f));

            final TextView deleteBtn = text("حذف", 12, COLOR_ON_ACCENT, true);
            deleteBtn.setGravity(Gravity.CENTER);
            deleteBtn.setPadding(dp(14), dp(7), dp(14), dp(7));
            deleteBtn.setBackground(rounded(COLOR_NEUTRAL, RADIUS_BTN_DP, COLOR_NEUTRAL));
            deleteBtn.setContentDescription("حذف من سجل الشراء وإلغاء منع إعادة النشر");
            deleteBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    deleteBtn.setEnabled(false);
                    MainActivity.this.toast(MainActivity.this.engine.deletePurchase(ListingActions.keyOf(listing)) ? "تم الحذف وأُلغي منع إعادة النشر" : "تعذّر الحذف من السجل");
                    MainActivity.this.lastRecentSignature = "";
                    MainActivity.this.lastRecentCheapSignature = "";
                    MainActivity.this.renderPurchases();
                    MainActivity.this.renderRecent();
                }
            });
            bottomRow.addView(deleteBtn, wrapWrap());
            itemCard.addView(bottomRow, brLp);

            itemCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    MainActivity.this.openDetails(listing, purchase.purchasedAt, purchase.status);
                }
            });
            linearLayout.addView(itemCard);
        }
    }

    private String devicesCountLabel(int count) {
        if (count == 0) {
            return "لا أجهزة مشتراة بعد";
        }
        if (count == 1) {
            return "جهاز واحد مشترى";
        }
        if (count == 2) {
            return "جهازان مشتريان";
        }
        if (count <= 10) {
            return count + " أجهزة مشتراة";
        }
        return count + " جهاز مشترى";
    }

    private View buildCodeCard() {
        LinearLayout codeCard = card();
        codeCard.setPadding(dp(16), dp(14), dp(16), dp(16));
        codeCard.addView(text("الكود", 16, COLOR_TEXT, true), matchWrap());
        EditText input = input("أدخل الكود", 524417);
        this.codeInput = input;
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
        this.codeInput.setGravity(Gravity.CENTER);
        this.codeInput.setTextDirection(View.TEXT_DIRECTION_LTR);
        this.codeInput.setContentDescription("الكود");
        LinearLayout.LayoutParams inLp = matchWrap();
        inLp.topMargin = dp(12);
        codeCard.addView(this.codeInput, inLp);

        Button confirmBtn = button("تأكيد", COLOR_ACCENT);
        LinearLayout.LayoutParams btnLp = matchWrap();
        btnLp.topMargin = dp(10);
        confirmBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.submitCode();
            }
        });
        codeCard.addView(confirmBtn, btnLp);
        return codeCard;
    }

    private void submitCode() {
        EditText input = this.codeInput;
        String code = input == null ? "" : input.getText().toString().trim();
        if (input != null) {
            input.setText("");
        }
        if (!CodeGate.isValid(code)) {
            toast("الكود غير صحيح");
        } else {
            startActivity(new Intent(this, PrivateVaultActivity.class));
        }
    }

    private View buildAiEntryCard() {
        return buildEntryCard("✦", COLOR_CYAN_BG, COLOR_CYAN, "ذكاء رسالة البائع", "وضع مفتاح Gemini وحفظه واختباره", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.openAiSettings();
            }
        });
    }

    private void openAiSettings() {
        this.showingAiSettings = true;
        ScrollView scroll = pageScroll();
        scroll.setBackground(pageBackground());
        LinearLayout root = pageRoot();
        scroll.addView(root, matchWrap());

        root.addView(buildTopBar("ذكاء رسالة البائع", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.closeAiSettings();
            }
        }), matchWrap());

        root.addView(spacer(16), matchWrap());
        root.addView(buildAiCard(), matchWrap());
        setContentView(scroll);
    }

    private void closeAiSettings() {
        this.showingAiSettings = false;
        EditText input = this.aiKeyInput;
        if (input != null) {
            input.setText("");
        }
        View home = this.homeView;
        if (home != null) {
            setContentView(home);
        }
        showInfo(true);
    }

    private View buildAiCard() {
        LinearLayout aiCard = card();
        TextView desc = text("اختياري: الصق مفتاح Gemini المجاني من Google AI Studio ليفهم وصف الإعلان وصورته الرئيسية بدقة أعلى عند ضغط «نسخ رسالة للبائع» فقط. إذا فشل أو انتهى الحد المجاني ترجع الرسالة العادية. المفتاح يُحفظ مشفرًا على جوالك ولا يؤثر على الفحص.", 13, COLOR_MUTED, false);
        desc.setLineSpacing(0.0f, 1.4f);
        aiCard.addView(desc, matchWrap());

        TextView status = text("", 13, COLOR_CYAN, true);
        this.aiStatusView = status;
        status.setPadding(dp(12), dp(8), dp(12), dp(8));
        status.setBackground(rounded(COLOR_NEUTRAL_TINT, RADIUS_BTN_DP, COLOR_STROKE));
        LinearLayout.LayoutParams statusLp = matchWrap();
        statusLp.topMargin = dp(12);
        aiCard.addView(status, statusLp);
        refreshAiStatus();

        EditText keyInput = input("الصق مفتاح Gemini هنا", 524417);
        this.aiKeyInput = keyInput;
        keyInput.setGravity(Gravity.CENTER);
        this.aiKeyInput.setTextDirection(View.TEXT_DIRECTION_LTR);
        this.aiKeyInput.setContentDescription("مفتاح Gemini");
        LinearLayout.LayoutParams inLp = matchWrap();
        inLp.topMargin = dp(12);
        aiCard.addView(this.aiKeyInput, inLp);

        Button saveBtn = button("حفظ المفتاح", COLOR_ACCENT);
        LinearLayout.LayoutParams saveLp = matchWrap();
        saveLp.topMargin = dp(12);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.saveAiKey();
            }
        });
        aiCard.addView(saveBtn, saveLp);

        final Button testBtn = secondaryButton("اختبار الاتصال");
        LinearLayout.LayoutParams testLp = matchWrap();
        testLp.topMargin = dp(10);
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.testAiConnection(testBtn);
            }
        });
        aiCard.addView(testBtn, testLp);

        Button getKeyBtn = secondaryButton("استخراج مفتاح مجاني من Google");
        LinearLayout.LayoutParams getLp = matchWrap();
        getLp.topMargin = dp(10);
        getKeyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                try {
                    MainActivity.this.startActivity(new Intent("android.intent.action.VIEW", Uri.parse("https://aistudio.google.com/apikey")));
                } catch (Exception e) {
                    MainActivity.this.toast("تعذّر فتح المتصفح");
                }
            }
        });
        aiCard.addView(getKeyBtn, getLp);

        Button delBtn = button("حذف المفتاح", COLOR_DANGER);
        LinearLayout.LayoutParams delLp = matchWrap();
        delLp.topMargin = dp(10);
        delBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                AiKeyStore.delete(MainActivity.this);
                if (MainActivity.this.aiKeyInput != null) {
                    MainActivity.this.aiKeyInput.setText("");
                }
                MainActivity.this.refreshAiStatus();
                MainActivity.this.toast("تم حذف المفتاح");
            }
        });
        aiCard.addView(delBtn, delLp);

        return aiCard;
    }

    private void refreshAiStatus() {
        if (this.aiStatusView == null) {
            return;
        }
        if (AiKeyStore.hasKey(this)) {
            String lastFour = AiKeyStore.lastFour(this);
            this.aiStatusView.setText(lastFour.isEmpty() ? "✓ المفتاح محفوظ" : "✓ المفتاح محفوظ (ينتهي بـ " + lastFour + ")");
            this.aiStatusView.setTextColor(COLOR_GREEN);
            return;
        }
        this.aiStatusView.setText("لا مفتاح محفوظ — الرسالة العادية تعمل");
        this.aiStatusView.setTextColor(COLOR_CYAN);
    }

    private void saveAiKey() {
        EditText input = this.aiKeyInput;
        String key = input == null ? "" : input.getText().toString().trim();
        if (!AiKeyStore.looksValid(key)) {
            toast("المفتاح غير مكتمل، تأكد من نسخه كاملًا");
            return;
        }
        boolean saved = AiKeyStore.save(this, key);
        if (input != null) {
            input.setText("");
        }
        refreshAiStatus();
        toast(saved ? "تم حفظ المفتاح مشفرًا" : "تعذّر حفظ المفتاح");
    }

    private void testAiConnection(final Button btn) {
        EditText input = this.aiKeyInput;
        String key = input == null ? "" : input.getText().toString().trim();
        if (!AiKeyStore.looksValid(key)) {
            key = AiKeyStore.load(this);
        }
        final String finalKey = key;
        if (finalKey == null) {
            toast("الصق المفتاح أو احفظه أولًا");
            return;
        }
        btn.setEnabled(false);
        btn.setText("جارٍ اختبار الاتصال…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = GeminiClient.testConnection(finalKey);
                MainActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btn.setEnabled(true);
                        btn.setText("اختبار الاتصال");
                        MainActivity.this.toast(ok ? "الاتصال ناجح، المفتاح يعمل" : "تعذّر الاتصال، تأكد من المفتاح والنت");
                    }
                });
            }
        }).start();
    }

    private View buildBottomNav() {
        return buildBottomNavFor(-1);
    }

    private View buildBottomNavFor(final int fixedTab) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setBackground(topRounded(COLOR_CARD, RADIUS_CARD_DP, COLOR_STROKE));
        bar.setPadding(dp(12), dp(8), dp(12), dp(10));

        final boolean isMainBar = fixedTab < 0;

        LinearLayout homeTab = buildNavTab("◎", "الرادار", isMainBar ? null : new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.showingPurchaseLog = false;
                MainActivity.this.purchasesContainer = null;
                View home = MainActivity.this.homeView;
                if (home != null) {
                    setContentView(home);
                }
                MainActivity.this.showInfo(false);
            }
        });
        if (isMainBar) {
            this.navHomeTab = homeTab;
            this.navHomeDot = homeTab.findViewWithTag("dot");
            this.navHomeLabel = (TextView) homeTab.findViewWithTag("label");
            homeTab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    MainActivity.this.showInfo(false);
                }
            });
        }

        LinearLayout historyTab = buildNavTab("✓", "سجل الشراء", isMainBar ? null : new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (fixedTab != TAB_HISTORY) {
                    MainActivity.this.openPurchaseLog();
                }
            }
        });
        if (isMainBar) {
            this.navHistoryTab = historyTab;
            this.navHistoryDot = historyTab.findViewWithTag("dot");
            this.navHistoryLabel = (TextView) historyTab.findViewWithTag("label");
            historyTab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    MainActivity.this.openPurchaseLog();
                }
            });
        }

        LinearLayout infoTab = buildNavTab("⚙", "الإعدادات", isMainBar ? null : new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.showingPurchaseLog = false;
                MainActivity.this.purchasesContainer = null;
                View home = MainActivity.this.homeView;
                if (home != null) {
                    setContentView(home);
                }
                MainActivity.this.showInfo(true);
            }
        });
        if (isMainBar) {
            this.navInfoTab = infoTab;
            this.navInfoDot = infoTab.findViewWithTag("dot");
            this.navInfoLabel = (TextView) infoTab.findViewWithTag("label");
            infoTab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    MainActivity.this.showInfo(true);
                }
            });
        }

        bar.addView(homeTab, weightParams());
        bar.addView(historyTab, weightParams());
        bar.addView(infoTab, weightParams());

        if (!isMainBar) {
            styleNavTab(homeTab, homeTab.findViewWithTag("dot"), (TextView) homeTab.findViewWithTag("label"), fixedTab == TAB_RADAR);
            styleNavTab(historyTab, historyTab.findViewWithTag("dot"), (TextView) historyTab.findViewWithTag("label"), fixedTab == TAB_HISTORY);
            styleNavTab(infoTab, infoTab.findViewWithTag("dot"), (TextView) infoTab.findViewWithTag("label"), fixedTab == TAB_SETTINGS);
        }

        return bar;
    }

    private LinearLayout buildNavTab(String iconGlyph, String labelText, View.OnClickListener listener) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(dp(4), dp(6), dp(4), dp(6));

        View dot = new View(this);
        dot.setTag("dot");
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(18), dp(3));
        dotLp.bottomMargin = dp(4);
        tab.addView(dot, dotLp);

        TextView label = text(iconGlyph + "\n" + labelText, 12, COLOR_MUTED, true);
        label.setTag("label");
        label.setGravity(Gravity.CENTER);
        label.setLineSpacing(0.0f, 1.25f);
        tab.addView(label, wrapWrap());

        if (listener != null) {
            tab.setOnClickListener(listener);
        }
        return tab;
    }

    private void styleNavTab(LinearLayout tab, View dot, TextView label, boolean active) {
        if (tab == null) {
            return;
        }
        if (dot != null) {
            dot.setBackground(rounded(active ? COLOR_CYAN : Color.TRANSPARENT, RADIUS_PILL_DP, Color.TRANSPARENT));
        }
        if (label != null) {
            label.setTextColor(active ? COLOR_CYAN : COLOR_MUTED);
        }
        tab.setBackground(active ? rounded(COLOR_CYAN_BG, RADIUS_BTN_DP, Color.TRANSPARENT) : null);
    }

    private void showInfo(boolean info) {
        this.showingInfo = info;
        View home = this.homeScroll;
        if (home != null) {
            home.setVisibility(info ? View.GONE : View.VISIBLE);
        }
        View settings = this.infoScroll;
        if (settings != null) {
            settings.setVisibility(info ? View.VISIBLE : View.GONE);
        }
        updateNav();
        if (info) {
            renderPurchases();
        } else {
            refreshMonitorStatus();
            renderRecent();
        }
    }

    private void updateNav() {
        styleNavTab(this.navHomeTab, this.navHomeDot, this.navHomeLabel, !this.showingInfo);
        styleNavTab(this.navHistoryTab, this.navHistoryDot, this.navHistoryLabel, false);
        styleNavTab(this.navInfoTab, this.navInfoDot, this.navInfoLabel, this.showingInfo);
    }

    private View buildFormCard() {
        LinearLayout formCard = card();
        formCard.addView(text("إنشاء تنبيه", 18, COLOR_TEXT, true), matchWrap());
        formCard.addView(label("كلمة البحث"), matchWrap());
        EditText kw = input("مثال: سوني 5", 1);
        this.keywordInput = kw;
        kw.setText("سوني 5");
        formCard.addView(this.keywordInput, matchWrap());

        formCard.addView(label("المدينة"), matchWrap());
        EditText city = input("مثال: الدمام", 1);
        this.cityInput = city;
        city.setText("الدمام");
        formCard.addView(this.cityInput, matchWrap());

        TextView note = text("إصدارات سوني 5 تُختار من شرائح «فات / سليم / برو» في الشاشة الرئيسية.", 12, COLOR_MUTED, false);
        note.setPadding(0, dp(14), 0, 0);
        formCard.addView(note, matchWrap());

        formCard.addView(label("أقصى سعر (اختياري، بالريال)"), matchWrap());
        EditText maxP = input("اتركه فارغًا لأي سعر", 2);
        this.maxPriceInput = maxP;
        formCard.addView(maxP, matchWrap());

        Button saveBtn = button("حفظ التنبيه", COLOR_ACCENT);
        LinearLayout.LayoutParams saveLp = matchWrap();
        saveLp.topMargin = dp(16);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.saveAlertFromForm();
            }
        });
        formCard.addView(saveBtn, saveLp);
        return formCard;
    }

    private View buildThemeCard() {
        LinearLayout themeCard = card();
        themeCard.setPadding(dp(14), dp(14), dp(14), dp(14));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView iconBox = text(this.darkMode ? "☾" : "☀", 17, COLOR_CYAN, true);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(rounded(COLOR_ACCENT2, RADIUS_BTN_DP, COLOR_STROKE));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        iconLp.setMarginEnd(dp(12));
        row.addView(iconBox, iconLp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        textCol.addView(text("الوضع الليلي", 15, COLOR_TEXT, true), matchWrap());
        TextView sub = text("مظهر داكن مريح للعين، ويُحفظ اختيارك", 12, COLOR_MUTED, false);
        sub.setPadding(0, dp(3), 0, 0);
        textCol.addView(sub, matchWrap());
        row.addView(textCol, weightParams());

        Switch sw = new Switch(this);
        sw.setShowText(false);
        sw.setContentDescription("الوضع الليلي");
        sw.setThumbTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                new int[]{COLOR_ON_ACCENT, COLOR_SWITCH_THUMB_OFF}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                new int[]{COLOR_ACCENT, COLOR_SWITCH_TRACK_OFF}));
        sw.setChecked(this.darkMode);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton compoundButton, boolean checked) {
                if (checked != MainActivity.this.darkMode) {
                    MainActivity.this.setDarkMode(checked);
                }
            }
        });
        row.addView(sw, wrapWrap());

        themeCard.addView(row, matchWrap());
        themeCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.setDarkMode(!MainActivity.this.darkMode);
            }
        });
        return themeCard;
    }

    private void setDarkMode(boolean isDark) {
        if (isDark == this.darkMode) {
            return;
        }
        this.darkMode = isDark;
        this.engine.prefs().edit().putBoolean(UiTheme.KEY_DARK_MODE, isDark).apply();
        applyPalette(isDark);
        applyWindowBars();
        String kw = this.keywordInput == null ? null : this.keywordInput.getText().toString();
        String city = this.cityInput == null ? null : this.cityInput.getText().toString();
        String maxP = this.maxPriceInput != null ? this.maxPriceInput.getText().toString() : null;
        boolean advOpen = this.advancedContainer != null && this.advancedContainer.getVisibility() == View.VISIBLE;
        this.switchUiReady = false;
        this.showingAiSettings = false;
        this.showingPurchaseLog = false;
        this.showingAbout = false;
        this.detailsReturnToPurchaseLog = false;
        this.purchasesContainer = null;
        this.purchaseTotalText = null;
        this.purchaseCountText = null;
        this.purchaseAvgText = null;
        this.purchaseHeroSubText = null;
        this.lastRecentSignature = "";
        this.lastRecentCheapSignature = "";
        View root = buildUi();
        this.homeView = root;
        setContentView(root);
        if (kw != null && this.keywordInput != null) {
            this.keywordInput.setText(kw);
        }
        if (city != null && this.cityInput != null) {
            this.cityInput.setText(city);
        }
        if (maxP != null && this.maxPriceInput != null) {
            this.maxPriceInput.setText(maxP);
        }
        if (advOpen && this.advancedContainer != null) {
            this.advancedContainer.setVisibility(View.VISIBLE);
        }
        showInfo(this.showingInfo);
        refreshMonitorStatus();
        renderAlerts();
        renderRecent();
        renderPurchases();
        toast(isDark ? "تم تفعيل الوضع الليلي" : "تم تفعيل الوضع الفاتح");
    }

    private void applyWindowBars() {
        Window window = getWindow();
        if (window == null) {
            return;
        }
        window.setStatusBarColor(COLOR_BG);
        window.setNavigationBarColor(COLOR_CARD);
        int flags = window.getDecorView().getSystemUiVisibility();
        if (this.darkMode) {
            flags = flags & (-8193) & (-17);
        } else {
            flags = flags | 8192 | 16;
        }
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private View buildAboutCard() {
        LinearLayout aboutCard = card();
        TextView body = text("راصد الإعلانات تطبيق مستقل وليس تابعًا لمنصة حراج.\n\nالرصد يعمل من جوالك نفسه أثناء تشغيل الخدمة: يفحص صفحات بحث حراج المفلترة دوريًا، ويرصد جهاز سوني 5 نفسه فقط حسب اختيارك (فات/سليم/برو، واحد أو أكثر)، ويستبعد تلقائيًا الملحقات والمنتجات الجانبية المتوافقة معه فلا تظهر ولا تُنبّه ولا تأخذ مكانًا من آخر 5 إعلانات. لا يعرض ولا ينبّه إلا بإعلان عمره معروف وساعتان أو أقل، ويصنّف الإصدار من العنوان ثم الوصف، ويحتفظ بآخر 5 إعلانات فقط.\n\nالتنبيه إشعار واحد لأحدث إعلان: إذا جاء إعلان أحدث يختفي إشعار السابق ويحل الجديد مكانه وينبّه من جديد، فلا تتكدس الإشعارات. الضغط على الإشعار يفتح تفاصيل الإعلان داخل التطبيق (الصورة والوصف والسعر)، ومنها زر فتح الإعلان في حراج.\n\nلا يوجد ضمان كامل: إيقاف الخدمة، أو توفير البطارية، أو انقطاع النت، أو حظر الموقع للفحص قد يوقف الرصد أو يؤخّره. فعّل استثناء البطارية لأفضل استمرارية.\n\n" + AppVersion.label(this) + " — يظهر رقم الإصدار في الشاشة الرئيسية ويتحدث مع كل تحديث.", 14, COLOR_MUTED, false);
        body.setLineSpacing(0.0f, 1.45f);
        aboutCard.addView(body, matchWrap());
        return aboutCard;
    }

    private void renderRecent() {
        if (this.recentContainer == null) {
            return;
        }
        long now = System.currentTimeMillis();
        SharedPreferences prefs = this.engine.prefs();
        boolean monitoring = isMonitoring();
        int emptyKind = EmptyListingsState.kind(
                monitoring,
                prefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L),
                prefs.getLong(MonitorEngine.KEY_LAST_SUCCESS, 0L),
                prefs.getLong(MonitorEngine.KEY_MONITORING_SINCE, 0L),
                prefs.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L),
                prefs.getString(MonitorEngine.KEY_LAST_ERROR, ""),
                now,
                this.engine.intervalMinutes());

        String cheapSig = this.engine.editionMask() + "|" + emptyKind + "|" + monitoring + "|"
                + prefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L) + "|"
                + prefs.getLong(MonitorEngine.KEY_LAST_SUCCESS, 0L) + "|"
                + prefs.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L) + "|"
                + String.valueOf(prefs.getString(MonitorEngine.KEY_LAST_ERROR, "")).hashCode() + "|"
                + prefs.getInt(MonitorEngine.KEY_NEW_COUNT, 0) + "|"
                + String.valueOf(prefs.getString(MonitorEngine.KEY_HIDDEN, "")).hashCode() + "|"
                + String.valueOf(prefs.getString(MonitorEngine.KEY_PURCHASES, "")).hashCode() + "|"
                + (now / 60000);
        if (cheapSig.equals(this.lastRecentCheapSignature) && this.recentContainer.getChildCount() > 0) {
            return;
        }
        this.lastRecentCheapSignature = cheapSig;

        List<Listing> visible = RecentListings.visible(
                this.engine.loadListings(MonitorEngine.KEY_RECENT),
                this.engine.loadListings(MonitorEngine.KEY_LAST_RESULTS),
                this.engine.editionMask(),
                now,
                this.engine.hiddenKeys(now));
        int count = Math.min(visible.size(), 5);
        updateRecentProgress(count);

        StringBuilder sig = new StringBuilder();
        sig.append(this.engine.editionMask()).append('|').append(emptyKind).append('|').append(monitoring).append('|');
        for (int i = 0; i < count; i++) {
            Listing l = visible.get(i);
            sig.append(l.id).append(':').append(l.price).append(':').append(l.city).append(':')
                    .append(l.edition).append(':').append(l.currentAgeMinutes(now)).append(':')
                    .append(l.imageUrl).append(';');
        }
        String sigStr = sig.toString();
        if (sigStr.equals(this.lastRecentSignature) && this.recentContainer.getChildCount() > 0) {
            return;
        }
        this.lastRecentSignature = sigStr;
        this.recentContainer.removeAllViews();

        if (visible.isEmpty()) {
            LinearLayout empty = card();
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(dp(20), dp(26), dp(20), dp(26));
            TextView icon = text(emptyKind != 0 ? "!" : "◎", 20, emptyKind != 0 ? COLOR_ERROR : COLOR_CYAN, true);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(oval(emptyKind != 0 ? withAlpha(COLOR_ERROR, 32) : COLOR_CYAN_BG,
                    emptyKind != 0 ? withAlpha(COLOR_ERROR, 96) : COLOR_CYAN_BORDER, 1));
            empty.addView(icon, new LinearLayout.LayoutParams(dp(46), dp(46)));

            TextView titleView = text(EmptyListingsState.title(emptyKind), 16, emptyKind != 0 ? COLOR_ERROR : COLOR_TEXT, true);
            titleView.setGravity(Gravity.CENTER);
            titleView.setPadding(0, dp(12), 0, dp(6));
            empty.addView(titleView, matchWrap());

            TextView bodyView = text(EmptyListingsState.body(emptyKind, this.engine.editionMask(), monitoring), 13, COLOR_MUTED, false);
            bodyView.setGravity(Gravity.CENTER);
            bodyView.setLineSpacing(0.0f, 1.4f);
            empty.addView(bodyView, matchWrap());
            this.recentContainer.addView(empty, matchWrap());
            return;
        }

        for (int i = 0; i < count; i++) {
            final Listing listing = visible.get(i);
            final boolean isFeatured = (i == 0);

            LinearLayout itemCard = isFeatured ? cardHighlighted() : card();
            itemCard.setPadding(dp(14), dp(14), dp(14), dp(12));
            if (i > 0) {
                LinearLayout.LayoutParams lp = matchWrap();
                lp.topMargin = dp(10);
                itemCard.setLayoutParams(lp);
            }

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            View thumb = listingThumbnail(listing.imageUrl, 76, RADIUS_BTN_DP, 240);
            LinearLayout.LayoutParams thumbLp = new LinearLayout.LayoutParams(dp(76), dp(76));
            thumbLp.setMarginEnd(dp(12));
            topRow.addView(thumb, thumbLp);

            LinearLayout infoCol = new LinearLayout(this);
            infoCol.setOrientation(LinearLayout.VERTICAL);
            infoCol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

            // شريط الشارات أعلى العنوان
            LinearLayout tagsRow = new LinearLayout(this);
            tagsRow.setOrientation(LinearLayout.HORIZONTAL);
            tagsRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            tagsRow.setGravity(Gravity.CENTER_VERTICAL);

            if (isFeatured) {
                TextView latestTag = pill("الأحدث", COLOR_CYAN_BG, COLOR_CYAN_BORDER, COLOR_CYAN);
                LinearLayout.LayoutParams ltLp = wrapWrap();
                ltLp.setMarginEnd(dp(6));
                tagsRow.addView(latestTag, ltLp);
            }
            String edLabel = editionLabel(ListingFilter.displayEdition(listing));
            if (!edLabel.isEmpty()) {
                tagsRow.addView(pill(edLabel, COLOR_ACCENT2, COLOR_STROKE, COLOR_BLUE_TEXT), wrapWrap());
            }
            if (tagsRow.getChildCount() > 0) {
                LinearLayout.LayoutParams trLp = matchWrap();
                trLp.bottomMargin = dp(6);
                infoCol.addView(tagsRow, trLp);
            }

            TextView titleView = text(listing.title, 15, COLOR_TEXT, true);
            titleView.setMaxLines(2);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            titleView.setLineSpacing(0.0f, 1.2f);
            infoCol.addView(titleView, matchWrap());

            TextView priceView = text(priceLabel(listing), 17, isFeatured ? COLOR_CYAN : COLOR_TEXT, true);
            priceView.setPadding(0, dp(5), 0, 0);
            infoCol.addView(priceView, matchWrap());

            TextView metaView = text(listing.cityText() + " • " + listing.ageDisplayAt(now), 12, COLOR_MUTED, false);
            metaView.setPadding(0, dp(3), 0, 0);
            metaView.setSingleLine(true);
            metaView.setEllipsize(TextUtils.TruncateAt.END);
            infoCol.addView(metaView, matchWrap());

            topRow.addView(infoCol, weightParams());
            itemCard.addView(topRow, matchWrap());

            // خط فاصل رفيع ثم أزرار البطاقة
            View line = new View(this);
            line.setBackgroundColor(COLOR_DIVIDER);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
            lineLp.topMargin = dp(12);
            lineLp.bottomMargin = dp(10);
            itemCard.addView(line, lineLp);

            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            btnRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView detailsBtn = text("التفاصيل ورسالة البائع", 13, isFeatured ? COLOR_ON_ACCENT : COLOR_BLUE_TEXT, true);
            detailsBtn.setGravity(Gravity.CENTER);
            detailsBtn.setPadding(dp(12), dp(9), dp(12), dp(9));
            detailsBtn.setBackground(isFeatured
                    ? rounded(COLOR_ACCENT, RADIUS_BTN_DP, COLOR_ACCENT)
                    : rounded(COLOR_ACCENT2, RADIUS_BTN_DP, COLOR_STROKE));
            detailsBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    MainActivity.this.openDetails(listing);
                }
            });
            btnRow.addView(detailsBtn, weightParams());

            final TextView deleteBtn = text("حذف", 13, COLOR_ON_ACCENT, true);
            deleteBtn.setGravity(Gravity.CENTER);
            deleteBtn.setPadding(dp(16), dp(9), dp(16), dp(9));
            deleteBtn.setBackground(rounded(COLOR_NEUTRAL, RADIUS_BTN_DP, COLOR_NEUTRAL));
            deleteBtn.setContentDescription("حذف الإعلان");
            deleteBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    deleteBtn.setEnabled(false);
                    MainActivity.this.toast(MainActivity.this.engine.hideListing(listing) ? "تم حذف الإعلان" : "تعذّر حذف الإعلان");
                    MainActivity.this.lastRecentSignature = "";
                    MainActivity.this.lastRecentCheapSignature = "";
                    MainActivity.this.renderRecent();
                }
            });
            LinearLayout.LayoutParams delLp = wrapWrap();
            delLp.setMarginStart(dp(8));
            btnRow.addView(deleteBtn, delLp);

            itemCard.addView(btnRow, matchWrap());

            itemCard.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    MainActivity.this.openDetails(listing);
                }
            });
            this.recentContainer.addView(itemCard);
        }
    }

    private void updateRecentProgress(int count) {
        if (this.recentCountText != null) {
            this.recentCountText.setText(count + " من 5");
        }
        if (this.recentProgressFill != null && this.recentProgressTrack instanceof LinearLayout) {
            LinearLayout track = (LinearLayout) this.recentProgressTrack;
            float clamped = Math.max(0, Math.min(5, count));
            this.recentProgressFill.setLayoutParams(new LinearLayout.LayoutParams(0, dp(4), clamped));
            View rest = track.findViewWithTag("rest");
            if (rest != null) {
                rest.setLayoutParams(new LinearLayout.LayoutParams(0, dp(4), Math.max(0f, 5f - clamped)));
            }
        }
    }

    private String editionLabel(int edition) {
        if (edition == ListingFilter.EDITION_FAT) {
            return "فات";
        }
        if (edition == ListingFilter.EDITION_SLIM) {
            return "سليم";
        }
        if (edition == ListingFilter.EDITION_PRO) {
            return "برو";
        }
        return "";
    }

    private String priceLabel(Listing listing) {
        return listing.price < 0 ? "السعر غير مذكور" : String.format(Locale.US, "%,d", Long.valueOf(listing.price)) + " ر.س";
    }

    private void openDetails(Listing listing) {
        openDetails(listing, 0L, null);
    }

    private void openDetails(final Listing listing, long closedAt, final String closedStatus) {
        this.detailsReturnToPurchaseLog = this.showingPurchaseLog;
        this.showingDetails = true;
        final int token = this.detailsToken + 1;
        this.detailsToken = token;

        ScrollView scroll = pageScroll();
        scroll.setBackground(pageBackground());
        LinearLayout root = pageRoot();
        scroll.addView(root, matchWrap());

        root.addView(buildTopBar("تفاصيل الإعلان", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.closeDetails();
            }
        }), matchWrap());
        root.addView(spacer(14), matchWrap());

        // الصورة الرئيسية بحدود 16dp (مع خلفية PS5 أنيقة إذا لم تتوفر صورة)
        FrameLayout heroFrame = new FrameLayout(this);
        heroFrame.setBackground(rounded(COLOR_FIELD, RADIUS_CARD_DP, COLOR_STROKE));
        clipRounded(heroFrame, RADIUS_CARD_DP);
        TextView heroPlaceholder = text("PS5", 28, COLOR_CYAN, true);
        heroPlaceholder.setGravity(Gravity.CENTER);
        heroFrame.addView(heroPlaceholder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (listing.imageUrl != null && !listing.imageUrl.isEmpty()) {
            ImageView heroImg = new ImageView(this);
            heroImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            heroFrame.addView(heroImg, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            loadImage(listing.imageUrl, heroImg, 900);
        }
        root.addView(heroFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
        root.addView(spacer(14), matchWrap());

        // بطاقة الملخص الأساسية
        LinearLayout summaryCard = card();
        TextView titleView = text(listing.title, 19, COLOR_TEXT, true);
        titleView.setLineSpacing(0.0f, 1.25f);
        summaryCard.addView(titleView, matchWrap());

        TextView priceView = text(priceLabel(listing), 22, COLOR_CYAN, true);
        priceView.setPadding(0, dp(8), 0, 0);
        summaryCard.addView(priceView, matchWrap());

        StringBuilder meta = new StringBuilder();
        meta.append(listing.cityText()).append(" • ").append(listing.ageDisplayAt(System.currentTimeMillis()));
        if (listing.seenAt > 0) {
            meta.append(" • رُصد ").append(MonitorEngine.formatTime12(listing.seenAt));
        }
        TextView metaView = text(meta.toString(), 12, COLOR_MUTED, false);
        metaView.setLineSpacing(0.0f, 1.35f);
        metaView.setPadding(0, dp(6), 0, 0);
        summaryCard.addView(metaView, matchWrap());

        // شرائح المعلومات الحقيقية فقط (بدون تخزين مفبرك أو أخطاء نصية)
        LinearLayout chipsRow = new LinearLayout(this);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        chipsRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        chipsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams chipsLp = matchWrap();
        chipsLp.topMargin = dp(12);

        TextView noAccPill = pill("بدون ملحقات", COLOR_GREEN_TINT, withAlpha(COLOR_GREEN, 96), COLOR_GREEN);
        LinearLayout.LayoutParams naLp = wrapWrap();
        naLp.setMarginEnd(dp(8));
        chipsRow.addView(noAccPill, naLp);

        String ed = editionLabel(ListingFilter.displayEdition(listing));
        if (!ed.isEmpty()) {
            chipsRow.addView(pill("الإصدار: " + ed, COLOR_NEUTRAL_TINT, COLOR_STROKE, COLOR_TEXT), wrapWrap());
        }
        summaryCard.addView(chipsRow, chipsLp);
        root.addView(summaryCard, matchWrap());
        root.addView(spacer(12), matchWrap());

        // بطاقة الوصف
        LinearLayout descCard = card();
        descCard.addView(text("الوصف", 15, COLOR_TEXT, true), matchWrap());
        final TextView descText = text("", 14, COLOR_MUTED, false);
        descText.setLineSpacing(0.0f, 1.45f);
        descText.setPadding(0, dp(8), 0, 0);
        descCard.addView(descText, matchWrap());

        final Button retryDescBtn = secondaryButton("إعادة جلب الوصف");
        LinearLayout.LayoutParams retryLp = matchWrap();
        retryLp.topMargin = dp(12);
        retryDescBtn.setVisibility(View.GONE);
        descCard.addView(retryDescBtn, retryLp);
        root.addView(descCard, matchWrap());
        root.addView(spacer(12), matchWrap());

        // بطاقة رسالة البائع الجاهزة
        LinearLayout msgCard = new LinearLayout(this);
        msgCard.setOrientation(LinearLayout.VERTICAL);
        msgCard.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        msgCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        msgCard.setBackground(rounded(COLOR_ACCENT2, RADIUS_CARD_DP, COLOR_CYAN_BORDER));

        TextView msgTitle = text(AiKeyStore.hasKey(this) ? "رسالة جاهزة للبائع (مع دعم Gemini عند النسخ)" : "رسالة جاهزة للبائع (من الوصف)", 13, COLOR_CYAN, true);
        msgCard.addView(msgTitle, matchWrap());

        final TextView msgPreview = text(SellerMessage.build(listing), 13, COLOR_TEXT, false);
        msgPreview.setLineSpacing(0.0f, 1.45f);
        msgPreview.setPadding(0, dp(8), 0, 0);
        msgCard.addView(msgPreview, matchWrap());

        retryDescBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.loadDescription(listing, descText, msgPreview, retryDescBtn, token);
            }
        });

        LinearLayout msgBtns = new LinearLayout(this);
        msgBtns.setOrientation(LinearLayout.HORIZONTAL);
        msgBtns.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams mbLp = matchWrap();
        mbLp.topMargin = dp(14);

        Button openHarajBtn = button("فتح الإعلان في حراج", COLOR_ACCENT);
        openHarajBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.openUrl(listing.url);
            }
        });
        msgBtns.addView(openHarajBtn, weightParams());

        final Button copyMsgBtn = secondaryButton("نسخ رسالة للبائع");
        LinearLayout.LayoutParams copyLp = weightParams();
        copyLp.setMarginStart(dp(8));
        copyMsgBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.copySellerMessage(listing, copyMsgBtn);
            }
        });
        msgBtns.addView(copyMsgBtn, copyLp);

        msgCard.addView(msgBtns, mbLp);
        root.addView(msgCard, matchWrap());
        root.addView(spacer(14), matchWrap());

        // قسم القرار: تم الشراء / عدم الشراء أو حالة السجل المغلق
        if (closedAt > 0) {
            boolean notPurchased = ListingActions.STATUS_NOT_PURCHASED.equals(ListingActions.normalizeStatus(closedStatus));
            LinearLayout closedCard = card();
            closedCard.setBackground(rounded(notPurchased ? COLOR_NEUTRAL_TINT : COLOR_GREEN_TINT,
                    RADIUS_CARD_DP, notPurchased ? COLOR_STROKE : withAlpha(COLOR_GREEN, 96)));
            TextView closedText = text(
                    (notPurchased ? "عدم الشراء: " : "تم الشراء: ")
                            + MonitorEngine.formatDateTime12(closedAt)
                            + (notPurchased
                            ? "\nإعادة نشر الإعلان نفسه بصورته ووصفه مخفية، ولا يظهر هذا الإعلان في سجل الشراء؛ حذف السجل من هنا يلغي منع إعادة النشر."
                            : "\nإعادة نشر الإعلان نفسه بصورته ووصفه مخفية حتى تحذف سجل شرائه من سجل الشراء أو يخرج من آخر 100 شراء."),
                    13,
                    notPurchased ? COLOR_TEXT : COLOR_GREEN,
                    true);
            closedText.setLineSpacing(0.0f, 1.4f);
            closedCard.addView(closedText, matchWrap());

            final Button removeRecordBtn = button("حذف السجل وإلغاء منع إعادة النشر", COLOR_DANGER);
            LinearLayout.LayoutParams rmLp = matchWrap();
            rmLp.topMargin = dp(12);
            removeRecordBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    removeRecordBtn.setEnabled(false);
                    boolean deleted = MainActivity.this.engine.deletePurchase(ListingActions.keyOf(listing));
                    MainActivity.this.toast(deleted ? "تم الحذف وأُلغي منع إعادة النشر" : "تعذّر الحذف من السجل");
                    if (deleted) {
                        MainActivity.this.closeDetails();
                    } else {
                        removeRecordBtn.setEnabled(true);
                    }
                }
            });
            closedCard.addView(removeRecordBtn, rmLp);
            root.addView(closedCard, matchWrap());
        } else {
            LinearLayout decisionRow = new LinearLayout(this);
            decisionRow.setOrientation(LinearLayout.HORIZONTAL);
            decisionRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

            final Button boughtBtn = button("تم الشراء", Color.rgb(20, 128, 74));
            final Button notBoughtBtn = button("عدم الشراء", COLOR_DANGER);
            final boolean[] locked = {false};

            boughtBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (locked[0]) {
                        return;
                    }
                    locked[0] = true;
                    boughtBtn.setEnabled(false);
                    notBoughtBtn.setEnabled(false);
                    boolean ok = MainActivity.this.engine.markPurchased(listing, System.currentTimeMillis());
                    MainActivity.this.toast(ok ? "تم الشراء، حُفظ في سجل الشراء" : "تعذّر حفظ الشراء");
                    if (ok) {
                        MainActivity.this.closeDetails();
                        return;
                    }
                    locked[0] = false;
                    boughtBtn.setEnabled(true);
                    notBoughtBtn.setEnabled(true);
                }
            });
            notBoughtBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (locked[0]) {
                        return;
                    }
                    locked[0] = true;
                    boughtBtn.setEnabled(false);
                    notBoughtBtn.setEnabled(false);
                    boolean ok = MainActivity.this.engine.markNotPurchased(listing, System.currentTimeMillis());
                    MainActivity.this.toast(ok ? "عدم الشراء، سيُمنع ظهور إعادة نشر الإعلان نفسه" : "تعذّر حفظ عدم الشراء");
                    if (ok) {
                        MainActivity.this.closeDetails();
                        return;
                    }
                    locked[0] = false;
                    boughtBtn.setEnabled(true);
                    notBoughtBtn.setEnabled(true);
                }
            });

            LinearLayout.LayoutParams bLp = weightParams();
            bLp.setMarginEnd(dp(6));
            decisionRow.addView(boughtBtn, bLp);

            LinearLayout.LayoutParams nLp = weightParams();
            nLp.setMarginStart(dp(6));
            decisionRow.addView(notBoughtBtn, nLp);

            root.addView(decisionRow, matchWrap());
        }

        TextView verFooter = text(AppVersion.label(this), 11, COLOR_MUTED, false);
        verFooter.setGravity(Gravity.CENTER);
        verFooter.setPadding(0, dp(16), 0, 0);
        root.addView(verFooter, matchWrap());

        setContentView(scroll);
        loadDescription(listing, descText, msgPreview, retryDescBtn, token);
    }

    private void copySellerMessage(Listing listing, final Button btn) {
        final String fallback = SellerMessage.build(listing);
        final String apiKey = AiKeyStore.load(this);
        if (apiKey == null) {
            copyToClipboard(fallback, "تم نسخ الرسالة");
            return;
        }
        btn.setEnabled(false);
        btn.setText("جارٍ تحليل الإعلان…");
        Toast.makeText(this, "جارٍ تحليل الإعلان…", Toast.LENGTH_SHORT).show();
        final String title = listing.title;
        final String desc = listing.description;
        final int edition = listing.edition;
        final String imgUrl = listing.imageUrl;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String b64 = MainActivity.this.prepareListingImageBase64(imgUrl);
                final String aiMsg = GeminiClient.analyzeToMessage(apiKey, title, desc, edition, b64, b64 == null ? null : "image/jpeg");
                MainActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btn.setEnabled(true);
                        btn.setText("نسخ رسالة للبائع");
                        if (aiMsg != null) {
                            MainActivity.this.copyToClipboard(aiMsg, "تم نسخ الرسالة");
                        } else {
                            MainActivity.this.copyToClipboard(fallback, "تعذّر الذكاء، نُسخت الرسالة العادية");
                        }
                    }
                });
            }
        }).start();
    }

    private String prepareListingImageBase64(String url) {
        if (url == null || !UrlPolicy.isAllowedImageUrl(url)) {
            return null;
        }
        Bitmap decoded = null;
        Bitmap scaled = null;
        try {
            byte[] bytes = downloadImageBytes(url);
            if (bytes == null || bytes.length == 0) {
                return null;
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) {
                sample *= 2;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            if (decoded == null) {
                return null;
            }
            Bitmap bitmap = decoded;
            int width = decoded.getWidth();
            int height = decoded.getHeight();
            int maxSide = Math.max(width, height);
            if (maxSide > 1024) {
                float scale = 1024.0f / maxSide;
                scaled = Bitmap.createScaledBitmap(decoded,
                        Math.max(1, Math.round(width * scale)),
                        Math.max(1, Math.round(height * scale)), true);
                bitmap = scaled;
            }
            int[] qualities = {80, 65, 50};
            for (int quality : qualities) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                    return null;
                }
                byte[] jpeg = out.toByteArray();
                if (jpeg.length > 0 && jpeg.length <= 700000) {
                    return AiSellerMessage.encodeBase64(jpeg);
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        } finally {
            if (scaled != null && scaled != decoded) {
                scaled.recycle();
            }
            if (decoded != null) {
                decoded.recycle();
            }
        }
    }

    private void copyToClipboard(String text, String toastMsg) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService("clipboard");
        if (clipboard == null) {
            Toast.makeText(this, "تعذّر نسخ الرسالة", Toast.LENGTH_SHORT).show();
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("رسالة للبائع", text));
            Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show();
        }
    }

    private void closeDetails() {
        this.showingDetails = false;
        this.detailsToken++;
        boolean returnToPurchaseLog = this.detailsReturnToPurchaseLog;
        this.detailsReturnToPurchaseLog = false;
        refreshMonitorStatus();
        this.lastRecentSignature = "";
        this.lastRecentCheapSignature = "";
        if (returnToPurchaseLog) {
            openPurchaseLog();
            renderRecent();
            return;
        }
        this.showingPurchaseLog = false;
        this.purchasesContainer = null;
        this.purchaseTotalText = null;
        this.purchaseCountText = null;
        this.purchaseAvgText = null;
        this.purchaseHeroSubText = null;
        View home = this.homeView;
        if (home != null) {
            setContentView(home);
        }
        renderRecent();
        renderPurchases();
    }

    @Override
    public void onBackPressed() {
        if (this.showingDetails) {
            closeDetails();
            return;
        }
        if (this.showingPurchaseLog) {
            closePurchaseLog();
        } else if (this.showingAbout) {
            closeAbout();
        } else if (this.showingAiSettings) {
            closeAiSettings();
        } else if (this.showingInfo) {
            showInfo(false);
        } else {
            super.onBackPressed();
        }
    }

    private void loadDescription(final Listing listing, final TextView descView, final TextView msgPreview, final Button retryBtn, final int token) {
        if (listing.description != null && !listing.description.trim().isEmpty()) {
            descView.setTextColor(COLOR_MUTED);
            descView.setText(listing.description.trim());
            retryBtn.setVisibility(View.GONE);
            if (msgPreview != null) {
                msgPreview.setText(SellerMessage.build(listing));
            }
            return;
        }
        descView.setTextColor(COLOR_MUTED);
        descView.setText("جارٍ جلب الوصف…");
        retryBtn.setVisibility(View.GONE);
        new Thread(new Runnable() {
            @Override
            public void run() {
                String message = null;
                String fetched = null;
                try {
                    fetched = MainActivity.this.engine.fetchDescription(listing);
                } catch (Exception e) {
                    message = (e.getMessage() == null || e.getMessage().isEmpty()) ? "تعذّر جلب الوصف." : e.getMessage();
                }
                final String finalDesc = fetched;
                final String errorMsg = message;
                if (finalDesc != null && !finalDesc.trim().isEmpty()) {
                    listing.description = finalDesc.trim();
                    MainActivity.this.engine.saveDescription(listing.id, listing.description);
                }
                MainActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!MainActivity.this.showingDetails || token != MainActivity.this.detailsToken) {
                            return;
                        }
                        if (errorMsg != null) {
                            descView.setTextColor(MainActivity.COLOR_ERROR);
                            descView.setText(errorMsg);
                            retryBtn.setVisibility(View.VISIBLE);
                            return;
                        }
                        if (finalDesc == null || finalDesc.trim().isEmpty()) {
                            descView.setTextColor(MainActivity.COLOR_MUTED);
                            descView.setText("الوصف غير مذكور");
                            retryBtn.setVisibility(View.GONE);
                        } else {
                            descView.setTextColor(MainActivity.COLOR_MUTED);
                            descView.setText(finalDesc.trim());
                            retryBtn.setVisibility(View.GONE);
                            if (msgPreview != null) {
                                msgPreview.setText(SellerMessage.build(listing));
                            }
                        }
                    }
                });
            }
        }).start();
    }

    private void loadImage(final String url, final ImageView imageView, final int targetSize) {
        final String key = url + "#" + targetSize;
        imageView.setTag(key);
        if (url == null || !UrlPolicy.isAllowedImageUrl(url)) {
            return;
        }
        synchronized (this.imageCache) {
            Bitmap cached = this.imageCache.get(key);
            if (cached != null) {
                imageView.setImageBitmap(cached);
            } else {
                IMAGE_EXECUTOR.execute(new Runnable() {
                    @Override
                    public void run() {
                        byte[] bytes = MainActivity.this.downloadImageBytes(url);
                        if (bytes == null) {
                            return;
                        }
                        BitmapFactory.Options bounds = new BitmapFactory.Options();
                        bounds.inJustDecodeBounds = true;
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                            return;
                        }
                        int sample = 1;
                        while (true) {
                            int next = sample * 2;
                            if (Math.max(bounds.outWidth, bounds.outHeight) / next < targetSize) {
                                break;
                            }
                            sample = next;
                        }
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inSampleSize = sample;
                        final Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
                        if (bitmap == null) {
                            return;
                        }
                        MainActivity.this.cacheImage(key, bitmap);
                        MainActivity.this.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (key.equals(imageView.getTag())) {
                                    imageView.setImageBitmap(bitmap);
                                }
                            }
                        });
                    }
                });
            }
        }
    }

    // تنزيل صورة إعلان بحد 1.5MB وحتى 3 توجيهات،
    // مع فحص UrlPolicy.isAllowedImageUrl عند كل توجيه. يعيد null عند أي فشل.
    private byte[] downloadImageBytes(String initialUrl) {
        String url = initialUrl;
        for (int redirect = 0; redirect <= 3; redirect++) {
            if (!UrlPolicy.isAllowedImageUrl(url)) {
                return null;
            }
            HttpURLConnection connection = null;
            InputStream in = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty("User-Agent", UrlPolicy.asciiUserAgent(AppVersion.versionName(this)));
                int responseCode = connection.getResponseCode();
                if (responseCode == 301 || responseCode == 302 || responseCode == 303
                        || responseCode == 307 || responseCode == 308) {
                    if (redirect == 3) {
                        return null;
                    }
                    String location = connection.getHeaderField("Location");
                    if (location == null || location.isEmpty()) {
                        return null;
                    }
                    url = new URL(new URL(url), location).toString();
                    continue;
                }
                if (responseCode != 200) {
                    return null;
                }
                if (connection.getContentLength() > IMAGE_DOWNLOAD_MAX_BYTES) {
                    return null;
                }
                in = connection.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    if (out.size() + read > IMAGE_DOWNLOAD_MAX_BYTES) {
                        return null;
                    }
                    out.write(buffer, 0, read);
                }
                return out.toByteArray();
            } catch (Exception e) {
                return null;
            } finally {
                if (in != null) {
                    try {
                        in.close();
                    } catch (Exception ignored) {
                    }
                }
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }
        return null;
    }

    private void cacheImage(String key, Bitmap bitmap) {
        long byteCount = bitmap.getByteCount();
        if (byteCount <= 0 || byteCount > IMAGE_CACHE_MAX_BYTES) {
            return;
        }
        synchronized (this.imageCache) {
            Bitmap previous = this.imageCache.put(key, bitmap);
            if (previous != null) {
                this.imageCacheBytes -= previous.getByteCount();
            }
            this.imageCacheBytes += byteCount;
            Iterator<Map.Entry<String, Bitmap>> it = this.imageCache.entrySet().iterator();
            while (this.imageCacheBytes > IMAGE_CACHE_MAX_BYTES && it.hasNext()) {
                Map.Entry<String, Bitmap> entry = it.next();
                if (entry.getKey().equals(key)) {
                    break;
                }
                this.imageCacheBytes -= entry.getValue().getByteCount();
                it.remove();
            }
        }
    }

    private void renderAlerts() {
        LinearLayout container = this.alertsContainer;
        if (container == null) {
            return;
        }
        container.removeAllViews();
        if (this.alerts.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(text("لا توجد تنبيهات محفوظة بعد. الرصد يستخدم افتراضيًا: سوني 5 في الدمام.", 13, COLOR_MUTED, false), matchWrap());
            container.addView(empty, matchWrap());
            return;
        }
        for (int i = 0; i < this.alerts.size(); i++) {
            final JSONObject alert = this.alerts.get(i);
            final int alertIndex = i;
            LinearLayout itemCard = card();
            if (i > 0) {
                LinearLayout.LayoutParams lp = matchWrap();
                lp.topMargin = dp(10);
                itemCard.setLayoutParams(lp);
            }
            itemCard.addView(text(alert.optString("keyword", ""), 16, COLOR_TEXT, true), matchWrap());
            StringBuilder sb = new StringBuilder();
            sb.append("المدينة: ").append(alert.optString("city", ""));
            sb.append(" • الإصدار: ").append(alert.optString("edition", "الكل"));
            String maxP = alert.optString("maxPrice", "");
            sb.append(" • أقصى سعر: ");
            sb.append(maxP.isEmpty() ? "أي سعر" : maxP + " ر.س");
            TextView meta = text(sb.toString(), 12, COLOR_MUTED, false);
            meta.setPadding(0, dp(6), 0, dp(12));
            itemCard.addView(meta, matchWrap());

            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

            Button openBtn = button("فتح البحث في حراج", COLOR_ACCENT);
            openBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    List<String> urls = MainActivity.this.engine.searchUrls(alert);
                    if (!urls.isEmpty()) {
                        MainActivity.this.openUrl(urls.get(0));
                    }
                }
            });
            btns.addView(openBtn, weightParams());

            Button delBtn = button("حذف", COLOR_DANGER);
            LinearLayout.LayoutParams delLp = wrapWrap();
            delLp.setMarginStart(dp(8));
            delBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    MainActivity.this.alerts.remove(alertIndex);
                    MainActivity.this.persistAlerts();
                    MainActivity.this.renderAlerts();
                    MainActivity.this.toast("تم حذف التنبيه");
                }
            });
            btns.addView(delBtn, delLp);

            itemCard.addView(btns, matchWrap());
            container.addView(itemCard);
        }
    }

    private boolean isMonitoring() {
        return this.engine.prefs().getBoolean(MonitorEngine.KEY_MONITORING, false);
    }

    private void toggleMonitoring() {
        if (isMonitoring()) {
            this.engine.setMonitoring(false);
            MonitorService.stop(this);
            toast("تم إيقاف الرصد");
        } else {
            if (!notificationsAllowed()) {
                requestNotificationPermission();
            }
            this.engine.setMonitoring(true);
            MonitorService.start(this);
            toast("بدأ الرصد، أول فحص الآن");
        }
        Handler handler = this.uiHandler;
        if (handler != null) {
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.refreshMonitorStatus();
                    MainActivity.this.renderRecent();
                }
            }, 1200L);
        }
        refreshMonitorStatus();
    }

    private void checkNow() {
        toast("جارٍ الفحص…");
        if (isMonitoring()) {
            Intent intent = new Intent(this, MonitorService.class);
            intent.setAction(MonitorService.ACTION_CHECK_NOW);
            startService(intent);
            scheduleStatusRefresh();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final MonitorEngine.Result res = MainActivity.this.engine.checkNow();
                MainActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        MainActivity.this.refreshMonitorStatus();
                        MainActivity.this.renderRecent();
                        if (!res.error.isEmpty()) {
                            MainActivity.this.toast(res.error);
                        } else {
                            MainActivity.this.toast("انتهى الفحص: مطابق " + res.matched + "، جديد " + res.newListings.size());
                        }
                    }
                });
            }
        }).start();
    }

    private void scheduleStatusRefresh() {
        Handler handler = this.uiHandler;
        if (handler == null) {
            return;
        }
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                MainActivity.this.refreshMonitorStatus();
                MainActivity.this.renderRecent();
            }
        }, 4000L);
    }

    private void confirmResetSeen() {
        int style = this.darkMode
                ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
        new AlertDialog.Builder(this, style)
                .setTitle("تصفير المرئي؟")
                .setMessage("سيُنسى ما رُصد سابقًا، والفحص التالي يعامل الموجود كخط أساس وينبّه فقط بما عمره ساعتان أو أقل. للاختبار فقط.")
                .setPositiveButton("تصفير", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialogInterface, int i) {
                        MainActivity.this.engine.resetSeen();
                        MainActivity.this.refreshMonitorStatus();
                        MainActivity.this.renderRecent();
                        MainActivity.this.toast("تم تصفير المرئي");
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void requestBatteryExemption() {
        PowerManager pm = (PowerManager) getSystemService("power");
        if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
            toast("التطبيق مستثنى من تحسين البطارية بالفعل");
            return;
        }
        try {
            Intent intent = new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS");
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"));
            } catch (Exception e2) {
                toast("افتح إعدادات البطارية واستثنِ راصد الإعلانات يدويًا");
            }
        }
    }

    private void refreshMonitorStatus() {
        MonitorEngine eng = this.engine;
        if (eng == null) {
            return;
        }
        SharedPreferences prefs = eng.prefs();
        boolean monitoring = isMonitoring();
        long now = System.currentTimeMillis();
        long lastSuccess = prefs.getLong(MonitorEngine.KEY_LAST_SUCCESS, prefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L));
        long monitoringSince = prefs.getLong(MonitorEngine.KEY_MONITORING_SINCE, 0L);
        long blockedUntil = prefs.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L);
        boolean blocked = blockedUntil > now;
        boolean stale = monitoring && !blocked && CheckHealth.isStale(lastSuccess, monitoringSince, now, this.engine.intervalMinutes());
        long minutesSince = CheckHealth.minutesSince(lastSuccess > 0 ? lastSuccess : monitoringSince, now);
        boolean canExact = AlarmReceiver.canScheduleExact(this);
        boolean notifyUsable = this.engine.notificationsUsable();
        PowerManager pm = (PowerManager) getSystemService("power");
        boolean ignoringBattery = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());

        if (this.headerStatusText != null) {
            String badgeLabel;
            int badgeColor;
            int badgeBg;
            int badgeStroke;
            if (blocked && monitoring) {
                badgeLabel = "● تهدئة حظر";
                badgeColor = COLOR_ERROR;
                badgeBg = withAlpha(COLOR_ERROR, 28);
                badgeStroke = withAlpha(COLOR_ERROR, 90);
            } else if (stale) {
                badgeLabel = "● الرصد متعثر";
                badgeColor = COLOR_ERROR;
                badgeBg = withAlpha(COLOR_ERROR, 28);
                badgeStroke = withAlpha(COLOR_ERROR, 90);
            } else if (monitoring) {
                badgeLabel = "● رادار نشط • الدمام";
                badgeColor = COLOR_CYAN;
                badgeBg = COLOR_CYAN_BG;
                badgeStroke = COLOR_CYAN_BORDER;
            } else {
                badgeLabel = "● الرصد متوقف";
                badgeColor = COLOR_MUTED;
                badgeBg = COLOR_NEUTRAL_TINT;
                badgeStroke = COLOR_STROKE;
            }
            this.headerStatusText.setText(badgeLabel);
            this.headerStatusText.setTextColor(badgeColor);
            this.headerStatusText.setBackground(rounded(badgeBg, RADIUS_PILL_DP, badgeStroke));
        }

        if (this.monitorBar != null) {
            this.monitorBar.setBackground(roundedStroke(COLOR_CARD, RADIUS_CARD_DP,
                    monitoring ? (stale || blocked ? COLOR_ERROR : COLOR_CYAN_BORDER) : COLOR_STROKE,
                    monitoring ? 1.5f : 1f));
        }

        if (this.statusStateText != null) {
            String stateText;
            int stateColor;
            if (blocked && monitoring) {
                stateText = "تهدئة " + MonitorEngine.formatTime12(blockedUntil);
                stateColor = COLOR_ERROR;
            } else if (stale) {
                stateText = "متعثر " + minutesSince + " د";
                stateColor = COLOR_ERROR;
            } else {
                stateText = monitoring ? "نشط الآن" : "متوقف";
                stateColor = monitoring ? COLOR_GREEN : COLOR_MUTED;
            }
            this.statusStateText.setText(stateText);
            this.statusStateText.setTextColor(stateColor);
        }

        if (this.statusLastCheckText != null) {
            long lastCheck = prefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L);
            this.statusLastCheckText.setText(lastCheck > 0 ? MonitorEngine.formatTime12(lastCheck) : "لم يفحص");
            this.statusLastCheckText.setTextColor(monitoring ? COLOR_CYAN : COLOR_MUTED);
        }

        if (this.monitorTitleText != null) {
            this.monitorTitleText.setText(monitoring ? "الرصد شغال" : "تشغيل الرصد");
        }

        if (this.monitorSubtitleText != null) {
            this.monitorSubtitleText.setText(monitoring
                    ? "يراقب الإعلانات كل " + this.engine.intervalMinutes() + " دقائق"
                    : "جاهز لمراقبة الإعلانات…");
        }

        if (this.monitorSwitch != null && this.monitorSwitch.isChecked() != monitoring) {
            this.switchUiReady = false;
            this.monitorSwitch.setChecked(monitoring);
            this.switchUiReady = true;
        } else {
            this.switchUiReady = true;
        }

        if (this.monitorStatus != null) {
            StringBuilder sb = new StringBuilder();
            sb.append("الفحوصات: ").append(prefs.getInt(MonitorEngine.KEY_CHECK_COUNT, 0));
            sb.append(" • إعلانات جديدة رُصدت: ").append(prefs.getInt(MonitorEngine.KEY_NEW_COUNT, 0));
            if (blocked) {
                sb.append("\n⏳ تهدئة حظر: الفحص متوقف مؤقتًا حتى ").append(MonitorEngine.formatTime12(blockedUntil))
                        .append(" (بعد نحو ").append(Math.max(1L, ((blockedUntil - now) + 59999) / 60000))
                        .append(" دقيقة) بسبب تقييد/حظر من الموقع، وسيستأنف تلقائيًا بعدها.");
            } else if (stale) {
                sb.append("\n⚠ آخر فحص ناجح قبل ").append(minutesSince)
                        .append(" دقيقة رغم أن الرصد مفعّل: الجوال غالبًا نوّم التطبيق. فعّل استثناء البطارية والتشغيل التلقائي لهذا التطبيق من إعدادات الجوال، وسيعيد المنبّه إحياء الرصد تلقائيًا.");
            } else if (monitoring && !ignoringBattery) {
                sb.append("\nتنبيه: التطبيق غير مستثنى من تحسين البطارية، وقد ينوّمه الجوال فيتأخر الفحص. اضغط «استثناء البطارية» لفحص أدق.");
            }
            if (!canExact) {
                sb.append("\n⚠ إذن المنبّه الدقيق غير ممنوح: قد يتأخر إحياء الرصد إذا نوّم الجوال التطبيق. فعّله من إعدادات الجوال: التطبيقات ← راصد الإعلانات ← المنبهات والتذكيرات (أو الأذونات الخاصة).");
            }
            if (!notifyUsable) {
                sb.append("\n⚠ الإشعارات غير قابلة للوصول (الإذن أو قناة الإشعارات مغلقة): لن تصلك تنبيهات الإعلانات. فعّل إشعارات التطبيق وقنواته من إعدادات الجوال.");
            }
            String err = prefs.getString(MonitorEngine.KEY_LAST_ERROR, "");
            if (err != null && !err.isEmpty()) {
                sb.append("\nآخر خطأ: ").append(err);
                this.monitorStatus.setTextColor(COLOR_ERROR);
            } else {
                this.monitorStatus.setTextColor(stale ? COLOR_ERROR : COLOR_MUTED);
            }
            this.monitorStatus.setText(sb.toString());
        }
    }

    private void saveAlertFromForm() {
        String kw = this.keywordInput.getText().toString().trim();
        String city = this.cityInput.getText().toString().trim();
        int mask = this.engine.editionMask();
        StringBuilder ed = new StringBuilder();
        if ((mask & 1) != 0) {
            ed.append("فات");
        }
        if ((mask & 2) != 0) {
            if (ed.length() > 0) {
                ed.append("+");
            }
            ed.append("سليم");
        }
        if ((mask & 4) != 0) {
            if (ed.length() > 0) {
                ed.append("+");
            }
            ed.append("برو");
        }
        String maxP = this.maxPriceInput.getText().toString().trim();
        if (kw.isEmpty()) {
            toast("اكتب كلمة البحث أولًا");
            return;
        }
        if (city.isEmpty()) {
            toast("اكتب المدينة أولًا");
            return;
        }
        if (!maxP.isEmpty() && !maxP.matches("\\d+")) {
            toast("أقصى سعر يجب أن يكون رقمًا");
            return;
        }
        if (this.alerts.size() >= 5) {
            toast("الحد الأقصى 5 تنبيهات محفوظة؛ احذف تنبيهًا أولًا");
            return;
        }
        try {
            JSONObject obj = new JSONObject();
            obj.put("keyword", kw);
            obj.put("city", city);
            obj.put("edition", ed.toString());
            obj.put("maxPrice", maxP);
            obj.put("createdAt", System.currentTimeMillis());
            this.alerts.add(0, obj);
            boolean ok = persistAlerts();
            renderAlerts();
            toast(ok ? "تم حفظ التنبيه، وسيُستخدم في الفحص التالي" : "تعذّر حفظ التنبيه");
        } catch (JSONException e) {
            toast("تعذّر حفظ التنبيه");
        }
    }

    private void openUrl(String url) {
        if (url == null || !url.startsWith("https://") || !UrlPolicy.isAllowedHarajUrl(url)) {
            toast("رابط غير موثوق، رُفض فتحه");
            return;
        }
        try {
            startActivity(new Intent("android.intent.action.VIEW", Uri.parse(url)));
        } catch (Exception e) {
            toast("تعذّر فتح الرابط");
        }
    }

    private boolean notificationsAllowed() {
        if (Build.VERSION.SDK_INT >= 33) {
            return checkSelfPermission("android.permission.POST_NOTIFICATIONS") == 0;
        }
        NotificationManager nm = (NotificationManager) getSystemService("notification");
        return nm != null && nm.areNotificationsEnabled();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (notificationsAllowed()) {
                toast("إذن الإشعارات مفعّل بالفعل");
            } else {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_POST_NOTIFICATIONS);
            }
            return;
        }
        toast(notificationsAllowed() ? "الإشعارات مفعّلة" : "فعّل إشعارات التطبيق من إعدادات الجهاز");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_POST_NOTIFICATIONS) {
            refreshMonitorStatus();
            toast(notificationsAllowed() ? "تم تفعيل الإشعارات" : "الإشعارات مرفوضة، لن تصلك تنبيهات الإعلانات");
        }
    }

    private void loadAlerts() {
        this.alerts.clear();
        this.alerts.addAll(this.engine.loadAlerts());
    }

    private boolean persistAlerts() {
        while (this.alerts.size() > 5) {
            this.alerts.remove(this.alerts.size() - 1);
        }
        JSONArray arr = new JSONArray();
        for (JSONObject alert : this.alerts) {
            arr.put(alert);
        }
        return this.engine.prefs().edit().putString(MonitorEngine.KEY_ALERTS, arr.toString()).commit();
    }

    // ---- أدوات بناء الواجهة المتوافقة مع UiTheme ----

    private View buildTopBar(String title, View.OnClickListener onBack) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        TextView backBtn = text("‹", 24, COLOR_TEXT, true);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setBackground(rounded(COLOR_CARD, RADIUS_BTN_DP, COLOR_STROKE));
        backBtn.setContentDescription("رجوع");
        backBtn.setOnClickListener(onBack);
        bar.addView(backBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        TextView titleView = text(title, 19, COLOR_TEXT, true);
        titleView.setGravity(Gravity.CENTER);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        View balance = new View(this);
        bar.addView(balance, new LinearLayout.LayoutParams(dp(40), dp(40)));
        return bar;
    }

    private View listingThumbnail(String imageUrl, int sizeDp, int radiusDp, int decodePx) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(rounded(COLOR_FIELD, radiusDp, COLOR_STROKE));
        clipRounded(frame, radiusDp);
        TextView placeholder = text("PS5", sizeDp >= 70 ? 15 : 13, COLOR_CYAN, true);
        placeholder.setGravity(Gravity.CENTER);
        frame.addView(placeholder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (imageUrl != null && !imageUrl.isEmpty()) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            frame.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            loadImage(imageUrl, iv, decodePx);
        }
        return frame;
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        layout.setBackground(rounded(COLOR_CARD, RADIUS_CARD_DP, COLOR_STROKE));
        layout.setPadding(dp(16), dp(16), dp(16), dp(16));
        return layout;
    }

    private LinearLayout cardHighlighted() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        layout.setBackground(roundedStroke(COLOR_CARD, RADIUS_CARD_DP, COLOR_CYAN_BORDER, 1.5f));
        layout.setPadding(dp(16), dp(16), dp(16), dp(16));
        return layout;
    }

    private TextView pill(String label, int bgColor, int strokeColor, int textColor) {
        TextView tv = text(label, 11, textColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        tv.setBackground(rounded(bgColor, RADIUS_PILL_DP, strokeColor));
        tv.setSingleLine(true);
        return tv;
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(value);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        tv.setGravity(Gravity.START);
        tv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (bold) {
            tv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        return tv;
    }

    private TextView label(String value) {
        TextView tv = text(value, 13, COLOR_MUTED, true);
        tv.setPadding(0, dp(14), 0, dp(6));
        return tv;
    }

    private EditText input(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(COLOR_MUTED);
        et.setTextColor(COLOR_TEXT);
        et.setTextSize(15.0f);
        et.setInputType(inputType);
        et.setGravity(Gravity.START);
        et.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        et.setBackground(rounded(COLOR_FIELD, RADIUS_BTN_DP, COLOR_STROKE));
        et.setPadding(dp(14), dp(12), dp(14), dp(12));
        et.setSingleLine(true);
        return et;
    }

    private Button button(String label, int bgColor) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(14.0f);
        btn.setMinHeight(dp(46));
        btn.setMinimumHeight(dp(46));
        btn.setTextColor(bgColor == COLOR_ACCENT2 ? COLOR_BLUE_TEXT : COLOR_ON_ACCENT);
        btn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        btn.setBackground(rounded(bgColor, RADIUS_BTN_DP, bgColor));
        btn.setPadding(dp(14), dp(10), dp(14), dp(10));
        return btn;
    }

    private Button secondaryButton(String label) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(14.0f);
        btn.setMinHeight(dp(46));
        btn.setMinimumHeight(dp(46));
        btn.setTextColor(COLOR_TEXT);
        btn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        btn.setAllCaps(false);
        btn.setStateListAnimator(null);
        btn.setBackground(rounded(COLOR_NEUTRAL_TINT, RADIUS_BTN_DP, COLOR_STROKE));
        btn.setPadding(dp(14), dp(10), dp(14), dp(10));
        return btn;
    }

    private View spacer(int heightDp) {
        final int px = dp(heightDp);
        View view = new View(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(resolveSize(0, widthSpec), resolveSize(px, heightSpec));
            }
        };
        view.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px));
        return view;
    }

    private GradientDrawable rounded(int bgColor, int radiusDp, int strokeColor) {
        return roundedStroke(bgColor, radiusDp, strokeColor, 1f);
    }

    private GradientDrawable roundedStroke(int bgColor, int radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(Math.max(1, Math.round(strokeDp * getResources().getDisplayMetrics().density)), strokeColor);
        return gd;
    }

    private GradientDrawable topRounded(int bgColor, int radiusDp, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(bgColor);
        float r = dp(radiusDp);
        gd.setCornerRadii(new float[]{r, r, r, r, 0.0f, 0.0f, 0.0f, 0.0f});
        gd.setStroke(dp(1), strokeColor);
        return gd;
    }

    private void clipRounded(View view, final int radiusDp) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), MainActivity.this.dp(radiusDp));
            }
        });
        view.setClipToOutline(true);
    }

    private GradientDrawable oval(int bgColor, int strokeColor, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(bgColor);
        gd.setStroke(dp(strokeDp), strokeColor);
        return gd;
    }

    private GradientDrawable pageBackground() {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(COLOR_BG);
        return gd;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
