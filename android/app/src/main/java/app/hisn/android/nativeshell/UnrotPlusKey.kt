package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.hisn.android.R
import app.hisn.core.FocusPlan
import app.hisn.core.PlusGate
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The Plus locks as the person meets them (design/unlure-plus-unlimited-2026-12-08/BUILD.md):
 * a small brass key on a paid thing, one short sheet when it is touched, the ring that sets a
 * focus length, and the weekly card on Today. What is free and what is paid is decided in
 * [PlusGate]; nothing here may appear inside Help now, Breathe, a hard moment or a block page.
 */

private val KGold = Color(0xFFE7C684)
private val KGoldHi = Color(0xFFF8E8C0)
private val KGoldLo = Color(0xFFC9A45C)
private val KInk = Color(0xFFF5F1E9)
private val KMut = Color(0xFFA9A399)
private const val DAY_MS = 24 * 3_600_000L

/** The questions screens ask about the locks, and the two small things the phone remembers for them. */
internal object PlusKeys {
    private const val PREFS = "unrot_plus_keys"
    private const val FOCUS_DAY = "focus_day"
    private const val FOCUS_N = "focus_n"
    private const val FREE_SINCE = "free_since"
    private const val CARD_CLOSED = "card_closed"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True when [feature] is shut for this person. Never true in a build with no shop. */
    fun locked(context: Context, feature: PlusGate.Feature, have: Int = 0): Boolean = !UnrotPlus.open(context, feature, have)

    /** Focus sessions started today, short ones included, so a quick start and stop is still the day's one. */
    fun focusStartsToday(context: Context): Int {
        val p = prefs(context)
        return if (p.getString(FOCUS_DAY, "") == java.time.LocalDate.now().toString()) p.getInt(FOCUS_N, 0) else 0
    }

    fun focusStarted(context: Context) {
        val today = java.time.LocalDate.now().toString()
        prefs(context).edit().putString(FOCUS_DAY, today).putInt(FOCUS_N, focusStartsToday(context) + 1).apply()
    }

    /** What stops this focus from starting on Free, or null when it may start. */
    fun focusNeeds(context: Context, kind: FocusPlan.Kind, minutes: Int, closes: FocusPlan.Closes): PlusGate.Feature? {
        if (!PlusStores.available) return null
        return PlusGate.focusNeeds(UnrotPlus.active(context), kind, minutes, closes, focusStartsToday(context))
    }

    /** Whether the weekly card may show on Today now. The first look on Free starts its clock. */
    fun cardDue(context: Context): Boolean {
        if (!PlusStores.available || UnrotPlus.active(context) || UnrotPlus.everHad(context)) return false
        val p = prefs(context)
        val now = System.currentTimeMillis()
        if (p.getLong(FREE_SINCE, 0L) == 0L) { p.edit().putLong(FREE_SINCE, now).apply(); return false }
        return PlusGate.remind(now, p.getLong(FREE_SINCE, 0L), p.getLong(CARD_CLOSED, 0L), 3 * DAY_MS, 7 * DAY_MS)
    }

    fun cardClosed(context: Context) { prefs(context).edit().putLong(CARD_CLOSED, System.currentTimeMillis()).apply() }

    /** Debug builds only: make the card due now, to look at it. */
    fun debugCard(context: Context) {
        if (!app.hisn.android.BuildConfig.DEBUG) return
        prefs(context).edit().putLong(FREE_SINCE, System.currentTimeMillis() - 10 * DAY_MS).putLong(CARD_CLOSED, 0L).apply()
    }
}

/** The mark on a paid thing: the brass key on a dark disc with a gold ring. Decoration; the row says the rest. */
@Composable
internal fun PlusKeyBadge(modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color(0xFF1D1A14)).border(1.dp, KGold.copy(alpha = .55f), CircleShape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(R.drawable.unrot_3d_key), contentDescription = null, modifier = Modifier.size(size * .8f))
    }
}

/** Puts the key on the top corner of whatever it wraps, when [show]. */
@Composable
internal fun PlusKeyCorner(show: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        content()
        if (show) PlusKeyBadge(Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-8).dp), 20.dp)
    }
}

private fun keyTitle(feature: PlusGate.Feature): Int = when (feature) {
    PlusGate.Feature.MORE_RULES -> R.string.pk_rules
    PlusGate.Feature.FOCUS_AGAIN -> R.string.pk_focus_again
    PlusGate.Feature.FOCUS_LENGTH -> R.string.pk_focus_length
    PlusGate.Feature.FOCUS_OPEN -> R.string.pk_focus_open
    PlusGate.Feature.FOCUS_CLOSES -> R.string.pk_focus_closes
    PlusGate.Feature.FOCUS_SOUND -> R.string.pk_focus_sound
    PlusGate.Feature.FOCUS_PRESET -> R.string.pk_focus_preset
    PlusGate.Feature.LONG_HISTORY -> R.string.pk_history
    PlusGate.Feature.YOUR_DAY -> R.string.pk_day
    PlusGate.Feature.LIBRARY -> R.string.pk_library
    PlusGate.Feature.SUNDAY_REPORT -> R.string.pk_report
}

