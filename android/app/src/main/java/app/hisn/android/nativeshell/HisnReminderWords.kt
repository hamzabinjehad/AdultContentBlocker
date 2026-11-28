package app.hisn.android.nativeshell

import android.content.Context
import app.hisn.core.ReminderPlan
import app.hisn.core.Sayings

/**
 * The words of the Islamic edition's reminders, Arabic and English side by side.
 *
 * Rules these lines keep:
 *  - A scholar's words are quoted exactly as printed, with the book and page, never reworded.
 *    English screens show them in Arabic, as the library does.
 *  - Numbers are the person's own (nights, prayers ticked); nothing is counted that the app
 *    does not know.
 *  - No "we miss you", no "your streak is in danger", no exclamation marks, no emoji.
 *  - They are written outside Compose, so the language comes from [arabic], not the screen.
 */
internal object HisnReminderWords {
    class Note(
        val title: String,
        val body: String,
        /** The painted object shown beside the words. */
        val art: String,
        /** Where a tap goes: a "hisn:" route, or "" for Home, or "tab:1" for Progress. */
        val open: String,
        /** Small grey words beside the app's name, or "". */
        val sub: String = "",
        /** The saying this carries, so it can be kept from the notification; -1 for none. */
        val saying: Int = -1
    )

    /** The app's own language: the per-app choice on Android 13+, else the phone's. */
    fun arabic(context: Context): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            runCatching {
                val own = context.getSystemService(android.app.LocaleManager::class.java)?.applicationLocales
                if (own != null && !own.isEmpty) return own[0].language == "ar"
            }
        }
        val locale = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0]
        return (locale ?: java.util.Locale.getDefault()).language == "ar"
    }

    /** "ليلة واحدة"، "ليلتان"، "7 ليالٍ"، "14 ليلة". */
    fun nightsAr(n: Int): String = when {
        n == 1 -> "ليلة واحدة"
        n == 2 -> "ليلتان"
        n in 3..10 -> "$n ليالٍ"
        else -> "$n ليلة"
    }

    fun nights(n: Int, ar: Boolean): String = if (ar) nightsAr(n) else if (n == 1) "1 night" else "$n nights"

    /** "— ابن القيم · الفوائد، ص 45". */
    fun source(s: Sayings.Saying, ar: Boolean): String {
        val author = if (ar) (if (s.book.authorAr == "ابن رجب الحنبلي") "ابن رجب" else s.book.authorAr) else s.book.authorEn
        // Marked right to left: on a phone set to English the dash would otherwise jump to the wrong end.
        val line = "— $author · ${s.book.title}${if (ar) "، ص " else ", p. "}${s.pageLabel()}"
        return if (ar) rtlLine(line) else line
    }

    private fun quote(text: String): String = rtlLine("«$text»")

    private val MorningTitles = listOf(
        "Wisdom for today" to "حكمة اليوم",
        "From the scholars" to "من كلام العلماء",
        "A word for your morning" to "كلمة لصباحك"
    )

    fun morning(kind: ReminderPlan.Morning, ar: Boolean, epochDay: Long, nights: Int, saying: Sayings.Saying?): Note {
        fun t(en: String, a: String) = if (ar) a else en
        val night = if (nights >= 1) t("Night $nights", "الليلة $nights") else ""
        return when (kind) {
            ReminderPlan.Morning.FIRST_NIGHT -> Note(
                t("Your first night has passed", "مرّت ليلتك الأولى"),
                t("Alḥamdulillāh. Today: the morning adhkār and a short reading, then the reckoning tonight.",
                    "الحمد لله. اليوم أذكار الصباح وورد قصير، ثم المحاسبة قبل النوم."),
                "lantern", "hisn:adhkar"
            )
            ReminderPlan.Morning.STATION -> {
                val station = ISLAMIC_STATIONS.lastOrNull { it.nights <= nights }
                Note(
                    nights(nights, ar) + " · " + (station?.let { t(it.en, it.ar) } ?: ""),
                    t("Alḥamdulillāh, by whose favour good things are completed. Tap to see your path.",
                        "الحمد لله الذي بنعمته تتمّ الصالحات. اضغط لترى طريقك."),
                    station?.icon ?: "medal", "tab:1"
                )
            }
            ReminderPlan.Morning.FRIDAY -> Note(
                t("It is Friday", "اليوم الجمعة"),
                t("Sūrat al-Kahf, and many blessings on the Prophet ﷺ.", "سورة الكهف، وأكثِر من الصلاة على النبي ﷺ."),
                "mosque", "", night
            )
            ReminderPlan.Morning.RETURN_3 -> Note(
                "لَا تَقْنَطُوا۟ مِن رَّحْمَةِ ٱللَّهِ",
                t("az-Zumar 53 · Today's reading is short: four minutes.", "الزمر 53 · ورد اليوم قصير، 4 دقائق."),
                "quran", "hisn:read"
            )
            // الفوائد، ص 55 (ط عطاءات العلم); see design/hisn-unchaind-2026-11-23/SOURCES.md.
            ReminderPlan.Morning.RETURN_7 -> Note(
                t("From Ibn al-Qayyim", "كن خفيفَ النوم"),
                quote("لا بدّ من سِنة الغفلة ورُقاد الهوى، ولكن كن خفيفَ النوم؛ فحُرّاسُ البلد يصيحون: دنا الصباح!") + "\n" +
                    t("— Ibn al-Qayyim · الفوائد, p. 55", rtlLine("— ابن القيم · الفوائد، ص 55")),
                "lantern", ""
            )
            ReminderPlan.Morning.SAYING -> {
                val title = MorningTitles[Math.floorMod(epochDay, MorningTitles.size.toLong()).toInt()]
                if (saying == null) Note(t(title.first, title.second),
                    t("The morning adhkār: three minutes, with a counter.", "أذكار الصباح: 3 دقائق مع العدّاد."), "misbaha", "hisn:adhkar", night)
                else Note(t(title.first, title.second), quote(saying.text) + "\n" + source(saying, ar), "misbaha", "", night, saying.index)
            }
        }
    }

    fun wird(ar: Boolean, ref: Pair<String, String>): Note = Note(
        if (ar) "ورد اليوم" else "Today's reading",
        if (ar) "${ref.second} · آيات قليلة، 4 دقائق." else "${ref.first} · a few verses, four minutes.",
        "quran", "hisn:read"
    )

    /** [monday]: tomorrow is Monday; otherwise Thursday. */
    fun fast(ar: Boolean, monday: Boolean): Note = Note(
        if (ar) (if (monday) "غدًا الاثنين" else "غدًا الخميس") else (if (monday) "Tomorrow is Monday" else "Tomorrow is Thursday"),
        if (ar) "صيام الاثنين والخميس من الأهداف التي اخترتها. انوِ من الليلة."
        else "Fasting Mondays and Thursdays is a goal you chose. Make the intention tonight.",
        "dates", ""
    )

    /** [prayed]: how many of today's five are ticked. [saying]: a night's saying, or the line on reckoning. */
    fun evening(ar: Boolean, prayed: Int, saying: Sayings.Saying?): Note {
        val first = when {
            prayed >= 5 -> if (ar) "صلواتك الخمس مسجّلة اليوم، والحمد لله. بقيت دقيقة المحاسبة."
                else "All five prayers are marked today, alḥamdulillāh. One minute of reckoning is left."
            prayed > 0 -> if (ar) "$prayed من 5 صلوات مسجّلة اليوم. دقيقة للمحاسبة، ثم نَم على نيّة."
                else "$prayed of 5 prayers marked today. A minute of reckoning, then sleep on an intention."
            else -> if (ar) "دقيقة واحدة قبل النوم: كيف كان يومك مع الله؟" else "One minute before sleep: how was your day with Allah?"
        }
        // إغاثة اللهفان، 1/ 143 (ط عطاءات العلم); see SOURCES.md.
        val words = if (saying != null) quote(saying.text) + "\n" + source(saying, ar)
            else quote("والمقصود أن صلاح القلب بمحاسبة النفس، وفساده بإهمالها والاسترسال معها.") + "\n" +
                (if (ar) rtlLine("— ابن القيم · إغاثة اللهفان، ص 1/ 143") else "— Ibn al-Qayyim · إغاثة اللهفان, p. 1/ 143")
        return Note(if (ar) "محاسبة قبل النوم" else "Reckoning before sleep", first + "\n" + words, "lantern", "hisn:reflect")
    }

    /** [entered]: the prayer's time has come. [clock]: "15:42". */
    fun prayer(ar: Boolean, index: Int, clock: String, city: String, entered: Boolean): Note {
        val name = if (ar) HisnPrayers.namesAr[index] else HisnPrayers.namesEn[index]
        val title = if (ar) (if (entered) "حان وقت $name" else "اقترب $name") else (if (entered) "It is time for $name" else "$name is near")
        val tail = if (index == 0) (if (ar) "الصلاة خير من النوم" else "Prayer is better than sleep")
            else (if (ar) "توضّأ واستعدّ" else "Make wuḍūʾ and be ready")
        return Note(title, if (ar) "$clock في $city · $tail" else "$clock in $city · $tail", "mosque", "")
    }

    /** The Islamic edition's words for the hard-hours nudge: what Islam advises first. */
    fun hardHours(ar: Boolean, clock: String, reason: String): Pair<String, String> {
        val title = if (ar) "ساعاتك الصعبة تبدأ عند $clock" else "Your hard hours start at $clock"
        val advice = if (ar) "توضّأ، واستعذ بالله، وأبعِد الهاتف عنك هذه الساعة." else "Make wuḍūʾ, seek refuge in Allah, and put the phone away for this hour."
        return title to if (reason.isBlank()) advice else advice + "\n" + (if (ar) rtlLine("«$reason»") else "“$reason”")
    }
}
