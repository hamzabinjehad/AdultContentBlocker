package app.hisn.android.nativeshell

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import kotlinx.coroutines.delay

/*
 * Setup, third pass: the questions (prototype v120). Every question looks the same, one tap answers
 * it, and a "What this changes" card says at once what the answer does. No answer feeds a score.
 */

/** The round seal on an answer: an empty ring, or gold with a tick once picked. */
@Composable
internal fun S3Seal(on: Boolean, modifier: Modifier = Modifier) {
    val fill by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = .6f, stiffness = 500f), label = "seal")
    Box(modifier.size(24.dp).drawBehind {
        drawCircle(Color(0x3DFFFFFF), style = Stroke(1.5.dp.toPx()), alpha = 1f - fill.coerceIn(0f, 1f))
        if (fill > 0f) drawCircle(Brush.verticalGradient(listOf(Color(0xFFF6DFA6), Color(0xFFD1A85B))), radius = size.minDimension / 2 * fill.coerceAtMost(1.1f))
    }, contentAlignment = Alignment.Center) {
        if (on) S3Tick(Modifier.size(11.dp).graphicsLayer { alpha = fill.coerceIn(0f, 1f) }, Color(0xFF1C1404))
    }
}

/** One answer as a full-width row: an object on the left when there is one, serif words, the seal. */
@Composable
internal fun S3Row(text: String, on: Boolean, art: Int? = null, minHeight: Dp = 56.dp, index: Int = 0, burst: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().s3PickBurst(on, burst, fromEnd = 26.dp).riseIn(index).heightIn(min = minHeight).s3Lit(16.dp, on)
            .clickable(role = Role.Checkbox, onClick = onClick).semantics { selected = on }
            .padding(start = if (art != null) 10.dp else 18.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (art != null) Image(painterResource(art), contentDescription = null, modifier = Modifier.size(34.dp))
        Text(text, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 18.5.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal),
            color = if (on) S3Gold2 else S3Ink, modifier = Modifier.weight(1f))
        S3Seal(on)
    }
}

/** A chip: a brass object and a word or two. */
@Composable
internal fun S3Chip(text: String, on: Boolean, art: Int? = null, outline: Boolean = false, burst: Boolean = false, onClick: () -> Unit) {
    val shape = CircleShape
    Row(
        Modifier.s3PickBurst(on, burst).heightIn(min = 48.dp).clip(shape)
            .background(if (outline) Color.Transparent else if (on) Color(0x33E7C684) else Color(0xFF1D1D20))
            .drawWithContent {
                drawContent()
                val c = if (on) S3Gold.copy(alpha = .9f) else if (outline) S3Gold.copy(alpha = .45f) else S3Edge
                drawRoundRect(c, cornerRadius = CornerRadius(size.height / 2, size.height / 2), style = Stroke(1.5.dp.toPx()))
            }
            .clickable(role = Role.Checkbox, onClick = onClick).semantics { selected = on }
            .padding(start = if (art != null) 9.dp else 18.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (art != null) Image(painterResource(art), contentDescription = null, modifier = Modifier.size(30.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp), color = if (on || outline) S3Gold2 else S3Ink, maxLines = 1)
    }
}

/** A text field on stone: a small label, large serif words, a gold caret. */
@Composable
internal fun S3Field(value: String, onValue: (String) -> Unit, label: String, placeholder: String = "", max: Int = 24, words: Boolean = true,
                     modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null, onDone: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().s3Lit(18.dp).padding(start = 18.dp, end = 10.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (label.isNotEmpty()) S3Label(label, color = S3Ink3)
            BasicTextField(
                value = value,
                onValueChange = { if (it.length <= max) onValue(it.replace("\n", "")) },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp, color = S3Ink),
                cursorBrush = SolidColor(S3Gold),
                keyboardOptions = KeyboardOptions(capitalization = if (words) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label.ifEmpty { placeholder } },
                decorationBox = { inner ->
                    Box { if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp), color = S3Ink3, maxLines = 1); inner() }
                }
            )
        }
        trailing?.invoke()
    }
}

