package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Setup, third pass, round three (prototype v120, 3 Dec): the question counter, the short line and
 * the sparks when an answer is picked, the answers turned into a plan, the note with its live preview,
 * the signed promise, and the ending after the first tree is planted. Unlure only.
 */

// ───────────────────────────── One short line for each answer ─────────────────────────────

/** The line said when a goal is picked (the keys are the ones the rest of setup reads). */
internal fun s3ReactGoal(key: String): Int? = when (key) {
    "adult" -> R.string.s3_re_adult; "less" -> R.string.s3_re_feeds; "evenings" -> R.string.s3_re_time; "sleep" -> R.string.s3_re_nights
    else -> null
}

internal fun s3ReactWhen(key: String): Int? = when (key) {
    "night" -> R.string.s3_re_night; "morning" -> R.string.s3_re_morning; "bored" -> R.string.s3_re_bored
    "stressed" -> R.string.s3_re_stressed; "between" -> R.string.s3_re_between
    else -> null
}

internal fun s3ReactFeel(key: String): Int? = when (key) {
    "tired" -> R.string.s3_re_tired; "guilty" -> R.string.s3_re_guilty; "behind" -> R.string.s3_re_behind; "anxious" -> R.string.s3_re_anxious
    "numb" -> R.string.s3_re_numb; "lonely" -> R.string.s3_re_lonely; "fine" -> R.string.s3_re_fine
    else -> null
}

internal fun s3ReactInstead(key: String): Int? = when (key) {
    "sleep" -> R.string.s3_re_sleep; "read" -> R.string.s3_re_read; "train" -> R.string.s3_re_train; "friends" -> R.string.s3_re_friends
    "study" -> R.string.s3_re_study; "make" -> R.string.s3_re_make; "outside" -> R.string.s3_re_outside; "family" -> R.string.s3_re_family
    else -> null
}

/**
 * The small pill near the bottom of the page: one line for 1.6 seconds each time [nonce] changes.
 * One at a time: a new pick replaces the line. TalkBack reads it politely.
 */
@Composable
internal fun S3ReactPill(text: String, nonce: Int, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(nonce) { if (nonce > 0) { shown = true; delay(1600); shown = false } }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(300), label = "react")
    if (!shown && a == 0f) return
    Text(
        text, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 15.sp), color = S3Gold2, maxLines = 1,
        modifier = modifier
            .graphicsLayer { alpha = a; translationY = (1f - a) * 12.dp.toPx() }
            .clip(CircleShape).background(Color(0xEB1C1810))
            .drawWithContent { drawContent(); drawRoundRect(S3Gold.copy(alpha = .35f), cornerRadius = CornerRadius(size.height / 2, size.height / 2), style = Stroke(1.dp.toPx())) }
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

/**
 * A short burst of eight gold sparks from the item when it turns on (never when it turns off, never
 * on the first showing). [fromEnd] puts the burst that far from the right edge, at the seal of a row.
 */
@Composable
internal fun Modifier.s3PickBurst(on: Boolean, enabled: Boolean = true, fromEnd: Dp? = null): Modifier {
    if (!enabled || LocalReduceMotion.current) return this
    val t = remember { Animatable(1f) }
    var was by remember { mutableStateOf(on) }
    val seeds = remember { List(8) { 18f + Random.nextFloat() * 16f } }
    LaunchedEffect(on) {
        val fire = on && !was
        was = on
        if (fire) { t.snapTo(0f); t.animateTo(1f, tween(650, easing = CubicBezierEasing(.2f, .7f, .3f, 1f))) }
    }
    return this.drawWithContent {
        drawContent()
        val p = t.value
        if (p >= 1f) return@drawWithContent
        val c = Offset(if (fromEnd != null) size.width - fromEnd.toPx() else size.width / 2, size.height / 2)
        val fade = 1f - p
        seeds.forEachIndexed { i, d ->
            val ang = i / 8f * 2f * PI.toFloat()
            val at = c + Offset(cos(ang) * d.dp.toPx() * p, sin(ang) * d.dp.toPx() * p)
            drawCircle(S3Gold.copy(alpha = .45f * fade), 5.dp.toPx(), at)
            drawCircle(Color(0xFFFFE9B0).copy(alpha = fade), 2.5.dp.toPx(), at)
        }
    }
}

