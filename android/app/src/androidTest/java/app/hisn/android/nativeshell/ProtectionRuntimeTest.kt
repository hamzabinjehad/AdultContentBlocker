package app.hisn.android.nativeshell

import app.hisn.android.DnsVpnService.CheckState
import app.hisn.android.DnsVpnService.State
import app.hisn.android.R
import app.hisn.core.VisualHealth
import org.junit.Assert.*
import org.junit.Test

class ProtectionRuntimeTest {
    private val running = ProtectionRuntime(dns = State.RUNNING, dnsRequested = true)

    @Test fun requestedDoesNotMeanActive() {
        for (state in State.values()) {
            val runtime = running.copy(dns = state)
            assertEquals(state == State.RUNNING, runtime.sitesActive)
            assertEquals(state == State.STARTING, runtime.siteRepairBusy)
        }
        assertNull(ProtectionRuntime().siteProblem)
        assertEquals(R.string.attention_dns_not_running, running.copy(dns = State.OFF).siteProblem)
    }

    @Test fun failedRouteNeedsRepairAndStaleIsNotAPass() {
        val failed = running.copy(dnsCheck = CheckState.FAILED)
        assertFalse(failed.sitesActive)
        assertEquals(R.string.attention_route_failed, failed.siteProblem)
        assertEquals(R.string.network_check_stale, running.copy(dnsCheck = CheckState.STALE).routeLabel)
        assertEquals(R.string.network_check_passed, running.copy(dnsCheck = CheckState.PASSED).routeLabel)
    }

    @Test fun settingsConflictsTakePriorityOverRetry() {
        val busy = running.copy(dns = State.DEGRADED, dnsCheck = CheckState.CHECKING)
        assertTrue(busy.siteRepairBusy)
        val strict = busy.copy(privateDnsStrict = true)
        assertFalse(strict.siteRepairBusy)
        assertEquals(R.string.attention_private_dns, strict.siteProblem)
        assertEquals(R.string.attention_dns_lockdown, strict.copy(dnsLockdown = true).siteProblem)
        assertFalse(running.copy(privateDnsStrict = true).sitesActive)
        assertFalse(running.copy(dnsLockdown = true).sitesActive)
    }

    @Test fun ringMatchesEveryCombinationOfLayers() {
        for (mask in 0..7) {
            val layers = List(3) { mask and (1 shl it) != 0 }
            val progress = layers.count { it }.toFloat()
            layers.forEachIndexed { index, active ->
                assertEquals(if (active) 1f else 0f, shieldArcFill(layers, index, progress), 0f)
            }
        }
        assertEquals(.5f, shieldArcFill(listOf(false, true, true), 2, 1.5f), 0f)
    }

    @Test fun onlyAnActualSampleWithLivePrerequisitesReportsInspection() {
        for (visual in VisualHealth.State.values()) {
            for (supported in listOf(false, true)) for (connected in listOf(false, true)) {
                for (scope in listOf(false, true)) {
                    assertEquals(supported && connected && scope && visual == VisualHealth.State.SAMPLED,
                        visual.statusLabel(supported, connected, scope) == R.string.visual_sampled)
                }
            }
        }
        assertEquals(R.string.visual_input, VisualHealth.State.INPUT.statusLabel(true, true, true))
        assertEquals(R.string.visual_error, VisualHealth.State.ERROR.statusLabel(true, true, true))
    }

    @Test fun setupCountsOnlyTheLayersThatCanRun() {
        for (dns in OnboardingProtectionState.values()) {
            for (guard in listOf(false, true)) for (words in listOf(false, true)) {
                val layers = activeSetupLayers(dns, guard, words)
                assertEquals(dns == OnboardingProtectionState.ON, layers[0])
                assertEquals(guard, layers[1])
                assertEquals(guard && words, layers[2])
            }
        }
    }
}
