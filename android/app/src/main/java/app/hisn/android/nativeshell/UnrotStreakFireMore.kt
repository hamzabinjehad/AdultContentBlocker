package app.hisn.android.nativeshell

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hisn.android.R
import app.hisn.android.StreakFireAlarm
import app.hisn.core.StreakFire
import app.hisn.core.StreakNight
import java.io.File
import java.time.LocalDate
import java.time.format.TextStyle
import kotlinx.coroutines.delay

/*
 * The streak fire, part two (design/unlure-streak-2026-12-07/BUILD-v2.md): the quick look from
 * Today's pill, the story card, the chime, and the streak page's settings rows. Unlure only.
 * Never anything about what is blocked: only the number, the fire and "days strong".
 */

/** The streak fire's own switches. */
internal object UnrotFireSettings {
    private const val PREFS = "unrot-fire"
    val version = mutableIntStateOf(0)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun get(context: Context, key: String, default: Boolean) = runCatching { prefs(context).getBoolean(key, default) }.getOrDefault(default)
    private fun put(context: Context, key: String, on: Boolean) {
        runCatching { prefs(context).edit().putBoolean(key, on).apply() }
        version.intValue++
    }

    fun sounds(context: Context) = get(context, "sounds", true)
    fun setSounds(context: Context, on: Boolean) = put(context, "sounds", on)
    fun evening(context: Context) = get(context, "evening", false)
    fun setEvening(context: Context, on: Boolean) { put(context, "evening", on); StreakFireAlarm.changed(context) }
    fun night(context: Context) = get(context, "night", false)
    fun setNight(context: Context, on: Boolean) { put(context, "night", on); StreakFireAlarm.changed(context) }

    /** The last time the app came to the front, for "not sent if opened after 21:00". */
    fun openedAt(context: Context): Long = runCatching { prefs(context).getLong("openedAt", 0L) }.getOrDefault(0L)
    fun setOpenedAt(context: Context, ms: Long) { runCatching { prefs(context).edit().putLong("openedAt", ms).apply() } }
    /** The calendar day (epoch day) the evening line last went out. */
    fun eveningSent(context: Context): Long = runCatching { prefs(context).getLong("eveningSent", Long.MIN_VALUE) }.getOrDefault(Long.MIN_VALUE)
    fun setEveningSent(context: Context, day: Long) { runCatching { prefs(context).edit().putLong("eveningSent", day).apply() } }
}

/**
 * The chime (sound/streak_chime.wav, our own: a rising whoosh, then two notes). Played on a game
 * stream so it follows the media volume, and never when the phone is on silent or vibrate.
 */
internal object UnrotFireSound {
    private var pool: SoundPool? = null
    private var sound = 0
    @Volatile private var ready = false
    @Volatile private var waiting = false

    fun play(context: Context) {
        runCatching {
            if (!UnrotFireSettings.sounds(context)) return
            val audio = context.getSystemService(AudioManager::class.java)
            if (audio == null || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            val p = pool ?: SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            ).build().also { made ->
                pool = made
                made.setOnLoadCompleteListener { sp, id, status ->
                    if (status != 0) return@setOnLoadCompleteListener
                    ready = true
                    if (waiting) { waiting = false; sp.play(id, .8f, .8f, 1, 0, 1f) }
                }
                sound = made.load(context.applicationContext, R.raw.streak_chime, 1)
            }
            if (ready) p.play(sound, .8f, .8f, 1, 0, 1f) else waiting = true
        }
    }
}

// ---- pictures: the widget, the notification and the story card ------------------------------------

/** The fire drawn into bitmaps with the same paths as the screens ([drawFire]). */
internal object UnrotFireArt {
    /** The number the fire shows: 0 once today has put it out. */
    fun shown(fire: StreakFire.Read): Int = if (fire.todayState == StreakFire.TODAY_OUT) 0 else fire.run

