package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.HabitDay
import app.hisn.core.PrayerTimes
import java.time.LocalDate
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The loop's own pages under "hisn:": the intention step, the seal (or what is left), a gift, and
 * the Friday harvest. Returns false for a route it does not know.
 */
@Composable
internal fun HisnHabitRoute(detail: String, state: HisnState, onBack: () -> Unit, onNavigate: (String) -> Unit): Boolean {
    when {
        detail == "hisn:intent" -> IntentStep(onBack, onNavigate)
        detail == "hisn:seal" -> SealOrLeft(onBack, onNavigate)
        detail == "hisn:harvest" -> HarvestPage(state, onBack, onNavigate)
        detail == "hisn:share" -> SharePage(state, onBack)
        detail.startsWith("hisn:gift:") -> {
            val night = detail.removePrefix("hisn:gift:").toIntOrNull()
            val gift = GIFTS.firstOrNull { it.night == night }
            // A gift opens only once its night is reached.
            if (gift == null || nightsOf(state) < gift.night) LaunchedEffect(Unit) { onBack() } else GiftPage(gift, onBack)
        }
        else -> return false
    }
    return true
}

/** Opens the seal once, the moment today is sealed by a task done on another page (the adhkār counter). */
@Composable
internal fun HisnSealWatch(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    LaunchedEffect(v) {
        val day = HisnHabit.today()
        if (HisnHabit.sealed(context, day) && !HisnHabit.sealShown(context, day)) onNavigate("hisn:seal")
    }
}

// ---------------- the intention for tomorrow ----------------

private val PLAN_WORDS = mapOf(
    "phone" to R.string.hh_fix_phone, "masjid" to R.string.hh_plan_masjid,
    "friend" to R.string.hh_plan_friend, "walk" to R.string.hh_fix_walk
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntentStep(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val today = HisnHabit.today()
    var text by rememberSaveable { mutableStateOf(HisnHabit.intent(context, today).ifEmpty { HisnNights.note(context, today) }) }
    val fixed = listOf(R.string.hh_fix_phone, R.string.hh_fix_adhkar, R.string.hh_fix_walk).map { stringResource(it) }
    val plan = HisnHabit.planSteps(context, today).mapNotNull { PLAN_WORDS[it] }.map { stringResource(it) }
    val ideas = remember(today) {
        // The person's own words first: this week's harvest pick, earlier intentions, tonight's plan steps.
        val week = HabitDay.weekStart(today)
        val picks = listOf(HisnHabit.harvestPick(context, week), HisnHabit.harvestPick(context, week - 7))
        val earlier = (1L..14L).map { HisnHabit.intent(context, today - it) }
        HabitDay.suggestions(4, picks, earlier, plan, fixed)
    }
    IslamicPage(stringResource(R.string.hh_intent_title), onBack) {
        Text(stringResource(R.string.hh_intent_ask), color = look.t.sub, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
        Box(
            Modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(16.dp)).background(look.t.card)
                .border(1.5.dp, look.t.line, RoundedCornerShape(16.dp)).padding(14.dp)
        ) {
            if (text.isEmpty()) Text(stringResource(R.string.hh_intent_hint), color = look.t.sub, fontSize = 16.sp)
            BasicTextField(text, { text = it.take(160) }, textStyle = TextStyle(color = look.t.ink, fontSize = 16.sp, lineHeight = 24.sp, textDirection = TextDirection.Content),
                cursorBrush = SolidColor(look.t.pri), modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(14.dp))
        HabitLabel(stringResource(R.string.hh_intent_ideas))
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ideas.forEach { idea -> Chip(idea, idea == text.trim()) { text = idea } }
        }
        Spacer(Modifier.height(22.dp))
        HabitButton(stringResource(R.string.hh_intent_save)) {
            val t = text.trim()
            HisnHabit.setIntent(context, today, t)
            // The calendar keeps showing the night's intention, as it did before this step.
            if (t.isNotEmpty()) HisnNights.setNote(context, today, t)
            onNavigate("hisn:seal")
        }
        Spacer(Modifier.height(8.dp))
        HabitButton(stringResource(R.string.hh_intent_skip), quiet = true) { onNavigate("hisn:seal") }
    }
}

@Composable
internal fun Chip(label: String, on: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(50)
    Text(
        label, color = if (on) look.t.priInk else look.t.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(shape).then(if (on) Modifier.background(look.t.pri) else Modifier.border(1.5.dp, look.t.line, shape))
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }
            .heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = 10.dp)
    )
}

