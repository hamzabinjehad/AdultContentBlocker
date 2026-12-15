package app.hisn.android.nativeshell

import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The shared look of the Unlure setup (prototype v89, design/unlure-onboarding-premium-2026-11-29).
 * Both the quick path and the guided path use these, so the short way is as finished as the long one.
 */

private val SetupGold = Color(0xFFE7C684)
private val SetupGoldInk = Color(0xFF1C1404)
private val SetupStone = Color(0xFF1B1B1D)

/** True when the system asks for no motion: every loop here stops and shows its resting frame. */
@Composable
private fun stillMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * A brass object on its lit stone plate. The painted objects lose their detail when they are small
 * and loose on the page, so in the setup they are never under 56 dp and always sit on this plate.
 */
@Composable
internal fun StoneWell(art: Int, size: Dp = 56.dp, modifier: Modifier = Modifier) {
    val side = if (size < 56.dp) 56.dp else size
    val shape = RoundedCornerShape(percent = 31)
    Box(
        modifier
            .size(side)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2C2B29), Color(0xFF161617), Color(0xFF101011))))
            .drawBehind {
                // The lamp catches the top edge; the bottom falls into shade.
                drawRect(Brush.verticalGradient(listOf(Color(0x21FFF0D2), Color.Transparent), endY = this.size.height * 0.16f))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x73000000)), startY = this.size.height * 0.72f))
            },
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(side * 0.86f))
    }
}

/**
 * The lit stage behind a jar or a tree: a lamp beam from above, a warm glow, light on the floor
 * and a few slow motes. [tint] is the lamp's colour, which changes with the part of the story.
 */
@Composable
internal fun SetupStage(modifier: Modifier = Modifier, tint: Color = SetupGold, content: @Composable () -> Unit) {
    val still = stillMotion()
    val loop = rememberInfiniteTransition(label = "stage")
    val breath by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow")
    val turn by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "motes")
    val b = if (still) 0.5f else breath
    val t = if (still) 0f else turn
    Box(
        modifier.drawBehind {
            val w = size.width; val h = size.height; val cx = w / 2
            // Soft light from above: a wide, feathered glow, never a cone with edges.
            // Drawn as a squashed circle so it fades to nothing on every side (an oval cut the gradient off in a faint box).
            withTransform({ scale(1f, 0.72f, Offset(cx, h * 0.18f)) }) {
                drawCircle(
                    Brush.radialGradient(listOf(tint.copy(alpha = 0.13f + 0.04f * b), tint.copy(alpha = 0.04f), Color.Transparent),
                        center = Offset(cx, h * 0.18f), radius = w * 0.62f),
                    radius = w * 0.62f, center = Offset(cx, h * 0.18f)
                )
            }
            drawCircle(
                Brush.radialGradient(listOf(tint.copy(alpha = 0.34f + 0.10f * b), tint.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(cx, h * 0.52f), radius = w * 0.52f),
                radius = w * 0.52f, center = Offset(cx, h * 0.52f)
            )
            drawOval(
                Brush.radialGradient(listOf(tint.copy(alpha = 0.30f + 0.08f * b), Color.Transparent),
                    center = Offset(cx, h * 0.90f), radius = w * 0.34f),
                topLeft = Offset(cx - w * 0.36f, h * 0.84f), size = Size(w * 0.72f, h * 0.12f)
            )
            repeat(8) { i ->
                val a = (t + i / 8f) * 2f * PI.toFloat()
                val r = w * (0.30f + 0.05f * (i % 3))
                val at = Offset(cx + cos(a) * r, h * 0.50f + sin(a) * r * 0.55f)
                val near = (sin(a) + 1f) / 2f
                drawCircle(Color(0xFFFFF5D6).copy(alpha = 0.25f + 0.55f * near), 2.5f + 2f * near, at)
                drawCircle(tint.copy(alpha = 0.18f * near), 9f, at)
            }
        },
        contentAlignment = Alignment.Center
    ) { content() }
}

/**
 * The main button of the setup: a gold pill with a slow sheen crossing it, the label centred.
 * Disabled it turns to stone. [stone] is the quiet version for a second choice.
 */
