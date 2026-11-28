package app.hisn.android.nativeshell

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.FocusSession
import app.hisn.android.R
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Focus as a place (design/unrot-premium-2026-11-26-core/focus.html, after Forest's mindfulness
 * session): a dial for the length, one guided breath on the way in, the plant growing inside the
 * ring while the feeds are closed, a sound to stay with, three hints the first time, a full-second
 * hold to leave, and a question on the way out. The session itself is still FocusSession; this
 * is only its screen. Unrot only.
 */

private val FGold = Color(0xFFE7C684)
private val FGoldHi = Color(0xFFF8E8C0)
private val FGoldLo = Color(0xFFC59A4F)
private val FInk = Color(0xFFF5F1E9)
private val FMut = Color(0xFFA9A399)
private val FBack = Color(0xFF060607)
private const val FOCUS_PREFS = "unrot-ideas"

/** Rain, wind or a deep hum, made on the phone from noise: no files, nothing downloaded. */
internal object FocusSound {
    const val OFF = 0; const val RAIN = 1; const val WIND = 2; const val HUM = 3
    @Volatile private var kind = OFF
    @Volatile private var level = .5f
    private var alive = false
    @Volatile private var fade = false

    fun volume(v: Float) { level = v.coerceIn(0f, 1f) }

    fun play(k: Int, v: Float) {
        level = v.coerceIn(0f, 1f)
        synchronized(this) {
            if (k == OFF) { fade = true; return }
            fade = false; kind = k
            if (k == OFF || alive) return
            alive = true
        }
        Thread({ try { loop() } catch (broken: Throwable) { synchronized(this) { alive = false } } }, "focus-sound").apply { isDaemon = true; start() }
    }

    /** The sound sinks away over a moment instead of cutting off. */
    fun stop() { fade = true }

    /** One soft struck note: the session opening, or closing. */
    fun bell(hz: Float) {
        Thread({
            runCatching {
                val rate = 22050; val n = (rate * 2.4f).toInt(); val pcm = ShortArray(n)
                for (i in 0 until n) {
                    val t = i / rate.toFloat()
                    val env = (if (t < .012f) t / .012f else 1f) * Math.exp(-2.6 * t).toFloat()
                    pcm[i] = ((sin(2 * PI * hz * t) + .35 * sin(2 * PI * hz * 2.01 * t)).toFloat() * env * 7000f).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(n * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
                track.write(pcm, 0, n); track.play(); Thread.sleep(2600); track.release()
            }
        }, "focus-bell").apply { isDaemon = true; start() }
    }

    private fun loop() {
        val rate = 22050
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096)
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(min * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
        val buf = ShortArray(2048); val rnd = java.util.Random()
        var a = 0f; var b = 0f; var c = 0f; var brown = 0f; var phase = 0.0; var gain = 0f
        try {
            track.play()
            while (true) {
                val k = kind
                // Leave only when nobody asked for a sound in the meantime.
                if (k == OFF) { val done = synchronized(this) { if (kind == OFF) { alive = false; true } else false }; if (done) break else continue }
                for (i in buf.indices) {
                    val w = rnd.nextFloat() * 2f - 1f
                    val s = when (k) {
                        // hiss with the rumble taken out: drops on glass
                        RAIN -> { a += .55f * (w - a); b += .10f * (a - b); (a - b) * .55f }
                        // a narrow band whose pitch drifts slowly up and down
                        WIND -> {
                            phase += 2 * PI * .09 / rate
                            val f = .012f + .022f * (.5f + .5f * sin(phase).toFloat())
                            a += f * (w - a); b += f * (a - b); c += .004f * (b - c); (b - c) * 9f
                        }
                        else -> { brown = (brown + .02f * w) / 1.02f; a += .08f * (brown * 3.5f - a); a * 1.6f }
                    }
                    gain += ((if (fade) 0f else level) - gain) * .0004f
                    buf[i] = (s * gain * 30000f).coerceIn(-32767f, 32767f).toInt().toShort()
                }
                track.write(buf, 0, buf.size)
                if (fade && gain < .004f) synchronized(this) { if (fade) { kind = OFF; fade = false } }
            }
        } finally {
            runCatching { track.pause(); track.flush() }
            track.release()
        }
    }
}

private enum class FocusPhase { Pick, Breath, Run, Done }

/** Kept across a rotation by its position in the list. */
private val FocusPhaseSaver = Saver<FocusPhase, Int>(save = { it.ordinal }, restore = { FocusPhase.values()[it] })

/** The painted jar fades into the dark around it, so no square edge shows. */
internal fun Modifier.jarFade(): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.radialGradient(0f to Color.Black, .66f to Color.Black, 1f to Color.Transparent, center = Offset(size.width / 2f, size.height * .52f), radius = size.minDimension * .53f),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
        )
    }

