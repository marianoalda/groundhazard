package com.marianoalda.groundhazard

/**
 * Core PoC pipeline: unproject → pitch level → ground fit → detect.
 * Depth is assumed to come from ARCore (or a synthetic source in tests), not 2-frame stereo.
 */
class HazardPipeline(
    private val tracer: LatencyTracer? = null,
) {
    data class Input(
        val depthMeters: FloatArray,
        val width: Int,
        val height: Int,
        val intrinsics: DepthIntrinsics,
        val confidence: FloatArray? = null,
        val pitchRad: Float = 0f,
        val stride: Int = 4,
    )

    data class Output(
        val detection: DetectionResult,
        val ground: GroundFitResult?,
        val pointCount: Int,
        val latency: FrameLatencyReport?,
        val skipped: Boolean = false,
        val skipReason: String? = null,
    )

    fun process(input: Input, gait: GaitState? = null): Output {
        // Caller owns LatencyTracer.beginFrame() / finish() and the "capture" + "alert" stages.

        if (gait?.shouldSkipFrame == true) {
            return Output(
                detection = DetectionResult(emptyList(), 0, 0),
                ground = null,
                pointCount = 0,
                latency = null,
                skipped = true,
                skipReason = "imu_gate",
            )
        }

        tracer?.start("unproject")
        var points = DepthUnprojector.unproject(
            depthMeters = input.depthMeters,
            width = input.width,
            height = input.height,
            intrinsics = input.intrinsics,
            confidence = input.confidence,
            stride = input.stride,
        )
        if (input.pitchRad != 0f) {
            points = DepthUnprojector.applyPitch(points, input.pitchRad)
        } else if (gait != null) {
            points = DepthUnprojector.applyPitch(points, gait.pitchRad)
        }
        tracer?.end("unproject")

        tracer?.start("ground_fit")
        val ground = GroundPlaneFitter.fit(points)
        tracer?.end("ground_fit")

        tracer?.start("detect")
        val detection = if (ground == null) {
            DetectionResult(emptyList(), 0, points.size)
        } else {
            HazardDetector.detect(points, ground.plane)
        }
        tracer?.end("detect")

        // Caller times "alert" then calls tracer.finish().
        return Output(
            detection = detection,
            ground = ground,
            pointCount = points.size,
            latency = null,
        )
    }
}
