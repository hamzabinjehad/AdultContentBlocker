package app.hisn.android.nativeshell

import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.ui.input.pointer.pointerInput

import kotlinx.coroutines.launch

import androidx.compose.material.icons.rounded.Bedtime

import androidx.compose.material.icons.rounded.VideocamOff

import androidx.compose.material.icons.rounded.NotificationsActive

import androidx.compose.material.icons.rounded.PlayCircle

import androidx.compose.material.icons.rounded.Casino

import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown

import androidx.compose.material.icons.rounded.Lock

import androidx.compose.material.icons.rounded.HourglassTop

import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.semantics.onClick

import androidx.compose.ui.semantics.role

import androidx.compose.ui.semantics.clearAndSetSemantics

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.core.HonestStart
import app.hisn.core.SetupPlan
import app.hisn.core.SocialApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The general edition's setup: a short guided route built on what research and competitors showed
 * works and what does not. Repeated teaching pages stay available only through debug deep links.
 *
 *  - You point at your real apps (sorted by today's minutes when usage access is on) instead of
 *    answering a quiz about your habits. CleanPath's 13-question quiz and scare score are the
 *    opposite of this.
 *  - One three-way choice per app, mapped by [SetupPlan] to a rule the engine really has.
 *  - You try the real wait screen before anything is switched on.
 *  - A note to your late-night self: an if-then plan written while calm, shown at the hard moment.
 *  - The two Android switches come last, each with one line on why, and the plan is saved before
 *    them so nothing is lost if Android settings take a while.
 *
 * The Islamic edition keeps its own story-based setup in [Onboarding].
 */
interface UnrotSetupActions : OnboardingActions {
    /** Writes the plan into the real rules; false when a protection lock refuses the change. */
    fun applyPlan(plan: SetupPlan, note: String): Boolean
}

private enum class Step {
    // Default: one planting moment, essential personal choices, a personal projection and identity
    // moment, real protection switches and Doors, then the working app plan. The other pages remain
    // addressable through startAt for existing visual and regression checks.
    Hello, Sees, Plant, Grown,
    Name, Goals, Tried, When, Sleep, Feel, Instead, Answers, Start,
    Year, Cost, Tricks, Hard, Unlure,
    Switches, Doors, Solve, Glass, Wave,
    Demo0, Demo1, Demo2, Lives, Expect,
    Apps, Sort, Firm, Try, Quiet, Note, Notify, Plan, Hold, Done, Unlured, FirstDay,
    // Only on the short way: one real test before the first tree.
    Test
}

/** Repeated lessons retained for screenshot/debug deep links, not the default guided route. */
private val Retired = setOf(
    Step.Sees, Step.Grown, Step.Tried, Step.Feel, Step.Answers,
    Step.Cost, Step.Tricks, Step.Hard, Step.Solve, Step.Glass, Step.Wave,
    Step.Demo0, Step.Demo1, Step.Demo2, Step.Lives, Step.Expect,
    // Today shows the same three first-day steps for the first three days (UnrotTodayScreen).
    Step.FirstDay
)

/** The opening pages stand outside the five parts: no bar, no chapter. */
private val Opening = setOf(Step.Hello, Step.Sees, Step.Plant, Step.Grown)

/** Useful as editors, but redundant as extra stops in the default guided route. */
private val GuidedSkipped = setOf(Step.Sort, Step.Quiet)

/**
 * The pages that hold a short beat before "Continue" unlocks (owner, 10 Dec): a personal number
 * should land before anyone taps on. Under two seconds, and only on these three — often enough
 * to feel deliberate, rare enough not to drag.
 */
private val WaitBeat = setOf(Step.Year, Step.Lives, Step.Expect)

/** Pages built to fit one screen: they lay themselves out with weights instead of scrolling. */
private val Fitted = setOf(Step.Hello, Step.Sees, Step.Plant, Step.Grown, Step.Name, Step.Goals, Step.Tried, Step.When, Step.Sleep,
    Step.Feel, Step.Instead, Step.Unlure, Step.Sort, Step.Firm, Step.FirstDay, Step.Unlured, Step.Wave, Step.Hard, Step.Solve, Step.Notify, Step.Plan, Step.Tricks, Step.Glass, Step.Expect, Step.Cost)

/** The height, in dp, that a fitted page needs before anything is cut off (measured on a 360 x 640 screen, 3 Dec). */
private val FitNeeds = mapOf(Step.Hello to 400, Step.Plant to 410, Step.Sees to 540, Step.Goals to 600, Step.When to 580, Step.Sleep to 560, Step.Feel to 630, Step.Instead to 700,
    Step.Start to 560, Step.Solve to 480, Step.Expect to 550, Step.FirstDay to 560, Step.Tried to 470, Step.Name to 420, Step.Unlured to 420)

/** Scrolling pages whose body shares the free height under the title instead of hanging at the top. */
private val Balanced = setOf(Step.Answers, Step.Demo0, Step.Demo1, Step.Demo2, Step.Lives, Step.Apps, Step.Try, Step.Quiet, Step.Note)

/**
 * The four parts of the guided route, one bar segment each: about you, the cost, protection, your
 * plan (11 Dec). Only parts that have pages on the route: an empty segment never filled.
 */
private val Chapters = listOf(R.string.s3_bar_you, R.string.s3_bar_cost, R.string.s3_bar_protect, R.string.s3_bar_plan)

/** The bar part (0..3) of a step on the guided route; [chapterOf] still sets each page's light. */
private fun barPart(step: Step): Int = if (step == Step.Unlure) 2 else when (chapterOf(step)) {
    0 -> 0
    1 -> 1
    2 -> 2
    else -> 3
}

private fun chapterOf(step: Step): Int = when (step) {
    Step.Hello, Step.Sees, Step.Plant, Step.Grown, Step.Name, Step.Goals, Step.Tried, Step.When, Step.Sleep, Step.Feel, Step.Instead, Step.Answers, Step.Start -> 0
    Step.Year, Step.Cost, Step.Tricks, Step.Hard, Step.Unlure -> 1
    Step.Switches, Step.Doors, Step.Solve, Step.Glass, Step.Wave -> 2
    Step.Demo0, Step.Demo1, Step.Demo2, Step.Lives, Step.Expect -> 3
    else -> 4
}

/** Which way through the setup was taken ("quick" or "guided"): one word on this phone, never an answer. */
private fun rememberPath(context: android.content.Context, path: String) {
    context.getSharedPreferences("unrot-setup", android.content.Context.MODE_PRIVATE).edit().putString("path", path).apply()
}

// Quick setup starts with protection. Do not count the skipped personal chapters.
private val shortParts = listOf(Step.Switches, Step.Doors, Step.Apps)

/** How full the current chapter's segment is, 0..1 (the welcome and the finish show no bar). */
private fun chapterFill(step: Step, fraction: Float = 1f): Float {
    val steps = Step.entries.filter {
        barPart(it) == barPart(step) && it !in Opening && it !in Retired && it !in GuidedSkipped &&
            it != Step.Done && it != Step.Unlured && it != Step.FirstDay && it != Step.Test
    }
    // A deep-linked editor still reports the position of the step it edits, not an empty segment.
    val routeStep = when (step) {
        Step.Sort -> Step.Firm
        Step.Quiet -> Step.Try
        else -> step
    }
    val at = steps.indexOf(routeStep)
    return if (at < 0) 0f else (at + fraction.coerceIn(0f, 1f)) / steps.size
}

/** The Glasshouse gold: bright on the dark page, deeper on the light one so it still reads. */
@Composable
private fun glassGold(): Color = if (LocalDarkTheme.current) Color(0xFFE7C684) else Color(0xFFB07A12)

private val QuietPresets = listOf(
    Triple(R.string.unrot_setup_quiet_nights, 22 * 60, 7 * 60),
    Triple(R.string.unrot_setup_quiet_late, 23 * 60, 6 * 60),
    Triple(R.string.unrot_setup_quiet_work, 9 * 60, 17 * 60)
)

/** "start,end" in minutes, or "none". Kept as text so it survives rotation and process death. */
private fun quietWindow(text: String): Pair<Int, Int> =
    text.split(',').takeIf { it.size == 2 }?.let { (a, b) ->
        val s = a.toIntOrNull(); val e = b.toIntOrNull()
        if (s != null && e != null && s in 0 until 1440 && e in 0 until 1440 && s != e) s to e else null
    } ?: (-1 to -1)

@Composable
fun UnrotOnboarding(actions: UnrotSetupActions, refresh: Int, initialReason: String, startAt: String = "") {
    // [startAt] opens one page directly: only the screenshot tests pass it.
    var step by rememberSaveable { mutableStateOf(runCatching { Step.valueOf(startAt) }.getOrDefault(Step.Hello)) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // The seed on the third page: planted by the gold button or a tap on the jar.
    var seedPlanted by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf("") }
    var bed by rememberSaveable { mutableStateOf(23 * 60) }
    var wake by rememberSaveable { mutableStateOf(7 * 60) }
    var feelOwn by rememberSaveable { mutableStateOf("") }
    var insteadOwn by rememberSaveable { mutableStateOf("") }
    // One brass object per own "instead" entry, in order (setup only; the words are what is saved).
    var insteadIcons by rememberSaveable { mutableStateOf("") }
    // "Who gets what" lists the apps that were picked when it opened, so one set free stays in view.
    var sortText by rememberSaveable { mutableStateOf("") }
    var firmAt by rememberSaveable { mutableStateOf(0) }
    var trickAt by rememberSaveable { mutableStateOf(0) }
    var costAt by rememberSaveable { mutableStateOf(0) }
    // "Close the back doors": 0 the three doors, 1 the Secure Folder (only when there is one), 2 what is closed.
    var doorsAt by rememberSaveable { mutableStateOf(0) }
    var doorsSeeded by rememberSaveable { mutableStateOf(false) }
    var picturesWanted by rememberSaveable { mutableStateOf(SetupDoors.picturesSupported) }
    var spaceBlocked by rememberSaveable { mutableStateOf(false) }
    var doorsTick by remember { mutableStateOf(0) }
    var forward by rememberSaveable { mutableStateOf(true) }
    // A second tap during a page change must not answer or advance the incoming page.
    var navLocked by remember { mutableStateOf(false) }
    var chosenText by rememberSaveable { mutableStateOf<String?>(null) }
    var strengthText by rememberSaveable { mutableStateOf("") }
    var adult by rememberSaveable { mutableStateOf(true) }
    var quiet by rememberSaveable { mutableStateOf("${22 * 60},${7 * 60}") }
    var guidedQuiet by rememberSaveable { mutableStateOf(quiet) }
    var quietTouched by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf(initialReason) }
    var age by rememberSaveable { mutableStateOf("") }
    var preview by rememberSaveable { mutableStateOf<String?>(null) }
    var saved by rememberSaveable { mutableStateOf(false) }
    // The short way in, and the welcome's gold button: the adult switches, the apps, a test when one
    // can run, the first tree. No question, no lesson, no offer. The story, the personal questions,
    // quiet hours, the note and notifications stay in the guided setup (and Replay setup).
    var quick by rememberSaveable { mutableStateOf(false) }
    // About you: every answer is used (see UnrotAnswers).
    var name by rememberSaveable { mutableStateOf("") }
    var goalsText by rememberSaveable { mutableStateOf("") }
    // More than one hard moment can be picked; the first in this order leads where one is needed.
    var whenText by rememberSaveable { mutableStateOf("") }
    var feelText by rememberSaveable { mutableStateOf("") }
    var insteadText by rememberSaveable { mutableStateOf("") }
    var guessMinutes by rememberSaveable { mutableStateOf(180) }
    var guessSet by rememberSaveable { mutableStateOf(false) }
    var why by rememberSaveable { mutableStateOf(false) }
    // "Save my note": the note in the brass notebook with today's date, closing and kept, then the next page (UnrotIdeasNote.kt).
    var noteKept by rememberSaveable { mutableStateOf(false) }
    // Plus is offered once, after the seed is planted (see UnrotPlusOffer.kt). Builds with no shop skip it.
    var plusOffer by rememberSaveable { mutableStateOf(false) }
    var trialId by rememberSaveable { mutableStateOf<String?>(null) }
    var worked by rememberSaveable { mutableStateOf(false) }
    // The pledge: the seed is planted once the person has held the button all the way.
    var planted by rememberSaveable { mutableStateOf(false) }
    // The first tree (setup v2): its kind, when the person's day ends, and the evening question.
    val treeContext = LocalContext.current
    var seedKind by rememberSaveable {
        mutableStateOf(UnrotSeeds.mine(treeContext)?.takeIf { app.hisn.core.TreeRuns.seedMinutes(it) == 0L } ?: "oak")
    }
    var dayEnd by rememberSaveable { mutableStateOf(UnrotTrees.dayEndHour(treeContext)) }
    var dayEndTouched by rememberSaveable { mutableStateOf(false) }
    var eveningMode by rememberSaveable {
        mutableStateOf(UnrotEvening.mode(treeContext).takeIf { it != UnrotEvening.OFF } ?: UnrotEvening.DAILY)
    }
    // The plan is written once the plan step is passed; until then "not saved" means nothing.
    var saveError by rememberSaveable { mutableStateOf(false) }
    var liveRows by rememberSaveable { mutableIntStateOf(0) }
    var planTried by rememberSaveable { mutableStateOf(false) }
    // The night page was answered (not skipped): the pledge and the answers may then name the bedtime.
    var sleepSet by rememberSaveable { mutableStateOf(false) }
    // "Make it live": 0 waiting, 1 turning the rows on one by one, 2 live; and how many rows are lit.
    var liveStage by rememberSaveable { mutableIntStateOf(0) }
    var liveLit by rememberSaveable { mutableIntStateOf(0) }
    // The short line shown when an answer is picked: its text and a counter that starts it again.
    var react by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    fun reactTo(res: Int?) { if (res != null) react = res to ((react?.second ?: 0) + 1) }
    // Notifications answered: the page says one line, then goes on.
    var notifyGoing by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberHisnHaptics()
    val reduceMotion = LocalReduceMotion.current
    fun lockNavigation(): Boolean {
        if (navLocked) return false
        navLocked = true
        scope.launch {
            if (!reduceMotion) kotlinx.coroutines.delay(320)
            navLocked = false
        }
        return true
    }
    fun split(text: String) = text.split(',').filter { it.isNotEmpty() }.toSet()
    val goals = split(goalsText)
    val feel = split(feelText)
    val instead = split(insteadText)
    val whens = split(whenText)
    val whenKey = listOf("night", "morning", "stressed", "bored", "between").firstOrNull { it in whens } ?: ""

    val context = LocalContext.current
    val apps by produceState<List<SetupApp>?>(initialValue = null, refresh) {
        value = withContext(Dispatchers.IO) { loadSetupApps(context) }
    }
    val usageOn = remember(refresh) { Usage.hasAccess(context) }
    val feedApps = apps.orEmpty().filter { it.known }.map { it.packageName }.toSet()
    val point by produceState<StartingPoint?>(initialValue = null, refresh, feedApps) {
        value = withContext(Dispatchers.IO) { StartingPoints.read(context, feedApps) }
    }
    // Apps the person really uses come first in the suggestion; known feed apps otherwise.
    val used = point?.apps?.filter { it.second > 5 * 60_000L }?.map { it.first }?.toSet().orEmpty()
    val chosen: Set<String> = chosenText?.split(',')?.filter { it.isNotEmpty() }?.toSet()
        ?: apps?.filter { it.suggested && (used.isEmpty() || it.packageName in used) }?.map { it.packageName }?.toSet()
        ?: emptySet()
    val topApp = point?.apps?.firstOrNull { it.first in chosen }?.first ?: chosen.firstOrNull()
    // Goals pre-set how firm each app is; the person's own pick on the Firm step wins.
    fun goalStrength(pkg: String): SetupPlan.Strength? = when {
        "evenings" in goals && pkg == topApp -> SetupPlan.Strength.LIMIT
        // "Have you tried before?": a gentle, steady or firm first suggestion.
        tried == "many" -> SetupPlan.suggested(pkg)
        tried == "few" -> SetupPlan.Strength.LIMIT
        tried == "first" -> SetupPlan.Strength.WAIT
        "focus" in goals -> SetupPlan.Strength.WAIT
        "less" in goals -> SetupPlan.suggested(pkg)
        else -> null
    }
    val strengths: Map<String, SetupPlan.Strength> = chosen.associateWith { pkg ->
        strengthText.split(';').firstOrNull { it.startsWith("$pkg=") }
            ?.substringAfter('=')?.let { runCatching { SetupPlan.Strength.valueOf(it) }.getOrNull() }
            ?: goalStrength(pkg) ?: SetupPlan.suggested(pkg)
    }
    fun setStrength(pkg: String, strength: SetupPlan.Strength) {
        val others = strengthText.split(';').filter { it.isNotEmpty() && !it.startsWith("$pkg=") }
        strengthText = (others + "$pkg=${strength.name}").joinToString(";")
    }
    val labels = apps.orEmpty().associate { it.packageName to it.label }
    // A measured week under 20 minutes a day is too thin to turn into "days a year": the person may
    // set their usual day instead, and until they do the sums are simply not shown (HonestStart).
    val measured = usageOn && point?.hasData == true
    val thin = measured && !HonestStart.usable(point!!.dailyMs)
    // With usage access on but nothing measured, only a guess the person really gave counts.
    val ownGuess = (!measured && (guessSet || !usageOn)) || (thin && guessSet)
    val dailyMs = if (ownGuess) guessMinutes * 60_000L else if (measured) point!!.dailyMs else 0L
    val estimate = ownGuess
    // A thin week nobody corrected: no "days a year" anywhere.
    val noSums = thin && !guessSet

    /** Quiet hours from the answers, until the person drags the dial themselves. */
    fun suggestQuiet() {
        if (quietTouched) return
        val start = when {
            "sleep" in goals || "night" in whens -> 23 * 60
            "mornings" in goals || "morning" in whens -> 6 * 60
            else -> 22 * 60
        }
        val end = if ("mornings" in goals || ("morning" in whens && "night" !in whens)) 9 * 60 else 7 * 60
        quiet = "$start,$end"
    }

    val previewPkg = preview
    if (previewPkg != null) {
        val dismiss = { preview = null }
        BackHandler(onBack = dismiss)
        OpenWaitScreen(
            appLabel = labels[previewPkg] ?: stringResource(R.string.welcome_sample_app),
            appPackage = previewPkg,
            seconds = SetupPlan.WAIT_SECONDS,
            openedToday = 2,
            closedToday = 0,
            reason = note.trim(),
            onClose = dismiss,
            onOpen = dismiss,
            preview = true
        )
        return
    }

    fun plan(): SetupPlan {
        // Quiet hours close the chosen apps; with none chosen there is nothing for them to close.
        val (start, end) = if (strengths.isEmpty()) -1 to -1 else quietWindow(quiet)
        return SetupPlan(strengths, adult || "adult" in goals, start, end)
    }
    val accessOn = remember(refresh) { actions.protectionState("accessibility") } == OnboardingProtectionState.ON
    val notificationsOn = remember(refresh) { actions.granted("notifications") }
    // The app to test with: one that closes a feed or the whole app first, then one that waits.
    val testApp = remember(chosen, strengths, refresh) {
        chosen.sortedBy { if (strengths[it] == SetupPlan.Strength.WAIT) 1 else 0 }
            .firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }
    }
    val canTest = accessOn && testApp != null
    fun go(target: Step, ahead: Boolean = true) {
        if (step == Step.Test && target != Step.Test) {
            val result = app.hisn.android.ShieldMoments.finish(trialId)
            worked = target == Step.Done && result
            trialId = null
        }
        if (target == Step.Apps || target == Step.Test) worked = false
        forward = ahead
        react = null
        notifyGoing = false
        saveError = false
        if (target == Step.Plan) { liveStage = 0; liveLit = 0 }
        step = target
    }
    val hasSpace = remember { SetupDoors.secureFolder(context) }
    fun enterDoors() {
        if (!doorsSeeded) { SetupDoors.seed(context); doorsSeeded = true }
        doorsAt = 0
        go(Step.Doors)
    }
    /** Forward inside the back doors; true once its last page is done. */
    fun doorsNext(block: Boolean = true): Boolean {
        when (doorsAt) {
            0 -> {
                // A request opens a consent dialog. Only its persisted result belongs on the summary.
                val requestPictures = picturesWanted && SetupDoors.picturesSupported && !actions.checkOn("images")
                picturesWanted = false
                if (requestPictures) actions.setCheck("images", true)
                doorsAt = if (hasSpace && !spaceBlocked) 1 else 2
            }
            1 -> {
                if (block) {
                    spaceBlocked = actions.blockApp(SetupDoors.SECURE_FOLDER)
                    if (!spaceBlocked) return false
                }
                doorsAt = 2
            }
            else -> return true
        }
        return false
    }
    fun doorsBack() {
        when (doorsAt) {
            0 -> go(Step.Switches, false)
            2 -> doorsAt = if (hasSpace && !spaceBlocked) 1 else 0
            else -> doorsAt = 0
        }
    }
    fun saveAnswers() { UnrotAnswers.save(context, goals, whenKey, feel, instead); UnrotAnswers.saveOwn(context, feelOwn.trim(), insteadOwn.trim()) }
    /** Saves the first tree with the tree rule's own stores: the kind, the day end, the evening question. */
    fun plantFirstTree() {
        runCatching {
            UnrotTrees.setDayEndHour(context, dayEnd)
            UnrotEvening.setMode(context, eveningMode)
            val forest = UnrotTrees.read(context)
            // A willow after a dry day is the rule's own seed: it stays, and the choice starts tomorrow.
            if (forest.todayDry || forest.todayKind == app.hisn.core.TreeRuns.WILLOW) UnrotSeeds.setMine(context, seedKind)
            else UnrotSeeds.setToday(context, forest.today, seedKind)
        }
    }
    val costAdult = adult || "adult" in goals
    val costLast = if (costAdult) 3 else 2
    fun next(skip: Boolean = false) {
        if (!lockNavigation()) return
        if (quick) when (step) {
            Step.Switches -> { enterDoors(); return }
            Step.Doors -> { if (doorsNext()) go(Step.Apps); return }
            // The plan is written as soon as the apps are picked: there is no summary page to confirm.
            Step.Apps -> {
                saveAnswers()
                actions.savePersonal(name.trim(), "", "")
                saved = actions.applyPlan(plan(), note.trim()); planTried = true
                if (!saved) { saveError = true; return }
                go(if (canTest) Step.Test else Step.Done); return
            }
            Step.Test -> { go(Step.Done); return }
            // No Plus offer here: its numbers come from the usage and answers the short way never asked for.
            // Plus is offered later at a real limit, the fourth timed rule.
            Step.Done -> { plantFirstTree(); actions.completeSetup(); return }
            Step.Hello -> {}
            else -> {}
        }
        when (step) {
            Step.Hello -> { quick = false; rememberPath(context, "guided"); go(Step.Plant) }
            Step.Sees -> go(Step.Plant)
            // The first press plants the seed; the second goes on.
            Step.Plant -> if (!seedPlanted) seedPlanted = true else go(Step.Name)
            Step.Grown -> go(Step.Name)
            Step.Name -> go(Step.Goals)
            Step.Goals -> go(Step.When)
            Step.Tried -> go(Step.When)
            Step.When -> { suggestQuiet(); go(Step.Sleep) }
            Step.Sleep -> {
                // Skipping leaves the hours suggested from "when"; an answer sets them half an hour before bed.
                if (!skip) { quiet = "${((bed - 30) % 1440 + 1440) % 1440},$wake"; quietTouched = true; sleepSet = true }
                go(Step.Instead)
            }
            Step.Feel -> go(Step.Instead)
            Step.Instead -> { saveAnswers(); go(Step.Start) }
            Step.Answers -> go(Step.Start)
            Step.Start -> { if (!usageOn) guessSet = true; go(Step.Year) }
            Step.Year -> go(Step.Unlure)
            Step.Cost -> if (costAt < costLast) costAt++ else go(Step.Tricks)
            Step.Tricks -> if (trickAt < 3) trickAt++ else go(Step.Hard)
            Step.Hard -> go(Step.Unlure)
            Step.Unlure -> go(Step.Switches)
            Step.Switches -> enterDoors()
            Step.Doors -> if (doorsNext()) go(Step.Apps)
            Step.Solve -> go(Step.Glass)
            Step.Glass -> go(Step.Wave)
            Step.Wave -> go(Step.Demo0)
            Step.Demo0 -> go(Step.Demo1)
            Step.Demo1 -> go(Step.Demo2)
            Step.Demo2 -> go(Step.Lives)
            Step.Lives -> go(Step.Expect)
            Step.Expect -> go(Step.Apps)
            // Choose an app, then choose its rule. Sort and Quiet remain available as editors,
            // but no longer add two more stops to every person's first run.
            Step.Apps -> if (chosen.isEmpty()) go(Step.Note) else { firmAt = 0; go(Step.Firm) }
            Step.Sort -> if (chosen.isEmpty()) go(Step.Note) else { firmAt = 0; go(Step.Firm) }
            // One app at a time: the button walks through them, then goes on.
            Step.Firm -> if (firmAt < chosen.size - 1) firmAt++ else go(Step.Try)
            Step.Try -> go(Step.Note)
            Step.Quiet -> go(Step.Note)
            Step.Note -> if (!skip && unrotEdition && note.isNotBlank()) noteKept = true else go(if (notificationsOn) Step.Plan else Step.Notify)
            Step.Notify -> {
                if (notifyGoing) return
                // The real request goes out at once; the page says one short line and goes on.
                if (!skip && !notificationsOn) actions.request("notifications")
                notifyGoing = true
                if (skip) reactTo(R.string.s3_notify_later) else { reactTo(R.string.s3_notify_ok); haptics.confirm() }

            }
            Step.Plan -> {
                if (liveStage == 2) { go(Step.Hold); return }
                if (liveStage == 1) return
                // The adult switches came first; the feed rules are written here, the moment it is pressed.
                saveAnswers()
                actions.savePersonal(name.trim(), "", "")
                val p = plan()
                saved = actions.applyPlan(p, note.trim()); planTried = true
                if (!saved) { saveError = true; return }
                liveRows = (if (p.adult) 1 else 0) + p.apps.size + (if (instead.isNotEmpty() || insteadOwn.isNotBlank()) 1 else 0) + (if (note.isNotBlank()) 1 else 0)
                liveStage = 1; liveLit = 0
            }
            Step.Hold -> go(Step.Done)
            Step.Done -> { plantFirstTree(); go(Step.Unlured) }
            Step.Unlured, Step.FirstDay -> if (PlusStores.create() != null || app.hisn.android.BuildConfig.DEBUG) plusOffer = true else actions.completeSetup()
            Step.Test -> go(Step.Done)
        }
    }
    fun back() {
        if (!lockNavigation()) return
        val order = Step.entries
        if (quick) when (step) {
            Step.Switches -> { quick = false; quiet = guidedQuiet; go(Step.Hello, false); return }
            Step.Apps -> { go(Step.Doors, false); return }
            Step.Doors -> { doorsBack(); return }
            Step.Test -> { go(Step.Apps, false); return }
            Step.Done -> { go(if (saved && canTest) Step.Test else Step.Apps, false); return }
            else -> {}
        }
        when (step) {
            Step.Hello -> return
            // Back follows the same short route as Next; retired lessons never unexpectedly return.
            Step.Plant -> go(Step.Hello, false)
            Step.Name -> go(Step.Plant, false)
            Step.When -> go(Step.Goals, false)
            Step.Instead -> go(Step.Sleep, false)
            Step.Start -> go(Step.Instead, false)
            Step.Unlure -> go(Step.Year, false)
            Step.Switches -> go(Step.Unlure, false)
            Step.Apps -> go(Step.Doors, false)
            Step.Firm -> if (firmAt > 0) firmAt-- else go(Step.Apps, false)
            Step.Tricks -> if (trickAt > 0) trickAt-- else go(Step.Cost, false)
            Step.Cost -> if (costAt > 0) costAt-- else go(Step.Year, false)
            Step.Note -> go(if (chosen.isEmpty()) Step.Apps else Step.Try, false)
            Step.Plan -> go(if (notificationsOn) Step.Note else Step.Notify, false)
            Step.Hold -> go(Step.Plan, false)
            Step.Done -> go(if (planTried && !saved) Step.Plan else Step.Hold, false)
            // The first tree is planted: there is nothing behind this page to go back to.
            Step.Unlured, Step.FirstDay -> {}
            Step.Test -> go(Step.Apps, false)
            Step.Doors -> doorsBack()
            else -> go(order[step.ordinal - 1], false)
        }
    }
    // Resume a pending transition after rotation without writing rules or requesting permission twice.
    androidx.compose.runtime.LaunchedEffect(step, liveStage, notifyGoing) {
        when {
            step == Step.Notify && notifyGoing -> {
                if (!reduceMotion) kotlinx.coroutines.delay(900)
                go(Step.Plan)
            }
            step == Step.Plan && liveStage == 1 && saved -> {
                if (!reduceMotion) {
                    val beat = (1250L / liveRows.coerceAtLeast(1)).coerceAtMost(290L)
                    while (liveLit < liveRows) {
                        kotlinx.coroutines.delay(beat)
                        liveLit++
                        if (liveRows <= 5) haptics.tick()
                    }
                } else liveLit = liveRows
                liveStage = 2
                haptics.confirm()
            }
            step == Step.Plan && liveStage == 2 && saved -> {
                kotlinx.coroutines.delay(if (reduceMotion) 450L else 950L)
                go(Step.Hold)
            }
        }
    }
    // System Back at the welcome screen leaves setup without marking it complete.
    BackHandler(enabled = step != Step.Hello && !plusOffer) { back() }
    if (saveError) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { saveError = false },
            title = { Text(stringResource(R.string.s3_save_error)) },
            text = { Text(stringResource(R.string.s3_save_detail)) },
            confirmButton = {
                TextButton(onClick = { saveError = false; next() }, enabled = !navLocked) {
                    Text(stringResource(R.string.s3_save_retry))
                }
            },
            dismissButton = {
                TextButton(onClick = { go(Step.Done) }) { Text(stringResource(R.string.s3_save_later)) }
            }
        )
    }
    // Round 4: one living background for the whole setup, made here, above the chapter cards and the
    // pages, so it never restarts between them (UnrotSetup3Round4C.kt).
    // On the Unlure page, once "Un" cuts the hook: the red room gives way to morning light.
    var unlureCut by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(step) { if (step != Step.Unlure) unlureCut = false }
    val freed = step == Step.Unlure && unlureCut
    val living = if (unrotEdition) rememberS3Living(part = if (freed) 2 else chapterOf(step), page = step, forward = forward) else null
    val livingStrength = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 1f else .45f
    if (plusOffer) {
        UnrotPlusOffer(minutesADay = if (noSums) 0 else (dailyMs / 60_000L).toInt(), onLeave = { plusOffer = false }, onDone = { actions.completeSetup() })
        return
    }

    val primary: String? = when (step) {
        Step.Hello -> stringResource(R.string.s3_hello_go)
        Step.Sees -> stringResource(R.string.s3_sees_go)
        Step.Plant -> stringResource(if (seedPlanted) R.string.s3_plant_watch else R.string.s3_plant_go)
        Step.Demo0 -> stringResource(R.string.demo_0_yes)
        Step.Demo1 -> stringResource(R.string.op_demo1_yes)
        Step.Demo2 -> stringResource(R.string.s3_demo2_go)
        // One tap answers it and the page goes on by itself.
        Step.Tried -> null
        // The pledge has its own hold button; "Next" appears once the seed is planted.
        Step.Hold -> if (planted) stringResource(R.string.unrot_setup_next) else null
        Step.Goals -> if (goals.isEmpty()) stringResource(R.string.s3_pick_least) else stringResource(R.string.s3_continue_n, goals.size)
        Step.When -> if (whens.isEmpty()) stringResource(R.string.s3_pick_least) else stringResource(R.string.s3_continue_n, whens.size)
        Step.Instead -> stringResource(if (instead.isEmpty() && insteadOwn.isBlank()) R.string.s3_pick_least else R.string.unrot_setup_next)
        Step.Sleep -> stringResource(R.string.s3_sleep_go)
        Step.Start -> stringResource(if (usageOn) R.string.s3_start_mine else R.string.s3_start_go)
        Step.Year -> stringResource(R.string.s3_year_go)
        Step.Cost -> stringResource(if (costAt < costLast) R.string.unrot_setup_next else R.string.why_cost_next)
        Step.Hard -> stringResource(R.string.unrot_setup_next)
        Step.Unlure -> stringResource(R.string.s3_unlure_go)
        Step.Glass -> stringResource(R.string.gl_next)
        Step.Answers -> stringResource(R.string.an_next)
        Step.Tricks -> stringResource(if (trickAt < 3) R.string.s3_tr_next else R.string.s3_tr_done)
        Step.Wave -> stringResource(R.string.unrot_setup_next)
        Step.Lives -> stringResource(R.string.vo_lives)
        Step.Expect -> stringResource(R.string.vo_expect)
        Step.Firm -> chosen.toList().getOrNull(firmAt + 1)?.let { stringResource(R.string.s3_firm_next, labels[it] ?: it) } ?: stringResource(R.string.s3_firm_right)
        Step.Solve -> stringResource(R.string.s3_solve_go)
        Step.Doors -> stringResource(when (doorsAt) { 0 -> R.string.s3_doors_go; 1 -> R.string.s3_space_go; else -> R.string.unrot_setup_next })
        Step.Apps -> if (chosen.isEmpty()) stringResource(R.string.unrot_setup_next)
            else pluralStringResource(R.plurals.unrot_setup_apps_next, chosen.size, chosen.size)
        Step.Try -> stringResource(R.string.unrot_setup_fair)
        Step.Note -> stringResource(R.string.unrot_setup_save_note)
        Step.Plan -> stringResource(when (liveStage) { 1 -> R.string.s3_plan_turning; 2 -> R.string.s3_plan_live; else -> R.string.plan_next })
        Step.Notify -> stringResource(R.string.s3_notify_go)
        Step.Test -> stringResource(if (trialId != null) R.string.unrot_setup_test_back else R.string.unrot_setup_test_skip)
        Step.Done -> stringResource(R.string.ob2_plant_go)
        Step.FirstDay -> stringResource(R.string.s3_fd_go)
        Step.Unlured -> stringResource(R.string.s3_unlured_go)
        else -> stringResource(R.string.unrot_setup_next)
    }
    val secondary: Pair<String, () -> Unit>? = if (step == Step.Doors && doorsAt == 1) stringResource(R.string.s3_space_skip) to { doorsNext(block = false); Unit }
    else if (quick) null else when (step) {
        // The questions are answered, never skipped (owner, 10 Dec): every page of the plan asks
        // something real, and the plan is only theirs if it is. Escapes stay only where forcing
        // would be wrong: a permission, the pledge, and the optional note. A name is personalisation,
        // never a requirement for protection.
        Step.Name -> if (name.isBlank()) stringResource(R.string.s3_skip) to { next(skip = true) } else null
        Step.Start -> if (!usageOn) stringResource(R.string.s3_start_real) to { actions.request("usage") } else null
        Step.Notify -> stringResource(R.string.notify_not_now) to { if (!notifyGoing) next(skip = true) }
        Step.Hold -> if (planted) null else stringResource(R.string.hold_skip) to { go(Step.Done) }
        Step.Note -> if (note.isBlank()) stringResource(R.string.unrot_setup_skip_note) to { next(skip = true) } else null
        else -> null
    }
    // The beat (WaitBeat): the page's own number lands first, the way on unlocks a breath later.
    var beatDone by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(step) {
        if (step in WaitBeat) { beatDone = false; kotlinx.coroutines.delay(1800); beatDone = true }
        else beatDone = true
    }
    val primaryOn = when (step) {
        Step.Name -> name.isNotBlank()
        Step.Apps -> !(chosen.isEmpty() && !adult)
        Step.Goals -> goals.isNotEmpty()
        Step.When -> whens.isNotEmpty()
        Step.Instead -> instead.isNotEmpty() || insteadOwn.isNotBlank()
        Step.Plan -> liveStage != 1
        Step.Notify -> !notifyGoing
        else -> true
    } && !navLocked

    if (why) WhySheet(step.name) { why = false }
    if (noteKept) androidx.compose.ui.window.Dialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        CpNotebookSaved(name, note) { noteKept = false; go(if (notificationsOn) Step.Plan else Step.Notify) }
    }

    // A Surface, not a bare background: it also sets the text colour for light and dark.
    // The finish is a green page: the one place the app celebrates with colour.
    // Only when it really works: "Almost set" stays on the plain page.
    // Setup v2: the end is "Plant your first tree" on the plain page, with the gold button like every step.
    val finish = false
    val surface by androidx.compose.animation.animateColorAsState(
        if (finish) UnrotFinishGreen else MaterialTheme.colorScheme.background, label = "finish"
    )
    val glow by androidx.compose.animation.animateColorAsState(if (freed) S3Gold else stepGlow(step), if (freed) tween(1400) else androidx.compose.animation.core.spring(), label = "glow")
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val redRoom by androidx.compose.animation.core.animateFloatAsState(
        if (unrotEdition && dark && !quick && chapterOf(step) == 1 && step != Step.Hello && !freed) 1f else 0f, tween(if (freed) 1400 else 600), label = "red room")
    val morning by androidx.compose.animation.core.animateFloatAsState(if (unrotEdition && dark && freed) 1f else 0f, tween(1400), label = "morning")
    androidx.compose.material3.Surface(
        color = surface,
        contentColor = if (finish) UnrotFinishPaper else MaterialTheme.colorScheme.onBackground
    ) {
    Column(
        Modifier
            .fillMaxSize()
            .then(if (finish) Modifier else Modifier.drawBehind {
                // The living background (round 4) under the wash; it watches taps without taking them.
                living?.draw(this, livingStrength)
                // A soft wash of the step's colour at the top: atmosphere, not decoration on content.
                drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(glow.copy(alpha = if (dark) 0.14f else 0.32f), Color.Transparent), endY = size.height * 0.32f
                    )
                )
                // v89: "What it does" is told in a dark red room, the one place the page changes colour.
                if (redRoom > 0f) drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF4A1210).copy(alpha = 0.62f * redRoom), Color(0xFF2A0B0B).copy(alpha = 0.30f * redRoom), Color(0xFF4A1210).copy(alpha = 0.50f * redRoom)))
                )
                // Unlure has cut the hook: warm gold above, the moss of what comes next below.
                if (morning > 0f) drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(0f to S3Gold.copy(alpha = 0.22f * morning), 0.55f to Color(0xFFB9C98A).copy(alpha = 0.10f * morning), 1f to Color(0xFFB9C98A).copy(alpha = 0.16f * morning))
                )
            })
            // The pages draw in their own layer, so each frame of the background redraws only the background.
            .then(if (living != null) Modifier.graphicsLayer() else Modifier)
            .s3LivingTaps(living)
            .safeDrawingPadding()
            .imePadding()
    ) {
        if (step == Step.Hello) {
            Text(stringResource(R.string.s3_brand).uppercase(appLocale()),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 4.sp),
                color = S3Gold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp))
        } else if (step in Opening || step == Step.FirstDay || step == Step.Unlured) {
            // The opening pages are bare: only a way back.
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp).heightIn(min = 48.dp)) {
                if (step != Step.FirstDay && step != Step.Unlured) androidx.compose.material3.IconButton(onClick = ::back) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.unrot_setup_back))
                }
            }
        } else if (step != Step.Done) {
            if (unrotEdition) {
                val index = if (quick) shortParts.indexOf(if (step == Step.Test) Step.Apps else step).coerceAtLeast(0) else barPart(step)
                val parts = if (quick) shortParts.size else Chapters.size
                val part = stringResource(if (!quick) Chapters[index] else when (step) {
                    Step.Doors -> R.string.s3_quick_doors
                    Step.Apps -> R.string.s3_quick_apps
                    Step.Test -> R.string.s3_quick_test
                    else -> R.string.s3_bar_protect
                })
                val fraction = when (step) {
                    Step.Doors -> when (doorsAt) { 0 -> if (hasSpace && !spaceBlocked) 1f / 3 else .5f; 1 -> 2f / 3; else -> 1f }
                    Step.Firm -> (firmAt + 1f) / chosen.size.coerceAtLeast(1)
                    else -> 1f
                }
                val fill = if (quick) {
                    if (step == Step.Apps && canTest) .5f else fraction
                } else chapterFill(step, fraction)
                SetupQuietBar(part = part, index = index, fill = fill,
                    spoken = stringResource(R.string.obg_chapter_progress, index + 1, parts, part),
                    onBack = ::back, onWhy = { why = true }, parts = parts)
            } else SetupBar(chapter = barPart(step), fill = chapterFill(step), onBack = ::back, onWhy = { why = true })
        }
        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    val sign = if (forward) 1 else -1
                    (slideInHorizontally(tween(280)) { sign * it / 6 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220)) { -sign * it / 8 } + fadeOut(tween(120)))
                }
            },
            label = "setup step"
        ) { shown ->
            val fitted = shown in Fitted || shown == Step.Start
            val pageScroll = rememberScrollState()
            // When a page goes on below the fold (small phones, large text), its bottom edge fades: the one sign that it scrolls.
            val more by androidx.compose.animation.core.animateFloatAsState(if (pageScroll.maxValue != Int.MAX_VALUE && pageScroll.canScrollForward) 1f else 0f, label = "more below")  // MAX_VALUE = not attached to anything
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().drawWithContent {
                drawContent()
                if (more > 0f) drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF070707).copy(alpha = .86f * more)),
                    startY = size.height - 34.dp.toPx(), endY = size.height), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 34.dp.toPx()))
            }) {
            Column(
                if (fitted) Modifier.fillMaxSize()
                    // On a short phone a fitted page keeps the height it needs and scrolls, instead of cutting off its last card.
                    .then(((FitNeeds[shown] ?: 0).dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)).let { need ->
                        if (need > maxHeight) Modifier.verticalScroll(pageScroll).height(need) else Modifier })
                    .padding(horizontal = 22.dp).padding(bottom = 6.dp)
                else Modifier
                    .fillMaxSize()
                    .verticalScroll(pageScroll)
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = if (fitted) Arrangement.Top else if (shown in Balanced) S3TitleThenMid(14.dp) else if (shown == Step.Switches) S3TitleThenMid(0.dp, after = 2) else if (shown == Step.Hold) S3TitleThenMid(14.dp, share = .45f, after = 2) else if (shown == Step.Test) Arrangement.spacedBy(14.dp, androidx.compose.ui.BiasAlignment.Vertical(-.3f)) else Arrangement.spacedBy(14.dp)
            ) {
                when (shown) {
                    Step.Hello -> S3Hello()
                    Step.Sees -> S3Sees()
                    Step.Plant -> S3Plant(seedPlanted) { seedPlanted = true }
                    Step.Grown -> S3Grown()
                    Step.Demo0 -> DemoStep(0, reason = initialReason)
                    Step.Demo1 -> DemoStep(1)
                    Step.Demo2 -> DemoStep(2)
                    Step.Name -> S3Name(name, onName = { name = it }, onDone = { if (name.isNotBlank()) next() })
                    Step.Goals -> S3GoalsStep(goals) { key ->
                        if (key !in goals) reactTo(s3ReactGoal(key))
                        goalsText = (if (key in goals) goals - key else goals + key).joinToString(",")
                    }
                    Step.Tried -> S3Tried(tried) { key ->
                        if (step == Step.Tried) { tried = key; scope.launch { kotlinx.coroutines.delay(900); if (step == Step.Tried) next() } }
                    }
                    Step.When -> S3WhenStep(whens, quietWindow(quiet)) { key ->
                        if (key !in whens) reactTo(s3ReactWhen(key))
                        whenText = (if (key in whens) whens - key else whens + key).joinToString(","); suggestQuiet()
                    }
                    Step.Sleep -> S3Sleep(name, bed, wake, { bed = it }, { wake = it })
                    Step.Feel -> S3FeelStep(feel, feelOwn, { key ->
                        if (key !in feel) reactTo(s3ReactFeel(key))
                        feelText = (if (key in feel) feel - key else feel + key).joinToString(",")
                    }) { feelOwn = it }
                    Step.Instead -> S3InsteadPicks(instead, insteadOwn, insteadIcons, { key ->
                        if (key !in instead) reactTo(s3ReactInstead(key))
                        insteadText = (if (key in instead) instead - key else instead + key).joinToString(",")
                    }, onOwn = { words, icons -> insteadOwn = words; insteadIcons = icons }, onAdded = { reactTo(R.string.s3_re_make) })
                    Step.Unlure -> S3Unlure { unlureCut = true }
                    Step.Sort -> S3Sort(split(sortText).toList().ifEmpty { chosen.toList() }, labels, strengths,
                        others = (apps?.size ?: 0) - (split(sortText) + chosen).size,
                        onStrength = { pkg, strength -> if (pkg !in chosen) chosenText = (chosen + pkg).joinToString(","); setStrength(pkg, strength) },
                        onFree = { pkg -> chosenText = (chosen - pkg).joinToString(",") },
                        rest = split(sortText).ifEmpty { chosen }.let { listed -> apps.orEmpty().map { it.packageName }.filter { it !in listed } })
                    Step.FirstDay -> {
                        // The app named on "Pause one app": one that waits for a breath when there is one.
                        val first = plan().apps.entries.sortedBy { if (it.value == SetupPlan.Strength.WAIT) 0 else 1 }.firstOrNull()
                        S3FirstDay(
                            switchesOn = activeSetupLayers(actions.protectionState("dns"), accessOn, actions.checkOn("tags")).count { it },
                            firstApp = first?.key?.let { labels[it] ?: it }, eveningOn = eveningMode != UnrotEvening.OFF,
                            firstAppWaits = first?.value == SetupPlan.Strength.WAIT)
                    }
                    Step.Unlured -> S3Unlured(name) { if (step == Step.Unlured) next() }
                    Step.Start -> S3Start(usageOn, point, appsLoaded = apps != null, guessMinutes = guessMinutes,
                        onGuess = { guessMinutes = it; guessSet = true }, onCleared = { reactTo(R.string.s3_start_got) })
                    Step.Year -> S3Year(name.trim(), dailyMs, estimate, light = noSums)
                    Step.Cost -> S3Cost(costAt.coerceAtMost(costLast), costAdult, goals, whens, feel, feelOwn, quietTouched) { if (costAt < costLast) costAt++ }
                    Step.Tricks -> S3Tricks(trickAt) { trickAt = it }
                    Step.Hard -> S3Hard()
                    Step.Answers -> S3Answers(goals, whens, tried, sleepSet, bed, quietWindow(if (chosen.isEmpty()) "none" else quiet))
                    Step.Glass -> S3Glass()
                    Step.Wave -> S3Wave()
                    Step.Lives -> S3Lives()
                    Step.Expect -> S3Expect()
                    Step.Solve -> S3Solve()
                    Step.Apps -> AppsStep(apps, chosen, adult, actions, refresh,
                        onToggle = { pkg ->
                            chosenText = (if (pkg in chosen) chosen - pkg else chosen + pkg).joinToString(",")
                        },
                        onAdult = { adult = it }, name = name.trim(), untouched = chosenText == null,
                        onSeed = { chosenText = it.joinToString(",") })
                    Step.Firm -> S3Firm(chosen.toList(), firmAt, labels, strengths,
                        suggested = { goalStrength(it) ?: SetupPlan.suggested(it) }, usage = point?.apps?.toMap().orEmpty(), onStrength = ::setStrength,
                        onGo = { firmAt = it }, onSet = { reactTo(R.string.s3_firm_set) })
                    Step.Try -> TryStep(chosen.toList(), labels, strengths) { preview = it }
                    Step.Quiet -> QuietStep(quiet, hint = if (sleepSet && quiet == "${((bed - 30) % 1440 + 1440) % 1440},$wake") stringResource(R.string.s3_quiet_from_bed, s3Clock(bed))
                        else quietHint(goals, whenKey, point).takeIf { !quietTouched }) { quiet = it; quietTouched = true }
                    Step.Note -> S3Note(note, { note = it }, quietStart = quietWindow(if (chosen.isEmpty()) "none" else quiet).first, appPkg = topApp, appLabel = topApp?.let { labels[it] ?: it },
                        ideas = s3NoteIdeas(name, S3Instead.map { it.first }.firstOrNull { it in instead }, s3OwnList(insteadOwn).firstOrNull()?.lowercase(appLocale()) ?: "", S3Feel.map { it.first }.firstOrNull { it in feel && it != "fine" }, feelOwn))
                    Step.Plan -> {
                        // Only answers that were really given, each with the rule it set.
                        val said = buildList<Triple<Int?, String, String>> {
                            if (quietTouched && plan().quietHours()) add(Triple(R.drawable.unlure_obj_moon, stringResource(R.string.s3_plan_a_sleep, s3Clock(bed)), stringResource(R.string.s3_plan_quiet, s3Clock(plan().quietStart), s3Clock(plan().quietEnd))))
                            if ("adult" in goals) add(Triple(null, stringResource(R.string.s3_plan_a_goal_adult), stringResource(R.string.s3_goal_adult_ch)))
                            if (tried.isNotEmpty() && chosen.isNotEmpty()) add(Triple(R.drawable.unlure_obj_pause, stringResource(if (tried == "first") R.string.s3_plan_a_first else R.string.s3_plan_a_tried),
                                stringResource(when (tried) { "first" -> R.string.s3_tried_first_ch; "few" -> R.string.s3_tried_few_ch; else -> R.string.s3_tried_many_ch })))
                            val words = S3Feel.map { it.first }.filter { it in feel && it != "fine" }.map { stringResource(UnrotAnswers.feelWord(it)) } + listOfNotNull(feelOwn.takeIf { it.isNotBlank() })
                            if (words.isNotEmpty()) add(Triple(R.drawable.unlure_obj_notebook, stringResource(R.string.s3_plan_a_feel, words.take(2).joinToString(stringResource(R.string.answers_and))), stringResource(R.string.s3_plan_a_feel_to)))
                        }
                        val insteadWords = (S3Instead.map { it.first }.filter { it in instead }.map { stringResource(UnrotAnswers.insteadTitle(it)) } + listOfNotNull(insteadOwn.takeIf { it.isNotBlank() })).take(2).joinToString(" · ")
                        S3Plan(name, plan(), labels, switchesOn = activeSetupLayers(actions.protectionState("dns"), accessOn, actions.checkOn("tags")).count { it },
                            instead = insteadWords, note = note.trim(), steps = buildList {
                                // Only what the app really does or readies: the bundled list, the site filter, the
                                // answers' rules, the apps' rules (written at "Make it live"), the note, the first seed.
                                add(stringResource(R.string.s3_plan_step_list, java.text.NumberFormat.getIntegerInstance(appLocale()).format(app.hisn.android.BuildConfig.DOMAIN_SEED_COUNT)))
                                add(stringResource(R.string.s3_plan_step_filter))
                                if (said.isNotEmpty()) add(pluralStringResource(R.plurals.s3_plan_step_answers, said.size, said.size))
                                if (chosen.isNotEmpty()) add(if (plan().quietHours()) stringResource(R.string.s3_plan_step_quiet, s3Clock(plan().quietStart), s3Clock(plan().quietEnd)) else stringResource(R.string.s3_plan_step_apps))
                                if (note.isNotBlank()) add(stringResource(R.string.s3_plan_step_note))
                                add(stringResource(R.string.s3_plan_step_seed))
                            }, live = liveStage, lit = liveLit,
                            asleepBy = if (sleepSet) s3Clock(bed) else null) { where ->
                            when (where) { "switches" -> go(Step.Switches, false); "firm" -> { firmAt = 0; go(Step.Firm, false) }; "quiet" -> go(Step.Quiet, false); "instead" -> go(Step.Instead, false); "note" -> go(Step.Note, false) }
                        }
                    }
                    Step.Switches -> S3Switches(actions, refresh)
                    Step.Doors -> {
                        val tick = doorsTick
                        val privateOn = remember(tick, refresh) { app.hisn.android.PrivateTabsStore.on(context) }
                        val chromeOn = remember(tick, refresh) { app.hisn.android.BrowserOnlyStore.on(context) }
                        val picturesOn = picturesWanted || actions.checkOn("images")
                        when (doorsAt) {
                            0 -> S3Doors(privateOn, chromeOn, picturesOn,
                                onPrivate = { app.hisn.android.PrivateTabsStore.set(context, !privateOn); doorsTick++ },
                                onChrome = { app.hisn.android.BrowserOnlyStore.set(context, !chromeOn); doorsTick++ },
                                onPictures = {
                                    if (picturesOn) { picturesWanted = false; if (actions.checkOn("images")) actions.setCheck("images", false) }
                                    else picturesWanted = true
                                })
                            1 -> S3SecondSpace()
                            else -> S3DoorsClosed(privateOn, chromeOn,
                                SetupDoors.picturesSupported && actions.checkOn("images"), spaceBlocked, accessOn)
                        }
                    }
                    Step.Notify -> S3Notify()
                    Step.Test -> TestStep(testApp ?: "", labels[testApp] ?: "", started = trialId != null) {
                        app.hisn.android.ShieldMoments.finish(trialId)
                        trialId = null
                        val launched = runCatching {
                            val pkg = testApp ?: return@runCatching false
                            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                                ?: return@runCatching false
                            trialId = app.hisn.android.ShieldMoments.begin(pkg)
                            context.startActivity(intent)
                            true
                        }.getOrDefault(false)
                        if (!launched) {
                            app.hisn.android.ShieldMoments.finish(trialId)
                            trialId = null
                        }
                        if (!launched) android.widget.Toast.makeText(context, R.string.s3_test_missing, android.widget.Toast.LENGTH_LONG).show()
                    }
                    Step.Hold -> {
                        // Up to three promises, built from the person's own answers.
                        val pledge = buildList {
                            if ("adult" in goals) add(stringResource(R.string.obg_pledge_adult))
                            add(topApp?.let { stringResource(R.string.s3_pledge_app, labels[it] ?: it) } ?: stringResource(R.string.obg_pledge_pause))
                            if (sleepSet || "night" in whens) add(stringResource(R.string.s3_pledge_sleep, s3Clock(bed)))
                            val doing = S3Instead.map { it.first }.firstOrNull { it in instead }?.let { stringResource(UnrotAnswers.insteadAction(it)) }
                                ?: s3OwnList(insteadOwn).firstOrNull()?.lowercase(appLocale())
                            if (size < 3 && doing != null) add(stringResource(R.string.s3_pledge_instead, doing))
                            if (size < 3) add(stringResource(R.string.obg_pledge_kind))
                        }.take(3)
                        S3Pledge(name, pledge, planted, onPlanted = { planted = true }, onSigned = { if (step == Step.Hold) go(Step.Done) })
                    }
                    Step.Done -> {
                        // A bedtime after midnight sets when the day ends, rounded up to the hour, as far as the
                        // tree rule allows (midnight to 4 am). An earlier bedtime leaves the day ending at midnight.
                        val fromBed = if (sleepSet && bed <= app.hisn.core.TreeRuns.MAX_DAY_END_HOUR * 60) ((bed + 59) / 60).coerceAtMost(app.hisn.core.TreeRuns.MAX_DAY_END_HOUR) else null
                        androidx.compose.runtime.LaunchedEffect(Unit) { if (fromBed != null && !dayEndTouched) dayEnd = fromBed }
                        PlantFirstTreeStep(seedKind, dayEnd, eveningMode, accessOn = accessOn, worked = worked,
                            needsAccess = !accessOn && plan().apps.isNotEmpty(), notSaved = planTried && !saved,
                            onKind = { seedKind = it }, onDayEnd = { dayEnd = it; dayEndTouched = true }, onEvening = { eveningMode = it })
                    }
                }
            }
            // One short line when an answer is picked, near the bottom of the page.
            val line = react
            if (line != null && shown == step) S3ReactPill(stringResource(line.first), line.second, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
            }
        }
        secondary?.let { (label, action) ->
            TextButton(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(label) }
        }
        if (step == Step.Plant && !seedPlanted) Text(stringResource(R.string.s3_plant_fine), style = MaterialTheme.typography.bodySmall, color = S3Ink3,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
        if (step == Step.Hello) S3TrustLine(Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        if (primary != null) {
            PillButton(
                text = primary,
                onClick = ::next,
                enabled = primaryOn && beatDone,
                onGreen = finish
            )
        } else {
            Spacer(Modifier.height(16.dp))
        }
        if (step == Step.Hello) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
                .heightIn(min = 60.dp).s3Lit(22.dp)
                .clickable(role = Role.Button) {
                    if (lockNavigation()) {
                        guidedQuiet = quiet; quick = true; quiet = "none"; rememberPath(context, "quick"); go(Step.Switches)
                    }
                }.padding(horizontal = 16.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.unlure_obj_shield), null, Modifier.size(34.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.s3_short_setup), color = S3Ink, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.s3_quick_hint), color = S3Ink2, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = S3Gold)
            }
        }
    }
    }
}

