package app.hisn.core;

import java.time.LocalDate;
import java.util.List;

public final class ForestRangeTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Forest range: " + label); }

    public static void main(String[] args) {
        // Two finished days and today growing (the emulator's forest): 2 · 2 in a row · 2 of 2.
        long sun = LocalDate.of(2026, 12, 13).toEpochDay();
        TreeRuns.Forest two = TreeRuns.read(sun - 2, sun, null, null, null, null);
        List<TreeRuns.Tree> week2 = ForestRange.days(two, ForestRange.WEEK, sun);
        check(week2.size() == 2 && ForestRange.clean(week2) == 2 && two.inARow == 2, "two finished days, both clean, today not counted");
        check(ForestRange.hasToday(two, ForestRange.WEEK, sun), "today's tree stands in the week");
        check(ForestRange.clean(ForestRange.days(two, ForestRange.ALL, sun)) == two.planted, "All counts what was planted");

        // A month and more: started 20 Nov, a dry day on 27 Nov and on 5 Dec, today 13 Dec.
        long start = LocalDate.of(2026, 11, 20).toEpochDay();
        long nov27 = LocalDate.of(2026, 11, 27).toEpochDay(), dec5 = LocalDate.of(2026, 12, 5).toEpochDay();
        TreeRuns.Forest f = TreeRuns.read(start, sun, new long[] {nov27, dec5}, null, null, null);
        // Week: the 7 dates ending today, so the 6 finished ones, 7 Dec to 12 Dec; a perfect week reads 6.
        List<TreeRuns.Tree> week = ForestRange.days(f, ForestRange.WEEK, sun);
        check(week.size() == 6 && week.get(0).day == sun - 6 && week.get(5).day == sun - 1, "the week is the 6 finished days before today");
        check(ForestRange.clean(week) == 6, "a perfect week reads 6");
        long[] span = ForestRange.span(f, ForestRange.WEEK, sun);
        check(span[0] == sun - 6 && span[1] == sun, "the week's dates end today");
        // Month: 1 Dec to 12 Dec finished, one dry.
        List<TreeRuns.Tree> dec = ForestRange.days(f, ForestRange.MONTH, sun);
        check(dec.size() == 12 && ForestRange.clean(dec) == 11, "December: 11 of 12 clean");
        check(ForestRange.hasToday(f, ForestRange.MONTH, sun), "today is in this month");
        // An earlier month: every day finished, today not in it.
        long nov = LocalDate.of(2026, 11, 5).toEpochDay();
        List<TreeRuns.Tree> novDays = ForestRange.days(f, ForestRange.MONTH, nov);
        check(novDays.size() == 11 && ForestRange.clean(novDays) == 10, "November: 10 of 11 clean");
        check(!ForestRange.hasToday(f, ForestRange.MONTH, nov), "today is not in November");
        // All: every finished day; the months for the bars.
        List<TreeRuns.Tree> all = ForestRange.days(f, ForestRange.ALL, sun);
        check(all.size() == 23 && ForestRange.clean(all) == 21 && ForestRange.clean(all) == f.planted, "All: 21 of 23");
        List<ForestRange.Month> months = ForestRange.months(f);
        check(months.size() == 2, "two months");
        check(months.get(0).first == LocalDate.of(2026, 11, 1).toEpochDay() && months.get(0).clean == 10 && months.get(0).finished == 11, "November's bar");
        check(months.get(1).clean == 11 && months.get(1).finished == 12, "December's bar");

        // A long forest: the hill shows the newest 30 only.
        TreeRuns.Forest longer = TreeRuns.read(sun - 120, sun, null, null, null, null);
        List<TreeRuns.Tree> hill = ForestRange.hill(ForestRange.days(longer, ForestRange.ALL, sun));
        check(hill.size() == ForestRange.HILL_MAX && hill.get(hill.size() - 1).day == sun - 1, "the hill keeps the newest 30");

        // Day one: nothing finished, nothing counted, today stands alone.
        TreeRuns.Forest first = TreeRuns.read(sun, sun, null, null, null, null);
        check(ForestRange.days(first, ForestRange.WEEK, sun).isEmpty() && ForestRange.months(first).isEmpty(), "day one has no finished day");

        // The 1st of a month: Month has no finished day yet (the tab shows no big 0), today's tree is in it.
        long jan1 = LocalDate.of(2027, 1, 1).toEpochDay();
        TreeRuns.Forest newYear = TreeRuns.read(start, jan1, null, null, null, null);
        check(ForestRange.days(newYear, ForestRange.MONTH, jan1).isEmpty() && ForestRange.hasToday(newYear, ForestRange.MONTH, jan1), "Month on the 1st is empty");
        check(ForestRange.days(newYear, ForestRange.WEEK, jan1).size() == 6, "Week on the 1st still has six days");

        // Locked ranges fall back to Week.
        check(ForestRange.clamp(ForestRange.MONTH, false) == ForestRange.WEEK && ForestRange.clamp(ForestRange.ALL, true) == ForestRange.ALL
                && ForestRange.clamp(7, true) == ForestRange.WEEK, "clamp");

        System.out.println("ForestRangeTest passed");
    }
}
