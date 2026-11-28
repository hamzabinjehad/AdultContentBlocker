package app.hisn.android.nativeshell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.HabitDay
import java.time.LocalDate

/** The top of Progress: steadiness (sealed days), the shelf of gifts, and last week's harvest. */
@Composable
internal fun HisnHabitProgressTop(state: HisnState, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SteadinessCard(state)
        ShelfCard(state, onOpen)
        HarvestRow(state, onOpen)
    }
}

@Composable
private fun SteadinessCard(state: HisnState) {
    val look = LocalLook.current
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    val today = HisnHabit.today()
    val total = remember(v) { HisnHabit.sealedTotal(context) }
    val week = remember(v) { HisnHabit.sealedIn(context, HabitDay.weekStart(today), today) }
    val marks = remember(v) { (13 downTo 0).map { HisnHabit.mark(context, today - it) } }
    val nights = nightsOf(state)
    Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
        HabitLabel(stringResource(R.string.hh_steady_label))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftStat(nums(total), pluralStringResource(R.plurals.hh_sealed_days, total), Modifier.weight(1f))
            SoftStat(ofCount(week, 7), stringResource(R.string.hh_stat_week), Modifier.weight(1f))
            SoftStat(nums(nights), stringResource(R.string.hh_stat_nights), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        // Two weeks, oldest first: gold sealed, faint gold some done, green ring slipped then back.
        marks.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { m ->
                    val dot = Modifier.weight(1f).aspectRatio(1f).padding(2.dp).clip(CircleShape)
                    Box(when (m) {
                        HabitDay.Mark.SEALED -> dot.background(SealGold)
                        HabitDay.Mark.SOME -> dot.background(SealGold.copy(alpha = 0.4f))
                        HabitDay.Mark.BACK -> dot.border(2.dp, BackGreen, CircleShape)
                        HabitDay.Mark.NONE -> dot.background(look.t.soft)
                    })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.hh_steady_line), color = look.t.sub, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
internal fun SoftStat(value: String, label: String, modifier: Modifier) {
    val look = LocalLook.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(look.t.soft).padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = look.t.ink, fontSize = 22.sp, fontFamily = HisnType.number())
        Text(label, color = look.t.sub, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun ShelfCard(state: HisnState, onOpen: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    val opened = remember(v) { HisnHabit.giftsOpened(context) }
    val nights = nightsOf(state)
    val count = HabitDay.onShelf(nights, opened)
    val due = HabitDay.dueGift(nights, opened)
    val next = HabitDay.nextGift(nights)
    // The first gift not yet on the shelf is the wrapped box; the ones after it are silhouettes.
    val firstClosed = GIFTS.firstOrNull { it.night !in opened || it.night > nights }?.night
    Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                HabitLabel(stringResource(R.string.hh_shelf_label))
                Text(stringResource(R.string.hh_shelf_count, count), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold)
            }
            Text(
                when {
                    due > 0 -> stringResource(R.string.hh_shelf_waiting)
                    next > 0 -> pluralStringResource(R.plurals.hh_shelf_next, next - nights, next - nights)
                    else -> stringResource(R.string.hh_shelf_full)
                },
                color = if (due > 0) look.t.acc else look.t.sub, fontSize = 12.sp, fontWeight = if (due > 0) FontWeight.Bold else FontWeight.Normal
            )
        }
        Spacer(Modifier.height(12.dp))
        GIFTS.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { g ->
                    val earned = g.night in opened && g.night <= nights
                    val closed = g.night == firstClosed
                    val canOpen = earned || (closed && g.night <= nights)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(look.t.soft)
                            .then(if (canOpen) Modifier.clickable(role = Role.Button) { onOpen("hisn:gift:${g.night}") } else Modifier)
                            .padding(top = 8.dp, bottom = 7.dp, start = 2.dp, end = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val icon = if (closed && !earned) "gift_box" else g.icon
                        val id = remember(icon) { HisnArt.icon(context, icon) }
                        if (id != 0) Image(
                            painterResource(id), contentDescription = null, contentScale = ContentScale.Fit,
                            colorFilter = if (earned || closed) null else ColorFilter.tint(look.t.ink),
                            modifier = Modifier.size(48.dp).alpha(if (earned || closed) 1f else 0.14f)
                        ) else Spacer(Modifier.size(48.dp))
                        Spacer(Modifier.height(3.dp))
                        if (earned || closed) Text(
                            if (earned) stringResource(g.nameRes) else stringResource(R.string.hh_shelf_closed),
                            color = look.t.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                        )
                        Text(stringResource(R.string.hh_night_n, g.night), color = look.t.sub, fontSize = 10.5.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HarvestRow(state: HisnState, onOpen: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val today = HisnHabit.today()
    val start = HabitDay.lastFinishedWeek(today)
    // A week from before the first night has nothing of the person's in it.
    if (start + 6 < HisnNights.startDay(context, state)) return
    Row(
        Modifier.fillMaxWidth().habitCard(look).clickable(role = Role.Button) { onOpen("hisn:harvest") }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HisnIcon("mosque", 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.hh_harvest_row), color = look.t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.hh_harvest_row_sub, gregLabel(context, LocalDate.ofEpochDay(start)), gregLabel(context, LocalDate.ofEpochDay(start + 6))),
                color = look.t.sub, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = look.t.sub)
    }
}
