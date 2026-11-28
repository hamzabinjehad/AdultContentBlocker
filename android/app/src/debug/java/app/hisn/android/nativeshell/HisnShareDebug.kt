package app.hisn.android.nativeshell

import android.content.Context
import android.graphics.Bitmap
import app.hisn.core.Sayings
import java.time.LocalDate

/** Debug-only: today's saying drawn as the share picture, for HisnWidgetPreviewActivity. */
object HisnShareDebug {
    @JvmStatic
    fun sayingPicture(context: Context): Bitmap? = runCatching {
        val lib = context.assets.open("sayings/sayings.tsv").use { Sayings.parse(String(it.readBytes(), Charsets.UTF_8)) }
        val pick = lib.daily(LocalDate.now().toEpochDay(), 0) ?: return null
        val ar = HisnReminderWords.arabic(context)
        // A contact sheet: four backgrounds in the post shape, side by side.
        val skies = listOf(PictureSky.NIGHT, PictureSky.DAWN, PictureSky.ONYX, PictureSky.PAPER)
        val tiles = skies.mapNotNull { HisnSayingPicture.render(context, pick, PictureShape.POST, it, PictureText.MEDIUM, ar) }
        val story = HisnSayingPicture.render(context, pick, PictureShape.STORY, PictureSky.SUNSET, PictureText.LARGE, ar) ?: return null
        val sheet = Bitmap.createBitmap(1080 * 2, 1350 * 2 + 1920, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(sheet)
        tiles.forEachIndexed { i, t -> canvas.drawBitmap(t, (i % 2) * 1080f, (i / 2) * 1350f, null) }
        canvas.drawBitmap(story, 0f, 2700f, null)
        sheet
    }.getOrNull()
}
