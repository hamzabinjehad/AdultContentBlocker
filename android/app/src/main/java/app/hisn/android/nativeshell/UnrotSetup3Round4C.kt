package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.delay

/*
 * Setup, fourth round (builder C, prototype v120): the picture of the Android screen before each
 * permission, and the shared pieces of the chapter cards, the films, the Plus offer and the living
 * background. Unlure only.
 */

// ───────────────────────────── The screen that opens next ─────────────────────────────

/**
 * A bottom sheet shown before Android's own screen opens, with a drawn copy of it.
 * [kind] "dns": Android's VPN consent dialog ("Connection request", Cancel / OK); OK lights gold.
 * [kind] "accessibility": Android's Accessibility list; the Unlure row lights gold and its switch flips.
 */
@Composable
internal fun S3SwitchSheet(kind: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val reduce = LocalReduceMotion.current
    var lit by remember { mutableStateOf(reduce) }
    var flipped by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { if (!reduce) { delay(450); lit = true; delay(650); flipped = true } }
    val rise = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(350, easing = CubicBezierEasing(.2f, .8f, .2f, 1f))) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0x99000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .systemBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 24.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                Modifier.widthIn(max = 440.dp).fillMaxWidth()
                    .graphicsLayer { alpha = rise.value; translationY = (1f - rise.value) * 40.dp.toPx() }
                    .clip(RoundedCornerShape(26.dp)).background(Color(0xFF161513))
                    .drawWithContent { drawContent(); drawRoundRect(S3Gold.copy(alpha = .3f), cornerRadius = CornerRadius(26.dp.toPx()), style = Stroke(1.dp.toPx())) }
                    // Taps inside the card never reach the scrim.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 12.dp)
            ) {
                S3Label(stringResource(R.string.s3_sh_eyebrow), color = S3Gold)
                val spoken = stringResource(if (kind == "dns") R.string.s3_sh_vpn_spoken else R.string.s3_sh_acc_spoken)
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
                    if (kind == "dns") SheetVpnPicture(lit, flipped) else SheetSettingsPicture(lit, flipped)
                }
                Text(stringResource(if (kind == "dns") R.string.s3_sh_vpn_line else R.string.s3_sh_acc_line),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = S3Ink2,
                    modifier = Modifier.padding(top = 10.dp))
                Spacer(Modifier.height(16.dp))
                PillButton(text = stringResource(R.string.s3_sh_open), onClick = onOpen, enabled = true, onGreen = false)
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.s3_sh_not_now), color = S3Ink2) }
            }
        }
    }
}

private val SheetScreen = Color(0xFF1B1B1F)
private val SheetRow = Color(0xFF232127)
private val SheetRowLit = Color(0xFF2B2930)
private val SheetText = Color(0xFFE6E1E5)
private val SheetFaint = Color(0xFF938F99)
private val SheetBar = Color(0xFF3A3840)

/** Android's VPN consent dialog, drawn: its title, two lines standing for its text, Cancel and OK. */
@Composable
private fun SheetVpnPicture(lit: Boolean, pressed: Boolean) {
    val glow by animateFloatAsState(if (lit) 1f else 0f, tween(500), label = "ok lit")
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(300), label = "ok press")
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF0E0E10)).padding(vertical = 16.dp, horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(SheetRowLit).padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 8.dp)) {
            Text(stringResource(R.string.s3_sh_vpn_title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), color = SheetText)
            Spacer(Modifier.height(10.dp))
            listOf(.92f, .84f, .55f).forEach { w -> Box(Modifier.padding(bottom = 6.dp).fillMaxWidth(w).height(7.dp).clip(CircleShape).background(SheetBar)) }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.s3_sh_cancel), style = MaterialTheme.typography.labelLarge, color = SheetFaint, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                Text(stringResource(R.string.s3_sh_ok), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = androidx.compose.ui.graphics.lerp(Color(0xFFD0BCFF), Color(0xFF1C1404), press),
                    modifier = Modifier
                        .drawBehind {
                            val r = CornerRadius(size.height / 2)
                            if (press > 0f) drawRoundRect(S3Gold.copy(alpha = press), cornerRadius = r)
                            if (glow > 0f) {
                                drawRoundRect(S3Gold.copy(alpha = .35f * glow), topLeft = Offset(-6.dp.toPx(), -6.dp.toPx()),
                                    size = androidx.compose.ui.geometry.Size(size.width + 12.dp.toPx(), size.height + 12.dp.toPx()), cornerRadius = CornerRadius(size.height), style = Stroke(6.dp.toPx()))
                                drawRoundRect(S3Gold.copy(alpha = .9f * glow), cornerRadius = r, style = Stroke(2.dp.toPx()))
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }
}

/** Android's Accessibility list, drawn: "‹ Settings", the title, three rows; the middle one is Unlure. */
@Composable
private fun SheetSettingsPicture(lit: Boolean, on: Boolean) {
    val glow by animateFloatAsState(if (lit) 1f else 0f, tween(500), label = "row lit")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SheetScreen).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)) {
        Text(stringResource(R.string.s3_sh_settings), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = SheetFaint)
        Text(stringResource(R.string.s3_sh_acc_title), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Normal), color = SheetText, modifier = Modifier.padding(top = 4.dp))
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SheetBlankRow(.38f)
            Row(
                Modifier.fillMaxWidth().height(46.dp)
                    .drawBehind {
                        if (glow > 0f) drawRoundRect(S3Gold.copy(alpha = .22f * glow), topLeft = Offset(-5.dp.toPx(), -5.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(size.width + 10.dp.toPx(), size.height + 10.dp.toPx()), cornerRadius = CornerRadius(16.dp.toPx()))
                    }
                    .clip(RoundedCornerShape(12.dp)).background(SheetRowLit)
                    .drawWithContent { drawContent(); if (glow > 0f) drawRoundRect(S3Gold.copy(alpha = .9f * glow), cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(2.dp.toPx())) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(Brush.radialGradient(listOf(S3Gold2, Color(0xFFB8914A)))), contentAlignment = Alignment.Center) {
                    Text("U", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp), color = Color(0xFF1C1404))
                }
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp), color = SheetText, modifier = Modifier.weight(1f))
                S3Toggle(on)
            }
            SheetBlankRow(.52f)
        }
    }
}