private fun focusStage(part: Float): Int = if (part < .34f) 0 else if (part < .75f) 3 else 6

@Composable
internal fun UnrotFocusPlace(state: HisnState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val prefs = remember { context.getSharedPreferences(FOCUS_PREFS, Context.MODE_PRIVATE) }
    // Installed apps are read off the main thread; null until then.
    val appsOrNull by produceState<List<String>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { FeedHistories.feedApps(context, state) }.getOrDefault(emptySet()).sorted() }
    }
    val apps = appsOrNull ?: emptyList()
    val running = remember { FocusSession.until(context) > System.currentTimeMillis() }
    var phase by rememberSaveable(stateSaver = FocusPhaseSaver) { mutableStateOf(if (running) FocusPhase.Run else FocusPhase.Pick) }
    var minutes by remember { mutableIntStateOf(prefs.getInt("focusMinutes", 25).coerceIn(10, 120)) }
    // The session's own length, wherever it was started (Instead starts ten minutes); the saved one only for older sessions.
    var totalMs by rememberSaveable { mutableLongStateOf(FocusSession.length(context).takeIf { it > 0L } ?: prefs.getLong("focusTotal", 25 * 60_000L)) }
    var leftMs by remember { mutableLongStateOf((FocusSession.until(context) - System.currentTimeMillis()).coerceAtLeast(0L)) }
    var keptMs by rememberSaveable { mutableLongStateOf(0L) }
    var early by rememberSaveable { mutableStateOf(false) }
    var sound by remember { mutableIntStateOf(prefs.getInt("focusSound", FocusSound.RAIN)) }
    var volume by remember { mutableFloatStateOf(prefs.getFloat("focusVolume", .5f)) }
    var soundSheet by remember { mutableStateOf(false) }
    var hint by remember { mutableIntStateOf(if (prefs.getBoolean("focusHints", false)) 3 else 0) }

    fun begin() {
        if (!FocusSession.start(context, minutes, apps.toSet())) return
        totalMs = FocusSession.length(context).takeIf { it > 0L } ?: (minutes * 60_000L)
        leftMs = (FocusSession.until(context) - System.currentTimeMillis()).coerceAtLeast(0L)
        prefs.edit().putLong("focusTotal", totalMs).putInt("focusMinutes", minutes).apply()
        haptics.confirm(); if (sound != FocusSound.OFF) FocusSound.bell(660f); phase = FocusPhase.Run
    }
    fun end(left: Boolean) {
        keptMs = (totalMs - leftMs).coerceIn(0L, totalMs); early = left
        if (left) FocusSession.stop(context)
        FocusSound.stop(); if (sound != FocusSound.OFF) FocusSound.bell(if (left) 440f else 880f)
        prefs.edit().putLong("focusLastKept", keptMs).putInt("focusLastFelt", -1).apply()
        haptics.confirm(); phase = FocusPhase.Done
    }

    // The clock: once a second while the ring runs.
    LaunchedEffect(phase) {
        while (phase == FocusPhase.Run) {
            val until = FocusSession.until(context)
            leftMs = (until - System.currentTimeMillis()).coerceAtLeast(0L)
            if (totalMs < leftMs) totalMs = leftMs
            if (leftMs <= 0L) { end(false); break }
            delay(1000)
        }
    }
    // The sound follows the session and this screen: it starts with the ring and stops with either.
    androidx.lifecycle.compose.LifecycleStartEffect(phase, sound) {
        if (phase == FocusPhase.Run) FocusSound.play(sound, volume)
        onStopOrDispose { FocusSound.stop() }
    }
    val view = LocalView.current
    DisposableEffect(phase) {
        view.keepScreenOn = phase == FocusPhase.Run || phase == FocusPhase.Breath
        onDispose { view.keepScreenOn = false }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { if (phase != FocusPhase.Breath) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(FBack).drawBehind {
            val c = Offset(size.width / 2f, size.height * .42f)
            drawCircle(Brush.radialGradient(listOf(FGold.copy(alpha = if (phase == FocusPhase.Run) .15f else .08f), Color.Transparent), center = c, radius = size.width * .9f), size.width * .9f, c)
        }) {
            AnimatedContent(targetState = phase, transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(200)) }, label = "focus") { at ->
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp).padding(top = 26.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (at) {
                        FocusPhase.Pick -> PickPage(state, apps, appsOrNull != null, minutes, prefs.getLong("focusLastKept", 0L), prefs.getInt("focusLastFelt", -1), onMinutes = { if (it != minutes) { haptics.tap(); minutes = it } }) {
                            if (reduce) begin() else { haptics.confirm(); phase = FocusPhase.Breath }
                        }
                        FocusPhase.Breath -> BreathPage(onDone = { begin() })
                        FocusPhase.Run -> RunPage(
                            leftMs, totalMs, sound, 3,
                            // Only while five more minutes still fit under the longest focus.
                            canAdd = FocusSession.MAX_MILLIS - leftMs >= 5 * 60_000L,
                            onSound = { haptics.tap(); soundSheet = true },
                            onLeave = { end(true) },
                            onAdd = {
                                val before = FocusSession.until(context)
                                val next = ((leftMs + 5 * 60_000L + 59_999L) / 60_000L).toInt()
                                if (FocusSession.start(context, next, FocusSession.apps(context))) {
                                    // The end may have been capped: count only the time really added.
                                    val after = FocusSession.until(context)
                                    haptics.tap()
                                    totalMs = FocusSession.length(context).takeIf { it > 0L } ?: (totalMs + (after - before).coerceAtLeast(0L))
                                    leftMs = (after - System.currentTimeMillis()).coerceAtLeast(0L)
                                    prefs.edit().putLong("focusTotal", totalMs).apply()
                                }
                            },
                            onHint = { haptics.tap(); hint++; if (hint >= 3) prefs.edit().putBoolean("focusHints", true).apply() }
                        )
                        FocusPhase.Done -> DonePage(keptMs, totalMs, early, minutes, canAgain = apps.isNotEmpty() && state.apps.on,
                            onFelt = { prefs.edit().putInt("focusLastFelt", it).apply() }, onAgain = { begin() }, onHome = onDismiss)
                    }
                }
            }
            // The first time, one hint per page, and only for the movement that is not a plain button (UnrotCoach.kt).
            if (phase == FocusPhase.Pick && state.apps.on && apps.isNotEmpty()) UnrotCoach("focus-pick", listOf(
                CoachHint("focus-dial", R.string.co_dial_t, R.string.co_dial_b, CoachMove.Turn, round = true)))
            if (phase == FocusPhase.Run && !soundSheet) UnrotCoach("focus-run", listOf(
                CoachHint("focus-leave", R.string.fp_hint3, R.string.fp_hint3_body, CoachMove.Hold)))
        }
    }

    if (soundSheet) GlassSheet(onDismiss = { soundSheet = false }) {
        val kinds = listOf(
            Triple(FocusSound.RAIN, R.string.fp_rain, R.string.fp_rain_body), Triple(FocusSound.WIND, R.string.fp_wind, R.string.fp_wind_body),
            Triple(FocusSound.HUM, R.string.fp_hum, R.string.fp_hum_body), Triple(FocusSound.OFF, R.string.fp_silence, R.string.fp_silence_body)
        )
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp)) {
            Text(stringResource(R.string.fp_sound_title), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp), color = FInk,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp).semantics { heading() })
            kinds.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (k, name, body) ->
                        val on = sound == k; val shape = RoundedCornerShape(20.dp)
                        Column(
                            Modifier.weight(1f).clip(shape).background(if (on) FGold.copy(alpha = .09f) else Color.White.copy(alpha = .05f))
                                .then(if (on) Modifier.border(1.4.dp, FGold.copy(alpha = .55f), shape) else Modifier)
                                .clickable(role = Role.RadioButton) {
                                    haptics.tap(); sound = k; prefs.edit().putInt("focusSound", k).apply()
                                }.padding(14.dp)
                        ) {
                            Text(stringResource(name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = if (on) FGoldHi else FInk)
                            Text(stringResource(body), style = MaterialTheme.typography.bodySmall, color = FMut)
                        }
                    }
                }
            }
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.fp_quiet), style = MaterialTheme.typography.bodySmall, color = FMut)
                Slider(value = volume, onValueChange = { volume = it; FocusSound.volume(it) },
                    onValueChangeFinished = { prefs.edit().putFloat("focusVolume", volume).apply() }, modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = FGoldHi, activeTrackColor = FGold, inactiveTrackColor = Color.White.copy(alpha = .12f)))
                Text(stringResource(R.string.fp_loud), style = MaterialTheme.typography.bodySmall, color = FMut)
            }
            Text(stringResource(R.string.fp_sound_note), style = MaterialTheme.typography.bodySmall, color = FMut.copy(alpha = .7f),
                modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        }
    }
}

