package app.hisn.android.nativeshell

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The Islamic edition's three looks. The person can pick one in onboarding and Tools, or let the
 * look follow their day (see [HisnLooks]):
 *  - Fajr: dawn rose and indigo (light)
 *  - Madinah: ivory, emerald and gold (light)
 *  - Layl: night indigo and lamp gold (dark)
 * The look replaces the light/dark setting in this edition: Layl is the dark one. The general
 * edition never reads this.
 */
enum class HisnLook(val key: String, val dark: Boolean, val t: LookTokens) {
    FAJR(
        "fajr", false, LookTokens(
            sky = Color(0xFFFBF1EC), ink = Color(0xFF241640), sub = Color(0xFF6D6280),
            card = Color(0xFFFFFFFF), line = Color(0xFFEFE3EA), pri = Color(0xFF2B1A5E),
            priInk = Color(0xFFFFFFFF), acc = Color(0xFFC8862F), soft = Color(0xFFF5EBF1),
            deep = Color(0xFF2B1A5E), deepInk = Color(0xFFFFFFFF), helpTop = Color(0xFFFBE2DD),
            helpBottom = Color(0xFFF6D3D6), helpInk = Color(0xFF3A1830), chip = Color(0xFFEFE6F6),
            ring = Color(0x1F2B1A5E)
        )
    ),
    MADINAH(
        "madinah", false, LookTokens(
            sky = Color(0xFFF7F4EA), ink = Color(0xFF13261E), sub = Color(0xFF5C6B62),
            card = Color(0xFFFFFFFF), line = Color(0xFFE5E7DC), pri = Color(0xFF0F4D3A),
            priInk = Color(0xFFFFFFFF), acc = Color(0xFFB8862B), soft = Color(0xFFEEF2E8),
            deep = Color(0xFF0F3D2F), deepInk = Color(0xFFFFFFFF), helpTop = Color(0xFFF7EAD6),
            helpBottom = Color(0xFFF2DCC5), helpInk = Color(0xFF3A2614), chip = Color(0xFFE5EFE6),
            ring = Color(0x240F4D3A)
        )
    ),
    LAYL(
        "layl", true, LookTokens(
            sky = Color(0xFF14132C), ink = Color(0xFFEFEBFA), sub = Color(0xFFA9A5C6),
            card = Color(0xFF1F1E3E), line = Color(0xFF302E57), pri = Color(0xFFE9C46A),
            priInk = Color(0xFF1B1530), acc = Color(0xFFE9C46A), soft = Color(0xFF24234A),
            deep = Color(0xFF0D0C24), deepInk = Color(0xFFEFEBFA), helpTop = Color(0xFF2C1A36),
            helpBottom = Color(0xFF3A1D33), helpInk = Color(0xFFF6E3EA), chip = Color(0xFF2A2952),
            ring = Color(0x29E9C46A)
        )
    );

    /** The background picture painted behind the home hero (hisn flavor resource). */
    val backgroundName: String get() = "hisn_bg_$key"

    /** A full Material scheme, so the shared protection and settings screens follow the look too. */
    fun scheme(base: ColorScheme): ColorScheme = base.copy(
        primary = t.pri,
        onPrimary = t.priInk,
        primaryContainer = t.chip,
        onPrimaryContainer = t.ink,
        inversePrimary = if (dark) t.deep else t.acc,
        secondary = t.sub,
        onSecondary = t.card,
        secondaryContainer = t.soft,
        onSecondaryContainer = t.ink,
        tertiary = t.acc,
        onTertiary = if (dark) t.priInk else Color.White,
        tertiaryContainer = t.chip,
        onTertiaryContainer = t.ink,
        background = t.sky,
        onBackground = t.ink,
        surface = t.sky,
        onSurface = t.ink,
        surfaceVariant = t.soft,
        onSurfaceVariant = t.sub,
        surfaceTint = t.pri,
        outline = t.sub,
        outlineVariant = t.line,
        surfaceBright = t.card,
        surfaceDim = t.soft,
        surfaceContainerLowest = t.card,
        surfaceContainerLow = t.card,
        surfaceContainer = t.card,
        surfaceContainerHigh = t.soft,
        surfaceContainerHighest = t.line
    )

    companion object {
        fun of(key: String?): HisnLook = entries.firstOrNull { it.key == key } ?: FAJR
    }
}

data class LookTokens(
    val sky: Color,
    val ink: Color,
    val sub: Color,
    val card: Color,
    val line: Color,
    val pri: Color,
    val priInk: Color,
    val acc: Color,
    val soft: Color,
    val deep: Color,
    val deepInk: Color,
    val helpTop: Color,
    val helpBottom: Color,
    val helpInk: Color,
    val chip: Color,
    val ring: Color
) {
    /** The Help button's red; the same in every look so it is never mistaken. */
    val help: Color get() = Color(0xFFD64545)
    val kept: Color get() = Color(0xFF2FB36B)
}

