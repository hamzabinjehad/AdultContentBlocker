package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.hisn.android.GlassMoments
import app.hisn.android.R
import app.hisn.core.StreakFire
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.PI
import kotlinx.coroutines.launch
import kotlin.math.sin

/*
 * Unlure's streak fire (design/unlure-streak-2026-12-07, BUILD.md): our own cartoon fire next to
 * the run of clean days, like Duolingo's streak. The fire is drawn here from the mockup's three
 * paths; StreakFire (core) says what the days did. Unlure only; the Islamic edition never calls it.
 */

/** Reads the fire and remembers which morning moment was seen. */
internal object UnrotFire {
    private const val EVENTS = "unrot-glass-events"
    private const val SEEN = "fireSeen"
    /** Bumped when a morning moment is seen, so Today lets the next moment through. */
    val version = mutableIntStateOf(0)

    fun read(context: Context, day: Int = 1): StreakFire.Read {
        val today = UnrotTrees.today(context)
        debug(context, today)?.let { return it }
        val plantedAt = runCatching { context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).getLong("plantedAt", 0L) }.getOrDefault(0L)
        val start = if (plantedAt > 0L) java.time.Instant.ofEpochMilli(plantedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
            else today - (day.coerceAtLeast(1) - 1)
        return StreakFire.read(start, today, GlassMoments.brokenDays(context))
    }

    /**
     * Debug builds only: `adb shell settings put global unrot_debug_fire <shape>` shows a made-up
     * run to check each screen. Shapes: a number (that many clean days), "rest" (a lone slip
     * yesterday: the day restarted), "out" (a second slip: the run restarted), "back".
     */
    private fun debug(context: Context, today: Long): StreakFire.Read? {
        if (!app.hisn.android.BuildConfig.DEBUG) return null
        val shape = runCatching { android.provider.Settings.Global.getString(context.contentResolver, "unrot_debug_fire") }
            .getOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return when (shape) {
            // 9 clean days, then a lone slip: a zalla, the run kept.
            "rest" -> StreakFire.read(today - 10, today, longArrayOf(today - 1))
            // A slip 4 days after another: the run starts again.
            "out" -> StreakFire.read(today - 8, today, longArrayOf(today - 5, today - 1))
            // 3 clean, a zalla, 1 clean, a second slip, 3 clean again: a comeback.
            "back" -> StreakFire.read(today - 9, today, longArrayOf(today - 6, today - 4))
            else -> shape.toIntOrNull()?.coerceIn(0, 5000)?.let { n ->
                // A lone slip early in the run, so the calendar shows one.
                val broken = if (n > 12) longArrayOf(today - n + 8) else LongArray(0)
                StreakFire.read(today - n - (if (n > 12) 1 else 0), today, broken)
            }
        }
    }

    /** The morning moment is due: a new day, and yesterday did something to the fire. */
    fun due(context: Context, fire: StreakFire.Read): Boolean {
        val seen = runCatching { context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).getLong(SEEN, Long.MIN_VALUE) }.getOrDefault(Long.MIN_VALUE)
        if (seen == fire.today) return false
        return when (fire.yesterday()) {
            StreakFire.DAY_CLEAN -> fire.run > 0
            StreakFire.DAY_REST, StreakFire.DAY_OUT -> true
            else -> false
        }
    }

    fun markSeen(context: Context, today: Long) {
        context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).edit().putLong(SEEN, today).apply()
        version.intValue++
    }
}

// ---- the fire ------------------------------------------------------------------------------

private val OUTER = PathParser().parsePathString("M50 8C58 26 82 36 85 64C88 94 70 116 50 116C30 116 12 101 14 75C15 59 24 49 31 41C32 53 37 59 43 61C39 41 44 23 50 8Z").toPath()
private val MIDDLE = PathParser().parsePathString("M52 42C58 56 72 63 72 83C72 101 62 111 50 111C38 111 28 101 29 87C30 75 38 69 42 63C44 73 48 77 52 77C50 65 48 53 52 42Z").toPath()
private val CORE = PathParser().parsePathString("M50 76C56 84 62 89 62 97C62 104 56 108 50 108C44 108 38 104 38 97C38 90 44 84 50 76Z").toPath()
private val SHINE = PathParser().parsePathString("M30 70C29 60 34 52 38 47").toPath()
private val LICK = PathParser().parsePathString("M76 30C79 36 82 39 82 44C82 48 79 50 76 50C73 50 70 48 70 44C70 39 74 36 76 30Z").toPath()
private val CROWN = PathParser().parsePathString("M30 14 L38 2 L46 12 L50 0 L54 12 L62 2 L70 14 Z").toPath()

