package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.DnsVpnService
import app.hisn.android.FocusSession
import app.hisn.android.GlassMoments
import app.hisn.android.R
import app.hisn.android.StepIns
import app.hisn.core.GlassState
import app.hisn.core.HonestStart
import app.hisn.core.VisualHealth
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle

/*
 * Unrot's Today, as the phone prototype draws it (design/unrot-phone-prototype-2026-11-24, "Today"):
 * the glass alone on the dark, its stage, one running count of clean time, the next stage, three
 * small numbers, four round tools, one line about adult content, Today's three, and Help now fixed
 * under the thumb. It answers three questions: is it working, how am I doing, what do I do now.
 *
 * Unrot only. Everything the screen shows comes from something the phone records.
 */

/** The prototype's sizes: 18 dp from the screen edge, 9 dp between rows. */
private val Edge = 18.dp

@Composable
internal fun UnrotTodayScreen(
    state: HisnState,
    onOpen: (String) -> Unit,
    onSelectTab: (Int) -> Unit,
    innerPadding: PaddingValues
) {
    val context = LocalContext.current
    val locale = androidx.core.os.ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: java.util.Locale.ENGLISH
    val haptics = rememberHisnHaptics()
    val glass = rememberGlass()

    // Before Unrot → now, read off the main thread, again each time the screen returns.
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { resumes++; onPauseOrDispose { } }
    val wins by produceState<WinsSummary?>(null, resumes, state.personal.day) {
        value = if (Wins.disabled) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { Wins.read(context, state) }.getOrNull()
        }
    }
    // The home-screen widget shows the same time given back as the glass.
    LaunchedEffect(wins?.givenBackMs) { wins?.let { GlassMoments.rememberGiven(context, it.givenBackMs) } }
    val feedToday by produceState<Long?>(null, resumes) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (!Usage.hasAccess(context)) null else {
                    val apps = FeedHistories.feedApps(context, state)
                    Usage.usedTodayAll(context).filterKeys { it in apps }.values.sum()
                }
            }.getOrNull()
        }
    }
    // The clock moves each minute.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(15_000); now = System.currentTimeMillis() } }

    val day = state.personal.day.coerceAtLeast(1)
    val zone = ZoneId.systemDefault()
    val startMs = remember(day, now / 86_400_000L) {
        LocalDate.now(zone).minusDays((day - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
    }
    val brokenAt = remember(GlassUi.version.intValue, resumes) { GlassMoments.brokenAt(context) }
    // Day one counts from the minute the plant was first seen, never from midnight: the first number
    // a new person reads has to be one they earned (HonestStart).
    val plantedAt = remember(day) {
        val prefs = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
        var at = prefs.getLong("plantedAt", 0L)
        if (at == 0L && day == 1) { at = System.currentTimeMillis(); prefs.edit().putLong("plantedAt", at).apply() }
        at
    }
    val cleanSince = HonestStart.cleanSince(startMs, plantedAt, brokenAt)
    val cleanMs = (now - cleanSince).coerceAtLeast(0L)
    val cleanDays = ((now - cleanSince) / 86_400_000L).toInt()
    // The first day: the seed was planted today and the glass has not broken since. Today then speaks
    // to a new person: minutes since planting, stage 1 of 7, and what tonight brings (design/…-core/day1.html).
    val firstDay = day == 1 && plantedAt > 0L && cleanSince == plantedAt
    // Ahead of the hard hours, and what today's time is for (UnrotAhead.kt). One card at a time takes the
    // place under the growth line: setup first, then the hard hours, then the morning question.
    val todayDate = LocalDate.now(zone)
    var aheadTick by remember { mutableIntStateOf(0) }
    val hardPeak = remember(resumes) { runCatching { app.hisn.android.HardHoursNudge.peakStart(context) }.getOrDefault(-1) }
    val minuteOfDay = remember(now) { java.time.LocalTime.now().let { it.hour * 60 + it.minute } }
    val planToday = remember(resumes, aheadTick) { Ahead.plan(context, todayDate) }
    val purposeToday = remember(resumes, aheadTick, todayDate) { Ahead.purpose(context, todayDate) }
    // The one tree under the glass and the forest behind it (TreeRuns): its day, its stage, and the trees planted or dried.
    val forest = remember(plantedAt, GlassUi.version.intValue, resumes, todayDate) { UnrotTrees.read(context, day) }

    val panes = unrotAdultPanes(state)
    // Today's gold ring: written each time Today is looked at, shown around the plaque (UnrotRings).
    RecordRings(panes.isNotEmpty() && panes.all { it })
    val ringToday = remember(resumes, UnrotRings.version.intValue) { UnrotRings.today(context) }
    val seedKinds = remember(forest, UnrotSeeds.version.intValue) { UnrotSeeds.runKinds(context) }
    // The website filter's own pane, by its key, so the order of Shield's list can change freely.
    val sitesClosed = unrotShieldPanes(state, onOpen = {}).firstOrNull { it.key == "sites" }?.on == true
    val closed = panes.count { it }
    val stepsLeft = setupStepsLeft(state)
    val cracked = glass.look == GlassState.Look.CRACKED
    val crackedAt = remember(GlassUi.version.intValue, cracked) { GlassMoments.crackedAt(context) }
    val crackedClock = remember(crackedAt, locale) {
        if (crackedAt <= 0L) "" else Instant.ofEpochMilli(crackedAt).atZone(zone).toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm", locale))
    }
    val night = UnrotMood.quietNow.value && !cracked && glass.look != GlassState.Look.BROKEN
    // Keeps the quiet-hours colour current, as the old hero did, while this is the only glass on screen.
    QuietWatch(state.appSchedule)
    // They wait only while adult sites can still open: closing those comes before everything else.
    val hourCard = (stepsLeft == 0 || sitesClosed) && !cracked && !night && glass.look != GlassState.Look.BROKEN &&
        app.hisn.core.HardHour.offer(hardPeak, minuteOfDay, planToday != null)
    val askPurpose = (stepsLeft == 0 || sitesClosed) && !hourCard && !cracked && !firstDay && day >= 2 && purposeToday == null && glass.look != GlassState.Look.BROKEN
    // Day one, until a breath is finished: the first leaf takes the card's place under the stage line.
    // Not while adult sites can still open (that setup card comes first) nor over the hard-hours card.
    val breathedToday = remember(resumes) { runCatching { (StepIns.day(context, LocalDate.now())[StepIns.BREATHED] ?: 0) > 0 }.getOrDefault(false) }
    val firstLeaf = firstDay && !breathedToday && !cracked && glass.look != GlassState.Look.BROKEN && !hourCard &&
        !(stepsLeft > 0 && !sitesClosed)
    // The evening question, when the person turned it on (You): after 20:00, once a day or on Sundays.
    val eveningAsk = remember(now / 60_000L, resumes, UnrotEvening.version.intValue) { UnrotEvening.due(context) } &&
        forest.currentDay > 0 && !cracked && glass.look != GlassState.Look.BROKEN

    val givenBack = wins?.givenBackMs ?: 0L
    // The plant grows on water: time given back weighed against the person's own usual day, clean
    // days, and acts (GlassGrowth). The time given back itself stays what it is, for Progress.
    val water = remember(wins, resumes, state.personal.day) { GlassWater.read(context, state.personal.day, wins) }
    LaunchedEffect(water.total) { GlassMoments.rememberWater(context, water.total) }
    // The jar, its line and its plaque follow the tree's day, not the old water (GlassWater stays for the widget).
    val stage = forest.stage()
    val treeDay = forest.currentDay
    val before = wins?.base?.feedMs ?: 0L
    val backToday = if (before > 0L && feedToday != null) (before - feedToday!!).coerceAtLeast(0L) else null
    val trees = remember(wins, glass.look) {
        wins?.let { w -> woodTrees(w, GlassMoments.brokenDay(context)).count { !it.today && !it.dry } } ?: (day - 1)
    }

    var waterPulse by remember { mutableIntStateOf(0) }
    var stagesOpen by rememberSaveable { mutableStateOf(false) }
    var reachedStage by rememberSaveable { mutableIntStateOf(-1) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // One dewdrop on the glass for each pause taken today.
    val pausesToday = remember(resumes) { runCatching { StepIns.day(context, LocalDate.now())[StepIns.BREATHED] ?: 0 }.getOrDefault(0) }
    var more by rememberSaveable { mutableStateOf(false) }
    var hard by rememberSaveable { mutableStateOf(false) }
    var instead by rememberSaveable { mutableStateOf(false) }
    var checkIn by rememberSaveable { mutableStateOf(false) }
    var eveningNo by rememberSaveable { mutableStateOf(false) }
    if (eveningNo) UnrotHardMomentSheet(state, onDismiss = { eveningNo = false }, confirmFirst = true, onBroke = { UnrotEvening.answer(context) })
    if (instead) UnrotInsteadSheet(state, onDismiss = { instead = false })
    if (checkIn) CheckInDialog(onDismiss = { checkIn = false })
    if (hard) UnrotHardMomentSheet(state, onDismiss = { hard = false })
    if (stagesOpen) UnrotTreeStagesSheet(forest) { stagesOpen = false }
    if (reachedStage >= 0) UnrotTreeMoment(
        art = treeGlassArt(reachedStage), kicker = stringResource(R.string.um_new_stage),
        title = stringResource(R.string.ut_grew, stringResource(treeStageName(reachedStage))),
        body = stringResource(R.string.tr_reached_body, treeDay),
        gold = stringResource(R.string.um_see_plant), onGold = { reachedStage = -1 }, onDismiss = { reachedStage = -1 }
    )
    // The willow morning and a tree planted alive: each said once, when the phone sees it happen.
    var willowOpen by rememberSaveable { mutableStateOf(false) }
    var plantedOpen by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(forest.currentStart, forest.currentDay) {
        val events = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
        if (forest.currentDay == 1 && forest.currentKind == app.hisn.core.TreeRuns.WILLOW &&
            events.getLong("willowSeen", Long.MIN_VALUE) != forest.currentStart) {
            events.edit().putLong("willowSeen", forest.currentStart).apply()
            willowOpen = true; haptics.confirm()
        }
    }
    LaunchedEffect(forest.safeTrees) {
        val events = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
        val seen = events.getInt("seenSafeTrees", -1)
        if (seen != forest.safeTrees) events.edit().putInt("seenSafeTrees", forest.safeTrees).apply()
        if (seen >= 0 && forest.safeTrees > seen) { plantedOpen = app.hisn.core.TreeRuns.SAFE_DAYS; haptics.celebrate() }
    }
    if (willowOpen) UnrotTreeMoment(
        art = R.drawable.unrot_tree_willow,
        title = stringResource(R.string.tr_willow_title), body = stringResource(R.string.tr_willow_body),
        gold = stringResource(R.string.tr_willow_start), onGold = { willowOpen = false }, onDismiss = { willowOpen = false }
    )
    if (plantedOpen > 0) UnrotTreeMoment(
        art = treeKindArt(forest.trees.lastOrNull { it.safe }?.let { UnrotSeeds.kindOf(seedKinds, it.start, it.kind) } ?: "oak"),
        title = stringResource(R.string.tr_planted_title), body = stringResource(R.string.tr_planted_body, plantedOpen),
        gold = stringResource(R.string.tr_planted_see), onGold = { plantedOpen = 0; onSelectTab(UNROT_TAB_PROGRESS) },
        onDismiss = { plantedOpen = 0 }
    )
    if (more) UnrotTodayMoreSheet(
        onDismiss = { more = false },
        onBreathe = state::openPause,
        onHard = { hard = true },
        onTab = onSelectTab,
        onOpen = onOpen,
        onInstead = { instead = true },
        onCheckIn = { checkIn = true }
    )

    val scheme = MaterialTheme.colorScheme
    val gold = scheme.primary
    val muted = scheme.onSurfaceVariant
    val card = scheme.surfaceContainer

    Box(Modifier.fillMaxSize().padding(innerPadding)) {
        LazyColumn(
            Modifier.fillMaxSize(), state = listState,
            contentPadding = PaddingValues(start = Edge, end = Edge, top = 4.dp, bottom = 172.dp)
        ) {
            // Header: the small gold date line, the title, and the five panes as a tiny dome.
            item(key = "top") { EnterRise(0) {
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        val date = LocalDate.now(zone)
                        Text(
                            date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale)),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            color = muted, maxLines = 1,
                            modifier = Modifier.padding(top = 14.dp).semantics { heading() }
                        )
                    }
                    val label = when {
                        cracked -> stringResource(R.string.ut_chip_cracked)
                        stepsLeft > 0 -> setupStepsLeftLabel(stepsLeft)
                        closed == panes.size -> stringResource(R.string.ut_chip_closed)
                        else -> stringResource(R.string.ut_chip_open, panes.size - closed)
                    }
                    Box(Modifier.padding(top = 2.dp).tourTarget("shield")) {
                        if (stepsLeft > 0 && !cracked) {
                            val total = remember(state) { unrotSetupSteps(state).size }.coerceAtLeast(1)
                            val part = grow((total - stepsLeft).toFloat() / total, 250)
                            val ringGold = gold
                            Box(
                                // 48 dp to touch; the ring itself is still drawn at 44 dp.
                                Modifier.size(48.dp).clip(CircleShape)
                                    .clickable(role = Role.Button, onClickLabel = label) { haptics.tap(); onSelectTab(1) }
                                    .semantics { contentDescription = label }
                                    .padding(2.dp)
                                    .drawBehind {
                                        val w = 3.5.dp.toPx(); val inset = w / 2 + 2.dp.toPx()
                                        val arc = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
                                        val at = androidx.compose.ui.geometry.Offset(inset, inset)
                                        drawArc(Color.White.copy(alpha = .10f), 0f, 360f, false, at, arc, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
                                        drawArc(ringGold, -90f, 360f * part, false, at, arc,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                                    },
                                contentAlignment = Alignment.Center
                            ) { Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null, colorFilter = OpenShieldFilter, alpha = .75f, modifier = Modifier.size(24.dp)) }
                        } else PaneChip(
                            panes = panes, label = label, warn = cracked || stepsLeft > 0 || closed < panes.size, cracked = cracked,
                            onClick = { haptics.tap(); onSelectTab(1) }
                        )
                    }
                }
            } }

            // The glass, alone on the dark with its own light; then its stage and one count.
            item(key = "glass") { EnterRise(1) { Column {
                // Two moments the glass marks, each with a fact behind it: a stage really reached since the
                // last look, and the first time any rule acted. The line stays, so it reads without motion.
                val reduceMotion = LocalReduceMotion.current
                val glassBurst = remember { androidx.compose.animation.core.Animatable(0f) }
                var moment by rememberSaveable { mutableStateOf<String?>(null) }
                val grewText = stringResource(R.string.ut_grew, stringResource(treeStageName(stage)))
                val firstRuleText = stringResource(R.string.ut_first_rule)
                // An act makes today fuller (TreeRuns.fullness); a breath and walking away each say so in their own words.
                val walkedText = stringResource(R.string.tr_act_walked)
                val breathText = stringResource(R.string.tr_act_breath)
                val fullerText = stringResource(R.string.tr_act_fuller)
                LaunchedEffect(stage, cracked) {
                    if (cracked) return@LaunchedEffect
                    val events = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
                    val seen = events.getInt("seenTreeStage", app.hisn.core.GlassEvent.UNSEEN)
                    if (seen != stage) events.edit().putInt("seenTreeStage", stage).apply()
                    if (app.hisn.core.GlassEvent.grew(seen, stage)) {
                        moment = grewText; haptics.celebrate(); reachedStage = stage
                        if (!reduceMotion) { glassBurst.snapTo(1f); glassBurst.animateTo(0f, tween(2400, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                    }
                }
                LaunchedEffect(resumes) {
                    val events = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
                    val acted = runCatching {
                        val counts = app.hisn.android.StepIns.range(context, LocalDate.now(zone).minusDays((day - 1).coerceIn(0, 60).toLong()), LocalDate.now(zone))
                        listOf(app.hisn.android.StepIns.CLOSED, app.hisn.android.StepIns.WALKED, app.hisn.android.StepIns.OPENED, app.hisn.android.StepIns.BREATHED).sumOf { counts[it] ?: 0 }
                    }.getOrDefault(0)
                    if (app.hisn.core.GlassEvent.firstRuleWorked(events.getBoolean("firstRuleMarked", false), acted)) {
                        events.edit().putBoolean("firstRuleMarked", true).apply()
                        moment = firstRuleText; haptics.confirm()
                        events.edit().putInt("seenActs:" + LocalDate.now(zone).toEpochDay(), water.actsToday).apply()
                        if (!reduceMotion) { glassBurst.snapTo(.7f); glassBurst.animateTo(0f, tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                    } else {
                        // An act since the last look watered the plant: say what it gave, once per act.
                        val key = "seenActs:" + LocalDate.now(zone).toEpochDay()
                        val seenActs = events.getInt(key, 0)
                        if (water.actsToday != seenActs) events.edit().putInt(key, water.actsToday).apply()
                        val breathKey = "seenBreaths:" + LocalDate.now(zone).toEpochDay()
                        val seenBreaths = events.getInt(breathKey, 0)
                        if (pausesToday != seenBreaths) events.edit().putInt(breathKey, pausesToday).apply()
                        val walkedNow = runCatching { StepIns.day(context, LocalDate.now(zone))[StepIns.WALKED] ?: 0 }.getOrDefault(0)
                        val walkKey = "seenWalks:" + LocalDate.now(zone).toEpochDay()
                        val seenWalks = events.getInt(walkKey, 0)
                        if (walkedNow != seenWalks) events.edit().putInt(walkKey, walkedNow).apply()
                        if (water.actsToday > seenActs) {
                            moment = when {
                                walkedNow > seenWalks -> walkedText
                                pausesToday > seenBreaths -> breathText
                                else -> fullerText
                            }
                            haptics.confirm()
                            if (!reduceMotion) { glassBurst.snapTo(.6f); glassBurst.animateTo(0f, tween(2200, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                        }
                    }
                }
                val gainText = Wins.short(wins?.yesterdayGainMs ?: 0L)
                val wateredText = stringResource(R.string.ut_water_moment, gainText)
                LaunchedEffect(waterPulse) {
                    if (waterPulse == 0) return@LaunchedEffect
                    moment = wateredText; haptics.celebrate()
                    if (!reduceMotion) { glassBurst.snapTo(1f); glassBurst.animateTo(0f, tween(2200, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                }
                // The jar is the centre of the screen: the count stands above it in the lamp light, growth runs
                // along the ledge it stands on, and its stage is on a small brass plaque (design/…-core/home.html).
                val cfg = LocalConfiguration.current
                val small = (stepsLeft > 0 || hourCard || askPurpose || firstLeaf || eveningAsk) && !cracked
                val jarSize = minOf(cfg.screenWidthDp * (if (small) .70f else 1.08f), (cfg.screenHeightDp - (if (small) 560 else 410)) / .79f).coerceAtLeast(190f).dp
                val jarTop = 86.dp - jarSize * .11f
                val ledgeY = jarTop + jarSize * .885f
                val headerPx = with(androidx.compose.ui.platform.LocalDensity.current) { 60.dp.toPx() }
                val lampOn = remember { androidx.compose.animation.core.Animatable(if (reduceMotion) 1f else 0f) }
                LaunchedEffect(Unit) { if (!reduceMotion) lampOn.animateTo(1f, tween(1500, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                val art = when {
                    night -> R.drawable.unrot_glass_night
                    glass.look == GlassState.Look.CRACKED -> R.drawable.unrot_glass_cracked
                    glass.look == GlassState.Look.GOLD -> R.drawable.unrot_glass_gold
                    glass.look == GlassState.Look.BROKEN -> R.drawable.unrot_glass_broken
                    else -> treeGlassArt(stage)
                }
                val plaque = when {
                    cracked -> stringResource(R.string.ut_stage_cracked, crackedClock)
                    night -> stringResource(R.string.ut_stage_resting)
                    glass.look == GlassState.Look.GOLD -> stringResource(R.string.ut_stage_gold, day)
                    glass.look == GlassState.Look.BROKEN -> stringResource(R.string.ut_stage_broken)
                    else -> stringResource(treeStageName(stage))
                }
                val growPart = app.hisn.core.TreeRuns.part(treeDay).toFloat()
                // the jar answers the hand: it dips when tapped, rocks when nudged, and shifts as the phone tilts
                val jarTouch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val jarPlay = rememberJarPlay(jarTouch)
                val roomTilt = rememberRoomTilt()
                Box(Modifier.fillMaxWidth().height(ledgeY + 40.dp)) {
                    Box(
                        Modifier.align(Alignment.TopCenter).offset(y = jarTop).requiredSize(jarSize).coachTarget("today-plant")
                            // the room stays behind: the jar sinks slower than the page and dims as the page covers it
                            .graphicsLayer {
                                val at = listState.firstVisibleItemIndex; val off = listState.firstVisibleItemScrollOffset
                                val sc = if (reduceMotion) 0f else when (at) { 0 -> off.toFloat(); 1 -> headerPx + off; else -> 4000f }
                                translationY = sc * .46f
                                alpha = ((1f - sc / (520.dp.toPx())).coerceIn(.16f, 1f)) * lampOn.value
                                val k = (1f - sc / (1700.dp.toPx())).coerceAtLeast(.8f); scaleX = k; scaleY = k
                                transformOrigin = TransformOrigin(.5f, .9f)
                            }
                            .roomLedge(((cfg.screenWidthDp.dp - jarSize) / 2).coerceAtLeast(0.dp), night)
                            .jarSway(jarPlay, enabled = !cracked)
                            .clickable(
                                interactionSource = jarTouch,
                                indication = null, role = Role.Button,
                                onClickLabel = stringResource(if (cracked) R.string.ut_help_seal else R.string.tr_stages_open)
                            ) { haptics.tap(); if (cracked) state.openPause() else stagesOpen = true }
                    ) {
                        LiveGlass(
                            art = art, still = cracked, night = night,
                            air = when (glass.look) {
                                GlassState.Look.GOLD -> AIR_GOLD
                                GlassState.Look.BROKEN, GlassState.Look.CRACKED -> AIR_DIM
                                else -> AIR_CLEAR
                            },
                            modifier = Modifier.fillMaxSize(), burst = glassBurst.value, play = jarPlay, tilt = roomTilt
                        )
                        if (!cracked && glass.look != GlassState.Look.BROKEN) DewDrops(pausesToday, Modifier.fillMaxSize())
                    }
                    Column(Modifier.align(Alignment.TopCenter).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (cracked) {
                            val left = (glass.sealLeftMs / 1000L).coerceAtLeast(0L)
                            val desc = stringResource(R.string.fxt_seal_desc,
                                pluralStringResource(R.plurals.fxt_minutes, (left / 60).toInt(), (left / 60).toInt()),
                                pluralStringResource(R.plurals.fxt_seconds, (left % 60).toInt(), (left % 60).toInt()))
                            Text(
                                "%d:%02d".format(locale, left / 60, left % 60),
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFFFD9BD),
                                modifier = Modifier.clearAndSetSemantics { contentDescription = desc }
                            )
                            Text(stringResource(R.string.ut_seal_left), style = MaterialTheme.typography.bodyMedium, color = muted)
                        } else {
                            // The tree's day is the number; a break day shows the new seed waiting for tomorrow.
                            TreeDayCount(treeDay)
                            Text(
                                when {
                                    treeDay <= 0 -> stringResource(R.string.tr_new_seed_line)
                                    forest.daysToSafe() == 0 -> stringResource(R.string.tr_line_planted_tomorrow)
                                    else -> pluralStringResource(R.plurals.tr_until_safe, forest.daysToSafe(), forest.daysToSafe())
                                },
                                style = MaterialTheme.typography.bodyMedium, color = muted
                            )
                        }
                    }
                    if (!cracked) LedgeLine(growPart, Modifier.align(Alignment.TopCenter).offset(y = ledgeY - 5.dp))
                    // A gold ring round the plaque while today is so far a ring day: the shield stayed closed.
                    val ringOn = ringToday && !cracked && glass.look != GlassState.Look.BROKEN
                    val ringWords = stringResource(R.string.tr_ring_today)
                    Plaque(plaque, warm = cracked, cool = night, modifier = Modifier.align(Alignment.TopCenter)
                        .offset(y = ledgeY + (if (ringOn) 5.dp else 10.dp))
                        .then(if (ringOn) Modifier.semantics { stateDescription = ringWords }
                            .border(1.5.dp, Brush.sweepGradient(listOf(Color(0xFFA57F3E), Color(0xFFF8E8C0), Color(0xFFE7C684), Color(0xFFA57F3E))), RoundedCornerShape(8.dp))
                            .padding(horizontal = 5.dp, vertical = 4.dp) else Modifier))
                }
                moment?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFFF7E6BB),
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 2.dp).riseIn(0))
                }
            } } }

            // The next stage, or while cracked: nothing is lost.
            item(key = "next") { EnterRise(2) {
                Column(Modifier) {
                    if (cracked) {
                        NextCard(warn = true, onClick = { haptics.tap(); state.openPause() }) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(R.string.ut_nothing_lost), style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp))
                                Text(
                                    if (cleanDays > 0) pluralStringResource(R.plurals.ut_seal_body, cleanDays, cleanDays)
                                    else stringResource(R.string.ut_seal_body_new),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = muted
                                )
                            }
                        }
                    } else {
                        val linkNatural = remember { intArrayOf(0) }
                        Text(
                            // The stage and the next one by day; on the 30th day, that it is planted alive tomorrow.
                            // How full today is rides on the same line, so the tools below keep their place.
                            if (forest.daysToSafe() == 0 && treeDay > 0) stringResource(R.string.tr_planted_tomorrow)
                            else stringResource(R.string.tr_stage_next, stringResource(treeStageName(stage)),
                                stringResource(treeNextName(stage), app.hisn.core.TreeRuns.nextStageDay(treeDay).takeIf { it > 0 } ?: app.hisn.core.TreeRuns.SAFE_DAYS)) +
                                " · " + stringResource(R.string.tr_full_short, (UnrotTrees.fullnessToday(context, wins, feedToday) * 100f).toInt().coerceIn(0, 100)),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = muted, textAlign = TextAlign.Center, maxLines = 1,
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)
                                // A 48 dp touch target laid out at the line's own height, so nothing below moves:
                                // the outer layout keeps the text's natural height, the inner one grows the target.
                                .layout { m, c ->
                                    val p = m.measure(c.copy(minHeight = 0))
                                    val h = linkNatural[0].coerceIn(0, p.height).coerceIn(c.minHeight, c.maxHeight)
                                    layout(p.width, h) { p.place(0, (h - p.height) / 2) }
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { haptics.tap(); onSelectTab(UNROT_TAB_PROGRESS) }
                                .layout { m, c ->
                                    val p = m.measure(c.copy(minHeight = 0))
                                    linkNatural[0] = p.height
                                    val h = maxOf(p.height, 48.dp.roundToPx()).coerceIn(c.minHeight, c.maxHeight)
                                    layout(p.width, h) { p.place(0, (h - p.height) / 2) }
                                }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            } }

            // The forest behind the glass, once a tree has left it: safe trees and every clean day, one tap from Forest.
            if (forest.trees.isNotEmpty()) item(key = "forest") { EnterRise(2) {
                UnrotRow(
                    icon = R.drawable.unrot_3d_leaf,
                    title = if (forest.safeTrees > 0) pluralStringResource(R.plurals.tr_forest_safe, forest.safeTrees, forest.safeTrees)
                        else stringResource(R.string.tr_forest_title),
                    body = pluralStringResource(R.plurals.tr_clean_days_all, forest.cleanDays, forest.cleanDays),
                    modifier = Modifier.padding(top = 10.dp)
                ) { haptics.tap(); onSelectTab(UNROT_TAB_PROGRESS) }
            } }

            // Setup first, until it is done; a milestone when one is due.
            if (firstLeaf) item(key = "first-leaf") { EnterRise(0) {
                FirstLeafCard(onBreathe = { haptics.nav(); state.openPause() }, modifier = Modifier.padding(top = 2.dp))
            } }
            if (stepsLeft > 0 && !hourCard && !askPurpose && !firstLeaf) item(key = "setup") { EnterRise(0) {
                // While the website filter is off the card names the risk, the app's first job, not "setup".
                UnrotSetupCompact(state, Modifier.padding(top = 2.dp), risk = !sitesClosed && !cracked) { haptics.tap(); onOpen("closeglass") }
            } }
            if (hourCard) item(key = "hard-hour") { EnterRise(0) {
                HardHourCard(hardPeak, app.hisn.core.HardHour.minutesTo(hardPeak, minuteOfDay), Modifier.padding(top = 2.dp)) { haptics.nav(); onOpen("hardhour") }
            } }
            if (askPurpose) item(key = "purpose") { EnterRise(0) {
                val gain = wins?.yesterdayGainMs ?: 0L
                // Choosing waters the plant too: the morning is one act, not two.
                fun water() {
                    val events = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
                    if (gain >= 60_000L && events.getLong("wateredDay", -1L) != todayDate.toEpochDay()) {
                        events.edit().putLong("wateredDay", todayDate.toEpochDay()).apply(); waterPulse++
                    }
                }
                PurposeAsk(gain, Modifier.padding(top = 2.dp),
                    onPick = { key -> haptics.confirm(); Ahead.setPurpose(context, key); water(); aheadTick++ },
                    onSkip = { haptics.tap(); Ahead.setPurpose(context, Ahead.SKIP); water(); aheadTick++ })
            } }
            // "Was today clean?", one quiet card above the tools. "Not today" asks once more before the tree dries.
            if (eveningAsk) item(key = "evening") { EnterRise(0) {
                EveningQuestionCard(
                    onYes = { haptics.confirm(); UnrotEvening.answer(context) },
                    onNo = { haptics.tap(); eveningNo = true },
                    modifier = Modifier.padding(top = 10.dp)
                )
            } }
            // Four round tools.
            item(key = "tools") { EnterRise(4) {
                val focusLeft = remember(now) { (FocusSession.until(context) - now).coerceAtLeast(0L) }
                ToolShelf(Modifier.padding(top = 18.dp).tourTarget("pause").coachTarget("today-tools")) {
                    ShelfTool(R.drawable.unrot_3d_pause, stringResource(R.string.ut_breathe)) { haptics.nav(); state.openPause() }
                    ShelfTool(
                        R.drawable.unrot_3d_target,
                        if (focusLeft > 0L) stringResource(R.string.today_tool_focus_left, Wins.short(focusLeft)) else stringResource(R.string.today_tool_focus),
                        lit = focusLeft > 0L
                    ) { haptics.nav(); FocusRequest.open.value = true }
                    ShelfTool(R.drawable.unrot_3d_notebook, stringResource(R.string.ut_tool_notes)) { haptics.nav(); onOpen("notes") }
                    ShelfTool(R.drawable.unrot_3d_dial, stringResource(R.string.today_tool_more)) { haptics.nav(); more = true }
                }
            } }
            // One line worth coming back for, only when the phone has the fact behind it.
            if (!cracked) item(key = "return") { EnterRise(3) {
                val schedule = state.appSchedule
                val clock = java.time.LocalDateTime.now()
                val minuteNow = clock.hour * 60 + clock.minute
                val quietStarts = schedule.enabled && !night && schedule.startMinute > minuteNow &&
                    runCatching { schedule.activeAt(schedule.startMinute, clock.dayOfWeek) }.getOrDefault(false)
                val walked = remember(resumes) {
                    val y = LocalDate.now(zone).minusDays(1)
                    runCatching { app.hisn.android.StepIns.range(context, y, y)[app.hisn.android.StepIns.WALKED] ?: 0 }.getOrDefault(0)
                }
                val gain = wins?.yesterdayGainMs ?: 0L
                val line: Pair<Int, String>? = when {
                    quietStarts -> R.drawable.unrot_3d_moon to stringResource(R.string.today_quiet_soon,
                        "%02d:%02d".format(schedule.startMinute / 60, schedule.startMinute % 60), Wins.short((schedule.startMinute - minuteNow) * 60_000L))
                    walked > 0 -> R.drawable.unrot_3d_wave to pluralStringResource(R.plurals.ut_return_walked, walked, walked)
                    gain >= 60_000L -> R.drawable.unrot_3d_hourglass to stringResource(R.string.ut_return_back, Wins.short(gain))
                    else -> null
                }
                // Day one has no yesterday to water with: say what tonight brings instead.
                if (firstDay && line == null) TodaySlab(R.drawable.unrot_3d_leaf, stringResource(R.string.ut_tonight_title),
                    stringResource(R.string.ut_tonight_body), Modifier.padding(top = 10.dp)) { haptics.tap(); onSelectTab(UNROT_TAB_PROGRESS) }
                if (line != null) TodaySlab(line.first, line.second, null, Modifier.padding(top = 10.dp)) { haptics.tap(); onSelectTab(if (quietStarts) 2 else UNROT_TAB_PROGRESS) }
                // The plan for tonight's hard hours, said back; the morning after, that it was made.
                if (planToday != null && planToday != Ahead.SKIP) TodaySlab(R.drawable.unrot_3d_moon, stringResource(R.string.ah_planned_title), planWords(planToday),
                    Modifier.padding(top = 10.dp), onClick = null)
                else if (remember(resumes) { Ahead.planned(context, todayDate.minusDays(1)) }) {
                    val nights = remember(resumes) { Ahead.nights(context) }
                    TodaySlab(R.drawable.unrot_3d_moon, stringResource(R.string.ah_last_night), pluralStringResource(R.plurals.ah_nights, nights, nights),
                        Modifier.padding(top = 10.dp), onClick = null)
                }
                // What today's time is for, once chosen; tapping it asks again.
                if (purposeToday != null && purposeToday != Ahead.SKIP) TodaySlab(Ahead.purposeIcon(purposeToday),
                    stringResource(R.string.ah_for_set, stringResource(UnrotAnswers.insteadTitle(purposeToday)).lowercase(locale)), stringResource(R.string.ah_for_set_body),
                    Modifier.padding(top = 10.dp)) { haptics.tap(); Ahead.setPurpose(context, null); aheadTick++ }
                // The morning ritual: yesterday's real gain, poured once a day.
                if (gain >= 60_000L && !askPurpose) {
                    val events = remember { context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE) }
                    val todayKey = LocalDate.now(zone).toEpochDay()
                    var watered by remember(todayKey) { mutableStateOf(events.getLong("wateredDay", -1L) == todayKey) }
                    TodaySlab(
                        R.drawable.unrot_3d_hourglass,
                        if (watered) stringResource(R.string.ut_watered, Wins.short(gain)) else stringResource(R.string.ut_water_title, Wins.short(gain)),
                        stringResource(if (watered) R.string.ut_watered_body else R.string.ut_water_body),
                        Modifier.padding(top = 10.dp),
                        onClick = if (watered) null else ({ events.edit().putLong("wateredDay", todayKey).apply(); watered = true; waterPulse++ })
                    )
                }
            } }



            // One line about adult content; not while the setup card above already says the same thing.
            if (!(stepsLeft > 0 && !sitesClosed && !cracked)) item(key = "adult") { EnterRise(5) {
                val title = when {
                    cracked -> stringResource(R.string.ut_adult_cracked, crackedClock)
                    closed == panes.size -> stringResource(R.string.ut_adult_closed)
                    // the same words as Shield while the website filter is stopped, whatever else is on
                    !app.hisn.core.ShieldVerdict.closed(sitesClosed, closed - (if (sitesClosed) 1 else 0)) -> stringResource(R.string.us_open_sites)
                    else -> pluralStringResource(R.plurals.ut_adult_open, panes.size - closed, panes.size - closed)
                }
                val body = when {
                    cracked -> stringResource(R.string.ut_adult_cracked_body)
                    closed == panes.size -> stringResource(R.string.ut_adult_closed_body, closed, panes.size)
                    else -> stringResource(R.string.ut_adult_open_body)
                }
                UnrotRow(
                    icon = R.drawable.unrot_3d_shield, title = title, body = body,
                    warn = cracked || closed < panes.size,
                    modifier = Modifier.padding(top = 14.dp)
                ) { haptics.tap(); if (cracked) state.openPause() else onSelectTab(1) }
            } }

            item(key = "milestone") { EnterRise(0) {
                var due by remember(state.personal.day) { mutableIntStateOf(MilestoneMemory.due(context, state.personal.day)) }
                if (due > 0) Box(Modifier.padding(top = 10.dp)) {
                    UnrotMilestoneCard(due, state.personal.pauses) { MilestoneMemory.keep(context, due); due = 0 }
                }
            } }

            // Today's three: each tick comes from something the phone records.
            if (!Wins.disabled) item(key = "three") { EnterRise(0) {
                val checked = remember(resumes, CheckIns.version.intValue) { CheckIns.today(context) }
                val paused = remember(resumes) { (StepIns.day(context, LocalDate.now())[StepIns.BREATHED] ?: 0) > 0 }
                val under = before > 0L && feedToday != null && feedToday!! < before
                val done = listOf(checked != null, paused, under).count { it }
                // On the first day, with none done yet, one ring is lit and the other two wait: one step, not three.
                val lead = firstDay && done == 0
                Column(Modifier.tourTarget("day")) {
                    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                        Text(stringResource(R.string.three_title), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                            modifier = Modifier.weight(1f).semantics { heading() })
                        Text(if (lead) stringResource(R.string.ut_three_lead) else stringResource(R.string.ut_three_count, done), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = muted)
                    }
                    Row(
                        Modifier.fillMaxWidth().unrotFrame(RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(card).padding(horizontal = 6.dp, vertical = 16.dp)
                    ) {
                        ThreeRing(R.drawable.unrot_3d_tick, checked != null,
                            checked?.let { stringResource(checkInMoodName(it.first)) } ?: stringResource(R.string.ut_three_checkin), lead = lead) { haptics.tap(); checkIn = true }
                        ThreeRing(R.drawable.unrot_3d_pause, paused, stringResource(R.string.ut_three_pause), wait = lead) { haptics.tap(); state.openPause() }
                        ThreeRing(R.drawable.unrot_3d_hourglass, under, wait = lead, label =
                            if (before > 0L && feedToday != null) stringResource(R.string.ut_three_under_body, Wins.short(feedToday!!), Wins.short(before))
                            else stringResource(R.string.ut_three_under)) { haptics.tap(); onSelectTab(UNROT_TAB_PROGRESS) }
                    }
                }
            } }
        }

        // Help, fixed under the thumb.
        HelpBar(
            sealing = cracked,
            onHelp = { haptics.nav(); state.openPause() },
            onHard = { haptics.tap(); hard = true },
            modifier = Modifier.align(Alignment.BottomCenter).coachTarget("today-help")
        )
    }
}

/** The check-in's mood word ("Tired, then better" in the prototype is the person's own day). */
private fun checkInMoodName(mood: Int): Int = when (mood.coerceIn(0, 4)) {
    0 -> R.string.checkin_mood_0
    1 -> R.string.checkin_mood_1
    2 -> R.string.checkin_mood_2
    3 -> R.string.checkin_mood_3
    else -> R.string.checkin_mood_4
}

/** "Saturday" within the last week, "12 Nov" before that. */
private fun sinceWords(ms: Long, locale: java.util.Locale): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val days = java.time.temporal.ChronoUnit.DAYS.between(date, LocalDate.now(zone))
    return if (days in 1..6) date.dayOfWeek.getDisplayName(JTextStyle.FULL, locale)
    else date.format(DateTimeFormatter.ofPattern("d MMM", locale))
}

/** Sets [UnrotMood.quietNow] from the quiet-hours rule, each minute, as the old glass hero did. */
@Composable
private fun QuietWatch(quiet: app.hisn.core.DailyAppSchedule?) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); tick++ } }
    val resting = remember(quiet, tick) {
        val t = java.time.LocalTime.now()
        quiet != null && runCatching { quiet.activeAt(t.hour * 60 + t.minute, LocalDate.now().dayOfWeek) }.getOrDefault(false)
    }
    androidx.compose.runtime.SideEffect { UnrotMood.quietNow.value = resting }
}

/** The counted panes, closed or open, exactly as Shield's ring shows them. */
@Composable
internal fun unrotAdultPanes(state: HisnState): List<Boolean> = unrotShieldPanes(state, onOpen = {}).filter { !it.support }.map { it.on }

/** Unrot's own mark: the five panes of the glass as a tiny dome. Closed is gold, open an amber outline. */
@Composable
internal fun PaneChip(panes: List<Boolean>, label: String, warn: Boolean, cracked: Boolean, onClick: () -> Unit) {
    val gold = MaterialTheme.colorScheme.primary
    val amber = Color(0xFFF2A65A)
    val desc = stringResource(R.string.ut_chip_desc, label)
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .height(34.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF353535), Color(0xFF242424))), CircleShape)
                .border(1.dp, Color.White.copy(alpha = .07f), CircleShape)
                .padding(start = 10.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(width = 28.dp, height = 17.dp)) {
                val heights = floatArrayOf(9f, 13f, 15f, 13f, 9f)
                val w = 4.dp.toPx(); val gap = 2.dp.toPx()
                val base = size.height - 3.dp.toPx()
                heights.forEachIndexed { i, hh ->
                    val h = hh.dp.toPx()
                    val left = i * (w + gap)
                    val tl = androidx.compose.ui.geometry.Offset(left, base - h)
                    val sz = androidx.compose.ui.geometry.Size(w, h)
                    val r = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                    if (panes.getOrElse(i) { false }) {
                        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFE19A), gold), startY = base - h, endY = base), tl, sz, r)
                    } else {
                        drawRoundRect(amber, tl, sz, r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
                    }
                }
                drawRect(Color(0xFF8D8472), androidx.compose.ui.geometry.Offset(0f, base + 1.dp.toPx()),
                    androidx.compose.ui.geometry.Size(5 * w + 4 * gap, 2.dp.toPx()))
                if (cracked) {
                    val p = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * .6f, 0f); lineTo(size.width * .5f, size.height * .33f)
                        lineTo(size.width * .64f, size.height * .53f); lineTo(size.width * .53f, size.height)
                    }
                    drawPath(p, Color(0xFF1F1F1F), style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
                }
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (warn) Color(0xFFFFC58A) else Color(0xFFF3EAD6), maxLines = 1
            )
        }
    }
}

