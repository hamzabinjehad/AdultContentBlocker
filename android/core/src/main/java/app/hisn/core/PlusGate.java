package app.hisn.core;

/**
 * What Unrot Plus sells, and what it never does. One table, so the line between free and paid is
 * decided in one place and every screen asks the same question.
 *
 * Never sold: blocking adult content (every pane), Breathe and Help now, the glass, the lock,
 * quiet hours, and the forest with every tree in it. A person fighting adult content must
 * never meet a paywall between them and the help. Plus is for everything around it.
 */
public final class PlusGate {
    /** Time and feed rules a free account can keep (the adult filter is not a rule and is not counted). */
    public static final int FREE_RULES = 3;
    /** What Plus opens. Only what this version really sells is listed; more joins when it ships. */
    public enum Feature {
        /** A wait or limit beyond the first three. */
        MORE_RULES
    }

    private PlusGate() {}

    /**
     * Whether [feature] is open. [have] is how many the person already keeps (waits and limits).
     */
    public static boolean open(Feature feature, boolean plus, int have) {
        if (plus) return true;
        switch (feature) {
            case MORE_RULES: return have < FREE_RULES;
            default: return false;
        }
    }

    /** Plus is on while a subscription runs (until [paidUntil]) or for good after a one-time purchase. */
    public static boolean active(long now, long paidUntil, boolean lifetime) {
        return lifetime || paidUntil > now;
    }
}
