package com.example.odumonitor.ui.common

import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.remote.RouterBandCapabilities
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsFormatterTest {

    @Test
    fun build_includesSafeMetadataAndExcludesSensitiveIdentifiers() {
        val signal = OduSignalState(
            isConnected = true,
            isRouterLoggedIn = true,
            connectionType = "ENDC",
            netSelect = "LTE_AND_5G",
            signalBar = 5,
            lteBand = "LTE BAND 5",
            lteBandLock = "5",
            ltePci = 35,
            lteCellId = 56790915L,
            nrBand = "n40",
            nrBandLock = "40",
            nrPci = 217,
            nrCellId = 999888777L,
            lockLteCell = "0,0",
            lockNrCell = "217,472110,40",
            wanIp = "203.0.113.42",
            wanIpv6 = "2001:db8::1",
            simPhoneNumber = "+6281234567890",
            cpuTemp = "49",
            deviceUptimeSeconds = 3600L,
            softwareVersion = "BD_XLIDESMC7500V1.0.0B08",
            hardwareVersion = "MC7500HW_1.0.0",
            modelName = "MC7500 (G5 Plus)"
        )
        val report = DiagnosticsFormatter.build(
            appVersion = "1.9.0",
            versionCode = 93,
            androidSdk = 34,
            deviceModel = "TestPhone",
            signal = signal,
            supportedBands = RouterBandCapabilities(lte4gBands = listOf(3, 5), nr5gSaBands = listOf(40, 41)),
            storageStats = StorageStats(sizeBytes = 2 * 1024 * 1024L, sampleCount = 1234L)
        )

        assertTrue(report.contains("Router: MC7500 (G5 Plus) | HW: MC7500HW_1.0.0"))
        assertTrue(report.contains("Firmware: BD_XLIDESMC7500V1.0.0B08"))
        assertTrue(report.contains("App: v1.9.0 (build 93)"))
        assertTrue(report.contains("Cell: auto"))
        assertTrue(report.contains("Cell: locked"))
        assertTrue(report.contains("Supported 4G bands: 3,5"))
        assertTrue(report.contains("Supported 5G bands: 40,41"))
        assertTrue(report.contains("1,234 samples"))

        listOf("203.0.113.42", "2001:db8::1", "+6281234567890", "56790915", "999888777", "472110").forEach { secret ->
            assertFalse("Sensitive value leaked: $secret", report.contains(secret))
        }
    }
}
