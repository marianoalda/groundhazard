package com.marianoalda.groundhazard

/**
 * Canonical in-scope threat thresholds. Keep in sync with doc/threat-scope.md.
 */
object ThreatScope {
    const val MIN_HAZARD_HEIGHT_M = 0.08f
    const val MIN_BULKY_HEIGHT_M = 0.10f
    const val MIN_RANGE_M = 0.40f
    const val MAX_RANGE_M = 1.50f
    const val ROI_HALF_WIDTH_M = 0.40f
    const val MIN_DEPTH_CONFIDENCE = 0.50f
    const val MIN_CLUSTER_CONFIDENT_FRACTION = 0.40f
    const val MAX_ALERT_LATENCY_MS = 300L
    const val MIN_CLUSTER_POINTS = 25
    const val MIN_BULKY_WIDTH_M = 0.15f

    enum class HazardKind {
        STEP_UP,
        DROP,
        BULKY_OBSTACLE,
    }

    fun isInRange(forwardM: Float): Boolean =
        forwardM in MIN_RANGE_M..MAX_RANGE_M

    fun isInRoi(lateralM: Float): Boolean =
        kotlin.math.abs(lateralM) <= ROI_HALF_WIDTH_M
}
