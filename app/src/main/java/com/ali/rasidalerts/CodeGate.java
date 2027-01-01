package com.ali.rasidalerts;

/* loaded from: classes.dex */
final class CodeGate {
    static final int MAX_CODE_LENGTH = 32;

    private CodeGate() {
    }

    static boolean isValid(String str) {
        if (str == null) {
            return false;
        }
        return "ali01".equals(str.trim());
    }
}