/** The small card that shows the real pause screen's line as the person builds it. */
@Composable
internal fun S3PauseCard(line: String, live: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1D1A14), Color(0xFF141210))))
            .drawWithContent { drawContent(); drawRoundRect(Color(0x40E7C684), cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()), style = Stroke(1.dp.toPx())) }
            .padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(R.drawable.unlure_obj_pause), contentDescription = null, modifier = Modifier.size(40.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            S3Label(stringResource(R.string.s3_pause_card))
            androidx.compose.animation.Crossfade(line, label = "pause line") {
                Text(it, style = MaterialTheme.typography.bodyLarge.storySerif().copy(fontSize = 18.5.sp, lineHeight = 24.sp), color = if (live) S3Ink else S3Ink2)
            }
        }
    }
}

// ───────────────────────────── Your name ─────────────────────────────

/** The name goes onto the brass plate of the person's own seed as it is typed. */
@Composable
internal fun ColumnScope.S3Name(name: String, onName: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val press = remember { Animatable(1f) }
    LaunchedEffect(name) { if (name.isNotEmpty()) { press.snapTo(1.04f); press.animateTo(1f, tween(160)) } }
    S3QuestionCount(1)
    S3Title(stringResource(R.string.s3_name_title), stringResource(R.string.s3_name_title_em))
    S3Field(name, { if (name.isEmpty() && it.isNotEmpty()) haptics.tick(); onName(it) }, stringResource(R.string.name_label), modifier = Modifier.padding(top = 18.dp))
    S3Private(stringResource(R.string.s3_name_private), Modifier.padding(top = 12.dp))
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        val jar = minOf(maxHeight * .92f, 240.dp)
        if (maxHeight > 150.dp) Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Jar3(R.drawable.unlure_jar3_seed, jar)
            Column(
                Modifier.offset(y = -jar * .15f).graphicsLayer { scaleX = press.value; scaleY = press.value }.widthIn(min = 150.dp)
                    .clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(listOf(Color(0xFFF3DFA8), Color(0xFFC99A45), Color(0xFF8E6526))))
                    .drawWithContent { drawContent(); drawRect(Brush.verticalGradient(listOf(Color(0xCCFFFAE6), Color.Transparent), endY = 1.5.dp.toPx())) }
                    .padding(horizontal = 22.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(name.trim().ifEmpty { stringResource(R.string.s3_name_plate) }, style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 19.sp, letterSpacing = .6.sp, fontWeight = FontWeight.Medium),
                    color = Color(0xFF4A3410).copy(alpha = if (name.isBlank()) .55f else 1f), maxLines = 1)
                Text(stringResource(R.string.s3_planted_on, s3DayShort()).uppercase(appLocale()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF4A3410))
            }
            Text(stringResource(R.string.s3_name_foot), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = S3Ink3, modifier = Modifier.offset(y = -jar * .10f))
        }
    }
}

// ───────────────────────────── What brings you here ─────────────────────────────

/** key (the one the rest of setup reads), object, title, what it changes. */
internal val S3Goals = listOf(
    Triple("adult", null as Int?, R.string.s3_goal_adult to R.string.s3_goal_adult_ch),
    Triple("less", R.drawable.unlure_obj_phone, R.string.s3_goal_feeds to R.string.s3_goal_feeds_ch),
    Triple("evenings", R.drawable.unlure_obj_hourglass, R.string.s3_goal_time to R.string.s3_goal_time_ch),
    Triple("sleep", R.drawable.unlure_obj_moon, R.string.s3_goal_nights to R.string.s3_goal_nights_ch)
)

@Composable
internal fun ColumnScope.S3GoalsStep(goals: Set<String>, onToggle: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    // Tall tiles where the phone is tall (prototype: 148 on a 812 screen), so the page has no dead band.
    val tile = ((androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp - 640) * .22f + 140f).coerceIn(140f, 176f).dp
    S3QuestionCount(2)
    S3Title(stringResource(R.string.s3_goals_title), stringResource(R.string.s3_goals_title_em))
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        S3Goals.chunked(2).forEachIndexed { r, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { c, (key, art, text) ->
                    val on = key in goals
                    Box(Modifier.weight(1f).s3PickBurst(on).riseIn(r * 2 + c).height(tile).s3Lit(20.dp, on)
                        .clickable(role = Role.Checkbox) { haptics.tick(); onToggle(key) }.semantics { selected = on }.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)) {
                        S3Obj(art, 84.dp)
                        S3Seal(on, Modifier.align(Alignment.TopEnd).padding(top = 2.dp))
                        Text(stringResource(text.first), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                            color = if (on) S3Gold2 else S3Ink, modifier = Modifier.align(Alignment.BottomStart).padding(start = 2.dp))
                    }
                }
            }
        }
    }
    S3Changes(S3Goals.filter { it.first in goals }.map { stringResource(it.third.second) }, stringResource(R.string.s3_pick_some), Modifier.padding(top = 12.dp))
    S3Private(stringResource(R.string.s3_only_phone), Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp))
    Spacer(Modifier.weight(1f))
}

