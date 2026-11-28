package app.hisn.android.nativeshell

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.hisn.core.Sayings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Hisn's gate, the same outline everywhere (64 x 64 drawing, even-odd fill). */
private const val GATE = "M10 7h8v5h6V7h16v5h6V7h8v27c0 13-9 21.5-22 27C19 55.5 10 47 10 34zM24 52V36.5Q24 27.5 32 22.5Q40 27.5 40 36.5V52z"

/**
 * The gate in glass, as on iPhone (HisnGlassMark): a thin see-through white body so the colour behind
 * comes through, a bright edge, a shine across the top. [dark] is black glass for light backgrounds.
 */
@Composable
internal fun HisnGlassMark(size: Dp, dark: Boolean = false) {
    val path = remember { PathParser().parsePathString(GATE).toPath().apply { fillType = PathFillType.EvenOdd } }
    val body = if (dark) Color(0xFF15161B) else Color.White
    Canvas(Modifier.size(size).clearAndSetSemantics { }) {
        scale(this.size.width / 64f, pivot = Offset.Zero) {
            drawPath(path, Brush.verticalGradient(
                0f to body.copy(alpha = if (dark) 0.78f else 0.62f), 0.55f to body.copy(alpha = if (dark) 0.9f else 0.26f),
                1f to body.copy(alpha = if (dark) 0.98f else 0.44f), startY = 7f, endY = 61f))
            clipPath(path) {
                drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.6f), Color.Transparent), startY = -8f, endY = 30f),
                    topLeft = Offset(-5f, -8f), size = Size(62f, 38f))
            }
            drawPath(path, Brush.linearGradient(0f to Color.White, 0.5f to Color.White.copy(alpha = 0.3f), 1f to Color.White.copy(alpha = 0.8f),
                start = Offset(10f, 7f), end = Offset(54f, 61f)), style = Stroke(width = 1.6f))
        }
    }
}

/** The shape of the shared picture: tall for statuses, shorter for feeds, square. */
internal enum class PictureShape(val height: Int, val en: String, val ar: String) {
    STORY(1920, "Story", "قصة"), POST(1350, "Post", "منشور"), SQUARE(1080, "Square", "مربّع")
}

/** What is behind the words: six of the app's skies and four plain papers. */
internal enum class PictureSky(val image: String?, val en: String, val ar: String, val ink: Int, val accent: Int, val top: Int, val bottom: Int) {
    NIGHT("hisn_bg_layl", "Night", "الليل", -1, 0xFFF0C96B.toInt(), 0x6B080822, 0x38080822),
    LAST_THIRD("hisn_bg_sahar", "Before dawn", "السَّحَر", -1, 0xFFF0C96B.toInt(), 0x6B080822, 0x38080822),
    SUNSET("hisn_bg_maghrib", "Sunset", "المغرب", -1, 0xFFF0C96B.toInt(), 0x6B080822, 0x38080822),
    DAWN("hisn_bg_fajr", "Dawn", "الفجر", -1, 0xFFF0C96B.toInt(), 0x753A1E4A, 0x573A1E4A),
    DAY("hisn_bg_madinah", "Day", "النهار", -1, 0xFFF0C96B.toInt(), 0x750B2A21, 0x570B2A21),
    AFTERNOON("hisn_bg_asr", "Afternoon", "العصر", -1, 0xFFF0C96B.toInt(), 0x753A2410, 0x573A2410),
    ONYX(null, "Black", "أسود", -1, 0xFFD9A441.toInt(), 0xFF23242B.toInt(), 0xFF060608.toInt()),
    PAPER(null, "Paper", "ورق", 0xFF14261E.toInt(), 0xFFB8862B.toInt(), 0xFFFBF8EE.toInt(), 0xFFF3EEDD.toInt()),
    WHITE(null, "White", "أبيض", 0xFF14151A.toInt(), 0xFF9AA0AD.toInt(), 0xFFFFFFFF.toInt(), 0xFFF1F2F5.toInt()),
    SAND(null, "Sand", "رمل", 0xFF3A2A14.toInt(), 0xFF8A5A12.toInt(), 0xFFEFE2C6.toInt(), 0xFFE3D0A8.toInt());

    /** Light backgrounds take dark ink and the dark glass logo. */
    val light: Boolean get() = this == PAPER || this == WHITE || this == SAND
}

