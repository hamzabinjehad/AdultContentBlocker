package app.hisn.android.nativeshell

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.PauseEntry
import app.hisn.core.PrayerTimes
import java.time.LocalDate

/** The Islamic edition's tabs: Home, Progress, (Help), Library, Tools. */
internal object IslamicTab {
    const val HOME = 0
    const val PROGRESS = 1
    const val LIBRARY = 2
    const val TOOLS = 3
}

/** The bottom bar's height above the navigation bar; screens leave this much room at the end. */
internal val IslamicBarHeight = 72.dp

@Composable
internal fun IslamicScaffold(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    state: HisnState,
    copy: ProtectionCopy,
    onOpen: (String) -> Unit
) {
    val look = LocalLook.current
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(look.t.sky)) {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
            modifier = Modifier.fillMaxSize(),
            label = "islamic tab"
        ) { tab ->
            when (tab) {
                IslamicTab.HOME -> IslamicHome(state, onOpen, onSelect)
                IslamicTab.PROGRESS -> IslamicProgress(state, onOpen)
                IslamicTab.LIBRARY -> IslamicLibrary(onOpen)
                else -> IslamicTools(state, onOpen) { onSelect(IslamicTab.LIBRARY) }
            }
        }
        // A soft band under the clock, so cards scrolling up never run into the status bar.
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .background(Brush.verticalGradient(0f to look.t.sky.copy(alpha = 0.95f), 0.6f to look.t.sky.copy(alpha = 0.85f), 1f to look.t.sky.copy(alpha = 0f)))
                .windowInsetsTopHeight(WindowInsets.statusBars)
        )
        IslamicTabBar(
            selected = selectedTab,
            onSelect = onSelect,
            onHelp = { onOpen("hisn:help") },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun IslamicTabBar(selected: Int, onSelect: (Int) -> Unit, onHelp: () -> Unit, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val still = LocalReduceMotion.current
    // The bar rests on the page like a sheet: rounded at the top, in the card colour, inside a hairline.
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    fun pick(tab: Int) {
        if (tab != selected) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        onSelect(tab)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // A solid surface: the list scrolling underneath must never show through.
        // It also takes every touch on it, so a tap between tabs never reaches the card behind.
        Box(Modifier.matchParentSize().clip(shape).background(look.t.card).border(1.dp, look.t.line, shape).pointerInput(Unit) { detectTapGestures { } })
        // The current tab's mark is one short line that slides along the top edge from tab to tab.
        // Five equal places: Home, Progress, Help, Library, Tools.
        val place = (maxWidth - 12.dp) / 5
        val slot = if (selected >= IslamicTab.LIBRARY) selected + 1 else selected
        val x by androidx.compose.animation.core.animateDpAsState(
            6.dp + place * slot + (place - 30.dp) / 2,
            if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 380f),
            label = "tab mark"
        )
        Box(Modifier.offset(x = x).width(30.dp).height(3.dp).clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(look.t.pri))
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(IslamicBarHeight)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabItem(Icons.Filled.Home, ia("Home", "الرئيسية"), selected == IslamicTab.HOME) { pick(IslamicTab.HOME) }
            TabItem(Icons.Filled.InsertChart, ia("Progress", "التقدّم"), selected == IslamicTab.PROGRESS) { pick(IslamicTab.PROGRESS) }
            // Help sits in line with the tabs as a flat red block: no gradient, no glow, nothing floating.
            val helpTouch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val helpDown by helpTouch.collectIsPressedAsState()
            val helpSize by animateFloatAsState(if (helpDown && !still) 0.92f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 600f), label = "help press")
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp))
                    .clickable(interactionSource = helpTouch, indication = null, role = Role.Button, onClick = onHelp)
                    .semantics(mergeDescendants = true) { contentDescription = ia("Help now", "ساعدني الآن") },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.graphicsLayer { scaleX = helpSize; scaleY = helpSize }
                        .size(width = 54.dp, height = 36.dp).clip(RoundedCornerShape(13.dp)).background(look.t.help),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PriorityHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.height(3.dp))
                Text(ia("Help", "ساعدني"), color = look.t.help, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
            }
            TabItem(Icons.Filled.MenuBook, ia("Library", "المكتبة"), selected == IslamicTab.LIBRARY) { pick(IslamicTab.LIBRARY) }
            TabItem(Icons.Filled.Widgets, ia("Tools", "الأدوات"), selected == IslamicTab.TOOLS) { pick(IslamicTab.TOOLS) }
        }
    }
}

