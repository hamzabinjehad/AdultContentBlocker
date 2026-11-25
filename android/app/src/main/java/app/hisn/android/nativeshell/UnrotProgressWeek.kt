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
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("EEE d MMM", locale) }
    val names = TreeKind.entries.associateWith { stringResource(it.label) }
    val top = (week.maxOfOrNull { it?.gainMs ?: 0L } ?: 0L).coerceAtLeast(20 * 60_000L)
    val total = week.sumOf { it?.gainMs ?: 0L }
    val shape = RoundedCornerShape(26.dp)
    val pulse = rememberInfiniteTransition(label = "week-now")
    val shift by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "s")
    val barArea = 118.dp

    @Composable
    fun detail(t: WoodTree): String = when {
        t.today -> stringResource(R.string.wood_today)
        t.dry -> stringResource(R.string.wood_dry, dayFmt.format(t.date))
        t.gainMs < 5 * 60_000L -> stringResource(R.string.wood_small, dayFmt.format(t.date))
        else -> stringResource(R.string.wood_tree, dayFmt.format(t.date), Wins.short(t.gainMs), names[t.kind] ?: "")
    }

    Column(
        Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(colors.surfaceContainer).padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.pw_this_week).uppercase(locale),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = gold,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            if (total > 0) Text(
                Wins.short(total),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFFB9DC98),
                modifier = Modifier.background(Color(0x1F9FD070), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            week.forEachIndexed { index, t ->
                val isPicked = index == picked && t != null
                val label = today.minusDays((6 - index).toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, locale)
                val said = if (t == null) label else "$label ${detail(t)}"
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .then(if (isPicked) Modifier.background(Color.White.copy(alpha = .045f)).border(1.dp, Color.White.copy(alpha = .07f), RoundedCornerShape(16.dp)) else Modifier)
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
                    Box(Modifier.fillMaxWidth().height(barArea + 30.dp), contentAlignment = Alignment.BottomCenter) {
                        if (t == null) {
                            // a day before Unrot: an empty place
                            Box(Modifier.width(26.dp).height(18.dp).border(1.5.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(10.dp)))
                        } else {
                            val share = if (t.today) .22f else (t.gainMs.toFloat() / top).coerceIn(.04f, 1f)
                            val h = barArea * grow(share, delayMs = 120 + index * 70)
                            val fill = when {
                                isPicked || t.today -> Brush.verticalGradient(listOf(Color(0xFFF7E6BB), gold, Color(0xFFCFA558)))
                                else -> Brush.verticalGradient(listOf(Color(0xFF4A4638), Color(0xFF2A2925)))
                            }
                            Box(
                                Modifier.width(30.dp).height(h)
                                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 5.dp, bottomEnd = 5.dp))
                                    .background(fill)
                                    .then(
                                        // today's bar is still growing: light stripes run across it
                                        if (t.today && !reduce) Modifier.drawWithContent {
                                            drawContent()
                                            val step = 14.dp.toPx(); var x = -size.height + shift * step
                                            while (x < size.width) {
                                                drawLine(Color.White.copy(alpha = .22f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 5.dp.toPx())
                                                x += step
                                            }
                                        } else Modifier
                                    )
                            )
                            Image(
                                bitmap = art.of(t), contentDescription = null,
                                modifier = Modifier.align(Alignment.BottomCenter).offset(y = -(h - 5.dp)).size(if (isPicked) 38.dp else 32.dp)
                            )
                        }
                    }
                    Text(
                        label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                        color = if (isPicked) colors.onSurface else colors.onSurfaceVariant.copy(alpha = .7f)
                    )
                }
            }
        }
        week.getOrNull(picked)?.let { t ->
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .04f)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(bitmap = art.of(t), contentDescription = null, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Text(detail(t), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
