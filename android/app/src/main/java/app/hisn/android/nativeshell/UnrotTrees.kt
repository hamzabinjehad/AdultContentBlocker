package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * Unrot's tree a day (design/unrot-daily-tree-2026-11-28): every day a new seed goes under the glass
 * and grows with the clock; when the person's day ends a clean day's tree is planted in the forest.
 * A slip dries only that day's tree. The rule lives in core ([TreeRuns]); this reads it from what
 * the phone already keeps, and draws its moments. Unrot only.
 */

internal object UnrotTrees {
    private const val EVENTS = "unrot-glass-events"
    private const val DAY_PREFS = "unrot-day"
    private const val DAY_END = "endHour"
    /** Bumped when the day end changes, so screens read the day again. */
    val dayEndVersion = mutableIntStateOf(0)

    /** The hour the person's day ends: 0 (midnight) to [TreeRuns.MAX_DAY_END_HOUR] in the morning. */
    fun dayEndHour(context: Context): Int = runCatching {
        context.applicationContext.getSharedPreferences(DAY_PREFS, Context.MODE_PRIVATE).getInt(DAY_END, 0)
    }.getOrDefault(0).coerceIn(0, TreeRuns.MAX_DAY_END_HOUR)

    fun setDayEndHour(context: Context, hour: Int) {
        runCatching {
            context.applicationContext.getSharedPreferences(DAY_PREFS, Context.MODE_PRIVATE).edit()
                .putInt(DAY_END, hour.coerceIn(0, TreeRuns.MAX_DAY_END_HOUR)).apply()
        }
        dayEndVersion.intValue++
    }