// ---------------- the seal, or what is left ----------------

@Composable
private fun SealOrLeft(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val today = HisnHabit.today()
    val v = HisnHabit.version.intValue
    if (remember(v) { HisnHabit.sealed(context, today) }) SealPage(today, onBack) else LeftPage(today, onBack, onNavigate)
}

@Composable
private fun SealPage(today: Long, onBack: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val still = remember { systemReduceMotion(context) }
    val scale = remember { Animatable(if (still) 1f else 1.5f) }
    val alpha = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        HisnHabit.markSealShown(context, today)
        if (!still) {
            // The stamp: it comes down onto the page once, with a single firm press.
            coroutineScope {
                launch { alpha.animateTo(1f, tween(180)) }
                scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
            }
        }
        haptics.celebrate()
    }
    val intent = remember { HisnHabit.intent(context, today) }
    val evening = remember {
        val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        now >= HisnPrayers.today(context).five()[3]
    }
    Column(Modifier.fillMaxSize().background(look.t.sky).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.Close, stringResource(R.string.hh_left_later), tint = look.t.sub) }
        }
        Column(
            Modifier.weight(1f).widthIn(max = 560.dp).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BigSeal(Modifier.scale(scale.value).alpha(alpha.value))
            Text(stringResource(R.string.hh_sealed_title), color = look.t.ink, fontSize = 28.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.hh_sealed_tasks), color = look.t.sub, fontSize = 13.sp)
            Column(Modifier.fillMaxWidth().padding(top = 4.dp).habitCard(look).padding(14.dp)) {
                WeekStrip(today)
                Spacer(Modifier.height(10.dp))
                SealKey()
            }
            Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(rtlLine(SEAL_HADITH_AR), color = look.t.ink, fontSize = 18.sp, lineHeight = 34.sp, fontFamily = HisnType.saying(), textAlign = TextAlign.Center,
                    style = TextStyle(textDirection = TextDirection.Rtl), modifier = Modifier.fillMaxWidth())
                if (!isArabicUi()) Text(SEAL_HADITH_EN, color = look.t.ink.copy(alpha = 0.85f), fontSize = 13.5.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp))
                Text(stringResource(R.string.hh_hadith_src), color = look.t.sub, fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp))
            }
            if (intent.isNotEmpty()) Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
                HabitLabel(stringResource(R.string.hh_tomorrow_label))
                Text(quoted(intent), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp)
                Text(stringResource(R.string.hh_tomorrow_sub), color = look.t.sub, fontSize = 12.5.sp)
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(Modifier.widthIn(max = 560.dp).align(Alignment.CenterHorizontally).padding(horizontal = 16.dp, vertical = 12.dp)) {
            HabitButton(stringResource(if (evening) R.string.hh_good_night else R.string.hh_alhamdulillah), onClick = onBack)
        }
    }
}

/** The brass seal: flat gold with its two rings, the star medal on it. */
@Composable
internal fun BigSeal(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 150.dp) {
    Box(
        modifier.size(size).clip(CircleShape).background(SealGold)
            .border(size * 0.033f, SealDark, CircleShape).padding(size * 0.033f)
            .border(size * 0.027f, SealLight, CircleShape).padding(size * 0.027f)
            .border(size * 0.014f, SealDark, CircleShape),
        contentAlignment = Alignment.Center
    ) { HisnIcon("gift_seal", size * 0.6f) }
}

/** Saturday to Friday: sealed, slipped then came back, or open. */
@Composable
internal fun WeekStrip(today: Long) {
    val look = LocalLook.current
    val context = LocalContext.current
    val start = HabitDay.weekStart(today)
    val v = HisnHabit.version.intValue
    val marks = remember(v, today) { (0..6).map { if (start + it > today) HabitDay.Mark.NONE else HisnHabit.mark(context, start + it) } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 0..6) {
            val day = start + i
            val date = LocalDate.ofEpochDay(day)
            val isToday = day == today
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(dayLetter(date.dayOfWeek), color = if (isToday) look.t.ink else look.t.sub, fontSize = 11.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                Spacer(Modifier.height(5.dp))
                SealDot(marks[i], date.dayOfMonth.toString(), isToday, 32.dp)
            }
        }
    }
}