@Composable
private fun RowScope.TabItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    val still = LocalReduceMotion.current
    val color by androidx.compose.animation.animateColorAsState(if (selected) look.t.pri else look.t.sub, tween(180), label = "tab colour")
    val touch = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    // The chosen tab's icon lifts and grows a little, with a small bounce; a finger on it presses it in.
    val size by animateFloatAsState(
        when { still -> 1f; down -> 0.88f; selected -> 1.14f; else -> 1f },
        androidx.compose.animation.core.spring(dampingRatio = 0.42f, stiffness = 520f), label = "tab icon"
    )
    val lift by animateFloatAsState(if (selected && !still) -1.5f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 520f), label = "tab lift")
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = touch, indication = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(23.dp).graphicsLayer { scaleX = size; scaleY = size; translationY = lift * density })
        Spacer(Modifier.height(4.dp))
        Text(label, color = color, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

// ============================ Home ============================

private val STATIONS = listOf(
    Station(7, "medal", "First week", "الأسبوع الأول"),
    Station(14, "lantern", "Bright lamp", "المصباح المضيء"),
    Station(40, "crescent", "Forty nights", "أربعون ليلة"),
    Station(90, "tower", "The fortress", "الحصن")
)

internal data class Station(val nights: Int, val icon: String, val en: String, val ar: String) {
    val name: String get() = ia(en, ar)
}

internal fun stationsFor(nights: Int): Pair<Station?, Station> {
    val next = STATIONS.firstOrNull { it.nights > nights } ?: STATIONS.last()
    val prev = STATIONS.lastOrNull { it.nights <= nights }
    return prev to next
}

internal val ISLAMIC_STATIONS: List<Station> get() = STATIONS

/**
 * The home chip's verdict, from the same checks as the protection screen's hero: the network
 * filter is attached with no fault, and app protection is on with its guard connected. Home never
 * says "protected" when that screen would ask for attention.
 */
internal fun homeProtected(state: HisnState): Boolean {
    val appsOk = state.apps.on && state.guardReady && !state.guardPaused
    return dnsOk(state) && appsOk
}

/** Nights kept: whole days since the start day, so the first night counts once it has passed. */
/**
 * Clean nights in a row with Hisn: every day since the first, less slips. A lone slip (a zalla) restarts
 * only that day and keeps the nights; the habit back restarts them at once (HisnSlips, StreakFire).
 */
internal fun nightsOf(state: HisnState): Int {
    HisnSlips.version.intValue
    val all = (state.personal.day - 1).coerceAtLeast(0)
    val c = state.appContext
    val fire = runCatching { HisnSlips.fire(c, HisnNights.startDay(c, state)) }.getOrNull() ?: return all
    return if (fire.todayState == app.hisn.core.StreakFire.TODAY_OUT) 0 else fire.run
}

@Composable
internal fun IslamicHome(state: HisnState, onOpen: (String) -> Unit, onSelect: (Int) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val nights = nightsOf(state)
    val today = LocalDate.now()
    val nowMin = rememberNowMinutes()
    val prayers = remember(today) { HisnPrayers.today(context, today) }
    var prayed by remember(today) { mutableIntStateOf(HisnPrayers.prayed(context, today)) }
    val sayings by rememberSayings()
    var skip by rememberSaveable { mutableIntStateOf(0) }
    // A station reached since the last visit is celebrated once, as in the prototype.
    androidx.compose.runtime.LaunchedEffect(nights) { if (HisnMilestones.pending(context, nights) != null) onOpen("hisn:milestone") }

    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(bottom = IslamicBarHeight + 48.dp)
    ) {
        // The painting follows the scroll at a third of the speed, so it sits behind the cards.
        item {
            HomeHero(state, nights, today, scroll = { if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else 0f },
                onSettings = { onOpen("hisn:settings") }, onTools = { onOpen("hisn:shield") }, onCalendar = { onOpen("hisn:calendar") }, onOpen = onOpen)
        }
        item { QuickRow(state, onOpen, Modifier.padding(horizontal = 10.dp).padding(top = 12.dp)) }
        item {
            PrayerCard(prayers, nowMin, prayed, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), onPreview = { onOpen("hisn:praycalm") }) { i ->
                prayed = HisnPrayers.togglePrayed(context, i, today)
            }
        }
        item { PlanTodayCard(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) }
        item { TodayCard(onOpen, Modifier.padding(horizontal = 16.dp)) }
        item {
            val s = sayings
            val pick = s?.daily(today.toEpochDay(), skip)
            if (pick != null) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().homeCard(look).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ia("Wisdom for today", "حكمة اليوم"), color = look.t.sub, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        SmallPill(ia("Another", "غيرها")) { skip++ }
                        Spacer(Modifier.width(6.dp))
                        SmallPill(ia("Library", "المكتبة")) { onSelect(IslamicTab.LIBRARY) }
                    }
                    Text("”", color = look.t.acc, fontSize = 40.sp, fontFamily = HisnType.saying(), lineHeight = 34.sp, overflow = androidx.compose.ui.text.style.TextOverflow.Visible, modifier = Modifier.padding(top = 4.dp).height(32.dp))
                    SayingBody(pick, flat = true)
                }
            }
        }
        item { VerseCard(today, Modifier.padding(horizontal = 16.dp)) }
    }
}

