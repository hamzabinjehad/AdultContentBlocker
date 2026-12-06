package app.hisn.android.nativeshell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.core.HonestStart
import app.hisn.android.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/*
 * Setup v2.2 steps. Researched against the owner's captures of Unchaind (89 screens) and Unrot
 * (64), and CleanPath's recording: one question per screen with every answer used; the app shown
 * working before anything is asked; the real starting point from Android instead of a quiz score;
 * the plan drawn from the person's own choices; a held commitment; a dated first milestone.
 */

internal val SetupButter = Color(0xFFE7C684)
internal val SetupTomato = Color(0xFFE5553A)
internal val SetupSage = Color(0xFF9EC39A)
internal val SetupSky = Color(0xFF9CC8E0)
internal val SetupBlush = Color(0xFFF2A08F)
internal val SetupPaper = Color(0xFFF5EFE3)

/** The small label above a headline ("ABOUT YOU"), and the headline with an optional coloured word. */
@Composable
internal fun SetupHeader(eyebrow: String, title: String, highlight: String? = null, body: String? = null, center: Boolean = false) {
    val align = if (center) TextAlign.Center else TextAlign.Start
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // No small label over the title any more: the bar above already names the part (3 Dec, round three).
        val accent = if (LocalDarkTheme.current) Color(0xFFE7C684) else Color(0xFFB07A12)
        val styled = androidx.compose.ui.text.buildAnnotatedString {
            val at = highlight?.let { title.indexOf(it) } ?: -1
            if (at < 0) append(title) else {
                append(title.substring(0, at))
                pushStyle(androidx.compose.ui.text.SpanStyle(color = accent))
                append(highlight!!)
                pop()
                append(title.substring(at + highlight.length))
            }
        }
        Text(styled, style = MaterialTheme.typography.headlineLarge.storySerif(), textAlign = align,
            modifier = Modifier.fillMaxWidth().semantics { heading() })
        if (body != null) {
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align, modifier = Modifier.fillMaxWidth())
        }
    }
}

// See it work: four demos of the real screens (setup v2 opens with the adult page), each with
// numbered markers and a legend.

@Composable
internal fun DemoStep(page: Int, reason: String = "") {
    val (eyebrow, title, highlight) = when (page) {
        0 -> Triple(R.string.demo_0_eyebrow, R.string.demo_0_title, R.string.demo_0_word)
        1 -> Triple(R.string.demo_1_eyebrow, R.string.s3_demo1_title, R.string.demo_1_word)
        2 -> Triple(R.string.demo_2_eyebrow, R.string.s3_demo2_title, R.string.demo_2_word)
        else -> Triple(R.string.demo_3_eyebrow, R.string.demo_3_title, R.string.demo_3_word)
    }
    val legend = when (page) {
        0 -> listOf(R.string.demo_0_a, R.string.demo_0_b, R.string.demo_0_c)
        1 -> listOf(R.string.s3_demo1_a, R.string.demo_1_b, R.string.demo_1_c)
        2 -> listOf(R.string.demo_2_a, R.string.demo_2_b, R.string.demo_2_c)
        else -> listOf(R.string.demo_3_a, R.string.demo_3_b, R.string.demo_3_c)
    }
    SetupHeader(stringResource(eyebrow), stringResource(title), stringResource(highlight))
    // The demo plays by itself; the legend lights the line that is happening now (UnrotDemoStories.kt).
    // The breath film comes before the app picker, so it names four common apps in turn, one per loop.
    val (now, loop) = DemoStory(page, reason, if (page == 2) S3BreathApps else emptyList())
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        legend.forEachIndexed { index, text ->
            val lit = grow(if (index == now) 1f else 0f)
            Row(Modifier.graphicsLayer { alpha = .5f + .5f * lit }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Marker(index + 1, small = true)
                Text(if (page == 2 && index == 0) stringResource(R.string.s3_demo2_a, S3BreathApps[loop]) else stringResource(text), style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (index == now) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(3) { i ->
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = if (i == page) 18.dp else 6.dp, height = 6.dp)
                    .background(if (i <= page) S3Gold else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f), CircleShape)
            )
        }
    }
}

@Composable
private fun Marker(number: Int, small: Boolean = false) {
    Box(
        Modifier
            .size(if (small) 22.dp else 28.dp)
            .background(SetupButter, CircleShape)
            .border(2.dp, UnrotInk, CircleShape),
        contentAlignment = Alignment.Center
    ) { Text("$number", style = MaterialTheme.typography.labelLarge, color = UnrotInk, fontWeight = FontWeight.Bold) }
}

// About you.

/**
 * Setup v2: "What brings you here?" Porn and adult content is the first answer. Each answer is kept
 * under the goal key the rest of setup already reads, so later steps still fit the plan to it:
 * adult content → "adult" (the adult switches and pledge line), endless feeds → "less" (feeds
 * closed), too much phone time → "evenings" (a daily limit on the top app), late nights → "sleep"
 * (quiet hours from 23:00). It is never shown on a share card, a widget or a notification.
 */
internal val SetupGoalChoices = listOf(
    Triple("adult", R.drawable.unrot_3d_eye, R.string.ob2_goal_adult to R.string.ob2_goal_adult_body),
    Triple("less", R.drawable.unrot_3d_mobile, R.string.ob2_goal_feeds to R.string.ob2_goal_feeds_body),
    Triple("evenings", R.drawable.unrot_3d_hourglass, R.string.ob2_goal_time to R.string.ob2_goal_time_body),
    Triple("sleep", R.drawable.unrot_3d_moon, R.string.ob2_goal_nights to R.string.ob2_goal_nights_body)
)

/** The 3D object for a goal, the same in setup and on Progress. */
internal fun goalArt(key: String): Int = when (key) {
    "sleep" -> R.drawable.unrot_3d_moon
    "focus" -> R.drawable.unrot_3d_target
    "evenings" -> R.drawable.unrot_3d_heart
    "adult" -> R.drawable.unrot_3d_shield
    "mornings" -> R.drawable.unrot_3d_sun
    else -> R.drawable.unrot_3d_leaf
}

/** The warm fill of a chosen answer: butter on ivory, a gold tint at night. */
@Composable
internal fun chosenFill(): Color = if (LocalDarkTheme.current) Color(0xFF2A2416) else Color(0xFFFFF4D6)

// Your real starting point.

internal fun setupHour(hour: Int) = String.format(java.util.Locale.ROOT, "%02d:00", ((hour % 24) + 24) % 24)

// What it adds up to.

// Your time back.

// Your plan, drawn from the person's own choices.

// The three notifications, exactly as they look.

// Hold to begin.

// Age: optional, on this phone, and only used to make the year numbers personal.

internal val AgeBands = listOf("u18" to 16, "18" to 21, "25" to 30, "35" to 40, "45" to 50, "55" to 62)
