package app.hisn.android.nativeshell

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.GlassMoments
import app.hisn.android.R

/*
 * Progress as the approved mockup draws it (design/unrot-premium-2026-11-25/progress-v2): a range
 * switch, the days of a month or of all time as bars with an average line, the next kind of tree
 * as one row, a large gauge, what has been earned, and the habits as rings. Every number is one
 * the page already had; nothing here is invented.
 */

private val GoldTop = Color(0xFFF5E1B0)
private val GoldBot = Color(0xFFCFA558)

/** Week, month or all time. The chosen one is gold. */
@Composable
internal fun ProgressRangeSwitch(range: Int, onPick: (Int) -> Unit) {
    val labels = listOf(stringResource(R.string.pr_week), stringResource(R.string.pr_month), stringResource(R.string.pr_all))
    val haptics = rememberHisnHaptics()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = .05f))
            .border(1.dp, Color.White.copy(alpha = .07f), RoundedCornerShape(15.dp)).padding(3.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val on = index == range
            Text(
                label, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                color = if (on) Color(0xFF1C1404) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .then(if (on) Modifier.background(Brush.verticalGradient(listOf(GoldTop, GoldBot))) else Modifier)
                    .clickable(role = Role.Tab) { if (!on) { haptics.tick(); onPick(index) } }
                    .semantics { selected = on }
                    .padding(vertical = 8.dp)
            )
        }
    }
}

