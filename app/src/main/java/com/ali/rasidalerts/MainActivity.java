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
import android.view.View;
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
    private TextView navHome;
    private TextView navInfo;
    private LinearLayout purchasesContainer;
    private LinearLayout recentContainer;
    private TextView statusLastCheckText;
    private TextView statusStateText;
    private Handler uiHandler;
    private final List<JSONObject> alerts = new ArrayList();
    private final Map<String, Bitmap> imageCache = new LinkedHashMap(16, 0.75f, true);
    private long imageCacheBytes = 0;
    private final Map<Integer, TextView> editionNames = new HashMap();
    private boolean switchUiReady = false;
    private final Map<Integer, View> editionCards = new HashMap();
    private final Map<Integer, TextView> editionBadges = new HashMap();
    private final Map<Integer, TextView> intervalPills = new HashMap();
    private boolean showingInfo = false;
    private String lastRecentSignature = "";
    private String lastRecentCheapSignature = "";
    private long lastReviveAt = 0;
    private boolean showingDetails = false;
    private boolean showingAiSettings = false;
    private boolean showingPurchaseLog = false;
    private boolean showingAbout = false;
    private boolean showingCode = false;
    private boolean detailsReturnToPurchaseLog = false;
    private boolean darkMode = false;
    private int detailsToken = 0;
    private final Runnable statusTicker = new Runnable() { // from class: com.ali.rasidalerts.MainActivity.1
        @Override // java.lang.Runnable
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
        applyPalette(false);
        IMAGE_EXECUTOR = Executors.newFixedThreadPool(2);
    }

    private static void applyPalette(boolean z) {
        UiTheme.Palette palette = UiTheme.of(z);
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
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        MonitorEngine monitorEngine = new MonitorEngine(this);
        this.engine = monitorEngine;
        monitorEngine.ensureChannels();
        boolean z = this.engine.prefs().getBoolean(UiTheme.KEY_DARK_MODE, false);
        this.darkMode = z;
        applyPalette(z);
        applyWindowBars();
        this.engine.trimStoredListings();
        new Thread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.2
            @Override // java.lang.Runnable
            public void run() {
                VaultStore.cleanupExpired(MainActivity.this.getFilesDir(), System.currentTimeMillis());
            }
        }).start();
        this.uiHandler = new Handler(Looper.getMainLooper());
        loadAlerts();
        View viewBuildUi = buildUi();
        this.homeView = viewBuildUi;
        setContentView(viewBuildUi);
        refreshMonitorStatus();
        renderAlerts();
        renderRecent();
        renderPurchases();
        reviveMonitoringIfEnabled();
        handleListingIntent(getIntent());
    }

    @Override // android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleListingIntent(intent);
    }

    private void handleListingIntent(Intent intent) {
        String stringExtra;
        if (intent == null || (stringExtra = intent.getStringExtra(MonitorEngine.EXTRA_LISTING_ID)) == null || stringExtra.isEmpty()) {
            return;
        }
        ListingActions.Purchase purchaseFindPurchase = this.engine.findPurchase(stringExtra);
        if (purchaseFindPurchase != null) {
            openDetails(purchaseFindPurchase.listing, purchaseFindPurchase.purchasedAt, purchaseFindPurchase.status);
            return;
        }
        Listing listingFindListing = this.engine.findListing(stringExtra);
        if (listingFindListing == null) {
            return;
        }
        openDetails(listingFindListing);
    }

    private void reviveMonitoringIfEnabled() {
        if (this.engine == null || !isMonitoring()) {
            return;
        }
        long jCurrentTimeMillis = System.currentTimeMillis();
        if (jCurrentTimeMillis - this.lastReviveAt < 60000) {
            return;
        }
        this.lastReviveAt = jCurrentTimeMillis;
        try {
            AlarmReceiver.schedule(this);
        } catch (Exception e) {
        }
        sendMonitorServiceAction(MonitorService.ACTION_RESCHEDULE);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void sendMonitorServiceAction(String str) {
        try {
            Intent intent = new Intent(this, (Class<?>) MonitorService.class);
            intent.setAction(str);
            startForegroundService(intent);
        } catch (Exception e) {
        }
    }

    @Override // android.app.Activity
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

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        Handler handler = this.uiHandler;
        if (handler != null) {
            handler.removeCallbacks(this.statusTicker);
        }
    }

    private View buildUi() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutDirection(1);
        linearLayout.setBackground(pageBackground());
        this.homeScroll = buildHomePage();
        View viewBuildInfoPage = buildInfoPage();
        this.infoScroll = viewBuildInfoPage;
        viewBuildInfoPage.setVisibility(8);
        linearLayout.addView(this.homeScroll, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        linearLayout.addView(this.infoScroll, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        linearLayout.addView(buildBottomNav(), matchWrap());
        updateNav();
        return linearLayout;
    }

    private ScrollView pageScroll() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setLayoutDirection(1);
        scrollView.setFillViewport(true);
        return scrollView;
    }

    private LinearLayout pageRoot() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutDirection(1);
        linearLayout.setPadding(dp(16), dp(20), dp(16), dp(40));
        return linearLayout;
    }

    private View buildHomePage() {
        ScrollView scrollViewPageScroll = pageScroll();
        LinearLayout linearLayoutPageRoot = pageRoot();
        scrollViewPageScroll.addView(linearLayoutPageRoot, matchWrap());
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(16);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setLayoutDirection(1);
        linearLayout2.addView(text("راصد الإعلانات", 27, COLOR_TEXT, true), matchWrap());
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setLayoutDirection(1);
        linearLayout3.setGravity(16);
        linearLayout3.setPadding(0, dp(8), 0, 0);
        TextView textViewText = text("", 13, COLOR_MUTED, true);
        this.headerStatusText = textViewText;
        textViewText.setPadding(dp(14), dp(6), dp(14), dp(6));
        linearLayout3.addView(this.headerStatusText, new LinearLayout.LayoutParams(-2, -2));
        TextView textViewText2 = text(AppVersion.label(this), 13, COLOR_MUTED, false);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
        layoutParams.setMarginStart(dp(12));
        linearLayout3.addView(textViewText2, layoutParams);
        linearLayout2.addView(linearLayout3, matchWrap());
        linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textViewText3 = text(this.darkMode ? "☀" : "☾", 22, COLOR_TEXT, true);
        textViewText3.setGravity(17);
        textViewText3.setBackground(rounded(COLOR_CARD, 16, COLOR_STROKE));
        textViewText3.setContentDescription(this.darkMode ? "الوضع الفاتح" : "الوضع الليلي");
        textViewText3.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.setDarkMode(!MainActivity.this.darkMode);
            }
        });
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(dp(48), dp(48));
        layoutParams2.gravity = 48;
        layoutParams2.setMarginEnd(dp(12));
        linearLayout.addView(textViewText3, layoutParams2);
        TextView textViewText4 = text("⚙", 24, COLOR_TEXT, true);
        textViewText4.setGravity(17);
        textViewText4.setBackground(rounded(COLOR_CARD, 16, COLOR_STROKE));
        textViewText4.setContentDescription("الإعدادات والمعلومات");
        textViewText4.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.showInfo(true);
            }
        });
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(dp(48), dp(48));
        layoutParams3.gravity = 48;
        linearLayout.addView(textViewText4, layoutParams3);
        linearLayoutPageRoot.addView(linearLayout, matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildEditionsCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildIntervalCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildMonitorSwitchCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildStatusCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(20), matchWrap());
        LinearLayout linearLayout4 = new LinearLayout(this);
        linearLayout4.setOrientation(0);
        linearLayout4.setLayoutDirection(1);
        linearLayout4.setGravity(16);
        linearLayout4.setPadding(dp(2), dp(4), dp(2), dp(4));
        linearLayout4.addView(text("آخر 5 إعلانات", 20, COLOR_TEXT, true), new LinearLayout.LayoutParams(0, -2, 1.0f));
        linearLayoutPageRoot.addView(linearLayout4, matchWrap());
        linearLayoutPageRoot.addView(spacer(12), matchWrap());
        LinearLayout linearLayout5 = new LinearLayout(this);
        this.recentContainer = linearLayout5;
        linearLayout5.setOrientation(1);
        this.recentContainer.setLayoutDirection(1);
        linearLayoutPageRoot.addView(this.recentContainer, matchWrap());
        return scrollViewPageScroll;
    }

    private View buildEditionsCard() {
        LinearLayout linearLayoutCard = card();
        linearLayoutCard.addView(text("اختر الإصدارات التي تبيها:", 18, COLOR_TEXT, true), matchWrap());
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(14);
        linearLayout.setLayoutParams(layoutParamsMatchWrap);
        linearLayout.addView(editionCard("فات", 1), editionCardParams(false));
        linearLayout.addView(editionCard("سليم", 2), editionCardParams(true));
        linearLayout.addView(editionCard("برو", 4), editionCardParams(true));
        linearLayoutCard.addView(linearLayout);
        updateEditionCards();
        return linearLayoutCard;
    }

    private LinearLayout.LayoutParams editionCardParams(boolean z) {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        if (z) {
            layoutParams.setMarginStart(dp(12));
        }
        return layoutParams;
    }

    private View editionCard(String str, final int i) {
        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setLayoutDirection(1);
        frameLayout.setContentDescription("إصدار " + str);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(1);
        linearLayout.setPadding(dp(10), dp(20), dp(10), dp(20));
        TextView textViewText = text(str, 18, COLOR_TEXT, true);
        textViewText.setGravity(17);
        linearLayout.addView(textViewText, matchWrap());
        this.editionNames.put(Integer.valueOf(i), textViewText);
        frameLayout.addView(linearLayout, matchWrap());
        TextView textViewText2 = text("", 15, -1, true);
        textViewText2.setGravity(17);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(dp(26), dp(26));
        layoutParams.gravity = 8388659;
        layoutParams.setMargins(dp(8), dp(8), dp(8), 0);
        frameLayout.addView(textViewText2, layoutParams);
        this.editionCards.put(Integer.valueOf(i), frameLayout);
        this.editionBadges.put(Integer.valueOf(i), textViewText2);
        frameLayout.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                int iEditionMask = MainActivity.this.engine.editionMask();
                int i2 = i;
                int i3 = (iEditionMask & i2) != 0 ? iEditionMask & (~i2) : iEditionMask | i2;
                if (i3 == 0) {
                    MainActivity.this.toast("اختر إصدارًا واحدًا على الأقل");
                    return;
                }
                MainActivity.this.engine.setEditionMask(i3);
                MainActivity.this.updateEditionCards();
                MainActivity.this.lastRecentSignature = "";
                MainActivity.this.lastRecentCheapSignature = "";
                MainActivity.this.renderRecent();
                MainActivity.this.refreshMonitorStatus();
            }
        });
        return frameLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void updateEditionCards() {
        GradientDrawable gradientDrawableRounded;
        GradientDrawable gradientDrawableOval;
        int iEditionMask = this.engine.editionMask();
        for (Map.Entry<Integer, View> entry : this.editionCards.entrySet()) {
            boolean z = (entry.getKey().intValue() & iEditionMask) != 0;
            View value = entry.getValue();
            if (z) {
                int i = COLOR_ACCENT;
                gradientDrawableRounded = rounded(i, 20, i);
            } else {
                gradientDrawableRounded = rounded(COLOR_FIELD, 20, COLOR_STROKE);
            }
            value.setBackground(gradientDrawableRounded);
            TextView textView = this.editionNames.get(entry.getKey());
            if (textView != null) {
                textView.setTextColor(z ? -1 : COLOR_TEXT);
            }
            TextView textView2 = this.editionBadges.get(entry.getKey());
            if (textView2 != null) {
                textView2.setText(z ? "✓" : "");
                if (z) {
                    gradientDrawableOval = oval(-1, -1);
                } else {
                    gradientDrawableOval = oval(0, COLOR_STROKE);
                }
                textView2.setBackground(gradientDrawableOval);
                textView2.setTextColor(COLOR_ACCENT);
            }
        }
    }

    private View buildIntervalCard() {
        LinearLayout linearLayoutCard = card();
        linearLayoutCard.addView(text("معدل الفحص:", 18, COLOR_TEXT, true), matchWrap());
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(14);
        linearLayout.setLayoutParams(layoutParamsMatchWrap);
        linearLayout.addView(intervalPill(2, "كل دقيقتين"), editionCardParams(false));
        linearLayout.addView(intervalPill(5, "كل 5 دقائق"), editionCardParams(true));
        linearLayout.addView(intervalPill(8, "كل 8 دقائق"), editionCardParams(true));
        linearLayoutCard.addView(linearLayout);
        updateIntervalPills();
        return linearLayoutCard;
    }

    private TextView intervalPill(final int i, String str) {
        TextView textViewText = text(str, 15, COLOR_TEXT, true);
        textViewText.setGravity(17);
        textViewText.setPadding(dp(10), dp(14), dp(10), dp(14));
        textViewText.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (MainActivity.this.engine.intervalMinutes() == i) {
                    return;
                }
                boolean zCommit = MainActivity.this.engine.prefs().edit().putInt(MonitorEngine.KEY_INTERVAL, i).commit();
                MainActivity.this.updateIntervalPills();
                if (!zCommit) {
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
        this.intervalPills.put(Integer.valueOf(i), textViewText);
        return textViewText;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void updateIntervalPills() {
        GradientDrawable gradientDrawableRounded;
        int iIntervalMinutes = this.engine.intervalMinutes();
        for (Map.Entry<Integer, TextView> entry : this.intervalPills.entrySet()) {
            boolean z = entry.getKey().intValue() == iIntervalMinutes;
            entry.getValue().setTextColor(z ? -1 : COLOR_TEXT);
            TextView value = entry.getValue();
            if (z) {
                int i = COLOR_ACCENT;
                gradientDrawableRounded = rounded(i, 20, i);
            } else {
                gradientDrawableRounded = rounded(COLOR_FIELD, 20, COLOR_STROKE);
            }
            value.setBackground(gradientDrawableRounded);
        }
    }

    private View buildMonitorSwitchCard() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(16);
        linearLayout.setPadding(dp(20), dp(18), dp(20), dp(18));
        linearLayout.setBackground(rounded(COLOR_CARD, 24, COLOR_STROKE));
        this.monitorBar = linearLayout;
        Switch r3 = new Switch(this);
        this.monitorSwitch = r3;
        r3.setShowText(false);
        this.monitorSwitch.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[0]}, new int[]{COLOR_ACCENT, COLOR_SWITCH_THUMB_OFF}));
        this.monitorSwitch.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[0]}, new int[]{COLOR_SWITCH_TRACK_ON, COLOR_SWITCH_TRACK_OFF}));
        this.monitorSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.ali.rasidalerts.MainActivity.7
            @Override // android.widget.CompoundButton.OnCheckedChangeListener
            public void onCheckedChanged(CompoundButton compoundButton, boolean z) {
                if (MainActivity.this.switchUiReady && z != MainActivity.this.isMonitoring()) {
                    MainActivity.this.toggleMonitoring();
                }
            }
        });
        linearLayout.addView(this.monitorSwitch, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setLayoutDirection(1);
        linearLayout2.setGravity(1);
        TextView textViewText = text("تشغيل الرصد", 22, COLOR_TEXT, true);
        this.monitorTitleText = textViewText;
        textViewText.setGravity(17);
        linearLayout2.addView(this.monitorTitleText, matchWrap());
        TextView textViewText2 = text("جاهز لمراقبة الإعلانات…", 14, COLOR_MUTED, false);
        this.monitorSubtitleText = textViewText2;
        textViewText2.setGravity(17);
        this.monitorSubtitleText.setPadding(0, dp(5), 0, 0);
        linearLayout2.addView(this.monitorSubtitleText, matchWrap());
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams.setMarginStart(dp(12));
        layoutParams.setMarginEnd(dp(12));
        linearLayout.addView(linearLayout2, layoutParams);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.8
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.toggleMonitoring();
            }
        });
        return linearLayout;
    }

    private View buildStatusCard() {
        LinearLayout linearLayoutCard = card();
        linearLayoutCard.setPadding(dp(18), dp(18), dp(18), dp(18));
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(16);
        linearLayout.addView(statusColumn("المدينة:", "الدمام", COLOR_TEXT), weightParams());
        linearLayout.addView(divider(), new LinearLayout.LayoutParams(dp(1), dp(48)));
        TextView textViewStatusColumnValue = statusColumnValue();
        this.statusLastCheckText = textViewStatusColumnValue;
        linearLayout.addView(statusColumnWithValue("آخر فحص:", textViewStatusColumnValue), weightParams());
        linearLayout.addView(divider(), new LinearLayout.LayoutParams(dp(1), dp(48)));
        TextView textViewStatusColumnValue2 = statusColumnValue();
        this.statusStateText = textViewStatusColumnValue2;
        linearLayout.addView(statusColumnWithValue("حالة الرصد:", textViewStatusColumnValue2), weightParams());
        linearLayoutCard.addView(linearLayout, matchWrap());
        TextView textViewText = text("", 14, COLOR_MUTED, false);
        this.monitorStatus = textViewText;
        textViewText.setLineSpacing(0.0f, 1.35f);
        this.monitorStatus.setPadding(0, dp(12), 0, 0);
        linearLayoutCard.addView(this.monitorStatus, matchWrap());
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setLayoutDirection(1);
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(14);
        linearLayout2.setLayoutParams(layoutParamsMatchWrap);
        Button button = button("فحص الآن", COLOR_ACCENT);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.9
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.checkNow();
            }
        });
        linearLayout2.addView(button, weightParams());
        Button button2 = button("استثناء البطارية", COLOR_ACCENT2);
        LinearLayout.LayoutParams layoutParamsWeightParams = weightParams();
        layoutParamsWeightParams.setMarginStart(dp(12));
        button2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.10
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.requestBatteryExemption();
            }
        });
        linearLayout2.addView(button2, layoutParamsWeightParams);
        linearLayoutCard.addView(linearLayout2);
        return linearLayoutCard;
    }

    private LinearLayout.LayoutParams weightParams() {
        return new LinearLayout.LayoutParams(0, -2, 1.0f);
    }

    private View divider() {
        View view = new View(this);
        view.setBackgroundColor(COLOR_STROKE);
        return view;
    }

    private TextView statusColumnValue() {
        TextView textViewText = text("", 16, COLOR_GREEN, true);
        textViewText.setGravity(17);
        textViewText.setPadding(0, dp(5), 0, 0);
        return textViewText;
    }

    private View statusColumn(String str, String str2, int i) {
        TextView textViewStatusColumnValue = statusColumnValue();
        textViewStatusColumnValue.setText(str2);
        textViewStatusColumnValue.setTextColor(i);
        return statusColumnWithValue(str, textViewStatusColumnValue);
    }

    private View statusColumnWithValue(String str, TextView textView) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(1);
        TextView textViewText = text(str, 13, COLOR_MUTED, false);
        textViewText.setGravity(17);
        linearLayout.addView(textViewText, matchWrap());
        linearLayout.addView(textView, matchWrap());
        return linearLayout;
    }

    private View buildInfoPage() {
        ScrollView scrollViewPageScroll = pageScroll();
        LinearLayout linearLayoutPageRoot = pageRoot();
        scrollViewPageScroll.addView(linearLayoutPageRoot, matchWrap());
        linearLayoutPageRoot.addView(text("معلومات وإعدادات", 24, COLOR_TEXT, true), matchWrap());
        TextView textViewText = text(AppVersion.label(this), 14, COLOR_BLUE_TEXT, true);
        textViewText.setPadding(0, dp(8), 0, dp(16));
        linearLayoutPageRoot.addView(textViewText, matchWrap());
        linearLayoutPageRoot.addView(buildThemeCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildPurchaseLogEntryCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildAiEntryCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildCodeEntryCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildAboutEntryCard(), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        final Button button = button("خيارات إضافية", COLOR_ACCENT2);
        linearLayoutPageRoot.addView(button, matchWrap());
        LinearLayout linearLayout = new LinearLayout(this);
        this.advancedContainer = linearLayout;
        linearLayout.setOrientation(1);
        this.advancedContainer.setLayoutDirection(1);
        this.advancedContainer.setVisibility(8);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.11
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                boolean z = MainActivity.this.advancedContainer.getVisibility() != 0;
                MainActivity.this.advancedContainer.setVisibility(z ? 0 : 8);
                button.setText(z ? "إخفاء الخيارات الإضافية" : "خيارات إضافية");
            }
        });
        this.advancedContainer.addView(spacer(16), matchWrap());
        this.advancedContainer.addView(buildFormCard(), matchWrap());
        this.advancedContainer.addView(spacer(16), matchWrap());
        TextView textViewText2 = text("تنبيهاتي المحفوظة", 20, COLOR_TEXT, true);
        textViewText2.setPadding(0, dp(6), 0, dp(12));
        this.advancedContainer.addView(textViewText2, matchWrap());
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.alertsContainer = linearLayout2;
        linearLayout2.setOrientation(1);
        this.alertsContainer.setLayoutDirection(1);
        this.advancedContainer.addView(this.alertsContainer, matchWrap());
        Button button2 = button("تصفير المرئي (للاختبار)", COLOR_DANGER);
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(16);
        button2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.12
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.confirmResetSeen();
            }
        });
        this.advancedContainer.addView(button2, layoutParamsMatchWrap);
        linearLayoutPageRoot.addView(this.advancedContainer, matchWrap());
        return scrollViewPageScroll;
    }

    /** بطاقة دخول قابلة للضغط بنفس أسلوب «ذكاء رسالة البائع». */
    private View buildEntryCard(String title, String subtitle, View.OnClickListener listener) {
        LinearLayout linearLayoutCard = card();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(16);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setLayoutDirection(1);
        linearLayout2.addView(text(title, 18, COLOR_TEXT, true), matchWrap());
        TextView textViewText = text(subtitle, 13, COLOR_MUTED, false);
        textViewText.setPadding(0, dp(5), 0, 0);
        linearLayout2.addView(textViewText, matchWrap());
        linearLayout.addView(linearLayout2, weightParams());
        TextView textViewText2 = text("‹", 24, COLOR_MUTED, true);
        textViewText2.setGravity(17);
        textViewText2.setPadding(dp(8), 0, dp(4), 0);
        linearLayout.addView(textViewText2, new LinearLayout.LayoutParams(-2, -2));
        linearLayoutCard.addView(linearLayout, matchWrap());
        linearLayoutCard.setContentDescription(title);
        linearLayoutCard.setOnClickListener(listener);
        return linearLayoutCard;
    }

    private View buildPurchaseLogEntryCard() {
        return buildEntryCard("سجل الشراء", "إعلانات تم الشراء المحفوظة", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.openPurchaseLog();
            }
        });
    }

    private View buildAboutEntryCard() {
        return buildEntryCard("لمحة عن التطبيق", "شرح التطبيق ورقم الإصدار", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.openAbout();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void openPurchaseLog() {
        this.showingPurchaseLog = true;
        this.showingAbout = false;
        ScrollView scrollViewPageScroll = pageScroll();
        scrollViewPageScroll.setBackground(pageBackground());
        LinearLayout linearLayoutPageRoot = pageRoot();
        scrollViewPageScroll.addView(linearLayoutPageRoot, matchWrap());
        Button button = button("‹ رجوع", COLOR_ACCENT2);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.closePurchaseLog();
            }
        });
        linearLayoutPageRoot.addView(button, matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(text("سجل الشراء", 24, COLOR_TEXT, true), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildPurchaseLogCard(), matchWrap());
        setContentView(scrollViewPageScroll);
        renderPurchases();
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void closePurchaseLog() {
        this.showingPurchaseLog = false;
        this.purchasesContainer = null;
        View view = this.homeView;
        if (view != null) {
            setContentView(view);
        }
        showInfo(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void openAbout() {
        this.showingAbout = true;
        this.showingPurchaseLog = false;
        this.purchasesContainer = null;
        ScrollView scrollViewPageScroll = pageScroll();
        scrollViewPageScroll.setBackground(pageBackground());
        LinearLayout linearLayoutPageRoot = pageRoot();
        scrollViewPageScroll.addView(linearLayoutPageRoot, matchWrap());
        Button button = button("‹ رجوع", COLOR_ACCENT2);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.closeAbout();
            }
        });
        linearLayoutPageRoot.addView(button, matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(text("لمحة عن التطبيق", 24, COLOR_TEXT, true), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildAboutCard(), matchWrap());
        setContentView(scrollViewPageScroll);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void closeAbout() {
        this.showingAbout = false;
        View view = this.homeView;
        if (view != null) {
            setContentView(view);
        }
        showInfo(true);
    }

    private View buildPurchaseLogCard() {
        LinearLayout linearLayoutCard = card();
        TextView textViewText = text("إعلانات «تم الشراء» فقط (آخر 100 شراء)، محفوظة في جوالك فقط. إعادة نشر الإعلان نفسه بصورته ووصفه تُخفى حتى تحذف سجل شرائه من هنا أو يخرج من آخر 100 شراء؛ إعلان مختلف من نفس الشخص يظهر عادي. «عدم الشراء» لا يظهر في هذا السجل، لكنه ما زال يمنع إعادة نشر الإعلان نفسه.", 13, COLOR_MUTED, false);
        textViewText.setLineSpacing(0.0f, 1.35f);
        textViewText.setPadding(0, 0, 0, dp(4));
        linearLayoutCard.addView(textViewText, matchWrap());
        LinearLayout linearLayout = new LinearLayout(this);
        this.purchasesContainer = linearLayout;
        linearLayout.setOrientation(1);
        this.purchasesContainer.setLayoutDirection(1);
        linearLayoutCard.addView(this.purchasesContainer, matchWrap());
        return linearLayoutCard;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void renderPurchases() {
        LinearLayout linearLayout = this.purchasesContainer;
        if (!this.showingPurchaseLog || linearLayout == null || this.engine == null) {
            return;
        }
        linearLayout.removeAllViews();
        // العرض للشراء فقط؛ سجلات عدم الشراء تبقى محفوظة داخليًا ببصمتها
        // لمنع إعادة النشر ولا تُحذف ولا تظهر هنا.
        List<ListingActions.Purchase> listLoadPurchases =
                ListingActions.purchasedOnly(this.engine.loadPurchases());
        int i = 10;
        if (listLoadPurchases.isEmpty()) {
            TextView textViewText = text("لا إعلانات شراء محفوظة بعد.", 15, COLOR_MUTED, false);
            textViewText.setPadding(0, dp(10), 0, dp(2));
            this.purchasesContainer.addView(textViewText, matchWrap());
            return;
        }
        int i2 = 0;
        while (i2 < listLoadPurchases.size()) {
            final ListingActions.Purchase purchase = listLoadPurchases.get(i2);
            final Listing listing = purchase.listing;
            LinearLayout linearLayout2 = new LinearLayout(this);
            linearLayout2.setOrientation(0);
            linearLayout2.setLayoutDirection(1);
            linearLayout2.setGravity(16);
            linearLayout2.setPadding(0, dp(i), 0, dp(i));
            if (i2 > 0) {
                linearLayout2.setBackground(rounded(0, 0, 0));
            }
            final TextView textViewText2 = text("حذف", 13, -1, true);
            textViewText2.setGravity(17);
            textViewText2.setPadding(dp(12), dp(8), dp(12), dp(8));
            int i3 = COLOR_DANGER;
            textViewText2.setBackground(rounded(i3, 16, i3));
            textViewText2.setContentDescription("حذف من سجل الشراء وإلغاء منع إعادة النشر");
            textViewText2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.13
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    textViewText2.setEnabled(false);
                    MainActivity.this.toast(MainActivity.this.engine.deletePurchase(ListingActions.keyOf(listing)) ? "تم الحذف وأُلغي منع إعادة النشر" : "تعذّر الحذف من السجل");
                    MainActivity.this.lastRecentSignature = "";
                    MainActivity.this.lastRecentCheapSignature = "";
                    MainActivity.this.renderPurchases();
                    MainActivity.this.renderRecent();
                }
            });
            linearLayout2.addView(textViewText2, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout linearLayout3 = new LinearLayout(this);
            linearLayout3.setOrientation(1);
            linearLayout3.setLayoutDirection(1);
            linearLayout3.addView(text(listing.title, 16, COLOR_TEXT, true), matchWrap());
            TextView textViewText3 = text(priceLabel(listing) + " • " + listing.cityText() + "\nتم الشراء: " + MonitorEngine.formatDateTime12(purchase.purchasedAt), 13, COLOR_MUTED, false);
            textViewText3.setLineSpacing(0.0f, 1.3f);
            textViewText3.setPadding(0, dp(5), 0, 0);
            linearLayout3.addView(textViewText3, matchWrap());
            LinearLayout.LayoutParams layoutParamsWeightParams = weightParams();
            layoutParamsWeightParams.setMarginStart(dp(8));
            layoutParamsWeightParams.setMarginEnd(dp(12));
            linearLayout2.addView(linearLayout3, layoutParamsWeightParams);
            if (listing.imageUrl != null && !listing.imageUrl.isEmpty()) {
                ImageView imageView = new ImageView(this);
                imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                imageView.setBackground(rounded(COLOR_FIELD, 16, COLOR_STROKE));
                clipRounded(imageView, 16);
                linearLayout2.addView(imageView, new LinearLayout.LayoutParams(dp(56), dp(56)));
                loadImage(listing.imageUrl, imageView, 240);
            }
            linearLayout2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.14
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MainActivity.this.openDetails(listing, purchase.purchasedAt, purchase.status);
                }
            });
            this.purchasesContainer.addView(linearLayout2, matchWrap());
            i2++;
            i = 10;
        }
    }

    private View buildCodeEntryCard() {
        return buildEntryCard("الكود", "دخول واجهة المطور", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.openCodePage();
            }
        });
    }
    /* JADX INFO: Access modifiers changed from: private */
    private void openCodePage() {
        this.showingCode = true;
        this.showingPurchaseLog = false;
        this.showingAbout = false;
        this.showingAiSettings = false;
        ScrollView scrollViewPageScroll = pageScroll();
        scrollViewPageScroll.setBackground(pageBackground());
        LinearLayout linearLayoutPageRoot = pageRoot();
        scrollViewPageScroll.addView(linearLayoutPageRoot, matchWrap());
        Button button = button("‹ رجوع", COLOR_ACCENT2);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                MainActivity.this.closeCodePage();
            }
        });
        linearLayoutPageRoot.addView(button, matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(text("الكود", 24, COLOR_TEXT, true), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildCodeCard(), matchWrap());
        setContentView(scrollViewPageScroll);
    }
    /* JADX INFO: Access modifiers changed from: private */
    private void closeCodePage() {
        this.showingCode = false;
        EditText editText = this.codeInput;
        if (editText != null) {
            editText.setText("");
        }
        this.codeInput = null;
        View view = this.homeView;
        if (view != null) {
            setContentView(view);
        }
        showInfo(true);
    }
    private View buildCodeCard() {
        LinearLayout linearLayoutCard = card();
        linearLayoutCard.addView(text("الكود", 20, COLOR_TEXT, true), matchWrap());
        EditText editTextInput = input("أدخل الكود", 524417);
        this.codeInput = editTextInput;
        editTextInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
        this.codeInput.setGravity(17);
        this.codeInput.setTextDirection(3);
        this.codeInput.setContentDescription("الكود");
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(14);
        linearLayoutCard.addView(this.codeInput, layoutParamsMatchWrap);
        Button button = button("تأكيد", COLOR_ACCENT);
        LinearLayout.LayoutParams layoutParamsMatchWrap2 = matchWrap();
        layoutParamsMatchWrap2.topMargin = dp(14);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.15
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.submitCode();
            }
        });
        linearLayoutCard.addView(button, layoutParamsMatchWrap2);
        return linearLayoutCard;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void submitCode() {
        EditText editText = this.codeInput;
        String strTrim = editText == null ? "" : editText.getText().toString().trim();
        EditText editText2 = this.codeInput;
        if (editText2 != null) {
            editText2.setText("");
        }
        if (!CodeGate.isValid(strTrim)) {
            toast("الكود غير صحيح");
        } else {
            startActivity(new Intent(this, (Class<?>) PrivateVaultActivity.class));
        }
    }

    private View buildAiEntryCard() {
        LinearLayout linearLayoutCard = card();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(16);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setLayoutDirection(1);
        linearLayout2.addView(text("ذكاء رسالة البائع", 18, COLOR_TEXT, true), matchWrap());
        TextView textViewText = text("وضع مفتاح Gemini وحفظه واختباره", 13, COLOR_MUTED, false);
        textViewText.setPadding(0, dp(5), 0, 0);
        linearLayout2.addView(textViewText, matchWrap());
        linearLayout.addView(linearLayout2, weightParams());
        TextView textViewText2 = text("‹", 24, COLOR_MUTED, true);
        textViewText2.setGravity(17);
        textViewText2.setPadding(dp(8), 0, dp(4), 0);
        linearLayout.addView(textViewText2, new LinearLayout.LayoutParams(-2, -2));
        linearLayoutCard.addView(linearLayout, matchWrap());
        linearLayoutCard.setContentDescription("ذكاء رسالة البائع");
        linearLayoutCard.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.16
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.openAiSettings();
            }
        });
        return linearLayoutCard;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void openAiSettings() {
        this.showingAiSettings = true;
        ScrollView scrollViewPageScroll = pageScroll();
        scrollViewPageScroll.setBackground(pageBackground());
        LinearLayout linearLayoutPageRoot = pageRoot();
        scrollViewPageScroll.addView(linearLayoutPageRoot, matchWrap());
        Button button = button("‹ رجوع", COLOR_ACCENT2);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.17
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.closeAiSettings();
            }
        });
        linearLayoutPageRoot.addView(button, matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(text("ذكاء رسالة البائع", 24, COLOR_TEXT, true), matchWrap());
        linearLayoutPageRoot.addView(spacer(16), matchWrap());
        linearLayoutPageRoot.addView(buildAiCard(), matchWrap());
        setContentView(scrollViewPageScroll);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void closeAiSettings() {
        this.showingAiSettings = false;
        EditText editText = this.aiKeyInput;
        if (editText != null) {
            editText.setText("");
        }
        View view = this.homeView;
        if (view != null) {
            setContentView(view);
        }
        showInfo(true);
    }

    private View buildAiCard() {
        LinearLayout linearLayoutCard = card();
        TextView textViewText = text("اختياري: الصق مفتاح Gemini المجاني من Google AI Studio ليفهم وصف الإعلان وصورته الرئيسية بدقة أعلى عند فتح تفاصيل الإعلان. إذا فشل أو انتهى الحد المجاني ترجع الرسالة العادية. المفتاح يُحفظ مشفرًا على جوالك ولا يؤثر على الفحص.", 13, COLOR_MUTED, false);
        textViewText.setLineSpacing(0.0f, 1.35f);
        linearLayoutCard.addView(textViewText, matchWrap());
        TextView textViewText2 = text("", 14, COLOR_BLUE_TEXT, true);
        this.aiStatusView = textViewText2;
        textViewText2.setPadding(0, dp(12), 0, 0);
        linearLayoutCard.addView(this.aiStatusView, matchWrap());
        refreshAiStatus();
        EditText editTextInput = input("الصق مفتاح Gemini هنا", 524417);
        this.aiKeyInput = editTextInput;
        editTextInput.setGravity(17);
        this.aiKeyInput.setTextDirection(3);
        this.aiKeyInput.setContentDescription("مفتاح Gemini");
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(14);
        linearLayoutCard.addView(this.aiKeyInput, layoutParamsMatchWrap);
        Button button = button("حفظ المفتاح", COLOR_ACCENT);
        LinearLayout.LayoutParams layoutParamsMatchWrap2 = matchWrap();
        layoutParamsMatchWrap2.topMargin = dp(14);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.18
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.saveAiKey();
            }
        });
        linearLayoutCard.addView(button, layoutParamsMatchWrap2);
        final Button button2 = button("اختبار الاتصال", COLOR_ACCENT2);
        LinearLayout.LayoutParams layoutParamsMatchWrap3 = matchWrap();
        layoutParamsMatchWrap3.topMargin = dp(12);
        button2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.19
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.testAiConnection(button2);
            }
        });
        linearLayoutCard.addView(button2, layoutParamsMatchWrap3);
        Button button3 = button("استخراج مفتاح مجاني من Google", COLOR_ACCENT2);
        LinearLayout.LayoutParams layoutParamsMatchWrap4 = matchWrap();
        layoutParamsMatchWrap4.topMargin = dp(12);
        button3.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.20
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                try {
                    MainActivity.this.startActivity(new Intent("android.intent.action.VIEW", Uri.parse("https://aistudio.google.com/apikey")));
                } catch (Exception e) {
                    MainActivity.this.toast("تعذّر فتح المتصفح");
                }
            }
        });
        linearLayoutCard.addView(button3, layoutParamsMatchWrap4);
        Button button4 = button("حذف المفتاح", COLOR_DANGER);
        LinearLayout.LayoutParams layoutParamsMatchWrap5 = matchWrap();
        layoutParamsMatchWrap5.topMargin = dp(12);
        button4.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.21
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                AiKeyStore.delete(MainActivity.this);
                if (MainActivity.this.aiKeyInput != null) {
                    MainActivity.this.aiKeyInput.setText("");
                }
                MainActivity.this.refreshAiStatus();
                MainActivity.this.toast("تم حذف المفتاح");
            }
        });
        linearLayoutCard.addView(button4, layoutParamsMatchWrap5);
        return linearLayoutCard;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void refreshAiStatus() {
        String str;
        if (this.aiStatusView == null) {
            return;
        }
        if (AiKeyStore.hasKey(this)) {
            String strLastFour = AiKeyStore.lastFour(this);
            TextView textView = this.aiStatusView;
            if (strLastFour.isEmpty()) {
                str = "المفتاح محفوظ";
            } else {
                str = "المفتاح محفوظ (ينتهي بـ " + strLastFour + ")";
            }
            textView.setText(str);
            return;
        }
        this.aiStatusView.setText("لا مفتاح محفوظ — الرسالة العادية تعمل");
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void saveAiKey() {
        EditText editText = this.aiKeyInput;
        String strTrim = editText == null ? "" : editText.getText().toString().trim();
        if (!AiKeyStore.looksValid(strTrim)) {
            toast("المفتاح غير مكتمل، تأكد من نسخه كاملًا");
            return;
        }
        boolean zSave = AiKeyStore.save(this, strTrim);
        EditText editText2 = this.aiKeyInput;
        if (editText2 != null) {
            editText2.setText("");
        }
        refreshAiStatus();
        toast(zSave ? "تم حفظ المفتاح مشفرًا" : "تعذّر حفظ المفتاح");
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void testAiConnection(final Button button) {
        EditText editText = this.aiKeyInput;
        String strTrim = editText == null ? "" : editText.getText().toString().trim();
        if (!AiKeyStore.looksValid(strTrim)) {
            strTrim = AiKeyStore.load(this);
        }
        final String strKey = strTrim;
        if (strKey == null) {
            toast("الصق المفتاح أو احفظه أولًا");
            return;
        }
        button.setEnabled(false);
        button.setText("جارٍ اختبار الاتصال…");
        new Thread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.22
            @Override // java.lang.Runnable
            public void run() {
                final boolean zTestConnection = GeminiClient.testConnection(strKey);
                MainActivity.this.runOnUiThread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.22.1
                    @Override // java.lang.Runnable
                    public void run() {
                        button.setEnabled(true);
                        button.setText("اختبار الاتصال");
                        MainActivity.this.toast(zTestConnection ? "الاتصال ناجح، المفتاح يعمل" : "تعذّر الاتصال، تأكد من المفتاح والنت");
                    }
                });
            }
        }).start();
    }

    private View buildBottomNav() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setBackground(topRounded(COLOR_CARD, 24, COLOR_STROKE));
        linearLayout.setPadding(dp(24), dp(12), dp(24), dp(16));
        this.navHome = navItem("⌂\nالرئيسية", new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.23
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.showInfo(false);
            }
        });
        this.navInfo = navItem("ⓘ\nمعلومات", new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.24
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.showInfo(true);
            }
        });
        linearLayout.addView(this.navHome, weightParams());
        linearLayout.addView(this.navInfo, weightParams());
        return linearLayout;
    }

    private TextView navItem(String str, View.OnClickListener onClickListener) {
        TextView textViewText = text(str, 15, COLOR_MUTED, true);
        textViewText.setGravity(17);
        textViewText.setLineSpacing(0.0f, 1.25f);
        textViewText.setPadding(0, dp(8), 0, dp(8));
        textViewText.setOnClickListener(onClickListener);
        return textViewText;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void showInfo(boolean z) {
        this.showingInfo = z;
        View view = this.homeScroll;
        if (view != null) {
            view.setVisibility(z ? 8 : 0);
        }
        View view2 = this.infoScroll;
        if (view2 != null) {
            view2.setVisibility(z ? 0 : 8);
        }
        updateNav();
        if (z) {
            renderPurchases();
        } else {
            refreshMonitorStatus();
            renderRecent();
        }
    }

    private void updateNav() {
        GradientDrawable gradientDrawableRounded;
        GradientDrawable gradientDrawableRounded2;
        TextView textView = this.navHome;
        if (textView != null) {
            textView.setTextColor(this.showingInfo ? COLOR_MUTED : COLOR_BLUE_TEXT);
            TextView textView2 = this.navHome;
            if (this.showingInfo) {
                gradientDrawableRounded2 = rounded(0, 18, 0);
            } else {
                int i = COLOR_ACCENT2;
                gradientDrawableRounded2 = rounded(i, 18, i);
            }
            textView2.setBackground(gradientDrawableRounded2);
        }
        TextView textView3 = this.navInfo;
        if (textView3 != null) {
            textView3.setTextColor(this.showingInfo ? COLOR_BLUE_TEXT : COLOR_MUTED);
            TextView textView4 = this.navInfo;
            if (this.showingInfo) {
                int i2 = COLOR_ACCENT2;
                gradientDrawableRounded = rounded(i2, 18, i2);
            } else {
                gradientDrawableRounded = rounded(0, 18, 0);
            }
            textView4.setBackground(gradientDrawableRounded);
        }
    }

    private View buildFormCard() {
        LinearLayout linearLayoutCard = card();
        linearLayoutCard.addView(text("إنشاء تنبيه", 20, COLOR_TEXT, true), matchWrap());
        linearLayoutCard.addView(label("كلمة البحث"), matchWrap());
        EditText editTextInput = input("مثال: سوني 5", 1);
        this.keywordInput = editTextInput;
        editTextInput.setText("سوني 5");
        linearLayoutCard.addView(this.keywordInput, matchWrap());
        linearLayoutCard.addView(label("المدينة"), matchWrap());
        EditText editTextInput2 = input("مثال: الدمام", 1);
        this.cityInput = editTextInput2;
        editTextInput2.setText("الدمام");
        linearLayoutCard.addView(this.cityInput, matchWrap());
        TextView textViewText = text("إصدارات سوني 5 تُختار من بطاقات «فات / سليم / برو» في الشاشة الرئيسية.", 13, COLOR_MUTED, false);
        textViewText.setPadding(0, dp(16), 0, 0);
        linearLayoutCard.addView(textViewText, matchWrap());
        linearLayoutCard.addView(label("أقصى سعر (اختياري، بالريال)"), matchWrap());
        EditText editTextInput3 = input("اتركه فارغًا لأي سعر", 2);
        this.maxPriceInput = editTextInput3;
        linearLayoutCard.addView(editTextInput3, matchWrap());
        Button button = button("حفظ التنبيه", COLOR_ACCENT);
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(18);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.25
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.saveAlertFromForm();
            }
        });
        linearLayoutCard.addView(button, layoutParamsMatchWrap);
        return linearLayoutCard;
    }

    private View buildThemeCard() {
        LinearLayout linearLayoutCard = card();
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setGravity(16);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        linearLayout2.setLayoutDirection(1);
        linearLayout2.addView(text("الوضع الليلي", 18, COLOR_TEXT, true), matchWrap());
        TextView textViewText = text("مظهر داكن مريح للعين، ويُحفظ اختيارك", 13, COLOR_MUTED, false);
        textViewText.setPadding(0, dp(5), 0, 0);
        linearLayout2.addView(textViewText, matchWrap());
        linearLayout.addView(linearLayout2, weightParams());
        Switch r3 = new Switch(this);
        r3.setShowText(false);
        r3.setContentDescription("الوضع الليلي");
        r3.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[0]}, new int[]{COLOR_ACCENT, COLOR_SWITCH_THUMB_OFF}));
        r3.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[0]}, new int[]{COLOR_SWITCH_TRACK_ON, COLOR_SWITCH_TRACK_OFF}));
        r3.setChecked(this.darkMode);
        r3.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() { // from class: com.ali.rasidalerts.MainActivity.26
            @Override // android.widget.CompoundButton.OnCheckedChangeListener
            public void onCheckedChanged(CompoundButton compoundButton, boolean z) {
                if (z != MainActivity.this.darkMode) {
                    MainActivity.this.setDarkMode(z);
                }
            }
        });
        linearLayout.addView(r3, new LinearLayout.LayoutParams(-2, -2));
        linearLayoutCard.addView(linearLayout, matchWrap());
        linearLayoutCard.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.27
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.setDarkMode(!MainActivity.this.darkMode);
            }
        });
        return linearLayoutCard;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void setDarkMode(boolean z) {
        LinearLayout linearLayout;
        EditText editText;
        EditText editText2;
        EditText editText3;
        if (z == this.darkMode) {
            return;
        }
        this.darkMode = z;
        this.engine.prefs().edit().putBoolean(UiTheme.KEY_DARK_MODE, z).apply();
        applyPalette(z);
        applyWindowBars();
        EditText editText4 = this.keywordInput;
        String string = editText4 == null ? null : editText4.getText().toString();
        EditText editText5 = this.cityInput;
        String string2 = editText5 == null ? null : editText5.getText().toString();
        EditText editText6 = this.maxPriceInput;
        String string3 = editText6 != null ? editText6.getText().toString() : null;
        LinearLayout linearLayout2 = this.advancedContainer;
        boolean z2 = linearLayout2 != null && linearLayout2.getVisibility() == 0;
        this.switchUiReady = false;
        this.showingAiSettings = false;
        this.showingPurchaseLog = false;
        this.showingAbout = false;
        this.showingCode = false;
        this.detailsReturnToPurchaseLog = false;
        this.purchasesContainer = null;
        this.lastRecentSignature = "";
        this.lastRecentCheapSignature = "";
        View viewBuildUi = buildUi();
        this.homeView = viewBuildUi;
        setContentView(viewBuildUi);
        if (string != null && (editText3 = this.keywordInput) != null) {
            editText3.setText(string);
        }
        if (string2 != null && (editText2 = this.cityInput) != null) {
            editText2.setText(string2);
        }
        if (string3 != null && (editText = this.maxPriceInput) != null) {
            editText.setText(string3);
        }
        if (z2 && (linearLayout = this.advancedContainer) != null) {
            linearLayout.setVisibility(0);
        }
        showInfo(this.showingInfo);
        refreshMonitorStatus();
        renderAlerts();
        renderRecent();
        renderPurchases();
        toast(z ? "تم تفعيل الوضع الليلي" : "تم تفعيل الوضع الفاتح");
    }

    private void applyWindowBars() {
        int i;
        Window window = getWindow();
        if (window == null) {
            return;
        }
        window.setStatusBarColor(COLOR_BG);
        window.setNavigationBarColor(COLOR_CARD);
        int systemUiVisibility = window.getDecorView().getSystemUiVisibility();
        if (this.darkMode) {
            i = systemUiVisibility & (-8193) & (-17);
        } else {
            i = systemUiVisibility | 8192 | 16;
        }
        window.getDecorView().setSystemUiVisibility(i);
    }

    private View buildAboutCard() {
        LinearLayout linearLayoutCard = card();
        TextView textViewText = text("راصد الإعلانات تطبيق مستقل وليس تابعًا لمنصة حراج.\n\nالرصد يعمل من جوالك نفسه أثناء تشغيل الخدمة: يفحص صفحات بحث حراج المفلترة دوريًا، ويرصد جهاز سوني 5 نفسه فقط حسب اختيارك (فات/سليم/برو، واحد أو أكثر)، ويستبعد تلقائيًا الملحقات والمنتجات الجانبية المتوافقة معه فلا تظهر ولا تُنبّه ولا تأخذ مكانًا من آخر 5 إعلانات. لا يعرض ولا ينبّه إلا بإعلان عمره معروف وساعتان أو أقل، ويصنّف الإصدار من العنوان ثم الوصف، ويحتفظ بآخر 5 إعلانات فقط.\n\nالتنبيه إشعار واحد لأحدث إعلان: إذا جاء إعلان أحدث يختفي إشعار السابق ويحل الجديد مكانه وينبّه من جديد، فلا تتكدس الإشعارات. الضغط على الإشعار يفتح تفاصيل الإعلان داخل التطبيق (الصورة والوصف والسعر)، ومنها زر فتح الإعلان في حراج.\n\nلا يوجد ضمان كامل: إيقاف الخدمة، أو توفير البطارية، أو انقطاع النت، أو حظر الموقع للفحص قد يوقف الرصد أو يؤخّره. فعّل استثناء البطارية لأفضل استمرارية.\n\n" + AppVersion.label(this) + " — يظهر رقم الإصدار في الشاشة الرئيسية ويتحدث مع كل تحديث.", 15, COLOR_MUTED, false);
        textViewText.setLineSpacing(0.0f, 1.35f);
        linearLayoutCard.addView(textViewText, matchWrap());
        return linearLayoutCard;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r7v2 */
    /* JADX WARN: Type inference failed for: r7v23 */
    /* JADX WARN: Type inference failed for: r7v3, types: [boolean, int] */
    private void renderRecent() {
        if (this.recentContainer == null) {
            return;
        }
        long jCurrentTimeMillis = System.currentTimeMillis();
        SharedPreferences sharedPreferencesPrefs = this.engine.prefs();
        boolean zIsMonitoring = isMonitoring();
        int iKind = EmptyListingsState.kind(zIsMonitoring, sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L), sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_SUCCESS, 0L), sharedPreferencesPrefs.getLong(MonitorEngine.KEY_MONITORING_SINCE, 0L), sharedPreferencesPrefs.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L), sharedPreferencesPrefs.getString(MonitorEngine.KEY_LAST_ERROR, ""), jCurrentTimeMillis, this.engine.intervalMinutes());
        int i = 0;
        String str = this.engine.editionMask() + "|" + iKind + "|" + zIsMonitoring + "|" + sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L) + "|" + sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_SUCCESS, 0L) + "|" + sharedPreferencesPrefs.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L) + "|" + String.valueOf(sharedPreferencesPrefs.getString(MonitorEngine.KEY_LAST_ERROR, "")).hashCode() + "|" + sharedPreferencesPrefs.getInt(MonitorEngine.KEY_NEW_COUNT, 0) + "|" + String.valueOf(sharedPreferencesPrefs.getString(MonitorEngine.KEY_HIDDEN, "")).hashCode() + "|" + String.valueOf(sharedPreferencesPrefs.getString(MonitorEngine.KEY_PURCHASES, "")).hashCode() + "|" + (jCurrentTimeMillis / 60000);
        if (str.equals(this.lastRecentCheapSignature) && this.recentContainer.getChildCount() > 0) {
            return;
        }
        this.lastRecentCheapSignature = str;
        List<Listing> listVisible = RecentListings.visible(this.engine.loadListings(MonitorEngine.KEY_RECENT), this.engine.loadListings(MonitorEngine.KEY_LAST_RESULTS), this.engine.editionMask(), jCurrentTimeMillis, this.engine.hiddenKeys(jCurrentTimeMillis));
        int iMin = Math.min(listVisible.size(), 5);
        StringBuilder sb = new StringBuilder();
        sb.append(this.engine.editionMask()).append('|').append(iKind).append('|').append(zIsMonitoring).append('|');
        int i2 = 0;
        while (i2 < iMin) {
            Listing listing = listVisible.get(i2);
            sb.append(listing.id).append(':').append(listing.price).append(':').append(listing.city).append(':').append(listing.edition).append(':').append(listing.currentAgeMinutes(jCurrentTimeMillis)).append(':').append(listing.imageUrl).append(';');
            i2++;
            sb = sb;
        }
        StringBuilder sb2 = sb;
        if (!sb2.toString().equals(this.lastRecentSignature) || this.recentContainer.getChildCount() <= 0) {
            this.lastRecentSignature = sb2.toString();
            this.recentContainer.removeAllViews();
            int r7 = 1;
            if (listVisible.isEmpty()) {
                LinearLayout linearLayoutCard = card();
                linearLayoutCard.addView(text(EmptyListingsState.title(iKind), 17, iKind != 0 ? COLOR_ERROR : COLOR_TEXT, true), matchWrap());
                TextView textViewText = text(EmptyListingsState.body(iKind, this.engine.editionMask(), zIsMonitoring), 15, COLOR_MUTED, false);
                textViewText.setLineSpacing(0.0f, 1.35f);
                textViewText.setPadding(0, dp(8), 0, 0);
                linearLayoutCard.addView(textViewText, matchWrap());
                this.recentContainer.addView(linearLayoutCard, matchWrap());
                return;
            }
            int i3 = 0;
            while (i3 < iMin) {
                final Listing listing2 = listVisible.get(i3);
                LinearLayout linearLayoutCard2 = card();
                linearLayoutCard2.setPadding(dp(16), dp(14), dp(16), dp(14));
                if (i3 > 0) {
                    LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
                    layoutParamsMatchWrap.topMargin = dp(12);
                    linearLayoutCard2.setLayoutParams(layoutParamsMatchWrap);
                }
                LinearLayout linearLayout = new LinearLayout(this);
                linearLayout.setOrientation(i);
                linearLayout.setLayoutDirection(r7);
                linearLayout.setGravity(16);
                LinearLayout linearLayout2 = new LinearLayout(this);
                linearLayout2.setOrientation(r7);
                linearLayout2.setLayoutDirection(r7);
                linearLayout2.setGravity(17);
                TextView textViewText2 = text("تفاصيل", 14, COLOR_BLUE_TEXT, true);
                textViewText2.setGravity(17);
                List<Listing> list = listVisible;
                textViewText2.setPadding(dp(14), dp(9), dp(14), dp(9));
                int i4 = COLOR_ACCENT2;
                textViewText2.setBackground(rounded(i4, 16, i4));
                linearLayout2.addView(textViewText2, new LinearLayout.LayoutParams(-1, -2));
                final TextView textViewText3 = text("حذف", 13, -1, true);
                textViewText3.setGravity(17);
                textViewText3.setPadding(dp(14), dp(8), dp(14), dp(8));
                int i5 = COLOR_DANGER;
                textViewText3.setBackground(rounded(i5, 16, i5));
                textViewText3.setContentDescription("حذف الإعلان");
                textViewText3.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.28
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        textViewText3.setEnabled(false);
                        MainActivity.this.toast(MainActivity.this.engine.hideListing(listing2) ? "تم حذف الإعلان" : "تعذّر حذف الإعلان");
                        MainActivity.this.lastRecentSignature = "";
                        MainActivity.this.lastRecentCheapSignature = "";
                        MainActivity.this.renderRecent();
                    }
                });
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
                layoutParams.topMargin = dp(8);
                linearLayout2.addView(textViewText3, layoutParams);
                linearLayout.addView(linearLayout2, new LinearLayout.LayoutParams(-2, -2));
                LinearLayout linearLayout3 = new LinearLayout(this);
                linearLayout3.setOrientation(1);
                linearLayout3.setLayoutDirection(1);
                linearLayout3.addView(text(listing2.title, 17, COLOR_TEXT, true), matchWrap());
                TextView textViewText4 = text(priceLabel(listing2), 17, COLOR_BLUE_TEXT, true);
                textViewText4.setPadding(0, dp(5), 0, 0);
                linearLayout3.addView(textViewText4, matchWrap());
                TextView textViewText5 = text(listing2.cityText() + "\n" + listing2.ageDisplayAt(jCurrentTimeMillis) + "", 13, COLOR_MUTED, false);
                textViewText5.setLineSpacing(0.0f, 1.3f);
                textViewText5.setPadding(0, dp(5), 0, 0);
                linearLayout3.addView(textViewText5, matchWrap());
                LinearLayout.LayoutParams layoutParamsWeightParams = weightParams();
                layoutParamsWeightParams.setMarginStart(dp(8));
                layoutParamsWeightParams.setMarginEnd(dp(14));
                linearLayout.addView(linearLayout3, layoutParamsWeightParams);
                if (listing2.imageUrl != null && !listing2.imageUrl.isEmpty()) {
                    ImageView imageView = new ImageView(this);
                    imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    imageView.setBackground(rounded(COLOR_FIELD, 16, COLOR_STROKE));
                    clipRounded(imageView, 16);
                    linearLayout.addView(imageView, new LinearLayout.LayoutParams(dp(68), dp(68)));
                    loadImage(listing2.imageUrl, imageView, 240);
                }
                linearLayoutCard2.addView(linearLayout, matchWrap());
                linearLayoutCard2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.29
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        MainActivity.this.openDetails(listing2);
                    }
                });
                this.recentContainer.addView(linearLayoutCard2);
                i3++;
                listVisible = list;
                r7 = 1;
                i = 0;
            }
        }
    }

    private String priceLabel(Listing listing) {
        return listing.price < 0 ? "السعر غير مذكور" : String.format(Locale.US, "%,d", Long.valueOf(listing.price)) + " ريال";
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void openDetails(Listing listing) {
        openDetails(listing, 0L, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void openDetails(final Listing listing, long j, final String closedStatus) {
        Button button;
        this.detailsReturnToPurchaseLog = this.showingPurchaseLog;
        this.showingDetails = true;
        final int i = this.detailsToken + 1;
        this.detailsToken = i;
        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackground(pageBackground());
        scrollView.setLayoutDirection(1);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutDirection(1);
        linearLayout.setPadding(dp(16), dp(22), dp(16), dp(40));
        scrollView.addView(linearLayout, matchWrap());
        Button button2 = button("‹ رجوع", COLOR_ACCENT2);
        button2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.30
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.closeDetails();
            }
        });
        linearLayout.addView(button2, matchWrap());
        linearLayout.addView(spacer(16), matchWrap());
        LinearLayout linearLayoutCard = card();
        linearLayoutCard.addView(text(listing.title, 21, COLOR_TEXT, true), matchWrap());
        if (listing.imageUrl != null && !listing.imageUrl.isEmpty()) {
            ImageView imageView = new ImageView(this);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setBackground(rounded(COLOR_FIELD, 20, COLOR_STROKE));
            clipRounded(imageView, 20);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, dp(240));
            layoutParams.topMargin = dp(14);
            layoutParams.bottomMargin = dp(6);
            linearLayoutCard.addView(imageView, layoutParams);
            loadImage(listing.imageUrl, imageView, 900);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("السعر: ").append(priceLabel(listing));
        sb.append("\nالمدينة: ").append(listing.cityText());
        sb.append("\nوقت النشر: ").append(listing.ageDisplayAt(System.currentTimeMillis()));
        if (listing.seenAt > 0) {
            sb.append("\nرُصد: ").append(MonitorEngine.formatTime12(listing.seenAt));
        }
        TextView textViewText = text(sb.toString(), 15, COLOR_MUTED, false);
        textViewText.setLineSpacing(0.0f, 1.3f);
        textViewText.setPadding(0, dp(12), 0, 0);
        linearLayoutCard.addView(textViewText, matchWrap());
        TextView textViewText2 = text("الوصف", 18, COLOR_TEXT, true);
        textViewText2.setPadding(0, dp(18), 0, dp(8));
        linearLayoutCard.addView(textViewText2, matchWrap());
        final TextView textViewText3 = text("", 15, COLOR_MUTED, false);
        textViewText3.setLineSpacing(0.0f, 1.4f);
        linearLayoutCard.addView(textViewText3, matchWrap());
        final TextView[] sellerMessageViews = new TextView[2];
        final Button button3 = button("إعادة جلب الوصف", COLOR_ACCENT2);
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(12);
        button3.setVisibility(8);
        button3.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.31
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.loadDescription(listing, textViewText3, button3, i,
                        new Runnable() {
                            @Override
                            public void run() {
                                MainActivity.this.prepareSellerMessage(listing, sellerMessageViews[0],
                                        sellerMessageViews[1], i);
                            }
                        });
            }
        });
        linearLayoutCard.addView(button3, layoutParamsMatchWrap);
        TextView sellerMessageTitle = text("رسالة للبائع", 18, COLOR_TEXT, true);
        sellerMessageTitle.setPadding(0, dp(18), 0, dp(8));
        linearLayoutCard.addView(sellerMessageTitle, matchWrap());
        final TextView sellerMessageView = text(SellerMessage.build(listing), 15, COLOR_TEXT, false);
        sellerMessageView.setLineSpacing(0.0f, 1.4f);
        sellerMessageView.setTextIsSelectable(true);
        sellerMessageView.setPadding(dp(14), dp(12), dp(14), dp(12));
        sellerMessageView.setBackground(rounded(COLOR_FIELD, 16, COLOR_STROKE));
        linearLayoutCard.addView(sellerMessageView, matchWrap());
        final TextView sellerMessageStatus = text("", 13, COLOR_MUTED, false);
        sellerMessageStatus.setPadding(0, dp(8), 0, 0);
        linearLayoutCard.addView(sellerMessageStatus, matchWrap());
        sellerMessageViews[0] = sellerMessageView;
        sellerMessageViews[1] = sellerMessageStatus;
        final Button button4 = button("📋 نسخ رسالة للبائع", COLOR_ACCENT2);
        LinearLayout.LayoutParams layoutParamsMatchWrap2 = matchWrap();
        layoutParamsMatchWrap2.topMargin = dp(12);
        button4.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.32
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.copyDisplayedSellerMessage(sellerMessageView);
            }
        });
        linearLayoutCard.addView(button4, layoutParamsMatchWrap2);
        Button button5 = button("فتح الإعلان في حراج", COLOR_ACCENT);
        LinearLayout.LayoutParams layoutParamsMatchWrap3 = matchWrap();
        layoutParamsMatchWrap3.topMargin = dp(18);
        button5.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.33
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                MainActivity.this.openUrl(listing.url);
            }
        });
        linearLayoutCard.addView(button5, layoutParamsMatchWrap3);
        if (j > 0) {
            boolean zNotPurchased = ListingActions.STATUS_NOT_PURCHASED.equals(ListingActions.normalizeStatus(closedStatus));
            TextView textViewText4 = text((zNotPurchased ? "عدم الشراء: " : "تم الشراء: ") + MonitorEngine.formatDateTime12(j) + (zNotPurchased ? "\nإعادة نشر الإعلان نفسه بصورته ووصفه مخفية، ولا يظهر هذا الإعلان في سجل الشراء؛ حذف السجل من هنا يلغي منع إعادة النشر." : "\nإعادة نشر الإعلان نفسه بصورته ووصفه مخفية حتى تحذف سجل شرائه من سجل الشراء أو يخرج من آخر 100 شراء."), 15, zNotPurchased ? COLOR_DANGER : COLOR_GREEN, true);
            textViewText4.setPadding(0, dp(18), 0, 0);
            linearLayoutCard.addView(textViewText4, matchWrap());
            final Button button6 = button("حذف السجل وإلغاء منع إعادة النشر", COLOR_DANGER);
            LinearLayout.LayoutParams layoutParamsMatchWrap4 = matchWrap();
            layoutParamsMatchWrap4.topMargin = dp(12);
            button6.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.34
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    button6.setEnabled(false);
                    boolean zDeletePurchase = MainActivity.this.engine.deletePurchase(ListingActions.keyOf(listing));
                    MainActivity.this.toast(zDeletePurchase ? "تم الحذف وأُلغي منع إعادة النشر" : "تعذّر الحذف من السجل");
                    if (zDeletePurchase) {
                        MainActivity.this.closeDetails();
                    } else {
                        button6.setEnabled(true);
                    }
                }
            });
            linearLayoutCard.addView(button6, layoutParamsMatchWrap4);
            button = button3;
        } else {
            LinearLayout linearLayout2 = new LinearLayout(this);
            linearLayout2.setOrientation(0);
            linearLayout2.setLayoutDirection(1);
            final Button button7 = button("تم الشراء", Color.rgb(20, 128, 74));
            final Button button8 = button("عدم الشراء", COLOR_DANGER);
            final boolean[] zArr = {false};
            button = button3;
            button7.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.35
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    boolean[] zArr2 = zArr;
                    if (zArr2[0]) {
                        return;
                    }
                    zArr2[0] = true;
                    button7.setEnabled(false);
                    button8.setEnabled(false);
                    boolean zMarkPurchased = MainActivity.this.engine.markPurchased(listing, System.currentTimeMillis());
                    MainActivity.this.toast(zMarkPurchased ? "تم الشراء، حُفظ في سجل الشراء" : "تعذّر حفظ الشراء");
                    if (zMarkPurchased) {
                        MainActivity.this.closeDetails();
                        return;
                    }
                    zArr[0] = false;
                    button7.setEnabled(true);
                    button8.setEnabled(true);
                }
            });
            button8.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.36
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    boolean[] zArr2 = zArr;
                    if (zArr2[0]) {
                        return;
                    }
                    zArr2[0] = true;
                    button7.setEnabled(false);
                    button8.setEnabled(false);
                    boolean zMarkNotPurchased = MainActivity.this.engine.markNotPurchased(listing, System.currentTimeMillis());
                    MainActivity.this.toast(zMarkNotPurchased ? "عدم الشراء، سيُمنع ظهور إعادة نشر الإعلان نفسه" : "تعذّر حفظ عدم الشراء");
                    if (zMarkNotPurchased) {
                        MainActivity.this.closeDetails();
                        return;
                    }
                    zArr[0] = false;
                    button7.setEnabled(true);
                    button8.setEnabled(true);
                }
            });
            LinearLayout.LayoutParams layoutParamsWeightParams = weightParams();
            layoutParamsWeightParams.topMargin = dp(18);
            layoutParamsWeightParams.setMarginEnd(dp(6));
            linearLayout2.addView(button7, layoutParamsWeightParams);
            LinearLayout.LayoutParams layoutParamsWeightParams2 = weightParams();
            layoutParamsWeightParams2.topMargin = dp(18);
            layoutParamsWeightParams2.setMarginStart(dp(6));
            linearLayout2.addView(button8, layoutParamsWeightParams2);
            linearLayoutCard.addView(linearLayout2, matchWrap());
        }
        linearLayout.addView(linearLayoutCard, matchWrap());
        TextView textViewText5 = text(AppVersion.label(this), 13, COLOR_MUTED, false);
        textViewText5.setPadding(0, dp(16), 0, 0);
        linearLayout.addView(textViewText5, matchWrap());
        setContentView(scrollView);
        loadDescription(listing, textViewText3, button, i, new Runnable() {
            @Override
            public void run() {
                MainActivity.this.prepareSellerMessage(listing, sellerMessageView,
                        sellerMessageStatus, i);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void prepareSellerMessage(final Listing listing, final TextView messageView,
                                      final TextView statusView, final int token) {
        if (messageView == null || statusView == null) {
            return;
        }
        // الرسالة المحلية مولدة وظاهرة فورًا؛ النسخ لا ينتظر الذكاء.
        messageView.setText(SellerMessage.build(listing));
        final String apiKey = AiKeyStore.load(this);
        if (apiKey == null) {
            statusView.setText("الرسالة جاهزة للنسخ");
            return;
        }
        statusView.setText("جارٍ تحسين الرسالة بالذكاء… تقدر تنسخ الرسالة الظاهرة الحين");
        final String title = listing.title;
        final String description = listing.description;
        final int edition = listing.edition;
        final String imageUrl = listing.imageUrl;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String imageBase64 = MainActivity.this.prepareListingImageBase64(imageUrl);
                final String aiMessage = GeminiClient.analyzeToMessage(apiKey, title, description,
                        edition, imageBase64, imageBase64 == null ? null : "image/jpeg");
                MainActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!MainActivity.this.showingDetails
                                || token != MainActivity.this.detailsToken) {
                            return;
                        }
                        if (aiMessage != null && !aiMessage.trim().isEmpty()) {
                            messageView.setText(aiMessage);
                            statusView.setText("الرسالة جاهزة للنسخ");
                        } else {
                            statusView.setText("تعذّر الذكاء، والرسالة العادية جاهزة للنسخ");
                        }
                    }
                });
            }
        }).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void copyDisplayedSellerMessage(TextView messageView) {
        String message = messageView == null || messageView.getText() == null
                ? "" : messageView.getText().toString().trim();
        if (message.isEmpty()) {
            Toast.makeText(this, "تعذّر نسخ الرسالة", 0).show();
            return;
        }
        copyToClipboard(message, "تم نسخ الرسالة");
    }

    private String prepareListingImageBase64(String str) {
        if (str == null || !UrlPolicy.isAllowedImageUrl(str)) {
            return null;
        }
        Bitmap decoded = null;
        Bitmap scaled = null;
        try {
            byte[] bytes = downloadImageBytes(str);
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

    /* JADX INFO: Access modifiers changed from: private */
    private void copyToClipboard(String str, String str2) {
        ClipboardManager clipboardManager = (ClipboardManager) getSystemService("clipboard");
        if (clipboardManager == null) {
            Toast.makeText(this, "تعذّر نسخ الرسالة", 0).show();
        } else {
            clipboardManager.setPrimaryClip(ClipData.newPlainText("رسالة للبائع", str));
            Toast.makeText(this, str2, 0).show();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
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
        View view = this.homeView;
        if (view != null) {
            setContentView(view);
        }
        renderRecent();
        renderPurchases();
    }

    @Override // android.app.Activity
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
        } else if (this.showingCode) {
            closeCodePage();
        } else if (this.showingInfo) {
            showInfo(false);
        } else {
            super.onBackPressed();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void loadDescription(final Listing listing, final TextView textView, final Button button,
                                 final int i, final Runnable onDescriptionReady) {
        if (listing.description != null && !listing.description.trim().isEmpty()) {
            // تنظيف الوصف المحفوظ من نسخة أقدم أيضًا (مثل &bull;) قبل العرض والرسالة.
            listing.description = ListingParser.cleanDescription(listing.description);
            textView.setTextColor(COLOR_MUTED);
            textView.setText(listing.description);
            button.setVisibility(8);
            if (onDescriptionReady != null) {
                onDescriptionReady.run();
            }
        } else {
            textView.setTextColor(COLOR_MUTED);
            textView.setText("جارٍ جلب الوصف…");
            button.setVisibility(8);
            new Thread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.38
                @Override // java.lang.Runnable
                public void run() {
                    String message = null;
                    String fetched = null;
                    try {
                        fetched = MainActivity.this.engine.fetchDescription(listing);
                    } catch (Exception e) {
                        message = (e.getMessage() == null || e.getMessage().isEmpty()) ? "تعذّر جلب الوصف." : e.getMessage();
                    }
                    final String strFetchDescription = fetched;
                    final String errorMessage = message;
                    if (strFetchDescription != null && !strFetchDescription.trim().isEmpty()) {
                        listing.description = ListingParser.cleanDescription(strFetchDescription);
                        MainActivity.this.engine.saveDescription(listing.id, listing.description);
                    }
                    MainActivity.this.runOnUiThread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.38.1
                        @Override // java.lang.Runnable
                        public void run() {
                            if (!MainActivity.this.showingDetails || i != MainActivity.this.detailsToken) {
                                return;
                            }
                            if (errorMessage != null) {
                                textView.setTextColor(MainActivity.COLOR_ERROR);
                                textView.setText(errorMessage);
                                button.setVisibility(0);
                                if (onDescriptionReady != null) {
                                    onDescriptionReady.run();
                                }
                                return;
                            }
                            String str = strFetchDescription;
                            if (str == null || str.trim().isEmpty()) {
                                textView.setTextColor(MainActivity.COLOR_MUTED);
                                textView.setText("الوصف غير مذكور");
                                button.setVisibility(8);
                            } else {
                                textView.setTextColor(MainActivity.COLOR_MUTED);
                                textView.setText(ListingParser.cleanDescription(strFetchDescription));
                                button.setVisibility(8);
                            }
                            if (onDescriptionReady != null) {
                                onDescriptionReady.run();
                            }
                        }
                    });
                }
            }).start();
        }
    }

    private void loadImage(final String str, final ImageView imageView, final int i) {
        final String str2 = str + "#" + i;
        imageView.setTag(str2);
        if (str == null || !UrlPolicy.isAllowedImageUrl(str)) {
            return;
        }
        synchronized (this.imageCache) {
            Bitmap bitmap = this.imageCache.get(str2);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
            } else {
                IMAGE_EXECUTOR.execute(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.39
                    @Override // java.lang.Runnable
                    public void run() {
                        byte[] bArrDownloadImageBytes = MainActivity.this.downloadImageBytes(str);
                        if (bArrDownloadImageBytes == null) {
                            return;
                        }
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        int i2 = 1;
                        options.inJustDecodeBounds = true;
                        BitmapFactory.decodeByteArray(bArrDownloadImageBytes, 0, bArrDownloadImageBytes.length, options);
                        if (options.outWidth <= 0 || options.outHeight <= 0) {
                            return;
                        }
                        while (true) {
                            int i3 = i2 * 2;
                            if (Math.max(options.outWidth, options.outHeight) / i3 < i) {
                                break;
                            } else {
                                i2 = i3;
                            }
                        }
                        BitmapFactory.Options options2 = new BitmapFactory.Options();
                        options2.inSampleSize = i2;
                        final Bitmap bitmapDecodeByteArray = BitmapFactory.decodeByteArray(bArrDownloadImageBytes, 0, bArrDownloadImageBytes.length, options2);
                        if (bitmapDecodeByteArray == null) {
                            return;
                        }
                        MainActivity.this.cacheImage(str2, bitmapDecodeByteArray);
                        MainActivity.this.runOnUiThread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.39.1
                            @Override // java.lang.Runnable
                            public void run() {
                                if (str2.equals(imageView.getTag())) {
                                    imageView.setImageBitmap(bitmapDecodeByteArray);
                                }
                            }
                        });
                    }
                });
            }
        }
    }

    // [تعليق مضاف في الاسترجاع] تنزيل صورة إعلان بحد 1.5MB وحتى 3 توجيهات،
    // مع فحص UrlPolicy.isAllowedImageUrl عند كل توجيه. يعيد null عند أي فشل.
    private byte[] downloadImageBytes(String str) {
        String url = str;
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

    /* JADX INFO: Access modifiers changed from: private */
    private void cacheImage(String str, Bitmap bitmap) {
        long byteCount = bitmap.getByteCount();
        if (byteCount <= 0 || byteCount > IMAGE_CACHE_MAX_BYTES) {
            return;
        }
        synchronized (this.imageCache) {
            Bitmap previous = this.imageCache.put(str, bitmap);
            if (previous != null) {
                this.imageCacheBytes -= previous.getByteCount();
            }
            this.imageCacheBytes += byteCount;
            Iterator<Map.Entry<String, Bitmap>> it = this.imageCache.entrySet().iterator();
            while (this.imageCacheBytes > IMAGE_CACHE_MAX_BYTES && it.hasNext()) {
                Map.Entry<String, Bitmap> entry = it.next();
                if (entry.getKey().equals(str)) {
                    break;
                }
                this.imageCacheBytes -= entry.getValue().getByteCount();
                it.remove();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void renderAlerts() {
        LinearLayout linearLayout = this.alertsContainer;
        if (linearLayout == null) {
            return;
        }
        linearLayout.removeAllViews();
        if (this.alerts.isEmpty()) {
            LinearLayout linearLayoutCard = card();
            linearLayoutCard.addView(text("لا توجد تنبيهات محفوظة بعد. الرصد يستخدم افتراضيًا: سوني 5 في الدمام.", 15, COLOR_MUTED, false), matchWrap());
            this.alertsContainer.addView(linearLayoutCard, matchWrap());
            return;
        }
        for (int i = 0; i < this.alerts.size(); i++) {
            final JSONObject jSONObject = this.alerts.get(i);
            final int alertIndex = i;
            LinearLayout linearLayoutCard2 = card();
            if (i > 0) {
                LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
                layoutParamsMatchWrap.topMargin = dp(14);
                linearLayoutCard2.setLayoutParams(layoutParamsMatchWrap);
            }
            linearLayoutCard2.addView(text(jSONObject.optString("keyword", ""), 18, COLOR_TEXT, true), matchWrap());
            StringBuilder sb = new StringBuilder();
            sb.append("المدينة: ").append(jSONObject.optString("city", ""));
            sb.append("  •  الإصدار: ").append(jSONObject.optString("edition", "الكل"));
            String strOptString = jSONObject.optString("maxPrice", "");
            sb.append("  •  أقصى سعر: ");
            sb.append(strOptString.isEmpty() ? "أي سعر" : strOptString + " ريال");
            TextView textViewText = text(sb.toString(), 14, COLOR_MUTED, false);
            textViewText.setPadding(0, dp(8), 0, dp(14));
            linearLayoutCard2.addView(textViewText, matchWrap());
            LinearLayout linearLayout2 = new LinearLayout(this);
            linearLayout2.setOrientation(0);
            linearLayout2.setLayoutDirection(1);
            Button button = button("فتح البحث في حراج", COLOR_ACCENT);
            button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.40
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    List<String> listSearchUrls = MainActivity.this.engine.searchUrls(jSONObject);
                    if (!listSearchUrls.isEmpty()) {
                        MainActivity.this.openUrl(listSearchUrls.get(0));
                    }
                }
            });
            linearLayout2.addView(button, new LinearLayout.LayoutParams(0, -2, 1.0f));
            Button button2 = button("حذف", COLOR_DANGER);
            LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-2, -2);
            layoutParams.setMarginStart(dp(12));
            button2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.41
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    MainActivity.this.alerts.remove(alertIndex);
                    MainActivity.this.persistAlerts();
                    MainActivity.this.renderAlerts();
                    MainActivity.this.toast("تم حذف التنبيه");
                }
            });
            linearLayout2.addView(button2, layoutParams);
            linearLayoutCard2.addView(linearLayout2, matchWrap());
            this.alertsContainer.addView(linearLayoutCard2);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private boolean isMonitoring() {
        return this.engine.prefs().getBoolean(MonitorEngine.KEY_MONITORING, false);
    }

    /* JADX INFO: Access modifiers changed from: private */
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
            handler.postDelayed(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.42
                @Override // java.lang.Runnable
                public void run() {
                    MainActivity.this.refreshMonitorStatus();
                    MainActivity.this.renderRecent();
                }
            }, 1200L);
        }
        refreshMonitorStatus();
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void checkNow() {
        toast("جارٍ الفحص…");
        if (isMonitoring()) {
            Intent intent = new Intent(this, (Class<?>) MonitorService.class);
            intent.setAction(MonitorService.ACTION_CHECK_NOW);
            startService(intent);
            scheduleStatusRefresh();
            return;
        }
        new Thread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.43
            @Override // java.lang.Runnable
            public void run() {
                final MonitorEngine.Result resultCheckNow = MainActivity.this.engine.checkNow();
                MainActivity.this.runOnUiThread(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.43.1
                    @Override // java.lang.Runnable
                    public void run() {
                        MainActivity.this.refreshMonitorStatus();
                        MainActivity.this.renderRecent();
                        if (!resultCheckNow.error.isEmpty()) {
                            MainActivity.this.toast(resultCheckNow.error);
                        } else {
                            MainActivity.this.toast("انتهى الفحص: مطابق " + resultCheckNow.matched + "، جديد " + resultCheckNow.newListings.size());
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
        handler.postDelayed(new Runnable() { // from class: com.ali.rasidalerts.MainActivity.44
            @Override // java.lang.Runnable
            public void run() {
                MainActivity.this.refreshMonitorStatus();
                MainActivity.this.renderRecent();
            }
        }, 4000L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void confirmResetSeen() {
        int i;
        if (this.darkMode) {
            i = android.R.style.Theme_Material_Dialog_Alert;
        } else {
            i = android.R.style.Theme_Material_Light_Dialog_Alert;
        }
        new AlertDialog.Builder(this, i).setTitle("تصفير المرئي؟").setMessage("سيُنسى ما رُصد سابقًا، والفحص التالي يعامل الموجود كخط أساس وينبّه فقط بما عمره ساعتان أو أقل. للاختبار فقط.").setPositiveButton("تصفير", new DialogInterface.OnClickListener() { // from class: com.ali.rasidalerts.MainActivity.45
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i2) {
                MainActivity.this.engine.resetSeen();
                MainActivity.this.refreshMonitorStatus();
                MainActivity.this.renderRecent();
                MainActivity.this.toast("تم تصفير المرئي");
            }
        }).setNegativeButton("إلغاء", null).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void requestBatteryExemption() {
        PowerManager powerManager = (PowerManager) getSystemService("power");
        if (powerManager != null && powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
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

    /* JADX INFO: Access modifiers changed from: private */
    private void refreshMonitorStatus() {
        String str;
        String str2;
        int i;
        String str3;
        int i2;
        MonitorEngine monitorEngine = this.engine;
        if (monitorEngine == null) {
            return;
        }
        SharedPreferences sharedPreferencesPrefs = monitorEngine.prefs();
        boolean zIsMonitoring = isMonitoring();
        long jCurrentTimeMillis = System.currentTimeMillis();
        long j = sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_SUCCESS, sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L));
        long j2 = sharedPreferencesPrefs.getLong(MonitorEngine.KEY_MONITORING_SINCE, 0L);
        long j3 = sharedPreferencesPrefs.getLong(MonitorEngine.KEY_BLOCKED_UNTIL, 0L);
        boolean z = j3 > jCurrentTimeMillis;
        boolean z2 = zIsMonitoring && !z && CheckHealth.isStale(j, j2, jCurrentTimeMillis, this.engine.intervalMinutes());
        long jMinutesSince = CheckHealth.minutesSince(j > 0 ? j : j2, jCurrentTimeMillis);
        boolean zCanScheduleExact = AlarmReceiver.canScheduleExact(this);
        boolean zNotificationsUsable = this.engine.notificationsUsable();
        PowerManager powerManager = (PowerManager) getSystemService("power");
        boolean z3 = powerManager != null && powerManager.isIgnoringBatteryOptimizations(getPackageName());
        TextView textView = this.headerStatusText;
        if (textView != null) {
            if (z && zIsMonitoring) {
                str3 = "● تهدئة حظر";
            } else if (z2) {
                str3 = "● الرصد متعثر";
            } else {
                str3 = zIsMonitoring ? "● الرصد شغال" : "● الرصد متوقف";
            }
            textView.setText(str3);
            TextView textView2 = this.headerStatusText;
            if (z2 || (z && zIsMonitoring)) {
                i2 = COLOR_ERROR;
            } else {
                i2 = zIsMonitoring ? COLOR_GREEN : COLOR_MUTED;
            }
            textView2.setTextColor(i2);
            this.headerStatusText.setBackground(rounded(zIsMonitoring ? COLOR_HEADER_ON_BG : COLOR_FIELD, 16, 0));
        }
        View view = this.monitorBar;
        if (view != null) {
            view.setBackground(rounded(COLOR_CARD, 24, zIsMonitoring ? COLOR_ACCENT : COLOR_STROKE));
        }
        TextView textView3 = this.statusStateText;
        if (textView3 != null) {
            if (z && zIsMonitoring) {
                str2 = "⏳ تهدئة حتى " + MonitorEngine.formatTime12(j3);
            } else if (z2) {
                str2 = "⚠ متعثر منذ " + jMinutesSince + " دقيقة";
            } else {
                str2 = zIsMonitoring ? "✓ يعمل الآن" : "متوقف";
            }
            textView3.setText(str2);
            TextView textView4 = this.statusStateText;
            if (z2 || (z && zIsMonitoring)) {
                i = COLOR_ERROR;
            } else {
                i = zIsMonitoring ? COLOR_GREEN : COLOR_MUTED;
            }
            textView4.setTextColor(i);
        }
        if (this.statusLastCheckText != null) {
            long j4 = sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_CHECK, 0L);
            this.statusLastCheckText.setText(j4 > 0 ? MonitorEngine.formatTime12(j4) : "لم يفحص بعد");
            this.statusLastCheckText.setTextColor(zIsMonitoring ? COLOR_GREEN : COLOR_MUTED);
        }
        TextView textView5 = this.monitorTitleText;
        if (textView5 != null) {
            textView5.setText(zIsMonitoring ? "الرصد شغال" : "تشغيل الرصد");
        }
        TextView textView6 = this.monitorSubtitleText;
        if (textView6 != null) {
            if (zIsMonitoring) {
                str = "يراقب الإعلانات كل " + this.engine.intervalMinutes() + " دقائق";
            } else {
                str = "جاهز لمراقبة الإعلانات…";
            }
            textView6.setText(str);
        }
        Switch r8 = this.monitorSwitch;
        if (r8 != null && r8.isChecked() != zIsMonitoring) {
            this.switchUiReady = false;
            this.monitorSwitch.setChecked(zIsMonitoring);
            this.switchUiReady = true;
        } else {
            this.switchUiReady = true;
        }
        if (this.monitorStatus != null) {
            StringBuilder sb = new StringBuilder();
            sb.append("الفحوصات: ").append(sharedPreferencesPrefs.getInt(MonitorEngine.KEY_CHECK_COUNT, 0));
            sb.append("  •  إعلانات جديدة رُصدت: ").append(sharedPreferencesPrefs.getInt(MonitorEngine.KEY_NEW_COUNT, 0));
            if (z) {
                sb.append("\n⏳ تهدئة حظر: الفحص متوقف مؤقتًا حتى ").append(MonitorEngine.formatTime12(j3)).append(" (بعد نحو ").append(Math.max(1L, ((j3 - jCurrentTimeMillis) + 59999) / 60000)).append(" دقيقة) بسبب تقييد/حظر من الموقع، وسيستأنف تلقائيًا بعدها.");
            } else if (z2) {
                sb.append("\n⚠ آخر فحص ناجح قبل ").append(jMinutesSince).append(" دقيقة رغم أن الرصد مفعّل: ");
                if (z3) {
                    sb.append("استثناء البطارية مفعّل، لكن الجوال غالبًا أوقف الخدمة من إدارة الطاقة. فعّل «التشغيل التلقائي» و«عدم تقييد التطبيق» لراصد الإعلانات من إعدادات الجوال، وسيعيد المنبّه إحياء الرصد تلقائيًا.");
                } else {
                    sb.append("الجوال غالبًا نوّم التطبيق. فعّل استثناء البطارية والتشغيل التلقائي لهذا التطبيق من إعدادات الجوال، وسيعيد المنبّه إحياء الرصد تلقائيًا.");
                }
                long jWatchdog = sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_WATCHDOG, 0L);
                long jServiceStart = sharedPreferencesPrefs.getLong(MonitorEngine.KEY_LAST_SERVICE_START, 0L);
                sb.append("\nتشخيص: استثناء البطارية ").append(z3 ? "مفعّل فعليًا" : "غير مفعّل فعليًا")
                        .append(" • آخر منبّه إحياء: ").append(jWatchdog > 0 ? MonitorEngine.formatTime12(jWatchdog) : "لم يصل بعد")
                        .append(" • آخر بدء خدمة: ").append(jServiceStart > 0 ? MonitorEngine.formatTime12(jServiceStart) : "غير مسجل")
                        .append(". اضغط «فحص الآن»؛ إن لم يتقدم «آخر فحص» خلال دقيقة فصوّر هذه البطاقة.");
            } else if (zIsMonitoring && !z3) {
                sb.append("\nتنبيه: التطبيق غير مستثنى من تحسين البطارية، وقد ينوّمه الجوال فيتأخر الفحص. اضغط «استثناء البطارية» لفحص أدق.");
            }
            if (!zCanScheduleExact) {
                sb.append("\n⚠ إذن المنبّه الدقيق غير ممنوح: قد يتأخر إحياء الرصد إذا نوّم الجوال التطبيق. فعّله من إعدادات الجوال: التطبيقات ← راصد الإعلانات ← المنبهات والتذكيرات (أو الأذونات الخاصة).");
            }
            if (!zNotificationsUsable) {
                sb.append("\n⚠ الإشعارات غير قابلة للوصول (الإذن أو قناة الإشعارات مغلقة): لن تصلك تنبيهات الإعلانات. فعّل إشعارات التطبيق وقنواته من إعدادات الجوال.");
            }
            String string = sharedPreferencesPrefs.getString(MonitorEngine.KEY_LAST_ERROR, "");
            if (string != null && !string.isEmpty()) {
                sb.append("\nآخر خطأ: ").append(string);
                this.monitorStatus.setTextColor(COLOR_ERROR);
            } else {
                this.monitorStatus.setTextColor(z2 ? COLOR_ERROR : COLOR_MUTED);
            }
            this.monitorStatus.setText(sb.toString());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void saveAlertFromForm() {
        String strTrim = this.keywordInput.getText().toString().trim();
        String strTrim2 = this.cityInput.getText().toString().trim();
        int iEditionMask = this.engine.editionMask();
        StringBuilder sb = new StringBuilder();
        if ((iEditionMask & 1) != 0) {
            sb.append("فات");
        }
        if ((iEditionMask & 2) != 0) {
            if (sb.length() > 0) {
                sb.append("+");
            }
            sb.append("سليم");
        }
        if ((iEditionMask & 4) != 0) {
            if (sb.length() > 0) {
                sb.append("+");
            }
            sb.append("برو");
        }
        String string = sb.toString();
        String strTrim3 = this.maxPriceInput.getText().toString().trim();
        if (strTrim.isEmpty()) {
            toast("اكتب كلمة البحث أولًا");
            return;
        }
        if (strTrim2.isEmpty()) {
            toast("اكتب المدينة أولًا");
            return;
        }
        if (!strTrim3.isEmpty() && !strTrim3.matches("\\d+")) {
            toast("أقصى سعر يجب أن يكون رقمًا");
            return;
        }
        if (this.alerts.size() >= 5) {
            toast("الحد الأقصى 5 تنبيهات محفوظة؛ احذف تنبيهًا أولًا");
            return;
        }
        try {
            JSONObject jSONObject = new JSONObject();
            jSONObject.put("keyword", strTrim);
            jSONObject.put("city", strTrim2);
            jSONObject.put("edition", string);
            jSONObject.put("maxPrice", strTrim3);
            jSONObject.put("createdAt", System.currentTimeMillis());
            this.alerts.add(0, jSONObject);
            boolean zPersistAlerts = persistAlerts();
            renderAlerts();
            toast(zPersistAlerts ? "تم حفظ التنبيه، وسيُستخدم في الفحص التالي" : "تعذّر حفظ التنبيه");
        } catch (JSONException e) {
            toast("تعذّر حفظ التنبيه");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void openUrl(String str) {
        if (str == null || !str.startsWith("https://") || !UrlPolicy.isAllowedHarajUrl(str)) {
            toast("رابط غير موثوق، رُفض فتحه");
            return;
        }
        try {
            startActivity(new Intent("android.intent.action.VIEW", Uri.parse(str)));
        } catch (Exception e) {
            toast("تعذّر فتح الرابط");
        }
    }

    private boolean notificationsAllowed() {
        if (Build.VERSION.SDK_INT >= 33) {
            return checkSelfPermission("android.permission.POST_NOTIFICATIONS") == 0;
        }
        NotificationManager notificationManager = (NotificationManager) getSystemService("notification");
        return notificationManager != null && notificationManager.areNotificationsEnabled();
    }

    private void requestNotificationPermission() {
        String str;
        if (Build.VERSION.SDK_INT >= 33) {
            if (notificationsAllowed()) {
                toast("إذن الإشعارات مفعّل بالفعل");
                return;
            } else {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1001);
                return;
            }
        }
        if (notificationsAllowed()) {
            str = "الإشعارات مفعّلة";
        } else {
            str = "فعّل إشعارات التطبيق من إعدادات الجهاز";
        }
        toast(str);
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        super.onRequestPermissionsResult(i, strArr, iArr);
        if (i == 1001) {
            refreshMonitorStatus();
            toast(notificationsAllowed() ? "تم تفعيل الإشعارات" : "الإشعارات مرفوضة، لن تصلك تنبيهات الإعلانات");
        }
    }

    private void loadAlerts() {
        this.alerts.clear();
        this.alerts.addAll(this.engine.loadAlerts());
    }

    /* JADX INFO: Access modifiers changed from: private */
    private boolean persistAlerts() {
        while (this.alerts.size() > 5) {
            this.alerts.remove(this.alerts.size() - 1);
        }
        JSONArray jSONArray = new JSONArray();
        for (JSONObject alert : this.alerts) {
            jSONArray.put(alert);
        }
        return this.engine.prefs().edit().putString(MonitorEngine.KEY_ALERTS, jSONArray.toString()).commit();
    }

    private LinearLayout card() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutDirection(1);
        linearLayout.setBackground(rounded(COLOR_CARD, 24, COLOR_STROKE));
        linearLayout.setPadding(dp(18), dp(18), dp(18), dp(18));
        return linearLayout;
    }

    private TextView text(String str, int i, int i2, boolean z) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(i);
        textView.setTextColor(i2);
        textView.setGravity(8388611);
        textView.setLayoutDirection(1);
        if (z) {
            textView.setTypeface(Typeface.DEFAULT, 1);
        }
        return textView;
    }

    private TextView label(String str) {
        TextView textViewText = text(str, 14, COLOR_MUTED, true);
        textViewText.setPadding(0, dp(16), 0, dp(8));
        return textViewText;
    }

    private EditText input(String str, int i) {
        EditText editText = new EditText(this);
        editText.setHint(str);
        editText.setHintTextColor(COLOR_MUTED);
        editText.setTextColor(COLOR_TEXT);
        editText.setTextSize(16.0f);
        editText.setInputType(i);
        editText.setGravity(8388611);
        editText.setLayoutDirection(1);
        editText.setBackground(rounded(COLOR_FIELD, 16, COLOR_STROKE));
        editText.setPadding(dp(16), dp(14), dp(16), dp(14));
        editText.setSingleLine(true);
        return editText;
    }

    private Button button(String str, int i) {
        Button button = new Button(this);
        button.setText(str);
        button.setTextSize(16.0f);
        button.setMinHeight(dp(52));
        button.setTextColor(i == COLOR_ACCENT2 ? COLOR_BLUE_TEXT : -1);
        button.setAllCaps(false);
        button.setBackground(rounded(i, 20, i));
        button.setPadding(dp(18), dp(14), dp(18), dp(14));
        return button;
    }

    private View spacer(int i) {
        final int iM1dp = dp(i);
        View view = new View(this) { // from class: com.ali.rasidalerts.MainActivity.46
            @Override // android.view.View
            protected void onMeasure(int i2, int i3) {
                setMeasuredDimension(resolveSize(0, i2), resolveSize(iM1dp, i3));
            }
        };
        view.setLayoutParams(new LinearLayout.LayoutParams(-1, iM1dp));
        return view;
    }

    private GradientDrawable rounded(int i, int i2, int i3) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(0);
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(i2));
        gradientDrawable.setStroke(dp(1), i3);
        return gradientDrawable;
    }

    private GradientDrawable topRounded(int i, int i2, int i3) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(0);
        gradientDrawable.setColor(i);
        float fM1dp = dp(i2);
        gradientDrawable.setCornerRadii(new float[]{fM1dp, fM1dp, fM1dp, fM1dp, 0.0f, 0.0f, 0.0f, 0.0f});
        gradientDrawable.setStroke(dp(1), i3);
        return gradientDrawable;
    }

    private void clipRounded(View view, final int i) {
        view.setOutlineProvider(new ViewOutlineProvider() { // from class: com.ali.rasidalerts.MainActivity.47
            @Override // android.view.ViewOutlineProvider
            public void getOutline(View view2, Outline outline) {
                outline.setRoundRect(0, 0, view2.getWidth(), view2.getHeight(), MainActivity.this.dp(i));
            }
        });
        view.setClipToOutline(true);
    }

    private GradientDrawable oval(int i, int i2) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(1);
        gradientDrawable.setColor(i);
        gradientDrawable.setStroke(dp(2), i2);
        return gradientDrawable;
    }

    private GradientDrawable pageBackground() {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setShape(0);
        gradientDrawable.setColor(COLOR_BG);
        return gradientDrawable;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* renamed from: dp */
    private int dp(int i) {
        return Math.round(i * getResources().getDisplayMetrics().density);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void toast(String str) {
        Toast.makeText(this, str, 0).show();
    }
}
