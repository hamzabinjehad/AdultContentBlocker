package app.hisn.android.nativeshell

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.File

/**
 * The Friday harvest's share card as a real picture: the night painting, "Hisn", the nights of light
 * and this week's sealed days. It says nothing about what is blocked, and nothing else about the person.
 */
internal object HisnHabitShare {
    private const val W = 1080
    private const val H = 720

    @SuppressLint("DiscouragedApi")
    private fun font(context: Context, name: String): Typeface? = runCatching {
        val id = context.resources.getIdentifier(name, "font", context.packageName)
        if (id == 0) null else androidx.core.content.res.ResourcesCompat.getFont(context, id)
    }.getOrNull()

    fun render(context: Context, name: String, nights: Int, line: String, arabic: Boolean): Bitmap? = runCatching {
        val bgId = HisnArt.id(context, "hisn_bg_layl")
        if (bgId == 0) return null
        val bg = BitmapFactory.decodeResource(context.resources, bgId) ?: return null
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        // Centre-crop the painting, a little below the middle so the mosque and hills stay in.
        val scale = maxOf(W.toFloat() / bg.width, H.toFloat() / bg.height)
        val sw = (W / scale).toInt().coerceAtMost(bg.width)
        val sh = (H / scale).toInt().coerceAtMost(bg.height)
        val sx = (bg.width - sw) / 2
        val sy = ((bg.height - sh) * 0.7f).toInt()
        c.drawBitmap(bg, Rect(sx, sy, sx + sw, sy + sh), Rect(0, 0, W, H), Paint(Paint.FILTER_BITMAP_FLAG))
        c.drawColor(0x40000000)
        val pad = 64f
        fun paint(size: Float, face: Typeface?) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt(); textSize = size; typeface = face
        }
        fun draw(text: String, p: TextPaint, top: Float) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, p, (W - 2 * pad).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(if (arabic) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
                .build()
            c.save(); c.translate(pad, top); layout.draw(c); c.restore()
        }
        draw(name, paint(64f, font(context, if (arabic) "hisn_naskh_bold" else "hisn_young_serif")), pad - 10f)
        val numberPaint = paint(200f, font(context, "hisn_outfit_semibold"))
        draw(nights.toString(), numberPaint, H - pad - 64f - 230f)
        draw(line, paint(44f, font(context, if (arabic) "hisn_plex_medium" else "hisn_outfit_medium")), H - pad - 64f)
        out
    }.getOrNull()

    /** Text to any app that takes text. */
    fun shareText(context: Context, text: String) {
        runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
    }

    fun share(context: Context, picture: Bitmap, fileName: String = "hisn-week.png") {
        runCatching {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, fileName)
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", file)
            val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            // The thumbnail in the share sheet, and read access for whichever app is picked.
            send.clipData = android.content.ClipData.newRawUri(null, uri)
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    }
}

