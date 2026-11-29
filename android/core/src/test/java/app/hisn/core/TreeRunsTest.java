package app.hisn.core;

import java.util.HashMap;
import java.util.Map;

public final class TreeRunsTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Tree a day: " + label); }

    public static void main(String[] args) {
        long d0 = 20_000; // any epoch day

        // The first day: today's seed, nothing in the forest yet.
        TreeRuns.Forest first = TreeRuns.read(d0, d0, null, null, null, null);
        check(first.trees.isEmpty() && first.planted == 0 && first.inARow == 0, "day one has an empty forest");
        check(first.todayKind.equals("oak") && !first.todayDry, "today is an oak seed");
        check(first.yesterday() == null, "no tree was planted last night");

        // Each clean day plants one tree, and the free kinds come in turn.
        TreeRuns.Forest fourth = TreeRuns.read(d0, d0 + 3, null, null, null, null);
        check(fourth.trees.size() == 3 && fourth.planted == 3 && fourth.inARow == 3, "three clean days, three trees");
        check(fourth.trees.get(0).kind.equals("oak") && fourth.trees.get(1).kind.equals("pine") && fourth.trees.get(2).kind.equals("olive"), "oak, pine, olive");
        check(fourth.todayKind.equals("oak"), "then oak again");
        check(fourth.yesterday() != null && fourth.yesterday().day == d0 + 2, "last night's tree is yesterday's");

        // A slip dries only that day's tree; the next day's seed is a willow; nothing planted is lost.
        long slip = d0 + 5;
        TreeRuns.Forest slipDay = TreeRuns.read(d0, slip, new long[] {slip}, null, null, null);
        check(slipDay.todayDry && slipDay.planted == 5, "today's tree dried, five trees stay");
        TreeRuns.Forest after = TreeRuns.read(d0, slip + 1, new long[] {slip}, null, null, "lemon");
        check(after.todayKind.equals(TreeRuns.WILLOW), "the day after a dry one is a willow, whatever was chosen");
        check(after.trees.get(5).dry && after.dryTrees == 1 && after.planted == 5 && after.inARow == 0, "one dry tree in the forest, the run starts again");
        TreeRuns.Forest later = TreeRuns.read(d0, slip + 3, new long[] {slip}, null, null, null);
        check(later.trees.get(6).kind.equals(TreeRuns.WILLOW) && !later.trees.get(6).dry, "the willow is planted like any clean tree");
        check(later.inARow == 2 && later.planted == 7, "and the run grows again");

        // Chosen kinds: a day keeps the kind it was given; today takes the person's choice.
        Map<Long, String> chosen = new HashMap<>();
        chosen.put(d0 + 1, "cherry");
        chosen.put(d0 + 2, "palm"); // unknown kinds are ignored
        TreeRuns.Forest kinds = TreeRuns.read(d0, d0 + 3, null, null, chosen, "lemon");
        check(kinds.trees.get(1).kind.equals("cherry"), "a chosen kind stays with its day");
        check(kinds.trees.get(2).kind.equals("olive"), "an unknown kind falls back to the rule");
        check(kinds.todayKind.equals("lemon"), "today grows the chosen seed");

        // Sealed days keep a gold band; a dry day's seal does not count.
        TreeRuns.Forest sealed = TreeRuns.read(d0, d0 + 4, new long[] {d0 + 2}, new long[] {d0 + 1, d0 + 2, d0 + 4}, null, null);
        check(sealed.trees.get(1).sealed && sealed.sealedTrees == 1, "a sealed clean day has a gold band");
        check(sealed.todaySealed, "today's seal shows on today's tree");

        // Every 30th clean day in a row is a great tree.
        TreeRuns.Forest month = TreeRuns.read(d0, d0 + 30, null, null, null, null);
        check(month.trees.get(29).great && month.greatTrees == 1, "the 30th clean day grows a great tree");
        check(!month.trees.get(28).great && month.inARow == 30, "the 29th does not");
        TreeRuns.Forest eve = TreeRuns.read(d0, d0 + 29, null, null, null, null);
        check(eve.todayGreat() && eve.daysToGreat() == 1, "today would be the 30th");
        check(first.daysToGreat() == 30, "30 days to the first great tree");

        // The day ends when the person says: before then it is still yesterday.
        check(TreeRuns.dayOf(d0, 60, 0) == d0, "with midnight, 1 am is a new day");
        check(TreeRuns.dayOf(d0, 60, 3) == d0 - 1 && TreeRuns.dayOf(d0, 180, 3) == d0, "with 3 am, 1 am is still yesterday");
        check(TreeRuns.dayOf(d0, 300, 9) == d0, "the end is never later than 4 am");

        // Stages follow the clock.
        check(TreeRuns.stageAt(7 * 60, 0) == 0 && TreeRuns.stageAt(9 * 60, 0) == 1, "seed in the morning, sprout at 9");
        check(TreeRuns.stageAt(11 * 60, 0) == 2 && TreeRuns.stageAt(13 * 60 + 5, 0) == 3, "sapling at 11, young tree at 1 pm");
        check(TreeRuns.stageAt(18 * 60, 0) == 4 && TreeRuns.stageAt(23 * 60 + 59, 0) == 4, "full tree from 6 pm");
        check(TreeRuns.stageAt(60, 3) == 4, "after midnight, before the day ends, it is still full");
        check(TreeRuns.stageHour(3) == 13 && TreeRuns.stageHour(99) == 18, "stage hours");
        check(TreeRuns.dayPart(9 * 60, 0) == 0.5 && TreeRuns.dayPart(20 * 60, 0) == 1 && TreeRuns.dayPart(60, 2) == 1, "the day line");

        // Forest levels.
        check(TreeRuns.level(9) == 0 && TreeRuns.level(10) == 1 && TreeRuns.level(30) == 2 && TreeRuns.level(365) == 4, "grove, wood, forest, old forest");
        check(TreeRuns.levelStartAt(9) == 0 && TreeRuns.levelStartAt(19) == 10 && TreeRuns.levelStartAt(30) == 30 && TreeRuns.levelStartAt(400) == 365, "each level starts where it is reached");
        check(TreeRuns.nextLevelAt(18) == 30 && TreeRuns.nextLevelAt(400) == 0, "the next level is named");

        // Bad input never breaks it.
        check(TreeRuns.read(d0 + 5, d0, null, null, null, null).trees.isEmpty(), "a start after today counts as today");
        check(TreeRuns.read(0, d0 * 10, null, null, null, null).planted > 0, "a clock years off still ends");
        check(TreeRuns.read(d0, d0 + 3, new long[] {d0 - 9, d0 + 99}, null, null, null).dryTrees == 0, "breaks outside the range are ignored");

        // Seeds: three are free, three open with time given back, and they stay open.
        check(TreeRuns.seedOpen("oak", 0) && TreeRuns.seedOpen("pine", 0) && TreeRuns.seedOpen("olive", 0), "three seeds are free");
        check(!TreeRuns.seedOpen("cherry", 179) && TreeRuns.seedOpen("cherry", 180), "the cherry opens at 3 hours given back");
        check(TreeRuns.seedOpen("maple", 360) && !TreeRuns.seedOpen("lemon", 719) && TreeRuns.seedOpen("lemon", 720), "maple at 6 hours, lemon at 12");
        check(!TreeRuns.seedOpen("palm", 99_999) && TreeRuns.seedMinutes("palm") == -1, "an unknown kind is never open");
        check("cherry".equals(TreeRuns.nextSeed(0)) && "lemon".equals(TreeRuns.nextSeed(400)) && TreeRuns.nextSeed(720) == null, "the next seed is named until all are open");
        check(TreeRuns.seedKinds().length == 6 && TreeRuns.kind(3).equals("oak"), "six kinds in the seed box");

        // Fullness is measured against the person's own usual day.
        check(TreeRuns.fullness(15, 60, 0) == 1.0, "15 minutes back from an hour a day is a full day");
        check(TreeRuns.fullness(15, 240, 0) == 0.25, "the same 15 minutes from four hours is a quarter");
        check(Math.abs(TreeRuns.fullness(0, 240, 2) - 0.2) < 1e-9, "two acts are a fifth of a day");
        check(Math.abs(TreeRuns.fullness(0, 240, 9) - 0.3) < 1e-9, "only three acts a day count");
        check(TreeRuns.fullness(-5, 0, -1) == 0, "nothing is nothing");
        check(TreeRuns.fullDayMinutes(20) == 10 && TreeRuns.fullDayMinutes(0) == 30, "the target has a floor, and a default");
        System.out.println("TreeRuns tests passed (a tree a day, a slip dries only that day's tree, willow after, gold bands, a great tree every 30 in a row)");
    }
}