/** A month, or every day so far, as slim bars of time given back, with the total and a dashed line for the average. */
@Composable
internal fun UnrotRangeCard(w: WinsSummary, days: Int, title: String) {
    val context = LocalContext.current
    // The saved gains reach past the four weeks Android remembers: one bar per day from the first
    // counted day to yesterday (a day with nothing saved is an empty bar). Without saved gains yet,
    // the wood's own days as before.
    val all = remember(w) {
        if (w.gains.isEmpty()) woodTrees(w, GlassMoments.brokenDay(context)).filter { !it.today }.map { it.gainMs }
        else {
            val yesterday = java.time.LocalDate.now().minusDays(1)
            generateSequence(java.time.LocalDate.ofEpochDay(w.gains.keys.minOf { it.toEpochDay() })) { it.plusDays(1) }.takeWhile { !it.isAfter(yesterday) }
                .map { w.gains[it] ?: 0L }.toList()
        }
    }
    val shown = if (days > 0) all.takeLast(days) else all.takeLast(120)
    val colors = MaterialTheme.colorScheme
    val gold = colors.primary
    val shape = RoundedCornerShape(26.dp)
    val total = shown.sum()
    val top = (shown.maxOrNull() ?: 0L).coerceAtLeast(20 * 60_000L)
    val avg = if (shown.isNotEmpty()) total / shown.size else 0L
    val fill = grow(1f, 150)
    Column(
        Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(colors.surfaceContainer).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = gold,
                modifier = Modifier.weight(1f).semantics { heading() })
            if (total > 0) Text(Wins.short(total), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFFB9DC98),
                modifier = Modifier.background(Color(0x1F9FD070), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp))
        }
        if (shown.isEmpty()) {
            Text(stringResource(R.string.pr_range_empty), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 18.dp, bottom = 12.dp))
        } else {
            val said = Wins.short(total)
            Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(120.dp).semantics { contentDescription = said }) {
                val n = shown.size
                val gap = if (n > 45) 1.dp.toPx() else 3.dp.toPx()
                val bw = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
                shown.forEachIndexed { i, gain ->
                    val h = (size.height * (gain.toFloat() / top).coerceIn(.03f, 1f)) * fill
                    val last = i == n - 1
                    drawRoundRect(
                        if (last) Brush.verticalGradient(listOf(Color(0xFFF7E6BB), gold, GoldBot)) else Brush.verticalGradient(listOf(Color(0xFF5A543F), Color(0xFF2E2C26))),
                        topLeft = Offset(i * (bw + gap), size.height - h), size = Size(bw, h), cornerRadius = CornerRadius(minOf(bw / 2, 4.dp.toPx()))
                    )
                }
                val y = size.height * (1f - (avg.toFloat() / top).coerceIn(0f, 1f))
                drawLine(Color.White.copy(alpha = .28f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            }
            if (avg >= 60_000L) Text(stringResource(R.string.start_guess_value, Wins.short(avg)), style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** The next kind of tree as one row with its ring; a tap opens the whole seed box. */
@Composable
internal fun UnrotNextKindRow(day: Int, onOpen: () -> Unit) {
    val kinds = TreeKind.entries
    val next = kinds.firstOrNull { it.unlockDay > day }
    if (next == null) { UnrotRow(R.drawable.unrot_3d_leaf, stringResource(R.string.sb_title), stringResource(R.string.sb_sub), onClick = onOpen); return }
    val art = rememberTreeArt()
    val name = stringResource(next.label)
    val colors = MaterialTheme.colorScheme
    val gold = colors.primary
    val before = kinds.last { it.unlockDay <= day.coerceAtLeast(1) }.unlockDay
    val part = grow(((day - before).toFloat() / (next.unlockDay - before).coerceAtLeast(1)).coerceIn(0f, 1f), 200)
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val shape = RoundedCornerShape(22.dp)
    val left = next.unlockDay - day
    Row(
        Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(colors.surfaceContainer)
            .clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(52.dp).drawBehind {
            val wpx = 4.dp.toPx(); val inset = wpx / 2
            drawArc(Color.White.copy(alpha = .10f), 0f, 360f, false, Offset(inset, inset), Size(size.width - wpx, size.height - wpx), style = Stroke(wpx))
            drawArc(gold, -90f, 360f * part, false, Offset(inset, inset), Size(size.width - wpx, size.height - wpx), style = Stroke(wpx, cap = StrokeCap.Round))
        }, contentAlignment = Alignment.Center) {
            Image(bitmap = when (next) {
                TreeKind.PINE -> art.pine; TreeKind.CHERRY -> art.cherry; TreeKind.LEMON -> art.lemon
                TreeKind.OLIVE -> art.olive; TreeKind.WILLOW -> art.willow; else -> art.oak
            }, contentDescription = null, colorFilter = grey, modifier = Modifier.size(34.dp).alpha(.7f))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.wood_next, name, next.unlockDay), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(pluralStringResource(R.plurals.pr_days, left, left), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Text("›", fontSize = 22.sp, color = colors.onSurfaceVariant)
    }
}

/** What the days so far have earned: reached in colour, the next ones waiting. Nothing here can be lost. */
@Composable
internal fun UnrotEarnedRow(day: Int) {
    val colors = MaterialTheme.colorScheme
    val gold = colors.primary
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val medals = listOf(
        // The first tree stands at the end of day one, so it is earned from day 2: nothing is lit before it exists.
        Triple(2, R.drawable.unrot_3d_leaf, stringResource(R.string.pr_first_tree)),
        Triple(7, R.drawable.unrot_3d_medal, pluralStringResource(R.plurals.pr_days, 7, 7)),
        Triple(14, R.drawable.unrot_3d_trophy, pluralStringResource(R.plurals.pr_days, 14, 14)),
        Triple(30, R.drawable.unrot_3d_star, pluralStringResource(R.plurals.pr_days, 30, 30))
    )
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(stringResource(R.string.pr_earned), style = MaterialTheme.typography.titleLarge.storySerif(),
            modifier = Modifier.padding(start = 2.dp, top = 6.dp).semantics { heading() })
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            medals.forEachIndexed { index, (at, icon, label) ->
                val won = day >= at
                val shape = RoundedCornerShape(20.dp)
                Column(
                    Modifier.weight(1f).popIn(index).unrotFrame(shape, hero = won).clip(shape).background(colors.surfaceContainer)
                        .then(if (won) Modifier.drawBehind { drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = .20f), Color.Transparent)), radius = size.minDimension * .7f) } else Modifier)
                        .padding(horizontal = 4.dp, vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Image(painterResource(icon), contentDescription = null, colorFilter = if (won) null else grey,
                        modifier = Modifier.size(40.dp).alpha(if (won) 1f else .4f))
                    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        color = if (won) colors.onSurface else colors.onSurfaceVariant.copy(alpha = .6f))
                }
            }
        }
    }
}

/**
 * "Am I better than before?" as one sentence and two lines: before and now. While the phone is
 * still learning the person's normal, the same card says so in words instead of an empty gauge.
 */
