package app.hisn.android.nativeshell

/*
 * Screenshots of the six CleanPath ideas (UnrotIdeas*.kt), each opened directly by name, with
 * believable saved state: the name "Sam", a note written four days ago, "instead" picks read and
 * train, and five clean days. Runs only when `-e ideas` is given; normal test runs skip it.
 *
 * Build and install the visual-check app and its test APK (general edition):
 *   cd android && ./gradlew :app:installGeneralDebug :app:installGeneralDebugAndroidTest \
 *     -PhisnIsolatedVisualCheck=true -PhisnDistribution=direct -PhisnUiTests=true
 * Shoot:
 *   adb -s emulator-5554 shell am instrument -w \
 *     -e class app.hisn.android.nativeshell.UnrotIdeasShots#ideas \
 *     -e ideas "tour1,tour2,tour3,unlock,breathPick,insteadGrid,insteadSession,notebookClosed,notebookOpen,noteReplay" \
 *     -e wait 2500 \
 *     app.unlureAddiction.android.visualcheck.test/androidx.test.runner.AndroidJUnitRunner
 * Pull:
 *   adb -s emulator-5554 pull /sdcard/Android/data/app.unlureAddiction.android.visualcheck/files/ideas
 *
 * Also: "noteSaved" (the end of the setup's note page). `-e wait` is the time in ms given to each
 * thing's entrance before the shot (the replay shows about one word per 350 ms after a 700 ms rest;
 * use -e wait 9000 to see the whole note and the signature). The clock is driven by hand, so pages
 * with endless light never keep the test waiting.
 */

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hisn.core.BreathPattern
import java.io.File
import java.time.LocalDate
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UnrotIdeasShots {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val note = "You are not the pull. Close it and call Mum."
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** The saved state every shot reads: a name, a note and its day, the "instead" picks, five clean days. */
    private fun seed() {
        val today = LocalDate.now().toEpochDay()
        context.getSharedPreferences("personal", Context.MODE_PRIVATE).edit()
            .putString("name", "Sam").putString("preset", "custom").putString("reason", note)
            .putLong("start_day", today - 5).putLong("reason_day", today - 4).apply()
        UnrotAnswers.save(context, setOf("adult", "sleep"), "night", setOf("tired"), setOf("read", "train"))
        UnrotAnswers.saveOwn(context, "", "")
        context.getSharedPreferences("unrot-glass-events", Context.MODE_PRIVATE).edit()
            .putLong("plantedAt", System.currentTimeMillis() - 5L * 86_400_000L).apply()
        // The wins cards would read the emulator's own usage; these shots use the saved state only.
        Wins.disabled = true
        Spread.disabled = true
    }

    private fun actions() = FakeShellActions().apply {
        personalSummary = PersonalSummary(greeting = "Good evening, Sam", reason = note, name = "Sam", preset = "custom",
            customReason = note, day = 6, pauses = 2)
    }

    @Test fun ideas() {
        val spec = InstrumentationRegistry.getArguments().getString("ideas") ?: ""
        assumeTrue(spec.isNotEmpty())
        val wait = InstrumentationRegistry.getArguments().getString("wait")?.toLongOrNull() ?: 2500L
        seed()
        val written = LocalDate.now().toEpochDay() - 4
        val at = mutableStateOf("")
        val shellActions = actions()
        rule.setContent {
            val state = remember { HisnState(context, shellActions) }
            key(at.value) {
                when (at.value) {
                    "" -> {}
                    // The tour and the strip live on Today: the real shell, on Today.
                    "tour1", "tour2", "tour3", "unlock" -> NativeShell(state = state, initialTab = 0)
                    "breathPick" -> HisnTheme(darkTheme = true) {
                        app.hisn.android.BreatheScreen(
                            pausesToday = 1, reason = "", initialPattern = BreathPattern.SIGH, initialRounds = 5, quick = false,
                            onPatternChosen = {}, onRoundsChosen = {}, onBreathing = {}, onClose = {}
                        )
                    }
                    else -> HisnTheme(darkTheme = true) {
                        CompositionLocalProvider(LocalReduceMotion provides false) {
                            Box(Modifier.fillMaxSize().background(Color(0xFF0E0D0B))) { Thing(at.value, written) }
                        }
                    }
                }
            }
        }
        // Pages with endless light would keep the test waiting for ever: the clock is driven by hand.
        rule.mainClock.autoAdvance = false
        spec.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { name ->
            when (name) {
                "tour1", "tour2", "tour3" -> { Tour.reset(context, done = false); CpTour.debugStop.value = name.last().digitToInt() - 1 }
                else -> { Tour.reset(context, done = true); CpTour.debugStop.value = null }
            }
            at.value = name
            Thread.sleep(500); rule.mainClock.advanceTimeBy(600); Thread.sleep(500); rule.mainClock.advanceTimeBy(wait); Thread.sleep(400)
            shot(name)
        }
        at.value = ""
        Tour.reset(context, done = true)
        CpTour.debugStop.value = null
    }

    @androidx.compose.runtime.Composable
    private fun Thing(name: String, written: Long) {
        when (name) {
            "insteadGrid" -> Column(Modifier.safeDrawingPadding().padding(horizontal = 24.dp, vertical = 40.dp)) {
                CpInsteadGrid(cpInsteadPicks()) {}
            }
            "insteadSession" -> CpInsteadSession(CpPick("read", "Read", CpInstead.art("read")), onClose = {})
            "notebookClosed" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CpNotebook("Sam", note, written, size = 220.dp)
            }
            "notebookOpen" -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                CpNotebook("Sam", note, written, startOpen = true, onEdit = {})
            }
            "noteReplay" -> CpNoteReplay(note, written) {}
            "noteSaved" -> CpNotebookSaved("Sam", note) {}
        }
    }

    private fun shot(name: String) {
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(rule.activity.getExternalFilesDir(null), "ideas").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
