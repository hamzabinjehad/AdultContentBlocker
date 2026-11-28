package app.hisn.core;

public final class HonestStartTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Honest start: " + label); }

    public static void main(String[] args) {
        long day = 86_400_000L;
        long midnight = 1_000L * day;
        long planted = midnight + 20 * 3_600_000L;          // installed at 20:00 on day 1

        // The regression: one minute after install the clock read 20 hours, counted from midnight.
        check(HonestStart.cleanSince(midnight, planted, 0) == planted, "day one counts from planting");
        check(HonestStart.cleanSince(midnight, 0, 0) == midnight, "no planting recorded keeps midnight");
        // An update that first records the planting on a later day must not shorten a running count.
        check(HonestStart.cleanSince(midnight, midnight + 9 * day, 0) == midnight, "a late record is ignored");
        check(HonestStart.cleanSince(midnight, midnight - 5, 0) == midnight, "a record before day one is ignored");
        // A broken glass after planting restarts the clock from the break.
        check(HonestStart.cleanSince(midnight, planted, planted + 3 * day) == planted + 3 * day, "a later break wins");
        check(HonestStart.cleanSince(midnight, planted, midnight + 1) == planted, "an older break does not");

        check(!HonestStart.usable(0), "no feed time is not usable");
        check(!HonestStart.usable(59_000L), "under a minute is not usable");
        check(!HonestStart.usable(19 * 60_000L), "19 minutes is not usable");
        check(HonestStart.usable(20 * 60_000L), "20 minutes is usable");

        check(HonestStart.daysAYear(0) == 0, "nothing is no days");
        check(HonestStart.daysAYear(59_000L) == 0, "under a minute a day is under a day a year");
        check(HonestStart.daysAYear(3 * 3_600_000L) == 45, "3 h a day is 45 days");
        check(HonestStart.daysAYear(48 * 3_600_000L) == 365, "never more than a year");
        System.out.println("HonestStart tests passed (day one counts from planting; thin history is not multiplied into a year)");
    }
}
