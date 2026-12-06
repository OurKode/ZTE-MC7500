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

    /** 0 clean, 1 errors only, 2 drops present. */
    val severity: Int
        get() = when {
            dropTotal > 0L -> 2
            errorTotal > 0L -> 1
            else -> 0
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
