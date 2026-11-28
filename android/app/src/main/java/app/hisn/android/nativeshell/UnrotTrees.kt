package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.GlassMoments
import app.hisn.android.R
import app.hisn.android.StepIns
import app.hisn.core.TreeRuns
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Unrot's tree runs (design/unrot-concept-2026-11-28): one tree grows under the glass across a run
 * of clean days; a slip dries it, a tree that stood 30 days is planted alive. The rule lives in
 * core ([TreeRuns]); this reads it from what the phone already keeps, and draws its moments.
 * Unrot only.
 */

internal object UnrotTrees {
    private const val EVENTS = "unrot-glass-events"

    /**
     * The forest as of today. The first day is the saved `plantedAt`; on a phone that never saved
     * one, the person's day with Unrot ([day], 1 on the first day) gives it, else today.
     */
    fun read(context: Context, day: Int = 1): TreeRuns.Forest {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone).toEpochDay()
        val plantedAt = runCatching {
            context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).getLong("plantedAt", 0L)
        }.getOrDefault(0L)
        val start = if (plantedAt > 0L) Instant.ofEpochMilli(plantedAt).atZone(zone).toLocalDate().toEpochDay()
            else today - (day.coerceAtLeast(1) - 1)
        val forest = TreeRuns.read(start, today, GlassMoments.brokenDays(context))
        // A seed the person chose for their next tree is given to the run that has just started.
        UnrotSeeds.applyNext(context, forest)
        return forest
    }

    /** Today's acts, the same ones the old water counted: walking away, a breath, planning the hard hours. */
    fun actsToday(context: Context): Int = runCatching {
        val today = LocalDate.now()
        val counts = StepIns.day(context, today)
        (counts[StepIns.WALKED] ?: 0) + (counts[StepIns.BREATHED] ?: 0) + (if (Ahead.planned(context, today)) 1 else 0)
    }.getOrDefault(0)

    /**
     * How full today is, 0 to 1 ([TreeRuns.fullness]): today's feed time against the person's
     * own "before" from [WinsSummary], plus today's acts. [feedTodayMs] is null without usage access.
     */
    fun fullnessToday(context: Context, wins: WinsSummary?, feedTodayMs: Long?): Float {
        val before = wins?.base?.feedMs ?: 0L
        val back = if (before > 0L && feedTodayMs != null) (before - feedTodayMs).coerceAtLeast(0L) else 0L
        return TreeRuns.fullness(back / 60_000L, before / 60_000L, actsToday(context)).toFloat()
    }

    /** Set when the person reports that adult content got through; the shell shows the slip. */
    val slip = mutableStateOf<Slip?>(null)

    class Slip(val lived: Int, val safeTrees: Int, val cleanDays: Int)

    /** Breaks the glass and keeps what the slip moment says: the days the tree lived, and what stays. */
    fun broke(context: Context, day: Int) {
        val before = runCatching { read(context, day) }.getOrNull()
        GlassMoments.broke(context)
        val after = runCatching { read(context, day) }.getOrNull() ?: return
        val dried = after.trees.lastOrNull()?.takeIf { !it.safe && before != null && it.start == before.currentStart }
        slip.value = Slip(dried?.days ?: 0, after.safeTrees, after.cleanDays)
    }
}

/**
 * Gold rings: a day earns one when the three counted shield panes were closed every time Unrot
 * looked that day. Kept per day ("epoch day" → closed); once a day is seen open it stays open.
 * About 400 days are kept.
 */
internal object UnrotRings {
    private const val PREFS = "unrot-rings"
    private const val KEEP_DAYS = 400L
    /** Bumped on each change, so screens that show rings read them again. */
    val version = mutableIntStateOf(0)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun today() = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

    /** What Unrot saw just now: true when all three counted panes were closed. */
    fun record(context: Context, closed: Boolean) {
        runCatching {
            val p = prefs(context)
            val day = today()
            val key = day.toString()
            val was = if (p.contains(key)) p.getBoolean(key, false) else null
            // an open look stays; a closed look only writes the day's first record
            if (was == false || was == closed) return
            val edit = p.edit().putBoolean(key, closed)
            p.all.keys.forEach { k -> k.toLongOrNull()?.let { if (it < day - KEEP_DAYS) edit.remove(k) } }
            edit.apply()
            version.intValue++
        }
    }

