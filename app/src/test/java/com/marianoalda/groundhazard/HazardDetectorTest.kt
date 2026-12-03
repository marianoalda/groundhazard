package com.marianoalda.groundhazard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HazardDetectorTest {
    @Test
    fun detectsRaisedStepInRoi() {
        val rng = Random(7)
        val points = ArrayList<Point3f>()
        repeat(300) {
            val x = rng.nextFloat() * 0.6f - 0.3f
            val z = 0.5f + rng.nextFloat()
            points.add(Point3f(x, -1.2f, z, 1f))
        }
        // Narrow raised band → STEP_UP (width below bulky threshold)
        repeat(60) {
            val x = rng.nextFloat() * 0.10f - 0.05f
            points.add(Point3f(x, -1.2f + 0.12f, 0.95f, 1f))
        }
        val plane = Plane(0f, 1f, 0f, 1.2f)
        val result = HazardDetector.detect(points, plane)
        assertTrue(result.hazards.isNotEmpty())
        val h = result.hazards.first()
        assertTrue(h.heightM >= ThreatScope.MIN_HAZARD_HEIGHT_M)
        assertTrue(ThreatScope.isInRange(h.forwardM))
        assertEquals(ThreatScope.HazardKind.STEP_UP, h.kind)
    }

    @Test
    fun pipelineStagesProduceHazardAndLatency() {
        val tracer = LatencyTracer(logEnabled = false)
        tracer.beginFrame()
        tracer.start("capture")
        val points = ArrayList<Point3f>()
        repeat(200) { i ->
            val x = (i % 20) * 0.02f - 0.2f
            val z = 0.6f + (i / 20) * 0.04f
            points.add(Point3f(x, -1.2f, z, 1f))
        }
        repeat(50) { i ->
            val x = (i % 10) * 0.01f - 0.05f
            points.add(Point3f(x, -1.08f, 0.9f, 1f))
        }
        tracer.end("capture")

        tracer.start("unproject")
        tracer.end("unproject")

        tracer.start("ground_fit")
        val ground = GroundPlaneFitter.fit(points, iterations = 50, random = Random(1))
        tracer.end("ground_fit")
        assertTrue(ground != null)

        tracer.start("detect")
        val detection = HazardDetector.detect(points, ground!!.plane)
        tracer.end("detect")

        tracer.start("alert")
        tracer.end("alert")
        val report = tracer.finish()

        assertTrue("expected hazard, got ${detection.hazards}", detection.hazards.isNotEmpty())
        assertTrue(report.e2eSoftwareMs >= 0)
        assertTrue(LatencyBudget.passesSoftwareP95(report.e2eSoftwareMs) || report.e2eSoftwareMs < 50)
    }
}
