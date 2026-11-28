package app.hisn.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Browsers the website filter cannot see into, by package name.
 *
 * <p>The filter answers DNS on the phone. These browsers do not ask it: they load pages through
 * their maker's servers to save data (Opera Mini, UC Browser), draw pages in the cloud (Puffin),
 * route through Tor (Tor Browser), or carry a built-in VPN or proxy (Opera, Aloha, Epic). A
 * built-in VPN that uses Android's VPN slot (Aloha) also switches the filter off for every other
 * app while it is on, because a phone runs one VPN at a time. Any of them can open an adult site
 * that the filter blocks in Chrome, so the app tells the owner and offers to block the browser.
 *
 * <p>Only the names are used: a name here raises a warning the owner can act on, and never blocks
 * anything by itself. A browser that only offers a secure-DNS setting (Chrome, Firefox, Brave,
 * Samsung Internet, Edge) is not listed; {@link EncryptedDnsProviders} handles that route.</p>
 */
public final class TunnelBrowsers {
    private static final List<String> PACKAGES = Collections.unmodifiableList(Arrays.asList(
            // Pages fetched by the maker's servers.
            "com.opera.mini.native", "com.opera.mini.native.beta", "com.opera.mini.android",
            "com.UCMobile.intl", "com.uc.browser.en", "com.ucturbo",
            "com.cloudmosa.puffinFree", "com.cloudmosa.puffin", "com.cloudmosa.puffinTV",
            // A built-in VPN or proxy.
            "com.opera.browser", "com.opera.browser.beta", "com.opera.gx", "com.opera.touch",
            "com.aloha.browser", "com.alohamobile.browser.lite",
            "com.epic.browser",
            // Tor: names are resolved at the exit, never on the phone.
            "org.torproject.torbrowser", "org.torproject.torbrowser_alpha"));

    private TunnelBrowsers() { }

    /** Every listed package, in a fixed order, for asking the phone which are installed. */
    public static List<String> packages() { return PACKAGES; }

    /**
     * True when this browser is closed outright: adult protection is on, and Android has taken the
     * VPN slot from a running website filter. A phone runs one VPN at a time, so switching on a
     * browser's built-in VPN (Aloha) is exactly what pushes the filter out; with the filter gone and
     * the browser on its own route, no site check is left. The browser opens again once the filter
     * is back, which also means its VPN is off. With the filter running, or never switched on,
     * nothing is closed here: the owner then has the warning and the block offer instead.
     */
    public static boolean blocks(boolean adultProtectionOn, boolean filterLostItsSlot, String packageName) {
        return adultProtectionOn && filterLostItsSlot && leaks(packageName);
    }

    /** True when this app is a browser the website filter cannot see into. */
    public static boolean leaks(String packageName) {
        return packageName != null && PACKAGES.contains(packageName);
    }
}
