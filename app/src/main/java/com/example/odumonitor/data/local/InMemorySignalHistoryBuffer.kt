package com.example.odumonitor.data.local

import com.example.odumonitor.data.model.OduSignalState
import java.util.TreeMap

/**
 * Bounded in-memory telemetry buffer used when SQLite persistence is disabled.
 * Stores only primitive signal/throughput readings so it never retains UI references
 * or error/metadata strings, and cannot grow past [maxSamples] or [maxAgeMs].
 */
class InMemorySignalHistoryBuffer(
    private val maxSamples: Int = DEFAULT_MAX_SAMPLES,
    private val maxAgeMs: Long = DEFAULT_MAX_AGE_MS
) {
    private data class HistorySample(
        val lastUpdated: Long,
        val lteRsrp: Int,
        val lteRsrq: Int,
        val lteSinr: Float,
        val nrRsrp: Int,
        val nrRsrq: Int,
        val nrSinr: Float,
        val trafficAvailable: Boolean,
        val downloadSpeedBps: Long,
        val uploadSpeedBps: Long
    ) {
        fun toSignalState(): OduSignalState = OduSignalState(
            isConnected = true,
            lteRsrp = lteRsrp,
            lteRsrq = lteRsrq,
            lteSinr = lteSinr,
            nrRsrp = nrRsrp,
            nrRsrq = nrRsrq,
            nrSinr = nrSinr,
            trafficAvailable = trafficAvailable,
            downloadSpeedBps = if (trafficAvailable) downloadSpeedBps else 0L,
            uploadSpeedBps = if (trafficAvailable) uploadSpeedBps else 0L,
            errorMessage = null,
            lastUpdated = lastUpdated
        )
    }

    private class BucketAccumulator {
        var maxTs: Long = 0L
        var lteRsrpSum: Double = 0.0
        var lteRsrpCount: Int = 0
        var lteRsrqSum: Double = 0.0
        var lteSinrSum: Double = 0.0
        var nrRsrpSum: Double = 0.0
        var nrRsrpCount: Int = 0
        var nrRsrqSum: Double = 0.0
        var nrSinrSum: Double = 0.0
        var count: Int = 0
        var hasTraffic: Boolean = false
        var downSum: Double = 0.0
        var upSum: Double = 0.0
        var trafficCount: Int = 0

        fun add(sample: HistorySample) {
            if (sample.lastUpdated > maxTs) maxTs = sample.lastUpdated
            if (sample.lteRsrp != 0) {
                lteRsrpSum += sample.lteRsrp
                lteRsrpCount++
            }
            lteRsrqSum += sample.lteRsrq
            lteSinrSum += sample.lteSinr
            if (sample.nrRsrp != 0) {
                nrRsrpSum += sample.nrRsrp
                nrRsrpCount++
            }
            nrRsrqSum += sample.nrRsrq
            nrSinrSum += sample.nrSinr
            count++
            if (sample.trafficAvailable) {
                hasTraffic = true
                downSum += sample.downloadSpeedBps
                upSum += sample.uploadSpeedBps
                trafficCount++
            }
        }

        fun toSignalState(timestampMs: Long): OduSignalState = OduSignalState(
            isConnected = true,
            lteRsrp = if (lteRsrpCount > 0) (lteRsrpSum / lteRsrpCount).toInt() else 0,
            lteRsrq = if (count > 0) (lteRsrqSum / count).toInt() else 0,
            lteSinr = if (count > 0) (lteSinrSum / count).toFloat() else 0f,
            nrRsrp = if (nrRsrpCount > 0) (nrRsrpSum / nrRsrpCount).toInt() else 0,
            nrRsrq = if (count > 0) (nrRsrqSum / count).toInt() else 0,
            nrSinr = if (count > 0) (nrSinrSum / count).toFloat() else 0f,
            trafficAvailable = hasTraffic,
            downloadSpeedBps = if (hasTraffic && trafficCount > 0) (downSum / trafficCount).toLong() else 0L,
            uploadSpeedBps = if (hasTraffic && trafficCount > 0) (upSum / trafficCount).toLong() else 0L,
            errorMessage = null,
            lastUpdated = timestampMs
        )
    }

    private val samples = ArrayDeque<HistorySample>(maxSamples.coerceAtLeast(1).coerceAtMost(DEFAULT_MAX_SAMPLES))

    @Synchronized
    fun record(state: OduSignalState, nowMs: Long = state.lastUpdated) {
        if (!state.isConnected) return
        val effectiveMaxSamples = maxSamples.coerceAtLeast(1)
        val cutoffMs = nowMs - maxAgeMs.coerceAtLeast(0L)
        while (samples.isNotEmpty() && samples.first().lastUpdated < cutoffMs) {
            samples.removeFirst()
        }
        if (state.lastUpdated < cutoffMs) return
        samples.addLast(
            HistorySample(
                lastUpdated = state.lastUpdated,
                lteRsrp = state.lteRsrp,
                lteRsrq = state.lteRsrq,
                lteSinr = state.lteSinr,
                nrRsrp = state.nrRsrp,
                nrRsrq = state.nrRsrq,
                nrSinr = state.nrSinr,
                trafficAvailable = state.trafficAvailable,
                downloadSpeedBps = state.downloadSpeedBps,
                uploadSpeedBps = state.uploadSpeedBps
            )
        )
        while (samples.size > effectiveMaxSamples) {
            samples.removeFirst()
        }
    }

    @Synchronized
    fun query(
        sinceTimestampMs: Long,
        windowDurationMs: Long,
        maxPoints: Int = 60
    ): List<OduSignalState> {
        val safeMaxPoints = maxPoints.coerceAtLeast(1)
        val bucketSizeMs = (windowDurationMs / safeMaxPoints).coerceAtLeast(1000L)

        if (bucketSizeMs <= 1000L) {
            val filtered = ArrayList<OduSignalState>()
            for (sample in samples) {
                if (sample.lastUpdated >= sinceTimestampMs) {
                    filtered.add(sample.toSignalState())
                }
            }
            filtered.sortBy { it.lastUpdated }
            val latestLimit = safeMaxPoints * 2
            return if (filtered.size > latestLimit) {
                filtered.subList(filtered.size - latestLimit, filtered.size)
            } else {
                filtered
            }
        }

        val buckets = TreeMap<Long, BucketAccumulator>()
        for (sample in samples) {
            if (sample.lastUpdated < sinceTimestampMs) continue
            val bucketId = sample.lastUpdated / bucketSizeMs
            val accumulator = buckets.getOrPut(bucketId) { BucketAccumulator() }
            accumulator.add(sample)
        }
        if (buckets.isEmpty()) return emptyList()

        val result = ArrayList<OduSignalState>(buckets.size)
        val total = buckets.size
        var idx = 0
        for ((bucketId, acc) in buckets) {
            val isLast = (idx == total - 1)
            val ts = if (isLast) acc.maxTs else bucketId * bucketSizeMs + (bucketSizeMs / 2)
            result.add(acc.toSignalState(ts))
            idx++
        }
        return result
    }

    @Synchronized
    fun clear() {
        samples.clear()
    }

    @Synchronized
    fun size(): Int = samples.size

    companion object {
        const val DEFAULT_MAX_SAMPLES = 900
        const val DEFAULT_MAX_AGE_MS = 15L * 60L * 1000L
    }
}