private fun keyBody(feature: PlusGate.Feature): Int = when (feature) {
    PlusGate.Feature.MORE_RULES -> R.string.pk_rules_b
    PlusGate.Feature.FOCUS_AGAIN -> R.string.pk_focus_again_b
    PlusGate.Feature.FOCUS_LENGTH -> R.string.pk_focus_length_b
    PlusGate.Feature.FOCUS_OPEN -> R.string.pk_focus_open_b
    PlusGate.Feature.FOCUS_CLOSES -> R.string.pk_focus_closes_b
    PlusGate.Feature.FOCUS_SOUND -> R.string.pk_focus_sound_b
    PlusGate.Feature.FOCUS_PRESET -> R.string.pk_focus_preset_b
    PlusGate.Feature.LONG_HISTORY -> R.string.pk_history_b
    PlusGate.Feature.YOUR_DAY -> R.string.pk_day_b
    PlusGate.Feature.LIBRARY -> R.string.pk_library_b
    PlusGate.Feature.SUNDAY_REPORT -> R.string.pk_report_b
}

private fun keyArt(feature: PlusGate.Feature): Int = when (feature) {
    PlusGate.Feature.MORE_RULES -> R.drawable.unrot_3d_hourglass
    PlusGate.Feature.LONG_HISTORY, PlusGate.Feature.YOUR_DAY -> R.drawable.unrot_3d_chart
    PlusGate.Feature.LIBRARY -> R.drawable.unrot_3d_book
    PlusGate.Feature.SUNDAY_REPORT -> R.drawable.unrot_3d_bell
    else -> R.drawable.unrot_3d_key
}

/**
 * What a touch on a key opens: the object, one title, one line, the way to Plus and "Not now".
 * The paywall opens over the page the person is on, so nothing they were doing is lost.
 * Pass null to show nothing.
 */
@Composable
internal fun PlusKeySheet(feature: PlusGate.Feature?, onDismiss: () -> Unit) {
    if (feature == null) return
    val haptics = rememberHisnHaptics()
    var paywall by rememberSaveable { mutableStateOf(false) }
    if (paywall) {
        Dialog(onDismissRequest = { paywall = false; onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF09090A))) {
                UnrotPlusScreen(onBack = { paywall = false; onDismiss() }, placement = RemotePaywalls.RULE_LIMIT)
            }
        }
        return
    }
    GlassSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(painterResource(keyArt(feature)), contentDescription = null, modifier = Modifier.size(72.dp))
            Text(stringResource(keyTitle(feature)), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp), color = KInk,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp).semantics { heading() })
            Text(stringResource(keyBody(feature)), style = MaterialTheme.typography.bodyMedium, color = KMut, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp))
            UnrotGoldButton(stringResource(R.string.pk_see), Modifier.fillMaxWidth().padding(top = 16.dp)) { haptics.nav(); paywall = true }
            UnrotTextLink(stringResource(R.string.pk_not_now), onDismiss)
        }
    }
}

/** The longest length the ring itself reaches; longer ones are set with the exact dial. */
internal const val RING_MINUTES = 120

/**
 * The ring round the jar: drag the bead, or touch the ring, to set a focus length in five-minute
 * steps. When [freeTo] is set, the arc past it is dotted: that part opens with the key.
 */