@Composable
private fun Title(text: String, sub: String? = null, eyebrow: String? = null) {
    if (eyebrow != null) Text(eyebrow, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = FGold)
    Text(text, style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal),
        color = FInk, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
    if (sub != null) Text(sub, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp), color = FMut,
        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
}

// ── the way in: a dial ──

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.PickPage(state: HisnState, apps: List<String>, appsLoaded: Boolean, minutes: Int, lastKeptMs: Long, lastFelt: Int, onMinutes: (Int) -> Unit, onStart: () -> Unit) {
    Title(stringResource(R.string.fp_how_long), stringResource(R.string.fp_turn))
    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val spoken = stringResource(R.string.focus_minutes, minutes)
        fun minutesAt(p: Offset, size: androidx.compose.ui.unit.IntSize): Int {
            val deg = Math.toDegrees(atan2((p.x - size.width / 2f).toDouble(), -(p.y - size.height / 2f).toDouble())).coerceIn(-150.0, 150.0)
            return ((((deg + 150.0) / 300.0 * 110.0 + 10.0) / 5.0).roundToInt() * 5).coerceIn(10, 120)
        }
        Box(
            Modifier.size(268.dp).coachTarget("focus-dial")
                .pointerInput(Unit) { detectTapGestures { onMinutes(minutesAt(it, size)) } }
                .pointerInput(Unit) { detectDragGestures { change, _ -> change.consume(); onMinutes(minutesAt(change.position, size)) } }
                .semantics { contentDescription = spoken }
                .drawBehind {
                    val c = Offset(size.width / 2f, size.height / 2f); val r = size.minDimension / 2f
                    val part = (minutes - 10) / 110f
                    for (i in 0..22) {
                        val t = Math.toRadians(i / 22.0 * 300.0 - 150.0); val on = i / 22f <= part + .001f
                        val inner = r * (if (i % 2 == 0) .82f else .86f)
                        drawLine(if (on) FGold else Color.White.copy(alpha = .16f),
                            Offset(c.x + inner * sin(t).toFloat(), c.y - inner * cos(t).toFloat()),
                            Offset(c.x + r * .94f * sin(t).toFloat(), c.y - r * .94f * cos(t).toFloat()), 2.dp.toPx(), StrokeCap.Round)
                    }
                    val k = Math.toRadians(part * 300.0 - 150.0)
                    val knob = Offset(c.x + r * .90f * sin(k).toFloat(), c.y - r * .90f * cos(k).toFloat())
                    drawCircle(FGold.copy(alpha = .35f), 20.dp.toPx(), knob)
                    drawCircle(Brush.verticalGradient(listOf(FGoldHi, FGoldLo), knob.y - 13.dp.toPx(), knob.y + 13.dp.toPx()), 13.dp.toPx(), knob)
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$minutes", style = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = 76.sp, fontWeight = FontWeight.Normal, letterSpacing = (-2).sp), color = FInk)
                Text(stringResource(R.string.fp_minutes), style = MaterialTheme.typography.bodyMedium, color = FMut)
            }
        }
        Row(Modifier.padding(top = 18.dp).coachTarget("focus-lengths"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            intArrayOf(25, 50, 90).forEach { m ->
                val on = m == minutes; val shape = RoundedCornerShape(14.dp)
                Text(stringResource(R.string.focus_minutes, m), style = MaterialTheme.typography.labelLarge, color = if (on) FGoldHi else FMut,
                    modifier = Modifier.clip(shape).background(if (on) FGold.copy(alpha = .09f) else Color.White.copy(alpha = .06f))
                        .then(if (on) Modifier.border(1.2.dp, FGold.copy(alpha = .5f), shape) else Modifier)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.RadioButton) { onMinutes(m) }.wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 16.dp, vertical = 9.dp))
            }
        }
        val context = LocalContext.current
        val ends = remember(minutes) { android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(System.currentTimeMillis() + minutes * 60_000L)) }
        Text(stringResource(R.string.fp_until, ends), style = MaterialTheme.typography.bodySmall, color = FGold.copy(alpha = .85f), modifier = Modifier.padding(top = 12.dp))
        if (apps.isNotEmpty()) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) { apps.take(5).forEach { AppIcon(it, size = 28.dp) } }
            Text(pluralStringResource(R.plurals.focus_apps, apps.size, apps.size), style = MaterialTheme.typography.bodySmall, color = FMut)
        }
    }
    when {
        !state.apps.on -> {
            Text(stringResource(R.string.focus_needs_access), style = MaterialTheme.typography.bodyMedium, color = FMut, textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 10.dp))
            UnrotGoldButton(stringResource(R.string.focus_turn_on), Modifier.fillMaxWidth()) { state.openPermission("accessibility") }
        }
        // Still reading the installed apps: say nothing rather than "no apps" for a moment.
        !appsLoaded -> Spacer(Modifier.height(56.dp))
        apps.isEmpty() -> Text(stringResource(R.string.focus_no_apps), style = MaterialTheme.typography.bodyMedium, color = FMut, textAlign = TextAlign.Center)
        else -> {
            UnrotGoldButton(stringResource(R.string.fp_stay, minutes), Modifier.fillMaxWidth().coachTarget("focus-start"), onClick = onStart)
            Text(
                if (lastKeptMs >= 60_000L) stringResource(when (lastFelt) { 0 -> R.string.fp_last_yes; 1 -> R.string.fp_last_little; 2 -> R.string.fp_last_not; else -> R.string.fp_last }, Wins.short(lastKeptMs))
                else stringResource(R.string.fp_can_leave),
                style = MaterialTheme.typography.bodySmall, color = FMut.copy(alpha = .75f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

// ── one breath, with the gold flower ──

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.BreathPage(onDone: () -> Unit) {
    val open = remember { Animatable(.2f) }
    val whole = remember { Animatable(0f) }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        launch { whole.animateTo(1f, tween(8400, easing = LinearEasing)) }
        step = 0; open.animateTo(1f, tween(3200, easing = FastOutSlowInEasing))
        step = 1; delay(1600)
        step = 2; open.animateTo(.2f, tween(3600, easing = FastOutSlowInEasing))
        onDone()
    }
    Title(stringResource(listOf(R.string.fp_in, R.string.fp_hold, R.string.fp_out)[step]))
    Row(Modifier.padding(top = 12.dp).width(96.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { i -> Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= step) FGold else Color.White.copy(alpha = .14f))) }
    }
    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BreathFlower(open.value, whole.value, Modifier.size(260.dp))
        Text(stringResource(R.string.fp_one_breath), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = FMut,
            modifier = Modifier.padding(top = 18.dp))
    }
    HoldButton(R.drawable.unrot_3d_hand, stringResource(R.string.fp_hold_skip), onDone)
}

