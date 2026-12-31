package com.example.odumonitor.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceConfigTest {

    @Test
    fun enums_fromNameFallbackSafely() {
        assertEquals(RetroSkin.SYSTEM, RetroSkin.fromName(null))
        assertEquals(RetroSkin.SYSTEM, RetroSkin.fromName("UNKNOWN"))
        assertEquals(RetroSkin.OLED, RetroSkin.fromName("OLED"))

        assertEquals(AccentPalette.OCEAN, AccentPalette.fromName(null))
        assertEquals(AccentPalette.OCEAN, AccentPalette.fromName("NEON_PURPLE"))
        assertEquals(AccentPalette.DYNAMIC, AccentPalette.fromName("DYNAMIC"))

        assertEquals(DisplayDensity.NORMAL, DisplayDensity.fromName(null))
        assertEquals(DisplayDensity.NORMAL, DisplayDensity.fromName("HUGE"))
        assertEquals(DisplayDensity.COMPACT, DisplayDensity.fromName("COMPACT"))
    }

    @Test
    fun computeEffectiveFontScale_clampsSafelyForAccessibility() {
        assertEquals(0.94f, computeEffectiveFontScale(1.0f, DisplayDensity.COMPACT), 0.001f)
        assertEquals(1.0f, computeEffectiveFontScale(1.0f, DisplayDensity.NORMAL), 0.001f)
        assertEquals(1.12f, computeEffectiveFontScale(1.0f, DisplayDensity.LARGE), 0.001f)
        assertEquals(1.5f, computeEffectiveFontScale(1.8f, DisplayDensity.LARGE), 0.001f)
        assertEquals(0.8f, computeEffectiveFontScale(0.5f, DisplayDensity.COMPACT), 0.001f)
    }
}