    /** True when today is so far a ring day. */
    fun today(context: Context): Boolean = on(context, today())

    fun on(context: Context, day: Long): Boolean =
        runCatching { prefs(context).getBoolean(day.toString(), false) }.getOrDefault(false)

    /** Ring days from [from] to [to], both included; all of them by default. */
    fun count(context: Context, from: Long = Long.MIN_VALUE, to: Long = Long.MAX_VALUE): Int = runCatching {
        prefs(context).all.count { (k, v) -> v == true && k.toLongOrNull().let { it != null && it in from..to } }
    }.getOrDefault(0)
}

/**
 * Seeds the person chose (TreeRuns.seedKinds): one waiting for the next tree, and the kind each
 * run was given, by the run's first day. Without an entry a tree keeps the rule's kind.
 */
internal object UnrotSeeds {
    private const val PREFS = "unrot-seeds"
    private const val NEXT = "next"
    private const val NEXT_FROM = "nextFrom"
    private const val RUN = "run:"
    /** A tree may still change its kind while it is a seed: up to its second day. */
    const val CHANGE_UNTIL_DAY = 2
    val version = mutableIntStateOf(0)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The seed waiting for the next tree, or null. */
    fun next(context: Context): String? = runCatching {
        prefs(context).getString(NEXT, null)?.takeIf { TreeRuns.seedMinutes(it) >= 0 }
    }.getOrNull()

    /** Saves [kind] for the next tree; [currentStart] is the run under the glass now, which keeps its own kind. */
    fun chooseNext(context: Context, kind: String, currentStart: Long) {
        runCatching { prefs(context).edit().putString(NEXT, kind).putLong(NEXT_FROM, currentStart).apply() }
        version.intValue++
    }

    /** Gives the tree under the glass this kind (allowed while it is still a seed). */
    fun setRunKind(context: Context, start: Long, kind: String) {
        runCatching { prefs(context).edit().putString(RUN + start, kind).apply() }
        version.intValue++
    }

    /** Every run's chosen kind, by its first day. */
    fun runKinds(context: Context): Map<Long, String> = runCatching {
        prefs(context).all.mapNotNull { (k, v) ->
            val start = k.takeIf { it.startsWith(RUN) }?.removePrefix(RUN)?.toLongOrNull() ?: return@mapNotNull null
            (v as? String)?.let { start to it }
        }.toMap()
    }.getOrDefault(emptyMap())

    fun kindOf(kinds: Map<Long, String>, start: Long, ruleKind: String): String = kinds[start] ?: ruleKind

    fun canChangeNow(forest: TreeRuns.Forest): Boolean = forest.currentDay <= CHANGE_UNTIL_DAY

    /**
     * When a new run has started and the person saved a seed for it, the run takes it and the
     * choice is cleared. A willow (the tree after a dry one) stays a willow: the saved seed waits
     * for the tree after it, unless the person changes the willow itself.
     */
    fun applyNext(context: Context, forest: TreeRuns.Forest) {
        runCatching {
            val p = prefs(context)
            val next = next(context) ?: return
            if (p.contains(RUN + forest.currentStart)) return
            if (p.getLong(NEXT_FROM, Long.MIN_VALUE) == forest.currentStart) return
            if (forest.currentKind == TreeRuns.WILLOW) return
            p.edit().putString(RUN + forest.currentStart, next).remove(NEXT).remove(NEXT_FROM).apply()
            version.intValue++
        }
    }
}

/** The optional evening question, "Was today clean?": off, every day, or Sundays only. No answer counts as yes. */
internal object UnrotEvening {
    const val OFF = 0
    const val DAILY = 1
    const val WEEKLY = 2
    /** The card shows from this hour. */
    const val FROM_HOUR = 20
    private const val PREFS = "unrot-evening"
    val version = mutableIntStateOf(0)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mode(context: Context): Int = runCatching { prefs(context).getInt("mode", OFF) }.getOrDefault(OFF).coerceIn(OFF, WEEKLY)

    fun setMode(context: Context, mode: Int) {
        runCatching { prefs(context).edit().putInt("mode", mode.coerceIn(OFF, WEEKLY)).apply() }
        version.intValue++
    }

