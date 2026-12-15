package app.hisn.android.nativeshell

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hisn.core.HijriTabular
import app.hisn.core.PrayerPlaces
import app.hisn.core.PrayerTimes
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/** Arabic or English copy, side by side so neither can drift from the other. */
internal fun ia(en: String, ar: String): String = when {
    isArabicUi() -> hisnWords(ar)
    isGermanUi() -> GermanShell[en] ?: en
    else -> en
}

/** English or German copy for Unlure; every other language keeps the English. */
internal fun lang(en: String, de: String): String = if (isGermanUi()) de else en

/**
 * A word set inside a sentence: English lowers it ("oak tree"), German keeps its capital,
 * because German nouns ("Eiche", "Setzling") are always written with one.
 */
internal fun String.lowerInSentence(locale: Locale): String = if (isGermanUi()) this else lowercase(locale)

/** Time left before midnight for the streak fire: "3 h 20 m" in English, "3 Std. 20 Min." in German. */
internal fun streakLeftWords(totalMinutes: Int, minutes: Boolean): String {
    if (!isGermanUi()) return app.hisn.core.StreakNight.left(totalMinutes, minutes)
    val all = maxOf(0, totalMinutes); val h = all / 60; val m = all % 60
    return when {
        h == 0 -> "${maxOf(1, m)} Min."
        !minutes || m == 0 -> "$h Std."
        else -> "$h Std. $m Min."
    }
}

/** As [lowerInSentence], for the first letter only ("Sapling at 11" → "sapling at 11"). */
internal fun String.lowerFirstInSentence(locale: Locale): String =
    if (isGermanUi()) this else replaceFirstChar { it.lowercase(locale) }

/**
 * A date pattern as German writes it: a dot after the day ("d. MMM", "EEE, d. MMM").
 * Other languages get the pattern unchanged.
 */
internal fun datePattern(pattern: String): String {
    if (!isGermanUi()) return pattern
    return pattern
        .replace(Regex("^(E{3,4}),? d "), "$1, d. ")
        .replace(Regex("(?<![dD.])\\bd (M{3,4})"), "d. $1")
        .replace(Regex("\\bdd (M{3,4})"), "dd. $1")
}

private const val AR_WORD = "[\\u0621-\\u0652\\u0670]+"
private val WordRules = listOf(
    "المواقع والبحث والكلمات والصور الإباحية" to "مواقع الزنا وبحثه وكلماته وصوره",
    "المواقع والكلمات والصور الإباحية" to "مواقع الزنا وكلماته وصوره",
    "الكلمات والوسوم الإباحية" to "كلمات الزنا ووسومه",
    "المواقع والصور الإباحية" to "مواقع الزنا وصوره",
    "الكلمات والصور الإباحية" to "كلمات الزنا وصوره",
    "بأنها إباحية" to "بأنها للزنا",
)
private val WordPatterns = listOf(
    Regex("ال($AR_WORD) الإباحية") to "$1 الزنا",
    Regex("ال($AR_WORD) الإباحي(?![\\u0621-\\u064a])") to "$1 الزنا",
    Regex("($AR_WORD) إباحية") to "$1 زنا",
    Regex("($AR_WORD) إباحي(?![\\u0621-\\u064a])") to "$1 زنا",
)

/**
 * Hisn's Arabic, by the owner's choice: 1 2 3 rather than Arabic-Indic digits, and "الزنا" where
 * the general app says "الإباحي". The same rules write the hisn string overrides
 * (tools/hisn_arabic_overrides.py); this covers text built in code.
 */
internal fun hisnWords(text: String): String {
    if (!app.hisn.android.Edition.islamic) return text
    var t = text
    if (t.contains("إباح")) {
        for ((a, b) in WordRules) t = t.replace(a, b)
        for ((rx, to) in WordPatterns) t = rx.replace(t, to)
    }
    if (t.any { it in '٠'..'٩' }) {
        val b = StringBuilder(t.length)
        for (c in t) b.append(if (c in '٠'..'٩') ('0' + (c - '٠')) else c)
        t = b.toString()
    }
    return t
}

internal fun isArabicUi(): Boolean = UiLanguage.arabic ?: (Locale.getDefault().language == "ar")

/** German is Unlure's second language; the Islamic edition has no German words, so it never counts there. */
internal fun isGermanUi(): Boolean =
    !app.hisn.android.Edition.islamic && (UiLanguage.german ?: (Locale.getDefault().language == "de"))

