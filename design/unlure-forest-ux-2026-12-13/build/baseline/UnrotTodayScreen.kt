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
import androidx.compose.foundation.layout.wrapContentHeight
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
import app.hisn.android.PlusMoments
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
import kotlinx.coroutines.launch
import androidx.compose.ui.res.imageResource

/** The prototype's sizes: 18 dp from the screen edge. */
private val Edge = 18.dp
private val Amber = Color(0xFFF2A65A)

/*
 * Today, app v2 (design/unrot-app-v2-2026-11-29): one state and one main action. The date and a
 * status word, the jar large in the centre with its title and one line, the day line, then only
 * what the hour asks for: the seed pill in the morning, "Your first day" in the first days, one
 * slim Fix line when protection has a gap, three painted tools, the forest strip and the evening
 * question at night, and the gold Help now under the thumb.
 */
@Composable
internal fun UnrotTodayScreen(
    state: HisnState,
    onOpen: (String) -> Unit,
    onSelectTab: (Int) -> Unit,
    innerPadding: PaddingValues
) {
    val context = LocalContext.current
    // The app's own language, as on every other screen (not the phone's system locale).
    val locale = appLocale()
    val haptics = rememberHisnHaptics()
    val glass = rememberGlass()

    // Read off the main thread, again each time the screen returns.
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { resumes++; onPauseOrDispose { } }
    // Plus's gift card: read again on every return to Today and whenever Plus changes.
    val giftCard = remember(resumes, UnrotPlus.version.intValue) { PlusMoments.giftCardShown(context) }
    val wins by produceState<WinsSummary?>(null, resumes, state.personal.day) {
        value = if (Wins.disabled) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { Wins.read(context, state) }.getOrNull()
        }
    }
    // The home-screen widget and the seed box read the same time given back.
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
    // The first day of the forest is the minute the plant was first seen (UnrotTrees.read).
    remember(day) {
        val prefs = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
        if (prefs.getLong("plantedAt", 0L) == 0L && day == 1) prefs.edit().putLong("plantedAt", System.currentTimeMillis()).apply()
        0
    }
    // Today's tree under the glass and the forest behind it (TreeRuns): a tree a day, growing with the clock.
    val dayEnd = remember(UnrotTrees.dayEndVersion.intValue) { UnrotTrees.dayEndHour(context) }
    val personToday = remember(now / 60_000L, dayEnd) { UnrotTrees.today(context) }
    val todayDate = LocalDate.ofEpochDay(personToday)
    val forest = remember(GlassUi.version.intValue, resumes, personToday, UnrotSeeds.version.intValue) { UnrotTrees.read(context, day) }
    // The streak fire (UnrotStreakFire.kt): the run of clean days, at the top of the screen.
    val fire = remember(GlassUi.version.intValue, resumes, personToday, UnrotFire.version.intValue, UnrotPlus.version.intValue) { UnrotFire.read(context, day) }
    val treeMinute = remember(now / 60_000L) { UnrotTrees.minuteNow(context) }
    val stage = remember(treeMinute, dayEnd) { app.hisn.core.TreeRuns.stageAt(treeMinute, dayEnd) }

    var aheadTick by remember { mutableIntStateOf(0) }
    val hardPeak = remember(resumes) { runCatching { app.hisn.android.HardHoursNudge.peakStart(context) }.getOrDefault(-1) }
    val minuteOfDay = remember(now) { java.time.LocalTime.now().let { it.hour * 60 + it.minute } }
    val planToday = remember(resumes, aheadTick, todayDate) { Ahead.plan(context, todayDate) }
    val purposeToday = remember(resumes, aheadTick, todayDate) { Ahead.purpose(context, todayDate) }

    val panes = unrotShieldPanes(state, onOpen = onOpen).filter { !it.support }
    // A day the shield stays closed all day: written each time Today is looked at (UnrotRings).
    RecordRings(panes.isNotEmpty() && panes.all { it.on })
    val sitesClosed = panes.firstOrNull { it.key == "sites" }?.on == true
    val closed = panes.count { it.on }
    val stepsLeft = setupStepsLeft(state)
    val cracked = glass.look == GlassState.Look.CRACKED
    val broken = glass.look == GlassState.Look.BROKEN
    val crackedAt = remember(GlassUi.version.intValue, cracked) { GlassMoments.crackedAt(context) }
    val crackedClock = remember(crackedAt, locale) {
        if (crackedAt <= 0L) "" else Instant.ofEpochMilli(crackedAt).atZone(zone).toLocalTime().let { clockWords(context, it.hour * 60 + it.minute) }
    }
    val night = UnrotMood.quietNow.value && !cracked && !broken
    // Keeps the quiet-hours colour current while this is the only glass on screen.
    QuietWatch(state.appSchedule)
    val protectedNow = closed == panes.size

    // "Your first day": three small steps, each ticked from what the phone records, for the first three days.
    val breathedEver = remember(resumes) { state.personal.pauses > 0 || runCatching {
        (StepIns.range(context, LocalDate.now(zone).minusDays(6), LocalDate.now(zone))[StepIns.BREATHED] ?: 0) > 0 }.getOrDefault(false) }
    val wroteWhy = remember(resumes, state.personal.reason) { state.personal.reason.isNotBlank() || runCatching { Notes.days(context).isNotEmpty() }.getOrDefault(false) }
    // The person's day count decides; before it is saved (day 0), the forest's first trees do.
    val firstDays = (if (state.personal.day > 0) state.personal.day <= 3 else forest.trees.size < 3) && !(protectedNow && breathedEver && wroteWhy) && !cracked
    // One slim amber line when protection has a gap; while the first-day card asks for the same thing, it waits.
    val gap = !protectedNow && !cracked && !(firstDays && !protectedNow)

    // Ahead of the hard hours, and what today's time is for (UnrotAhead.kt), only once protection is whole.
    val hourCard = protectedNow && !firstDays && !cracked && !night && !broken &&
        app.hisn.core.HardHour.offer(hardPeak, minuteOfDay, planToday != null)
    val askPurpose = protectedNow && !firstDays && !hourCard && !cracked && day >= 2 && purposeToday == null && !broken && stage <= 1
    // The evening question, when the person turned it on (You): in the evening, once a day or on Sundays.
    val eveningAsk = remember(now / 60_000L, resumes, UnrotEvening.version.intValue) { UnrotEvening.due(context) } &&
        !forest.todayDry && !cracked && !broken
    val evening = !cracked && (eveningAsk || stage >= app.hisn.core.TreeRuns.LAST_STAGE || forest.todayDry)

    var stagesOpen by rememberSaveable { mutableStateOf(false) }
    var seedSheet by rememberSaveable { mutableStateOf(false) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // One dewdrop on the glass for each pause taken today.
    val pausesToday = remember(resumes, personToday) { StepIns.today(context)[StepIns.BREATHED] ?: 0 }
    var hard by rememberSaveable { mutableStateOf(false) }
    var eveningNo by rememberSaveable { mutableStateOf(false) }
    // The fourth tool, More: the painted tools in one sheet (BEST-OF-BOTH 9).
    var more by rememberSaveable { mutableStateOf(false) }
    var instead by rememberSaveable { mutableStateOf(false) }
    var checkIn by rememberSaveable { mutableStateOf(false) }
    if (instead) UnrotInsteadSheet(state, onDismiss = { instead = false })
    if (checkIn) CheckInDialog(onDismiss = { checkIn = false })
    if (more) UnrotTodayMoreSheet(
        onDismiss = { more = false },
        onBreathe = state::openPause,
        onHard = { hard = true },
        onTab = onSelectTab,
        onOpen = onOpen,
        onInstead = { instead = true },
        onCheckIn = { checkIn = true }
    )
    // The full tree at 6 pm, or a great tree: the old full-screen celebration, once (BEST-OF-BOTH 13).
    var fullMoment by rememberSaveable { mutableStateOf(false) }
    if (fullMoment) UnrotFullTreeReached(
        kind = forest.todayKind, great = forest.todayGreat(), inARow = forest.inARow + 1,
        plantedAt = treeHourWords(context, dayEnd)
    ) { fullMoment = false }
    if (eveningNo) UnrotHardMomentSheet(state, forest, onDismiss = { eveningNo = false })
    if (hard) UnrotHardMomentSheet(state, forest, onDismiss = { hard = false })
    if (stagesOpen) UnrotTreeStagesSheet(forest) { stagesOpen = false }
    val givenMin = ((wins?.givenBackMs ?: GlassMoments.lastGiven(context)) / 60_000L).coerceAtLeast(0L)
    if (seedSheet) UnrotSeedSheet(forest.todayKind, givenMin, onDismiss = { seedSheet = false },
        onPlant = { kind -> haptics.confirm(); UnrotSeeds.setToday(context, forest.today, kind); seedSheet = false },
        onSeedBox = { seedSheet = false; onOpen("seedbox") })
    // The first open of a new day: the morning planting (UnrotPremium.kt), last night's tree going
    // into the forest, or the willow after a dry day. Never while a hard moment or Help now is open:
    // it waits for the next look at Today.
    var morningOpen by rememberSaveable { mutableStateOf(false) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val hardOpen = hard || eveningNo || cracked || UnrotTrees.slip.value != null || UnrotTrees.pendingSlip.value != null
    // The fire's morning moment comes first: the day up, a rest day used, or the fire gone out.
    val fireDue = remember(fire, UnrotFire.version.intValue) { UnrotFire.due(context, fire) }
    var fireOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(fire.today, hardOpen, resumes, fireDue) {
        if (hardOpen || fireOpen || morningOpen || !fireDue || FireMotion.stillForTests) return@LaunchedEffect
        if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return@LaunchedEffect
        UnrotFire.markSeen(context, fire.today)
        fireOpen = true
    }
    if (fireOpen) UnrotFireMoment(fire, onBreathe = state::openPause, onDismiss = { fireOpen = false })
    // Tapping the pill: the quick look first; "See streak" opens the page (BUILD-v2 2).
    var fireLook by rememberSaveable { mutableStateOf(false) }
    if (fireLook) UnrotFireQuickLook(fire, onDismiss = { fireLook = false }, onSeeStreak = { fireLook = false; onOpen("streak") })
    LaunchedEffect(forest.today, hardOpen, resumes, fireOpen, fireDue) {
        if (hardOpen || morningOpen || fireOpen || fireDue) return@LaunchedEffect
        if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return@LaunchedEffect
        val events = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
        val seen = events.getLong("morningSeen", Long.MIN_VALUE)
        if (seen == forest.today) return@LaunchedEffect
        events.edit().putLong("morningSeen", forest.today).apply()
        // Not on the very first open, and only for a tree that really finished last night.
        if (seen != Long.MIN_VALUE && seen < forest.today && forest.yesterday() != null) morningOpen = true
    }
    if (morningOpen) UnrotMorningCeremony(forest) { morningOpen = false }

    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant

    Box(Modifier.fillMaxSize().padding(innerPadding)) {
        LazyColumn(
            Modifier.fillMaxSize(), state = listState,
            contentPadding = PaddingValues(start = Edge, end = Edge, top = 4.dp, bottom = 172.dp)
        ) {
            // The date, and one word for the protection: Protected, or what can open. It opens Protect.
            item(key = "top") { EnterRise(0) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        LocalDate.now(zone).format(DateTimeFormatter.ofPattern(datePattern("EEE d MMM"), locale)),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                    val word = when {
                        cracked -> stringResource(R.string.ut_chip_cracked)
                        protectedNow -> stringResource(R.string.ut2_protected)
                        // The premium pass: the count itself, "1 of 3 on", beside its little ring.
                        else -> stringResource(R.string.lc_pill_on, closed, panes.size)
                    }
                    FirePill(fire, Modifier.padding(end = 6.dp)) { haptics.tap(); fireLook = true }
                    StatusWord(word, ok = protectedNow && !cracked, on = closed, of = panes.size, modifier = Modifier.tourTarget("shield")) {
                        haptics.tap(); onSelectTab(UNROT_TAB_PROTECT)
                    }
                }
            } }

            // The glass, large in the centre, with its title and one line.
            item(key = "glass") { EnterRise(1) { Column {
                val reduceMotion = LocalReduceMotion.current
                val glassBurst = remember { androidx.compose.animation.core.Animatable(0f) }
                var moment by rememberSaveable { mutableStateOf<String?>(null) }
                val grewText = stringResource(R.string.ut_grew, stringResource(treeStageName(stage)))
                val firstRuleText = stringResource(R.string.ut_first_rule)
                // An act makes today fuller; a breath and walking away each say so in their own words.
                val walkedText = stringResource(R.string.tr_act_walked)
                val breathText = stringResource(R.string.tr_act_breath)
                val fullerText = stringResource(R.string.tr_act_fuller)
                // The stage reached (premium pass, 03): when the clock passes 9, 11, 1 or 6 while Today is
                // open, or on the first look after it passed, the tree cross-fades to its new stage with a
                // burst of light and three gold leaves, the plaque turns, one light haptic. Once per stage
                // per day; it waits for the morning planting to close.
                val leaves = remember { androidx.compose.animation.core.Animatable(0f) }
                // The stage the glass shows: on a first look after a stage passed, the one seen last, until it turns.
                var shownStage by remember(personToday) {
                    val seen = UnrotStageSeen.seen(context, personToday)
                    mutableIntStateOf(if (app.hisn.core.GlassEvent.grew(seen, stage) && !forest.todayDry) seen else stage)
                }
                LaunchedEffect(stage, cracked, morningOpen, personToday) {
                    if (cracked || morningOpen) return@LaunchedEffect
                    val seen = UnrotStageSeen.seen(context, personToday)
                    if (seen != stage) UnrotStageSeen.mark(context, personToday, stage)
                    if (app.hisn.core.GlassEvent.grew(seen, stage) && !forest.todayDry) {
                        // a breath of the old stage first, so the change is seen
                        if (shownStage != stage) kotlinx.coroutines.delay(if (reduceMotion) 0L else 700L)
                        shownStage = stage
                        // The full tree (and a great tree) get the full-screen celebration; other stages change in place.
                        if (stage >= app.hisn.core.TreeRuns.LAST_STAGE) { fullMoment = true; haptics.confirm(); return@LaunchedEffect }
                        moment = grewText; haptics.confirm()
                        if (!reduceMotion) {
                            kotlinx.coroutines.coroutineScope {
                                launch { glassBurst.snapTo(1f); glassBurst.animateTo(0f, tween(2400, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                                launch { leaves.snapTo(0f); kotlinx.coroutines.delay(250); leaves.animateTo(1f, tween(2600, easing = LinearEasing)); leaves.snapTo(0f) }
                            }
                        }
                    } else shownStage = stage
                }
                // While cracked the glass shows the hour's own stage.
                val glassStage = if (cracked) stage else shownStage
                LaunchedEffect(resumes) {
                    val events = context.getSharedPreferences("unrot-glass-events", android.content.Context.MODE_PRIVATE)
                    val acted = runCatching {
                        val counts = StepIns.range(context, LocalDate.now(zone).minusDays((day - 1).coerceIn(0, 60).toLong()), LocalDate.now(zone))
                        listOf(StepIns.CLOSED, StepIns.WALKED, StepIns.OPENED, StepIns.BREATHED).sumOf { counts[it] ?: 0 }
                    }.getOrDefault(0)
                    val acts = UnrotTrees.actsToday(context)
                    val key = "seenActs:$personToday"
                    if (app.hisn.core.GlassEvent.firstRuleWorked(events.getBoolean("firstRuleMarked", false), acted)) {
                        events.edit().putBoolean("firstRuleMarked", true).putInt(key, acts).apply()
                        moment = firstRuleText; haptics.confirm()
                        if (!reduceMotion) { glassBurst.snapTo(.7f); glassBurst.animateTo(0f, tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                    } else {
                        // An act since the last look made today fuller: say which, once per act.
                        val seenActs = events.getInt(key, 0)
                        if (acts != seenActs) events.edit().putInt(key, acts).apply()
                        val breathKey = "seenBreaths:$personToday"
                        val seenBreaths = events.getInt(breathKey, 0)
                        if (pausesToday != seenBreaths) events.edit().putInt(breathKey, pausesToday).apply()
                        val walkedNow = StepIns.today(context)[StepIns.WALKED] ?: 0
                        val walkKey = "seenWalks:$personToday"
                        val seenWalks = events.getInt(walkKey, 0)
                        if (walkedNow != seenWalks) events.edit().putInt(walkKey, walkedNow).apply()
                        if (acts > seenActs) {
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
                // The jar is the centre of the screen: large again, its title over it and the day along its ledge.
                val cfg = LocalConfiguration.current
                // Large, the centre of the screen; a little smaller while a card waits under it, so the card shows.
                val busy = firstDays || gap || eveningAsk || hourCard || askPurpose
                val jarSize = minOf(cfg.screenWidthDp * (if (busy) .80f else 1.0f), (cfg.screenHeightDp - (if (busy) 470 else 400)) / .80f).coerceAtLeast(210f).dp
                // The run of clean days is the fire at the top of the screen now (UnrotStreakFire.kt).
                val titleSpace = 92.dp
                val jarTop = titleSpace - jarSize * .10f
                val ledgeY = jarTop + jarSize * .885f
                val headerPx = with(androidx.compose.ui.platform.LocalDensity.current) { 52.dp.toPx() }
                val lampOn = remember { androidx.compose.animation.core.Animatable(if (reduceMotion) 1f else 0f) }
                LaunchedEffect(Unit) { if (!reduceMotion) lampOn.animateTo(1f, tween(1500, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                // The glass always shows today's own tree at its stage (premium pass, 01); its state is
                // drawn over it: the crack, the gold seal, moonlight at night. A slip shows the dry tree.
                val art = R.drawable.unrot_glass_empty
                val dryNow = forest.todayDry || broken
                val inside = treeStageArt(glassStage, forest.todayKind, dryNow)
                // It grows through the day, minute by minute (treeLiveSize), instead of jumping at each stage.
                val insideSize = treeLiveSize(glassStage, treeMinute, dayEnd, dryNow)
                val crack = when {
                    cracked -> CRACK_WHITE
                    glass.look == GlassState.Look.GOLD -> CRACK_GOLD
                    else -> CRACK_NONE
                }
                val jarTouch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val jarPlay = rememberJarPlay(jarTouch)
                val roomTilt = rememberRoomTilt()
                Box(Modifier.fillMaxWidth().height(ledgeY + 34.dp)) {
                    Box(
                        Modifier.align(Alignment.TopCenter).offset(y = jarTop).requiredSize(jarSize).coachTarget("today-plant")
                            // the room stays behind: the jar sinks slower than the page and dims as the page covers it
                            .graphicsLayer {
                                val at = listState.firstVisibleItemIndex; val off = listState.firstVisibleItemScrollOffset
                                val sc = if (reduceMotion) 0f else when (at) { 0 -> off.toFloat(); 1 -> headerPx + off; else -> 4000f }
                                translationY = sc * .46f
                                alpha = ((1f - sc / (520.dp.toPx())).coerceIn(.16f, 1f)) * lampOn.value
                                // the jar sits a little inside the day arc that wraps it (premium pass, 9 Dec)
                                val k = (1f - sc / (1700.dp.toPx())).coerceAtLeast(.8f) * (if (cracked) 1f else ARC_JAR)
                                scaleX = k; scaleY = k
                                transformOrigin = TransformOrigin(.5f, .62f)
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
                            art = art, inside = inside, insideSize = insideSize, still = cracked, night = night,
                            air = when (glass.look) {
                                GlassState.Look.GOLD -> AIR_GOLD
                                GlassState.Look.BROKEN, GlassState.Look.CRACKED -> AIR_DIM
                                else -> AIR_CLEAR
                            },
                            modifier = Modifier.fillMaxSize(), burst = glassBurst.value, play = jarPlay, tilt = roomTilt,
                            crack = crack, leaves = leaves.value
                        )
                        if (!cracked && !broken) DewDrops(pausesToday, Modifier.fillMaxSize())
                        // Night: a small crescent in the sky over the glass.
                        if (night) NightCrescent(Modifier.align(Alignment.TopEnd).padding(top = jarSize * .12f, end = jarSize * .14f))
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
                            // The title and the plaque line turn with the stage, cross-fading.
                            val title = stringResource(when {
                                forest.todayDry -> R.string.tr_title_dry
                                glassStage <= 0 -> R.string.tr_title_seed
                                glassStage >= app.hisn.core.TreeRuns.LAST_STAGE -> R.string.tr_title_full
                                else -> R.string.tr_title_growing
                            })
                            androidx.compose.animation.Crossfade(title, animationSpec = tween(if (reduceMotion) 0 else 700), label = "title") { TreeDayCount(it) }
                            val sub = todaySubline(context, forest, glassStage, treeMinute, dayEnd, night, broken, glass.look == GlassState.Look.GOLD)
                            androidx.compose.animation.Crossfade(sub, animationSpec = tween(if (reduceMotion) 0 else 700), label = "plaque") {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 2, textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                    // The day as an arc around the jar: 6 am to the day's end, the light at now (premium pass, 9 Dec).
                    if (!cracked) TreeDayArc(treeMinute, dayEnd, dry = forest.todayDry,
                        modifier = Modifier.align(Alignment.TopCenter).offset(y = jarTop).requiredSize(jarSize)
                            .graphicsLayer {
                                val at = listState.firstVisibleItemIndex; val off = listState.firstVisibleItemScrollOffset
                                val sc = if (reduceMotion) 0f else when (at) { 0 -> off.toFloat(); 1 -> headerPx + off; else -> 4000f }
                                translationY = sc * .46f
                                alpha = ((1f - sc / (520.dp.toPx())).coerceIn(.16f, 1f)) * lampOn.value
                            })
                    // Cracked: the moment on a small plaque along the ledge, where the day line was.
                    else if (crackedClock.isNotEmpty()) CrackPlaque(stringResource(R.string.up3_cracked_at, crackedClock),
                        Modifier.align(Alignment.TopCenter).offset(y = ledgeY - 2.dp))
                }
                moment?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFFF7E6BB),
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 2.dp).riseIn(0))
                }
            } } }

            // While cracked: nothing is lost, and how to seal it.
            if (cracked) item(key = "cracked") { EnterRise(2) {
                NextCard(warn = true, onClick = { haptics.tap(); state.openPause() }) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.ut_nothing_lost), style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp))
                        Text(stringResource(R.string.ut2_seal_rule), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = muted)
                    }
                }
            } }

            // Morning: today's seed as one pill; Change opens the seed sheet.
            val canChange = !cracked && stage <= 0 && UnrotSeeds.canChangeToday(context, forest)
            // Plus's gift after "Continue with Free", or the end of a gift month: one card until opened.
            if (giftCard) item(key = "plus-gift") { EnterRise(2) {
                PlusGiftCard(Modifier.padding(top = 10.dp)) { haptics.nav(); onOpen(PlusMoments.ROUTE_GIFT) }
            } }
            // On Free, the weekly card: at most once in seven days, never beside a crack or the gift (UnrotPlusKey.kt).
            if (!giftCard && !cracked) item(key = "plus-week") { PlusWeekCard(Modifier.padding(top = 10.dp)) { onOpen("plus") } }
            if (canChange) item(key = "seed") { EnterRise(2) {
                SeedPill(forest.todayKind, Modifier.padding(top = 4.dp)) { haptics.tap(); seedSheet = true }
            } }

            // "Your first day": three small steps until they are done, for the first three days.
            if (firstDays) item(key = "first-day") { EnterRise(2) {
                FirstDayCard(
                    protection = protectedNow, breathed = breathedEver, wrote = wroteWhy,
                    modifier = Modifier.padding(top = 10.dp),
                    onProtection = { haptics.tap(); if (stepsLeft > 0) onOpen("closeglass") else onSelectTab(UNROT_TAB_PROTECT) },
                    onBreathe = { haptics.nav(); state.openPause() },
                    onWhy = { haptics.tap(); onOpen("personal") }
                )
            } }

            // A gap in protection: one slim amber line with Fix, never a large card.
            if (gap) item(key = "gap") { EnterRise(2) {
                // The website filter first: it is what lets adult sites open.
                val off = panes.firstOrNull { it.key == "sites" && !it.on } ?: panes.firstOrNull { !it.on }
                FixLine(
                    title = stringResource(when (off?.key) {
                        "sites" -> R.string.ut2_gap_t_sites
                        "apps" -> R.string.ut2_gap_t_apps
                        "words" -> R.string.ut2_gap_t_words
                        else -> R.string.ut2_almost
                    }),
                    body = stringResource(if (!sitesClosed) R.string.ut2_gap_sites else R.string.ut2_gap_body),
                    modifier = Modifier.padding(top = 10.dp)
                ) { haptics.tap(); if (stepsLeft > 0) onOpen("closeglass") else onSelectTab(UNROT_TAB_PROTECT) }
            } }

            if (hourCard) item(key = "hard-hour") { EnterRise(2) {
                HardHourCard(hardPeak, app.hisn.core.HardHour.minutesTo(hardPeak, minuteOfDay), Modifier.padding(top = 10.dp)) { haptics.nav(); onOpen("hardhour") }
            } }
            if (askPurpose) item(key = "purpose") { EnterRise(2) {
                PurposeAsk(wins?.yesterdayGainMs ?: 0L, Modifier.padding(top = 10.dp),
                    onPick = { key -> haptics.confirm(); Ahead.setPurpose(context, key); aheadTick++ },
                    onSkip = { haptics.tap(); Ahead.setPurpose(context, Ahead.SKIP); aheadTick++ })
            } }

            // Evening: the forest as one strip, then "How was today?" with two equal answers.
            if (evening && forest.trees.isNotEmpty()) item(key = "forest") { EnterRise(2) {
                ForestStrip(forest, Modifier.padding(top = 10.dp)) { haptics.tap(); onSelectTab(UNROT_TAB_FOREST) }
            } }
            if (eveningAsk) item(key = "evening") { EnterRise(2) {
                EveningQuestionCard(
                    kind = forest.todayKind,
                    dayEnd = treeHourWords(context, dayEnd),
                    onYes = { haptics.confirm(); UnrotEvening.answer(context) },
                    onNo = { haptics.tap(); eveningNo = true },
                    modifier = Modifier.padding(top = 10.dp)
                )
            } }

            // The next real reward (UnrotIdeasUnlock.kt): the next seed by time taken back, else the great tree.
            if (!cracked && !broken) item(key = "next-unlock") { EnterRise(2) {
                val measured = remember(resumes) { runCatching { Usage.hasAccess(context) }.getOrDefault(false) }
                val unlock = cpNextUnlock(forest, givenMin, measured)
                CpNextUnlockStrip(unlock, Modifier.padding(top = 10.dp)) {
                    haptics.tap(); if (unlock.seed) onOpen("seedbox") else onSelectTab(UNROT_TAB_FOREST)
                }
            } }

            // Four distinct jobs: a daily check-in, Focus, a note, and secondary tools.
            // Breathe remains on Help now and on its real goal ring below.
            item(key = "tools") { EnterRise(3) {
                val focusLeft = remember(now) { (FocusSession.until(context) - now).coerceAtLeast(0L) }
                ToolShelf(Modifier.padding(top = 18.dp).coachTarget("today-tools")) {
                    ShelfTool(R.drawable.unrot_3d_tick, stringResource(R.string.ut_more_checkin)) { haptics.tap(); checkIn = true }
                    ShelfTool(
                        R.drawable.unrot_3d_target,
                        if (focusLeft > 0L && app.hisn.core.FocusPlan.countsUp(FocusSession.kind(context), FocusSession.strength(context)))
                            stringResource(R.string.ff_tool_in, Wins.short(FocusSession.focused(context)))
                        else if (focusLeft > 0L) stringResource(R.string.today_tool_focus_left, Wins.short(focusLeft)) else stringResource(R.string.today_tool_focus),
                        lit = focusLeft > 0L
                    ) { haptics.nav(); FocusRequest.open.value = true }
                    ShelfTool(R.drawable.unrot_3d_notebook, stringResource(R.string.ut2_note)) { haptics.nav(); onOpen("notes") }
                    ShelfTool(R.drawable.unrot_3d_dial, stringResource(R.string.bo_more_tool)) { haptics.nav(); more = true }
                }
            } }

            // Today's three, as one compact row under the tools: each ring is something the phone records.
            if (!Wins.disabled && !cracked) item(key = "three") { EnterRise(3) {
                val checked = remember(resumes, CheckIns.version.intValue) { CheckIns.today(context) }
                val before = wins?.base?.feedMs ?: 0L
                val under = before > 0L && feedToday != null && feedToday!! < before
                TodaysThreeRow(
                    checkedIn = checked != null, paused = pausesToday > 0, under = under,
                    modifier = Modifier.padding(top = 12.dp).tourTarget("day"),
                    onCheckIn = { haptics.tap(); checkIn = true },
                    onPause = { haptics.nav(); state.openPause() },
                    onUnder = { haptics.tap(); onSelectTab(UNROT_TAB_FOREST) }
                )
            } }

            // One quiet line worth coming back for, only when the phone has the fact behind it.
            if (!cracked) item(key = "return") { EnterRise(4) {
                val schedule = state.appSchedule
                val clock = LocalDateTime.now()
                val minuteNow = clock.hour * 60 + clock.minute
                val quietStarts = schedule.enabled && !night && schedule.startMinute > minuteNow &&
                    runCatching { schedule.activeAt(schedule.startMinute, clock.dayOfWeek) }.getOrDefault(false)
                val walked = remember(resumes) {
                    val y = todayDate.minusDays(1)
                    runCatching { StepIns.range(context, y, y)[StepIns.WALKED] ?: 0 }.getOrDefault(0)
                }
                val gain = wins?.yesterdayGainMs ?: 0L
                val line: Pair<Int, String>? = when {
                    quietStarts -> R.drawable.unrot_3d_moon to stringResource(R.string.today_quiet_soon,
                        clockWords(context, schedule.startMinute), Wins.short((schedule.startMinute - minuteNow) * 60_000L))
                    walked > 0 -> R.drawable.unrot_3d_wave to pluralStringResource(R.plurals.ut_return_walked, walked, walked)
                    gain >= 60_000L -> R.drawable.unrot_3d_hourglass to stringResource(R.string.ut_return_back, Wins.short(gain))
                    else -> null
                }
                Column {
                    if (line != null) TodaySlab(line.first, line.second, null, Modifier.padding(top = 10.dp)) {
                        haptics.tap(); onSelectTab(if (quietStarts) UNROT_TAB_PROTECT else UNROT_TAB_FOREST)
                    }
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
                        stringResource(R.string.ah_for_set, stringResource(UnrotAnswers.insteadTitle(purposeToday)).lowerInSentence(locale)), stringResource(R.string.ah_for_set_body),
                        Modifier.padding(top = 10.dp)) { haptics.tap(); Ahead.setPurpose(context, null); aheadTick++ }
                }
            } }

            // A line from a book, one a day: short, the book's own words, and who wrote them.
            if (!cracked) item(key = "book-line") { EnterRise(4) {
                val line = remember(personToday, UnrotLines.version.intValue) { UnrotLines.load(context)?.daily(personToday, 0, UnrotLines.hidden(context)) }
                if (line != null) TodayBookLine(line, Modifier.padding(top = 10.dp)) { haptics.nav(); onOpen("lines") }
            } }
        }

        // Help, fixed under the thumb: the gold Help now and a quiet "Had a hard moment".
        HelpBar(
            sealing = cracked,
            onHelp = { haptics.nav(); state.openPause() },
            onHard = { haptics.tap(); hard = true },
            modifier = Modifier.align(Alignment.BottomCenter).coachTarget("today-help")
        )
    }
}

/**
 * The one line under Today's title: what the tree is now and when it changes next ("Young lemon
 * tree · full at 6 pm"), or the moment the glass is in.
 */
@Composable
private fun todaySubline(context: Context, forest: app.hisn.core.TreeRuns.Forest, stage: Int, minute: Int, dayEnd: Int,
    night: Boolean, broken: Boolean, gold: Boolean): String {
    val locale = appLocale()
    fun lower(s: String) = s.lowerFirstInSentence(locale)
    val plaque = treePlaqueWords(stage, forest.todayKind, forest.todayDry)
    val last = app.hisn.core.TreeRuns.LAST_STAGE
    return when {
        forest.todayDry -> stringResource(R.string.tr_sub_dry, treeHourWords(context, dayEnd))
        broken -> stringResource(R.string.ut_stage_broken)
        night -> plaque + " · " + lower(stringResource(R.string.ut_stage_resting))
        gold -> plaque + " · " + lower(stringResource(R.string.glass_gold))
        stage <= 0 -> stringResource(treeNextName(0), treeHourWords(context, app.hisn.core.TreeRuns.stageHour(1))) + " · " +
            stringResource(R.string.tr_planted_at, treeHourWords(context, dayEnd))
        stage >= last -> {
            val endAt = dayEnd * 60 + 24 * 60
            val left = ((if (minute < dayEnd * 60) endAt - 24 * 60 else endAt) - minute).coerceAtLeast(0)
            plaque + " · " + lower(stringResource(R.string.tr_planted_in, Wins.short(left * 60_000L)))
        }
        else -> plaque + " · " + lower(stringResource(treeNextName(stage), treeHourWords(context, app.hisn.core.TreeRuns.stageHour(stage + 1))))
    }
}

/**
 * The status word at the top of Today: a tiny ring of the three switches (n/3) and one word, gold
 * when fully protected, amber when not. Both open Protect.
 */
@Composable
private fun StatusWord(word: String, ok: Boolean, on: Int, of: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dot = if (ok) Color(0xFFE7C684) else Amber
    val desc = stringResource(R.string.ut2_status_desc, word + ", " + stringResource(R.string.bo_status_count, on, of))
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = desc }
            .padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(18.dp).drawBehind {
            val w = 2.4.dp.toPx(); val inset = w / 2
            val each = 360f / of.coerceAtLeast(1); val gap = 26f
            for (i in 0 until of.coerceAtLeast(1)) {
                drawArc(if (i < on) dot else Color.White.copy(alpha = .16f), -90f + i * each + gap / 2, each - gap, false,
                    androidx.compose.ui.geometry.Offset(inset, inset), androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        })
        Text(word, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = if (ok) Color(0xFFF7E6BB) else Color(0xFFFFC58A), maxLines = 1)
    }
}

/** "Today's seed: Lemon · Change": the morning's one pill; Change opens the seed sheet. */
@Composable
private fun SeedPill(kind: String, modifier: Modifier = Modifier, onChange: () -> Unit) {
    val gold = MaterialTheme.colorScheme.primary
    val name = stringResource(treeKindName(kind))
    val shape = CircleShape
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.heightIn(min = 48.dp).unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ut2_seed_change), onClick = onChange)
                .padding(start = 6.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(painterResource(treeKindArt(kind)), contentDescription = null, modifier = Modifier.size(34.dp))
            Text(stringResource(R.string.ut2_seed_pill, name), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Text(stringResource(R.string.ut2_seed_change), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = gold)
        }
    }
}

