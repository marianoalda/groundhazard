package com.marianoalda.groundhazard

/**
 * Builds a synthetic depth map for the on-device demo button.
 * Flat ground at constant depth with a raised “step” patch in the lower-center image
 * (closer depth / different plane residual after unproject + pitch).
 *
 * For deterministic unit tests, prefer constructing [Point3f] clouds directly.
 */
object SyntheticDepth {

    fun flatWithStep(
        width: Int = 160,
        height: Int = 120,
        fx: Float = 140f,
        fy: Float = 140f,
        groundDepthM: Float = 1.2f,
        stepDepthM: Float = 0.85f,
        lookDownPitchRad: Float = 0.35f,
    ): HazardPipeline.Input {
        val cx = width / 2f
        val cy = height / 2f
        val depth = FloatArray(width * height)
        val conf = FloatArray(width * height) { 1f }

        val u0 = (width * 0.40f).toInt()
        val u1 = (width * 0.60f).toInt()
        val v0 = (height * 0.55f).toInt()
        val v1 = (height * 0.75f).toInt()

        for (v in 0 until height) {
            for (u in 0 until width) {
                val inStep = u in u0 until u1 && v in v0 until v1
                depth[v * width + u] = if (inStep) stepDepthM else groundDepthM
            }
        }

        return HazardPipeline.Input(
            depthMeters = depth,
            width = width,
            height = height,
            intrinsics = DepthIntrinsics(fx, fy, cx, cy, width, height),
            confidence = conf,
            pitchRad = lookDownPitchRad,
            stride = 2,
        )
    }
}