@Composable
internal fun SealDot(mark: HabitDay.Mark, label: String?, isToday: Boolean, size: androidx.compose.ui.unit.Dp) {
    val look = LocalLook.current
    val m = Modifier.size(size).clip(CircleShape)
    val box = when (mark) {
        HabitDay.Mark.SEALED -> m.background(SealGold).border(2.dp, SealDark, CircleShape).padding(2.dp).border(1.5.dp, SealLight, CircleShape)
        HabitDay.Mark.BACK -> m.border(2.dp, BackGreen, CircleShape)
        else -> m.border(if (isToday) 2.dp else 1.5.dp, if (isToday) look.t.pri else look.t.line, CircleShape)
    }
    Box(box, contentAlignment = Alignment.Center) {
        if (label != null) Text(nums(label), fontSize = 12.sp, fontFamily = HisnType.number(),
            color = when (mark) { HabitDay.Mark.SEALED -> Color(0xFF3A2200); HabitDay.Mark.BACK -> BackGreen; else -> look.t.ink })
    }
}

@Composable
internal fun SealKey() {
    val look = LocalLook.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        @Composable fun Item(dot: Modifier, res: Int) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
                Box(dot.size(9.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(res), color = look.t.sub, fontSize = 11.sp)
            }
        }
        Item(Modifier.clip(CircleShape).background(SealGold), R.string.hh_key_sealed)
        Item(Modifier.clip(CircleShape).border(2.dp, BackGreen, CircleShape), R.string.hh_key_back)
        Item(Modifier.clip(CircleShape).border(1.5.dp, look.t.line, CircleShape), R.string.hh_key_open)
    }
}

