package app.hisn.core;

public final class PlusGateTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Plus gate: " + label); }

    public static void main(String[] args) {
        check(PlusGate.open(PlusGate.Feature.MORE_RULES, false, 0), "the first rule is free");
        check(!PlusGate.open(PlusGate.Feature.MORE_RULES, false, 1), "the second rule needs Plus");
        check(PlusGate.open(PlusGate.Feature.MORE_RULES, true, 40), "Plus has no rule limit");

        FocusPlan.Kind min = FocusPlan.Kind.MINUTES;
        FocusPlan.Closes feeds = FocusPlan.Closes.FEEDS;
        check(PlusGate.focusNeeds(false, min, 40, feeds, 0) == null, "a 40 minute focus on feeds is free");
        check(PlusGate.focusNeeds(false, min, 60, feeds, 0) == null, "an hour is free");
        check(PlusGate.focusNeeds(false, min, 65, feeds, 0) == PlusGate.Feature.FOCUS_LENGTH, "past an hour needs Plus");
        check(PlusGate.focusNeeds(false, min, 25, feeds, 1) == PlusGate.Feature.FOCUS_AGAIN, "a second focus today needs Plus");
        check(PlusGate.focusNeeds(false, FocusPlan.Kind.OPEN, 25, feeds, 0) == PlusGate.Feature.FOCUS_OPEN, "open focus needs Plus");
        check(PlusGate.focusNeeds(false, FocusPlan.Kind.ROUNDS, 25, feeds, 0) == PlusGate.Feature.FOCUS_OPEN, "rounds need Plus");
        check(PlusGate.focusNeeds(false, min, 25, FocusPlan.Closes.ALL, 0) == PlusGate.Feature.FOCUS_CLOSES, "closing all apps needs Plus");
        check(PlusGate.focusNeeds(false, min, 25, FocusPlan.Closes.LIST, 0) == PlusGate.Feature.FOCUS_CLOSES, "a list needs Plus");
        check(PlusGate.focusNeeds(true, FocusPlan.Kind.OPEN, 240, FocusPlan.Closes.ALL, 9) == null, "Plus starts anything");

        check(!PlusGate.open(PlusGate.Feature.FOCUS_PRESET, false, 0), "saving a focus needs Plus");
        check(!PlusGate.open(PlusGate.Feature.FOCUS_SOUND, false, 0), "focus sounds need Plus");
        check(!PlusGate.open(PlusGate.Feature.LONG_HISTORY, false, 0), "month and all time need Plus");
        check(!PlusGate.open(PlusGate.Feature.YOUR_DAY, false, 0), "the day by the hour needs Plus");
        check(!PlusGate.open(PlusGate.Feature.LIBRARY, false, 0), "the library needs Plus");
        check(!PlusGate.open(PlusGate.Feature.SUNDAY_REPORT, false, 0), "the Sunday report needs Plus");
        check(PlusGate.open(PlusGate.Feature.LIBRARY, true, 0), "Plus opens the library");
        check(PlusGate.freeTopic("urge") && PlusGate.freeTopic("fall") && !PlusGate.freeTopic("time"), "the hard-moment topics stay free");

        long day = 24 * 3_600_000L;
        check(!PlusGate.remind(10 * day, 0, 0, 3 * day, 7 * day), "no card before Free was chosen");
        check(!PlusGate.remind(2 * day, day, 0, 3 * day, 7 * day), "no card in the first three days");
        check(PlusGate.remind(5 * day, day, 0, 3 * day, 7 * day), "the card shows after three days");
        check(!PlusGate.remind(8 * day, day, 5 * day, 3 * day, 7 * day), "closed: quiet for a week");
        check(PlusGate.remind(12 * day, day, 5 * day, 3 * day, 7 * day), "back a week after closing");

        check(!PlusGate.active(1_000, 0, false), "nothing bought is not Plus");
        check(PlusGate.active(1_000, 2_000, false), "a running subscription is Plus");
        check(!PlusGate.active(3_000, 2_000, false), "a lapsed subscription is not Plus");
        check(PlusGate.active(3_000, 0, true), "a one-time purchase is Plus for good");
        System.out.println("PlusGate tests passed (one free rule, one focus a day to an hour, history, library, reminder)");
    }
}