    /** True when the question is on for today, it is evening, and today has not been answered. */
    fun due(context: Context, now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean {
        val mode = mode(context)
        if (mode == OFF || now.hour < FROM_HOUR) return false
        if (mode == WEEKLY && now.dayOfWeek != java.time.DayOfWeek.SUNDAY) return false
        return runCatching { prefs(context).getLong("answered", Long.MIN_VALUE) }.getOrDefault(Long.MIN_VALUE) != now.toLocalDate().toEpochDay()
    }

    /** Today is answered (either way), so the card goes away until tomorrow. */
    fun answer(context: Context) {
        runCatching { prefs(context).edit().putLong("answered", LocalDate.now(ZoneId.systemDefault()).toEpochDay()).apply() }
        version.intValue++
    }
}

/** The painted jar for a tree stage: seed, then the sprout for sprout to young tree, then the tree. */
internal fun treeGlassArt(stage: Int): Int = when {
    stage <= 0 -> R.drawable.unrot_glass_seed
    stage >= TreeRuns.LAST_STAGE -> R.drawable.unrot_glass_tree
    else -> R.drawable.unrot_glass_sprout
}

internal fun treeStageName(stage: Int): Int = when (stage.coerceIn(0, TreeRuns.LAST_STAGE)) {
    0 -> R.string.tr_stage_seed
    1 -> R.string.tr_stage_sprout
    2 -> R.string.tr_stage_sapling
    3 -> R.string.tr_stage_young
    else -> R.string.tr_stage_full
}

/** "young tree on day %d" for the stage that comes next after [stage]. */
internal fun treeNextName(stage: Int): Int = when (stage.coerceIn(0, TreeRuns.LAST_STAGE - 1)) {
    0 -> R.string.tr_next_sprout
    1 -> R.string.tr_next_sapling
    2 -> R.string.tr_next_young
    else -> R.string.tr_next_full
}

internal fun treeKindArt(kind: String): Int = when (kind) {
    "pine" -> R.drawable.unrot_tree_pine
    "cherry" -> R.drawable.unrot_tree_cherry
    "maple" -> R.drawable.unrot_tree_maple
    "olive" -> R.drawable.unrot_tree_olive
    "lemon" -> R.drawable.unrot_tree_lemon
    TreeRuns.WILLOW -> R.drawable.unrot_tree_willow
    else -> R.drawable.unrot_tree_oak
}

internal fun treeKindName(kind: String): Int = when (kind) {
    "pine" -> R.string.tr_kind_pine
    "cherry" -> R.string.tr_kind_cherry
    "maple" -> R.string.tr_kind_maple
    "olive" -> R.string.tr_kind_olive
    "lemon" -> R.string.tr_kind_lemon
    TreeRuns.WILLOW -> R.string.tr_kind_willow
    else -> R.string.tr_kind_oak
}

private val TGold = Color(0xFFE7C684)
private val TGoldHi = Color(0xFFF8E8C0)

/**
 * One tree moment, full screen on the onyx ground: the painting in a warm glow, a serif title,
 * a quiet body, one gold button and at most one stone one.
 */
@Composable
internal fun UnrotTreeMoment(
    art: Int,
    title: String,
    body: String,
    gold: String,
    onGold: () -> Unit,
    stone: String? = null,
    onStone: () -> Unit = {},
    kicker: String? = null,
    dim: Boolean = false,
    onDismiss: () -> Unit
) {
    val reduce = LocalReduceMotion.current
    val pop = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) pop.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF060607)).drawBehind {
            val c = Offset(size.width / 2f, size.height * .34f)
            val glow = if (dim) .14f else .28f
            drawCircle(Brush.radialGradient(listOf(TGold.copy(alpha = glow), Color.Transparent), center = c, radius = size.width * .7f), size.width * .7f, c)
        }) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painterResource(art), contentDescription = null,
                    modifier = Modifier.size(260.dp).graphicsLayer {
                        val p = pop.value; scaleX = .7f + .3f * p; scaleY = scaleX; alpha = p
                        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                    }.drawWithContent {
                        drawContent()
                        // the painting melts into the dark on every side; no square shows
                        drawRect(
                            Brush.radialGradient(0f to Color.Black, .62f to Color.Black, .84f to Color.Black.copy(alpha = .4f), 1f to Color.Transparent,
                                center = Offset(size.width * .5f, size.height * .52f), radius = size.minDimension * .5f),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                        )
                    }
                )
                if (kicker != null) Text(kicker, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = TGold)
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 32.sp, lineHeight = 38.sp), color = Color(0xFFF5F1E9),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp).semantics { heading() }
                )
                Text(
                    body,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp), color = Color(0xFFA9A399),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 26.dp)
                )
                UnrotGoldButton(gold, Modifier.width(290.dp), onClick = onGold)
                if (stone != null) UnrotStoneButton(stone, Modifier.width(290.dp).padding(top = 10.dp), onClick = onStone)
            }
        }
    }
}

