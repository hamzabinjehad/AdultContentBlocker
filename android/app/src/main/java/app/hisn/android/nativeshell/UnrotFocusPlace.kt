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
import app.hisn.core.FocusPlan
import androidx.compose.foundation.verticalScroll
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
                try {
                    if (track.write(pcm, 0, n) == n) {
                        track.play()
                        Thread.sleep(2600)
                    }
                } finally {
                    track.release()
                }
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
                var written = 0
                while (written < buf.size) {
                    val count = track.write(buf, written, buf.size - written)
                    check(count > 0) { "Focus audio output stopped" }
                    written += count
                }
                if (fade && gain < .004f) synchronized(this) { if (fade) { kind = OFF; fade = false } }
            }
        } finally {
            runCatching { track.pause(); track.flush() }
            track.release()
        }
    }
}

private enum class FocusPhase { Pick, Breath, Run, Firm, Done, Week }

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

/*
 * Focus, unlimited (design/unlure-focus-unlimited-2026-12-07/BUILD.md): four stones (25 · 50 · 90 ·
 * ∞) with an exact length on a long press, rounds, what closes, how hard it is to leave and what
 * it is for; one breath with the gold flower; the plant growing in the ring; a Firm or emergency
 * wait; "Still here?" for ∞; an end card with a note and Save; the week. The session is
 * FocusSession, its rules FocusPlan.
 */
