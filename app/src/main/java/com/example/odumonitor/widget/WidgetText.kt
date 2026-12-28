package com.example.odumonitor.widget

import android.content.Context
import com.example.odumonitor.R
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.ui.common.formatBytes
import com.example.odumonitor.ui.common.formatCount
import com.example.odumonitor.ui.common.formatLoss
import com.example.odumonitor.ui.common.formatSpeed
import com.example.odumonitor.ui.common.packetIntegrity

/**
 * All widget copy, resolved before composition.
 *
 * Glance 1.0.0 composes a widget without Compose UI's `LocalContext`, so calling
 * `stringResource()` inside a widget composable throws and the launcher falls back to
 * its error layout. Every string is looked up here instead, where a real Context
 * exists, and the composables only place what they are handed.
 */
data class WidgetText(
    val status: String,
    val offlineHeadline: String,
    val offlineDetail: String,
    val fiveG: WidgetSectionText?,
    val fourG: WidgetSectionText?,
    val packets: WidgetPacketText? = null,
    val traffic: WidgetTrafficText? = null
)

data class WidgetSectionText(
    /** "5G NR", used where the band sits on its own line. */
    val title: String,
    /** "5G n78" when band is shown, or "5G NR" when hidden/unknown. */
    val bandedTitle: String,
    /** "n78", or null when the band is unknown or hidden. */
    val band: String?,
    val value: String,
    val rsrpNumber: String,
    val rsrpUnit: String,
    val rsrpLevel: Int?,
    val snr: String?,
    val rsrq: String?,
    val pci: String?,
    val compactMeta: String?
)

data class WidgetPacketText(
    val title: String,
    val badge: String,
    /** 0 clean, 1 errors, 2 drops, null in guest mode. */
    val severity: Int?,
    val lossValue: String,
    val dropLine: String,
    val errorLine: String,
    val splitLine: String?
)

data class WidgetTrafficText(
    val title: String,
    val quotaBadge: String,
    val isLoggedIn: Boolean,
    val dlSpeed: String,
    val ulSpeed: String,
    val gatewayLine: String,
    val thermalLine: String?
)

internal fun widgetText(
    context: Context,
    signal: OduSignalState,
    config: WidgetConfig,
    detailed: Boolean
): WidgetText {
    val offline = !signal.isConnected
    return WidgetText(
        status = if (offline) {
            context.getString(R.string.widget_odu_offline)
        } else {
            if (detailed && signal.provider.isNotBlank() && signal.provider != "-") {
                "${signal.connectionType} · ${signal.provider}"
            } else {
                signal.connectionType
            }
        },
        offlineHeadline = context.getString(
            if (detailed) R.string.widget_link_lost else R.string.widget_odu_unreachable
        ),
        offlineDetail = if (detailed) {
            signal.errorMessage ?: context.getString(R.string.widget_link_lost_detail)
        } else {
            context.getString(R.string.widget_check_link)
        },
        fiveG = if (!config.show5g) {
            null
        } else {
            section(
                context = context,
                config = config,
                titleRes = R.string.widget_5g,
                bandRes = R.string.widget_5g_band,
                band = signal.nrBand,
                rsrp = signal.nrRsrp,
                sinr = signal.nrSinr,
                rsrq = signal.nrRsrq,
                pci = signal.nrPci
            )
        },
        fourG = if (!config.show4g) {
            null
        } else {
            section(
                context = context,
                config = config,
                titleRes = R.string.widget_4g,
                bandRes = R.string.widget_4g_band,
                band = signal.lteBand,
                rsrp = signal.lteRsrp,
                sinr = signal.lteSinr,
                rsrq = signal.lteRsrq,
                pci = signal.ltePci
            )
        },
        packets = if (detailed && config.showPacketIntegrity) {
            buildPacketText(context, signal)
        } else {
            null
        },
        traffic = if (detailed && config.showTrafficGateway) {
            buildTrafficText(context, signal)
        } else {
            null
        }
    )
}

