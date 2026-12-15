package app.hisn.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Which of the forest's days each Forest range shows (design/unlure-forest-ux-2026-12-13). The
 * hill, the big number and the calendar all read their days from here, so they always agree.
 *
 * Today's tree is drawn but never counted: a day counts once it has ended, as the days in a row,
 * the prizes and the calendar's "N of M days clean" do. A perfect week therefore reads 6, with
 * today's tree growing beside them.
 *
 * Week is the 7 dates ending today (the window the kept-out count and the week page use), so it
 * never empties on a Monday. Month is a calendar month up to today; All is every finished day.
 */
public final class ForestRange {
    private ForestRange() {}

    public static final int WEEK = 0;
    public static final int MONTH = 1;
    public static final int ALL = 2;

    /** The hill holds at most this many finished trees, the newest of the range; today's stands in front. */
    public static final int HILL_MAX = 30;

    /** A range that is not open (Month and All without Unlimited) falls back to Week. */
    public static int clamp(int range, boolean longHistoryOpen) {
        if (range < WEEK || range > ALL) return WEEK;
        return range > WEEK && !longHistoryOpen ? WEEK : range;
    }

    /**
     * The first and last day the range covers (epoch days, both included; the last may be today).
     * {@code monthOf} is any day in the month to show; it only matters for Month.
     */
    public static long[] span(TreeRuns.Forest forest, int range, long monthOf) {
        switch (range) {
            case MONTH: {
                LocalDate m = LocalDate.ofEpochDay(monthOf).withDayOfMonth(1);
                long first = m.toEpochDay();
                long last = Math.min(m.plusMonths(1).minusDays(1).toEpochDay(), forest.today);
                return new long[] {first, last};
            }
            case ALL: {
                long first = forest.trees.isEmpty() ? forest.today : forest.trees.get(0).day;
                return new long[] {first, forest.today};
            }
            default:
                return new long[] {forest.today - 6, forest.today};
        }
    }

    /** The range's finished days, oldest first. Today is never among them. */
    public static List<TreeRuns.Tree> days(TreeRuns.Forest forest, int range, long monthOf) {
        long[] span = span(forest, range, monthOf);
        List<TreeRuns.Tree> out = new ArrayList<>();
        for (TreeRuns.Tree t : forest.trees) if (t.day >= span[0] && t.day <= span[1] && t.day < forest.today) out.add(t);
        return Collections.unmodifiableList(out);
    }

    /** Clean days among them: the big number. */
    public static int clean(List<TreeRuns.Tree> days) {
        int n = 0;
        for (TreeRuns.Tree t : days) if (!t.dry) n++;
        return n;
    }

    /** True when today's growing tree belongs to the range (Week and All always; Month only for today's month). */
    public static boolean hasToday(TreeRuns.Forest forest, int range, long monthOf) {
        long[] span = span(forest, range, monthOf);
        return forest.today >= span[0] && forest.today <= span[1];
    }

    /** The finished trees the hill shows: the newest {@link #HILL_MAX} of the range. */
    public static List<TreeRuns.Tree> hill(List<TreeRuns.Tree> days) {
        return days.size() <= HILL_MAX ? days : days.subList(days.size() - HILL_MAX, days.size());
    }

    /** One month of the forest, for All's bars: its first day, its clean days and its finished days. */
    public static final class Month {
        public final long first;
        public final int clean;
        public final int finished;

        Month(long first, int clean, int finished) { this.first = first; this.clean = clean; this.finished = finished; }
    }

    /** Every month that has a finished day, oldest first. */
    public static List<Month> months(TreeRuns.Forest forest) {
        List<Month> out = new ArrayList<>();
        long first = -1; int clean = 0, finished = 0;
        for (TreeRuns.Tree t : forest.trees) {
            if (t.day >= forest.today) continue;
            long m = LocalDate.ofEpochDay(t.day).withDayOfMonth(1).toEpochDay();
            if (m != first) {
                if (first >= 0) out.add(new Month(first, clean, finished));
                first = m; clean = 0; finished = 0;
            }
            finished++;
            if (!t.dry) clean++;
        }
        if (first >= 0) out.add(new Month(first, clean, finished));
        return Collections.unmodifiableList(out);
    }
}
