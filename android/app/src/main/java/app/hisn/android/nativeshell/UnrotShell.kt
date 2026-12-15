package app.hisn.android.nativeshell

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R

/*
 * Unrot's own shell: tabs, top bar and the floating dock. The Islamic edition has IslamicShell;
 * the two editions share the engine and NativeShell's detail routing, never a scaffold, so work on
 * one app's look cannot move the other's.
 */

private data class UnrotNavItem(val label: String, val selected: ImageVector, val unselected: ImageVector, val art: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnrotScaffold(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    copy: ProtectionCopy,
    state: HisnState,
    onOpen: (String) -> Unit
) {
    // Four tabs (design/unrot-app-v2-2026-11-29): Shield and Rules are one tab, Protect.
    val titles = listOf(
        stringResource(R.string.tab_today),
        stringResource(R.string.tab_forest),
        stringResource(R.string.tab_protect),
        stringResource(R.string.tab_you)
    )
    val navItems = listOf(
        UnrotNavItem(titles[0], UnrotGlyphs.today, UnrotGlyphs.today, R.drawable.unlure_obj_sun),
        UnrotNavItem(titles[1], UnrotGlyphs.progress, UnrotGlyphs.progress, R.drawable.unlure_obj_sprout),
        UnrotNavItem(titles[2], UnrotGlyphs.shield, UnrotGlyphs.shield, R.drawable.unlure_obj_shield),
        UnrotNavItem(titles[3], UnrotGlyphs.you, UnrotGlyphs.you, R.drawable.unlure_obj_people)
    )
    val tagline = todayLine()
    // The prototype's living colour belongs to a screen: Today and Forest grow green, while Protect
    // and You sit in the lamp-lit room. Harder moments (cracked, night, Focus) colour every tab.
    val mood = rememberUnrotMood()
    val restTab = mood == app.hisn.core.GlassMood.GROWING && selectedTab != 0 && selectedTab != UNROT_TAB_FOREST
    val scheme = if (restTab) UnrotMood.restScheme(MaterialTheme.colorScheme) else MaterialTheme.colorScheme
    MaterialTheme(colorScheme = animateUnrotScheme(scheme)) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // "+ Add" on Protect opens one sheet for every kind of rule.
    var addSheet by rememberSaveable { mutableStateOf(false) }
    if (addSheet) UnrotNewRuleSheet(state, onDismiss = { addSheet = false }, onOpen = onOpen)
    var helpSheet by rememberSaveable { mutableStateOf(false) }
    if (helpSheet) ProgressExplainerSheet(onDismiss = { helpSheet = false })
    // The lifebuoy opens Help now: a red hard-moment button first, then the other ways (14 Dec).
    var helpNow by rememberSaveable { mutableStateOf(false) }
    if (helpNow) UnrotHelpNowSheet(state, onOpen, onDismiss = { helpNow = false })
    // The Add action belongs to Feeds, never to the adult-protection area.
    var protectFeeds by rememberSaveable { mutableStateOf(false) }
    // "This tree has dried": the hard-moment sheet sets it when adult content got through (UnrotTrees.kt).
    UnrotTrees.slip.value?.let { slip ->
        UnrotSlipMoment(slip, onBreathe = state::openPause, onNote = { onOpen("notes") }, onShield = { onSelect(UNROT_TAB_PROTECT) },
            onDismiss = { UnrotTrees.slip.value = null })
    }

    val shellContext = androidx.compose.ui.platform.LocalContext.current
    var ruleTick by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { ruleTick++; onPauseOrDispose { } }
    val hasRule = remember(ruleTick, selectedTab, addSheet, state.shortVideos.on, state.blockedApps.size, state.appLimits.size, state.limit.on) {
        unrotHasRule(shellContext, state)
    }
    val topBar: @Composable () -> Unit = {
        // Today and Forest carry their own titles (the date and status word, the forest's level).
        if (selectedTab != 0 && selectedTab != UNROT_TAB_FOREST) UnrotTopBar(
            selectedTab = selectedTab,
            titles = titles,
            tagline = tagline,
            scrollBehavior = scrollBehavior,
            state = state,
            // "+" once a rule exists; before it, the written rule on Protect leads (BEST-OF-BOTH 5).
            onAdd = if (selectedTab == UNROT_TAB_PROTECT && protectFeeds && hasRule) ({ addSheet = true }) else null,
            onHelp = if (selectedTab == UNROT_TAB_FOREST) ({ helpSheet = true }) else null
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                    containerColor = Color.Transparent
                ) {
                    Spacer(Modifier.height(24.dp))
                    navItems.forEachIndexed { index, item ->
                        NavigationRailItem(
                            selected = selectedTab == index,
                            onClick = { onSelect(index) },
                            // The tour's third stop lights the real Protect tab (UnrotIdeasTour.kt).
                            modifier = if (index == UNROT_TAB_PROTECT) Modifier.coachTarget("tab-protect") else Modifier,
                            icon = { UnrotNavIcon(selectedTab == index, item) },
                            label = { Text(item.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = Color.White.copy(alpha = .55f).compositeOver(MaterialTheme.colorScheme.primary),
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = .30f).compositeOver(MaterialTheme.colorScheme.background),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .8f),
                                unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .8f)
                            )
                        )
                    }
                    if (selectedTab != 0) {
                        Spacer(Modifier.height(16.dp))
                        HelpNowRing(onClick = { helpNow = true })
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 840.dp).fillMaxHeight()) {
                        topBar()
                        UnrotTabContent(PaddingValues(0.dp), selectedTab, copy, state, onOpen, scrollBehavior, onSelect,
                            onProtectAreaChange = { protectFeeds = it }) { addSheet = true }
                    }
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = topBar,
                bottomBar = {
                    // The same dock as the iPhone: a floating capsule with the four places as painted
                    // objects, and Help now as its own circle on every tab but Today.
                    UnrotDock(navItems, selectedTab, onSelect, onHelp = { helpNow = true })
                }
            ) { innerPadding ->
                UnrotTabContent(innerPadding, selectedTab, copy, state, onOpen, scrollBehavior, onSelect,
                    onProtectAreaChange = { protectFeeds = it }) { addSheet = true }
            }
        }
    }
}
}

