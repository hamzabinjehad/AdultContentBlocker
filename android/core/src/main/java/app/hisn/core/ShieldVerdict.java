package app.hisn.core;

/**
 * What the Shield may say about adult content. The claim follows the layer that actually keeps
 * adult sites out, the website filter, and never a count of switches: the lock and usage access
 * protect nothing by themselves, so three of them being on must not read as "closed" while the
 * filter is stopped. Today and Shield both ask here, so they cannot disagree.
 */
public final class ShieldVerdict {
    public enum Claim { CLOSED, SITES_OPEN }

    private ShieldVerdict() {}

    /**
     * @param siteFilterRunning the website filter is on and working right now
     * @param otherPanesOn how many of the other panes are on; taken only to make the rule explicit
     */
    public static Claim claim(boolean siteFilterRunning, int otherPanesOn) {
        return siteFilterRunning ? Claim.CLOSED : Claim.SITES_OPEN;
    }

    public static boolean closed(boolean siteFilterRunning, int otherPanesOn) {
        return claim(siteFilterRunning, otherPanesOn) == Claim.CLOSED;
    }
}