/** Home's cards: the card colour inside a hairline, with no shadow. */
private fun Modifier.homeCard(look: HisnLook, radius: Dp = 24.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(look.t.card).border(1.dp, look.t.line, shape)
}

private val Amber = Color(0xFFF2B544)

/**
 * The top of Home: the painted sky with the night count standing straight on it inside a ring, the
 * protection pill, then the station card resting on the hills. The sky's height follows the screen's
 * width so the horizon always sits just under the ring.
 */
@Composable
private fun HomeHero(state: HisnState, nights: Int, today: LocalDate, scroll: () -> Float, onSettings: () -> Unit, onTools: () -> Unit, onCalendar: () -> Unit, onOpen: (String) -> Unit = {}) {
    val look = LocalLook.current
    val context = LocalContext.current
    val (prev, next) = stationsFor(nights)
    val base = prev?.nights ?: 0
    val span = next.nights - base
    val progress = if (nights >= next.nights) 1f else (nights - base).toFloat() / span
    val animated by animateFloatAsState(progress, tween(1200), label = "ring")
    val name = state.personal.name.ifBlank { "" }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val skyHeight = top + 308.dp + maxWidth * 0.597f
        // The lamp on the mosque burns brighter once today's three are done.
        val dayDone = remember(today) {
            val prefs = context.getSharedPreferences("hisn-native", android.content.Context.MODE_PRIVATE)
            listOf("hisn:adhkar", "hisn:read", "hisn:reflect").all { prefs.getBoolean("today.${today.toEpochDay()}.$it", false) }
        }
        HisnLivingSky(look, Modifier.fillMaxWidth().height(skyHeight), nights = nights, dayDone = dayDone, scroll = scroll)
        Box(Modifier.fillMaxWidth().height(skyHeight).background(Brush.verticalGradient(0.7f to Color.Transparent, 0.97f to look.t.sky)))
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                // White glass over the sky; black glass where the sky is pale enough to swallow it.
                HisnGlassMark(32.dp, dark = false)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (name.isEmpty()) ia("As-salāmu ʿalaykum", "السلام عليكم") else ia("As-salāmu ʿalaykum, $name", "السلام عليكم يا $name"),
                        color = look.t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold
                    )
                    // Both calendars, the person's country's own first.
                    Text(bothDates(context, hijriOf(today).label(withYear = true), gregLabel(context, today)), color = look.t.sub, fontSize = 12.sp)
                }
                Box(
                    Modifier.size(42.dp).clip(CircleShape)
                        .background(if (look.dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.62f))
                        .border(1.dp, if (look.dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.9f), CircleShape)
                        .clickable(role = Role.Button, onClick = onSettings).semantics { contentDescription = ia("Settings", "الإعدادات") },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Person, null, tint = look.t.pri, modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.size(252.dp), contentAlignment = Alignment.Center) {
                // Three arcs for today's adhkār, wird and reckoning (HisnHabitHome).
                HisnHabitTaskRing(Modifier.matchParentSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ia("nights of light", "ليالٍ من النور"), color = look.t.sub, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    if (nights == 0) {
                        // A big Arabic zero reads as a dot; the first night says what it is.
                        Text(ia("Night one", "الليلة الأولى"), color = look.t.ink, fontSize = 30.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.SemiBold, lineHeight = 38.sp, modifier = Modifier.padding(vertical = 22.dp))
                    } else {
                        Text(nums(nights), color = look.t.ink, fontSize = 96.sp, fontFamily = HisnType.number(), fontWeight = FontWeight.Normal, lineHeight = 104.sp, letterSpacing = (-2).sp)
                    }
                    LiveDayClock()
                }
            }
            Spacer(Modifier.height(8.dp))
            HisnHabitLegend()
            Spacer(Modifier.height(12.dp))
            GuardPill(state, onTools)
            Spacer(Modifier.height(22.dp))
            // Opening the day, then the road with its gifts and stations, in place of the station card.
            HisnHabitHome(nights, onOpen, Modifier.padding(horizontal = 16.dp))
        }
    }
}