internal enum class PictureText(val scale: Float, val en: String, val ar: String) {
    SMALL(0.84f, "Small", "صغير"), MEDIUM(1f, "Medium", "متوسط"), LARGE(1.2f, "Large", "كبير")
}

/**
 * A saying as a picture: the glass logo and the name at the top, the saying large in the middle, and
 * under it the scholar's name with his book and page. Nothing about the person who shares it.
 */
internal object HisnSayingPicture {
    private const val W = 1080

    @SuppressLint("DiscouragedApi")
    private fun font(context: Context, name: String): Typeface? = runCatching {
        val id = context.resources.getIdentifier(name, "font", context.packageName)
        if (id == 0) null else androidx.core.content.res.ResourcesCompat.getFont(context, id)
    }.getOrNull()

    private fun paint(color: Int, size: Float, face: Typeface?) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = face }

    private fun layout(text: String, p: TextPaint, width: Int, spacing: Float = 1.2f, maxLines: Int = Int.MAX_VALUE) =
        StaticLayout.Builder.obtain(text, 0, text.length, p, width).setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL).setLineSpacing(0f, spacing).setMaxLines(maxLines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END).build()

    fun render(context: Context, saying: Sayings.Saying, shape: PictureShape, sky: PictureSky, size: PictureText, arabic: Boolean): Bitmap? = runCatching {
        val h = shape.height
        val out = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        backdrop(context, c, h, sky)
        val tall = shape == PictureShape.STORY
        val pad = 84
        val inner = W - 2 * pad

        // Top: the glass logo beside the name, centred as one group.
        val name = if (arabic) "حصن" else "Hisn"
        val namePaint = paint(sky.ink, if (tall) 72f else 63f, font(context, if (arabic) "hisn_naskh_bold" else "hisn_young_serif"))
        val mark = if (tall) 90f else 78f
        val nameWidth = namePaint.measureText(name)
        val topY = if (tall) 90f else 60f
        val group = mark + 27f + nameWidth
        val startX = (W - group) / 2f
        // Arabic reads right to left: the logo leads on the right.
        val markX = if (arabic) startX + nameWidth + 27f else startX
        val nameX = if (arabic) startX else startX + mark + 27f
        glass(c, markX, topY, mark, sky.light)
        val fm = namePaint.fontMetrics
        c.drawText(name, nameX, topY + mark / 2f - (fm.ascent + fm.descent) / 2f, namePaint)

        // Bottom: rule, the scholar, his book and page.
        val author = (if (arabic) (if (saying.book.authorAr == "ابن رجب الحنبلي") "ابن رجب" else saying.book.authorAr) else saying.book.authorEn)
        val who = layout(author, paint(sky.ink, if (tall) 66f else 57f, font(context, "hisn_naskh_bold")), inner, 1.1f, 1)
        val bookLine = saying.book.title + (if (arabic) " · ص " else " · p. ") + saying.pageLabel()
        val book = layout(bookLine, paint((sky.ink and 0x00FFFFFF) or 0xD1000000.toInt(), if (tall) 39f else 36f, font(context, "hisn_plex_medium")), W - 156, 1.3f, 2)
        val bottomPad = if (tall) 90 else 54
        val bookTop = h - bottomPad - book.height
        val whoTop = bookTop - 6 - who.height
        val ruleY = whoTop - (if (tall) 30f else 21f)
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sky.accent }
        c.drawRect(W / 2f - 138f, ruleY - 1.5f, W / 2f - 24f, ruleY + 1.5f, Paint(rule).apply { alpha = 178 })
        c.drawRect(W / 2f + 24f, ruleY - 1.5f, W / 2f + 138f, ruleY + 1.5f, Paint(rule).apply { alpha = 178 })
        c.save(); c.rotate(45f, W / 2f, ruleY); c.drawRect(W / 2f - 9f, ruleY - 9f, W / 2f + 9f, ruleY + 9f, rule); c.restore()
        draw(c, who, pad, whoTop.toFloat()); draw(c, book, 78, bookTop.toFloat())

        // Middle: the quotation mark and the saying, as large as its length and the room allow.
        val words = saying.text.replace(Regex("\\s+"), " ").trim()
        val n = words.length
        var px = (when { n <= 60 -> 34f; n <= 120 -> 28f; n <= 220 -> 23f; n <= 400 -> 18.5f; else -> 15f }) * 3f *
            (when (shape) { PictureShape.STORY -> 1f; PictureShape.POST -> 0.86f; PictureShape.SQUARE -> 0.74f }) * size.scale
        val quoteH = if (tall) 110 else 84
        val roomTop = topY + mark + 30f
        val room = ruleY - 40f - roomTop - quoteH
        val face = font(context, "hisn_amiri") ?: Typeface.SERIF
        var body = layout(words, paint(sky.ink, px, face), inner, 1.5f)
        while (body.height > room && px > 30f) { px *= 0.94f; body = layout(words, paint(sky.ink, px, face), inner, 1.5f) }
        if (!sky.light) body.paint.setShadowLayer(15f, 0f, 3f, 0x8C05051E.toInt())
        val blockTop = roomTop + (room - body.height) / 2f
        val quote = paint(sky.accent, if (tall) 186f else 144f, Typeface.create(Typeface.SERIF, Typeface.BOLD)).apply { textAlign = Paint.Align.CENTER }
        c.drawText("”", W / 2f, blockTop + quoteH * 0.95f, quote)
        draw(c, body, pad, blockTop + quoteH)
        if (sky.image == null) c.drawRect(33f, 33f, W - 33f, h - 33f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = sky.accent; alpha = 128 })
        out
    }.onFailure { android.util.Log.w("HisnSayingPicture", "Picture not drawn", it) }.getOrNull()

    private fun draw(c: Canvas, layout: StaticLayout, x: Int, y: Float) { c.save(); c.translate(x.toFloat(), y); layout.draw(c); c.restore() }

    private fun backdrop(context: Context, c: Canvas, h: Int, sky: PictureSky) {
        val veil = Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), sky.top, sky.bottom, Shader.TileMode.CLAMP) }
        val id = sky.image?.let { HisnArt.id(context, it) } ?: 0
        val bg = if (id != 0) BitmapFactory.decodeResource(context.resources, id) else null
        if (bg == null) { c.drawRect(0f, 0f, W.toFloat(), h.toFloat(), veil); return }
        // Fill the picture, keeping the painting's ground (hills, mosque) at the bottom.
        val scale = maxOf(W.toFloat() / bg.width, h.toFloat() / bg.height)
        val sw = (W / scale).toInt().coerceAtMost(bg.width)
        val sh = (h / scale).toInt().coerceAtMost(bg.height)
        val sx = (bg.width - sw) / 2
        val sy = bg.height - sh
        c.drawBitmap(bg, Rect(sx, sy, sx + sw, sy + sh), Rect(0, 0, W, h), Paint(Paint.FILTER_BITMAP_FLAG))
        c.drawRect(0f, 0f, W.toFloat(), h.toFloat(), veil)
    }

    /** The glass gate drawn straight onto the picture. */
    private fun glass(c: Canvas, x: Float, y: Float, size: Float, dark: Boolean) {
        val path = androidx.core.graphics.PathParser.createPathFromPathData(GATE).apply { fillType = Path.FillType.EVEN_ODD }
        val base = if (dark) 0x15161B else 0xFFFFFF
        fun a(alpha: Float) = ((alpha * 255).toInt() shl 24) or base
        c.save(); c.translate(x, y); c.scale(size / 64f, size / 64f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 7f, 0f, 61f, intArrayOf(a(if (dark) 0.78f else 0.62f), a(if (dark) 0.9f else 0.26f), a(if (dark) 0.98f else 0.44f)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            setShadowLayer(3.5f, 0f, 2f, 0x610B1030)
        }
        c.drawPath(path, fill)
        c.save(); c.clipPath(path)
        c.drawOval(RectF(-5f, -8f, 57f, 30f), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, -8f, 0f, 30f, 0x99FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP) })
        c.restore()
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f
            shader = LinearGradient(10f, 7f, 54f, 61f, intArrayOf(0xFFFFFFFF.toInt(), 0x4DFFFFFF, 0xCCFFFFFF.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        })
        c.restore()
    }

    private fun prefs(c: Context) = c.getSharedPreferences("hisn-native", Context.MODE_PRIVATE)
    fun shape(c: Context) = runCatching { PictureShape.valueOf(prefs(c).getString("share.shape", "") ?: "") }.getOrDefault(PictureShape.STORY)
    fun sky(c: Context) = runCatching { PictureSky.valueOf(prefs(c).getString("share.sky", "") ?: "") }.getOrDefault(PictureSky.NIGHT)
    fun text(c: Context) = runCatching { PictureText.valueOf(prefs(c).getString("share.text", "") ?: "") }.getOrDefault(PictureText.MEDIUM)
    fun remember(c: Context, shape: PictureShape, sky: PictureSky, text: PictureText) =
        prefs(c).edit().putString("share.shape", shape.name).putString("share.sky", sky.name).putString("share.text", text.name).apply()
}

