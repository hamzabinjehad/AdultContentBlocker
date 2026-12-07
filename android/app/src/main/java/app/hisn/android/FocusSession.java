package app.hisn.android;

import android.content.Context;
import android.content.SharedPreferences;

import app.hisn.core.FocusPlan;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * "Focus now": the person closes their feed apps (or every app but the basics, or their own list)
 * for a while, in one tap, with no schedule to set up. It never touches the saved rules, and it
 * always ends by itself: a timed session at its end, an open (∞) one at most four hours and ten
 * minutes after its last "Still here?", a locked one at its set end. Kept on this phone only.
 *
 * The guard reads it on every check, so the state is cached in memory and written through to
 * preferences, which survive a restart of the app's process. The rules behind it are FocusPlan.
 */
public final class FocusSession {
    private static final String PREFS = "focus";
    private static final String UNTIL = "until";
    private static final String APPS = "apps";
    /** The whole length of the running session, in milliseconds, so every screen draws the same ring. */
    private static final String LENGTH = "length";
    private static final String START = "start", KIND = "kind", MINUTES = "minutes", STRENGTH = "strength",
            CLOSES = "closes", WHY = "why", PULLS = "pulls", PASS_USED = "passUsed", PASS_APP = "passApp",
            PASS_UNTIL = "passUntil", BREAKS = "breaks", BREAK_START = "breakStart", BREAK_UNTIL = "breakUntil";
    private static final String LOG_PREFS = "focus-log", LOG = "log", PRESETS = "presets";
    /** The longest focus offered; a damaged stored end further away than this is ignored. */
    public static final long MAX_MILLIS = FocusPlan.LONGEST;

    private static volatile boolean loaded;
    private static volatile long until;
    private static volatile Set<String> apps = Collections.emptySet();
    private static volatile String passApp;
    private static volatile long passUntil;

    private FocusSession() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Reads the stored session once per process. */
    public static void load(Context context) {
        if (loaded) return;
        try {
            SharedPreferences p = prefs(context);
            long end = p.getLong(UNTIL, 0L);
            Set<String> stored = p.getStringSet(APPS, null);
            long now = System.currentTimeMillis();
            if (end > now && end - now <= MAX_MILLIS && stored != null) {
                until = end;
                apps = Collections.unmodifiableSet(new HashSet<>(stored));
                passApp = p.getString(PASS_APP, null);
                passUntil = p.getLong(PASS_UNTIL, 0L);
            }
        } catch (RuntimeException damaged) {
            until = 0L;
            apps = Collections.emptySet();
        }
        loaded = true;
    }

    /** Starts a plain timed session of {@code minutes} over {@code packages} (Instead, Ahead), or extends one. */
    public static boolean start(Context context, int minutes, Set<String> packages) {
        if (minutes <= 0 || packages == null || packages.isEmpty()) return false;
        long now = System.currentTimeMillis();
        long end = now + Math.min(minutes * 60_000L, MAX_MILLIS);
        // A later end for a session still running extends it ("+5 min"): its length grows by the
        // same amount. Anything else is a new session as long as it runs from now.
        long oldEnd = until(context);
        long oldLength = length(context);
        boolean extend = oldEnd > now && end >= oldEnd && oldLength > 0L;
        long length = extend ? oldLength + (end - oldEnd) : end - now;
        SharedPreferences.Editor edit = prefs(context).edit();
        if (!extend) {
            edit.clear().putLong(START, now).putString(KIND, FocusPlan.Kind.MINUTES.name()).putInt(MINUTES, minutes)
                    .putString(STRENGTH, FocusPlan.Strength.GENTLE.name()).putString(CLOSES, FocusPlan.Closes.FEEDS.name());
            passApp = null; passUntil = 0L;
        }
        edit.putLong(UNTIL, end).putLong(LENGTH, length).putStringSet(APPS, new HashSet<>(packages)).apply();
        apps = Collections.unmodifiableSet(new HashSet<>(packages));
        until = end;
        loaded = true;
        showNotice(context);
        return true;
    }

