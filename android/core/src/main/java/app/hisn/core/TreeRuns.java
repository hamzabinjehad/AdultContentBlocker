package app.hisn.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Unrot's tree rule (design/unrot-concept-2026-11-28): one tree grows under the glass across
 * a run of clean days.
 *
 * <ul>
 * <li>Every clean day makes the tree one day taller: seed, sprout on day 3, sapling on day 7,
 *     young tree on day 14, full tree on day 30.</li>
 * <li>A day on which adult content got through dries the tree. It stays in the forest as a
 *     dry tree, as tall as the days it lived, and a new seed starts. The tree after a dry one
 *     is a willow.</li>
 * <li>A tree that stood 30 clean days is planted alive the next morning and can never dry.
 *     So a slip costs only the tree under the glass; clean days are never taken away.</li>
 * </ul>
 *
 * Everything follows from the first day, today, and the days the glass broke, so nothing new
 * has to be stored and both phones always agree. Days are epoch days in the person's zone.
 */
public final class TreeRuns {
    private TreeRuns() {}

    /** Clean days a tree needs to be planted alive. */
    public static final int SAFE_DAYS = 30;
    /** The first day of each stage: seed, sprout, sapling, young tree, full tree. */
    private static final int[] STAGE_FROM = {1, 3, 7, 14, 30};
    public static final int LAST_STAGE = STAGE_FROM.length - 1;
    /** The painted kinds a planted tree takes in turn; a willow follows a dry tree. */
    private static final String[] KINDS = {"oak", "pine", "olive"};
    /** Every seed kind, in the order the seed box shows them, and the time given back that opens each (minutes). */
    private static final String[] SEED_KINDS = {"oak", "pine", "olive", "cherry", "maple", "lemon"};
    private static final long[] SEED_MINUTES = {0, 0, 0, 180, 360, 720};
    public static final String WILLOW = "willow";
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

    /** A tree that left the glass: planted alive after 30 days, or dried by a slip. */
    public static final class Tree {
        /** Its first clean day. */
        public final long start;
        /** Clean days it stood: 30 for a safe tree, 1 to 29 for a dry one. */
        public final int days;
        public final boolean safe;
        /** "oak", "pine", ... or "willow" for the tree that followed a dry one. */
        public final String kind;

        Tree(long start, int days, boolean safe, String kind) {
            this.start = start; this.days = days; this.safe = safe; this.kind = kind;
        }
    }

    /** The forest and the tree under the glass, as of today. */
    public static final class Forest {
        /** Finished trees, oldest first. */
        public final List<Tree> trees;
        /** The first day of the tree under the glass (tomorrow, on a day the glass broke). */
        public final long currentStart;
        /** Its day, 1 to 30; 0 on a day the glass broke (a new seed, not yet a day old). */
        public final int currentDay;
        public final String currentKind;
        /** Every clean day so far, today included unless it broke. Never goes down. */
        public final int cleanDays;
        public final int safeTrees;
        public final int dryTrees;

        Forest(List<Tree> trees, long currentStart, int currentDay, String currentKind, int cleanDays) {
            this.trees = Collections.unmodifiableList(trees);
            this.currentStart = currentStart; this.currentDay = currentDay;
            this.currentKind = currentKind; this.cleanDays = cleanDays;
            int safe = 0;
            for (Tree tree : trees) if (tree.safe) safe++;
            this.safeTrees = safe; this.dryTrees = trees.size() - safe;
        }

        public int stage() { return TreeRuns.stage(currentDay); }
        public int daysToSafe() { return Math.max(0, SAFE_DAYS - currentDay); }
    }

    /**
     * Reads the forest. {@code brokenDays} are the days adult content got through (any order,
     * repeats allowed, days outside the range ignored). A start after today counts as today.
     */
    public static Forest read(long startDay, long today, long[] brokenDays) {
        long start = Math.min(startDay, today);
        if (today - start > MAX_DAYS) start = today - MAX_DAYS;
        java.util.HashSet<Long> broken = new java.util.HashSet<>();
        if (brokenDays != null) for (long day : brokenDays) broken.add(day);

        List<Tree> trees = new ArrayList<>();
        int planted = 0, streak = 0, clean = 0;
        long streakStart = start;
        boolean afterDry = false;
        for (long day = start; day <= today; day++) {
            if (broken.contains(day)) {
                // A tree that already stood its 30 days is safe: a slip the next morning cannot dry it.
                if (streak == SAFE_DAYS) {
                    trees.add(new Tree(streakStart, SAFE_DAYS, true, kind(planted, afterDry)));
                    if (!afterDry) planted++;
                } else if (streak > 0) {
                    trees.add(new Tree(streakStart, streak, false, kind(planted, afterDry)));
                }
                afterDry = true;
                streak = 0;
                streakStart = day + 1;
                continue;
            }
            // Yesterday was the tree's 30th day: it is planted this morning and a new seed starts.
            if (streak == SAFE_DAYS) {
                trees.add(new Tree(streakStart, SAFE_DAYS, true, kind(planted, afterDry)));
                if (!afterDry) planted++;
                afterDry = false;
                streak = 0;
                streakStart = day;
            }
            streak++;
            clean++;
        }
        return new Forest(trees, streakStart, streak, kind(planted, afterDry), clean);
    }

    /** The kind of the next tree: a willow after a dry one, else the painted kinds in turn. */
    static String kind(int plantedBefore, boolean afterDry) {
        return afterDry ? WILLOW : KINDS[Math.floorMod(plantedBefore, KINDS.length)];
    }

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

    /** 0 seed, 1 sprout, 2 sapling, 3 young tree, 4 full tree. */
    public static int stage(int day) {
        int stage = 0;
        for (int i = 0; i < STAGE_FROM.length; i++) if (day >= STAGE_FROM[i]) stage = i;
        return stage;
    }

    /** The first day of the next stage, or 0 when the tree is full. */
    public static int nextStageDay(int day) {
        int stage = stage(day);
        return stage >= LAST_STAGE ? 0 : STAGE_FROM[stage + 1];
    }

    /** How far the tree is to being safe, 0 to 1. */
    public static double part(int day) {
        return Math.max(0, Math.min(1, day / (double) SAFE_DAYS));
    }

    /**
     * How full today is, 0 to 1: time taken back against the person's own usual day (a quarter
     * of it is a full day, so a light user is not left behind), plus a tenth for each act.
     */
    public static double fullness(long givenBackMinutes, long beforeMinutes, int acts) {
        long target = beforeMinutes > 0 ? Math.max(TARGET_FLOOR_MIN, beforeMinutes / TARGET_SHARE) : TARGET_UNKNOWN_MIN;
        double time = Math.max(0, givenBackMinutes) / (double) target;
        double done = ACT_PART * Math.max(0, Math.min(ACTS_A_DAY, acts));
        return Math.max(0, Math.min(1, time + done));
    }

    /** Minutes to take back for a full day, for the same "before". */
    public static long fullDayMinutes(long beforeMinutes) {
        return beforeMinutes > 0 ? Math.max(TARGET_FLOOR_MIN, beforeMinutes / TARGET_SHARE) : TARGET_UNKNOWN_MIN;
    }
}
