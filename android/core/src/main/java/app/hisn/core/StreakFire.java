package app.hisn.core;

import java.util.HashSet;
import java.util.Set;

/**
 * The streak fire (design/unlure-streak-2026-12-07/BUILD.md): the run of clean days, drawn as a
 * fire next to the day count, like Duolingo's streak. Unlure draws it; Hisn counts its clean
 * nights with the same rule.
 *
 * <ul>
 * <li>Every clean day feeds the fire.</li>
 * <li>A slip (a day adult content got through) is told apart from the habit coming back:
 *     <ul>
 *     <li>A lone slip, with no other slip in the {@link #SLIP_WINDOW} days before it, is a zalla:
 *         only that day starts over. It is drawn ice blue and the run keeps its count.</li>
 *     <li>A slip within {@link #SLIP_WINDOW} days of another is the addiction, not a zalla: the
 *         fire goes out and the run starts again from 0.</li>
 *     </ul></li>
 * <li>The longest run and the clean days in all never go down.</li>
 * <li>A slip today shows at once what it does: the day restarts, or the run is 0.</li>
 * </ul>
 *
 * It reads the same days as {@link TreeRuns} (first day, today, broken days) and changes no tree: a
 * slip still dries that day's tree.
 */
public final class StreakFire {
    private StreakFire() {}

    /** Days after a slip in which another slip counts as the habit, not a lone zalla. */
    public static final int SLIP_WINDOW = 30;
    /** Where each fire begins: Spark, Flame, Gold, Blue, Violet, Crown. After the crown, a ring every year. */
    private static final int[] TIER_AT = {1, 7, 30, 100, 200, 365};
    public static final int YEAR = 365;
    /** The celebrated days before the open-ended ones (every 100th and every 365th day after). */
    private static final int[] CELEBRATE = {1, 3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 250, 300, 365};
    /** A clock set years back must not make the loop endless. */
    private static final long MAX_DAYS = 20_000;

    /** No fire yet (the run is 0). */
    public static final int NOT_LIT = -1;
    public static final int SPARK = 0, FLAME = 1, GOLD = 2, BLUE = 3, VIOLET = 4, CROWN = 5;

    /** What a finished day did to the fire. */
    public static final int DAY_NONE = 0, DAY_CLEAN = 1, DAY_REST = 2, DAY_OUT = 3;

    /** What today will do at midnight. */
    public static final int TODAY_BURNING = 0, TODAY_REST = 1, TODAY_OUT = 2;

    /** The fire as of today. */
    public static final class Read {
        public final long start, today;
        /** Clean days in a row, ending yesterday (rest days keep it, they do not add to it). */
        public final int run;
        public final int longest;
        /** Clean days in all. Never goes down. */
        public final int total;
        /** 1 while a slip today would be a zalla (no slip in the last SLIP_WINDOW days), else 0; and the most, 1. */
        public final int restHeld, restHold;
        /** Days until a slip would be a zalla again, or 0 while it already would. */
        public final int daysToRest;
        /** The run is coming back after the fire went out, and has not yet beaten the longest. */
        public final boolean comeback;
        /** TODAY_BURNING, TODAY_REST (a zalla today: the day restarts) or TODAY_OUT (the run restarts). */
        public final int todayState;
        private final Set<Long> rest, out;

        Read(long start, long today, int run, int longest, int total, int restHeld, int restHold, int daysToRest,
             boolean comeback, int todayState, Set<Long> rest, Set<Long> out) {
            this.start = start; this.today = today; this.run = run; this.longest = longest; this.total = total;
            this.restHeld = restHeld; this.restHold = restHold; this.daysToRest = daysToRest;
            this.comeback = comeback; this.todayState = todayState; this.rest = rest; this.out = out;
        }

        /** What a finished day did: DAY_NONE before the first day and from today on. */
        public int day(long day) {
            if (day < start || day >= today) return DAY_NONE;
            if (rest.contains(day)) return DAY_REST;
            if (out.contains(day)) return DAY_OUT;
            return DAY_CLEAN;
        }

        /** What yesterday did: the morning's moment (the day up, a rest day, the fire out). */
        public int yesterday() { return day(today - 1); }

        public int tier() { return StreakFire.tier(run); }
        public int rings() { return StreakFire.rings(run); }
        public int restDays() { return rest.size(); }
    }

