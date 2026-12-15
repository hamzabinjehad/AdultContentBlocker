package app.hisn.android.nativeshell

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hisn.android.DnsVpnService
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Every Unlure tab and page with believable data, for the app mockup canvas. Shell screens only
 * (the block screens live in UnrotScreenShots and start their own activity). Runs only with
 * `-e shots 1`; files land in the app's external files under `mock/`.
 */
@RunWith(AndroidJUnit4::class)
class UnlureMockShots {
    @get:Rule val rule = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun only() {
        assumeTrue(unrotEdition && InstrumentationRegistry.getArguments().getString("shots") == "1")
        FocusRequest.open.value = false
    }

    private fun actions(day: Int = 12) = FakeShellActions().apply {
        personalSummary = PersonalSummary(
            greeting = "Good evening, Sam", reason = "Evenings with my family", name = "Sam",
            customReason = "Go to sleep. Tomorrow-you has a big day.",
            hours = List(24) { if (it in 22..23) 4 else if (it == 0) 3 else if (it in 13..14) 1 else 0 },
            peakStart = 22, day = day, pauses = 9
        )
        liveProtection = ProtectionRuntime(dns = DnsVpnService.State.RUNNING, dnsRequested = true,
            guardExpected = true, guardReady = true)
        grantedPermissions += listOf("accessibility", "notifications", "usage", "dns")
    }

    private fun shot(name: String, tab: Int = 0, detail: String? = null, settleMs: Long = 1500,
                     manual: Boolean = InstrumentationRegistry.getArguments().getString("manual") == "1") {
        if (manual) {
            // Pages that never rest (breathing jar, living background): drive the clock by hand.
            rule.mainClock.autoAdvance = false
            runCatching { rule.showShell(actions(), tab = tab, detail = detail) }
            repeat(8) { rule.mainClock.advanceTimeBy(500); Thread.sleep(250) }
            Thread.sleep(settleMs)
        } else {
            rule.showShell(actions(), tab = tab, detail = detail)
            rule.waitForIdle(); Thread.sleep(settleMs)
        }
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "mock").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun t01Today() = shot("tab-today", tab = 0, settleMs = 3000)
    @Test fun t02Forest() = shot("tab-forest", tab = UNROT_TAB_FOREST, settleMs = 3000)
    @Test fun t03Protect() = shot("tab-protect", tab = UNROT_TAB_PROTECT)
    @Test fun t04You() = shot("tab-you", tab = UNROT_TAB_YOU)
    @Test fun d01More() = shot("more", detail = "more")
    @Test fun d02Progress() = shot("progress", detail = "progress", settleMs = 4000)
    @Test fun d03Notes() = shot("notes", detail = "notes")
    @Test fun d04SeedBox() = shot("seedbox", detail = "seedbox")
    @Test fun d05YourDay() = shot("yourday", detail = "yourday")
    @Test fun d06Lines() = shot("lines", detail = "lines")
    @Test fun d07Apps() = shot("apps", detail = "apps")
    @Test fun d08Limit() = shot("limit", detail = "limit")
    @Test fun d09Schedule() = shot("schedule", detail = "schedule")
    @Test fun d10Lock() = shot("lock", detail = "lock")
    @Test fun d11Lists() = shot("lists", detail = "lists")
    @Test fun d12Domains() = shot("domains", detail = "domains")
    @Test fun d13Words() = shot("words", detail = "words")
    @Test fun d14Personal() = shot("personal", detail = "personal")
    @Test fun d15Phone() = shot("phone", detail = "phone")
    @Test fun d16Health() = shot("diagnostics", detail = "diagnostics")
    @Test fun d17CloseGlass() = shot("closeglass", detail = "closeglass")
    @Test fun d18WebOnly() = shot("webonly", detail = "webonly")
    @Test fun d19Stay() = shot("stay", detail = "stay")
    @Test fun d20Plus() = shot("plus", detail = "plus")
    @Test fun d21NewRule() = shot("newrule", detail = "newrule")
    @Test fun d22HardHour() = shot("hardhour", detail = "hardhour")
    @Test fun d23Why() = shot("info-why", detail = "info:why")
    @Test fun d24How() = shot("info-how", detail = "info:how")
    @Test fun d25Bypass() = shot("info-bypass", detail = "info:bypass")
    @Test fun d26Privacy() = shot("info-privacy", detail = "info:privacy")

    // ── Best-version pages (7 Dec): pages that open over Today or from the forest ──

