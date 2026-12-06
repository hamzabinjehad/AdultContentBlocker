package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.HonestStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Setup, fourth round, builder B (prototype v120): the starting point, the year, the trees, the apps,
 * how firm, the try, quiet hours, the glass, "instead", the plan and the first tree, brought closer to
 * the approved prototype. Every number on these pages is read from the phone or left out.
 */

// ───────────────────────────── Your starting point ─────────────────────────────

/**
 * "Your starting point": a guess with a slider, and under "Or make it exact" a frosted card. Before
 * usage access the card is only a shape (no digits are drawn, so nothing is invented); once access is
 * on, it clears over 0.8 s into the real week Android keeps: time a day, opens, the longest session and
 * seven bars. [onCleared] runs once when that happens on this page (the reaction line).
 */
@Composable
internal fun ColumnScope.S3Start(
    usageOn: Boolean,
    point: StartingPoint?,
    appsLoaded: Boolean,
    guessMinutes: Int,
    onGuess: (Int) -> Unit,
    onCleared: () -> Unit
) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val context = LocalContext.current
    val ready = usageOn && (point != null || appsLoaded)
    val real = ready && point != null && point.hasData
    val usable = real && HonestStart.usable(point!!.dailyMs)
    // The top number: the real day when the week is real and not too thin, the person's guess otherwise.
    val minutes = if (usable) (point!!.dailyMs / 60_000L).toInt() else guessMinutes.coerceIn(30, 480)
    val days = HonestStart.daysAYear(minutes * 60_000L)
    val shownDays = countUp(days.toLong(), 500)
    var wasLocked by rememberSaveable { mutableStateOf(!usageOn) }
    val clear = remember { Animatable(if (ready) 1f else 0f) }
    LaunchedEffect(ready) {
        if (!ready) { clear.snapTo(0f); if (!usageOn) wasLocked = true; return@LaunchedEffect }
        if (wasLocked) {
            wasLocked = false
            haptics.confirm(); onCleared()
            if (reduce) clear.snapTo(1f) else clear.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        } else clear.snapTo(1f)
    }
    val week by produceState(LongArray(0), real, point) {
        value = if (real) withContext(Dispatchers.IO) {
            runCatching { Usage.dailyForeground(context, point!!.apps.map { it.first }.toSet(), 7) }.getOrDefault(LongArray(0))
        } else LongArray(0)
    }

    Spacer(Modifier.height(12.dp))
    S3Title(stringResource(R.string.s3_start_title), stringResource(R.string.s3_start_title_em))
    if (!usable) S3Sub(stringResource(R.string.s3_start_sub), Modifier.padding(top = 6.dp))
    S3AirAbove()
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        val hm = if (minutes % 60 == 0) stringResource(R.string.s3_start_h, minutes / 60) else stringResource(R.string.s3_start_hm, minutes / 60, minutes % 60)
        Text(stringResource(if (usable) R.string.s3_start_real_day else R.string.s3_start_about_day, hm),
            style = MaterialTheme.typography.displayMedium.storySerif().copy(fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Light),
            color = S3Gold2, textAlign = TextAlign.Center)
        if (days > 0) Text(buildAnnotatedString { append(shownDays.toString()); append(" "); append(stringResource(R.string.s3_start_days)) },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = S3Ink2, modifier = Modifier.padding(top = 6.dp))
    }
    if (!usable) {
        val spoken = stringResource(R.string.s3_start_slider)
        androidx.compose.material3.Slider(
            value = guessMinutes.coerceIn(30, 480).toFloat(),
            onValueChange = { val v = (it / 30f).toInt() * 30; if (v != guessMinutes) { haptics.tick(); onGuess(v) } }, valueRange = 30f..480f,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = S3Gold2, activeTrackColor = S3Gold, inactiveTrackColor = Color(0xFF2A2722)),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).semantics { contentDescription = spoken }
        )
    }
    Text(stringResource(R.string.s3_start_exact), style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = S3Ink2,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
    Box(Modifier.fillMaxWidth().padding(top = 8.dp).s3Lit(20.dp).heightIn(min = 132.dp).padding(18.dp)) {
        val c = clear.value
        if (c < 1f) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - c }.clearAndSetSemantics {}) { FrostedWeek(Modifier.fillMaxSize()) }
            // The pill: what the card will show, and that there is no score.
            Row(Modifier.align(Alignment.Center).graphicsLayer { alpha = 1f - c }.clip(CircleShape).background(Color(0xB309090A))
                .padding(horizontal = 14.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                S3Lock(Modifier.size(13.dp))
                Text(stringResource(R.string.s3_start_lockpill), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = S3Ink)
            }
        }
        if (c > 0f) {
            val blur = ((1f - c) * 4.5f).dp
            Column(Modifier.fillMaxWidth().graphicsLayer { alpha = c }.then(if (blur > 0.2.dp) Modifier.blur(blur) else Modifier)) {
                if (!real) Text(stringResource(R.string.start_empty), style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 17.sp), color = S3Ink2)
                else {
                    Text(Usage.formatDuration(point!!.dailyMs), style = MaterialTheme.typography.displayMedium.storySerif().copy(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Light), color = S3Gold2)
                    Text(stringResource(R.string.s3_start_real_line, point.opensPerDay, Usage.formatDuration(point.longestMs)),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2)
                    if (week.size == 7 && week.any { it > 0 }) WeekBars(week, Modifier.fillMaxWidth().height(46.dp).padding(top = 10.dp), gap = 4.dp)
                }
            }
        }
    }
    S3AirBelow()
}

