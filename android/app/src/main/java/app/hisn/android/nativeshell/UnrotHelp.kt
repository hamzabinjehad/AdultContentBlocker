package app.hisn.android.nativeshell

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hisn.android.R

/*
 * Help that is offered, never forced:
 *  - an explainer sheet per page ("How to read this page"), which also says what is not measured,
 *  - explain mode: long-press a Shield row for plain words, a way to change it and read-aloud,
 *  - a three-stop first-visit tour of Today (day count, pause, shield), skippable, shown once.
 * CleanPath does a spotlight tour and an explainer sheet; ours are shorter and add what we
 * deliberately leave out.
 */

/** "How to read this page" for Forest: the tree rule, then what is not measured. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProgressExplainerSheet(onDismiss: () -> Unit) {
    val haptics = rememberHisnHaptics()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Scrolls so the last rows and "Got it" stay reachable on small screens and large text.
        Column(
            Modifier
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.explain_progress_title), style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() })
            // The forest's rule in plain words (TreeRuns), then what the page does not measure.
            listOf(
                stringResource(R.string.fx_tree_t) to stringResource(R.string.tr_stages_body),
                stringResource(R.string.fx_dry_t) to stringResource(R.string.tr_stages_rule, app.hisn.core.TreeRuns.GREAT_RUN),
                stringResource(R.string.tr_tp_sealed) to stringResource(R.string.ut2_seal_rule),
                stringResource(R.string.tr_tp_ring) to stringResource(R.string.fx_closed_body),
                stringResource(R.string.explain_progress_feed) to stringResource(R.string.explain_progress_feed_body),
                stringResource(R.string.explain_progress_not) to stringResource(R.string.explain_progress_not_body)
            ).forEach { (title, body) ->
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(body, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Button(onClick = { haptics.tap(); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.explain_got_it)) }
        }
    }
}

/** Explain mode's card: plain words, a way to change it right there, and read-aloud. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExplainSheet(title: String, body: String, change: String?, onChange: () -> Unit, onDismiss: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.close() } }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(body, style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { haptics.tap(); onDismiss() }) { Text(stringResource(R.string.explain_got_it)) }
                if (change != null) TextButton(onClick = { onDismiss(); onChange() }) { Text(change) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { speaker.say("$title. $body") }) { Text(stringResource(R.string.explain_read_aloud)) }
            }
        }
    }
}

/** Android's own text-to-speech in the phone's language; silent when no voice is installed. */
private class Speaker(context: Context) {
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }
    fun say(text: String) {
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "explain")
    }
    fun close() = runCatching { tts.stop(); tts.shutdown() }
}

// First-visit tour.

internal object Tour {
    val targets = mutableStateMapOf<String, Rect>()
    private const val PREFS = "tour"
    private const val DONE = "today_done"
    fun done(context: Context): Boolean = runCatching {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DONE, false)
    }.getOrDefault(true)
    fun finish(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(DONE, true).apply()
    }
    /** For "Show the tour again" and for tests that need a clean Today. */
    fun reset(context: Context, done: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(DONE, done).apply()
    }
}

/** Marks an element as a tour stop. */
internal fun Modifier.tourTarget(key: String): Modifier =
    onGloballyPositioned { Tour.targets[key] = it.boundsInRoot() }

/**
 * The first visit to Today: the hand shows the one thing that does not look like a button (UnrotCoach.kt).
 * The owner asked on 27 Nov 2026 not to explain everything with the hand, so plain buttons get no hint.
 * It replaced the older three-stop tour, whose stops no longer matched the rebuilt Today; a person
 * who finished that tour is not shown Today's hints again.
 */
@Composable
internal fun UnrotTour(tab: Int = 0) {
    val context = LocalContext.current
    // One hint only: tapping the plant is the one thing on Today that does not look like a button.
    if (tab == 0 && !Tour.done(context)) UnrotCoach("today", listOf(
        CoachHint("today-plant", R.string.co_plant_t, R.string.co_plant_b, CoachMove.Tap, round = true)))
}