    /** Draws the fire, [width] wide and 1.2 x [width] tall, with its top-left at [left], [top]. */
    fun drawFire(canvas: android.graphics.Canvas, look: FireLook, crown: Boolean, left: Float, top: Float, width: Float, glow: Boolean = false) {
        canvas.save()
        canvas.translate(left, top)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(canvas), Size(width, width * 1.2f)) {
            drawFire(look, crown, glow = glow)
        }
        canvas.restore()
    }

    /** The fire alone, for a notification's picture. */
    fun fire(look: FireLook, crown: Boolean, px: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val w = px / 1.2f
        drawFire(android.graphics.Canvas(bitmap), look, crown, (px - w) / 2f, 0f, w)
        return bitmap
    }

    private fun sans(context: Context): Typeface {
        val font = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.unrot_sans_bold) }.getOrNull()
        return Typeface.create(font ?: Typeface.SANS_SERIF, Typeface.BOLD)
    }

    /** The home-screen widget: the fire and the number under it, square. */
    fun widget(context: Context, fire: StreakFire.Read, px: Int = 360): Bitmap {
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val look = FireLook.of(fire)
        val n = shown(fire)
        val w = px * .50f
        drawFire(canvas, look, fire.tier() == StreakFire.CROWN, (px - w) / 2f, px * .03f, w, glow = true)
        val text = "%,d".format(java.util.Locale.getDefault(), n)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.ink.toArgb(); typeface = sans(context); textAlign = Paint.Align.CENTER
            textSize = px * (if (text.length > 4) .20f else .27f)
        }
        canvas.drawText(text, px / 2f, px * .95f, paint)
        return bitmap
    }

    /** The 9:16 story card (1080 x 1920): night tinted by the fire, a glow, the fire, the number, "days strong", the site. */
    fun story(context: Context, fire: StreakFire.Read): Bitmap {
        val w = 1080; val h = 1920
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val look = FireLook.of(fire.tier())
        val c = look.c
        val n = shown(fire)
        // The night, tinted by the fire's deepest colour.
        val top = lerp(Color(0xFF0B0A10), c[0], .20f); val bottom = lerp(Color(0xFF060609), c[0], .07f)
        canvas.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, w * .18f, h.toFloat(), top.toArgb(), bottom.toArgb(), Shader.TileMode.CLAMP) })
        // A soft glow behind the fire.
        canvas.drawPaint(Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w / 2f, h * .42f, w * .78f, intArrayOf(c[1].copy(alpha = .38f).toArgb(), c[1].copy(alpha = .10f).toArgb(), 0), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
        })
        // Sparks rising, always in the same places.
        val spark = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 14) {
            val x = w * (((i * 37 + 11) % 100) / 100f)
            val y = h * (.16f + ((i * 53) % 60) / 100f)
            spark.color = c[if (i % 3 == 0) 3 else 2].copy(alpha = .25f + (i % 4) * .12f).toArgb()
            canvas.drawCircle(x, y, 5f + (i % 3) * 3f, spark)
        }
        val fw = 520f
        drawFire(canvas, look, fire.tier() == StreakFire.CROWN, (w - fw) / 2f, 380f, fw, glow = true)
        val sans = sans(context)
        val number = "%,d".format(java.util.Locale.getDefault(), n)
        canvas.drawText(number, w / 2f, 1290f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c[2].toArgb(); typeface = sans; textAlign = Paint.Align.CENTER
            textSize = if (number.length > 4) 220f else 280f
        })
        canvas.drawText(context.resources.getQuantityString(R.plurals.uf_strong, n), w / 2f, 1400f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c[3].toArgb(); typeface = sans; textAlign = Paint.Align.CENTER; textSize = 76f
        })
        canvas.drawText(context.getString(R.string.uf_site), w / 2f, h - 120f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c[3].copy(alpha = .75f).toArgb(); typeface = sans; textAlign = Paint.Align.CENTER; textSize = 44f; letterSpacing = .04f
        })
        return bitmap
    }

    private fun lerp(a: Color, b: Color, t: Float) = Color(
        a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)

    /** Writes the story card to the share folder and returns the file. */
    fun storyFile(context: Context, fire: StreakFire.Read): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "streak-fire.png")
        val bitmap = story(context, fire)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    /** Shares the story card with the plain line ("23 days strong. unlure.app"). Nothing while the fire is not lit. */
    fun share(context: Context, fire: StreakFire.Read) {
        val n = shown(fire)
        if (n <= 0) return
        runCatching {
            val file = storyFile(context, fire)
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", file)
            val line = context.resources.getQuantityString(R.plurals.uf_share_line, n, n)
            val send = Intent(Intent.ACTION_SEND).setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TEXT, line)
                .putExtra(Intent.EXTRA_SUBJECT, line)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(line, uri)
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { android.util.Log.w("UnrotFire", "Story card could not be shared", it) }
    }
}

