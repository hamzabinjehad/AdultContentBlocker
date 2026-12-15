package app.hisn.android.nativeshell

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Ideas 5 and 6 (CleanPath study). The note to future you as a thing you can hold: the painted brass
 * and leather notebook (unlure_obj_notebook) drawn large, a small brass plate engraved with the first
 * name and the day the note was written, and inside, the note in gold italic serif. It is how the note
 * shows on the closed page, on You and at the end of the setup's note page.
 *
 * In a hard moment, the first time each day, the note is played instead: a dark page with slow soft
 * lights, the note rising word by word, "— you, 4 December", and one "I remember". A tap shows it whole.
 */

internal object CpNote {
    private const val REPLAY = "unlure-note-replay"

    /** The day the note was written (epoch day), kept by PersonalStore when the words change; null for an older note. */
    fun writtenDay(context: Context): Long? = runCatching {
        context.applicationContext.getSharedPreferences("personal", Context.MODE_PRIVATE).getLong("reason_day", 0L)
    }.getOrDefault(0L).takeIf { it > 0L }

    /** True once a day, the first time a hard moment shows a note: the caller then plays it. */
    fun takeReplay(context: Context, note: String): Boolean = runCatching {
        if (note.isBlank()) return@runCatching false
        val prefs = context.applicationContext.getSharedPreferences(REPLAY, Context.MODE_PRIVATE)
        val today = LocalDate.now().toEpochDay()
        if (prefs.getLong("day", Long.MIN_VALUE) == today) false
        else { prefs.edit().putLong("day", today).apply(); true }
    }.getOrDefault(false)
}

/** "4 December", with the year when it is not this year. */
@Composable
internal fun cpDayWords(day: Long): String {
    val locale = appLocale()
    val date = LocalDate.ofEpochDay(day)
    val pattern = if (date.year == LocalDate.now().year) "d MMMM" else "d MMMM yyyy"
    return remember(day, locale) { date.format(DateTimeFormatter.ofPattern(datePattern(pattern), locale)) }
}

private val Leather = Color(0xFF221D17)
private val PageDark = Color(0xFF15120E)
private val PlateHi = Color(0xFFF3DFA8)
private val PlateLo = Color(0xFF9C7634)
private val Engrave = Color(0xFF3A2A10)

/**
 * The notebook. Closed: the painted notebook with its engraved plate; a tap opens it to the note.
 * [onEdit] adds a quiet "Edit" inside. [size] is the closed notebook's size.
 */
@Composable
internal fun CpNotebook(
    name: String,
    note: String,
    writtenDay: Long?,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    startOpen: Boolean = false,
    onEdit: (() -> Unit)? = null
) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    var open by rememberSaveable { mutableStateOf(startOpen) }
    AnimatedContent(
        targetState = open,
        transitionSpec = {
            if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else (fadeIn(tween(420, delayMillis = 120)) + scaleIn(tween(520), initialScale = .9f)) togetherWith
                (fadeOut(tween(220)) + scaleOut(tween(300), targetScale = 1.04f))
        },
        modifier = modifier,
        contentAlignment = Alignment.Center,
        label = "notebook"
    ) { isOpen ->
        if (isOpen) CpNotebookOpen(name, note, writtenDay, onEdit = onEdit) { haptics.tap(); open = false }
        else CpNotebookClosed(name, writtenDay, size) { haptics.confirm(); open = true }
    }
}