@Composable
private fun SheetBlankRow(bar: Float) {
    Row(Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(12.dp)).background(SheetRow).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(SheetBar))
        Box(Modifier.fillMaxWidth(bar).height(8.dp).clip(RoundedCornerShape(4.dp)).background(SheetBar))
    }
}

// ───────────────────────────── Chapter cards ─────────────────────────────

/** The clear jar for each part: a seed, cracked, sealed with gold, growing, a tree. */
private val S3ChapterJars = listOf(R.drawable.unlure_jar3_seed, R.drawable.unlure_jar3_cracked, R.drawable.unlure_jar3_gold, R.drawable.unlure_jar3_sapling, R.drawable.unlure_jar3_tree)

/** The words on the five-dot rail; part 2 reads "The cost" as the prototype does. */
private val S3ChapterRail = listOf(R.string.sp_rail_1, R.string.s3_rail_2, R.string.sp_rail_3, R.string.sp_rail_4, R.string.sp_rail_5)

/** The lines under each part's title (part 1 and 4 have their own round-4 wording). */
private val S3ChapterLines = listOf(R.string.s3_ch1_line, R.string.sp_ch_2_line, R.string.sp_ch_3_line, R.string.s3_ch4_line, R.string.sp_ch_5_line)

/**
 * The page between two parts of the long setup (prototype `chapter()`): the jar in its new state,
 * floating under the part's lamp, the brass plaque with the person's name and the day the seed was
 * planted pulled up over its base, the part's title and line, and the five-part rail. It goes on by
 * itself after 2.6 s, or at a tap.
 */
@Composable
internal fun S3ChapterCard(part: Int, name: String, onNext: () -> Unit) {
    val n = part.coerceIn(1, 5)
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val rise = remember(n) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(n) {
        haptics.tap()
        rise.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        // Long enough to read two short lines; TalkBack users go on with a tap instead.
        delay(2600)
        onNext()
    }
    val float = if (reduce) .5f else s3Breath(3200)
    val title = stringResource(SetupParts.titles[n - 1])
    val go = stringResource(R.string.sp_tap)
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = go, onClick = onNext)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        // 300dp where the phone is tall enough; smaller phones keep the words and the rail on screen.
        val jar = minOf(300.dp, (maxHeight - 290.dp).coerceAtLeast(170.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // The plaque is pulled up over the jar's base: the stage reports a shorter height than it draws.
            SetupStage(Modifier.size(jar).layout { m, c -> val p = m.measure(c); val pull = (jar * .10f).roundToPx(); layout(p.width, p.height - pull) { p.place(0, 0) } }, tint = SetupParts.lamps[n - 1]) {
                Jar3(S3ChapterJars[n - 1], jar, Modifier.graphicsLayer {
                    alpha = rise.value
                    val s = .94f + .06f * rise.value; scaleX = s; scaleY = s
                    translationY = (1f - rise.value) * 24.dp.toPx() - 5.dp.toPx() * (float - .5f) * 2f
                })
            }
            S3NamePlaque(if (n == 1) "" else name.trim(), Modifier.graphicsLayer { alpha = rise.value })
            Text(title, style = MaterialTheme.typography.headlineLarge.storySerif().copy(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal),
                color = S3Ink, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp).semantics { heading() }.graphicsLayer { alpha = rise.value })
            Text(stringResource(S3ChapterLines[n - 1]), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 22.sp), color = S3Ink2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp).widthIn(max = 280.dp).graphicsLayer { alpha = rise.value })
            Spacer(Modifier.height(24.dp))
            S3PartRail(n)
            Text(go, style = MaterialTheme.typography.labelMedium, color = S3Ink3, modifier = Modifier.padding(top = 22.dp).clearAndSetSemantics {})
        }
    }
}

/** The brass plaque: the name in serif when it is known, and "PLANTED 3 DEC" under it. */
@Composable
internal fun S3NamePlaque(name: String, modifier: Modifier = Modifier) {
    Column(
        modifier.widthIn(min = 140.dp).clip(RoundedCornerShape(9.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF3DFA8), Color(0xFFC99A45), Color(0xFF8E6526))))
            .drawWithContent { drawContent(); drawRect(Brush.verticalGradient(listOf(Color(0xCCFFFAE6), Color.Transparent), endY = 1.5.dp.toPx())) }
            .padding(horizontal = 18.dp, vertical = 7.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (name.isNotEmpty()) Text(name, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 16.sp, letterSpacing = .6.sp, fontWeight = FontWeight.Medium),
            color = Color(0xFF4A3410), maxLines = 1)
        Text(stringResource(R.string.s3_planted_on, s3DayShort()).uppercase(appLocale()),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF4A3410), maxLines = 1)
    }
}

