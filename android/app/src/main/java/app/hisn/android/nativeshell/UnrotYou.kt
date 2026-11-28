package app.hisn.android.nativeshell

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.hisn.android.GlassMoments
import app.hisn.android.R
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val YouGold = Color(0xFFE7C684)
private val YouGoldLight = Color(0xFFF7E6BB)
private val YouMuted = Color(0xFFA99D86)

/**
 * The top of Unrot's You tab, as the Glasshouse prototype draws it (Opal's profile, Forest's
 * share card): the sprout as an avatar, the person's name and day, their reason in their words,
 * a small record of what they have grown, and "Share your sprout". The record and the card hold
 * time given back, trees and gold seams only: nothing about adult content, ever.
 */
@Composable
internal fun UnrotYouHero(state: HisnState, onEdit: () -> Unit) {
    val context = LocalContext.current
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { resumes++; onPauseOrDispose { } }
    val wins by produceState<WinsSummary?>(null, resumes, state.personal.day) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { Wins.read(context, state) }.getOrNull()
        }
    }
    val summary = state.personal
    val givenBack = wins?.givenBackMs ?: 0L
    // The avatar and the stage follow the plant's water, like the glass on Today.
    val water = remember(wins, resumes, summary.day) { GlassWater.read(context, summary.day, wins) }
    val stage = water.stage
    val trees = remember(wins) { wins?.let { maxOf(woodTrees(it, GlassMoments.brokenDay(context)).size, it.day) } ?: 0 }
    val seams = remember(resumes) { GlassMoments.seams(context) }
    val locale = appLocale()
    val since = remember(summary.day, locale) {
        LocalDate.now().minusDays((summary.day - 1).coerceAtLeast(0).toLong()).format(DateTimeFormatter.ofPattern("d MMM", locale))
    }
    val stageName = stringResource(glassStageName(stage))
    val cardLine = stringResource(R.string.share_sprout_line)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // The sprout as the avatar: the empty glass painting with the live plant inside.
            Box(
                Modifier.size(88.dp)
                    .drawBehind { drawCircle(Brush.radialGradient(listOf(Color(0xFFE7C684).copy(alpha = .22f), Color.Transparent), radius = size.minDimension * .8f), radius = size.minDimension * .8f) }
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF3A2C14), Color(0xFF100C07))))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .04f))), CircleShape)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center
            ) {
                Image(painterResource(glassArt(stage)), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.requiredSize(150.dp))
            }
            Column(Modifier.weight(1f)) {
                // No name yet: the place for it is shown, and tapping it opens the form.
                if (summary.name.isBlank()) Text(stringResource(R.string.you_add_name),
                    style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 24.sp),
                    color = YouMuted,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onEdit)
                        .drawBehind {
                            drawLine(Color(0xFFE7C684).copy(alpha = .55f), androidx.compose.ui.geometry.Offset(0f, size.height - 1.dp.toPx()), androidx.compose.ui.geometry.Offset(size.width, size.height - 1.dp.toPx()),
                                1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 7f)))
                        }.padding(bottom = 3.dp).semantics { heading() })
                else Text(summary.name,
                    style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 27.sp),
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
                if (summary.day == 1) Text(stringResource(R.string.you_gardener_today, since),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (summary.day > 0) Text(stringResource(R.string.you_day_since, summary.day, since),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Their reason, in their words; tapping it edits it. Until it is written, it is the one thing
        // this page asks for, with the page's only gold button (design/…-core/day1.html).
        val shape = RoundedCornerShape(20.dp)
        if (summary.reason.isEmpty()) {
            val ask = RoundedCornerShape(26.dp)
            Column(
                Modifier.fillMaxWidth().unrotFrame(ask, hero = true).clip(ask)
                    .background(Brush.verticalGradient(listOf(Color(0xFF211E19), Color(0xFF151412))))
                    .drawBehind { drawRect(Brush.verticalGradient(listOf(Color(0xFFE7C684).copy(alpha = .12f), Color.Transparent), endY = size.height * .6f)) }
                    .padding(18.dp)
            ) {
                Text(stringResource(R.string.you_ask_label), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = .4.sp),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = Color(0xFFE7C684))
                Text(stringResource(R.string.you_ask_title), style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 26.sp, lineHeight = 30.sp),
                    color = Color.White, modifier = Modifier.padding(top = 7.dp))
                Text(stringResource(R.string.you_ask_body), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = YouMuted,
                    modifier = Modifier.padding(top = 3.dp, bottom = 14.dp))
                UnrotGoldButton(stringResource(R.string.you_ask_go), Modifier.fillMaxWidth(), onClick = onEdit)
            }
        } else Column(
            Modifier.fillMaxWidth().unrotFrame(shape).clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF211E19), Color(0xFF151412))))
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.you_edit), onClick = onEdit)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(stringResource(R.string.you_reason_label), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = YouMuted)
            Text(
                if (summary.reason.isNotEmpty()) stringResource(R.string.personal_quote, summary.reason) else stringResource(R.string.you_no_note),
                style = if (summary.reason.isNotEmpty()) MaterialTheme.typography.titleLarge.storySerif() else MaterialTheme.typography.bodyMedium,
                color = if (summary.reason.isNotEmpty()) Color.White else YouMuted
            )
        }
        // The record: what they have grown, never what they were shielded from.
        // Only what has really grown is listed: a new person sees their stage, not a wall of zeros.
        val record = buildList {
            if (givenBack >= 60_000L) add(Wins.short(givenBack) to stringResource(R.string.you_record_given))
            if (trees > 0) add(trees.toString() to androidx.compose.ui.res.pluralStringResource(R.plurals.you_record_trees, trees))
            if (water.jarTrees > 0) add(water.jarTrees.toString() to androidx.compose.ui.res.pluralStringResource(R.plurals.you_record_jars, water.jarTrees))
            if (seams > 0) add(seams.toString() to androidx.compose.ui.res.pluralStringResource(R.plurals.you_record_seams, seams))
            add(stageName to stringResource(R.string.you_record_stage))
        }
        record.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (value, label) -> RecordTile(value, label, Modifier.weight(1f)) }
            }
        }
        // Share your sprout: a quiet slab. Gold on this page belongs to nothing; sharing is an offer, not the job.
        val haptics = rememberHisnHaptics()
        TodaySlab(R.drawable.unrot_3d_leaf, stringResource(R.string.share_sprout), stringResource(R.string.share_sprout_sub)) {
            haptics.tap()
            shareSproutCard(context, stage, stageName, Wins.short(givenBack), cardLine)
        }
        // The hand that shows each place once: here it can be asked back (UnrotCoach.kt).
        TodaySlab(R.drawable.unrot_3d_point, stringResource(R.string.co_again), stringResource(R.string.co_again_sub)) {
            Coach.reset(context); Tour.reset(context, false)
            android.widget.Toast.makeText(context, R.string.co_again_done, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun RecordTile(value: String, label: String, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.unrotFrame(shape).clip(shape).background(Color(0xFF151412))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .clearAndSetSemantics { contentDescription = "$value, $label" },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 24.sp), color = Color(0xFFF5F1E9), maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = YouMuted, maxLines = 2)
    }
}

