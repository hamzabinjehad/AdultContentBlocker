package app.hisn.android.nativeshell

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The home hero's painted background, made to live. The whole scene drifts slowly, mist slides
 * between the hills, and each sky has its own life: stars twinkle and one falls now and then, the
 * mosque's lamp flickers, the sun breathes, clouds and birds cross.
 *
 * With "Follows the day" on ([HisnLooks.phase]) the picture itself changes at the person's prayer
 * times, and the day shows in it: the moon has the shape of the Hijri date and moves through the
 * night, one gold star stands for each night kept, the lamp burns brighter once today's three are
 * done, and more birds fly on Friday.
 *
 * Everything is placed in the painting's own 720 x 1280 pixels and mapped the same way the picture
 * is cropped (fill, anchored bottom centre), so the lamp stays on the mosque on every screen.
 * [scroll] is how far the hero has scrolled up, in pixels: the picture follows at a third of that,
 * so it sits behind the cards. With "Remove animations" on, the picture is still.
 */
@Composable
internal fun HisnLivingSky(
    look: HisnLook, modifier: Modifier = Modifier, nights: Int = 0, dayDone: Boolean = false, scroll: () -> Float = { 0f }
) {
    val context = LocalContext.current
    val still = LocalReduceMotion.current
    val nowMin = rememberNowMinutes(30_000)
    LaunchedEffect(nowMin) { HisnLooks.refresh(context) }
    val phase = HisnLooks.phase.value
    var t by remember { mutableFloatStateOf(0f) } // seconds since the scene first showed
    if (!still) {
        val owner = LocalLifecycleOwner.current
        LaunchedEffect(owner) {
            // Only while the screen is in front; the clock keeps its place across pauses.
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var last = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    // Thirty pictures a second is plenty for motion this slow, and half the work.
                    if (now - last < 30_000_000L) continue
                    t += ((now - last) / 1e9f).coerceAtMost(0.1f)
                    last = now
                }
            }
        }
    }
    // What the day adds, read once a minute: the moon's shape and place, and whether it is Friday.
    val day = remember(phase, nowMin) {
        if (phase == null) null else runCatching {
            val today = java.time.LocalDate.now()
            val minute = HisnSkyDebug.minute(context)
            val hijri = HisnSkyDebug.hijriDay(context) ?: hijriOf(today).day
            SkyDay(
                moonLit = app.hisn.core.SkyClock.moonLit(hijri),
                moonWaxing = app.hisn.core.SkyClock.moonWaxing(hijri),
                night = app.hisn.core.SkyClock.nightProgress(minute, HisnPrayers.today(context, today).minutes),
                friday = today.dayOfWeek == java.time.DayOfWeek.FRIDAY
            )
        }.getOrNull()
    }

    Box(modifier.clipToBounds()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                // A slow breath in and a slide to the side, anchored at the bottom so the hills
                // never leave a gap; the extra width of the zoom covers the slide.
                val zoom = if (still) 1f else 1.035f + 0.025f * sin(t * TAU / 46f)
                scaleX = zoom; scaleY = zoom
                transformOrigin = TransformOrigin(0.5f, 1f)
                translationX = if (still) 0f else size.width * 0.004f * sin(t * TAU / 31f)
                translationY = scroll() * 0.33f
            }
        ) {
            // One sky melts into the next when a prayer time passes while the screen is open.
            Crossfade(phase, animationSpec = tween(if (still) 0 else 2600), label = "sky") { ph ->
                val bg = remember(ph, look) { HisnArt.id(context, ph?.backgroundName ?: look.backgroundName) }
                val scene = remember(ph, look, nights, dayDone, day?.friday) {
                    if (ph == null) Scene.of(look) else Scene.of(ph, nights, dayDone, day?.friday == true)
                }
                if (bg != 0) Image(
                    painterResource(bg), contentDescription = null, contentScale = ContentScale.Crop,
                    alignment = Alignment.BottomCenter, modifier = Modifier.fillMaxSize()
                )
                // Still pictures keep what belongs to the day (moon, gold stars); only motion stops.
                if (!still || ph != null) Canvas(Modifier.fillMaxSize()) { scene.draw(this, if (still) 0f else t, if (ph != null) day else null) }
            }
        }
    }
}

/** What today adds to a sky that follows the day. */
private class SkyDay(val moonLit: Float, val moonWaxing: Boolean, val night: Float, val friday: Boolean)

private const val TAU = (2 * PI).toFloat()
private const val ART_W = 720f
private const val ART_H = 1280f

