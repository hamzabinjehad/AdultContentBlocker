package app.hisn.android.nativeshell

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hisn.android.R
import app.hisn.core.FocusPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FocusPresetTest {
    @get:Rule val rule = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val preset = FocusPlan.Preset("Morning", FocusPlan.Kind.OPEN, 25,
        FocusPlan.Strength.FIRM, FocusPlan.Closes.ALL, "Read")

    @Test fun savingRequiresADistinctNonblankName() {
        var saved: String? = null
        rule.setContent {
            MaterialTheme {
                PresetNameDialog(" morning ", listOf(preset), onSave = { saved = it }, onDismiss = {})
            }
        }
        val confirm = rule.onNode(hasText(context.getString(R.string.ff_save_preset)) and hasClickAction())
        confirm.assertIsNotEnabled()
        rule.onNodeWithText(context.getString(R.string.ff_preset_duplicate)).assertExists()
        val field = rule.onNode(hasSetTextAction())
        field.performTextReplacement("   ")
        confirm.assertIsNotEnabled()
        field.performTextReplacement("  Evening  ")
        confirm.performClick()
        rule.runOnIdle { assertEquals("Evening", saved) }
    }

    @Test fun deletingRequiresConfirmationAndDoesNotStartFocus() {
        var started = 0
        var removed: String? = null
        rule.setContent {
            MaterialTheme {
                FocusPresetsRow(listOf(preset), onStart = { started++ }, onRemove = { removed = it })
            }
        }
        val remove = rule.onNodeWithContentDescription(context.getString(R.string.ff_remove_action, preset.name))
        remove.performClick()
        rule.onNodeWithText(context.getString(R.string.notes_cancel)).performClick()
        rule.runOnIdle { assertNull(removed); assertEquals(0, started) }
        remove.performClick()
        rule.onNodeWithText(context.getString(R.string.notes_delete)).performClick()
        rule.runOnIdle { assertEquals(preset.name, removed); assertEquals(0, started) }
    }
}