// ---- the streak page: Share and the settings rows -------------------------------------------------

/** "Share" by the big number: the story card. Dimmed and silent while the fire is not lit. */
@Composable
internal fun FireShareChip(fire: StreakFire.Read, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val on = UnrotFireArt.shown(fire) > 0
    val shape = CircleShape
    Box(modifier.heightIn(min = 40.dp).clip(shape).border(2.dp, FireOrange.copy(alpha = if (on) .8f else .25f), shape)
        .clickable(enabled = on, role = Role.Button) { UnrotFireArt.share(context, fire) }
        .padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.uf_share), style = MaterialTheme.typography.labelLarge.copy(fontFamily = fireSans(), fontWeight = FontWeight.Black),
            color = if (on) FireOrange else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f))
    }
}

/** Streak sounds, then the Reminders: the evening line and the fire at night (BUILD-v2 1 and 5). */
@Composable
internal fun FireSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = rememberHisnHaptics()
    val v = UnrotFireSettings.version.intValue
    val sounds = remember(v) { UnrotFireSettings.sounds(context) }
    val evening = remember(v) { UnrotFireSettings.evening(context) }
    val night = remember(v) { UnrotFireSettings.night(context) }
    // Turning a reminder on asks for notifications first (Android 13+); it stays off if refused.
    var asking by remember { mutableStateOf<String?>(null) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) when (asking) { "evening" -> UnrotFireSettings.setEvening(context, true); "night" -> UnrotFireSettings.setNight(context, true) }
        asking = null
    }
    fun turnOn(which: String) {
        if (StreakFireAlarm.canNotify(context) || android.os.Build.VERSION.SDK_INT < 33) {
            if (which == "evening") UnrotFireSettings.setEvening(context, true) else UnrotFireSettings.setNight(context, true)
        } else {
            asking = which
            runCatching { ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) }.onFailure { asking = null }
        }
    }
    Column(modifier.fillMaxWidth()) {
        FireCard {
            FireSwitchRow(stringResource(R.string.uf_sounds), null, sounds) { haptics.toggle(it); UnrotFireSettings.setSounds(context, it); if (it) UnrotFireSound.play(context) }
        }
        Text(stringResource(R.string.uf_reminders), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(top = 22.dp, bottom = 8.dp).semantics { heading() })
        FireCard {
            FireSwitchRow(stringResource(R.string.uf_evening), stringResource(R.string.uf_evening_sub), evening) {
                haptics.toggle(it); if (it) turnOn("evening") else UnrotFireSettings.setEvening(context, false)
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Color.White.copy(alpha = .08f))
            FireSwitchRow(stringResource(R.string.uf_night), stringResource(R.string.uf_night_sub), night) {
                haptics.toggle(it); if (it) turnOn("night") else UnrotFireSettings.setNight(context, false)
            }
        }
    }
}

@Composable
private fun FireSwitchRow(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Switch) { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        UnrotSwitch(on = on, onChange = onChange)
    }
}

// ---- the quick look -------------------------------------------------------------------------------

