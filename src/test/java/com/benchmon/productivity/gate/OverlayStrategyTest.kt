package com.benchmon.productivity.gate

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayStrategyTest {

    @Test
    fun defaultsToAccessibilityOverlay() {
        assertEquals(OverlayKind.ACCESSIBILITY, OverlayStrategy.choose(primaryFailed = false))
    }

    @Test
    fun usesSystemAlertOnlyAfterPrimaryFailure() {
        assertEquals(OverlayKind.SYSTEM_ALERT, OverlayStrategy.choose(primaryFailed = true))
    }
}
