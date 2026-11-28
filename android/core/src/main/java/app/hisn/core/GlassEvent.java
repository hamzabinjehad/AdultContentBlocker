package app.hisn.core;

/**
 * When the glass may mark a moment. Each one needs a fact behind it: a stage that was really
 * reached since the last look, or a rule that really acted for the first time. Nothing here
 * fires on a timer or on opening the app.
 */
public final class GlassEvent {
    private GlassEvent() {}

    /** The stage was never recorded: remember it quietly, so an existing plant is not "grown" again. */
    public static final int UNSEEN = -1;

    /** True when the plant is at a higher stage than the last one the person saw. */
    public static boolean grew(int seenStage, int stage) {
        return seenStage != UNSEEN && stage > seenStage;
    }

    /** True the first time any rule has acted (closed, paused, walked away, breathed). */
    public static boolean firstRuleWorked(boolean alreadyMarked, int timesActed) {
        return !alreadyMarked && timesActed > 0;
    }
}
