package app.hisn.core;

public final class StreakFireTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Streak fire: " + label); }

    public static void main(String[] args) {
        long d0 = 20_000; // any epoch day

        // The first day: no fire yet; a slip today would be a zalla.
        StreakFire.Read first = StreakFire.read(d0, d0, null);
        check(first.run == 0 && first.longest == 0 && first.total == 0, "day one has no run");
        check(first.tier() == StreakFire.NOT_LIT && first.todayState == StreakFire.TODAY_BURNING, "not lit, burning today");
        check(first.yesterday() == StreakFire.DAY_NONE && first.restHeld == 1 && first.daysToRest == 0, "nothing yesterday, a zalla is ready");

        // Clean days feed the fire.
        StreakFire.Read week = StreakFire.read(d0, d0 + 7, null);
        check(week.run == 7 && week.total == 7, "a clean week");
        check(week.tier() == StreakFire.FLAME && week.yesterday() == StreakFire.DAY_CLEAN, "day 7 is a Flame");

        // A lone slip is a zalla: only that day restarts, the run keeps its count.
        StreakFire.Read zalla = StreakFire.read(d0, d0 + 9, new long[] {d0 + 7});
        check(zalla.day(d0 + 7) == StreakFire.DAY_REST, "the lone slip is a zalla day");
        check(zalla.run == 8 && zalla.longest == 8 && zalla.total == 8, "the run goes on: 7, zalla, 8");
        check(zalla.restHeld == 0 && zalla.daysToRest == 29, "another slip within 30 days would restart the run");
        StreakFire.Read zallaMorning = StreakFire.read(d0, d0 + 8, new long[] {d0 + 7});
        check(zallaMorning.yesterday() == StreakFire.DAY_REST && zallaMorning.run == 7, "the morning after shows the zalla");
        check(StreakFire.read(d0, d0 + 3, new long[] {d0 + 3}).todayState == StreakFire.TODAY_REST, "a lone slip today restarts the day");

        // A second slip within 30 days is the habit: the run restarts at once.
        StreakFire.Read again = StreakFire.read(d0, d0 + 20, new long[] {d0 + 5, d0 + 20});
        check(again.todayState == StreakFire.TODAY_OUT && again.run == 19, "a slip today, 15 days after the last, puts the fire out");
        StreakFire.Read out = StreakFire.read(d0, d0 + 21, new long[] {d0 + 5, d0 + 20});
        check(out.day(d0 + 5) == StreakFire.DAY_REST && out.day(d0 + 20) == StreakFire.DAY_OUT, "the first slip a zalla, the second out");
        check(out.yesterday() == StreakFire.DAY_OUT && out.run == 0 && out.longest == 19 && out.total == 19, "run 0, longest and total stay");
        StreakFire.Read back = StreakFire.read(d0, d0 + 24, new long[] {d0 + 5, d0 + 20});
        check(back.run == 3 && back.comeback && back.daysToRest == 27, "three days back is a comeback, the window counts from the last slip");

        // Slips more than 30 days apart are each a zalla.
        StreakFire.Read apart = StreakFire.read(d0, d0 + 70, new long[] {d0 + 10, d0 + 41});
        check(apart.restDays() == 2 && apart.run == 68 && apart.daysToRest == 2, "two lone slips, a month apart");
        StreakFire.Read edge = StreakFire.read(d0, d0 + 70, new long[] {d0 + 10, d0 + 40});
        check(edge.day(d0 + 40) == StreakFire.DAY_OUT, "30 days after the last is still inside the window");

        // A slip the person called the habit back is never a zalla, even the first one.
        StreakFire.Read habit = StreakFire.read(d0, d0 + 12, null, new long[] {d0 + 10});
        check(habit.day(d0 + 10) == StreakFire.DAY_OUT && habit.run == 1 && habit.longest == 10, "the habit restarts the run");
        check(StreakFire.read(d0, d0 + 10, null, new long[] {d0 + 10}).todayState == StreakFire.TODAY_OUT, "the habit today restarts at once");

        // Days outside the range and repeats change nothing; a start after today is today.
        StreakFire.Read odd = StreakFire.read(d0, d0 + 2, new long[] {d0 + 9, d0 + 9});
        check(odd.run == 2 && odd.restDays() == 0 && odd.restHeld == 1, "days after today are ignored");
        check(StreakFire.read(d0 + 5, d0, null).run == 0, "a start after today is today");
        check(out.day(d0 - 1) == StreakFire.DAY_NONE && out.day(d0 + 21) == StreakFire.DAY_NONE, "no days before the start or from today");

        // The fires and the rings.
        check(StreakFire.tier(0) == StreakFire.NOT_LIT && StreakFire.tier(1) == StreakFire.SPARK, "1 is a Spark");
        check(StreakFire.tier(29) == StreakFire.FLAME && StreakFire.tier(30) == StreakFire.GOLD, "30 is Gold");
        check(StreakFire.tier(100) == StreakFire.BLUE && StreakFire.tier(200) == StreakFire.VIOLET, "100 Blue, 200 Violet");
        check(StreakFire.tier(365) == StreakFire.CROWN && StreakFire.tier(5000) == StreakFire.CROWN, "365 and on, the Crown");
        check(StreakFire.rings(364) == 0 && StreakFire.rings(365) == 1 && StreakFire.rings(1095) == 3, "a ring every year");
        check(StreakFire.nextChangeAt(23) == 30 && StreakFire.nextChangeAt(365) == 730 && StreakFire.nextChangeAt(0) == 1, "the next change");
        check(StreakFire.newFire(7) && StreakFire.newFire(730) && !StreakFire.newFire(8), "new fires and rings");

        // Celebrations: many early, then every 100 and every year, without end.
        for (int day : new int[] {1, 3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 250, 300, 365, 400, 500, 730, 1000, 1095})
            check(StreakFire.celebrates(day), "day " + day + " is celebrated");
        for (int day : new int[] {0, 2, 8, 29, 31, 101, 366, 450})
            check(!StreakFire.celebrates(day), "day " + day + " is not");
        check(StreakFire.nextCelebration(23) == 30 && StreakFire.nextCelebration(365) == 400, "the next celebration");
        check(StreakFire.lastCelebration(23) == 21 && StreakFire.lastCelebration(0) == 0, "the last celebration");

        System.out.println("StreakFireTest passed");
    }
}