/** The card before access: the shape of the week, frosted. Bars and a soft bar where the number goes; no digits. */
@Composable
private fun FrostedWeek(modifier: Modifier) {
    Column(modifier.then(Modifier.blur(4.5.dp)).graphicsLayer { alpha = .8f }) {
        Box(Modifier.width(150.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(S3Gold2.copy(alpha = .45f)))
        Box(Modifier.padding(top = 8.dp).width(210.dp).height(10.dp).clip(CircleShape).background(S3Ink3.copy(alpha = .5f)))
        Row(Modifier.fillMaxWidth().height(46.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            listOf(.30f, .44f, .26f, .60f, .80f, .52f, .90f).forEach { h ->
                Box(Modifier.weight(1f).fillMaxHeight(h).clip(RoundedCornerShape(3.dp)).background(S3Gold.copy(alpha = .7f)))
            }
        }
    }
}

/** Seven real days, oldest first; today (the last) in full gold. */
@Composable
internal fun WeekBars(days: LongArray, modifier: Modifier, gap: Dp = 2.dp, barWidth: Dp? = null) {
    val most = (days.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Row(modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, v ->
            val h = (v.toFloat() / most).coerceIn(.1f, 1f)
            Box((if (barWidth != null) Modifier.width(barWidth) else Modifier.weight(1f)).fillMaxHeight(h).clip(RoundedCornerShape(2.dp))
                .background(if (i == days.lastIndex) S3Gold else S3Gold.copy(alpha = .38f)))
        }
    }
}

// ───────────────────────────── The year ─────────────────────────────

/**
 * What a day adds up to: one line, then the number alone, counting up in a very large light serif with
 * a soft gold glow, and the year as 365 dots. The feed days light red, spread across the year as they
 * really fall; then every other one turns gold: what halving it would give back. The same sums as
 * before ([HonestStart.daysAYear]); a light or unknown week shows no big number at all.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.S3Year(name: String, dailyMs: Long, estimate: Boolean, light: Boolean) {
    val n = HonestStart.daysAYear(dailyMs).coerceIn(0, 365)
    val time = Usage.formatDuration(dailyMs)
    if (n < 2 || light) {
        SetupHeader(stringResource(R.string.year_eyebrow), stringResource(R.string.year_light_title, time), body = stringResource(R.string.year_light_body))
        return
    }
    val half = n / 2
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val interval = maxOf(8f, 1400f / n)
    val goldAt = 1900f
    val end = goldAt + half * 30f + 300f
    val t = remember { Animatable(if (reduce) end else 0f) }
    LaunchedEffect(Unit) { if (!reduce) t.animateTo(end, tween(end.toInt(), easing = LinearEasing)) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        kotlinx.coroutines.delay(goldAt.toLong())
        // A light tick as the gold starts, then one on every eighth day turning: never a buzz per dot.
        repeat(half) { j -> if (j % 8 == 0) haptics.tick(); kotlinx.coroutines.delay(30) }
    }
    val now = t.value
    val p = (now / 1400f).coerceIn(0f, 1f)
    val counted = Math.round(n * (1f - (1f - p) * (1f - p) * (1f - p)))
    val lead = when {
        name.isBlank() -> stringResource(if (estimate) R.string.s3_year_lead else R.string.s3_year_lead_real, time)
        else -> stringResource(if (estimate) R.string.s3_year_lead_named else R.string.s3_year_lead_named_real, name, time)
    }
    val spoken = stringResource(R.string.s3_year_spoken, lead, n, half)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken }) {
        Text(lead, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 23.sp), color = S3Ink,
            modifier = Modifier.padding(top = 16.dp).clearAndSetSemantics {})
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics {}) {
            // As large as fits: the number and "days a year" share one line.
            val digits = n.toString().length
            val size = ((maxWidth.value - 128f) / (digits * .5f)).coerceIn(84f, 128f).sp
            Row(verticalAlignment = Alignment.Bottom) {
                Text(counted.toString(), style = MaterialTheme.typography.displayLarge.storySerif().copy(
                    fontSize = size, lineHeight = size * .92f, fontWeight = FontWeight.Light, letterSpacing = (-.045f * size.value).sp,
                    shadow = androidx.compose.ui.graphics.Shadow(S3Gold.copy(alpha = .45f), Offset.Zero, 60f)), color = S3Gold2, maxLines = 1, softWrap = false)
                Text(stringResource(R.string.s3_year_days), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp, fontWeight = FontWeight.Normal),
                    color = S3Ink, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp, bottom = (size.value * .14f).dp))
            }
        }
        val pick = remember(n) { IntArray(n) { ((it + .5f) * 365f / n).toInt().coerceAtMost(364) } }
        val goldSet = remember(n) { pick.filterIndexed { i, _ -> i % 2 == 0 }.take(half) }
        val red = ((now / interval).toInt() + 1).coerceIn(0, n)
        val golds = if (now < goldAt) 0 else (((now - goldAt) / 30f).toInt() + 1).coerceAtMost(half)
        val faded = Color(0x14FFFFFF)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 18.dp).clearAndSetSemantics {}) {
            val gap = 3.5.dp
            val cell = (maxWidth - gap * 20) / 21
            Canvas(Modifier.fillMaxWidth().height(cell * 18 + gap * 17)) {
                val c = cell.toPx(); val g = gap.toPx(); val r = c / 2
                val state = IntArray(365)
                for (i in 0 until red) state[pick[i]] = 1
                for (j in 0 until golds) state[goldSet[j]] = 2
                for (i in 0 until 365) {
                    val at = Offset((i % 21) * (c + g) + r, (i / 21) * (c + g) + r)
                    when (state[i]) {
                        1 -> { drawCircle(S3Ember.copy(alpha = .22f), r * 1.5f, at); drawCircle(S3Ember, r, at) }
                        2 -> { drawCircle(S3Gold.copy(alpha = .25f), r * 1.5f, at); drawCircle(S3Gold, r, at) }
                        else -> drawCircle(faded, r, at)
                    }
                }
            }
        }
        Text(stringResource(R.string.s3_year_each), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = S3Ink3,
            modifier = Modifier.padding(top = 6.dp).clearAndSetSemantics {})
        val goldA by animateFloatAsState(if (now >= goldAt) 1f else 0f, tween(if (reduce) 0 else 600), label = "back")
        FlowRow(Modifier.fillMaxWidth().padding(top = 14.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            YearLegend(n.toString(), stringResource(R.string.s3_year_lost), Color(0xFFFF9A90))
            YearLegend(half.toString(), stringResource(R.string.s3_year_back), S3Gold2, Modifier.graphicsLayer { alpha = goldA })
        }
    }
}

@Composable
private fun YearLegend(number: String, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(number, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp, fontWeight = FontWeight.Normal), color = color)
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = color, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
    }
}

// ───────────────────────────── A tree for every clean day ─────────────────────────────

/**
 * The day in four trees rising in turn (the planted one with a soft gold light), a hairline under them,
 * and one card with the three rules, each one [app.hisn.core.TreeRuns]'s own: a slip dries only that
 * day's tree, a closed page cracks the glass and a breath seals it, and the forest only grows.
 */
@Composable
internal fun S3Lives() {
    val context = LocalContext.current
    val reduce = LocalReduceMotion.current
    S3Title(stringResource(R.string.ob2_lives_title), stringResource(R.string.ob2_lives_mark), Modifier.padding(top = 12.dp))
    val day = listOf(
        Triple(R.drawable.unrot_tree_sapling, 44.dp, stringResource(R.string.ob2_lives_seed)),
        Triple(R.drawable.unrot_tree_olive, 58.dp, stringResource(R.string.ob2_lives_young, treeHourWords(context, app.hisn.core.TreeRuns.stageHour(3)))),
        Triple(R.drawable.unrot_tree_oak, 74.dp, stringResource(R.string.ob2_lives_full, treeHourWords(context, app.hisn.core.TreeRuns.stageHour(4)))),
        Triple(R.drawable.unrot_tree_oak, 74.dp, stringResource(R.string.ob2_lives_planted))
    )
    val art = stringResource(R.string.ob2_lives_art)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = art }) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            day.forEachIndexed { i, (picture, size, label) ->
                val up = remember { Animatable(if (reduce) 1f else 0f) }
                LaunchedEffect(Unit) { if (!reduce) { kotlinx.coroutines.delay(120L + i * 250L); up.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) } }
                Column(Modifier.weight(1f).graphicsLayer { alpha = up.value; translationY = (1f - up.value) * 10.dp.toPx() },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        if (i == day.lastIndex) Box(Modifier.size(size * 1.25f).drawBehind {
                            drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .42f), S3Gold.copy(alpha = .10f), Color.Transparent)))
                        })
                        Image(painterResource(picture), contentDescription = null, modifier = Modifier.size(size))
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp), textAlign = TextAlign.Center,
                        color = if (i == day.lastIndex) S3Gold2 else S3Ink3, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.5.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, S3Gold.copy(alpha = .5f), Color.Transparent))))
    }
    Column(Modifier.fillMaxWidth().s3Lit(20.dp)) {
        val rules = listOf(
            Triple(R.drawable.unrot_tree_dry, stringResource(R.string.ob2_lives_dry), stringResource(R.string.s3_lives_dry_s)),
            Triple(R.drawable.unlure_jar3_cracked, stringResource(R.string.ob2_lives_seal), stringResource(R.string.s3_lives_seal_s)),
            Triple(R.drawable.unrot_tree_pine, stringResource(R.string.ob2_lives_grows), stringResource(R.string.ob2_lives_grows_body, app.hisn.core.TreeRuns.GREAT_RUN))
        )
        rules.forEachIndexed { i, (picture, title, body) ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(S3Edge))
            Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                Image(painterResource(picture), contentDescription = null, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = S3Ink)
                    Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2)
                }
            }
        }
    }
}

