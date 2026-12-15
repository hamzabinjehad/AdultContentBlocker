package app.hisn.android.nativeshell

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import kotlin.math.roundToInt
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
internal fun FocusStones(kind: FocusPlan.Kind, minutes: Int, rounds: Boolean, onPick: (FocusPlan.Kind, Int) -> Unit, onExact: (Int) -> Unit, keyed: (Int) -> Boolean = { false }) {
    val exact = stringResource(R.string.ff_exact)
    val lit = Brush.verticalGradient(listOf(GHi, G, Color(0xFFD8AB5D)))
    val idle = Brush.verticalGradient(listOf(Color(0xFF2D302D), Color(0xFF1E211F)))
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(25, 50, 90, 0).forEach { m ->
            val open = m == 0
            val on = !rounds && if (open) kind == FocusPlan.Kind.OPEN else kind == FocusPlan.Kind.MINUTES && minutes == m
            val shape = RoundedCornerShape(18.dp)
            val label = if (open) stringResource(R.string.ff_open_desc) else stringResource(R.string.focus_minutes, m)
            PlusKeyCorner(keyed(m), Modifier.weight(1f)) {
            Column(
                Modifier.fillMaxWidth().clip(shape)
                    .background(if (on) lit else idle)
                    .border(1.dp, if (on) GHi else Line, shape)
                    .combinedClickable(role = Role.RadioButton, onClickLabel = label, onLongClickLabel = exact,
                        onClick = { onPick(if (open) FocusPlan.Kind.OPEN else FocusPlan.Kind.MINUTES, if (open) minutes else m) },
                        onLongClick = { onExact(if (open) minutes else m) })
                    .semantics { selected = on; contentDescription = label }
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(if (open) "∞" else "$m", style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 25.sp, fontWeight = FontWeight.Normal),
                    color = if (on) Color(0xFF231C10) else Ink)
                Text(stringResource(if (open) R.string.ff_open else R.string.ff_min), style = MaterialTheme.typography.labelSmall,
                    color = if (on) Color(0xFF392A10) else Mut)
            }
            }
        }
    }
}

@Composable
internal fun FocusOptionRow(art: Int, label: String, value: String, onClick: () -> Unit, tiles: List<String> = emptyList()) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(painterResource(art), contentDescription = null, modifier = Modifier.size(32.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Mut)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Ink)
        }
        if (tiles.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy((-7).dp)) {
            tiles.take(3).forEach { AppIcon(it, size = 22.dp) }
        }
        Chevron()
    }
}

@Composable
internal fun FocusOptions(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFF252826), Color(0xFF191C1B))))
        .border(1.dp, Line, shape), content = content)
}

@Composable
internal fun FocusDivider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Line))

@Composable
internal fun FocusSwitchRow(label: String, on: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
            .toggleable(value = on, role = Role.Switch) { onToggle() }.padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.width(36.dp).height(22.dp).clip(CircleShape).background(if (on) G else Color(0xFF2E2A23)), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.padding(3.dp).size(16.dp).clip(CircleShape).background(if (on) Color(0xFF231C10) else Color(0xFF8A8274)))
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = Mut)
    }
}

@Composable
internal fun PresetNameDialog(initial: String, presets: List<FocusPlan.Preset>, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(initial) }
    val name = FocusPlan.clean(draft)
    val duplicate = presets.any { it.name.equals(name, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ff_save_preset)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = FocusPlan.limitField(it) },
                singleLine = true,
                label = { Text(stringResource(R.string.ff_preset_name)) },
                isError = duplicate,
                supportingText = { if (duplicate) Text(stringResource(R.string.ff_preset_duplicate)) }
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && !duplicate, onClick = { onSave(name) }) {
                Text(stringResource(R.string.ff_save_preset))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.notes_cancel)) } }
    )
}

