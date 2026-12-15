package app.hisn.android.nativeshell

/*
 * Screenshots of the Unlure app for the website (website-unlure/public/shots), with believable
 * saved state: "Sam", twelve days with Unlure, one dry tree, two gold-sealed days. Runs only with
 * `-e site 1`; normal test runs skip it.
 *
 *   adb -s <emulator> shell settings put global unrot_debug_clock 15:30
 *   adb -s <emulator> shell am instrument -w -e site 1 \
 *     -e class app.hisn.android.nativeshell.UnlureSiteShots \
 *     app.unlureAddiction.android.visualcheck.test/androidx.test.runner.AndroidJUnitRunner
 *   adb -s <emulator> pull /sdcard/Android/data/app.unlureAddiction.android.visualcheck/files/site
 */

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hisn.android.BlockActivity
import app.hisn.android.DnsVpnService
import app.hisn.android.GlassMoments
import java.io.File
import java.time.LocalDate
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UnlureSiteShots {
    @get:Rule val rule = createComposeRule()
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val reason = "Evenings with my family, not my phone."

    @Before fun only() {
        assumeTrue(unrotEdition && InstrumentationRegistry.getArguments().getString("site") == "1")
        FocusRequest.open.value = false
        UnrotTrees.slip.value = null
        seed()
    }

    private fun seed() {
        val today = LocalDate.now().toEpochDay()
        context.getSharedPreferences("personal", Context.MODE_PRIVATE).edit()
            .putString("name", "Sam").putString("preset", "custom").putString("reason", reason)
            .putLong("start_day", today - 11).putLong("reason_day", today - 10).apply()
        UnrotAnswers.save(context, setOf("adult", "feeds"), "night", setOf("tired"), setOf("read", "train"))
        context.getSharedPreferences("glass_moments", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("unrot-glass-events", Context.MODE_PRIVATE).edit().clear()
            .putLong("plantedAt", System.currentTimeMillis() - 11L * 86_400_000L).apply()
        // One hard day a week ago, so the forest shows a dry tree and the willow after it.
        GlassMoments.broke(context, GlassMoments.personDay(context) - 7)
        Wins.disabled = true
        Spread.disabled = true
    }

    private fun actions() = FakeShellActions().apply {
        personalSummary = PersonalSummary(
            greeting = "Good afternoon, Sam", reason = reason, name = "Sam", preset = "custom", customReason = reason,
            hours = List(24) { if (it in 22..23) 4 else if (it == 0) 3 else if (it in 13..14) 1 else 0 },
            peakStart = 22, day = 12, pauses = 9
        )
        liveProtection = ProtectionRuntime(dns = DnsVpnService.State.RUNNING, dnsRequested = true,
            guardExpected = true, guardReady = true)
        grantedPermissions += listOf("accessibility", "notifications", "usage", "dns")
    }

    private fun save(name: String, settleMs: Long = 1500) {
        rule.waitForIdle()
        Thread.sleep(settleMs)
        shoot(name)
    }

    private fun shoot(name: String) {
        val bitmap: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "site").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shell(name: String, tab: Int = 0, detail: String? = null, settleMs: Long = 1500) {
        rule.showShell(actions(), tab = tab, detail = detail)
        save(name, settleMs)
    }

    @Test fun today() = shell("today")
    @Test fun forest() = shell("forest", tab = 1, settleMs = 3500)
    @Test fun protect() = shell("protect", tab = 2)
    @Test fun seedbox() = shell("seedbox", detail = "seedbox")
    @Test fun breathe() {
        ActivityScenario.launch<android.app.Activity>(app.hisn.android.PauseEntry.intent(context)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use { Thread.sleep(5500); shoot("breathe") }
    }

    @Test fun cracked() {
        GlassMoments.cracked(context, notify = false)
        shell("cracked")
    }

    @Test fun dried() {
        rule.showShell(actions())
        rule.waitForIdle()
        rule.runOnIdle { UnrotTrees.broke(context, 12) }
        save("dried", 2500)
        UnrotTrees.slip.value = null
    }

    @Test fun focus() {
        app.hisn.android.FocusSession.start(context, 25, setOf("com.google.android.youtube"))
        try { shell("focus", settleMs = 2500) } finally { app.hisn.android.FocusSession.stop(context) }
    }

    @Test fun pause() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            HisnTheme(darkTheme = true) {
                OpenWaitScreen(
                    appLabel = "Instagram", appPackage = "com.instagram.android", seconds = 7,
                    openedToday = 2, closedToday = 5, reason = reason,
                    onClose = {}, onOpen = {}, onOpenFor = {}
                )
            }
        }
        rule.mainClock.advanceTimeBy(2600)
        Thread.sleep(1200)
        shoot("pause")
    }

    private fun block(name: String, vararg extras: Pair<String, Any>) {
        val intent = Intent(context, BlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        extras.forEach { (k, v) -> if (v is Boolean) intent.putExtra(k, v) else intent.putExtra(k, v.toString()) }
        ActivityScenario.launch<BlockActivity>(intent).use { Thread.sleep(3000); shoot(name) }
    }

    @Test fun blockPage() = block("block", "word" to true, "app" to "com.android.chrome")
}