/**
 * The painted jar, melting into the page on every side: it breathes, the lamp glows, gold motes
 * rise. Still while cracked. With Reduce Motion on, nothing moves.
 */
@Composable
private fun LiveGlass(art: Int, still: Boolean, night: Boolean, air: Int, modifier: Modifier = Modifier, burst: Float = 0f,
    play: JarPlay? = null, tilt: androidx.compose.runtime.State<androidx.compose.ui.geometry.Offset>? = null) {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "glass")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (night) 6000 else 3500, easing = LinearEasing), RepeatMode.Reverse), label = "jar")
    val lamp by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2500, easing = LinearEasing), RepeatMode.Reverse), label = "lamp")
    val b = if (reduce || still) 0f else breath
    val l = if (reduce) .5f else lamp
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        // The jar mirrored in the polished ledge: the same painting, turned over at the ledge line and fading out.
        if (LocalDarkTheme.current) Image(
            painterResource(art), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    scaleY = -1f; transformOrigin = TransformOrigin(.5f, .885f); alpha = .30f
                    // the reflection leans the other way and slides against the jar, as on a polished top
                    rotationZ = -(play?.sway?.value ?: 0f) * 7f
                    translationX = -(tilt?.value?.x ?: 0f) * 3.dp.toPx()
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Transparent, .66f to Color.Transparent, .885f to Color.Black, .886f to Color.Transparent, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn
                    )
                    drawRect(
                        Brush.horizontalGradient(0f to Color.Transparent, .26f to Color.Black, .74f to Color.Black, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn
                    )
                }
        )
        androidx.compose.animation.Crossfade(targetState = art, animationSpec = tween(if (reduce) 0 else 900), label = "glass art") { res ->
            Image(
                painterResource(res), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        val dip = play?.dip?.value ?: 0f
                        scaleX = 1f + b * .012f + burst * .035f + dip * .022f; scaleY = 1f + b * .018f + burst * .05f - dip * .034f
                        // pivot on the jar's base, so a nudge rocks it instead of sliding it
                        transformOrigin = TransformOrigin(.5f, .885f)
                        rotationZ = (play?.sway?.value ?: 0f) * 7f
                        val lean = tilt?.value ?: androidx.compose.ui.geometry.Offset.Zero
                        translationX = lean.x * 7.dp.toPx(); translationY = lean.y * 4.dp.toPx()
                    }
                    .drawWithContent {
                        drawContent()
                        // An oval fade that reaches nothing at the edge, so the painting never shows a box.
                        drawRect(
                            Brush.radialGradient(
                                0f to Color.Black, .5f to Color.Black, .78f to Color.Black.copy(alpha = .45f), 1f to Color.Transparent,
                                center = androidx.compose.ui.geometry.Offset(size.width * .5f, size.height * .51f),
                                radius = size.minDimension * .5f
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            )
        }
        // The lamp: a warm glow that rises and falls over the glass.
        Box(Modifier.fillMaxSize().drawBehind {
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFF5E1B0).copy(alpha = ((if (still) .06f else .10f) + l * .06f + burst * .42f).coerceAtMost(.7f)), Color.Transparent),
                    center = lampAt(tilt), radius = size.width * (.45f + burst * .12f)
                ),
                radius = size.width * (.45f + burst * .12f), center = lampAt(tilt)
            )
        })
        if (!reduce) GlassAir(night, Modifier.fillMaxSize(), mood = air)
    }
}