/** Five dots on one line: the parts behind you are gold, this one glows, the rest wait. */
@Composable
private fun S3PartRail(now: Int) {
    val spoken = stringResource(R.string.sp_rail_spoken, now, 5)
    Box(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        Canvas(Modifier.fillMaxWidth().padding(horizontal = 36.dp).height(13.dp)) {
            val y = size.height / 2
            drawLine(Color.White.copy(alpha = .12f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
            drawLine(S3Gold, Offset(0f, y), Offset(size.width * (now - 1) / 4f, y), 1.5.dp.toPx())
        }
        Row(Modifier.fillMaxWidth()) {
            S3ChapterRail.forEachIndexed { i, label ->
                val state = when { i + 1 < now -> 0; i + 1 == now -> 1; else -> 2 }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(13.dp).drawBehind {
                        if (state == 1) {
                            drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .5f), Color.Transparent)), radius = size.minDimension * 1.1f)
                            drawCircle(S3Gold.copy(alpha = .22f), radius = size.minDimension / 2 + 4.dp.toPx())
                        }
                        drawCircle(if (state == 2) S3Stone else S3Gold)
                        if (state == 2) drawCircle(Color.White.copy(alpha = .18f), style = Stroke(1.5.dp.toPx()))
                    })
                    Text(stringResource(label), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = if (state == 1) FontWeight.SemiBold else FontWeight.Normal),
                        color = when (state) { 1 -> S3Gold2; 0 -> S3Ink2; else -> S3Ink3 }, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }
}

// ───────────────────────────── Unlure Plus, at the end of setup ─────────────────────────────

/**
 * The Plus offer in the prototype's look: the brass key on a lit stage, one gold-edged plan card that
 * leads with Yearly (a quiet chip switches to the other plans the store sells), the trial told day by
 * day, one gold button, "Not now". Every price, trial length and plan comes from the store's own
 * offers; with no offer there is no price, only "Price set at launch". No reminder is scheduled in
 * code, so the page does not promise one.
 */
@Composable
internal fun ColumnScope.S3PlusOfferBody(
    offers: List<PlusOffer>, offer: PlusOffer?, status: String?,
    onPick: (PlusPlan) -> Unit, onBuy: () -> Unit, onNotNow: () -> Unit
) {
    val haptics = rememberHisnHaptics()
    val float = s3Breath(4200)
    Text(stringResource(R.string.s3_plus_eyebrow).uppercase(appLocale()), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 3.8.sp, fontWeight = FontWeight.Medium),
        color = S3Gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 18.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        SetupStage(Modifier.size(150.dp)) {
            Image(painterResource(R.drawable.unlure_obj_key), contentDescription = null,
                modifier = Modifier.size(96.dp).graphicsLayer { translationY = -4.dp.toPx() * (float - .5f) * 2f })
        }
    }
    S3Title(stringResource(R.string.s3_plus_title), stringResource(R.string.s3_plus_title_em), center = true)
    S3Sub(stringResource(R.string.s3_plus_free_line), center = true)
    // One plan card, gold-edged. Yearly leads; the chip moves to the next plan the store sells.
    val shown = offer
    val planName = stringResource(when (shown?.plan ?: PlusPlan.YEARLY) { PlusPlan.YEARLY -> R.string.plus_yearly; PlusPlan.MONTHLY -> R.string.plus_monthly; PlusPlan.WEEKLY -> R.string.pw_weekly; PlusPlan.LIFETIME -> R.string.plus_lifetime })
    val terms = when {
        shown == null -> stringResource(R.string.s3_plus_price_later)
        else -> {
            val price = stringResource(when (shown.plan) { PlusPlan.YEARLY -> R.string.plus_price_year; PlusPlan.MONTHLY -> R.string.plus_price_month; PlusPlan.WEEKLY -> R.string.pw_price_week; PlusPlan.LIFETIME -> R.string.plus_price_once }, shown.price)
            if (shown.trialDays > 0) stringResource(R.string.s3_plus_trial_then, shown.trialDays, price) else price
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp).s3Lit(18.dp, selected = true).padding(horizontal = 15.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(planName, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), color = S3Ink)
            Text(terms, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = S3Ink2)
        }
        if (offers.size > 1 && shown != null) {
            val nextOffer = offers[(offers.indexOf(shown) + 1) % offers.size]
            val nextName = stringResource(when (nextOffer.plan) { PlusPlan.YEARLY -> R.string.plus_yearly; PlusPlan.MONTHLY -> R.string.plus_monthly; PlusPlan.WEEKLY -> R.string.pw_weekly; PlusPlan.LIFETIME -> R.string.plus_lifetime })
            Text(stringResource(R.string.s3_plus_instead, nextName), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp), color = S3Gold2,
                modifier = Modifier.clip(CircleShape).background(S3Gold.copy(alpha = .10f))
                    .drawWithContent { drawContent(); drawRoundRect(S3Gold.copy(alpha = .35f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx())) }
                    .clickable(role = Role.Button) { haptics.tick(); onPick(nextOffer.plan) }
                    .heightIn(min = 36.dp).padding(horizontal = 12.dp, vertical = 9.dp))
        }
    }
    // The trial, day by day, only when the store really offers one.
    if (shown != null && shown.trialDays > 0) {
        Column(Modifier.fillMaxWidth().s3Lit(18.dp).padding(horizontal = 15.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TrialDay(stringResource(R.string.plo_trial_today), stringResource(R.string.s3_plus_today))
            TrialDay(stringResource(R.string.plo_trial_day, shown.trialDays), stringResource(R.string.s3_plus_charge, shown.price))
        }
    }
    if (status != null) Text(status, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(6.dp))
    PillButton(
        text = if (shown != null && shown.trialDays > 0) stringResource(R.string.s3_plus_try, shown.trialDays) else stringResource(R.string.plus_start),
        onClick = { haptics.confirm(); onBuy() }, enabled = shown != null, onGreen = false
    )
    TextButton(onClick = { haptics.tap(); onNotNow() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.s3_sh_not_now), color = S3Ink2) }
    Text(stringResource(R.string.s3_plus_cancel), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = S3Ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun TrialDay(day: String, line: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(top = 5.dp).size(11.dp).drawBehind {
            drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .55f), Color.Transparent)), radius = size.minDimension)
            drawCircle(S3Gold)
        })
        Column {
            Text(day, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium), color = S3Ink)
            Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), color = S3Ink2)
        }
    }
}

