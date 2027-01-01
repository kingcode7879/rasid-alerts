package com.ali.rasidalerts;

/* loaded from: classes.dex */
public final class UiTheme {
    /* الوضع الافتراضي صار داكن (تصميم Canva) */
    public static final boolean DEFAULT_DARK = true;
    public static final String KEY_DARK_MODE = "dark_mode";

    /* أنصاف الأقطار حسب دليل التصميم: بطاقات 16dp، أزرار 12dp، شرائح دائرية 24dp */
    public static final int RADIUS_CARD = 16;
    public static final int RADIUS_BUTTON = 12;
    public static final int RADIUS_PILL = 24;

    private UiTheme() {
    }

    public static final class Palette {
        public final int accent;
        public final int accent2;
        public final int accentText;

        /* renamed from: bg */
        public final int bg;
        public final int card;
        public final int danger;
        public final int error;
        public final int field;
        public final int green;
        public final int headerOnBg;
        public final int muted;
        public final int stroke;
        public final int switchThumbOff;
        public final int switchTrackOff;
        public final int switchTrackOn;
        public final int text;

        /* ألوان إضافية للتصميم الجديد (لا تغيّر الحقول السابقة) */
        public final int accentDeep;
        public final int cyan;
        public final int divider;
        public final int greenTint;
        public final int neutral;
        public final int neutralTint;
        public final int onAccent;

        private Palette(int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8, int i9, int i10, int i11, int i12, int i13, int i14, int i15, int i16,
                        int i17, int i18, int i19, int i20, int i21, int i22, int i23) {
            this.bg = i;
            this.card = i2;
            this.field = i3;
            this.accent = i4;
            this.accent2 = i5;
            this.green = i6;
            this.danger = i7;
            this.text = i8;
            this.muted = i9;
            this.accentText = i10;
            this.error = i11;
            this.stroke = i12;
            this.switchThumbOff = i13;
            this.switchTrackOn = i14;
            this.switchTrackOff = i15;
            this.headerOnBg = i16;
            this.accentDeep = i17;
            this.cyan = i18;
            this.divider = i19;
            this.greenTint = i20;
            this.neutral = i21;
            this.neutralTint = i22;
            this.onAccent = i23;
        }
    }

    /* renamed from: of */
    public static Palette of(boolean z) {
        return z ? dark() : light();
    }

    public static Palette light() {
        return new Palette(
                argb("#F4F7FB"), // bg
                argb("#FFFFFF"), // card
                argb("#EEF3F9"), // field
                argb("#0070D1"), // accent
                argb("#E1EEFB"), // accent2
                argb("#0E8A5F"), // green
                argb("#DC2626"), // danger
                argb("#0F172A"), // text
                argb("#64748B"), // muted
                argb("#005BB5"), // accentText
                argb("#B42318"), // error
                argb("#D6E0EC"), // stroke
                argb("#94A3B8"), // switchThumbOff
                argb("#9CC8F0"), // switchTrackOn
                argb("#D6E0EC"), // switchTrackOff
                argb("#D7F5E6"), // headerOnBg
                argb("#0057A8"), // accentDeep
                argb("#0A7EA4"), // cyan
                argb("#E2E8F0"), // divider
                argb("#DCFCE7"), // greenTint
                argb("#64748B"), // neutral
                argb("#EEF2F7"), // neutralTint
                argb("#FFFFFF")  // onAccent
        );
    }

    public static Palette dark() {
        return new Palette(
                argb("#070B14"), // bg
                argb("#111A2E"), // card
                argb("#0B1322"), // field
                argb("#0070D1"), // accent
                argb("#0E2A4A"), // accent2
                argb("#10B981"), // green
                argb("#DC2626"), // danger
                argb("#F1F5F9"), // text
                argb("#94A3B8"), // muted
                argb("#00D4FF"), // accentText
                argb("#FF8A80"), // error
                argb("#1E2D4A"), // stroke
                argb("#64748B"), // switchThumbOff
                argb("#1E3A5F"), // switchTrackOn
                argb("#334155"), // switchTrackOff
                argb("#0D2B25"), // headerOnBg
                argb("#0B5FC0"), // accentDeep
                argb("#00D4FF"), // cyan
                argb("#16233A"), // divider
                argb("#0D2E24"), // greenTint
                argb("#334155"), // neutral
                argb("#16233A"), // neutralTint
                argb("#FFFFFF")  // onAccent
        );
    }

    public static int luminance(int i) {
        return (((((i >> 16) & 255) * 299) + (((i >> 8) & 255) * 587)) + ((i & 255) * 114)) / 1000;
    }

    private static int argb(String str) {
        return (int) (Long.parseLong(str.substring(1), 16) | 4278190080L);
    }
}