/**
 * The phone's tab bar, as the iPhone draws it: a floating stone capsule, each place a painted object
 * (full colour when chosen, nearly grey when not) over its name, the chosen one on a lighter pill.
 * Help now sits beside it as its own circle with the lifebuoy.
 */
@Composable
private fun UnrotDock(items: List<UnrotNavItem>, selected: Int, onSelect: (Int) -> Unit, onHelp: (() -> Unit)?) {
    // The dock is always dark, including over the ivory background.
    val gold = Color(0xFFFFE3A4)
    val stone = Brush.verticalGradient(listOf(Color(0xFF2A2D2B), Color(0xFF171A19)))
    val edge = Brush.verticalGradient(listOf(Color.White.copy(alpha = .21f), Color.White.copy(alpha = .055f)))
    val selectedFill = Brush.verticalGradient(listOf(Color(0xFF56472F), Color(0xFF352F24)))
    val shell = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
    val tabShape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)
    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
    val grey = remember { androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(.15f) }) }
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                .shadow(12.dp, shell, clip = false).clip(shell).background(stone)
                .border(1.dp, edge, shell).padding(4.dp).selectableGroup()
        ) {
            items.forEachIndexed { index, item ->
                val on = selected == index
                val lift = tabLift(on)
                Column(
                    Modifier.weight(1f).heightIn(min = 58.dp).fillMaxHeight().clip(tabShape)
                        .then(if (on) Modifier.background(selectedFill).border(1.dp, gold.copy(alpha = .36f), tabShape) else Modifier)
                        .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab) { onSelect(index) }
                        // The tour's third stop lights the real Protect tab (UnrotIdeasTour.kt).
                        .then(if (index == UNROT_TAB_PROTECT) Modifier.coachTarget("tab-protect") else Modifier)
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(item.art), contentDescription = null,
                        colorFilter = if (on) null else grey, alpha = if (on) 1f else .7f,
                        modifier = Modifier.size(28.dp).graphicsLayer {
                            val s = 1f + 0.12f * lift.value
                            scaleX = s; scaleY = s
                            translationY = -1.dp.toPx() * lift.value
                        }
                    )
                    Text(item.label, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = if (on) gold else Color(0xFFE0E3DF), maxLines = if (largeText) 2 else 1,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
        }
        if (onHelp != null) {
            val label = stringResource(R.string.ut_help_now)
            Box(
                Modifier.size(58.dp).coachTarget("today-helpnow").shadow(10.dp, CircleShape, clip = false).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF493530), Color(0xFF271F1D))))
                    .border(1.dp, UnrotBlush.copy(alpha = .46f), CircleShape)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onHelp)
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.unlure_obj_lifebuoy), contentDescription = null,
                    modifier = Modifier.size(38.dp))
            }
        }
    }
}