// ───────────────────────────── Film 1: an adult page closes ─────────────────────────────

private const val AF_W = 196
private const val AF_H = 344
private const val AF_IN_W = 343
private const val AF_IN_H = 602
private const val AF_LOOP = 8400
private const val AF_DOTS = "••••••••.com"

private fun afRamp(from: Float, to: Float, x: Float): Float { val c = ((x - from) / (to - from)).coerceIn(0f, 1f); return c * c * (3f - 2f * c) }

/**
 * The adult-page film (prototype `film('adult')`, timings from `runFilm`): the address types at 90 ms a
 * character, the load bar fills to 62% over 1.1 s, Unlure's closed page arrives at 2.6 s with the
 * person's own reason in quotes (only when they have written one), the browser leaves at 3.2 s, and at
 * 5.4 s the brass lock says what is kept: nothing. "Protected" pulses on the frame with two soft rings
 * half a second apart. One loop is 8.4 s. Returns the legend line that is happening, 0..2.
 */
@Composable
internal fun S3AdultFilm(reason: String): Int {
    val reduce = LocalReduceMotion.current
    val loop = rememberInfiniteTransition(label = "adult film")
    val clock by loop.animateFloat(0f, AF_LOOP.toFloat(), infiniteRepeatable(tween(AF_LOOP, easing = LinearEasing)), label = "ms")
    val ms = if (reduce) 4200f else clock
    val step = if (ms < 2600f) 0 else if (ms < 5400f) 1 else 2
    val shape = RoundedCornerShape(30.dp)
    val shielded = if (reduce) 1f else afRamp(2600f, 3000f, ms) * (1f - afRamp(8000f, 8300f, ms))
    val protectedWord = stringResource(R.string.s3_film_protected)
    Box(Modifier.fillMaxWidth().height((AF_H + 22).dp).clearAndSetSemantics { }, contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.padding(bottom = 4.dp).width(AF_W.dp).height(AF_H.dp)) {
            // Two soft rings leave the frame half a second apart when the page is closed.
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .12f + .10f * shielded), Color.Transparent), radius = size.height * .8f), size.height * .8f)
                if (!reduce) for (start in floatArrayOf(2600f, 3100f)) {
                    val t = (ms - start) / 1600f
                    if (t in 0f..1f) {
                        val e = 1f - (1f - t) * (1f - t)
                        val s = 1f + .18f * e
                        val w = size.width * s; val h = size.height * s
                        drawRoundRect(S3Gold.copy(alpha = .9f * (1f - e)), Offset((size.width - w) / 2, (size.height - h) / 2), androidx.compose.ui.geometry.Size(w, h),
                            CornerRadius(36.dp.toPx() * s), style = Stroke(2.dp.toPx()))
                    }
                }
            }
            Box(Modifier.matchParentSize().unrotFrame(shape).clip(shape).background(Color(0xFF0B0B0D))
                .drawWithContent { drawContent(); if (shielded > 0f) drawRoundRect(S3Gold.copy(alpha = .35f * shielded), cornerRadius = CornerRadius(30.dp.toPx()), style = Stroke(2.dp.toPx())) }) {
                Box(Modifier.align(Alignment.Center).requiredSize(AF_IN_W.dp, AF_IN_H.dp).graphicsLayer {
                    scaleX = AF_W / AF_IN_W.toFloat(); scaleY = scaleX
                    alpha = if (reduce) 1f else afRamp(0f, 250f, ms) * (1f - afRamp(8100f, 8400f, ms))
                }) { AdultFilmScenes(ms, reduce, reason) }
            }
            // The "Protected" mark, pinned to the top edge of the phone.
            if (shielded > 0f) Row(
                Modifier.align(Alignment.TopCenter).offset(y = (-14).dp)
                    .graphicsLayer { alpha = shielded; val s = .8f + .2f * shielded; scaleX = s; scaleY = s; translationY = (1f - shielded) * 10.dp.toPx() }
                    .clip(CircleShape).background(Color(0xEB14110A))
                    .drawWithContent { drawContent(); drawRoundRect(S3Gold.copy(alpha = .6f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx())) }
                    .padding(start = 4.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Image(painterResource(R.drawable.unlure_obj_shield), contentDescription = null, modifier = Modifier.size(26.dp))
                Text(protectedWord, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = S3Gold2)
            }
        }
    }
    return step
}

