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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.GlassMoments
import app.hisn.android.R
import app.hisn.core.TreeRuns
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The tree concept's version-1 pages (design/unrot-concept-2026-11-28): gold rings kept from the
 * shield, a tree's own page with the notes written under it, the seed box that opens with time
 * given back, the evening question and the first leaf. Unrot only. Every number comes from
 * something the phone keeps (UnrotRings, UnrotSeeds, UnrotEvening in UnrotTrees.kt, Notes, Wins).
 */

private val PGold = Color(0xFFE7C684)
private val PGoldHi = Color(0xFFF8E8C0)
private val PInk = Color(0xFFF5F1E9)
private val PMuted = Color(0xFFA9A399)

/**
 * Keeps today's gold ring honest: each time the screen comes back (and when a pane changes while
 * it is shown) the three counted panes are written down. A short wait lets the shield state settle
 * after a resume, so a pane still loading is not taken for an open one.
 */
@Composable
internal fun RecordRings(closed: Boolean) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(closed)
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { resumes++; onPauseOrDispose { } }
    LaunchedEffect(resumes, closed) {
        if (resumes == 0) return@LaunchedEffect
        kotlinx.coroutines.delay(2_000)
        UnrotRings.record(context, latest)
    }
}

/** "3 h", "2 h 10", "45 m": time given back, short. */
internal fun givenShort(minutes: Long): String {
    val m = minutes.coerceAtLeast(0L)
    return if (m >= 60 && m % 60 == 0L) "${m / 60} ${lang("h", "Std.")}" else Wins.short(m * 60_000L)
}

// ───────────────────────── A tree's page ─────────────────────────

/** One day's tree as its page and the forest show it: a finished day, or today under the glass. */
internal class TreeView(
    /** Its day (epoch day, the person's own day). */
    val day: Long,
    val kind: String,
    val art: Int,
    val dry: Boolean,
    /** A crack was sealed with gold that day. */
    val sealed: Boolean,
    /** The 30th (60th, ...) clean day in a row. */
    val great: Boolean,
    /** Today, still under the glass. */
    val today: Boolean,
    /** Its stage: a finished day's tree is full. */
    val stage: Int = TreeRuns.LAST_STAGE
)

internal fun treeViewOf(tree: TreeRuns.Tree, @Suppress("UNUSED_PARAMETER") todayStage: Int = TreeRuns.LAST_STAGE): TreeView = TreeView(
    tree.day, tree.kind, if (tree.dry) R.drawable.unrot_tree_dry else treeKindArt(tree.kind),
    tree.dry, tree.sealed && !tree.dry, tree.great, today = false
)

internal fun currentTreeView(forest: TreeRuns.Forest, stage: Int): TreeView = TreeView(
    forest.today, forest.todayKind, treeStageArt(stage, forest.todayKind, forest.todayDry),
    forest.todayDry, forest.todaySealed && !forest.todayDry, false, today = true, stage = stage
)

/**
 * A day's page, from the forest: its tree, its date, whether it was clean or dry, sealed with gold
 * or a great tree, the gold ring when the shield stayed closed all day, and the notes written that
 * day. Notes stay in the notebook; this only reads them. [onSeedBox] is offered while today's tree
 * is still a seed and may change its kind.
 */