/** The card shared as a picture: the sprout, its stage and the time given back. Nothing else. */
internal fun shareSproutCard(context: Context, stage: Int, stageName: String, givenBack: String, line: String) {
    runCatching {
        val w = 1080; val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint().apply {
            shader = RadialGradient(w / 2f, h * .38f, h * .75f, intArrayOf(0xFF3A2810.toInt(), 0xFF0B0805.toInt()), null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        ContextCompat.getDrawable(context, glassArt(stage))?.let { art ->
            art.setBounds(140, 90, w - 140, 90 + (w - 280))
            art.draw(canvas)
        }
        fun text(size: Float, color: Int, bold: Boolean, spacing: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; textAlign = Paint.Align.CENTER; letterSpacing = spacing
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        canvas.drawText("UNROT", w / 2f, 1000f, text(34f, 0xFFE7C684.toInt(), true, .3f))
        canvas.drawText(stageName, w / 2f, 1070f, text(54f, 0xFFFFFFFF.toInt(), true))
        val big = text(120f, 0xFFF7E6BB.toInt(), true).apply {
            shader = LinearGradient(0f, 1100f, 0f, 1230f, 0xFFFFE6A0.toInt(), 0xFFE0A93A.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawText(givenBack, w / 2f, 1205f, big)
        canvas.drawText(line, w / 2f, 1275f, text(40f, 0xFFA99D86.toInt(), false))
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "sprout.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
