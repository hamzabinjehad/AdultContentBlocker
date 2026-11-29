package app.hisn.android.nativeshell

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.scrollBy

/*
 * Protect (design/unrot-app-v2-2026-11-29): Shield and Rules as one tab, in the order of the two
 * jobs. Adult content first (UnrotShieldScreen.kt, unrotShieldSection), then your feeds and quiet
 * hours (UnrotRulesScreen.kt, unrotRulesSection), then the lock and the guardian. Everything the
 * two tabs held is still here. The anchors under the hero scroll to each part. Unrot only.
 */
@Composable
internal fun UnrotProtectScreen(state: HisnState, onOpen: (String) -> Unit, onFocus: () -> Unit, @Suppress("UNUSED_PARAMETER") onNewRule: () -> Unit) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    val adult = unrotShieldSection(state, onOpen) { key -> scope.launch { listState.scrollToKey(key, animate = !reduce) } }
    // While a switch is off, "Fix it now" is the page's one gold button; the feeds part stays stone.
    val goldTaken = unrotProtectNeedsFix(state, onOpen)
    val feeds = unrotRulesSection(state, onOpen, onFocus, goldTaken)
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 0.dp, bottom = 32.dp)
    ) {
        adult()
        feeds()
        unrotLockItems(state, onOpen)
    }
}

/**
 * Scrolls until the item with [key] is laid out, then brings it to the top. A lazy list knows only
 * the keys it has laid out, so it looks a screen at a time, from the top.
 */
private suspend fun LazyListState.scrollToKey(key: Any, animate: Boolean) {
    fun found() = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index
    var at = found()
    if (at == null) {
        scrollToItem(0)
        var tries = 0
        while (at == null && tries < 30 && canScrollForward) {
            scrollBy(layoutInfo.viewportSize.height * .8f)
            at = found(); tries++
        }
        if (at == null) return
        // back to where the reader was looking from, so the last stretch can glide
        scrollToItem((at - 2).coerceAtLeast(0))
    }
    if (animate) animateScrollToItem(at) else scrollToItem(at)
}
