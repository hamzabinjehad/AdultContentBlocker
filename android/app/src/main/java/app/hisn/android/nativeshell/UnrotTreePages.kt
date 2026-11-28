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
    return if (m >= 60 && m % 60 == 0L) "${m / 60} h" else Wins.short(m * 60_000L)
}

// ───────────────────────── A tree's page ─────────────────────────

/** One tree as its page shows it: a finished one, or the one under the glass. */
internal class TreeView(
    /** First clean day (epoch day). */
    val start: Long,
    /** Last clean day; for the tree under the glass, today. */
    val end: Long,
    val days: Int,
    val status: Int,
    val kind: String,
    val art: Int,
    /** The day a dry tree dried, or -1. Its notes run to that day. */
    val driedOn: Long = -1L
) {
    companion object {
        const val SAFE = 0
        const val DRY = 1
        const val GROWING = 2
    }
}

/** The picture of the tree under the glass, as the forest draws it: soil, a sapling, then its own kind. */
internal fun currentTreeArt(forest: TreeRuns.Forest, kind: String): Int {
    val stage = forest.stage()
    return when {
        forest.currentDay <= 0 || stage == 0 -> R.drawable.unrot_tree_soil
        stage <= 2 -> R.drawable.unrot_tree_sapling
        else -> treeKindArt(kind)
    }
}

internal fun treeViewOf(tree: TreeRuns.Tree, kinds: Map<Long, String>): TreeView {
    val kind = UnrotSeeds.kindOf(kinds, tree.start, tree.kind)
    return TreeView(
        tree.start, tree.start + tree.days - 1, tree.days,
        if (tree.safe) TreeView.SAFE else TreeView.DRY, kind,
        if (tree.safe) treeKindArt(kind) else R.drawable.unrot_tree_dry,
        if (tree.safe) -1L else tree.start + tree.days
    )
}

internal fun currentTreeView(forest: TreeRuns.Forest, kinds: Map<Long, String>): TreeView {
    val kind = UnrotSeeds.kindOf(kinds, forest.currentStart, forest.currentKind)
    val today = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
    return TreeView(forest.currentStart, today, forest.currentDay, TreeView.GROWING, kind, currentTreeArt(forest, kind))
}

/**
 * A tree's page, from the forest: its picture, kind, days, dates, whether it was planted alive,
 * dried or is growing, its gold rings, and every note written on its days, newest first. Notes
 * stay in the notebook; this only reads them. [onSeedBox] is offered while the tree under the
 * glass is still a seed and may change its kind.
 */
