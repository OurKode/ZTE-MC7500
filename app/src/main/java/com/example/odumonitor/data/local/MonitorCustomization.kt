package com.example.odumonitor.data.local

import androidx.compose.runtime.Immutable
import com.example.odumonitor.ui.common.ChartMetric
import com.example.odumonitor.ui.dashboard.GatewayMetricId
import com.example.odumonitor.ui.dashboard.MonitorCard
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.max
import kotlin.math.min

enum class MonitorPreset {
    COMPACT,
    DAILY,
    ANTENNA_ALIGN,
    DIAGNOSTIC,
    CUSTOM;

    val isBuiltIn: Boolean get() = this != CUSTOM

    companion object {
        fun fromName(name: String?): MonitorPreset =
            entries.firstOrNull { it.name == name } ?: DAILY
    }
}

enum class SignalChartStyle {
    LINE,
    BAR,
    GAUGE,
    NUMERIC_ONLY;

    val usesTimeSeries: Boolean get() = this == LINE || this == BAR

    companion object {
        fun fromName(name: String?): SignalChartStyle =
            entries.firstOrNull { it.name == name } ?: LINE
    }
}

enum class TrafficChartStyle {
    LINE,
    BAR,
    GAUGE,
    NUMERIC_ONLY;

    val usesTimeSeries: Boolean get() = this == LINE || this == BAR

    companion object {
        fun fromName(name: String?): TrafficChartStyle =
            entries.firstOrNull { it.name == name } ?: LINE
    }
}

@Immutable
data class MonitorLayoutSnapshot(
    val cardOrder: List<String> = MonitorCard.defaultOrder,
    val hiddenCards: Set<String> = emptySet(),
    val collapsedCards: Set<String> = emptySet(),
    val hiddenGatewayMetrics: Set<String> = emptySet(),
    val nrChartStyle: SignalChartStyle = SignalChartStyle.LINE,
    val lteChartStyle: SignalChartStyle = SignalChartStyle.LINE,
    val trafficChartStyle: TrafficChartStyle = TrafficChartStyle.LINE
) {
    fun normalized(): MonitorLayoutSnapshot {
        val validCardIds = MonitorCard.defaultOrder.toSet()
        return copy(
            cardOrder = normalizeMonitorCardOrder(cardOrder),
            hiddenCards = hiddenCards.filterTo(LinkedHashSet()) { it in validCardIds },
            collapsedCards = collapsedCards.filterTo(LinkedHashSet()) { it in MonitorCard.all },
            hiddenGatewayMetrics = hiddenGatewayMetrics.filterTo(LinkedHashSet()) { it in GatewayMetricId.all }
        )
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun encode(snapshot: MonitorLayoutSnapshot): String =
            json.encodeToString(snapshot.normalized().toPayload())

        fun decode(raw: String?): MonitorLayoutSnapshot? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                json.decodeFromString<SnapshotPayload>(raw).toDomain().normalized()
            }.getOrNull()
        }
    }
}

@Serializable
private data class SnapshotPayload(
    val cardOrder: List<String> = emptyList(),
    val hiddenCards: Set<String> = emptySet(),
    val collapsedCards: Set<String> = emptySet(),
    val hiddenGatewayMetrics: Set<String> = emptySet(),
    val nrChartStyle: String = SignalChartStyle.LINE.name,
    val lteChartStyle: String = SignalChartStyle.LINE.name,
    val trafficChartStyle: String = TrafficChartStyle.LINE.name
) {
    fun toDomain(): MonitorLayoutSnapshot = MonitorLayoutSnapshot(
        cardOrder = cardOrder,
        hiddenCards = hiddenCards,
        collapsedCards = collapsedCards,
        hiddenGatewayMetrics = hiddenGatewayMetrics,
        nrChartStyle = SignalChartStyle.fromName(nrChartStyle),
        lteChartStyle = SignalChartStyle.fromName(lteChartStyle),
        trafficChartStyle = TrafficChartStyle.fromName(trafficChartStyle)
    )
}

private fun MonitorLayoutSnapshot.toPayload(): SnapshotPayload = SnapshotPayload(
    cardOrder = cardOrder,
    hiddenCards = hiddenCards,
    collapsedCards = collapsedCards,
    hiddenGatewayMetrics = hiddenGatewayMetrics,
    nrChartStyle = nrChartStyle.name,
    lteChartStyle = lteChartStyle.name,
    trafficChartStyle = trafficChartStyle.name
)

/**
 * Built-in presets never hide NR or LTE, ensuring Guest Mode (which hides
 * TRAFFIC, PACKETS, and GATEWAY) never ends up with an empty Monitor screen.
 */
