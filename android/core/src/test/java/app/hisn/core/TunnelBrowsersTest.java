package app.hisn.core;

import java.util.HashSet;

/** Browsers with their own route are named; ordinary browsers are not. */
public final class TunnelBrowsersTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) {
        for (String leaky : new String[] {"com.aloha.browser", "com.alohamobile.browser.lite", "com.opera.browser",
                "com.opera.mini.native", "com.opera.gx", "com.UCMobile.intl", "com.cloudmosa.puffinFree",
                "org.torproject.torbrowser"}) {
            check(TunnelBrowsers.leaks(leaky), "has its own route: " + leaky);
        }
        // A secure-DNS setting is not a tunnel: these stay usable without a warning.
        for (String ordinary : new String[] {"com.android.chrome", "org.mozilla.firefox", "com.brave.browser",
                "com.sec.android.app.sbrowser", "com.microsoft.emmx", "com.duckduckgo.mobile.android",
                "com.vivaldi.browser", "com.kiwibrowser.browser", "mark.via.gp", "app.hisn.android", "", null}) {
            check(!TunnelBrowsers.leaks(ordinary), "ordinary browser or no browser: " + ordinary);
        }
        // Package names are case-sensitive on Android: UC's real name has capitals.
        check(!TunnelBrowsers.leaks("com.ucmobile.intl"), "exact package name only");
        check(new HashSet<>(TunnelBrowsers.packages()).size() == TunnelBrowsers.packages().size(), "no name twice");
        for (String name : TunnelBrowsers.packages()) {
            check(name.indexOf('.') > 0 && name.equals(name.trim()), "package-shaped name: " + name);
            // A browser Hisn fully controls is never called leaky.
            check(!ControlledBrowsers.controlled(name), "not a controlled browser: " + name);
        }
        // Closed only when all three hold: protection on, the filter pushed out, a browser with its own route.
        check(TunnelBrowsers.blocks(true, true, "com.aloha.browser"), "Aloha with the filter pushed out");
        check(TunnelBrowsers.blocks(true, true, "com.opera.browser"), "Opera with the filter pushed out");
        check(!TunnelBrowsers.blocks(true, false, "com.aloha.browser"), "Aloha stays while the filter holds its slot");
        check(!TunnelBrowsers.blocks(false, true, "com.aloha.browser"), "nothing closed with adult protection off");
        check(!TunnelBrowsers.blocks(true, true, "com.android.chrome"), "Chrome is never closed by this rule");
        check(!TunnelBrowsers.blocks(true, true, "com.sec.android.app.sbrowser") && !TunnelBrowsers.blocks(true, true, null),
                "ordinary browsers and no app are never closed by this rule");
        boolean frozen;
        try { TunnelBrowsers.packages().add("x.y"); frozen = false; }
        catch (UnsupportedOperationException expected) { frozen = true; }
        check(frozen, "the list cannot be changed by a caller");
        System.out.println("TunnelBrowsers tests passed (" + TunnelBrowsers.packages().size()
                + " browsers with their own route; ordinary browsers not named)");
    }
}