/** The locale for dates and numbers the app writes itself: the phone's when the app has that language, else English. */
internal fun shownLocale(system: Locale?): Locale = when {
    system == null -> Locale.ENGLISH
    system.language == "ar" -> system
    system.language == "de" && !app.hisn.android.Edition.islamic -> system
    else -> Locale.ENGLISH
}

/**
 * The language the screen is drawn in, set by [HisnTheme] from the activity's configuration.
 * Locale.getDefault() is not enough: when the protection service starts the process before any
 * activity, it keeps the system language even though the app's own language is Arabic.
 */
internal object UiLanguage {
    @Volatile var arabic: Boolean? = null
    @Volatile var german: Boolean? = null
}

/**
 * Arabic screens of the Islamic edition count in 1 2 3. Some phones format %d in "ar" with
 * Arabic-Indic digits, so the activity's resources get the same language with Latin numbering;
 * every string resource, date and number format then follows without touching each call.
 */
fun arabicDigitsContext(base: Context): Context {
    if (!app.hisn.android.Edition.islamic) return base
    val config = base.resources.configuration
    val locale = androidx.core.os.ConfigurationCompat.getLocales(config)[0] ?: return base
    if (locale.language != "ar" || locale.getUnicodeLocaleType("nu") == "latn") return base
    val next = android.content.res.Configuration(config)
    next.setLocale(Locale.Builder().setLocale(locale).setUnicodeLocaleKeyword("nu", "latn").build())
    return base.createConfigurationContext(next)
}

/** The locale Compose observes, so month and day names follow a language change. */
@Composable
internal fun uiLocale(): Locale =
    androidx.core.os.ConfigurationCompat.getLocales(androidx.compose.ui.platform.LocalConfiguration.current)[0] ?: Locale.ENGLISH

/** Numbers in Arabic copy stay 1 2 3; kept as one place to change that. */
internal fun nums(s: String): String = s

internal fun nums(n: Int): String = nums(n.toString())

/** A number standing alone in large type. */
internal fun bigNum(n: Int): String = n.toString()

/** "3/5" in English; "3 من 5" in Arabic. */
/** "3/5", as the prototype writes it in both languages. */
internal fun ofCount(done: Int, total: Int): String = "\u200E$done/$total\u200E"

// ---------------- Hijri dates ----------------

internal data class HijriDay(val year: Int, val month: Int, val day: Int) {
    fun monthName(): String = if (isArabicUi()) HijriTabular.MONTHS_AR[month - 1] else HijriTabular.MONTHS_EN[month - 1]
    fun label(withYear: Boolean = false): String =
        nums("$day ") + monthName() + if (withYear) nums(" $year") + ia(" AH", " هـ") else ""
}

/** Umm al-Qura from the system calendar (Android 7+); the tabular calendar on Android 6. */
internal fun hijriOf(date: LocalDate): HijriDay {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        runCatching {
            val cal = android.icu.util.IslamicCalendar()
            cal.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            val g = android.icu.util.GregorianCalendar(date.year, date.monthValue - 1, date.dayOfMonth, 12, 0)
            cal.timeInMillis = g.timeInMillis
            return HijriDay(
                cal.get(android.icu.util.Calendar.EXTENDED_YEAR),
                cal.get(android.icu.util.Calendar.MONTH) + 1,
                cal.get(android.icu.util.Calendar.DAY_OF_MONTH)
            )
        }
    }
    val h = HijriTabular.fromGregorian(date.year, date.monthValue, date.dayOfMonth)
    return HijriDay(h.year, h.month, h.day)
}

// ---------------- dates for where the person is ----------------

/** Arabic countries name the Gregorian months differently: يناير in Egypt and the Gulf, كانون الثاني in the Levant and Iraq, جانفي in Algeria and Tunisia. */
private val ZoneCountry = mapOf(
    "Asia/Riyadh" to "SA", "Asia/Dubai" to "AE", "Asia/Kuwait" to "KW", "Asia/Qatar" to "QA", "Asia/Bahrain" to "BH", "Asia/Muscat" to "OM",
    "Asia/Aden" to "YE", "Asia/Amman" to "JO", "Asia/Damascus" to "SY", "Asia/Beirut" to "LB", "Asia/Baghdad" to "IQ", "Asia/Gaza" to "PS",
    "Asia/Hebron" to "PS", "Asia/Jerusalem" to "PS", "Africa/Cairo" to "EG", "Africa/Khartoum" to "SD", "Africa/Tripoli" to "LY",
    "Africa/Tunis" to "TN", "Africa/Algiers" to "DZ", "Africa/Casablanca" to "MA"
)

