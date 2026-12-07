package app.hisn.android.nativeshell

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.FocusPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Focus, unlimited (design/unlure-focus-unlimited-2026-12-07/BUILD.md): the pick page with its
 * stones and three choices, the sheets behind them, the run page's parts, the Firm wait, the end
 * card and the week. The session itself is FocusSession; its rules are FocusPlan. Unlure only.
 */

private val G = Color(0xFFE7C684)
private val GHi = Color(0xFFF8E8C0)
private val GLo = Color(0xFFC59A4F)
private val Ink = Color(0xFFF5F1E9)
private val Mut = Color(0xFFA9A399)
private val Card = Color.White.copy(alpha = .05f)
private val Line = Color.White.copy(alpha = .10f)

/** The intentions offered, as (stored name, label). Stored names stay English: they are the log's words. */
internal val FocusWhys = listOf(
    "Study" to R.string.ff_w_study, "Work" to R.string.ff_w_work, "Read" to R.string.ff_w_read,
    "Family" to R.string.ff_w_family, "Sleep" to R.string.ff_w_sleep, "Workout" to R.string.ff_w_workout,
    "Create" to R.string.ff_w_create
)

internal fun whyArt(why: String): Int = when (why) {
    "Study", "Read" -> R.drawable.unrot_3d_book
    "Work" -> R.drawable.unrot_3d_target
    "Family" -> R.drawable.unrot_3d_leaf
    "Sleep" -> R.drawable.unrot_3d_moon
    "Workout" -> R.drawable.unrot_3d_sun
    "Create" -> R.drawable.unrot_3d_pencil
    else -> R.drawable.unrot_3d_star
}

@Composable
internal fun whyLabel(why: String): String =
    FocusWhys.firstOrNull { it.first == why }?.let { stringResource(it.second) } ?: why.ifEmpty { stringResource(R.string.ff_none) }

internal fun closesArt(c: FocusPlan.Closes): Int = when (c) {
    FocusPlan.Closes.FEEDS -> R.drawable.unrot_3d_shield
    FocusPlan.Closes.ALL -> R.drawable.unrot_3d_mobile
    FocusPlan.Closes.LIST -> R.drawable.unrot_3d_book
}

internal fun leaveArt(s: FocusPlan.Strength): Int = when (s) {
    FocusPlan.Strength.GENTLE -> R.drawable.unrot_3d_hand
    FocusPlan.Strength.FIRM -> R.drawable.unrot_3d_hourglass
    FocusPlan.Strength.LOCKED -> R.drawable.unrot_3d_lock
}

@Composable
internal fun leaveName(s: FocusPlan.Strength): String = stringResource(when (s) {
    FocusPlan.Strength.GENTLE -> R.string.ff_gentle; FocusPlan.Strength.FIRM -> R.string.ff_firm; FocusPlan.Strength.LOCKED -> R.string.ff_locked
})

@Composable
internal fun lengthName(kind: FocusPlan.Kind, minutes: Int): String = when (kind) {
    FocusPlan.Kind.OPEN -> "∞"
    FocusPlan.Kind.ROUNDS -> "4 × 25"
    else -> stringResource(R.string.focus_minutes, minutes)
}

/** "0:48", "1:12:40" */
internal fun clockText(ms: Long): String {
    val s = (ms.coerceAtLeast(0L) + 999L) / 1000L
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

internal fun hhmm(context: android.content.Context, at: Long): String =
    android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at))

/** The painted jar for focused time: seed, sprout from 25 minutes, tree from 90. */
internal fun focusJar(focusedMs: Long): Int = glassArt(when (FocusPlan.jarStage(focusedMs)) { 0 -> 0; 1 -> 3; else -> 6 })

