package com.marianoalda.groundhazard

/**
 * Theoretical end-to-end latency budget vs walking cycle. See doc/latency-budget.md.
 */
object LatencyBudget {
    const val WALKING_SPEED_M_S = 1.35f
    const val STEP_LENGTH_M = 0.70f
    const val STEP_PERIOD_MS = 520L

    const val CAPTURE_MS = 50L
    const val UNPROJECT_MS = 25L
    const val GROUND_FIT_MS = 20L
    const val DETECT_MS = 15L
    const val ALERT_MS = 20L
    const val HUMAN_MS = 200L

    const val SOFTWARE_BUDGET_MS = 130L
    const val SOFTWARE_P95_FAIL_MS = 130L

    val stageBudgetsMs: Map<String, Long> = mapOf(
        "capture" to CAPTURE_MS,
        "unproject" to UNPROJECT_MS,
        "ground_fit" to GROUND_FIT_MS,
        "detect" to DETECT_MS,
        "alert" to ALERT_MS,
    )

    fun softwareBudgetSumMs(): Long =
        CAPTURE_MS + UNPROJECT_MS + GROUND_FIT_MS + DETECT_MS + ALERT_MS

    fun timeToCriticalMs(fromRangeM: Float, criticalRangeM: Float = ThreatScope.MIN_RANGE_M): Long {
        val dist = (fromRangeM - criticalRangeM).coerceAtLeast(0f)
        return ((dist / WALKING_SPEED_M_S) * 1000f).toLong()
    }

    fun marginMs(
        fromRangeM: Float = 1.0f,
        softwareMs: Long = SOFTWARE_BUDGET_MS,
        humanMs: Long = HUMAN_MS,
    ): Long = timeToCriticalMs(fromRangeM) - softwareMs - humanMs

    fun passesSoftwareP95(p95Ms: Long): Boolean = p95Ms <= SOFTWARE_P95_FAIL_MS

    /** Nearest-rank percentile; [sortedAscending] must be sorted ascending. */
    fun percentile(sortedAscending: List<Long>, p: Double): Long {
        require(sortedAscending.isNotEmpty())
        require(p in 0.0..1.0)
        if (sortedAscending.size == 1) return sortedAscending[0]
        val rank = kotlin.math.ceil(p * sortedAscending.size).toInt().coerceIn(1, sortedAscending.size)
        return sortedAscending[rank - 1]
    }
}