@Composable
internal fun ProgressGauge(less: Int?, title: String, body: String, beforeMs: Long = 0L, nowMs: Long = 0L, learnDay: Int = 0, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(colors.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (less != null && beforeMs > 0L) {
            val part = grow((less / 100f).coerceIn(0f, 1f), 250)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(232.dp).height(124.dp).drawBehind {
                    val wpx = 13.dp.toPx()
                    val d = size.width - wpx
                    val at = Offset(wpx / 2, wpx / 2); val arc = Size(d, d)
                    drawArc(Color.White.copy(alpha = .09f), 180f, 180f, false, at, arc, style = Stroke(wpx, cap = StrokeCap.Round))
                    if (part > 0f) drawArc(Brush.horizontalGradient(listOf(Color(0xFF9FD07A), Color(0xFFF8E8C0))), 180f, 180f * part, false, at, arc, style = Stroke(wpx, cap = StrokeCap.Round))
                }, contentAlignment = Alignment.BottomCenter) {
                    Text("$less%", style = MaterialTheme.typography.displayMedium.storySerif().copy(
                        fontSize = 50.sp, lineHeight = 54.sp,
                        brush = Brush.verticalGradient(listOf(Color(0xFFFFF6DC), Color(0xFFF8E8C0), Color(0xFFE7C684)))),
                        modifier = Modifier.padding(bottom = 2.dp).semantics { heading() })
                }
                Text(title.replaceFirstChar { it.lowercase() } + " " + stringResource(R.string.pr_than_before), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
            // now and before on one line, the gold part is what is left of the old time
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(buildAnnotatedString { append(stringResource(R.string.wins_now).lowercase()); append(" "); withStyle(SpanStyle(color = colors.onSurface, fontWeight = FontWeight.SemiBold)) { append(Usage.formatDuration(nowMs)) } },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = colors.onSurfaceVariant, maxLines = 1)
                val keep = grow((nowMs.toFloat() / beforeMs).coerceIn(.03f, 1f), 300)
                Box(Modifier.weight(1f).height(6.dp).drawBehind {
                    val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    drawRoundRect(Color.White.copy(alpha = .10f), cornerRadius = r)
                    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF9FD07A), Color(0xFFF8E8C0)), endX = (size.width * keep).coerceAtLeast(1f)), size = Size(size.width * keep, size.height), cornerRadius = r)
                })
                Text(buildAnnotatedString { append(stringResource(R.string.wins_before_short).lowercase()); append(" "); withStyle(SpanStyle(color = colors.onSurface, fontWeight = FontWeight.SemiBold)) { append(Usage.formatDuration(beforeMs)) } },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = colors.onSurfaceVariant, maxLines = 1)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Image(painterResource(R.drawable.unrot_3d_hourglass), contentDescription = null, modifier = Modifier.size(44.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal),
                        modifier = Modifier.semantics { heading() })
                    Text(body, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp), color = colors.onSurfaceVariant)
                }
            }
            // The wait has an end: one bar for each day of the first week, filled as they pass.
            if (learnDay in 1..7) Text(stringResource(R.string.anp_gauge_learn_day, learnDay), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.SemiBold, color = Color(0xFFE7C684))
            if (learnDay in 1..7) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 1..7) Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (i <= learnDay) Brush.horizontalGradient(listOf(Color(0xFFC59A4F), Color(0xFFF8E8C0))) else Brush.horizontalGradient(listOf(Color(0xFF2C2C30), Color(0xFF2C2C30)))))
            }
        }
    }
}

internal class HabitSpec(val icon: Int, val color: Color, val title: String, val body: String, val fraction: Float, val value: String = "", val unit: String = "")

/** A habit as a ring around its brass object, with its one line beside it. */
@Composable
internal fun HabitTile(h: HabitSpec, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val part = grow(h.fraction.coerceIn(0f, 1f), 250)
    Row(
        modifier.unrotFrame(shape).clip(shape).background(colors.surfaceContainer).padding(horizontal = 12.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(Modifier.size(56.dp).drawBehind {
            val wpx = 4.5.dp.toPx(); val inset = wpx / 2
            drawArc(Color.White.copy(alpha = .10f), 0f, 360f, false, Offset(inset, inset), Size(size.width - wpx, size.height - wpx), style = Stroke(wpx))
            drawArc(h.color, -90f, 360f * part, false, Offset(inset, inset), Size(size.width - wpx, size.height - wpx), style = Stroke(wpx, cap = StrokeCap.Round))
        }, contentAlignment = Alignment.Center) {
            Image(painterResource(h.icon), contentDescription = null, modifier = Modifier.size(32.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(h.title, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = colors.onSurfaceVariant, maxLines = 1)
            if (h.value.isNotEmpty()) {
                Text(h.value, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 24.sp, lineHeight = 28.sp), maxLines = 1)
                Text(h.unit, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 14.sp), color = colors.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else Text(h.body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp), color = colors.onSurfaceVariant,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}
