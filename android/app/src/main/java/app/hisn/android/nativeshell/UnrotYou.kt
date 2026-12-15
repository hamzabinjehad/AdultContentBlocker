package app.hisn.android.nativeshell

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
private val YouMuted = Color(0xFFA99D86)

/**
 * Unrot's You tab, app v2 (design/unrot-app-v2-2026-11-29): the person and their reason in their
 * own words, then three short groups. This week (trees, time given back, notes), Your day (when the
 * day ends, the evening question, notes) and More (Plus, privacy and help, every other setting one
 * level down). Counts come from the forest ([UnrotTrees]); nothing here is about adult content.
 */
@Composable
internal fun UnrotYouPage(state: HisnState, onOpen: (String) -> Unit, onForest: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { resumes++; onPauseOrDispose { } }
    val wins by produceState<WinsSummary?>(null, resumes, state.personal.day) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { Wins.read(context, state) }.getOrNull()
        }
    }
    val summary = state.personal
    val forest = remember(resumes, GlassUi.version.intValue, summary.day) { UnrotTrees.read(context, summary.day) }
    val stage = remember(resumes) { UnrotTrees.stage(context) }
    val weekFrom = forest.today - 6
    val treesThisWeek = forest.trees.count { it.day >= weekFrom && !it.dry }
    val givenWeek = remember(wins) {
        val from = java.time.LocalDate.ofEpochDay(weekFrom)
        wins?.gains?.filterKeys { !it.isBefore(from) }?.values?.sum() ?: 0L
    }
    val noteDays = remember(resumes) { runCatching { Notes.days(context) }.getOrDefault(emptyList()) }
    val notesThisWeek = remember(resumes, noteDays) {
        noteDays.filter { it >= weekFrom }.sumOf { Notes.day(context, java.time.LocalDate.ofEpochDay(it)).size }
    }
    val notesAll = remember(resumes, noteDays) { noteDays.sumOf { Notes.day(context, java.time.LocalDate.ofEpochDay(it)).size } }
    val locale = appLocale()
    val since = remember(summary.day, locale) {
        LocalDate.now().minusDays((summary.day - 1).coerceAtLeast(0).toLong()).format(DateTimeFormatter.ofPattern(datePattern("d MMM"), locale))
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The person: today's tree as the avatar, their name, and their reason in their own words.
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.fillMaxWidth().unrotFrame(shape, hero = true).clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF211E19), Color(0xFF151412))))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // The tree as a portrait medallion with this week as seven beads over it (premium pass 3):
            // gold for a day that grew a tree, a ring for today, faint for the rest.
            val week = remember(forest) {
                (0..6).map { i ->
                    val d = weekFrom + i
                    when {
                        d == forest.today -> 2
                        forest.trees.any { it.day == d && !it.dry } -> 1
                        else -> 0
                    }
                }
            }
            val beadsDesc = androidx.compose.ui.res.pluralStringResource(R.plurals.you_week_beads, treesThisWeek, treesThisWeek)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(148.dp).semantics { contentDescription = beadsDesc }
                        .drawBehind {
                            val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                            val r = size.minDimension / 2 - 6.dp.toPx()
                            fun at(i: Int): androidx.compose.ui.geometry.Offset {
                                val a = Math.toRadians((-195.0 + i * 35.0))
                                return androidx.compose.ui.geometry.Offset(c.x + r * Math.cos(a).toFloat(), c.y + r * Math.sin(a).toFloat())
                            }
                            drawArc(Color(0xFF3D372E), -195f, 210f, false, androidx.compose.ui.geometry.Offset(c.x - r, c.y - r),
                                androidx.compose.ui.geometry.Size(r * 2, r * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                            week.forEachIndexed { i, v ->
                                val p = at(i)
                                when (v) {
                                    1 -> { drawCircle(YouGold.copy(alpha = .30f), 7.dp.toPx(), p); drawCircle(YouGold, 4.5.dp.toPx(), p) }
                                    2 -> { drawCircle(Color(0xFF151412), 6.dp.toPx(), p); drawCircle(YouGold, 6.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx())) }
                                    else -> { drawCircle(Color(0xFF151412), 4.5.dp.toPx(), p); drawCircle(Color.White.copy(alpha = .14f), 4.5.dp.toPx(), p, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx())) }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(104.dp)
                            .drawBehind { drawCircle(Brush.radialGradient(listOf(YouGold.copy(alpha = .26f), Color.Transparent), radius = size.minDimension * .85f), radius = size.minDimension * .85f) }
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0xFF3A2C14), Color(0xFF100C07))))
                            .border(1.2.dp, Brush.verticalGradient(listOf(YouGold.copy(alpha = .55f), Color.White.copy(alpha = .05f))), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(painterResource(treeStageArt(stage, forest.todayKind, forest.todayDry)), contentDescription = null, modifier = Modifier.size(82.dp))
                    }
                }
                if (summary.name.isBlank()) Text(stringResource(R.string.you_add_name),
                    style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 23.sp), color = YouMuted,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { onOpen("personal") }
                        .heightIn(min = 40.dp).padding(horizontal = 8.dp).semantics { heading() })
                else Text(summary.name, style = MaterialTheme.typography.headlineSmall.storySerif().copy(fontSize = 25.sp),
                    color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
                if (summary.day == 1) Text(stringResource(R.string.you_gardener_today, since),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (summary.day > 0) Text(stringResource(R.string.you_day_since, summary.day, since),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (summary.reason.isEmpty()) {
                // Until it is written, the reason is the one thing this page asks for, with its only gold button.
                Text(stringResource(R.string.you_ask_title), style = MaterialTheme.typography.titleLarge.storySerif(), color = Color.White,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.you_ask_body), style = MaterialTheme.typography.bodyMedium, color = YouMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                UnrotGoldButton(stringResource(R.string.you_ask_go), Modifier.fillMaxWidth().padding(top = 4.dp)) { onOpen("personal") }
            } else {
                // The reason as the brass notebook (UnrotIdeasNote.kt): closed with the name and the day,
                // a tap opens it to the words; Edit inside goes to the editor.
                val written = remember(resumes, summary.reason) { CpNote.writtenDay(context) }
                CpNotebook(summary.name, summary.reason, written, Modifier.fillMaxWidth(), size = 132.dp,
                    onEdit = { haptics.tap(); onOpen("personal") })
                // See how the reason greets you when a page is closed (premium pass 3). Counts nothing.
                Text(stringResource(R.string.you_preview_block), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = YouGold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) {
                        haptics.tap()
                        context.startActivity(android.content.Intent(context, app.hisn.android.BlockActivity::class.java)
                            .putExtra("word", true).putExtra("preview", true))
                    }.padding(vertical = 10.dp))
            }
        }

        YouGroup(stringResource(R.string.you2_week))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = { haptics.nav(); onForest() })
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecordTile(treesThisWeek.toString(), androidx.compose.ui.res.pluralStringResource(R.plurals.you2_trees, treesThisWeek), Modifier.weight(1f))
            RecordTile(if (givenWeek >= 60_000L) Wins.short(givenWeek) else "0", stringResource(R.string.you2_given), Modifier.weight(1f))
            RecordTile(notesThisWeek.toString(), androidx.compose.ui.res.pluralStringResource(R.plurals.you2_notes, notesThisWeek), Modifier.weight(1f))
        }

        YouGroup(stringResource(R.string.you2_your_day))
        YouCard {
            UnrotEveningRows()
            YouDivider()
            YouRow(R.drawable.unrot_3d_notebook, stringResource(R.string.you2_notes_row),
                androidx.compose.ui.res.pluralStringResource(R.plurals.you2_notes_body, notesAll, notesAll)) { haptics.tap(); onOpen("notes") }
        }

        // Unlimited as an engraved brass plate (premium pass 3): the key floats, the name is cut in gold.
        run {
            val owned = remember(UnrotPlus.version.intValue) { UnrotPlus.active(context) }
            val float = androidx.compose.animation.core.rememberInfiniteTransition(label = "key")
            val bob by float.animateFloat(-3f, 3f, androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(2600), androidx.compose.animation.core.RepeatMode.Reverse), label = "bob")
            val reduce = LocalReduceMotion.current
            val plateShape = RoundedCornerShape(22.dp)
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(plateShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF2B2416), Color(0xFF17140F), Color(0xFF241E13))))
                    .border(1.dp, Brush.verticalGradient(listOf(YouGold.copy(alpha = .65f), YouGold.copy(alpha = .15f))), plateShape)
                    .clickable(role = Role.Button) { haptics.tap(); onOpen("plus") }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(painterResource(R.drawable.unlure_obj_key), contentDescription = null,
                    modifier = Modifier.size(52.dp).graphicsLayer { translationY = if (reduce) 0f else bob.dp.toPx(); rotationZ = if (reduce) 0f else bob * 2f })
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.plus_title), style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 21.sp,
                        shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = .6f), androidx.compose.ui.geometry.Offset(0f, 2f), 3f)), color = YouGold)
                    Text(stringResource(if (owned) R.string.plus_row_owned else R.string.plus_row_sub), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Chevron()
            }
        }

        YouGroup(stringResource(R.string.you2_more))
        YouCard {
            // Keep Unlure running (BEST-OF-BOTH 12): the maker's battery steps and the permissions, with how many need a look.
            val toCheck = state.phone.open + listOf("accessibility", "notifications").count { state.permissions[it] != true }
            YouRow(R.drawable.unrot_3d_flash, stringResource(R.string.us_keep_running),
                if (toCheck > 0) stringResource(R.string.bo_keep_check, toCheck) else stringResource(R.string.bo_keep_ready)) {
                haptics.tap(); onOpen(if (state.phone.open > 0) "phone" else "permissions")
            }
            YouDivider()
            val wavesOn = remember(UnrotWaves.version.intValue) { UnrotWaves.on(context) }
            YouSwitchRow(R.drawable.unrot_3d_leaf, stringResource(R.string.you2_waves), stringResource(R.string.you2_waves_body), wavesOn) {
                haptics.tap(); UnrotWaves.set(context, it)
            }
            YouDivider()
            YouRow(R.drawable.unrot_3d_point, stringResource(R.string.co_again), stringResource(R.string.co_again_sub)) {
                Coach.reset(context); Tour.reset(context, false)
                android.widget.Toast.makeText(context, R.string.co_again_done, android.widget.Toast.LENGTH_SHORT).show()
            }
            YouDivider()
            YouRow(R.drawable.unrot_3d_lock, stringResource(R.string.you2_privacy), stringResource(R.string.you2_privacy_body)) { haptics.tap(); onOpen("more") }
        }
    }
}