/** The locale Gregorian dates are written in: the person's own country's Arabic when the screen is Arabic, with 1 2 3 digits. */
internal fun placeLocale(context: Context): Locale {
    if (!isArabicUi()) return Locale.ENGLISH
    val country = ZoneCountry[HisnPrayers.place(context).zone] ?: ZoneCountry[TimeZone.getDefault().id] ?: "EG"
    return Locale.Builder().setLanguage("ar").setRegion(country).setUnicodeLocaleKeyword("nu", "latn").build()
}

/** A Gregorian date as the person's country writes it, e.g. "23 نوفمبر" or "23 تشرين الثاني". */
internal fun gregLabel(context: Context, date: LocalDate, withYear: Boolean = false): String =
    hisnWords(date.format(java.time.format.DateTimeFormatter.ofPattern(if (withYear) "d MMMM yyyy" else "d MMMM", placeLocale(context)))) +
        if (withYear && isArabicUi()) " م" else ""

/**
 * Marks an Arabic line as right to left. A line that starts or ends with «, — or a number otherwise takes its
 * direction from the phone's own language and puts those marks on the wrong end. The marks are invisible.
 */
internal fun rtlLine(text: String): String = "\u200F$text\u200F"

/** Both calendars are always shown. The one the person's country writes its days in comes first: Hijri in Saudi Arabia, Gregorian elsewhere. */
internal fun bothDates(context: Context, hijri: String, gregorian: String): String =
    if (isArabicUi() && placeLocale(context).country == "SA") "$hijri · $gregorian" else "$gregorian · $hijri"

/** The city the dates and prayer times are worked out for. */
internal fun placeName(context: Context): String = HisnPrayers.place(context).let { if (isArabicUi()) it.ar else it.en }

// ---------------- prayer times ----------------

internal object HisnPrayers {
    private const val PREFS = "hisn-native"

    fun place(context: Context): PrayerPlaces.Place {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PrayerPlaces.resolve(p.getString("prayer.city", null), p.getString("prayer.here.lat", null),
            p.getString("prayer.here.lon", null), TimeZone.getDefault().id)
    }

    fun setPlace(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("prayer.city", key).apply()
        app.hisn.android.PrayerCalm.placeChanged()
    }

    /** Saves an approximate position (rounded to about 1 km) and makes it the place for prayer times. */
    fun setHere(context: Context, latitude: Double, longitude: Double) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("prayer.here.lat", "%.2f".format(java.util.Locale.ROOT, latitude))
            .putString("prayer.here.lon", "%.2f".format(java.util.Locale.ROOT, longitude))
            .putString("prayer.city", "here").apply()
        app.hisn.android.PrayerCalm.placeChanged()
    }

    fun asr(context: Context): PrayerTimes.Asr =
        if (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("prayer.hanafi", false)) PrayerTimes.Asr.HANAFI
        else PrayerTimes.Asr.STANDARD

    fun today(context: Context, date: LocalDate = LocalDate.now()): PrayerTimes {
        val p = place(context)
        val zone = ZoneId.of(p.zone)
        val offset = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 60
        return PrayerTimes.compute(date.year, date.monthValue, date.dayOfMonth, p.latitude, p.longitude, offset, p.method, asr(context))
    }

    /** Which of today's five the reader marked prayed: a bitmask kept per day. */
    fun prayed(context: Context, date: LocalDate = LocalDate.now()): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("prayed." + date.toEpochDay(), 0)

    fun togglePrayed(context: Context, index: Int, date: LocalDate = LocalDate.now()): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = prayed(context, date) xor (1 shl index)
        prefs.edit().putInt("prayed." + date.toEpochDay(), next).apply()
        return next
    }

    val namesEn = listOf("Fajr", "Dhuhr", "ʿAṣr", "Maghrib", "ʿIshāʾ")
    val namesAr = listOf("الفجر", "الظهر", "العصر", "المغرب", "العشاء")
    fun name(i: Int): String = if (isArabicUi()) namesAr[i] else namesEn[i]
}

