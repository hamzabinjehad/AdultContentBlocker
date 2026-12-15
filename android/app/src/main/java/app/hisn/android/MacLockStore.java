package app.hisn.android;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

import app.hisn.core.MacLock;

/**
 * The secret a Mac left on this phone when it locked it over USB, and the unlock request.
 *
 * <p>Kept in app-private storage, with backup off for the whole app, so nothing on the
 * phone can read it without root. While a secret is here, every switch that would weaken
 * protection refuses. A right answer moves the store to "answered": the switches give way so
 * the release can run, and the secret is removed only once Android has let go, so a failed
 * release can be finished later instead of leaving a locked phone with no key.</p>
 */
public final class MacLockStore {
    private static final String PREFS = "mac_lock";
    private static final String SECRET = "secret";
    private static final String NAME = "name";
    private static final String SINCE = "since";
    private static final String WAIT_HOURS = "wait_hours";
    private static final String ANSWERED = "answered";
    private static final String REQUEST = "request";
    private static final String REQUEST_AT = "request_at";
    private static final String FAILURES = "failures";
    private static final String RETRY_AT = "retry_at";
    private static final String RECOVERY_AT = "recovery_at";
    /** How long an answer stays usable after the Mac's wait could have ended. */
    private static final long ANSWER_GRACE_MILLIS = 48L * 3600 * 1000;
    private static volatile Boolean cached;

    private MacLockStore() { }

    /** True while the Mac's lock holds: a secret is here and no right answer was given. */
    public static boolean paired(Context context) {
        Boolean value = cached;
        if (value == null) {
            SharedPreferences prefs = prefs(context);
            value = prefs.getString(SECRET, null) != null && !prefs.getBoolean(ANSWERED, false);
            cached = value;
        }
        return value;
    }

    /** A right answer was given but Android has not let go yet. */
    static boolean answered(Context context) {
        SharedPreferences prefs = prefs(context);
        return prefs.getString(SECRET, null) != null && prefs.getBoolean(ANSWERED, false);
    }

    static String macName(Context context) { return prefs(context).getString(NAME, ""); }

    static String fingerprint(Context context) {
        byte[] secret = MacLock.parseSecret(prefs(context).getString(SECRET, null));
        return secret == null ? "" : MacLock.fingerprint(secret);
    }

    /** Pairs once. A second pairing with another secret is refused until this lock is released. */
    static synchronized String pair(Context context, String secretHex, String name, int waitHours) {
        byte[] secret = MacLock.parseSecret(secretHex);
        if (secret == null) return "bad-secret";
        String current = prefs(context).getString(SECRET, null);
        if (current != null) return current.equals(secretHex) ? null : "already-paired";
        boolean saved = prefs(context).edit().clear()
                .putString(SECRET, secretHex)
                .putString(NAME, name == null ? "" : name.trim())
                .putLong(SINCE, System.currentTimeMillis())
                .putInt(WAIT_HOURS, Math.max(1, Math.min(waitHours, 24 * 30)))
                .commit();
        if (saved) cached = true;
        return saved ? null : "save";
    }

    /**
     * The open request code. It is replaced once the Mac's wait plus two days has passed, so an
     * answer asked for right after locking cannot be kept for later. The phone's date and time
     * are locked while the Mac holds the phone, so this clock cannot be moved.
     */
    static synchronized String request(Context context) {
        SharedPreferences prefs = prefs(context);
        String request = prefs.getString(REQUEST, null);
        long madeAt = prefs.getLong(REQUEST_AT, 0L);
        long life = prefs.getInt(WAIT_HOURS, 24) * 3600_000L + ANSWER_GRACE_MILLIS;
        long now = System.currentTimeMillis();
        if (request == null || madeAt > now || now - madeAt > life) {
            request = MacLock.newRequest(new SecureRandom());
            prefs.edit().putString(REQUEST, request).putLong(REQUEST_AT, now).commit();
        }
        return request;
    }

    /** Minutes until another try is allowed; 0 when a try is allowed now. */
    static long minutesToWait(Context context) {
        long left = prefs(context).getLong(RETRY_AT, 0L) - System.currentTimeMillis();
        return left <= 0 ? 0 : (left + 59_999) / 60_000;
    }