@Composable
private fun YouGroup(text: String) {
    Text(text.uppercase(appLocale()), style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = .8.sp, fontWeight = FontWeight.SemiBold),
        color = YouMuted, modifier = Modifier.padding(start = 4.dp, top = 12.dp).semantics { heading() })
}

@Composable
private fun YouCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().unrotFrame(shape).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer), content = content)
}

@Composable
private fun YouDivider() {
    Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
}

/** A row on You: a painted object, a bold line, a quiet line, a chevron. */
@Composable
internal fun YouRow(icon: Int, title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 2)
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        Chevron()
    }
}

/** A row on You with a switch in place of the chevron; the whole row flips it. */
@Composable
private fun YouSwitchRow(icon: Int, title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 2)
            Text(body, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = null, colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedTrackColor = YouGold, checkedThumbColor = Color(0xFF1A1610), checkedBorderColor = YouGold))
    }
}

@Composable
private fun RecordTile(value: String, label: String, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.unrotFrame(shape).clip(shape).background(Color(0xFF151412))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge.storySerif().copy(fontSize = 22.sp), color = Color(0xFFF5F1E9), maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = YouMuted, maxLines = 2)
    }
}

/**
 * The card shared as a picture: a tree painting, the forest's level, how many trees, and one line.
 * Nothing about adult content, ever.
 */
