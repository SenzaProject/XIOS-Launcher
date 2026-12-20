package com.senzaproject.xios

import com.senzaproject.xios.core.apps.IconMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconMathTest {
    private val red = IconMath.argb(255, 220, 30, 30)
    private val white = IconMath.argb(255, 255, 255, 255)
    private val clear = IconMath.argb(0, 0, 0, 0)

    @Test
    fun dominantColorIgnoresTransparentAndNearWhite() {
        val px = IntArray(100) { if (it < 30) red else if (it < 60) white else clear }
        val dom = IconMath.dominantColor(px)
        assertNotNull(dom)
        assertEquals(220, IconMath.red(dom!!))
    }

    @Test
    fun dominantColorNullWhenOnlyWhiteOrTransparent() {
        assertNull(IconMath.dominantColor(IntArray(50) { if (it % 2 == 0) white else clear }))
    }

    @Test
    fun dullBackgroundDetection() {
        assertTrue(IconMath.isDullBackground(0.3f, IconMath.argb(255, 240, 240, 240)))
        assertTrue(IconMath.isDullBackground(1f, IconMath.argb(255, 200, 200, 205)))
        assertFalse(IconMath.isDullBackground(1f, IconMath.argb(255, 20, 120, 230)))
        assertFalse(IconMath.isDullBackground(1f, IconMath.argb(255, 10, 10, 10)))
    }

    @Test
    fun gradientPairIsLighterOnTop() {
        val (top, bottom) = IconMath.gradientPair(IconMath.argb(255, 60, 120, 200))
        assertTrue(IconMath.luminance(top) > IconMath.luminance(bottom))
    }

    @Test
    fun tintedColorsUseTargetLightness() {
        val accent = IconMath.argb(255, 48, 209, 88)
        val fg = IconMath.toHsl(IconMath.tintedForeground(accent))
        val bg = IconMath.toHsl(IconMath.tintedBackground(accent).first)
        assertEquals(0.75f, fg[2], 0.02f)
        assertTrue(bg[2] < 0.3f)
    }

    @Test
    fun hslRoundTrip() {
        val c = IconMath.argb(255, 40, 160, 90)
        val hsl = IconMath.toHsl(c)
        val back = IconMath.fromHsl(hsl[0], hsl[1], hsl[2])
        assertEquals(IconMath.red(c).toFloat(), IconMath.red(back).toFloat(), 2f)
        assertEquals(IconMath.green(c).toFloat(), IconMath.green(back).toFloat(), 2f)
        assertEquals(IconMath.blue(c).toFloat(), IconMath.blue(back).toFloat(), 2f)
    }

    @Test
    fun whiteFractionCountsOnlyOpaquePixels() {
        val px = IntArray(10) { if (it < 4) white else if (it < 6) red else clear }
        assertEquals(4f / 6f, IconMath.whiteFraction(px), 0.01f)
    }
}
