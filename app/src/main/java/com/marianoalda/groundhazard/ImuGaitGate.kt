package com.marianoalda.groundhazard

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class ImuSample(
    val timestampNs: Long,
    val ax: Float,
    val ay: Float,
    val az: Float,
    val gx: Float = 0f,
    val gy: Float = 0f,
    val gz: Float = 0f,
)

data class GaitState(
    /** Pitch rad: positive when camera tilted toward ground (approx). */
    val pitchRad: Float,
    val angularSpeedRadS: Float,
    val linearAccelMag: Float,
    /** True when bounce/turn is too violent for a reliable depth frame. */
    val shouldSkipFrame: Boolean,
)

/**
 * Lightweight IMU helper: estimate pitch from gravity and gate frames during extreme bounce.
 * Does not replace ARCore pose; complements ground leveling and latency-friendly frame selection.
 */
class ImuGaitGate(
    private val maxAngularSpeedRadS: Float = 2.5f,
    private val maxLinearAccelMag: Float = 14f,
) {
    private var lastGyroTs: Long = 0L
    private var pitch: Float = 0.4f // ~23° default look-down

    fun update(sample: ImuSample): GaitState {
        val gMag = sqrt(sample.ax * sample.ax + sample.ay * sample.ay + sample.az * sample.az)
        if (gMag > 0.5f) {
            // Device coords: Y along phone long axis up-ish when portrait upright;
            // pitch from gravity toward ground when rear camera aims forward-down.
            pitch = atan2(-sample.az, sample.ay)
        }
        val omega = sqrt(sample.gx * sample.gx + sample.gy * sample.gy + sample.gz * sample.gz)
        lastGyroTs = sample.timestampNs
        val skip = omega > maxAngularSpeedRadS || abs(gMag - 9.81f) > (maxLinearAccelMag - 9.81f)
        return GaitState(
            pitchRad = pitch,
            angularSpeedRadS = omega,
            linearAccelMag = gMag,
            shouldSkipFrame = skip,
        )
    }
}
