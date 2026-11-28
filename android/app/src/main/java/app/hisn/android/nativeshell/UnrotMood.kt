package app.hisn.android.nativeshell

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import app.hisn.android.FocusSession
import app.hisn.android.GlassMoments
import app.hisn.core.GlassMood

/**
 * Living colour (Unrot, dark theme): the app takes the colour of what the person is doing, so the
 * state of the day can be read before a word is. Green while the plant is rising, cool while a
 * Focus session runs, ember while the glass is cracked, indigo in quiet hours, grey after a slip,
 * and the lamp-lit gold once a crack is sealed. [HisnTheme] animates between them.
 *
 * Which state it is comes from [GlassMood.of]; this file only holds the palettes and reads the
 * three facts (the glass, Focus, quiet hours) the state is made from.
 */
internal object UnrotMood {
    /** Set by the Home hero, which already knows the quiet-hours rule and the minute. */
    val quietNow = mutableStateOf(false)

    private class Tones(
        val ground: Long, val bar: Long, val card: Long, val raised: Long, val track: Long,
        val ink: Long, val muted: Long, val gold: Long, val goldInk: Long
    )

    private fun tones(mood: GlassMood): Tones = when (mood) {
        GlassMood.HARD -> onyx(0xFFF1A67C, 0xFF260E02)
        GlassMood.SLIP -> onyx(0xFFCFC9BB, 0xFF1A1812)
        else -> restTones
    }

    /**
     * Onyx (November 2026): one near-black ground for every moment. Only the gold changes, and only
     * when the glass is hurt (ember) or broken (ash). The moment shows as a soft light at the top of
     * the screen instead ([glow]), so the app stays one calm room.
     */
    private fun onyx(gold: Long = 0xFFE7C684, goldInk: Long = 0xFF1C1404) =
        Tones(0xFF09090A, 0xFF0F0F10, 0xFF141415, 0xFF1F1F21, 0xFF2B2B2E, 0xFFF6F3ED, 0xFFA29E96, gold, goldInk)

    private val restTones = onyx()

    /** The light at the top of the screen for [mood]. */
    fun glow(mood: GlassMood): Color = when (mood) {
        GlassMood.GROWING -> Color(0x1C96B068)
        GlassMood.WORKING -> Color(0x266E96B2)
        GlassMood.HARD -> Color(0x33EC8C5C)
        GlassMood.NIGHT -> Color(0x2B7C80D6)
        GlassMood.SLIP -> Color(0x12BEBEBE)
        GlassMood.REST -> Color(0x1CE7C684)
    }

    /** The light now; set by [rememberUnrotMood], read by the backdrop. */
    val glowNow = mutableStateOf(glow(GlassMood.REST))

    /** [base] in the lamp-lit room, whatever it was. */
    fun restScheme(base: ColorScheme): ColorScheme = apply(base, restTones)

    /** [base] recoloured for [mood]; status and error colours stay as they are. */
    fun scheme(base: ColorScheme, mood: GlassMood): ColorScheme {
        return apply(base, tones(mood))
    }

    private fun apply(base: ColorScheme, t: Tones): ColorScheme {
        val ground = Color(t.ground); val gold = Color(t.gold); val ink = Color(t.ink)
        return base.copy(
            primary = gold, onPrimary = Color(t.goldInk), surfaceTint = gold,
            primaryContainer = gold.copy(alpha = 0.26f).compositeOver(ground),
            onPrimaryContainer = gold.copy(alpha = 0.7f).compositeOver(ink),
            secondaryContainer = Color(t.raised), onSecondaryContainer = ink,
            background = ground, onBackground = ink, surface = ground, onSurface = ink, surfaceDim = ground,
            surfaceVariant = Color(t.track), onSurfaceVariant = Color(t.muted),
            surfaceContainerLowest = Color.Black.copy(alpha = 0.35f).compositeOver(ground),
            surfaceContainerLow = Color(t.bar), surfaceContainer = Color(t.card),
            surfaceContainerHigh = Color(t.raised),
            surfaceContainerHighest = Color(t.track).copy(alpha = 0.6f).compositeOver(Color(t.raised)),
            surfaceBright = Color(t.track),
            outline = Color(t.muted).copy(alpha = 0.7f).compositeOver(ground),
            outlineVariant = Color(t.track).copy(alpha = 0.7f).compositeOver(ground)
        )
    }

    fun card(mood: GlassMood): Color? = Color(tones(mood).card)
    fun cardMuted(mood: GlassMood): Color? = Color(tones(mood).raised)
}

/** The colour of the moment, re-read when the glass changes and every few seconds besides. */
@Composable
internal fun rememberUnrotMood(): GlassMood {
    val context = LocalContext.current.applicationContext
    val version = GlassUi.version.intValue
    val quiet = UnrotMood.quietNow.value
    fun read() = runCatching {
        GlassMood.of(GlassMoments.now(context).look, FocusSession.until(context) > System.currentTimeMillis(), quiet)
    }.getOrDefault(GlassMood.REST)
    var mood by remember { mutableStateOf(read()) }
    LaunchedEffect(version, quiet) {
        while (true) {
            mood = read()
            UnrotMood.glowNow.value = UnrotMood.glow(mood)
            kotlinx.coroutines.delay(if (mood == GlassMood.HARD) 1_000 else 4_000)
        }
    }
    return mood
}
