package com.example.odumonitor.data.local

import com.example.odumonitor.data.model.OduSignalState
import java.util.TreeMap

internal data class HistoryBucketEntry(
    val bucketId: Long,
    val maxTs: Long,
    val state: OduSignalState
)

internal data class HistoryBucketPlan(
    val generation: Long,
    val bucketSizeMs: Long,
    val firstBucketId: Long,
    val currentBucketId: Long,
    val missingRanges: List<LongRange>
)

/**
 * Caches completed SQLite history buckets for the active bucket width so frequent
 * chart polls only query the window-start boundary bucket and the active bucket.
 */
internal class HistoryBucketCache {
    private val lock = Any()
    private var generation: Long = 0L
    private var cachedBucketSizeMs: Long = -1L
    private var coveredStartBucketId: Long = Long.MAX_VALUE
    private var coveredEndBucketId: Long = Long.MIN_VALUE
    private val completed = TreeMap<Long, HistoryBucketEntry>()

    fun plan(
        sinceTimestampMs: Long,
        nowTimestampMs: Long,
        bucketSizeMs: Long
    ): HistoryBucketPlan = synchronized(lock) {
        val firstBucketId = sinceTimestampMs / bucketSizeMs
        val currentBucketId = maxOf(nowTimestampMs, sinceTimestampMs) / bucketSizeMs
        val completeStart = firstBucketId + 1
        val completeEnd = currentBucketId - 1

        val missingRanges = when {
            completeStart > completeEnd -> emptyList()
            cachedBucketSizeMs != bucketSizeMs || coveredStartBucketId > coveredEndBucketId ->
                listOf(completeStart..completeEnd)
            completeEnd < coveredStartBucketId || completeStart > coveredEndBucketId ->
                listOf(completeStart..completeEnd)
            else -> buildList {
                if (completeStart < coveredStartBucketId) {
                    add(completeStart until coveredStartBucketId)
                }
                if (completeEnd > coveredEndBucketId) {
                    add((coveredEndBucketId + 1)..completeEnd)
                }
            }
        }

        HistoryBucketPlan(
            generation = generation,
            bucketSizeMs = bucketSizeMs,
            firstBucketId = firstBucketId,
            currentBucketId = currentBucketId,
            missingRanges = missingRanges
        )
    }

    /**
     * Merges fetched completed buckets and returns chronologically ordered states, or
     * null if the cache was invalidated concurrently while SQLite queries were running.
     */
    fun commitAndAssemble(
        plan: HistoryBucketPlan,
        fetchedCompleted: List<HistoryBucketEntry>,
        firstBucket: HistoryBucketEntry?,
        currentBucket: HistoryBucketEntry?
    ): List<OduSignalState>? {
        val completeStart = plan.firstBucketId + 1
        val completeEnd = plan.currentBucketId - 1

        val ordered = TreeMap<Long, HistoryBucketEntry>()
        synchronized(lock) {
            if (plan.generation != generation) return null

            if (completeStart <= completeEnd) {
                val sameWidthAndOverlaps = cachedBucketSizeMs == plan.bucketSizeMs &&
                    coveredStartBucketId <= coveredEndBucketId &&
                    completeEnd >= coveredStartBucketId &&
                    completeStart <= coveredEndBucketId

                if (!sameWidthAndOverlaps) {
                    completed.clear()
                    cachedBucketSizeMs = plan.bucketSizeMs
                    coveredStartBucketId = completeStart
                    coveredEndBucketId = completeEnd
                } else {
                    coveredStartBucketId = completeStart
                    coveredEndBucketId = maxOf(coveredEndBucketId, completeEnd)
                }

                for (entry in fetchedCompleted) {
                    if (entry.bucketId in completeStart..completeEnd) {
                        completed[entry.bucketId] = entry
                    }
                }
                completed.headMap(completeStart, false).clear()
                ordered.putAll(completed.subMap(completeStart, true, completeEnd, true))
            }
        }

        if (firstBucket != null) ordered[firstBucket.bucketId] = firstBucket
        if (currentBucket != null) ordered[currentBucket.bucketId] = currentBucket

        if (ordered.isEmpty()) return emptyList()
        val entries = ordered.values.toList()
        val lastIndex = entries.lastIndex
        return entries.mapIndexed { index, entry ->
            if (index == lastIndex) {
                entry.state.copy(lastUpdated = entry.maxTs)
            } else {
                entry.state
            }
        }
    }

    fun invalidateAll() = synchronized(lock) {
        generation++
        cachedBucketSizeMs = -1L
        coveredStartBucketId = Long.MAX_VALUE
        coveredEndBucketId = Long.MIN_VALUE
        completed.clear()
    }

    fun invalidateIfCovered(timestampMs: Long) = synchronized(lock) {
        if (cachedBucketSizeMs <= 0L || coveredStartBucketId > coveredEndBucketId) return
        val bucketId = timestampMs / cachedBucketSizeMs
        if (bucketId <= coveredEndBucketId) {
            generation++
            cachedBucketSizeMs = -1L
            coveredStartBucketId = Long.MAX_VALUE
            coveredEndBucketId = Long.MIN_VALUE
            completed.clear()
        }
    }
}