// ───────────────────────────── Which apps ─────────────────────────────

/** One app's last seven days, read from Android: time per day (oldest first, today last), the daily average and opens a day. */
internal class S3AppWeek(val days: LongArray, val dailyMs: Long, val opensPerDay: Int)

internal object S3AppUse {
    private const val DAYS = 7
    private const val RESUMED = 1
    private const val PAUSED = 2
    private const val STOPPED = 23
    private const val SAME_SESSION_MS = 5_000L

    /**
     * Per app, the last seven days: daily foreground time from Android's daily totals and opens from its
     * event log (a return within five seconds is the same open, as in [StartingPoints]). Empty without
     * usage access. Nothing is stored.
     */
    fun read(context: android.content.Context, packages: Set<String>): Map<String, S3AppWeek> {
        if (packages.isEmpty() || !Usage.hasAccess(context)) return emptyMap()
        val manager = context.getSystemService(android.app.usage.UsageStatsManager::class.java) ?: return emptyMap()
        val now = System.currentTimeMillis()
        val starts = (0 until DAYS).map { i ->
            java.util.Calendar.getInstance().apply {
                add(java.util.Calendar.DAY_OF_YEAR, -(DAYS - 1 - i))
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val days = packages.associateWith { LongArray(DAYS) }
        starts.forEachIndexed { i, start ->
            val end = if (i == DAYS - 1) now else starts[i + 1]
            runCatching { manager.queryAndAggregateUsageStats(start, end) }.getOrNull()?.forEach { (pkg, stats) ->
                days[pkg]?.let { it[i] = stats.totalTimeInForeground.coerceAtLeast(0L) }
            }
        }
        val opens = HashMap<String, Int>()
        runCatching {
            val events = manager.queryEvents(starts[0], now)
            val event = android.app.usage.UsageEvents.Event()
            var current: String? = null
            var pausedAt = -1L
            while (events.hasNextEvent()) {
                if (!events.getNextEvent(event)) break
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    RESUMED -> {
                        if (pkg == current && pausedAt >= 0 && event.timeStamp - pausedAt < SAME_SESSION_MS) pausedAt = -1L
                        else if (pkg != current || pausedAt >= 0) {
                            current = pkg; pausedAt = -1L
                            if (pkg in packages) opens[pkg] = (opens[pkg] ?: 0) + 1
                        }
                    }
                    PAUSED, STOPPED -> if (pkg == current && pausedAt < 0) pausedAt = event.timeStamp
                }
            }
        }
        return days.mapValues { (pkg, week) -> S3AppWeek(week, week.sum() / DAYS, ((opens[pkg] ?: 0) + DAYS / 2) / DAYS) }
    }
}

/** "34 m" or "1 h 12 m": the prototype's short form. */
internal fun s3Hm(ms: Long): String {
    val m = (ms / 60_000L).toInt()
    return if (m >= 60) "${m / 60} h ${m % 60} m" else "$m m"
}

/**
 * One app on "Which apps": its icon and name, and only with usage access its real week: a "MOST USED"
 * badge on the top one, time a day and opens from the last seven days, and seven small bars.
 */
@Composable
internal fun S3AppRow(pkg: String, label: String, checked: Boolean, week: S3AppWeek?, most: Boolean, onToggle: () -> Unit) {
    val haptics = rememberHisnHaptics()
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = { haptics.tick(); onToggle() })
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppIcon(pkg, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp), color = S3Ink, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (most) Text(stringResource(R.string.s3_apps_most).uppercase(appLocale()),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = .8.sp, fontWeight = FontWeight.SemiBold), color = S3Gold, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(S3Gold.copy(alpha = .12f)).padding(horizontal = 6.dp, vertical = 2.dp))
            }
            if (week != null && week.dailyMs >= 60_000L) Text(
                if (week.opensPerDay > 0) stringResource(R.string.s3_apps_line, s3Hm(week.dailyMs), week.opensPerDay) else stringResource(R.string.s3_apps_line_time, s3Hm(week.dailyMs)),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = S3Ink2, maxLines = 1)
        }
        if (week != null && week.days.any { it > 0 }) WeekBars(week.days, Modifier.height(22.dp), gap = 2.dp, barWidth = 4.dp)
        S3Seal(checked)
    }
}

