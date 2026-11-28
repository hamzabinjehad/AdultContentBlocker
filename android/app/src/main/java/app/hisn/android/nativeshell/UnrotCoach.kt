package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Mini onboardings (design/unrot-premium-2026-11-26-core/mini.html): the first time a person opens a
 * place, a light falls on the one thing to do there, a brass hand shows the movement, and one card
 * says it in a line. A tap goes on. Each place shows its hint once. Used sparingly, by the owner's wish
 * (27 Nov 2026: "don't explain everything in the app with the hand"): one hint per place, and only for a
 * movement that is not a plain button (turn the dial, hold to leave, tap a gold word, tap the plant). Never placed over a hard moment
 * (a closed page, Help now). Unrot only; Today keeps its own older tour (UnrotHelp.kt).
 */

internal enum class CoachMove { Tap, Hold, Down, Turn, Follow }

internal class CoachHint(val target: String, val title: Int, val body: Int, val move: CoachMove = CoachMove.Tap, val round: Boolean = false)

internal object Coach {
    val targets = mutableStateMapOf<String, Rect>()
    private const val PREFS = "unrot-coach"
    fun done(context: Context, key: String): Boolean = runCatching {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key, false)
    }.getOrDefault(true)
    fun finish(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, true).apply()
    }
    /** For "Show the hints again". */
    fun reset(context: Context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply() }
}

/** Marks the thing a hint points at. */
internal fun Modifier.coachTarget(key: String): Modifier = onGloballyPositioned { Coach.targets[key] = it.boundsInRoot() }

/**
 * The brass pointing hand, showing one movement over and over: it comes in, the fingertip lands, a ring of
 * light spreads from the touch, and it lifts away. The fingertip is at the top left of its box
 * ([TipX], [TipY]), so placing the box there puts the finger on the thing.
 */
internal const val TipX = .27f
internal const val TipY = .05f

