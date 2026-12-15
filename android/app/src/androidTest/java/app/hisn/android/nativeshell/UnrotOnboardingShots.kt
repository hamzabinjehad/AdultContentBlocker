package app.hisn.android.nativeshell

import android.graphics.Bitmap
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hisn.core.SetupPlan
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the whole setup and saves a screenshot of every step, for design review. Runs only with
 * `-e shots 1`; normal test runs skip it. Pull with
 * `adb pull /sdcard/Android/data/<test app>/files/shots`.
 */
@RunWith(AndroidJUnit4::class)
class UnrotOnboardingShots {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val actions = object : UnrotSetupActions {
        override fun granted(key: String) = false
        override fun protectionState(key: String) = OnboardingProtectionState.ON
        override fun request(key: String) {}
        override fun guardOn() = true
        override fun savePersonal(name: String, preset: String, reason: String) {}
        override fun completeSetup() {}
        override fun applyPlan(plan: SetupPlan, note: String) = true
    }

    private var n = 0
    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(400)
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(rule.activity.getExternalFilesDir(null), "shots").apply { mkdirs() }
        File(dir, String.format("%02d-%s.png", ++n, name)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tap(text: String) {
        val node = rule.onNode(hasText(text) and hasClickAction())
        runCatching { node.performScrollTo() }
        // a semantics click does not depend on touch injection, which the emulator drops under load
        node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.waitForIdle()
    }

    /** A chapter moment: shoot it if it is still up, then tap it away (it also goes on by itself). */
    private fun moment(name: String, title: String) {
        rule.waitForIdle()
        val node = rule.onAllNodes(hasText(title) and hasClickAction())
        if (node.fetchSemanticsNodes().isNotEmpty()) {
            shot(name)
            runCatching { node[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) }
            rule.waitForIdle()
        }
    }

    /**
     * Opens the named pages directly and shoots each one: `-e shots 1 -e pages "Hello,Plant@Plant today’s seed"`.
     * Text after an @ is tapped (by its visible words) and a second shot is taken. `-e wait` is the
     * time in ms given to each page's entrance before the shot.
     */
    @Test fun pages() {
        val spec = InstrumentationRegistry.getArguments().getString("pages") ?: ""
        assumeTrue(spec.isNotEmpty())
        val wait = InstrumentationRegistry.getArguments().getString("wait")?.toLongOrNull() ?: 2500L
        val at = androidx.compose.runtime.mutableStateOf("")
        rule.setContent {
            HisnTheme(darkTheme = true) {
                androidx.compose.runtime.key(at.value) {
                    if (at.value.isNotEmpty()) UnrotOnboarding(actions = actions, refresh = 0, initialReason = "", startAt = at.value)
                }
            }
        }
        // Pages with demos that never rest would keep the test waiting for ever: the clock is driven by hand.
        rule.mainClock.autoAdvance = false
        spec.split(",").forEach { entry ->
            val parts = entry.split("@")
            at.value = parts[0]
            Thread.sleep(500); rule.mainClock.advanceTimeBy(600); Thread.sleep(500); rule.mainClock.advanceTimeBy(wait); Thread.sleep(400)
            shotNamed(parts[0])
            parts.drop(1).forEachIndexed { i, text ->
                runCatching {
                    rule.onAllNodes(hasText(text, substring = true) and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                }.recoverCatching {
                    rule.onAllNodes(androidx.compose.ui.test.hasContentDescription(text, substring = true) and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                }
                rule.mainClock.advanceTimeBy(wait); Thread.sleep(400)
                shotNamed(parts[0] + "-" + (i + 2))
            }
        }
    }

    /** The sleep page's time dial (Android's own picker), opened from "Change": `-e shots 1 -e dial 1`. */
    @Test fun sleepDial() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("dial") == "1")
        rule.setContent { HisnTheme(darkTheme = true) { UnrotOnboarding(actions = actions, refresh = 0, initialReason = "", startAt = "Sleep") } }
        rule.waitForIdle(); Thread.sleep(1500)
        rule.onAllNodes(hasText("Change", substring = true) and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.waitForIdle(); Thread.sleep(1500)
        shotNamed("SleepDial")
    }

    /** Paywall design F with sample plans, then its "Can't pay right now?" sheet: `-e shots 1 -e paywall 1`. */
    @Test fun paywallF() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("paywall") == "1")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        PlusTest.force(context, "F,yw,demo")
        rule.setContent { HisnTheme(darkTheme = true) { UnrotPaywall(DemoPlusStore(), minutesADay = 112, onFree = {}, onDone = {}, hard = true) } }
        rule.waitForIdle(); Thread.sleep(3500)
        shotNamed("PaywallF")
        rule.onAllNodes(hasText("pay right now", substring = true) and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.waitForIdle(); Thread.sleep(1500)
        shotNamed("PaywallF-cantpay")
        PlusTest.force(context, null)
    }

    private fun shotNamed(name: String) {
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(rule.activity.getExternalFilesDir(null), "pages").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * Walks the setup as it is today, without a script: on each new screen it saves a shot, then
     * presses the lowest enabled button (the main one). When a screen does not move on, it picks
     * an option first or types a name. Runs only with `-e shots 1 -e walk 1`.
     */
    @Test fun walkEveryScreen() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("walk") == "1")
        rule.setContent {
            HisnTheme(darkTheme = InstrumentationRegistry.getArguments().getString("dark") == "1") {
                UnrotOnboarding(actions = actions, refresh = 0, initialReason = "")
            }
        }
        val click = androidx.compose.ui.semantics.SemanticsActions.OnClick
        val textKey = androidx.compose.ui.semantics.SemanticsProperties.Text
        fun texts(): String = runCatching {
            rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(textKey), useUnmergedTree = true)
                .fetchSemanticsNodes().flatMap { n -> n.config[textKey].map { it.text } }.joinToString("|")
        }.getOrDefault("")
        val skip = setOf("?", "Back")
        var last = ""; var tries = 0
        for (step in 0 until 90) {
            rule.waitForIdle(); Thread.sleep(700)
            val sig = texts()
            if (sig != last) { shot("step"); last = sig; tries = 0 } else tries++
            if (tries > 9) break
            // a name or reason field still empty: type into it
            val fields = rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes()
            if (fields.isNotEmpty() && tries == 1) {
                runCatching { rule.onAllNodes(hasSetTextAction())[0].performTextInput("Sam") }
                continue
            }
            val nodes = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { n ->
                val label = n.config.getOrElseNullable(textKey) { null }?.joinToString { it.text } ?: ""
                !n.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled) && label !in skip &&
                    n.boundsInRoot.top > 320f // the header row: back, progress, help
            }
            if (nodes.isEmpty()) break
            val byBottom = nodes.sortedByDescending { it.boundsInRoot.bottom }
            // first try the main button; if the screen stays, pick options from the top down
            // a screen that stays: pick an option, then try the main button again
            val pick = if (tries % 2 == 0) byBottom.first() else nodes.sortedBy { it.boundsInRoot.top }.getOrElse(tries / 2) { byBottom.first() }
            runCatching {
                rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().indexOfFirst { it.id == pick.id }.takeIf { it >= 0 }?.let {
                    rule.onAllNodes(hasClickAction())[it].performSemanticsAction(click)
                }
            }
            rule.mainClock.advanceTimeBy(1_500)
        }
        shot("end")
    }

    /** The adult-page demo at three moments of its film. Runs only with `-e shots 1 -e demo 1`. */
    @Test fun adultDemo() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("demo") == "1")
        rule.setContent {
            // Reduced motion rests the film on the moment that matters, so the shot is not a blank frame.
            androidx.compose.runtime.CompositionLocalProvider(LocalReduceMotion provides true) {
                HisnTheme(darkTheme = true) { UnrotOnboarding(actions = actions, refresh = 0, initialReason = "x") }
            }
        }
        tap("Take the guided setup")
        shot("adult-demo")
    }
}
