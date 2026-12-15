package app.hisn.android.nativeshell

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hisn.android.GlassMoments
import app.hisn.android.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/**
 * This week on Progress, as the premium prototype draws it (design/unrot-premium-2026-11-25):
 * one bar per day for the time given back, that day's own tree standing on it, today still
 * growing, and a line of detail for the day you tap. It replaces nothing: the questions below
 * keep their own charts. The numbers are the wood's own ([woodTrees]), so the two always agree.
 */
@Composable
internal fun UnrotWeekCard(w: WinsSummary) {
    val context = LocalContext.current
    val trees = remember(w) { woodTrees(w, GlassMoments.brokenDay(context)) }
    UnrotWeekCard(trees)
}

@Composable
internal fun UnrotWeekCard(trees: List<WoodTree>) {
    val today = LocalDate.now()
    // The last seven days, today at the end; a day before Unrot was set up has no tree.
    val week = remember(trees, today) { (6 downTo 0).map { back -> val d = today.minusDays(back.toLong()); trees.firstOrNull { it.date == d } } }
    var picked by remember(trees) { mutableIntStateOf(6) }
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val colors = MaterialTheme.colorScheme
    val gold = colors.primary
    val art = rememberTreeArt()
    val locale = appLocale()
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern(datePattern("EEE d MMM"), locale) }
    val names = TreeKind.entries.associateWith { stringResource(it.label) }
    val top = (week.maxOfOrNull { it?.gainMs ?: 0L } ?: 0L).coerceAtLeast(20 * 60_000L)
    val total = week.sumOf { it?.gainMs ?: 0L }
    val shape = RoundedCornerShape(26.dp)
    val pulse = rememberInfiniteTransition(label = "week-now")
    val shift by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "s")
    // As tall as a tree can usefully stand in a seventh of the row: a taller area only left an empty band above the trees.
    val barArea = 84.dp

    @Composable
    fun detail(t: WoodTree): String = when {
        t.today -> stringResource(R.string.wood_today)
        t.dry -> stringResource(R.string.wood_dry, dayFmt.format(t.date))
        t.gainMs < 5 * 60_000L -> stringResource(R.string.wood_small, dayFmt.format(t.date))
        else -> stringResource(R.string.wood_tree, dayFmt.format(t.date), Wins.short(t.gainMs), names[t.kind] ?: "")
    }

    Column(
        Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 10.dp, bottom = 6.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.pw_this_week),
                style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, fontWeight = FontWeight.Normal),
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            if (total > 0) Text(
                Wins.short(total),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = gold
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            week.forEachIndexed { index, t ->
                val isPicked = index == picked && t != null
                val label = today.minusDays((6 - index).toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
                val said = if (t == null) label else "$label ${detail(t)}"
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .then(if (t != null) Modifier.clickable(role = Role.Button) { if (picked != index) { picked = index; haptics.tick() } } else Modifier)
                        .semantics(mergeDescendants = true) { contentDescription = said; selected = isPicked }
                        .padding(top = 4.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (t != null && !t.today && t.gainMs > 0) Wins.short(t.gainMs) else " ",
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        color = if (isPicked) gold else colors.onSurfaceVariant
                    )
                    // The day's tree stands on one ground line; its height is the time that day gave back.
                    Box(
                        Modifier.fillMaxWidth().height(barArea + 12.dp).drawBehind {
                            val h = 6.dp.toPx()
                            drawRect(Brush.verticalGradient(listOf(Color(0xFF33402A), Color(0xFF1B2216), Color(0xFF10120E)), startY = size.height - h, endY = size.height),
                                topLeft = Offset(0f, size.height - h), size = androidx.compose.ui.geometry.Size(size.width, h))
                        },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (t == null) {
                            // a day before Unrot: an empty plot
                            Box(Modifier.padding(bottom = 9.dp).width(22.dp).height(7.dp).border(1.5.dp, Color.White.copy(alpha = .16f), CircleShape))
                        } else {
                            val share = if (t.today) .22f else (t.gainMs.toFloat() / top).coerceIn(.04f, 1f)
                            val side = 30.dp + (barArea - 30.dp) * grow(share, delayMs = 120 + index * 70)
                            val breathe = if (t.today && !reduce) 1f + .05f * kotlin.math.sin(shift * 2f * Math.PI.toFloat()) else 1f
                            Image(
                                bitmap = art.of(t), contentDescription = null,
                                modifier = Modifier.offset(y = side * .085f).size(side)
                                    .graphicsLayer { scaleX = breathe; scaleY = breathe; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f) }
                                    .then(if (isPicked) Modifier.drawBehind {
                                        drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = .38f), Color.Transparent)), radius = size.minDimension * .62f)
                                    } else Modifier)
                            )
                        }
                    }
                    Text(
                        label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        color = if (t?.today == true) gold else if (isPicked) colors.onSurface else colors.onSurfaceVariant.copy(alpha = .7f),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
        week.getOrNull(picked)?.let { t ->
            Text(detail(t), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp), color = colors.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp))
        }
    }
}