// ───────────────────────────── How firm ─────────────────────────────

/** The real last seven days of [packages] (empty without usage access), read once off the main thread. */
@Composable
internal fun s3Weeks(packages: Set<String>): Map<String, S3AppWeek> {
    val context = LocalContext.current
    val weeks by produceState<Map<String, S3AppWeek>>(emptyMap(), packages) {
        value = withContext(Dispatchers.IO) { runCatching { S3AppUse.read(context, packages) }.getOrDefault(emptyMap()) }
    }
    return weeks
}

/** "1 h 12 m a day · opened 23×", from the real week. */
@Composable
internal fun S3FirmUseLine(week: S3AppWeek) {
    Text(if (week.opensPerDay > 0) stringResource(R.string.s3_apps_line, s3Hm(week.dailyMs), week.opensPerDay) else stringResource(R.string.s3_apps_line_time, s3Hm(week.dailyMs)),
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2, maxLines = 1)
}

/** A sideways swipe of more than 60 dp moves to the next or the previous app; the arrows do the same. */
@Composable
internal fun Modifier.s3Swipe(at: Int, count: Int, onGo: (Int) -> Unit): Modifier {
    if (count < 2) return this
    val haptics = rememberHisnHaptics()
    val go by rememberUpdatedState(onGo)
    return this.pointerInput(at, count) {
        var dx = 0f
        detectHorizontalDragGestures(
            onDragStart = { dx = 0f },
            onDragEnd = {
                val far = 60.dp.toPx()
                val to = if (dx < -far) at + 1 else if (dx > far) at - 1 else at
                if (to != at && to in 0 until count) { haptics.tick(); go(to) }
            }
        ) { change, amount -> dx += amount; change.consume() }
    }
}