private class Star(val x: Float, val y: Float, val r: Float, val period: Float, val phase: Float)
private class Mist(val y: Float, val width: Float, val height: Float, val seconds: Float, val start: Float, val alpha: Float)
private class Bird(val dx: Float, val dy: Float, val size: Float, val phase: Float)

/** What moves in one look, in the painting's own pixels. */
private class Scene(
    val stars: List<Star>,
    val starColor: Color,
    val falling: Boolean,
    val lamp: Offset?,
    val sun: Offset?,
    val sunColor: Color,
    val mist: List<Mist>,
    val mistColor: Color,
    val birds: List<Bird>,
    val birdColor: Color,
    val birdsY: Float,
    /** One for each night kept, in lamp gold. */
    val gold: List<Star> = emptyList(),
    /** 0 hides the moon; otherwise how strongly it shows (fainter in the sunset sky). */
    val moon: Float = 0f,
    val starDim: Float = 1f,
    /** Today's three are done: the mosque's lamp burns brighter. */
    val lampBright: Boolean = false,
    /** Seconds from one flock to the next. */
    val birdCycle: Float = 52f
) {
    private val wing = Path()
    private val lit = Path()
    private val spark = Path()

    fun draw(scope: DrawScope, t: Float, day: SkyDay? = null) = with(scope) {
        // The picture is scaled to fill and anchored bottom centre; follow the same mapping.
        val k = max(size.width / ART_W, size.height / ART_H)
        val ox = (size.width - ART_W * k) / 2f
        val oy = size.height - ART_H * k
        fun at(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)

        sun?.let { s ->
            // The light at the horizon swells and settles, like the first minutes of a sunrise.
            val breath = 0.5f + 0.5f * sin(t * TAU / 9f)
            val c = at(s.x, s.y)
            val r = (150f + 40f * breath) * k
            drawCircle(
                Brush.radialGradient(listOf(sunColor.copy(alpha = 0.20f + 0.16f * breath), sunColor.copy(alpha = 0f)), c, r),
                r, c
            )
        }

        stars.forEach { s ->
            val a = 0.5f + 0.5f * sin(t * TAU / s.period + s.phase)
            drawCircle(starColor.copy(alpha = (0.15f + 0.85f * a * a) * starDim), s.r * k * (0.8f + 0.3f * a), at(s.x, s.y))
        }

        // The nights kept: steadier and warmer than the other stars, each with a soft ring of light.
        gold.forEach { s ->
            val a = 0.5f + 0.5f * sin(t * TAU / s.period + s.phase)
            val c = at(s.x, s.y)
            // A small four-pointed star, so a night kept never reads as just another dot.
            val long = s.r * k * (2.1f + 0.5f * a)
            val waist = s.r * k * 0.42f
            spark.rewind()
            spark.moveTo(c.x, c.y - long)
            spark.quadraticBezierTo(c.x + waist, c.y - waist, c.x + long, c.y)
            spark.quadraticBezierTo(c.x + waist, c.y + waist, c.x, c.y + long)
            spark.quadraticBezierTo(c.x - waist, c.y + waist, c.x - long, c.y)
            spark.quadraticBezierTo(c.x - waist, c.y - waist, c.x, c.y - long)
            spark.close()
            drawCircle(Brush.radialGradient(listOf(GOLD.copy(alpha = 0.22f + 0.12f * a), GOLD.copy(alpha = 0f)), c, long * 1.9f), long * 1.9f, c)
            drawPath(spark, GOLD.copy(alpha = 0.82f + 0.18f * a))
        }

        if (moon > 0f && day != null) {
            // A growing moon is in the west after sunset and sinks; a shrinking one rises late in the east.
            // It keeps to the side of the sky, clear of the night count in the middle.
            val x = if (day.moonWaxing) 648f else 72f
            val y = if (day.moonWaxing) 505f + 150f * day.night else 665f - 150f * day.night
            drawMoon(at(x, y), 27f * k, day.moonLit, day.moonWaxing, moon)
        }

        if (falling) {
            // One falling star every 11 seconds, on a different path each time.
            val cycle = 11f
            val n = (t / cycle).toInt()
            val p = (t - n * cycle) / 0.9f
            if (n > 0 && p < 1f) {
                val sx = 120f + (n * 197 % 420)
                val sy = 500f + (n * 83 % 130)
                val head = at(sx + 190f * p, sy + 80f * p)
                val tail = at(sx + 190f * p - 70f, sy + 80f * p - 29f)
                val fade = sin(p * PI.toFloat())
                drawLine(
                    Brush.linearGradient(listOf(starColor.copy(alpha = 0f), starColor.copy(alpha = 0.9f * fade)), tail, head),
                    tail, head, 1.6f * k, StrokeCap.Round
                )
            }
        }

        lamp?.let { l ->
            // A flame is never steady: two slow waves and a quick one.
            val f = 0.62f + 0.2f * sin(t * 2.1f) + 0.12f * sin(t * 5.3f + 1f) + 0.06f * sin(t * 13f)
            val c = at(l.x, l.y)
            val r = (if (lampBright) 62f else 34f) * k
            val glow = if (lampBright) 0.8f else 0.55f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC560).copy(alpha = glow * f), Color(0x00FFC560)), c, r), r, c)
            drawCircle(Color(0xFFFFE2A0).copy(alpha = 0.9f * f), (if (lampBright) 3.6f else 2.6f) * k, c)
        }

        mist.forEach { m ->
            // Each bank crosses the valley and comes back in from the other side.
            val travel = ART_W + m.width
            val x = ((m.start + t / m.seconds) % 1f) * travel - m.width
            val c = at(x + m.width / 2f, m.y)
            val w = m.width * k
            val h = m.height * k
            val swell = 0.75f + 0.25f * sin(t * TAU / 17f + m.start * 9f)
            drawOval(
                Brush.radialGradient(listOf(mistColor.copy(alpha = m.alpha * swell), mistColor.copy(alpha = 0f)), c, w / 2f),
                Offset(c.x - w / 2f, c.y - h / 2f), Size(w, h)
            )
        }

        if (birds.isNotEmpty()) {
            // The flock takes 34 seconds to cross, then the sky is empty for a while.
            val cycle = birdCycle
            val n = (t / cycle).toInt()
            val p = (t - n * cycle) / minOf(34f, cycle - 4f)
            if (p < 1f) {
                val leftward = n % 2 == 1
                val lead = if (leftward) ART_W + 140f - p * (ART_W + 420f) else -140f + p * (ART_W + 420f)
                val rise = birdsY - 30f * p + (n * 61 % 40)
                birds.forEach { b ->
                    val bx = lead + if (leftward) b.dx else -b.dx
                    val by = rise + b.dy + 5f * sin(t * 1.3f + b.phase)
                    // Wings beat between raised and nearly flat.
                    val beat = sin(t * 7.2f + b.phase)
                    val lift = b.size * (0.12f + 0.42f * abs(beat))
                    val body = at(bx, by)
                    val span = b.size * k
                    wing.rewind()
                    wing.moveTo(body.x - span, body.y - lift * k)
                    wing.quadraticBezierTo(body.x - span * 0.45f, body.y - lift * k * 1.15f, body.x, body.y)
                    wing.quadraticBezierTo(body.x + span * 0.45f, body.y - lift * k * 1.15f, body.x + span, body.y - lift * k)
                    drawPath(wing, birdColor, style = Stroke(1.7f * k, cap = StrokeCap.Round))
                }
            }
        }
    }

    /**
     * The moon as it is tonight: the whole disc very faintly, and over it the lit part, bounded by
     * the edge of the disc on one side and the curved shadow line on the other.
     */
    private fun DrawScope.drawMoon(c: Offset, r: Float, fraction: Float, waxing: Boolean, strength: Float) {
        drawCircle(Brush.radialGradient(listOf(MOON.copy(alpha = 0.16f * strength * fraction), MOON.copy(alpha = 0f)), c, r * 3.2f), r * 3.2f, c)
        drawCircle(Color(0xFFB9B2E6).copy(alpha = 0.13f * strength), r, c)
        val f = fraction.coerceIn(0.03f, 1f)
        // The shadow line is half an ellipse: flat at half moon, bulging away from the light when fuller.
        val rx = r * abs(1f - 2f * f)
        lit.rewind()
        lit.arcTo(Rect(c.x - r, c.y - r, c.x + r, c.y + r), -90f, 180f, true)
        lit.arcTo(Rect(c.x - rx, c.y - r, c.x + rx, c.y + r), 90f, if (f < 0.5f) -180f else 180f, false)
        lit.close()
        // Drawn lit on the right (a growing moon, seen from the north); mirrored when it shrinks.
        scale(if (waxing) 1f else -1f, 1f, c) { drawPath(lit, MOON.copy(alpha = strength)) }
    }

    companion object {
        private val FLOCK = listOf(
            Bird(0f, 0f, 9f, 0f), Bird(26f, 13f, 8f, 1.3f), Bird(50f, -6f, 7.5f, 2.4f),
            Bird(71f, 21f, 7f, 0.7f), Bird(98f, 6f, 6.5f, 3.1f)
        )

        fun of(look: HisnLook): Scene = when (look) {
            HisnLook.LAYL -> Scene(
                stars = stars(46, top = 430f, bottom = 730f),
                starColor = Color(0xFFF3EEFF),
                falling = true,
                lamp = Offset(547f, 905f),
                sun = null, sunColor = Color.Transparent,
                mist = listOf(
                    Mist(905f, 520f, 70f, 95f, 0.1f, 0.16f),
                    Mist(985f, 640f, 80f, 130f, 0.6f, 0.13f)
                ),
                mistColor = Color(0xFF9C8FE8),
                birds = emptyList(), birdColor = Color.Transparent, birdsY = 0f
            )
            HisnLook.MADINAH -> Scene(
                stars = emptyList(), starColor = Color.Transparent, falling = false, lamp = null,
                sun = Offset(281f, 820f), sunColor = Color(0xFFFFF3C4),
                mist = listOf(
                    Mist(885f, 560f, 64f, 90f, 0.2f, 0.5f),
                    Mist(948f, 680f, 70f, 125f, 0.7f, 0.42f)
                ),
                mistColor = Color(0xFFF4F7EC),
                birds = FLOCK, birdColor = Color(0xFF0F4D3A).copy(alpha = 0.55f), birdsY = 690f
            )
            else -> Scene(
                stars = emptyList(), starColor = Color.Transparent, falling = false, lamp = null,
                sun = Offset(356f, 853f), sunColor = Color(0xFFFFE9B0),
                mist = listOf(
                    Mist(925f, 560f, 66f, 90f, 0.2f, 0.46f),
                    Mist(1000f, 680f, 74f, 125f, 0.7f, 0.38f)
                ),
                mistColor = Color(0xFFF7E6F2),
                birds = FLOCK, birdColor = Color(0xFF4A2F6E).copy(alpha = 0.55f), birdsY = 715f
            )
        }

        private val GOLD = Color(0xFFF2C45A)
        private val MOON = Color(0xFFF6EFD8)
        private val FLOCK2 = listOf(
            Bird(170f, -34f, 7f, 0.4f), Bird(196f, -20f, 6.5f, 1.9f), Bird(221f, -41f, 6f, 2.8f), Bird(150f, -12f, 6f, 3.6f)
        )
        /** At most this many gold stars; beyond it the sky would be all gold. */
        private const val GOLD_MAX = 60

        /** The sky of one part of the day, with what today adds to it. */
        fun of(phase: HisnSkyPhase, nights: Int, dayDone: Boolean, friday: Boolean): Scene {
            val gold = goldStars(nights.coerceIn(0, GOLD_MAX))
            val flock = if (friday) FLOCK + FLOCK2 else FLOCK
            val cycle = if (friday) 38f else 52f
            return when (phase) {
                HisnSkyPhase.SAHAR -> Scene(
                    stars = stars(74, top = 250f, bottom = 730f), starColor = Color(0xFFF3EEFF), falling = true,
                    lamp = Offset(547f, 905f), sun = null, sunColor = Color.Transparent,
                    mist = listOf(Mist(905f, 520f, 70f, 110f, 0.1f, 0.11f), Mist(985f, 640f, 80f, 150f, 0.6f, 0.09f)),
                    mistColor = Color(0xFF8C84DA),
                    birds = emptyList(), birdColor = Color.Transparent, birdsY = 0f,
                    gold = gold, moon = 1f, lampBright = dayDone
                )
                HisnSkyPhase.ISHA -> Scene(
                    stars = stars(52, top = 250f, bottom = 730f), starColor = Color(0xFFF3EEFF), falling = true,
                    lamp = Offset(547f, 905f), sun = null, sunColor = Color.Transparent,
                    mist = listOf(Mist(905f, 520f, 70f, 95f, 0.1f, 0.16f), Mist(985f, 640f, 80f, 130f, 0.6f, 0.13f)),
                    mistColor = Color(0xFF9C8FE8),
                    birds = emptyList(), birdColor = Color.Transparent, birdsY = 0f,
                    gold = gold, moon = 1f, lampBright = dayDone
                )
                HisnSkyPhase.MAGHRIB -> Scene(
                    // The first stars, high up where the sky has already turned.
                    stars = stars(16, top = 250f, bottom = 470f), starColor = Color(0xFFFFF1E0), falling = false, lamp = null,
                    sun = Offset(356f, 853f), sunColor = Color(0xFFFFB45E),
                    mist = listOf(Mist(925f, 560f, 66f, 100f, 0.2f, 0.22f), Mist(1000f, 680f, 74f, 135f, 0.7f, 0.18f)),
                    mistColor = Color(0xFFF2A8B4),
                    // Birds going home against the last light.
                    birds = flock, birdColor = Color(0xFF24122F).copy(alpha = 0.7f), birdsY = 700f,
                    gold = gold.take(gold.size / 3), moon = 0.82f, starDim = 0.6f, birdCycle = cycle
                )
                HisnSkyPhase.FAJR -> Scene(
                    // The last stars before the light takes them.
                    stars = stars(9, top = 250f, bottom = 430f), starColor = Color(0xFFFFFFFF), falling = false, lamp = null,
                    sun = Offset(356f, 853f), sunColor = Color(0xFFFFE9B0),
                    mist = listOf(
                        Mist(925f, 560f, 66f, 90f, 0.2f, 0.46f), Mist(1000f, 680f, 74f, 125f, 0.7f, 0.38f),
                        Mist(455f, 430f, 54f, 260f, 0.15f, 0.34f), Mist(560f, 320f, 40f, 310f, 0.65f, 0.26f)
                    ),
                    mistColor = Color(0xFFF7E6F2),
                    birds = flock, birdColor = Color(0xFF4A2F6E).copy(alpha = 0.55f), birdsY = 715f,
                    starDim = 0.45f, birdCycle = cycle
                )
                HisnSkyPhase.DAY -> Scene(
                    stars = emptyList(), starColor = Color.Transparent, falling = false, lamp = null,
                    sun = Offset(281f, 820f), sunColor = Color(0xFFFFF3C4),
                    mist = listOf(
                        Mist(885f, 560f, 64f, 90f, 0.2f, 0.5f), Mist(948f, 680f, 70f, 125f, 0.7f, 0.42f),
                        // Clouds, high and slow.
                        Mist(440f, 460f, 58f, 240f, 0.1f, 0.5f), Mist(540f, 340f, 44f, 300f, 0.55f, 0.4f), Mist(620f, 260f, 34f, 270f, 0.8f, 0.3f)
                    ),
                    mistColor = Color(0xFFF4F7EC),
                    birds = flock, birdColor = Color(0xFF0F4D3A).copy(alpha = 0.55f), birdsY = 690f, birdCycle = cycle
                )
                HisnSkyPhase.ASR -> Scene(
                    stars = emptyList(), starColor = Color.Transparent, falling = false, lamp = null,
                    sun = Offset(281f, 820f), sunColor = Color(0xFFFFD98A),
                    mist = listOf(
                        Mist(885f, 560f, 64f, 100f, 0.2f, 0.42f), Mist(948f, 680f, 70f, 135f, 0.7f, 0.34f),
                        Mist(450f, 440f, 54f, 260f, 0.3f, 0.36f), Mist(560f, 320f, 42f, 320f, 0.75f, 0.28f)
                    ),
                    mistColor = Color(0xFFFFEFC8),
                    birds = flock, birdColor = Color(0xFF4A3A10).copy(alpha = 0.55f), birdsY = 690f, birdCycle = cycle
                )
            }
        }

        /** The nights kept, spread over the upper sky by a fixed sequence: the same sky every evening, one star more. */
        private fun goldStars(count: Int): List<Star> = List(count) { i ->
            val a = frac(i * 0.61803f + 0.37f)
            val b = frac(i * 0.75488f + 0.09f)
            Star(
                x = 22f + a * (ART_W - 44f),
                // Below the greeting, above the hills.
                y = 400f + b * 310f,
                r = 2.2f + 0.9f * frac(i * 0.4142f),
                period = 5.5f + 4f * frac(i * 0.3719f),
                phase = TAU * frac(i * 0.5187f)
            )
        }

        /** The same stars every time, spread by a fixed sequence rather than chance. */
        private fun stars(count: Int, top: Float, bottom: Float): List<Star> = List(count) { i ->
            val a = frac(i * 0.61803f + 0.13f)
            val b = frac(i * 0.75488f + 0.41f)
            val c = frac(i * 0.56984f + 0.77f)
            Star(
                x = 14f + a * (ART_W - 28f),
                y = top + b * (bottom - top),
                r = 1.1f + 1.3f * c * c,
                period = 2.6f + 4.4f * frac(i * 0.3719f),
                phase = TAU * frac(i * 0.2187f)
            )
        }

        private fun frac(v: Float) = v - v.toInt()
    }
}
