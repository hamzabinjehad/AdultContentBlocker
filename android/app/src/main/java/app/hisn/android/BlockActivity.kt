package app.hisn.android

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import app.hisn.android.nativeshell.Wins
import app.hisn.android.nativeshell.whyLabel
import app.hisn.android.nativeshell.UnrotStoneButton
import app.hisn.android.nativeshell.UnrotLines
import app.hisn.android.nativeshell.MomentBookLine
import app.hisn.android.nativeshell.UnrotGoldButton
import app.hisn.android.nativeshell.ShieldInRing
import app.hisn.android.nativeshell.arabicDigitsContext
import app.hisn.android.nativeshell.HisnBlockMoment
import app.hisn.android.nativeshell.ia

import app.hisn.android.nativeshell.UnrotAnswers
import app.hisn.android.nativeshell.CpInsteadGrid
import app.hisn.android.nativeshell.CpInsteadSession
import app.hisn.android.nativeshell.CpNote
import app.hisn.android.nativeshell.CpNoteReplay
import app.hisn.android.nativeshell.CpNotebook
import app.hisn.android.nativeshell.cpInsteadPicks
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hisn.android.nativeshell.AppIcon
import app.hisn.android.nativeshell.HisnTheme
import app.hisn.android.nativeshell.SystemBars
import app.hisn.android.nativeshell.appLabel
import app.hisn.android.nativeshell.storySerif
import app.hisn.android.nativeshell.unrotBackdrop
import app.hisn.android.nativeshell.Float3D
import app.hisn.android.nativeshell.popIn
import app.hisn.android.nativeshell.riseIn
import app.hisn.android.nativeshell.LocalReduceMotion
import app.hisn.android.nativeshell.systemReduceMotion
import app.hisn.android.nativeshell.rememberHisnHaptics
import app.hisn.core.ShortVideoSurfaces

/**
 * Unrot's block screen, shown after app protection has already left the feed, app or page.
 *
 * It answers the three things people need in that second, in this order: what was closed and
 * why ("Reels are closed"), what still works ("the rest of Instagram still works" / "opens again
 * at 07:00"), and the way out. The way out is the big button: in the one sec field study the clear
 * option to walk away did the most. Their own note sits in between, and "Breathe first" opens the
 * breathing pause for when the pull is strong. For a closed feed inside a bigger app there is a
 * way back to the rest of that app, so a blocked Reel never costs someone their messages.
 *
 * The Islamic edition draws the same reasons as the Hisn mockup's moments; see HisnBlockMoment.
 */
class BlockActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(arabicDigitsContext(newBase))
    }

    private enum class Reason { FEED, WHOLE_FEED, LIMIT, QUIET, FOCUS, APP, PAGE_WORD, PAGE_VISUAL }

    private var preview = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Prayer calm (Islamic edition): the phone is quiet for the prayer, so this page shows the
        // prayer instead of a rule. "I prayed" marks it on Home; either answer ends this window.
        val prayer = PrayerCalm.currentPrayer(this)
        if (intent.getBooleanExtra("prayer", false) && prayer >= 0) {
            setContent {
                HisnTheme(darkTheme = isSystemInDarkTheme()) {
                    app.hisn.android.nativeshell.PrayerCalmPage(prayer, PrayerCalm.minutesLeft(this),
                        onPrayed = {
                            val today = java.time.LocalDate.now()
                            if (app.hisn.android.nativeshell.HisnPrayers.prayed(this, today) and (1 shl prayer) == 0) {
                                app.hisn.android.nativeshell.HisnPrayers.togglePrayed(this, prayer, today)
                            }
                            PrayerCalm.release(this); finish()
                        },
                        onUrgent = { PrayerCalm.release(this); finish() })
                }
            }
            return
        }
        // A preview from You (see how your reason greets you) counts nothing: no crack, no walk-away, no block.
        preview = intent.getBooleanExtra("preview", false)
        if (savedInstanceState == null && !preview) StepIns.record(this, StepIns.CLOSED)
        // Only an installed app is named: an unknown package would show as a raw ID.
        val raw = intent.getStringExtra("app")?.takeIf { it.isNotEmpty() && it != packageName }
        val app = raw?.takeIf { packageManager.getLaunchIntentForPackage(it) != null }
        val reason = when {
            intent.getBooleanExtra("shortvideo", false) ->
                if (raw != null && ShortVideoSurfaces.wholeApp(raw)) Reason.WHOLE_FEED else Reason.FEED
            intent.getBooleanExtra("focus", false) -> Reason.FOCUS
            intent.getBooleanExtra("schedule", false) -> Reason.QUIET
            intent.getBooleanExtra("limit", false) -> Reason.LIMIT
            intent.getBooleanExtra("visual", false) -> Reason.PAGE_VISUAL
            intent.getBooleanExtra("word", false) -> Reason.PAGE_WORD
            else -> Reason.APP
        }
        if (savedInstanceState == null && !preview && (reason == Reason.PAGE_VISUAL || reason == Reason.PAGE_WORD)) {
            StepIns.record(this, StepIns.ADULT)
            GlassMoments.cracked(this)
        }
        // A rotation is the same block: count it once, like every other pause screen.
        val tally = PauseCount.record(this, savedInstanceState == null && !preview).count
        val profile = PersonalStore(this).profile()
        val note = if (profile.hasReason()) PersonalStore.reasonLabel(this, profile) else ""
        val label = app?.let { appLabel(this, it) }
        val reopens = quietEnd()
        val theme = getSharedPreferences("hisn-native", MODE_PRIVATE).getString("ui.theme", "system")
        setContent {
            // Unlure is dark only (owner, 11 Dec); the Islamic edition keeps its own choice.
            val dark = if (!Edition.islamic) true else when (theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            HisnTheme(darkTheme = dark) {
              androidx.compose.runtime.CompositionLocalProvider(
                  LocalReduceMotion provides systemReduceMotion(this@BlockActivity)
              ) {
                SystemBars(dark)
                BackHandler(onBack = ::goHome)
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    // A Surface sets the text colour for light and dark, not just the background.
                    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
                        BlockPage(reason, raw, app, label, note, tally, reopens)
                    }
                    // Unlure: the first hard moment of the day plays the note word by word, over the page
                    // (UnrotIdeasNote.kt); after it, the page shows the note as the notebook.
                    var replay by androidx.compose.runtime.saveable.rememberSaveable {
                        androidx.compose.runtime.mutableStateOf(!Edition.islamic && CpNote.takeReplay(this@BlockActivity, note))
                    }
                    if (replay) CpNoteReplay(note, androidx.compose.runtime.remember {
                        CpNote.writtenDay(this@BlockActivity)
                    }) { replay = false }
                }
              }
            }
        }
        if (savedInstanceState == null && !preview) ShieldMoments.mark(raw)
    }

    /** When quiet hours end, as "07:00", from the saved schedule; null when unreadable. */
    private fun quietEnd(): String? = runCatching {
        val schedule = PolicyStore.get(this).snapshot().schedule
        if (!schedule.enabled) null
        else String.format(java.util.Locale.ROOT, "%02d:%02d", schedule.endMinute / 60, schedule.endMinute % 60)
    }.getOrNull()

    @androidx.compose.runtime.Composable
    private fun BlockPage(reason: Reason, feedApp: String?, app: String?, label: String?, note: String, tally: Int, reopens: String?) {
        val colors = MaterialTheme.colorScheme
        val haptics = rememberHisnHaptics()
        val title = when (reason) {
            Reason.FEED -> when (feedApp) {
                "com.google.android.youtube" -> stringResource(R.string.block_shorts_title)
                "com.instagram.android" -> stringResource(R.string.block_reels_title)
                "com.snapchat.android" -> stringResource(R.string.block_spotlight_title)
                else -> stringResource(R.string.block_feed_title)
            }
            Reason.WHOLE_FEED -> stringResource(R.string.block_whole_feed_title, label ?: "TikTok")
            Reason.LIMIT -> if (label != null) stringResource(R.string.block_limit_title, label)
                else stringResource(R.string.block_limit_title_generic)
            Reason.QUIET -> stringResource(R.string.block_quiet_title)
            Reason.FOCUS -> if (!Edition.islamic && label != null) stringResource(R.string.ff_resting, label) else stringResource(R.string.block_focus_title)
            Reason.APP -> if (label != null) stringResource(R.string.block_app_title, label)
                else stringResource(R.string.block_app_title_generic)
            Reason.PAGE_WORD, Reason.PAGE_VISUAL -> stringResource(R.string.block_page_title)
        }
        val body = when (reason) {
            Reason.FEED -> if (label != null) stringResource(R.string.block_feed_rest, label)
                else stringResource(R.string.block_feed_rest_generic)
            Reason.WHOLE_FEED -> stringResource(R.string.block_whole_feed_body)
            Reason.LIMIT -> stringResource(R.string.block_limit_body)
            Reason.QUIET -> if (label != null && reopens != null) stringResource(R.string.block_quiet_body, label, reopens)
                else stringResource(R.string.block_quiet_body_generic)
            Reason.FOCUS -> if (!Edition.islamic && FocusSession.active(this)) {
                // Focus, unlimited: the time already given and what it is for, in the person's own word.
                val inMs = FocusSession.focused(this)
                val why = FocusSession.why(this)
                if (why.isNotEmpty()) stringResource(R.string.ff_into, Wins.short(inMs), whyLabel(why))
                else stringResource(R.string.ff_into_plain, Wins.short(inMs))
            } else {
                val ends = FocusSession.until(androidx.compose.ui.platform.LocalContext.current)
                if (ends > 0L) stringResource(R.string.block_focus_body, java.time.Instant.ofEpochMilli(ends)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalTime()
                    .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")))
                else stringResource(R.string.block_focus_body_generic)
            }
            Reason.APP -> stringResource(R.string.block_app_body)
            Reason.PAGE_WORD -> stringResource(R.string.restriction_word)
            Reason.PAGE_VISUAL -> stringResource(R.string.restriction_visual)
        }
        if (Edition.islamic) {
            // The Hisn mockup's moment: deep with the hadith for a closed page, light for a feed.
            HisnBlockMoment(
                adult = reason == Reason.PAGE_WORD || reason == Reason.PAGE_VISUAL,
                title = title.trimEnd('.'),
                body = if (reason == Reason.APP) ia("You chose to block it. You can change that in Tools.", "أنت اخترت حجبه، ويمكنك تغيير ذلك من الأدوات.") else body,
                note = note, tally = tally,
                restLabel = if (reason == Reason.FEED && app != null) label else null,
                onHome = { haptics.confirm(); goHome() },
                onBreathe = {
                    haptics.tap()
                    startActivity(PauseEntry.intent(this@BlockActivity).putExtra(BreatheActivity.EXTRA_QUICK, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    finish()
                },
                onRest = if (reason == Reason.FEED && app != null && label != null) ({ haptics.tap(); openRest(app) }) else null
            )
            return
        }
        // Unlure: an "instead" pick started from this page runs on its own calm page (UnrotIdeasInstead.kt).
        val picks = cpInsteadPicks()
        var session by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
        picks.firstOrNull { it.key == session }?.let { running ->
            CpInsteadSession(running, onClose = { session = null })
            return
        }
        Column(
            Modifier
                .fillMaxSize()
                .then(if (!Edition.islamic) Modifier.unrotBackdrop() else Modifier.background(colors.background))
                .safeDrawingPadding()
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(Modifier.height(20.dp))
                // Premium: the reason as a large 3D object, the app's own icon as a badge on it.
                val art = if (!Edition.islamic) when (reason) {
                    Reason.FEED, Reason.WHOLE_FEED -> R.drawable.unrot_3d_mobile
                    Reason.LIMIT -> R.drawable.unrot_3d_battery
                    Reason.QUIET -> R.drawable.unrot_3d_moon
                    Reason.FOCUS -> R.drawable.unrot_3d_target
                    Reason.APP -> R.drawable.unrot_3d_lock
                    Reason.PAGE_WORD, Reason.PAGE_VISUAL -> R.drawable.unrot_3d_shield
                } else null
                val adultPage = reason == Reason.PAGE_WORD || reason == Reason.PAGE_VISUAL
                if (adultPage) {
                    // an adult page that stayed closed: the shield whole in its gold ring
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().popIn(), contentAlignment = androidx.compose.ui.Alignment.Center) { ShieldInRing() }
                } else if (art != null) {
                    androidx.compose.foundation.layout.Box(Modifier.popIn().size(112.dp)) {
                        Float3D(art, 104.dp)
                        if (app != null) androidx.compose.foundation.layout.Box(Modifier.align(androidx.compose.ui.Alignment.BottomEnd)) {
                            AppIcon(app, size = 38.dp)
                        }
                    }
                } else if (app != null) androidx.compose.foundation.layout.Box(Modifier.popIn()) { AppIcon(app, size = 64.dp) }
                Text(
                    title,
                    style = MaterialTheme.typography.displaySmall.storySerif(),
                    modifier = Modifier.riseIn(1).semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    }
                )
                Text(body, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                if (note.isNotEmpty()) {
                    // The note as the brass notebook, closed with the name and the day on its plate; a tap opens it.
                    val owner = androidx.compose.runtime.remember { PersonalStore(this@BlockActivity).profile().name }
                    val written = androidx.compose.runtime.remember { CpNote.writtenDay(this@BlockActivity) }
                    androidx.compose.foundation.layout.Box(Modifier.riseIn(2).fillMaxWidth().padding(top = 6.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center) {
                        CpNotebook(owner, note, written, size = 150.dp)
                    }
                }
                val context = androidx.compose.ui.platform.LocalContext.current
                // After an adult page stayed closed, one short line from a book on urges; their own note,
                // when they wrote one, speaks instead.
                if (adultPage && note.isEmpty()) {
                    val line = androidx.compose.runtime.remember { UnrotLines.momentLine(context, "urge") }
                    if (line != null) MomentBookLine(line, Modifier.riseIn(2).padding(top = 6.dp))
                }
                // The person's own answers from setup: how scrolling leaves them, and what they
                // said they would rather do. Only shown when they gave them.
                val feelLine = androidx.compose.runtime.remember { UnrotAnswers.feelLine(context) }
                if (feelLine != null) {
                    Text(feelLine, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                // What they said they would rather do, each one a Start: a calm timed page, not just an intention.
                CpInsteadGrid(picks, Modifier.riseIn(3)) { session = it.key }
                if (tally > 0) {
                    // Today's walk-aways as gold beads (premium pass 5): leaving reads as a win. The newest one pops in.
                    val shown = tally.coerceAtMost(10)
                    val pop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
                    androidx.compose.runtime.LaunchedEffect(Unit) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .45f, stiffness = 300f)) }
                    Row(Modifier.padding(top = 4.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(shown) { i ->
                            val last = i == shown - 1
                            androidx.compose.foundation.layout.Box(
                                Modifier.size(11.dp)
                                    .graphicsLayer { val k = if (last) pop.value else 1f; scaleX = k; scaleY = k }
                                    .drawBehind {
                                        drawCircle(Color(0xFFE7C684).copy(alpha = .22f), size.minDimension * .72f)
                                        drawCircle(Color(0xFFE7C684), size.minDimension / 2)
                                    }
                            )
                        }
                        if (tally > shown) Text("+${tally - shown}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE7C684))
                    }
                    Text(
                        pluralStringResource(R.plurals.block_tally, tally, tally),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                // The pull as a wave that settles over one minute (premium pass 5): an urge rises and passes.
                if (adultPage) UrgeWave(Modifier.riseIn(3).padding(top = 4.dp))
                // Private, so it never feels watched (premium pass 5).
                if (adultPage) Text(stringResource(R.string.checkin_private), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = .7f), modifier = Modifier.padding(top = 2.dp))
            }
            Column(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val breathe = {
                    haptics.tap()
                    startActivity(PauseEntry.intent(this@BlockActivity).putExtra(BreatheActivity.EXTRA_QUICK, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    finish()
                }
                // One gold button: a breath after an adult page, walking away after anything else.
                if (reason == Reason.PAGE_WORD || reason == Reason.PAGE_VISUAL) {
                    UnrotGoldButton(stringResource(R.string.block_breathe), icon = R.drawable.unrot_3d_pause, onClick = breathe)
                    UnrotStoneButton(stringResource(R.string.block_back)) { haptics.confirm(); goHome() }
                } else if (reason == Reason.FOCUS && !Edition.islamic && FocusSession.active(this@BlockActivity)) {
                    // Back to focus counts one pull held; the one 2-minute pass lets this app open without ending the session.
                    UnrotGoldButton(stringResource(R.string.ff_back_focus)) { haptics.confirm(); FocusSession.pullHeld(this@BlockActivity); goHome() }
                    if (app != null && FocusSession.passOffered(this@BlockActivity)) {
                        UnrotStoneButton(stringResource(R.string.ff_pass)) { haptics.tap(); if (FocusSession.usePass(this@BlockActivity, app)) finish() }
                    } else UnrotStoneButton(stringResource(R.string.block_breathe), onClick = breathe)
                } else {
                    UnrotGoldButton(stringResource(R.string.block_back)) { haptics.confirm(); goHome() }
                    UnrotStoneButton(stringResource(R.string.block_breathe), onClick = breathe)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (reason == Reason.FEED && app != null && label != null) {
                        TextButton(onClick = { haptics.tap(); openRest(app) }, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.block_open_rest, label), maxLines = 2)
                        }
                    }
                }
            }
        }
    }

    /** The app's own start screen: its home, never the feed that was just closed. */
    private fun openRest(app: String) {
        val launch = packageManager.getLaunchIntentForPackage(app)
        if (launch != null) runCatching { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        finish()
    }

    private fun goHome() {
        if (preview) { finish(); return }
        runCatching {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }
}

/** A wave that calms over sixty seconds, with the seconds left; then one quiet line that it passed. */
@androidx.compose.runtime.Composable
private fun UrgeWave(modifier: Modifier = Modifier) {
    val reduce = app.hisn.android.nativeshell.LocalReduceMotion.current
    var left by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(60) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (left > 0) { kotlinx.coroutines.delay(1000); left-- } }
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "urge")
    val phase by t.animateFloat(0f, (2 * Math.PI).toFloat(),
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2400, easing = androidx.compose.animation.core.LinearEasing)), label = "ph")
    val calm = left / 60f
    val gold = Color(0xFFE7C684)
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
    val said = if (left > 0) stringResource(R.string.urge_wave_left, left) else stringResource(R.string.urge_wave_done)
    Column(modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = .04f))
        .semantics(mergeDescendants = true) { contentDescription = said }.padding(horizontal = 16.dp, vertical = 12.dp)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(44.dp)) {
            val mid = size.height / 2
            val amp = size.height * .42f * (.08f + .92f * calm)
            val path = androidx.compose.ui.graphics.Path()
            val steps = 64
            for (i in 0..steps) {
                val x = size.width * i / steps
                val y = mid + amp * kotlin.math.sin(i / steps.toFloat() * 4f * Math.PI.toFloat() + if (reduce) 0f else phase)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, gold.copy(alpha = .9f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        Text(said, style = MaterialTheme.typography.bodyMedium, color = if (left > 0) Color.White.copy(alpha = .78f) else gold,
            modifier = Modifier.padding(top = 6.dp))
    }
}