/**
 * "Choose today's seed": six seeds, the closed ones with the time still to give back, and one gold
 * "Plant lemon". Only the planting changes today's tree.
 */
@Composable
private fun UnrotSeedSheet(current: String, givenMinutes: Long, onDismiss: () -> Unit, onPlant: (String) -> Unit, onSeedBox: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var picked by rememberSaveable { mutableStateOf(current) }
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    val gold = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.ut2_seed_title), style = MaterialTheme.typography.headlineSmall.storySerif(), modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.ut2_seed_body, treeHourWords(context, app.hisn.core.TreeRuns.stageHour(1))),
                style = MaterialTheme.typography.bodyMedium, color = muted)
            app.hisn.core.TreeRuns.seedKinds().toList().chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { kind ->
                        val open = app.hisn.core.TreeRuns.seedOpen(kind, givenMinutes)
                        val on = kind == picked
                        val name = stringResource(treeKindName(kind))
                        val left = givenShort((app.hisn.core.TreeRuns.seedMinutes(kind) - givenMinutes).coerceAtLeast(1L))
                        val desc = if (open) stringResource(R.string.tr_seed_pick_desc, name) else stringResource(R.string.ut2_seed_closed_desc, name, left)
                        val shape = RoundedCornerShape(18.dp)
                        Column(
                            Modifier.weight(1f).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .then(if (on) Modifier.border(1.6.dp, gold, shape) else Modifier)
                                .clickable(role = Role.RadioButton, onClickLabel = desc) { if (open) { haptics.tick(); picked = kind } else onSeedBox() }
                                .semantics { contentDescription = desc; if (on) stateDescription = name }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(painterResource(treeKindArt(kind)), contentDescription = null, colorFilter = if (open) null else grey,
                                modifier = Modifier.size(58.dp).graphicsLayer { alpha = if (open) 1f else .45f })
                            Text(name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                                color = if (on) gold else if (open) MaterialTheme.colorScheme.onSurface else muted, maxLines = 1)
                            if (!open) Text(stringResource(R.string.ut2_seed_left, left), style = MaterialTheme.typography.labelSmall,
                                color = muted, maxLines = 1)
                        }
                    }
                }
            }
            UnrotGoldButton(
                stringResource(R.string.ut2_seed_plant, stringResource(treeKindName(picked)).lowerInSentence(appLocale())),
                Modifier.fillMaxWidth().padding(top = 6.dp)
            ) { onPlant(picked) }
        }
    }
}