object MonitorPresets {
    val DAILY = MonitorLayoutSnapshot(
        cardOrder = normalizeMonitorCardOrder(MonitorCard.defaultOrder),
        hiddenCards = emptySet(),
        collapsedCards = emptySet(),
        hiddenGatewayMetrics = emptySet(),
        nrChartStyle = SignalChartStyle.LINE,
        lteChartStyle = SignalChartStyle.LINE,
        trafficChartStyle = TrafficChartStyle.LINE
    )

    val COMPACT = MonitorLayoutSnapshot(
        cardOrder = normalizeMonitorCardOrder(
            listOf(
                MonitorCard.TRAFFIC,
                MonitorCard.NR,
                MonitorCard.LTE,
                MonitorCard.CA,
                MonitorCard.PACKETS,
                MonitorCard.GATEWAY
            )
        ),
        hiddenCards = setOf(MonitorCard.PACKETS, MonitorCard.CA, MonitorCard.GATEWAY),
        collapsedCards = emptySet(),
        hiddenGatewayMetrics = emptySet(),
        nrChartStyle = SignalChartStyle.NUMERIC_ONLY,
        lteChartStyle = SignalChartStyle.NUMERIC_ONLY,
        trafficChartStyle = TrafficChartStyle.GAUGE
    )

    val ANTENNA_ALIGN = MonitorLayoutSnapshot(
        cardOrder = normalizeMonitorCardOrder(
            listOf(
                MonitorCard.NR,
                MonitorCard.LTE,
                MonitorCard.CA,
                MonitorCard.TRAFFIC,
                MonitorCard.PACKETS,
                MonitorCard.GATEWAY
            )
        ),
        hiddenCards = setOf(MonitorCard.TRAFFIC, MonitorCard.PACKETS, MonitorCard.GATEWAY),
        collapsedCards = emptySet(),
        hiddenGatewayMetrics = emptySet(),
        nrChartStyle = SignalChartStyle.GAUGE,
        lteChartStyle = SignalChartStyle.GAUGE,
        trafficChartStyle = TrafficChartStyle.NUMERIC_ONLY
    )

    val DIAGNOSTIC = MonitorLayoutSnapshot(
        cardOrder = normalizeMonitorCardOrder(
            listOf(
                MonitorCard.PACKETS,
                MonitorCard.NR,
                MonitorCard.LTE,
                MonitorCard.TRAFFIC,
                MonitorCard.CA,
                MonitorCard.GATEWAY
            )
        ),
        hiddenCards = emptySet(),
        collapsedCards = emptySet(),
        hiddenGatewayMetrics = emptySet(),
        nrChartStyle = SignalChartStyle.BAR,
        lteChartStyle = SignalChartStyle.BAR,
        trafficChartStyle = TrafficChartStyle.BAR
    )

    val builtInOrder: List<MonitorPreset> = listOf(
        MonitorPreset.COMPACT,
        MonitorPreset.DAILY,
        MonitorPreset.ANTENNA_ALIGN,
        MonitorPreset.DIAGNOSTIC
    )

    fun snapshotFor(preset: MonitorPreset): MonitorLayoutSnapshot? = when (preset) {
        MonitorPreset.DAILY -> DAILY
        MonitorPreset.COMPACT -> COMPACT
        MonitorPreset.ANTENNA_ALIGN -> ANTENNA_ALIGN
        MonitorPreset.DIAGNOSTIC -> DIAGNOSTIC
        MonitorPreset.CUSTOM -> null
    }
}

fun normalizeMonitorCardOrder(
    raw: List<String>,
    known: List<String> = MonitorCard.defaultOrder
): List<String> {
    val valid = known.toSet()
    val filtered = raw.filter { it in valid }.distinct()
    return filtered + known.filter { it !in filtered }
}

/** One-way legacy migration: saved style key always wins; legacy `false` maps to `NUMERIC_ONLY`. */
fun resolveMigratedSignalChartStyle(
    savedStyleRaw: String?,
    legacyShowChart: Boolean
): SignalChartStyle = if (!savedStyleRaw.isNullOrBlank()) {
    SignalChartStyle.fromName(savedStyleRaw)
} else if (legacyShowChart) {
    SignalChartStyle.LINE
} else {
    SignalChartStyle.NUMERIC_ONLY
}

