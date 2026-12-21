package com.example.odumonitor.ui.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioInputTest {

    @Test
    fun commaAndPlusAndSpaces_allParseTheSame() {
        val expected = listOf(1, 3, 28)
        assertEquals(expected, parseBandList("1,3,28", 261, KNOWN_5G_BANDS).bands)
        assertEquals(expected, parseBandList("1 + 3 + 28", 261, KNOWN_5G_BANDS).bands)
        assertEquals(expected, parseBandList("  1, 3 28 ", 261, KNOWN_5G_BANDS).bands)
    }

    @Test
    fun bandsAreSortedAndDeduplicatedOnlyWhenUnique() {
        val parse = parseBandList("28,1,3", 261, KNOWN_5G_BANDS)
        assertTrue(parse.isValid)
        assertEquals(listOf(1, 3, 28), parse.bands)

        val duplicate = parseBandList("1,3,1", 261, KNOWN_5G_BANDS)
        assertEquals(BandListError.DUPLICATE, duplicate.error)
        assertEquals("1", duplicate.offending)
    }

    @Test
    fun emptyAndNonNumericInputAreRejected() {
        assertEquals(BandListError.EMPTY, parseBandList("   ", 62, KNOWN_4G_BANDS).error)
        assertEquals(BandListError.INVALID_TOKEN, parseBandList("1,abc", 62, KNOWN_4G_BANDS).error)
        assertEquals(BandListError.INVALID_TOKEN, parseBandList("1,-3", 62, KNOWN_4G_BANDS).error)
    }

    @Test
    fun fourGBandsAbove62AreRejectedBecauseTheMaskCannotHoldThem() {
        assertEquals(BandListError.OUT_OF_RANGE, parseBandList("63", 62, KNOWN_4G_BANDS).error)
        assertEquals(BandListError.OUT_OF_RANGE, parseBandList("0", 62, KNOWN_4G_BANDS).error)
        assertTrue(parseBandList("62", 62, KNOWN_4G_BANDS).isValid)
    }

    @Test
    fun fiveGBandsAbove261AreRejected() {
        assertEquals(BandListError.OUT_OF_RANGE, parseBandList("262", 261, KNOWN_5G_BANDS).error)
        assertTrue(parseBandList("261", 261, KNOWN_5G_BANDS).isValid)
    }

    @Test
    fun unknownBandsWarnWithoutBlocking() {
        val parse = parseBandList("1,45", 62, KNOWN_4G_BANDS)
        assertTrue(parse.isValid)
        assertEquals(listOf(45), parse.unknownBands)

        val known = parseBandList("1,3,78", 261, KNOWN_5G_BANDS)
        assertTrue(known.unknownBands.isEmpty())
    }

    @Test
    fun positiveIntsOnlyForCellLockFields() {
        assertEquals(10, parsePositiveInt("10"))
        assertEquals(1650, parsePositiveInt(" 1650 "))
        assertNull(parsePositiveInt(""))
        assertNull(parsePositiveInt("0"))
        assertNull(parsePositiveInt("-5"))
        assertNull(parsePositiveInt("12a"))
        assertNull(parsePositiveInt("99999999999999"))
    }

    @Test
    fun extractBandNumbers_parsesServingBandStrings() {
        assertEquals(listOf(3), extractBandNumbers("LTE BAND 3", 62))
        assertEquals(listOf(1, 3), extractBandNumbers("B1+B3", 62))
        assertEquals(listOf(40), extractBandNumbers("n40", 261))
        assertEquals(listOf(78), extractBandNumbers("NR5G n78", 261))
        assertEquals(emptyList<Int>(), extractBandNumbers("-", 62))
        assertEquals(emptyList<Int>(), extractBandNumbers("", 261))
    }

    @Test
    fun active4gBandsFromState_prefersLockAndFallsBackToServingBand() {
        assertEquals(listOf(3, 5), active4gBandsFromState("20", "LTE BAND 1"))
        assertEquals(listOf(1, 3, 8), active4gBandsFromState("1,3,8", "LTE BAND 40"))
        assertEquals(listOf(3), active4gBandsFromState("0", "LTE BAND 3"))
        assertEquals(
            listOf(40),
            active4gBandsFromState(com.example.odumonitor.util.FrequencyConverter.FULL_4G_MASK.toString(), "LTE BAND 40")
        )
        assertEquals(listOf(8), active4gBandsFromState(null, "B8"))
        assertEquals(emptyList<Int>(), active4gBandsFromState(null, "-"))
    }

    @Test
    fun active5gBandsFromState_prefersLockAndFallsBackToServingBand() {
        assertEquals(listOf(40, 78), active5gBandsFromState("40,78", "n41"))
        assertEquals(listOf(41), active5gBandsFromState("0", "n41"))
        assertEquals(
            listOf(40),
            active5gBandsFromState(
                com.example.odumonitor.util.FrequencyConverter.FULL_5G_BANDS.joinToString(","),
                "n40"
            )
        )
        assertEquals(listOf(78), active5gBandsFromState(null, "NR5G n78"))
        assertEquals(emptyList<Int>(), active5gBandsFromState(null, "-"))
    }
}
