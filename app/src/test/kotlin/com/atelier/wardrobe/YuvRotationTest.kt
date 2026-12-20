package com.atelier.wardrobe

import com.atelier.wardrobe.studio.YuvSampler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YuvRotationTest {
    private val srcW = 240
    private val srcH = 120

    private fun map(rotation: Int, nx: Float, ny: Float): Pair<Int, Int> =
        YuvSampler.sensorX(nx, ny, rotation, srcW, srcH) to YuvSampler.sensorY(nx, ny, rotation, srcW, srcH)

    @Test fun rotation_270_uses_upright_x_for_sensor_row() {
        // Regression: 270 derived the sensor row from ny, collapsing every upright column onto one diagonal.
        assertEquals(srcW - 1, YuvSampler.sensorX(0f, 0f, 270, srcW, srcH))
        assertEquals(0, YuvSampler.sensorY(0f, 0f, 270, srcW, srcH))
        assertEquals(0, YuvSampler.sensorX(1f, 1f, 270, srcW, srcH))
        assertEquals(60, YuvSampler.sensorY(0.5f, 0f, 270, srcW, srcH))
    }

    @Test fun each_rotation_maps_an_upright_grid_one_to_one_onto_the_sensor() {
        val cols = 12
        val rows = 8
        for (rotation in listOf(0, 90, 180, 270)) {
            val seen = HashSet<Pair<Int, Int>>()
            for (c in 0 until cols) {
                for (r in 0 until rows) {
                    val (sx, sy) = map(rotation, (c + 0.5f) / cols, (r + 0.5f) / rows)
                    assertTrue("x out of range rot=$rotation", sx in 0 until srcW)
                    assertTrue("y out of range rot=$rotation", sy in 0 until srcH)
                    assertTrue("collision rot=$rotation cell=($c,$r)", seen.add(sx to sy))
                }
            }
            assertEquals(cols * rows, seen.size)
        }
    }

    @Test fun rotation_corners_land_on_the_expected_sensor_corners() {
        assertEquals(0 to 0, map(0, 0f, 0f))
        assertEquals(0 to srcH - 1, map(90, 0f, 0f))
        assertEquals(srcW - 1 to srcH - 1, map(180, 0f, 0f))
        assertEquals(srcW - 1 to 0, map(270, 0f, 0f))
    }
}