@Composable
internal fun UnrotTreeSheet(tree: TreeView, onSeedBox: (() -> Unit)?, onDismiss: () -> Unit, onNote: (() -> Unit)? = null) {
    val context = LocalContext.current
    val locale = appLocale()
    val dates = remember(locale) { DateTimeFormatter.ofPattern(datePattern("EEEE, d MMMM"), locale) }
    val notes = remember(tree.day) { Notes.day(context, LocalDate.ofEpochDay(tree.day)).sortedByDescending { it.at } }
    val ring = remember(tree.day, UnrotRings.version.intValue) { UnrotRings.on(context, tree.day) }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 22.dp).padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The day's tree, large and whole, on a soft floor light (28 Nov "a day in the forest").
            Box(Modifier.drawBehind {
                val c = Offset(size.width / 2f, size.height * .9f)
                drawOval(Brush.radialGradient(listOf(PGold.copy(alpha = .22f), Color.Transparent), c, size.width * .42f),
                    topLeft = Offset(c.x - size.width * .42f, c.y - size.width * .1f), size = androidx.compose.ui.geometry.Size(size.width * .84f, size.width * .2f))
            }) {
                Image(painterResource(tree.art), contentDescription = null, modifier = Modifier.size(if (tree.great) 196.dp else 180.dp))
            }
            Text(LocalDate.ofEpochDay(tree.day).format(dates), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 27.sp, lineHeight = 32.sp),
                color = PInk, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp).semantics { heading() })
            Text(treePlaqueWords(tree.stage, tree.kind, tree.dry), style = MaterialTheme.typography.bodyMedium, color = PMuted,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            // What the day was, in a few chips: no score, no shame.
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayChip(stringResource(when {
                    tree.dry -> R.string.tr_tp_dry
                    tree.today -> R.string.tr_tp_growing
                    else -> R.string.tr_tp_clean
                }), lit = !tree.dry)
                if (tree.sealed) DayChip(stringResource(R.string.tr_tp_sealed), lit = true, ring = true)
                if (tree.great) DayChip(stringResource(R.string.tr_tp_great), lit = true)
            }
            if (ring) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoldRingMark(Modifier.size(18.dp))
                Text(stringResource(R.string.tr_tp_ring), style = MaterialTheme.typography.bodyMedium, color = PInk)
            }
            if (onSeedBox != null) UnrotStoneButton(stringResource(R.string.tr_tp_choose_seed), Modifier.padding(top = 16.dp)) { onDismiss(); onSeedBox() }

            // The day's notes: each on a lit card with the small brass notebook, in the serif.
            if (notes.isEmpty()) Text(stringResource(R.string.tr_tp_no_notes), style = MaterialTheme.typography.bodyMedium,
                color = PMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 20.dp))
            notes.forEachIndexed { i, note ->
                Column(Modifier.fillMaxWidth().padding(top = if (i == 0) 18.dp else 8.dp).s3Lit(20.dp).padding(horizontal = 16.dp, vertical = 13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        S3Obj(R.drawable.unlure_obj_notebook, 30.dp)
                        Text(stringResource(R.string.tr_tp_notes), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
                            color = PInk, modifier = Modifier.weight(1f).semantics { heading() })
                        Text(java.time.Instant.ofEpochMilli(note.at).atZone(ZoneId.systemDefault()).toLocalTime().let { clockWords(context, it.hour * 60 + it.minute) },
                            style = MaterialTheme.typography.labelMedium, color = PMuted)
                    }
                    Text(note.text, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 16.5.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal),
                        color = PInk, modifier = Modifier.padding(top = 8.dp))
                }
            }
            if (onNote != null && tree.today) UnrotStoneButton(stringResource(if (notes.isEmpty()) R.string.bp_day_write else R.string.bp_day_add),
                Modifier.padding(top = 12.dp)) { onDismiss(); onNote() }
        }
    }
}

