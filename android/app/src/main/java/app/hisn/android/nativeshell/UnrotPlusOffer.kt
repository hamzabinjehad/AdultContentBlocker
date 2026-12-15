package app.hisn.android.nativeshell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Unlimited, offered once, at the very end of the first run — as a hard wall (owner, 10 Dec 2026):
 * Unlure is Unlimited or it is closed, so the offer is the gate's first face. There is no free
 * screen and no "Continue with Free"; the only way past is a plan (or the offline day pass when
 * the store itself cannot be reached). Who already owns Unlimited never sees it.
 *
 * Only what this version really sells is listed. Prices and trial length are the store's own words.
 *
 * @param minutesADay the person's own figure for feeds, from the first run.
 * @param onDone leaves the first run — after a purchase, a restore, or the offline pass.
 */
@Composable
internal fun UnrotPlusOffer(minutesADay: Int, onLeave: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val store = remember { PlusStores.create() }
    DisposableEffect(store) {
        store?.connect(context)
        onDispose { store?.close() }
    }
    // Already owned when setup reaches here: nothing to ask. A purchase made here shows "Plus is on" first.
    val ownedAtStart = remember { UnrotPlus.active(context) }
    LaunchedEffect(Unit) { UnrotAnswers.saveMinutesADay(context, minutesADay); if (ownedAtStart) onDone() }
    if (ownedAtStart) return
    // Superwall's paywall for this moment when the build has it, else the paywall of this person's
    // test arm (UnrotPaywall.kt), in hard mode. Closing Superwall's without buying falls back to the
    // native hard paywall, so the wall never comes down unpaid.
    RemoteOrNativePaywall(RemotePaywalls.SETUP_DONE, store, onClosed = { bought -> if (bought) onDone() }, dismissToNative = true) {
        UnrotPaywall(store, minutesADay, onFree = {}, onDone = onDone, hard = true)
    }
}
