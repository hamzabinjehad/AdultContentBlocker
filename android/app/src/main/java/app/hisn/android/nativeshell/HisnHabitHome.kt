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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.HabitDay

/** The seal's flat brass, the same three tones on every look. */
internal val SealGold = Color(0xFFD9A441)
internal val SealDark = Color(0xFFB9832A)
internal val SealLight = Color(0xFFF0CF86)
internal val BackGreen = Color(0xFF2FB36B)

/** Home's card: the look's card colour inside a hairline. */
internal fun Modifier.habitCard(look: HisnLook, radius: Dp = 22.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(look.t.card).border(1.dp, look.t.line, shape)
}

/** A person's own words in quote marks that sit on the right ends in either script. */
internal fun quoted(text: String): String =
    if (text.any { it in '؀'..'ۿ' }) rtlLine("«$text»") else "‎“$text”‎"

@Composable
internal fun HabitButton(label: String, modifier: Modifier = Modifier, quiet: Boolean = false, onClick: () -> Unit) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(50)
    Text(
        label, color = if (quiet) look.t.ink else look.t.priInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().heightIn(min = 46.dp).clip(shape)
            .then(if (quiet) Modifier.border(1.5.dp, look.t.line, shape) else Modifier.background(look.t.pri))
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp)
    )
}

