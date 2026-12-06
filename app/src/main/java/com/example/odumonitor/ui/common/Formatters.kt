package com.example.odumonitor.ui.common

import java.text.NumberFormat
import java.util.Locale

enum class ChartMetric(val label: String, val unit: String) {
    RSRQ("RSRQ", "dB"),
    RSRP("RSRP", "dBm"),
    SINR("SINR", "dB")
}

enum class DashboardNavTab(val label: String) {
    MONITOR("Monitor"),
    RADIO("Radio"),
    SETTINGS("Settings")
}

data class TimedMetricPoint(
    val timestampMs: Long,
    val value: Float
)

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, 4)
    return String.format(Locale.US, "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0) return "0 Mbps"
    val bitsPerSec = bytesPerSec * 8.0
    return when {
        bitsPerSec >= 1_000_000_000.0 -> String.format(Locale.US, "%.2f Gbps", bitsPerSec / 1_000_000_000.0)
        bitsPerSec >= 1_000_000.0 -> String.format(Locale.US, "%.1f Mbps", bitsPerSec / 1_000_000.0)
        bitsPerSec >= 1_000.0 -> String.format(Locale.US, "%.1f Kbps", bitsPerSec / 1_000.0)
        else -> String.format(Locale.US, "%.0f bps", bitsPerSec)
    }
}

/** Grouped integer for packet counters: 37087839 reads as 37,087,839. */
fun formatCount(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

/**
 * Packet loss is usually a tiny fraction, so the precision scales with the
 * result instead of rounding every healthy link to a suspicious 0.00%.
 */
fun formatLoss(lossFraction: Double?): String {
    if (lossFraction == null) return "--"
    val percent = lossFraction * 100.0
    return when {
        percent <= 0.0 -> "0%"
        percent >= 0.01 -> String.format(Locale.US, "%.2f%%", percent)
        percent >= 0.0001 -> String.format(Locale.US, "%.4f%%", percent)
        else -> "<0.0001%"
    }
}