/** The fire's colours, deepest to lightest: outer bottom, outer top, middle bottom, middle top, core. */
internal enum class FireLook(vararg hex: Long) {
    ORANGE(0xFFFF5A1F, 0xFFFF8A1F, 0xFFFFB52E, 0xFFFFE08A, 0xFFFFF6D8),
    GOLD(0xFFF29A00, 0xFFFFC21A, 0xFFFFD84D, 0xFFFFF0A8, 0xFFFFFFFF),
    BLUE(0xFF2F86FF, 0xFF4FA8FF, 0xFF8FD0FF, 0xFFD4EFFF, 0xFFFFFFFF),
    VIOLET(0xFF8A3CFF, 0xFFB05CFF, 0xFFE08AFF, 0xFFF6D4FF, 0xFFFFFFFF),
    CROWN(0xFFFF3D7F, 0xFFFF8A1F, 0xFFFFD84D, 0xFFFFF0A8, 0xFFFFFFFF),
    GREY(0xFF5B5652, 0xFF77716B, 0xFF9A948D, 0xFFC9C3BC, 0xFFE8E3DC);

    val c: List<Color> = hex.map { Color(it) }
    /** The colour the number is written in. */
    val ink: Color get() = c[1]

    companion object {
        fun of(tier: Int): FireLook = when (tier) {
            StreakFire.NOT_LIT -> GREY
            StreakFire.SPARK, StreakFire.FLAME -> ORANGE
            StreakFire.GOLD -> GOLD
            StreakFire.BLUE -> BLUE
            StreakFire.VIOLET -> VIOLET
            else -> CROWN
        }

        /** Today's look: ice blue when today will be a rest day, grey when it puts the fire out. */
        fun of(fire: StreakFire.Read): FireLook = when (fire.todayState) {
            StreakFire.TODAY_REST -> BLUE
            StreakFire.TODAY_OUT -> GREY
            else -> of(fire.tier())
        }
    }
}

internal val Ice = Color(0xFF5AB8FF)
internal val FireOrange = Color(0xFFFF7A1A)

/** The fire, drawn: three flickering layers, a shine, a lick that breaks off, a glow and a shadow. */
@Composable
internal fun StreakFireGlyph(look: FireLook, size: Dp, modifier: Modifier = Modifier, live: Boolean = true, crown: Boolean = false) {
    val moving = live && !LocalReduceMotion.current && !FireMotion.stillForTests
    val big = size >= 60.dp
    // A still fire asks for no frames at all: the endless clock only exists while it moves.
    if (!moving) {
        Canvas(modifier.size(size, size * 1.2f)) { drawFire(look, crown, glow = live && big, lick = -1f, wo = 0f, wm = 0f, wk = 0f) }
        return
    }
    val t = rememberInfiniteTransition(label = "fire")
    val o by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "outer")
    val m by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "middle")
    val k by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "core")
    val l by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "lick")
    Canvas(modifier.size(size, size * 1.2f)) {
        val wave = { p: Float -> sin(p * 2 * PI).toFloat() }
        drawFire(look, crown, glow = big, lick = if (big) l else -1f, wo = wave(o), wm = wave(m), wk = wave(k))
    }
}

/**
 * UI tests set [stillForTests] so the flicker, which never ends, doesn't keep Android from ever
 * reporting the screen idle, and so the once-a-day fire moment doesn't cover Today in the middle of
 * a test. The app itself never sets it.
 */
object FireMotion {
    @Volatile @JvmField var stillForTests = false
}

/**
 * The fire in a box of [DrawScope.size] (100 x 120 units, as the mockup's viewBox): the one
 * drawing shared by the screens, the widget and the story card (UnrotFireArt). [lick] is the
 * breaking-off lick's phase 0..1, or below 0 for none; [wo], [wm], [wk] are the outer, middle and
 * core layers' sway, -1..1 (0 = still).
 */