@Composable
internal fun CoachHand(move: CoachMove, modifier: Modifier = Modifier, travel: Float = 112f) {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "hand")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(when (move) {
        CoachMove.Hold -> 3000; CoachMove.Turn -> 2800; CoachMove.Follow -> 4000; CoachMove.Down -> 2200; else -> 1900
    }, easing = LinearEasing), RepeatMode.Restart), label = "p")
    fun ease(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
    // 0..1 how far the finger has come in, and 0..1 how hard it presses.
    val come = if (reduce) 1f else when (move) {
        CoachMove.Tap -> ease(p / .30f) * (1f - ease((p - .78f) / .22f))
        CoachMove.Hold -> ease(p / .18f) * (1f - ease((p - .86f) / .14f))
        CoachMove.Down -> ease(p / .16f) * (1f - ease((p - .84f) / .16f))
        else -> 1f
    }
    val press = if (reduce) 0f else when (move) {
        CoachMove.Tap -> ease((p - .30f) / .08f) * (1f - ease((p - .50f) / .12f))
        CoachMove.Hold -> ease((p - .18f) / .08f) * (1f - ease((p - .78f) / .08f))
        CoachMove.Down -> ease((p - .16f) / .06f) * (1f - ease((p - .78f) / .06f))
        else -> 0f
    }
    val slide = if (move == CoachMove.Down && !reduce) ease((p - .24f) / .50f) else 0f
    val turn = if (move == CoachMove.Turn && !reduce) (p * 2 * PI).toFloat() else 0f
    val swell = if (move == CoachMove.Follow && !reduce) .5f - .5f * cos(p * 2 * PI).toFloat() else 0f
    val gold = Color(0xFFF8E8C0)
    Box(modifier.size(64.dp).graphicsLayer {
        val d = density
        translationX = (1f - come) * 26f * d + (if (move == CoachMove.Turn) 62f * d * sin(turn) else 0f)
        translationY = (1f - come) * 34f * d + slide * travel * d + (if (move == CoachMove.Turn) -62f * d * cos(turn) + 40f * d else 0f)
        alpha = if (move == CoachMove.Follow) .6f + .4f * swell else come.coerceIn(0f, 1f)
    }.drawBehind {
        // the touch: a ring of light spreading from the fingertip, and a soft dot while it presses
        val tip = Offset(size.width * TipX, size.height * TipY)
        val since = when (move) { CoachMove.Tap -> (p - .34f) / .40f; CoachMove.Down -> (p - .20f) / .30f; else -> -1f }
        if (since in 0f..1f) drawCircle(gold.copy(alpha = .75f * (1f - since)), 8.dp.toPx() + 30.dp.toPx() * since, tip, style = Stroke(2.dp.toPx()))
        if (move == CoachMove.Hold && press > 0f) {
            val fill = ((p - .22f) / .56f).coerceIn(0f, 1f)
            drawArc(gold.copy(alpha = .9f * press), -90f, 360f * fill, false, Offset(tip.x - 22.dp.toPx(), tip.y - 22.dp.toPx()), Size(44.dp.toPx(), 44.dp.toPx()), style = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        if (press > 0f) drawCircle(gold.copy(alpha = .35f * press), 13.dp.toPx(), tip)
        if (move == CoachMove.Down && slide > 0f && slide < 1f) drawLine(Brush.verticalGradient(listOf(Color.Transparent, gold.copy(alpha = .5f)), tip.y - 60.dp.toPx(), tip.y), Offset(tip.x, tip.y - 60.dp.toPx() * slide), tip, 3.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
    }) {
        Image(painterResource(R.drawable.unrot_3d_point), contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(TipX, TipY)
            val sc = (1f - .09f * press) * (if (move == CoachMove.Follow) .85f + .3f * swell else 1f); scaleX = sc; scaleY = sc
        })
    }
}

/** The hints of one place, laid over it. Call it last inside a box that fills the screen. */
@Composable
internal fun UnrotCoach(key: String, hints: List<CoachHint>) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var show by remember(key) { mutableStateOf(!Coach.done(context, key)) }
    var index by remember(key) { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (!show) return
    val live = hints.filter { Coach.targets.containsKey(it.target) }
    if (live.isEmpty()) return
    val hint = live[index.coerceAtMost(live.lastIndex)]
    val raw = Coach.targets[hint.target] ?: return
    val density = LocalDensity.current
    val pad = with(density) { 10.dp.toPx() }
    val appear by animateFloatAsState(1f, tween(350), label = "coach")
    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned { origin = it.boundsInRoot().topLeft }.graphicsLayer { alpha = appear }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (index >= live.lastIndex) { haptics.confirm(); Coach.finish(context, key); show = false } else { haptics.tap(); index++ }
            }
    ) {
        val r = raw.translate(-origin.x, -origin.y)
        val cx by animateFloatAsState(r.center.x, tween(450), label = "cx")
        val cy by animateFloatAsState(r.center.y, tween(450), label = "cy")
        val w by animateFloatAsState(if (hint.round) maxOf(r.width, r.height) + pad * 2 else r.width + pad * 2, tween(450), label = "w")
        val h by animateFloatAsState(if (hint.round) maxOf(r.width, r.height) + pad * 2 else r.height + pad * 2, tween(450), label = "h")
        val gold = Color(0xFFE7C684)
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.72f))
            val corner = CornerRadius(if (hint.round) w / 2f else minOf(h / 2f, 26.dp.toPx()))
            drawRoundRect(Color.Transparent, Offset(cx - w / 2f, cy - h / 2f), Size(w, h), corner, blendMode = BlendMode.Clear)
            drawRoundRect(gold.copy(alpha = .75f), Offset(cx - w / 2f, cy - h / 2f), Size(w, h), corner, style = Stroke(2.dp.toPx()))
        }
        CoachHand(hint.move, Modifier.offset { IntOffset((cx - 64.dp.toPx() * TipX).roundToInt(), (cy - 64.dp.toPx() * TipY).roundToInt()) })
        val heightPx = with(density) { maxHeight.toPx() }
        val below = cy < heightPx * .5f
        val y = with(density) { if (below) (cy + h / 2f).toDp() + 86.dp else (cy - h / 2f).toDp() - 150.dp }
        Column(
            Modifier.offset(y = y.coerceIn(16.dp, maxHeight - 150.dp)).padding(horizontal = 18.dp).widthIn(max = 520.dp).fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Color(0xFF2A2A2E), Color(0xFF1C1C1F)))).padding(16.dp)
        ) {
            Text(stringResource(hint.title), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp, fontWeight = FontWeight.Normal),
                color = Color(0xFFF8E8C0), modifier = Modifier.semantics { heading() })
            Text(stringResource(hint.body), style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp), color = Color(0xFFA9A399),
                modifier = Modifier.padding(top = 3.dp))
            Text(stringResource(R.string.co_step, index.coerceAtMost(live.lastIndex) + 1, live.size), style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6C6861), modifier = Modifier.padding(top = 6.dp))
        }
    }
}
