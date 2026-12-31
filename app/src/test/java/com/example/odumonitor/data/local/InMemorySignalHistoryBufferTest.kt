package com.example.odumonitor.data.local

import com.example.odumonitor.data.model.OduSignalState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemorySignalHistoryBufferTest {

    private fun sample(
        ts: Long,
        connected: Boolean = true,
        lteRsrp: Int = -90,
        lteSinr: Float = 10f,
        nrRsrp: Int = -85,
        nrSinr: Float = 15f,
        trafficAvailable: Boolean = true,
        down: Long = 1_000L,
        up: Long = 500L,
        error: String? = "huge error payload"
    ) = OduSignalState(
        isConnected = connected,
        lteRsrp = lteRsrp,
        lteRsrq = -10,
        lteSinr = lteSinr,
        nrRsrp = nrRsrp,
        nrRsrq = -9,
        nrSinr = nrSinr,
        trafficAvailable = trafficAvailable,
        downloadSpeedBps = down,
        uploadSpeedBps = up,
        errorMessage = error,
        lastUpdated = ts
    )

    @Test
    fun enforcesMaxSampleCap() {
        val buffer = InMemorySignalHistoryBuffer(maxSamples = 5, maxAgeMs = 60_000L)
        for (i in 1..10) {
            buffer.record(sample(ts = i * 1_000L, lteRsrp = -100 + i), nowMs = i * 1_000L)
        }

        assertEquals(5, buffer.size())
        val out = buffer.query(sinceTimestampMs = 0L, windowDurationMs = 60_000L, maxPoints = 60)
        assertEquals(5, out.size)
        assertEquals(-94, out.first().lteRsrp)
        assertEquals(-90, out.last().lteRsrp)
        assertEquals(null, out.first().errorMessage)
    }

    @Test
    fun evictsSamplesOlderThanMaxAgeAndIgnoresDisconnected() {
        val buffer = InMemorySignalHistoryBuffer(maxSamples = 900, maxAgeMs = 15_000L)
        buffer.record(sample(ts = 1_000L), nowMs = 1_000L)
        buffer.record(sample(ts = 5_000L, connected = false), nowMs = 5_000L)
        buffer.record(sample(ts = 10_000L), nowMs = 10_000L)
        buffer.record(sample(ts = 20_000L), nowMs = 20_000L)

        assertEquals(2, buffer.size())
        val out = buffer.query(sinceTimestampMs = 0L, windowDurationMs = 60_000L, maxPoints = 60)
        assertEquals(listOf(10_000L, 20_000L), out.map { it.lastUpdated })
    }

    @Test
    fun bucketsSamplesAndPreservesZeroRsrpAndTrafficGaps() {
        val buffer = InMemorySignalHistoryBuffer(maxSamples = 900, maxAgeMs = 900_000L)
        // windowDurationMs = 300_000, maxPoints = 60 => bucketSizeMs = 5_000
        buffer.record(sample(ts = 10_000L, lteRsrp = 0, lteSinr = 0f, trafficAvailable = false, down = 999L), nowMs = 14_000L)
        buffer.record(sample(ts = 11_000L, lteRsrp = -80, lteSinr = 10f, trafficAvailable = true, down = 200L, up = 100L), nowMs = 14_000L)
        buffer.record(sample(ts = 16_000L, lteRsrp = -90, lteSinr = 20f, trafficAvailable = false, down = 500L), nowMs = 16_000L)

        val out = buffer.query(sinceTimestampMs = 0L, windowDurationMs = 300_000L, maxPoints = 60)
        assertEquals(2, out.size)

        // First bucket averages only non-zero RSRP (-80), includes 0f SINR ((0+10)/2=5), keeps traffic sample.
        assertEquals(-80, out[0].lteRsrp)
        assertEquals(5f, out[0].lteSinr, 0.01f)
        assertTrue(out[0].trafficAvailable)
        assertEquals(200L, out[0].downloadSpeedBps)
        assertEquals(100L, out[0].uploadSpeedBps)

        // Second bucket has no traffic samples -> trafficAvailable stays false and speeds are 0.
        assertEquals(-90, out[1].lteRsrp)
        assertFalse(out[1].trafficAvailable)
        assertEquals(0L, out[1].downloadSpeedBps)
        assertEquals(16_000L, out[1].lastUpdated)
    }

    @Test
    fun clearRemovesAllSamples() {
        val buffer = InMemorySignalHistoryBuffer()
        buffer.record(sample(ts = 10_000L), nowMs = 10_000L)
        assertEquals(1, buffer.size())
        buffer.clear()
        assertEquals(0, buffer.size())
        assertTrue(buffer.query(sinceTimestampMs = 0L, windowDurationMs = 60_000L).isEmpty())
    }

    @Test
    fun availableRangesAndClampMatchRamWindow() {
        assertEquals(ChartTimeRange.entries, ChartTimeRange.availableRanges(saveToStorage = true))
        assertEquals(
            listOf(
                ChartTimeRange.ONE_MINUTE,
                ChartTimeRange.FIVE_MINUTES,
                ChartTimeRange.FIFTEEN_MINUTES
            ),
            ChartTimeRange.availableRanges(saveToStorage = false)
        )
        assertEquals(
            ChartTimeRange.FIFTEEN_MINUTES,
            ChartTimeRange.clampForStorageMode(ChartTimeRange.TWENTY_FOUR_HOURS, saveToStorage = false)
        )
        assertEquals(
            ChartTimeRange.FIVE_MINUTES,
            ChartTimeRange.clampForStorageMode(ChartTimeRange.FIVE_MINUTES, saveToStorage = false)
        )
        assertEquals(
            ChartTimeRange.TWENTY_FOUR_HOURS,
            ChartTimeRange.clampForStorageMode(ChartTimeRange.TWENTY_FOUR_HOURS, saveToStorage = true)
        )
    }
}