/** Where the lamp's glow falls on the glass: it slides against the phone's lean, as a highlight does on a dome. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.lampAt(tilt: androidx.compose.runtime.State<androidx.compose.ui.geometry.Offset>?): androidx.compose.ui.geometry.Offset {
    val lean = tilt?.value ?: androidx.compose.ui.geometry.Offset.Zero
    return androidx.compose.ui.geometry.Offset(size.width * .5f - lean.x * 16.dp.toPx(), size.height * .4f - lean.y * 10.dp.toPx())
}

/** "Day 12": the tree's day in Fraunces, as the clean count was drawn; "A new seed" on the day the glass broke. */
@Composable
private fun TreeDayCount(day: Int) {
    Text(
        if (day > 0) stringResource(R.string.tr_day, day) else stringResource(R.string.tr_new_seed),
        style = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = if (day > 0) 50.sp else 40.sp, lineHeight = 54.sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp,
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFDF7), Color(0xFFEDE6D8)))),
        textAlign = TextAlign.Center, maxLines = 1,
        modifier = Modifier.padding(top = 2.dp).semantics { heading() }
    )
}

/** "3d 14h 22m": Fraunces numbers, the units small and muted. */
@Composable
private fun CleanClock(ms: Long, compact: Boolean = false) {
    val minutes = ms / 60_000L
    val d = minutes / (24 * 60); val h = (minutes / 60) % 24; val m = minutes % 60
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val unit = SpanStyle(fontSize = 19.sp, brush = androidx.compose.ui.graphics.SolidColor(muted), fontWeight = FontWeight.Normal, letterSpacing = 0.sp, fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
    val ud = stringResource(R.string.glass_unit_d); val uh = stringResource(R.string.glass_unit_h); val um = stringResource(R.string.glass_unit_m)
    val desc = stringResource(R.string.fxt_clock_desc,
        pluralStringResource(R.plurals.fxt_days, d.toInt(), d.toInt()),
        pluralStringResource(R.plurals.fxt_hours, h.toInt(), h.toInt()),
        pluralStringResource(R.plurals.fxt_minutes, m.toInt(), m.toInt()))
    val still = LocalReduceMotion.current
    androidx.compose.animation.AnimatedContent(
        targetState = minutes,
        transitionSpec = {
            if (still) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            else (androidx.compose.animation.fadeIn(tween(520)) + androidx.compose.animation.slideInVertically(tween(520)) { it / 4 }) togetherWith
                (androidx.compose.animation.fadeOut(tween(320)) + androidx.compose.animation.slideOutVertically(tween(320)) { -it / 4 })
        },
        label = "clean count"
    ) { shown ->
    val d = shown / (24 * 60); val h = (shown / 60) % 24; val m = shown % 60
    Text(
        buildAnnotatedString {
            // compact (the first day): no "0d 0h" in front of minutes that were only just earned
            if (!compact || d > 0) { append(d.toString()); withStyle(unit) { append(ud) }; append("  ") }
            if (!compact || d > 0 || h > 0) { append(h.toString()); withStyle(unit) { append(uh) }; append("  ") }
            append(m.toString()); withStyle(unit) { append(um) }
        },
        style = MaterialTheme.typography.displayLarge.copy(fontSize = 50.sp, lineHeight = 54.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp,
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFDF7), Color(0xFFEDE6D8)))),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics { contentDescription = desc }
    )
    }
}

