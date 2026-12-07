package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Five pieces from the approved prototype in design/hisn-basira-2026-11-26 (ideas gathered in
// docs/HISN_BASIRA_REFERENCE.md, written in our own words): the 15-minute "not now" timer, the
// victory log, the self-deceptions card, the evening early warning, and recovery days against slips.
// Everything is kept in the app's settings on the phone.

private const val PREFS = "hisn-native"
private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

/** An Arabic count with its noun in the right form: one, two, three to ten, eleven and up. */
internal fun countAr(n: Int, one: String, two: String, few: String, many: String): String = when (n) {
    1 -> one
    2 -> two
    in 3..10 -> "$n $few"
    else -> "$n $many"
}

// ---------------- What moved the urge ----------------

internal data class Trigger(val id: String, val en: String, val ar: String, val tipEn: String, val tipAr: String) {
    val name: String get() = ia(en, ar)
    val tip: String get() = ia(tipEn, tipAr)
}

internal val TRIGGERS = listOf(
    Trigger("bored", "Boredom", "ملل", "Fill that time with something you enjoy, with people.", "املأ هذا الوقت بشيء تحبّه مع الناس."),
    Trigger("stress", "Stress", "توتر", "When it tightens, breathe or walk before you pick up the phone.", "حين يشتدّ الضيق، تنفّس أو امشِ قبل أن تمسك الهاتف."),
    Trigger("image", "Something I saw", "صورة رأيتها", "Lowering the gaze is the start of the road; block what brings you pictures.", "غضّ البصر أول الطريق، واحجب ما يأتيك بالصور."),
    Trigger("alone", "Being alone", "وحدة", "Be alone with the phone less; keep it out of the room.", "قلّل الخلوة بالهاتف، واجعله خارج الغرفة."),
    Trigger("angry", "Anger", "غضب", "When you are angry, make wuḍūʾ and change your place.", "إذا غضبت فتوضّأ وغيّر مكانك."),
    Trigger("tired", "Tiredness", "تعب", "Sleep early; tiredness weakens.", "نَم مبكرًا، فالتعب يُضعف."),
    Trigger("hungry", "Hunger", "جوع", "Don't leave yourself hungry for long.", "لا تترك نفسك جائعًا طويلًا.")
)

/** Times an urge came and passed, with what moved it. One line each: millis, tab, trigger, tab, note. Newest last, at most 500. */
internal object HisnVictories {
    data class Entry(val at: Long, val trigger: String, val note: String)

    fun all(c: Context): List<Entry> = (prefs(c).getString("victories", "") ?: "").lines().mapNotNull { line ->
        val parts = line.split('\t')
        val at = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        Entry(at, parts.getOrNull(1).orEmpty(), parts.getOrNull(2).orEmpty())
    }

    fun add(c: Context, trigger: String, note: String) {
        val clean = note.replace('\t', ' ').replace('\n', ' ').trim()
        val lines = (prefs(c).getString("victories", "") ?: "").lines().filter { it.isNotBlank() } + "${System.currentTimeMillis()}\t$trigger\t$clean"
        prefs(c).edit().putString("victories", lines.takeLast(500).joinToString("\n")).apply()
    }

    fun thisMonth(c: Context): Int {
        val now = LocalDate.now()
        return all(c).count { val d = Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).toLocalDate(); d.year == now.year && d.month == now.month }
    }

    fun topTriggers(entries: List<Entry>): List<Pair<Trigger, Int>> =
        entries.mapNotNull { e -> TRIGGERS.firstOrNull { it.id == e.trigger } }.groupingBy { it }.eachCount().toList().sortedByDescending { it.second }

    fun usualTime(entries: List<Entry>): String? {
        if (entries.size < 3) return null
        val buckets = IntArray(4)
        entries.forEach {
            val h = Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).hour
            buckets[when (h) { in 4..10 -> 0; in 11..15 -> 1; in 16..19 -> 2; else -> 3 }]++
        }
        return listOf(ia("in the morning", "صباحًا"), ia("around midday", "ظهرًا"), ia("in the evening", "مساءً"), ia("at night", "ليلًا"))[buckets.indices.maxBy { buckets[it] }]
    }
}