/**
 * "Your first day" as one card (premium pass, 9 Dec): a ring for how many of the three steps are
 * done, "First day · 1 of 3", and the next step as the one line; a tap does that step.
 */
@Composable
private fun FirstDayCard(protection: Boolean, breathed: Boolean, wrote: Boolean, modifier: Modifier = Modifier,
    onProtection: () -> Unit, onBreathe: () -> Unit, onWhy: () -> Unit) {
    val steps = listOf(
        Triple(protection, R.string.ut2_first_protect, onProtection),
        Triple(breathed, R.string.ut2_first_breathe, onBreathe),
        Triple(wrote, R.string.ut2_first_why, onWhy)
    )
    val done = steps.count { it.first }
    val next = steps.firstOrNull { !it.first } ?: return
    val gold = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(22.dp)
    val shown = grow(done / 3f, 250)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth().touchLift(interaction, .975f, shape).unrotFrame(shape).clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, gold.copy(alpha = .28f), shape)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClick = next.third)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(46.dp).drawBehind {
            val w = 4.dp.toPx(); val inset = w / 2
            val box = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            drawArc(Color.White.copy(alpha = .12f), 0f, 360f, false, androidx.compose.ui.geometry.Offset(inset, inset), box,
                style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            if (shown > 0f) drawArc(gold, -90f, 360f * shown, false, androidx.compose.ui.geometry.Offset(inset, inset), box,
                style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }, contentAlignment = Alignment.Center) {
            Text("$done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = gold)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.lc_first_day, done, steps.size), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { heading() })
            Text(stringResource(next.second), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = gold)
    }
}

/** One slim amber line for a gap in protection, with its one Fix. */
@Composable
private fun FixLine(title: String, body: String, modifier: Modifier = Modifier, onFix: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xB3F2A65A), Color(0x33F2A65A))), shape)
            .clickable(role = Role.Button, onClick = onFix)
            .padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(painterResource(R.drawable.unrot_3d_shield), contentDescription = null, colorFilter = OpenShieldFilter, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFFFFC58A),
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(stringResource(R.string.up_fix), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color(0xFF2A1A06),
            modifier = Modifier.background(Brush.verticalGradient(listOf(Color(0xFFF7C489), Amber)), CircleShape).padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

/** "19 trees · 7 days in a row · Great tree in 23 ›": the forest as one strip, opening Forest. */
@Composable
private fun ForestStrip(forest: app.hisn.core.TreeRuns.Forest, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StripCount(forest.planted.toString(), pluralStringResource(R.plurals.ut2_strip_trees, forest.planted), Modifier.weight(1f))
        StripCount(forest.inARow.toString(), pluralStringResource(R.plurals.ut2_strip_row, forest.inARow), Modifier.weight(1.2f))
        StripCount(forest.daysToGreat().toString(), stringResource(R.string.ut2_strip_great), Modifier.weight(1.2f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = muted)
    }
}

@Composable
private fun StripCount(value: String, label: String, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 20.sp), maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 14.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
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

/**
 * The painted jar, melting into the page on every side: it breathes, the lamp glows, gold motes
 * rise. Still while cracked. With Reduce Motion on, nothing moves.
 */
@Composable
private fun LiveGlass(art: Int, still: Boolean, night: Boolean, air: Int, modifier: Modifier = Modifier, burst: Float = 0f,
    inside: Int? = null, insideSize: Float = .4f,
    play: JarPlay? = null, tilt: androidx.compose.runtime.State<androidx.compose.ui.geometry.Offset>? = null,
    crack: Int = CRACK_NONE, leaves: Float = 0f) {
    val reduce = LocalReduceMotion.current
    val glint = rememberCrackGlint(crack == CRACK_WHITE)
    val leaf = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.unrot_3d_leaf)
    // Moonlight at night: the same jar and tree, less colour, a touch of blue.
    val filter = if (night) NightJarFilter else null
    val t = rememberInfiniteTransition(label = "glass")
    val breath by t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (night) 6000 else 3500, easing = LinearEasing), RepeatMode.Reverse), label = "jar")
    val lamp by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2500, easing = LinearEasing), RepeatMode.Reverse), label = "lamp")
    val b = if (reduce || still) 0f else breath
    val l = if (reduce) .5f else lamp
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        // The jar mirrored in the polished ledge: the same painting, turned over at the ledge line and fading out.
        if (LocalDarkTheme.current) JarArt(
            art, inside, insideSize, filter,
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
        // Only the jar's own picture cross-fades here; the tree inside changes by itself (JarArt).
        androidx.compose.animation.Crossfade(targetState = art, animationSpec = tween(if (reduce) 0 else 900), label = "glass art") { res ->
            JarArt(
                res, inside, insideSize, filter, live = !still,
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
                        // The glass's state over today's tree, outside the fade: the crack, or its gold seal.
                        drawJarCrack(crack, glint.value)
                        drawFallingLeaves(leaf, leaves)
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

/**
 * The jar's painting, and today's tree painted inside the empty jar standing on its soil
 * ([inside], [insideSize] as a share of the jar). The glass's own looks come whole.
 */
@Composable
private fun JarArt(art: Int, inside: Int?, insideSize: Float, filter: ColorFilter?, modifier: Modifier = Modifier, live: Boolean = false) {
    val dome = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.unrot_glass_dome)
    val reduce = LocalReduceMotion.current
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        Image(painterResource(art), contentDescription = null, contentScale = ContentScale.Crop, colorFilter = filter, modifier = Modifier.fillMaxSize())
        if (inside != null) {
            // The tree's size glides to where the clock puts it: it grows, it never jumps.
            val grown by androidx.compose.animation.core.animateFloatAsState(
                insideSize, tween(if (reduce) 0 else 1400, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "tree size")
            // A slow sway from the root, as in still air under glass. Read in the layer, so nothing recomposes.
            val sway = if (live && !reduce) rememberInfiniteTransition(label = "tree").animateFloat(
                -1f, 1f, infiniteRepeatable(tween(4600, easing = androidx.compose.animation.core.FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
            else null
            val root = TransformOrigin(.5f, .715f)
            // A new stage: the old picture sinks back and the new one rises out of the soil.
            androidx.compose.animation.AnimatedContent(
                targetState = inside,
                transitionSpec = {
                    if (reduce) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                    else (androidx.compose.animation.fadeIn(tween(650, delayMillis = 180)) +
                        androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = .58f, stiffness = 110f), initialScale = .5f, transformOrigin = root)) togetherWith
                        (androidx.compose.animation.fadeOut(tween(420)) + androidx.compose.animation.scaleOut(tween(420), targetScale = .82f, transformOrigin = root))
                },
                modifier = Modifier.fillMaxSize(), label = "tree"
            ) { res ->
                Box(Modifier.fillMaxSize()) {
                    val side = this@BoxWithConstraints.maxWidth * grown
                    Image(
                        painterResource(res), contentDescription = null, contentScale = ContentScale.Fit, colorFilter = filter,
                        modifier = Modifier.size(side)
                            .offset(x = (this@BoxWithConstraints.maxWidth - side) / 2, y = this@BoxWithConstraints.maxHeight * .715f - side * .93f)
                            .graphicsLayer { rotationZ = (sway?.value ?: 0f) * 1.1f; transformOrigin = TransformOrigin(.5f, .93f) }
                    )
                }
            }
            // the dome's glass over the tree, so the tree stands inside the glass, not on it
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                drawImage(dome, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                    alpha = .42f, colorFilter = filter, blendMode = BlendMode.Screen)
            }
        }
    }
}

/** "Cracked at 11:42": a small stone plaque along the jar's ledge while the glass is cracked. */
@Composable
private fun CrackPlaque(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.storySerif().copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        color = Color(0xFF1C1404), maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(7.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFD6D0C4), Color(0xFF9B958A))))
            .padding(horizontal = 12.dp, vertical = 3.dp)
    )
}