// ───────────────────────────── Have you tried before ─────────────────────────────

/**
 * One tap answers it and the page goes on by itself. The answer is used: it sets how firm the first
 * suggestion is for every app (a breath, a breath with a limit, or the feed closed).
 */
@Composable
internal fun ColumnScope.S3Tried(tried: String, onPick: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    val rows = listOf("first" to R.string.s3_tried_first, "few" to R.string.s3_tried_few, "many" to R.string.s3_tried_many)
    val change = when (tried) { "first" -> R.string.s3_tried_first_ch; "few" -> R.string.s3_tried_few_ch; "many" -> R.string.s3_tried_many_ch; else -> 0 }
    S3QuestionCount(3)
    S3Title(stringResource(R.string.s3_tried_title), stringResource(R.string.s3_tried_title_em))
    S3AirAbove()
    Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEachIndexed { i, (key, text) -> S3Row(stringResource(text), tried == key, minHeight = 60.dp, index = i) { haptics.tick(); onPick(key) } }
    }
    S3Changes(if (change != 0) listOf(stringResource(change)) else emptyList(), stringResource(R.string.s3_pick_one), Modifier.padding(top = 14.dp))
    S3Private(stringResource(R.string.s3_no_score), Modifier.padding(top = 12.dp))
    S3AirBelow()
}

// ───────────────────────────── When it gets you ─────────────────────────────

internal val S3When = listOf(
    Triple("night", R.drawable.unlure_obj_moon, R.string.when_night), Triple("morning", R.drawable.unlure_obj_bed, R.string.when_morning),
    Triple("bored", R.drawable.unlure_obj_hourglass, R.string.when_bored), Triple("stressed", R.drawable.unlure_obj_heart, R.string.when_stressed),
    Triple("between", R.drawable.unlure_obj_briefcase, R.string.when_between)
)

/** More than one answer: most people have a few hard moments, not one. */
@Composable
internal fun ColumnScope.S3WhenStep(picked: Set<String>, quiet: Pair<Int, Int>, onToggle: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    S3QuestionCount(4)
    S3Title(stringResource(R.string.s3_when_title), stringResource(R.string.s3_when_title_em))
    S3AirAbove()
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        S3When.forEachIndexed { i, (key, art, text) -> S3Row(stringResource(text), key in picked, art, minHeight = 52.dp, index = i, burst = true) { haptics.tick(); onToggle(key) } }
    }
    val lines = buildList {
        if (("night" in picked || "morning" in picked) && quiet.first >= 0) add(stringResource(R.string.s3_when_ch_quiet, s3Clock(quiet.first), s3Clock(quiet.second)))
        if ("bored" in picked || "stressed" in picked || "between" in picked) add(stringResource(R.string.s3_when_ch_breath))
        if ("stressed" in picked) add(stringResource(R.string.s3_when_ch_help))
    }
    S3Changes(lines, stringResource(R.string.s3_pick_some), Modifier.padding(top = 10.dp))
    S3AirBelow()
}

internal fun s3Clock(minutes: Int): String = String.format(java.util.Locale.ROOT, "%02d:%02d", ((minutes / 60) % 24 + 24) % 24, ((minutes % 60) + 60) % 60)

// ───────────────────────────── Your night ─────────────────────────────

/**
 * Two clocks, and the night shown as a band on a noon-to-noon line that moves with them. Quiet hours
 * start half an hour before bed; the tree day ends at bedtime.
 */