    /**
     * Reads the fire. {@code brokenDays} are the days adult content got through (any order,
     * repeats allowed, days after today ignored). A start after today counts as today.
     */
    public static Read read(long startDay, long today, long[] brokenDays) {
        return read(startDay, today, brokenDays, null);
    }

    /**
     * As {@link #read(long, long, long[])}, with {@code habitDays}: slips the person said were the
     * habit back ("several days in a row"), never a zalla whatever came before.
     */
    public static Read read(long startDay, long today, long[] brokenDays, long[] habitDays) {
        long start = Math.min(startDay, today);
        if (today - start > MAX_DAYS) start = today - MAX_DAYS;
        HashSet<Long> broken = new HashSet<>(), habit = new HashSet<>();
        if (brokenDays != null) for (long day : brokenDays) if (day <= today) broken.add(day);
        if (habitDays != null) for (long day : habitDays) if (day <= today) { broken.add(day); habit.add(day); }
        HashSet<Long> rest = new HashSet<>(), out = new HashSet<>();
        int run = 0, longest = 0, total = 0;
        boolean wentOut = false;
        for (long day = start; day < today; day++) {
            if (!broken.contains(day)) {
                run++; total++;
                longest = Math.max(longest, run);
            } else if (!habit.contains(day) && zalla(broken, day)) {
                rest.add(day);
            } else {
                out.add(day);
                if (run > 0) wentOut = true;
                run = 0;
            }
        }
        int todayState = !broken.contains(today) ? TODAY_BURNING : !habit.contains(today) && zalla(broken, today) ? TODAY_REST : TODAY_OUT;
        long last = Long.MIN_VALUE;
        for (long day : broken) if (day < today) last = Math.max(last, day);
        // Once today is a slip, the next one is measured from today.
        if (broken.contains(today)) last = today;
        int toZalla = last == Long.MIN_VALUE || today - last > SLIP_WINDOW ? 0 : (int) (last + SLIP_WINDOW + 1 - today);
        boolean comeback = wentOut && run > 0 && run < longest;
        return new Read(start, today, run, longest, total, toZalla == 0 ? 1 : 0, 1, toZalla, comeback, todayState, rest, out);
    }

    /** True when the slip on {@code day} is a lone zalla: no other slip in the SLIP_WINDOW days before it. */
    public static boolean zalla(Set<Long> broken, long day) {
        for (long d = day - SLIP_WINDOW; d < day; d++) if (broken.contains(d)) return false;
        return true;
    }

    /** The fire for a run: NOT_LIT, SPARK ... CROWN. */
    public static int tier(int run) {
        int tier = NOT_LIT;
        for (int i = 0; i < TIER_AT.length; i++) if (run >= TIER_AT[i]) tier = i;
        return tier;
    }

    /** Where a fire begins. */
    public static int tierAt(int tier) { return TIER_AT[Math.max(0, Math.min(TIER_AT.length - 1, tier))]; }

    public static int tierCount() { return TIER_AT.length; }

    /** Gold rings around the crown: one for every full year. */
    public static int rings(int run) { return Math.max(0, run) / YEAR; }

    /** The run at which the next fire (or, after the crown, the next ring) comes. */
    public static int nextChangeAt(int run) {
        for (int at : TIER_AT) if (run < at) return at;
        return (Math.max(0, run) / YEAR + 1) * YEAR;
    }

    /** True when reaching this run is celebrated. */
    public static boolean celebrates(int run) {
        if (run <= 0) return false;
        for (int at : CELEBRATE) if (run == at) return true;
        return run > YEAR && (run % 100 == 0 || run % YEAR == 0);
    }

    /** The next celebrated run after this one. */
    public static int nextCelebration(int run) {
        int day = Math.max(0, run) + 1;
        while (!celebrates(day)) day++;
        return day;
    }

    /** The celebrated run before or at this one, 0 before the first. */
    public static int lastCelebration(int run) {
        for (int day = Math.max(0, run); day > 0; day--) if (celebrates(day)) return day;
        return 0;
    }

    /** True when this run starts a new fire or a new ring. */
    public static boolean newFire(int run) {
        if (run <= 0) return false;
        for (int at : TIER_AT) if (run == at) return true;
        return run % YEAR == 0;
    }
}