/**
 * A day counts as a slip when the person said so: "I slipped" in the come-back page, or in the evening
 * reckoning. The nights follow [StreakFire]'s rule: a lone slip (a zalla) restarts only that day; a
 * second within [StreakFire.SLIP_WINDOW] days, or one the person called "back in the habit", restarts them.
 */
internal object HisnSlips {
    /** Bumped on each mark, so the nights are read again. */
    val version = androidx.compose.runtime.mutableIntStateOf(0)

    fun mark(c: Context, day: Long = LocalDate.now().toEpochDay(), habit: Boolean = false) {
        prefs(c).edit().putBoolean("slip.$day", true).apply { if (habit) putBoolean("slipHabit.$day", true) }.apply()
        version.intValue++
    }
    fun slipped(c: Context, day: Long): Boolean = prefs(c).getBoolean("slip.$day", false) || HisnNights.ratings(c, day).getOrNull(1) == 2

    /** Every slip day: marked ones, and evenings whose reckoning said the eyes fell. */
    private fun days(c: Context): Pair<LongArray, LongArray> {
        val all = runCatching { prefs(c).all }.getOrDefault(emptyMap())
        val slips = all.mapNotNull { (k, v) ->
            when {
                k.startsWith("slip.") && v == true -> k.removePrefix("slip.").toLongOrNull()
                k.startsWith("rate.") -> k.removePrefix("rate.").toLongOrNull()?.takeIf { HisnNights.ratings(c, it).getOrNull(1) == 2 }
                else -> null
            }
        }
        val habit = all.mapNotNull { (k, v) -> if (k.startsWith("slipHabit.") && v == true) k.removePrefix("slipHabit.").toLongOrNull() else null }
        return slips.toLongArray() to habit.toLongArray()
    }

    /** The nights as a streak, from the first day with Hisn to today. */
    fun fire(c: Context, startDay: Long, today: Long = LocalDate.now().toEpochDay()): app.hisn.core.StreakFire.Read {
        val (slips, habit) = days(c)
        return app.hisn.core.StreakFire.read(startDay, today, slips, habit)
    }

    /** What a slip marked today would do: true when only the day restarts (a zalla). */
    fun wouldBeZalla(c: Context, startDay: Long, habit: Boolean): Boolean {
        if (habit) return false
        val today = LocalDate.now().toEpochDay()
        val (slips, habits) = days(c)
        return app.hisn.core.StreakFire.read(startDay, today, slips + today, habits).todayState == app.hisn.core.StreakFire.TODAY_REST
    }
}

private val panelWhite: @Composable () -> Color = { Color.White.copy(alpha = if (LocalLook.current.dark) 0.08f else 0.7f) }

// ---------------- 1. Not now: fifteen minutes ----------------

private const val NOT_NOW_MS = 15 * 60 * 1000L

@Composable
internal fun NotNowPage(onBack: () -> Unit, onHome: () -> Unit) {
    val look = LocalLook.current
    var start by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var done by rememberSaveable { mutableStateOf(setOf<String>()) }
    var logging by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(start) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val left = (NOT_NOW_MS - (now - start)).coerceAtLeast(0L)
    IslamicPage(ia("Help now", "ساعدني الآن"), onHome, Brush.verticalGradient(listOf(look.t.helpTop, look.t.helpBottom)), close = true) {
        if (logging) VictoryContent(onHome) else NotNowBody(left, done, { done = it }, onBack) { logging = true }
    }
}

