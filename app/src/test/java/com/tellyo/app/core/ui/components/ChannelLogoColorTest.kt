package com.tellyo.app.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelLogoColorTest {
    @Test fun ignoresTransparentPaddingAndMonochromeBackplates() {
        val pixels = IntArray(100) { 0x00FFFFFF }
        pixels.fill(0xFFFFFFFF.toInt(), 0, 30)
        pixels.fill(0xFF000000.toInt(), 30, 60)
        pixels.fill(0xFFE4236B.toInt(), 60, 75)
        assertEquals(0xFFE4236B.toInt(), dominantLogoRgb(pixels))
    }

    @Test fun picksTheDominantColorInAMulticolorLogo() {
        val pixels = IntArray(100) { if (it < 70) 0xFF14B8B7.toInt() else 0xFFE4236B.toInt() }
        assertEquals(0xFF14B8B7.toInt(), dominantLogoRgb(pixels))
    }

    @Test fun monochromeAndMissingLogosHaveNoExtractedColor() {
        assertNull(dominantLogoRgb(intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFAAAAAA.toInt())))
        assertNull(dominantLogoRgb(intArrayOf()))
    }
}