    /** Starts a Focus from the Focus screen with every choice made; false when there is nothing to close. */
    public static boolean startPlan(Context context, FocusPlan.Kind kind, int minutes, FocusPlan.Strength strength,
                                    FocusPlan.Closes closes, String why, Set<String> packages) {
        if (packages == null || packages.isEmpty()) return false;
        long now = System.currentTimeMillis();
        long length = FocusPlan.firstLength(kind, minutes, strength);
        long end = now + length;
        prefs(context).edit().clear()
                .putLong(START, now).putLong(UNTIL, end).putLong(LENGTH, length)
                .putString(KIND, kind.name()).putInt(MINUTES, FocusPlan.clampMinutes(minutes))
                .putString(STRENGTH, strength.name()).putString(CLOSES, closes.name())
                .putString(WHY, FocusPlan.clean(why)).putStringSet(APPS, new HashSet<>(packages)).apply();
        apps = Collections.unmodifiableSet(new HashSet<>(packages));
        until = end;
        passApp = null; passUntil = 0L;
        loaded = true;
        showNotice(context);
        return true;
    }

    private static void moveEnd(Context context, long end) {
        long start = start(context);
        prefs(context).edit().putLong(UNTIL, end).putLong(LENGTH, Math.max(0L, end - start)).apply();
        until = end;
        showNotice(context);
    }

    /** "Still here? Yes": an open session keeps going four more hours. */
    public static void stillHere(Context context) {
        if (!active(context)) return;
        moveEnd(context, Math.min(FocusPlan.stillHere(until, System.currentTimeMillis()), System.currentTimeMillis() + MAX_MILLIS));
    }

    /** "+5 m" on a timed session. */
    public static void addFive(Context context) {
        if (!active(context)) return;
        moveEnd(context, FocusPlan.addFive(start(context), until));
    }

    /** A five-minute break in an open session: the feeds stay closed, the clock pauses. */
    public static void takeBreak(Context context) {
        if (!active(context) || onBreak(context)) return;
        long now = System.currentTimeMillis();
        prefs(context).edit().putLong(BREAK_START, now).putLong(BREAK_UNTIL, now + FocusPlan.BREAK).apply();
    }

    public static void endBreak(Context context) {
        SharedPreferences p = prefs(context);
        long now = System.currentTimeMillis(), started = p.getLong(BREAK_START, 0L), ends = p.getLong(BREAK_UNTIL, 0L);
        if (started <= 0L) return;
        long taken = Math.max(0L, Math.min(now, ends) - started);
        p.edit().putLong(BREAKS, p.getLong(BREAKS, 0L) + taken).remove(BREAK_START).remove(BREAK_UNTIL).apply();
    }

    /** Milliseconds left of the break the person took; 0 when none. Ends a finished break. */
    public static long breakLeft(Context context) {
        if (!active(context)) return 0L;
        long ends = prefs(context).getLong(BREAK_UNTIL, 0L), now = System.currentTimeMillis();
        if (ends <= 0L) return 0L;
        if (ends <= now) { endBreak(context); return 0L; }
        return ends - now;
    }

    public static boolean onBreak(Context context) { return breakLeft(context) > 0L; }

    /** Minutes actually focused so far. */
    public static long focused(Context context) {
        if (!active(context)) return 0L;
        SharedPreferences p = prefs(context);
        breakLeft(context);
        return FocusPlan.focused(kind(context), start(context), System.currentTimeMillis(), p.getLong(BREAKS, 0L),
                p.getLong(BREAK_UNTIL, 0L), p.getLong(BREAK_START, 0L));
    }

    /** "Back to focus" from the cover page: one more pull held. */
    public static void pullHeld(Context context) {
        if (!active(context)) return;
        SharedPreferences p = prefs(context);
        p.edit().putInt(PULLS, p.getInt(PULLS, 0) + 1).apply();
    }

    public static int pulls(Context context) { return active(context) ? prefs(context).getInt(PULLS, 0) : 0; }

    /** The one 2-minute pass: this app opens for two minutes; the session keeps counting. */
    public static boolean usePass(Context context, String app) {
        if (!active(context) || app == null) return false;
        SharedPreferences p = prefs(context);
        if (!FocusPlan.passOffered(strength(context), p.getBoolean(PASS_USED, false))) return false;
        long ends = System.currentTimeMillis() + FocusPlan.PASS;
        p.edit().putBoolean(PASS_USED, true).putString(PASS_APP, app).putLong(PASS_UNTIL, ends).apply();
        passApp = app; passUntil = ends;
        return true;
    }