/**
 * One of the six skies of "Follows the day". Each wears one of the three looks, so the cards and
 * text turn with the sky: dawn rose at Fajr, green by day, night indigo from sunset.
 * The order is [app.hisn.core.SkyClock]'s.
 */
enum class HisnSkyPhase(val look: HisnLook, val backgroundName: String) {
    SAHAR(HisnLook.LAYL, "hisn_bg_sahar"),
    FAJR(HisnLook.FAJR, "hisn_bg_fajr"),
    DAY(HisnLook.MADINAH, "hisn_bg_madinah"),
    ASR(HisnLook.MADINAH, "hisn_bg_asr"),
    MAGHRIB(HisnLook.LAYL, "hisn_bg_maghrib"),
    ISHA(HisnLook.LAYL, "hisn_bg_layl_clear");

    companion object {
        /** The sky for this minute at the person's place, from the prayer times worked out on the phone. */
        fun now(context: Context): HisnSkyPhase =
            entries[app.hisn.core.SkyClock.phase(HisnSkyDebug.minute(context), HisnPrayers.today(context).minutes)]
    }
}

/**
 * The look, app-wide. Either one the person chose ("ui.look"), or, by default, the one that
 * follows their day ("ui.look.auto"): then [phase] says which sky is up and [current] is its look.
 */
object HisnLooks {
    private const val PREFS = "hisn-native"
    private const val KEY = "ui.look"
    private const val AUTO = "ui.look.auto"

    /** The look the app wears now. */
    val current = mutableStateOf(HisnLook.FAJR)
    /** The look the person picked; worn when [auto] is off. */
    val chosen = mutableStateOf(HisnLook.FAJR)
    val auto = mutableStateOf(true)
    /** The sky of this hour while the look follows the day; null with a fixed look. */
    val phase = mutableStateOf<HisnSkyPhase?>(null)
    private var loaded = false
    private var checkedAt = 0L

    fun load(context: Context): HisnLook {
        if (!loaded) {
            loaded = true
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            chosen.value = HisnLook.of(prefs.getString(KEY, null))
            auto.value = prefs.getBoolean(AUTO, true)
            if (!auto.value) current.value = chosen.value
        }
        refresh(context)
        return current.value
    }

    /** Looks at the clock again, at most twice a minute: cheap enough to call from any screen. */
    fun refresh(context: Context, force: Boolean = false) {
        if (!auto.value) return
        val t = android.os.SystemClock.elapsedRealtime()
        if (!force && phase.value != null && t - checkedAt < 30_000) return
        checkedAt = t
        val p = runCatching { HisnSkyPhase.now(context.applicationContext) }.getOrNull() ?: return
        if (phase.value != p) phase.value = p
        if (current.value != p.look) current.value = p.look
    }

    fun set(context: Context, look: HisnLook) {
        chosen.value = look
        auto.value = false
        phase.value = null
        current.value = look
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, look.key).putBoolean(AUTO, false).apply()
    }

    fun followDay(context: Context) {
        auto.value = true
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(AUTO, true).apply()
        refresh(context, force = true)
    }
}

/**
 * Test builds only: `adb shell settings put global hisn_sky_minute 990` shows the sky of 16:30, and
 * `hisn_sky_hijri_day 14` the moon of the 14th. Release builds never read these.
 */
internal object HisnSkyDebug {
    private fun read(context: Context, key: String): Int? =
        if (!app.hisn.android.BuildConfig.DEBUG) null
        else runCatching { android.provider.Settings.Global.getString(context.contentResolver, key)?.toIntOrNull() }.getOrNull()

    fun minute(context: Context): Int = read(context, "hisn_sky_minute")?.coerceIn(0, 1439)
        ?: java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) }

    fun hijriDay(context: Context): Int? = read(context, "hisn_sky_hijri_day")?.coerceIn(1, 30)
}

val LocalLook = staticCompositionLocalOf { HisnLook.FAJR }

/**
 * Hisn-only pictures (icons, backgrounds) live in the hisn flavor, so the general edition carries
 * none of them. Code here finds them by name and gets 0 where they do not exist.
 * hisn/res/raw/hisn_keep.xml keeps them through resource shrinking.
 */
object HisnArt {
    private val cache = HashMap<String, Int>()

    @SuppressLint("DiscouragedApi")
    fun id(context: Context, name: String): Int = cache.getOrPut(name) {
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }

    fun icon(context: Context, name: String): Int = id(context, "hisn_ic_$name")
}
