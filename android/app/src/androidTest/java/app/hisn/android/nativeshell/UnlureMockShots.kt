package app.hisn.android.nativeshell

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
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

    private fun shot(name: String, tab: Int = 0, detail: String? = null, settleMs: Long = 1500) {
        if (InstrumentationRegistry.getArguments().getString("manual") == "1") {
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
}