// ── pick ──

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FocusStones(kind: FocusPlan.Kind, minutes: Int, rounds: Boolean, onPick: (FocusPlan.Kind, Int) -> Unit, onExact: (Int) -> Unit) {
    val exact = stringResource(R.string.ff_exact)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(25, 50, 90, 0).forEach { m ->
            val open = m == 0
            val on = !rounds && if (open) kind == FocusPlan.Kind.OPEN else kind == FocusPlan.Kind.MINUTES && minutes == m
            val shape = RoundedCornerShape(18.dp)
            val label = if (open) stringResource(R.string.ff_open_desc) else stringResource(R.string.focus_minutes, m)
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(if (on) Brush.verticalGradient(listOf(GHi, G, GLo)) else SolidColor(Card))
                    .then(if (on) Modifier else Modifier.border(1.dp, Line, shape))
                    .combinedClickable(role = Role.RadioButton, onClickLabel = label, onLongClickLabel = exact,
                        onClick = { onPick(if (open) FocusPlan.Kind.OPEN else FocusPlan.Kind.MINUTES, if (open) minutes else m) },
                        onLongClick = { onExact(if (open) minutes else m) })
                    .semantics { selected = on; contentDescription = label }
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(if (open) "∞" else "$m", style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp, fontWeight = FontWeight.Normal),
                    color = if (on) Color(0xFF231C10) else Ink)
                Text(stringResource(if (open) R.string.ff_open else R.string.ff_min), style = MaterialTheme.typography.labelSmall,
                    color = if (on) Color(0xFF231C10).copy(alpha = .72f) else Mut)
            }
        }
    }
}

@Composable
internal fun FocusOptionRow(art: Int, label: String, value: String, onClick: () -> Unit, tiles: List<String> = emptyList()) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(32.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Mut, modifier = Modifier.weight(1f))
        if (tiles.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) { tiles.take(3).forEach { AppIcon(it, size = 22.dp) } }
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1)
        Text("›", color = Mut, fontSize = 18.sp)
    }
}

@Composable
internal fun FocusOptions(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Card).border(1.dp, Line, shape), content = content)
}

@Composable
internal fun FocusDivider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Line))

@Composable
internal fun FocusSwitchRow(label: String, on: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Switch, onClick = onToggle)
            .semantics { stateDescription = if (on) "on" else "off" }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.width(36.dp).height(22.dp).clip(CircleShape).background(if (on) G else Color(0xFF2E2A23)), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.padding(3.dp).size(16.dp).clip(CircleShape).background(if (on) Color(0xFF231C10) else Color(0xFF8A8274)))
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = Mut)
    }
}

/** Saved Focus as one-tap starts, and the week's total. */
@Composable
internal fun FocusPresetsRow(presets: List<FocusPlan.Preset>, onStart: (FocusPlan.Preset) -> Unit) {
    if (presets.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.asReversed().forEach { p ->
            val shape = RoundedCornerShape(16.dp)
            val label = stringResource(R.string.ff_start_preset, p.name)
            Row(
                Modifier.clip(shape).background(Card).border(1.dp, Line, shape).clickable(role = Role.Button, onClickLabel = label) { onStart(p) }
                    .semantics { contentDescription = label }.padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(painterResource(whyArt(p.name)), contentDescription = null, modifier = Modifier.size(28.dp))
                Column {
                    Text(p.name, style = MaterialTheme.typography.labelLarge, color = Ink)
                    Text(lengthName(p.kind, p.minutes) + " · " + leaveName(p.strength), style = MaterialTheme.typography.labelSmall, color = Mut)
                }
                Box(Modifier.size(26.dp).clip(CircleShape).background(G), contentAlignment = Alignment.Center) {
                    Text("▶", fontSize = 10.sp, color = Color(0xFF231C10))
                }
            }
        }
    }
}

@Composable
internal fun FocusWeekRow(weekMs: Long, sessions: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Card).border(1.dp, Line, shape).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        WeekRing(weekMs, 34.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ff_this_week), style = MaterialTheme.typography.labelLarge, color = Ink)
            Text(stringResource(R.string.ff_week_line, Wins.short(weekMs), sessions), style = MaterialTheme.typography.labelSmall, color = Mut)
        }
        Text("›", color = Mut, fontSize = 18.sp)
    }
}

@Composable
internal fun WeekRing(weekMs: Long, diameter: androidx.compose.ui.unit.Dp) {
    val part = (weekMs.toFloat() / (10 * 3_600_000f)).coerceIn(0f, 1f)
    Box(Modifier.size(diameter).drawBehind {
        val w = diameter.toPx() * .12f; val r = size.minDimension / 2f - w / 2f
        drawCircle(Color(0xFF2A2620), r, style = Stroke(w))
        drawArc(G, -90f, 360f * part, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round))
    })
}

// ── sheets ──

