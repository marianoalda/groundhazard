package com.marianoalda.groundhazard

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class HazardDetection(
    val kind: ThreatScope.HazardKind,
    val forwardM: Float,
    val lateralM: Float,
    val heightM: Float,
    val widthM: Float,
    val pointCount: Int,
    val confidentFraction: Float,
)

data class DetectionResult(
    val hazards: List<HazardDetection>,
    val groundInliers: Int,
    val consideredPoints: Int,
)

/**
 * Segments non-ground residuals inside the walking ROI against [ThreatScope] thresholds.
 */
object HazardDetector {

    fun detect(
        points: List<Point3f>,
        plane: Plane,
        minHeightM: Float = ThreatScope.MIN_HAZARD_HEIGHT_M,
    ): DetectionResult {
        val candidates = ArrayList<IndexedResidual>()
        for (p in points) {
            if (!ThreatScope.isInRange(p.z)) continue
            if (!ThreatScope.isInRoi(p.x)) continue
            val dist = plane.signedDistance(p)
            if (abs(dist) >= minHeightM) {
                candidates.add(IndexedResidual(p, dist))
            }
        }
        if (candidates.isEmpty()) {
            return DetectionResult(emptyList(), points.size, 0)
        }

        // Greedy cluster by proximity in XZ
        val used = BooleanArray(candidates.size)
        val hazards = ArrayList<HazardDetection>()
        for (i in candidates.indices) {
            if (used[i]) continue
            val seed = candidates[i]
            val cluster = ArrayList<IndexedResidual>()
            val queue = ArrayDeque<Int>()
            queue.add(i)
            used[i] = true
            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                val cur = candidates[idx]
                cluster.add(cur)
                for (j in candidates.indices) {
                    if (used[j]) continue
                    val o = candidates[j]
                    val dx = cur.point.x - o.point.x
                    val dz = cur.point.z - o.point.z
                    if (dx * dx + dz * dz <= 0.12f * 0.12f) {
                        used[j] = true
                        queue.add(j)
                    }
                }
            }
            toHazard(cluster)?.let { hazards.add(it) }
        }

        return DetectionResult(
            hazards = hazards.sortedBy { it.forwardM },
            groundInliers = points.size - candidates.size,
            consideredPoints = candidates.size,
        )
    }

    private fun toHazard(cluster: List<IndexedResidual>): HazardDetection? {
        if (cluster.size < ThreatScope.MIN_CLUSTER_POINTS) return null
        val confident = cluster.count { it.point.confidence >= ThreatScope.MIN_DEPTH_CONFIDENCE }
        val frac = confident.toFloat() / cluster.size
        if (frac < ThreatScope.MIN_CLUSTER_CONFIDENT_FRACTION) return null

        val meanZ = cluster.map { it.point.z }.average().toFloat()
        val meanX = cluster.map { it.point.x }.average().toFloat()
        val meanH = cluster.map { it.residual }.average().toFloat()
        val minX = cluster.minOf { it.point.x }
        val maxX = cluster.maxOf { it.point.x }
        val width = maxX - minX
        val absH = abs(meanH)

        val kind = when {
            width >= ThreatScope.MIN_BULKY_WIDTH_M && absH >= ThreatScope.MIN_BULKY_HEIGHT_M ->
                ThreatScope.HazardKind.BULKY_OBSTACLE
            meanH > 0f -> ThreatScope.HazardKind.STEP_UP
            else -> ThreatScope.HazardKind.DROP
        }

        if (kind != ThreatScope.HazardKind.BULKY_OBSTACLE && absH < ThreatScope.MIN_HAZARD_HEIGHT_M) {
            return null
        }

        return HazardDetection(
            kind = kind,
            forwardM = meanZ,
            lateralM = meanX,
            heightM = absH,
            widthM = max(width, 0f),
            pointCount = cluster.size,
            confidentFraction = frac,
        )
    }

    private data class IndexedResidual(val point: Point3f, val residual: Float)
}