/** The three scenes of the adult film at the app's real size: the browser, Unlure's closed page, the lock. */
@Composable
private fun AdultFilmScenes(ms: Float, reduce: Boolean, reason: String) {
    val typed = if (reduce) AF_DOTS.length else (ms / 90f).toInt().coerceIn(0, AF_DOTS.length)
    val typedAt = AF_DOTS.length * 90f
    val loadT = ((ms - typedAt) / 1100f).coerceIn(0f, 1f)
    val load = .62f * loadT * loadT   // ease-in, as the prototype's bar
    val real = if (reduce) 1f else afRamp(2600f, 3000f, ms)
    val browserGone = if (reduce) 1f else afRamp(3200f, 3500f, ms)
    val lock = if (reduce) 0f else afRamp(5400f, 5800f, ms)
    Box(Modifier.fillMaxSize().background(Color(0xFF101012))) {
        if (browserGone < 1f) Column(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - browserGone }) {
            Box(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 30.dp).height(46.dp)
                .background(Color.White.copy(alpha = .09f), RoundedCornerShape(23.dp)), contentAlignment = Alignment.CenterStart) {
                Text(AF_DOTS.take(typed), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, letterSpacing = 1.sp), color = S3Ink2, maxLines = 1,
                    modifier = Modifier.padding(horizontal = 20.dp))
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth(load.coerceAtLeast(.0001f)).height(3.dp).background(S3Gold.copy(alpha = .8f)))
            // The page that never arrives: blank grey blocks, nothing of it drawn.
            Column(Modifier.padding(22.dp).graphicsLayer { alpha = .5f * (load / .62f) }, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.fillMaxWidth().height(170.dp).background(Color.White.copy(alpha = .06f), RoundedCornerShape(14.dp)))
                Box(Modifier.fillMaxWidth(.8f).height(14.dp).background(Color.White.copy(alpha = .06f), RoundedCornerShape(7.dp)))
                Box(Modifier.fillMaxWidth(.6f).height(14.dp).background(Color.White.copy(alpha = .06f), RoundedCornerShape(7.dp)))
            }
        }
        if (real > 0f) Column(
            Modifier.fillMaxSize().graphicsLayer { alpha = real * (1f - lock); translationY = (1f - real) * 60.dp.toPx() }.background(Color(0xFF060607)).drawBehind {
                val c = Offset(size.width / 2f, size.height * .35f)
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .18f), Color.Transparent), center = c, radius = size.width * .7f), size.width * .7f, c)
            }.padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null, modifier = Modifier.size(122.dp))
            Text(stringResource(R.string.block_page_title), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Normal),
                color = S3Ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
            // The person's own reason, in quotes, only when they have really written one.
            val said = reason.trim()
            Text(if (said.isNotEmpty()) stringResource(R.string.personal_quote, said) else stringResource(R.string.demo_0_wave),
                style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
                color = if (said.isNotEmpty()) S3Gold2 else S3Ink2, textAlign = TextAlign.Center, maxLines = 3,
                modifier = Modifier.padding(top = 12.dp))
            Box(Modifier.padding(top = 30.dp).height(54.dp).widthIn(min = 170.dp).clip(CircleShape).background(S3Gold), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.block_breathe), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFF1C1404),
                    modifier = Modifier.padding(horizontal = 34.dp))
            }
        }
        if (lock > 0f) Column(
            Modifier.fillMaxSize().graphicsLayer { alpha = lock }.background(Color(0xFF060607)).padding(horizontal = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Image(painterResource(R.drawable.unlure_obj_lock), contentDescription = null, modifier = Modifier.size(104.dp))
            Text(stringResource(R.string.s3_film_saved), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 29.sp, lineHeight = 37.sp, fontWeight = FontWeight.Normal),
                color = S3Ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp))
            Text(stringResource(R.string.s3_film_saved_sub), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp), color = S3Ink3, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp))
        }
    }
}

/** The apps the breath film names in turn (prototype `runFilm`): names only, no logos. */
internal val S3BreathApps = listOf("YouTube", "Instagram", "Snapchat", "TikTok")

// ───────────────────────────── The living background ─────────────────────────────

/** The lamp tint for each part (prototype TINT): warm gold, ember, moss, green-gold, gold. */
private val S3LivingTints = longArrayOf(0xFFE7C684, 0xFFD66E56, 0xFF8CC48A, 0xFFC4D084, 0xFFF4D08A)
private const val LV_W = 375f
private const val LV_DUST = 24
private const val LV_TAPS = 4
private const val LV_STEPS = 16