@Composable
private fun NotNowBody(left: Long, done: Set<String>, setDone: (Set<String>) -> Unit, onBack: () -> Unit, onPassed: () -> Unit) {
    val look = LocalLook.current
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            val ink = look.t.helpInk
            val red = look.t.help
            Canvas(Modifier.size(170.dp)) {
                val w = 10.dp.toPx()
                drawArc(ink.copy(alpha = 0.12f), 0f, 360f, false, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w))
                drawArc(red, -90f, 360f * left / NOT_NOW_MS, false, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = ia("${left / 60000} minutes left", "بقي ${left / 60000} دقيقة")
            }) {
                HisnIcon("hourglass", 50.dp)
                Text("%02d:%02d".format(left / 60000, left / 1000 % 60), color = ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(ia("Not now… in 15 minutes", "ليس الآن… بعد 15 دقيقة"), color = look.t.helpInk, fontSize = 26.sp, fontFamily = HisnType.title(),
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        Text(ia("A strong urge does not last. Put it off, and do these steps in order, ticking each one.",
            "الرغبة الشديدة لا تدوم. أجّلها، وافعل هذه الخطوات بالترتيب، وعلّم كل خطوة تتمّها."),
            color = look.t.helpInk.copy(alpha = 0.82f), fontSize = 14.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp))
        listOf(
            listOf("up", "door", ia("Stand up and leave the room now", "قُم واخرج من الغرفة الآن"), ia("Don't argue with yourself: count 3, 2, 1 and stand.", "لا تناقش نفسك: عُدّ 3، 2، 1 وقُم.")),
            listOf("wudu", "ibrik", ia("Make wuḍūʾ", "توضّأ"), ia("Wuḍūʾ calms the body and brings you near the prayer.", "الوضوء يهدّئ الجسد ويقرّبك من الصلاة.")),
            listOf("phone", "phonedown", ia("Put the phone away", "أبعد الهاتف"), ia("Leave it in another room until the time is up.", "ضعه في غرفة أخرى حتى ينتهي الوقت.")),
            listOf("after", "heart_chain", ia("Remember how you feel after, not before", "تذكّر شعورك بعدها، لا قبلها"), ia("The regret that comes a few seconds later.", "الندم الذي يأتي بعد ثوانٍ قليلة.")),
            listOf("breath", "hourglass", ia("Breathe: 4, then 7, then 8", "تنفّس: 4، ثم 7، ثم 8"), ia("In for 4 seconds, hold 7, out 8. Three times.", "شهيق 4 ثوانٍ، حبس 7، زفير 8. ثلاث مرات.")),
            listOf("pray", "rug", ia("Pray two rakʿahs", "صلِّ ركعتين"), ia("And ask Allah to keep you firm.", "وادعُ أن يثبّتك الله."))
        ).forEachIndexed { i, (id, icon, title, sub) ->
            val on = id in done
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = if (look.dark) (if (on) 0.14f else 0.08f) else (if (on) 0.88f else 0.55f)))
                    .border(1.5.dp, if (on) look.t.kept else Color.Transparent, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Checkbox) { setDone(if (on) done - id else done + id) }
                    .semantics { selected = on }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(if (on) look.t.kept else look.t.helpInk.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                    if (on) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    else Text(nums(i + 1), color = look.t.helpInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = look.t.helpInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(sub, color = look.t.helpInk.copy(alpha = 0.78f), fontSize = 12.5.sp)
                }
                HisnIcon(icon, 40.dp)
            }
        }
        Spacer(Modifier.height(10.dp))
        PrimaryButton(ia("It passed, alḥamdulillāh", "مضت، الحمد لله"), color = look.t.help, onClick = onPassed)
        Text(ia("The urge is still strong", "ما زالت الرغبة قوية"), color = look.t.helpInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = if (look.dark) 0.1f else 0.6f))
                .clickable(role = Role.Button, onClick = onBack).heightIn(min = 48.dp).padding(vertical = 14.dp))
    }
}

