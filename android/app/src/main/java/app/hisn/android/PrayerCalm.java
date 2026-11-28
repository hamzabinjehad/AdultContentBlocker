package app.hisn.android;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.telecom.TelecomManager;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.TimeZone;

import app.hisn.core.PrayerPlaces;
import app.hisn.core.PrayerTimes;

/**
 * Prayer calm, from the approved prototype: at each adhān the phone goes quiet for twenty minutes,
 * and every app closes except calls. It is the person's own choice in the Islamic edition, off by
 * default, and "I prayed" or "I need the phone" ends the current window at once. It never touches
 * the saved rules.
 *
 * The guard asks {@link #blocks} on every check, so the window is worked out here from the same
 * place and method the app shows (prefs "hisn-native": prayer.city, prayer.hanafi) and cached for
 * a minute. Kept on this phone only.
 */
public final class PrayerCalm {
    static final String PREFS = "hisn-native";
    static final String KEY_ON = "praycalm";
    static final String KEY_RELEASED = "praycalm.released";
    public static final int MINUTES = 20;

    private static volatile boolean on;
    private static volatile long loadedAt;
    private static volatile long windowStart;
    private static volatile long windowEnd;
    private static volatile int windowPrayer = -1;
    private static volatile long releasedUntil;
    private static volatile Set<String> allowed;

    private PrayerCalm() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context context) {
        return prefs(context).getBoolean(KEY_ON, false);
    }

    public static void setEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_ON, value).apply();
        loadedAt = 0L;
    }

    /** The place for prayer times changed: work the window out again on the next check. */
    public static void placeChanged() {
        loadedAt = 0L;
    }

    /** Ends the window that is running now: "I prayed", or "I need the phone for something urgent". */
    public static void release(Context context) {
        refresh(context, System.currentTimeMillis());
        long until = windowEnd;
        prefs(context).edit().putLong(KEY_RELEASED, until).apply();
        releasedUntil = until;
    }

    /** Which of the five is being prayed now (0 Fajr ... 4 ʿIshāʾ), or -1 outside a calm window. */
    public static int currentPrayer(Context context) {
        long now = System.currentTimeMillis();
        refresh(context, now);
        return inWindow(now) ? windowPrayer : -1;
    }

    /** Minutes left in the current window, at least 1 while it runs. */
    public static int minutesLeft(Context context) {
        long now = System.currentTimeMillis();
        refresh(context, now);
        return inWindow(now) ? (int) Math.max(1, (windowEnd - now + 59_999L) / 60_000L) : 0;
    }

    /** Whether the guard should close {@code packageName} now. Calls, this app and the system stay open. */
    public static boolean blocks(Context context, String packageName) {
        if (packageName == null) return false;
        long now = System.currentTimeMillis();
        refresh(context, now);
        if (!inWindow(now)) return false;
        return !allowed(context).contains(packageName);
    }

    /**
     * The guard's quick filter, which has no context: the last refreshed window and allow list.
     * {@link #blocks} refreshes them on every inspection, so this is at most a minute old.
     */
    public static boolean blocksCached(String packageName) {
        Set<String> list = allowed;
        long now = System.currentTimeMillis();
        return packageName != null && list != null && inWindow(now) && !list.contains(packageName);
    }

    /** Warms the window and allow list, so {@link #blocksCached} can answer from the first event. */
    public static void load(Context context) {
        long now = System.currentTimeMillis();
        refresh(context, now);
        if (on) allowed(context);
    }

    private static boolean inWindow(long now) {
        return on && windowPrayer >= 0 && now >= windowStart && now < windowEnd && now >= releasedUntil;
    }

    private static void refresh(Context context, long now) {
        if (now - loadedAt < 60_000L && now < windowEnd) return;
        SharedPreferences p = prefs(context);
        on = p.getBoolean(KEY_ON, false);
        releasedUntil = p.getLong(KEY_RELEASED, 0L);
        windowPrayer = -1;
        windowStart = 0L;
        windowEnd = 0L;
        if (on) {
            try {
                PrayerPlaces.Place place = PrayerPlaces.resolve(p.getString("prayer.city", null),
                        p.getString("prayer.here.lat", null), p.getString("prayer.here.lon", null), TimeZone.getDefault().getID());
                ZoneId zone = ZoneId.of(place.zone);
                LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
                // Yesterday too, so a window that began just before midnight is still found.
                for (LocalDate date : new LocalDate[] {today.minusDays(1), today}) {
                    int offset = zone.getRules().getOffset(date.atTime(12, 0)).getTotalSeconds() / 60;
                    PrayerTimes.Asr asr = p.getBoolean("prayer.hanafi", false) ? PrayerTimes.Asr.HANAFI : PrayerTimes.Asr.STANDARD;
                    int[] five = PrayerTimes.compute(date.getYear(), date.getMonthValue(), date.getDayOfMonth(),
                            place.latitude, place.longitude, offset, place.method, asr).five();
                    for (int i = 0; i < five.length; i++) {
                        long start = ZonedDateTime.of(date.atStartOfDay(), zone).plusMinutes(five[i]).toInstant().toEpochMilli();
                        long end = start + MINUTES * 60_000L;
                        if (now >= start && now < end) { windowPrayer = i; windowStart = start; windowEnd = end; }
                    }
                }
            } catch (RuntimeException unreadable) {
                // An unknown place or a damaged setting must not close every app: no window then.
                windowPrayer = -1;
            }
        }
        loadedAt = now;
    }

    /** Calls, this app, the launcher, settings and the system UI are never closed. */
    private static Set<String> allowed(Context context) {
        Set<String> cached = allowed;
        if (cached != null) return cached;
        Set<String> set = new HashSet<>();
        set.add(context.getPackageName());
        for (String always : new String[] {"com.android.systemui", "com.android.settings", "com.android.phone",
                "com.android.server.telecom", "com.google.android.dialer", "com.android.dialer",
                "com.samsung.android.dialer", "com.android.emergency", "com.google.android.apps.safetyhub",
                "com.android.incallui", "com.google.android.inputmethod.latin"}) set.add(always);
        try {
            TelecomManager telecom = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
            if (telecom != null && telecom.getDefaultDialerPackage() != null) set.add(telecom.getDefaultDialerPackage());
        } catch (RuntimeException ignored) {
            // No telephony on this device: the dialer list above stands.
        }
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (ResolveInfo info : context.getPackageManager().queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)) {
                if (info.activityInfo != null) set.add(info.activityInfo.packageName);
            }
        } catch (RuntimeException ignored) {
            // The launcher stays reachable through the system UI regardless.
        }
        allowed = set;
        return set;
    }
}
