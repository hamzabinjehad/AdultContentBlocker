package app.hisn.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The Forest's nine prizes (design/unlure-forest-ux-2026-12-13): the first tree, 7, 14, 30, 60
 * and 90 clean days in a row, the first gold seal, the first great tree and 365 in a row. Only
 * what really happened is earned, with the day it happened; nothing is projected and nothing can
 * be lost. The streak prizes also say how far today's run is from them.
 */
public final class ForestPrizes {
    private ForestPrizes() {}

    /** The prizes, in shelf order. */
    public enum Kind { FIRST_TREE, ROW_7, ROW_14, ROW_30, ROW_60, ROW_90, GOLD_SEAL, GREAT_TREE, ROW_365 }

    /** Clean days in a row a streak prize needs; 0 for the others. */
    public static int need(Kind kind) {
        switch (kind) {
            case ROW_7: return 7;
            case ROW_14: return 14;
            case ROW_30: return 30;
            case ROW_60: return 60;
            case ROW_90: return 90;
            case ROW_365: return 365;
            default: return 0;
        }
    }

    public static boolean isStreak(Kind kind) { return need(kind) > 0; }

    /** One prize and where it stands. */
    public static final class Prize {
        public final Kind kind;
        public final boolean earned;
        /** The day it was earned (epoch day), or -1 while not earned. */
        public final long earnedDay;
        /** A streak prize not yet earned: clean days still to go from today's run; else 0. */
        public final int toGo;
        /** A streak prize not yet earned: today's run as a share of what it needs (0 to 1); 1 when earned. */
        public final float part;

        Prize(Kind kind, boolean earned, long earnedDay, int toGo, float part) {
            this.kind = kind; this.earned = earned; this.earnedDay = earnedDay; this.toGo = toGo; this.part = part;
        }
    }

    /**
     * The nine prizes from the forest's finished days. A run counts clean days on following
     * days; a dry day or a missing day ends it. Today's run is [TreeRuns.Forest#inARow] (clean
     * days in a row ending yesterday), or 0 once today has dried: the same number the Forest shows.
     */
    public static List<Prize> of(TreeRuns.Forest forest) {
        List<TreeRuns.Tree> days = new ArrayList<>(forest.trees);
        days.sort(Comparator.comparingLong(t -> t.day));
        long firstTree = -1, firstSeal = -1, firstGreat = -1;
        long[] reached = new long[Kind.values().length];
        java.util.Arrays.fill(reached, -1);
        int run = 0;
        long last = Long.MIN_VALUE;
        for (TreeRuns.Tree t : days) {
            if (t.dry) run = 0;
            else run = (last != Long.MIN_VALUE && t.day == last + 1) ? run + 1 : 1;
            last = t.day;
            if (!t.dry && firstTree < 0) firstTree = t.day;
            if (t.sealed && !t.dry && firstSeal < 0) firstSeal = t.day;
            if (t.great && firstGreat < 0) firstGreat = t.day;
            for (Kind k : Kind.values()) {
                int n = need(k);
                if (n > 0 && run >= n && reached[k.ordinal()] < 0) reached[k.ordinal()] = t.day;
            }
        }
        // Today's run: the clean days in a row up to yesterday, or none once today has dried (as Today counts it).
        int now = forest.todayDry ? 0 : Math.max(0, forest.inARow);
        List<Prize> out = new ArrayList<>();
        for (Kind k : Kind.values()) {
            long day;
            switch (k) {
                case FIRST_TREE: day = firstTree; break;
                case GOLD_SEAL: day = firstSeal; break;
                case GREAT_TREE: day = firstGreat; break;
                default: day = reached[k.ordinal()];
            }
            boolean earned = day >= 0;
            int n = need(k);
            int toGo = (!earned && n > 0) ? Math.max(1, n - now) : 0;
            float part = earned ? 1f : (n > 0 ? Math.min(1f, now / (float) n) : 0f);
            out.add(new Prize(k, earned, day, toGo, part));
        }
        return Collections.unmodifiableList(out);
    }

    /** The first streak prize in shelf order that is not earned yet, or null when all are. */
    public static Prize next(List<Prize> prizes) {
        for (Prize p : prizes) if (isStreak(p.kind) && !p.earned) return p;
        return null;
    }

    public static int earnedCount(List<Prize> prizes) {
        int n = 0;
        for (Prize p : prizes) if (p.earned) n++;
        return n;
    }

    /**
     * The prize to reveal now: of the earned prizes not in {@code shown}, the latest earned (when
     * several came on the same day, the later one on the shelf); null when every earned prize has
     * been shown. After a reveal every earned prize counts as shown, so one day brings one reveal
     * at most. On the first run the caller marks the prizes already earned as shown, so nobody
     * gets a pile of them at once. The iPhone's ForestPrizes.reveal follows the same rule.
     */
    public static Prize toReveal(List<Prize> prizes, java.util.Set<String> shown) {
        Prize pick = null;
        for (Prize p : prizes) {
            if (!p.earned || (shown != null && shown.contains(p.kind.name()))) continue;
            if (pick == null || p.earnedDay >= pick.earnedDay) pick = p; // shelf order: the later one wins a tie
        }
        return pick;
    }

    /** Names of earned prizes, for remembering which ones have been shown. */
    public static List<String> earnedNames(List<Prize> prizes) {
        List<String> out = new ArrayList<>();
        for (Prize p : prizes) if (p.earned) out.add(p.kind.name());
        return out;
    }
}