/**
 * One living background for the whole setup (prototype `bgc` canvas): three soft fields of light on
 * their own slow paths, 24 specks of dust on a turning current, now and then a firefly, a glow where
 * the screen was last tapped, and a gust through the dust on each page change, tinted per part.
 * It is remembered once above the pages, so it never restarts between them. Nothing is allocated per
 * frame: the state lives in float arrays, the glows reuse two brushes and a small cache of tints.
 * With reduced motion it draws nothing and the page keeps its still wash.
 */
/** Off while the cost of the moving background is measured (3 Dec). */
internal var S3LivingOn = true

internal class S3Living(seed: Int) {
    internal val frame = mutableLongStateOf(0L)
    private val rnd = kotlin.random.Random(seed)
    private fun r(a: Float, b: Float) = a + rnd.nextFloat() * (b - a)
    private fun newWave(into: FloatArray, at: Int) {
        into[at] = r(.03f, .09f); into[at + 1] = r(.08f, .19f); into[at + 2] = r(.2f, .37f)
        into[at + 3] = r(0f, 6.283f); into[at + 4] = r(0f, 6.283f); into[at + 5] = r(0f, 6.283f)
    }
    private fun wave(w: FloatArray, at: Int, t: Float): Float =
        kotlin.math.sin(t * w[at] + w[at + 3]) + .6f * kotlin.math.sin(t * w[at + 1] + w[at + 4]) + .3f * kotlin.math.sin(t * w[at + 2] + w[at + 5])

    private var t = 0f
    private var protoH = 812f
    // Fields: base x, y (0..1) and radius; four waves each (x, y, r, alpha).
    private val fieldBase = floatArrayOf(.5f, .3f, 250f, .22f, .68f, 190f, .8f, .78f, 170f)
    private val fieldWaves = FloatArray(3 * 4 * 6).also { w -> repeat(12) { newWave(w, it * 6) } }
    private val flow = FloatArray(3 * 6).also { w -> repeat(3) { newWave(w, it * 6) } }
    // Dust: x, y, z, vx, vy; a twinkle wave each.
    private val dust = FloatArray(LV_DUST * 5).also { d -> repeat(LV_DUST) { d[it * 5] = r(0f, LV_W); d[it * 5 + 1] = r(0f, 812f); d[it * 5 + 2] = rnd.nextFloat() } }
    private val dustTw = FloatArray(LV_DUST * 6).also { w -> repeat(LV_DUST) { newWave(w, it * 6) } }
    // Taps: x, y, age (s); age < 0 is empty.
    private val taps = FloatArray(LV_TAPS * 3).also { a -> repeat(LV_TAPS) { a[it * 3 + 2] = -1f } }
    private var tapAt = 0
    // The firefly: active, t, life, x0, x1, y, amp; its own wave.
    private val fly = FloatArray(7)
    private val flyWave = FloatArray(6)
    private var nextFly = r(14f, 28f)
    private var breath = 0f
    private var nextBreath = r(16f, 30f)
    private var gust = 0f
    private var gustDir = 1f
    // The tint: from part, to part, how far between; the tints are cached in LV_STEPS + 1 filters.
    private var tintFrom = 0
    private var tintTo = 0
    private var tintMix = 1f
    private var filters: Array<androidx.compose.ui.graphics.ColorFilter> = tintFilters(0, 0)
    private val soft = Brush.radialGradient(0f to Color.White, .55f to Color.White.copy(alpha = .35f), 1f to Color.Transparent, center = Offset.Zero, radius = 1f)
    private val point = Brush.radialGradient(0f to Color.White, 1f to Color.Transparent, center = Offset.Zero, radius = 1f)
    private val hot = Brush.radialGradient(0f to Color(0xFFFFF0C4), .3f to Color(0x55FFF0C4), 1f to Color.Transparent, center = Offset.Zero, radius = 1f)

    private fun tintFilters(a: Int, b: Int) = Array(LV_STEPS + 1) {
        androidx.compose.ui.graphics.ColorFilter.tint(androidx.compose.ui.graphics.lerp(Color(S3LivingTints[a]), Color(S3LivingTints[b]), it / LV_STEPS.toFloat()), androidx.compose.ui.graphics.BlendMode.Modulate)
    }

    fun part(p: Int) {
        val to = p.coerceIn(0, S3LivingTints.size - 1)
        if (to == tintTo) return
        // Start from where the tint is now (rounded to the nearest cached step).
        tintFrom = if (tintMix >= .5f) tintTo else tintFrom
        tintTo = to; tintMix = 0f
        filters = tintFilters(tintFrom, tintTo)
    }

    fun gust(forward: Boolean) { gust = 1f; gustDir = if (forward) 1f else -1f }

    /** A tap at [x], [y] in pixels of the drawn area, with the area's width [w]. */
    fun tap(x: Float, y: Float, w: Float) {
        if (w <= 0f) return
        val k = LV_W / w
        val px = x * k; val py = y * k
        val i = tapAt; tapAt = (tapAt + 1) % LV_TAPS
        taps[i * 3] = px; taps[i * 3 + 1] = py; taps[i * 3 + 2] = 0f
        for (d in 0 until LV_DUST) {
            val dx = dust[d * 5] - px; val dy = dust[d * 5 + 1] - py
            val q = kotlin.math.sqrt(dx * dx + dy * dy)
            if (q < 150f && q > 1f) { val f = (1f - q / 150f) * 1.1f; dust[d * 5 + 3] += dx / q * f; dust[d * 5 + 4] += dy / q * f }
        }
    }

