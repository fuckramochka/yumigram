package org.telegram.messenger.yumigram;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.TextUtils;
import android.util.Base64;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Stores API credentials encrypted with a key held by Android Keystore. */
public final class YumiSecretStore {
    private static final String TAG = "YumiSecretStore";
    private static final String PREFS = "yumi_secrets";
    private static final String AI_KEY = "gemini_api_key";
    private static final String ALIAS = "yumigram_gemini_api_key_v1";

    private YumiSecretStore() {}

    /** Migrates an API key from pre-encryption preferences during app startup. */
    public static void migrateLegacyAiApiKey() {
        getAiApiKey();
    }

    private static SharedPreferences encryptedPrefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized String getAiApiKey() {
        if (ApplicationLoader.applicationContext == null) return "";
        SharedPreferences secure = encryptedPrefs();
        String encrypted = secure.getString(AI_KEY, "");
        if (!TextUtils.isEmpty(encrypted)) {
            String value;
            try {
                value = decrypt(encrypted);
            } catch (Exception error) {
                FileLog.e(TAG + ": Unable to decrypt Gemini API key", error);
                return "";
            }
            // A previous migration may have committed the encrypted value
            // but failed while clearing the legacy plaintext preference.
            // Retry cleanup on every secure read instead of leaving that
            // plaintext copy behind indefinitely.
            try { clearLegacyKey(); } catch (RuntimeException error) { FileLog.e(TAG + ": Unable to clear legacy Gemini API key", error); }
            return value;
        }

        SharedPreferences legacy = ApplicationLoader.applicationContext
                .getSharedPreferences("yumigram_config", Context.MODE_PRIVATE);
        String plainText = legacy.getString(YumiConfig.KEY_AI_API_KEY, "");
        if (TextUtils.isEmpty(plainText)) return "";
        // Keep the legacy value until its encrypted replacement is durable.
        if (setAiApiKey(plainText)) return plainText;
        // Never expose a credential from the legacy plaintext preference when
        // Android Keystore cannot persist the encrypted replacement. The
        // original remains available for a later migration retry.
        FileLog.e(TAG + ": Unable to migrate Gemini API key into Android Keystore");
        return "";
    }

    private static boolean clearLegacyKey() {
        if (ApplicationLoader.applicationContext == null) return false;
        return ApplicationLoader.applicationContext
                .getSharedPreferences("yumigram_config", Context.MODE_PRIVATE)
                .edit().remove(YumiConfig.KEY_AI_API_KEY).commit();
    }

    public static synchronized boolean setAiApiKey(String value) {
        if (ApplicationLoader.applicationContext == null) return false;
        String clean = value == null ? "" : value.trim();
        SharedPreferences secure = encryptedPrefs();
        SharedPreferences legacy = ApplicationLoader.applicationContext
                .getSharedPreferences("yumigram_config", Context.MODE_PRIVATE);
        if (clean.isEmpty()) {
            boolean secureCleared = secure.edit().remove(AI_KEY).commit();
            boolean legacyCleared = legacy.edit().remove(YumiConfig.KEY_AI_API_KEY).commit();
            return secureCleared && legacyCleared;
        }
        try {
            if (!secure.edit().putString(AI_KEY, encrypt(clean)).commit()) return false;
            return legacy.edit().remove(YumiConfig.KEY_AI_API_KEY).commit();
        } catch (Exception error) {
            FileLog.e(TAG + ": Unable to encrypt Gemini API key", error);
            return false;
        }
    }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private static String encrypt(String value) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] iv = cipher.getIV();
        byte[] ciphertext = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        byte[] packed = new byte[1 + iv.length + ciphertext.length];
        packed[0] = (byte) iv.length;
        System.arraycopy(iv, 0, packed, 1, iv.length);
        System.arraycopy(ciphertext, 0, packed, 1 + iv.length, ciphertext.length);
        return Base64.encodeToString(packed, Base64.NO_WRAP);
    }

    private static String decrypt(String encoded) throws Exception {
        byte[] packed = Base64.decode(encoded, Base64.NO_WRAP);
        int ivLength = packed.length > 0 ? packed[0] & 0xff : 0;
        if (ivLength < 12 || packed.length <= 1 + ivLength) throw new IllegalArgumentException("Invalid encrypted key");
        byte[] iv = new byte[ivLength];
        byte[] ciphertext = new byte[packed.length - 1 - ivLength];
        System.arraycopy(packed, 1, iv, 0, ivLength);
        System.arraycopy(packed, 1 + ivLength, ciphertext, 0, ciphertext.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }
}