/** "This tree has dried": shown once, right after the person said adult content got through. */
@Composable
internal fun UnrotSlipMoment(slip: UnrotTrees.Slip, onShield: () -> Unit, onDismiss: () -> Unit) {
    val lived = if (slip.lived > 0) pluralStringResource(R.plurals.tr_slip_lived, slip.lived, slip.lived) + " " + stringResource(R.string.tr_slip_body)
        else stringResource(R.string.tr_slip_seed)
    val kept = when {
        slip.safeTrees > 0 -> pluralStringResource(R.plurals.tr_slip_safe, slip.safeTrees, slip.safeTrees)
        slip.cleanDays > 0 -> pluralStringResource(R.plurals.tr_slip_clean, slip.cleanDays, slip.cleanDays)
        else -> null
    }
    UnrotTreeMoment(
        art = R.drawable.unrot_tree_dry,
        title = stringResource(R.string.tr_slip_title),
        body = if (kept != null) "$lived $kept" else lived,
        gold = stringResource(R.string.tr_slip_plant), onGold = onDismiss,
        stone = stringResource(R.string.tr_slip_close), onStone = { onDismiss(); onShield() },
        dim = true, onDismiss = onDismiss
    )
}

/** The five stages by day, opened by tapping the jar: what is reached, where the tree is, when each comes. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun UnrotTreeStagesSheet(forest: TreeRuns.Forest, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val at = forest.stage()
    val from = intArrayOf(1, 3, 7, 14, TreeRuns.SAFE_DAYS)
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = scheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 28.dp)) {
            Text(stringResource(R.string.tr_stages_title), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 25.sp, lineHeight = 30.sp),
                modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.tr_stages_body), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 21.sp),
                color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
            for (i in 0..TreeRuns.LAST_STAGE) {
                val got = i < at; val now = i == at
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).drawBehind {
                        val x = 13.dp.toPx(); val cy = size.height / 2f
                        if (i > 0) drawLine(if (got || now) TGold else Color.White.copy(alpha = .12f), Offset(x, 0f), Offset(x, cy), strokeWidth = 2.dp.toPx())
                        if (i < TreeRuns.LAST_STAGE) drawLine(if (got) TGold else Color.White.copy(alpha = .12f), Offset(x, cy), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                        if (now) drawCircle(TGold.copy(alpha = .22f), 11.dp.toPx(), Offset(x, cy))
                        if (got || now) drawCircle(if (now) TGoldHi else TGold, 6.dp.toPx(), Offset(x, cy))
                        else { drawCircle(Color(0xFF141415), 6.dp.toPx(), Offset(x, cy)); drawCircle(Color.White.copy(alpha = .25f), 6.dp.toPx(), Offset(x, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())) }
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(treeStageName(i)), modifier = Modifier.padding(start = 38.dp).weight(1f),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (got || now) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = .75f))
                    Text(
                        when {
                            now -> stringResource(R.string.ut_stages_here)
                            got -> stringResource(R.string.ut_stages_reached)
                            else -> stringResource(R.string.tr_stages_day, from[i])
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = if (now) TGold else scheme.onSurfaceVariant
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null, modifier = Modifier.size(34.dp))
                Text(stringResource(R.string.tr_stages_rule, TreeRuns.SAFE_DAYS), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = scheme.onSurface, modifier = Modifier.weight(1f))
            }
        }
    }
}