    /** Moves everything on by [dt] seconds. */
    fun advance(dt: Float) {
        t += dt
        tintMix = (tintMix + dt / 1.2f).coerceAtMost(1f)
        nextBreath -= dt; if (nextBreath < 0f) { breath = 1f; nextBreath = r(20f, 40f) }
        breath = (breath - dt * .14f).coerceAtLeast(0f)
        gust = (gust - dt * 1.1f).coerceAtLeast(0f)
        for (i in 0 until LV_TAPS) if (taps[i * 3 + 2] >= 0f) { taps[i * 3 + 2] += dt; if (taps[i * 3 + 2] >= 1.3f) taps[i * 3 + 2] = -1f }
        for (i in 0 until LV_DUST) {
            val o = i * 5
            val x = dust[o]; val y = dust[o + 1]; val z = dust[o + 2]
            val ang = (wave(flow, 0, t * .22f + y * .004f) + wave(flow, 6, t * .17f + x * .005f)) * 1.3f + wave(flow, 12, t * .08f) * .8f
            val sp = 1.6f + z * 4.4f
            dust[o + 3] += (kotlin.math.cos(ang) * sp - dust[o + 3]) * dt * .7f - gustDir * gust * dt * (14f + z * 30f)
            dust[o + 4] += (kotlin.math.sin(ang) * sp - 2f - dust[o + 4]) * dt * .7f
            var nx = x + dust[o + 3] * dt; var ny = y + dust[o + 4] * dt
            if (nx < -12f) nx = LV_W + 10f; if (nx > LV_W + 12f) nx = -10f
            if (ny < -12f) ny = protoH + 10f; if (ny > protoH + 12f) ny = -10f
            dust[o] = nx; dust[o + 1] = ny
        }
        nextFly -= dt
        if (fly[0] == 0f && nextFly < 0f) {
            val left = rnd.nextBoolean()
            fly[0] = 1f; fly[1] = 0f; fly[2] = r(10f, 15f); fly[3] = if (left) -20f else LV_W + 20f; fly[4] = if (left) LV_W + 20f else -20f
            fly[5] = r(.15f, .8f) * protoH; fly[6] = r(30f, 90f); newWave(flyWave, 0)
        }
        if (fly[0] == 1f) { fly[1] += dt; if (fly[1] >= fly[2]) { fly[0] = 0f; nextFly = r(22f, 48f) } }
    }

    private fun filter(): androidx.compose.ui.graphics.ColorFilter = filters[(tintMix * LV_STEPS).toInt().coerceIn(0, LV_STEPS)]
    private fun tint(): Color = androidx.compose.ui.graphics.lerp(Color(S3LivingTints[tintFrom]), Color(S3LivingTints[tintTo]), tintMix)

    private fun DrawScope.glow(brush: Brush, x: Float, y: Float, radius: Float, alpha: Float, cf: androidx.compose.ui.graphics.ColorFilter?) {
        if (alpha <= .002f || radius <= 0f) return
        withTransform({ translate(x, y); scale(radius, radius, Offset.Zero) }) {
            drawCircle(brush, radius = 1f, center = Offset.Zero, alpha = alpha.coerceAtMost(1f), colorFilter = cf)
        }
    }

    /** Draws the background into this scope; [strength] 1 on the dark page, less on a light one. */
    fun draw(scope: DrawScope, strength: Float) = with(scope) {
        if (!S3LivingOn) return
        frame.longValue   // read, so each new frame redraws (draw phase only)
        val w = size.width; if (w <= 0f) return@with
        val k = w / LV_W
        protoH = size.height / k
        val cf = filter()
        val col = tint()
        val br = if (breath > 0f) kotlin.math.sin((1f - breath) * kotlin.math.PI.toFloat()) else 0f
        for (i in 0 until 3) {
            val wb = i * 24
            val x = (fieldBase[i * 3] + wave(fieldWaves, wb, t * .45f) * .09f) * w
            val y = (fieldBase[i * 3 + 1] + wave(fieldWaves, wb + 6, t * .45f) * .06f) * size.height
            val rr = fieldBase[i * 3 + 2] * (1f + wave(fieldWaves, wb + 12, t * .45f) * .12f + br * .08f) * k
            val al = (.075f + wave(fieldWaves, wb + 18, t * .45f) * .025f + br * .035f) * 1.2f * strength
            glow(soft, x, y, rr, al, cf)
        }
        for (i in 0 until LV_TAPS) {
            val age = taps[i * 3 + 2]; if (age < 0f) continue
            val q = age / 1.3f
            glow(point, taps[i * 3] * k, taps[i * 3 + 1] * k, (40f + q * 110f) * k, .22f * (1f - q) * strength, cf)
        }
        for (i in 0 until LV_DUST) {
            val o = i * 5; val z = dust[o + 2]
            val al = ((.1f + z * .32f + wave(dustTw, i * 6, t * .8f) * .14f) * strength).coerceIn(0f, 1f)
            val rad = (.7f + z * 1.5f) * k
            val x = dust[o] * k; val y = dust[o + 1] * k
            drawCircle(col.copy(alpha = al), rad, Offset(x, y))
            if (z > .72f) glow(point, x, y, rad * 5f, al * .3f, cf)
        }
        if (fly[0] == 1f) {
            val q = fly[1] / fly[2]
            val x = (fly[3] + (fly[4] - fly[3]) * q) * k
            val y = (fly[5] + wave(flyWave, 0, t * 1.2f) * fly[6] * .5f) * k
            val al = kotlin.math.sin(q * kotlin.math.PI.toFloat()) * (.6f + .4f * kotlin.math.sin(t * 3.5f)) * strength
            glow(point, x, y, 16f * k, .3f * al, cf)
            glow(hot, x, y, 9f * k, .75f * al, null)
        }
    }
}

