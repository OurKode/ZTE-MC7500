package com.example.odumonitor.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryRetentionTest {

    @Test
    fun entries_matchChartTimeRangeOptionsUpTo24Hours() {
        assertEquals(
            listOf(
                HistoryRetention.ONE_HOUR,
                HistoryRetention.SIX_HOURS,
                HistoryRetention.TWENTY_FOUR_HOURS
            ),
            HistoryRetention.entries
        )
    }

    @Test
    fun fromName_mapsLegacyAndUnknownValuesTo24Hours() {
        val legacyValues = listOf("ONE_WEEK", "ONE_MONTH", "ONE_YEAR", "MANUAL", "UNKNOWN", "", null)
        legacyValues.forEach { raw ->
            assertEquals(HistoryRetention.TWENTY_FOUR_HOURS, HistoryRetention.fromName(raw))
        }
    }

    @Test
    fun fromName_resolvesCurrentValues() {
        assertEquals(HistoryRetention.ONE_HOUR, HistoryRetention.fromName("ONE_HOUR"))
        assertEquals(HistoryRetention.SIX_HOURS, HistoryRetention.fromName("SIX_HOURS"))
        assertEquals(HistoryRetention.TWENTY_FOUR_HOURS, HistoryRetention.fromName("TWENTY_FOUR_HOURS"))
    }
}
