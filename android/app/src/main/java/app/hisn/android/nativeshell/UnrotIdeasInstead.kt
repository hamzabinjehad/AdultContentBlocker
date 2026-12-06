package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.hisn.android.R
import kotlinx.coroutines.delay

/*
 * Idea 4 (CleanPath study): the "instead" picks from setup (sleep, read, train, see friends, study,
 * make something, go outside, call family, and the person's own words) as cards you can start. Start
 * opens a calm full page: the painted object, a ring that runs down the chosen minutes (5, 10 or 20),
 * one gold Done. "Call family" can also open the phone's dialler, which needs no permission. Done is
 * counted per activity on this phone, and the count is all the acknowledgement says.
 */

/** One pick: its key ("read", or "own:<words>" for the person's own), its name and its painted object. */
internal class CpPick(val key: String, val title: String, val art: Int)

internal object CpInstead {
    private const val PREFS = "unlure-instead-done"
    val LENGTHS = listOf(5, 10, 20)
    const val DEFAULT_MINUTES = 10

    fun count(context: Context, key: String): Int = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(key, 0)
    }.getOrDefault(0)

    /** One more finished session of [key]; returns the new count. */
    fun done(context: Context, key: String): Int = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, next).apply()
        next
    }.getOrDefault(1)

    fun art(key: String): Int = when (key) {
        "sleep" -> R.drawable.unlure_obj_bed
        "read" -> R.drawable.unlure_obj_book
        "train" -> R.drawable.unlure_obj_shoe
        "friends" -> R.drawable.unlure_obj_people
        "study" -> R.drawable.unlure_obj_bulb
        "make" -> R.drawable.unlure_obj_pencil
        "outside" -> R.drawable.unlure_obj_leaf
        "family" -> R.drawable.unlure_obj_handset
        else -> R.drawable.unlure_obj_star
    }
}

/** The person's picks, in setup's order, then their own words (up to three, joined by " · " in setup). */
@Composable
internal fun cpInsteadPicks(): List<CpPick> {
    val context = LocalContext.current
    val res = androidx.compose.ui.platform.LocalResources.current
    return remember(res) {
        val mine = UnrotAnswers.instead(context)
        val chosen = UnrotAnswers.INSTEAD.filter { it in mine }.map { CpPick(it, res.getString(UnrotAnswers.insteadTitle(it)), CpInstead.art(it)) }
        val own = UnrotAnswers.insteadOwn(context).split("·").map { it.trim() }.filter { it.isNotEmpty() }
            .map { CpPick("own:" + it.lowercase(), it.replaceFirstChar { c -> c.titlecase() }, CpInstead.art("own")) }
        (chosen + own).distinctBy { it.key }
    }
}

/** A short grid of the picks, two across: each a painted object, its name and a small gold Start. */
@Composable
internal fun CpInsteadGrid(picks: List<CpPick>, modifier: Modifier = Modifier, max: Int = 4, onStart: (CpPick) -> Unit) {
    if (picks.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        S3Label(stringResource(R.string.cp_instead_title), color = S3Gold.copy(alpha = .85f), modifier = Modifier.padding(start = 2.dp)
            .semantics { heading() })
        picks.take(max).chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { pick -> CpInsteadCard(pick, Modifier.weight(1f)) { onStart(pick) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CpInsteadCard(pick: CpPick, modifier: Modifier, onStart: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val desc = stringResource(R.string.cp_instead_start_desc, pick.title)
    val shape = RoundedCornerShape(20.dp)
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier.touchLift(interaction, 0.97f, shape).s3Lit(20.dp)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button) { haptics.confirm(); onStart() }
            .clearAndSetSemantics { contentDescription = desc; role = Role.Button }
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(64.dp).drawBehind {
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .18f), Color.Transparent), radius = size.minDimension * .6f), radius = size.minDimension * .6f)
            },
            contentAlignment = Alignment.Center
        ) { Image(painterResource(pick.art), contentDescription = null, modifier = Modifier.size(56.dp)) }
        Text(pick.title, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 16.sp, fontWeight = FontWeight.Normal),
            color = S3Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        Box(
            Modifier.padding(top = 8.dp).heightIn(min = 32.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFF8E8C0), Color(0xFFE4C079), Color(0xFFC59A4F))))
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.cp_instead_start), style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = Color(0xFF1C1404))
        }
    }
}

/**
 * The calm page for one pick: a ring running down the chosen minutes around the painted object, the
 * minutes left, three lengths, and Done (usable at once). Done counts it and says so quietly.
 * [line] is an optional quiet line under the title (for example that the feeds are closed meanwhile).
 */