@Composable
private fun LeftPage(today: Long, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val v = HisnHabit.version.intValue
    val done = remember(v) { HisnHabit.tasks(context, today) }
    val rows = listOf(Triple("hisn:adhkar", "misbaha", R.string.hh_task_adhkar), Triple("hisn:read", "quran", R.string.hh_task_read),
        Triple("hisn:reflect", "lantern", R.string.hh_task_reflect))
    IslamicPage(stringResource(R.string.hh_left_title), onBack) {
        Text(stringResource(R.string.hh_left_sub), color = look.t.sub, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
        rows.forEachIndexed { i, (route, icon, res) ->
            if (!done[i]) Row(
                Modifier.padding(vertical = 5.dp).fillMaxWidth().habitCard(look).clickable(role = Role.Button) { onNavigate(route) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(look.t.soft), contentAlignment = Alignment.Center) { HisnIcon(icon, 38.dp) }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(res), color = look.t.ink, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        HabitButton(stringResource(R.string.hh_left_later), quiet = true, onClick = onBack)
    }
}

// ---------------- a gift ----------------

@Composable
private fun GiftPage(gift: HisnGift, onBack: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val sayings by rememberSayings()
    val saying = sayings?.all?.getOrNull(gift.saying)
    val v = HisnHabit.version.intValue
    val kept = remember(v) { gift.night in HisnHabit.giftsOpened(context) }
    val author = saying?.let { if (isArabicUi()) it.book.authorAr else it.book.authorEn }.orEmpty()
    Column(Modifier.fillMaxSize().background(look.t.sky).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.Close, null, tint = look.t.sub) }
        }
        Column(
            Modifier.weight(1f).widthIn(max = 560.dp).align(Alignment.CenterHorizontally).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HabitLabel(stringResource(R.string.hh_gift_header, gift.night))
            HisnIcon(gift.icon, 190.dp, Modifier.padding(vertical = 10.dp))
            Text(stringResource(gift.nameRes), color = look.t.ink, fontSize = 28.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.hh_gift_with), color = look.t.sub, fontSize = 13.sp)
            if (saying != null) Column(Modifier.fillMaxWidth().padding(top = 6.dp).habitCard(look).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(rtlLine(saying.text), color = look.t.ink, fontSize = 19.sp, lineHeight = 36.sp, fontFamily = HisnType.saying(), textAlign = TextAlign.Center,
                    style = TextStyle(textDirection = TextDirection.Rtl), modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.hh_gift_source, author), color = look.t.sub, fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Column(Modifier.widthIn(max = 560.dp).align(Alignment.CenterHorizontally).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (kept) Text(stringResource(R.string.hh_gift_kept), color = look.t.kept, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            else HabitButton(stringResource(R.string.hh_gift_keep)) { haptics.confirm(); HisnHabit.openGift(context, gift.night); onBack() }
            if (saying != null) SayingShareMenu(saying) { open -> HabitButton(stringResource(R.string.hh_gift_share), quiet = true, onClick = open) }
        }
    }
}

// ---------------- the Friday harvest ----------------

private data class Week(val start: Long, val nights: Int, val sealed: Int, val prayers: Int, val victories: List<Long>, val intents: List<String>)

private fun readWeek(context: Context, state: HisnState, start: Long): Week {
    val today = HisnHabit.today()
    val first = HisnNights.startDay(context, state)
    val end = minOf(start + 6, today)
    val days = (start..end).toList()
    return Week(
        start = start,
        // A night counts once its day has passed without a slip, as the iPhone app counts it.
        nights = days.count { it >= first && it < today && !HisnHabit.slipped(context, it) },
        sealed = days.count { HisnHabit.sealed(context, it) },
        prayers = days.sumOf { Integer.bitCount(HisnPrayers.prayed(context, LocalDate.ofEpochDay(it))) },
        victories = HisnHabit.victoriesIn(context, start, end),
        intents = days.map { HisnHabit.intent(context, it) }.filter { it.isNotEmpty() }.distinct()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HarvestPage(state: HisnState, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val today = HisnHabit.today()
    val start = HabitDay.lastFinishedWeek(today)
    val week = remember(start) { readWeek(context, state, start) }
    val from = LocalDate.ofEpochDay(start)
    val to = LocalDate.ofEpochDay(start + 6)
    val dayName = to.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, uiLocale())
    val hours = remember(week) { IntArray(24).also { h -> week.victories.forEach { h[java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).hour]++ } } }
    val hard = HabitDay.hardestStart(hours)
    val fixed = listOf(R.string.hh_fix_phone, R.string.hh_fix_adhkar, R.string.hh_fix_walk, R.string.hh_fix_monday).map { stringResource(it) }
    val choices = remember(week) { HabitDay.suggestions(6, week.intents, fixed) }
    var pick by remember { mutableStateOf(HisnHabit.harvestPick(context, start)) }
    IslamicPage(stringResource(R.string.hh_harvest_title), onBack) {
        Text(stringResource(R.string.hh_harvest_range, dayName, gregLabel(context, from), gregLabel(context, to)), color = look.t.sub, fontSize = 12.5.sp,
            modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(nums(week.nights), stringResource(R.string.hh_h_nights), Modifier.weight(1f))
            Stat(nums(week.sealed), pluralStringResource(R.plurals.hh_sealed_days, week.sealed), Modifier.weight(1f))
            // Prayers and victories only when the person uses them: no row of made-up zeros.
            if (week.prayers > 0) Stat(ofCount(week.prayers, 35), stringResource(R.string.hh_h_prayers), Modifier.weight(1f))
            if (week.victories.isNotEmpty()) Stat(nums(week.victories.size), stringResource(R.string.hh_h_victories), Modifier.weight(1f))
        }
        if (hard >= 0) {
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
                HabitLabel(stringResource(R.string.hh_seen_label))
                Text(stringResource(R.string.hh_seen_title, nums(PrayerTimes.hhmm(hard * 60)), nums(PrayerTimes.hhmm(((hard + HabitDay.HARD_SPAN) % 24) * 60))),
                    color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp)
                Text(stringResource(R.string.hh_seen_sub, HabitDay.inWindow(hours, hard), week.victories.size), color = look.t.sub, fontSize = 12.5.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                HabitButton(stringResource(R.string.hh_seen_button), quiet = true) { onNavigate("hisn:reminders") }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
            HabitLabel(stringResource(R.string.hh_next_label))
            Text(stringResource(R.string.hh_next_title), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { c -> Chip(c, c == pick) { pick = c; HisnHabit.setHarvestPick(context, start, c) } }
            }
        }
        Spacer(Modifier.height(12.dp))
        HarvestShare(nightsOf(state), week.sealed)
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    val look = LocalLook.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(look.t.soft).padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = look.t.ink, fontSize = 22.sp, fontFamily = HisnType.number())
        Text(label, color = look.t.sub, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** The picture that is shared: the night painting, "Hisn", the nights and this week's sealed days. Nothing else. */
@Composable
private fun HarvestShare(nights: Int, sealed: Int) {
    val look = LocalLook.current
    val context = LocalContext.current
    val name = stringResource(R.string.hh_share_name)
    val line = pluralStringResource(R.plurals.hh_share_nights, nights) +
        if (sealed > 0) " · " + pluralStringResource(R.plurals.hh_share_sealed, sealed, sealed) else ""
    val arabic = isArabicUi()
    val picture = remember(nights, sealed, line) { HisnHabitShare.render(context, name, nights, line, arabic) }
    if (picture == null) return
    val desc = "$name · $nights $line"
    Image(picture.asImageBitmap(), contentDescription = desc, contentScale = ContentScale.FillWidth,
        modifier = Modifier.fillMaxWidth().aspectRatio(picture.width.toFloat() / picture.height).clip(RoundedCornerShape(20.dp)))
    Spacer(Modifier.height(10.dp))
    HabitButton(stringResource(R.string.hh_share_label)) { HisnHabitShare.share(context, picture) }
}

// ---------------- share the good ----------------

/** The app's public address, added to the invitation once there is one to give. */
private const val HISN_LINK = ""

/**
 * One page for what is worth passing on: the app itself, the nights as a picture, today's saying.
 * Nothing here says what the person is guarding against: the words name the daily practice only.
 */
@Composable
private fun SharePage(state: HisnState, onBack: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val today = HisnHabit.today()
    val sealed = remember { HisnHabit.sealedIn(context, HabitDay.weekStart(today), today) }
    val words = ia("I use Hisn to stay steady: adhkār, a daily reading and an evening reckoning. Try it.",
        "أستعين بتطبيق حصن على المداومة: أذكار ووِرد ومحاسبة كل يوم. جرّبه.")
    val invitation = if (HISN_LINK.isEmpty()) words else words + "\n" + HISN_LINK
    fun send(text: String) {
        runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
    }
    IslamicPage(ia("Share the good", "شارك الخير"), onBack) {
        Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(rtlLine("«مَنْ دَلَّ عَلَى خَيْرٍ فَلَهُ مِثْلُ أَجْرِ فَاعِلِهِ»"), color = look.t.ink, fontSize = 18.sp, lineHeight = 34.sp, fontFamily = HisnType.saying(),
                textAlign = TextAlign.Center, style = TextStyle(textDirection = TextDirection.Rtl), modifier = Modifier.fillMaxWidth())
            if (!isArabicUi()) Text("“Whoever guides to good has a reward like that of the one who does it.”", color = look.t.ink.copy(alpha = 0.85f),
                fontSize = 13.5.sp, lineHeight = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            Text(ia("Ṣaḥīḥ Muslim 1893", "صحيح مسلم 1893"), color = look.t.sub, fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
            HabitLabel(ia("The app", "التطبيق"))
            Text(ia("Invite someone to Hisn", "ادعُ أحدًا إلى حصن"), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp)
            Text(ia("A short message in your name. It says what you practise each day, nothing more.", "رسالة قصيرة باسمك. فيها ما تداوم عليه كل يوم، ولا شيء غيره."),
                color = look.t.sub, fontSize = 12.5.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            Text(invitation, color = look.t.ink, fontSize = 13.5.sp, lineHeight = 21.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(look.t.soft).padding(12.dp))
            Spacer(Modifier.height(10.dp))
            HabitButton(ia("Share Hisn", "شارك حصن")) { send(invitation) }
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
            HabitLabel(ia("Your nights", "لياليك"))
            Text(ia("Share your nights as a picture", "شارك لياليك صورةً"), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp)
            Text(ia("Only the count of nights and this week's sealed days. Never a slip, a note, or anything blocked.",
                "عدد الليالي وأيام هذا الأسبوع المختومة فقط. لا زلّة ولا ملاحظة ولا شيء مما حُجب."), color = look.t.sub, fontSize = 12.5.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            HarvestShare(nightsOf(state), sealed)
        }
        val sayings by rememberSayings()
        val pick = sayings?.daily(LocalDate.now().toEpochDay(), 0)
        if (pick != null) {
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().habitCard(look).padding(16.dp)) {
                HabitLabel(ia("A word", "كلمة"))
                Text(ia("Share today's saying", "شارك قول اليوم"), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 26.sp)
                Spacer(Modifier.height(8.dp))
                Text(rtlLine(pick.text), color = look.t.ink, fontSize = 17.sp, lineHeight = 32.sp, fontFamily = HisnType.saying(),
                    style = TextStyle(textDirection = TextDirection.Rtl), maxLines = 8, modifier = Modifier.fillMaxWidth())
                val source = HisnReminderWords.source(pick, isArabicUi())
                Text(source, color = look.t.sub, fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(10.dp))
                SayingShareMenu(pick) { open -> HabitButton(ia("Share the saying", "شارك القول"), quiet = true, onClick = open) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