/** One-way legacy migration: saved style key always wins; legacy `false` maps to `NUMERIC_ONLY`. */
fun resolveMigratedTrafficChartStyle(
    savedStyleRaw: String?,
    legacyShowChart: Boolean
): TrafficChartStyle = if (!savedStyleRaw.isNullOrBlank()) {
    TrafficChartStyle.fromName(savedStyleRaw)
} else if (legacyShowChart) {
    TrafficChartStyle.LINE
} else {
    TrafficChartStyle.NUMERIC_ONLY
}

/**
 * On upgrade (when `ui_active_monitor_preset` is absent), existing customized
 * layouts are promoted to `CUSTOM` with a saved snapshot so the first switch
 * to a built-in preset never discards the user's prior setup.
 */
fun detectUpgradedPreset(current: MonitorLayoutSnapshot): Pair<MonitorPreset, MonitorLayoutSnapshot?> {
    val normalized = current.normalized()
    return if (normalized == MonitorPresets.DAILY) {
        MonitorPreset.DAILY to null
    } else {
        MonitorPreset.CUSTOM to normalized
    }
}

data class PresetTransitionResult(
    val activePreset: MonitorPreset,
    val layout: MonitorLayoutSnapshot,
    val customSnapshot: MonitorLayoutSnapshot?
)

/**
 * Applies a preset switch non-destructively:
 * - Leaving `CUSTOM` saves the current live layout into `customSnapshot`.
 * - Selecting `CUSTOM` restores `customSnapshot` (no-op if none exists).
 */
fun applyMonitorPreset(
    currentPreset: MonitorPreset,
    currentLayout: MonitorLayoutSnapshot,
    currentCustomSnapshot: MonitorLayoutSnapshot?,
    targetPreset: MonitorPreset
): PresetTransitionResult {
    val normalizedCurrent = currentLayout.normalized()
    if (targetPreset == currentPreset) {
        return PresetTransitionResult(currentPreset, normalizedCurrent, currentCustomSnapshot)
    }

    return if (targetPreset == MonitorPreset.CUSTOM) {
        val restored = currentCustomSnapshot?.normalized()
            ?: return PresetTransitionResult(currentPreset, normalizedCurrent, null)
        PresetTransitionResult(
            activePreset = MonitorPreset.CUSTOM,
            layout = restored,
            customSnapshot = restored
        )
    } else {
        val nextSnapshot = if (currentPreset == MonitorPreset.CUSTOM) {
            normalizedCurrent
        } else {
            currentCustomSnapshot?.normalized()
        }
        val targetLayout = MonitorPresets.snapshotFor(targetPreset) ?: MonitorPresets.DAILY
        PresetTransitionResult(
            activePreset = targetPreset,
            layout = targetLayout.normalized(),
            customSnapshot = nextSnapshot
        )
    }
}

/**
 * Records a structural user edit (card order, hidden cards, hidden gateway metrics,
 * or chart style). Transitions to `CUSTOM` and keeps `customSnapshot` in sync.
 */
fun commitStructuralMonitorEdit(updatedLayout: MonitorLayoutSnapshot): PresetTransitionResult {
    val normalized = updatedLayout.normalized()
    return PresetTransitionResult(
        activePreset = MonitorPreset.CUSTOM,
        layout = normalized,
        customSnapshot = normalized
    )
}

/**
 * Returns true only when at least one visible (respecting Guest Mode), non-collapsed
 * card among NR, LTE, and TRAFFIC renders a time-series chart (`LINE` or `BAR`).
 */
fun needsTimeSeriesHistory(
    hiddenCards: Set<String>,
    collapsedCards: Set<String>,
    isGuestMode: Boolean,
    nrChartStyle: SignalChartStyle,
    lteChartStyle: SignalChartStyle,
    trafficChartStyle: TrafficChartStyle
): Boolean {
    fun isExpandedVisible(cardId: String): Boolean =
        cardId !in hiddenCards && cardId !in collapsedCards

    val nrNeeds = isExpandedVisible(MonitorCard.NR) && nrChartStyle.usesTimeSeries
    val lteNeeds = isExpandedVisible(MonitorCard.LTE) && lteChartStyle.usesTimeSeries
    val trafficNeeds = !isGuestMode &&
        isExpandedVisible(MonitorCard.TRAFFIC) &&
        trafficChartStyle.usesTimeSeries

    return nrNeeds || lteNeeds || trafficNeeds
}

/**
 * Filters invalid sentinel readings. `0f` is an invalid sentinel ONLY for RSRP;
 * `0.0 dB` is a legitimate SINR value.
 */
fun isValidSignalSample(metric: ChartMetric, raw: Float): Boolean =
    raw.isFinite() && !(metric == ChartMetric.RSRP && raw == 0f)

