package com.example.odumonitor.data.local

import com.example.odumonitor.data.model.OduSignalState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryBucketCacheTest {

    private fun entry(bucketId: Long, bucketSizeMs: Long = 5_000L, maxTs: Long = bucketId * bucketSizeMs + 4_000L) =
        HistoryBucketEntry(
            bucketId = bucketId,
            maxTs = maxTs,
            state = OduSignalState(
                isConnected = true,
                lteRsrp = -80 - (bucketId % 10).toInt(),
                lastUpdated = bucketId * bucketSizeMs + bucketSizeMs / 2
            )
        )

    @Test
    fun cachesCompletedBucketsAndOnlyRequestsNewBucketsOnAdvance() {
        val cache = HistoryBucketCache()
        val bucketSizeMs = 5_000L

        val initialPlan = cache.plan(sinceTimestampMs = 100_000L, nowTimestampMs = 125_000L, bucketSizeMs = bucketSizeMs)
        assertEquals(listOf(21L..24L), initialPlan.missingRanges)
        val firstResult = cache.commitAndAssemble(
            plan = initialPlan,
            fetchedCompleted = listOf(entry(21), entry(23)),
            firstBucket = entry(20, maxTs = 104_000L),
            currentBucket = entry(25, maxTs = 126_000L)
        )!!
        assertEquals(listOf(102_500L, 107_500L, 117_500L, 126_000L), firstResult.map { it.lastUpdated })

        val warmPlan = cache.plan(sinceTimestampMs = 102_000L, nowTimestampMs = 127_000L, bucketSizeMs = bucketSizeMs)
        assertTrue(warmPlan.missingRanges.isEmpty())
        val warmResult = cache.commitAndAssemble(
            plan = warmPlan,
            fetchedCompleted = emptyList(),
            firstBucket = entry(20, maxTs = 104_000L),
            currentBucket = null
        )!!
        // When the current bucket is empty, the last completed bucket uses its maxTs.
        assertEquals(listOf(102_500L, 107_500L, 119_000L), warmResult.map { it.lastUpdated })

        val advancePlan = cache.plan(sinceTimestampMs = 105_000L, nowTimestampMs = 131_000L, bucketSizeMs = bucketSizeMs)
        assertEquals(listOf(25L..25L), advancePlan.missingRanges)
    }

    @Test
    fun invalidatesWhenBackfillFallsIntoCoveredBucketOrOnClear() {
        val cache = HistoryBucketCache()
        val bucketSizeMs = 5_000L

        val plan = cache.plan(sinceTimestampMs = 100_000L, nowTimestampMs = 125_000L, bucketSizeMs = bucketSizeMs)
        cache.commitAndAssemble(plan, listOf(entry(22)), null, null)

        // Writing into the active bucket (bucket 25) keeps the completed cache valid.
        cache.invalidateIfCovered(126_000L)
        assertTrue(cache.plan(100_000L, 126_000L, bucketSizeMs).missingRanges.isEmpty())

        // Writing into a cached completed bucket (bucket 22) invalidates it.
        cache.invalidateIfCovered(112_000L)
        assertEquals(listOf(21L..24L), cache.plan(100_000L, 126_000L, bucketSizeMs).missingRanges)

        // Concurrent invalidation causes commitAndAssemble to return null so caller falls back safely.
        val stalePlan = cache.plan(100_000L, 126_000L, bucketSizeMs)
        cache.invalidateAll()
        assertNull(cache.commitAndAssemble(stalePlan, emptyList(), null, null))
    }
}
