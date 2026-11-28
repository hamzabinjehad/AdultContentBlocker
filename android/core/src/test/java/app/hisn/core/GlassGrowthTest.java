package app.hisn.core;

public final class GlassGrowthTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Glass growth: " + label); }

    public static void main(String[] args) {
        long min = 60_000L, hour = 60 * min;

        // The regression: a light day grew four times slower than a heavy one.
        long heavy = GlassGrowth.timeWater(90 * min, 3 * hour);    // three hours halved
        long light = GlassGrowth.timeWater(30 * min, hour);        // one hour halved
        check(heavy == 90 * min, "the reference day counts minute for minute");
        check(light == heavy, "halving one hour waters as much as halving three");
        check(GlassGrowth.timeWater(2 * hour, 6 * hour) == 2 * hour, "a heavier day is not weighed down");
        check(GlassGrowth.timeWater(10 * min, 0) == 10 * min, "an unknown before counts minute for minute");
        check(GlassGrowth.timeWater(5 * min, 10 * min) == 30 * min, "a very light day is weighed up six times at most");
        check(GlassGrowth.timeWater(-5, hour) == 0, "nothing given back is no water");

        check(GlassGrowth.actsWater(0) == 0, "no act, no water");
        check(GlassGrowth.actsWater(1) == 5 * min, "the first act reaches the sprout");
        check(GlassGrowth.actsWater(9) == 15 * min, "three acts a day give water, more do not");
        check(GlassGrowth.actsWater(-2) == 0, "a bad count gives nothing");

        // Nothing is taken away: a lower reading keeps what was reached.
        check(GlassGrowth.total(10 * min, 15 * min, 5 * min, 0) == 30 * min, "the three sources add up");
        check(GlassGrowth.total(0, 0, 0, 40 * min) == 40 * min, "water never goes down");

        // The stages, on water.
        check(GlassGrowth.stage(0) == 0, "no water is a seed");
        check(GlassGrowth.stage(5 * min) == 1, "five minutes is a sprout");
        check(GlassGrowth.stage(59 * min) == 2, "under an hour is two leaves");
        check(GlassGrowth.stage(24 * hour) == 6, "a day of water is a tree");
        check(GlassGrowth.toNext(0) == 5 * min, "a seed needs five minutes");
        check(GlassGrowth.part(10 * min) == 0.5f, "halfway from sprout to two leaves");

        // A person who changes nothing in their feeds but stays clean and walks away still grows.
        long quietDay = GlassGrowth.CLEAN_DAY_MS + GlassGrowth.actsWater(3);
        check(quietDay == 30 * min, "a clean day with three acts is half an hour of water");
        check(GlassGrowth.stage(2 * quietDay) == 3, "two such days make a young plant");

        // The tree is planted out and a new seed starts; the count of jar trees only grows.
        long jar = GlassGrowth.JAR_MS;
        check(jar == 30 * hour, "the tree stands a quarter longer, then it is planted");
        check(GlassGrowth.stage(jar - 1) == 6 && GlassGrowth.jarTrees(jar - 1) == 0, "still the first tree just before");
        check(GlassGrowth.stage(jar) == 0 && GlassGrowth.jarTrees(jar) == 1, "then a new seed and one tree in the wood");
        check(GlassGrowth.stage(jar + 5 * min) == 1, "the second plant sprouts like the first");
        check(GlassGrowth.jarTrees(3 * jar + hour) == 3, "three trees later");
        check(GlassGrowth.toNext(26 * hour) == 4 * hour, "a tree counts down to planting");
        System.out.println("GlassGrowth tests passed (a light day grows as fast as a heavy one; clean days and acts water it; the tree is planted and a new seed starts)");
    }
}
