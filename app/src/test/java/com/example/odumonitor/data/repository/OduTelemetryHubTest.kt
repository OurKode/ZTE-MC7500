package com.example.odumonitor.data.repository

import app.cash.turbine.test
import com.example.odumonitor.data.model.OduSignalState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class OduTelemetryHubTest {

    @Test
    fun `latestSignal emits published telemetry updates`() = runTest {
        val sample = OduSignalState(
            isConnected = true,
            connectionType = "ENDC",
            provider = "TestCarrier",
            nrBand = "n40",
            nrRsrp = -82,
            lastUpdated = 1_000L
        )
        val updated = sample.copy(
            nrBand = "n78",
            nrRsrp = -75,
            lastUpdated = 2_000L
        )

        OduTelemetryHub.latestSignal.test {
            // Drain current StateFlow value (null or left over from another test).
            awaitItem()

            OduTelemetryHub.publishSignal(sample)
            assertEquals(sample, awaitItem())

            OduTelemetryHub.publishSignal(updated)
            assertEquals(updated, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `releaseUi does not go negative when called without acquireUi`() = runTest {
        OduTelemetryHub.releaseUi()
        OduTelemetryHub.releaseUi()

        val sample = OduSignalState(
            isConnected = false,
            connectionType = "Disconnected",
            provider = "ODU offline",
            lastUpdated = 3_000L
        )
        OduTelemetryHub.latestSignal.test {
            awaitItem()
            OduTelemetryHub.publishSignal(sample)
            assertEquals(sample, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
