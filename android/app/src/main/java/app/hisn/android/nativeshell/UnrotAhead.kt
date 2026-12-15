package app.hisn.android.nativeshell

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.FocusSession
import app.hisn.android.HardHoursNudge
import app.hisn.android.R
import app.hisn.core.HardHour
import app.hisn.core.PauseHours
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Two things that make Unrot act first (design/unrot-premium-2026-11-26-core/ahead.html):
 * a plan offered shortly before the person's own hard hours, and one question a day about what
 * the time taken back is for. Only a date and a short word are kept for each, on this phone.
 */
internal object Ahead {
    private const val PREFS = "unrot-ahead"
    const val SKIP = "-"
    private const val KEEP_DAYS = 400L
    private val Night = Color(0xFFB9C4FF)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** What the person chose for the hard hours of [day]: "focus", "breathe", "instead:<key>", [SKIP], or null. */
    fun plan(context: Context, day: LocalDate): String? = runCatching { prefs(context).getString("plan:${day.toEpochDay()}", null) }.getOrNull()

    fun setPlan(context: Context, choice: String) {
        runCatching { prefs(context).edit().putString("plan:${LocalDate.now().toEpochDay()}", choice).apply() }
    }

    /** True when the hard hours of [day] were planned (not skipped): it waters the plant like an act. */
    fun planned(context: Context, day: LocalDate): Boolean = plan(context, day).let { it != null && it != SKIP }

    /** Nights planned so far. */
    fun nights(context: Context): Int = runCatching {
        prefs(context).all.count { (key, value) -> key.startsWith("plan:") && value is String && value != SKIP }
    }.getOrDefault(0)

    /** What [day]'s time was for: one of [UnrotAnswers.INSTEAD], [SKIP] when the question was passed, or null. */
    fun purpose(context: Context, day: LocalDate): String? = runCatching { prefs(context).getString("for:${day.toEpochDay()}", null) }.getOrNull()

    fun setPurpose(context: Context, key: String?) {
        runCatching {
            val p = prefs(context); val today = LocalDate.now().toEpochDay()
            val edit = p.edit()
            if (key == null) edit.remove("for:$today") else edit.putString("for:$today", key)
            p.all.keys.forEach { stored ->
                val day = stored.substringAfter(':').toLongOrNull()
                if (day != null && day < today - KEEP_DAYS) edit.remove(stored)
            }
            edit.apply()
        }
    }

    /** How many days went to each purpose, most first. Only days that were given one are counted. */
    fun wentTo(context: Context): List<Pair<String, Int>> = runCatching {
        prefs(context).all.filter { (key, value) -> key.startsWith("for:") && value is String && value != SKIP }
            .values.groupingBy { it as String }.eachCount().toList().sortedByDescending { it.second }
    }.getOrDefault(emptyList())

    fun purposeIcon(key: String): Int = when (key) {
        "sleep" -> R.drawable.unrot_3d_moon; "read" -> R.drawable.unrot_3d_book; "train" -> R.drawable.unrot_3d_rocket
        "friends" -> R.drawable.unrot_3d_people; "study" -> R.drawable.unrot_3d_pencil; "make" -> R.drawable.unrot_3d_bulb
        "outside" -> R.drawable.unrot_3d_sun; else -> R.drawable.unrot_3d_heart
    }

    internal val NightInk get() = Night
}

private fun hm(minute: Int) = "%02d:%02d".format(((minute % 1440) + 1440) % 1440 / 60, ((minute % 1440) + 1440) % 1440 % 60)

/** On Today, shortly before the hard hours: when they start, in the person's own numbers, and one way in. */
@Composable
internal fun HardHourCard(peakHour: Int, minutesTo: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier.fillMaxWidth().touchLift(interaction, 0.975f).unrotFrame(shape).clip(shape).background(scheme.surfaceContainer)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(Ahead.NightInk.copy(alpha = .14f), Color.Transparent), endY = size.height * .7f)) }
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            if (minutesTo > 0) pluralStringResource(R.plurals.ah_in_minutes, minutesTo, minutesTo) else stringResource(R.string.ah_now),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = .5.sp), fontWeight = FontWeight.SemiBold, color = Ahead.NightInk
        )
        Text(stringResource(R.string.ah_card_title, hm(peakHour * 60)), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 26.sp),
            modifier = Modifier.padding(top = 5.dp).semantics { heading() })
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            Text(stringResource(R.string.ah_card_body, hm(peakHour * 60), hm((peakHour + PauseHours.PEAK_SPAN) * 60)),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.ah_plan_it), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.primary,
                modifier = Modifier.padding(start = 10.dp).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .07f)))).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
}

