package com.marianoalda.groundhazard

/**
 * Converts a depth image (millimetres or metres) into a camera-space point cloud.
 * Pure logic — unit-testable without ARCore.
 */
object DepthUnprojector {

    /**
     * @param depthMeters row-major depth in metres; 0 = invalid
     * @param confidence optional 0..1 map same size; null ⇒ confidence 1
     * @param stride sample every Nth pixel to stay in latency budget
     */
    fun unproject(
        depthMeters: FloatArray,
        width: Int,
        height: Int,
        intrinsics: DepthIntrinsics,
        confidence: FloatArray? = null,
        minConfidence: Float = ThreatScope.MIN_DEPTH_CONFIDENCE,
        stride: Int = 4,
        maxRangeM: Float = ThreatScope.MAX_RANGE_M,
    ): List<Point3f> {
        require(depthMeters.size == width * height) {
            "depth size ${depthMeters.size} != ${width * height}"
        }
        require(confidence == null || confidence.size == depthMeters.size)
        require(stride >= 1)

        val out = ArrayList<Point3f>((width / stride) * (height / stride))
        var i = 0
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                i = y * width + x
                val z = depthMeters[i]
                if (z > 0.05f && z <= maxRangeM) {
                    val c = confidence?.get(i) ?: 1f
                    if (c >= minConfidence) {
                        val xn = (x - intrinsics.cx) / intrinsics.fx
                        val yn = (y - intrinsics.cy) / intrinsics.fy
                        // Camera: x right, y down in image → flip Y to up
                        out.add(Point3f(x = xn * z, y = -yn * z, z = z, confidence = c))
                    }
                }
                x += stride
            }
            y += stride
        }
        return out
    }

    /** Apply a pitch rotation (radians, camera tilt down positive) to level points. */
    fun applyPitch(points: List<Point3f>, pitchRad: Float): List<Point3f> {
        val c = kotlin.math.cos(pitchRad)
        val s = kotlin.math.sin(pitchRad)
        return points.map { p ->
            // Rotate around X: level ground when phone looks downward
            val y = p.y * c - p.z * s
            val z = p.y * s + p.z * c
            p.copy(y = y, z = z)
        }
    }
}
