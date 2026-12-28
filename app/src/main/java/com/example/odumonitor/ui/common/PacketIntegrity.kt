package com.example.odumonitor.ui.common

import com.example.odumonitor.data.model.OduSignalState

/**
 * The router reports received and transmitted packet errors and drops since
 * midnight, plus the packet counters those losses came out of. Keeping the four
 * counters separate matters: an RX drop is traffic that never arrived, a TX
 * error is a frame the radio could not get out cleanly.
 */
data class PacketIntegrity(
    val rxErrors: Long = 0L,
    val txErrors: Long = 0L,
    val rxDrops: Long = 0L,
    val txDrops: Long = 0L,
    val rxPackets: Long = 0L,
    val txPackets: Long = 0L
) {
    val errorTotal: Long get() = rxErrors + txErrors
    val dropTotal: Long get() = rxDrops + txDrops
    val badTotal: Long get() = errorTotal + dropTotal
    val packetTotal: Long get() = rxPackets + txPackets
    val hasTrouble: Boolean get() = badTotal > 0L

    /** False when the router stayed silent on packet counters (guest mode). */
    val hasCounters: Boolean get() = packetTotal > 0L

    /** Null when the router did not expose packet counters. */
    val lossFraction: Double?
        get() = if (packetTotal > 0L) badTotal.toDouble() / packetTotal.toDouble() else null

    /**
     * Loss-rate severity calibrated for real cellular links so a handful of
     * drops across tens of millions of packets never triggers an outage alarm:
     * - 0: clean or negligible (< 0.1% loss)
     * - 1: elevated warning (0.1% <= loss < 1.0%)
     * - 2: critical (>= 1.0% loss)
     */
    val severity: Int
        get() {
            val rate = lossFraction ?: return 0
            return when {
                rate >= CRITICAL_LOSS_THRESHOLD -> 2
                rate >= WARNING_LOSS_THRESHOLD -> 1
                else -> 0
            }
        }

    /** True when loss rate warrants banner/tinted-card attention (>= 0.1%). */
    val hasSignificantTrouble: Boolean get() = hasCounters && severity > 0

    companion object {
        const val WARNING_LOSS_THRESHOLD = 0.001 // 0.1%
        const val CRITICAL_LOSS_THRESHOLD = 0.01 // 1.0%
    }
}

fun OduSignalState.packetIntegrity(): PacketIntegrity = PacketIntegrity(
    rxErrors = dayRxErrorPackets,
    txErrors = dayTxErrorPackets,
    rxDrops = dayRxDropPackets,
    txDrops = dayTxDropPackets,
    rxPackets = dayRxPackets,
    txPackets = dayTxPackets
)
