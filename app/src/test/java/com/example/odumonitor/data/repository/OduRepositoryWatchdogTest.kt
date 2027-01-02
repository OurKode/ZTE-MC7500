package com.example.odumonitor.data.repository

import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.remote.OduApiService
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class OduRepositoryWatchdogTest {

    @Test
    fun `setWatchdog rejects invalid host when enabled without hitting network`() = runTest {
        val requests = AtomicInteger(0)
        val client = OkHttpClient.Builder()
            .addInterceptor {
                requests.incrementAndGet()
                error("Should not execute network call for invalid watchdog host")
            }
            .build()
        val apiService = OduApiService(context = null, client = client)
        val repo = OduRepository(
            context = null,
            apiService = apiService,
            credentialsProvider = {
                RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret")
            }
        )

        val result = repo.setWatchdog(enabled = true, url = "https://8.8.8.8/ping")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0, requests.get())
    }
}