@Composable
internal fun ColumnScope.S3Sleep(name: String, bed: Int, wake: Int, onBed: (Int) -> Unit, onWake: (Int) -> Unit) {
    val haptics = rememberHisnHaptics()
    val len = ((wake - bed) % 1440 + 1440) % 1440
    val title = if (name.isBlank()) stringResource(R.string.s3_sleep_title) else stringResource(R.string.s3_sleep_title_name, name.trim())
    S3QuestionCount(5)
    S3Title(title, stringResource(R.string.s3_sleep_title_em))
    S3AirAbove()
    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(Triple(R.drawable.unlure_obj_moon, R.string.s3_sleep_bed, true), Triple(R.drawable.unlure_obj_sun, R.string.s3_sleep_wake, false)).forEach { (art, label, isBed) ->
            val value = if (isBed) bed else wake
            val set = { d: Int -> haptics.tick(); val v = ((value + d) % 1440 + 1440) % 1440; if (isBed) onBed(v) else onWake(v) }
            val spoken = stringResource(label) + " " + s3Clock(value)
            Column(Modifier.weight(1f).s3Lit(20.dp).padding(horizontal = 10.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(painterResource(art), contentDescription = null, modifier = Modifier.size(30.dp))
                    S3Label(stringResource(label), color = S3Ink2)
                }
                Text(s3Clock(value), style = MaterialTheme.typography.displaySmall.storySerif().copy(fontSize = 40.sp, fontWeight = FontWeight.Light), color = S3Ink,
                    modifier = Modifier.padding(top = 6.dp).semantics { contentDescription = spoken })
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    S3Step("−", stringResource(R.string.s3_earlier)) { set(-15) }
                    S3Step("+", stringResource(R.string.s3_later)) { set(15) }
                }
            }
        }
    }
    // noon to noon, so the night is one unbroken band in the middle
    val x = { m: Int -> (((m - 720) % 1440 + 1440) % 1440) / 1440f }
    val left by animateFloatAsState(x(bed), tween(300), label = "band left")
    val width by animateFloatAsState(len / 1440f, tween(300), label = "band width")
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, start = 2.dp, end = 2.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("12", "18", "00", "06", "12").forEach { Text(it, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = S3Ink3) }
    }
    Canvas(Modifier.fillMaxWidth().padding(top = 7.dp).height(12.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(Color(0xFF1F1F24), cornerRadius = r)
        val l = size.width * left; val w = (size.width * width).coerceAtMost(size.width - l)
        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF2B3A6B), Color(0xFF4B4A80), Color(0xFF6D5A8A), S3Gold), startX = l, endX = l + w), Offset(l, 0f), Size(w, size.height), r)
    }
    Text(if (len % 60 == 0) stringResource(R.string.s3_sleep_len_h, len / 60) else stringResource(R.string.s3_sleep_len, len / 60, len % 60),
        style = MaterialTheme.typography.titleMedium.storySerif().copy(fontSize = 19.sp, fontWeight = FontWeight.Normal), color = S3Gold2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    S3Changes(listOf(
        stringResource(R.string.s3_sleep_ch_quiet, s3Clock(bed - 30)),
        stringResource(R.string.s3_sleep_ch_day, s3Clock(wake))
    ), "", Modifier.padding(top = 14.dp))
    S3AirBelow()
}

/** A round − or + button, 44 dp so it is easy to hit. */
@Composable
internal fun S3Step(sign: String, spoken: String, onClick: () -> Unit) {
    Box(Modifier.size(width = 54.dp, height = 44.dp).clip(CircleShape).background(Color(0xFF26262A)).clickable(role = Role.Button, onClickLabel = spoken, onClick = onClick)
        .semantics { contentDescription = spoken }, contentAlignment = Alignment.Center) {
        Text(sign, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), color = S3Gold2, modifier = Modifier.clearAndSetSemantics {})
    }
}

// ───────────────────────────── How it leaves you ─────────────────────────────

internal val S3Feel = listOf("tired" to R.drawable.unlure_obj_moon, "guilty" to R.drawable.unlure_obj_drop, "behind" to R.drawable.unlure_obj_hourglass,
    "anxious" to R.drawable.unlure_obj_wave, "numb" to R.drawable.unlure_obj_dial, "lonely" to R.drawable.unlure_obj_broken, "fine" to R.drawable.unlure_obj_sun)

/**
 * Chips, each with its brass object, in an even grid of two (owner, 7 Dec: rows of one, two and three
 * looked untidy), room for the person's own word, and the pause screen's line built live.
 */