internal fun DrawScope.drawFire(look: FireLook, crown: Boolean, glow: Boolean = false, lick: Float = -1f, wo: Float = 0f, wm: Float = 0f, wk: Float = 0f) {
    val c = look.c
    val unit = size.width / 100f
    scale(unit, unit, pivot = Offset.Zero) {
        if (glow) drawCircle(Brush.radialGradient(listOf(c[1].copy(alpha = .5f), Color.Transparent), center = Offset(50f, 72f), radius = 56f), 56f, Offset(50f, 72f))
        drawOval(Color.Black.copy(alpha = .35f), topLeft = Offset(20f, 113.5f), size = Size(60f, 7f))
        if (crown) {
            drawPath(CROWN, Color(0xFFFFD84D))
            drawPath(CROWN, Color(0xFFC48D10), style = Stroke(2f, join = StrokeJoin.Round))
        }
        layer(OUTER, 1f + .025f * wo, 1f - .03f * wo) {
            drawPath(OUTER, Brush.verticalGradient(listOf(c[1], c[0]), startY = 8f, endY = 116f))
            drawPath(OUTER, Brush.radialGradient(listOf(Color.Black.copy(alpha = .28f), Color.Transparent), center = Offset(50f, 110f), radius = 64f))
        }
        if (lick >= 0f) {
            val a = if (lick < .3f) lick / .3f else 1f - (lick - .3f) / .7f
            if (a > 0f) translate(0f, 6f - 20f * lick) { drawPath(LICK, c[1], alpha = a) }
        }
        layer(MIDDLE, 1f + .04f * wm, 1f - .05f * wm, dx = 1.5f * wm) {
            drawPath(MIDDLE, Brush.verticalGradient(listOf(c[3], c[2]), startY = 42f, endY = 111f))
        }
        drawPath(SHINE, Color.White.copy(alpha = .45f), style = Stroke(5f, cap = StrokeCap.Round))
        layer(CORE, 1f - .08f * wk, 1f + .07f * wk) { drawPath(CORE, c[4]) }
    }
}

/** Scales one layer about the middle of its own base, as the mockup's CSS does (transform-origin 50% 100%). */
private inline fun DrawScope.layer(path: Path, sx: Float, sy: Float, dx: Float = 0f, block: DrawScope.() -> Unit) {
    val b = path.getBounds()
    withTransform({
        translate(dx, 0f)
        scale(sx, sy, pivot = Offset(b.center.x, b.bottom))
    }) { block() }
}

// ---- Today's pill ------------------------------------------------------------------------------

/** The fire and the run, at the top of Today. Always there; tap opens the streak. */
@Composable
internal fun FirePill(fire: StreakFire.Read, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val look = FireLook.of(fire)
    val n = if (fire.todayState == StreakFire.TODAY_OUT) 0 else fire.run
    val desc = stringResource(R.string.uf_pill_desc, n)
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .padding(start = 4.dp, end = 10.dp).clearAndSetSemantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically
    ) {
        StreakFireGlyph(look, 24.dp, live = false, crown = fire.tier() == StreakFire.CROWN)
        Spacer(Modifier.width(3.dp))
        Text("%,d".format(appLocale(), n), style = MaterialTheme.typography.titleMedium.copy(fontFamily = fireSans(), fontSize = 19.sp, fontWeight = FontWeight.Black), color = look.ink)
    }
}

// ---- words ------------------------------------------------------------------------------------

@Composable
internal fun tierName(run: Int): String {
    val tier = StreakFire.tier(run)
    if (tier == StreakFire.CROWN && StreakFire.rings(run) >= 2) return stringResource(R.string.uf_tier_rings, StreakFire.rings(run))
    return stringResource(tierWord(tier))
}

internal fun tierWord(tier: Int) = when (tier) {
    StreakFire.SPARK -> R.string.uf_tier_spark
    StreakFire.FLAME -> R.string.uf_tier_flame
    StreakFire.GOLD -> R.string.uf_tier_gold
    StreakFire.BLUE -> R.string.uf_tier_blue
    StreakFire.VIOLET -> R.string.uf_tier_violet
    StreakFire.CROWN -> R.string.uf_tier_crown
    else -> R.string.uf_tier_none
}

@Composable
internal fun nDays(n: Int) = pluralStringResource(R.plurals.uf_n_days, n, n)

@Composable
internal fun nextLine(run: Int): String {
    val at = StreakFire.nextChangeAt(run)
    return if (run >= StreakFire.YEAR) stringResource(R.string.uf_next_ring, nDays(at - run))
    else stringResource(R.string.uf_next, stringResource(tierWord(StreakFire.tier(at))), nDays(at - run))
}