/** Where the lamp's glow falls on the glass: it slides against the phone's lean, as a highlight does on a dome. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.lampAt(tilt: androidx.compose.runtime.State<androidx.compose.ui.geometry.Offset>?): androidx.compose.ui.geometry.Offset {
    val lean = tilt?.value ?: androidx.compose.ui.geometry.Offset.Zero
    return androidx.compose.ui.geometry.Offset(size.width * .5f - lean.x * 16.dp.toPx(), size.height * .4f - lean.y * 10.dp.toPx())
}

/** Today's tree in Fraunces, as the clean count was drawn: "Today's seed", "Growing", "Full tree", "Rest day". */
@Composable
private fun TreeDayCount(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = 40.sp, lineHeight = 48.sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = (-.5).sp,
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFDF7), Color(0xFFEDE6D8)))),
        textAlign = TextAlign.Center, maxLines = 1,
        modifier = Modifier.padding(top = 2.dp).semantics { heading() }
    )
}

/** How large the jar draws inside its day arc. */
private const val ARC_JAR = .84f

/**
 * The day as an arc around the jar (premium pass, 9 Dec): open at the bottom, from 6 am at the left
 * over the top to the person's day end at the right, by the real clock. Hour ticks, a larger one every
 * six hours, gold dots where the tree sprouts, grows young and is full, and a soft pulsing light at now.
 */