@Composable
internal fun UnrotTreeSheet(tree: TreeView, onSeedBox: (() -> Unit)?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val locale = appLocale()
    val dates = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }
    fun date(day: Long) = LocalDate.ofEpochDay(day).format(dates)
    val notesTo = if (tree.driedOn >= 0) tree.driedOn else tree.end
    val notes = remember(tree.start, notesTo) {
        if (notesTo < tree.start) emptyList() else (notesTo downTo tree.start).flatMap { d ->
            val day = LocalDate.ofEpochDay(d)
            Notes.day(context, day).sortedByDescending { it.at }.map { day to it }
        }
    }
    val rings = remember(tree.start, tree.end, UnrotRings.version.intValue) {
        if (tree.end < tree.start) 0 else UnrotRings.count(context, tree.start, tree.end)
    }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 24.dp).padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(painterResource(tree.art), contentDescription = null, modifier = Modifier.size(170.dp))
            Text(stringResource(treeKindName(tree.kind)), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 27.sp),
                color = PInk, modifier = Modifier.semantics { heading() })
            if (tree.days > 0) Text(
                pluralStringResource(R.plurals.tr_tp_days, tree.days, tree.days),
                style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp), color = PGoldHi,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                when {
                    tree.days <= 0 -> stringResource(R.string.tr_new_seed_line)
                    tree.status == TreeView.GROWING -> stringResource(R.string.tr_tp_since, date(tree.start))
                    else -> stringResource(R.string.tr_tp_range, date(tree.start), date(tree.end))
                },
                style = MaterialTheme.typography.bodyMedium, color = PMuted, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                when (tree.status) {
                    TreeView.SAFE -> stringResource(R.string.tr_tp_safe)
                    TreeView.DRY -> stringResource(R.string.tr_tp_dry, date(tree.driedOn))
                    else -> stringResource(R.string.tr_tp_growing)
                },
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = if (tree.status == TreeView.DRY) PMuted else PGold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (tree.days > 0) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoldRingMark(Modifier.size(18.dp), lit = rings > 0)
                Text(
                    if (rings > 0) pluralStringResource(R.plurals.tr_tp_rings, rings, rings) else stringResource(R.string.tr_tp_no_rings),
                    style = MaterialTheme.typography.bodyMedium, color = PInk
                )
            }
            if (onSeedBox != null) UnrotStoneButton(stringResource(R.string.tr_tp_choose_seed), Modifier.padding(top = 16.dp)) { onDismiss(); onSeedBox() }

            Text(stringResource(R.string.tr_tp_notes), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PInk, modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp).semantics { heading() })
            if (notes.isEmpty()) Text(stringResource(R.string.tr_tp_no_notes), style = MaterialTheme.typography.bodyMedium,
                color = PMuted, modifier = Modifier.fillMaxWidth())
            notes.forEach { (day, note) ->
                val shape = RoundedCornerShape(16.dp)
                Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(Color.White.copy(alpha = .05f)).padding(horizontal = 14.dp, vertical = 11.dp)) {
                    Text(day.format(dates), style = MaterialTheme.typography.labelMedium, color = PGold)
                    Text(note.text, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp), color = PInk, modifier = Modifier.padding(top = 3.dp))
                }
            }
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
    val kinds = remember(seedsVersion) { UnrotSeeds.runKinds(context) }
    val next = remember(seedsVersion) { UnrotSeeds.next(context) }
    val currentKind = UnrotSeeds.kindOf(kinds, forest.currentStart, forest.currentKind)
    val canNow = UnrotSeeds.canChangeNow(forest)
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
                    if (next != null) stringResource(R.string.tr_sb_chosen, stringResource(treeKindName(next)))
                    else stringResource(R.string.tr_sb_chosen_none),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
        all.chunked(3).forEachIndexed { r, row ->
            item(key = "seeds-$r") {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { i, kind ->
                        val open = TreeRuns.seedOpen(kind, given)
                        val chosen = kind == next
                        val shape = RoundedCornerShape(22.dp)
                        val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Column(
                            Modifier.weight(1f).riseIn(r * 3 + i).touchLift(interaction, .96f)
                                .then(if (chosen) Modifier.border(1.4.dp, PGold.copy(alpha = .7f), shape) else Modifier.unrotFrame(shape))
                                .clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current,
                                    role = Role.Button) { haptics.tap(); picked = kind }
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(painterResource(treeKindArt(kind)), contentDescription = null, colorFilter = if (open) null else grey,
                                modifier = Modifier.size(74.dp).alpha(if (open) 1f else .45f))
                            Text(stringResource(treeKindName(kind)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                color = if (open) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                seedStateWords(kind, given),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), textAlign = TextAlign.Center,
                                color = if (!open && kind == nextClosed) PGold else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                            )
                            if (chosen) Text(stringResource(R.string.tr_sb_next_tag), style = MaterialTheme.typography.labelSmall,
                                color = PGold, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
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
                    haptics.confirm(); UnrotSeeds.chooseNext(context, kind, forest.currentStart); picked = null
                }
                if (open && canNow && kind != currentKind) UnrotStoneButton(stringResource(R.string.tr_sb_plant_now), Modifier.padding(top = 10.dp)) {
                    haptics.confirm(); UnrotSeeds.setRunKind(context, forest.currentStart, kind); picked = null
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

/** "Was today clean?": one quiet card in the evening. No answer counts as yes. */
@Composable
internal fun EveningQuestionCard(onYes: () -> Unit, onNo: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
        .padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.unrot_3d_moon), contentDescription = null, modifier = Modifier.size(34.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tr_eq_title), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp),
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.tr_eq_body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UnrotStoneButton(stringResource(R.string.tr_eq_yes), Modifier.weight(1f), onClick = onYes)
            UnrotStoneButton(stringResource(R.string.tr_eq_no), Modifier.weight(1f), onClick = onNo)
        }
    }
}

/** Day one, until a breath is finished: the one thing that makes today's tree fuller. */
@Composable
internal fun FirstLeafCard(onBreathe: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
        .padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.unrot_3d_leaf), contentDescription = null, modifier = Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tr_leaf_eyebrow), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = PGold)
                Text(stringResource(R.string.tr_leaf_title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.semantics { heading() })
                Text(stringResource(R.string.tr_leaf_body), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Stone, not gold: Help now is this screen's one gold button.
        UnrotStoneButton(stringResource(R.string.tr_leaf_breathe), Modifier.padding(top = 12.dp), onClick = onBreathe)
    }
}

// ───────────────────────── The evening question, under You ─────────────────────────

/** You's row for the evening question: Off, every day, or once a week on Sundays. */
@Composable
internal fun UnrotEveningRow() {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val mode = remember(UnrotEvening.version.intValue) { UnrotEvening.mode(context) }
    var open by remember { mutableStateOf(false) }
    val words = listOf(
        UnrotEvening.OFF to stringResource(R.string.tr_eq_off),
        UnrotEvening.DAILY to stringResource(R.string.tr_eq_daily),
        UnrotEvening.WEEKLY to stringResource(R.string.tr_eq_weekly)
    )
    HisnCard {
        SettingRow(
            icon = Icons.Rounded.DarkMode,
            title = stringResource(R.string.tr_eq_setting),
            supporting = words.first { it.first == mode }.second,
            onClick = { open = true }
        )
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