/** Saved Focus as one-tap starts, and the week's total. */
@Composable
internal fun FocusPresetsRow(presets: List<FocusPlan.Preset>, onStart: (FocusPlan.Preset) -> Unit, onRemove: (String) -> Unit) {
    if (presets.isEmpty()) return
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    deleting?.let { name ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.ff_remove_preset, name)) },
            confirmButton = {
                TextButton(onClick = { deleting = null; onRemove(name) }) { Text(stringResource(R.string.notes_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.notes_cancel)) } }
        )
    }
    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(presets.asReversed()) { _, p ->
            val shape = RoundedCornerShape(16.dp)
            val displayName = if (p.intention == null) whyLabel(p.name) else p.name
            val label = stringResource(R.string.ff_start_preset, displayName)
            val removeLabel = stringResource(R.string.ff_remove_action, displayName)
            Row(
                Modifier.clip(shape).background(Card).border(1.dp, Line, shape),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = label) { onStart(p) }
                        .semantics { contentDescription = label }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(painterResource(whyArt(p.intention ?: p.name)), contentDescription = null, modifier = Modifier.size(28.dp))
                    Column {
                        Text(displayName, style = MaterialTheme.typography.labelLarge, color = Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 190.dp))
                        Text(lengthName(p.kind, p.minutes) + " · " + leaveName(p.strength), style = MaterialTheme.typography.labelSmall, color = Mut)
                    }
                    Box(Modifier.size(26.dp).clip(CircleShape).background(G), contentAlignment = Alignment.Center) {
                        Text("▶", fontSize = 10.sp, color = Color(0xFF231C10))
                    }
                }
                androidx.compose.material3.IconButton(
                    onClick = { deleting = p.name },
                    modifier = Modifier.semantics { contentDescription = removeLabel }
                ) { Text("×", color = Mut, fontSize = 22.sp) }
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
            Text(stringResource(R.string.ff_week_line, Wins.short(weekMs), pluralStringResource(R.plurals.ff_sessions, sessions, sessions)), style = MaterialTheme.typography.labelSmall, color = Mut)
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
    var value by rememberSaveable(minutes) { mutableStateOf(FocusPlan.clampMinutes(minutes).toFloat()) }
    GlassSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FocusSheetTitle(stringResource(R.string.ff_exact))
            val m = value.toInt()
            Text("$m", style = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = 64.sp, fontWeight = FontWeight.Normal), color = Ink)
            Text(stringResource(R.string.fp_minutes), style = MaterialTheme.typography.bodySmall, color = Mut)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.TextButton(
                    enabled = m > FocusPlan.MIN_MINUTES,
                    onClick = { value = (value - 5f).coerceIn(5f, 240f) }
                ) { Text("−5", color = if (m > FocusPlan.MIN_MINUTES) GHi else Mut) }
                val contextLabel = stringResource(R.string.focus_minutes, m)
                Slider(value = value, onValueChange = { value = ((it / 5f).roundToInt() * 5f).coerceIn(5f, 240f) }, valueRange = 5f..240f, steps = 46,
                    modifier = Modifier.weight(1f).semantics { contentDescription = contextLabel },
                    colors = SliderDefaults.colors(thumbColor = GHi, activeTrackColor = G, inactiveTrackColor = Color.White.copy(alpha = .12f),
                        activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
                androidx.compose.material3.TextButton(
                    enabled = m < FocusPlan.MAX_MINUTES,
                    onClick = { value = (value + 5f).coerceIn(5f, 240f) }
                ) { Text("+5", color = if (m < FocusPlan.MAX_MINUTES) GHi else Mut) }
            }
            UnrotGoldButton(stringResource(R.string.ff_use_min, m), Modifier.fillMaxWidth().padding(top = 12.dp)) { onUse(m) }
        }
    }
}