    /** True when {@code answer} fits the open request; the lock then gives way (see {@link #finish}). */
    static synchronized boolean tryAnswer(Context context, String answer) {
        SharedPreferences prefs = prefs(context);
        byte[] secret = MacLock.parseSecret(prefs.getString(SECRET, null));
        if (secret == null || minutesToWait(context) > 0) return false;
        String request = prefs.getString(REQUEST, null);
        if (request != null && MacLock.verify(secret, request, answer)) {
            boolean saved = prefs.edit().putBoolean(ANSWERED, true).commit();
            if (saved) cached = false;
            return saved;
        }
        int failures = prefs.getInt(FAILURES, 0) + 1;
        prefs.edit()
                .putInt(FAILURES, failures)
                .putLong(RETRY_AT, System.currentTimeMillis() + MacLock.backoffSeconds(failures) * 1000L)
                .commit();
        return false;
    }

    // Lost Mac: the recovery code starts the same wait, counted by this phone. Its date and
    // time are locked while the Mac holds it, so the wait cannot be shortened by changing them.

    static final long NO_RECOVERY = -1L;

    /** Starts the recovery wait when {@code code} fits. Returns false for a wrong code or too many tries. */
    static synchronized boolean startRecovery(Context context, String code) {
        SharedPreferences prefs = prefs(context);
        byte[] secret = MacLock.parseSecret(prefs.getString(SECRET, null));
        if (secret == null || minutesToWait(context) > 0) return false;
        if (MacLock.verifyRecovery(secret, code)) {
            if (recoveryMillisLeft(context) == NO_RECOVERY) {
                prefs.edit().putLong(RECOVERY_AT, System.currentTimeMillis()).commit();
            }
            return true;
        }
        int failures = prefs.getInt(FAILURES, 0) + 1;
        prefs.edit()
                .putInt(FAILURES, failures)
                .putLong(RETRY_AT, System.currentTimeMillis() + MacLock.backoffSeconds(failures) * 1000L)
                .commit();
        return false;
    }

    /**
     * Milliseconds until a started recovery may unlock; 0 when it may unlock now;
     * {@link #NO_RECOVERY} when none is running. A recovery not used within two days of its
     * end is dropped, so a code typed once cannot become a standing unlock.
     */
    static synchronized long recoveryMillisLeft(Context context) {
        SharedPreferences prefs = prefs(context);
        long at = prefs.getLong(RECOVERY_AT, 0L);
        if (at <= 0L) return NO_RECOVERY;
        long now = System.currentTimeMillis();
        long wait = prefs.getInt(WAIT_HOURS, 24) * 3600_000L;
        if (at > now) {
            // The clock went back: count again from now.
            prefs.edit().putLong(RECOVERY_AT, now).commit();
            return wait;
        }
        long elapsed = now - at;
        if (elapsed > wait + ANSWER_GRACE_MILLIS) {
            prefs.edit().remove(RECOVERY_AT).commit();
            return NO_RECOVERY;
        }
        return Math.max(0L, wait - elapsed);
    }

    /** When the running recovery may unlock, as wall-clock millis. */
    static long recoveryEndsAt(Context context) {
        SharedPreferences prefs = prefs(context);
        return prefs.getLong(RECOVERY_AT, 0L) + prefs.getInt(WAIT_HOURS, 24) * 3600_000L;
    }

    static synchronized void stopRecovery(Context context) {
        prefs(context).edit().remove(RECOVERY_AT).commit();
    }

    /** Once the recovery wait is over, gives way exactly as a right Mac answer does. */
    static synchronized boolean finishRecovery(Context context) {
        if (recoveryMillisLeft(context) != 0L) return false;
        boolean saved = prefs(context).edit().putBoolean(ANSWERED, true).remove(RECOVERY_AT).commit();
        if (saved) cached = false;
        return saved;
    }

    /** Forgets the Mac once Android has released the phone. */
    static synchronized void finish(Context context) {
        if (prefs(context).edit().clear().commit()) cached = false;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