/**
 * The top bar: back, one thin segment per chapter (done ones full, the current one filling, the
 * rest empty), the chapter's name under it, and "Why are we asking?".
 */
@Composable
private fun SetupBar(chapter: Int, fill: Float, onBack: () -> Unit, onWhy: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val gold = glassGold()
    val name = stringResource(Chapters[chapter])
    val spoken = stringResource(R.string.obg_chapter_progress, chapter + 1, Chapters.size, name)
    val shown by androidx.compose.animation.core.animateFloatAsState(fill, tween(320), label = "chapter fill")
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.unrot_setup_back))
        }
        Column(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Chapters.indices.forEach { i ->
                    val part = when {
                        i < chapter -> 1f
                        i == chapter -> shown.coerceIn(0f, 1f)
                        else -> 0f
                    }
                    Box(Modifier.weight(1f).height(4.dp).background(colors.onSurface.copy(alpha = 0.12f), RoundedCornerShape(2.dp))) {
                        if (part > 0f) {
                            Box(Modifier.fillMaxWidth(part).height(4.dp).background(gold, RoundedCornerShape(2.dp)))
                        }
                    }
                }
            }
            Text(
                name.uppercase(appLocale()),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(1.4f, androidx.compose.ui.unit.TextUnitType.Sp)),
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
        }
        // The jar beside the chapters: a seed at the start, a sprout from the halfway chapter, with a small
        // pop when it changes. No tree yet: the tree grows on clean days after the setup (TreeRuns).
        val stage = if (chapter < Chapters.size / 2) R.drawable.unrot_glass_seed else R.drawable.unrot_glass_sprout
        val pop = remember { androidx.compose.animation.core.Animatable(1f) }
        androidx.compose.runtime.LaunchedEffect(stage) {
            pop.snapTo(0.6f)
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 260f))
        }
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(stage), contentDescription = null,
            modifier = Modifier.padding(start = 10.dp).size(34.dp)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clip(CircleShape)
        )
        // "Why are we asking?": CleanPath's quiz help button, used for every step.
        IconButton(onClick = onWhy) {
            Box(Modifier.size(26.dp).background(colors.onSurface, CircleShape), contentAlignment = Alignment.Center) {
                Text("?", color = colors.surface, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The main button: a pill with an arrow circle, so "forward" always looks the same. */
@Composable
internal fun PillButton(text: String, onClick: () -> Unit, enabled: Boolean, onGreen: Boolean) {
    // Unlure: the gold pill with the slow sheen and a centred label (UnrotSetupPremium.kt).
    if (unrotEdition && !onGreen) {
        SetupCta(text, onClick, Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp), enabled = enabled)
        return
    }
    val haptics = rememberHisnHaptics()
    Button(
        onClick = { haptics.tap(); onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(30.dp),
        colors = if (onGreen) ButtonDefaults.buttonColors(containerColor = UnrotFinishPaper, contentColor = UnrotFinishGreen)
            else ButtonDefaults.buttonColors(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 22.dp, end = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)
            .heightIn(min = 58.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        val arrowBg = if (onGreen) UnrotFinishGreen else MaterialTheme.colorScheme.onPrimary
        val arrowFg = if (onGreen) UnrotFinishPaper else MaterialTheme.colorScheme.primary
        Box(Modifier.size(42.dp).background(arrowBg, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = arrowFg)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun WhySheet(step: String, onDismiss: () -> Unit) {
    val body = when (step) {
        "Demo0", "Demo1", "Demo2", "Demo3" -> R.string.why_demo
        "Name", "Age" -> R.string.why_name
        "Goals" -> R.string.why_goals
        "When" -> R.string.why_when
        "Feel" -> R.string.why_feel
        "Start", "Year" -> R.string.why_start
        "Cost", "Tricks", "Hard", "Glass", "Helps", "Wave", "Lives", "Expect", "Solve", "Day" -> R.string.why_why
        "Instead" -> R.string.why_instead
        "Apps", "Firm", "Try" -> R.string.why_apps
        "Quiet" -> R.string.why_quiet
        "Note" -> R.string.why_note
        "Switches", "Plan" -> R.string.why_switches
        "Notify" -> R.string.s3_why_notify
        "Test" -> R.string.why_test
        else -> R.string.why_hold
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.why_title), style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() })
            Text(stringResource(body), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.setup_answers_private), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.explain_got_it)) }
        }
    }
}