/** The plan for the hard hours: the person's own hours, one gold choice, two quiet ones, and a way to pass. */
@Composable
internal fun UnrotHardHourPage(state: HisnState, onBack: () -> Unit) = UnrotNight {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val hours = remember { HardHoursNudge.pauseHours(context) }
    val peak = remember(hours) { PauseHours.peakStart(hours) }
    val now = remember { LocalTime.now().let { it.hour * 60 + it.minute } }
    val feeds by produceState(emptySet<String>()) {
        value = withContext(Dispatchers.IO) { runCatching { FeedHistories.feedApps(context, state) }.getOrDefault(emptySet()) }
    }
    val cover = HardHour.coverMinutes(peak.coerceAtLeast(0), now, (FocusSession.MAX_MILLIS / 60_000L).toInt())
    val inWindow = (0 until PauseHours.PEAK_SPAN).sumOf { hours[(peak.coerceAtLeast(0) + it) % 24] }
    val total = hours.sum()
    val idea = remember { UnrotAnswers.INSTEAD.firstOrNull { it in UnrotAnswers.instead(context) } }
    val closedText = stringResource(R.string.ah_done_closed, hm(now + cover))
    fun done(choice: String, toast: String?) {
        Ahead.setPlan(context, choice)
        if (toast != null) Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
        onBack()
    }
    // Night watch (28 Nov): today's tree under the glass, then the hard hours on one lit card.
    val stage = remember { UnrotTrees.stage(context) }
    val forest = remember { UnrotTrees.read(context, state.personal.day) }
    UnrotPage(
        back = stringResource(R.string.tab_today), title = stringResource(R.string.bp_hh_title),
        sub = treePlaqueWords(stage, forest.todayKind, forest.todayDry),
        onBack = onBack
    ) {
        item(key = "jar") {
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                Jar3(when {
                    forest.todayDry -> R.drawable.unlure_jar3_cracked
                    stage <= 0 -> R.drawable.unlure_jar3_seed
                    stage < app.hisn.core.TreeRuns.LAST_STAGE -> R.drawable.unlure_jar3_sapling
                    else -> R.drawable.unlure_jar3_tree
                }, 236.dp)
            }
        }
        item(key = "hours") {
            val top = (hours.maxOrNull() ?: 0).coerceAtLeast(1)
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).s3Lit(22.dp).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    S3Obj(R.drawable.unlure_obj_moon, 40.dp)
                    Text(stringResource(R.string.ah_page_title), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 19.sp, lineHeight = 24.sp),
                        color = S3Ink, modifier = Modifier.weight(1f).semantics { heading() })
                }
                Text(if (peak >= 0) stringResource(R.string.ah_page_sub, inWindow, total, hm(peak * 60), hm((peak + PauseHours.PEAK_SPAN) * 60)) else stringResource(R.string.ah_page_unknown),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp), color = S3Ink3, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(46.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    hours.forEachIndexed { h, count ->
                        val hot = peak >= 0 && ((h - peak + 24) % 24) < PauseHours.PEAK_SPAN
                        Box(Modifier.weight(1f).height(46.dp * (count.toFloat() / top).coerceAtLeast(.08f)).clip(RoundedCornerShape(2.dp))
                            .background(if (hot) Brush.verticalGradient(listOf(S3Gold2, Color(0xFFC59A4F))) else Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .14f)))))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("0", "6", "12", "18", "24").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = S3Ink3) }
                }
            }
        }
        item(key = "close") {
            val action = when {
                state.guardReady -> stringResource(R.string.ah_close_feeds, hm(now + cover))
                state.apps.on -> stringResource(R.string.setup_open_settings)
                else -> stringResource(R.string.focus_turn_on)
            }
            if (!state.guardReady && feeds.isNotEmpty()) Text(
                stringResource(if (state.apps.on) R.string.attention_guard_disconnected else R.string.focus_needs_access),
                style = MaterialTheme.typography.bodyMedium, color = S3Ink2, modifier = Modifier.padding(top = 12.dp))
            UnrotGoldButton(action, Modifier.padding(top = 16.dp), icon = R.drawable.unlure_obj_moon, enabled = feeds.isNotEmpty()) {
                when {
                    !state.guardReady -> {
                        if (state.apps.on) state.openPermission("accessibility") else state.apps.set(true)
                    }
                    FocusSession.start(context, cover, feeds) -> {
                        haptics.confirm()
                        done("focus", closedText)
                    }
                    else -> Toast.makeText(context, R.string.focus_running_title, Toast.LENGTH_SHORT).show()
                }
            }
        }
        if (feeds.isEmpty()) item(key = "nofeeds") {
            Text(stringResource(R.string.ah_no_feeds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp))
        }
        item(key = "breathe") {
            UnrotStoneButton(stringResource(R.string.ah_breathe), Modifier.padding(top = 10.dp)) { haptics.nav(); Ahead.setPlan(context, "breathe"); onBack(); state.openPause() }
        }
        if (idea != null) item(key = "instead") {
            val action = stringResource(UnrotAnswers.insteadAction(idea))
            val kept = stringResource(R.string.ah_done_instead, action)
            UnrotStoneButton(stringResource(R.string.ah_instead, action), Modifier.padding(top = 10.dp)) { haptics.tap(); done("instead:$idea", kept) }
        }
        item(key = "skip") {
            Text(stringResource(R.string.ah_not_tonight), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { haptics.tap(); done(Ahead.SKIP, null) }.padding(vertical = 14.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

/** What the plan was, said back on Today for the rest of the day. */
@Composable
internal fun planWords(plan: String): String = when {
    plan == "focus" -> stringResource(R.string.ah_planned_focus)
    plan == "breathe" -> stringResource(R.string.ah_planned_breathe)
    plan.startsWith("instead:") -> stringResource(R.string.ah_planned_instead, stringResource(UnrotAnswers.insteadAction(plan.substringAfter(':'))))
    else -> ""
}

/** The morning question: yesterday's real gain when there is one, then what today's time is for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PurposeAsk(gainMs: Long, modifier: Modifier = Modifier, onPick: (String) -> Unit, onSkip: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val gold = scheme.primary
    val shape = RoundedCornerShape(26.dp)
    // The person's own "instead" ideas from setup; all of them when none were picked.
    val picks = remember { UnrotAnswers.INSTEAD.filter { it in UnrotAnswers.instead(context) }.ifEmpty { UnrotAnswers.INSTEAD }.take(5) }
    Column(
        modifier.fillMaxWidth().unrotFrame(shape, hero = true).clip(shape).background(scheme.surfaceContainer)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(gold.copy(alpha = .12f), Color.Transparent), endY = size.height * .62f)) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            if (gainMs >= 60_000L) stringResource(R.string.ah_for_gain, Wins.short(gainMs)) else stringResource(R.string.ah_for_new_day),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = .4.sp), fontWeight = FontWeight.SemiBold, color = gold
        )
        Text(stringResource(R.string.ah_for_title), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp, lineHeight = 28.sp),
            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp).semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            picks.forEach { key ->
                Row(
                    Modifier.clip(CircleShape).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .13f), Color.White.copy(alpha = .06f))))
                        .clickable(role = Role.Button) { onPick(key) }.heightIn(min = 40.dp).padding(start = 9.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Image(painterResource(Ahead.purposeIcon(key)), contentDescription = null, modifier = Modifier.size(22.dp))
                    Text(stringResource(UnrotAnswers.insteadTitle(key)), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(stringResource(R.string.ah_for_skip), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onSkip).padding(vertical = 8.dp, horizontal = 2.dp))
    }
}

/** On Progress: where the time went, counted only from days that were given a purpose. */
@Composable
internal fun UnrotWentToCard() {
    val context = LocalContext.current
    val went = remember { Ahead.wentTo(context) }
    val days = went.sumOf { it.second }
    if (days < 3) return
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val top = went.first().second.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(scheme.surfaceContainer).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.ah_went_title, stringResource(UnrotAnswers.insteadTitle(went.first().first)).lowerInSentence(appLocale())),
            style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp, lineHeight = 27.sp), modifier = Modifier.semantics { heading() })
        went.take(4).forEach { (key, count) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(Ahead.purposeIcon(key)), contentDescription = null, modifier = Modifier.size(34.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(stringResource(UnrotAnswers.insteadTitle(key)), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold))
                    Box(Modifier.fillMaxWidth(count.toFloat() / top).height(6.dp).clip(RoundedCornerShape(3.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFC59A4F), Color(0xFFF8E8C0)))))
                }
                Text(pluralStringResource(R.plurals.ah_went_days, count, count), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 16.sp), color = Color(0xFFF8E8C0))
            }
        }
        Text(pluralStringResource(R.plurals.ah_went_fine, days, days), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant.copy(alpha = .8f))
    }
}