@Composable
private fun UnrotNavIcon(selected: Boolean, item: UnrotNavItem) {
    val lift = tabLift(selected)
    Icon(
        if (selected) item.selected else item.unselected, contentDescription = null,
        modifier = Modifier.graphicsLayer {
            val s = 1f + 0.14f * lift.value
            scaleX = s; scaleY = s
            translationY = -1.5.dp.toPx() * lift.value
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnrotTopBar(
    selectedTab: Int,
    titles: List<String>,
    tagline: String,
    scrollBehavior: TopAppBarScrollBehavior,
    state: HisnState,
    onAdd: (() -> Unit)?,
    onHelp: (() -> Unit)?
) {
    val bg = MaterialTheme.colorScheme.background
    val reduceMotion = LocalReduceMotion.current
    TopAppBar(
        actions = {
            if (onHelp != null) {
                IconButton(onClick = onHelp) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline,
                        contentDescription = stringResource(R.string.explain_progress_title))
                }
            }
            // Help now is in the dock on every tab but Today; the bar keeps only the page's own action.
            if (onAdd != null) {
                RoundBarButton(onClick = onAdd, label = stringResource(R.string.ut_new_rule), gold = false) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
        },
        title = {
            Row(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 10 }) togetherWith
                                    (fadeOut(tween(80)) + slideOutHorizontally(tween(120)) { -it / 12 })
                            }
                        },
                        label = "unrot top bar title"
                    ) { tab ->
                        Text(titles[tab], style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, lineHeight = 34.sp))
                    }
                    AnimatedVisibility(
                        visible = selectedTab == 0,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(100))
                    ) {
                        Text(tagline, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        scrollBehavior = scrollBehavior,
        // No hard band once the page scrolls; the page fades out under the title instead.
        modifier = Modifier.drawBehind {
            val f = scrollBehavior.state.overlappedFraction.coerceIn(0f, 1f)
            if (f > 0f) drawRect(
                Brush.verticalGradient(0f to bg.copy(alpha = f), 0.72f to bg.copy(alpha = f), 1f to Color.Transparent),
                size = size.copy(height = size.height + 28.dp.toPx())
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnrotTabContent(
    innerPadding: PaddingValues,
    selectedTab: Int,
    copy: ProtectionCopy,
    state: HisnState,
    onOpen: (String) -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    onSelectTab: (Int) -> Unit,
    onProtectAreaChange: (Boolean) -> Unit,
    onNewRule: () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduceMotion = LocalReduceMotion.current
    Box(
        modifier = Modifier
            .padding(innerPadding)
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentAlignment = Alignment.TopStart
    ) {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    // Tab order is start -> end; in RTL the slide mirrors.
                    val direction = if (isRtl) -1 else 1
                    val sign = if (targetState > initialState) direction else -direction
                    // A short, quiet move preserves context without delaying the next task.
                    (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { sign * it / 8 } +
                        scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.99f) +
                        fadeIn(tween(160))) togetherWith
                        (slideOutHorizontally(tween(150, easing = FastOutSlowInEasing)) { -sign * it / 12 } +
                            fadeOut(tween(90)))
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "unrot tab content"
        ) { tab ->
            when (tab) {
                0 -> UnrotTodayScreen(state = state, onOpen = onOpen, onSelectTab = onSelectTab, innerPadding = PaddingValues(0.dp))
                UNROT_TAB_FOREST -> ProgressContent(state = state, onOpen = onOpen)
                // Protect switches between adult layers and feed rules (UnrotProtect.kt).
                UNROT_TAB_PROTECT -> UnrotProtectScreen(state = state, onOpen = onOpen,
                    onFocus = { FocusRequest.open.value = true }, onNewRule = onNewRule,
                    onAreaChange = onProtectAreaChange)
                else -> SettingsScreen(state = state, onOpen = onOpen, onForest = { onSelectTab(UNROT_TAB_FOREST) })
            }
        }
        // "Yes, I did": five seconds to undo before today's tree dries (UnrotTrees.brokeSoon).
        UnrotTrees.pendingSlip.value?.let { pending ->
            val context = androidx.compose.ui.platform.LocalContext.current
            androidx.compose.runtime.LaunchedEffect(pending) {
                kotlinx.coroutines.delay(UnrotTrees.UNDO_MS)
                UnrotTrees.commitSlip(context, pending)
            }
            UndoSlipBar(
                onUndo = { UnrotTrees.pendingSlip.value = null },
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp)
                    .padding(bottom = if (selectedTab == 0) 150.dp else 16.dp)
            )
        }
    }
}

/** "Today's tree will dry" with Undo, while the five seconds run. */
@Composable
private fun UndoSlipBar(onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(Color(0xFF2A2620)).border(1.dp, Color.White.copy(alpha = .08f), shape)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.ut2_undo_body), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF3EAD6),
            modifier = Modifier.weight(1f))
        androidx.compose.material3.TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.ut2_undo), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Help now in the dock: the painted lifebuoy in a thin gold ring, 48 dp to touch. */