/** One light for each part of the story (warm, ember, moss, green-gold, gold), the same on every page of that part. */
private fun stepGlow(step: Step): Color = if (step in Opening || step == Step.FirstDay || step == Step.Unlured) SetupButter else SetupParts.lamps[chapterOf(step)]

@Composable
private fun quietHint(goals: Set<String>, whenKey: String, point: StartingPoint?): String? {
    val hour = point?.hardestHour?.takeIf { it >= 0 }
    // The night window only "comes from" the hardest hour when that hour is itself at night.
    val nightHour = hour?.takeIf { it >= 20 || it <= 3 }
    return when {
        whenKey == "night" && nightHour != null -> stringResource(R.string.quiet_hint_night_hour, setupHour(nightHour))
        whenKey == "night" || "sleep" in goals -> stringResource(R.string.quiet_hint_night)
        whenKey == "morning" || "mornings" in goals -> stringResource(R.string.quiet_hint_morning)
        hour != null -> stringResource(R.string.quiet_hint_hour, setupHour(hour))
        else -> null
    }
}

/** A launchable app with today's use, and whether setup suggests it. */
private data class SetupApp(val packageName: String, val label: String, val usedMs: Long, val known: Boolean, val suggested: Boolean)

/**
 * Feed apps first, then the rest by today's minutes. Known apps (short-video feeds and the common
 * social apps) are suggested only when they have a feed: a messaging-heavy app is the person's
 * call, never a preset.
 */
