package app.hisn.android.nativeshell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/*
 * Look deeper's one chart (design/unlure-week-2026-12-14, style B, picked 14 Dec): time in feeds as
 * one smooth gold line under the dashed before line. The glow between them is the time given back;
 * a day over before shows amber above the line. Today is a hollow dot at the end of a dotted piece,
 * still counting. Drag along the line to read a day; tap opens it. It replaced the week trees and
 * the feed bars, which showed the same week twice in two charts that meant opposite things.
 */

private val GlowGold = Color(0xFFE7C684)
private val GlowLight = Color(0xFFF7E6BB)
private val GlowDeep = Color(0xFFCFA558)
private val GlowWarn = Color(0xFFFFB366)
private val GlowLeaf = Color(0xFF8FD39A)

private class GlowDay(val date: LocalDate, val feedMs: Long?, val today: Boolean, val keptMs: Long?)

/** [days] 7 or 30, or 0 for every day so far. [todayMs] is today's feed time so far, when known. */
@Composable
internal fun UnrotGlowLineCard(w: WinsSummary, days: Int, todayMs: Long?, onDay: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val before = w.base.feedMs
    val today = LocalDate.now()
    val points = remember(w, days, todayMs) {
        val whole = w.daily.mapIndexed { i, ms -> w.dailyFrom.plusDays(i.toLong()) to ms }.filter { it.first.isBefore(today) }
        val all = whole.map { (d, ms) ->
            GlowDay(d, ms.takeIf { it >= 0 }, false, w.gains[d] ?: if (before > 0 && ms >= 0) (before - ms).coerceAtLeast(0) else null)
        } + GlowDay(today, todayMs?.takeIf { it > 0 }, true, null)
        if (days > 0) all.takeLast(days) else all
    }
    val week = days == 7
    val done = points.filter { !it.today && it.feedMs != null }
    val given = done.sumOf { it.keptMs ?: 0L }
    val trend = remember(w) { weekTrend(w, today) }
    val top = (listOf(before, 60 * 60_000L) + points.mapNotNull { it.feedMs }).max() * 1.12f
    var picked by remember(points) { mutableIntStateOf(-1) }
    val shape = RoundedCornerShape(26.dp)
    val chartH = 190.dp
    val grown = grow(1f, 120)

    Column(
        Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(colors.surfaceContainer)
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)
    ) {
        Text(Wins.short(given), style = MaterialTheme.typography.displayMedium.storySerif().copy(
            fontSize = 46.sp, lineHeight = 50.sp, brush = Brush.verticalGradient(listOf(GlowLight, GlowDeep))))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            Text(stringResource(R.string.ut3_given_back), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (week && trend != null) {
                val down = trend <= 0
                val tint = if (down) GlowLeaf else GlowWarn
                Text((if (down) "↘ " else "↗ ") + stringResource(if (down) R.string.ut3_down else R.string.ut3_up, "${kotlin.math.abs(trend)}%"),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = tint,
                    modifier = Modifier.background(tint.copy(alpha = .12f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }

        if (done.isEmpty() && points.none { it.feedMs != null }) {
            Text(stringResource(R.string.pr_range_empty), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp, bottom = 12.dp))
            return@Column
        }

        val beforeFrac = if (before > 0) 1f - before / top else -1f
        val said = stringResource(R.string.ut3_given_back) + " " + Wins.short(given)
        Box(Modifier.padding(top = 26.dp).fillMaxWidth().height(chartH)) {
            if (before > 0) Text(stringResource(R.string.ut3_before, Wins.short(before)), style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant, modifier = Modifier.offset(y = chartH * beforeFrac - 18.dp))
            Canvas(
                Modifier.fillMaxWidth().height(chartH).semantics { contentDescription = said }
                    .pointerInput(points) {
                        detectTapGestures { o ->
                            val i = ((o.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                            picked = i
                            onDay(points[i].date)
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            val i = ((change.position.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                            if (i != picked) { picked = i; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        }
                    }
            ) {
                val n = points.size
                val x = { i: Int -> size.width * (i + .5f) / n }
                val by = if (beforeFrac >= 0f) size.height * beforeFrac else size.height
                // grows up from the before line on first show
                val y = { ms: Long -> val v = by + (size.height * (1f - ms.toFloat() / top) - by) * grown; v.coerceIn(0f, size.height) }
                // the measured whole days, as a smooth path
                val idx = points.indices.filter { !points[it].today && points[it].feedMs != null }
                val line = Path()
                idx.forEachIndexed { k, i ->
                    val px = x(i); val py = y(points[i].feedMs!!)
                    if (k == 0) line.moveTo(px, py) else {
                        val q = idx[k - 1]; val qx = x(q); val qy = y(points[q].feedMs!!); val cx = (qx + px) / 2
                        line.cubicTo(cx, qy, cx, py, px, py)
                    }
                }
                if (before > 0 && idx.size >= 2) {
                    val area = Path().apply { addPath(line); lineTo(x(idx.last()), by); lineTo(x(idx.first()), by); close() }
                    clipRect(top = by) {
                        drawPath(area, Brush.verticalGradient(listOf(GlowLight.copy(alpha = .34f), GlowGold.copy(alpha = .03f)), startY = by, endY = size.height))
                    }
                    clipRect(bottom = by) { drawPath(area, GlowWarn.copy(alpha = .35f)) }
                }
                if (before > 0) drawLine(Color.White.copy(alpha = .65f), Offset(0f, by), Offset(size.width, by), strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
                if (picked in points.indices) drawLine(Color.White.copy(alpha = .18f), Offset(x(picked), 0f), Offset(x(picked), size.height), strokeWidth = 1.dp.toPx())
                if (idx.size >= 2) {
                    drawPath(line, GlowGold.copy(alpha = .22f), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(line, GlowLight, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                }
                val todayIdx = points.indexOfFirst { it.today }
                val todayFeed = points.getOrNull(todayIdx)?.feedMs
                if (todayFeed != null && idx.isNotEmpty()) {
                    val l = idx.last()
                    drawLine(GlowLight.copy(alpha = .7f), Offset(x(l), y(points[l].feedMs!!)), Offset(x(todayIdx), y(todayFeed)),
                        strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())))
                }
                idx.forEach { i ->
                    val on = i == picked
                    if (week || on) {
                        val ms = points[i].feedMs!!
                        val c = Offset(x(i), y(ms))
                        if (on) drawCircle(GlowGold.copy(alpha = .35f), 12.dp.toPx(), c)
                        drawCircle(Color.Black, (if (on) 7.5f else 5f).dp.toPx(), c)
                        drawCircle(if (before > 0 && ms > before) GlowWarn else GlowLight, (if (on) 6f else 3.8f).dp.toPx(), c)
                    }
                }
                if (todayFeed != null) {
                    val c = Offset(x(todayIdx), y(todayFeed))
                    drawCircle(Color.Black, 6.dp.toPx(), c)
                    drawCircle(GlowGold, 5.dp.toPx(), c, style = Stroke(2.dp.toPx()))
                }
            }
        }
        // the days under the line
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            points.forEachIndexed { i, p ->
                val label = when {
                    week -> p.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
                    p.today -> "•"
                    (points.size - 1 - i) % 7 == 0 -> p.date.dayOfMonth.toString()
                    else -> ""
                }
                Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = if (week) 13.sp else 11.sp), fontWeight = FontWeight.SemiBold,
                    color = if (p.today) GlowGold else if (i == picked) colors.onSurface else colors.onSurfaceVariant)
            }
        }
        // the day under the finger, or the hint
        val p = points.getOrNull(picked)
        Row(
            Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = .04f)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (p == null) {
                Text(stringResource(R.string.ut3_hint), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else {
                val name = if (p.today) stringResource(R.string.ut3_today)
                    else "${p.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${p.date.dayOfMonth} ${p.date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"
                Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Spacer(Modifier.weight(1f))
                val ms = p.feedMs
                when {
                    ms == null -> Text("—", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    p.today -> Text(stringResource(R.string.ut3_so_far, Wins.short(ms)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    before > 0 && ms > before -> {
                        Text(stringResource(R.string.ut3_over, Wins.short(ms - before)), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = GlowWarn)
                        Text(stringResource(R.string.ut3_feeds, Wins.short(ms)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    else -> {
                        Text(stringResource(R.string.ut3_kept, Wins.short(p.keptMs ?: 0L)), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = GlowGold)
                        Text(stringResource(R.string.ut3_feeds, Wins.short(ms)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        // three numbers: a day in feeds, days under before, the lightest day (tap opens it)
        if (done.isNotEmpty()) {
            val avg = done.sumOf { it.feedMs!! } / done.size
            val under = done.count { before > 0 && it.feedMs!! < before }
            val light = done.minBy { it.feedMs!! }
            Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = .04f)).padding(vertical = 10.dp)) {
                GlowStat(Wins.short(avg), stringResource(R.string.ut3_stat_avg), Modifier.weight(1f))
                GlowStat("$under/${done.size}", stringResource(R.string.ut3_stat_under), Modifier.weight(1f))
                GlowStat(if (week) light.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) else "${light.date.dayOfMonth} ${light.date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}",
                    stringResource(R.string.ut3_stat_light), Modifier.weight(1f), gold = true) { onDay(light.date) }
            }
        }
        Text(stringResource(R.string.ut3_legend), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun GlowStat(value: String, label: String, modifier: Modifier, gold: Boolean = false, onClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.then(if (onClick != null) Modifier.pointerInput(Unit) { detectTapGestures { onClick() } } else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (gold) GlowGold else colors.onSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** This week's whole days against the seven before them, in percent; null with fewer than two measured days in either. */
private fun weekTrend(w: WinsSummary, today: LocalDate): Int? {
    val whole = w.daily.mapIndexed { i, ms -> w.dailyFrom.plusDays(i.toLong()) to ms }.filter { it.first.isBefore(today) && it.second >= 0 }
    val thisWeek = whole.filter { !it.first.isBefore(today.minusDays(6)) }.map { it.second }
    val lastWeek = whole.filter { it.first.isBefore(today.minusDays(6)) && !it.first.isBefore(today.minusDays(13)) }.map { it.second }
    if (thisWeek.size < 2 || lastWeek.size < 2) return null
    val now = thisWeek.average(); val was = lastWeek.average()
    if (was <= 0) return null
    return (((now - was) * 100) / was).roundToInt()
}
