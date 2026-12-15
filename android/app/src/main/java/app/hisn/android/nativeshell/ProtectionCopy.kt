package app.hisn.android.nativeshell

import app.hisn.android.Edition

/**
 * Protection-screen copy for the two languages Hisn ships, chosen from the app locale by
 * [protectionCopy]. Moving it into string resources is still open.
 */
data class ProtectionCopy(
    val appName: String,
    val tagline: String,
    val navProtection: String,
    val navRules: String,
    val navSettings: String,
    val protectedTitle: String,
    val protectedBody: String,
    val partialTitle: String,
    val partialBody: String,
    val fixGaps: String,
    val attentionTitle: String,
    val attentionBody: String,
    val runCheck: String,
    val fixNow: String,
    val network: String,
    val apps: String,
    val images: String,
    val tags: String,
    val on: String,
    val off: String,
    val needsAttention: String,
    val dnsStoppedTitle: String,
    val dnsStoppedBody: String,
    val guardOffTitle: String,
    val guardOffBody: String,
    val guardWaitTitle: String,
    val guardWaitBody: String,
    val gapTitle: String,
    val gapBody: String,
    val layers: String,
    val dnsTitle: String,
    val dnsOn: String,
    val dnsOff: String,
    val appTitle: String,
    val appOff: String,
    val appNone: String,
    val appOne: String,
    val appMany: String,
    val tagsTitle: String,
    val tagsOn: String,
    val tagsOff: String,
    val imageTitle: String,
    val imageOn: String,
    val imageOff: String,
    val yourRules: String,
    val domains: String,
    val appsBlocked: String,
    val bypass: String,
    val reassurance: String,
    val checkPassed: String,
    val allArmed: String,
    val undo: String
) {
    fun dnsOnText(domains: Int): String =
        if (domains > 0) dnsOn.replace("{n}", String.format(java.util.Locale.getDefault(), "%,d", domains)) else on

    fun checkText(running: Int, total: Int): String =
        checkPassed.replace("{n}", running.toString()).replace("{t}", total.toString())

    /** "1 app blocked", "3 apps blocked", "No apps selected" — one phrase, not three strings. */
    fun appsBlockedText(count: Int): String = when {
        count <= 0 -> appNone
        count == 1 -> appOne
        else -> appMany.replace("{n}", count.toString())
    }
}

val EnglishProtectionCopy = ProtectionCopy(
    appName = "${Edition.NAME}",
    tagline = "Brainrot and adult content blocker",
    navProtection = "Protection",
    navRules = "Rules",
    navSettings = "Settings",
    protectedTitle = "Protected",
    protectedBody = "All four layers are running. Your rules stay on this phone.",
    partialTitle = "Partly protected",
    partialBody = "Some layers are off. The coverage row shows the gaps.",
    fixGaps = "Fix gaps",
    attentionTitle = "Protection needs attention",
    attentionBody = "A layer you chose is not running. Your saved rules are safe.",
    runCheck = "Run a protection check",
    fixNow = "Fix now",
    network = "Network",
    apps = "Apps",
    images = "Images",
    tags = "Adult tags",
    on = "On",
    off = "Off",
    needsAttention = "What needs attention",
    dnsStoppedTitle = "DNS filtering stopped",
    dnsStoppedBody = "Turn it back on to filter domains again.",
    guardOffTitle = "App protection is off",
    guardOffBody = "Turn on ${Edition.NAME} in Android's accessibility settings.",
    guardWaitTitle = "App protection is not connected",
    guardWaitBody = "Android has not started the service yet. Open accessibility settings to check it.",
    gapTitle = "Background check found a gap",
    gapBody = "Review the layer and re-arm it.",
    layers = "Protection layers",
    dnsTitle = "DNS filtering",
    dnsOn = "On · {n} domains",
    dnsOff = "Off · No domains are filtered",
    appTitle = "App protection",
    appOff = "Off",
    appNone = "On · No apps selected",
    appOne = "On · 1 app blocked",
    appMany = "On · {n} apps blocked",
    tagsTitle = "Adult tags",
    tagsOn = "On · Built-in adult words and tags",
    tagsOff = "Off · Adult words and tags are not matched",
    imageTitle = "Image checks",
    imageOn = "On · On-device, Android 14+",
    imageOff = "Off",
    yourRules = "Your rules",
    domains = "Blocked domains",
    appsBlocked = "Apps to block",
    bypass = "What can bypass ${Edition.NAME}",
    reassurance = "Nothing leaves this phone. Rules and checks stay on-device.",
    checkPassed = "{n} of {t} layers are running.",
    allArmed = "All four layers re-armed.",
    undo = "Undo"
)