/**
 * Remembers the living background once for the whole setup and keeps it moving. [part] tints it
 * (0..4), [page] changing sends a gust ([forward] sets its way). Returns null with reduced motion.
 */
@Composable
internal fun rememberS3Living(part: Int, page: Any, forward: Boolean): S3Living? {
    if (LocalReduceMotion.current) return null
    val living = remember { S3Living(seed = 7) }
    LaunchedEffect(part) { living.part(part) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(page) { if (first) first = false else living.gust(forward) }
    LaunchedEffect(living) {
        var last = 0L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                // A slow drift needs no more than 20 pictures a second: measured on 3 Dec, redrawing on every
                // frame cost about 40% more time per frame and never let the app rest.
                if (last == 0L) last = now
                else if (now - last >= 48_000_000L) {
                    living.advance(((now - last) / 1e9f).coerceIn(0f, .1f))
                    last = now
                    living.frame.longValue = now
                }
            }
        }
    }
    return living
}

/** Watches taps on the area for the background's glow, without taking them from the page. */
internal fun Modifier.s3LivingTaps(living: S3Living?): Modifier = if (living == null) this else this.pointerInput(living) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            event.changes.forEach { c -> if (c.pressed && !c.previousPressed) living.tap(c.position.x, c.position.y, size.width.toFloat()) }
        }
    }
}

// ───────────────────────────── Hello: the lamp ─────────────────────────────

/**
 * The lamp behind the first jar (prototype `hjLamp` + `hjBreathe`): it comes on with a flicker,
 * 0 → .5 → .15 → 1 over 1.6 s, then a soft glow breathes every 5 s, growing to 1.12. With reduced
 * motion it is simply on.
 */
@Composable
internal fun S3HelloLamp(size: androidx.compose.ui.unit.Dp) {
    val reduce = LocalReduceMotion.current
    val lamp = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) lamp.animateTo(1f, keyframes {
            durationMillis = 1600
            0f at 0
            .5f at 320 using FastOutSlowInEasing
            .15f at 448
            1f at 720 using FastOutSlowInEasing
        })
    }
    val breath = s3Breath(2500)   // half a 5 s breath each way
    Canvas(Modifier.size(size)) {
        val s = 1f + .12f * breath
        val a = lamp.value * (1f - .25f * breath)
        val r = this.size.minDimension / 2f * s
        drawCircle(Brush.radialGradient(0f to S3Gold.copy(alpha = .28f * a), .55f to S3Gold.copy(alpha = .08f * a), 1f to Color.Transparent, center = center, radius = r), r, center)
    }
}

// ───────────────────────────── Tricks: swipe and arrows ─────────────────────────────

/** A sideways swipe of more than 50dp moves to the next or the previous trick (prototype). */
internal fun Modifier.s3TrickSwipe(at: Int, count: Int, onPick: (Int) -> Unit): Modifier = this.pointerInput(at, count) {
    var total = 0f
    detectHorizontalDragGestures(
        onDragStart = { total = 0f },
        onDragEnd = {
            val far = 50.dp.toPx()
            if (total < -far && at < count - 1) onPick(at + 1) else if (total > far && at > 0) onPick(at - 1)
            total = 0f
        },
        onDragCancel = { total = 0f },
        onHorizontalDrag = { change, amount -> change.consume(); total += amount }
    )
}

/** The ‹ and › buttons on the sides of the playground: 36dp, gold-edged, pale at the ends. */
@Composable
internal fun BoxScope.S3TrickArrows(at: Int, count: Int, onPick: (Int) -> Unit) {
    val haptics = rememberHisnHaptics()
    @Composable fun arrow(glyph: String, label: Int, enabled: Boolean, align: Alignment, dx: androidx.compose.ui.unit.Dp, go: () -> Unit) {
        val spoken = stringResource(label)
        Box(
            Modifier.align(align).offset(x = dx).size(44.dp)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = spoken) { haptics.tick(); go() }
                .semantics { contentDescription = spoken },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(36.dp).graphicsLayer { alpha = if (enabled) 1f else .25f }.clip(CircleShape).background(Color(0xD9141416))
                    .drawWithContent { drawContent(); drawCircle(S3Gold.copy(alpha = .35f), style = Stroke(1.dp.toPx())) },
                contentAlignment = Alignment.Center
            ) {
                Text(glyph, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp, lineHeight = 22.sp), color = S3Gold2,
                    modifier = Modifier.clearAndSetSemantics {}.offset(y = (-1).dp))
            }
        }
    }
    arrow("‹", R.string.s3_tr_prev, at > 0, Alignment.CenterStart, (-10).dp) { onPick(at - 1) }
    arrow("›", R.string.s3_tr_next_one, at < count - 1, Alignment.CenterEnd, 10.dp) { onPick(at + 1) }
}