private fun section(
    context: Context,
    config: WidgetConfig,
    titleRes: Int,
    bandRes: Int,
    band: String,
    rsrp: Int,
    sinr: Float,
    rsrq: Int,
    pci: Int
): WidgetSectionText {
    val hasSignal = rsrp != 0
    val standby = context.getString(R.string.widget_standby)
    val label = bandLabel(band)
    val showBand = config.showBandInfo && label != null
    val snr = when {
        !config.showSinrRsrq -> null
        hasSignal -> context.getString(R.string.widget_snr, sinr.toString())
        else -> standby
    }
    val rsrqText = when {
        !config.showSinrRsrq -> null
        hasSignal -> context.getString(R.string.widget_rsrq, rsrq.toString())
        else -> standby
    }
    val pciText = when {
        !config.showPciTower -> null
        else -> context.getString(R.string.widget_pci, if (pci > 0) pci.toString() else "-")
    }
    val compactMeta = if (hasSignal) {
        listOfNotNull(snr, rsrqText, pciText).joinToString(" · ").takeIf { it.isNotEmpty() }
    } else {
        listOfNotNull(if (config.showSinrRsrq) standby else null, pciText)
            .joinToString(" · ")
            .takeIf { it.isNotEmpty() }
    }

    return WidgetSectionText(
        title = context.getString(titleRes),
        bandedTitle = if (showBand) context.getString(bandRes, label) else context.getString(titleRes),
        band = if (showBand) label else null,
        value = if (hasSignal) "$rsrp dBm" else "-- dBm",
        rsrpNumber = if (hasSignal) rsrp.toString() else "--",
        rsrpUnit = "dBm",
        rsrpLevel = if (hasSignal) rsrpLevel(rsrp) else null,
        snr = snr,
        rsrq = rsrqText,
        pci = pciText,
        compactMeta = compactMeta
    )
}

private fun buildPacketText(context: Context, signal: OduSignalState): WidgetPacketText {
    val integrity = signal.packetIntegrity()
    val guestLabel = context.getString(R.string.widget_guest)
    val loginRequired = context.getString(R.string.widget_login_required)
    val title = context.getString(R.string.widget_packets_title)

    if (!integrity.hasCounters) {
        return WidgetPacketText(
            title = title,
            badge = guestLabel,
            severity = null,
            lossValue = "--",
            dropLine = loginRequired,
            errorLine = "",
            splitLine = null
        )
    }

    val severity = integrity.severity
    val badge = when {
        !integrity.hasTrouble -> context.getString(R.string.widget_packets_clean)
        severity >= 2 -> context.getString(R.string.widget_packets_drops)
        severity == 1 -> context.getString(R.string.widget_packets_errors)
        else -> context.getString(R.string.widget_packets_clean)
    }

    return WidgetPacketText(
        title = title,
        badge = badge,
        severity = severity,
        lossValue = formatLoss(integrity.lossFraction),
        dropLine = context.getString(R.string.widget_drop_summary, formatCount(integrity.dropTotal)),
        errorLine = context.getString(R.string.widget_error_summary, formatCount(integrity.errorTotal)),
        splitLine = context.getString(
            R.string.widget_rx_tx_split,
            formatCount(integrity.rxDrops + integrity.rxErrors),
            formatCount(integrity.txDrops + integrity.txErrors)
        )
    )
}

private fun buildTrafficText(context: Context, signal: OduSignalState): WidgetTrafficText {
    val title = context.getString(R.string.widget_traffic_title)
    val guestLabel = context.getString(R.string.widget_guest)
    val loginRequired = context.getString(R.string.widget_login_required)

    if (!signal.isRouterLoggedIn) {
        return WidgetTrafficText(
            title = title,
            quotaBadge = guestLabel,
            isLoggedIn = false,
            dlSpeed = "--",
            ulSpeed = "--",
            gatewayLine = loginRequired,
            thermalLine = signal.cpuTemp?.takeIf { it.isNotBlank() && it != "-" }?.let { "${it}°C" }
        )
    }

    val totalDayBytes = signal.dayRxBytes + signal.dayTxBytes
    val wanIp = signal.wanIp?.takeIf { it.isNotBlank() && it != "-" } ?: "--"
    val temp = signal.cpuTemp?.takeIf { it.isNotBlank() && it != "-" }?.let { "${it}°C" }

    return WidgetTrafficText(
        title = title,
        quotaBadge = formatBytes(totalDayBytes),
        isLoggedIn = true,
        dlSpeed = if (signal.trafficAvailable) formatSpeed(signal.downloadSpeedBps) else "--",
        ulSpeed = if (signal.trafficAvailable) formatSpeed(signal.uploadSpeedBps) else "--",
        gatewayLine = context.getString(R.string.widget_wan_prefix, wanIp),
        thermalLine = temp
    )
}

/**
 * A band as the widget shows it: the short identifier only.
 *
 * The router reports the 4G band as "LTE BAND 3", which duplicates the "4G LTE" plate
 * label and ran the two strings together. 5G arrives as "n41" and is already short.
 */
private fun bandLabel(band: String): String? {
    val text = band.trim()
    if (text.isEmpty() || text == "-") return null

    val digits = text.takeLastWhile { it.isDigit() }
    if (digits.isEmpty()) return text

    val lower = text.lowercase()
    return when {
        lower.contains("band") || lower.contains("b$digits") -> "B$digits"
        else -> text
    }
}
