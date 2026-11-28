package app.hisn.android.nativeshell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hisn.android.FocusSession
import app.hisn.android.R
import kotlinx.coroutines.delay

/** The focus lengths offered, in minutes: a short sprint, a work block, a long stretch. */
private val FocusMinutes = intArrayOf(25, 50, 90)

/** Minutes left in a running focus, refreshed every few seconds; 0 when none runs. */
@Composable
internal fun focusLeftMs(): Long {
    val context = LocalContext.current
    val left by produceState(0L) {
        while (true) {
            val until = FocusSession.until(context)
            value = if (until > 0L) until - System.currentTimeMillis() else 0L
            delay(5_000L)
        }
    }
    return left
}

/** "Focus now": the full-screen Focus (UnrotFocusPlace.kt). The name stays for the shell that opens it. */
@Composable
internal fun UnrotFocusSheet(state: HisnState, onDismiss: () -> Unit) = UnrotFocusPlace(state, onDismiss)

/** Set by the launcher's "Focus" shortcut: Today opens the focus sheet once it is on screen. */
object FocusRequest {
    val open = androidx.compose.runtime.mutableStateOf(false)
}