@Composable
internal fun FocusChoice(art: Int, title: String, body: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(if (on) G.copy(alpha = .09f) else Card)
            .border(if (on) 1.4.dp else 1.dp, if (on) G.copy(alpha = .6f) else Line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(36.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (on) GHi else Ink)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Mut)
        }
        Box(Modifier.size(20.dp).clip(CircleShape).border(if (on) 6.dp else 1.5.dp, if (on) G else Color(0xFF5A5347), CircleShape))
    }
}

@Composable
internal fun FocusSheetTitle(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp), color = Ink,
    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp).semantics { heading() })

@Composable
internal fun FocusNote(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = Mut, modifier = Modifier.padding(start = 4.dp, top = 10.dp))

@Composable
internal fun ClosesSheet(closes: FocusPlan.Closes, listCount: Int, onPick: (FocusPlan.Closes) -> Unit, onDismiss: () -> Unit) = GlassSheet(onDismiss) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 20.dp)) {
        FocusSheetTitle(stringResource(R.string.ff_closes))
        FocusChoice(closesArt(FocusPlan.Closes.FEEDS), stringResource(R.string.ff_feeds), stringResource(R.string.ff_feeds_b), closes == FocusPlan.Closes.FEEDS) { onPick(FocusPlan.Closes.FEEDS) }
        FocusChoice(closesArt(FocusPlan.Closes.ALL), stringResource(R.string.ff_all), stringResource(R.string.ff_all_b), closes == FocusPlan.Closes.ALL) { onPick(FocusPlan.Closes.ALL) }
        FocusChoice(closesArt(FocusPlan.Closes.LIST), stringResource(R.string.ff_list),
            if (listCount > 0) stringResource(R.string.ff_chosen, listCount) else stringResource(R.string.ff_list_b), closes == FocusPlan.Closes.LIST) { onPick(FocusPlan.Closes.LIST) }
        FocusNote(stringResource(R.string.ff_adult_note))
    }
}

@Composable
internal fun LeaveSheet(strength: FocusPlan.Strength, onPick: (FocusPlan.Strength) -> Unit, onDismiss: () -> Unit) = GlassSheet(onDismiss) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 20.dp)) {
        FocusSheetTitle(stringResource(R.string.ff_leave))
        listOf(
            Triple(FocusPlan.Strength.GENTLE, R.string.ff_gentle, R.string.ff_gentle_b),
            Triple(FocusPlan.Strength.FIRM, R.string.ff_firm, R.string.ff_firm_b),
            Triple(FocusPlan.Strength.LOCKED, R.string.ff_locked, R.string.ff_locked_b)
        ).forEach { (s, t, b) -> FocusChoice(leaveArt(s), stringResource(t), stringResource(b), strength == s) { onPick(s) } }
        FocusNote(stringResource(R.string.ff_locked_note))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WhySheet(why: String, onPick: (String) -> Unit, onDismiss: () -> Unit) = GlassSheet(onDismiss) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FocusSheetTitle(stringResource(R.string.ff_why_title))
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("" to R.string.ff_none) + FocusWhys).forEach { (key, label) -> FocusChip(stringResource(label), why == key) { onPick(key) } }
        }
        FocusNote(stringResource(R.string.ff_why_note))
    }
}

@Composable
internal fun FocusChip(text: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) GHi else Mut,
        modifier = Modifier.clip(shape).background(if (on) G.copy(alpha = .09f) else Color.White.copy(alpha = .06f))
            .then(if (on) Modifier.border(1.2.dp, G.copy(alpha = .5f), shape) else Modifier)
            .heightIn(min = 44.dp).clickable(role = Role.RadioButton, onClick = onClick).semantics { selected = on }
            .wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 15.dp, vertical = 9.dp))
}

@Composable
internal fun DialSheet(minutes: Int, onUse: (Int) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf(FocusPlan.clampMinutes(minutes).toFloat()) }
    GlassSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FocusSheetTitle(stringResource(R.string.ff_exact))
            val m = value.toInt()
            Text("$m", style = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = 64.sp, fontWeight = FontWeight.Normal), color = Ink)
            Text(stringResource(R.string.fp_minutes), style = MaterialTheme.typography.bodySmall, color = Mut)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusChip("−5", false) { value = (value - 5f).coerceIn(5f, 240f) }
                Slider(value = value, onValueChange = { value = ((it / 5f).toInt() * 5f).coerceIn(5f, 240f) }, valueRange = 5f..240f, steps = 46,
                    modifier = Modifier.weight(1f).semantics { contentDescription = "$m min" },
                    colors = SliderDefaults.colors(thumbColor = GHi, activeTrackColor = G, inactiveTrackColor = Color.White.copy(alpha = .12f),
                        activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
                FocusChip("+5", false) { value = (value + 5f).coerceIn(5f, 240f) }
            }
            UnrotGoldButton(stringResource(R.string.ff_use_min, m), Modifier.fillMaxWidth().padding(top = 12.dp)) { onUse(m) }
        }
    }
}

