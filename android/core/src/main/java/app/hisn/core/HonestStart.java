package app.hisn.core;

/**
 * The first numbers a new person reads must be ones they earned or measured. Two rules live here
 * so the screens cannot drift from them: the clean clock on day one counts from the minute the
 * plant was first seen, not from midnight; and sums about "a year of feeds" are only done on a
 * measured week that is long enough to mean something.
 */
public final class HonestStart {
    /** Below this much feed time a day, a measured week is too thin to multiply into a year. */
    public static final long MIN_MEASURED_MS = 20L * 60_000L;

    private static final long DAY_MS = 86_400_000L;

    private HonestStart() {}

    /**
     * When the clean clock starts.
     *
     * @param firstDayStartMs local midnight of the person's day 1
     * @param plantedAtMs when Today was first shown, or zero when it was never recorded
     * @param brokenAtMs when the glass last broke, or zero
     */
    public static long cleanSince(long firstDayStartMs, long plantedAtMs, long brokenAtMs) {
        long start = firstDayStartMs;
        // Only a planting recorded on day 1 itself moves the start: a value saved later (an update
        // installed on day 9) must never shorten a count that was already running.
        if (plantedAtMs > firstDayStartMs && plantedAtMs < firstDayStartMs + DAY_MS) start = plantedAtMs;
        return Math.max(start, brokenAtMs);
    }

    /** Whether a measured daily feed time is enough to do yearly sums on. */
    public static boolean usable(long measuredDailyMs) {
        return measuredDailyMs >= MIN_MEASURED_MS;
    }

    /** Whole days of a year that {@code dailyMs} a day adds up to, 0 to 365. */
    public static int daysAYear(long dailyMs) {
        if (dailyMs <= 0) return 0;
        return (int) Math.min(365L, dailyMs * 365L / DAY_MS);
    }
}