// ───────────────────────────── Question N of 7 ─────────────────────────────

/** The one strip over every question: "Question 3 of 7" and a dot for each, so the questions read as one thing. */
@Composable
internal fun S3QuestionCount(n: Int, of: Int = 5) {
    val spoken = stringResource(R.string.s3_q_count, n, of)
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp).clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically
    ) {
        S3Label(spoken)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(of) { i ->
                val now = i == n - 1
                val w by animateDpAsState(if (now) 20.dp else 7.dp, label = "q dot")
                Box(
                    Modifier.size(width = w, height = 7.dp)
                        .drawBehind {
                            if (now) {
                                // a soft glow around the current one
                                val g = 4.dp.toPx()
                                drawRoundRect(S3Gold.copy(alpha = .18f), Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(size.height / 2 + g, size.height / 2 + g))
                                drawRoundRect(S3Gold.copy(alpha = .28f), Offset(-g / 2, -g / 2), Size(size.width + g, size.height + g), CornerRadius(size.height / 2 + g / 2, size.height / 2 + g / 2))
                            }
                        }
                        .clip(CircleShape).background(if (i < n) S3Gold else Color(0x24FFFFFF))
                )
            }
        }
    }
}

// ───────────────────────────── Here is where to start ─────────────────────────────

/**
 * Every answer turned into what it changes, one card at a time, each marked "Added to your plan".
 * Only the cards the answers really gave: no body text, no score.
 */
@Composable
internal fun ColumnScope.S3Answers(goals: Set<String>, whens: Set<String>, tried: String, sleepSet: Boolean, bed: Int, quiet: Pair<Int, Int>) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val hasQuiet = quiet.first >= 0
    val cards = buildList<Triple<Int?, String, String>> {
        if (sleepSet && hasQuiet) add(Triple(R.drawable.unlure_obj_moon, stringResource(R.string.s3_an_asleep, s3Clock(bed)), stringResource(R.string.s3_an_asleep_b, s3Clock(quiet.first))))
        else if (("night" in whens || "sleep" in goals) && hasQuiet) add(Triple(R.drawable.unlure_obj_moon, stringResource(R.string.s3_an_nights), stringResource(R.string.s3_an_quiet, s3Clock(quiet.first), s3Clock(quiet.second))))
        else if ("morning" in whens && hasQuiet) add(Triple(R.drawable.unlure_obj_bed, stringResource(R.string.s3_an_mornings), stringResource(R.string.s3_an_quiet, s3Clock(quiet.first), s3Clock(quiet.second))))
        if ("adult" in goals) add(Triple(null, stringResource(R.string.s3_an_adult), stringResource(R.string.s3_an_adult_b)))
        val hook = listOf("bored", "stressed", "between").firstOrNull { it in whens }
        add(Triple(R.drawable.unlure_obj_pause, stringResource(when (hook) {
            "bored" -> R.string.s3_an_bored; "stressed" -> R.string.s3_an_stressed; "between" -> R.string.s3_an_between; else -> R.string.s3_an_any
        }), stringResource(R.string.s3_an_breath)))
        if (tried == "many") add(Triple(R.drawable.unlure_obj_shield, stringResource(R.string.s3_an_many), stringResource(R.string.s3_an_many_b)))
        else if (tried == "few") add(Triple(R.drawable.unlure_obj_shield, stringResource(R.string.s3_an_few), stringResource(R.string.s3_an_few_b)))
    }
    var shown by remember { mutableIntStateOf(if (reduce) cards.size else 0) }
    LaunchedEffect(Unit) {
        if (shown >= cards.size) return@LaunchedEffect
        delay(300)
        while (shown < cards.size) { shown++; haptics.tick(); if (shown < cards.size) delay(550) }
    }
    S3Title(stringResource(R.string.s3_answers_title), stringResource(R.string.s3_answers_title_em), Modifier.padding(top = 12.dp))
    val added = stringResource(R.string.s3_answers_added)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.forEachIndexed { i, (art, title, line) ->
            val on by animateFloatAsState(if (shown > i) 1f else 0f, if (reduce) snap() else tween(600, easing = CubicBezierEasing(.2f, .7f, .2f, 1f)), label = "card $i")
            val mark by animateFloatAsState(if (shown > i) 1f else 0f, if (reduce) snap() else tween(400, delayMillis = 400), label = "mark $i")
            Row(
                Modifier.fillMaxWidth().graphicsLayer { alpha = on; translationY = (1f - on) * 14.dp.toPx() }
                    .s3Lit(18.dp).padding(16.dp).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (art != null) Image(painterResource(art), contentDescription = null, modifier = Modifier.size(46.dp))
                else S3AdultEye(46.dp)
                Column(Modifier.weight(1f)) {
                    Text(title.uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.SemiBold), color = S3Gold)
                    Text(line, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal), color = S3Ink,
                        modifier = Modifier.padding(top = 5.dp))
                    Row(Modifier.padding(top = 8.dp).graphicsLayer { alpha = mark }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        S3Tick(Modifier.size(11.dp), S3Gold2)
                        Text(added, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = S3Gold2)
                    }
                }
            }
        }
    }
}