/** The closed notebook: the painted object whole on a soft glow, a brass plate with the name and the day. */
@Composable
internal fun CpNotebookClosed(name: String, writtenDay: Long?, size: Dp, onOpen: (() -> Unit)? = null) {
    val day = writtenDay?.let { cpDayWords(it) }
    val words = listOfNotNull(name.trim().takeIf { it.isNotEmpty() }, day).joinToString(", ")
    val desc = stringResource(R.string.cp_note_cover_desc, words.ifEmpty { "" }).trimEnd(',', ' ')
    val openLabel = stringResource(R.string.cp_note_open)
    Box(
        Modifier.size(size)
            .drawBehind {
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .18f), Color.Transparent), radius = this.size.minDimension * .62f),
                    radius = this.size.minDimension * .62f)
            }
            .then(if (onOpen != null) Modifier.clip(RoundedCornerShape(size * .12f))
                .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpen) else Modifier)
            .clearAndSetSemantics { contentDescription = desc; if (onOpen != null) role = Role.Button }
    ) {
        Image(painterResource(R.drawable.unlure_obj_notebook), contentDescription = null, modifier = Modifier.size(size))
        if (words.isNotEmpty()) {
            // The plate sits on the cover, left of the clasp, a little up: the painting's own cover is there.
            val plateW = size * .44f
            val plateH = size * (if (day != null && name.isNotBlank()) .17f else .12f)
            Column(
                Modifier.offset(x = size * .20f, y = size * .22f).size(plateW, plateH)
                    .clip(RoundedCornerShape(size * .025f))
                    .background(Brush.verticalGradient(listOf(PlateHi, Color(0xFFD9B66E), PlateLo)))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .55f), Color(0x66000000))), RoundedCornerShape(size * .025f))
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Engraved: dark letters with a thin light edge under them, as a cut in brass catches the lamp.
                val cut = Shadow(Color(0x99FFF3CF), Offset(0f, 1.2f), 0f)
                if (name.isNotBlank()) Text(name.trim(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = (size.value * .072f).sp, lineHeight = (size.value * .08f).sp,
                        fontWeight = FontWeight.SemiBold, shadow = cut, letterSpacing = .6.sp), color = Engrave)
                if (day != null) Text(day.uppercase(appLocale()), maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = (size.value * .040f).sp, lineHeight = (size.value * .048f).sp,
                        letterSpacing = 1.sp, shadow = cut, fontWeight = FontWeight.Medium), color = Engrave.copy(alpha = .85f))
            }
        }
    }
}

/** The open notebook: a leather rim, a dark page with faint lines, the note in gold italic serif, signed with the day. */
@Composable
internal fun CpNotebookOpen(name: String, note: String, writtenDay: Long?, modifier: Modifier = Modifier, onEdit: (() -> Unit)? = null, onClose: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(16.dp)
    val day = writtenDay?.let { cpDayWords(it) }
    val closeLabel = stringResource(R.string.cp_note_close)
    Box(
        modifier.widthIn(max = 380.dp).fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF2C251D), Leather, Color(0xFF17130F))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .02f))), shape)
            .then(if (onClose != null) Modifier.clickable(role = Role.Button, onClickLabel = closeLabel, onClick = onClose) else Modifier)
            .padding(7.dp)
    ) {
        val pageShape = RoundedCornerShape(11.dp)
        Column(
            Modifier.fillMaxWidth().clip(pageShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF0E0C09), PageDark, Color(0xFF1A160F))))
                .drawBehind {
                    // faint ruled lines, and the gutter's shadow and stitching on the left
                    val step = 26.dp.toPx()
                    var y = 52.dp.toPx()
                    while (y < size.height - 8.dp.toPx()) {
                        drawLine(Color.White.copy(alpha = .035f), Offset(26.dp.toPx(), y), Offset(size.width - 14.dp.toPx(), y), 1f)
                        y += step
                    }
                    drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = .55f), Color.Transparent), endX = 18.dp.toPx()))
                    var s = 10.dp.toPx()
                    while (s < size.height - 6.dp.toPx()) {
                        drawLine(S3Gold.copy(alpha = .22f), Offset(9.dp.toPx(), s), Offset(9.dp.toPx(), s + 5.dp.toPx()), 1.2f)
                        s += 10.dp.toPx()
                    }
                }
                .padding(start = 28.dp, end = 18.dp, top = 16.dp, bottom = 14.dp)
                .semantics(mergeDescendants = true) {}
        ) {
            val head = listOfNotNull(name.trim().takeIf { it.isNotEmpty() }, day).joinToString(" · ")
            if (head.isNotEmpty()) Text(head.uppercase(appLocale()),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.4.sp), color = S3Gold.copy(alpha = .75f))
            Text(
                note.trim(),
                style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp, lineHeight = 27.sp, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal),
                color = S3Gold2, modifier = Modifier.padding(top = 8.dp)
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (day != null) stringResource(R.string.cp_replay_from, day) else stringResource(R.string.cp_replay_from_plain),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), color = S3Ink3, modifier = Modifier.weight(1f))
                if (onEdit != null) Box(
                    Modifier.heightIn(min = 44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onEdit).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(R.string.cp_note_edit), style = MaterialTheme.typography.labelLarge, color = S3Gold) }
            }
        }
    }
}

/**
 * The end of the setup's note page: the note just written, in the open notebook with today's date,
 * which closes and is kept. Goes on by itself after a moment; a tap goes on at once.
 */