    public static boolean passOffered(Context context) {
        return active(context) && FocusPlan.passOffered(strength(context), prefs(context).getBoolean(PASS_USED, false));
    }

    public static long passLeft(Context context) {
        long left = passUntil - System.currentTimeMillis();
        return active(context) && left > 0L ? left : 0L;
    }

    // ── what the running session is ──

    public static long start(Context context) {
        long s = prefs(context).getLong(START, 0L);
        return s > 0L ? s : until(context) - length(context);
    }

    public static FocusPlan.Kind kind(Context context) {
        return FocusPlan.parse(FocusPlan.Kind.class, prefs(context).getString(KIND, null), FocusPlan.Kind.MINUTES);
    }

    public static FocusPlan.Strength strength(Context context) {
        return FocusPlan.parse(FocusPlan.Strength.class, prefs(context).getString(STRENGTH, null), FocusPlan.Strength.GENTLE);
    }

    public static FocusPlan.Closes closes(Context context) {
        return FocusPlan.parse(FocusPlan.Closes.class, prefs(context).getString(CLOSES, null), FocusPlan.Closes.FEEDS);
    }

    public static int minutes(Context context) { return prefs(context).getInt(MINUTES, 25); }

    public static String why(Context context) { return active(context) ? prefs(context).getString(WHY, "") : ""; }

    // ── the log and saved Focus ──

