package com.example.odumonitor.ui.common

import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.remote.RouterBandCapabilities
import com.example.odumonitor.util.FrequencyConverter

/**
 * Builds a privacy-safe diagnostic summary suitable for pasting into a GitHub
 * issue. Deliberately excludes router host, credentials, session tokens, WAN
 * IP addresses, SIM phone number, ICCID, serial numbers, and tower IDs.
 */
object DiagnosticsFormatter {

    fun build(
        appVersion: String,
        versionCode: Int,
        androidSdk: Int,
        deviceModel: String,
        signal: OduSignalState,
        supportedBands: RouterBandCapabilities,
        storageStats: StorageStats
    ): String {
        val fw = signal.softwareVersion?.takeIf { it.isNotBlank() } ?: "Not reported"
        val model = signal.modelName?.takeIf { it.isNotBlank() } ?: "Not reported"
        val hw = signal.hardwareVersion?.takeIf { it.isNotBlank() } ?: "Not reported"
        val lteLock = FrequencyConverter.format4gBandLockCompact(
            signal.lteBandLock,
            supportedBands.lte4gBands.ifEmpty { FrequencyConverter.SUPPORTED_4G_BANDS }
        ) ?: "Not reported"
        val nrLock = FrequencyConverter.format5gBandLockCompact(
            signal.nrBandLock,
            supportedBands.effective5gBands.map { it.toString() }.ifEmpty { FrequencyConverter.FULL_5G_BANDS }
        ) ?: "Not reported"
        val lteCellState = if (isCellLockFlagActive(signal.lockLteCell)) "locked" else "auto"
        val nrCellState = if (isCellLockFlagActive(signal.lockNrCell)) "locked" else "auto"
        val supported4g = supportedBands.lte4gBands.ifEmpty { emptyList() }.joinToString(",")
        val supported5g = supportedBands.effective5gBands.ifEmpty { emptyList() }.joinToString(",")

        return buildString {
            appendLine("ZTE MC7500 ODU Monitor Diagnostics")
            appendLine("App: v$appVersion (build $versionCode)")
            appendLine("Android API: $androidSdk ($deviceModel)")
            appendLine("Router: $model | HW: $hw")
            appendLine("Firmware: $fw")
            appendLine("Connected: ${signal.isConnected} | Auth: ${if (signal.isRouterLoggedIn) "admin" else "guest"}")
            appendLine("Network: ${signal.connectionType} | Mode: ${signal.netSelect ?: "unknown"} | Bars: ${signal.signalBar}/5")
            appendLine("4G: ${signal.lteBand} | Lock: $lteLock | Cell: $lteCellState | RSRP ${signal.lteRsrp} | SINR ${signal.lteSinr} | RSRQ ${signal.lteRsrq}")
            appendLine("5G: ${signal.nrBand} | Lock: $nrLock | Cell: $nrCellState | RSRP ${signal.nrRsrp} | SINR ${signal.nrSinr} | RSRQ ${signal.nrRsrq}")
            appendLine("CA active: ${signal.isCaActive}")
            appendLine("Supported 4G bands: ${supported4g.ifEmpty { "fallback" }}")
            appendLine("Supported 5G bands: ${supported5g.ifEmpty { "fallback" }}")
            val memLine = if (signal.memTotalKb != null && signal.memAvailableKb != null) {
                "${formatBytes(signal.memAvailableKb * 1024L)} free / ${formatBytes(signal.memTotalKb * 1024L)}"
            } else "-"
            val flashLine = if (signal.flashSizeKb != null && signal.flashUsedKb != null) {
                val pct = signal.flashUsePercent?.let { " ($it)" } ?: ""
                "${formatBytes(signal.flashUsedKb * 1024L)} / ${formatBytes(signal.flashSizeKb * 1024L)}$pct"
            } else "-"
            appendLine("Antenna mode: ${signal.antennaMode ?: "-"} | Watchdog: ${if (signal.watchdogEnabled) "on" else "off"}")
            appendLine("CPU temp: ${signal.cpuTemp ?: "-"} C | Uptime: ${signal.deviceUptimeSeconds?.let { FrequencyConverter.formatUptime(it) } ?: "-"}")
            appendLine("RAM: $memLine | Overlay: $flashLine")
            append("SQLite: ${formatBytes(storageStats.sizeBytes)} (${formatCount(storageStats.sampleCount)} samples)")
        }
    }

    private fun isCellLockFlagActive(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        return trimmed.split(",")
            .map { it.trim() }
            .any { it.isNotEmpty() && it != "0" }
    }
}