/**
 * The share button of a saying. It opens the picker straight away: the picture with its choices, and a
 * plain "as text" button under it. (A drop-down menu here opened off screen for buttons low on the page.)
 */
@Composable
internal fun SayingShareMenu(saying: Sayings.Saying, anchor: @Composable (open: () -> Unit) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    anchor { picking = true }
    if (picking) SayingPicturePicker(saying) { picking = false }
}

/** The step before sharing a picture: pick the shape, the background and the text size, see it, share it. */
@Composable
private fun SayingPicturePicker(saying: Sayings.Saying, onClose: () -> Unit) {
    val look = LocalLook.current
    val context = LocalContext.current
    val arabic = isArabicUi()
    var shape by remember { mutableStateOf(HisnSayingPicture.shape(context)) }
    var sky by remember { mutableStateOf(HisnSayingPicture.sky(context)) }
    var size by remember { mutableStateOf(HisnSayingPicture.text(context)) }
    val picture by produceState<Bitmap?>(null, shape, sky, size) {
        value = withContext(Dispatchers.Default) { HisnSayingPicture.render(context, saying, shape, sky, size, arabic) }
    }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(look.t.card).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(ia("Share as a picture", "شارك صورةً"), color = look.t.ink, fontSize = 17.sp, fontFamily = HisnType.title(), fontWeight = FontWeight.Bold)
            Box(Modifier.heightIn(max = 330.dp).aspectRatio(1080f / shape.height).clip(RoundedCornerShape(12.dp)).background(look.t.soft)) {
                picture?.let { Image(it.asImageBitmap(), ia("Preview of the picture", "معاينة الصورة"), contentScale = ContentScale.Fit) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PictureShape.values().forEach { Chip(if (arabic) it.ar else it.en, it == shape) { shape = it } }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PictureSky.values().toList()) { option ->
                    val on = option == sky
                    Column(Modifier.clip(RoundedCornerShape(11.dp)).clickable { sky = option }, horizontalAlignment = Alignment.CenterHorizontally) {
                        val id = option.image?.let { HisnArt.id(context, it) } ?: 0
                        val frame = Modifier.width(62.dp).height(50.dp).clip(RoundedCornerShape(11.dp))
                            .border(if (on) 2.5.dp else 1.dp, if (on) look.t.pri else look.t.line, RoundedCornerShape(11.dp))
                        if (id != 0) Image(painterResource(id), null, frame, contentScale = ContentScale.Crop)
                        else Box(frame.background(Brush.verticalGradient(listOf(Color(option.top), Color(option.bottom)))))
                        Text(if (arabic) option.ar else option.en, color = if (on) look.t.ink else look.t.sub, fontSize = 11.5.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ia("Text size", "حجم الخط"), color = look.t.sub, fontSize = 13.sp)
                PictureText.values().forEach { Chip(if (arabic) it.ar else it.en, it == size) { size = it } }
            }
            HabitButton(ia("Share the picture", "شارك الصورة")) {
                picture?.let { HisnSayingPicture.remember(context, shape, sky, size); HisnHabitShare.share(context, it, "hisn-saying.png") }
            }
            HabitButton(ia("Share as text instead", "شارك نصًّا بدل الصورة"), quiet = true) {
                HisnHabitShare.shareText(context, "«${saying.text}»\n${HisnReminderWords.source(saying, arabic)}")
            }
            Text(ia("Close", "إغلاق"), color = look.t.sub, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClose).padding(horizontal = 18.dp, vertical = 8.dp))
            Spacer(Modifier.height(2.dp))
        }
    }
}