/** A small gold-ringed arrow (‹ or ›), drawn, 36 dp inside a 44 dp touch area. */
@Composable
internal fun S3ArrowButton(back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val label = stringResource(if (back) R.string.s3_firm_prev else R.string.s3_firm_next_app)
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label) { haptics.tick(); onClick() }
            .semantics { contentDescription = label }
            .graphicsLayer { alpha = if (enabled) 1f else .3f },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(36.dp)) {
            val r = size.minDimension / 2
            drawCircle(S3Gold.copy(alpha = .10f), r)
            drawCircle(S3Gold.copy(alpha = .7f), r - 0.75.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
            val w = size.width; val h = size.height; val d = if (back) 1f else -1f
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(w / 2 + d * w * .07f, h * .34f); lineTo(w / 2 - d * w * .09f, h * .5f); lineTo(w / 2 + d * w * .07f, h * .66f)
            }
            drawPath(p, S3Gold2, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

// ───────────────────────────── Try it once, safely ─────────────────────────────

/**
 * The pause screen in a small phone, playing once: the gold flower swells to 1.3 on the in-breath and
 * sinks to 0.8 on the out-breath (4 s each, a soft tick as each begins), the count runs 10 to 0, then
 * the open button unlocks. The words are the real screen's own ([OpenWaitScreen]). The person's picked
 * apps sit above it as chips; a tap on the phone opens the real screen full size. Nothing is blocked.
 */
@Composable
internal fun S3TryPhone(apps: List<String>, labels: Map<String, String>, onFullScreen: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val context = LocalContext.current
    var pickedText by rememberSaveable { mutableStateOf("") }
    // The chosen chip, or the first picked app: never a package the list no longer has.
    val picked = pickedText.takeIf { it in apps } ?: apps.firstOrNull() ?: ""
    var run by remember { mutableIntStateOf(0) }
    val seconds = app.hisn.core.SetupPlan.WAIT_SECONDS
    var left by remember(run, picked) { mutableIntStateOf(seconds) }
    LaunchedEffect(run, picked) {
        left = seconds
        repeat(seconds) { kotlinx.coroutines.delay(1000); left-- ; if (left == 0) haptics.tick() }
    }
    val done = seconds - left
    val breathingIn = (done / 4) % 2 == 0
    LaunchedEffect(run, picked, done / 4) { if (left > 0) haptics.tick() }
    val bloom by animateFloatAsState(if (reduce || left == 0) 1f else if (breathingIn) 1.3f else .8f,
        tween(if (reduce) 0 else 4000, easing = CubicBezierEasing(.45f, 0f, .55f, 1f)), label = "bloom")
    // The real label; the package manager's name if the list has none yet; a sample word only with no app at all.
    val name = labels[picked] ?: remember(picked) {
        runCatching { context.packageManager.let { pm -> pm.getApplicationLabel(pm.getApplicationInfo(picked, 0)).toString() } }.getOrNull()
    } ?: stringResource(R.string.welcome_sample_app)

    S3Title(stringResource(R.string.unrot_setup_try_title), stringResource(R.string.s3_try_em), Modifier.padding(top = 12.dp))
    S3Sub(stringResource(R.string.s3_try_sub))
    if (apps.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        apps.forEach { pkg ->
            val on = pkg == picked
            Row(
                Modifier.clip(CircleShape).background(if (on) Color(0x33E7C684) else Color(0x0FFFFFFF))
                    .drawBehind { drawRoundRect(if (on) S3Gold else S3Edge, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())) }
                    .selectableChip(on) { haptics.tick(); pickedText = pkg; run++ }
                    .heightIn(min = 40.dp).padding(start = 8.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppIcon(pkg, size = 20.dp)
                Text(labels[pkg] ?: pkg, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = if (on) S3Gold2 else S3Ink2, maxLines = 1)
            }
        }
    }
    val full = stringResource(R.string.try_live_full)
    val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val k = ((screenH - 300) / 364f).coerceIn(.72f, 1f)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(164.dp * k, 364.dp * k).clip(RoundedCornerShape(26.dp * k)).background(Color(0xFF060606))
                .drawBehind { drawRoundRect(Color(0x33FFFFFF), cornerRadius = androidx.compose.ui.geometry.CornerRadius(26.dp.toPx() * k), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())) }
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = full) { if (picked.isNotEmpty()) onFullScreen(picked) }
                .semantics { contentDescription = full }
                .padding(horizontal = 10.dp * k, vertical = 14.dp * k),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val fs = { v: Float -> (v * k).sp }
            Row(Modifier.padding(top = 10.dp * k), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (picked.isNotEmpty()) AppIcon(picked, size = 12.dp * k)
                Text(name, style = MaterialTheme.typography.labelSmall.copy(fontSize = fs(8f)), color = S3Ink2, maxLines = 1)
            }
            Text(stringResource(R.string.open_wait_title), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = fs(12.5f), fontWeight = FontWeight.SemiBold),
                color = S3Ink, modifier = Modifier.padding(top = 6.dp * k), maxLines = 1)
            Box(Modifier.padding(top = 12.dp * k).size(112.dp * k), contentAlignment = Alignment.Center) {
                val ring by animateFloatAsState(done / seconds.toFloat(), tween(if (reduce) 0 else 1000, easing = LinearEasing), label = "ring")
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 1.5.dp.toPx(); val r = size.minDimension / 2 - stroke
                    drawCircle(Color.White.copy(alpha = .08f), r, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                    drawArc(S3Gold, -90f, 360f * ring, false, Offset(center.x - r, center.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                Canvas(Modifier.size(62.dp * k).graphicsLayer { scaleX = bloom; scaleY = bloom }) {
                    // the soft glow grows with the breath
                    val glow = ((bloom - .8f) / .5f).coerceIn(0f, 1f)
                    drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .18f + .37f * glow), Color.Transparent), radius = size.minDimension * .9f), size.minDimension * .9f)
                    drawBreathPetals(center, size.minDimension / 2, 1f)
                }
                Text(if (left > 0) left.toString() else "✓", style = MaterialTheme.typography.titleSmall.copy(fontSize = fs(11f), fontWeight = FontWeight.Bold), color = Color(0xFF1C1404))
            }
            Text(stringResource(if (left == 0) R.string.open_wait_done else if (breathingIn) R.string.open_wait_in else R.string.open_wait_out),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = fs(8.5f)), color = if (left == 0) S3Gold2 else S3Ink3, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp * k).semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite })
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(24.dp * k).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFF3DFA8), Color(0xFFC59A4F)))), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.open_wait_close, name), style = MaterialTheme.typography.labelSmall.copy(fontSize = fs(8.5f), fontWeight = FontWeight.Bold), color = Color(0xFF1C1404), maxLines = 1)
            }
            Box(Modifier.padding(top = 6.dp * k).fillMaxWidth().height(22.dp * k).clip(CircleShape).background(Color(0xFF151517)), contentAlignment = Alignment.Center) {
                Text(if (left > 0) androidx.compose.ui.res.pluralStringResource(R.plurals.open_wait_open_in, left, left) else stringResource(R.string.open_wait_open, name),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = fs(8f), fontWeight = FontWeight.SemiBold), color = if (left > 0) Color(0xFF55534F) else S3Ink, maxLines = 1)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.s3_try_caption), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = S3Ink3)
        Text(stringResource(R.string.s3_try_again), style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp), color = S3Gold2,
            modifier = Modifier.clip(CircleShape).clickable(role = androidx.compose.ui.semantics.Role.Button) { haptics.tick(); run++ }
                .heightIn(min = 44.dp).padding(horizontal = 10.dp).wrapContentHeight())
    }
}