@Composable
internal fun CpNotebookSaved(name: String, note: String, onDone: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val today = remember { LocalDate.now().toEpochDay() }
    var closed by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    fun done() { if (!finished) { finished = true; onDone() } }
    LaunchedEffect(Unit) {
        delay(if (reduce) 900 else 1500)
        closed = true
        delay(if (reduce) 700 else 1100)
        done()
    }
    androidx.activity.compose.BackHandler { done() }
    Box(
        Modifier.fillMaxSize().background(Color(0xF00A0908))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { done() }
            .safeDrawingPadding().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = closed,
                transitionSpec = {
                    if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else (fadeIn(tween(380, delayMillis = 140)) + scaleIn(tween(460), initialScale = 1.08f)) togetherWith
                        (fadeOut(tween(260)) + scaleOut(tween(360), targetScale = .86f))
                },
                contentAlignment = Alignment.Center,
                label = "kept"
            ) { shut ->
                if (shut) CpNotebookClosed(name, today, 190.dp) else CpNotebookOpen(name, note, today)
            }
            Text(stringResource(R.string.cp_note_kept), style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp),
                color = S3Ink2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 20.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

/**
 * The note replayed, word by word, in a hard moment (the closed page, Help now): about 0.35 s a
 * word, each fading up; then "— you, {day}". A tap shows it whole; "I remember" is there from the start.
 */
@Composable
internal fun CpNoteReplay(note: String, writtenDay: Long?, onDone: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val haptics = rememberHisnHaptics()
    val scope = rememberCoroutineScope()
    val words = remember(note) { note.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val perWord = 350f
    val fade = 520f
    val end = words.size * perWord + fade
    val clock = remember { Animatable(if (reduce) end else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) { delay(700); clock.animateTo(end, tween(end.toInt(), easing = LinearEasing)) }
    }
    androidx.activity.compose.BackHandler { onDone() }
    val lights = rememberInfiniteTransition(label = "replay lights")
    val drift by lights.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "drift")
    val swell by lights.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse), label = "swell")
    val d = if (reduce) .5f else drift
    val sw = if (reduce) .5f else swell
    val day = writtenDay?.let { cpDayWords(it) }
    val signAlpha = ((clock.value - words.size * perWord) / fade).coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxSize()
            .background(Color(0xFF070605))
            .drawBehind {
                // Slow soft lights: two round glows that drift and breathe, never rays.
                val a = Offset(size.width * (.28f + .18f * d), size.height * (.30f + .08f * sw))
                val b = Offset(size.width * (.74f - .16f * d), size.height * (.66f - .06f * sw))
                val ra = size.width * (.70f + .10f * sw)
                val rb = size.width * (.60f + .08f * (1f - sw))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFE7C684).copy(alpha = .13f), Color.Transparent), a, ra), ra, a)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB0643A).copy(alpha = .09f), Color.Transparent), b, rb), rb, b)
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClickLabel = stringResource(R.string.cp_replay_skip)) {
                if (clock.value < end) { haptics.tick(); scope.launch { clock.snapTo(end) } }
            }
            .safeDrawingPadding()
    ) {
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 30.dp).widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The small brass notebook the words come from (4 Dec replay picture).
            S3Obj(R.drawable.unlure_obj_notebook, 58.dp, Modifier.padding(bottom = 22.dp))
            val shown = buildAnnotatedString {
                words.forEachIndexed { i, w ->
                    val alpha = ((clock.value - i * perWord) / fade).coerceIn(0f, 1f)
                    withStyle(SpanStyle(color = S3Gold2.copy(alpha = alpha))) { append(w) }
                    if (i < words.lastIndex) append(" ")
                }
            }
            Text(
                shown,
                style = MaterialTheme.typography.headlineMedium.storySerif().copy(fontSize = 29.sp, lineHeight = 38.sp, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal),
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { contentDescription = note.trim(); heading(); liveRegion = LiveRegionMode.Polite }
            )
            Text(
                if (day != null) stringResource(R.string.cp_replay_from, day) else stringResource(R.string.cp_replay_from_plain),
                style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 17.sp),
                color = S3Ink2, modifier = Modifier.padding(top = 22.dp).graphicsLayer { alpha = signAlpha }
            )
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp)) {
            UnrotGoldButton(stringResource(R.string.cp_replay_ok), Modifier.fillMaxWidth()) { haptics.confirm(); onDone() }
        }
    }
}
