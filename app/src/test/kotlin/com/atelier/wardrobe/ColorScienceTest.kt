package com.atelier.wardrobe

import com.atelier.wardrobe.engine.ColorScience
import com.atelier.wardrobe.engine.Lab
import org.junit.Assert.*
import org.junit.Test

/** Phase 2 gate: pure color science. */
class ColorScienceTest {

    @Test
    fun white_is_l100_neutral() {
        val lab = ColorScience.srgbToLab(255, 255, 255)
        assertEquals(100.0, lab.l, 0.5)
        assertEquals(0.0, lab.a, 1.5)
        assertTrue(ColorScience.isNeutral(lab))
    }

    @Test
    fun black_is_l0() {
        val lab = ColorScience.srgbToLab(0, 0, 0)
        assertEquals(0.0, lab.l, 0.5)
        assertTrue(ColorScience.isNeutral(lab))
    }

    @Test
    fun blue_b_channel_is_negative() {
        val lab = ColorScience.srgbToLab(40, 80, 200)
        assertTrue("b=${lab.b}", lab.b < 0)
        assertTrue(ColorScience.chroma(lab) > 12.0)
    }

    @Test
    fun delta_e_identity_is_zero() {
        val lab = ColorScience.srgbToLab(200, 120, 40)
        assertEquals(0.0, ColorScience.labDistance(lab, lab), 1e-9)
    }

    @Test
    fun harmony_classes() {
        val red = ColorScience.srgbToLab(200, 30, 30)
        val orange = ColorScience.srgbToLab(220, 120, 40)
        val blue = ColorScience.srgbToLab(30, 60, 200)
        val same = ColorScience.srgbToLab(200, 30, 30)
        assertEquals("MONOCHROME", ColorScience.harmony(red, same))
        assertEquals("ANALOGOUS", ColorScience.harmony(red, orange))
        assertEquals("COMPLEMENTARY", ColorScience.harmony(red, blue))
        val white = ColorScience.srgbToLab(250, 250, 250)
        assertEquals("NEUTRAL_PAIR", ColorScience.harmony(red, white))
    }

    @Test
    fun tonal_light_dark_pair_is_monochrome() {
        val deepBlue = ColorScience.srgbToLab(0, 0, 200)
        val midBlue = ColorScience.srgbToLab(0, 0, 110)
        assertFalse(ColorScience.isNeutral(deepBlue))
        assertFalse(ColorScience.isNeutral(midBlue))
        assertTrue("dE=${ColorScience.labDistance(deepBlue, midBlue)}", ColorScience.labDistance(deepBlue, midBlue) >= 12.0)
        assertEquals("MONOCHROME", ColorScience.harmony(deepBlue, midBlue))
    }

    @Test
    fun dominant_colors_ignores_transparent_pixels() {
        val half = IntArray(64) { if (it < 32) 0x00000000 else 0xFFFF0000.toInt() }
        val dom = ColorScience.dominantColors(half, k = 2)
        assertEquals(1, dom.size)
        assertEquals("#FF0000", dom[0])
    }

    @Test
    fun dominant_colors_two_cluster_order() {
        val px = mutableListOf<Int>()
        repeat(48) { px += 0xFF204080.toInt() }  // blue, majority
        repeat(16) { px += 0xFFEEDD22.toInt() }  // yellow
        val dom = ColorScience.dominantColors(px.toIntArray(), k = 2)
        assertEquals(2, dom.size)
        assertEquals("#204080", dom[0])
        assertEquals("#EEDD22", dom[1])
    }

    @Test
    fun family_names() {
        assertEquals("White", ColorScience.colorFamilyName("#FFFFFF"))
        assertEquals("Black", ColorScience.colorFamilyName("#101014"))
        assertTrue(ColorScience.colorFamilyName("#204080").endsWith("Blue"))
        assertTrue(ColorScience.colorFamilyName("#EEDD22").contains("Yellow"))
    }

    @Test
    fun undertone_from_cheek_lab() {
        assertEquals("WARM", ColorScience.undertoneFromCheekLab(Lab(60.0, 20.0, 30.0)))
        assertEquals("COOL", ColorScience.undertoneFromCheekLab(Lab(60.0, 30.0, 20.0)))
        assertEquals("NEUTRAL", ColorScience.undertoneFromCheekLab(Lab(60.0, 20.0, 22.0)))
    }
}