@Composable
internal fun SetupCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stone: Boolean = false
) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current || stillMotion()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !reduce) 0.975f else 1f, if (reduce) snap() else spring(dampingRatio = 0.7f, stiffness = 500f), label = "press")
    // The sheen crosses in about a second, then rests for five.
    val sweep = if (reduce || !enabled || stone) null else rememberInfiniteTransition(label = "sheen").animateFloat(0f, 6.5f, infiniteRepeatable(tween(6500, easing = LinearEasing)), label = "sweep")
    val gold = enabled && !stone
    val top by animateColorAsState(if (gold) Color(0xFFFFE6B1) else SetupStone, if (reduce) snap() else tween(180), label = "cta top")
    val bottom by animateColorAsState(if (gold) Color(0xFFD9AD61) else SetupStone, if (reduce) snap() else tween(180), label = "cta bottom")
    val ink by animateColorAsState(
        if (gold) SetupGoldInk else if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        if (reduce) snap() else tween(180), label = "cta ink"
    )
    val shape = RoundedCornerShape(29.dp)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .drawWithContent {
                drawContent()
                if (gold) {
                    drawRect(Brush.verticalGradient(listOf(Color(0x8CFFFFFF), Color.Transparent), endY = 3f))
                    val sheen = sweep?.value ?: 6.5f
                    if (sheen < 1.2f) {
                        val x = (sheen / 1.2f) * (size.width * 1.6f) - size.width * 0.3f
                        drawRect(Brush.linearGradient(
                            listOf(Color.Transparent, Color(0x45FFFFFF), Color.Transparent),
                            start = Offset(x - size.width * 0.14f, 0f), end = Offset(x + size.width * 0.14f, size.height)
                        ))
                    }
                }
            }
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button) { haptics.tap(); onClick() }
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = text,
            // Announce one stable action name, never the outgoing and incoming labels together.
            modifier = Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
            transitionSpec = {
                if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else (slideInVertically(tween(180)) { it / 5 } + fadeIn(tween(140))) togetherWith
                    (slideOutVertically(tween(120)) { -it / 6 } + fadeOut(tween(90)))
            },
            label = "cta label"
        ) { label ->
            Text(
                label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ink,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * The quiet top bar, as in v89: back, five thin segments (one per part: done ones full, this one
 * filling), the part's name centred under them, and a round "?" for "why we ask".
 */
@Composable
internal fun SetupQuietBar(part: String, index: Int, fill: Float, spoken: String, onBack: () -> Unit, onWhy: (() -> Unit)?, parts: Int = 5) {
    val colors = MaterialTheme.colorScheme
    val shown by androidx.compose.runtime.key(index, parts) { animateFloatAsState(fill.coerceIn(0f, 1f), if (LocalReduceMotion.current) snap() else tween(420, easing = FastOutSlowInEasing), label = "setup progress") }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.unrot_setup_back))
        }
        Column(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(parts) { i ->
                    val full = when { i < index -> 1f; i == index -> shown; else -> 0f }
                    Box(Modifier.weight(1f).height(4.dp).background(colors.onSurface.copy(alpha = 0.17f), CircleShape)) {
                        if (full > 0f) Box(Modifier.fillMaxWidth(full).height(4.dp).background(Brush.horizontalGradient(listOf(SetupGold, S3Gold2)), CircleShape))
                    }
                }
            }
            Text(
                "${index + 1} / $parts   ·   ${part.uppercase(appLocale())}",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = .8.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurface, textAlign = TextAlign.Center
            )
        }
        if (onWhy != null) {
            val why = stringResource(R.string.why_title)
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = why, onClick = onWhy)
                    .semantics { contentDescription = why },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(30.dp).drawBehind {
                        drawCircle(Color.White.copy(alpha = 0.16f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                    },
                    contentAlignment = Alignment.Center
                ) { Text("?", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
            }
        } else Spacer(Modifier.size(48.dp))
    }
}

/** The five parts of the story, in the owner's order: the problem, what it does, the fix, how, the plan. */
internal object SetupParts {
    val names = listOf(R.string.sp_part_1, R.string.sp_part_2, R.string.sp_part_3, R.string.sp_part_4, R.string.sp_part_5)
    val short = listOf(R.string.sp_rail_1, R.string.sp_rail_2, R.string.sp_rail_3, R.string.sp_rail_4, R.string.sp_rail_5)
    val titles = listOf(R.string.sp_ch_1, R.string.sp_ch_2, R.string.sp_ch_3, R.string.sp_ch_4, R.string.sp_ch_5)
    val lines = listOf(R.string.sp_ch_1_line, R.string.sp_ch_2_line, R.string.sp_ch_3_line, R.string.sp_ch_4_line, R.string.sp_ch_5_line)
    /** The jar tells the story: a seed, cracked, sealed with gold, growing, a tree. */
    val jars = listOf(R.drawable.unlure_jar_seed, R.drawable.unlure_jar_cracked, R.drawable.unlure_jar_gold, R.drawable.unlure_jar_sapling, R.drawable.unlure_jar_tree)
    /** The lamp over each part: warm, ember, moss, green-gold, gold. */
    val lamps = listOf(Color(0xFFE7C684), Color(0xFFE08A5C), Color(0xFFB9C98A), Color(0xFFCFD88A), Color(0xFFF0CF85))
}
