package app.hisn.core;

/**
 * What makes the plant under the glass grow. It used to be minutes given back from feeds only,
 * against fixed amounts, so someone who scrolled an hour a day grew four times slower than someone
 * who scrolled four, and nobody grew at all before a "before" was known. Growth is now "water",
 * counted in minutes, from three sources that the phone really records:
 *
 * <ul>
 *   <li>time given back from feeds, weighed against the person's own usual day;</li>
 *   <li>each finished day on which the glass did not break;</li>
 *   <li>each time the person walked away from a feed or took a breath, a few a day.</li>
 * </ul>
 *
 * Water is never taken away. When the jar's plant has stood as a tree for a while it is planted in
 * the wood and a new seed goes under the glass, so the jar never runs out of somewhere to go.
 */
public final class GlassGrowth {
    private GlassGrowth() {}

    private static final long MIN = 60_000L;
    private static final long HOUR = 60 * MIN;

    /** Water needed to reach each stage: seed, sprout, two leaves, young plant, bud, flower, tree. */
    private static final long[] STAGE_AT = {0L, 5 * MIN, 15 * MIN, HOUR, 3 * HOUR, 8 * HOUR, 24 * HOUR};

    /** The usual day the fixed amounts were drawn for. Lighter days are weighed up to it. */
    public static final long REFERENCE_DAY_MS = 3 * HOUR;
    /** A very light day is not weighed up without limit: at most this many times. */
    public static final int MAX_WEIGHT = 6;

    /** Water for one finished day on which the glass did not break. */
    public static final long CLEAN_DAY_MS = 15 * MIN;
    /** Water for one act: walking away from a feed, or a breathing pause. */
    public static final long ACT_MS = 5 * MIN;
    /** Acts that give water in one day. More are welcome; they just do not add water. */
    public static final int ACTS_A_DAY = 3;

    /** How long the tree stands under the glass before it is planted out: a quarter more than it took. */
    public static final long JAR_MS = STAGE_AT[6] + STAGE_AT[6] / 4;

    public static int stages() { return STAGE_AT.length; }

    public static long stageAt(int stage) {
        return STAGE_AT[Math.max(0, Math.min(STAGE_AT.length - 1, stage))];
    }

    /**
     * Time given back, weighed against the person's own usual day: halving one hour counts as much
     * as halving three. A heavier day than the reference is never weighed down, and an unknown
     * "before" counts minute for minute.
     */
    public static long timeWater(long givenBackMs, long beforeDailyMs) {
        if (givenBackMs <= 0) return 0L;
        if (beforeDailyMs <= 0 || beforeDailyMs >= REFERENCE_DAY_MS) return givenBackMs;
        double weight = Math.min(MAX_WEIGHT, (double) REFERENCE_DAY_MS / beforeDailyMs);
        return Math.round(givenBackMs * weight);
    }

    /** Water from one day's acts. */
    public static long actsWater(int actsThatDay) {
        return Math.max(0, Math.min(ACTS_A_DAY, actsThatDay)) * ACT_MS;
    }

    /** All water so far. It never goes below what was already reached. */
    public static long total(long timeWater, long cleanWater, long actsWater, long reachedBefore) {
        long now = Math.max(0, timeWater) + Math.max(0, cleanWater) + Math.max(0, actsWater);
        return Math.max(now, Math.max(0, reachedBefore));
    }

    /** Trees that grew under the glass and were planted in the wood. */
    public static int jarTrees(long water) {
        return water <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, water / JAR_MS);
    }

    /** The water of the plant that is under the glass now. */
    public static long inJar(long water) {
        return water <= 0 ? 0L : water % JAR_MS;
    }

    /** The stage, 0 to 6, of the plant under the glass now. */
    public static int stage(long water) {
        long jar = inJar(water);
        int stage = 0;
        for (int i = 0; i < STAGE_AT.length; i++) if (jar >= STAGE_AT[i]) stage = i;
        return stage;
    }

    /** How far the plant is from its stage to the next, 0 to 1. A tree is on its way to being planted out. */
    public static float part(long water) {
        long jar = inJar(water);
        int stage = stage(water);
        long from = STAGE_AT[stage];
        long to = stage < STAGE_AT.length - 1 ? STAGE_AT[stage + 1] : JAR_MS;
        return Math.max(0f, Math.min(1f, (float) (jar - from) / (float) (to - from)));
    }

    /** Water still needed for the next stage, or for planting out when the plant is a tree. */
    public static long toNext(long water) {
        long jar = inJar(water);
        int stage = stage(water);
        long to = stage < STAGE_AT.length - 1 ? STAGE_AT[stage + 1] : JAR_MS;
        return Math.max(0L, to - jar);
    }
}