    private static SharedPreferences logPrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(LOG_PREFS, Context.MODE_PRIVATE);
    }

    /** Ends the session (by choice when {@code early}) and keeps it in the week list. */
    public static FocusPlan.Entry finish(Context context, boolean early) {
        if (!loaded) load(context);
        long focusedMs = focusedAtEnd(context);
        String day = java.time.LocalDate.now().toString();
        FocusPlan.Entry entry = new FocusPlan.Entry(day, focusedMs, kind(context), minutes(context), strength(context),
                prefs(context).getString(WHY, ""), "", prefs(context).getInt(PULLS, 0), early);
        if (focusedMs >= 60_000L) {
            List<FocusPlan.Entry> log = log(context);
            log.add(entry);
            logPrefs(context).edit().putString(LOG, FocusPlan.encodeLog(log)).apply();
        }
        stop(context);
        return entry;
    }

    /** Focused time at the end: up to now, or up to the stored end if the session already ran out. */
    private static long focusedAtEnd(Context context) {
        SharedPreferences p = prefs(context);
        long start = p.getLong(START, 0L);
        if (start <= 0L) return 0L;
        long end = Math.min(System.currentTimeMillis(), p.getLong(UNTIL, System.currentTimeMillis()));
        return FocusPlan.focused(kind(context), start, end, p.getLong(BREAKS, 0L), p.getLong(BREAK_UNTIL, 0L), p.getLong(BREAK_START, 0L));
    }

    /** Whether a session that ran out by itself is still waiting to be written to the log. */
    public static boolean endedUnlogged(Context context) {
        SharedPreferences p = prefs(context);
        return p.getLong(START, 0L) > 0L && p.getLong(UNTIL, 0L) <= System.currentTimeMillis();
    }

    public static List<FocusPlan.Entry> log(Context context) {
        return FocusPlan.decodeLog(logPrefs(context).getString(LOG, ""));
    }

    /** Adds "What got done?" to the newest entry. */
    public static void noteLast(Context context, String note) {
        List<FocusPlan.Entry> log = log(context);
        if (log.isEmpty()) return;
        log.set(log.size() - 1, log.get(log.size() - 1).withNote(FocusPlan.clean(note)));
        logPrefs(context).edit().putString(LOG, FocusPlan.encodeLog(log)).apply();
    }

    public static List<FocusPlan.Preset> presets(Context context) {
        return FocusPlan.decodePresets(logPrefs(context).getString(PRESETS, ""));
    }

    public static void savePreset(Context context, FocusPlan.Preset preset) {
        logPrefs(context).edit().putString(PRESETS, FocusPlan.encodePresets(FocusPlan.save(presets(context), preset))).apply();
    }

    public static void removePreset(Context context, String name) {
        java.util.ArrayList<FocusPlan.Preset> kept = new java.util.ArrayList<>();
        for (FocusPlan.Preset p : presets(context)) if (!p.name.equalsIgnoreCase(name)) kept.add(p);
        logPrefs(context).edit().putString(PRESETS, FocusPlan.encodePresets(kept)).apply();
    }

    // ── the notice ──

    private static final String CHANNEL = "focus";
    private static final int NOTICE_ID = 0x0F0C;

    /**
     * A quiet ongoing notice while the focus runs: counting up from the start for ∞ and rounds,
     * down to the end for a timed or locked one (7+), and taking itself away when the focus ends
     * (8+). Tapping it opens the app. Without notification permission nothing is shown, and the
     * focus still holds.
     */
    private static void showNotice(Context context) {
        try {
            android.app.NotificationManager manager = context.getSystemService(android.app.NotificationManager.class);
            if (manager == null) return;
            long end = until, start = start(context);
            int count = apps.size();
            boolean up = FocusPlan.countsUp(kind(context), strength(context));
            Compat.createChannel(context, CHANNEL, R.string.focus_channel, android.app.NotificationManager.IMPORTANCE_LOW);
            android.content.Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
            if (launch != null) launch.putExtra("focus", true);
            android.app.PendingIntent open = launch == null ? null : android.app.PendingIntent.getActivity(context, NOTICE_ID,
                    launch, android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
            String ends = java.time.Instant.ofEpochMilli(end).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            String why = prefs(context).getString(WHY, "");
            String title = why == null || why.isEmpty() ? context.getString(R.string.focus_notice_title)
                    : context.getString(R.string.focus_notice_title) + " · " + why;
            String body = up ? context.getString(R.string.focus_running_title)
                    : context.getResources().getQuantityString(R.plurals.focus_notice_body, count, count, ends);
            android.app.Notification.Builder builder = Compat.builder(context, CHANNEL, android.app.NotificationManager.IMPORTANCE_LOW)
                    .setSmallIcon(R.drawable.ic_pause).setColor(context.getColor(R.color.accent))
                    .setContentTitle(title).setContentText(body)
                    .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(true).setWhen(up ? start : end).setUsesChronometer(true)
                    .setCategory(android.app.Notification.CATEGORY_STATUS);
            if (open != null) builder.setContentIntent(open);
            if (android.os.Build.VERSION.SDK_INT >= 24) builder.setChronometerCountDown(!up);
            if (android.os.Build.VERSION.SDK_INT >= 26) builder.setTimeoutAfter(Math.max(1000L, end - System.currentTimeMillis()));
            manager.notify(NOTICE_ID, builder.build());
        } catch (RuntimeException unavailable) {
            // No notice; the focus itself is unaffected.
        }
    }

    private static void clearNotice(Context context) {
        try {
            android.app.NotificationManager manager = context.getSystemService(android.app.NotificationManager.class);
            if (manager != null) manager.cancel(NOTICE_ID);
        } catch (RuntimeException ignored) { }
    }

    public static void stop(Context context) {
        prefs(context).edit().clear().apply();
        clearNotice(context);
        until = 0L;
        apps = Collections.emptySet();
        passApp = null; passUntil = 0L;
        loaded = true;
    }

    public static boolean active(Context context) {
        load(context);
        return until > System.currentTimeMillis();
    }

    /** When the session ends, in wall-clock milliseconds; 0 when none is running. */
    public static long until(Context context) {
        return active(context) ? until : 0L;
    }

    /** The whole length of the running session in milliseconds; 0 when none runs or it was not recorded. */
    public static long length(Context context) {
        if (!active(context)) return 0L;
        try {
            return Math.max(0L, prefs(context).getLong(LENGTH, 0L));
        } catch (RuntimeException damaged) {
            return 0L;
        }
    }

    public static Set<String> apps(Context context) {
        return active(context) ? apps : Collections.emptySet();
    }

    /** Whether a running session closes this app. Safe to call before {@link #load}: false then. */
    public static boolean blocks(String packageName) {
        long now = System.currentTimeMillis();
        if (packageName == null || until <= now || !apps.contains(packageName)) return false;
        // The one 2-minute pass keeps this app open while it lasts.
        return !(packageName.equals(passApp) && passUntil > now);
    }
}
