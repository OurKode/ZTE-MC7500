package com.example.odumonitor.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class FrequencyConverterBandLockTest {

    @Test
    fun `parse4gActiveBands parses decimal and hex masks`() {
        assertEquals(listOf(3, 5), FrequencyConverter.parse4gActiveBands("20"))
        assertEquals(listOf(3, 5), FrequencyConverter.parse4gActiveBands("0x14"))
        assertEquals(listOf(3, 5), FrequencyConverter.parse4gActiveBands("0X14"))
    }

    @Test
    fun `parse4gActiveBands and format4gBandLockCompact handle CSV band lists`() {
        assertEquals(listOf(1, 3, 8), FrequencyConverter.parse4gActiveBands("1,3,8"))
        assertEquals(listOf(1, 3, 8), FrequencyConverter.parse4gActiveBands("B8, b1, 3, 3"))
        assertEquals("B1, B3, B8", FrequencyConverter.format4gBandLockCompact("1,3,8"))
    }

    @Test
    fun `parse4gActiveBands handles wide masks beyond 44 bits`() {
        val band48Mask = BigInteger.ONE.shiftLeft(47).toString()
        assertEquals(listOf(48), FrequencyConverter.parse4gActiveBands(band48Mask))
    }

    @Test
    fun `format4gBandLockCompact formats locked, auto, and null states`() {
        assertEquals("B3, B5", FrequencyConverter.format4gBandLockCompact("20"))
        assertEquals("B3, B5", FrequencyConverter.format4gBandLockCompact("0x14"))
        assertEquals("AUTO", FrequencyConverter.format4gBandLockCompact("0"))
        assertEquals("AUTO", FrequencyConverter.format4gBandLockCompact(FrequencyConverter.FULL_4G_MASK.toString()))
        assertNull(FrequencyConverter.format4gBandLockCompact(null))
        assertNull(FrequencyConverter.format4gBandLockCompact("   "))
    }

    @Test
    fun `format5gBandLockCompact formats locked, auto, and null states`() {
        assertEquals("n41, n40", FrequencyConverter.format5gBandLockCompact("41,40"))
        assertEquals("n41, n40", FrequencyConverter.format5gBandLockCompact("N41, n40"))
        assertEquals("AUTO", FrequencyConverter.format5gBandLockCompact("0"))
        assertEquals("AUTO", FrequencyConverter.format5gBandLockCompact("auto"))
        assertEquals(
            "AUTO",
            FrequencyConverter.format5gBandLockCompact(FrequencyConverter.FULL_5G_BANDS.joinToString(","))
        )
        assertNull(FrequencyConverter.format5gBandLockCompact(null))
        assertNull(FrequencyConverter.format5gBandLockCompact(""))
    }

    @Test
    fun `SUPPORTED_4G_BANDS includes band 5 and excludes unsupported bands 42 and 43`() {
        assertTrue(FrequencyConverter.SUPPORTED_4G_BANDS.contains(5))
        assertFalse(FrequencyConverter.SUPPORTED_4G_BANDS.contains(42))
        assertFalse(FrequencyConverter.SUPPORTED_4G_BANDS.contains(43))
    }

    @Test
    fun `format band lock compact honors router-specific supported bands`() {
        assertEquals("AUTO", FrequencyConverter.format4gBandLockCompact("0x14", listOf(3, 5)))
        assertEquals("B5", FrequencyConverter.format4gBandLockCompact("0x10", listOf(3, 5)))
        assertEquals("AUTO", FrequencyConverter.format5gBandLockCompact("40,41", listOf("40", "41")))
        assertEquals("n41", FrequencyConverter.format5gBandLockCompact("41", listOf("40", "41")))
    }
}