@Composable
private fun TreeDayArc(minute: Int, dayEnd: Int, dry: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reduce = LocalReduceMotion.current
    val startM = 6 * 60
    val endM = 24 * 60 + dayEnd * 60
    // after midnight but before the day ends, the clock still belongs to yesterday's day
    val m = if (minute < dayEnd * 60) minute + 24 * 60 else minute
    fun at(x: Int): Float = ((x - startM).toFloat() / (endM - startM)).coerceIn(0f, 1f)
    val shown = grow(at(m), 500)
    val stages = listOf(1, 3, app.hisn.core.TreeRuns.LAST_STAGE).map { at(app.hisn.core.TreeRuns.stageHour(it) * 60) }
    val t = rememberInfiniteTransition(label = "dayarc")
    val beat by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "b")
    val desc = stringResource(R.string.tr_dayline_desc, (app.hisn.core.TreeRuns.dayPart(minute, dayEnd) * 100).toInt())
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.clearAndSetSemantics { contentDescription = desc }) {
        Box(Modifier.fillMaxSize().drawBehind {
            val w = 2.2.dp.toPx()
            // a little inside the jar's box and centred on the glass (which sits low), clear of the title
            val r = size.minDimension / 2f - 24.dp.toPx()
            val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * .55f)
            val tl = androidx.compose.ui.geometry.Offset(c.x - r, c.y - r)
            val box = androidx.compose.ui.geometry.Size(r * 2, r * 2)
            val from = 135f; val sweep = 270f
            fun pt(f: Float, rr: Float = r): androidx.compose.ui.geometry.Offset {
                val a = Math.toRadians((from + sweep * f).toDouble())
                return androidx.compose.ui.geometry.Offset(c.x + rr * kotlin.math.cos(a).toFloat(), c.y + rr * kotlin.math.sin(a).toFloat())
            }
            val lo = if (dry) Color(0xFF6E6658) else Color(0xFFA57F3E); val hi = if (dry) Color(0xFFB9AE9A) else Color(0xFFF8E8C0)
            drawArc(Color.White.copy(alpha = .12f), from, sweep, false, tl, box, style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            // hour ticks outside the line, every sixth one longer
            val hours = (endM - startM) / 60
            for (h in 0..hours) {
                val f = h / hours.toFloat()
                val big = (6 + h) % 6 == 0
                val len = (if (big) 7f else 3.5f).dp.toPx()
                drawLine(Color.White.copy(alpha = if (big) .32f else .16f), pt(f, r + 5.dp.toPx()), pt(f, r + 5.dp.toPx() + len), strokeWidth = 1.2.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            if (shown > 0f) drawArc(Brush.sweepGradient(listOf(lo, hi, lo), center = c), from, sweep * shown, false, tl, box,
                style = androidx.compose.ui.graphics.drawscope.Stroke(w + .6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
            stages.forEach { f ->
                val p = pt(f)
                drawCircle(Color(0xFF141415), 4.5.dp.toPx(), p)
                drawCircle(if (f <= shown) hi else Color.White.copy(alpha = .35f), 2.8.dp.toPx(), p)
            }
            val b = if (reduce) .5f else beat
            val now = pt(shown)
            val glow = (9f + 6f * b).dp.toPx()
            drawCircle(Brush.radialGradient(listOf(hi.copy(alpha = .65f - .3f * b), Color.Transparent), center = now, radius = glow), glow, now)
            drawCircle(Color.White, 4.5.dp.toPx(), now)
        })
        // the two ends' times, just under the ends of the arc
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val r = minOf(maxWidth, maxHeight) / 2 - 24.dp
            val dx = r * .7071f
            val y = maxHeight * .55f + r * .7071f + 6.dp
            listOf(-1 to treeHourWords(context, 6), 1 to treeHourWords(context, dayEnd)).forEach { (side, label) ->
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = muted, maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(64.dp).offset(x = maxWidth / 2 + dx * side - 32.dp, y = y))
            }
        }
    }
}

internal fun forestLevelName(level: Int): Int = when (level) {
    0 -> R.string.tr_level_0
    1 -> R.string.tr_level_1
    2 -> R.string.tr_level_2
    3 -> R.string.tr_level_3
    else -> R.string.tr_level_4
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

/**
 * A brass object for a row or a tool, shown whole and free-standing with a soft gold floor light
 * (owner, 29 Nov: no tiles or wells; objects never pressed into a shape). [shape] is kept for old callers.
 */
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun ObjectWell(res: Int, size: Dp, art: Dp, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    S3Obj(brass(res), size)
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
            Modifier.fillMaxWidth().heightIn(min = 58.dp).coachTarget("today-helpnow").touchLift(interaction, 0.975f)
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
 * "Had a hard moment": one honest question, "Did you watch adult content today?". Yes dries today's
 * tree only (what was planted stays); an urge goes to Help now, and the tree lives. Going looking
 * and being stopped still cracks the glass, one quiet line below. No one sees this.
 */
@Composable
internal fun UnrotHardMomentSheet(state: HisnState, forest: app.hisn.core.TreeRuns.Forest, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val kind = stringResource(treeKindName(forest.todayKind)).lowerInSentence(appLocale())
    // Help now from here is an urge ridden out: finishing it seals today's tree with gold (BreatheActivity).
    fun helpNow() { onDismiss(); context.startActivity(app.hisn.android.PauseEntry.intent(context).putExtra(app.hisn.android.BreatheActivity.EXTRA_URGE, true)) }
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.ut_hard_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.tr_hm_title), style = MaterialTheme.typography.headlineSmall.storySerif(),
                modifier = Modifier.semantics { heading() })
            Text(
                if (forest.todayDry) stringResource(R.string.tr_hm_dried)
                else stringResource(R.string.tr_hm_body, kind) + (if (forest.planted > 0) " " + pluralStringResource(R.plurals.tr_hm_kept, forest.planted, forest.planted) else ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp)
            )
            if (!forest.todayDry) UnrotStoneButton(stringResource(R.string.tr_hm_yes), Modifier.fillMaxWidth()) {
                // Today's tree dries after five seconds with Undo; the shell then shows the slip (UnrotTrees.kt).
                haptics.confirm(); UnrotTrees.brokeSoon(context, state.personal.day); onDismiss()
            }
            UnrotStoneButton(stringResource(R.string.tr_hm_no), Modifier.fillMaxWidth()) { haptics.tap(); helpNow() }
            UnrotGoldButton(stringResource(R.string.ut_help_now), Modifier.fillMaxWidth().padding(top = 6.dp), icon = R.drawable.unrot_3d_lifebuoy) { haptics.nav(); helpNow() }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { GlassMoments.cracked(context, notify = false); GlassUi.changed(); onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.ut_hard_stopped), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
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
                FirstTile(R.drawable.unlure_obj_lifebuoy, stringResource(R.string.ut_help_now), stringResource(R.string.ut_more_help_body), gold = true, then(onBreathe))
                FirstTile(R.drawable.unlure_obj_heart, stringResource(R.string.ut_more_hard), stringResource(R.string.ut_more_hard_body), gold = false, then(onHard))
            }
            MoreGroup(stringResource(R.string.ut_more_keep_out)) {
                MoreItem(R.drawable.unrot_3d_shield, stringResource(R.string.tab_protect), then { onTab(UNROT_TAB_PROTECT) })
                MoreItem(R.drawable.unrot_3d_notebook, stringResource(R.string.ut_more_lists), then { onOpen("lists") })
                MoreItem(R.drawable.unrot_3d_lock, stringResource(R.string.ut_more_lock), then { onOpen("lock") })
                MoreItem(R.drawable.unrot_3d_moon, stringResource(R.string.ut_more_quiet), then { onOpen("schedule") })
            }
            MoreGroup(stringResource(R.string.ut_more_your_time)) {
                MoreItem(R.drawable.unrot_3d_target, stringResource(R.string.ut_more_focus), then { FocusRequest.open.value = true })
                MoreItem(R.drawable.unrot_3d_hourglass, stringResource(R.string.ut_more_wait), then {
                    context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
                })
                MoreItem(R.drawable.unrot_3d_dial, stringResource(R.string.up_feeds), then { onTab(UNROT_TAB_PROTECT) })
                MoreItem(R.drawable.unrot_3d_rocket, stringResource(R.string.ut_more_instead), then(onInstead))
            }
            MoreGroup(stringResource(R.string.ut_more_grow)) {
                MoreItem(R.drawable.unrot_3d_leaf, stringResource(R.string.tab_forest), then { onTab(UNROT_TAB_FOREST) })
                MoreItem(R.drawable.unrot_3d_trophy, stringResource(R.string.bo_more_seeds), then { onOpen("seedbox") })
                MoreItem(R.drawable.unrot_3d_pencil, stringResource(R.string.ut_more_notes), then { onOpen("notes") })
                MoreItem(R.drawable.unrot_3d_book, stringResource(R.string.ln_title), then { onOpen("lines") })
                MoreItem(R.drawable.unrot_3d_tick, stringResource(R.string.ut_more_checkin), then(onCheckIn))
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.FirstTile(icon: Int, title: String, body: String, gold: Boolean, onClick: () -> Unit) {
    // As the iPhone's More: a champagne-gold Help now and a lit stone Hard moment, each with its brass object whole.
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.weight(1f).heightIn(min = 64.dp)
            .then(if (gold) Modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xFFF3DFA8), Color(0xFFD9B46A)))) else Modifier.s3Lit(18.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        S3Obj(icon, 38.dp)
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (gold) Color(0xFF2A2112) else S3Ink)
            Text(body, style = MaterialTheme.typography.bodySmall, color = if (gold) Color(0xFF2A2112).copy(alpha = .7f) else S3Ink3)
        }
    }
}

