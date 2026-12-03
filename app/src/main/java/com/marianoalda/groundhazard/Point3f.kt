package com.marianoalda.groundhazard

data class Point3f(
    val x: Float,
    val y: Float,
    val z: Float,
    val confidence: Float = 1f,
)

/**
 * Camera-space convention used by the PoC:
 * - +Z forward (away from camera, into the scene)
 * - +Y up
 * - +X right
 *
 * After leveling by IMU pitch, ground is approximately the plane of least residual.
 */
data class DepthIntrinsics(
    val fx: Float,
    val fy: Float,
    val cx: Float,
    val cy: Float,
    val width: Int,
    val height: Int,
)
