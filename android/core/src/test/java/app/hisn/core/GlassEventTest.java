package app.hisn.core;

public final class GlassEventTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Glass event: " + label); }

    public static void main(String[] args) {
        check(!GlassEvent.grew(GlassEvent.UNSEEN, 3), "a plant met for the first time is not grown again");
        check(GlassEvent.grew(0, 1), "seed to sprout is growth");
        check(GlassEvent.grew(1, 4), "several stages at once is growth");
        check(!GlassEvent.grew(2, 2), "the same stage is not growth");
        check(!GlassEvent.grew(3, 2), "a lower stage is never a moment");
        check(!GlassEvent.firstRuleWorked(false, 0), "no rule has acted yet");
        check(GlassEvent.firstRuleWorked(false, 1), "the first time a rule acts");
        check(!GlassEvent.firstRuleWorked(true, 9), "it is marked once only");
        System.out.println("GlassEvent tests passed (growth needs a seen lower stage, the first rule is marked once)");
    }
}
