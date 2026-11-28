package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

/** Per-night records the reader keeps: the reflection's note and ratings. */
internal object HisnNights {
    private fun prefs(c: Context) = c.getSharedPreferences("hisn-native", Context.MODE_PRIVATE)
    fun note(c: Context, day: Long): String = prefs(c).getString("note.$day", "") ?: ""
    fun setNote(c: Context, day: Long, text: String) = prefs(c).edit().putString("note.$day", text).apply()
    fun ratings(c: Context, day: Long): List<Int> =
        (prefs(c).getString("rate.$day", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 5 } ?: emptyList()
    fun setRatings(c: Context, day: Long, r: List<Int>) = prefs(c).edit().putString("rate.$day", r.joinToString(",")).apply()
    fun thanks(c: Context, day: Long): String = prefs(c).getString("thanks.$day", "") ?: ""
    fun setThanks(c: Context, day: Long, text: String) = prefs(c).edit().putString("thanks.$day", text).apply()
    fun startDay(c: Context, state: HisnState): Long = LocalDate.now().toEpochDay() - (state.personal.day - 1).coerceAtLeast(0)
    fun markToday(c: Context, route: String) {
        prefs(c).edit().putBoolean("today.${LocalDate.now().toEpochDay()}.$route", true).apply()
        // The third task done seals the day (HisnHabit).
        HisnHabit.afterTask(c)
    }
}

@Composable
internal fun IslamicProgress(state: HisnState, onOpen: (String) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val nights = nightsOf(state)
    val (prev, next) = stationsFor(nights)
    val today = LocalDate.now()
    val prayedWeek = remember(today) { (0L until 7L).sumOf { Integer.bitCount(HisnPrayers.prayed(context, today.minusDays(it))) } }
    val notes = remember(today) { (0L..nights.toLong()).count { HisnNights.note(context, today.toEpochDay() - it).isNotBlank() } }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = IslamicBarHeight + 40.dp)) {
        item {
            Text(ia("Your progress", "تقدّمك"), color = look.t.ink, fontSize = 24.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp))
        }
        item { HisnHabitProgressTop(state, onOpen, Modifier.padding(start = 18.dp, end = 18.dp, bottom = 12.dp)) }
        item {
            Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().hisnCard(look, 22.dp).padding(16.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    if (nights == 0) {
                        Text(ia("Night one", "الليلة الأولى"), color = look.t.ink, fontSize = 30.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(nums(nights), color = look.t.ink, fontSize = 56.sp, fontFamily = HisnType.number(), lineHeight = 58.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(ia("nights of light", "ليالٍ من النور"), color = look.t.sub, fontSize = 14.sp, modifier = Modifier.padding(bottom = 10.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(look.t.soft).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    HisnIcon(next.icon, 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(ia("Next station", "المحطة التالية"), color = look.t.sub, fontSize = 11.sp)
                        Text(next.name, color = look.t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(ia("${(next.nights - nights).coerceAtLeast(0)} nights to go", "بقي ${nums((next.nights - nights).coerceAtLeast(0))} ليالٍ"), color = look.t.acc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val base = prev?.nights ?: 0
                val p = if (nights >= next.nights) 1f else (nights - base).toFloat() / (next.nights - base)
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(look.t.ring)) {
                    Box(Modifier.fillMaxWidth(p).height(8.dp).background(Brush.horizontalGradient(listOf(Color(0xFFE9C46A), look.t.acc))))
                }
            }
        }
        item {
            // The stations on one path, each with its line from the prototype, "you are here" between them.
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp).fillMaxWidth().hisnCard(look).padding(14.dp)) {
                ISLAMIC_STATIONS.forEachIndexed { i, s ->
                    val done = nights >= s.nights
                    val cur = s == next && !done
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(look.t.card)
                                .border(if (cur) 2.5.dp else 1.5.dp, if (cur) look.t.acc else if (done) look.t.acc.copy(alpha = 0.5f) else look.t.line, CircleShape)
                                .alpha(if (done || cur) 1f else 0.5f),
                            contentAlignment = Alignment.Center
                        ) { HisnIcon(s.icon, 32.dp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name, color = look.t.ink, fontSize = 15.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.SemiBold)
                            val line = STATION_LINES[s.nights]
                            Text(ia("${line?.first ?: ""} · ${s.nights} nights", "${line?.second ?: ""} · ${nums(s.nights)} ليلة"), color = look.t.sub, fontSize = 12.sp)
                        }
                        Text(
                            when { done -> ia("Reached", "بلغتها"); cur -> ia("${s.nights - nights} left", "بقي ${nums(s.nights - nights)}"); else -> "" },
                            color = if (done) look.t.kept else look.t.acc, fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    if (i < ISLAMIC_STATIONS.size - 1) {
                        val here = done && ISLAMIC_STATIONS[i + 1] == next && nights < next.nights
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.padding(start = 23.dp).width(2.dp).height(if (here) 30.dp else 14.dp).background(if (done) look.t.acc else look.t.line))
                            if (here) {
                                Spacer(Modifier.width(12.dp))
                                Box(Modifier.size(9.dp).clip(CircleShape).background(look.t.pri))
                                Spacer(Modifier.width(6.dp))
                                Text(ia("You are here · night $nights", "أنت هنا · الليلة ${nums(nights)}"), color = look.t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        item { RecoveryCard(state, Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) }
        item { VictoriesCard(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) }
        item {
            Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox(ia("Longest run", "أطول سلسلة"), bigNum(nights), ia("nights", "ليلة"), Modifier.weight(1f))
                StatBox(ia("Turned back in time", "رجعتَ في الوقت"), bigNum(state.personal.pauses), ia("times you waited", "مرة انتظرتَ"), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatBox(ia("Notes", "ملاحظات"), bigNum(notes), ia("in your calendar", "في تقويمك"), Modifier.weight(1f))
                StatBox(ia("Prayers marked", "صلوات سجّلتها"), ofCount(prayedWeek, 35), ia("last 7 days", "آخر 7 أيام"), Modifier.weight(1f))
            }
        }
        item {
            // Eight weeks of nights kept, newest last.
            val startDay = HisnNights.startDay(context, state)
            val counts = (7 downTo 0).map { w -> (0..6).count { d -> val day = today.toEpochDay() - 1 - w * 7 - d; day >= startDay } }
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp).fillMaxWidth().hisnCard(look).padding(14.dp)) {
                Row {
                    Text(ia("Nights kept, week by week", "الليالي المحفوظة أسبوعًا بأسبوع"), color = look.t.sub, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(ia("8 weeks", "${nums(8)} أسابيع"), color = look.t.sub, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    counts.forEachIndexed { i, c ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(nums(c), color = look.t.sub, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Box(Modifier.fillMaxWidth().height((4 + c * 11).dp).clip(RoundedCornerShape(6.dp)).background(if (i == counts.size - 1) look.t.acc else look.t.acc.copy(alpha = 0.45f)))
                            Text(if (i == counts.size - 1) ia("now", "الآن") else nums(i + 1), color = look.t.sub, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(ia("Seven is a full week. A slip lowers one bar; it never erases the others.", "سبعة أسبوع كامل. الزلّة تُنقص عمودًا واحدًا، ولا تمحو ما قبله."), color = look.t.sub, fontSize = 12.sp)
            }
        }
        item {
            Row(
                Modifier.padding(18.dp).fillMaxWidth().hisnCard(look).clickable { onOpen("hisn:calendar") }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HisnIcon("crescent", 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(ia("Your calendar", "تقويمك"), color = look.t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(ia("Every night, with its Hijri date and your notes", "كل ليلة بتاريخها الهجري وملاحظاتك"), color = look.t.sub, fontSize = 12.sp)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = look.t.sub)
            }
        }
        item {
            var fruit by remember { mutableStateOf(today.toEpochDay().toInt()) }
            val f = FRUITS[((fruit % FRUITS.size) + FRUITS.size) % FRUITS.size]
            Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().hisnCard(look).clickable { fruit++ }.padding(16.dp)) {
                Text(ia("Fruit of lowering the gaze · Ibn al-Qayyim", "من ثمار غضّ البصر · ابن القيم"), color = look.t.sub, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(ia(f.first, rtlLine(f.second)), color = look.t.ink, fontSize = if (isArabicUi()) 20.sp else 18.sp, fontFamily = if (isArabicUi()) HisnType.saying() else HisnType.title())
                Spacer(Modifier.height(6.dp))
                Text(ia("al-Jawāb al-Kāfī, pp. 178–180 · tap for the next", "الجواب الكافي، ص ${nums(178)}–${nums(180)} · اضغط للتالية"), color = look.t.sub, fontSize = 12.sp)
            }
        }
    }
}

/** The stations' lines, from the prototype. */
private val STATION_LINES = mapOf(7 to ("The first seven nights" to "أول سبع ليالٍ"), 14 to ("Two weeks of light" to "أسبوعان من النور"),
    40 to ("A habit is broken" to "تنكسر العادة"), 90 to ("Three months, walls up" to "ثلاثة أشهر، والأسوار قائمة"))

/** The fruits of lowering the gaze, as the prototype quotes them from al-Jawāb al-Kāfī, pp. 178–180. */
private val FRUITS = listOf(
    "It is obeying Allah, the height of a servant's happiness here and hereafter" to "امتثالٌ لأمر الله الذي هو غاية سعادة العبد في معاشه ومعاده",
    "It gives the heart closeness to Allah" to "يورث القلب أنسًا بالله وجمعيّةً عليه",
    "It strengthens the heart and gladdens it" to "يقوّي القلب ويفرحه",
    "It gives the heart light" to "يُكسب القلب نورًا",
    "It gives true insight" to "يورث فراسةً صادقة",
    "It gives the heart firmness, courage and strength" to "يورث القلب ثباتًا وشجاعةً وقوّة",
    "It closes Shayṭān's way into the heart" to "يسدّ على الشيطان مدخله من القلب",
    "It frees the heart to think about what is good for it" to "يفرّغ القلب للفكرة في مصالحه")

@Composable
private fun StatBox(label: String, value: String, sub: String, modifier: Modifier) {
    val look = LocalLook.current
    Column(modifier.hisnCard(look).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, color = look.t.sub, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = look.t.ink, fontSize = 26.sp, fontFamily = HisnType.number())
        Text(sub, color = look.t.sub, fontSize = 11.5.sp)
    }
}

// ============================ Calendar ============================

@Composable
internal fun IslamicCalendar(state: HisnState, onBack: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val today = LocalDate.now()
    val start = remember { HisnNights.startDay(context, state) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val ym = YearMonth.parse(month)
    var sel by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var noteVersion by remember { mutableLongStateOf(0) }

    IslamicPage(ia("Your calendar", "تقويمك"), onBack) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = ym.minusMonths(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, ia("Previous month", "الشهر السابق"), tint = look.t.ink) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ym.month.getDisplayName(TextStyle.FULL, uiLocale()) + " " + nums(ym.year), color = look.t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                val h1 = hijriOf(ym.atDay(1)); val h2 = hijriOf(ym.atEndOfMonth())
                Text(if (h1.month == h2.month) h1.monthName() + nums(" ${h1.year}") else h1.monthName() + " – " + h2.monthName() + nums(" ${h2.year}"), color = look.t.sub, fontSize = 12.sp)
            }
            IconButton(onClick = { if (ym < YearMonth.from(today)) month = ym.plusMonths(1).toString() }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, ia("Next month", "الشهر التالي"), tint = if (ym < YearMonth.from(today)) look.t.ink else look.t.line)
            }
        }
        // Week headers start on Sunday, as in the Arab world's calendars.
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY).forEach { d ->
                Text(dayLetter(d), color = if (d == DayOfWeek.FRIDAY) look.t.acc else look.t.sub,
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        val pad = ym.atDay(1).dayOfWeek.value % 7
        val cells = pad + ym.lengthOfMonth()
        for (row in 0 until (cells + 6) / 7) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0 until 7) {
                    val idx = row * 7 + col - pad
                    if (idx < 0 || idx >= ym.lengthOfMonth()) { Spacer(Modifier.weight(1f)); continue }
                    val date = ym.atDay(idx + 1)
                    val ed = date.toEpochDay()
                    val future = date.isAfter(today)
                    val before = ed < start
                    val kept = !future && !before && ed < today.toEpochDay()
                    val h = hijriOf(date)
                    val hasNote = noteVersion >= 0 && HisnNights.note(context, ed).isNotBlank()
                    Box(
                        Modifier.weight(1f).aspectRatio(0.92f).clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    kept -> Brush.linearGradient(listOf(Color(0xFFF6DC9C), Color(0xFFD89C40)))
                                    future || before -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                                    else -> Brush.linearGradient(listOf(look.t.soft, look.t.soft))
                                }
                            )
                            .then(if (future || before) Modifier.border(1.dp, look.t.line, RoundedCornerShape(12.dp)) else Modifier)
                            .then(if (ed == today.toEpochDay()) Modifier.border(2.5.dp, look.t.pri, RoundedCornerShape(12.dp)) else Modifier)
                            .then(if (ed == sel) Modifier.border(2.dp, look.t.acc, RoundedCornerShape(12.dp)) else Modifier)
                            .clickable(enabled = !future) { sel = ed },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(nums(date.dayOfMonth), color = if (kept) Color(0xFF3A2200) else if (future || before) look.t.sub else look.t.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(nums(h.day), color = (if (kept) Color(0xFF3A2200) else look.t.sub).copy(alpha = 0.7f), fontSize = 9.sp)
                        }
                        if (h.day in 13..15) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(6.dp).clip(CircleShape).background(Color.White).border(1.dp, look.t.acc, CircleShape))
                        if (hasNote) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp).width(14.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (kept) Color(0xFF3A2200) else look.t.pri))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
            Text(ia("Gold: a night kept · dot: the white days (13–15) · bar: a note", "ذهبي: ليلة محفوظة · نقطة: الأيام البيض · خط: ملاحظة"), color = look.t.sub, fontSize = 11.5.sp, textAlign = TextAlign.Center)
        }
        val selDate = LocalDate.ofEpochDay(sel)
        val note = remember(sel, noteVersion) { HisnNights.note(context, sel) }
        val rates = remember(sel, noteVersion) { HisnNights.ratings(context, sel) }
        Column(Modifier.fillMaxWidth().hisnCard(look).padding(16.dp)) {
            Text(
                if (sel == today.toEpochDay()) ia("Tonight", "الليلة") else selDate.dayOfWeek.getDisplayName(TextStyle.FULL, uiLocale()) + " " + nums(selDate.dayOfMonth),
                color = look.t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold
            )
            Text(hijriOf(selDate).label(withYear = true), color = look.t.sub, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            if (note.isNotBlank()) Text("“$note”", color = look.t.ink, fontSize = 16.sp, lineHeight = 24.sp)
            else Text(ia("No note this night. The evening reflection writes one.", "لا ملاحظة في هذه الليلة. محاسبة المساء تكتبها."), color = look.t.sub, fontSize = 13.sp)
            if (rates.size == 5) {
                Spacer(Modifier.height(8.dp))
                listOf(ia("Prayer", "الصلاة"), ia("Gaze", "البصر"), ia("Qurʾān", "القرآن"), ia("Calm", "السكينة"), ia("Energy", "النشاط")).forEachIndexed { i, label ->
                    // The reckoning no longer asks calm and energy; a night without them shows three rows.
                    if (rates[i] > 0) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(label, color = look.t.sub, fontSize = 12.sp, modifier = Modifier.width(64.dp))
                        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)).background(look.t.line)) {
                            Box(Modifier.fillMaxWidth(rates[i] / 10f).fillMaxHeight().background(look.t.pri))
                        }
                        Text(nums(rates[i]), color = look.t.ink, fontSize = 12.sp, modifier = Modifier.width(22.dp), textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}