/**
 * Computes a padded vertical scale for signal bar charts so tight variance
 * (e.g., -86..-85 dBm) does not visually exaggerate noise to 0% vs 100%,
 * and single/flat samples render at a readable mid-range height.
 */
fun computeSignalBarRange(
    values: List<Float>,
    minSpan: Float
): ClosedFloatingPointRange<Float> {
    if (values.isEmpty()) return 0f..max(minSpan, 1f)
    var minVal = Float.POSITIVE_INFINITY
    var maxVal = Float.NEGATIVE_INFINITY
    for (v in values) {
        if (!v.isFinite()) continue
        if (v < minVal) minVal = v
        if (v > maxVal) maxVal = v
    }
    if (!minVal.isFinite() || !maxVal.isFinite()) return 0f..max(minSpan, 1f)

    val safeMinSpan = max(minSpan, 1f)
    val span = maxVal - minVal
    return if (span < safeMinSpan) {
        val mid = (minVal + maxVal) / 2f
        (mid - safeMinSpan / 2f)..(mid + safeMinSpan / 2f)
    } else {
        val pad = span * 0.1f
        (minVal - pad)..(maxVal + pad)
    }
}

/**
 * Radial gauge scale and semantic threshold stop fractions matching `Color.kt`.
 */
@Immutable
data class SignalGaugeSpec(
    val minValue: Float,
    val maxValue: Float,
    val fairStartFraction: Float,
    val excellentStartFraction: Float
) {
    fun normalize(value: Float): Float {
        if (!value.isFinite() || maxValue <= minValue) return 0f
        return ((value - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
    }
}

fun signalGaugeSpec(metric: ChartMetric): SignalGaugeSpec = when (metric) {
    // Color.kt: poor < -100, fair [-100, -80), excellent >= -80
    ChartMetric.RSRP -> SignalGaugeSpec(
        minValue = -120f,
        maxValue = -60f,
        fairStartFraction = (-100f - -120f) / 60f,
        excellentStartFraction = (-80f - -120f) / 60f
    )
    // Color.kt: poor < 10, fair [10, 20), excellent >= 20
    ChartMetric.SINR -> SignalGaugeSpec(
        minValue = -10f,
        maxValue = 30f,
        fairStartFraction = (10f - -10f) / 40f,
        excellentStartFraction = (20f - -10f) / 40f
    )
    // Color.kt: poor < -15, fair [-15, -10), excellent >= -10
    ChartMetric.RSRQ -> SignalGaugeSpec(
        minValue = -20f,
        maxValue = -3f,
        fairStartFraction = (-15f - -20f) / 17f,
        excellentStartFraction = (-10f - -20f) / 17f
    )
}

/**
 * Traffic gauge scale converting router **bytes/sec** fields (`downloadSpeedBps`,
 * `peakDownloadSpeedBps`) into SI **Mbps** (`1_000_000 bps = 125_000 bytes/sec`)
 * using stepped ceilings so everyday browsing stays readable.
 */
object TrafficGaugeScale {
    private const val BITS_PER_BYTE = 8L
    private const val BITS_PER_MBPS = 1_000_000L

    val steppedCeilingsMbps: List<Int> = listOf(10, 25, 50, 100, 250, 500, 1000)

    fun mbpsToBytesPerSec(mbps: Int): Long =
        (mbps.toLong() * BITS_PER_MBPS) / BITS_PER_BYTE

    /**
     * Picks the smallest SI ceiling in Mbps covering `max(liveBytesPerSec, windowPeakBytesPerSec)`.
     * Pass only the current visible-window peak (not an unbounded lifetime peak) so one old
     * speedtest does not pin everyday browsing near 0%.
     */
    fun ceilingMbpsFor(liveBytesPerSec: Long, windowPeakBytesPerSec: Long = 0L): Int {
        val referenceBytesPerSec = max(max(liveBytesPerSec, 0L), max(windowPeakBytesPerSec, 0L))
        for (ceiling in steppedCeilingsMbps) {
            if (referenceBytesPerSec <= mbpsToBytesPerSec(ceiling)) {
                return ceiling
            }
        }
        return steppedCeilingsMbps.last()
    }

    fun normalize(bytesPerSec: Long, ceilingMbps: Int): Float {
        val ceilingBytes = mbpsToBytesPerSec(max(ceilingMbps, 1))
        if (bytesPerSec <= 0L || ceilingBytes <= 0L) return 0f
        return min(bytesPerSec.toFloat() / ceilingBytes.toFloat(), 1f)
    }
}
