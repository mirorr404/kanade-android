package io.github.mirorr404.kanade;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.HashMap;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Config persisted AES-GCM encrypted with an Android Keystore key. */
final class Store {
    private static final String ALIAS = "kanade-config";
    private final SharedPreferences prefs;

    Store(Context ctx) { prefs = ctx.getSharedPreferences("config", Context.MODE_PRIVATE); }

    Map<String, String> load() {
        Map<String, String> out = new HashMap<>();
        String blob = prefs.getString("blob", null);
        if (blob == null) return out;
        try {
            byte[] raw = Base64.decode(blob, Base64.NO_WRAP);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, raw, 0, 12));
            String text = new String(c.doFinal(raw, 12, raw.length - 12), StandardCharsets.UTF_8);
            for (String line : text.split("\n")) {
                int i = line.indexOf('=');
                if (i > 0) out.put(line.substring(0, i),
                        new String(Base64.decode(line.substring(i + 1), Base64.NO_WRAP), StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) { }
        return out;
    }

    void save(Map<String, String> values) {
        try {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : values.entrySet())
                sb.append(e.getKey()).append('=')
                  .append(Base64.encodeToString(e.getValue().getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP))
                  .append('\n');
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = c.getIV();
            byte[] ct = c.doFinal(sb.toString().getBytes(StandardCharsets.UTF_8));
            byte[] raw = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, raw, 0, iv.length);
            System.arraycopy(ct, 0, raw, iv.length, ct.length);
            prefs.edit().putString("blob", Base64.encodeToString(raw, Base64.NO_WRAP)).apply();
        } catch (Exception ignored) { }
    }

    private SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            g.generateKey();
        }
        return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
    }
}
