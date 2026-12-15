package app.hisn.android.nativeshell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.hisn.core.SetupPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class FakeUnrotSetup(var access: OnboardingProtectionState = OnboardingProtectionState.OFF) : UnrotSetupActions {
    var plan: SetupPlan? = null
    var note: String? = null
    var finished = false
    val requested = mutableListOf<String>()
    var accept = true
    var attempts = 0

    override fun granted(key: String) = false
    override fun protectionState(key: String) =
        if (key == "accessibility") access else OnboardingProtectionState.OFF
    override fun request(key: String) {
        requested += key
    }
    override fun guardOn() = false
    override fun savePersonal(name: String, preset: String, reason: String) {}
    override fun completeSetup() {
        finished = true
    }
    override fun applyPlan(plan: SetupPlan, note: String): Boolean {
        attempts++
        this.plan = plan
        this.note = note
        return accept
    }
}

/** The general edition's setup: every step reachable, the plan saved once, the ending honest. */
@RunWith(AndroidJUnit4::class)
class UnrotOnboardingTest {
    @get:Rule val rule = createComposeRule()

    private fun show(actions: FakeUnrotSetup, reason: String = "", startAt: String = "") {
        rule.setContent {
            HisnTheme(darkTheme = false) {
                UnrotOnboarding(actions = actions, refresh = 0, initialReason = reason, startAt = startAt)
            }
        }
    }

    private val appBox = androidx.compose.ui.test.SemanticsMatcher.expectValue(
        androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Checkbox
    ) and androidx.compose.ui.test.isOn()

    /** Unticks the suggested apps (never the adult switch), so the flow skips the per-app steps. */
    private fun untickApps() {
        rule.waitForIdle()
        while (rule.onAllNodes(appBox).fetchSemanticsNodes().isNotEmpty()) {
            rule.onAllNodes(appBox)[0].let { box -> runCatching { box.performScrollTo() }; box.performClick() }
            rule.waitForIdle()
        }
    }

    private fun tap(text: String, substring: Boolean = false) {
        // Let the page transition's double-tap guard finish before the next deliberate action.
        rule.mainClock.advanceTimeBy(350)
        rule.waitForIdle()
        val node = rule.onNode(hasText(text, substring = substring) and hasClickAction())
        // The top bar and the bottom button sit outside the scrolling step; only scroll inside it.
        runCatching { node.performScrollTo() }
        node.performClick()
        rule.waitForIdle()
    }

    /** The short opening: one welcome, one planting moment, then personal choices. */
    private fun throughTheOpening() {
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Win your life back.", substring = true)).assertExists()
        tap("Start")
        tap("Plant today’s seed")
        rule.mainClock.advanceTimeBy(2_000); rule.waitForIdle()
        rule.onNodeWithText("It’s planted.").assertIsDisplayed()
        tap("Watch it grow")
    }

