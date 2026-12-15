package app.hisn.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static app.hisn.core.FocusPlan.*;

public final class FocusPlanTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Focus plan: " + label); }

    public static void main(String[] args) {
        long h = 60 * MINUTE;
        // Lengths.
        check(firstLength(Kind.MINUTES, 50, Strength.GENTLE) == 50 * MINUTE, "fifty minutes");
        check(firstLength(Kind.MINUTES, 2, Strength.GENTLE) == 5 * MINUTE, "never under five");
        check(firstLength(Kind.MINUTES, 999, Strength.GENTLE) == 240 * MINUTE, "never over four hours");
        check(firstLength(Kind.ROUNDS, 0, Strength.FIRM) == 115 * MINUTE, "four rounds and three breaks");
        check(firstLength(Kind.OPEN, 0, Strength.GENTLE) == 4 * h + 10 * MINUTE, "open: stored end four hours ten ahead");
        check(firstLength(Kind.OPEN, 0, Strength.LOCKED) == 12 * h, "open and locked: twelve hours");
        check(countsUp(Kind.OPEN, Strength.FIRM) && countsUp(Kind.ROUNDS, Strength.GENTLE), "open and rounds count up");
        check(!countsUp(Kind.OPEN, Strength.LOCKED) && !countsUp(Kind.MINUTES, Strength.GENTLE), "locked open and timed count down");

        // Still here? Never closed forever by accident.
        long start = 1_000_000L, end = start + firstLength(Kind.OPEN, 0, Strength.GENTLE);
        check(!asksStillHere(Kind.OPEN, Strength.GENTLE, end, start + 3 * h), "not asked at three hours");
        check(asksStillHere(Kind.OPEN, Strength.GENTLE, end, start + 4 * h), "asked at four hours");
        check(!asksStillHere(Kind.OPEN, Strength.LOCKED, end, start + 4 * h), "a lock is not asked");
        check(!asksStillHere(Kind.MINUTES, Strength.GENTLE, end, start + 4 * h), "a timed session is not asked");
        check(stillHere(end, start + 4 * h) == start + 8 * h + 10 * MINUTE, "yes: four more hours");
        check(addFive(start, start + 50 * MINUTE) == start + 55 * MINUTE, "plus five");
        check(addFive(start, start + LONGEST) == start + LONGEST, "never past the longest");

        // Leaving.
        check(canLeave(Strength.GENTLE, 0, false), "gentle: at once");
        check(!canLeave(Strength.FIRM, 29_000, false) && canLeave(Strength.FIRM, 30_000, false), "firm: after thirty seconds");
        check(!canLeave(Strength.LOCKED, 99 * h, false), "locked: never by choice");
        check(!canLeave(Strength.LOCKED, 14 * MINUTE, true) && canLeave(Strength.LOCKED, 15 * MINUTE, true), "emergency: fifteen minutes");
        check(passOffered(Strength.FIRM, false) && !passOffered(Strength.FIRM, true), "one pass");
        check(!passOffered(Strength.LOCKED, false), "no pass when locked");

        // Time inside.
        check(focused(Kind.MINUTES, start, start + 30 * MINUTE, 0, 0, 0) == 30 * MINUTE, "plain time");
        check(focused(Kind.OPEN, start, start + 60 * MINUTE, 5 * MINUTE, 0, 0) == 55 * MINUTE, "a finished break is left out");
        check(focused(Kind.OPEN, start, start + 60 * MINUTE, 0, start + 62 * MINUTE, start + 57 * MINUTE) == 57 * MINUTE, "a running break too");
        check(focused(Kind.ROUNDS, start, start + 27 * MINUTE, 0, 0, 0) == 25 * MINUTE, "rounds: the break is not focus");
        check(focused(Kind.ROUNDS, start, start + 115 * MINUTE, 0, 0, 0) == 100 * MINUTE, "four rounds are 100 minutes");
        check(round(start, start + 31 * MINUTE) == 2, "second round");
        check(roundBreakLeft(start, start + 26 * MINUTE) == 4 * MINUTE, "four minutes of break left");
        check(roundBreakLeft(start, start + 10 * MINUTE) == 0, "no break mid-round");
        check(roundBreakLeft(start, start + 113 * MINUTE) == 0, "no break after the last round");
        check(beads(49 * MINUTE) == 1 && beads(50 * MINUTE) == 2, "a bead per 25 minutes");
        check(jarStage(24 * MINUTE) == 0 && jarStage(25 * MINUTE) == 1 && jarStage(90 * MINUTE) == 2, "seed, sprout, tree");

        // No app callbacks while asleep. Accounting must match the foreground path at every tick.
        long pauseAt = start + 10 * MINUTE;
        for (long offset = -MINUTE; offset <= 8 * MINUTE; offset += 1000L) {
            long now = pauseAt + offset;
            long taken = Math.min(BREAK, Math.max(0, offset));
            long asleep = focused(Kind.OPEN, start, now, MINUTE, pauseAt + BREAK, pauseAt);
            long foreground = focused(Kind.OPEN, start, now, MINUTE + taken, 0, 0);
            check(asleep == foreground, "break accounting at " + offset);
        }
        check(focused(Kind.OPEN, start, start + MINUTE, 0, start + BREAK, start - MINUTE) == 0,
                "only time inside this session counts");
        check(focused(Kind.OPEN, start, start + MINUTE, 0, start, start + MINUTE) == MINUTE,
                "ignore inverted break bounds");
        String prefix = new String(new char[79]).replace('\0', 'x');
        check(clean(prefix + "🌱").equals(prefix), "never split a surrogate pair");
        check(limitField("note ").equals("note "), "typing can leave a space");

        // Log.
        Entry a = new Entry("2026-12-07", 72 * MINUTE, Kind.OPEN, 0, Strength.FIRM, "Study", "Read\t40 pages\n", 3, false);
        Entry back = Entry.decode(a.encode());
        check(back != null && back.focusedMs == a.focusedMs && back.kind == Kind.OPEN && back.strength == Strength.FIRM, "round trip");
        check("Read 40 pages".equals(back.note), "no tabs or breaks kept");
        check(Entry.decode("broken") == null && Entry.decode("a\tx\tOPEN\t0\tFIRM\t\t\t0\t0") == null, "damage is dropped");
        List<Entry> log = new ArrayList<>();
        for (int i = 0; i < KEEP + 5; i++) log.add(new Entry("2026-12-06", MINUTE, Kind.MINUTES, 25, Strength.GENTLE, "", "", 0, true));
        log.add(a);
        List<Entry> kept = decodeLog(encodeLog(log));
        check(kept.size() == KEEP && kept.get(kept.size() - 1).focusedMs == 72 * MINUTE, "the newest two hundred are kept");
        long[] bars = week(kept, Arrays.asList("2026-12-06", "2026-12-07"));
        check(bars[0] == (KEEP - 1) * MINUTE && bars[1] == 72 * MINUTE, "minutes per day");

        // Saved Focus.
        Preset legacy = Preset.decode("Study\tOPEN\t25\tFIRM\tALL");
        check(legacy != null && legacy.intention == null, "legacy preset stays readable");
        Preset custom = new Preset(" Morning\treading ", Kind.OPEN, 25, Strength.FIRM, Closes.ALL, "Read");
        Preset restored = Preset.decode(custom.encode());
        check(restored.name.equals("Morning reading") && restored.intention.equals("Read"), "name independent of intention");
        Preset none = new Preset("Work", Kind.MINUTES, 25, Strength.GENTLE, Closes.FEEDS, "");
        check(Preset.decode(none.encode()).intention.equals(""), "empty intention remains distinct from legacy name");
        check(Preset.decode("  \tOPEN\t25\tFIRM\tALL") == null, "blank preset ignored");
        List<Preset> ps = new ArrayList<>();
        ps = save(ps, new Preset("Study", Kind.OPEN, 25, Strength.FIRM, Closes.ALL));
        ps = save(ps, new Preset("study", Kind.MINUTES, 50, Strength.GENTLE, Closes.FEEDS));
        check(ps.size() == 1 && ps.get(0).kind == Kind.MINUTES, "same name replaces");
        for (int i = 0; i < 1000; i++) ps = save(ps, new Preset("P" + i, Kind.ROUNDS, 25, Strength.GENTLE, Closes.LIST));
        check(ps.size() == 1001 && ps.get(0).name.equals("study") && ps.get(1000).name.equals("P999"),
                "saving another plan never evicts older presets");
        List<Preset> again = decodePresets(encodePresets(ps));
        check(again.size() == ps.size() && again.get(0).closes == Closes.FEEDS, "presets round trip");
        for (int i = 0; i < ps.size(); i++) check(ps.get(i).encode().equals(again.get(i).encode()), "preset order");
        again = save(again, new Preset("STUDY", Kind.OPEN, 25, Strength.LOCKED, Closes.ALL));
        check(again.size() == 1001 && again.get(0).name.equals("P0") && again.get(1000).strength == Strength.LOCKED,
                "explicit replacement moves only that plan to the end");
        check(parse(Kind.class, "NOPE", Kind.MINUTES) == Kind.MINUTES, "unknown names fall back");
        System.out.println("FocusPlan tests passed (∞ asks every four hours and ends itself, locks always end, a pass, rounds, the log)");
    }
}