@Composable
private fun NextCard(warn: Boolean, onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp)
            .touchLift(interaction, 0.975f, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (warn) Modifier.border(1.5.dp, Color(0x80F2A65A), shape) else Modifier)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(start = if (warn) 16.dp else 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A thin gold line for how far along something is. */
@Composable
private fun GoldBar(part: Float) {
    val gold = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (part > 0f) Box(
            Modifier.fillMaxWidth(part).height(5.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(gold.copy(alpha = .8f).compositeOver(Color(0xFF6A4A00)), gold)))
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SmallTile(value: String, label: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 22.sp), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** A well in the colour of the moment, lit gold from above, so the black-and-gold object stands out. */
@Composable
internal fun ObjectWell(res: Int, size: Dp, art: Dp, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    val scheme = MaterialTheme.colorScheme
    val raised = scheme.surfaceContainerHigh
    val gold = scheme.primary
    Box(
        Modifier.size(size).clip(shape)
            .background(
                // a plate lit from above: no outline, a faint warm light where the object stands
                Brush.radialGradient(
                    0f to gold.copy(alpha = .20f).compositeOver(raised),
                    .7f to gold.copy(alpha = .05f).compositeOver(raised),
                    1f to raised,
                    center = androidx.compose.ui.geometry.Offset.Unspecified
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(res), contentDescription = null, modifier = Modifier.size(art))
    }
}

@Composable
private fun RoundTool3D(res: Int, label: String, lit: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        Modifier.width(76.dp).touchLift(interaction, 0.92f).clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(if (lit) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier) {
            ObjectWell(res, 60.dp, 40.dp)
        }
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A row as on the Mac: an object, a bold line, a quiet line, and a chevron. */
@Composable
internal fun UnrotRow(icon: Int, title: String, body: String, warn: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth().touchLift(interaction, 0.975f, shape).then(if (warn) Modifier else Modifier.unrotFrame(shape)).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (warn) Modifier.border(1.dp, Brush.verticalGradient(listOf(Color(0xB3F2A65A), Color(0x33F2A65A))), shape) else Modifier)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ObjectWell(icon, 36.dp, 28.dp, RoundedCornerShape(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = if (warn) 2 else 1, overflow = TextOverflow.Ellipsis)
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (warn) 2 else 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ThreeItem(icon: Int, done: Boolean, title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            ObjectWell(icon, 32.dp, 24.dp, RoundedCornerShape(9.dp))
            if (done) Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(14.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("✓", fontSize = 9.sp, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Help now under the thumb, and the hard moment beside it. While cracked it says Breathe to seal it. */
@Composable
private fun HelpBar(sealing: Boolean, onHelp: () -> Unit, onHard: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val gold = scheme.primary
    // the page fades out under the bar, so nothing reads half-covered behind the two buttons
    Column(modifier.fillMaxWidth()
        .background(Brush.verticalGradient(0f to Color.Transparent, .16f to scheme.background.copy(alpha = .92f), .3f to scheme.background, 1f to scheme.background))
        .padding(top = 44.dp).padding(horizontal = Edge), horizontalAlignment = Alignment.CenterHorizontally) {
        val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).touchLift(interaction, 0.975f)
                .drawBehind {
                    // the button's own warm light on the page under it
                    drawOval(Brush.radialGradient(listOf(gold.copy(alpha = .20f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height), radius = size.width * .46f),
                        topLeft = androidx.compose.ui.geometry.Offset(size.width * .04f, size.height * .55f), size = androidx.compose.ui.geometry.Size(size.width * .92f, size.height * .9f))
                }
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFF8E8C0), Color(0xFFE4C079), Color(0xFFC59A4F))))
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .7f), Color.Transparent)), CircleShape)
                .goldSheen()
                .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = onHelp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Image(painterResource(R.drawable.unrot_3d_lifebuoy), contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(if (sealing) R.string.ut_help_seal else R.string.ut_help_now),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold), color = Color(0xFF1C1404))
        }
        Box(
            Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onHard).padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.ut_hard_title), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = scheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

