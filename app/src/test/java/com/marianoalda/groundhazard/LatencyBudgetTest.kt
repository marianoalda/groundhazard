package com.marianoalda.groundhazard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyBudgetTest {
    @Test
    fun softwareBudgetSumMatchesStages() {
        assertEquals(130L, LatencyBudget.softwareBudgetSumMs())
        assertEquals(LatencyBudget.SOFTWARE_BUDGET_MS, LatencyBudget.softwareBudgetSumMs())
    }

    @Test
    fun marginPositiveAtOneMeter() {
        val time = LatencyBudget.timeToCriticalMs(1.0f)
        assertEquals(444L, time) // (1.0-0.4)/1.35*1000
        val margin = LatencyBudget.marginMs(1.0f)
        assertTrue("margin should be > 0, was $margin", margin > 100)
    }

    @Test
    fun p95Gate() {
        assertTrue(LatencyBudget.passesSoftwareP95(100))
        assertTrue(LatencyBudget.passesSoftwareP95(130))
        assertFalse(LatencyBudget.passesSoftwareP95(131))
    }

    @Test
    fun percentile() {
        val data = listOf(10L, 20L, 30L, 40L, 100L)
        assertEquals(100L, LatencyBudget.percentile(data, 0.95))
        assertEquals(30L, LatencyBudget.percentile(data, 0.5))
    }

    @Test
    fun stepPeriodDocumented() {
        assertEquals(520L, LatencyBudget.STEP_PERIOD_MS)
    }
}