/** A button that only acts after a full second under the thumb: leaving is a choice, not a slip. */
@Composable
private fun HoldButton(icon: Int, label: String, onDone: () -> Unit) {
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.semantics(mergeDescendants = true) { onClick(label) { onDone(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    var job: Job? = scope.launch { fill.animateTo(1f, tween(1100, easing = LinearEasing)); onDone() }
                    waitForUpOrCancellation()
                    job?.cancel(); job = null
                    scope.launch { fill.snapTo(0f) }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(58.dp).drawBehind {
            val w = 3.dp.toPx(); val r = size.minDimension / 2f - w
            drawArc(FGold, -90f, 360f * fill.value, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round))
        }, contentAlignment = Alignment.Center) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(44.dp).graphicsLayer { val s = 1f - .08f * fill.value; scaleX = s; scaleY = s })
        }
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = FMut, modifier = Modifier.padding(top = 4.dp))
    }
}

// ── the ring, with the plant inside ──

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.RunPage(
    leftMs: Long, totalMs: Long, sound: Int, hint: Int, canAdd: Boolean,
    onSound: () -> Unit, onLeave: () -> Unit, onAdd: () -> Unit, onHint: () -> Unit
) {
    val reduce = LocalReduceMotion.current
    val s = (leftMs + 999L) / 1000L
    Text(stringResource(R.string.fp_closed), style = MaterialTheme.typography.bodyMedium, color = FMut)
    Text(
        if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60),
        style = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = 62.sp, fontWeight = FontWeight.Normal, letterSpacing = (-1.5).sp,
            fontFeatureSettings = "tnum"), color = FInk
    )
    val part = if (totalMs > 0L) (1f - leftMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f
    val ring = grow(1f - part)
    val lift = breath()
    val stage = focusStage(part)
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(300.dp).coachTarget("focus-ring").drawBehind {
            val w = 5.dp.toPx(); val r = size.minDimension / 2f - w
            drawCircle(Brush.radialGradient(listOf(FGold.copy(alpha = .14f + .05f * lift), Color.Transparent), radius = r * 1.15f), r * 1.15f)
            drawCircle(Color.White.copy(alpha = .08f), r, style = Stroke(w))
            drawArc(Brush.sweepGradient(listOf(FGoldLo, FGoldHi, FGold, FGoldLo), center), -90f, 360f * ring.coerceIn(.004f, 1f), false,
                Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round))
            // motes rising in the lamp light
            if (!reduce) for (i in 0 until 7) {
                val k = (lift * .5f + i * .143f) % 1f
                drawCircle(FGoldHi.copy(alpha = (if (k < .15f) k * 5f else 1f - k).coerceIn(0f, .7f)), 1.6.dp.toPx(),
                    Offset(size.width * (.26f + i * .08f), size.height * (.72f - .42f * k)))
            }
        }, contentAlignment = Alignment.Center) {
            AnimatedContent(targetState = stage, transitionSpec = { fadeIn(tween(900)) togetherWith fadeOut(tween(500)) }, label = "plant") { st ->
                Image(painterResource(glassArt(st)), contentDescription = null,
                    modifier = Modifier.size(262.dp).graphicsLayer { translationY = -5.dp.toPx() * lift }.jarFade())
            }
        }
        if (hint in 0..2) {
            val (icon, title, body) = listOf(
                Triple(R.drawable.unrot_3d_mobile, R.string.fp_hint1, R.string.fp_hint1_body),
                Triple(R.drawable.unrot_3d_wave, R.string.fp_hint2, R.string.fp_hint2_body),
                Triple(R.drawable.unrot_3d_hand, R.string.fp_hint3, R.string.fp_hint3_body)
            )[hint]
            val shape = RoundedCornerShape(20.dp)
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().unrotFrame(shape).clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF26262A), Color(0xFF1A1A1D)))).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(34.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = FInk)
                    Text(stringResource(body), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp), color = FMut)
                }
                Text(stringResource(if (hint == 2) R.string.fp_got_it else R.string.fp_next), style = MaterialTheme.typography.labelLarge, color = FGold,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onHint).padding(horizontal = 12.dp, vertical = 12.dp))
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.Top) {
        Tool(R.drawable.unrot_3d_wave, stringResource(when (sound) {
            FocusSound.RAIN -> R.string.fp_rain; FocusSound.WIND -> R.string.fp_wind; FocusSound.HUM -> R.string.fp_hum; else -> R.string.fp_silence
        }), dim = sound == FocusSound.OFF, key = "focus-sound", onClick = onSound)
        Box(Modifier.weight(1f).coachTarget("focus-leave"), contentAlignment = Alignment.TopCenter) { HoldButton(R.drawable.unrot_3d_hand, stringResource(R.string.fp_hold_leave), onLeave) }
        if (canAdd) Tool(R.drawable.unrot_3d_hourglass, stringResource(R.string.fp_add5), dim = false, onClick = onAdd)
        else Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun RowScope.Tool(icon: Int, label: String, dim: Boolean, key: String? = null, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        Modifier.weight(1f).then(if (key != null) Modifier.coachTarget(key) else Modifier).touchLift(interaction, .94f).clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(44.dp).graphicsLayer { alpha = if (dim) .45f else 1f })
        }
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = FMut, modifier = Modifier.padding(top = 4.dp))
    }
}

