package com.marianoalda.groundhazard

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class GroundPlaneFitterTest {
    @Test
    fun fitsFlatGroundWithOutlierStep() {
        val rng = Random(42)
        val points = ArrayList<Point3f>()
        repeat(200) {
            val x = rng.nextFloat() * 0.8f - 0.4f
            val z = 0.5f + rng.nextFloat() * 1.0f
            points.add(Point3f(x, -1.2f + (rng.nextFloat() - 0.5f) * 0.01f, z, 1f))
        }
        // Step outliers
        repeat(40) {
            val x = rng.nextFloat() * 0.3f - 0.15f
            points.add(Point3f(x, -1.2f + 0.12f, 0.9f, 1f))
        }

        val fit = GroundPlaneFitter.fit(points, iterations = 60, random = rng)
        assertNotNull(fit)
        assertTrue(fit!!.inlierCount >= 150)
        val dist = abs(fit.plane.signedDistance(Point3f(0f, -1.2f, 1.0f)))
        assertTrue("plane should pass near ground, dist=$dist", dist < 0.05f)
    }
}