// ---------------- 2. Log the victory ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VictoryContent(onDone: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    var picked by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HisnIcon("medal", 90.dp, Modifier.padding(top = 12.dp))
        Text(ia("It passed, alḥamdulillāh", "مضت، الحمد لله"), color = look.t.helpInk, fontSize = 28.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(ia("May Allah keep you firm. Log this victory: each time you come through, your trust in Allah and in the road grows.",
            "ثبّتك الله. سجّل هذا الانتصار، فكل مرة تنجو فيها تزيد ثقتك بالله وبالطريق."),
            color = look.t.helpInk.copy(alpha = 0.82f), fontSize = 14.5.sp, textAlign = TextAlign.Center)
        if (saved) {
            val n = HisnVictories.thisMonth(context)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(panelWhite()).border(1.5.dp, look.t.kept, RoundedCornerShape(16.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ia("Victory logged", "سُجّل الانتصار"), color = look.t.kept, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(nums(n), color = look.t.helpInk, fontSize = 44.sp, fontFamily = HisnType.number())
                Text(ia(if (n == 1) "victory this month" else "victories this month",
                    (when { n == 1 -> "انتصار"; n == 2 -> "انتصاران"; n <= 10 -> "انتصارات"; else -> "انتصارًا" }) + " هذا الشهر"),
                    color = look.t.helpInk.copy(alpha = 0.8f), fontSize = 14.sp)
            }
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(panelWhite()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(ia("What moved it?", "ما الذي حرّكها؟"), color = look.t.helpInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TRIGGERS.forEach { t ->
                        val on = picked == t.id
                        Text(t.name, color = look.t.helpInk, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = if (look.dark) (if (on) 0.18f else 0.06f) else (if (on) 1f else 0.6f)))
                                .border(1.5.dp, if (on) look.t.help else Color.Transparent, RoundedCornerShape(50))
                                .clickable(role = Role.RadioButton) { picked = t.id }.semantics { selected = on }
                                .heightIn(min = 44.dp).padding(horizontal = 16.dp, vertical = 11.dp))
                    }
                }
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text(ia("A word for yourself (optional)", "كلمة لنفسك (اختياري)")) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = look.t.helpInk, unfocusedTextColor = look.t.helpInk,
                        focusedBorderColor = look.t.help, unfocusedBorderColor = look.t.helpInk.copy(alpha = 0.2f)))
                PrimaryButton(ia("Log the victory", "سجّل الانتصار"), color = look.t.help) {
                    HisnVictories.add(context, picked, note)
                    saved = true
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(panelWhite()).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            HisnIcon("hands", 40.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(ia("One step that makes it stay passed", "خطوة تجعلها تمضي حقًّا"), color = look.t.helpInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(ia("Tell someone who knows your struggle that you almost fell and came through. Being alone weakens; company helps.",
                    "أخبر من يعرف حالك أنك كدت تقع ونجوت. العزلة تُضعف، والصحبة تُعين."), color = look.t.helpInk, fontSize = 13.5.sp)
            }
        }
        Text(ia("Back home", "العودة إلى الرئيسية"), color = look.t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White).clickable(role = Role.Button, onClick = onDone)
                .heightIn(min = 52.dp).padding(vertical = 15.dp))
    }
}

// ---------------- 5. Self-deceptions ----------------

