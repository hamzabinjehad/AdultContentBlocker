package app.hisn.core;

/**
 * When Today offers to plan the hard hours ahead. The hours themselves come from the person's own
 * pauses ({@link PauseHours#peakStart}); this only decides the moment: shortly before they start,
 * and for the first part of them, once a day, and never when there are too few pauses to know.
 */
public final class HardHour {
    private HardHour() {}

    /** The card appears this many minutes before the hard hours start. */
    public static final int LEAD_MINUTES = 30;
    /** And stays this long into them, for someone who opens the phone a little late. */
    public static final int LATE_MINUTES = 60;

    private static final int DAY = 24 * 60;

    /** Minutes from {@code minuteNow} until the hard hours start; negative when they already started (up to {@link #LATE_MINUTES}). */
    public static int minutesTo(int peakHour, int minuteNow) {
        int to = ((peakHour * 60 - minuteNow) % DAY + DAY) % DAY;
        return to > DAY - LATE_MINUTES ? to - DAY : to;
    }

    /**
     * @param peakHour first hour of the hard hours, or -1 when they are not known
     * @param minuteNow minute of the local day, 0 to 1439
     * @param answeredToday the person already planned, or said "not tonight", today
     */
    public static boolean offer(int peakHour, int minuteNow, boolean answeredToday) {
        if (peakHour < 0 || peakHour > 23 || answeredToday) return false;
        int to = minutesTo(peakHour, minuteNow);
        return to <= LEAD_MINUTES && to > -LATE_MINUTES;
    }

    /** Minutes of closed feeds that cover the hard hours from now, never more than {@code maxMinutes}. */
    public static int coverMinutes(int peakHour, int minuteNow, int maxMinutes) {
        int to = minutesTo(peakHour, minuteNow);
        int cover = to + PauseHours.PEAK_SPAN * 60;
        return Math.max(10, Math.min(maxMinutes, cover));
    }
}
