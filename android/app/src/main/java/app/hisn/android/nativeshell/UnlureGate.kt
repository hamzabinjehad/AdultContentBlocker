package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.PlusMoments
import app.hisn.android.R

/**
 * The hard paywall's gate (owner, 10 Dec 2026), as on the iPhone (ios/Unrot/UnlureGate.swift):
 * Unlure's app is Unlimited or it is closed while Unlimited does not run — a subscription, its
 * free trial, or a gift month, as the store reports it ([UnrotPlus.active]). Adult blocking is
 * the one exception: the DNS filter and the page checks run with or without it (owner, 15 Dec 2026).
 *
 * The gate sits in front of the whole app (ShellActivity): someone without Unlimited meets the
 * paywall and nothing else. Setup is not gated — its last page is the offer, and closing the
 * offer lands here.
 *
 * One deliberate kindness, as on the iPhone: when the store cannot be reached at all, the paywall
 * offers a 24-hour offline pass ([grantPass]). Nobody is locked out of a phone that cannot pay;
 * the pass is not a purchase and never reopens the paywall for someone who has one.
 */
internal object UnlureGate {
    private const val PREFS = "unlure_gate"
    private const val PASS_UNTIL = "pass_until"
    private const val PASS_MS = 24 * 3_600_000L

    /** The gate exists only where Unlimited is really sold: the Unlure edition, a build with a shop. */
    val applies: Boolean get() = unrotEdition && PlusStores.available && !UnrotPlus.UNLIMITED

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** A granted pass still runs. */
    fun passValid(context: Context): Boolean =
        runCatching { prefs(context).getLong(PASS_UNTIL, 0L) > System.currentTimeMillis() }.getOrDefault(false)

    /** The store could not be reached: a day of benefit of the doubt. */
    fun grantPass(context: Context) {
        prefs(context).edit().putLong(PASS_UNTIL, System.currentTimeMillis() + PASS_MS).apply()
        // Bumped so the gate recomposes and lets the person in.
        UnrotPlus.version.intValue++
    }

    /** Whether the app shows the lock screen instead of itself. */
    fun locked(context: Context): Boolean = applies && !UnrotPlus.active(context) && !passValid(context)
}

/**
 * What a locked Unlure shows: the person's paywall with no way past it but a plan (or Restore),
 * plus the gold banner when a win-back month is waiting (PlusMoments.armWinBack), as on the
 * iPhone's UnlureLockScreen. After a purchase [UnrotPlus.version] bumps and the gate lifts by
 * itself; [UnrotPaywall]'s free exit and done callbacks stay unwired in hard mode.
 */
@Composable
internal fun UnlureHardGate() {
    val context = LocalContext.current
    val store = remember { PlusStores.create() }
    DisposableEffect(store) {
        store?.connect(context)
        onDispose { store?.close() }
    }
    var giftOpen by remember { mutableStateOf(false) }
    // The win-back gift waits behind the gate too — Today is closed to someone locked out.
    val gift = remember(UnrotPlus.version.intValue) { PlusMoments.giftState(context) }
    if (giftOpen) { UnrotGiftScreen(store, onLeave = { giftOpen = false }); return }
    Box(Modifier.fillMaxSize()) {
        RemoteOrNativePaywall(RemotePaywalls.PLUS_PAGE, store, onClosed = { }, dismissToNative = true) {
            UnrotPaywall(store, minutesADay = UnrotAnswers.minutesADay(context), onFree = {}, onDone = {}, hard = true)
        }
        if (gift != PlusMoments.GiftState.NONE) WinBackBanner(gift, Modifier.align(Alignment.TopCenter)) { giftOpen = true }
    }
}

/**
 * The lock screen's gold banner: a waiting win-back month (or its last day), one tap to the gift
 * screen. The iPhone's banner (ios/Unrot/UnlureGate.swift) in this app's pieces — the CTA's own
 * gold gradient and dark ink, so it reads as the one bright thing on the locked page.
 */
@Composable
private fun WinBackBanner(gift: PlusMoments.GiftState, modifier: Modifier, onOpen: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val context = LocalContext.current
    val ends = gift == PlusMoments.GiftState.ENDS_TODAY
    val sub = if (ends) null else stringResource(
        if (PlusMoments.giftKind(context) == PlusTest.Gift.NOCARD) R.string.gift_card_nocard else R.string.gift_card_store)
    val ink = Color(0xFF1C1404)
    Row(
        modifier.statusBarsPadding().padding(horizontal = 22.dp).padding(top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF2D79C), Color(0xFFDBB46A))))
            .drawBehind { drawRect(Brush.verticalGradient(listOf(Color(0x8CFFFFFF), Color.Transparent), endY = 3f)) }
            .clickable(role = Role.Button) { haptics.tap(); onOpen() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(R.drawable.unlure_obj_gift), contentDescription = null, modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(if (ends) R.string.gift_card_end else R.string.gift_card_title),
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold), color = ink)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = ink.copy(alpha = .75f))
        }
        Text("›", color = ink.copy(alpha = .75f), fontSize = 20.sp)
    }
}