/**
 * "Had a hard moment": three honest answers. Stopped cracks the glass (a breath seals it), through
 * breaks it (what was given back stays), a strong pull goes straight to Breathe. No one sees this.
 */
@Composable
internal fun UnrotHardMomentSheet(state: HisnState, onDismiss: () -> Unit, confirmFirst: Boolean = false, onBroke: () -> Unit = {}) {
    val context = LocalContext.current
    // [confirmFirst]: the evening question's "Not today" opens straight on the same confirm.
    var confirmThrough by remember { mutableStateOf(confirmFirst) }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.ut_hard_title), style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.ut_hard_body), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
            // Drying a tree takes two taps: one slip of the finger must not cost a tree of many days.
            if (confirmThrough) {
                Text(stringResource(R.string.tr_confirm_body), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 6.dp))
                HardOption(R.drawable.unrot_3d_flash, stringResource(R.string.tr_confirm_yes)) {
                    // The glass breaks and the tree under it dries; the shell then shows the slip (UnrotTrees.kt).
                    UnrotTrees.broke(context, state.personal.day); GlassUi.changed(); onBroke(); onDismiss()
                }
                HardOption(R.drawable.unrot_3d_hand, stringResource(R.string.tr_confirm_no)) { if (confirmFirst) onDismiss() else confirmThrough = false }
            } else {
                HardOption(R.drawable.unrot_3d_hand, stringResource(R.string.ut_hard_stopped)) {
                    GlassMoments.cracked(context); GlassUi.changed(); onDismiss()
                }
                HardOption(R.drawable.unrot_3d_flash, stringResource(R.string.ut_hard_through)) { confirmThrough = true }
                HardOption(R.drawable.unrot_3d_wave, stringResource(R.string.ut_hard_pull)) {
                    onDismiss(); state.openPause()
                }
            }
        }
    }
}