/** My list: tick the apps this Focus closes. Our own list on Android; nothing leaves the phone. */
@Composable
internal fun ListSheet(chosen: Set<String>, onDone: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<app.hisn.android.ChosenApps.Entry>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { app.hisn.android.ChosenApps.list(context) }.getOrDefault(emptyList()) }
    }
    var picked by remember { mutableStateOf(chosen) }
    GlassSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
            FocusSheetTitle(stringResource(R.string.ff_list_title))
            val shape = RoundedCornerShape(16.dp)
            Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).clip(shape).border(1.dp, Line, shape).verticalScroll(rememberScrollState())) {
                (apps ?: emptyList()).sortedWith(compareByDescending<app.hisn.android.ChosenApps.Entry> { it.packageName in chosen }.thenBy { it.label.lowercase() })
                    .forEachIndexed { i, e ->
                        val on = e.packageName in picked
                        if (i > 0) FocusDivider()
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Checkbox) { picked = if (on) picked - e.packageName else picked + e.packageName }
                                .semantics { selected = on }.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppIcon(e.packageName, size = 28.dp)
                            Text(e.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f), maxLines = 1)
                            Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(if (on) G else Color.Transparent)
                                .border(1.5.dp, if (on) G else Color(0xFF5A5347), RoundedCornerShape(7.dp)))
                        }
                    }
            }
            UnrotGoldButton(stringResource(R.string.ff_list_done, picked.size), Modifier.fillMaxWidth().padding(top = 12.dp), enabled = picked.isNotEmpty()) { onDone(picked) }
        }
    }
}

@Composable
internal fun EmergencySheet(onStart: () -> Unit, onDismiss: () -> Unit) = GlassSheet(onDismiss) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FocusSheetTitle(stringResource(R.string.ff_emergency))
        Text(stringResource(R.string.ff_emerg_b), style = MaterialTheme.typography.bodyMedium, color = Mut, textAlign = TextAlign.Center)
        UnrotGoldButton(stringResource(R.string.ff_emerg_go), Modifier.fillMaxWidth().padding(top = 14.dp), onClick = onStart)
        UnrotTextLink(stringResource(R.string.ff_stay_locked), onDismiss)
    }
}

@Composable
internal fun UnrotTextLink(text: String, onClick: () -> Unit, color: Color = Mut) = Text(text, style = MaterialTheme.typography.labelLarge, color = color,
    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick)
        .wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 16.dp, vertical = 8.dp))

// ── run parts ──

@Composable
internal fun FocusBeads(count: Int, slots: Int) {
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(maxOf(slots, count)) { i -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (i < count) G else Color(0xFF2E2A23))) }
    }
}

@Composable
internal fun FocusPill(text: String) {
    val shape = RoundedCornerShape(99.dp)
    Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = GHi,
        modifier = Modifier.clip(shape).background(G.copy(alpha = .07f)).border(1.dp, G.copy(alpha = .35f), shape).padding(horizontal = 11.dp, vertical = 4.dp))
}

@Composable
internal fun StillHereCard(focusedMs: Long, onYes: () -> Unit, onEnd: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color(0xFF15120E)).border(1.dp, G.copy(alpha = .35f), shape).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.ff_still_t), style = MaterialTheme.typography.headlineSmall.storySerif(), color = Ink, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.ff_still_b, Wins.short(focusedMs)), style = MaterialTheme.typography.bodySmall, color = Mut, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp))
        UnrotGoldButton(stringResource(R.string.ff_still_yes), Modifier.fillMaxWidth().padding(top = 12.dp), onClick = onYes)
        UnrotTextLink(stringResource(R.string.ff_end_here), onEnd)
    }
}

