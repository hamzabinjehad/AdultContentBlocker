package app.hisn.android.nativeshell

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

/**
 * Plus, offered once, at the very end of the first run (design/unrot-premium-2026-11-25, screens
 * o_plus and o_free). By now protection is on and the seed is planted, so nobody pays to be
 * protected. The offer uses the person's own number, puts Free and Plus side by side, says when a
 * trial would be charged, and "Continue with Free" is a real button. Saying no leads to one calm
 * screen: Free is theirs for good, and what waits in Plus is shown once.
 *
 * Only what this version really sells is listed. Prices and trial length are the store's own words.
 *
 * @param minutesADay the person's own figure for feeds, from the first run.
 * @param onDone leaves the first run, whatever they chose.
 */
@Composable
internal fun UnrotPlusOffer(minutesADay: Int, onLeave: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val store = remember { PlusStores.create() }
    DisposableEffect(store) {
        store?.connect(context)
        onDispose { store?.close() }
    }
    val offers = store?.offers?.value.orEmpty()
    var picked by rememberSaveable { mutableStateOf(PlusPlan.YEARLY.name) }
    val offer = offers.firstOrNull { it.plan.name == picked } ?: offers.firstOrNull()
    var free by rememberSaveable { mutableStateOf(false) }
    // Bought (or already owned): nothing more to ask.
    val owned = remember(UnrotPlus.version.intValue) { UnrotPlus.active(context) }
    LaunchedEffect(owned) { if (owned) onDone() }
    BackHandler { if (free) free = false else onLeave() }

    val colors = MaterialTheme.colorScheme
    val gold = colors.primary
    Column(
        Modifier.fillMaxSize().unrotBackdrop().statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (free) {
            Eyebrow(stringResource(R.string.plf_eyebrow), gold)
            Text(stringResource(R.string.plf_title), style = MaterialTheme.typography.headlineSmall.storySerif(), color = colors.onSurface,
                modifier = Modifier.semantics { heading() })
            OfferCard {
                listOf(
                    R.drawable.unrot_3d_shield to R.string.plus_free_block, R.drawable.unrot_3d_pause to R.string.plus_free_breathe,
                    R.drawable.unrot_3d_lock to R.string.plus_free_lock, R.drawable.unrot_3d_moon to R.string.plus_free_rules
                ).forEach { (art, text) -> KeptRow(art, stringResource(text), kept = true) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.plf_wait), style = MaterialTheme.typography.titleMedium.storySerif(), color = colors.onSurface,
                    modifier = Modifier.weight(1f).semantics { heading() })
                Text(stringResource(R.string.plf_wait_sub), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            OfferCard {
                KeptRow(R.drawable.unrot_3d_hourglass, stringResource(R.string.plus_rules), kept = false)
                KeptRow(R.drawable.unrot_3d_leaf, stringResource(R.string.plus_soon_sub), kept = false)
            }
            Spacer(Modifier.height(4.dp))
            Button(onClick = { haptics.confirm(); onDone() }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text(stringResource(R.string.plf_go)) }
            TextButton(onClick = { haptics.tap(); free = false }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.plf_again)) }
            return@Column
        }

        Eyebrow(stringResource(R.string.plo_eyebrow), gold)
        Text(stringResource(R.string.plo_title), style = MaterialTheme.typography.headlineSmall.storySerif(), color = colors.onSurface,
            modifier = Modifier.semantics { heading() })
        // Their own number: a year of feeds, in whole days.
        val days = (minutesADay.coerceAtLeast(0) * 365) / 1440
        if (days >= 2) {   // a thin or unmeasured week gives no number worth showing (HonestStart)
            val shape = RoundedCornerShape(22.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(gold.copy(alpha = .12f)).border(1.dp, gold.copy(alpha = .38f), shape)
                    .padding(horizontal = 16.dp, vertical = 14.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(stringResource(R.string.plo_days, days), style = MaterialTheme.typography.headlineMedium.storySerif(), color = gold, maxLines = 1)
                Text(stringResource(R.string.plo_days_body, Usage.formatDuration(minutesADay * 60_000L)),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        // Free and Plus, side by side. Protection is ticked in both columns: it is never for sale.
        OfferCard(pad = 0) {
            CompareRow("", stringResource(R.string.plo_col_free), stringResource(R.string.plo_col_plus), head = true, gold = gold)
            val yes = "✓"
            CompareRow(stringResource(R.string.plo_row_adult), yes, yes, gold = gold)
            CompareRow(stringResource(R.string.plo_row_breathe), yes, yes, gold = gold)
            CompareRow(stringResource(R.string.plo_row_lock), yes, yes, gold = gold)
            CompareRow(stringResource(R.string.plo_row_rules), PlusGate_FREE_RULES.toString(), stringResource(R.string.plo_rules_plus), gold = gold)
            CompareRow(stringResource(R.string.plo_row_trees), "–", stringResource(R.string.plo_soon), gold = gold)
        }
        if (offers.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                offers.forEach { o ->
                    val on = o === offer
                    val shape = RoundedCornerShape(20.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).background(if (on) gold.copy(alpha = .14f) else colors.surfaceContainer)
                            .border(if (on) 1.5.dp else 1.dp, if (on) gold else Color.White.copy(alpha = .07f), shape)
                            .clickable(role = Role.RadioButton) { haptics.tap(); picked = o.plan.name }
                            .semantics { selected = on }.padding(vertical = 12.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(stringResource(when (o.plan) { PlusPlan.YEARLY -> R.string.plus_yearly; PlusPlan.MONTHLY -> R.string.plus_monthly; PlusPlan.LIFETIME -> R.string.plus_lifetime }),
                            style = MaterialTheme.typography.labelMedium, color = if (on) colors.onSurface else colors.onSurfaceVariant)
                        Text(o.price, style = MaterialTheme.typography.titleMedium.storySerif(), color = if (on) gold else colors.onSurface, maxLines = 1)
                        if (o.trialDays > 0) Text(stringResource(R.string.plus_trial_days, o.trialDays), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            // When a trial would be charged, in the store's own price. No surprise on day one.
            offer?.takeIf { it.trialDays > 0 }?.let { o ->
                Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    TrialStop(stringResource(R.string.plo_trial_today), stringResource(R.string.plo_trial_today_sub), lit = true, gold = gold, modifier = Modifier.weight(1f))
                    TrialStop(stringResource(R.string.plo_trial_day, o.trialDays), stringResource(R.string.plo_trial_pay_sub, o.price), lit = false, gold = gold, modifier = Modifier.weight(1f))
                }
            }
            Button(
                onClick = { haptics.confirm(); val activity = context.activity(); if (activity != null && offer != null) store?.buy(activity, offer) },
                enabled = offer != null, modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text(if ((offer?.trialDays ?: 0) > 0) stringResource(R.string.plus_start_trial, offer?.trialDays ?: 0) else stringResource(R.string.plus_start))
            }
        } else {
            Text(stringResource(if (store == null || store.reachable.value.not()) R.string.plus_no_store else R.string.plus_loading),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        // A real button, the same size as the offer's: saying no is as easy as saying yes.
        FilledTonalButton(onClick = { haptics.tap(); free = true }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text(stringResource(R.string.plo_free)) }
        Text(stringResource(R.string.plus_note), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/** How many waits or limits Free keeps; the same number [app.hisn.core.PlusGate] enforces. */
private const val PlusGate_FREE_RULES = 3

@Composable
private fun Eyebrow(text: String, gold: Color) {
    Text(text.uppercase(appLocale()), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, color = gold)
}

@Composable
private fun OfferCard(pad: Int = 4, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = pad.dp)) { content() }
}

@Composable
private fun CompareRow(label: String, free: String, plus: String, head: Boolean = false, gold: Color) {
    val colors = MaterialTheme.colorScheme
    val said = if (head) "" else "$label. ${stringResource(R.string.plo_col_free)}: ${spoken(free)}. ${stringResource(R.string.plo_col_plus)}: ${spoken(plus)}"
    Row(
        Modifier.fillMaxWidth().then(if (head) Modifier else Modifier.semantics(mergeDescendants = true) { contentDescription = said }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.weight(1f).padding(start = 14.dp, top = 11.dp, bottom = 11.dp, end = 6.dp))
        Text(if (head) free.uppercase(appLocale()) else free, style = if (head) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
        Box(Modifier.width(84.dp).background(gold.copy(alpha = .09f)).padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
            Text(if (head) plus.uppercase(appLocale()) else plus, style = if (head) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold, color = gold, textAlign = TextAlign.Center)
        }
    }
}

/** A tick is read out as a word. */
@Composable
private fun spoken(cell: String): String = if (cell == "✓") stringResource(R.string.plo_yes) else cell

@Composable
private fun TrialStop(title: String, sub: String, lit: Boolean, gold: Color, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.size(14.dp).background(if (lit) gold else MaterialTheme.colorScheme.surfaceVariant, CircleShape))
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun KeptRow(art: Int, text: String, kept: Boolean) {
    Row(
        Modifier.fillMaxWidth().alpha(if (kept) 1f else .62f).padding(horizontal = 12.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Float3D(art, 40.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (kept) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        else Image(painterResource(R.drawable.unrot_3d_lock), contentDescription = null, modifier = Modifier.size(24.dp))
    }
}

private fun Context.activity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}
