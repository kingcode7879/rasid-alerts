package com.ali.rasidalerts;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/* loaded from: classes.dex */
public final class AiKeyStore {
    private static final String ALIAS = "rasid_gemini_key";
    private static final String KEY_CIPHER = "gemini_key_cipher";
    private static final String KEY_IV = "gemini_key_iv";
    private static final String PREFS = "ai_seller";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private AiKeyStore() {
    }

    public static boolean looksValid(String str) {
        if (str == null) {
            return false;
        }
        String strTrim = str.trim();
        if (strTrim.length() < 20 || strTrim.length() > 200) {
            return false;
        }
        for (int i = 0; i < strTrim.length(); i++) {
            char cCharAt = strTrim.charAt(i);
            if (cCharAt <= ' ' || cCharAt == '\"' || cCharAt == '\'') {
                return false;
            }
        }
        return true;
    }

    public static boolean hasKey(Context context) {
        SharedPreferences sharedPreferencesPrefs = prefs(context);
        return sharedPreferencesPrefs.contains(KEY_CIPHER) && sharedPreferencesPrefs.contains(KEY_IV);
    }

    public static boolean save(Context context, String str) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(1, getOrCreateKey());
            byte[] iv = cipher.getIV();
            return prefs(context).edit().putString(KEY_CIPHER, Base64.encodeToString(cipher.doFinal(str.trim().getBytes(StandardCharsets.UTF_8)), 2)).putString(KEY_IV, Base64.encodeToString(iv, 2)).commit();
        } catch (Exception e) {
            return false;
        }
    }

    public static String load(Context context) {
        try {
            SharedPreferences sharedPreferencesPrefs = prefs(context);
            String string = sharedPreferencesPrefs.getString(KEY_CIPHER, null);
            String string2 = sharedPreferencesPrefs.getString(KEY_IV, null);
            if (string != null && string2 != null) {
                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                cipher.init(2, getOrCreateKey(), new GCMParameterSpec(128, Base64.decode(string2, 2)));
                String str = new String(cipher.doFinal(Base64.decode(string, 2)), StandardCharsets.UTF_8);
                if (looksValid(str)) {
                    return str;
                }
                return null;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    public static String lastFour(Context context) {
        String strLoad = load(context);
        if (strLoad == null || strLoad.length() < 4) {
            return "";
        }
        return strLoad.substring(strLoad.length() - 4);
    }

    public static void delete(Context context) {
        prefs(context).edit().remove(KEY_CIPHER).remove(KEY_IV).commit();
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            if (keyStore.containsAlias(ALIAS)) {
                keyStore.deleteEntry(ALIAS);
            }
        } catch (Exception e) {
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, 0);
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (!keyStore.containsAlias(ALIAS)) {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
            keyGenerator.init(new KeyGenParameterSpec.Builder(ALIAS, 3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").setKeySize(256).build());
            return keyGenerator.generateKey();
        }
        return ((KeyStore.SecretKeyEntry) keyStore.getEntry(ALIAS, null)).getSecretKey();
    }
}