private fun loadSetupApps(context: android.content.Context): List<SetupApp> {
    val usage = if (Usage.hasAccess(context)) Usage.usedTodayAll(context) else emptyMap()
    val social = SocialApps.common().map { it.packageName }.toSet()
    // Android's own Settings is never something to block or slow down.
    val settings = setOf("com.android.settings")
    return installedApps(context).filter { it.packageName !in settings }.map { app ->
        val feed = SetupPlan.hasFeed(app.packageName)
        SetupApp(app.packageName, app.label, usage[app.packageName] ?: 0L,
            known = feed || app.packageName in social, suggested = feed)
    }.sortedWith(
        compareByDescending<SetupApp> { it.known }
            .thenByDescending { it.usedMs }
            .thenBy { it.label.lowercase() }
    )
}

@Composable
private fun AppsStep(
    apps: List<SetupApp>?,
    chosen: Set<String>,
    adult: Boolean,
    actions: UnrotSetupActions,
    refresh: Int,
    onToggle: (String) -> Unit,
    onAdult: (Boolean) -> Unit,
    name: String = "",
    untouched: Boolean = false,
    onSeed: (Set<String>) -> Unit = {}
) {
    val context = LocalContext.current
    val usageOn = remember(refresh) { Usage.hasAccess(context) }
    var all by rememberSaveable { mutableStateOf(false) }
    val em = stringResource(R.string.s3_apps_em)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        S3Title(if (name.isBlank()) stringResource(R.string.unrot_setup_apps_title) else stringResource(R.string.s3_apps_title_named, name), em, Modifier.padding(top = 8.dp))
    }
    if (!usageOn) {
        Row { S3Chip(stringResource(R.string.unrot_setup_show_minutes), false, R.drawable.unlure_obj_hourglass, outline = true) { actions.request("usage") } }
    }
    if (apps == null) return
    val shown = if (all) apps else apps.filter { it.known || it.usedMs > 0 || it.packageName in chosen }.take(10)
    // With usage access: each listed app's real last seven days (time a day, opens, the week's bars).
    val listed = apps.filter { it.known || it.usedMs > 0 }.map { it.packageName }.toSet()
    val weeks by produceState<Map<String, S3AppWeek>>(emptyMap(), usageOn, listed) {
        value = if (usageOn) withContext(Dispatchers.IO) { runCatching { S3AppUse.read(context, listed) }.getOrDefault(emptyMap()) } else emptyMap()
    }
    // Apps over 30 minutes a day are picked for the person once, while they have not touched the list.
    androidx.compose.runtime.LaunchedEffect(weeks) {
        if (untouched && weeks.isNotEmpty()) {
            // Only apps setup already suggests (feeds): a messaging-heavy app is the person's call, never a preset.
            val heavy = shown.filter { it.suggested }.map { it.packageName }.filter { (weeks[it]?.dailyMs ?: 0L) >= 30 * 60_000L }.toSet()
            if (heavy.isNotEmpty()) onSeed(chosen + heavy)
        }
    }
    val mostUsed = weeks.entries.filter { it.value.dailyMs >= 60_000L }.maxByOrNull { it.value.dailyMs }?.key
    Column(Modifier.fillMaxWidth().s3Lit(20.dp)) {
        shown.forEachIndexed { index, app ->
            if (index > 0) InsetDivider(start = 64.dp)
            S3AppRow(app.packageName, app.label, app.packageName in chosen, weeks[app.packageName], most = usageOn && app.packageName == mostUsed) { onToggle(app.packageName) }
        }
    }
    val together = chosen.sumOf { weeks[it]?.dailyMs ?: 0L }
    if (usageOn && together >= 60_000L) {
        Text(androidx.compose.ui.text.buildAnnotatedString {
            append(stringResource(R.string.s3_apps_together)); append(" ")
            pushStyle(androidx.compose.ui.text.SpanStyle(color = S3Gold2)); append(stringResource(R.string.s3_apps_together_v, s3Hm(together))); pop()
        }, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 16.sp), color = S3Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    if (!all && apps.size > shown.size) {
        TextButton(onClick = { all = true }) {
            Text(pluralStringResource(R.plurals.unrot_setup_all_apps, apps.size, apps.size))
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .s3Lit(20.dp, adult)
            .toggleable(value = adult, role = Role.Switch, onValueChange = onAdult)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        S3AdultEye(48.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.unrot_setup_adult_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.unrot_setup_adult_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        S3Toggle(adult)
    }
}

@Composable
private fun TryStep(
    apps: List<String>,
    labels: Map<String, String>,
    strengths: Map<String, SetupPlan.Strength>,
    onPreview: (String) -> Unit
) {
    // Apps set to wait first: that is the screen they will really meet.
    val ordered = apps.sortedBy { if (strengths[it] == SetupPlan.Strength.WAIT) 0 else 1 }
    S3TryPhone(ordered, labels, onFullScreen = onPreview)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuietStep(selected: String, hint: String? = null, onSelect: (String) -> Unit) {
    S3Title(stringResource(R.string.unrot_setup_quiet_title), stringResource(R.string.s3_quiet_em), Modifier.padding(top = 8.dp), size = 36.sp)
    val (start, end) = quietWindow(selected)
    val off = start < 0
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // As wide as the page allows (prototype: the dial fills most of the width).
        val dial = minOf(maxWidth * .9f, 340.dp)
        Box(Modifier.alpha(if (off) 0.35f else 1f)) {
            QuietDial(
                start = if (off) 22 * 60 else start,
                end = if (off) 7 * 60 else end,
                onChange = { s, e -> onSelect("$s,$e") },
                size = dial,
                rich = true
            )
        }
    }
    if (hint != null && !off) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(hint, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp), color = S3Gold2, textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(S3Gold.copy(alpha = .14f)).padding(horizontal = 16.dp, vertical = 8.dp))
        }
    }
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuietPresets.forEach { (label, s, e) -> S3Chip(stringResource(label), start == s && end == e) { onSelect("$s,$e") } }
        S3Chip(stringResource(R.string.unrot_setup_quiet_none), off, outline = !off) { onSelect("none") }
    }
    Text(stringResource(if (off) R.string.unrot_setup_quiet_none_detail else R.string.s3_quiet_calls), style = MaterialTheme.typography.bodySmall, color = S3Ink2,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

/**
 * The end of setup v2: plant the first tree. Three free seeds (oak first), when the person's day ends
 * and the evening question, saved with the tree rule's own stores when "Plant it" is pressed
 * ([UnrotSeeds], [UnrotTrees.setDayEndHour], [UnrotEvening]). Honest when protection is not on yet.
 */
@Composable
private fun ColumnScope.PlantFirstTreeStep(
    kind: String,
    dayEnd: Int,
    evening: Int,
    accessOn: Boolean,
    worked: Boolean,
    needsAccess: Boolean,
    notSaved: Boolean,
    onKind: (String) -> Unit,
    onDayEnd: (Int) -> Unit,
    onEvening: (Int) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val gold = glassGold()
    if (worked) {
        Text(stringResource(R.string.unrot_setup_done_worked), style = MaterialTheme.typography.labelLarge, color = gold,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
    SetupStage(Modifier.align(Alignment.CenterHorizontally).size(210.dp)) {
        androidx.compose.animation.Crossfade(kind, label = "first tree") { k ->
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(treeKindArt(k)), contentDescription = null, modifier = Modifier.size(176.dp).popIn())
        }
    }
    Text(
        stringResource(R.string.ob2_plant_title),
        style = MaterialTheme.typography.headlineLarge.storySerif(),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = if (worked) 0.dp else 10.dp).semantics { heading() }
    )
    Text(stringResource(R.string.ob2_plant_body), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    val free = app.hisn.core.TreeRuns.seedKinds().filter { app.hisn.core.TreeRuns.seedMinutes(it) == 0L }
    Row(Modifier.fillMaxWidth().selectableGroup().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        free.forEach { k -> SeedCard(k, k == kind, Modifier.weight(1f)) { onKind(k) } }
    }
    Text(stringResource(R.string.ob2_plant_more), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    val shape = MaterialTheme.shapes.large
    // Day end and the evening question fold under one row, already set (onboarding detail pass, 12 Dec):
    // the tree kind comes first and alone; both settings still open here, in place.
    var settingsOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val eqWords = listOf(
        UnrotEvening.DAILY to stringResource(R.string.tr_eq_daily),
        UnrotEvening.WEEKLY to stringResource(R.string.tr_eq_weekly),
        UnrotEvening.OFF to stringResource(R.string.tr_eq_off)
    )
    if (!settingsOpen) Row(
        Modifier.fillMaxWidth().unrotFrame(shape).background(LocalHisnStatusColors.current.card, shape).clip(shape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { settingsOpen = true }.heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(R.drawable.unrot_3d_moon), null, Modifier.size(32.dp))
        Text(stringResource(R.string.tr_day_end_setting) + " " + treeHourWords(context, dayEnd) + " · " + eqWords.first { it.first == evening }.second,
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 2)
        Box(Modifier.graphicsLayer { rotationZ = 90f }) { Chevron() }
    }
    if (settingsOpen) Column(Modifier.fillMaxWidth().unrotFrame(shape).background(LocalHisnStatusColors.current.card, shape)) {
        PickRow(
            art = R.drawable.unrot_3d_moon,
            title = stringResource(R.string.tr_day_end_setting),
            body = null,
            value = treeHourWords(context, dayEnd),
            options = (0..app.hisn.core.TreeRuns.MAX_DAY_END_HOUR).map { it to treeHourWords(context, it) },
            selected = dayEnd,
            onPick = onDayEnd
        )
        InsetDivider(start = 74.dp)
        val eq = listOf(
            UnrotEvening.DAILY to stringResource(R.string.tr_eq_daily),
            UnrotEvening.WEEKLY to stringResource(R.string.tr_eq_weekly),
            UnrotEvening.OFF to stringResource(R.string.tr_eq_off)
        )
        PickRow(
            art = R.drawable.unrot_3d_bell,
            title = stringResource(R.string.tr_eq_setting),
            body = null,
            value = eq.first { it.first == evening }.second,
            options = eq,
            selected = evening,
            onPick = onEvening
        )
    }
    if (notSaved) {
        Text(stringResource(R.string.unrot_setup_not_saved), style = MaterialTheme.typography.bodySmall, color = colors.error,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    // Honest ending: without app protection the chosen apps are not covered yet, so say so.
    if (!accessOn && needsAccess) {
        Text(stringResource(R.string.unrot_setup_done_needs_access), style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/** One free seed: its tree painting and name; the chosen one has a gold edge. */
@Composable
private fun SeedCard(kind: String, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val shape = MaterialTheme.shapes.large
    Column(
        modifier
            .unrotFrame(shape, hero = selected)
            .background(if (selected) chosenFill() else LocalHisnStatusColors.current.card, shape)
            .then(if (selected) Modifier.border(2.dp, SetupButter, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton) { haptics.tick(); onPick() }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(treeKindArt(kind)), contentDescription = null,
            modifier = Modifier.size(78.dp)
        )
        Text(stringResource(treeKindName(kind)), style = MaterialTheme.typography.titleSmall,
            color = if (selected) glassGold() else MaterialTheme.colorScheme.onSurface)
    }
}

/** A setting row with a painted object and a value that opens a short list of choices. */
@Composable
private fun PickRow(art: Int, title: String, body: String?, value: String, options: List<Pair<Int, String>>, selected: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val haptics = rememberHisnHaptics()
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { open = true }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StoneWell(art, 56.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            Text(value, style = MaterialTheme.typography.labelLarge, color = glassGold(), textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 110.dp))
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (key, label) ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(label, fontWeight = if (key == selected) androidx.compose.ui.text.font.FontWeight.Bold else null) },
                        onClick = { haptics.tick(); onPick(key); open = false }
                    )
                }
            }
        }
    }
}

// Premium finish: Night gold's near-black (the name stays for its call sites).
internal val UnrotFinishGreen = androidx.compose.ui.graphics.Color(0xFF17150F)
internal val UnrotFinishPaper = androidx.compose.ui.graphics.Color(0xFFF7F2E8)

/** Step 8: leave, meet the closed feed for real, come back. Proof beats promises. */
@Composable
private fun ColumnScope.TestStep(pkg: String, label: String, started: Boolean, onOpen: () -> Unit) {
    Spacer(Modifier.height(32.dp))
    Box(Modifier.align(Alignment.CenterHorizontally)) { AppIcon(pkg, size = 88.dp) }
    Text(
        stringResource(R.string.unrot_setup_test_title, label),
        style = MaterialTheme.typography.displaySmall.storySerif(),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { heading() }
    )
    Text(
        stringResource(if (started) R.string.unrot_setup_test_waiting else R.string.unrot_setup_test_body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = onOpen,
        colors = ButtonDefaults.buttonColors(
            containerColor = androidx.compose.ui.graphics.Color(0xFFE7C684),
            contentColor = UnrotInk
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    ) { Text(stringResource(R.string.unrot_setup_test_open, label), style = MaterialTheme.typography.titleMedium) }
}

// The Glasshouse pages: painted glass art, the four tricks, what helps, and the pledge.
