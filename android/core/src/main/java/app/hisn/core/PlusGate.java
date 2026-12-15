package app.hisn.core;

/**
 * What Unlure Plus sells, and what it never does. One table, so the line between free and paid is
 * decided in one place and every screen asks the same question
 * (design/unlure-plus-unlimited-2026-12-08/BUILD.md).
 *
 * Never sold: blocking adult content (every pane), Breathe and Help now, the hard moment, the
 * glass, the lock and every way of leaving a focus, quiet hours, today's tree, the streak, seeds,
 * notes and the forest. A person fighting adult content must never meet a paywall between them
 * and the help. Plus is for everything around it.
 */
public final class PlusGate {
    /** Time rules (waits and daily limits) a free account can add. The adult filter is not a rule. */
    public static final int FREE_RULES = 1;
    /** Focus sessions a free account can start in one day. */
    public static final int FREE_FOCUS_A_DAY = 1;
    /** The longest focus a free account can set, in minutes. */
    public static final int FREE_FOCUS_MINUTES = 60;
    /** Focuses a free account can save. */
    public static final int FREE_PRESETS = 0;

    /** What Plus opens. Only what this version really sells is listed; more joins when it ships. */
    public enum Feature {
        /** A wait or limit beyond the free ones; {@code have} is how many are kept already. */
        MORE_RULES,
        /** One more focus today; {@code have} is how many were started today. */
        FOCUS_AGAIN,
        /** A focus of {@code have} minutes. */
        FOCUS_LENGTH,
        /** A focus with no end, or in rounds. */
        FOCUS_OPEN,
        /** A focus that closes more than the feeds (all apps, or a list). */
        FOCUS_CLOSES,
        /** A sound to focus with. */
        FOCUS_SOUND,
        /** One more saved focus; {@code have} is how many are saved. */
        FOCUS_PRESET,
        /** The forest's month and all-time ranges. */
        LONG_HISTORY,
        /** The day, hour by hour. */
        YOUR_DAY,
        /** Every book line, by topic and by search. */
        LIBRARY,
        /** The week in one look, on Sunday. */
        SUNDAY_REPORT
    }

    private PlusGate() {}

    /** Whether {@code feature} is open. {@code have} is the count or size the feature's note names. */
    public static boolean open(Feature feature, boolean plus, int have) {
        if (plus) return true;
        switch (feature) {
            case MORE_RULES: return have < FREE_RULES;
            case FOCUS_AGAIN: return have < FREE_FOCUS_A_DAY;
            case FOCUS_LENGTH: return have <= FREE_FOCUS_MINUTES;
            case FOCUS_PRESET: return have < FREE_PRESETS;
            default: return false;
        }
    }

    /**
     * The first thing about a focus that needs Plus, or null when a free account may start it.
     * How a focus is left (gentle, firm, locked) is never part of this: holding is help.
     */
    public static Feature focusNeeds(boolean plus, FocusPlan.Kind kind, int minutes, FocusPlan.Closes closes, int startedToday) {
        if (plus) return null;
        if (!open(Feature.FOCUS_AGAIN, false, startedToday)) return Feature.FOCUS_AGAIN;
        if (kind != FocusPlan.Kind.MINUTES) return Feature.FOCUS_OPEN;
        if (!open(Feature.FOCUS_LENGTH, false, minutes)) return Feature.FOCUS_LENGTH;
        if (closes != FocusPlan.Closes.FEEDS) return Feature.FOCUS_CLOSES;
        return null;
    }

    /** A book-line topic that stays open to everyone: the two a hard moment needs. */
    public static boolean freeTopic(String topic) {
        return "urge".equals(topic) || "fall".equals(topic);
    }

    /** Plus is on while a subscription runs (until {@code paidUntil}) or for good after a one-time purchase. */
    public static boolean active(long now, long paidUntil, boolean lifetime) {
        return lifetime || paidUntil > now;
    }

    /**
     * Whether the "your free week" card may show on Today: not before {@code firstAfter} has passed
     * since Free was chosen, and not within {@code every} of the last time it was closed.
     */
    public static boolean remind(long now, long freeSince, long lastClosed, long firstAfter, long every) {
        if (freeSince <= 0 || now - freeSince < firstAfter) return false;
        return lastClosed <= 0 || now - lastClosed >= every;
    }
}