@Composable
internal fun UnrotFocusPlace(state: HisnState, onHome: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val prefs = remember { context.getSharedPreferences(FOCUS_PREFS, Context.MODE_PRIVATE) }
    // Installed feed apps are read off the main thread; null until then.
    val feedsOrNull by produceState<List<String>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { FeedHistories.feedApps(context, state) }.getOrDefault(emptySet()).sorted() }
    }
    val feeds = feedsOrNull ?: emptyList()
    val running = remember { FocusSession.active(context) }
    var phase by rememberSaveable(stateSaver = FocusPhaseSaver) { mutableStateOf(if (running) FocusPhase.Run else FocusPhase.Pick) }

    // The choices, remembered for next time.
    var kindName by rememberSaveable { mutableStateOf(prefs.getString("ffKind", FocusPlan.Kind.MINUTES.name)!!) }
    var minutes by rememberSaveable { mutableIntStateOf(FocusPlan.clampMinutes(prefs.getInt("focusMinutes", 25))) }
    var rounds by rememberSaveable { mutableStateOf(prefs.getBoolean("ffRounds", false)) }
    var strengthName by rememberSaveable { mutableStateOf(prefs.getString("ffStrength", FocusPlan.Strength.GENTLE.name)!!) }
    var closesName by rememberSaveable { mutableStateOf(prefs.getString("ffCloses", FocusPlan.Closes.FEEDS.name)!!) }
    var why by rememberSaveable { mutableStateOf(prefs.getString("ffWhy", "")!!) }
    var myList by remember { mutableStateOf(prefs.getStringSet("ffList", emptySet())!!.toSet()) }
    val kind = FocusPlan.parse(FocusPlan.Kind::class.java, kindName, FocusPlan.Kind.MINUTES)
    val strength = FocusPlan.parse(FocusPlan.Strength::class.java, strengthName, FocusPlan.Strength.GENTLE)
    val closes = FocusPlan.parse(FocusPlan.Closes::class.java, closesName, FocusPlan.Closes.FEEDS)
    val planKind = if (rounds) FocusPlan.Kind.ROUNDS else kind

    var draftMinutes by rememberSaveable { mutableIntStateOf(minutes) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    // The Plus lock a touch ran into, shown as one short sheet (UnrotPlusKey.kt).
    var keyFor by remember { mutableStateOf<app.hisn.core.PlusGate.Feature?>(null) }
    var presets by remember { mutableStateOf(FocusSession.presets(context)) }
    var log by remember { mutableStateOf(FocusSession.log(context)) }

    // The running session, read once a second.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val soundLocked = remember(UnrotPlus.version.intValue) { PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.FOCUS_SOUND) }
    var sound by remember(soundLocked) { mutableIntStateOf(if (soundLocked) FocusSound.OFF else prefs.getInt("focusSound", FocusSound.RAIN)) }
    var volume by remember { mutableFloatStateOf(prefs.getFloat("focusVolume", .5f)) }
    var soundSheet by remember { mutableStateOf(false) }
    var hint by remember { mutableIntStateOf(if (prefs.getBoolean("focusHints", false)) 3 else 0) }

    // The Firm or emergency wait.
    var waitStart by rememberSaveable { mutableLongStateOf(0L) }
    var emergency by rememberSaveable { mutableStateOf(false) }
    var reason by rememberSaveable { mutableIntStateOf(-1) }

    // The end card.
    var doneRecord by rememberSaveable { mutableStateOf<String?>(null) }
    var doneAuto by rememberSaveable { mutableStateOf(false) }

    fun packagesFor(c: FocusPlan.Closes): Set<String> = when (c) {
        FocusPlan.Closes.FEEDS -> feeds.toSet()
        FocusPlan.Closes.ALL -> runCatching { app.hisn.android.FocusApps.allButBasics(context) }.getOrDefault(emptySet())
        FocusPlan.Closes.LIST -> myList
    }

    fun begin(k: FocusPlan.Kind = planKind, m: Int = minutes, s: FocusPlan.Strength = strength, c: FocusPlan.Closes = closes, w: String = why) {
        // Presets and the breathing countdown also reach this path.
        if (!state.guardReady) {
            phase = FocusPhase.Pick
            android.widget.Toast.makeText(context, context.getString(
                if (state.apps.on) R.string.attention_guard_disconnected else R.string.focus_needs_access
            ), android.widget.Toast.LENGTH_LONG).show()
            return
        }
        if (FocusSession.active(context)) {
            phase = FocusPhase.Run
            return
        }
        val apps = packagesFor(c)
        if (!app.hisn.android.FocusSession.startPlan(context, k, m, s, c, w, apps)) {
            android.widget.Toast.makeText(context, context.getString(R.string.focus_no_apps), android.widget.Toast.LENGTH_SHORT).show()
            phase = FocusPhase.Pick; return
        }
        prefs.edit().putString("ffKind", if (k == FocusPlan.Kind.ROUNDS) kindName else k.name).putBoolean("ffRounds", k == FocusPlan.Kind.ROUNDS)
            .putInt("focusMinutes", m).putString("ffStrength", s.name).putString("ffCloses", c.name).putString("ffWhy", w).apply()
        now = System.currentTimeMillis()
        PlusKeys.focusStarted(context)
        haptics.confirm(); if (sound != FocusSound.OFF) FocusSound.bell(660f); phase = FocusPhase.Run
    }
    /** True when this focus needs Plus: the key sheet opens instead of the session. */
    fun stopped(k: FocusPlan.Kind = planKind, m: Int = minutes, c: FocusPlan.Closes = closes): Boolean {
        val need = PlusKeys.focusNeeds(context, k, m, c) ?: return false
        haptics.tap(); keyFor = need; return true
    }
    fun go() { if (stopped()) return; if (reduce) begin() else { haptics.confirm(); phase = FocusPhase.Breath } }
    fun end(early: Boolean, auto: Boolean = false) {
        if (phase != FocusPhase.Run && phase != FocusPhase.Firm) return
        val entry = FocusSession.finish(context, early)
        doneRecord = entry.encode(); doneAuto = auto
        log = FocusSession.log(context)
        FocusSound.stop(); if (sound != FocusSound.OFF) FocusSound.bell(if (early) 440f else 880f)
        prefs.edit().putLong("focusLastKept", entry.focusedMs).putInt("focusLastFelt", -1).apply()
        haptics.confirm(); phase = FocusPhase.Done
    }
    fun leave() {
        when (FocusSession.strength(context)) {
            FocusPlan.Strength.GENTLE -> end(true)
            FocusPlan.Strength.FIRM -> { emergency = false; reason = -1; waitStart = System.currentTimeMillis(); phase = FocusPhase.Firm }
            FocusPlan.Strength.LOCKED -> haptics.tap()
        }
    }

    // A session that ran out by itself while this screen was closed still reaches the week.
    LaunchedEffect(Unit) {
        // Restored Run/Firm already has an expiry handler. Never consume its record twice.
        if (phase != FocusPhase.Run && phase != FocusPhase.Firm && !running && FocusSession.endedUnlogged(context)) {
            FocusSession.finish(context, false)
            log = FocusSession.log(context)
        }
    }
    // The clock: once a second while a session runs or a wait counts down.
    LaunchedEffect(phase) {
        while (phase == FocusPhase.Run || phase == FocusPhase.Firm) {
            now = System.currentTimeMillis()
            if (!FocusSession.active(context)) { end(false, auto = FocusSession.kind(context) == FocusPlan.Kind.OPEN); break }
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
            AnimatedContent(targetState = phase, transitionSpec = { fadeIn(tween(if (reduce) 0 else 450)) togetherWith fadeOut(tween(if (reduce) 0 else 200)) }, label = "focus") { at ->
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp).padding(top = 20.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (at) {
                        FocusPhase.Pick -> PickPage(
                            state, feeds, feedsOrNull != null, planKind, kind, minutes, rounds, strength, closes, why, myList.size, presets, log,
                            prefs.getLong("focusLastKept", 0L), prefs.getInt("focusLastFelt", -1),
                            onStone = { k, m -> haptics.tap(); kindName = k.name; minutes = m; rounds = false },
                            onExact = { m -> haptics.tap(); draftMinutes = m; sheet = "dial" },
                            onRounds = { haptics.tap(); rounds = !rounds },
                            onSheet = { haptics.tap(); sheet = it },
                            onRemovePreset = { name ->
                                FocusSession.removePreset(context, name)
                                presets = FocusSession.presets(context)
                            },
                            onPreset = { p ->
                                if (!state.guardReady) {
                                    if (state.apps.on) state.openPermission("accessibility") else state.apps.set(true)
                                    return@PickPage
                                }
                                if (stopped(p.kind, p.minutes, p.closes)) return@PickPage
                                why = p.intention ?: p.name.takeIf { name -> FocusWhys.any { it.first == name } }.orEmpty()
                                kindName = if (p.kind == FocusPlan.Kind.ROUNDS) kindName else p.kind.name; rounds = p.kind == FocusPlan.Kind.ROUNDS
                                minutes = p.minutes; strengthName = p.strength.name; closesName = p.closes.name
                                if (reduce) begin(p.kind, p.minutes, p.strength, p.closes, why) else { haptics.confirm(); phase = FocusPhase.Breath }
                            },
                            onWeek = { haptics.tap(); phase = FocusPhase.Week },
                            onStart = { go() }
                        )
                        FocusPhase.Breath -> BreathPage(onDone = { begin() })
                        FocusPhase.Run -> RunPage(now, sound, 3,
                            onSound = { haptics.tap(); soundSheet = true },
                            onLeave = { leave() },
                            onEmergency = { haptics.tap(); sheet = "emerg" },
                            onAdd = { haptics.tap(); FocusSession.addFive(context); now = System.currentTimeMillis() },
                            onBreak = { haptics.tap(); if (FocusSession.onBreak(context)) FocusSession.endBreak(context) else FocusSession.takeBreak(context); now = System.currentTimeMillis() },
                            onStill = { haptics.confirm(); FocusSession.stillHere(context); now = System.currentTimeMillis() },
                            onEndHere = { leave() },
                            onHint = { haptics.tap(); hint++; if (hint >= 3) prefs.edit().putBoolean("focusHints", true).apply() }
                        )
                        FocusPhase.Firm -> {
                            val total = if (emergency) FocusPlan.EMERGENCY_WAIT else FocusPlan.FIRM_WAIT
                            FirmPage(emergency, (total - (now - waitStart)).coerceAtLeast(0L), total, reason, onReason = { reason = it },
                                onStay = { haptics.confirm(); phase = FocusPhase.Run },
                                onStop = { if (FocusPlan.canLeave(FocusSession.strength(context), now - waitStart, emergency)) end(true) })
                        }
                        FocusPhase.Done -> {
                            val entry = remember(doneRecord) { FocusPlan.Entry.decode(doneRecord) }
                            if (entry == null) {
                                LaunchedEffect(Unit) { phase = FocusPhase.Pick }
                                return@Column
                            }
                            var naming by rememberSaveable(doneRecord) { mutableStateOf(false) }
                            var saved by rememberSaveable(doneRecord) { mutableStateOf(false) }
                            if (naming) {
                                val suggestion = if (entry.intention.isEmpty()) stringResource(R.string.ff_focus_name) else whyLabel(entry.intention)
                                PresetNameDialog(suggestion, presets, onSave = { name ->
                                    FocusSession.savePreset(context, FocusPlan.Preset(name, entry.kind, entry.minutes, entry.strength, closes, entry.intention))
                                    presets = FocusSession.presets(context)
                                    naming = false
                                    saved = true
                                    haptics.confirm()
                                    android.widget.Toast.makeText(context, context.getString(R.string.ff_saved), android.widget.Toast.LENGTH_SHORT).show()
                                }, onDismiss = { naming = false })
                            }
                            val weekMs = FocusPlan.week(log, weekDays()).sum()
                            FocusDonePage(entry, doneAuto, weekMs, canSave = !saved,
                                onNote = { FocusSession.noteLast(context, it); log = FocusSession.log(context) },
                                onFelt = { prefs.edit().putInt("focusLastFelt", it).apply() },
                                onSave = {
                                    if (PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.FOCUS_PRESET, presets.size)) { haptics.tap(); keyFor = app.hisn.core.PlusGate.Feature.FOCUS_PRESET; return@FocusDonePage }
                                    naming = true
                                },
                                onAgain = { go() },
                                onHome = onHome)
                        }
                        FocusPhase.Week -> FocusWeekPage(log, onBack = { haptics.tap(); phase = FocusPhase.Pick })
                    }
                }
            }
            // The first time, one hint per page, and only for the movement that is not a plain button (UnrotCoach.kt).
            if (phase == FocusPhase.Run && !soundSheet && FocusSession.strength(context) != FocusPlan.Strength.LOCKED) UnrotCoach("focus-run", listOf(
                CoachHint("focus-leave", R.string.fp_hint3, R.string.fp_hint3_body, CoachMove.Hold)))
        }
    }

    when (sheet) {
        "closes" -> ClosesSheet(closes, myList.size, onPick = {
            haptics.tap()
            if (it != FocusPlan.Closes.FEEDS && PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.FOCUS_CLOSES)) { sheet = null; keyFor = app.hisn.core.PlusGate.Feature.FOCUS_CLOSES }
            else if (it == FocusPlan.Closes.LIST) sheet = "list" else { closesName = it.name; sheet = null }
        }, onDismiss = { sheet = null })
        "list" -> ListSheet(myList, onDone = {
            myList = it; prefs.edit().putStringSet("ffList", HashSet(it)).apply(); closesName = FocusPlan.Closes.LIST.name; sheet = null
        }, onDismiss = { sheet = null })
        "leave" -> LeaveSheet(strength, onPick = { haptics.tap(); strengthName = it.name; sheet = null }, onDismiss = { sheet = null })
        "why" -> WhySheet(why, onPick = { haptics.tap(); why = it; sheet = null }, onDismiss = { sheet = null })
        "dial" -> DialSheet(draftMinutes, onUse = { haptics.confirm(); minutes = it; kindName = FocusPlan.Kind.MINUTES.name; rounds = false; sheet = null }, onDismiss = { sheet = null })
        "emerg" -> EmergencySheet(onStart = {
            haptics.confirm(); emergency = true; reason = -1; waitStart = System.currentTimeMillis(); sheet = null; phase = FocusPhase.Firm
        }, onDismiss = { sheet = null })
    }

    PlusKeySheet(keyFor) { keyFor = null }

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
                                    haptics.tap()
                                    if (k != FocusSound.OFF && soundLocked) { soundSheet = false; keyFor = app.hisn.core.PlusGate.Feature.FOCUS_SOUND; return@clickable }
                                    sound = k; prefs.edit().putInt("focusSound", k).apply()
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