@Composable
private fun HelpNowRing(onClick: () -> Unit) {
    val label = stringResource(R.string.ut_help_now)
    Box(
        Modifier.size(52.dp).clip(CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF2C2418), Color(0xFF15120D))))
                .border(1.5.dp, Brush.verticalGradient(listOf(Color(0xFFF8E8C0), Color(0xFFC59A4F))), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.unrot_3d_lifebuoy),
                contentDescription = null, modifier = Modifier.size(30.dp))
        }
    }
}

/** A 38 dp round button in the top bar: Breathe on a card, or the gold + for a new rule. */
@Composable
private fun RoundBarButton(onClick: () -> Unit, label: String, gold: Boolean, icon: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(
                if (gold) androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f).compositeOver(scheme.primary), scheme.primary))
                else androidx.compose.ui.graphics.Brush.verticalGradient(listOf(scheme.surfaceContainer, scheme.surfaceContainer))
            ),
            contentAlignment = Alignment.Center
        ) { icon() }
    }
}

/** Every colour of the scheme eases to its new value, so a tab change never flashes. */
@Composable
private fun animateUnrotScheme(target: androidx.compose.material3.ColorScheme): androidx.compose.material3.ColorScheme {
    val spec = if (LocalReduceMotion.current) snap() else tween<Color>(280)
    @Composable fun a(c: Color) = androidx.compose.animation.animateColorAsState(c, spec, label = "scheme").value
    return target.copy(
        primary = a(target.primary), onPrimary = a(target.onPrimary),
        primaryContainer = a(target.primaryContainer), onPrimaryContainer = a(target.onPrimaryContainer),
        background = a(target.background), onBackground = a(target.onBackground),
        surface = a(target.surface), onSurface = a(target.onSurface),
        surfaceVariant = a(target.surfaceVariant), onSurfaceVariant = a(target.onSurfaceVariant),
        surfaceContainerLow = a(target.surfaceContainerLow), surfaceContainer = a(target.surfaceContainer),
        surfaceContainerHigh = a(target.surfaceContainerHigh), surfaceContainerHighest = a(target.surfaceContainerHighest)
    )
}
