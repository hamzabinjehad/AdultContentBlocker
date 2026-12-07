package app.hisn.core;

import java.util.Locale;

/**
 * The streak fire's evening (design/unlure-streak-2026-12-07/BUILD-v2.md, 5): how long until today
 * counts, the one evening line, and the hours the fire sits in the notification shade.
 *
 * <p>Today counts when the person's day ends: midnight, or up to {@link TreeRuns#MAX_DAY_END_HOUR}
 * the next morning for someone whose day ends later (the same day end as the trees).</p>
 */
public final class StreakNight {
    private StreakNight() {}

    public static final int DAY = 24 * 60;
    /** The evening line and the fire at night both start here: 21:30. */
    public static final int EVENING_MINUTE = 21 * 60 + 30;
    /** An open of the app from 21:00 on already did what the evening line asks: it is not sent. */
    public static final int OPENED_LATE_MINUTE = 21 * 60;

    /** Minutes from {@code minuteOfDay} until the person's day ends; 1 to 1440. */
    public static int minutesLeft(int minuteOfDay, int dayEndHour) {
        int minute = ((minuteOfDay % DAY) + DAY) % DAY;
        int end = Math.max(0, Math.min(TreeRuns.MAX_DAY_END_HOUR, dayEndHour)) * 60;
        int left = minute < end ? end - minute : DAY - minute + end;
        return Math.max(1, Math.min(DAY, left));
    }

    /** How much of the person's day has gone, 0 to 1. */
    public static float dayGone(int minuteOfDay, int dayEndHour) {
        return 1f - minutesLeft(minuteOfDay, dayEndHour) / (float) DAY;
    }

    /**
     * The evening line goes out: it is on, it was not sent today, and the app was not opened from
     * 21:00 on today. {@code openedMinuteToday} is the minute of today's last open, or -1 when the
     * app was not opened today.
     */
    public static boolean eveningDue(boolean on, boolean sentToday, int openedMinuteToday) {
        return on && !sentToday && openedMinuteToday < OPENED_LATE_MINUTE;
    }

    /** The fire at night shows from 21:30 until the person's day ends. */
    public static boolean nightNow(int minuteOfDay, int dayEndHour) {
        int minute = ((minuteOfDay % DAY) + DAY) % DAY;
        int end = Math.max(0, Math.min(TreeRuns.MAX_DAY_END_HOUR, dayEndHour)) * 60;
        return minute >= EVENING_MINUTE || minute < end;
    }

    /**
     * A countdown in few words: "2 h 30 m", "14 h", "45 m". With {@code minutes} false, hours only
     * once there is at least one ("14 h"), as on the quick look; under an hour it is always minutes.
     */
    public static String left(int totalMinutes, boolean minutes) {
        int all = Math.max(0, totalMinutes);
        int h = all / 60, m = all % 60;
        if (h == 0) return String.format(Locale.ROOT, "%d m", Math.max(1, m));
        if (!minutes || m == 0) return String.format(Locale.ROOT, "%d h", h);
        return String.format(Locale.ROOT, "%d h %d m", h, m);
    }
}
