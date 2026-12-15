package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hisn.android.BlockActivity
import java.io.File
import java.time.LocalDate
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Unlure block screens as people see them, for design review. Runs only with `-e shots 1`;
 * files land in the app's external files under `screens/`.
 *
 * This class has no Compose test rule on purpose. A Compose rule hands every window's composition
 * its own test clock, which only moves while the test waits for idle; BlockActivity is a separate
 * window, so with a rule present its entrances (riseIn, popIn) never ran and the shots showed the
 * page without its headline, app badge or "instead" cards (UnrotScreenShots before 7 Dec).
 */
@RunWith(AndroidJUnit4::class)
class UnrotBlockShots {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun seed() {
        assumeTrue(unrotEdition && InstrumentationRegistry.getArguments().getString("shots") == "1")
        // A person who finished setup: a note, a name, what feeds do to them and what they would rather do.
        val note = "Go to sleep. Tomorrow-you has a big day."
        val today = LocalDate.now().toEpochDay()
        context.getSharedPreferences("personal", Context.MODE_PRIVATE).edit()
            .putString("name", "Sam").putString("preset", "custom").putString("reason", note)
            .putLong("reason_day", today - 4).apply()
        UnrotAnswers.save(context, setOf("adult", "sleep"), "night", setOf("tired"), setOf("read", "train"))
        // The note's word-by-word replay plays once a day over the first block page; these shots show the page.
        CpNote.takeReplay(context, note)
    }

    private fun block(name: String, vararg extras: Pair<String, Any>) {
        val intent = Intent(context, BlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        extras.forEach { (k, v) -> if (v is Boolean) intent.putExtra(k, v) else intent.putExtra(k, v.toString()) }
        ActivityScenario.launch<BlockActivity>(intent).use {
            Thread.sleep(3000)
            val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
            val dir = File(context.getExternalFilesDir(null), "screens").apply { mkdirs() }
            File(dir, "$name.png").outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        }
    }

    @Test fun feed() = block("30-block-feed", "shortvideo" to true, "app" to "com.google.android.youtube")
    @Test fun quiet() = block("31-block-quiet", "schedule" to true, "app" to "com.google.android.youtube")
    @Test fun limit() = block("32-block-limit", "limit" to true, "app" to "com.google.android.youtube")
    @Test fun app() = block("33-block-app", "app" to "com.google.android.youtube")
    @Test fun word() = block("34-block-word", "word" to true)
    @Test fun focus() {
        app.hisn.android.FocusSession.start(context, 25, setOf("com.google.android.youtube"))
        try { block("34-block-focus", "focus" to true, "app" to "com.google.android.youtube") }
        finally { app.hisn.android.FocusSession.stop(context) }
    }
}