@Composable
internal fun TricksCard() {
    val look = LocalLook.current
    var open by rememberSaveable { mutableStateOf("last") }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(panelWhite()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HisnIcon("heart_chain", 36.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(ia("What is your soul telling you now?", "ماذا تقول لك نفسك الآن؟"), color = look.t.helpInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(ia("Name the excuse and it weakens.", "سمِّ العذر باسمه يضعف."), color = look.t.helpInk.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }
        listOf(
            listOf("last", ia("This is the last time", "هذه آخر مرة"), ia("The last goodbye", "الوداع الأخير"),
                ia("That sentence has been said many times, and it was never the last. The real goodbye is to stand up now, before it, not after.",
                    "قيلت هذه الجملة مرات كثيرة ولم تكن الأخيرة. الوداع الحقيقي أن تقوم الآن قبلها، لا بعدها.")),
            listOf("later", ia("I'll start next Saturday", "أبدأ من السبت القادم"), ia("Putting it off", "التأجيل"),
                ia("Every delay makes the soul heavier. Don't promise a week; start with this minute only.", "كل تأجيل يُثقل النفس أكثر. لا تعد بأسبوع، ابدأ بهذه الدقيقة فقط.")),
            listOf("small", ia("Just two minutes, it's not a slip", "دقيقتان فقط، ليست زلّة"), ia("Calling it something else", "تسمية الشيء بغير اسمه"),
                ia("Call things by their names. Those two minutes are the start of the whole road.", "سمِّ الأشياء بأسمائها. الدقيقتان هما أول الطريق كله، والنظرة الأولى منه.")),
            listOf("stress", ia("I'm stressed, I deserve a rest", "أنا مضغوط، أستحق أن أرتاح"), ia("Excusing the moment of falling", "تبرير لحظة السقوط"),
                ia("The pressure is real and rest is your right, but this is numbing, not rest. Breathe, walk, or talk to someone.",
                    "الضيق حقيقي والراحة حقّك، لكن هذا تخدير لا راحة. تنفّس، أو امشِ، أو كلّم أحدًا.")),
            listOf("fine", ia("I'm not like the others, I have it under control", "أنا لست مثل غيري، أموري تحت السيطرة"), ia("Arguing with yourself", "كثرة الجدال مع النفس"),
                ia("Don't debate yourself in this moment; every argument now is on the urge's side. Get up from where you are.",
                    "لا تناقش نفسك في هذه اللحظة، فكل نقاش الآن لصالح الرغبة. قُم من مكانك."))
        ).forEach { (id, says, name, answer) ->
            val isOpen = open == id
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = if (look.dark) (if (isOpen) 0.12f else 0.05f) else (if (isOpen) 0.9f else 0.5f)))
                .border(1.5.dp, if (isOpen) look.t.help else Color.Transparent, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { open = if (isOpen) "" else id }
                .animateContentSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(Modifier.heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(says, color = look.t.helpInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(name, color = look.t.helpInk.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (isOpen) Text(answer, color = look.t.helpInk, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

// ---------------- 4. Early warning in the evening reckoning ----------------

private val SIGNS = listOf(
    Triple("schedule", "I fell short in my daily plan", "قصّرتُ في جدولي"),
    Triple("gaze", "I let my gaze wander", "أطلقتُ بصري"),
    Triple("alone", "I kept away from people", "عزلتُ نفسي عن الناس"),
    Triple("sleep", "I slept too little", "نمتُ قليلًا"),
    Triple("kept", "I held in what I felt", "كتمتُ ما أشعر به"))
private val PLANS = listOf(
    Triple("phone", "Phone out of the room tonight", "الهاتف خارج الغرفة الليلة"),
    Triple("masjid", "ʿIshāʾ in the masjid", "العشاء في المسجد"),
    Triple("friend", "Tell someone who knows", "أخبر من يعرف حالك"),
    Triple("walk", "Ten minutes' walk after ʿAṣr", "عشر دقائق مشي بعد العصر"))

private fun readSet(c: Context, key: String): Set<String> = (prefs(c).getString(key, "") ?: "").split(',').filter { it.isNotBlank() }.toSet()
private fun writeSet(c: Context, key: String, s: Set<String>) = prefs(c).edit().putString(key, s.sorted().joinToString(",")).apply()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EarlyWarningCard() {
    val look = LocalLook.current
    val context = LocalContext.current
    val day = LocalDate.now().toEpochDay()
    var signs by remember { mutableStateOf(readSet(context, "signs.$day")) }
    var plan by remember { mutableStateOf(readSet(context, "signplan.$day")) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).hisnCard(look).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(ia("Signs come before a fall. Did any pass you today?", "قبل الوقوع علامات. هل مرّ بك شيء منها اليوم؟"), color = look.t.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        SIGNS.forEach { (id, en, ar) ->
            val on = id in signs
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Checkbox) { signs = if (on) signs - id else signs + id; writeSet(context, "signs.$day", signs) }
                .semantics { selected = on }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (on) look.t.pri else Color.Transparent)
                    .border(1.5.dp, if (on) look.t.pri else look.t.line, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                    if (on) Icon(Icons.Filled.Check, null, tint = look.t.priInk, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(ia(en, ar), color = look.t.ink, fontSize = 15.sp)
            }
        }
        if (signs.size >= 2) {
            val ink = Color(0xFF5A3B00)
            Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFFDECD0)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(ia("${signs.size} signs today: look after tomorrow", countAr(signs.size, "علامة", "علامتان", "علامات", "علامة") + " اليوم: انتبه لغدك"),
                    color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(ia("These come before a fall; they are not a fall. Whoever notices them early usually comes through. Pick a step or two for tomorrow:",
                    "هذه علامات تسبق الوقوع، لا وقوع. من انتبه لها مبكرًا نجا غالبًا. اختر خطوة أو اثنتين للغد:"), color = ink, fontSize = 13.5.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PLANS.forEach { (id, en, ar) ->
                        val on = id in plan
                        Text(ia(en, ar), color = ink, fontSize = 13.5.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Color.White else Color.Transparent)
                                .border(1.5.dp, Color(0xFF8A5A00).copy(alpha = if (on) 1f else 0.35f), RoundedCornerShape(50))
                                .clickable(role = Role.Checkbox) { plan = if (on) plan - id else plan + id; writeSet(context, "signplan.$day", plan) }
                                .semantics { selected = on }
                                .heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 12.dp))
                    }
                }
                Text(ia("You'll find them on Home tomorrow.", "ستجدها غدًا في الرئيسية."), color = ink.copy(alpha = 0.85f), fontSize = 12.5.sp)
            }
        }
    }
}

/** Yesterday's chosen steps, on Home, for one day. */
@Composable
internal fun PlanTodayCard(modifier: Modifier) {
    val look = LocalLook.current
    val context = LocalContext.current
    val plan = remember { readSet(context, "signplan.${LocalDate.now().toEpochDay() - 1}") }
    if (plan.isEmpty()) return
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFFDECD0)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(ia("Your plan for today", "خطتك لليوم"), color = Color(0xFF5A3B00), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        PLANS.filter { it.first in plan }.forEach { (_, en, ar) -> Text("· " + ia(en, ar), color = Color(0xFF5A3B00), fontSize = 14.sp) }
    }
}

// ---------------- 3. Recovery days against slips, and the victories, on Progress ----------------

@Composable
internal fun RecoveryCard(state: HisnState, modifier: Modifier) {
    val look = LocalLook.current
    val context = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    val first = maxOf(HisnNights.startDay(context, state), today - 29)
    val days = (first..today).toList()
    val slipDays = remember(today) { days.filter { HisnSlips.slipped(context, it) }.toSet() }
    val slips = slipDays.size
    val kept = days.size - slips
    Column(modifier.fillMaxWidth().hisnCard(look, 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (kept >= slips) ia("Your recovery days outnumber your slips", "أيام تعافيك أكثر من زلّاتك") else ia("Recovery days and slips", "أيام التعافي والزلّات"),
            color = look.t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.Bottom) {
            Column {
                Text(nums(kept), color = look.t.kept, fontSize = 40.sp, fontFamily = HisnType.number())
                Text(ia(if (kept == 1) "recovery day" else "recovery days", if (kept == 2) "يوما تعافٍ" else if (kept in 3..10) "أيام تعافٍ" else "يوم تعافٍ"), color = look.t.sub, fontSize = 12.5.sp)
            }
            Spacer(Modifier.width(18.dp))
            Column {
                Text(nums(slips), color = look.t.help, fontSize = 40.sp, fontFamily = HisnType.number())
                Text(ia(if (slips == 1) "slip" else "slips", if (slips == 2) "زلّتان" else if (slips in 3..10) "زلّات" else "زلّة"), color = look.t.sub, fontSize = 12.5.sp)
            }
            Spacer(Modifier.weight(1f))
            Text(ia("last ${days.size} days", when (days.size) { 1 -> "اليوم الأول"; 2 -> "آخر يومين"; in 3..10 -> "آخر ${days.size} أيام"; else -> "آخر ${days.size} يومًا" }),
                color = look.t.sub, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        Row(Modifier.fillMaxWidth().height(24.dp).semantics(mergeDescendants = true) {
            contentDescription = ia("$kept recovery days and $slips slips", "أيام التعافي $kept، والزلّات $slips")
        }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            days.forEach { d -> Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(if (d in slipDays) look.t.help else look.t.kept.copy(alpha = 0.85f))) }
        }
        Text(ia("Recovery is not a straight line. As long as your days outnumber your slips, and the slips don't fall into a pattern, you are on the road.",
            "التعافي ليس خطًا مستقيمًا. ما دامت أيامك أكثر من زلّاتك، ولا تتكرّر زلّاتك على نمط واحد، فأنت على الطريق."), color = look.t.sub, fontSize = 13.5.sp)
    }
}

@Composable
internal fun VictoriesCard(modifier: Modifier) {
    val look = LocalLook.current
    val context = LocalContext.current
    val entries = remember { HisnVictories.all(context) }
    val top = remember(entries) { HisnVictories.topTriggers(entries) }
    Column(modifier.fillMaxWidth().hisnCard(look, 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HisnIcon("medal", 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(ia("Your victories", "انتصاراتك"), color = look.t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(ia("Times an urge came and passed", "مرّات جاءت فيها الرغبة ومضت"), color = look.t.sub, fontSize = 12.5.sp)
            }
            Text(nums(HisnVictories.thisMonth(context)), color = look.t.ink, fontSize = 34.sp, fontFamily = HisnType.number())
        }
        if (top.isEmpty()) {
            Text(ia("When an urge passes, tap “It passed” and log what moved it. Your pattern shows here.",
                "حين تمضي الرغبة، اضغط «مضت» وسجّل ما حرّكها. سيظهر هنا ما يحرّكها عندك."), color = look.t.sub, fontSize = 13.5.sp)
        } else {
            Text(ia("What moves it for you", "ما الذي يحرّكها عندك"), color = look.t.sub, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            val most = top.first().second
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            top.take(5).forEach { (t, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.name, color = look.t.ink, fontSize = 13.5.sp, modifier = Modifier.width(96.dp))
                    Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(look.t.soft),
                        contentAlignment = if (rtl) Alignment.CenterEnd else Alignment.CenterStart) {
                        Box(Modifier.fillMaxWidth(n.toFloat() / most).fillMaxHeight().clip(RoundedCornerShape(50)).background(if (look.dark) look.t.acc else look.t.pri))
                    }
                    Text(nums(n), color = look.t.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(26.dp))
                }
            }
            val first = top.first().first
            val whenText = HisnVictories.usualTime(entries)
            Text(ia("Most often: ${first.en.lowercase()}${whenText?.let { ", $it" } ?: ""}. ${first.tipEn}",
                "أكثر ما يحرّكها عندك: ${first.ar}${whenText?.let { "، وغالبًا $it" } ?: ""}. ${first.tipAr}"),
                color = look.t.ink, fontSize = 13.5.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(look.t.soft).padding(12.dp))
        }
    }
}