@Composable
internal fun HabitLabel(text: String) {
    Text(text, color = LocalLook.current.t.acc, fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

/** The ring around the nights: three arcs for today's adhkār, wird and reckoning, filled when done. */
@Composable
internal fun HisnHabitTaskRing(modifier: Modifier) {
    val look = LocalLook.current
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    val done = remember(v) { HisnHabit.tasks(context, HisnHabit.today()) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val desc = stringResource(R.string.hh_ring_desc, done.count { it })
    Canvas(modifier.semantics { contentDescription = desc }) {
        val stroke = 6.dp.toPx()
        val inset = stroke / 2 + 1.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val corner = Offset(inset, inset)
        val track = look.t.ink.copy(alpha = 0.16f)
        val gap = 9f
        val each = 120f - gap
        for (i in 0 until 3) {
            // From the top toward the side the legend starts on: clockwise in Arabic, mirrored in English.
            val cw = -90f + gap / 2 + i * 120f
            val start = if (rtl) cw else 180f - (cw + each)
            drawArc(if (done[i]) look.t.acc else track, start, each, false, corner, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/** The legend under the ring, in the arcs' order. */
@Composable
internal fun HisnHabitLegend() {
    val look = LocalLook.current
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    val done = remember(v) { HisnHabit.tasks(context, HisnHabit.today()) }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(R.string.hh_legend_adhkar, R.string.hh_legend_wird, R.string.hh_legend_reckoning).forEachIndexed { i, res ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 14.dp, height = 4.dp).clip(RoundedCornerShape(50)).background(if (done[i]) look.t.acc else look.t.ink.copy(alpha = 0.18f)))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(res), color = look.t.sub, fontSize = 11.5.sp)
            }
        }
    }
}

/**
 * Home under the ring: the Friday harvest card on Fridays, the day's opening with last night's
 * intention, and the road with its gifts. It also shows the seal once, when today got sealed
 * while Home was away (the reading's "Mark as read" closes back here).
 */
@Composable
internal fun HisnHabitHome(nights: Int, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    val today = HisnHabit.today()
    LaunchedEffect(v) {
        if (HisnHabit.sealed(context, today) && !HisnHabit.sealShown(context, today)) onOpen("hisn:seal")
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (HabitDay.isFriday(today)) FridayCard { onOpen("hisn:harvest") }
        OpenDayCard(today)
        RoadCard(nights, onOpen)
    }
}

@Composable
private fun FridayCard(onClick: () -> Unit) {
    val look = LocalLook.current
    Row(
        Modifier.fillMaxWidth().habitCard(look).clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HisnIcon("mosque", 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            HabitLabel(stringResource(R.string.hh_harvest_title))
            Text(stringResource(R.string.hh_friday_card), color = look.t.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        }
    }
}

@Composable
private fun OpenDayCard(today: Long) {
    val look = LocalLook.current
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val v = HisnHabit.version.intValue
    val intent = remember(v, today) { HisnHabit.intent(context, today - 1) }
    val opened = remember(v, today) { HisnHabit.opened(context, today) }
    val open = { haptics.confirm(); HisnHabit.markOpened(context, today) }
    when {
        // After the tap: one quiet line for the rest of the day.
        opened && intent.isNotEmpty() -> Text(
            stringResource(R.string.hh_today_intent, quoted(intent)), color = look.t.ink, fontSize = 13.sp, lineHeight = 19.sp,
            // On a quiet card of its own: bare text over the painted hills cannot be read.
            modifier = Modifier.fillMaxWidth().habitCard(look, 18.dp).padding(horizontal = 14.dp, vertical = 10.dp)
        )
        opened -> Unit
        intent.isNotEmpty() -> Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
            HabitLabel(stringResource(R.string.hh_intent_label))
            Text(quoted(intent), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp,
                modifier = Modifier.padding(top = 2.dp))
            Text(stringResource(R.string.hh_intent_from), color = look.t.sub, fontSize = 12.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(12.dp))
            HabitButton(stringResource(R.string.hh_open_day), onClick = open)
        }
        else -> Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
            Text(stringResource(R.string.hh_open_none), color = look.t.sub, fontSize = 12.5.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            HabitButton(stringResource(R.string.hh_open_day), onClick = open)
        }
    }
}

/** One stop on the road: a station shows its object, a gift-only night its wrapped box. */
private data class Stop(val night: Int, val icon: String, val gift: Boolean)

private fun stops(): List<Stop> = HabitDay.GIFT_NIGHTS.map { n ->
    val station = ISLAMIC_STATIONS.firstOrNull { it.nights == n }
    if (station != null) Stop(n, station.icon, false) else Stop(n, "gift_box", true)
}

@Composable
private fun RoadCard(nights: Int, onOpen: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    val opened = remember(v) { HisnHabit.giftsOpened(context) }
    val due = HabitDay.dueGift(nights, opened)
    val next = HabitDay.nextGift(nights)
    Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
        HabitLabel(stringResource(R.string.hh_path_label))
        val title = when {
            due > 0 -> stringResource(R.string.hh_gift_waiting)
            next > 0 -> pluralStringResource(R.plurals.hh_gift_in, next - nights, next - nights)
            else -> stringResource(R.string.hh_path_done)
        }
        Text(title, color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp, modifier = Modifier.padding(top = 2.dp))
        if (due > 0) {
            Text(stringResource(R.string.hh_gift_waiting_sub, due), color = look.t.sub, fontSize = 12.5.sp)
        } else {
            val (_, station) = stationsFor(nights)
            if (nights < station.nights) Text(pluralStringResource(R.plurals.hh_to_station, station.nights - nights, station.nights - nights, station.name),
                color = look.t.sub, fontSize = 12.5.sp)
        }
        Spacer(Modifier.height(12.dp))
        RoadPath(nights, due)
        if (due > 0) {
            Spacer(Modifier.height(12.dp))
            HabitButton(stringResource(R.string.hh_gift_open)) { onOpen("hisn:gift:$due") }
        }
    }
}

/** Five stops: the last one reached, then what is ahead. Reached ones in colour, the rest grey. */
@Composable
private fun RoadPath(nights: Int, due: Int) {
    val look = LocalLook.current
    val context = LocalContext.current
    val all = remember { stops() }
    val firstAhead = all.indexOfFirst { it.night > nights }.let { if (it < 0) all.size else it }
    // A gift still waiting stays on the path, so the button's gift is always in view.
    val dueAt = all.indexOfFirst { it.night == due }
    val from = (if (dueAt >= 0) minOf(dueAt, firstAhead - 1) else firstAhead - 1).coerceIn(0, all.size - 5)
    val shown = all.subList(from, from + 5)
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(44.dp)) {
            val y = size.height / 2
            val a = size.width / 10
            drawLine(look.t.line, Offset(a, y), Offset(size.width - a, y), 2.dp.toPx(), StrokeCap.Round)
            // The reached part of the line, gold.
            val reached = shown.indexOfLast { it.night <= nights }
            if (reached > 0) {
                val end = a + (size.width - 2 * a) * reached / 4f
                if (rtl) drawLine(look.t.acc, Offset(size.width - a, y), Offset(size.width - end, y), 2.dp.toPx(), StrokeCap.Round)
                else drawLine(look.t.acc, Offset(a, y), Offset(end, y), 2.dp.toPx(), StrokeCap.Round)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            shown.forEach { s ->
                val reached = nights >= s.night
                val isDue = s.night == due
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(look.t.card)
                            .then(if (isDue) Modifier.border(2.dp, look.t.acc, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        val id = remember(s.icon) { HisnArt.icon(context, s.icon) }
                        if (id != 0) Image(
                            painterResource(id), contentDescription = null, contentScale = ContentScale.Fit,
                            colorFilter = if (reached) null else grey,
                            modifier = Modifier.size(if (s.gift) 30.dp else 36.dp).alpha(if (reached) 1f else 0.38f)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(nums(s.night), color = if (s.gift) look.t.acc else look.t.ink, fontSize = 12.sp, fontFamily = HisnType.number(),
                        fontWeight = if (s.gift) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