// ---- the streak page --------------------------------------------------------------------------

@Composable
internal fun UnrotStreakPage(state: HisnState, onBack: () -> Unit) = UnrotNight {
    val context = LocalContext.current
    val fire = remember(GlassUi.version.intValue, UnrotFire.version.intValue, state.personal.day) { UnrotFire.read(context, state.personal.day) }
    var year by rememberSaveable { mutableStateOf(false) }
    val look = FireLook.of(fire)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    UnrotPage(back = stringResource(R.string.tab_today), title = stringResource(R.string.uf_title), sub = null, onBack = onBack) {
        item(key = "fire") {
            val haptics = rememberHisnHaptics()
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            val bounce = remember { Animatable(1f) }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                // Tap the fire: it jumps and chimes (BUILD-v2 1).
                StreakFireGlyph(look, 96.dp, crown = fire.tier() == StreakFire.CROWN,
                    modifier = Modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) }
                        .clickable(interactionSource = null, indication = null) {
                            haptics.tap()
                            UnrotFireSound.play(context)
                            scope.launch { bounce.snapTo(.82f); bounce.animateTo(1f, spring(dampingRatio = .35f, stiffness = 380f)) }
                        })
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    val n = if (fire.todayState == StreakFire.TODAY_OUT) 0 else fire.run
                    Text("%,d".format(appLocale(), n), style = MaterialTheme.typography.displayMedium.copy(fontFamily = fireSans(), fontSize = 52.sp, lineHeight = 54.sp, fontWeight = FontWeight.Black), color = look.ink)
                    Text(pluralStringResource(R.plurals.uf_days_word, n) + " · " + tierName(fire.run),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(when (fire.todayState) {
                        StreakFire.TODAY_REST -> stringResource(R.string.uf_today_rest)
                        StreakFire.TODAY_OUT -> stringResource(R.string.uf_today_out)
                        else -> nextLine(fire.run)
                    }, style = MaterialTheme.typography.bodySmall, color = muted)
                }
                FireShareChip(fire, Modifier.padding(start = 8.dp))
            }
        }
        item(key = "calendar") {
            FireCard(Modifier.padding(top = 16.dp)) {
                FireTabs(year) { year = it }
                if (year) FireYear(fire) else FireMonth(fire)
            }
        }
        item(key = "goal") {
            val next = StreakFire.nextCelebration(fire.run)
            val last = StreakFire.lastCelebration(fire.run)
            FireCard(Modifier.padding(top = 12.dp)) {
                Text(stringResource(R.string.uf_goal, nDays(next)) + " · " + stringResource(R.string.uf_to_go, nDays(next - fire.run)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                FireBar(((fire.run - last).toFloat() / (next - last).coerceAtLeast(1)).coerceIn(0f, 1f), Modifier.padding(top = 10.dp))
            }
        }
        item(key = "boxes") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // A slip now: a zalla (only the day restarts), or the habit (the run restarts) until the window passes.
                FireBox(FireLook.BLUE, if (fire.daysToRest == 0) "✓" else fire.daysToRest.toString(), stringResource(R.string.uf_rest_days),
                    if (fire.daysToRest == 0) stringResource(R.string.uf_rest_full) else stringResource(R.string.uf_rest_next), Modifier.weight(1f))
                FireBox(FireLook.of(StreakFire.tier(fire.longest).coerceAtLeast(StreakFire.SPARK)), fire.longest.toString(), stringResource(R.string.uf_longest), null, Modifier.weight(1f))
            }
            Text(stringResource(R.string.uf_rule, StreakFire.SLIP_WINDOW), style = MaterialTheme.typography.bodySmall, color = muted,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        }
        item(key = "fires") {
            Text(stringResource(R.string.uf_fires), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 22.dp, bottom = 8.dp).semantics { heading() })
            val rows = (0 until StreakFire.tierCount()).map { StreakFire.tierAt(it) } + listOf(730, 1095)
            val here = rows.lastOrNull { fire.run >= it }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { at -> FireLadderRow(at, fire.run, here == at) }
                FireLadderRow(-1, fire.run, false)
            }
        }
        item(key = "settings") { FireSettings(Modifier.padding(top = 22.dp)) }
    }
}

@Composable
internal fun FireCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().clip(shape).border(2.dp, Color.White.copy(alpha = .10f), shape)
        .background(Color.White.copy(alpha = .03f)).padding(14.dp)) { content() }
}