@Composable
internal fun FocusRingDial(minutes: Int, freeTo: Int?, modifier: Modifier = Modifier, size: Dp = 196.dp, onChange: (Int) -> Unit, center: @Composable () -> Unit) {
    val shown = minutes.coerceIn(FocusPlan.MIN_MINUTES, RING_MINUTES)
    val current by rememberUpdatedState(shown)
    val change by rememberUpdatedState(onChange)
    val label = stringResource(R.string.pk_ring, shown)
    fun minutesAt(at: Offset, box: Size, from: Int): Int {
        val deg = (Math.toDegrees(atan2((at.x - box.width / 2).toDouble(), -(at.y - box.height / 2).toDouble())) + 360.0) % 360.0
        var m = ((deg / 360.0 * RING_MINUTES) / 5.0).roundToInt() * 5
        // The top of the ring is both ends: stay on the side the bead came from.
        if (from >= RING_MINUTES - 20 && m <= 20) m = RING_MINUTES
        if (from <= 20 && m >= RING_MINUTES - 20) m = FocusPlan.MIN_MINUTES
        return m.coerceIn(FocusPlan.MIN_MINUTES, RING_MINUTES)
    }
    Box(
        modifier.size(size)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), FocusPlan.MIN_MINUTES.toFloat()..RING_MINUTES.toFloat(), (RING_MINUTES - FocusPlan.MIN_MINUTES) / 5 - 1)
                setProgress { v -> change(((v / 5f).roundToInt() * 5).coerceIn(FocusPlan.MIN_MINUTES, RING_MINUTES)); true }
            }
            .pointerInput(Unit) {
                detectTapGestures { at -> change(minutesAt(at, Size(this.size.width.toFloat(), this.size.height.toFloat()), current)) }
            }
            .pointerInput(Unit) {
                detectDragGestures { touch, _ ->
                    touch.consume()
                    val m = minutesAt(touch.position, Size(this.size.width.toFloat(), this.size.height.toFloat()), current)
                    if (m != current) change(m)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = 13.dp.toPx()
            val dialRadius = this.size.minDimension / 2f - inset
            if (dialRadius <= 0f) return@Canvas
            drawCircle(Brush.radialGradient(
                listOf(KGold.copy(alpha = .14f), KGold.copy(alpha = .035f), KGold.copy(alpha = 0f)),
                center = this.center, radius = dialRadius
            ), radius = dialRadius)
            // One fine mark per five-minute step. Longer marks identify the quarters.
            repeat(RING_MINUTES / 5) { step ->
                val radians = (step * 5f / RING_MINUTES * 2f - .5f) * PI.toFloat()
                val direction = Offset(cos(radians), sin(radians))
                val major = step % 6 == 0
                val outer = dialRadius - 8.dp.toPx()
                val inner = outer - (if (major) 7.dp else 3.dp).toPx()
                drawLine(if (step * 5 < shown) KGoldHi else Color.White.copy(alpha = .25f),
                    this.center + direction * inner, this.center + direction * outer,
                    (if (major) 2.dp else 1.dp).toPx(), StrokeCap.Round)
            }
            val box = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val origin = Offset(inset, inset)
            val freeSweep = if (freeTo == null) 360f else 360f * freeTo / RING_MINUTES
            drawArc(Color.White.copy(alpha = .13f), -90f, freeSweep, false, origin, box, style = Stroke(stroke, cap = StrokeCap.Round))
            if (freeTo != null) drawArc(KGold.copy(alpha = .45f), -90f + freeSweep, 360f - freeSweep, false, origin, box,
                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 9.dp.toPx()))))
            val sweep = 360f * shown / RING_MINUTES
            drawArc(Brush.sweepGradient(listOf(KGoldLo, KGold, KGoldHi, KGoldLo)), -90f, sweep, false, origin, box, style = Stroke(stroke, cap = StrokeCap.Round))
            val angle = (sweep - 90f) * PI.toFloat() / 180f
            val r = box.width / 2
            val bead = Offset(this.size.width / 2 + r * cos(angle), this.size.height / 2 + r * sin(angle))
            drawCircle(Color(0xFF1C1404), 11.dp.toPx(), bead)
            drawCircle(Brush.radialGradient(listOf(Color.White, KGoldHi, KGoldLo),
                center = bead - Offset(2.dp.toPx(), 3.dp.toPx()), radius = 12.dp.toPx()), 9.dp.toPx(), bead)
        }
        center()
    }
}

/** The weekly card on Today for someone on Free: the gift, two short lines, "Open", and a way to close it. */
@Composable
internal fun PlusWeekCard(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var shown by remember(UnrotPlus.version.intValue) { mutableStateOf(PlusKeys.cardDue(context)) }
    if (!shown) return
    val shape = RoundedCornerShape(20.dp)
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(shape)
                .background(Brush.horizontalGradient(listOf(KGold.copy(alpha = .20f), Color.White.copy(alpha = .05f), Color.White.copy(alpha = .05f))))
                .border(1.dp, KGold.copy(alpha = .45f), shape)
                .clickable(role = Role.Button) { haptics.nav(); onOpen() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(painterResource(R.drawable.unlure_obj_gift), contentDescription = null, modifier = Modifier.size(46.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.pk_card_title), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 17.sp, fontWeight = FontWeight.Normal), color = KInk)
                Text(stringResource(R.string.pk_card_sub), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = KMut)
            }
            Box(Modifier.clip(CircleShape).background(Brush.verticalGradient(listOf(KGoldHi, KGold, KGoldLo))).padding(horizontal = 14.dp, vertical = 7.dp)) {
                Text(stringResource(R.string.pk_card_open), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFF231C10))
            }
        }
        val close = stringResource(R.string.pk_card_close)
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-10).dp).size(44.dp)
                .clickable(role = Role.Button, onClickLabel = close) { haptics.tap(); PlusKeys.cardClosed(context); shown = false }
                .semantics { contentDescription = close },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(Color(0xFF1B1B1D)).border(1.dp, Color.White.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
                Text("✕", fontSize = 10.sp, color = KMut)
            }
        }
    }
}
