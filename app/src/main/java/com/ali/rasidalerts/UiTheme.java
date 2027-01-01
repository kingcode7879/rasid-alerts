package com.ali.rasidalerts;

/* loaded from: classes.dex */
public final class UiTheme {
    public static final boolean DEFAULT_DARK = false;
    public static final String KEY_DARK_MODE = "dark_mode";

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

        private Palette(int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8, int i9, int i10, int i11, int i12, int i13, int i14, int i15, int i16) {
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
        }
    }

    /* renamed from: of */
    public static Palette of(boolean z) {
        return z ? dark() : light();
    }

    public static Palette light() {
        return new Palette(argb("#F4F6F8"), argb("#FFFFFF"), argb("#EEF2F4"), argb("#0E7C66"), argb("#E2EFEA"), argb("#14804A"), argb("#B42318"), argb("#17202A"), argb("#66727E"), argb("#0B6B57"), argb("#B42318"), argb("#DCE3E8"), argb("#B9C4CC"), argb("#BFE0D6"), argb("#DCE3E8"), argb("#E4F3EA"));
    }

    public static Palette dark() {
        return new Palette(argb("#12181D"), argb("#1C242C"), argb("#242E37"), argb("#0E7C66"), argb("#173B33"), argb("#4CC38A"), argb("#C93A32"), argb("#E8EEF2"), argb("#9AA8B4"), argb("#3EC6A7"), argb("#FF8A80"), argb("#2E3A44"), argb("#7A8794"), argb("#1E5B4D"), argb("#33404B"), argb("#173B2E"));
    }

    public static int luminance(int i) {
        return (((((i >> 16) & 255) * 299) + (((i >> 8) & 255) * 587)) + ((i & 255) * 114)) / 1000;
    }

    private static int argb(String str) {
        return (int) (Long.parseLong(str.substring(1), 16) | 4278190080L);
    }
}
