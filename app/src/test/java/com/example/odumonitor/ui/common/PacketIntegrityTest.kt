package com.example.odumonitor.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketIntegrityTest {

    @Test
    fun cleanDay_hasNoTroubleAndNoLoss() {
        val packets = PacketIntegrity(
            rxPackets = 37_087_839L,
            txPackets = 13_157_478L
        )
        assertEquals(0L, packets.badTotal)
        assertEquals(0, packets.severity)
        assertTrue(!packets.hasTrouble)
        assertTrue(packets.hasCounters)
        assertEquals(0.0, packets.lossFraction!!, 0.0)
    }

    @Test
    fun negligibleLoss_staysCalmWhileKeepingExactCountsAndRate() {
        val packets = PacketIntegrity(
            rxErrors = 34L,
            rxDrops = 26L,
            txDrops = 26L,
            rxPackets = 37_087_839L,
            txPackets = 13_157_478L
        )
        assertEquals(34L, packets.errorTotal)
        assertEquals(52L, packets.dropTotal)
        assertEquals(86L, packets.badTotal)
        assertEquals(0, packets.severity)
        assertTrue(packets.hasTrouble)
        assertTrue(!packets.hasSignificantTrouble)
        assertEquals(86.0 / 50_245_317.0, packets.lossFraction!!, 1e-12)
    }

    @Test
    fun elevatedAndCriticalLoss_scaleSeverityByRatio() {
        val warning = PacketIntegrity(
            rxErrors = 150L,
            rxPackets = 100_000L // 0.15%
        )
        assertEquals(1, warning.severity)
        assertTrue(warning.hasSignificantTrouble)

        val critical = PacketIntegrity(
            rxDrops = 1_500L,
            rxPackets = 100_000L // 1.5%
        )
        assertEquals(2, critical.severity)
        assertTrue(critical.hasSignificantTrouble)
    }

    @Test
    fun missingPacketCounters_leaveRateUnknownButKeepCounts() {
        val packets = PacketIntegrity(rxErrors = 3L, txDrops = 1L)
        assertEquals(3L, packets.errorTotal)
        assertEquals(1L, packets.dropTotal)
        assertTrue(!packets.hasCounters)
        assertNull(packets.lossFraction)
    }
}