// ── the Firm wait, and the emergency wait ──

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.FirmPage(emergency: Boolean, leftMs: Long, totalMs: Long, reason: Int, onReason: (Int) -> Unit, onStay: () -> Unit, onStop: () -> Unit) {
    Text(stringResource(if (emergency) R.string.ff_emergency else R.string.ff_firm), style = MaterialTheme.typography.labelLarge, color = G, modifier = Modifier.padding(top = 10.dp))
    Text(stringResource(if (emergency) R.string.ff_emerg_title else R.string.ff_firm_title), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 27.sp),
        color = Ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val part = if (totalMs > 0) leftMs.toFloat() / totalMs else 0f
        Box(Modifier.size(170.dp).drawBehind {
            val w = 8.dp.toPx(); val r = size.minDimension / 2f - w
            drawCircle(Color(0xFF2A2620), r, style = Stroke(w))
            drawArc(G, -90f, 360f * part, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round))
        }, contentAlignment = Alignment.Center) {
            Text(if (emergency) clockText(leftMs) else "${(leftMs + 999) / 1000}", style = MaterialTheme.typography.displayMedium.storySerif().copy(fontSize = if (emergency) 36.sp else 48.sp), color = Ink)
        }
        if (!emergency) {
            Text(stringResource(R.string.ff_why_now), style = MaterialTheme.typography.bodyMedium, color = Mut, modifier = Modifier.padding(top = 18.dp))
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.ff_r_done, R.string.ff_r_need, R.string.ff_r_pulled).forEachIndexed { i, t -> FocusChip(stringResource(t), reason == i) { onReason(i) } }
            }
        }
    }
    UnrotGoldButton(stringResource(R.string.ff_stay_instead), Modifier.fillMaxWidth(), onClick = onStay)
    UnrotTextLink(if (leftMs > 0) stringResource(R.string.ff_stop_in, if (emergency) clockText(leftMs) else "${(leftMs + 999) / 1000} s") else stringResource(R.string.ff_stop_now),
        { if (leftMs <= 0) onStop() }, color = if (leftMs > 0) Mut.copy(alpha = .6f) else G)
}

// ── the end card ──

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.FocusDonePage(
    entry: FocusPlan.Entry, auto: Boolean, weekMs: Long, canSave: Boolean, saveName: String,
    onNote: (String) -> Unit, onFelt: (Int) -> Unit, onSave: () -> Unit, onAgain: () -> Unit, onHome: () -> Unit
) {
    var note by remember { mutableStateOf(entry.note) }
    var felt by remember { mutableStateOf(-1) }
    val eyebrow = stringResource(when { auto -> R.string.ff_ended_self; entry.early -> R.string.fp_left_early; else -> R.string.fp_complete }) +
        (if (entry.intention.isNotEmpty()) " · " + whyLabel(entry.intention) else "")
    Text(eyebrow, style = MaterialTheme.typography.labelLarge, color = G, modifier = Modifier.padding(top = 6.dp))
    Text(stringResource(R.string.ff_given, Wins.short(entry.focusedMs)), style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 29.sp, fontWeight = FontWeight.Normal),
        color = Ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Image(painterResource(focusJar(entry.focusedMs)), contentDescription = null, modifier = Modifier.size(150.dp).jarFade())
            Box(contentAlignment = Alignment.Center) {
                WeekRing(weekMs, 74.dp)
                Text("${weekMs / 3_600_000L}h", style = MaterialTheme.typography.titleMedium.storySerif(), color = Ink)
            }
        }
        val shape = RoundedCornerShape(18.dp)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(Card).border(1.dp, Line, shape)) {
            val rounds = entry.kind == FocusPlan.Kind.ROUNDS
            listOf(
                "%d:%02d".format(entry.focusedMs / 3_600_000L, (entry.focusedMs / 60_000L) % 60) to R.string.ff_focused,
                "${entry.pulls}" to R.string.ff_pulls_held,
                "${if (rounds) minOf(4, FocusPlan.beads(entry.focusedMs)) else FocusPlan.beads(entry.focusedMs)}" to (if (rounds) R.string.ff_rounds_done else R.string.ff_beads)
            ).forEachIndexed { i, (v, l) ->
                if (i > 0) Box(Modifier.width(1.dp).height(52.dp).background(Line).align(Alignment.CenterVertically))
                Column(Modifier.weight(1f).padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(v, style = MaterialTheme.typography.titleLarge.storySerif(), color = Ink)
                    Text(stringResource(l), style = MaterialTheme.typography.labelSmall, color = Mut)
                }
            }
        }
        val fieldShape = RoundedCornerShape(14.dp)
        BasicTextField(
            value = note, onValueChange = { note = it.take(80).replace('\n', ' '); onNote(note) }, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp), cursorBrush = SolidColor(G),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(fieldShape).background(Card).border(1.dp, Line, fieldShape)
                .heightIn(min = 46.dp).semantics { contentDescription = "What got done" },
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    if (note.isEmpty()) Text(stringResource(R.string.ff_note), color = Mut.copy(alpha = .7f), fontSize = 15.sp)
                    inner()
                }
            }
        )
        Text(stringResource(R.string.fp_quieter), style = MaterialTheme.typography.bodySmall, color = Mut, modifier = Modifier.padding(top = 10.dp))
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            listOf(R.string.fp_yes, R.string.fp_little, R.string.fp_not_yet).forEachIndexed { i, t -> FocusChip(stringResource(t), felt == i) { felt = i; onFelt(i) } }
        }
    }
    if (canSave) UnrotGoldButton(stringResource(R.string.ff_save_as, saveName), Modifier.fillMaxWidth(), onClick = onSave)
    else UnrotGoldButton(stringResource(R.string.ff_again), Modifier.fillMaxWidth(), onClick = onAgain)
    UnrotTextLink(stringResource(R.string.fp_back_today), onHome)
}