/**
 * Tapping Today's fire pill: a small sheet with the fire, this week, how long until today counts
 * and the rest days. "See streak" opens the page (BUILD-v2 2).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnrotFireQuickLook(fire: StreakFire.Read, onDismiss: () -> Unit, onSeeStreak: () -> Unit) {
    val context = LocalContext.current
    val look = FireLook.of(fire)
    val n = UnrotFireArt.shown(fire)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var minute by remember { mutableIntStateOf(UnrotTrees.minuteNow(context)) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); minute = UnrotTrees.minuteNow(context) } }
    val dayEnd = remember { UnrotTrees.dayEndHour(context) }
    val left = StreakNight.minutesLeft(minute, dayEnd)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF1C1916)) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StreakFireGlyph(look, 52.dp, crown = fire.tier() == StreakFire.CROWN)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(pluralStringResource(R.plurals.uf_n_days, n, n), style = MaterialTheme.typography.headlineSmall.copy(fontFamily = fireSans(), fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black), color = look.ink)
                    Text(if (n == 0) stringResource(R.string.uf_quick_unlit) else quickTierLine(fire.run), style = MaterialTheme.typography.bodyMedium, color = muted)
                }
            }
            QuickWeek(fire, Modifier.padding(top = 16.dp))
            val counts = when (fire.todayState) {
                StreakFire.TODAY_REST -> stringResource(R.string.uf_today_rest)
                StreakFire.TODAY_OUT -> stringResource(R.string.uf_today_out)
                else -> if (dayEnd == 0) stringResource(R.string.uf_counts_midnight) else stringResource(R.string.uf_counts_at, "%02d:00".format(dayEnd))
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(counts, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (fire.todayState != StreakFire.TODAY_OUT) Text(stringResource(R.string.uf_left, StreakNight.left(left, false)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
            }
            FireBarThin(StreakNight.dayGone(minute, dayEnd), Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                StreakFireGlyph(FireLook.BLUE, 18.dp, live = false)
                Spacer(Modifier.width(6.dp))
                Text(pluralStringResource(R.plurals.uf_rest_held, fire.restHeld, fire.restHeld), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.uf_see) + " ›", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = fireSans(), fontWeight = FontWeight.Black), color = FireOrange,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onSeeStreak).padding(horizontal = 8.dp, vertical = 10.dp))
            }
        }
    }
}

/** "Flame · Gold fire in 7 days", or after the crown "Crown · next ring in 40 days". */
@Composable
private fun quickTierLine(run: Int): String {
    val at = StreakFire.nextChangeAt(run)
    return if (run >= StreakFire.YEAR) stringResource(R.string.uf_quick_ring, tierName(run), nDays(at - run))
    else stringResource(R.string.uf_quick_next, tierName(run), stringResource(tierWord(StreakFire.tier(at))), nDays(at - run))
}

@Composable
private fun FireBarThin(part: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = .10f))) {
        if (part > 0f) Box(Modifier.fillMaxWidth(part.coerceIn(0f, 1f)).height(8.dp).clip(CircleShape)
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(FireOrange, Color(0xFFFFC53D)))))
    }
}

/** This week, Monday to Sunday: clean days ticked, rest days blue, out days grey, today ringed. */
@Composable
private fun QuickWeek(fire: StreakFire.Read, modifier: Modifier = Modifier) {
    val locale = appLocale()
    val today = LocalDate.ofEpochDay(fire.today)
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    Row(modifier.fillMaxWidth()) {
        for (i in 0 until 7) {
            val date = monday.plusDays(i.toLong())
            val isToday = date == today
            val kind = fire.day(date.toEpochDay())
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(date.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isToday) FireOrange else MaterialTheme.colorScheme.onSurfaceVariant)
                val fill = when {
                    kind == StreakFire.DAY_CLEAN -> FireOrange
                    kind == StreakFire.DAY_REST -> Ice
                    kind == StreakFire.DAY_OUT -> Color(0xFF4A4540)
                    else -> Color.White.copy(alpha = .08f)
                }
                Box(Modifier.padding(top = 5.dp).size(30.dp).clip(CircleShape).background(fill)
                    .then(if (isToday) Modifier.border(2.5.dp, when (fire.todayState) {
                        StreakFire.TODAY_REST -> Ice; StreakFire.TODAY_OUT -> Color(0xFF77716B); else -> FireOrange }, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center) {
                    if (kind == StreakFire.DAY_CLEAN) Text("✓", color = Color.White, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black))
                }
            }
        }
    }
}