@Composable
private fun DayChip(text: String, lit: Boolean, ring: Boolean = false) {
    Row(
        Modifier.background(Color.White.copy(alpha = .07f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (ring) GoldRingMark(Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = if (lit) PGoldHi else PMuted, maxLines = 1)
    }
}

/**
 * Help now's "Read a note from a good day": the newest note written on a clean day, folded until
 * the person opens it. Nothing shows when no such note exists.
 */
@Composable
internal fun GoodDayNote(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = appLocale()
    val found = remember {
        runCatching {
            val dry = GlassMoments.brokenDays(context).toHashSet()
            Notes.days(context).asSequence().filter { it !in dry }
                .mapNotNull { d -> Notes.day(context, LocalDate.ofEpochDay(d)).maxByOrNull { it.at }?.let { d to it } }
                .firstOrNull()
        }.getOrNull()
    } ?: return
    var open by remember { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(found.first).format(DateTimeFormatter.ofPattern(datePattern("d MMM"), locale))
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = .06f))
            .clickable(role = Role.Button) { open = !open }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.unrot_3d_notebook), contentDescription = null, modifier = Modifier.size(30.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tr_good_note), style = MaterialTheme.typography.titleSmall, color = PInk)
                if (!open) Text("$date · \u201C${found.second.text}\u201D", style = MaterialTheme.typography.bodySmall, color = PMuted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (open) {
            Text(date, style = MaterialTheme.typography.labelMedium, color = PGold, modifier = Modifier.padding(top = 10.dp))
            Text(found.second.text, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp), color = PInk, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** A small gold ring: the mark of a day the shield stayed closed. Grey while there is none. */
@Composable
internal fun GoldRingMark(modifier: Modifier, lit: Boolean = true) {
    Box(modifier.drawBehind {
        val w = 2.4.dp.toPx(); val r = size.minDimension / 2f - w
        val c = Offset(size.width / 2f, size.height / 2f)
        if (lit) {
            drawCircle(PGold.copy(alpha = .25f), r + w, c, style = Stroke(w * 2f))
            drawCircle(Brush.sweepGradient(listOf(Color(0xFFA57F3E), PGoldHi, PGold, Color(0xFFA57F3E)), c), r, c, style = Stroke(w))
        } else drawCircle(Color.White.copy(alpha = .22f), r, c, style = Stroke(w))
    })
}

// ───────────────────────── Seed box ─────────────────────────

/**
 * The seed box: six kinds, three free and three that open with time given back. The top shows
 * the next seed's progress; an open kind can be saved for the next tree, or given to the tree
 * under the glass while it is still a seed.
 */
@Composable
internal fun TreeSeedBoxBody(state: HisnState, onBack: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val wins by produceState<WinsSummary?>(null, state.personal.day) {
        value = if (Wins.disabled) null else withContext(Dispatchers.IO) { runCatching { Wins.read(context, state) }.getOrNull() }
    }
    // Until Wins is read, the total Today last saw (the same number, kept for the widget).
    val given = ((wins?.givenBackMs ?: GlassMoments.lastGiven(context)) / 60_000L).coerceAtLeast(0L)
    val seedsVersion = UnrotSeeds.version.intValue
    val forest = remember(seedsVersion, GlassUi.version.intValue, state.personal.day) { UnrotTrees.read(context, state.personal.day) }
    // "Your seed": the kind every new day takes (a willow still follows a dry day).
    val next = remember(seedsVersion) { UnrotSeeds.mine(context) }
    val currentKind = forest.todayKind
    val canNow = remember(forest) { UnrotSeeds.canChangeToday(context, forest) }
    val nextClosed = TreeRuns.nextSeed(given)
    var picked by remember { mutableStateOf<String?>(null) }
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val all = remember { TreeRuns.seedKinds().toList() }

    UnrotPage(back = stringResource(R.string.tab_forest), title = stringResource(R.string.sb_title),
        sub = stringResource(R.string.tr_sb_sub), onBack = onBack) {
        item(key = "next") {
            val shape = RoundedCornerShape(22.dp)
            Column(Modifier.fillMaxWidth().padding(top = 12.dp).unrotFrame(shape).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (nextClosed == null) {
                    Text(stringResource(R.string.tr_sb_all_open), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                } else {
                    val need = TreeRuns.seedMinutes(nextClosed)
                    Text(stringResource(R.string.tr_sb_next, stringResource(treeKindName(nextClosed))),
                        style = MaterialTheme.typography.labelLarge, color = PGold)
                    Text(stringResource(R.string.tr_sb_progress, givenShort(given), givenShort(need)),
                        style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp), modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                    val part = if (need > 0) (given.toFloat() / need).coerceIn(0f, 1f) else 1f
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = .10f))) {
                        if (part > 0f) Box(Modifier.fillMaxWidth(part).height(4.dp).clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFFA57F3E), PGoldHi))))
                    }
                }
                Text(
                    if (forest.todayDry) stringResource(R.string.tr_tomorrow_willow)
                    else if (next != null) stringResource(R.string.tr_sb_chosen, stringResource(treeKindName(next)))
                    else stringResource(R.string.tr_sb_chosen_none),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
        // One seed a row, as the 28 Nov seed box: the tree large and whole beside its name and one line.
        all.forEachIndexed { i, kind ->
            item(key = "seed-$kind") {
                val open = TreeRuns.seedOpen(kind, given)
                val chosen = kind == next
                val shape = RoundedCornerShape(22.dp)
                val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp).riseIn(i).touchLift(interaction, .98f)
                        .then(if (chosen) Modifier.border(1.4.dp, PGold.copy(alpha = .75f), shape) else Modifier.unrotFrame(shape))
                        .clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current,
                            role = Role.Button) { haptics.tap(); picked = kind }
                        .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(painterResource(treeKindArt(kind)), contentDescription = null, colorFilter = if (open) null else grey,
                        modifier = Modifier.size(78.dp).alpha(if (open) 1f else .45f))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(treeKindName(kind)), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp),
                            color = if (open) PInk else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            seedStateWords(kind, given) + if (chosen) " · " + stringResource(R.string.tr_sb_next_tag) else "",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = if ((!open && kind == nextClosed) || chosen) PGold else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                        )
                    }
                }
            }
        }
        if (canNow) item(key = "now") {
            Text(stringResource(R.string.tr_sb_now_hint, stringResource(treeKindName(currentKind))),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 14.dp))
        }
    }

    picked?.let { kind ->
        val open = TreeRuns.seedOpen(kind, given)
        GlassSheet(onDismiss = { picked = null }) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(treeKindArt(kind)), contentDescription = null, colorFilter = if (open) null else grey,
                    modifier = Modifier.size(180.dp).alpha(if (open) 1f else .5f))
                Text(stringResource(treeKindName(kind)), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 27.sp), color = PInk,
                    modifier = Modifier.semantics { heading() })
                Text(
                    when {
                        !open -> stringResource(R.string.tr_sb_closed_body, givenShort(TreeRuns.seedMinutes(kind)), givenShort(given))
                        kind == next -> stringResource(R.string.tr_sb_is_next)
                        else -> stringResource(R.string.tr_sb_open_body)
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp), color = PMuted,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                )
                if (open && kind != next) UnrotGoldButton(stringResource(R.string.tr_sb_pick_next)) {
                    haptics.confirm(); UnrotSeeds.setMine(context, kind); picked = null
                }
                if (open && canNow && kind != currentKind) UnrotStoneButton(stringResource(R.string.tr_sb_plant_now), Modifier.padding(top = 10.dp)) {
                    haptics.confirm(); UnrotSeeds.setToday(context, forest.today, kind); picked = null
                }
            }
        }
    }
}

