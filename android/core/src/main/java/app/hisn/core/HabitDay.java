package app.hisn.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Hisn's daily loop as plain rules (design/hisn-premium-habits-2026-11-27): a day is sealed once
 * its three tasks are done, the week runs Saturday to Friday, gifts wait at fixed nights on the
 * path, and the Friday harvest reads a hardest window only when the person's own data supports it.
 * Nothing here takes anything back: a slip never removes a seal or a gift.
 */
public final class HabitDay {
    private HabitDay() { }

    /** The nights a gift waits on the path, in order. */
    public static final int[] GIFT_NIGHTS = {1, 3, 7, 12, 14, 21, 30, 40, 90};

    /** How a day looks on the week strip and the 14-day grid. */
    public enum Mark { SEALED, BACK, SOME, NONE }

    /**
     * [sealed]: all three tasks were done that day. [tasks]: how many of the three are done.
     * [slipped]: the person said they slipped that day. A slip with the day still sealed, or
     * returned to with at least one task, is "slipped, then came back".
     */
    public static Mark mark(boolean sealed, int tasks, boolean slipped) {
        if (slipped && (sealed || tasks > 0)) return Mark.BACK;
        if (sealed) return Mark.SEALED;
        if (tasks > 0) return Mark.SOME;
        return Mark.NONE;
    }

    /** The Saturday that starts the week holding [epochDay] (1970-01-01, day 0, was a Thursday). */
    public static long weekStart(long epochDay) {
        // Day 2 (1970-01-03) was a Saturday.
        long sinceSaturday = Math.floorMod(epochDay - 2, 7L);
        return epochDay - sinceSaturday;
    }

    /** True when [epochDay] is a Friday, the last day of the week and the harvest day. */
    public static boolean isFriday(long epochDay) {
        return Math.floorMod(epochDay - 1, 7L) == 0;
    }

    /** The Saturday of the last whole week before the one holding [epochDay]; on a Friday, that week itself. */
    public static long lastFinishedWeek(long epochDay) {
        long start = weekStart(epochDay);
        return isFriday(epochDay) ? start : start - 7;
    }

    /** The gift night due now: the lowest one reached and not yet opened, or -1. */
    public static int dueGift(int nights, Set<Integer> opened) {
        for (int g : GIFT_NIGHTS) {
            if (g > nights) break;
            if (opened == null || !opened.contains(g)) return g;
        }
        return -1;
    }

    /** The next gift night still ahead, or -1 past the last one. */
    public static int nextGift(int nights) {
        for (int g : GIFT_NIGHTS) if (g > nights) return g;
        return -1;
    }

    /** How many gifts are on the shelf: reached and opened. */
    public static int onShelf(int nights, Set<Integer> opened) {
        int n = 0;
        for (int g : GIFT_NIGHTS) if (g <= nights && opened != null && opened.contains(g)) n++;
        return n;
    }

    public static boolean isGiftNight(int night) {
        for (int g : GIFT_NIGHTS) if (g == night) return true;
        return false;
    }

    /** Window width, in hours, for the hardest-hours line. */
    public static final int HARD_SPAN = 3;
    /** Fewer timestamped moments than this say nothing about an hour. */
    public static final int HARD_MIN = 3;

    /**
     * The start hour of the three-hour window holding most of the week's moments, or -1 when there
     * are fewer than {@link #HARD_MIN}, or when no window holds at least two and at least half of them.
     * A tie goes to the earliest window.
     */
    public static int hardestStart(int[] hourCounts) {
        if (hourCounts == null || hourCounts.length != 24) return -1;
        int total = 0;
        for (int c : hourCounts) total += Math.max(0, c);
        if (total < HARD_MIN) return -1;
        int best = -1, bestSum = 0;
        for (int start = 0; start < 24; start++) {
            int sum = 0;
            for (int k = 0; k < HARD_SPAN; k++) sum += Math.max(0, hourCounts[(start + k) % 24]);
            if (sum > bestSum) { bestSum = sum; best = start; }
        }
        return bestSum >= 2 && bestSum * 2 >= total ? best : -1;
    }

    /** How many of the moments fall in the window starting at [start]. */
    public static int inWindow(int[] hourCounts, int start) {
        if (hourCounts == null || hourCounts.length != 24 || start < 0) return 0;
        int sum = 0;
        for (int k = 0; k < HARD_SPAN; k++) sum += Math.max(0, hourCounts[(start + k) % 24]);
        return sum;
    }

    /**
     * Up to [max] distinct, non-blank suggestions, taking each source in the order given: the
     * person's own words first, the fixed ones last.
     */
    @SafeVarargs
    public static List<String> suggestions(int max, List<String>... sources) {
        Set<String> seen = new LinkedHashSet<>();
        for (List<String> source : sources) {
            if (source == null) continue;
            for (String s : source) {
                if (seen.size() >= max) break;
                if (s == null) continue;
                String t = s.trim();
                if (!t.isEmpty()) seen.add(t);
            }
        }
        return new ArrayList<>(seen);
    }
}