internal fun shareTreeCard(context: Context, art: Int, title: String, big: String, line: String) {
    runCatching {
        val w = 1080; val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint().apply {
            shader = RadialGradient(w / 2f, h * .38f, h * .75f, intArrayOf(0xFF3A2810.toInt(), 0xFF0B0805.toInt()), null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        ContextCompat.getDrawable(context, art)?.let { tree ->
            tree.setBounds(240, 140, w - 240, 140 + (w - 480))
            tree.draw(canvas)
        }
        fun text(size: Float, color: Int, bold: Boolean, spacing: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; textAlign = Paint.Align.CENTER; letterSpacing = spacing
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        canvas.drawText(app.hisn.android.BuildConfig.APP_NAME.uppercase(), w / 2f, 1000f, text(34f, 0xFFE7C684.toInt(), true, .3f))
        canvas.drawText(title, w / 2f, 1070f, text(54f, 0xFFFFFFFF.toInt(), true))
        val bigPaint = text(110f, 0xFFF7E6BB.toInt(), true).apply {
            shader = LinearGradient(0f, 1100f, 0f, 1230f, 0xFFFFE6A0.toInt(), 0xFFE0A93A.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawText(big, w / 2f, 1200f, bigPaint)
        canvas.drawText(line, w / 2f, 1275f, text(40f, 0xFFA99D86.toInt(), false))
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "forest.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
