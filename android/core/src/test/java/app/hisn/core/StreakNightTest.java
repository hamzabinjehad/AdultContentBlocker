package app.hisn.core;

public final class StreakNightTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Streak night: " + label); }

    public static void main(String[] args) {
        // Until midnight, or the person's later day end.
        check(StreakNight.minutesLeft(10 * 60, 0) == 14 * 60, "10:00 has 14 h left");
        check(StreakNight.minutesLeft(21 * 60 + 30, 0) == 150, "21:30 has 2 h 30 m left");
        check(StreakNight.minutesLeft(23 * 60 + 59, 0) == 1, "23:59 has a minute left");
        check(StreakNight.minutesLeft(0, 0) == 1440, "midnight starts a whole day");
        check(StreakNight.minutesLeft(23 * 60, 3) == 4 * 60, "a 03:00 day end: 4 h left at 23:00");
        check(StreakNight.minutesLeft(2 * 60, 3) == 60, "02:00 is still yesterday's day for a 03:00 end");
        check(StreakNight.minutesLeft(10 * 60, 9) == StreakNight.minutesLeft(10 * 60, TreeRuns.MAX_DAY_END_HOUR), "day end is clamped");
        check(Math.abs(StreakNight.dayGone(12 * 60, 0) - .5f) < 1e-4, "half the day gone at noon");

        // The evening line: on, once, not after a late open.
        check(StreakNight.eveningDue(true, false, -1), "not opened today: sent");
        check(StreakNight.eveningDue(true, false, 20 * 60 + 59), "opened at 20:59: sent");
        check(!StreakNight.eveningDue(true, false, 21 * 60), "opened at 21:00: not sent");
        check(!StreakNight.eveningDue(true, false, 21 * 60 + 40), "opened at 21:40: not sent");
        check(!StreakNight.eveningDue(true, true, -1), "already sent today");
        check(!StreakNight.eveningDue(false, false, -1), "off");

        // The fire at night: 21:30 until the day ends.
        check(!StreakNight.nightNow(21 * 60 + 29, 0) && StreakNight.nightNow(21 * 60 + 30, 0), "starts at 21:30");
        check(StreakNight.nightNow(23 * 60 + 59, 0) && !StreakNight.nightNow(0, 0), "ends at midnight");
        check(StreakNight.nightNow(2 * 60, 3) && !StreakNight.nightNow(3 * 60, 3), "a 03:00 day end keeps it until 03:00");
        check(!StreakNight.nightNow(12 * 60, 0), "not at noon");

        // Countdown words.
        check(StreakNight.left(150, true).equals("2 h 30 m"), "2 h 30 m");
        check(StreakNight.left(120, true).equals("2 h"), "whole hours drop the minutes");
        check(StreakNight.left(14 * 60 + 12, false).equals("14 h"), "hours only on the quick look");
        check(StreakNight.left(45, false).equals("45 m") && StreakNight.left(45, true).equals("45 m"), "under an hour: minutes");
        check(StreakNight.left(0, true).equals("1 m"), "never 0 m");
        System.out.println("StreakNightTest passed");
    }
}