@Composable
internal fun FireBar(part: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(Color.White.copy(alpha = .10f))) {
        if (part > 0f) Box(Modifier.fillMaxWidth(part).height(12.dp).clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(FireOrange, Color(0xFFFFC53D)))))
    }
}

@Composable
private fun FireTabs(year: Boolean, onPick: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = .07f)).padding(3.dp)) {
        listOf(false to R.string.uf_tab_month, true to R.string.uf_tab_year).forEach { (y, label) ->
            val on = y == year
            Box(Modifier.weight(1f).heightIn(min = 36.dp).clip(RoundedCornerShape(9.dp)).background(if (on) FireOrange else Color.Transparent)
                .clickable(role = Role.Tab) { onPick(y) }, contentAlignment = Alignment.Center) {
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** This month: the run as one orange band, rest days blue, out days grey, today ringed. */
@Composable
private fun FireMonth(fire: StreakFire.Read) {
    val locale = appLocale()
    val today = LocalDate.ofEpochDay(fire.today)
    val first = today.withDayOfMonth(1)
    val lit = (1..today.lengthOfMonth()).count { fire.day(first.withDayOfMonth(it).toEpochDay()) == StreakFire.DAY_CLEAN }
    Row(Modifier.fillMaxWidth()) {
        Text(today.month.getDisplayName(TextStyle.FULL_STANDALONE, locale), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        Text(stringResource(R.string.uf_lit, lit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        DayOfWeek.values().forEach { d ->
            Text(d.getDisplayName(TextStyle.NARROW_STANDALONE, locale), Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val lead = first.dayOfWeek.value - 1
    val cells = lead + today.lengthOfMonth()
    for (week in 0 until (cells + 6) / 7) {
        Row(Modifier.fillMaxWidth().padding(top = 5.dp)) {
            for (col in 0 until 7) {
                val n = week * 7 + col - lead + 1
                Box(Modifier.weight(1f).height(30.dp), contentAlignment = Alignment.Center) {
                    if (n in 1..today.lengthOfMonth()) {
                        val date = first.withDayOfMonth(n)
                        val kind = fire.day(date.toEpochDay())
                        val clean = { d: LocalDate -> d.month == today.month && fire.day(d.toEpochDay()) == StreakFire.DAY_CLEAN }
                        val isToday = date == today
                        when {
                            kind == StreakFire.DAY_CLEAN -> {
                                val joinL = col > 0 && clean(date.minusDays(1))
                                val joinR = col < 6 && (clean(date.plusDays(1)) || (date.plusDays(1) == today && fire.todayState == StreakFire.TODAY_BURNING))
                                Box(Modifier.fillMaxSize().padding(vertical = 1.dp).clip(RoundedCornerShape(
                                    topStart = if (joinL) 0.dp else 15.dp, bottomStart = if (joinL) 0.dp else 15.dp,
                                    topEnd = if (joinR) 0.dp else 15.dp, bottomEnd = if (joinR) 0.dp else 15.dp))
                                    .background(FireOrange.copy(alpha = .30f)))
                            }
                            kind == StreakFire.DAY_REST -> Box(Modifier.size(28.dp).clip(CircleShape).background(Ice))
                            kind == StreakFire.DAY_OUT -> Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF4A4540)))
                            isToday -> Box(Modifier.size(28.dp).clip(CircleShape).background(when (fire.todayState) {
                                StreakFire.TODAY_REST -> Ice; StreakFire.TODAY_OUT -> Color(0xFF4A4540); else -> FireOrange }))
                        }
                        Text(n.toString(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (kind != StreakFire.DAY_NONE || isToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** This year: a row of day dots for each month. */
@Composable
private fun FireYear(fire: StreakFire.Read) {
    val locale = appLocale()
    val today = LocalDate.ofEpochDay(fire.today)
    Row(Modifier.fillMaxWidth()) {
        Text(today.year.toString(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        Text(stringResource(R.string.uf_clean_days, fire.total), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    for (month in 1..12) {
        val first = LocalDate.of(today.year, month, 1)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(first.month.getDisplayName(TextStyle.NARROW_STANDALONE, locale), Modifier.width(16.dp), style = MaterialTheme.typography.labelSmall, color = muted)
            Canvas(Modifier.weight(1f).height(8.dp)) {
                val step = size.width / 31f
                val dot = (step - 1.5f).coerceAtLeast(1f)
                for (d in 1..first.lengthOfMonth()) {
                    val date = first.withDayOfMonth(d)
                    val colour = when (fire.day(date.toEpochDay())) {
                        StreakFire.DAY_CLEAN -> FireOrange
                        StreakFire.DAY_REST -> Ice
                        StreakFire.DAY_OUT -> Color(0xFF4A4540)
                        else -> if (date == today) FireOrange.copy(alpha = .5f) else Color.White.copy(alpha = .08f)
                    }
                    drawRoundRect(colour, topLeft = Offset((d - 1) * step, (size.height - dot) / 2f), size = Size(dot, dot),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(dot / 4f))
                }
            }
        }
    }
}

@Composable
private fun FireBox(look: FireLook, number: String, label: String, sub: String?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Row(modifier.clip(shape).border(2.dp, Color.White.copy(alpha = .10f), shape).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        StreakFireGlyph(look, 26.dp, live = false)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(number, style = MaterialTheme.typography.titleLarge.copy(fontFamily = fireSans(), fontWeight = FontWeight.Black))
            Text(label, style = MaterialTheme.typography.bodySmall)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One fire in the list; [at] -1 is the open-ended "a ring every year". */
@Composable
private fun FireLadderRow(at: Int, run: Int, here: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    val locked = at < 0 || run < at
    val border = if (here) FireOrange else Color.White.copy(alpha = .10f)
    Row(Modifier.fillMaxWidth().clip(shape).border(2.dp, border, shape).background(if (here) FireOrange.copy(alpha = .10f) else Color.Transparent)
        .padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (at < 0) {
            Text("∞", Modifier.width(34.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val tier = StreakFire.tier(at)
            StreakFireGlyph(FireLook.of(tier), 28.dp, live = false, crown = tier == StreakFire.CROWN,
                modifier = Modifier.padding(horizontal = 3.dp).alpha(if (locked) .45f else 1f))
        }
        Text(if (at < 0) "" else "%,d".format(appLocale(), at), Modifier.width(56.dp).padding(start = 8.dp),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = fireSans(), fontWeight = FontWeight.Black), color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
        Column(Modifier.weight(1f).alpha(if (locked) .6f else 1f)) {
            Text(if (at < 0) stringResource(R.string.uf_ring_every) else tierName(at), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            if (at > 0) Text(when {
                here -> stringResource(R.string.uf_here)
                !locked -> stringResource(R.string.uf_reached)
                else -> stringResource(R.string.uf_to_go, nDays(at - run))
            }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---- the morning moments ----------------------------------------------------------------------

/**
 * The first open of a day after yesterday did something to the fire: the day up (with its
 * celebration on a celebrated day, or as a comeback), a rest day used, or the fire gone out.
 * Full screen and once; it shows before the morning planting.
 */
@Composable
internal fun UnrotFireMoment(fire: StreakFire.Read, onBreathe: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val kind = fire.yesterday()
    val celebrate = kind == StreakFire.DAY_CLEAN && StreakFire.celebrates(fire.run)
    val look = when (kind) {
        StreakFire.DAY_REST -> FireLook.BLUE
        StreakFire.DAY_OUT -> FireLook.GREY
        else -> FireLook.of(fire.tier())
    }
    val pop = remember { Animatable(if (reduce) 1f else 0f) }
    val roll = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (kind == StreakFire.DAY_OUT) haptics.tick() else if (celebrate) haptics.celebrate() else haptics.confirm()
        // The chime with the day, a celebration or a comeback; never with a rest day or the fire out.
        if (kind == StreakFire.DAY_CLEAN) UnrotFireSound.play(context)
        if (!reduce) {
            launch { pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = 260f)) }
            kotlinx.coroutines.delay(450)
            roll.animateTo(1f, spring(dampingRatio = .55f, stiffness = 220f))
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF121010)).then(if (celebrate) Modifier.celebrationSky(look, reduce) else Modifier)) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Spacer(Modifier.weight(1f))
                StreakFireGlyph(look, 150.dp, live = kind != StreakFire.DAY_OUT, crown = kind == StreakFire.DAY_CLEAN && fire.tier() == StreakFire.CROWN,
                    modifier = Modifier.graphicsLayer { val p = pop.value; scaleX = .55f + .45f * p; scaleY = scaleX; alpha = p.coerceIn(0f, 1f) })
                when (kind) {
                    StreakFire.DAY_REST -> {
                        FireTitle(stringResource(R.string.uf_rest_title), Ice, 52)
                        FireSub(stringResource(R.string.uf_rest_body, fire.run))
                        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FireBox(FireLook.of(fire.tier()), fire.run.toString(), stringResource(R.string.uf_still_safe), null, Modifier.weight(1f))
                            FireBox(FireLook.BLUE, fire.daysToRest.toString(), stringResource(R.string.uf_rest_left), null, Modifier.weight(1f))
                        }
                        Spacer(Modifier.weight(1f))
                        FireButton(stringResource(R.string.uf_breathe), Ice, Color(0xFF2A7FC4)) { onDismiss(); onBreathe() }
                    }
                    StreakFire.DAY_OUT -> {
                        FireTitle(stringResource(R.string.uf_out_title), Color(0xFFC9C3BC), 40)
                        FireSub(stringResource(R.string.uf_out_body, StreakFire.SLIP_WINDOW))
                        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FireBox(FireLook.of(StreakFire.tier(fire.longest).coerceAtLeast(StreakFire.SPARK)), fire.longest.toString(), stringResource(R.string.uf_longest), null, Modifier.weight(1f))
                            FireBox(FireLook.ORANGE, fire.total.toString(), stringResource(R.string.uf_total), null, Modifier.weight(1f))
                        }
                        Spacer(Modifier.weight(1f))
                        FireButton(stringResource(R.string.uf_light), FireOrange, Color(0xFFC4500A), onClick = onDismiss)
                    }
                    else -> {
                        // The number rolls up from yesterday's run to today's.
                        val ink = if (celebrate) look.ink else FireOrange
                        Box(Modifier.height(84.dp).clip(RoundedCornerShape(0.dp)), contentAlignment = Alignment.Center) {
                            val h = 84f
                            Text("%,d".format(appLocale(), fire.run - 1), style = fireNumber(), color = ink,
                                modifier = Modifier.graphicsLayer { translationY = -h * roll.value * density; alpha = 1f - roll.value })
                            Text("%,d".format(appLocale(), fire.run), style = fireNumber(), color = ink,
                                modifier = Modifier.graphicsLayer { translationY = h * (1f - roll.value) * density; alpha = roll.value })
                        }
                        Text(stringResource(if (fire.comeback) R.string.uf_comeback_title else R.string.uf_day_title),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = fireSans(), fontWeight = FontWeight.Black), color = ink,
                            modifier = Modifier.semantics { heading() })
                        FireWeek(fire, Modifier.padding(top = 18.dp))
                        if (fire.comeback) {
                            FireCard(Modifier.padding(top = 14.dp)) {
                                Text(stringResource(R.string.uf_beat, nDays(fire.longest)) + " · " + stringResource(R.string.uf_to_go, nDays(fire.longest - fire.run)),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                FireBar(fire.run.toFloat() / fire.longest.coerceAtLeast(1), Modifier.padding(top = 10.dp))
                            }
                        } else {
                            FireSub(when {
                                celebrate && StreakFire.newFire(fire.run) -> stringResource(R.string.uf_new_fire, tierName(fire.run))
                                celebrate && fire.run >= fire.longest -> stringResource(R.string.uf_record)
                                else -> stringResource(R.string.uf_day_sub)
                            })
                        }
                        Spacer(Modifier.weight(1f))
                        if (celebrate) {
                            FireButton(stringResource(R.string.uf_share), Color(0xFFFFC53D), Color(0xFFC48D10), dark = true) {
                                UnrotFireArt.share(context, fire)
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        FireButton(stringResource(R.string.uf_continue), FireOrange, Color(0xFFC4500A), onClick = onDismiss)
                    }
                }
            }
        }
    }
}

/** The fire's words are set in the app's sans, heavy, like the mockup; never the serif. */
@Composable
internal fun fireSans() = MaterialTheme.typography.bodyLarge.fontFamily

@Composable
private fun fireNumber() = MaterialTheme.typography.displayLarge.copy(fontFamily = fireSans(), fontSize = 76.sp, lineHeight = 80.sp, fontWeight = FontWeight.Black)

@Composable
private fun FireTitle(text: String, colour: Color, sp: Int) {
    Text(text, style = MaterialTheme.typography.displaySmall.copy(fontFamily = fireSans(), fontSize = sp.sp, lineHeight = (sp + 4).sp, fontWeight = FontWeight.Black),
        color = colour, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp).semantics { heading() })
}

@Composable
private fun FireSub(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp), color = Color(0xFFB9B2A8),
        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp).widthIn(max = 320.dp))
}

/** A chunky button with a darker lip under it, as the mockup draws it. */
@Composable
internal fun FireButton(text: String, face: Color, lip: Color, dark: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.fillMaxWidth().widthIn(max = 420.dp).heightIn(min = 58.dp)) {
        Box(Modifier.matchParentSize().offset(y = 5.dp).clip(shape).background(lip))
        Box(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape).background(face).clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center) {
            Text(text.uppercase(appLocale()), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, letterSpacing = .5.sp),
                color = if (dark) Color(0xFF3A2400) else Color.White)
        }
    }
}

/** Mon–Sun of the week that just counted, yesterday's circle popping in last. */
@Composable
private fun FireWeek(fire: StreakFire.Read, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val locale = appLocale()
    val yesterday = LocalDate.ofEpochDay(fire.today - 1)
    val monday = yesterday.minusDays((yesterday.dayOfWeek.value - 1).toLong())
    val pop = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) { kotlinx.coroutines.delay(900); pop.animateTo(1f, spring(dampingRatio = .4f, stiffness = 300f)) } }
    val shape = RoundedCornerShape(20.dp)
    Row(modifier.fillMaxWidth().clip(shape).border(2.dp, Color.White.copy(alpha = .10f), shape).padding(vertical = 12.dp, horizontal = 8.dp)) {
        for (i in 0 until 7) {
            val date = monday.plusDays(i.toLong())
            val kind = fire.day(date.toEpochDay())
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val colour = when (kind) {
                    StreakFire.DAY_CLEAN -> FireOrange
                    StreakFire.DAY_REST -> Ice
                    StreakFire.DAY_OUT -> Color(0xFF4A4540)
                    else -> Color.White.copy(alpha = .10f)
                }
                val last = date == yesterday
                Box(Modifier.padding(top = 4.dp).size(30.dp).graphicsLayer { if (last) { scaleX = pop.value; scaleY = pop.value } }
                    .clip(CircleShape).background(colour), contentAlignment = Alignment.Center) {
                    val mark = when (kind) { StreakFire.DAY_CLEAN -> "✓"; StreakFire.DAY_REST -> "❄"; StreakFire.DAY_OUT -> "✕"; else -> "" }
                    if (mark.isNotEmpty()) Text(mark, color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black))
                }
            }
        }
    }
}

/** Light rays turning behind the fire and confetti falling, for a celebrated day; still with Reduce Motion. */
@Composable
private fun Modifier.celebrationSky(look: FireLook, reduce: Boolean): Modifier {
    val t = rememberInfiniteTransition(label = "sky")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(18_000, easing = LinearEasing)), label = "turn")
    val fall by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3400, easing = LinearEasing)), label = "fall")
    val bits = listOf(Color(0xFFFFC53D), FireOrange, Color(0xFFFFF0A8), Color(0xFFFF5A1F), look.ink)
    return this.drawBehind {
        val c = Offset(size.width / 2f, size.height * .36f)
        rotate(if (reduce) 0f else turn, c) {
            for (i in 0 until 18) rotate(i * 20f, c) {
                val p = Path().apply { moveTo(c.x, c.y); lineTo(c.x - 26.dp.toPx(), c.y - size.height * .5f); lineTo(c.x + 26.dp.toPx(), c.y - size.height * .5f); close() }
                drawPath(p, Brush.radialGradient(listOf(look.ink.copy(alpha = .20f), Color.Transparent), center = c, radius = size.height * .42f))
            }
        }
        if (!reduce) for (i in 0 until 28) {
            val k = (fall + i * .137f) % 1f
            val x = size.width * (((i * 37) % 100) / 100f) + 18.dp.toPx() * sin(k * 6f + i)
            val y = size.height * k - 12.dp.toPx()
            rotate(i * 41f + 540f * k, Offset(x, y)) {
                drawRoundRect(bits[i % bits.size], topLeft = Offset(x - 3.5.dp.toPx(), y - 6.dp.toPx()), size = Size(7.dp.toPx(), 12.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()), alpha = .9f)
            }
        }
    }
}