@Composable
private fun MoreGroup(title: String, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        S3Label(title, Modifier.padding(top = 8.dp).semantics { heading() }, color = S3Ink3)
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
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = S3Ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/**
 * Today's three as one compact row (the old Today's three, BEST-OF-BOTH 6): check in, one pause
 * before a feed, under your before; each a small ring that closes gold when the phone records it.
 */
@Composable
private fun TodaysThreeRow(checkedIn: Boolean, paused: Boolean, under: Boolean, modifier: Modifier = Modifier,
    onCheckIn: () -> Unit, onPause: () -> Unit, onUnder: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val done = listOf(checkedIn, paused, under).count { it }
    Column(
        modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.bo_three_title), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 16.sp),
                modifier = Modifier.weight(1f).semantics { heading() })
            Text(stringResource(R.string.bo_three_count, done), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (done == 3) Color(0xFFE7C684) else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            SmallThreeRing(R.drawable.unrot_3d_tick, checkedIn, stringResource(R.string.bo_three_checkin), onClick = onCheckIn)
            SmallThreeRing(R.drawable.unrot_3d_pause, paused, stringResource(R.string.bo_three_pause), Modifier.tourTarget("pause"), onClick = onPause)
            SmallThreeRing(R.drawable.unrot_3d_hourglass, under, stringResource(R.string.bo_three_under), onClick = onUnder)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.SmallThreeRing(icon: Int, done: Boolean, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val brass = Color(0xFFE7C684)
    val part = grow(if (done) 1f else 0f, 200)
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.1f) }) }
    val doneState = stringResource(if (done) R.string.setup_done_label else R.string.bo_earned_not_yet)
    Column(
        modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = doneState }.padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(42.dp).drawBehind {
            val w = 3.dp.toPx(); val inset = w / 2
            val at = androidx.compose.ui.geometry.Offset(inset, inset)
            val sz = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            drawArc(Color.White.copy(alpha = .10f), 0f, 360f, false, at, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            if (part > 0f) drawArc(brass, -90f, 360f * part, false, at, sz,
                style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }, contentAlignment = Alignment.Center) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp),
                colorFilter = if (done) null else grey, alpha = if (done) 1f else .65f)
        }
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
            color = if (done) scheme.onSurface else scheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
