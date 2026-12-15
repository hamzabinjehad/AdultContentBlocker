package app.hisn.android.nativeshell

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/*
 * Protect has two real areas, not two scroll anchors. Adult shows every working adult-content
 * layer and its supporting controls; Feeds shows the real rules, quiet hours and Focus. The lock,
 * guardian and honest limitations stay available from both. Unlure only.
 */
@Composable
internal fun UnrotProtectScreen(state: HisnState, onOpen: (String) -> Unit, onFocus: () -> Unit, @Suppress("UNUSED_PARAMETER") onNewRule: () -> Unit, onAreaChange: (Boolean) -> Unit = {}) {
    var feeds by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // Always return to the top on a content switch, including with Reduce Motion enabled.
    LaunchedEffect(feeds) {
        listState.scrollToItem(0)
        onAreaChange(feeds)
    }
    val goldTaken = unrotProtectNeedsFix(state, onOpen)
    val content = if (feeds) {
        unrotRulesSection(state, onOpen, onFocus, goldTaken)
    } else {
        unrotShieldSection(state, onOpen, onShowFeeds = { feeds = true })
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 0.dp, bottom = 32.dp)
    ) {
        if (feeds) {
            item(key = "protect-area-picker") {
                UnrotProtectAreaPicker(
                    adult = false,
                    onAdult = { feeds = false },
                    onFeeds = {},
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )
            }
        }
        content()
        unrotLockItems(state, onOpen)
    }
}