// ───────────────────────────── A note to future you ─────────────────────────────

/** Idea chips from the person's own answers; only the ones whose answer exists, then one that always fits. */
@Composable
internal fun s3NoteIdeas(name: String, insteadKey: String?, insteadOwn: String, feelKey: String?, feelOwn: String): List<String> {
    val out = mutableListOf<String>()
    out += if (name.isNotBlank()) stringResource(R.string.s3_note_i_name, name.trim()) else stringResource(R.string.s3_note_i_plain)
    val doing = insteadKey?.let { stringResource(UnrotAnswers.insteadAction(it)) } ?: insteadOwn.trim().takeIf { it.isNotEmpty() }
    if (doing != null) out += stringResource(R.string.s3_note_i_instead, doing.replaceFirstChar { it.titlecase(appLocale()) })
    val word = feelKey?.let { stringResource(UnrotAnswers.feelWord(it)) } ?: feelOwn.trim().takeIf { it.isNotEmpty() }
    if (word != null) out += stringResource(R.string.s3_note_i_feel, word)
    out += stringResource(R.string.s3_note_i_one)
    return out.distinct()
}

/**
 * The note, written while calm and shown at the hard moment. The card under it is the real moment in
 * small: the app and the time, a sprout that glows softly, the note in gold, "— you, earlier".
 */
