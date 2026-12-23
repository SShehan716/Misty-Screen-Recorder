package com.ss.Misty_Screen_Recoder_lite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Base64;

import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Arrays;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Stores and verifies the vault PIN as a salted PBKDF2 hash.
 * The raw PIN is never persisted.
 */
public final class PinManager {
    private static final String PREFS_NAME = "vault_pin_prefs";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_HASH = "pin_hash";
    private static final int ITERATIONS = 12000;
    private static final int KEY_LENGTH_BITS = 256;

    private static final String KEY_FAILS = "pin_fails";
    private static final String KEY_LOCK_UNTIL = "pin_lock_until_elapsed";
    private static final int FREE_ATTEMPTS = 5;
    private static final long FIRST_LOCK_MS = 30_000;
    private static final long MAX_LOCK_MS = 60 * 60_000;

    private PinManager() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isPinSet(Context context) {
        return prefs(context).contains(KEY_HASH);
    }

    public static void setPin(Context context, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] hash = hash(pin, salt);
        prefs(context).edit()
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .apply();
    }

    /** Wait after the given number of wrong PINs in a row: none for 4, then 30 s, doubling up to 1 h. */
    static long lockDurationMs(int fails) {
        if (fails < FREE_ATTEMPTS) return 0;
        int doublings = Math.min(fails - FREE_ATTEMPTS, 10);
        return Math.min(FIRST_LOCK_MS << doublings, MAX_LOCK_MS);
    }

    /**
     * Milliseconds until another PIN may be tried; 0 if now. Uses time since
     * boot, so changing the clock doesn't help; after a reboot the full wait
     * starts again.
     */
    public static long lockRemainingMs(Context context) {
        SharedPreferences p = prefs(context);
        long duration = lockDurationMs(p.getInt(KEY_FAILS, 0));
        long until = p.getLong(KEY_LOCK_UNTIL, 0);
        if (duration == 0 || until == 0) return 0;
        long now = SystemClock.elapsedRealtime();
        if (until - now > duration) {
            p.edit().putLong(KEY_LOCK_UNTIL, now + duration).commit();
            return duration;
        }
        return Math.max(0, until - now);
    }

    /** Always false while locked out. */
    public static boolean verifyPin(Context context, String pin) {
        if (lockRemainingMs(context) > 0) return false;
        boolean ok = matches(context, pin);
        SharedPreferences p = prefs(context);
        if (ok) {
            p.edit().remove(KEY_FAILS).remove(KEY_LOCK_UNTIL).apply();
        } else {
            int fails = p.getInt(KEY_FAILS, 0) + 1;
            // commit: killing the app must not undo the count
            p.edit().putInt(KEY_FAILS, fails)
                    .putLong(KEY_LOCK_UNTIL, SystemClock.elapsedRealtime() + lockDurationMs(fails))
                    .commit();
        }
        return ok;
    }

    private static boolean matches(Context context, String pin) {
        SharedPreferences p = prefs(context);
        String saltB64 = p.getString(KEY_SALT, null);
        String hashB64 = p.getString(KEY_HASH, null);
        if (saltB64 == null || hashB64 == null) return false;
        byte[] salt = Base64.decode(saltB64, Base64.NO_WRAP);
        byte[] expected = Base64.decode(hashB64, Base64.NO_WRAP);
        byte[] actual = hash(pin, salt);
        return constantTimeEquals(expected, actual);
    }

    private static byte[] hash(String pin, byte[] salt) {
        try {
            KeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 unavailable", e);
        }
    }

    private static boolean constantTimeEquals(byte[] a, byte[] b) {
        if (a.length != b.length) return false;
        int result = 0;
        for (int i = 0; i < a.length; i++) {
            result |= a[i] ^ b[i];
        }
        return result == 0;
    }
}
