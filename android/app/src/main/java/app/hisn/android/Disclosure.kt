package app.hisn.android

import android.app.Activity
import android.app.AlertDialog

/**
 * A confirmation that leads with a short, plain summary. The full disclosure is one tap away
 * under Details, and accepting from there works the same, so nothing is hidden but nobody has
 * to read a page of network detail to turn protection on.
 */
internal object Disclosure {
    /**
     * Opens Android's accessibility settings. When the service is not on yet, the prominent
     * disclosure comes first (Play's Accessibility API policy), from every place that opens it.
     */
    fun openAccessibility(activity: Activity, onOpened: () -> Unit = {}) {
        val open = {
            try {
                activity.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                android.widget.Toast.makeText(activity, R.string.perm_access_hint, android.widget.Toast.LENGTH_LONG).show()
                onOpened()
            } catch (unavailable: RuntimeException) {
                android.widget.Toast.makeText(activity, R.string.perm_settings_unavailable, android.widget.Toast.LENGTH_LONG).show()
            }
        }
        if (Permissions.accessibility(activity)) { open(); return }
        val full = if (BuildConfig.SELF_PROTECTION) R.string.accessibility_disclosure_direct else R.string.accessibility_disclosure
        show(activity, R.string.accessibility_title, R.string.accessibility_short, full, R.string.open_accessibility) { open() }
    }

    fun show(activity: Activity, title: Int, short: Int, full: Int, accept: Int, onAccept: () -> Unit) {
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(short)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.disclosure_details) { _, _ ->
                AlertDialog.Builder(activity)
                    .setTitle(R.string.full_disclosure)
                    .setMessage(full)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(accept) { _, _ -> onAccept() }
                    .show()
            }
            .setPositiveButton(accept) { _, _ -> onAccept() }
            .show()
    }
}
