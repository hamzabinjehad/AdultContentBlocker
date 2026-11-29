package app.hisn.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * Unrot's tree rule, a tree a day (design/unrot-daily-tree-2026-11-28).
 *
 * <ul>
 * <li>Every day a new seed goes under the glass. It grows with the clock: seed, sprout at 9,
 *     sapling at 11, young tree at 13, full tree at 18. When the person's day ends (midnight,
 *     or up to 4 in the morning if they choose) a clean day's tree is planted in the forest and
 *     can never be lost.</li>
 * <li>A day on which adult content got through (the person's own answer) dries only that day's
 *     tree. It goes to the forest as a dry tree, and the next day's seed is a willow, the tree of
 *     coming back. Every tree already planted stays.</li>
 * <li>A crack sealed with a breath gives that day's tree a gold band. Every 30th clean day in a
 *     row grows a great tree.</li>
 * </ul>
 *
 * Everything follows from the first day, today, the days the glass broke, the days a crack was
 * sealed and the kinds the person chose, so both phones always agree. Days are epoch days of the
 * person's own day ({@link #dayOf}).
 */
public final class TreeRuns {
    private TreeRuns() {}

    /** Clean days in a row that grow a great tree. */
    public static final int GREAT_RUN = 30;
    /** The hour each stage starts: seed, sprout, sapling, young tree, full tree. */
    private static final int[] STAGE_HOUR = {0, 9, 11, 13, 18};
    public static final int LAST_STAGE = STAGE_HOUR.length - 1;
    /** The latest a person's day may end: 4 in the morning. */
    public static final int MAX_DAY_END_HOUR = 4;
    /** The kinds the rule gives in turn when the person chose none; a willow follows a dry day. */
    private static final String[] KINDS = {"oak", "pine", "olive"};
    /** Every seed kind, in the order the seed box shows them, and the time given back that opens each (minutes). */
    private static final String[] SEED_KINDS = {"oak", "pine", "olive", "cherry", "maple", "lemon"};
    private static final long[] SEED_MINUTES = {0, 0, 0, 180, 360, 720};
    public static final String WILLOW = "willow";
    /** Trees planted for each forest level: a grove, a wood, a forest, an old forest. */
    private static final int[] LEVEL_AT = {10, 30, 100, 365};
    /** A full day: this share of the person's own usual feed time, taken back. */
    private static final int TARGET_SHARE = 4;
    private static final long TARGET_FLOOR_MIN = 10;
    /** With no known "before", half an hour taken back is a full day. */
    private static final long TARGET_UNKNOWN_MIN = 30;
    /** Each act (walking away, a breath) adds this much of a full day, up to {@link #ACTS_A_DAY}. */
    private static final double ACT_PART = 0.1;
    public static final int ACTS_A_DAY = 3;
    /** A clock set years back must not make the loop endless. */
    private static final long MAX_DAYS = 20_000;

    /** One finished day's tree. */
    public static final class Tree {
        /** Its day. */
        public final long day;
        /** True when adult content got through that day. */
        public final boolean dry;
        /** "oak", "pine", ... or "willow" for the day after a dry one. */
        public final String kind;
        /** A crack was sealed with gold that day. */
        public final boolean sealed;
        /** The 30th (60th, ...) clean day in a row. */
        public final boolean great;

        Tree(long day, boolean dry, String kind, boolean sealed, boolean great) {
            this.day = day; this.dry = dry; this.kind = kind; this.sealed = sealed; this.great = great;
        }
    }

    /** The forest and today's tree under the glass. */
    public static final class Forest {
        /** Every finished day's tree, oldest first (the first day up to yesterday). */
        public final List<Tree> trees;
        public final long today;
        public final String todayKind;
        /** Adult content got through today: today's tree has dried. */
        public final boolean todayDry;
        public final boolean todaySealed;
        /** Clean days in a row, ending yesterday. */
        public final int inARow;
        /** Clean trees planted (finished days). Never goes down. */
        public final int planted;
        public final int dryTrees;
        public final int sealedTrees;
        public final int greatTrees;

        Forest(List<Tree> trees, long today, String todayKind, boolean todayDry, boolean todaySealed, int inARow) {
            this.trees = Collections.unmodifiableList(trees);
            this.today = today; this.todayKind = todayKind; this.todayDry = todayDry;
            this.todaySealed = todaySealed; this.inARow = inARow;
            int clean = 0, dry = 0, sealed = 0, great = 0;
            for (Tree tree : trees) {
                if (tree.dry) dry++; else clean++;
                if (tree.sealed && !tree.dry) sealed++;
                if (tree.great) great++;
            }
            this.planted = clean; this.dryTrees = dry; this.sealedTrees = sealed; this.greatTrees = great;
        }

        /** Yesterday's tree, or null on the first day: the one planted (or dried) last night. */
        public Tree yesterday() {
            if (trees.isEmpty()) return null;
            Tree last = trees.get(trees.size() - 1);
            return last.day == today - 1 ? last : null;
        }

        /** Today's tree is the 30th clean day in a row, if it stays clean. */
        public boolean todayGreat() { return !todayDry && (inARow + 1) % GREAT_RUN == 0; }

        /** Clean days still needed for the next great tree, today included. */
        public int daysToGreat() { return GREAT_RUN - (inARow % GREAT_RUN); }
    }

    /**
     * Reads the forest. {@code brokenDays} are the days adult content got through and
     * {@code sealedDays} the days a crack was sealed (any order, repeats allowed, days outside the
     * range ignored). {@code chosen} holds the kind the person chose for a day; a day without one
     * takes {@code todayChoice} if it is today, else the rule's kind in turn. A willow follows a
     * dry day whatever was chosen. A start after today counts as today.
     */
    public static Forest read(long startDay, long today, long[] brokenDays, long[] sealedDays,
                              Map<Long, String> chosen, String todayChoice) {
        long start = Math.min(startDay, today);
        if (today - start > MAX_DAYS) start = today - MAX_DAYS;
        HashSet<Long> broken = set(brokenDays), sealed = set(sealedDays);

        List<Tree> trees = new ArrayList<>();
        int run = 0, plantedBefore = 0;
        boolean prevDry = false;
        String todayKind = KINDS[0];
        boolean todayDry = false;
        for (long day = start; day <= today; day++) {
            boolean dry = broken.contains(day);
            String pick = chosen != null ? chosen.get(day) : null;
            if (pick == null && day == today) pick = todayChoice;
            String kind = prevDry ? WILLOW : (pick != null && seedMinutes(pick) >= 0 ? pick : KINDS[Math.floorMod(plantedBefore, KINDS.length)]);
            if (day == today) {
                todayKind = kind; todayDry = dry;
                break;
            }
            run = dry ? 0 : run + 1;
            boolean great = !dry && run % GREAT_RUN == 0;
            trees.add(new Tree(day, dry, kind, sealed.contains(day), great));
            if (!dry) plantedBefore++;
            prevDry = dry;
        }
        return new Forest(trees, today, todayKind, todayDry, sealed.contains(today), run);
    }

    private static HashSet<Long> set(long[] days) {
        HashSet<Long> set = new HashSet<>();
        if (days != null) for (long day : days) set.add(day);
        return set;
    }

    /** The person's day for a calendar day and the minute of that day: before their day ends, it is still yesterday. */
    public static long dayOf(long calendarDay, int minuteOfDay, int dayEndHour) {
        return minuteOfDay < clampEnd(dayEndHour) * 60 ? calendarDay - 1 : calendarDay;
    }

    private static int clampEnd(int hour) { return Math.max(0, Math.min(MAX_DAY_END_HOUR, hour)); }

    /** Today's stage by the clock: 0 seed, 1 sprout, 2 sapling, 3 young tree, 4 full tree. After midnight, before the day ends, the tree is full. */
    public static int stageAt(int minuteOfDay, int dayEndHour) {
        if (minuteOfDay < clampEnd(dayEndHour) * 60) return LAST_STAGE;
        int stage = 0;
        for (int i = 0; i < STAGE_HOUR.length; i++) if (minuteOfDay >= STAGE_HOUR[i] * 60) stage = i;
        return stage;
    }

    /** The hour a stage starts. */
    public static int stageHour(int stage) { return STAGE_HOUR[Math.max(0, Math.min(LAST_STAGE, stage))]; }

    /** How far today is from seed (0) to full tree (1), for the day line. */
    public static double dayPart(int minuteOfDay, int dayEndHour) {
        if (minuteOfDay < clampEnd(dayEndHour) * 60) return 1;
        return Math.max(0, Math.min(1, minuteOfDay / (STAGE_HOUR[LAST_STAGE] * 60.0)));
    }

    /** The forest level for this many planted trees: 0 none yet, 1 grove, 2 wood, 3 forest, 4 old forest. */
    public static int level(int planted) {
        int level = 0;
        for (int at : LEVEL_AT) if (planted >= at) level++;
        return level;
    }

    /** Trees needed for the next level, or 0 at the last one. */
    public static int nextLevelAt(int planted) {
        for (int at : LEVEL_AT) if (planted < at) return at;
        return 0;
    }

    /** Trees at which the current level began (0 before the first level). */
    public static int levelStartAt(int planted) {
        int start = 0;
        for (int at : LEVEL_AT) if (planted >= at) start = at;
        return start;
    }

    /** The kind the rule gives by itself: the free kinds, in turn. */
    static String kind(int plantedBefore) { return KINDS[Math.floorMod(plantedBefore, KINDS.length)]; }

    /** The seed kinds in seed-box order: three are free, three open with time given back. */
    public static String[] seedKinds() { return SEED_KINDS.clone(); }

    /** Minutes of time given back that open this seed; 0 for a free one, -1 for an unknown kind. */
    public static long seedMinutes(String kind) {
        for (int i = 0; i < SEED_KINDS.length; i++) if (SEED_KINDS[i].equals(kind)) return SEED_MINUTES[i];
        return -1;
    }

    /** Whether the person may plant this kind: time opens seeds, and they stay open. */
    public static boolean seedOpen(String kind, long givenBackMinutes) {
        long need = seedMinutes(kind);
        return need >= 0 && Math.max(0, givenBackMinutes) >= need;
    }

    /** The next seed still closed, or null when every seed is open. */
    public static String nextSeed(long givenBackMinutes) {
        for (int i = 0; i < SEED_KINDS.length; i++) if (Math.max(0, givenBackMinutes) < SEED_MINUTES[i]) return SEED_KINDS[i];
        return null;
    }

    /**
     * How full today is, 0 to 1: time taken back against the person's own usual day (a quarter
     * of it is a full day, so a light user is not left behind), plus a tenth for each act.
     */
    public static double fullness(long givenBackMinutes, long beforeMinutes, int acts) {
        double time = Math.max(0, givenBackMinutes) / (double) fullDayMinutes(beforeMinutes);
        double done = ACT_PART * Math.max(0, Math.min(ACTS_A_DAY, acts));
        return Math.max(0, Math.min(1, time + done));
    }

    /** Minutes to take back for a full day, for the same "before". */
    public static long fullDayMinutes(long beforeMinutes) {
        return beforeMinutes > 0 ? Math.max(TARGET_FLOOR_MIN, beforeMinutes / TARGET_SHARE) : TARGET_UNKNOWN_MIN;
    }
}
