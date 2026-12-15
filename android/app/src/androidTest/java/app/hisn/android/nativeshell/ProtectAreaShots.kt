package app.hisn.android.nativeshell

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Pictures of Protect's two areas, Adult and Feeds (premium blueprint C/D). Run with -e shots 1. */
@RunWith(AndroidJUnit4::class)
class ProtectAreaShots {
    @get:Rule val rule = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun only() {
        assumeTrue(unrotEdition && InstrumentationRegistry.getArguments().getString("shots") == "1")
    }

    private fun save(name: String) {
        rule.waitForIdle()
        Thread.sleep(2000)
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun areas() {
        val actions = FakeShellActions().apply {
            grantedPermissions += listOf("accessibility", "notifications", "usage", "dns")
        }
        rule.showShell(actions, tab = UNROT_TAB_PROTECT)
        save("protect-adult")
        rule.onAllNodesWithText("Your feeds")[0].performClick()
        save("protect-feeds")
    }
}