// ── the week ──

@Composable
internal fun ColumnScope.FocusWeekPage(log: List<FocusPlan.Entry>, onBack: () -> Unit) {
    val today = java.time.LocalDate.now()
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val days = (0..6).map { monday.plusDays(it.toLong()).toString() }
    val bars = FocusPlan.week(log, days)
    val weekMs = bars.sum()
    val inWeek = log.filter { it.day in days }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).border(1.dp, Line, CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.ff_back), onClick = onBack),
            contentAlignment = Alignment.Center) { Text("‹", color = Mut, fontSize = 22.sp) }
        Text(stringResource(R.string.ff_this_week), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp), color = Ink,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
        Spacer(Modifier.size(44.dp))
    }
    Text(stringResource(R.string.ff_week_line, Wins.short(weekMs), inWeek.size), style = MaterialTheme.typography.bodySmall, color = Mut, modifier = Modifier.padding(top = 4.dp))
    val max = maxOf(bars.maxOrNull() ?: 0L, 3_600_000L)
    Row(Modifier.fillMaxWidth().height(120.dp).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        bars.forEachIndexed { i, ms ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val isToday = days[i] == today.toString()
                Box(Modifier.fillMaxWidth().height((8 + 80 * ms / max).toInt().dp).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                    .background(if (ms > 0) Brush.verticalGradient(listOf(G, GLo)) else SolidColor(Color(0xFF2E2A23)))
                    .then(if (isToday) Modifier.border(1.dp, GHi.copy(alpha = .7f), RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp)) else Modifier))
                Text(monday.plusDays(i.toLong()).dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall, color = Mut, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    Column(Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp).verticalScroll(rememberScrollState())) {
        if (inWeek.isEmpty()) Text(stringResource(R.string.ff_week_none), style = MaterialTheme.typography.bodyMedium, color = Mut, modifier = Modifier.padding(top = 10.dp))
        inWeek.asReversed().forEach { e ->
            FocusDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(whyArt(e.intention)), contentDescription = null, modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f)) {
                    Text(whyLabel(e.intention), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Ink)
                    if (e.note.isNotEmpty()) Text("“${e.note}”", style = MaterialTheme.typography.labelSmall, color = Mut, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Wins.short(e.focusedMs), style = MaterialTheme.typography.labelMedium, color = Ink)
                    Text(lengthName(e.kind, e.minutes) + " · " + leaveName(e.strength), style = MaterialTheme.typography.labelSmall, color = Mut)
                }
            }
        }
    }
    val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(Card).border(1.dp, Line, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        WeekRing(weekMs, 44.dp)
        Column {
            Text(Wins.short(weekMs) + " " + stringResource(R.string.ff_week_goal), style = MaterialTheme.typography.labelLarge, color = Ink)
        }
    }
}