@Composable
private fun seedStateWords(kind: String, given: Long): String = when {
    TreeRuns.seedMinutes(kind) == 0L -> stringResource(R.string.tr_sb_free)
    TreeRuns.seedOpen(kind, given) -> stringResource(R.string.tr_sb_open)
    else -> stringResource(R.string.tr_sb_opens_at, givenShort(TreeRuns.seedMinutes(kind)))
}

/** Progress's row into the seed box: the next seed and what opens it, from the real total. */
@Composable
internal fun UnrotSeedBoxRow(givenBackMs: Long, onClick: () -> Unit) {
    val given = (givenBackMs / 60_000L).coerceAtLeast(0L)
    val next = TreeRuns.nextSeed(given)
    UnrotRow(
        icon = R.drawable.unrot_3d_leaf, title = stringResource(R.string.sb_title),
        body = if (next == null) stringResource(R.string.tr_sb_all_open)
            else stringResource(R.string.tr_sb_row_next, stringResource(treeKindName(next)), givenShort(TreeRuns.seedMinutes(next))),
        onClick = onClick
    )
}

// ───────────────────────── Today's two cards ─────────────────────────

/** "How was today?": one quiet card in the evening with two equal answers. No answer counts as clean. */
@Composable
internal fun EveningQuestionCard(kind: String, dayEnd: String, onYes: () -> Unit, onNo: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
        .padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.unrot_3d_moon), contentDescription = null, modifier = Modifier.size(34.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tr_eq_title), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp),
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.tr_eq_body, stringResource(treeKindName(kind)).lowerInSentence(appLocale()), dayEnd), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UnrotStoneButton(stringResource(R.string.tr_eq_yes), Modifier.weight(1f), onClick = onYes)
            UnrotStoneButton(stringResource(R.string.tr_eq_no), Modifier.weight(1f), onClick = onNo)
        }
    }
}

