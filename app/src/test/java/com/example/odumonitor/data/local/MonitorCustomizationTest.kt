package com.example.odumonitor.data.local

import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.dashboard.GatewayMetricId
import com.example.odumonitor.ui.dashboard.MonitorCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitorCustomizationTest {

    @Test
    fun enums_fromNameFallbackSafely() {
        assertEquals(MonitorPreset.DAILY, MonitorPreset.fromName(null))
        assertEquals(MonitorPreset.DAILY, MonitorPreset.fromName("REMOVED_PRESET"))
        assertEquals(MonitorPreset.ANTENNA_ALIGN, MonitorPreset.fromName("ANTENNA_ALIGN"))

        assertEquals(SignalChartStyle.LINE, SignalChartStyle.fromName(null))
        assertEquals(SignalChartStyle.LINE, SignalChartStyle.fromName("SPARKLINE"))
        assertEquals(SignalChartStyle.GAUGE, SignalChartStyle.fromName("GAUGE"))

        assertEquals(TrafficChartStyle.LINE, TrafficChartStyle.fromName(null))
        assertEquals(TrafficChartStyle.LINE, TrafficChartStyle.fromName("UNKNOWN"))
        assertEquals(TrafficChartStyle.NUMERIC_ONLY, TrafficChartStyle.fromName("NUMERIC_ONLY"))
    }

    @Test
    fun legacyMigration_respectsHiddenChartsAndPrefersSavedStyle() {
        assertEquals(
            SignalChartStyle.NUMERIC_ONLY,
            resolveMigratedSignalChartStyle(savedStyleRaw = null, legacyShowChart = false)
        )
        assertEquals(
            SignalChartStyle.LINE,
            resolveMigratedSignalChartStyle(savedStyleRaw = null, legacyShowChart = true)
        )
        assertEquals(
            SignalChartStyle.GAUGE,
            resolveMigratedSignalChartStyle(savedStyleRaw = "GAUGE", legacyShowChart = false)
        )

        assertEquals(
            TrafficChartStyle.NUMERIC_ONLY,
            resolveMigratedTrafficChartStyle(savedStyleRaw = null, legacyShowChart = false)
        )
        assertEquals(
            TrafficChartStyle.BAR,
            resolveMigratedTrafficChartStyle(savedStyleRaw = "BAR", legacyShowChart = false)
        )
    }

    @Test
    fun builtInPresets_keepAllCardsNormalizedAndGuestVisible() {
        val guestVisible = setOf(MonitorCard.NR, MonitorCard.LTE)
        for (preset in MonitorPresets.builtInOrder) {
            val snapshot = MonitorPresets.snapshotFor(preset)
            assertNotNull("Missing snapshot for $preset", snapshot)
            snapshot!!
            assertEquals(MonitorCard.defaultOrder.toSet(), snapshot.cardOrder.toSet())
            assertEquals(MonitorCard.defaultOrder.size, snapshot.cardOrder.size)
            assertTrue(
                "Preset $preset must keep at least one Guest-visible radio card",
                guestVisible.any { it !in snapshot.hiddenCards }
            )
        }
    }

    @Test
    fun upgradeDetection_promotesCustomizedLayoutToCustomWithSnapshot() {
        val (dailyPreset, dailySnapshot) = detectUpgradedPreset(MonitorPresets.DAILY)
        assertEquals(MonitorPreset.DAILY, dailyPreset)
        assertNull(dailySnapshot)

        val customized = MonitorPresets.DAILY.copy(
            hiddenCards = setOf(MonitorCard.GATEWAY),
            nrChartStyle = SignalChartStyle.NUMERIC_ONLY
        )
        val (upgradedPreset, upgradedSnapshot) = detectUpgradedPreset(customized)
        assertEquals(MonitorPreset.CUSTOM, upgradedPreset)
        assertEquals(customized.normalized(), upgradedSnapshot)
    }

    @Test
    fun presetTransitions_preserveAndRestoreCustomSnapshotIncludingCollapsedCards() {
        val customLayout = MonitorPresets.DAILY.copy(
            cardOrder = listOf(
                MonitorCard.NR, MonitorCard.TRAFFIC, MonitorCard.LTE,
                MonitorCard.PACKETS, MonitorCard.CA, MonitorCard.GATEWAY
            ),
            hiddenCards = setOf(MonitorCard.CA),
            collapsedCards = setOf(MonitorCard.GATEWAY),
            hiddenGatewayMetrics = setOf(GatewayMetricId.OVERLAY),
            nrChartStyle = SignalChartStyle.BAR,
            lteChartStyle = SignalChartStyle.NUMERIC_ONLY,
            trafficChartStyle = TrafficChartStyle.GAUGE
        )

        val edited = commitStructuralMonitorEdit(customLayout)
        assertEquals(MonitorPreset.CUSTOM, edited.activePreset)
        assertEquals(customLayout.normalized(), edited.customSnapshot)

        val toAntenna = applyMonitorPreset(
            currentPreset = edited.activePreset,
            currentLayout = edited.layout,
            currentCustomSnapshot = edited.customSnapshot,
            targetPreset = MonitorPreset.ANTENNA_ALIGN
        )
        assertEquals(MonitorPreset.ANTENNA_ALIGN, toAntenna.activePreset)
        assertEquals(MonitorPresets.ANTENNA_ALIGN, toAntenna.layout)
        assertEquals(customLayout.normalized(), toAntenna.customSnapshot)

        val toCompact = applyMonitorPreset(
            currentPreset = toAntenna.activePreset,
            currentLayout = toAntenna.layout,
            currentCustomSnapshot = toAntenna.customSnapshot,
            targetPreset = MonitorPreset.COMPACT
        )
        assertEquals(MonitorPreset.COMPACT, toCompact.activePreset)
        assertEquals(customLayout.normalized(), toCompact.customSnapshot)

        val restored = applyMonitorPreset(
            currentPreset = toCompact.activePreset,
            currentLayout = toCompact.layout,
            currentCustomSnapshot = toCompact.customSnapshot,
            targetPreset = MonitorPreset.CUSTOM
        )
        assertEquals(MonitorPreset.CUSTOM, restored.activePreset)
        assertEquals(customLayout.normalized(), restored.layout)
    }

    @Test
    fun snapshotCodec_roundTripsAndRecoversFromCorruptionAndUnknownIds() {
        val original = MonitorLayoutSnapshot(
            cardOrder = listOf("unknown_card", MonitorCard.LTE, MonitorCard.LTE, MonitorCard.NR),
            hiddenCards = setOf("ghost", MonitorCard.CA),
            collapsedCards = setOf("ghost", MonitorCard.GATEWAY),
            hiddenGatewayMetrics = setOf("ghost", GatewayMetricId.RAM),
            nrChartStyle = SignalChartStyle.GAUGE,
            lteChartStyle = SignalChartStyle.BAR,
            trafficChartStyle = TrafficChartStyle.NUMERIC_ONLY
        )

        val decoded = MonitorLayoutSnapshot.decode(MonitorLayoutSnapshot.encode(original))
        assertNotNull(decoded)
        decoded!!
        assertEquals(MonitorCard.defaultOrder.size, decoded.cardOrder.size)
        assertEquals(MonitorCard.LTE, decoded.cardOrder[0])
        assertEquals(MonitorCard.NR, decoded.cardOrder[1])
        assertEquals(setOf(MonitorCard.CA), decoded.hiddenCards)
        assertEquals(setOf(MonitorCard.GATEWAY), decoded.collapsedCards)
        assertEquals(setOf(GatewayMetricId.RAM), decoded.hiddenGatewayMetrics)
        assertEquals(SignalChartStyle.GAUGE, decoded.nrChartStyle)
        assertEquals(SignalChartStyle.BAR, decoded.lteChartStyle)
        assertEquals(TrafficChartStyle.NUMERIC_ONLY, decoded.trafficChartStyle)

        assertNull(MonitorLayoutSnapshot.decode("{not-json"))
        assertNull(MonitorLayoutSnapshot.decode(""))
    }

    @Test
    fun needsTimeSeriesHistory_respectsGuestModeCollapsedAndStyle() {
        assertFalse(
            needsTimeSeriesHistory(
                hiddenCards = emptySet(),
                collapsedCards = emptySet(),
                isGuestMode = true,
                nrChartStyle = SignalChartStyle.GAUGE,
                lteChartStyle = SignalChartStyle.NUMERIC_ONLY,
                trafficChartStyle = TrafficChartStyle.LINE
            )
        )
        assertTrue(
            needsTimeSeriesHistory(
                hiddenCards = emptySet(),
                collapsedCards = emptySet(),
                isGuestMode = false,
                nrChartStyle = SignalChartStyle.GAUGE,
                lteChartStyle = SignalChartStyle.NUMERIC_ONLY,
                trafficChartStyle = TrafficChartStyle.LINE
            )
        )
        assertFalse(
            needsTimeSeriesHistory(
                hiddenCards = emptySet(),
                collapsedCards = setOf(MonitorCard.NR, MonitorCard.LTE),
                isGuestMode = false,
                nrChartStyle = SignalChartStyle.LINE,
                lteChartStyle = SignalChartStyle.BAR,
                trafficChartStyle = TrafficChartStyle.GAUGE
            )
        )
    }

    @Test
    fun isValidSignalSample_preservesZeroSinrButDropsZeroRsrp() {
        assertFalse(isValidSignalSample(ChartMetric.RSRP, 0f))
        assertTrue(isValidSignalSample(ChartMetric.RSRP, -95f))
        assertTrue(isValidSignalSample(ChartMetric.SINR, 0f))
        assertTrue(isValidSignalSample(ChartMetric.RSRQ, 0f))
        assertFalse(isValidSignalSample(ChartMetric.SINR, Float.NaN))
    }

    @Test
    fun computeSignalBarRange_avoidsExplodingTightVarianceAndHandlesFlatSeries() {
        val tight = computeSignalBarRange(listOf(-86f, -85f), minSpan = 10f)
        assertEquals(10f, tight.endInclusive - tight.start, 0.01f)
        assertTrue(tight.start < -86f && tight.endInclusive > -85f)

        val flat = computeSignalBarRange(listOf(12f), minSpan = 8f)
        assertEquals(8f, flat.start, 0.01f)
        assertEquals(16f, flat.endInclusive, 0.01f)
        assertEquals(8f, flat.endInclusive - flat.start, 0.01f)
    }

    @Test
    fun signalGaugeSpec_matchesColorThresholds() {
        val rsrp = signalGaugeSpec(ChartMetric.RSRP)
        assertEquals(1f / 3f, rsrp.fairStartFraction, 0.001f)
        assertEquals(2f / 3f, rsrp.excellentStartFraction, 0.001f)
        assertEquals(0f, rsrp.normalize(-150f), 0.001f)
        assertEquals(1f, rsrp.normalize(-40f), 0.001f)

        val sinr = signalGaugeSpec(ChartMetric.SINR)
        assertEquals(0.5f, sinr.fairStartFraction, 0.001f)
        assertEquals(0.75f, sinr.excellentStartFraction, 0.001f)

        val rsrq = signalGaugeSpec(ChartMetric.RSRQ)
        assertEquals(5f / 17f, rsrq.fairStartFraction, 0.001f)
        assertEquals(10f / 17f, rsrq.excellentStartFraction, 0.001f)
    }

    @Test
    fun trafficGaugeScale_usesBytesPerSecConvertedToSiMbps() {
        // 10 Mbps SI = 10_000_000 bps = 1_250_000 bytes/sec
        assertEquals(1_250_000L, TrafficGaugeScale.mbpsToBytesPerSec(10))
        assertEquals(10, TrafficGaugeScale.ceilingMbpsFor(liveBytesPerSec = 1_250_000L))
        assertEquals(25, TrafficGaugeScale.ceilingMbpsFor(liveBytesPerSec = 1_250_001L))
        assertEquals(100, TrafficGaugeScale.ceilingMbpsFor(liveBytesPerSec = 500_000L, windowPeakBytesPerSec = 10_000_000L))
        assertEquals(1000, TrafficGaugeScale.ceilingMbpsFor(liveBytesPerSec = 250_000_000L))
        assertEquals(0.5f, TrafficGaugeScale.normalize(625_000L, ceilingMbps = 10), 0.001f)
        assertEquals(1f, TrafficGaugeScale.normalize(200_000_000L, ceilingMbps = 100), 0.001f)
    }
}
