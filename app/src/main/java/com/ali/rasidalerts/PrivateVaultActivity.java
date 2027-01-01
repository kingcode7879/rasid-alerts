package com.ali.rasidalerts;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.RecoverableSecurityException;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentSender;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.TextView;
import android.widget.Toast;
import com.ali.rasidalerts.UiTheme;
import com.ali.rasidalerts.VaultStore;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public class PrivateVaultActivity extends Activity {
    private static final int REQ_DELETE_CONSENT = 2002;
    private static final int REQ_PICK_IMAGES = 2001;
    private TextView emptyText;
    private TextView fullBadge;
    private VaultStore.Entry fullEntry;
    private ImageView fullImage;
    private FrameLayout fullOverlay;
    private GridView grid;
    private UiTheme.Palette palette;
    private TextView statusText;
    private TextView summaryCount;
    private TextView summarySize;
    private TextView summaryExpiry;
    private TextView summarySub;
    private LinearLayout emptyCard;
    private final List<VaultStore.Entry> images = new ArrayList();
    private final Map<String, Bitmap> thumbCache = new HashMap();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private boolean expectingSystemUi = false;
    private boolean importing = false;
    private boolean downloading = false;
    private int pendingCopied = 0;
    private int pendingFailed = 0;
    private int pendingNotDeletable = 0;
    private final List<Uri> pendingDeleteQueue = new ArrayList();

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        getWindow().addFlags(8192);
        this.palette = UiTheme.of(getSharedPreferences(MonitorEngine.PREFS, 0).getBoolean(UiTheme.KEY_DARK_MODE, UiTheme.DEFAULT_DARK));
        applyWindowBars();
        setContentView(buildUi());
        reloadImages();
    }

    private void applyWindowBars() {
        Window window = getWindow();
        if (window == null) {
            return;
        }
        window.setStatusBarColor(this.palette.bg);
        window.setNavigationBarColor(this.palette.bg);
        int vis = window.getDecorView().getSystemUiVisibility();
        if (UiTheme.luminance(this.palette.bg) < 128) {
            vis = vis & (-8193) & (-17);
        } else {
            vis = vis | 8192 | 16;
        }
        window.getDecorView().setSystemUiVisibility(vis);
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        if (this.expectingSystemUi || isFinishing()) {
            return;
        }
        finish();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.ioExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        FrameLayout frameLayout = this.fullOverlay;
        if (frameLayout != null && frameLayout.getVisibility() == 0) {
            closeFull();
        } else {
            finish();
        }
    }

    private View buildUi() {
        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setLayoutDirection(1);
        frameLayout.setBackgroundColor(this.palette.bg);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutDirection(1);
        linearLayout.setPadding(dp(16), dp(20), dp(16), dp(16));

        /* رأس الصفحة: العنوان + سطر توضيحي + زر إغلاق دائري */
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setLayoutDirection(1);
        linearLayout2.setGravity(16);
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(1);
        titleBox.setLayoutDirection(1);
        titleBox.addView(text("واجهة المطور", 24, this.palette.text, true), matchWrap());
        TextView subtitle = text("صورك المحفوظة داخل التطبيق فقط", 13, this.palette.muted, false);
        subtitle.setPadding(0, dp(2), 0, 0);
        titleBox.addView(subtitle, matchWrap());
        linearLayout2.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Button button = button("إغلاق", this.palette.field, this.palette.text);
        button.setTextSize(13.0f);
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                PrivateVaultActivity.this.finish();
            }
        });
        linearLayout2.addView(button, new LinearLayout.LayoutParams(-2, -2));
        linearLayout.addView(linearLayout2, matchWrap());

        /* بطاقة الملخص الزرقاء (بيانات حقيقية من VaultStore) */
        LinearLayout summary = new LinearLayout(this);
        summary.setOrientation(1);
        summary.setLayoutDirection(1);
        summary.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable summaryBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{this.palette.accentDeep, this.palette.accent});
        summaryBg.setCornerRadius(dp(UiTheme.RADIUS_CARD));
        summary.setBackground(summaryBg);
        summary.addView(text("الصور المحفوظة", 12, -1, false), matchWrap());
        TextView textViewCount = text("0 صورة", 30, -1, true);
        this.summaryCount = textViewCount;
        textViewCount.setPadding(0, dp(4), 0, 0);
        summary.addView(this.summaryCount, matchWrap());
        TextView textViewSub = text("تبقى هنا أسبوعًا واحدًا ثم تنحذف نهائيًا", 12, -1, false);
        this.summarySub = textViewSub;
        textViewSub.setAlpha(0.85f);
        textViewSub.setPadding(0, dp(4), 0, 0);
        summary.addView(this.summarySub, matchWrap());
        LinearLayout.LayoutParams summaryLp = matchWrap();
        summaryLp.topMargin = dp(16);
        linearLayout.addView(summary, summaryLp);

        /* بطاقتا إحصاء: الحجم وأقرب انتهاء */
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(0);
        stats.setLayoutDirection(1);
        LinearLayout stat1 = statCard("الحجم", this.summarySize = text("—", 17, this.palette.text, true));
        stats.addView(stat1, new LinearLayout.LayoutParams(0, -2, 1.0f));
        LinearLayout stat2 = statCard("أقرب انتهاء", this.summaryExpiry = text("—", 17, this.palette.cyan, true));
        LinearLayout.LayoutParams stat2Lp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        stat2Lp.setMarginStart(dp(10));
        stats.addView(stat2, stat2Lp);
        LinearLayout.LayoutParams statsLp = matchWrap();
        statsLp.topMargin = dp(10);
        linearLayout.addView(stats, statsLp);

        /* بطاقة الشرح */
        LinearLayout noteCard = card();
        noteCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView textViewText = text("صورك هنا محفوظة داخل التطبيق فقط، ما تطلع في المعرض ولا تنرفع لأي مكان. يوم تضيف صورة من المعرض تنحذف من المعرض نهائيًا بعد ما تنحفظ هنا، والنظام بيطلب موافقتك على الحذف. كل صورة تبقى هنا أسبوعًا واحدًا ثم تنحذف نهائيًا، وزر التحميل يرجّعها للمعرض قبل انتهائها.", 13, this.palette.muted, false);
        textViewText.setLineSpacing(0.0f, 1.35f);
        noteCard.addView(textViewText, matchWrap());
        LinearLayout.LayoutParams noteLp = matchWrap();
        noteLp.topMargin = dp(10);
        linearLayout.addView(noteCard, noteLp);

        /* الأزرار */
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setLayoutDirection(1);
        LinearLayout.LayoutParams layoutParamsMatchWrap = matchWrap();
        layoutParamsMatchWrap.topMargin = dp(14);
        Button button2 = button("إضافة صور", this.palette.accent, this.palette.onAccent);
        button2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                PrivateVaultActivity.this.pickImages();
            }
        });
        linearLayout3.addView(button2, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Button button3 = button("تحميل الكل للمعرض", this.palette.accent2, this.palette.accentText);
        button3.setTextSize(14.0f);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams.setMarginStart(dp(10));
        button3.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                PrivateVaultActivity.this.downloadAllToGallery();
            }
        });
        linearLayout3.addView(button3, layoutParams);
        linearLayout.addView(linearLayout3, layoutParamsMatchWrap);

        TextView textViewText2 = text("", 14, this.palette.accentText, false);
        this.statusText = textViewText2;
        textViewText2.setLineSpacing(0.0f, 1.35f);
        this.statusText.setPadding(0, dp(12), 0, 0);
        this.statusText.setVisibility(8);
        linearLayout.addView(this.statusText, matchWrap());

        /* الحالة الفارغة كبطاقة */
        LinearLayout emptyCard = card();
        emptyCard.setGravity(17);
        emptyCard.setPadding(dp(16), dp(28), dp(16), dp(28));
        this.emptyCard = emptyCard;
        TextView textViewText3 = text("ما فيه صور محفوظة بعد. اضغط «إضافة صور» واختر من المعرض.", 15, this.palette.muted, false);
        this.emptyText = textViewText3;
        textViewText3.setGravity(17);
        emptyCard.addView(this.emptyText, matchWrap());
        LinearLayout.LayoutParams emptyLp = matchWrap();
        emptyLp.topMargin = dp(14);
        linearLayout.addView(emptyCard, emptyLp);

        GridView gridView = new GridView(this);
        this.grid = gridView;
        gridView.setNumColumns(3);
        this.grid.setHorizontalSpacing(dp(10));
        this.grid.setVerticalSpacing(dp(10));
        this.grid.setStretchMode(2);
        this.grid.setLayoutDirection(1);
        this.grid.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, 0, 1.0f);
        layoutParams2.topMargin = dp(14);
        this.grid.setAdapter((ListAdapter) new ThumbAdapter());
        linearLayout.addView(this.grid, layoutParams2);
        frameLayout.addView(linearLayout, new FrameLayout.LayoutParams(-1, -1));
        frameLayout.addView(buildFullOverlay(), new FrameLayout.LayoutParams(-1, -1));
        return frameLayout;
    }

    private LinearLayout statCard(String label, TextView value) {
        LinearLayout box = card();
        box.setGravity(17);
        box.setPadding(dp(12), dp(12), dp(12), dp(12));
        TextView labelView = text(label, 12, this.palette.muted, false);
        labelView.setGravity(17);
        box.addView(labelView, matchWrap());
        value.setGravity(17);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = dp(4);
        box.addView(value, lp);
        return box;
    }

    private View buildFullOverlay() {
        FrameLayout frameLayout = new FrameLayout(this);
        this.fullOverlay = frameLayout;
        frameLayout.setBackgroundColor(-16777216);
        this.fullOverlay.setVisibility(8);
        ImageView imageView = new ImageView(this);
        this.fullImage = imageView;
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        this.fullImage.setContentDescription("صورة محفوظة");
        this.fullOverlay.addView(this.fullImage, new FrameLayout.LayoutParams(-1, -1));
        this.fullBadge = badgeView();
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2);
        layoutParams.gravity = 8388659;
        layoutParams.setMargins(dp(12), dp(12), dp(12), dp(12));
        this.fullOverlay.addView(this.fullBadge, layoutParams);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(0);
        linearLayout.setLayoutDirection(1);
        linearLayout.setPadding(dp(16), dp(16), dp(16), dp(24));
        Button button = button("تحميل للمعرض", this.palette.accent, this.palette.onAccent);
        button.setTextSize(14.0f);
        button.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                if (PrivateVaultActivity.this.fullEntry != null) {
                    PrivateVaultActivity privateVaultActivity = PrivateVaultActivity.this;
                    privateVaultActivity.downloadToGallery(privateVaultActivity.fullEntry);
                }
            }
        });
        linearLayout.addView(button, new LinearLayout.LayoutParams(0, -2, 1.0f));
        Button button2 = button("حذف الصورة", this.palette.danger, -1);
        button2.setTextSize(14.0f);
        button2.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.5
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                PrivateVaultActivity.this.confirmDeleteFull();
            }
        });
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams2.setMarginStart(dp(10));
        linearLayout.addView(button2, layoutParams2);
        Button button3 = button("إغلاق", this.palette.neutral, -1);
        button3.setTextSize(14.0f);
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams3.setMarginStart(dp(10));
        button3.setOnClickListener(new View.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.6
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                PrivateVaultActivity.this.closeFull();
            }
        });
        linearLayout.addView(button3, layoutParams3);
        FrameLayout.LayoutParams layoutParams4 = new FrameLayout.LayoutParams(-1, -2);
        layoutParams4.gravity = 80;
        this.fullOverlay.addView(linearLayout, layoutParams4);
        return this.fullOverlay;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void openFull(VaultStore.Entry entry) {
        final File file = entry.file;
        this.fullEntry = entry;
        this.fullBadge.setText(VaultLogic.remainingLabel(entry.savedAt, System.currentTimeMillis()));
        this.fullOverlay.setVisibility(0);
        this.fullImage.setImageBitmap(null);
        this.ioExecutor.execute(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.7
            @Override // java.lang.Runnable
            public void run() {
                final Bitmap bitmapDecodeSampled = PrivateVaultActivity.this.decodeSampled(file, 2048);
                PrivateVaultActivity.this.uiHandler.post(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.7.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (PrivateVaultActivity.this.fullEntry != null && file.equals(PrivateVaultActivity.this.fullEntry.file) && PrivateVaultActivity.this.fullOverlay.getVisibility() == 0) {
                            PrivateVaultActivity.this.fullImage.setImageBitmap(bitmapDecodeSampled);
                        }
                    }
                });
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void closeFull() {
        this.fullEntry = null;
        this.fullImage.setImageBitmap(null);
        this.fullOverlay.setVisibility(8);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void confirmDeleteFull() {
        VaultStore.Entry entry = this.fullEntry;
        final File file = entry == null ? null : entry.file;
        if (file == null) {
            return;
        }
        new AlertDialog.Builder(this).setTitle("حذف الصورة؟").setMessage("تنحذف هذي الصورة من واجهة المطور نهائيًا، وما ترجع للمعرض.").setPositiveButton("حذف", new DialogInterface.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.8
            @Override // android.content.DialogInterface.OnClickListener
            public void onClick(DialogInterface dialogInterface, int i) {
                PrivateVaultActivity.this.deleteVaultImage(file);
            }
        }).setNegativeButton("إلغاء", null).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void deleteVaultImage(final File file) {
        this.ioExecutor.execute(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.9
            @Override // java.lang.Runnable
            public void run() {
                final boolean z = !file.exists() || file.delete();
                if (z) {
                    VaultStore.removeFromIndex(PrivateVaultActivity.this.getFilesDir(), file.getName());
                }
                PrivateVaultActivity.this.uiHandler.post(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.9.1
                    @Override // java.lang.Runnable
                    public void run() {
                        String str;
                        PrivateVaultActivity.this.closeFull();
                        PrivateVaultActivity.this.reloadImages();
                        PrivateVaultActivity privateVaultActivity = PrivateVaultActivity.this;
                        if (z) {
                            str = "انحذفت الصورة من واجهة المطور";
                        } else {
                            str = "ما قدرت أحذف الصورة، حاول مرة ثانية";
                        }
                        privateVaultActivity.showStatus(str);
                    }
                });
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void pickImages() {
        if (this.importing) {
            showStatus("جارٍ حفظ الصور، انتظر شوي");
            return;
        }
        Intent intent = new Intent("android.intent.action.PICK", MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        intent.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
        this.expectingSystemUi = true;
        try {
            startActivityForResult(intent, REQ_PICK_IMAGES);
        } catch (Exception e) {
            try {
                Intent intent2 = new Intent("android.intent.action.OPEN_DOCUMENT");
                intent2.addCategory("android.intent.category.OPENABLE");
                intent2.setType("image/*");
                intent2.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
                startActivityForResult(intent2, REQ_PICK_IMAGES);
            } catch (Exception e2) {
                this.expectingSystemUi = false;
                showStatus("ما لقيت معرض صور على الجهاز يفتح للاختيار");
            }
        }
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i == REQ_PICK_IMAGES) {
            this.expectingSystemUi = false;
            if (i2 != -1 || intent == null) {
                return;
            }
            List<Uri> listCollectUris = collectUris(intent);
            if (listCollectUris.isEmpty()) {
                showStatus("ما اخترت أي صورة");
                return;
            } else {
                importImages(listCollectUris);
                return;
            }
        }
        if (i == REQ_DELETE_CONSENT) {
            this.expectingSystemUi = false;
            boolean z = i2 == -1;
            if (!this.pendingDeleteQueue.isEmpty() && z) {
                requestNextRecoverableDelete();
                return;
            }
            if (!this.pendingDeleteQueue.isEmpty()) {
                this.pendingDeleteQueue.clear();
            }
            finishImport(z, true);
        }
    }

    private List<Uri> collectUris(Intent intent) {
        ArrayList arrayList = new ArrayList();
        ClipData clipData = intent.getClipData();
        if (clipData != null) {
            for (int i = 0; i < clipData.getItemCount(); i++) {
                Uri uri = clipData.getItemAt(i).getUri();
                if (uri != null && !arrayList.contains(uri)) {
                    arrayList.add(uri);
                }
            }
        }
        if (arrayList.isEmpty() && intent.getData() != null) {
            arrayList.add(intent.getData());
        }
        return arrayList;
    }

    private void importImages(final List<Uri> list) {
        this.importing = true;
        showStatus("جارٍ حفظ الصور داخل واجهة المطور…");
        this.ioExecutor.execute(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.10
            @Override // java.lang.Runnable
            public void run() {
                final List<Uri> arrayList = new ArrayList<Uri>();
                int i = 0;
                int i2 = 0;
                int i3 = 0;
                int i4 = 0;
                for (Uri uri : list) {
                    i++;
                    Uri mediaStoreUri = PrivateVaultActivity.this.toMediaStoreUri(uri);
                    if (PrivateVaultActivity.this.copyOne(uri, i)) {
                        i2++;
                        if (VaultLogic.canRequestOriginalDelete(true, mediaStoreUri == null ? null : mediaStoreUri.toString())) {
                            if (!arrayList.contains(mediaStoreUri)) {
                                arrayList.add(mediaStoreUri);
                            }
                        } else {
                            i4++;
                        }
                    } else {
                        i3++;
                    }
                }
                final int copiedCount = i2;
                final int failedCount = i3;
                final int notDeletableCount = i4;
                PrivateVaultActivity.this.uiHandler.post(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.10.1
                    @Override // java.lang.Runnable
                    public void run() {
                        PrivateVaultActivity.this.importing = false;
                        PrivateVaultActivity.this.reloadImages();
                        PrivateVaultActivity.this.pendingCopied = copiedCount;
                        PrivateVaultActivity.this.pendingFailed = failedCount;
                        PrivateVaultActivity.this.pendingNotDeletable = notDeletableCount;
                        if (arrayList.isEmpty()) {
                            PrivateVaultActivity.this.finishImport(false, false);
                        } else {
                            PrivateVaultActivity.this.requestOriginalDelete(arrayList);
                        }
                    }
                });
            }
        });
    }

    private boolean copyOne(Uri uri, int i) {
        ContentResolver contentResolver = getContentResolver();
        String type;
        try {
            type = contentResolver.getType(uri);
        } catch (Exception e) {
            type = null;
        }
        File vaultDir = VaultStore.vaultDir(getFilesDir());
        if (!VaultLogic.isImageMime(type) || vaultDir == null) {
            return false;
        }
        String name = VaultLogic.uniqueFileName(System.currentTimeMillis(), i, type);
        File tmpFile = new File(vaultDir, name + ".tmp");
        File destFile = new File(vaultDir, name);
        InputStream in = null;
        OutputStream out = null;
        try {
            in = contentResolver.openInputStream(uri);
            if (in == null) {
                return false;
            }
            out = new FileOutputStream(tmpFile);
            byte[] buffer = new byte[65536];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                total += read;
            }
            out.flush();
            closeQuietly(out);
            out = null;
            closeQuietly(in);
            in = null;
            if (total > 0 && isDecodableImage(tmpFile)) {
                if (!tmpFile.renameTo(destFile)) {
                    tmpFile.delete();
                    return false;
                }
                VaultStore.appendIndex(getFilesDir(), name, type, total, System.currentTimeMillis());
                return true;
            }
            tmpFile.delete();
            return false;
        } catch (Exception e) {
            tmpFile.delete();
            destFile.delete();
            return false;
        } finally {
            closeQuietly(out);
            closeQuietly(in);
        }
    }

    private boolean isDecodableImage(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        return options.outWidth > 0 && options.outHeight > 0;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private Uri toMediaStoreUri(Uri uri) {
        String documentId;
        if (uri == null) {
            return null;
        }
        if (VaultLogic.isMediaStoreImageUri(uri.toString())) {
            return uri;
        }
        try {
            if (DocumentsContract.isDocumentUri(this, uri) && "com.android.providers.media.documents".equals(uri.getAuthority()) && (documentId = DocumentsContract.getDocumentId(uri)) != null && documentId.startsWith("image:")) {
                return Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, String.valueOf(Long.parseLong(documentId.substring("image:".length()))));
            }
        } catch (Exception e) {
        }
        return uri;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void requestOriginalDelete(List<Uri> list) {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                PendingIntent pendingIntentCreateDeleteRequest = MediaStore.createDeleteRequest(getContentResolver(), list);
                this.expectingSystemUi = true;
                startIntentSenderForResult(pendingIntentCreateDeleteRequest.getIntentSender(), REQ_DELETE_CONSENT, null, 0, 0, 0);
                return;
            } catch (Exception e) {
                this.pendingNotDeletable += list.size();
                finishImport(false, false);
                return;
            }
        }
        if (Build.VERSION.SDK_INT == 29) {
            this.pendingDeleteQueue.clear();
            this.pendingDeleteQueue.addAll(list);
            requestNextRecoverableDelete();
            return;
        }
        Iterator<Uri> it = list.iterator();
        int i = 0;
        while (it.hasNext()) {
            try {
                if (getContentResolver().delete(it.next(), null, null) > 0) {
                    i++;
                }
            } catch (Exception e2) {
            }
        }
        this.pendingNotDeletable += list.size() - i;
        finishImport(i > 0, i > 0);
    }

    private void requestNextRecoverableDelete() {
        while (!this.pendingDeleteQueue.isEmpty()) {
            try {
                if (getContentResolver().delete(this.pendingDeleteQueue.remove(0), null, null) <= 0) {
                    this.pendingNotDeletable++;
                }
            } catch (RecoverableSecurityException e) {
                try {
                    this.expectingSystemUi = true;
                    startIntentSenderForResult(e.getUserAction().getActionIntent().getIntentSender(), REQ_DELETE_CONSENT, null, 0, 0, 0);
                    return;
                } catch (IntentSender.SendIntentException e2) {
                    this.expectingSystemUi = false;
                    this.pendingNotDeletable++;
                }
            } catch (Exception e3) {
                this.pendingNotDeletable++;
            }
        }
        finishImport(true, true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void finishImport(boolean z, boolean z2) {
        String strImportSummary = VaultLogic.importSummary(this.pendingCopied, this.pendingFailed, z2, z, this.pendingNotDeletable);
        this.pendingCopied = 0;
        this.pendingFailed = 0;
        this.pendingNotDeletable = 0;
        reloadImages();
        showStatus(strImportSummary);
        Toast.makeText(this, strImportSummary, 1).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void reloadImages() {
        long now = System.currentTimeMillis();
        this.images.clear();
        this.images.addAll(VaultStore.loadActive(getFilesDir(), now));
        boolean empty = this.images.isEmpty();
        this.emptyText.setVisibility(empty ? 0 : 8);
        this.emptyCard.setVisibility(empty ? 0 : 8);
        this.grid.setVisibility(empty ? 8 : 0);
        updateSummary(now);
        if (this.grid.getAdapter() != null) {
            ((BaseAdapter) this.grid.getAdapter()).notifyDataSetChanged();
        }
    }

    private void updateSummary(long now) {
        if (this.summaryCount == null) {
            return;
        }
        int count = this.images.size();
        long totalBytes = 0;
        long earliest = Long.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            VaultStore.Entry entry = this.images.get(i);
            totalBytes += entry.size;
            if (entry.savedAt < earliest) {
                earliest = entry.savedAt;
            }
        }
        this.summaryCount.setText(count + (count == 1 ? " صورة" : " صور"));
        if (count == 0) {
            this.summarySize.setText("—");
            this.summaryExpiry.setText("—");
            this.summarySub.setText("تبقى هنا أسبوعًا واحدًا ثم تنحذف نهائيًا");
            return;
        }
        this.summarySize.setText(formatSize(totalBytes));
        String expiry = VaultLogic.remainingLabel(earliest, now);
        this.summaryExpiry.setText(TextUtils.isEmpty(expiry) ? "—" : expiry);
        this.summarySub.setText("تبقى هنا أسبوعًا واحدًا ثم تنحذف نهائيًا");
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " بايت";
        }
        if (bytes < 1048576) {
            return (bytes / 1024) + " ك.ب";
        }
        return String.format(Locale.US, "%.1f", bytes / 1048576.0) + " م.ب";
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void downloadToGallery(final VaultStore.Entry entry) {
        if (this.downloading) {
            showStatus("جارٍ التحميل للمعرض، انتظر شوي");
            return;
        }
        this.downloading = true;
        showStatus("جارٍ تحميل الصورة للمعرض…");
        this.ioExecutor.execute(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.11
            @Override // java.lang.Runnable
            public void run() {
                final boolean zExportToGallery = PrivateVaultActivity.this.exportToGallery(entry);
                PrivateVaultActivity.this.uiHandler.post(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.11.1
                    @Override // java.lang.Runnable
                    public void run() {
                        String strExportFailureMessage;
                        PrivateVaultActivity.this.downloading = false;
                        if (!zExportToGallery) {
                            strExportFailureMessage = PrivateVaultActivity.this.exportFailureMessage();
                        } else {
                            strExportFailureMessage = "انحمّلت الصورة للمعرض، ونسختها هنا تبقى حتى ينتهي أسبوعها";
                        }
                        PrivateVaultActivity.this.showStatus(strExportFailureMessage);
                        Toast.makeText(PrivateVaultActivity.this, strExportFailureMessage, 1).show();
                    }
                });
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void downloadAllToGallery() {
        if (this.downloading) {
            showStatus("جارٍ التحميل للمعرض، انتظر شوي");
            return;
        }
        reloadImages();
        if (this.images.isEmpty()) {
            showStatus("ما فيه صور في واجهة المطور لتحميلها");
            return;
        }
        final List<VaultStore.Entry> arrayList = new ArrayList<VaultStore.Entry>(this.images);
        this.downloading = true;
        showStatus("جارٍ تحميل كل الصور للمعرض…");
        this.ioExecutor.execute(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.12
            @Override // java.lang.Runnable
            public void run() {
                int i = 0;
                int i2 = 0;
                for (VaultStore.Entry entry : arrayList) {
                    if (!VaultLogic.isExpired(entry.savedAt, System.currentTimeMillis())) {
                        if (PrivateVaultActivity.this.exportToGallery(entry)) {
                            i++;
                        } else {
                            i2++;
                        }
                    } else {
                        i2++;
                    }
                }
                final int downloadedCount = i;
                final int failedDownloadCount = i2;
                PrivateVaultActivity.this.uiHandler.post(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.12.1
                    @Override // java.lang.Runnable
                    public void run() {
                        String str;
                        PrivateVaultActivity.this.downloading = false;
                        PrivateVaultActivity.this.reloadImages();
                        StringBuilder sbAppend = new StringBuilder().append("انحمّلت ").append(downloadedCount).append(downloadedCount == 1 ? " صورة" : " صور").append(" للمعرض");
                        if (failedDownloadCount > 0) {
                            str = "، وفشلت " + failedDownloadCount + (failedDownloadCount != 1 ? " صور" : " صورة");
                        } else {
                            str = "";
                        }
                        String string = sbAppend.append(str).append("، ونسخ الواجهة تبقى حتى ينتهي أسبوعها").toString();
                        PrivateVaultActivity.this.showStatus(string);
                        Toast.makeText(PrivateVaultActivity.this, string, 1).show();
                    }
                });
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    private String exportFailureMessage() {
        if (Build.VERSION.SDK_INT < 29) {
            return "ما قدرت أحمّل الصورة للمعرض: إصدار أندرويد هذا يحتاج إذن تخزين لا يطلبه التطبيق";
        }
        return "ما قدرت أحمّل الصورة للمعرض، حاول مرة ثانية";
    }

    private boolean exportToGallery(VaultStore.Entry entry) {
        if (entry == null || !entry.file.exists()
                || VaultLogic.isExpired(entry.savedAt, System.currentTimeMillis())
                || Build.VERSION.SDK_INT < 29) {
            return false;
        }
        String mime = VaultLogic.isImageMime(entry.mime) ? entry.mime : VaultStore.mimeForName(entry.file.getName());
        String extension = VaultLogic.extensionForMime(mime);
        String name = "rasid_" + System.currentTimeMillis() + "_"
                + entry.file.getName().replaceAll("[^A-Za-z0-9_.-]", "_");
        if (!name.toLowerCase(Locale.US).endsWith("." + extension)) {
            name = name + "." + extension;
        }
        ContentValues values = new ContentValues();
        values.put("_display_name", name);
        values.put("mime_type", mime);
        values.put("relative_path", Environment.DIRECTORY_PICTURES + "/راصد الإعلانات");
        values.put("is_pending", Integer.valueOf(1));
        ContentResolver resolver = getContentResolver();
        Uri uri = null;
        FileInputStream in = null;
        OutputStream out = null;
        try {
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                return false;
            }
            in = new FileInputStream(entry.file);
            out = resolver.openOutputStream(uri);
            if (out == null) {
                throw new IOException("no output");
            }
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
            closeQuietly(out);
            out = null;
            closeQuietly(in);
            in = null;
            ContentValues done = new ContentValues();
            done.put("is_pending", Integer.valueOf(0));
            resolver.update(uri, done, null, null);
            return true;
        } catch (Exception e) {
            if (uri != null) {
                try {
                    resolver.delete(uri, null, null);
                } catch (Exception ignored) {
                }
            }
            return false;
        } finally {
            closeQuietly(out);
            closeQuietly(in);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private Bitmap decodeSampled(File file, int i) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            int i2 = 1;
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (options.outWidth > 0 && options.outHeight > 0) {
                while (true) {
                    int i3 = i2 * 2;
                    if (options.outWidth / i3 < i && options.outHeight / i3 < i) {
                        break;
                    }
                    i2 = i3;
                }
                BitmapFactory.Options options2 = new BitmapFactory.Options();
                options2.inSampleSize = i2;
                Bitmap bitmapDecodeFile = BitmapFactory.decodeFile(file.getAbsolutePath(), options2);
                if (bitmapDecodeFile == null) {
                    return null;
                }
                int iExifRotation = exifRotation(file);
                if (iExifRotation == 0) {
                    return bitmapDecodeFile;
                }
                Matrix matrix = new Matrix();
                matrix.postRotate(iExifRotation);
                Bitmap bitmapCreateBitmap = Bitmap.createBitmap(bitmapDecodeFile, 0, 0, bitmapDecodeFile.getWidth(), bitmapDecodeFile.getHeight(), matrix, true);
                if (bitmapCreateBitmap != bitmapDecodeFile) {
                    bitmapDecodeFile.recycle();
                }
                return bitmapCreateBitmap;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private int exifRotation(File file) {
        try {
            int attributeInt = new ExifInterface(file.getAbsolutePath()).getAttributeInt("Orientation", 1);
            if (attributeInt == 6) {
                return 90;
            }
            if (attributeInt == 3) {
                return 180;
            }
            return attributeInt == 8 ? 270 : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private final class ThumbAdapter extends BaseAdapter {
        private ThumbAdapter() {
        }

        @Override // android.widget.Adapter
        public int getCount() {
            return PrivateVaultActivity.this.images.size();
        }

        @Override // android.widget.Adapter
        public Object getItem(int i) {
            return PrivateVaultActivity.this.images.get(i);
        }

        @Override // android.widget.Adapter
        public long getItemId(int i) {
            return i;
        }

        @Override // android.widget.Adapter
        public View getView(int i, View view, ViewGroup viewGroup) {
            FrameLayout frameLayout;
            final ImageView imageView;
            TextView textViewBadgeView;
            if (view instanceof FrameLayout) {
                frameLayout = (FrameLayout) view;
                imageView = (ImageView) frameLayout.getChildAt(0);
                textViewBadgeView = (TextView) frameLayout.getChildAt(1);
            } else {
                frameLayout = new FrameLayout(PrivateVaultActivity.this);
                int iM2dp = PrivateVaultActivity.this.dp(104);
                frameLayout.setLayoutParams(new AbsListView.LayoutParams(iM2dp, iM2dp));
                frameLayout.setBackground(PrivateVaultActivity.this.rounded(PrivateVaultActivity.this.palette.card, 12, PrivateVaultActivity.this.palette.stroke));
                frameLayout.setClipToOutline(true);
                frameLayout.setPadding(PrivateVaultActivity.this.dp(1), PrivateVaultActivity.this.dp(1), PrivateVaultActivity.this.dp(1), PrivateVaultActivity.this.dp(1));
                imageView = new ImageView(PrivateVaultActivity.this);
                imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                imageView.setBackgroundColor(PrivateVaultActivity.this.palette.field);
                frameLayout.addView(imageView, new FrameLayout.LayoutParams(-1, -1));
                textViewBadgeView = PrivateVaultActivity.this.badgeView();
                FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(-2, -2);
                layoutParams.gravity = 8388659;
                layoutParams.setMargins(PrivateVaultActivity.this.dp(5), PrivateVaultActivity.this.dp(5), PrivateVaultActivity.this.dp(5), PrivateVaultActivity.this.dp(5));
                frameLayout.addView(textViewBadgeView, layoutParams);
            }
            final VaultStore.Entry entry = (VaultStore.Entry) PrivateVaultActivity.this.images.get(i);
            final File file = entry.file;
            String remaining = VaultLogic.remainingLabel(entry.savedAt, System.currentTimeMillis());
            textViewBadgeView.setText(remaining);
            textViewBadgeView.setVisibility(TextUtils.isEmpty(remaining) ? 8 : 0);
            imageView.setTag(file.getAbsolutePath());
            imageView.setContentDescription("صورة محفوظة");
            Bitmap bitmap = (Bitmap) PrivateVaultActivity.this.thumbCache.get(file.getAbsolutePath());
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
            } else {
                imageView.setImageBitmap(null);
                PrivateVaultActivity.this.ioExecutor.execute(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.ThumbAdapter.1
                    @Override // java.lang.Runnable
                    public void run() {
                        final Bitmap bitmapDecodeSampled = PrivateVaultActivity.this.decodeSampled(file, 256);
                        if (bitmapDecodeSampled == null) {
                            return;
                        }
                        PrivateVaultActivity.this.uiHandler.post(new Runnable() { // from class: com.ali.rasidalerts.PrivateVaultActivity.ThumbAdapter.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                PrivateVaultActivity.this.thumbCache.put(file.getAbsolutePath(), bitmapDecodeSampled);
                                if (file.getAbsolutePath().equals(imageView.getTag())) {
                                    imageView.setImageBitmap(bitmapDecodeSampled);
                                }
                            }
                        });
                    }
                });
            }
            View.OnClickListener onClickListener = new View.OnClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.ThumbAdapter.2
                @Override // android.view.View.OnClickListener
                public void onClick(View view2) {
                    if (VaultLogic.isExpired(entry.savedAt, System.currentTimeMillis())) {
                        PrivateVaultActivity.this.reloadImages();
                    } else {
                        PrivateVaultActivity.this.openFull(entry);
                    }
                }
            };
            imageView.setOnClickListener(onClickListener);
            frameLayout.setOnClickListener(onClickListener);
            View.OnLongClickListener onLongClickListener = new View.OnLongClickListener() { // from class: com.ali.rasidalerts.PrivateVaultActivity.ThumbAdapter.3
                @Override // android.view.View.OnLongClickListener
                public boolean onLongClick(View view2) {
                    PrivateVaultActivity.this.fullEntry = entry;
                    PrivateVaultActivity.this.confirmDeleteFull();
                    return true;
                }
            };
            imageView.setOnLongClickListener(onLongClickListener);
            frameLayout.setOnLongClickListener(onLongClickListener);
            return frameLayout;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    private TextView badgeView() {
        TextView textView = new TextView(this);
        textView.setTextSize(10.0f);
        textView.setTextColor(this.palette.cyan);
        textView.setTypeface(Typeface.DEFAULT_BOLD);
        textView.setPadding(dp(6), dp(2), dp(6), dp(2));
        GradientDrawable gradientDrawable = new GradientDrawable();
        int field = this.palette.field;
        gradientDrawable.setColor(Color.argb(225, Color.red(field), Color.green(field), Color.blue(field)));
        gradientDrawable.setStroke(dp(1), this.palette.stroke);
        gradientDrawable.setCornerRadius(dp(8));
        textView.setBackground(gradientDrawable);
        textView.setLayoutDirection(1);
        return textView;
    }

    private GradientDrawable rounded(int color, int radiusDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) {
            drawable.setStroke(dp(1), strokeColor);
        }
        return drawable;
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setLayoutDirection(1);
        layout.setBackground(rounded(this.palette.card, UiTheme.RADIUS_CARD, this.palette.stroke));
        layout.setPadding(dp(16), dp(14), dp(16), dp(14));
        return layout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    private void showStatus(String str) {
        this.statusText.setText(str);
        this.statusText.setVisibility(0);
    }

    private TextView text(String str, int i, int i2, boolean z) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextSize(i);
        textView.setTextColor(i2);
        if (z) {
            textView.setTypeface(Typeface.DEFAULT_BOLD);
        }
        textView.setLayoutDirection(1);
        return textView;
    }

    private Button button(String str, int i, int i2) {
        Button button = new Button(this);
        button.setText(str);
        button.setTextSize(15.0f);
        button.setTextColor(i2);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(46));
        button.setMinimumHeight(dp(46));
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(UiTheme.RADIUS_BUTTON));
        if (i == this.palette.accent2) {
            gradientDrawable.setStroke(dp(1), this.palette.stroke);
        }
        button.setBackground(gradientDrawable);
        button.setPadding(dp(14), dp(11), dp(14), dp(11));
        return button;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* renamed from: dp */
    private int dp(int i) {
        return Math.round(i * getResources().getDisplayMetrics().density);
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (IOException e) {
        }
    }
}