/** Minutes after midnight now, refreshed every [periodMs]. */
@Composable
internal fun rememberNowMinutes(periodMs: Long = 20_000): Int {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(periodMs)
            now = System.currentTimeMillis()
        }
    }
    val c = java.util.Calendar.getInstance().apply { timeInMillis = now }
    return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
}

// ---------------- shared visuals ----------------

/** One of the sixteen painted icons; nothing in the general edition, which has none. */
@Composable
internal fun HisnIcon(name: String, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val id = remember(name) { HisnArt.icon(context, name) }
    if (id != 0) {
        Image(painterResource(id), contentDescription = null, modifier = modifier.size(size), contentScale = ContentScale.Fit)
    } else {
        Box(modifier.size(size))
    }
}

/** The soft white card every Islamic screen is built from. */
internal fun Modifier.hisnCard(look: HisnLook, radius: Dp = 18.dp, color: Color = look.t.card): Modifier =
    this
        .shadow(if (look.dark) 0.dp else 6.dp, RoundedCornerShape(radius), ambientColor = Color(0x14281446), spotColor = Color(0x14281446))
        .clip(RoundedCornerShape(radius))
        .background(color)

internal class Ref<T>(initial: T) { var value by mutableStateOf(initial) }

/**
 * The prototype's type: Noto Naskh Arabic for Arabic titles, Young Serif for English titles and the big
 * numbers, Amiri Quran for verses and Amiri for the scholars' words. The files ship only in the hisn
 * flavour (src/hisn/res/font, SIL OFL 1.1, licences in assets/licenses/fonts.txt); elsewhere this falls
 * back to the system serif, so shared code never needs the resource ids.
 */
internal object HisnType {
    @Composable fun title(): FontFamily = if (isArabicUi()) family("hisn_naskh_bold") ?: FontFamily.Default else family("hisn_young_serif") ?: FontFamily.Serif
    /** Big counts: Outfit SemiBold. Young Serif's old-style figures made 10 read as "IO". */
    @Composable fun number(): FontFamily = family("hisn_outfit_semibold") ?: FontFamily.Default
    @Composable fun quran(): FontFamily = family("hisn_amiri_quran") ?: family("hisn_amiri") ?: FontFamily.Serif
    @Composable fun saying(): FontFamily = family("hisn_amiri") ?: FontFamily.Serif
    /** Body text: IBM Plex Sans Arabic in Arabic, Outfit in English, in four weights. */
    @Composable fun body(): FontFamily? = if (isArabicUi()) weights("hisn_plex") else weights("hisn_outfit")

    @SuppressLint("DiscouragedApi")
    @Composable
    private fun weights(prefix: String): FontFamily? {
        val context = LocalContext.current
        return remember(prefix) {
            val res = context.resources
            fun id(n: String) = res.getIdentifier(n, "font", context.packageName).takeIf { it != 0 }
                ?: res.getIdentifier(n, "font", "app.hisn.android").takeIf { it != 0 }
            val faces = listOf("regular" to androidx.compose.ui.text.font.FontWeight.Normal, "medium" to androidx.compose.ui.text.font.FontWeight.Medium,
                "semibold" to androidx.compose.ui.text.font.FontWeight.SemiBold, "bold" to androidx.compose.ui.text.font.FontWeight.Bold)
                .mapNotNull { (n, w) -> id("${prefix}_$n")?.let { Font(it, w) } }
            if (faces.isEmpty()) null else FontFamily(faces)
        }
    }

    @SuppressLint("DiscouragedApi")
    @Composable
    private fun family(name: String): FontFamily? {
        val context = LocalContext.current
        return remember(name) {
            val res = context.resources
            val id = res.getIdentifier(name, "font", context.packageName).takeIf { it != 0 }
                ?: res.getIdentifier(name, "font", "app.hisn.android").takeIf { it != 0 }
            id?.let { FontFamily(Font(it)) }
        }
    }
}

/** The theme's text styles in one family; the Islamic edition sets its body face this way. */
internal fun androidx.compose.material3.Typography.withFamily(f: FontFamily) = androidx.compose.material3.Typography(
    displayLarge = displayLarge.copy(fontFamily = f), displayMedium = displayMedium.copy(fontFamily = f), displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f), headlineMedium = headlineMedium.copy(fontFamily = f), headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f), titleMedium = titleMedium.copy(fontFamily = f), titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f), bodyMedium = bodyMedium.copy(fontFamily = f), bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f), labelMedium = labelMedium.copy(fontFamily = f), labelSmall = labelSmall.copy(fontFamily = f))
