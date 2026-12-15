package app.hisn.android.nativeshell

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "From books": a line opens as a sheet; Save keeps it, "Not for me" sends it away for good.
 * Runs only with `-e shots 1`; pictures land in the app's external files under `mock/`.
 */
@RunWith(AndroidJUnit4::class)
class UnlureLinesShots {
    @get:Rule val rule = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun only() {
        assumeTrue(unrotEdition && InstrumentationRegistry.getArguments().getString("shots") == "1")
        context.getSharedPreferences("unlure_lines", Context.MODE_PRIVATE).edit().clear().commit()
        UnrotLines.version.intValue++
    }

    private fun save(name: String) {
        rule.waitForIdle(); Thread.sleep(1200)
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "mock").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun saveAndHide() {
        rule.showShell(FakeShellActions(), tab = 0, detail = "lines")
        save("lines-list")
        rule.onAllNodesWithTag("line-card").onFirst().performClick()
        save("lines-sheet")
        rule.onNodeWithTag("line-save").performClick()
        save("lines-sheet-saved")
        assertEquals(1, UnrotLines.saved(context).size)
        val first = UnrotLines.saved(context).first()
        rule.onNodeWithTag("line-hide").performClick()
        save("lines-after-hide")
        assertTrue("a hidden line is no longer saved", UnrotLines.saved(context).isEmpty())
        assertEquals(setOf(first), UnrotLines.hidden(context))
        val lib = UnrotLines.load(context)!!
        assertTrue("and it leaves the list", lib.filter("", "", UnrotLines.hidden(context)).none { it.id == first })
        // A second line saved stays, and shows under the Saved chip.
        rule.onAllNodesWithTag("line-card").onFirst().performClick()
        rule.onNodeWithTag("line-save").performClick()
        rule.waitForIdle()
        assertEquals(1, UnrotLines.saved(context).size)
        UnrotLines.showHidden(context)
        assertTrue(UnrotLines.hidden(context).isEmpty())
    }
}