/** A chip that is one choice among several. */
private fun Modifier.selectableChip(on: Boolean, onClick: () -> Unit): Modifier =
    this.selectable(selected = on, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)

// ───────────────────────────── Put the glass over it ─────────────────────────────

private val S3FeedCards = listOf(
    Triple(Color(0xFF5A3B2A), Color(0xFF1D120C), Triple("@cityrunner", "84K", "1.2K")),
    Triple(Color(0xFF27405A), Color(0xFF0D1620), Triple("@deepsea.daily", "1.1M", "8K")),
    Triple(Color(0xFF4A2D52), Color(0xFF170D1B), Triple("@late.night.cook", "302K", "4K")),
    Triple(Color(0xFF2F4A33), Color(0xFF0F1A11), Triple("@trailcam", "56K", "910")),
    Triple(Color(0xFF5A4A26), Color(0xFF1C170B), Triple("@fit.in.60", "19K", "402")),
    Triple(Color(0xFF3A3A40), Color(0xFF121214), Triple("@quick.facts", "640K", "6K"))
)
internal const val S3FeedCount = 6

/** The captions and the two tabs of the drawn feed, in the app's language. */
@Composable
internal fun s3FeedWords(): Pair<List<String>, List<String>> = listOf(
    stringResource(R.string.s3_gl_cap1), stringResource(R.string.s3_gl_cap2), stringResource(R.string.s3_gl_cap3),
    stringResource(R.string.s3_gl_cap4), stringResource(R.string.s3_gl_cap5), stringResource(R.string.s3_gl_cap6)
) to listOf(stringResource(R.string.s3_gl_following), stringResource(R.string.s3_gl_for_you), stringResource(R.string.s3_gl_share))

/**
 * A short-video feed, drawn closer to the real thing: a video per card with like, comment and share
 * marks and their counts, the @user and a caption, "Following · For You" on top and the progress line.
 * It cuts to the next video every 1.7 s of [clock] (one unit per card).
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.s3Feed(clock: Float, text: androidx.compose.ui.text.TextMeasurer, words: Pair<List<String>, List<String>>) {
    val w = size.width; val h = size.height
    val card = clock.toInt(); val part = clock - card
    val flick = ((part - .8f) / .2f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    fun label(s: String, size: Float, x: Float, y: Float, alpha: Float = 1f, bold: Boolean = false, center: Boolean = false) {
        val layout = text.measure(s, androidx.compose.ui.text.TextStyle(color = Color.White.copy(alpha = alpha), fontSize = size.toSp(),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal), maxLines = 1, softWrap = false)
        drawText(layout, topLeft = Offset(if (center) x - layout.size.width / 2f else x, y))
    }
    for (i in 0..1) {
        val (top, bottom, meta) = S3FeedCards[(card + i) % S3FeedCards.size]
        val y = (i - flick) * h
        drawRect(Brush.linearGradient(listOf(top, bottom), Offset(w * .2f, y), Offset(w * .8f, y + h * .75f)), Offset(0f, y), androidx.compose.ui.geometry.Size(w, h))
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .16f), Color.Transparent), Offset(w * (.45f + .1f * part), y + h * .42f), w * .5f), w * .5f, Offset(w * (.45f + .1f * part), y + h * .42f))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .6f)), y + h * .6f, y + h), Offset(0f, y + h * .6f), androidx.compose.ui.geometry.Size(w, h * .4f))
        // like, comment, share, each with its count
        val ix = w * .82f; val icon = w * .09f
        listOf(meta.second, meta.third, words.second[2]).forEachIndexed { k, count ->
            val cy = y + h - w * .22f - (2 - k) * w * .19f - icon
            translate(ix, cy) { drawPath(s3FeedMark(k, icon), Color.White) }
            label(count, w * .04f, ix + icon / 2, cy + icon + w * .01f, bold = true, center = true)
        }
        label(meta.first, w * .05f, w * .05f, y + h - w * .19f, bold = true)
        label(words.first[(card + i) % words.first.size], w * .044f, w * .05f, y + h - w * .12f, alpha = .92f)
        if (i == 0) drawRect(Color.White.copy(alpha = .85f), Offset(0f, y + h - h * .008f), androidx.compose.ui.geometry.Size(w * (part / .8f).coerceAtMost(1f), h * .008f))
    }
    // "Following · For You"
    label(words.second[0], w * .05f, w * .36f, w * .09f, alpha = .65f, bold = true, center = true)
    label(words.second[1], w * .05f, w * .66f, w * .09f, bold = true, center = true)
    drawRect(Color.White, Offset(w * .58f, w * .09f + w * .075f), androidx.compose.ui.geometry.Size(w * .16f, w * .006f))
}

/** The three marks at the side of a video: 0 a heart, 1 a speech box, 2 a share arrow, in a [s]-wide square. */
private fun s3FeedMark(kind: Int, s: Float): androidx.compose.ui.graphics.Path = androidx.compose.ui.graphics.Path().apply {
    val u = s / 24f
    when (kind) {
        0 -> { moveTo(12 * u, 20.5f * u); cubicTo(2 * u, 14 * u, 3 * u, 4.5f * u, 8.5f * u, 5 * u); cubicTo(10.5f * u, 5.2f * u, 11.5f * u, 6.5f * u, 12 * u, 7.5f * u)
            cubicTo(12.5f * u, 6.5f * u, 13.5f * u, 5.2f * u, 15.5f * u, 5 * u); cubicTo(21 * u, 4.5f * u, 22 * u, 14 * u, 12 * u, 20.5f * u); close() }
        1 -> { moveTo(4 * u, 4 * u); lineTo(20 * u, 4 * u); lineTo(20 * u, 16 * u); lineTo(9 * u, 16 * u); lineTo(4 * u, 20 * u); close() }
        else -> { moveTo(4 * u, 12 * u); lineTo(20 * u, 4 * u); lineTo(14 * u, 20 * u); lineTo(11 * u, 14 * u); close() }
    }
}

