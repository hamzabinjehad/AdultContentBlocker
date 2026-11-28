package app.hisn.android.nativeshell

import android.content.Context

/**
 * Browsers the website filter cannot see into (core TunnelBrowsers): Opera Mini and UC Browser load
 * pages through their makers' servers, Puffin renders pages in the cloud, Tor Browser routes
 * through Tor, and Opera and Aloha have a built-in VPN. Any of them can open an adult site that
 * the filter would block in Chrome. Blocking the app, or "only browsers Hisn controls", closes the
 * gap; the words and image checks still read their pages while app protection is on.
 */
internal object LeakyBrowsers {
    val PACKAGES: List<String> = app.hisn.core.TunnelBrowsers.packages()

    fun installed(context: Context): List<String> = PACKAGES.filter { pkg ->
        runCatching { context.packageManager.getApplicationInfo(pkg, 0).enabled }.getOrDefault(false)
    }
}
