package app.hisn.core;

public final class ShieldVerdictTest {
    private static void check(boolean value, String label) { if (!value) throw new AssertionError("Shield verdict: " + label); }

    public static void main(String[] args) {
        // The regression: the website filter is stopped while seeing apps, words, usage access and the lock are all on.
        check(!ShieldVerdict.closed(false, 4), "four other panes on do not close adult sites");
        check(ShieldVerdict.claim(false, 4) == ShieldVerdict.Claim.SITES_OPEN, "a stopped filter says sites can open");
        check(!ShieldVerdict.closed(false, 3), "three other panes on do not close adult sites");
        check(!ShieldVerdict.closed(false, 0), "nothing on is open");
        check(ShieldVerdict.closed(true, 0), "the filter alone closes adult sites");
        check(ShieldVerdict.closed(true, 4), "everything on is closed");
        System.out.println("ShieldVerdict tests passed (a stopped website filter is never \"closed\", whatever else is on)");
    }
}