/** Draws the content with its colour taken away by [amount] (0 none, 1 grey). */
internal fun Modifier.s3Desaturate(amount: () -> Float): Modifier = this.drawWithContent {
    val a = amount().coerceIn(0f, 1f)
    if (a <= 0f) { drawContent(); return@drawWithContent }
    val paint = androidx.compose.ui.graphics.Paint().apply {
        colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(1f - a) })
    }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), paint)
        drawContent()
        canvas.restore()
    }
}

/** One light sweeping across the glass of the dome every 4.5 s (in the last part of each turn). */
internal fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.s3DomeGlint(t: Float) {
    drawContent()
    if (t < .55f) return
    val p = (t - .55f) / .45f
    val glass = androidx.compose.ui.geometry.RoundRect(size.width * .10f, size.height * .03f, size.width * .90f, size.height * .80f,
        androidx.compose.ui.geometry.CornerRadius(size.width * .40f, size.width * .40f))
    clipPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(glass) }) {
        val x = size.width * (-.3f + 1.6f * p)
        drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x73FFF8E1), Color.Transparent),
            start = Offset(x - size.width * .15f, 0f), end = Offset(x + size.width * .15f, size.height * .12f)), blendMode = androidx.compose.ui.graphics.BlendMode.Screen)
    }
}

// ───────────────────────────── What you will do instead ─────────────────────────────

/** The person's own "instead" entries are kept in one line, joined by this, so every reader still shows plain words. */
internal const val S3OwnSep = " · "
internal fun s3OwnList(own: String): List<String> = own.split(S3OwnSep).map { it.trim() }.filter { it.isNotEmpty() }

/** The brass objects the person can pick for an own entry, in the prototype's order. */
internal val S3OwnIcons = listOf(
    "pencil" to R.drawable.unlure_obj_pencil, "music" to R.drawable.unlure_obj_music, "shoe" to R.drawable.unlure_obj_shoe,
    "leaf" to R.drawable.unlure_obj_leaf, "sun" to R.drawable.unlure_obj_sun, "star" to R.drawable.unlure_obj_star,
    "people" to R.drawable.unlure_obj_people, "book" to R.drawable.unlure_obj_book, "bolt" to R.drawable.unlure_obj_bolt,
    "heart" to R.drawable.unlure_obj_heart, "map" to R.drawable.unlure_obj_map, "appcam" to R.drawable.unlure_obj_appcam,
    "bulb" to R.drawable.unlure_obj_bulb, "key" to R.drawable.unlure_obj_key, "target" to R.drawable.unlure_obj_target,
    "drop" to R.drawable.unlure_obj_drop, "chat" to R.drawable.unlure_obj_chat, "flag" to R.drawable.unlure_obj_flag
)
private const val S3MaxOwn = 3

/** What each pick gives back over time: one short line each, shown under the chips. */
private fun s3DaysBack(key: String): Int? = when (key) {
    "sleep" -> R.string.s3_back_sleep; "read" -> R.string.s3_back_read; "train" -> R.string.s3_back_train
    "friends" -> R.string.s3_back_friends; "study" -> R.string.s3_back_study; "make" -> R.string.s3_back_make
    "outside" -> R.string.s3_back_outside; "family" -> R.string.s3_back_family; else -> null
}