/** What is guarding the phone, in one dark pill; when something is off it carries its own Fix button. */
@Composable
private fun GuardPill(state: HisnState, onFix: () -> Unit) {
    val look = LocalLook.current
    val warn = !homeProtected(state)
    // The prototype counts what is off: the network filter and the app guard.
    val off = listOf(dnsOk(state), state.apps.on && state.guardReady && !state.guardPaused).count { !it }.coerceAtLeast(1)
    val pill = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(pill)
            .background(if (look.dark) look.t.deep else look.t.ink)
            .then(if (look.dark) Modifier.border(1.dp, look.t.line, pill) else Modifier)
            .clickable(role = Role.Button, onClick = onFix)
            .padding(start = 14.dp, end = if (warn) 7.dp else 14.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (warn) Amber else look.t.kept))
        Spacer(Modifier.width(8.dp))
        Text(
            if (warn) ia("$off protection${if (off > 1) "s" else ""} off", "${nums(off)} من الحماية متوقفة") else ia("Protected · network and apps", "محميّ · الشبكة والتطبيقات"),
            color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold
        )
        if (warn) {
            Spacer(Modifier.width(10.dp))
            Text(ia("Fix", "أصلحها"), color = Color(0xFF3A2200), fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(pill).background(Amber).padding(horizontal = 11.dp, vertical = 3.dp))
        }
    }
}

/** How far the next station is, the four stations as a path, and the last seven nights. */
@Composable
private fun StationCard(state: HisnState, nights: Int, modifier: Modifier, onCalendar: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val (_, next) = stationsFor(nights)
    val toGo = (next.nights - nights).coerceAtLeast(0)
    val start = LocalDate.ofEpochDay(HisnNights.startDay(context, state))
    val first = bothDates(context, hijriOf(start).label(), gregLabel(context, start)).split(" · ")
    Column(modifier.fillMaxWidth().homeCard(look).padding(16.dp)) {
        Text(
            if (nights >= STATIONS.last().nights) androidx.compose.ui.text.AnnotatedString(ia("You reached the fortress", "بلغتَ الحصن"))
            else androidx.compose.ui.text.buildAnnotatedString {
                append(ia("$toGo nights to ", "${nums(toGo)} ليالٍ إلى "))
                pushStyle(androidx.compose.ui.text.SpanStyle(color = look.t.acc))
                append(ia(next.en, next.ar)); pop()
            },
            color = look.t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold
        )
        Text(ia("Since ${first[0]} (${first.getOrElse(1) { "" }})", "منذ ${first[0]} (${first.getOrElse(1) { "" }})"), color = look.t.sub, fontSize = 12.5.sp)
        Spacer(Modifier.height(16.dp))
        StationPath(nights, next)
        Box(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(1.dp).background(look.t.line))
        WeekRow(nights, onCalendar)
    }
}

