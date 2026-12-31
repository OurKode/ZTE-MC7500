package com.example.odumonitor.util

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoroutinesExtTest {

    @Test
    fun `runCatchingCancellable returns success for normal value`() {
        val result = runCatchingCancellable { 42 }
        assertTrue(result.isSuccess)
        assertEquals(42, result.getOrNull())
    }

    @Test
    fun `runCatchingCancellable catches regular exceptions as failure`() {
        val result = runCatchingCancellable<Int> { throw IllegalStateException("boom") }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test(expected = CancellationException::class)
    fun `runCatchingCancellable rethrows CancellationException`() {
        runCatchingCancellable { throw CancellationException("cancelled") }
    }
}