@Composable
internal fun ColumnScope.S3FeelStep(feel: Set<String>, own: String, onToggle: (String) -> Unit, onOwn: (String) -> Unit) {
    val haptics = rememberHisnHaptics()
    var open by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    val locale = appLocale()
    S3QuestionCount(6)
    S3Title(stringResource(R.string.s3_feel_title), stringResource(R.string.s3_feel_title_em))
    val cells = S3Feel.map { (key, art) -> S3Cell(stringResource(UnrotAnswers.feelTitle(key)), key in feel, art) { haptics.tick(); onToggle(key) } } +
        (if (own.isNotBlank()) S3Cell(own, true, R.drawable.unlure_obj_pencil) { haptics.tick(); onOwn("") }
         else S3Cell(stringResource(R.string.s3_own_words), false, null, outline = true) { open = !open })
    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cells.chunked(2).forEachIndexed { r, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { c, cell -> S3GridChip(cell, Modifier.weight(1f).riseIn(r * 2 + c)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    if (open && own.isBlank()) {
        val add = { val v = draft.trim(); if (v.isNotEmpty()) { onOwn(v.lowercase(locale)); draft = ""; open = false; haptics.tick() } }
        S3Field(draft, { draft = it }, "", stringResource(R.string.s3_feel_own_hint), max = 40, words = false, modifier = Modifier.padding(top = 12.dp), onDone = add,
            trailing = { S3Chip(stringResource(R.string.s3_add), true) { add() } })
    }
    Spacer(Modifier.weight(1f).heightIn(min = 20.dp))
    val words = S3Feel.map { it.first }.filter { it in feel && it != "fine" }.map { stringResource(UnrotAnswers.feelWord(it)) } + listOfNotNull(own.takeIf { it.isNotBlank() })
    val line = if (words.isEmpty()) stringResource(R.string.s3_feel_pause_empty)
        else stringResource(R.string.s3_feel_pause, words.take(2).joinToString(stringResource(R.string.answers_and)))
    S3PauseCard(line, words.isNotEmpty(), Modifier.padding(bottom = 10.dp))
}

/** One cell of an answer grid: its words, whether it is picked, its brass object, and what a tap does. */
internal class S3Cell(val text: String, val on: Boolean, val art: Int?, val outline: Boolean = false, val onClick: () -> Unit)

/** A chip that fills its cell of the grid, so every row is the same: object, then words that shrink a little rather than wrap. */
@Composable
internal fun S3GridChip(cell: S3Cell, modifier: Modifier = Modifier) {
    val on = cell.on
    Row(
        modifier.s3PickBurst(on, !cell.outline).height(58.dp).clip(CircleShape)
            .background(if (cell.outline) Color.Transparent else if (on) Color(0x33E7C684) else Color(0xFF1D1D20))
            .drawWithContent {
                drawContent()
                val c = if (on) S3Gold.copy(alpha = .9f) else if (cell.outline) S3Gold.copy(alpha = .45f) else S3Edge
                drawRoundRect(c, cornerRadius = CornerRadius(size.height / 2, size.height / 2), style = Stroke(1.5.dp.toPx()))
            }
            .clickable(role = Role.Checkbox, onClick = cell.onClick).semantics { selected = on }
            .padding(start = if (cell.art != null) 9.dp else 18.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (cell.art != null) Image(painterResource(cell.art), contentDescription = null, modifier = Modifier.size(38.dp))
        else Text("+", style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = S3Gold2, modifier = Modifier.clearAndSetSemantics {})
        androidx.compose.foundation.text.BasicText(
            cell.text.removePrefix("+ ").removePrefix("＋ "),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.5.sp, color = if (on || cell.outline) S3Gold2 else S3Ink),
            maxLines = 1, softWrap = false,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 16.5.sp, stepSize = .5.sp),
            modifier = Modifier.weight(1f)
        )
    }
}

// ───────────────────────────── What you will do instead ─────────────────────────────

internal val S3Instead = listOf("sleep" to R.drawable.unlure_obj_moon, "read" to R.drawable.unlure_obj_book, "train" to R.drawable.unlure_obj_bolt,
    "friends" to R.drawable.unlure_obj_heart, "study" to R.drawable.unlure_obj_notebook, "make" to R.drawable.unlure_obj_pencil,
    "outside" to R.drawable.unlure_obj_map, "family" to R.drawable.unlure_obj_chat)