/** This week's day keys, Monday first. */
internal fun weekDays(): List<String> {
    val today = java.time.LocalDate.now()
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    return (0..6).map { monday.plusDays(it.toLong()).toString() }
}

// ── the way in: four stones and three choices ──

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.PickPage(
    state: HisnState, feeds: List<String>, appsLoaded: Boolean, planKind: FocusPlan.Kind, kind: FocusPlan.Kind, minutes: Int, rounds: Boolean,
    strength: FocusPlan.Strength, closes: FocusPlan.Closes, why: String, listCount: Int, presets: List<FocusPlan.Preset>, log: List<FocusPlan.Entry>,
    lastKeptMs: Long, lastFelt: Int,
    onStone: (FocusPlan.Kind, Int) -> Unit, onExact: (Int) -> Unit, onRounds: () -> Unit, onSheet: (String) -> Unit,
    onPreset: (FocusPlan.Preset) -> Unit, onRemovePreset: (String) -> Unit, onWeek: () -> Unit, onStart: () -> Unit
) {
    val context = LocalContext.current
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
    Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        if (presets.isNotEmpty()) { FocusPresetsRow(presets, onPreset, onRemovePreset); Spacer(Modifier.height(8.dp)) }
        val days = remember(log) { weekDays() }
        val weekMs = remember(log) { FocusPlan.week(log, days).sum() }
        if (log.isNotEmpty()) FocusWeekRow(weekMs, log.count { it.day in days }, onWeek)
        Title(stringResource(R.string.focus_title))
        val plusCheck = UnrotPlus.version.intValue
        val freeTo = remember(plusCheck) { if (PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.FOCUS_LENGTH, FocusPlan.MAX_MINUTES)) app.hisn.core.PlusGate.FREE_FOCUS_MINUTES else null }
        val openLocked = remember(plusCheck) { PlusKeys.locked(context, app.hisn.core.PlusGate.Feature.FOCUS_OPEN) }
        val timed = planKind == FocusPlan.Kind.MINUTES
        FocusRingDial(if (timed) minutes else FocusPlan.MIN_MINUTES, freeTo, Modifier.padding(top = 4.dp), onChange = { onStone(FocusPlan.Kind.MINUTES, it) }) {
            Image(painterResource(R.drawable.unrot_glass_seed), contentDescription = null, modifier = Modifier.size(128.dp).jarFade())
        }
        Text(lengthName(planKind, minutes), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp, fontWeight = FontWeight.Normal), color = FInk,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        FocusStones(kind, minutes, rounds, onPick = onStone, onExact = onExact, keyed = { m -> if (m == 0) openLocked else freeTo != null && m > freeTo })
        androidx.compose.material3.TextButton(onClick = { onExact(minutes) }) {
            Text(stringResource(R.string.ff_exact), color = FGold)
        }
        FocusSwitchRow(stringResource(R.string.ff_rounds), rounds, onRounds)
        Spacer(Modifier.height(4.dp))
        FocusOptions {
            FocusOptionRow(closesArt(closes), stringResource(R.string.ff_closes), when (closes) {
                FocusPlan.Closes.FEEDS -> if (feeds.size > 3) "+${feeds.size - 3}" else stringResource(R.string.ff_feeds)
                FocusPlan.Closes.ALL -> stringResource(R.string.ff_all_short)
                FocusPlan.Closes.LIST -> stringResource(R.string.ff_chosen, listCount)
            }, onClick = { onSheet("closes") }, tiles = if (closes == FocusPlan.Closes.FEEDS) feeds else emptyList())
            FocusDivider()
            FocusOptionRow(leaveArt(strength), stringResource(R.string.ff_leave), leaveName(strength), onClick = { onSheet("leave") })
            FocusDivider()
            FocusOptionRow(whyArt(why), stringResource(R.string.ff_for), whyLabel(why), onClick = { onSheet("why") })
        }
    }
    }
    Spacer(Modifier.height(12.dp))
    when {
        !state.guardReady -> {
            Text(stringResource(if (state.apps.on) R.string.attention_guard_disconnected else R.string.focus_needs_access), style = MaterialTheme.typography.bodyMedium, color = FMut, textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 10.dp))
            UnrotGoldButton(stringResource(if (state.apps.on) R.string.setup_open_settings else R.string.focus_turn_on)) {
                if (state.apps.on) state.openPermission("accessibility") else state.apps.set(true)
            }
        }
        !appsLoaded -> UnrotGoldButton(stringResource(R.string.loading_label), enabled = false) {}
        closes == FocusPlan.Closes.LIST && listCount == 0 ->
            UnrotGoldButton(stringResource(R.string.ff_list_title)) { onSheet("list") }
        closes == FocusPlan.Closes.FEEDS && feeds.isEmpty() -> Text(stringResource(R.string.focus_no_apps), style = MaterialTheme.typography.bodyMedium, color = FMut, textAlign = TextAlign.Center)
        else -> {
            UnrotGoldButton(stringResource(R.string.ff_start), Modifier.fillMaxWidth().coachTarget("focus-start"), onClick = onStart)
            val previewTime by produceState(System.currentTimeMillis(), planKind) {
                while (planKind != FocusPlan.Kind.OPEN) {
                    val current = System.currentTimeMillis()
                    value = current
                    delay(FocusPlan.MINUTE - current % FocusPlan.MINUTE)
                }
            }
            val sub = when {
                planKind == FocusPlan.Kind.OPEN && strength == FocusPlan.Strength.LOCKED -> stringResource(R.string.ff_locked_12)
                planKind == FocusPlan.Kind.OPEN -> stringResource(R.string.ff_runs_open)
                else -> stringResource(R.string.ff_ends_at, hhmm(context, previewTime + FocusPlan.firstLength(planKind, minutes, strength)))
            }
            val last = if (lastKeptMs >= 60_000L) stringResource(when (lastFelt) { 0 -> R.string.fp_last_yes; 1 -> R.string.fp_last_little; 2 -> R.string.fp_last_not; else -> R.string.fp_last }, Wins.short(lastKeptMs)) else null
            Text(sub, style = MaterialTheme.typography.bodySmall, color = FGold.copy(alpha = .85f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            if (last != null) Text(last, style = MaterialTheme.typography.bodySmall, color = FMut.copy(alpha = .75f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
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
    now: Long, sound: Int, hint: Int,
    onSound: () -> Unit, onLeave: () -> Unit, onEmergency: () -> Unit, onAdd: () -> Unit, onBreak: () -> Unit,
    onStill: () -> Unit, onEndHere: () -> Unit, onHint: () -> Unit
) {
    val context = LocalContext.current
    val reduce = LocalReduceMotion.current
    val kind = FocusSession.kind(context)
    val strength = FocusSession.strength(context)
    val start = FocusSession.start(context)
    val until = FocusSession.until(context)
    val focused = FocusSession.focused(context)
    val breakLeft = if (kind == FocusPlan.Kind.ROUNDS) FocusPlan.roundBreakLeft(start, now) else FocusSession.breakLeft(context)
    val resting = breakLeft > 0L
    val up = FocusPlan.countsUp(kind, strength)
    val why = FocusSession.why(context)
    val pulls = FocusSession.pulls(context)
    val passLeft = FocusSession.passLeft(context)
    val closesLine = when (FocusSession.closes(context)) {
        FocusPlan.Closes.FEEDS -> stringResource(R.string.fp_closed)
        FocusPlan.Closes.ALL -> stringResource(R.string.ff_closed_line, stringResource(R.string.ff_all_short))
        FocusPlan.Closes.LIST -> stringResource(R.string.ff_closed_line, stringResource(R.string.ff_list))
    }
    val top = when {
        resting -> stringResource(R.string.ff_break_line)
        kind == FocusPlan.Kind.ROUNDS -> stringResource(R.string.ff_round, FocusPlan.round(start, now)) + (if (why.isNotEmpty()) " · " + whyLabel(why) else "")
        else -> closesLine + (if (why.isNotEmpty()) " · " + whyLabel(why) else "") + (if (!up) " · " + stringResource(R.string.ff_until, hhmm(context, until)) else "")
    }
    Text(top, style = MaterialTheme.typography.bodyMedium, color = FMut, textAlign = TextAlign.Center)
    Text(
        clockText(when { resting -> breakLeft; up -> focused; else -> until - now }),
        style = MaterialTheme.typography.displayLarge.storySerif().copy(fontSize = 62.sp, fontWeight = FontWeight.Normal, letterSpacing = (-1.5).sp,
            fontFeatureSettings = "tnum"), color = if (resting) Color(0xFF8FB3A0) else FInk
    )
    val part = when {
        resting -> breakLeft / FocusPlan.BREAK.toFloat()
        up -> (focused % FocusPlan.BEAD) / FocusPlan.BEAD.toFloat()
        else -> ((now - start).toFloat() / (until - start).coerceAtLeast(1L)).coerceIn(0f, 1f)
    }
    val ring = grow(if (up || resting) part else 1f - part)
    val lift = breath()
    val stage = FocusPlan.jarStage(focused)
    FocusBeads(FocusPlan.beads(focused), if (kind == FocusPlan.Kind.ROUNDS) 4 else 4)
    Row(Modifier.padding(top = 6.dp).height(26.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (pulls > 0) FocusPill(pluralStringResource(R.plurals.ff_pulls, pulls, pulls))
        if (passLeft > 0) FocusPill(stringResource(R.string.ff_pass_running, clockText(passLeft)))
    }
    val asks = FocusPlan.asksStillHere(kind, strength, until, now)
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(280.dp).coachTarget("focus-ring").drawBehind {
            val w = 5.dp.toPx(); val r = size.minDimension / 2f - w
            val tint = if (resting) Color(0xFF8FB3A0) else FGold
            drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = .14f + .05f * lift), Color.Transparent), radius = r * 1.15f), r * 1.15f)
            drawCircle(Color.White.copy(alpha = .08f), r, style = Stroke(w))
            drawArc(if (resting) Brush.sweepGradient(listOf(tint, tint)) else Brush.sweepGradient(listOf(FGoldLo, FGoldHi, FGold, FGoldLo), center), -90f,
                360f * ring.coerceIn(.004f, 1f), false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round))
            if (!reduce) for (i in 0 until 7) {
                val k = (lift * .5f + i * .143f) % 1f
                drawCircle(FGoldHi.copy(alpha = (if (k < .15f) k * 5f else 1f - k).coerceIn(0f, .7f)), 1.6.dp.toPx(),
                    Offset(size.width * (.26f + i * .08f), size.height * (.72f - .42f * k)))
            }
        }, contentAlignment = Alignment.Center) {
            AnimatedContent(targetState = stage, transitionSpec = { fadeIn(tween(900)) togetherWith fadeOut(tween(500)) }, label = "plant") { st ->
                Image(painterResource(glassArt(when (st) { 0 -> 0; 1 -> 3; else -> 6 })), contentDescription = null,
                    modifier = Modifier.size(244.dp).graphicsLayer { translationY = -5.dp.toPx() * lift; if (resting) alpha = .75f }.jarFade())
            }
        }
        if (asks) Box(Modifier.align(Alignment.BottomCenter)) { StillHereCard(focused, onStill, onEndHere) }
        else if (hint in 0..2) {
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
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top) {
        Tool(R.drawable.unrot_3d_wave, stringResource(when (sound) {
            FocusSound.RAIN -> R.string.fp_rain; FocusSound.WIND -> R.string.fp_wind; FocusSound.HUM -> R.string.fp_hum; else -> R.string.fp_silence
        }), dim = sound == FocusSound.OFF, key = "focus-sound", onClick = onSound)
        Box(Modifier.weight(1f).coachTarget("focus-leave"), contentAlignment = Alignment.TopCenter) {
            if (strength == FocusPlan.Strength.LOCKED) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) { Image(painterResource(R.drawable.unrot_3d_lock), contentDescription = null, modifier = Modifier.size(44.dp)) }
                Text(stringResource(R.string.ff_locked_btn), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = FMut, modifier = Modifier.padding(top = 4.dp))
            } else HoldButton(R.drawable.unrot_3d_hand, stringResource(R.string.fp_hold_leave), onLeave)
        }
        when {
            kind == FocusPlan.Kind.OPEN ->
                Tool(if (resting) R.drawable.unrot_3d_sun else R.drawable.unrot_3d_moon, stringResource(if (resting) R.string.ff_back else R.string.ff_break), dim = false, onClick = onBreak)
            kind == FocusPlan.Kind.MINUTES && until + 5 * FocusPlan.MINUTE - start <= FocusPlan.LONGEST ->
                Tool(R.drawable.unrot_3d_hourglass, stringResource(R.string.fp_add5), dim = false, onClick = onAdd)
            else -> Spacer(Modifier.weight(1f))
        }
    }
    if (strength == FocusPlan.Strength.LOCKED) UnrotTextLink(stringResource(R.string.ff_emergency), onEmergency)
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

