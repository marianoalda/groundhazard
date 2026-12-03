package com.marianoalda.groundhazard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreatScopeTest {
    @Test
    fun thresholdsMatchThreatScopeDoc() {
        assertEquals(0.08f, ThreatScope.MIN_HAZARD_HEIGHT_M)
        assertEquals(0.10f, ThreatScope.MIN_BULKY_HEIGHT_M)
        assertEquals(0.40f, ThreatScope.MIN_RANGE_M)
        assertEquals(1.50f, ThreatScope.MAX_RANGE_M)
        assertEquals(0.40f, ThreatScope.ROI_HALF_WIDTH_M)
        assertEquals(0.50f, ThreatScope.MIN_DEPTH_CONFIDENCE)
        assertEquals(300L, ThreatScope.MAX_ALERT_LATENCY_MS)
    }

    @Test
    fun rangeAndRoiGates() {
        assertTrue(ThreatScope.isInRange(1.0f))
        assertFalse(ThreatScope.isInRange(0.2f))
        assertFalse(ThreatScope.isInRange(2.0f))
        assertTrue(ThreatScope.isInRoi(0.1f))
        assertFalse(ThreatScope.isInRoi(0.5f))
    }
}