@Composable
internal fun ColumnScope.S3Note(note: String, onNote: (String) -> Unit, quietStart: Int, appPkg: String?, appLabel: String?, ideas: List<String>) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val rise = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val phone = stringResource(R.string.s3_note_your_phone)
    val app = appLabel ?: phone
    Column(Modifier.fillMaxWidth()) {
        S3Title(stringResource(R.string.s3_note_title), stringResource(R.string.s3_note_title_em), Modifier.padding(top = 12.dp))
        S3Sub(if (quietStart >= 0) stringResource(R.string.s3_note_sub, s3Clock(quietStart), app) else stringResource(R.string.s3_note_sub_app, app), Modifier.padding(top = 6.dp))
        val label = stringResource(R.string.s3_note_words)
        // The keyboard is up as the page lands (owner, 10 Dec): writing the note is the point of this page.
        val noteFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { noteFocus.requestFocus() }
        // The note in large serif, in a gold-edged box (prototype).
        Column(Modifier.fillMaxWidth().padding(top = 16.dp).s3Lit(20.dp, selected = true).padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            S3Label(label)
            BasicTextField(
                value = note,
                // 80 characters; a longer note from before may still be shortened.
                onValueChange = { v -> val clean = v.replace("\n", " "); if (clean.length <= 80 || clean.length < note.length) onNote(clean) },
                textStyle = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 25.sp, lineHeight = 31.sp, color = S3Ink),
                cursorBrush = SolidColor(S3Gold),
                minLines = 2, maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().focusRequester(noteFocus).semantics { contentDescription = label }
            )
        }
        // The ideas run edge to edge in one row that scrolls sideways.
        Row(
            Modifier.padding(top = 10.dp).layout { m, c ->
                val extra = 40.dp.roundToPx()
                val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
                layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
            }
                // The right edge fades, so a chip cut by the screen reads as "more this way", not as a mistake.
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val w = 36.dp.toPx()
                    drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - w, endX = size.width),
                        topLeft = androidx.compose.ui.geometry.Offset(size.width - w, 0f), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                }
                .horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ideas.forEach { idea ->
                S3Chip(idea, note == idea) {
                    haptics.tick(); onNote(idea)
                    if (!reduce) scope.launch { rise.snapTo(0f); rise.animateTo(1f, tween(350)) }
                }
            }
        }
    }
    // The pause moment in small.
    val loop = rememberInfiniteTransition(label = "note glow")
    val glowAnim by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")
    val glow = if (reduce) .5f else glowAnim
    Column(
        Modifier.fillMaxWidth().wrapContentWidth().width(276.dp).padding(bottom = 4.dp)
            .clip(RoundedCornerShape(30.dp)).background(Color(0xFF0B0B0C))
            .drawWithContent { drawContent(); drawRoundRect(Color(0xFF2E2E31), cornerRadius = CornerRadius(30.dp.toPx(), 30.dp.toPx()), style = Stroke(1.5.dp.toPx())) }
            .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 18.dp)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (appPkg != null) AppIcon(appPkg, size = 18.dp)
            Text(if (quietStart >= 0) "$app · ${s3Clock(quietStart)}" else app, style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = S3Ink2, maxLines = 1)
        }
        Box(
            Modifier.padding(top = 12.dp).size(78.dp).drawBehind {
                val r = size.minDimension / 2
                drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .14f + .22f * glow), Color.Transparent), center, r * 1.6f), r * 1.6f)
                drawCircle(S3Gold.copy(alpha = .6f), r - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            },
            contentAlignment = Alignment.Center
        ) { Image(painterResource(R.drawable.unlure_obj_sprout), contentDescription = null, modifier = Modifier.size(56.dp)) }
        Text(
            if (note.isBlank()) stringResource(R.string.s3_note_empty) else stringResource(R.string.personal_quote, note.trim()),
            style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 20.sp, lineHeight = 26.sp, fontStyle = FontStyle.Italic), color = S3Gold2,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp).heightIn(min = 26.dp).graphicsLayer {
                alpha = (if (note.isBlank()) .45f else 1f) * (.2f + .8f * rise.value); translationY = (1f - rise.value) * 4.dp.toPx()
            }
        )
        Text(stringResource(R.string.s3_note_from), style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp), color = S3Ink3, modifier = Modifier.padding(top = 4.dp))
    }
}

// ───────────────────────────── Your promise to yourself ─────────────────────────────

/**
 * Up to three promises built from the person's own answers, a ring held for two seconds to sign, and
 * the name written as a signature. It locks nothing. The ring drains slowly when the finger slips, and
 * TalkBack gets a plain action instead of a hold. Once signed, the page goes on by itself.
 */