/**
 * "What will you do instead?": the eight picks, the person's own entries (several, each with a brass
 * object chosen from a strip of eighteen), up to three lines of what the picks give back, and the pause
 * screen's line built live. [ownIcons] holds one icon key per own entry, in order.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.S3InsteadPicks(
    instead: Set<String>, own: String, ownIcons: String,
    onToggle: (String) -> Unit, onOwn: (own: String, icons: String) -> Unit, onAdded: () -> Unit
) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var open by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf(S3OwnIcons.first().first) }
    val locale = appLocale()
    val entries = s3OwnList(own)
    val icons = ownIcons.split(',').let { list -> entries.indices.map { list.getOrNull(it)?.takeIf { k -> S3OwnIcons.any { o -> o.first == k } } ?: "pencil" } }
    S3QuestionCount(7)
    S3Title(stringResource(R.string.s3_instead_title), stringResource(R.string.s3_instead_title_em))
    S3Sub(stringResource(R.string.s3_instead_sub), Modifier.padding(top = 6.dp))
    S3AirAbove()
    FlowRow(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        S3Instead.forEach { (key, art) -> S3Chip(stringResource(UnrotAnswers.insteadTitle(key)), key in instead, art, burst = true) { haptics.tick(); onToggle(key) } }
        // Each own entry is a picked chip with its object; a tap takes it away again.
        entries.forEachIndexed { i, word ->
            S3Chip(word, true, S3OwnIcons.first { it.first == icons[i] }.second) {
                haptics.tick()
                onOwn(entries.filterIndexed { j, _ -> j != i }.joinToString(S3OwnSep), icons.filterIndexed { j, _ -> j != i }.joinToString(","))
            }
        }
        if (entries.size < S3MaxOwn) S3Chip(stringResource(R.string.s3_own), open, outline = !open) { haptics.tick(); open = !open }
    }
    if (open && entries.size < S3MaxOwn) {
        S3Label(stringResource(R.string.s3_own_icon), Modifier.padding(top = 12.dp), color = S3Ink3)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            S3OwnIcons.forEach { (key, art) ->
                val on = key == icon
                val pop = remember { Animatable(1f) }
                LaunchedEffect(on) { if (on && !reduce) { pop.snapTo(.9f); pop.animateTo(1.08f, tween(120)); pop.animateTo(1f, tween(180)) } }
                Box(
                    Modifier.size(52.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.clip(RoundedCornerShape(16.dp))
                        .background(if (on) S3Gold.copy(alpha = .16f) else Color(0x0AFFFFFF))
                        .drawWithContent {
                            drawContent()
                            drawRoundRect(if (on) S3Gold else Color(0x14FFFFFF), cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                        }
                        .selectable(selected = on, role = androidx.compose.ui.semantics.Role.RadioButton) { haptics.tick(); icon = key }
                        .semantics { contentDescription = key },
                    contentAlignment = Alignment.Center
                ) { Image(painterResource(art), contentDescription = null, modifier = Modifier.size(44.dp)) }
            }
        }
        val add = {
            val v = draft.trim().take(40).replace(S3OwnSep.trim(), "")
            if (v.isNotEmpty()) {
                val word = v.replaceFirstChar { it.titlecase(locale) }
                onOwn((entries + word).joinToString(S3OwnSep), (icons + icon).joinToString(","))
                draft = ""; open = false; haptics.tick(); onAdded()
            }
        }
        S3Field(draft, { draft = it }, "", stringResource(R.string.s3_instead_own_hint), max = 40, words = false, modifier = Modifier.padding(top = 4.dp), onDone = add,
            trailing = { S3Chip(stringResource(R.string.s3_add), true) { add() } })
    }
    // What the picks give back, up to three lines, each with a small drawn gold star.
    val backs = S3Instead.map { it.first }.filter { it in instead }.mapNotNull { s3DaysBack(it) }.take(3)
    if (backs.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        backs.forEachIndexed { i, res ->
            Row(Modifier.riseIn(i), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                S3Star(Modifier.size(11.dp))
                Text(stringResource(res), style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 15.sp, lineHeight = 20.sp), color = S3Ink)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    val picks = S3Instead.map { it.first }.filter { it in instead }.map { stringResource(UnrotAnswers.insteadAction(it)) } + entries.map { it.lowercase(appLocale()) }
    val line = if (picks.isEmpty()) stringResource(R.string.s3_instead_pause_empty) else stringResource(R.string.answers_instead_line, picks.take(2).joinToString(" · "))
    S3PauseCard(line, picks.isNotEmpty())
    S3AirBelow()
    Text(stringResource(R.string.s3_last_question), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp))
}

/** A small four-pointed gold star, drawn. */
@Composable
internal fun S3Star(modifier: Modifier = Modifier, color: Color = S3Gold) {
    Canvas(modifier) {
        val w = size.width; val h = size.height; val c = center
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(c.x, 0f); quadraticTo(c.x, c.y, w, c.y); quadraticTo(c.x, c.y, c.x, h); quadraticTo(c.x, c.y, 0f, c.y); quadraticTo(c.x, c.y, c.x, 0f); close()
        }
        drawPath(p, color)
    }
}

// ───────────────────────────── Your plan ─────────────────────────────

/**
 * Hours a week the rules will give back, from the last seven real days, counting only what a rule is
 * sure to take: a daily limit takes the time past it, a closed app takes all of its time. A pause, or a
 * feed closed inside an app that stays open, saves time nobody can measure, so it adds nothing. Null
 * without usage access or when it comes to under an hour.
 */
internal fun s3HoursBack(plan: app.hisn.core.SetupPlan, weeks: Map<String, S3AppWeek>): Int? {
    if (weeks.isEmpty()) return null
    var ms = 0L
    val limit = app.hisn.core.SetupPlan.LIMIT_MINUTES * 60_000L
    plan.apps.forEach { (pkg, strength) ->
        val days = weeks[pkg]?.days ?: return@forEach
        when (strength) {
            app.hisn.core.SetupPlan.Strength.LIMIT -> ms += days.sumOf { (it - limit).coerceAtLeast(0L) }
            app.hisn.core.SetupPlan.Strength.CLOSE -> if (!app.hisn.core.SetupPlan.closesFeedOnly(pkg)) ms += days.sum()
            else -> {}
        }
    }
    val hours = Math.round(ms / 3_600_000.0).toInt()
    return hours.takeIf { it >= 1 }
}

/** The big "N hours a week back, about" line on the plan, counting up once. */
@Composable
internal fun S3HoursBack(hours: Int) {
    val shown = countUp(hours.toLong(), 1400)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(shown.toString(), style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Light), color = S3Gold2)
            Text(stringResource(R.string.s3_plan_back), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = S3Ink2, modifier = Modifier.padding(bottom = 7.dp))
        }
        Text(stringResource(R.string.s3_plan_back_fine), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = S3Ink3)
    }
}

/** A plan row arriving: 220 ms after the one before it, lifting into place with a light tick. */
@Composable
internal fun Modifier.s3RowRise(index: Int): Modifier {
    if (LocalReduceMotion.current) return this
    val haptics = rememberHisnHaptics()
    val up = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        try {
            kotlinx.coroutines.delay(500L + index * 220L)
            haptics.tick()
            up.animateTo(1f, tween(550, easing = CubicBezierEasing(.2f, .8f, .2f, 1f)))
        } finally { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { up.snapTo(1f) } }
    }
    return graphicsLayer { alpha = up.value; translationY = (1f - up.value) * 12.dp.toPx() }
}
