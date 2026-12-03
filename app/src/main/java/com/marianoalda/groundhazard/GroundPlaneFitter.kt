package com.marianoalda.groundhazard

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Fits a ground plane ax + by + cz + d = 0 with b≈1 preferred (horizontal-ish after pitch).
 * Uses RANSAC + least squares on inliers. Pure Kotlin for unit tests.
 */
data class Plane(
    val a: Float,
    val b: Float,
    val c: Float,
    val d: Float,
) {
    fun signedDistance(p: Point3f): Float {
        val n = sqrt(a * a + b * b + c * c)
        if (n < 1e-6f) return 0f
        return (a * p.x + b * p.y + c * p.z + d) / n
    }
}

data class GroundFitResult(
    val plane: Plane,
    val inlierCount: Int,
    val totalCount: Int,
)

object GroundPlaneFitter {

    fun fit(
        points: List<Point3f>,
        iterations: Int = 40,
        inlierThresholdM: Float = 0.03f,
        random: Random = Random.Default,
    ): GroundFitResult? {
        if (points.size < 3) return null

        var bestInliers: List<Point3f> = emptyList()
        repeat(iterations) {
            val i0 = random.nextInt(points.size)
            var i1 = random.nextInt(points.size)
            var i2 = random.nextInt(points.size)
            if (i0 == i1 || i0 == i2 || i1 == i2) return@repeat
            val p0 = points[i0]
            val p1 = points[i1]
            val p2 = points[i2]
            val plane = planeFromPoints(p0, p1, p2) ?: return@repeat
            val inliers = points.filter { abs(plane.signedDistance(it)) <= inlierThresholdM }
            if (inliers.size > bestInliers.size) bestInliers = inliers
        }

        if (bestInliers.size < 3) return null
        val refined = leastSquaresPlane(bestInliers) ?: return null
        val finalInliers = points.filter { abs(refined.signedDistance(it)) <= inlierThresholdM }
        return GroundFitResult(refined, finalInliers.size, points.size)
    }

    fun residuals(plane: Plane, points: List<Point3f>): FloatArray =
        FloatArray(points.size) { i -> plane.signedDistance(points[i]) }

    internal fun planeFromPoints(p0: Point3f, p1: Point3f, p2: Point3f): Plane? {
        val ux = p1.x - p0.x
        val uy = p1.y - p0.y
        val uz = p1.z - p0.z
        val vx = p2.x - p0.x
        val vy = p2.y - p0.y
        val vz = p2.z - p0.z
        var a = uy * vz - uz * vy
        var b = uz * vx - ux * vz
        var c = ux * vy - uy * vx
        val n = sqrt(a * a + b * b + c * c)
        if (n < 1e-6f) return null
        a /= n
        b /= n
        c /= n
        // Prefer normal with +Y (up)
        if (b < 0f) {
            a = -a
            b = -b
            c = -c
        }
        val d = -(a * p0.x + b * p0.y + c * p0.z)
        return Plane(a, b, c, d)
    }

    /** Simple centroid + covariance normal for near-horizontal patches. */
    internal fun leastSquaresPlane(points: List<Point3f>): Plane? {
        if (points.size < 3) return null
        var cx = 0f
        var cy = 0f
        var cz = 0f
        for (p in points) {
            cx += p.x
            cy += p.y
            cz += p.z
        }
        val inv = 1f / points.size
        cx *= inv
        cy *= inv
        cz *= inv

        // Use three spread points around centroid via PCA-lite: max variance axes
        // Fallback: fit z ≈ p0 + p1*x + p2*y  →  p1 x + p2 y - z + p0 = 0
        var sxx = 0f
        var sxy = 0f
        var sxz = 0f
        var syy = 0f
        var syz = 0f
        for (p in points) {
            val dx = p.x - cx
            val dy = p.y - cy
            val dz = p.z - cz
            sxx += dx * dx
            sxy += dx * dy
            sxz += dx * dz
            syy += dy * dy
            syz += dy * dz
        }
        // Solve for normal of plane through centroid using cross of two principal directions
        // Approximate with plane: a(x-cx)+b(y-cy)+c(z-cz)=0 preferring b dominant.
        // Use: treat as Y = k0 + k1 X + k2 Z  (height vs ground coords)
        var sXX = 0f
        var sXZ = 0f
        var sZZ = 0f
        var sXY = 0f
        var sZY = 0f
        for (p in points) {
            val X = p.x - cx
            val Z = p.z - cz
            val Y = p.y - cy
            sXX += X * X
            sXZ += X * Z
            sZZ += Z * Z
            sXY += X * Y
            sZY += Z * Y
        }
        val det = sXX * sZZ - sXZ * sXZ
        if (abs(det) < 1e-8f) {
            return Plane(0f, 1f, 0f, -cy)
        }
        val k1 = (sXY * sZZ - sXZ * sZY) / det
        val k2 = (sXX * sZY - sXZ * sXY) / det
        // Y - k1 X - k2 Z = 0 about centroid → -k1 x + 1 y -k2 z + d = 0
        var a = -k1
        var b = 1f
        var c = -k2
        val n = sqrt(a * a + b * b + c * c)
        a /= n
        b /= n
        c /= n
        val d = -(a * cx + b * cy + c * cz)
        return Plane(a, b, c, d)
    }
}