@Composable
private fun HardOption(icon: Int, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ObjectWell(icon, 36.dp, 28.dp, RoundedCornerShape(10.dp))
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
    }
}

/**
 * More, as the prototype groups it: help first (Help now, Hard moment), then Keep it out, Your
 * time and See it grow, each a round object with its name.
 */
@Composable
internal fun UnrotTodayMoreSheet(
    onDismiss: () -> Unit,
    onBreathe: () -> Unit,
    onHard: () -> Unit,
    onTab: (Int) -> Unit,
    onOpen: (String) -> Unit,
    onInstead: () -> Unit,
    onCheckIn: () -> Unit
) {
    val context = LocalContext.current
    fun then(a: () -> Unit): () -> Unit = { onDismiss(); a() }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.ut_more_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                FirstTile(R.drawable.unrot_3d_wave, stringResource(R.string.ut_help_now), stringResource(R.string.ut_more_help_body), gold = true, then(onBreathe))
                FirstTile(R.drawable.unrot_3d_bulb, stringResource(R.string.ut_more_hard), stringResource(R.string.ut_more_hard_body), gold = false, then(onHard))
            }
            MoreGroup(stringResource(R.string.ut_more_keep_out)) {
                MoreItem(R.drawable.unrot_3d_shield, stringResource(R.string.ut_more_shield), then { onTab(1) })
                MoreItem(R.drawable.unrot_3d_notebook, stringResource(R.string.ut_more_lists), then { onOpen("lists") })
                MoreItem(R.drawable.unrot_3d_lock, stringResource(R.string.ut_more_lock), then { onOpen("lock") })
                MoreItem(R.drawable.unrot_3d_moon, stringResource(R.string.ut_more_quiet), then { onOpen("schedule") })
            }
            MoreGroup(stringResource(R.string.ut_more_your_time)) {
                MoreItem(R.drawable.unrot_3d_target, stringResource(R.string.ut_more_focus), then { FocusRequest.open.value = true })
                MoreItem(R.drawable.unrot_3d_hourglass, stringResource(R.string.ut_more_wait), then {
                    context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
                })
                MoreItem(R.drawable.unrot_3d_dial, stringResource(R.string.ut_more_rules), then { onTab(UNROT_TAB_RULES) })
                MoreItem(R.drawable.unrot_3d_rocket, stringResource(R.string.ut_more_instead), then(onInstead))
            }
            MoreGroup(stringResource(R.string.ut_more_grow)) {
                MoreItem(R.drawable.unrot_3d_leaf, stringResource(R.string.ut_more_woods), then { onTab(UNROT_TAB_PROGRESS) })
                MoreItem(R.drawable.unrot_3d_trophy, stringResource(R.string.ut_more_progress), then { onTab(UNROT_TAB_PROGRESS) })
                MoreItem(R.drawable.unrot_3d_pencil, stringResource(R.string.ut_more_notes), then { onOpen("notes") })
                MoreItem(R.drawable.unrot_3d_tick, stringResource(R.string.ut_more_checkin), then(onCheckIn))
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.FirstTile(icon: Int, title: String, body: String, gold: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
            .background(if (gold) Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f).compositeOver(scheme.primary), scheme.primary))
                else Brush.verticalGradient(listOf(scheme.surfaceContainer, scheme.surfaceContainer)))
            .clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(32.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (gold) scheme.onPrimary else scheme.onSurface)
            Text(body, style = MaterialTheme.typography.bodySmall, color = if (gold) scheme.onPrimary.copy(alpha = .75f) else scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MoreGroup(title: String, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, content = content)
    }
}

@Composable
private fun MoreItem(icon: Int, label: String, onClick: () -> Unit) {
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ObjectWell(icon, 52.dp, 34.dp)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Pulls a piece up into the one above it, and gives the space back, as the prototype's negative margins do. */
private fun Modifier.pullUp(top: Dp = 0.dp, bottom: Dp = 0.dp): Modifier = this.layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val t = top.roundToPx(); val b = bottom.roundToPx()
    layout(p.width, (p.height - t - b).coerceAtLeast(0)) { p.place(0, -t) }
}