@Composable
internal fun ColumnScope.S3Pledge(name: String, lines: List<String>, planted: Boolean, onPlanted: () -> Unit, onSigned: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(if (planted) 1f else 0f) }
    var holding by remember { mutableStateOf(false) }
    var signedNow by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(signedNow) { if (signedNow) { delay(1600); onSigned() } }
    Column(Modifier.fillMaxWidth()) {
        S3Title(if (name.isBlank()) stringResource(R.string.s3_pledge_title) else stringResource(R.string.s3_pledge_title_name, name.trim()),
            stringResource(R.string.s3_pledge_title_em), Modifier.padding(top = 12.dp))
        S3Sub(stringResource(R.string.s3_pledge_sub), Modifier.padding(top = 6.dp))
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.take(3).forEachIndexed { i, line ->
            Row(Modifier.fillMaxWidth().riseIn(i).padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.padding(top = 12.dp).size(7.dp).clip(CircleShape).background(S3Gold))
                Text(line, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.5.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal), color = S3Ink)
            }
        }
    }
    val label = stringResource(R.string.s3_pledge_hold)
    val signed = stringResource(R.string.s3_pledge_signed)
    // The jar in its ring is the page (prototype): as wide as the page allows, up to 300 dp; smaller on short phones.
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val ring = minOf(conf.screenWidthDp * .76f, (conf.screenHeightDp - 400) * .85f, 320f).coerceAtLeast(200f).dp
    fun finish() {
        if (planted) return
        haptics.celebrate()
        signedNow = true
        onPlanted()
    }
    Box(
        Modifier
            .align(Alignment.CenterHorizontally)
            .padding(top = 8.dp)
            .size(ring)
            .clearAndSetSemantics {
                contentDescription = if (planted) signed else label
                role = Role.Button
                if (!planted) onClick(label) { scope.launch { progress.snapTo(1f) }; finish(); true }
            }
            .pointerInput(planted) {
                if (planted) return@pointerInput
                detectTapGestures(onPress = {
                    holding = true
                    val job = scope.launch {
                        // Real time, so "remove animations" does not skip the two seconds.
                        val start = android.os.SystemClock.uptimeMillis() - (progress.value * 2000).toLong()
                        var beat = -1
                        while (progress.value < 1f) {
                            val p = ((android.os.SystemClock.uptimeMillis() - start) / 2000f).coerceAtMost(1f)
                            progress.snapTo(p)
                            val step = (p * p * 24).toInt()
                            if (step > beat) { beat = step; UnrotFeel.pulse(view, p) }
                            delay(16)
                        }
                        finish()
                    }
                    tryAwaitRelease()
                    holding = false
                    if (progress.value < 1f) {
                        job.cancel()
                        // A slipped finger loses little: the ring drains at half the speed it fills.
                        scope.launch { progress.animateTo(0f, tween((progress.value * 4000).toInt().coerceAtLeast(200), easing = LinearEasing)) }
                    }
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val s = 4.dp.toPx()
            val inset = Offset(s / 2 + 3.dp.toPx(), s / 2 + 3.dp.toPx())
            val box = Size(size.width - inset.x * 2, size.height - inset.y * 2)
            drawArc(Color(0x12FFFFFF), 0f, 360f, false, inset, box, style = Stroke(s))
            if (progress.value > 0f) {
                // a soft glow under the gold line
                drawArc(S3Gold.copy(alpha = .22f), -90f, 360f * progress.value, false, inset, box, style = Stroke(s * 3.2f, cap = StrokeCap.Round))
                drawArc(S3Gold, -90f, 360f * progress.value, false, inset, box, style = Stroke(s, cap = StrokeCap.Round))
            }
        }
        Jar3(R.drawable.unlure_jar3_seed, ring * .9f, Modifier.graphicsLayer { alpha = 1f - progress.value })
        Jar3(R.drawable.unlure_jar3_sapling, ring * .9f, Modifier.graphicsLayer { alpha = progress.value; val sc = .96f + .04f * progress.value; scaleX = sc; scaleY = sc })
        if (planted) S3Sparks(1, Modifier.fillMaxSize())
    }
    Column(Modifier.fillMaxWidth().heightIn(min = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (planted) {
            val pop = remember { Animatable(if (signedNow) .6f else 1f) }
            LaunchedEffect(Unit) { if (pop.value < 1f) pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = 260f)) }
            if (name.isNotBlank()) Text(
                name.trim(),
                style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 30.sp, lineHeight = 32.sp, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal),
                color = S3Gold2, maxLines = 1,
                modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) }
                    .drawBehind { drawLine(S3Gold.copy(alpha = .5f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                    .padding(start = 14.dp, end = 14.dp, bottom = 4.dp)
            )
            Text(signed, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink2, modifier = Modifier.padding(top = 8.dp))
        } else {
            Text(if (holding) stringResource(R.string.obg_pledge_keep) else label, style = MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                color = if (holding) S3Gold2 else S3Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clearAndSetSemantics {})
        }
    }
}

