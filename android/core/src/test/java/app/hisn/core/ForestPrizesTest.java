package app.hisn.core;

import java.util.List;

public final class ForestPrizesTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Forest prizes: " + label); }

    private static ForestPrizes.Prize get(List<ForestPrizes.Prize> p, ForestPrizes.Kind k) { return p.get(k.ordinal()); }

    public static void main(String[] args) {
        long d0 = 20_000; // any epoch day

        // An empty forest: nothing earned, the 7 comes next, a whole week to go.
        List<ForestPrizes.Prize> none = ForestPrizes.of(TreeRuns.read(d0, d0, null, null, null, null));
        check(ForestPrizes.earnedCount(none) == 0, "day one has no prize");
        check(ForestPrizes.next(none).kind == ForestPrizes.Kind.ROW_7 && ForestPrizes.next(none).toGo == 7, "seven days to the first streak prize");
        check(get(none, ForestPrizes.Kind.FIRST_TREE).earnedDay == -1, "no first tree yet");
        check(get(none, ForestPrizes.Kind.GOLD_SEAL).toGo == 0, "the gold seal is not a streak");

        // 7 clean, a dry day, 7 clean, a dry day, then 8 clean; one crack sealed with gold on day 3.
        TreeRuns.Forest twice = TreeRuns.read(d0, d0 + 24, new long[] {d0 + 7, d0 + 15}, new long[] {d0 + 3}, null, null);
        check(twice.inARow == 8, "the run ending yesterday is eight");
        List<ForestPrizes.Prize> p = ForestPrizes.of(twice);
        check(get(p, ForestPrizes.Kind.FIRST_TREE).earned && get(p, ForestPrizes.Kind.FIRST_TREE).earnedDay == d0, "the first tree on the first day");
        check(get(p, ForestPrizes.Kind.ROW_7).earnedDay == d0 + 6, "the 7 on the seventh clean day");
        check(!get(p, ForestPrizes.Kind.ROW_14).earned && get(p, ForestPrizes.Kind.ROW_14).toGo == 6, "six days to the 14");
        check(Math.abs(get(p, ForestPrizes.Kind.ROW_14).part - 8 / 14f) < 1e-6, "the 14's ring is eight fourteenths full");
        check(get(p, ForestPrizes.Kind.GOLD_SEAL).earnedDay == d0 + 3, "the gold seal on its day");
        check(ForestPrizes.next(p).kind == ForestPrizes.Kind.ROW_14, "the 14 comes next");
        check(ForestPrizes.earnedCount(p) == 3, "three prizes earned");
        check(ForestPrizes.earnedNames(p).contains("ROW_7") && !ForestPrizes.earnedNames(p).contains("ROW_14"), "names of the earned ones");

        // A hundred clean days earn every streak up to 90, and the great tree on the thirtieth.
        List<ForestPrizes.Prize> long100 = ForestPrizes.of(TreeRuns.read(d0, d0 + 100, null, null, null, null));
        for (ForestPrizes.Kind k : new ForestPrizes.Kind[] {ForestPrizes.Kind.ROW_7, ForestPrizes.Kind.ROW_14, ForestPrizes.Kind.ROW_30,
                ForestPrizes.Kind.ROW_60, ForestPrizes.Kind.ROW_90, ForestPrizes.Kind.GREAT_TREE}) check(get(long100, k).earned, k.name() + " earned");
        check(get(long100, ForestPrizes.Kind.ROW_90).earnedDay == d0 + 89, "the 90 on the ninetieth day");
        check(!get(long100, ForestPrizes.Kind.ROW_365).earned && get(long100, ForestPrizes.Kind.ROW_365).toGo == 265, "265 days to a year");
        check(ForestPrizes.next(long100).kind == ForestPrizes.Kind.ROW_365, "a year comes next");

        // A dry day never takes a prize back.
        List<ForestPrizes.Prize> after = ForestPrizes.of(TreeRuns.read(d0, d0 + 12, new long[] {d0 + 10}, null, null, null));
        check(get(after, ForestPrizes.Kind.ROW_7).earned && !get(after, ForestPrizes.Kind.ROW_14).earned, "the 7 stays after a dry day");
        check(get(after, ForestPrizes.Kind.ROW_7).part == 1f, "an earned prize is full");

        // The reveal: the latest earned prize not shown yet; after it, every earned prize counts as shown.
        java.util.Set<String> shown = new java.util.HashSet<>();
        check(ForestPrizes.toReveal(p, shown).kind == ForestPrizes.Kind.ROW_7, "the latest earned (the 7, day 6) is revealed");
        shown.addAll(ForestPrizes.earnedNames(p));
        check(ForestPrizes.toReveal(p, shown) == null, "nothing left to reveal");
        check(ForestPrizes.toReveal(none, new java.util.HashSet<>()) == null, "nothing earned, nothing to reveal");
        // Two prizes on one day (the 30th clean day brings 30 in a row and the great tree): one reveal, the later on the shelf.
        List<ForestPrizes.Prize> thirty = ForestPrizes.of(TreeRuns.read(d0, d0 + 30, null, null, null, null));
        java.util.Set<String> before = new java.util.HashSet<>(java.util.Arrays.asList("FIRST_TREE", "ROW_7", "ROW_14"));
        check(get(thirty, ForestPrizes.Kind.ROW_30).earnedDay == get(thirty, ForestPrizes.Kind.GREAT_TREE).earnedDay, "both on the 30th day");
        check(ForestPrizes.toReveal(thirty, before).kind == ForestPrizes.Kind.GREAT_TREE, "one reveal: the great tree");

        // A dry today has already broken the run: the next streak prize counts from 0 again.
        TreeRuns.Forest dryToday = TreeRuns.read(d0, d0 + 10, new long[] {d0 + 10}, null, null, null);
        check(dryToday.todayDry && dryToday.inARow == 10, "ten clean days, then today dried");
        List<ForestPrizes.Prize> dried = ForestPrizes.of(dryToday);
        check(get(dried, ForestPrizes.Kind.ROW_7).earned, "the 7 stays");
        check(get(dried, ForestPrizes.Kind.ROW_14).toGo == 14 && get(dried, ForestPrizes.Kind.ROW_14).part == 0f, "14 days to go again, the ring empty");

        // Every streak earned: nothing comes next.
        check(ForestPrizes.next(ForestPrizes.of(TreeRuns.read(d0, d0 + 370, null, null, null, null))) == null, "all streaks earned");

        System.out.println("ForestPrizesTest passed");
    }
}