/** The four stations on one line: reached ones ringed in gold, the next one ringed thicker, the rest grey. */
@Composable
private fun StationPath(nights: Int, next: Station) {
    val look = LocalLook.current
    val context = LocalContext.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // How far along the line: whole stations reached, plus the share of the stage in hand.
    val reached = STATIONS.indexOfLast { it.nights <= nights }
    val along = when {
        reached < 0 -> 0f
        reached >= STATIONS.lastIndex -> STATIONS.lastIndex.toFloat()
        else -> reached + (nights - STATIONS[reached].nights).toFloat() / (STATIONS[reached + 1].nights - STATIONS[reached].nights)
    }
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(48.dp)) {
            val y = size.height / 2
            val a = size.width / (STATIONS.size * 2)
            val b = size.width - a
            fun x(v: Float) = if (rtl) size.width - v else v
            val w = 3.dp.toPx()
            drawLine(look.t.soft, Offset(x(a), y), Offset(x(b), y), w, StrokeCap.Round)
            if (along > 0f) drawLine(look.t.acc, Offset(x(a), y), Offset(x(a + (b - a) * along / STATIONS.lastIndex), y), w, StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth()) {
            STATIONS.forEach { s ->
                val done = nights >= s.nights
                val isNext = !done && s == next
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(look.t.card)
                            .border(if (isNext) 2.5.dp else 1.5.dp, if (done || isNext) look.t.acc else look.t.line, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val id = remember(s.icon) { HisnArt.icon(context, s.icon) }
                        if (id != 0) Image(
                            painterResource(id), contentDescription = null, contentScale = ContentScale.Fit,
                            colorFilter = if (done || isNext) null else grey,
                            modifier = Modifier.size(32.dp).alpha(if (done || isNext) 1f else 0.4f)
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(nums(s.nights), color = look.t.ink, fontSize = 12.sp, fontFamily = HisnType.number())
                    Text(s.name, color = if (isNext) look.t.ink else look.t.sub, fontSize = 11.5.sp, fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center, lineHeight = 15.sp, maxLines = 2)
                }
            }
        }
    }
}

/** Hours, minutes and seconds of tonight's watch, since midnight; ticks every second. */
@Composable
private fun LiveDayClock() {
    val look = LocalLook.current
    var now by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(1000); now = System.currentTimeMillis() }
    }
    val c = java.util.Calendar.getInstance().apply { timeInMillis = now }
    val text = String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), c.get(java.util.Calendar.SECOND))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(look.t.kept))
        Spacer(Modifier.width(6.dp))
        Text(nums(text), color = look.t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}

/** The last seven nights as seals; a tap opens the calendar. */
@Composable
private fun WeekRow(nights: Int, onClick: () -> Unit) {
    val look = LocalLook.current
    val today = LocalDate.now()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        for (i in 6 downTo 0) {
            val d = today.minusDays(i.toLong())
            val kept = i in 1..nights
            val isToday = i == 0
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    dayLetter(d.dayOfWeek),
                    color = if (isToday) look.t.ink else look.t.sub, fontSize = 11.5.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                )
                Spacer(Modifier.height(6.dp))
                // The date in a plain disc: flat gold for a kept night, a ring otherwise, today outlined.
                Box(
                    Modifier
                        .size(34.dp)
                        .then(if (isToday) Modifier.border(2.dp, look.t.pri, CircleShape) else Modifier)
                        .clip(CircleShape)
                        .then(if (kept) Modifier.background(Color(0xFFD9A441)) else if (isToday) Modifier else Modifier.border(1.5.dp, look.t.line, CircleShape)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(d.dayOfMonth.toString(), color = if (kept) Color(0xFF3A2200) else if (isToday) look.t.ink else look.t.sub, fontSize = 12.5.sp, fontFamily = HisnType.number())
                }
            }
        }
    }
}

/** One letter per weekday. Android's narrow Arabic names are all «ا», so Arabic uses its own. */
internal fun dayLetter(d: java.time.DayOfWeek): String =
    if (isArabicUi()) "نثرخجسح"[d.value - 1].toString()
    else d.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.ENGLISH)