    private fun save(name: String) {
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "mock").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The night's forest: twelve days, the last few with their own kinds. */
    private fun forest(): app.hisn.core.TreeRuns.Forest {
        val today = java.time.LocalDate.now().toEpochDay()
        return app.hisn.core.TreeRuns.read(today - 12, today, longArrayOf(), longArrayOf(),
            mapOf(today - 1 to "lemon", today - 2 to "cherry", today - 3 to "pine"), "olive")
    }

    /** Today's More sheet, opened by its own tool. */
    @Test fun b01MoreSheet() {
        // Today never rests (the living glass): the clock is driven by hand. The sheet is opened over
        // the real Today, as its More tool does.
        rule.mainClock.autoAdvance = false
        Wins.disabled = true; Spread.disabled = true; Tour.reset(context, done = true)
        val shellActions = actions()
        rule.setContent {
            val state = androidx.compose.runtime.remember { HisnState(context, shellActions) }
            NativeShell(state = state, initialTab = 0)
            HisnTheme(darkTheme = true) {
                UnrotTodayMoreSheet(onDismiss = {}, onBreathe = {}, onHard = {}, onTab = {}, onOpen = {}, onInstead = {}, onCheckIn = {})
            }
        }
        repeat(10) { rule.mainClock.advanceTimeBy(500); Thread.sleep(300) }
        Thread.sleep(800)
        save("more-sheet")
    }

    /** The morning before the planting: "Last night's tree is waiting." and the Lift ring. */
    @Test fun b02Morning() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            HisnTheme(darkTheme = true) { UnrotMorningCeremony(forest()) {} }
        }
        repeat(6) { rule.mainClock.advanceTimeBy(500); Thread.sleep(250) }
        Thread.sleep(1200)
        save("morning")
    }

    /** A day in the forest: yesterday's tree and its note. */
    @Test fun b03Day() {
        val yesterday = java.time.LocalDate.now().minusDays(1)
        if (Notes.day(context, yesterday).isEmpty())
            Notes.add(context, yesterday, "Walked to the bakery instead of opening my phone in bed. The urge was gone before I got back.")
        val tree = forest().trees.last()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            HisnTheme(darkTheme = true) { UnrotTreeSheet(treeViewOf(tree), onSeedBox = null, onDismiss = {}, onNote = {}) }
        }
        repeat(6) { rule.mainClock.advanceTimeBy(500); Thread.sleep(250) }
        Thread.sleep(1200)
        save("day")
    }

    /** Daily limits with two apps limited (the real store, put back after). */
    @Test fun b04Limit() {
        val state = HisnState(context, actions())
        val before = state.appLimits
        try {
            state.setAppLimit("com.google.android.youtube", 60)
            state.setAppLimit("com.google.android.apps.youtube.music", 30)
            shot("limit2", detail = "limit")
        } finally {
            state.appLimits.keys.filter { it !in before }.forEach { state.removeAppLimit(it) }
        }
    }

    /** Your week, with a believable week of feed time (the emulator has no usage of its own). */
    @Test fun b05Week() {
        val base = WinsBaseline(feedMs = 190 * 60_000L, opens = 71, firstMinute = 7 * 60 + 5, lastMinute = 40,
            longestMs = 58 * 60_000L, hours = null, firstWeek = false)
        val start = java.time.LocalDate.now().minusDays(11)
        weekDemo = WinsSummary(day = 12, start = start, base = base, nowFeedMs = 118 * 60_000L, nowDays = 7,
            daily = listOf(180L, 175L, 160L, 150L, 140L, 128L, 90L, 122L, 131L, 115L, 108L).map { it * 60_000L },
            givenBackMs = 17 * 3_600_000L, yesterdayGainMs = 85 * 60_000L, nowOpens = 38, nowFirst = 9 * 60 + 40,
            nowLast = 22 * 60 + 50, nowLongestMs = 21 * 60_000L, nowHours = null)
        try { shot("week", detail = "progress") } finally { weekDemo = null }
    }

    /** Quiet hours set from 23:00 to 07:00 for one app (the real store, put back after). */
    @Test fun b06Quiet() {
        val store = app.hisn.android.PolicyStore.get(context)
        val original = store.snapshot().schedule
        try {
            store.updateSchedule(app.hisn.core.DailyAppSchedule(true, 23 * 60, 7 * 60, setOf("com.google.android.youtube")))
            shot("quiet", detail = "schedule", settleMs = 1500, manual = true)
        } finally { store.updateSchedule(original) }
    }

    /** The Plus page on paywall arm A with the sample prices (debug only), as the owner's Android A picture. */
    @Test fun b07PlusA() {
        try {
            PlusTest.force(context, "A,ym,demo")
            shot("plus-a", detail = "plus", settleMs = 3500, manual = true)
        } finally {
            PlusTest.force(context, null)
        }
    }
}