/** My list: tick the apps this Focus closes. Our own list on Android; nothing leaves the phone. */
@Composable
internal fun ListSheet(chosen: Set<String>, onDone: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<app.hisn.android.ChosenApps.Entry>?>(null, chosen) {
        value = withContext(Dispatchers.IO) {
            runCatching { app.hisn.android.ChosenApps.list(context) }.getOrDefault(emptyList())
                .distinctBy { it.packageName }
                .sortedWith(compareByDescending<app.hisn.android.ChosenApps.Entry> { it.packageName in chosen }
                    .thenBy { it.label.lowercase() })
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf(ArrayList(chosen)) }
    val matches = remember(apps, query) {
        val term = query.trim()
        apps.orEmpty().filter { it.label.contains(term, true) || it.packageName.contains(term, true) }
    }
    GlassSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
            FocusSheetTitle(stringResource(R.string.ff_list_title))
            androidx.compose.material3.OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                placeholder = { Text(stringResource(R.string.apps_search), color = Mut) },
                shape = RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = GHi,
                    focusedBorderColor = G, unfocusedBorderColor = Line),
                trailingIcon = {
                    if (query.isNotEmpty()) androidx.compose.material3.IconButton(onClick = { query = "" }) {
                        val clear = stringResource(R.string.apps_clear)
                        Text("×", color = Ink, fontSize = 22.sp, modifier = Modifier.semantics { contentDescription = clear })
                    }
                }
            )
            val shape = RoundedCornerShape(16.dp)
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            androidx.compose.runtime.LaunchedEffect(query) { listState.scrollToItem(0) }
            androidx.compose.foundation.lazy.LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 360.dp)
                    .clip(shape).border(1.dp, Line, shape)
            ) {
                if (matches.isEmpty()) item {
                    Text(stringResource(if (apps == null) R.string.loading_label else R.string.app_search_empty),
                        color = Mut, modifier = Modifier.padding(16.dp))
                }
                itemsIndexed(matches, key = { _, app -> app.packageName }) { index, app ->
                    val on = app.packageName in picked
                    if (index > 0) FocusDivider()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .toggleable(value = on, role = Role.Checkbox) { checked ->
                                picked = ArrayList(picked).apply {
                                    if (checked) add(app.packageName) else remove(app.packageName)
                                }
                            }.background(if (on) G.copy(alpha = .08f) else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppIcon(app.packageName, size = 28.dp)
                        Text(app.label, style = MaterialTheme.typography.bodyMedium, color = Ink, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null,
                            colors = androidx.compose.material3.CheckboxDefaults.colors(
                                checkedColor = G, uncheckedColor = Mut, checkmarkColor = Color(0xFF231C10)))
                    }
                }
            }
            UnrotGoldButton(stringResource(R.string.ff_list_done, picked.size), Modifier.fillMaxWidth().padding(top = 12.dp), enabled = picked.isNotEmpty()) { onDone(picked.toSet()) }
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
    entry: FocusPlan.Entry, auto: Boolean, weekMs: Long, canSave: Boolean,
    onNote: (String) -> Unit, onFelt: (Int) -> Unit, onSave: () -> Unit, onAgain: () -> Unit, onHome: () -> Unit
) {
    var note by rememberSaveable(entry) { mutableStateOf(entry.note) }
    var felt by rememberSaveable(entry) { mutableStateOf(-1) }
    var lastSaved by rememberSaveable(entry) { mutableStateOf(entry.note) }
    val noteLabel = stringResource(R.string.ff_note)
    val keep = {
        if (note != lastSaved && entry.focusedMs >= FocusPlan.MINUTE) {
            onNote(note)
            lastSaved = note
        }
    }
    // Flush edits on dismissal too, including a cleared note and the Android back gesture.
    androidx.compose.runtime.LaunchedEffect(note) {
        if (note != lastSaved) { kotlinx.coroutines.delay(700); keep() }
    }
    androidx.compose.runtime.DisposableEffect(entry) { onDispose { keep() } }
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
                Text(if (weekMs < 3_600_000L) "${weekMs / 60_000L}${lang("m", " min")}" else "${weekMs / 3_600_000L}${lang("h", " h")}", style = MaterialTheme.typography.titleMedium.storySerif(), color = Ink)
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
        // Under a minute is not kept in the week, so there is nothing to write a note on.
        if (entry.focusedMs >= 60_000L) BasicTextField(
            value = note, onValueChange = { note = FocusPlan.limitField(it).replace('\n', ' ') }, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp), cursorBrush = SolidColor(G),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(fieldShape).background(Card).border(1.dp, Line, fieldShape)
                .heightIn(min = 46.dp).semantics { contentDescription = noteLabel },
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    if (note.isEmpty()) Text(noteLabel, color = Mut.copy(alpha = .7f), fontSize = 15.sp)
                    inner()
                }
            }
        )
        Text(stringResource(R.string.fp_quieter), style = MaterialTheme.typography.bodySmall, color = Mut, modifier = Modifier.padding(top = 10.dp))
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            listOf(R.string.fp_yes, R.string.fp_little, R.string.fp_not_yet).forEachIndexed { i, t -> FocusChip(stringResource(t), felt == i) { felt = i; onFelt(i) } }
        }
    }
    if (canSave) UnrotGoldButton(stringResource(R.string.ff_save_preset), Modifier.fillMaxWidth()) { keep(); onSave() }
    else UnrotGoldButton(stringResource(R.string.ff_again), Modifier.fillMaxWidth()) { keep(); onAgain() }
    UnrotTextLink(stringResource(R.string.fp_back_today), { keep(); onHome() })
}