@Composable
internal fun CpInsteadSession(pick: CpPick, onClose: () -> Unit, line: String? = null) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var minutes by rememberSaveable { mutableIntStateOf(CpInstead.DEFAULT_MINUTES) }
    val startedAt = rememberSaveable { SystemClock.elapsedRealtime() }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var finishedCount by rememberSaveable { mutableIntStateOf(0) }
    val total = minutes * 60_000L
    val left = (total - (now - startedAt)).coerceAtLeast(0L)
    // A second at a time, and only until the time is up: no endless loop.
    LaunchedEffect(minutes, finishedCount) {
        if (finishedCount > 0) return@LaunchedEffect
        while (SystemClock.elapsedRealtime() - startedAt < total) {
            delay(1000L - (SystemClock.elapsedRealtime() - startedAt) % 1000L)
            now = SystemClock.elapsedRealtime()
        }
        now = SystemClock.elapsedRealtime()
        haptics.confirm()
    }
    androidx.activity.compose.BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().background(Color(0xFF0A0908))
            .drawBehind {
                val c = Offset(size.width / 2f, size.height * .34f)
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .10f), Color.Transparent), c, size.width * .8f), size.width * .8f, c)
            }
            .safeDrawingPadding()
    ) {
        Box(
            Modifier.padding(8.dp).size(48.dp).clip(CircleShape).border(1.5.dp, S3Ink.copy(alpha = .25f), CircleShape)
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cp_instead_close), tint = S3Ink) }
        AnimatedContent(
            targetState = finishedCount > 0,
            transitionSpec = { fadeIn(tween(420)) togetherWith fadeOut(tween(200)) },
            modifier = Modifier.fillMaxSize(),
            label = "instead session"
        ) { finished ->
            if (finished) CpInsteadDone(pick, finishedCount, onClose)
            else Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val progress = if (total == 0L) 0f else left.toFloat() / total
                    val clock = "%d:%02d".format(left / 60_000L, (left / 1000L) % 60)
                    Box(Modifier.size(232.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val w = 5.dp.toPx(); val r = size.minDimension / 2f - w
                            val tl = Offset(center.x - r, center.y - r)
                            drawCircle(Color.White.copy(alpha = .08f), r, center, style = Stroke(w))
                            drawArc(Brush.sweepGradient(listOf(Color(0xFFC59A4F), Color(0xFFF8E8C0), Color(0xFFC59A4F)), center),
                                -90f, 360f * progress, false, tl, Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round))
                        }
                        Image(painterResource(pick.art), contentDescription = null, modifier = Modifier.size(120.dp))
                    }
                    Text(clock, style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 40.sp),
                        color = S3Gold2, modifier = Modifier.padding(top = 14.dp).clearAndSetSemantics { contentDescription = clock })
                    Text(pick.title + " · " + stringResource(R.string.cp_instead_minutes, minutes),
                        style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 24.sp), color = S3Ink,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp).semantics { heading() })
                    val up = left == 0L
                    if (up || line != null) Text(if (up) stringResource(R.string.cp_instead_up) else line!!,
                        style = MaterialTheme.typography.bodyMedium, color = if (up) S3Gold else S3Ink2, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    Row(Modifier.padding(top = 18.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CpInstead.LENGTHS.forEach { m ->
                            val on = m == minutes
                            val desc = stringResource(R.string.cp_instead_length_desc, m)
                            Box(
                                Modifier.heightIn(min = 44.dp).widthIn(min = 72.dp).clip(CircleShape)
                                    .background(if (on) S3Gold.copy(alpha = .16f) else Color.White.copy(alpha = .05f))
                                    .border(1.dp, if (on) S3Gold.copy(alpha = .8f) else Color.White.copy(alpha = .10f), CircleShape)
                                    .selectable(on, role = Role.RadioButton) { if (!on) { haptics.tick(); minutes = m } }
                                    .semantics { contentDescription = desc }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(stringResource(R.string.cp_instead_minutes, m), style = MaterialTheme.typography.labelLarge,
                                    color = if (on) S3Gold2 else S3Ink2)
                            }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Calling family: the phone's own dialler, no number and no permission needed.
                    if (pick.key == "family") UnrotStoneButton(stringResource(R.string.cp_instead_call)) {
                        haptics.tap()
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                    UnrotGoldButton(stringResource(R.string.cp_instead_done)) {
                        haptics.confirm(); finishedCount = CpInstead.done(context, pick.key)
                    }
                }
            }
        }
    }
}

/** The quiet acknowledgement: the object, how many times now (counted on this phone), and Back. */
@Composable
private fun CpInsteadDone(pick: CpPick, count: Int, onClose: () -> Unit) {
    var fire by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { fire = 1 }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                S3Sparks(fire, Modifier.fillMaxSize())
                Image(painterResource(pick.art), contentDescription = null, modifier = Modifier.size(120.dp))
            }
            Text(pluralStringResource(R.plurals.cp_instead_count, count, count),
                style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp), color = S3Gold2, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite })
            Text(stringResource(R.string.cp_instead_well), style = MaterialTheme.typography.bodyLarge, color = S3Ink2,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
            UnrotGoldButton(stringResource(R.string.cp_instead_back), onClick = onClose)
        }
    }
}

/** The session over any screen, edge to edge, from places that are not their own activity (the shell). */
@Composable
internal fun CpInsteadSessionDialog(pick: CpPick, onClose: () -> Unit, line: String? = null) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize()) { CpInsteadSession(pick, onClose, line) }
    }
}