val ArabicProtectionCopy = ProtectionCopy(
    appName = "${Edition.NAME_AR}",
    tagline = "حاجب لتعفّن الدماغ والمحتوى الإباحي",
    navProtection = "الحماية",
    navRules = "القواعد",
    navSettings = "الإعدادات",
    protectedTitle = "محمي",
    protectedBody = "جميع الطبقات الأربع تعمل. تبقى قواعدك على هذا الهاتف.",
    partialTitle = "الحماية جزئية",
    partialBody = "بعض الطبقات متوقفة. يوضح صف التغطية الثغرات.",
    fixGaps = "إصلاح الثغرات",
    attentionTitle = "الحماية تحتاج إلى مراجعة",
    attentionBody = "طبقة اخترتها لا تعمل. قواعدك المحفوظة آمنة.",
    runCheck = "تشغيل فحص الحماية",
    fixNow = "إصلاح الآن",
    network = "الشبكة",
    apps = "التطبيقات",
    images = "الصور",
    tags = "الوسوم الإباحية",
    on = "مفعّل",
    off = "متوقف",
    needsAttention = "ما يحتاج إلى مراجعة",
    dnsStoppedTitle = "توقفت فلترة DNS",
    dnsStoppedBody = "أعد تشغيلها لفلترة النطاقات مجددًا.",
    guardOffTitle = "حماية التطبيقات متوقفة",
    guardOffBody = "فعّل ${Edition.NAME_AR} من إعدادات تسهيلات الاستخدام في أندرويد.",
    guardWaitTitle = "حماية التطبيقات غير متصلة",
    guardWaitBody = "لم يشغّل أندرويد الخدمة بعد. افتح إعدادات تسهيلات الاستخدام للتحقق.",
    gapTitle = "وجد الفحص الخلفي ثغرة",
    gapBody = "راجع الطبقة وأعد تسليحها.",
    layers = "طبقات الحماية",
    dnsTitle = "فلترة DNS",
    dnsOn = "مفعّلة · {n} نطاقًا",
    dnsOff = "متوقفة · لا تُفلتر أي نطاقات",
    appTitle = "حماية التطبيقات",
    appOff = "متوقفة",
    appNone = "مفعّلة · لا تطبيقات مختارة",
    appOne = "مفعّلة · تطبيق واحد محظور",
    appMany = "مفعّلة · {n} تطبيقات محظورة",
    tagsTitle = "الوسوم الإباحية",
    tagsOn = "مفعّلة · الكلمات والوسوم الإباحية المضمّنة",
    tagsOff = "متوقفة · لا تُطابق الكلمات والوسوم الإباحية",
    imageTitle = "فحص الصور",
    imageOn = "مفعّل · على الجهاز، أندرويد 14+",
    imageOff = "متوقف",
    yourRules = "قواعدك",
    domains = "النطاقات المحظورة",
    appsBlocked = "التطبيقات المحظورة",
    bypass = "ما يمكن أن يتجاوز ${Edition.NAME_AR}",
    reassurance = "لا شيء يغادر هذا الهاتف. القواعد والفحوص تبقى على الجهاز.",
    checkPassed = "{n} من {t} طبقات تعمل.",
    allArmed = "أُعيد تفعيل الطبقات الأربع.",
    undo = "تراجع"
)

/** The copy for the language the app is running in. */
fun protectionCopy(locale: java.util.Locale): ProtectionCopy =
    when {
        locale.language == "ar" -> ArabicProtectionCopy
        locale.language == "de" && !Edition.islamic -> GermanProtectionCopy
        else -> EnglishProtectionCopy
    }
