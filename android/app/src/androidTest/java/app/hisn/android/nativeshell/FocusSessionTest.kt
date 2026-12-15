package app.hisn.android.nativeshell

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.hisn.android.FocusSession
import app.hisn.core.FocusPlan
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** "Focus now" closes only the apps it names, only until its end, and ends early on request. */
@RunWith(AndroidJUnit4::class)
class FocusSessionTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @After fun clear() = FocusSession.stop(context)

    @Test fun aSessionClosesItsAppsUntilItEnds() {
        assertTrue(FocusSession.start(context, 25, setOf("com.google.android.youtube")))
        assertTrue(FocusSession.active(context))
        assertTrue(FocusSession.blocks("com.google.android.youtube"))
        assertFalse(FocusSession.blocks("com.google.android.apps.messaging"))
        val left = FocusSession.until(context) - System.currentTimeMillis()
        assertTrue(left in 24 * 60_000L..25 * 60_000L)
    }

    @Test fun endingEarlyOpensEverythingAgain() {
        FocusSession.start(context, 50, setOf("com.instagram.android"))
        FocusSession.stop(context)
        assertFalse(FocusSession.active(context))
        assertFalse(FocusSession.blocks("com.instagram.android"))
        assertEquals(0L, FocusSession.until(context))
    }

    @Test fun nothingToCloseStartsNothing() {
        assertFalse(FocusSession.start(context, 25, emptySet()))
        assertFalse(FocusSession.start(context, 0, setOf("com.instagram.android")))
        assertFalse(FocusSession.active(context))
    }

    @Test fun quickActionsRespectRunningPlans() {
        val chosen = setOf("test.selected")
        assertTrue(FocusSession.startPlan(context, FocusPlan.Kind.ROUNDS, 25, FocusPlan.Strength.LOCKED,
            FocusPlan.Closes.LIST, "read", chosen))
        val end = FocusSession.until(context)
        assertFalse(FocusSession.start(context, 10, setOf("test.other")))
        assertFalse(FocusSession.start(context, 180, setOf("test.other")))
        assertFalse(FocusSession.startPlan(context, FocusPlan.Kind.MINUTES, 5, FocusPlan.Strength.GENTLE,
            FocusPlan.Closes.FEEDS, "", setOf("test.other")))
        FocusSession.addFive(context)
        FocusSession.stillHere(context)
        FocusSession.takeBreak(context)
        assertFalse(FocusSession.onBreak(context))
        assertEquals(end, FocusSession.until(context))
        assertEquals(chosen, FocusSession.apps(context))
        assertEquals(FocusPlan.Strength.LOCKED, FocusSession.strength(context))
        assertFalse(FocusSession.usePass(context, "test.selected"))
    }

    @Test fun aPassAppliesOnlyToTheChosenAppAndEndsWithFocus() {
        assertTrue(FocusSession.start(context, 1, setOf("test.a", "test.b")))
        assertFalse(FocusSession.usePass(context, "test.other"))
        assertTrue(FocusSession.usePass(context, "test.a"))
        assertFalse(FocusSession.blocks("test.a"))
        assertTrue(FocusSession.blocks("test.b"))
        assertFalse(FocusSession.usePass(context, "test.b"))
        assertTrue(FocusSession.passLeft(context) in 1L..FocusPlan.MINUTE)
        FocusSession.stop(context)
        assertEquals(0L, FocusSession.passLeft(context))
    }

    @Test fun concurrentRequestsShareOnePass() {
        val target = context
        assertTrue(FocusSession.start(target, 10, setOf("test.a", "test.b")))
        val pool = Executors.newFixedThreadPool(8)
        val ready = CyclicBarrier(8)
        try {
            val requests = List(8) { index ->
                pool.submit<Boolean> {
                    ready.await(10, TimeUnit.SECONDS)
                    FocusSession.usePass(target, if (index % 2 == 0) "test.a" else "test.b")
                }
            }
            assertEquals(1, requests.count { it.get(15, TimeUnit.SECONDS) })
            assertTrue(FocusSession.blocks("test.a") != FocusSession.blocks("test.b"))
        } finally {
            pool.shutdownNow()
        }
    }
}