// ── the way out ──

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.DonePage(
    keptMs: Long, totalMs: Long, early: Boolean, minutes: Int, canAgain: Boolean, onFelt: (Int) -> Unit, onAgain: () -> Unit, onHome: () -> Unit
) {
    val kept = (keptMs / 60_000L).toInt()
    var felt by remember { mutableIntStateOf(-1) }
    val pop = remember { Animatable(0f) }
    val reduce = LocalReduceMotion.current
    LaunchedEffect(Unit) { if (reduce) pop.snapTo(1f) else pop.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    Title(pluralStringResource(R.plurals.fp_kept, kept, kept), eyebrow = stringResource(if (early) R.string.fp_left_early else R.string.fp_complete))
    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(painterResource(glassArt(focusStage(if (totalMs > 0L) keptMs.toFloat() / totalMs else 0f))), contentDescription = null,
            modifier = Modifier.size(280.dp).graphicsLayer { val p = pop.value; scaleX = .7f + .3f * p; scaleY = scaleX; alpha = p }.jarFade())
        Text(stringResource(R.string.fp_quieter), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), color = FMut, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(R.string.fp_yes, R.string.fp_little, R.string.fp_not_yet).forEachIndexed { i, t ->
                val on = felt == i; val shape = RoundedCornerShape(14.dp)
                Text(stringResource(t), style = MaterialTheme.typography.labelLarge, color = if (on) FGoldHi else FMut,
                    modifier = Modifier.clip(shape).background(if (on) FGold.copy(alpha = .09f) else Color.White.copy(alpha = .06f))
                        .then(if (on) Modifier.border(1.2.dp, FGold.copy(alpha = .5f), shape) else Modifier)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.RadioButton) { felt = i; onFelt(i) }.wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
    }
    if (canAgain) UnrotGoldButton(stringResource(R.string.fp_another, minutes), Modifier.fillMaxWidth(), onClick = onAgain)
    Text(stringResource(R.string.fp_back_today), style = MaterialTheme.typography.labelLarge, color = if (canAgain) FMut else FGold,
        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onHome).wrapContentHeight(Alignment.CenterVertically).padding(horizontal = 16.dp, vertical = 10.dp))
    Spacer(Modifier.height(2.dp))
}