    private fun clearSaved() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        UnrotAnswers.clear(context)
    }

    @Test fun shortSetupStartsWithProtectionWithoutSavingAnything() {
        val actions = FakeUnrotSetup()
        show(actions)
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Win your life back.", substring = true)).assertExists()
        rule.onNodeWithText("Go straight to protection").assertIsDisplayed()
        tap("Short setup")
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Part 1 of 3: Protection")).assertExists()
        rule.onNodeWithText("First, close the door to adult content.").assertIsDisplayed()
        assertEquals(null, actions.plan)
        assertTrue(!actions.finished)
    }

    @Test fun quickSetupKeepsItsOwnProgressAcrossBackNavigation() {
        val actions = FakeUnrotSetup()
        show(actions)
        tap("Short setup")
        tap("Next")
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Part 2 of 3: Privacy settings")).assertExists()
        rule.mainClock.advanceTimeBy(350)
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        rule.onNode(androidx.compose.ui.test.hasContentDescription(context.getString(app.hisn.android.R.string.unrot_setup_back))).performClick()
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Part 1 of 3: Protection")).assertExists()
        assertEquals(0, actions.attempts)
    }

    @Test fun failedPlanOffersRetryWithoutClaimingSuccess() {
        val actions = FakeUnrotSetup().apply { accept = false }
        show(actions, startAt = "Plan")
        pastThePlanBuild()
        tap("Make it live")
        rule.onNodeWithText("Some settings could not be saved.").assertIsDisplayed()
        rule.onNodeWithText("Plan saved").assertDoesNotExist()
        assertEquals(1, actions.attempts)
        actions.accept = true
        tap("Try saving again")
        rule.onNodeWithText("Some settings could not be saved.").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(5000)
        rule.waitForIdle()
        assertEquals(2, actions.attempts)
    }

    @Test fun quickSetupDoesNotTestAnUnsavedPlan() {
        val actions = FakeUnrotSetup().apply { accept = false }
        show(actions)
        tap("Short setup")
        fromSwitchesToApps()
        untickApps()
        tap("Next")
        rule.onNodeWithText("Some settings could not be saved.").assertIsDisplayed()
        assertEquals(1, actions.attempts)
        assertTrue(!actions.finished)
    }

    @Test fun nameKeyboardDoneMovesToGoals() {
        val actions = FakeUnrotSetup()
        show(actions)
        throughTheOpening()
        passMoment("First, your problem")
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Sam")
        rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performImeAction()
        rule.onNodeWithText("What do you want to stop?").assertIsDisplayed()
    }

    /** The guided route has no chapter cards between parts (11 Dec): none may come up. */
    private fun passMoment(title: String) {
        rule.waitForIdle()
        rule.onAllNodes(hasText(title) and hasClickAction()).assertCountEquals(0)
    }

    /** Setup v120: the opening, then the questions together, what it does, and the adult switches opening part three. */
    private fun throughAboutYou(name: String = "") {
        clearSaved()
        throughTheOpening()
        passMoment("First, your problem")
        rule.onNodeWithText("What should we call you?").assertIsDisplayed()
        if (name.isNotEmpty()) {
            rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput(name)
            tap("Next")
        } else {
            tap("Skip")
        }
        rule.onNodeWithText("What do you want to stop?").assertIsDisplayed()
        tap("Adult content")
        // The answer says at once what it changes.
        rule.onNodeWithText("Adult content closed everywhere").assertIsDisplayed()
        tap("Staying up too late")
        tap("Continue · 2 picked")
        // "Tried before" is no longer required to choose a plan.
        rule.onNodeWithText("When is it hardest to stop?").assertIsDisplayed()
        tap("Late at night, in bed")
        tap("Continue · 1 picked")
        rule.onNodeWithText("Asleep by".uppercase()).assertIsDisplayed()
        tap("That’s my night")
        rule.onNodeWithText("What would you rather do?").assertIsDisplayed()
        tap("Read")
        tap("Next")
        rule.onNodeWithText("Your starting point").assertIsDisplayed()
        // The guess works without usage access; real numbers remain an explicit optional request.
        tap("That’s my day")
        // The year page lets the personal number land before its action unlocks.
        rule.mainClock.advanceTimeBy(2_000)
        // The personal projection leads straight into the identity moment; repeated lessons stay retired.
        tap("What does it do to me?")
        tap("Close the door")
        passMoment("We can stop it")
        // Part three opens with the adult switches.
        rule.onNodeWithText("First, close the door to adult content.").assertIsDisplayed()
    }

    /** Keep the real protection Doors, then move directly to app selection. */
    private fun fromSwitchesToApps() {
        tap("Next")
        tap("Review choices")
        if (rule.onAllNodes(hasText("Block Secure Folder") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) {
            tap("Not now")
        }
        // The fake action never accepts image consent. A selection alone cannot enable it.
        rule.onNodeWithText("Image checks enabled").assertDoesNotExist()
        tap("Next")
        passMoment("Now, build your plan")
        rule.onNodeWithText("Which apps take more than they give?").assertIsDisplayed()
    }

    /** The plan first shows the answers turning into rules; it goes on by itself. */
    private fun pastThePlanBuild() {
        rule.mainClock.advanceTimeBy(8_000); rule.waitForIdle()
        rule.onNodeWithText("Make it live").assertIsDisplayed()
    }

    /** "Make it live" turns the rows on one by one, then goes on to the promise by itself. */
    private fun makeItLive() {
        tap("Make it live")
        rule.mainClock.advanceTimeBy(5_000); rule.waitForIdle()
    }

    @Test fun rapidSecondTapDoesNotSkipThePlantingChoice() {
        val actions = FakeUnrotSetup()
        show(actions)
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1)
        rule.onNodeWithText("Start").performClick()
        rule.mainClock.advanceTimeBy(20)
        rule.onNode(hasText("Plant today’s seed") and hasClickAction()).performClick()
        rule.mainClock.advanceTimeBy(20)
        rule.onNodeWithText("Watch it grow").assertDoesNotExist()
        rule.onNodeWithText("What should we call you?").assertDoesNotExist()
    }

    @Test fun selectedAppsGoToRulesThenTheNoteWithoutSortOrQuietHours() {
        val actions = FakeUnrotSetup()
        show(actions, startAt = "Apps")
        val count = rule.onAllNodes(appBox).fetchSemanticsNodes().size
        assertTrue(count > 0)
        tap("$count ${if (count == 1) "app" else "apps"} · Next")
        rule.onNodeWithText("Pick how firm to be.").assertIsDisplayed()
        rule.onNodeWithText("Who gets what?").assertDoesNotExist()
        repeat(count) {
            if (it == count - 1) tap("That feels right") else tap("Next:", substring = true)
        }
        rule.onNodeWithText("Try it once, safely.").assertIsDisplayed()
        tap("That’s fair · Next")
        rule.onNodeWithText("A note to future you.").assertIsDisplayed()
        rule.onNodeWithText("When should it be quiet?").assertDoesNotExist()
    }

    @Test fun goalsAndInsteadAreSavedWithoutRequiringRetiredQuestions() {
        val actions = FakeUnrotSetup()
        show(actions)
        throughAboutYou()
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("Instead: read 10 pages", UnrotAnswers.insteadLine(context))
        assertEquals(setOf("adult", "sleep"), UnrotAnswers.goals(context))
    }

    @Test fun retiredLessonRemainsAvailableThroughItsDebugLink() {
        val actions = FakeUnrotSetup()
        show(actions, startAt = "Feel")
        rule.onNodeWithText("How do you feel after a long scroll?").assertIsDisplayed()
        tap("Tired")
        tap("Next")
        rule.onNodeWithText("What would you rather do?").assertIsDisplayed()
    }

    @Test fun backFollowsTheShortRouteInsteadOfReopeningRetiredPages() {
        val actions = FakeUnrotSetup()
        show(actions)
        throughTheOpening()
        passMoment("First, your problem")
        tap("Skip")
        tap("Adult content")
        tap("Continue · 1 picked")
        rule.onNodeWithText("When is it hardest to stop?").assertIsDisplayed()
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Back") and hasClickAction()).performClick()
        rule.onNodeWithText("What do you want to stop?").assertIsDisplayed()
        rule.onNodeWithText("Have you tried to cut back before?").assertDoesNotExist()
    }

    @Test fun adultSwitchesComeFirstThenTheFeedsAndThePlanIsSaved() {
        val actions = FakeUnrotSetup()
        show(actions)
        throughAboutYou()
        // Adult sites first: its row asks for the website filter.
        tap("Filter websites")
        // First a picture of Android's screen; nothing is asked until "Open it".
        assertTrue(actions.requested.isEmpty())
        rule.onNodeWithText("Tap OK. Unlure brings you back.").assertIsDisplayed()
        tap("Open it")
        assertEquals("dns", actions.requested.first())
        fromSwitchesToApps()
        untickApps()
        tap("Next")
        rule.onNodeWithText("A note to future you.").assertIsDisplayed()
        // Ideas come from the answers; this one always fits.
        tap("Do the one thing first.")
        tap("Save my note")
        // The note is shown kept in the brass notebook for a moment, then the setup goes on by itself.
        rule.onNodeWithText("Kept for the hard moment.").assertIsDisplayed()
        rule.mainClock.advanceTimeBy(3_000); rule.waitForIdle()
        rule.onNodeWithText("Can we nudge you?").assertIsDisplayed()
        // "Not now" says one short line, then the page goes on by itself.
        tap("Not now")
        pastThePlanBuild()
        tap("Make it live")
        assertEquals("Do the one thing first.", actions.note)
        assertTrue(actions.plan!!.apps.isEmpty())
        assertTrue(actions.plan!!.adult)
        // Quiet hours close the chosen apps; with none chosen the plan has none.
        assertEquals(-1, actions.plan!!.quietStart)
    }

    private fun toTheEnd() {
        throughAboutYou()
        fromSwitchesToApps()
        untickApps()
        tap("Next")
        tap("Skip for now")
        tap("Not now")
        pastThePlanBuild()
        makeItLive()
        rule.onNodeWithText("Your promise to yourself.").assertIsDisplayed()
        tap("Skip, I’ll just start")
    }

    @Test fun theEndingSaysWhatIsMissingWhileAppProtectionIsOff() {
        val actions = FakeUnrotSetup()
        show(actions)
        toTheEnd()
        rule.onNodeWithText("Plant your first tree").assertIsDisplayed()
        // Nothing is chosen, so no app needs the switch yet: no warning.
        rule.onNodeWithText("Switch on", substring = true).assertDoesNotExist()
    }

    @Test fun plantingTheFirstTreeSavesTheKindTheDayEndAndTheEveningQuestion() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        UnrotTrees.setDayEndHour(context, 0)
        UnrotEvening.setMode(context, UnrotEvening.OFF)
        val actions = FakeUnrotSetup(access = OnboardingProtectionState.ON)
        show(actions)
        toTheEnd()
        rule.onNodeWithText("Plant your first tree").assertIsDisplayed()
        rule.onNodeWithText("Cherry, maple and lemon open with time you take back.").assertExists()
        tap("Pine")
        // Day end and the evening question fold under one row (12 Dec): open it first.
        rule.onNode(androidx.compose.ui.test.hasText("My day ends at", substring = true) and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick()
        rule.waitForIdle()
        tap(treeHourWords(context, 0))
        tap(treeHourWords(context, 2))
        tap("Plant it")
        // "You’re unlured" for a moment, then on by itself. The first day's steps live on Today, not here (11 Dec).
        rule.mainClock.advanceTimeBy(4_000); rule.waitForIdle()
        rule.onNodeWithText("Four small things today.").assertDoesNotExist()
        rule.onNodeWithText("You’re", substring = true).assertDoesNotExist()
        assertEquals("pine", UnrotSeeds.mine(context))
        assertEquals(2, UnrotTrees.dayEndHour(context))
        assertEquals(UnrotEvening.DAILY, UnrotEvening.mode(context))
        // Leave the emulator's day as it was for the other tests.
        UnrotTrees.setDayEndHour(context, 0)
    }
}