/** The four tools a person reaches for most, one tap from Home. */
@Composable
private fun QuickRow(state: HisnState, onOpen: (String) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    Row(modifier.fillMaxWidth()) {
        QuickItem("shield", ia("Content shield", "درع المحتوى"), warn = !homeProtected(state)) { onOpen("hisn:shield") }
        QuickItem("hourglass", ia("Open Wait", "انتظار الفتح")) {
            context.startActivity(Intent(context, app.hisn.android.OpenWaitSettingsActivity::class.java))
        }
        QuickItem("crescent", ia("Calendar", "التقويم")) { onOpen("hisn:calendar") }
        QuickItem("misbaha", ia("Adhkār", "الأذكار")) { onOpen("hisn:adhkar") }
    }
}

@Composable
private fun RowScope.QuickItem(icon: String, label: String, warn: Boolean = false, onClick: () -> Unit) {
    val look = LocalLook.current
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { if (warn) stateDescription = ia("Needs you", "يحتاجك") }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Box(Modifier.size(62.dp).homeCard(look, 22.dp), contentAlignment = Alignment.Center) { HisnIcon(icon, 42.dp) }
            // An amber dot when this tool needs the person.
            if (warn) Box(Modifier.align(Alignment.TopStart).offset((-3).dp, (-3).dp).size(13.dp).clip(CircleShape).background(look.t.sky).padding(2.5.dp).clip(CircleShape).background(Amber))
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = look.t.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun PrayerCard(times: PrayerTimes, nowMin: Int, prayed: Int, modifier: Modifier, onPreview: () -> Unit = {}, onToggle: (Int) -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val five = times.five()
    val next = times.nextOfFive(nowMin)
    val until = times.minutesUntilNext(nowMin)
    Column(modifier.fillMaxWidth().homeCard(look).padding(16.dp)) {
        Row {
            Text(ia("Next prayer", "الصلاة القادمة"), color = look.t.sub, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(ofCount(Integer.bitCount(prayed), 5), color = look.t.sub, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(HisnPrayers.name(next), color = look.t.ink, fontSize = 26.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, lineHeight = 34.sp)
                // "in 1:26 · Berlin": the countdown, with the place the times are worked out for.
                val left = "%d:%02d".format(java.util.Locale.ROOT, until / 60, until % 60)
                val placeName = HisnPrayers.place(context).let { if (isArabicUi()) it.ar else it.en }
                Text(ia("in $left · $placeName", "بعد $left · $placeName"), color = look.t.sub, fontSize = 12.5.sp)
            }
            Text(nums(PrayerTimes.hhmm(five[next])), color = look.t.ink, fontSize = 40.sp, fontFamily = HisnType.number(), lineHeight = 44.sp, letterSpacing = (-1).sp)
        }
        Spacer(Modifier.height(4.dp))
        PrayerArc(five, nowMin, next, prayed, onToggle)
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(look.t.line))
        PrayerCalmRow(onPreview)
    }
}

/**
 * The day as an arc from Fajr to ʿIshāʾ. The five prayers are spread evenly, since on a short winter
 * afternoon their real times sit too close to label; the gold part and its dot show how far the day
 * has gone between them. Each prayer is a tick box: a tap marks it prayed.
 */
@Composable
private fun PrayerArc(five: IntArray, nowMin: Int, next: Int, prayed: Int, onToggle: (Int) -> Unit) {
    val look = LocalLook.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Where the day is on the arc, 0 at Fajr and 1 at ʿIshāʾ; nothing before Fajr.
    val day: Float? = when {
        nowMin < five[0] -> null
        nowMin >= five[4] -> 1f
        else -> {
            val i = (0..3).last { five[it] <= nowMin }
            (i + (nowMin - five[i]).toFloat() / (five[i + 1] - five[i]).coerceAtLeast(1)) / 4f
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(146.dp)) {
        val width = maxWidth
        val x0 = 22.dp
        val x1 = width - 22.dp
        val low = 74.dp
        val peak = (-18).dp
        fun xAt(t: Float): Dp = x0 + (x1 - x0) * t
        fun yAt(t: Float): Dp = low * ((1 - t) * (1 - t)) + peak * (2 * t * (1 - t)) + low * (t * t)
        Canvas(Modifier.matchParentSize()) {
            fun px(x: Dp) = if (rtl) size.width - x.toPx() else x.toPx()
            val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
            val whole = Path().apply {
                moveTo(px(x0), low.toPx())
                quadraticBezierTo(size.width / 2, peak.toPx(), px(x1), low.toPx())
            }
            drawPath(whole, look.t.line, style = stroke)
            day?.let { t ->
                val end = Offset(px(xAt(t)), yAt(t).toPx())
                // The first part of the same curve, up to now.
                val part = Path().apply {
                    moveTo(px(x0), low.toPx())
                    quadraticBezierTo(px(x0) + (size.width / 2 - px(x0)) * t, low.toPx() + (peak.toPx() - low.toPx()) * t, end.x, end.y)
                }
                drawPath(part, look.t.acc, style = stroke)
                if (t < 1f) {
                    drawCircle(look.t.card, 8.5.dp.toPx(), end)
                    drawCircle(look.t.acc, 5.5.dp.toPx(), end)
                }
            }
        }
        for (i in 0 until 5) {
            val t = i / 4f
            val done = prayed and (1 shl i) != 0
            val isNext = i == next && !done
            Box(
                Modifier.offset(xAt(t) - 20.dp, yAt(t) - 20.dp).size(40.dp).clip(CircleShape)
                    .clickable(role = Role.Checkbox) { onToggle(i) }
                    .semantics { contentDescription = HisnPrayers.name(i) + if (done) ia(", prayed", "، صُلّيت") else "" },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(if (isNext) 30.dp else 26.dp).clip(CircleShape)
                        .background(if (done) look.t.kept else look.t.card)
                        .border(if (isNext) 2.5.dp else 1.8.dp, if (done) look.t.kept else if (isNext) look.t.pri else look.t.line, CircleShape),
                    contentAlignment = Alignment.Center
                ) { if (done) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
            }
            Column(
                Modifier.offset(x = (xAt(t) - 32.dp).coerceIn(0.dp, (width - 64.dp).coerceAtLeast(0.dp)), y = 100.dp).width(64.dp).clearAndSetSemantics { },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(HisnPrayers.name(i), color = if (i == next) look.t.pri else look.t.sub, fontSize = 11.5.sp, fontWeight = if (i == next) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                Text(nums(PrayerTimes.hhmm(five[i])), color = look.t.ink, fontSize = 12.5.sp, fontFamily = HisnType.number())
            }
        }
    }
}

@Composable
private fun TodayCard(onOpen: (String) -> Unit, modifier: Modifier) {
    val look = LocalLook.current
    val context = LocalContext.current
    val day = LocalDate.now().toEpochDay()
    val prefs = remember { context.getSharedPreferences("hisn-native", android.content.Context.MODE_PRIVATE) }
    val rows = listOf(
        Triple("hisn:adhkar", "misbaha", ia("Morning adhkār", "أذكار الصباح") to ia("From Ḥiṣn al-Muslim · with a counter", "من حصن المسلم · مع العدّاد")),
        Triple("hisn:read", "quran", ia("Today's reading", "ورد اليوم") to todaysReadingRef().let { (en, ar) -> ia("$en · 2 min", "$ar · دقيقتان") }),
        Triple("hisn:reflect", "lantern", ia("Evening reckoning", "محاسبة المساء") to ia("A minute, then a note", "دقيقة، ثم ملاحظة"))
    )
    val done = rows.map { prefs.getBoolean("today.$day.${it.first}", false) }
    // The first thing not yet done is lifted out with its own Start button: one clear next step.
    val lead = done.indexOfFirst { !it }
    Column(modifier.fillMaxWidth().homeCard(look).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ia("Today", "اليوم"), color = look.t.ink, fontSize = 21.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { Box(Modifier.size(width = 22.dp, height = 5.dp).clip(RoundedCornerShape(50)).background(if (it < done.count { d -> d }) look.t.kept else look.t.soft)) }
            }
            Spacer(Modifier.width(8.dp))
            Text(ofCount(done.count { it }, 3), color = look.t.sub, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        rows.forEachIndexed { i, (route, icon, labels) ->
            if (i == lead) {
                Row(
                    Modifier.padding(vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(look.t.soft)
                        .clickable(role = Role.Button) { onOpen(route) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(look.t.card), contentAlignment = Alignment.Center) { HisnIcon(icon, 42.dp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ia("Start here", "ابدأ من هنا"), color = look.t.acc, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        Text(labels.first, color = look.t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(labels.second, color = look.t.sub, fontSize = 12.5.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(ia("Start", "ابدأ"), color = look.t.priInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(look.t.pri).padding(horizontal = 18.dp, vertical = 9.dp))
                }
            } else {
                if (i > 0 && i - 1 != lead) Box(Modifier.fillMaxWidth().height(1.dp).background(look.t.line))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(route) }.padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(look.t.soft), contentAlignment = Alignment.Center) { HisnIcon(icon, 38.dp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(labels.first, color = if (done[i]) look.t.sub else look.t.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(labels.second, color = look.t.sub, fontSize = 12.5.sp)
                    }
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(if (done[i]) look.t.kept else Color.Transparent)
                            .border(1.8.dp, if (done[i]) look.t.kept else look.t.line, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { if (done[i]) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                }
            }
        }
    }
}

private val VERSES = listOf(
    "أَلَمْ يَعْلَم بِأَنَّ ٱللَّهَ يَرَىٰ" to ("al-ʿAlaq 14" to "العلق 14"),
    "قُل لِّلْمُؤْمِنِينَ يَغُضُّوا۟ مِنْ أَبْصَٰرِهِمْ" to ("an-Nūr 30" to "النور 30"),
    "لَا تَقْنَطُوا۟ مِن رَّحْمَةِ ٱللَّهِ" to ("az-Zumar 53" to "الزمر 53"),
    "وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا" to ("aṭ-Ṭalāq 2" to "الطلاق 2"),
    "فَإِنِّى قَرِيبٌ" to ("al-Baqara 186" to "البقرة 186"),
    "إِنَّ ٱللَّهَ يُحِبُّ ٱلتَّوَّٰبِينَ" to ("al-Baqara 222" to "البقرة 222"),
    "أَلَا بِذِكْرِ ٱللَّهِ تَطْمَئِنُّ ٱلْقُلُوبُ" to ("ar-Raʿd 28" to "الرعد 28")
)

/** An eight-pointed star as one flat shape. */
private fun starPath(center: Offset, radius: Float): Path = Path().apply {
    for (k in 0 until 16) {
        val r = if (k % 2 == 0) radius else radius * 0.765f
        val a = Math.toRadians(k * 22.5)
        val x = center.x + r * kotlin.math.cos(a).toFloat()
        val y = center.y + r * kotlin.math.sin(a).toFloat()
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
private fun VerseCard(today: LocalDate, modifier: Modifier) {
    val look = LocalLook.current
    val (ar, ref) = VERSES[(today.toEpochDay() % VERSES.size).toInt()]
    val gold = Color(0xFFE9C46A)
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(look.t.deep)
            .drawBehind {
                // Two faint stars run off the corners.
                val r = 75.dp.toPx()
                drawPath(starPath(Offset(15.dp.toPx(), 15.dp.toPx()), r), gold.copy(alpha = 0.09f))
                drawPath(starPath(Offset(size.width - 15.dp.toPx(), size.height - 5.dp.toPx()), r), gold.copy(alpha = 0.09f))
            }
            .padding(7.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().border(1.dp, gold.copy(alpha = 0.55f), RoundedCornerShape(18.dp)).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text(ia("Verse of the day", "آية اليوم"), color = look.t.deepInk.copy(alpha = 0.7f), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(ia(ref.first, ref.second), color = gold, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            Text(ar, color = look.t.deepInk, fontSize = 26.sp, fontFamily = HisnType.quran(), lineHeight = 46.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Canvas(Modifier.size(width = 74.dp, height = 12.dp)) {
                val y = size.height / 2
                val line = gold.copy(alpha = 0.6f)
                drawLine(line, Offset(0f, y), Offset(size.width * 0.35f, y), 1.dp.toPx())
                drawLine(line, Offset(size.width * 0.65f, y), Offset(size.width, y), 1.dp.toPx())
                drawPath(Path().apply {
                    moveTo(size.width / 2, 0f); lineTo(size.width / 2 + y, y); lineTo(size.width / 2, size.height); lineTo(size.width / 2 - y, y); close()
                }, gold)
            }
        }
    }
}

@Composable
internal fun SmallPill(label: String, onClick: () -> Unit) {
    val look = LocalLook.current
    Text(
        label, color = look.t.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(look.t.soft).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

// ============================ Tools ============================

