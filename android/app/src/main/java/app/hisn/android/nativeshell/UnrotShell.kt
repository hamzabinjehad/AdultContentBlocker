package app.hisn.android.nativeshell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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

private data class UnrotNavItem(val label: String, val selected: ImageVector, val unselected: ImageVector)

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
        UnrotNavItem(titles[0], UnrotGlyphs.today, UnrotGlyphs.today),
        UnrotNavItem(titles[1], UnrotGlyphs.progress, UnrotGlyphs.progress),
        UnrotNavItem(titles[2], UnrotGlyphs.shield, UnrotGlyphs.shield),
        UnrotNavItem(titles[3], UnrotGlyphs.you, UnrotGlyphs.you)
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
    // "More tools" on You asks for another tab (a tool that lives on Protect or Forest).
    YouTabRequest.value?.let { tab ->
        androidx.compose.runtime.LaunchedEffect(tab) { YouTabRequest.value = null; onSelect(tab) }
    }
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
            onAdd = if (selectedTab == UNROT_TAB_PROTECT && hasRule) ({ addSheet = true }) else null,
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
                        HelpNowRing(onClick = state::openPause)
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 840.dp).fillMaxHeight()) {
                        topBar()
                        UnrotTabContent(PaddingValues(0.dp), selectedTab, copy, state, onOpen, scrollBehavior, onSelect) { addSheet = true }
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
                    // Android's own navigation bar, in the bar colour of the moment, with a gold pill.
                    val scheme = MaterialTheme.colorScheme
                    NavigationBar(
                        modifier = Modifier.dockLight(selectedTab, navItems.size, scheme.primary, trailing = if (selectedTab != 0) 64.dp else 0.dp),
                        containerColor = scheme.surfaceContainerLow,
                        tonalElevation = 0.dp
                    ) {
                        navItems.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { onSelect(index) },
                                modifier = if (index == UNROT_TAB_PROTECT) Modifier.coachTarget("tab-protect") else Modifier,
                                icon = { UnrotNavIcon(selectedTab == index, item) },
                                label = {
                                    Text(item.label, fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium)
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = scheme.primary,
                                    selectedTextColor = scheme.primary,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = scheme.onSurface.copy(alpha = .42f),
                                    unselectedTextColor = scheme.onSurface.copy(alpha = .46f)
                                )
                            )
                        }
                        // Help now from every other tab: a painted lifebuoy in a gold ring. On Today
                        // the gold Help now button is already under the thumb.
                        if (selectedTab != 0) Box(
                            Modifier.align(Alignment.CenterVertically).padding(start = 2.dp, end = 10.dp)
                        ) { HelpNowRing(onClick = state::openPause) }
                    }
                }
            ) { innerPadding ->
                UnrotTabContent(innerPadding, selectedTab, copy, state, onOpen, scrollBehavior, onSelect) { addSheet = true }
            }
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
                            (fadeIn(tween(200)) + slideInHorizontally(tween(240)) { it / 8 }) togetherWith
                                (fadeOut(tween(90)) + slideOutHorizontally(tween(140)) { -it / 10 })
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
    onNewRule: () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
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
                // Tab order is start -> end; in RTL the slide mirrors.
                val direction = if (isRtl) -1 else 1
                val sign = if (targetState > initialState) direction else -direction
                // the new page glides in on a spring and settles; the old one leaves quickly
                (slideInHorizontally(androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 320f,
                    visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1))) { sign * it / 5 } +
                    scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.985f) +
                    fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(HisnMotion.MediumMs, easing = FastOutSlowInEasing)) { -sign * it / 8 } +
                        fadeOut(tween(110)))
            },
            modifier = Modifier.fillMaxSize(),
            label = "unrot tab content"
        ) { tab ->
            when (tab) {
                0 -> UnrotTodayScreen(state = state, onOpen = onOpen, onSelectTab = onSelectTab, innerPadding = PaddingValues(0.dp))
                UNROT_TAB_FOREST -> ProgressContent(state = state, onOpen = onOpen)
                // Protect: the adult protection first, then the feeds rules (UnrotProtect.kt).
                UNROT_TAB_PROTECT -> UnrotProtectScreen(state = state, onOpen = onOpen,
                    onFocus = { FocusRequest.open.value = true }, onNewRule = onNewRule)
                else -> SettingsScreen(state = state, onOpen = onOpen)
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
    val spec = androidx.compose.animation.core.tween<Color>(450)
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
