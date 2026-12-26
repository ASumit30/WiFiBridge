package org.wifibridge.model

import org.junit.Assert.assertEquals
import org.junit.Test

class UpstreamTransitionPolicyTest {
    @Test fun briefWifiDropDoesNotDestroyLocalHotspot() {
        val p = UpstreamTransitionPolicy(8_000)
        assertEquals(UpstreamTransitionPolicy.Result.STABLE, p.observe(100, stable = true))
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(200, stable = false))
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(6_000, stable = false))
        assertEquals(UpstreamTransitionPolicy.Result.STABLE, p.observe(6_100, stable = true))
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(9_000, stable = false))
    }

    @Test fun continuousLossExpiresAndStopsLocalLink() {
        val p = UpstreamTransitionPolicy(8_000)
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(10, false))
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(8_009, false))
        assertEquals(UpstreamTransitionPolicy.Result.EXPIRED, p.observe(8_010, false))
    }

    @Test fun vpnOrUnexpectedCellularRouteFailsImmediately() {
        val p = UpstreamTransitionPolicy(8_000)
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(100, false))
        assertEquals(UpstreamTransitionPolicy.Result.HARD_FAILURE, p.observe(101, false, true))
    }

    @Test fun resetRemovesTimeFromPreviousAttempt() {
        val p = UpstreamTransitionPolicy(8_000)
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(100, false))
        p.reset()
        assertEquals(UpstreamTransitionPolicy.Result.RECOVERING, p.observe(8_200, false))
    }
}
