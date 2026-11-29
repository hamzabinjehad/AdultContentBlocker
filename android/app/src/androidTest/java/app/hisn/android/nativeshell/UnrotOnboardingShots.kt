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

    @Test fun everyStep() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("shots") == "1")
        rule.setContent {
            HisnTheme(darkTheme = InstrumentationRegistry.getArguments().getString("dark") == "1") {
                UnrotOnboarding(actions = actions, refresh = 0, initialReason = "")
            }
        }
        shot("plant")
        rule.onNode(androidx.compose.ui.test.SemanticsMatcher("plant the seed") {
            it.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == "Plant the seed"
        }).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(4_000); rule.waitForIdle(); Thread.sleep(1500)
        shot("grown"); tap("Show me how")
        shot("hello")
        if (rule.onAllNodes(hasText("Set it up · 4 min") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) tap("Set it up · 4 min")
        shot("demo0"); tap("That is what I need")
        shot("demo1"); tap("I will walk away")
        shot("demo2"); tap("I will breathe")
        shot("demo3"); tap("Set mine up")
        rule.onNode(hasSetTextAction()).performTextInput("Sam")
        shot("name"); tap("Next")
        shot("age"); tap("25–34")
        tap("Porn and adult content"); tap("Too much phone time")
        shot("goals"); tap("Continue")
        shot("when"); tap("Late at night, in bed")
        tap("Tired"); tap("Behind on things")
        shot("feel"); tap("Next")
        shot("answers"); tap("Start me there")
        shot("start")
        if (rule.onAllNodes(hasText("Use my guess") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) tap("Use my guess")
        else tap("That’s me · Next")
        shot("year"); tap("What does it cost me?")
        shot("cost"); tap("Why is it so hard?")
        shot("tricks"); tap("I see the tricks")
        shot("hard"); tap("What does Unlure do?")
        shot("glass"); tap("That is what I want")
        shot("helps"); tap("Show me the tools")
        shot("wave"); tap("I can ride it")
        shot("lives"); tap("I want that")
        shot("expect"); tap("I am ready for that")
        shot("solve"); tap("Let’s get them back")
        shot("day"); tap("I can do that")
        tap("Read"); tap("See friends")
        shot("instead"); tap("Next")
        shot("switches"); tap("Next")
        shot("apps")
        rule.onAllNodes(hasText("· Next", substring = true) and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); rule.waitForIdle()
        shot("firm"); tap("That feels right")
        shot("try"); tap("That’s fair · Next")
        shot("quiet"); tap("Next")
        rule.onAllNodes(hasText("You’ll be tired tomorrow.") and hasClickAction())[0].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); rule.waitForIdle()
        shot("note"); tap("Save my note")
        shot("plan"); tap("Make it live")
        shot("notify"); tap("Not now")
        shot("test"); tap("I believe you · skip")
        shot("hold"); tap("Skip, I’ll just start")
        shot("done")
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
        // the opening seed: plant it, let the glass settle, then go on
        rule.waitForIdle(); shot("plant")
        rule.onNode(androidx.compose.ui.test.SemanticsMatcher("plant") {
            it.config.getOrElseNullable(click) { null }?.label == "Plant the seed"
        }).performSemanticsAction(click)
        rule.mainClock.advanceTimeBy(4_000); rule.waitForIdle(); Thread.sleep(1500)
        shot("grown"); tap("Show me how")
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
        tap("Set it up · 4 min")
        shot("adult-demo")
    }
}
