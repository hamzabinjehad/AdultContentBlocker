package app.hisn.core;

public final class TreeRunsTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Tree runs: " + label); }

    public static void main(String[] args) {
        long d0 = 20_000; // any epoch day

        // The first day: a seed, day 1, nothing in the forest.
        TreeRuns.Forest first = TreeRuns.read(d0, d0, null);
        check(first.currentDay == 1 && first.trees.isEmpty() && first.cleanDays == 1, "day one is day 1 of the first tree");
        check(first.stage() == 0 && first.currentKind.equals("oak"), "it is an oak seed");
        check(first.daysToSafe() == 29, "29 more days until it is safe");

        // The stages follow the days.
        check(TreeRuns.stage(2) == 0 && TreeRuns.stage(3) == 1, "sprout on day 3");
        check(TreeRuns.stage(7) == 2 && TreeRuns.stage(13) == 2, "sapling from day 7");
        check(TreeRuns.stage(14) == 3 && TreeRuns.stage(29) == 3, "young tree from day 14");
        check(TreeRuns.stage(30) == 4, "full tree on day 30");
        check(TreeRuns.nextStageDay(12) == 14 && TreeRuns.nextStageDay(30) == 0, "the next stage is named, none after full");

        // Day 30 is still under the glass; the next morning it is planted alive.
        TreeRuns.Forest day30 = TreeRuns.read(d0, d0 + 29, null);
        check(day30.currentDay == 30 && day30.trees.isEmpty(), "day 30 stands under the glass");
        TreeRuns.Forest day31 = TreeRuns.read(d0, d0 + 30, null);
        check(day31.trees.size() == 1 && day31.trees.get(0).safe && day31.trees.get(0).days == 30, "then it is planted alive");
        check(day31.currentDay == 1 && day31.currentKind.equals("pine"), "and a new seed of the next kind starts");
        check(day31.cleanDays == 31, "clean days keep counting");

        // A slip on day 12: the tree dries at 11 days, a willow starts tomorrow.
        long slip = d0 + 11;
        TreeRuns.Forest slipDay = TreeRuns.read(d0, slip, new long[] {slip});
        check(slipDay.currentDay == 0 && slipDay.currentKind.equals(TreeRuns.WILLOW), "on the day it broke a willow seed waits");
        check(slipDay.trees.size() == 1 && !slipDay.trees.get(0).safe && slipDay.trees.get(0).days == 11, "the dry tree keeps its 11 days");
        check(slipDay.cleanDays == 11, "the 11 clean days are never taken away");
        TreeRuns.Forest after = TreeRuns.read(d0, slip + 1, new long[] {slip});
        check(after.currentDay == 1 && after.currentStart == slip + 1, "the next morning is day 1 of the willow");
        check(after.cleanDays == 12 && after.dryTrees == 1 && after.safeTrees == 0, "one dry tree, twelve clean days");

        // A safe tree is never touched by a later slip.
        long late = d0 + 40;
        TreeRuns.Forest safe = TreeRuns.read(d0, late + 1, new long[] {late});
        check(safe.safeTrees == 1 && safe.dryTrees == 1, "the planted tree stays, the 10-day tree dries");
        check(safe.trees.get(0).safe && safe.trees.get(1).days == 10, "in order: the safe oak, then the dry one");
        check(safe.trees.get(1).kind.equals("pine"), "the dry tree was the pine");

        // A willow that reaches 30 days is planted as a willow, and the kinds carry on after it.
        TreeRuns.Forest willow = TreeRuns.read(d0, slip + 31, new long[] {slip});
        check(willow.trees.size() == 2 && willow.trees.get(1).safe && willow.trees.get(1).kind.equals(TreeRuns.WILLOW), "the willow is planted alive");
        check(willow.currentKind.equals("oak") && willow.currentDay == 1, "the seed after it is the oak that never stood");

        // A slip on the very morning a 30-day tree would be planted: the tree is already safe.
        TreeRuns.Forest edge = TreeRuns.read(d0, d0 + 30, new long[] {d0 + 30});
        check(edge.trees.size() == 1 && edge.trees.get(0).safe && edge.trees.get(0).days == 30, "30 days stood: safe, even if day 31 breaks");
        check(edge.currentDay == 0 && edge.currentKind.equals(TreeRuns.WILLOW) && edge.cleanDays == 30, "only the new seed is lost");

        // Two slips in a row: no empty dry tree for a seed that was not a day old.
        TreeRuns.Forest twice = TreeRuns.read(d0, slip + 2, new long[] {slip, slip + 1, slip + 1});
        check(twice.trees.size() == 1 && twice.currentDay == 1 && twice.cleanDays == 12, "a seed that never had a day leaves nothing");

        // Bad input never breaks it.
        check(TreeRuns.read(d0 + 5, d0, null).currentDay == 1, "a start after today counts as today");
        check(TreeRuns.read(0, d0 * 10, null).cleanDays > 0, "a clock years off still ends");
        check(TreeRuns.read(d0, d0 + 3, new long[] {d0 - 9, d0 + 99}).currentDay == 4, "breaks outside the range are ignored");

        // Seeds: three are free, three open with time given back, and they stay open.
        check(TreeRuns.seedOpen("oak", 0) && TreeRuns.seedOpen("pine", 0) && TreeRuns.seedOpen("olive", 0), "three seeds are free");
        check(!TreeRuns.seedOpen("cherry", 179) && TreeRuns.seedOpen("cherry", 180), "the cherry opens at 3 hours given back");
        check(TreeRuns.seedOpen("maple", 360) && !TreeRuns.seedOpen("lemon", 719) && TreeRuns.seedOpen("lemon", 720), "maple at 6 hours, lemon at 12");
        check(!TreeRuns.seedOpen("palm", 99_999) && TreeRuns.seedMinutes("palm") == -1, "an unknown kind is never open");
        check("cherry".equals(TreeRuns.nextSeed(0)) && "lemon".equals(TreeRuns.nextSeed(400)) && TreeRuns.nextSeed(720) == null, "the next seed is named until all are open");
        check(TreeRuns.seedKinds().length == 6, "six kinds in the seed box");
        // The trees the rule gives by itself are the free kinds, in turn.
        check(TreeRuns.kind(2, false).equals("olive") && TreeRuns.kind(3, false).equals("oak"), "oak, pine, olive, then oak again");

        // Fullness is measured against the person's own usual day.
        check(TreeRuns.fullness(15, 60, 0) == 1.0, "15 minutes back from an hour a day is a full day");
        check(TreeRuns.fullness(15, 240, 0) == 0.25, "the same 15 minutes from four hours is a quarter");
        check(TreeRuns.fullness(60, 240, 0) == 1.0, "an hour back from four hours is a full day");
        check(Math.abs(TreeRuns.fullness(0, 240, 2) - 0.2) < 1e-9, "two acts are a fifth of a day");
        check(Math.abs(TreeRuns.fullness(0, 240, 9) - 0.3) < 1e-9, "only three acts a day count");
        check(TreeRuns.fullness(-5, 0, -1) == 0, "nothing is nothing");
        check(TreeRuns.fullDayMinutes(20) == 10 && TreeRuns.fullDayMinutes(0) == 30, "the target has a floor, and a default");
        System.out.println("TreeRuns tests passed (a tree grows with clean days, dries on a slip, is planted alive at 30; clean days never go down)");
    }
}