// ── the week ──

/**
 * The week of Focus (design/unlure-rules-2026-12-08): the 10-hour ring large with what is left and
 * the pace that gets there, three numbers, the days as bars with that pace as a dashed line, the
 * sessions, and one gold way back to start another.
 */
@Composable
internal fun ColumnScope.FocusWeekPage(log: List<FocusPlan.Entry>, onBack: () -> Unit) {
    val today = java.time.LocalDate.now()
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val days = (0..6).map { monday.plusDays(it.toLong()).toString() }
    val bars = FocusPlan.week(log, days)
    val weekMs = bars.sum()
    val inWeek = log.filter { it.day in days }
    val goalMs = 10 * 3_600_000L
    val leftMs = (goalMs - weekMs).coerceAtLeast(0L)
    val paceMs = leftMs / (8 - today.dayOfWeek.value)
    // Days in a row with any focus, counted back from today (or from yesterday while today is still empty).
    val focused = remember(log) { log.filter { it.focusedMs > 0L }.map { it.day }.toSet() }
    val row = remember(focused, today) {
        var d = if (today.toString() in focused) today else today.minusDays(1); var n = 0
        while (d.toString() in focused) { n++; d = d.minusDays(1) }
        n
    }
    val longest = inWeek.maxOfOrNull { it.focusedMs } ?: 0L
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).border(1.dp, Line, CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.ff_back), onClick = onBack),
            contentAlignment = Alignment.Center) { Text("‹", color = Mut, fontSize = 22.sp) }
        Text(stringResource(R.string.ff_this_week), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp), color = Ink,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f).semantics { heading() })
        Spacer(Modifier.size(44.dp))
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        val part = grow((weekMs.toFloat() / goalMs).coerceIn(0f, 1f), 150)
        Box(Modifier.padding(top = 10.dp).size(172.dp).drawBehind {
            val w = 14.dp.toPx(); val r = size.minDimension / 2f - w / 2f - 6.dp.toPx()
            val tl = Offset(center.x - r, center.y - r); val box = Size(r * 2, r * 2)
            drawCircle(Color(0xFF2A2620), r, style = Stroke(w))
            if (part > 0f) {
                // a soft light under the gold, then the gold itself
                drawArc(G.copy(alpha = .10f), -90f, 360f * part, false, tl, box, style = Stroke(w + 8.dp.toPx(), cap = StrokeCap.Round))
                drawArc(Brush.linearGradient(listOf(GHi, GLo)), -90f, 360f * part, false, tl, box, style = Stroke(w, cap = StrokeCap.Round))
            }
        }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Wins.short(weekMs), style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.Normal), color = Ink)
                Text(stringResource(R.string.ff_week_goal), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = Mut)
            }
        }
        Text(if (leftMs > 0L) stringResource(R.string.fw_to_go, Wins.short(leftMs), Wins.short(paceMs)) else stringResource(R.string.fw_reached),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFFF2DBA8),
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WeekStat(inWeek.size.toString(), pluralStringResource(R.plurals.fw_sessions, inWeek.size))
            WeekStat(row.toString(), pluralStringResource(R.plurals.fw_row, row))
            WeekStat(Wins.short(longest), stringResource(R.string.fw_longest))
        }
        // The days: bars to scale, today marked in gold, and the pace still needed as a dashed line.
        val card = RoundedCornerShape(24.dp)
        val top = maxOf(bars.maxOrNull() ?: 0L, 3_600_000L, paceMs).toFloat()
        val barMax = 88
        Box(Modifier.padding(top = 10.dp).fillMaxWidth().clip(card).background(Card).border(1.dp, Line, card).padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (leftMs > 0L) {
                val lineUp = (8 + (barMax - 8) * paceMs / top).dp + 34.dp
                Box(Modifier.align(Alignment.BottomStart).padding(bottom = lineUp).fillMaxWidth().height(1.5.dp).drawBehind {
                    drawLine(G.copy(alpha = .45f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = size.height,
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                })
                Text(stringResource(R.string.fw_pace), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = Mut,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = lineUp + 3.dp))
            }
            Row(Modifier.fillMaxWidth().height((barMax + 60).dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                bars.forEachIndexed { i, ms ->
                    val isToday = days[i] == today.toString()
                    val h = (8 + (barMax - 8) * grow(ms / top, 200 + i * 60)).dp
                    val shape = RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        // The time sits inside a tall bar, so it never crosses the pace line; a short bar carries it above.
                        val inside = ms > 0L && ms / top >= .34f
                        val time = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        if (ms > 0L && !inside) Text(Wins.short(ms), style = time, color = Ink, maxLines = 1, softWrap = false, modifier = Modifier.padding(bottom = 4.dp))
                        Box(Modifier.fillMaxWidth().height(h).clip(shape)
                            .background(if (ms > 0) Brush.verticalGradient(listOf(Color(0xFFF2DBA8), GLo)) else SolidColor(Color(0xFF2E2A23))),
                            contentAlignment = Alignment.TopCenter) {
                            if (inside) Text(Wins.short(ms), style = time, color = Color(0xFF1C1404), maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 6.dp))
                        }
                        Box(Modifier.padding(top = 6.dp).size(24.dp).clip(CircleShape).then(if (isToday) Modifier.background(G) else Modifier), contentAlignment = Alignment.Center) {
                            Text(monday.plusDays(i.toLong()).dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = if (isToday) Color(0xFF1C1404) else Mut)
                        }
                    }
                }
            }
        }
        if (inWeek.isEmpty()) Text(stringResource(R.string.ff_week_none), style = MaterialTheme.typography.bodyMedium, color = Mut, modifier = Modifier.padding(top = 16.dp))
        else {
            RuleLabel(stringResource(R.string.fw_list))
            Column(Modifier.fillMaxWidth().clip(card).background(Card).border(1.dp, Line, card).padding(horizontal = 14.dp, vertical = 2.dp)) {
                inWeek.asReversed().forEachIndexed { i, e ->
                    if (i > 0) FocusDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(painterResource(whyArt(e.intention)), contentDescription = null, modifier = Modifier.size(40.dp))
                        Column(Modifier.weight(1f)) {
                            Text(whyLabel(e.intention), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Ink)
                            val day = runCatching { java.time.LocalDate.parse(e.day).dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()) }.getOrDefault("")
                            Text(if (e.note.isNotEmpty()) "$day · “${e.note}”" else day, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp), color = Mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Wins.short(e.focusedMs), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp), color = Ink)
                            Text(lengthName(e.kind, e.minutes) + " · " + leaveName(e.strength), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp), color = Mut)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    UnrotGoldButton(stringResource(R.string.ur_focus_now), Modifier.fillMaxWidth().padding(top = 8.dp), icon = R.drawable.unrot_3d_target, onClick = onBack)
}

@Composable
private fun RowScope.WeekStat(number: String, label: String) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.weight(1f).clip(shape).background(Card).border(1.dp, Line, shape).padding(horizontal = 12.dp, vertical = 11.dp)) {
        Text(number, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 23.sp, lineHeight = 26.sp), color = Color(0xFFF2DBA8), maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp), color = Mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