// ───────────────────────────── You're unlured ─────────────────────────────

/**
 * The ending after "Plant it": a gold hook on a warm glow, the name, and the hook falls away. It goes
 * on to the first day by itself after a few seconds; the button works from the first moment.
 */
@Composable
internal fun ColumnScope.S3Unlured(name: String, onDone: () -> Unit) {
    val haptics = rememberHisnHaptics()
    val reduce = LocalReduceMotion.current
    val arrive = remember { Animatable(if (reduce) 1f else 0f) }
    val fall = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        launch { arrive.animateTo(1f, tween(800)) }
        delay(900)
        haptics.confirm()
        if (!reduce) fall.animateTo(1f, tween(1100, easing = CubicBezierEasing(.5f, 0f, .8f, .5f)))
    }
    LaunchedEffect(Unit) { delay(3600); onDone() }
    val spoken = if (name.isBlank()) stringResource(R.string.s3_unlured_spoken) else stringResource(R.string.s3_unlured_spoken_name, name.trim())
    Column(
        Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = arrive.value }.drawBehind {
            // a warm light in the middle of the dark page; no rays, no edges
            val c = Offset(size.width / 2, size.height * .42f)
            val r = size.width * .85f
            drawCircle(Brush.radialGradient(listOf(S3Gold.copy(alpha = .20f), S3Gold.copy(alpha = .06f), Color.Transparent), c, r), r, c)
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Canvas(Modifier.size(width = 70.dp, height = 120.dp).clearAndSetSemantics {}) {
            val p = fall.value
            if (p >= 1f) return@Canvas
            val deg = if (p < .25f) -18f * (p / .25f) else -18f + 58f * ((p - .25f) / .75f)
            val drop = if (p < .25f) 0f else 160.dp.toPx() * ((p - .25f) / .75f)
            val w = 46.dp.toPx()
            translate(left = (size.width - w) / 2 + 4.dp.toPx(), top = drop) {
                // turns about its own middle (the hook spans about x -4..35 and y 9..112 of 60 units)
                rotate(deg, Offset(w * 15f / 60f, w)) { s3Hook(w, S3Gold.copy(alpha = 1f - p), false) }
            }
        }
        Text(stringResource(R.string.s3_brand).uppercase(appLocale()), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Medium),
            color = S3Gold, modifier = Modifier.padding(top = 18.dp).clearAndSetSemantics {})
        // Large, on one line, with the name (iPhone build, 3 Dec): it shrinks a little for a long name rather than break.
        androidx.compose.foundation.text.BasicText(
            buildAnnotatedString {
                append(stringResource(R.string.s3_unlured_pre).trim() + " ")
                pushStyle(SpanStyle(color = S3Gold2, fontStyle = FontStyle.Italic)); append(stringResource(R.string.s3_unlured_em)); pop()
                append(if (name.isBlank()) stringResource(R.string.s3_unlured_post) else stringResource(R.string.s3_unlured_post_name, name.trim()))
            },
            style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 50.sp, lineHeight = 56.sp, fontWeight = FontWeight.Normal, color = S3Ink, textAlign = TextAlign.Center),
            maxLines = 1, softWrap = true,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 30.sp, maxFontSize = 50.sp, stepSize = 1.sp),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).semantics { contentDescription = spoken; heading() }
        )
        Text(stringResource(R.string.s3_unlured_sub), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp), color = S3Ink2,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        Text(stringResource(R.string.s3_unlured_next), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 28.dp))
    }
}