// ───────────────────────── The evening question, under You ─────────────────────────

/** You's two rows for the day: when it ends, and the evening question (off, every day, or Sundays). */
@Composable
internal fun UnrotEveningRows() {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val mode = remember(UnrotEvening.version.intValue) { UnrotEvening.mode(context) }
    var open by remember { mutableStateOf(false) }
    val words = listOf(
        UnrotEvening.OFF to stringResource(R.string.tr_eq_off),
        UnrotEvening.DAILY to stringResource(R.string.tr_eq_daily),
        UnrotEvening.WEEKLY to stringResource(R.string.tr_eq_weekly)
    )
    val dayEnd = remember(UnrotTrees.dayEndVersion.intValue) { UnrotTrees.dayEndHour(context) }
    var endOpen by remember { mutableStateOf(false) }
    // When today's tree is planted: midnight, or later for someone up late (up to 4 am).
    YouRow(R.drawable.unrot_3d_sun, stringResource(R.string.tr_day_end_setting), treeHourWords(context, dayEnd)) { haptics.tap(); endOpen = true }
    Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
    YouRow(R.drawable.unrot_3d_moon, stringResource(R.string.tr_eq_setting),
        if (mode == UnrotEvening.OFF) words.first { it.first == mode }.second
        else stringResource(R.string.you2_eq_when, words.first { it.first == mode }.second, treeHourWords(context, UnrotEvening.FROM_HOUR))) { haptics.tap(); open = true }
    if (endOpen) GlassSheet(onDismiss = { endOpen = false }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.tr_day_end_setting), style = MaterialTheme.typography.titleLarge, color = PInk,
                modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.tr_day_end_body), style = MaterialTheme.typography.bodyMedium, color = PMuted,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
            (0..TreeRuns.MAX_DAY_END_HOUR).forEach { hour ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected = dayEnd == hour, role = Role.RadioButton) {
                            haptics.tick(); UnrotTrees.setDayEndHour(context, hour); GlassUi.changed(); endOpen = false
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = dayEnd == hour, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(treeHourWords(context, hour), style = MaterialTheme.typography.bodyLarge, color = PInk)
                }
            }
        }
    }
    if (open) GlassSheet(onDismiss = { open = false }) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(stringResource(R.string.tr_eq_setting), style = MaterialTheme.typography.titleLarge, color = PInk,
                modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.tr_eq_setting_body), style = MaterialTheme.typography.bodyMedium, color = PMuted,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
            words.forEach { (value, label) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected = mode == value, role = Role.RadioButton) {
                            haptics.tick(); UnrotEvening.setMode(context, value); open = false
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = mode == value, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = PInk)
                }
            }
        }
    }
}