    /**
     * The clock the tree grows by. A debug build may set the time of day for screenshots with
     * `adb shell settings put global unrot_debug_clock 13:15` (delete the setting to go back).
     */
    fun now(context: Context): LocalDateTime {
        val real = LocalDateTime.now()
        if (!app.hisn.android.BuildConfig.DEBUG) return real
        val fake = runCatching {
            android.provider.Settings.Global.getString(context.contentResolver, "unrot_debug_clock")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return real
        return runCatching { real.toLocalDate().atTime(java.time.LocalTime.parse(fake.trim())) }.getOrDefault(real)
    }

    fun minuteNow(context: Context): Int = now(context).let { it.hour * 60 + it.minute }

    /** The person's day (epoch day): before their day ends, it is still yesterday. */
    fun today(context: Context): Long {
        val now = now(context)
        return TreeRuns.dayOf(now.toLocalDate().toEpochDay(), now.hour * 60 + now.minute, dayEndHour(context))
    }

    /** The person's day (epoch day) a moment [ms] belongs to. */
    fun dayOf(context: Context, ms: Long): Long {
        val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime()
        return TreeRuns.dayOf(t.toLocalDate().toEpochDay(), t.hour * 60 + t.minute, dayEndHour(context))
    }

    /** Today's stage by the clock: 0 seed, 1 sprout, 2 sapling, 3 young tree, 4 full tree. */
    fun stage(context: Context): Int = TreeRuns.stageAt(minuteNow(context), dayEndHour(context))

    /**
     * The forest as of today. The first day is the saved `plantedAt`; on a phone that never saved
     * one, the person's day with Unrot ([day], 1 on the first day) gives it, else today.
     */
    fun read(context: Context, day: Int = 1): TreeRuns.Forest {
        val zone = ZoneId.systemDefault()
        val today = today(context)
        val plantedAt = runCatching {
            context.getSharedPreferences(EVENTS, Context.MODE_PRIVATE).getLong("plantedAt", 0L)
        }.getOrDefault(0L)
        val start = if (plantedAt > 0L) Instant.ofEpochMilli(plantedAt).atZone(zone).toLocalDate().toEpochDay()
            else today - (day.coerceAtLeast(1) - 1)
        // Days the app was not opened take the person's own seed, as they would have that morning.
        UnrotSeeds.fillGaps(context, today)
        val forest = TreeRuns.read(start, today, GlassMoments.brokenDays(context), GlassMoments.sealedDays(context),
            UnrotSeeds.kinds(context), UnrotSeeds.mine(context))
        // Today's kind is kept the first time the day is seen, so a later choice never changes a past tree.
        UnrotSeeds.keep(context, forest.today, forest.todayKind)
        return forest
    }

    /** Today's acts, the same ones the old water counted: walking away, a breath, planning the hard hours. */
    fun actsToday(context: Context): Int = runCatching {
        val today = LocalDate.ofEpochDay(today(context))
        val counts = StepIns.today(context)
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

    /** [zalla]: a lone slip, so only the day restarts and the streak keeps [run]; else the streak starts over. */
    class Slip(val planted: Int, val dry: Int, val zalla: Boolean = true, val run: Int = 0)

    /** Breaks the glass on the person's own day: that day's tree dries, and the slip moment says what stays. */
    fun broke(context: Context, day: Int, personDay: Long = today(context)) {
        GlassMoments.broke(context, personDay)
        val after = runCatching { read(context, day) }.getOrNull() ?: return
        val fire = runCatching { UnrotFire.read(context, day) }.getOrNull()
        slip.value = Slip(after.planted, after.dryTrees + 1,
            zalla = fire?.todayState != app.hisn.core.StreakFire.TODAY_OUT, run = fire?.run ?: 0)
    }

    /** "Yes, I did", held for [UNDO_MS] so it can be undone; the shell shows Undo and then [commitSlip]. */
    class PendingSlip(val day: Int, val personDay: Long)
    const val UNDO_MS = 5_000L
    val pendingSlip = mutableStateOf<PendingSlip?>(null)

    fun brokeSoon(context: Context, day: Int) { pendingSlip.value = PendingSlip(day, today(context)) }

    /** The five seconds are over: the tree dries, and the evening question counts as answered. */
    fun commitSlip(context: Context, pending: PendingSlip) {
        if (pendingSlip.value !== pending) return
        pendingSlip.value = null
        broke(context, pending.day, pending.personDay)
        UnrotEvening.answer(context)
        GlassUi.changed()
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
    /** The person's own day, as the tree counts it. */
    private fun personDay(context: Context) = GlassMoments.personDay(context)

    /** What Unrot saw just now: true when all three counted lines were on. */
    fun record(context: Context, closed: Boolean) {
        runCatching {
            val p = prefs(context)
            val day = personDay(context)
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
    fun today(context: Context): Boolean = on(context, personDay(context))

    fun on(context: Context, day: Long): Boolean =
        runCatching { prefs(context).getBoolean(day.toString(), false) }.getOrDefault(false)

    /** Ring days from [from] to [to], both included; all of them by default. */
    fun count(context: Context, from: Long = Long.MIN_VALUE, to: Long = Long.MAX_VALUE): Int = runCatching {
        prefs(context).all.count { (k, v) -> v == true && k.toLongOrNull().let { it != null && it in from..to } }
    }.getOrDefault(0)
}

/**
 * Seeds (TreeRuns.seedKinds): the kind each day was given, by its day, and the person's own seed,
 * a sticky default every new day takes. A willow after a dry day wins over both (the rule).
 */
internal object UnrotSeeds {
    private const val PREFS = "unrot-seeds"
    private const val MINE = "mine"
    /** The old "seed for the next tree" (one tree per run): read as the person's seed until one is chosen. */
    private const val LEGACY_NEXT = "next"
    private const val DAY = "day:"
    private const val KEEP_DAYS = 800L
    val version = mutableIntStateOf(0)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The person's own seed for new days, or null (the rule's kinds in turn). */
    fun mine(context: Context): String? = runCatching {
        val p = prefs(context)
        (p.getString(MINE, null) ?: p.getString(LEGACY_NEXT, null))?.takeIf { TreeRuns.seedMinutes(it) >= 0 }
    }.getOrNull()

    /** Saves the seed new days take, from tomorrow on (today keeps the kind it has). */
    fun setMine(context: Context, kind: String) {
        runCatching { prefs(context).edit().putString(MINE, kind).remove(LEGACY_NEXT).apply() }
        version.intValue++
    }

    /** Gives today's tree this kind (allowed while it is still a seed); it also becomes the person's seed. */
    fun setToday(context: Context, today: Long, kind: String) {
        runCatching { prefs(context).edit().putString(DAY + today, kind).putString(MINE, kind).remove(LEGACY_NEXT).apply() }
        version.intValue++
    }

    /** Every day's kind, by its day. */
    fun kinds(context: Context): Map<Long, String> = runCatching {
        prefs(context).all.mapNotNull { (k, v) ->
            val day = k.takeIf { it.startsWith(DAY) }?.removePrefix(DAY)?.toLongOrNull() ?: return@mapNotNull null
            (v as? String)?.let { day to it }
        }.toMap()
    }.getOrDefault(emptyMap())

    /** Keeps [kind] for [day] the first time the day is seen. */
    fun keep(context: Context, day: Long, kind: String) {
        runCatching {
            val p = prefs(context)
            if (p.contains(DAY + day)) return
            val edit = p.edit().putString(DAY + day, kind)
            p.all.keys.forEach { k -> k.removePrefix(DAY).toLongOrNull()?.let { if (k.startsWith(DAY) && it < day - KEEP_DAYS) edit.remove(k) } }
            edit.apply()
        }
    }

    /** Days after the last one seen and before today get the person's seed, as they would have that morning. */
    fun fillGaps(context: Context, today: Long) {
        runCatching {
            val mine = mine(context) ?: return
            val last = kinds(context).keys.filter { it < today }.maxOrNull() ?: return
            if (today - last <= 1) return
            val edit = prefs(context).edit()
            for (d in maxOf(last + 1, today - 60) until today) edit.putString(DAY + d, mine)
            edit.apply()
        }
    }

    /** Today's seed may still change while it is a seed, unless it is a willow (or the day has dried). */
    fun canChangeToday(context: Context, forest: TreeRuns.Forest): Boolean =
        !forest.todayDry && forest.todayKind != TreeRuns.WILLOW && UnrotTrees.stage(context) == 0

    /** The seed tomorrow brings: a willow after a dry day, else the person's seed, else the rule's next kind. */
    fun tomorrow(context: Context, forest: TreeRuns.Forest): String {
        if (forest.todayDry) return TreeRuns.WILLOW
        mine(context)?.let { return it }
        val free = TreeRuns.seedKinds().filter { TreeRuns.seedMinutes(it) == 0L }
        return free[(forest.planted + 1) % free.size]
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

    /**
     * True when the question is on for today, it is evening (or past midnight before the person's
     * day ends), and today has not been answered. Days are the person's own.
     */
    fun due(context: Context): Boolean {
        val mode = mode(context)
        if (mode == OFF) return false
        val now = UnrotTrees.now(context)
        val day = UnrotTrees.today(context)
        val late = day != now.toLocalDate().toEpochDay()
        if (now.hour < FROM_HOUR && !late) return false
        if (mode == WEEKLY && LocalDate.ofEpochDay(day).dayOfWeek != java.time.DayOfWeek.SUNDAY) return false
        return runCatching { prefs(context).getLong("answered", Long.MIN_VALUE) }.getOrDefault(Long.MIN_VALUE) != day
    }

    /** Today is answered (either way), so the card goes away until tomorrow. */
    fun answer(context: Context) {
        runCatching { prefs(context).edit().putLong("answered", UnrotTrees.today(context)).apply() }
        version.intValue++
    }
}

internal fun treeStageName(stage: Int): Int = when (stage.coerceIn(0, TreeRuns.LAST_STAGE)) {
    0 -> R.string.tr_stage_seed
    1 -> R.string.tr_stage_sprout
    2 -> R.string.tr_stage_sapling
    3 -> R.string.tr_stage_young
    else -> R.string.tr_stage_full
}

/** "Sprouts at %s" for the stage that comes next after [stage]. */
internal fun treeNextName(stage: Int): Int = when (stage.coerceIn(0, TreeRuns.LAST_STAGE - 1)) {
    0 -> R.string.tr_next_sprout
    1 -> R.string.tr_next_sapling
    2 -> R.string.tr_next_young
    else -> R.string.tr_next_full
}

/**
 * The painting of a day's tree at a stage (design/unlure-forest-ux-2026-12-13): every kind grows
 * its own way, from its seed (an acorn, a pine cone, a maple key…) through sprout, sapling and young
 * tree to its own grown tree; dry when it dried. All stages share the grown trees' grass disc.
 */
internal fun treeStageArt(stage: Int, kind: String, dry: Boolean): Int = when {
    dry -> R.drawable.unrot_tree_dry
    stage >= TreeRuns.LAST_STAGE -> treeKindArt(kind)
    else -> treeGrowArt(kind)[stage.coerceAtLeast(0)]
}

/** A kind's seed, sprout, sapling and young tree. */
private fun treeGrowArt(kind: String): IntArray = when (kind) {
    "pine" -> intArrayOf(R.drawable.unrot_tree_pine_seed, R.drawable.unrot_tree_pine_sprout, R.drawable.unrot_tree_pine_sapling, R.drawable.unrot_tree_pine_young)
    "cherry" -> intArrayOf(R.drawable.unrot_tree_cherry_seed, R.drawable.unrot_tree_cherry_sprout, R.drawable.unrot_tree_cherry_sapling, R.drawable.unrot_tree_cherry_young)
    "maple" -> intArrayOf(R.drawable.unrot_tree_maple_seed, R.drawable.unrot_tree_maple_sprout, R.drawable.unrot_tree_maple_sapling, R.drawable.unrot_tree_maple_young)
    "olive" -> intArrayOf(R.drawable.unrot_tree_olive_seed, R.drawable.unrot_tree_olive_sprout, R.drawable.unrot_tree_olive_sapling, R.drawable.unrot_tree_olive_young)
    "lemon" -> intArrayOf(R.drawable.unrot_tree_lemon_seed, R.drawable.unrot_tree_lemon_sprout, R.drawable.unrot_tree_lemon_sapling, R.drawable.unrot_tree_lemon_young)
    TreeRuns.WILLOW -> intArrayOf(R.drawable.unrot_tree_willow_seed, R.drawable.unrot_tree_willow_sprout, R.drawable.unrot_tree_willow_sapling, R.drawable.unrot_tree_willow_young)
    else -> intArrayOf(R.drawable.unrot_tree_oak_seed, R.drawable.unrot_tree_oak_sprout, R.drawable.unrot_tree_oak_sapling, R.drawable.unrot_tree_oak_young)
}

/**
 * How big today's tree stands in the jar, as a share of the jar. Every stage's painting stands on
 * the same grass disc as the grown tree, so the size stays put and the plant grows in the picture.
 */
internal fun treeStageSize(stage: Int, dry: Boolean): Float = if (dry) .40f else .44f

/**
 * The tree's size right now: it grows a little every minute, from this stage's size toward the
 * next one's, so nothing jumps when a stage arrives. [minute] is the minute of the day.
 */
internal fun treeLiveSize(stage: Int, minute: Int, dayEndHour: Int, dry: Boolean): Float {
    val s = stage.coerceIn(0, TreeRuns.LAST_STAGE)
    val from = treeStageSize(s, dry)
    if (dry || s == 0 || minute < dayEndHour * 60) return from
    val start = TreeRuns.stageHour(s) * 60
    val end = if (s < TreeRuns.LAST_STAGE) TreeRuns.stageHour(s + 1) * 60 else 24 * 60
    val part = ((minute - start).toFloat() / (end - start).coerceAtLeast(1)).coerceIn(0f, 1f)
    // the full tree keeps filling out a touch until the day ends
    val to = if (s < TreeRuns.LAST_STAGE) treeStageSize(s + 1, false) else from + .025f
    return from + (to - from) * part
}

/** "Lemon seed", "Lemon sprout", "Young lemon tree", "Lemon tree", "Dry cherry". */
@Composable
internal fun treePlaqueWords(stage: Int, kind: String, dry: Boolean): String {
    val locale = appLocale()
    val name = stringResource(treeKindName(kind)).lowerInSentence(locale)
    val words = when {
        dry -> stringResource(R.string.tr_plaque_dry, name)
        else -> when (stage.coerceIn(0, TreeRuns.LAST_STAGE)) {
            0 -> stringResource(R.string.tr_plaque_seed, name)
            1 -> stringResource(R.string.tr_plaque_sprout, name)
            2 -> stringResource(R.string.tr_plaque_sapling, name)
            3 -> stringResource(R.string.tr_plaque_young, name)
            else -> stringResource(R.string.tr_plaque_full, name)
        }
    }
    return words.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
}

/** "9 am", "1 pm", "midnight", or "13:00" on a 24-hour phone. */
internal fun treeHourWords(context: Context, hour: Int): String {
    val h = Math.floorMod(hour, 24)
    if (h == 0) return context.getString(R.string.tr_midnight)
    val locale = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: java.util.Locale.ENGLISH
    val time = java.time.LocalTime.of(h, 0)
    // German reads the hour as "21 Uhr" in every sentence it lands in ("um 21 Uhr").
    if (isGermanUi()) return time.format(java.time.format.DateTimeFormatter.ofPattern("H 'Uhr'", java.util.Locale.GERMAN))
    return if (android.text.format.DateFormat.is24HourFormat(context)) time.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm", locale))
        else time.format(java.time.format.DateTimeFormatter.ofPattern("h a", locale)).lowercase(locale)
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
    chips: List<String> = emptyList(),
    link: String? = null,
    onLink: () -> Unit = {},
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
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = if (chips.isEmpty()) 26.dp else 14.dp)
                )
                if (chips.isNotEmpty()) @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class) androidx.compose.foundation.layout.FlowRow(
                    Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chips.forEach { chip ->
                        Text(chip, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = TGoldHi,
                            maxLines = 1,
                            modifier = Modifier.background(Color.White.copy(alpha = .07f), androidx.compose.foundation.shape.CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
                UnrotGoldButton(gold, Modifier.width(290.dp), onClick = onGold)
                if (stone != null) UnrotStoneButton(stone, Modifier.width(290.dp).padding(top = 10.dp), onClick = onStone)
                if (link != null) Box(
                    Modifier.padding(top = 6.dp).heightIn(min = 48.dp)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onLink).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text(link, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = Color(0xFFA9A399), textAlign = TextAlign.Center) }
            }
        }
    }
}

/** "Today's tree has dried": shown once, right after the person said adult content got through. */
@Composable
internal fun UnrotSlipMoment(slip: UnrotTrees.Slip, onBreathe: () -> Unit, onNote: () -> Unit, onShield: () -> Unit, onDismiss: () -> Unit) {
    UnrotTreeMoment(
        art = R.drawable.unrot_tree_dry,
        title = stringResource(R.string.tr_slip_title),
        body = stringResource(R.string.tr_slip_body) + (if (slip.planted > 0) " " + pluralStringResource(R.plurals.tr_slip_safe, slip.planted, slip.planted) else ""),
        chips = listOfNotNull(
            // One slip restarts the day; a second within the window restarts the streak (StreakFire).
            if (slip.zalla && slip.run > 0) pluralStringResource(R.plurals.uf_chip_kept, slip.run, slip.run)
            else if (!slip.zalla) stringResource(R.string.uf_chip_restart) else null,
            if (slip.planted > 0) pluralStringResource(R.plurals.tr_chip_trees, slip.planted, slip.planted) else null,
            pluralStringResource(R.plurals.tr_chip_dry, slip.dry, slip.dry)
        ),
        gold = stringResource(R.string.tr_slip_breathe), onGold = { onDismiss(); onBreathe() },
        stone = stringResource(R.string.tr_slip_note), onStone = { onDismiss(); onNote() },
        link = stringResource(R.string.tr_slip_close), onLink = { onDismiss(); onShield() },
        dim = true, onDismiss = onDismiss
    )
}

/** The day's stages by the clock, opened by tapping the jar: what is reached, where the tree is, when each comes. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun UnrotTreeStagesSheet(forest: TreeRuns.Forest, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val at = UnrotTrees.stage(context)
    val end = UnrotTrees.dayEndHour(context)
    val planted = TreeRuns.LAST_STAGE + 1
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = scheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 28.dp)) {
            Text(stringResource(R.string.tr_stages_title), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 25.sp, lineHeight = 30.sp),
                modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.tr_stages_body), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, lineHeight = 21.sp),
                color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
            for (i in 0..planted) {
                val dry = forest.todayDry
                val got = !dry && i < at; val now = !dry && i == at
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).drawBehind {
                        val x = 13.dp.toPx(); val cy = size.height / 2f
                        if (i > 0) drawLine(if (got || now) TGold else Color.White.copy(alpha = .12f), Offset(x, 0f), Offset(x, cy), strokeWidth = 2.dp.toPx())
                        if (i < planted) drawLine(if (got) TGold else Color.White.copy(alpha = .12f), Offset(x, cy), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                        if (now) drawCircle(TGold.copy(alpha = .22f), 11.dp.toPx(), Offset(x, cy))
                        if (got || now) drawCircle(if (now) TGoldHi else TGold, 6.dp.toPx(), Offset(x, cy))
                        else { drawCircle(Color(0xFF141415), 6.dp.toPx(), Offset(x, cy)); drawCircle(Color.White.copy(alpha = .25f), 6.dp.toPx(), Offset(x, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())) }
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (i == planted) stringResource(R.string.tr_stage_planted) else stringResource(treeStageName(i)), modifier = Modifier.padding(start = 38.dp).weight(1f),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (got || now) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = .75f))
                    Text(
                        when {
                            now -> stringResource(R.string.ut_stages_here)
                            i == 0 -> stringResource(R.string.tr_stages_morning)
                            i == planted -> stringResource(R.string.tr_stages_day_end, treeHourWords(context, end))
                            else -> treeHourWords(context, TreeRuns.stageHour(i))
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = if (now) TGold else scheme.onSurfaceVariant
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null, modifier = Modifier.size(34.dp))
                Text(stringResource(R.string.tr_stages_rule, TreeRuns.GREAT_RUN), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = scheme.onSurface, modifier = Modifier.weight(1f))
            }
        }
    }
}
