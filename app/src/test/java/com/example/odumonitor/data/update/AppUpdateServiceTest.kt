package com.example.odumonitor.data.update

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class AppUpdateServiceTest {

    private fun clientReturning(
        code: Int = 200,
        body: String = "",
        bytes: ByteArray? = null,
        contentType: String = "application/json"
    ): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val responseBody = if (bytes != null) {
                bytes.toResponseBody(contentType.toMediaType())
            } else {
                body.toResponseBody(contentType.toMediaType())
            }
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "ERR")
                .body(responseBody)
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun checkForUpdateReturnsNewerReleaseWithSha256() = runBlocking {
        val digest = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val json = """
            {
              "tag_name": "v1.8.0",
              "body": "Added OTA updater",
              "html_url": "https://github.com/OurKode/ZTE-MC7500/releases/tag/v1.8.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk",
                  "size": 2500000,
                  "digest": "sha256:$digest"
                }
              ]
            }
        """.trimIndent()

        val service = AppUpdateService(client = clientReturning(body = json))
        val result = service.checkForUpdate("1.7.6")

        assertTrue(result.isSuccess)
        val info = result.getOrNull()
        assertNotNull(info)
        assertEquals("1.8.0", info?.versionName)
        assertEquals("v1.8.0", info?.tagName)
        assertEquals(digest, info?.expectedSha256)
    }

    @Test
    fun checkForUpdateIgnoresDraftAndPrerelease() = runBlocking {
        val draftJson = """
            {
              "tag_name": "v1.9.0",
              "draft": true,
              "prerelease": false,
              "assets": []
            }
        """.trimIndent()
        val preJson = """
            {
              "tag_name": "v1.9.0-beta1",
              "draft": false,
              "prerelease": true,
              "assets": []
            }
        """.trimIndent()

        assertNull(AppUpdateService(client = clientReturning(body = draftJson)).checkForUpdate("1.7.6").getOrNull())
        assertNull(AppUpdateService(client = clientReturning(body = preJson)).checkForUpdate("1.7.6").getOrNull())
    }

    @Test
    fun checkForUpdateRejectsUntrustedDownloadHost() = runBlocking {
        val json = """
            {
              "tag_name": "v1.8.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://evil.example.com/app-release.apk",
                  "size": 100
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateService(client = clientReturning(body = json)).checkForUpdate("1.7.6")
        assertTrue(result.isFailure)
    }

    @Test
    fun downloadApkVerifiesSha256AndFailsOnMismatch() = runBlocking {
        val payload = "fake-apk-bytes".toByteArray()
        val goodHash = sha256Hex(payload)
        val badHash = "0".repeat(64)
        val tempDir: File = Files.createTempDirectory("ota-test").toFile()

        try {
            val service = AppUpdateService(
                client = clientReturning(bytes = payload, contentType = "application/vnd.android.package-archive")
            )
            val goodInfo = AppUpdateInfo(
                versionName = "1.8.0",
                tagName = "v1.8.0",
                releaseNotes = "",
                downloadUrl = "https://github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk",
                htmlUrl = "",
                assetName = "app-release.apk",
                assetSizeBytes = payload.size.toLong(),
                expectedSha256 = goodHash
            )
            val okResult = service.downloadApk(goodInfo, tempDir) { _, _, _ -> }
            assertTrue(okResult.isSuccess)
            assertTrue(okResult.getOrThrow().exists())

            val badInfo = goodInfo.copy(expectedSha256 = badHash)
            val failResult = service.downloadApk(badInfo, tempDir) { _, _, _ -> }
            assertTrue(failResult.isFailure)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun downloadApkRejectsUntrustedRedirectHost() = runBlocking {
        val redirectingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val evilRequest = chain.request().newBuilder()
                    .url("https://evil.example.com/app-release.apk")
                    .build()
                Response.Builder()
                    .request(evilRequest)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("evil".toByteArray().toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()
        val tempDir: File = Files.createTempDirectory("ota-redirect-test").toFile()
        try {
            val info = AppUpdateInfo(
                versionName = "1.8.0",
                tagName = "v1.8.0",
                releaseNotes = "",
                downloadUrl = "https://github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk",
                htmlUrl = "",
                assetName = "app-release.apk",
                assetSizeBytes = 4L,
                expectedSha256 = null
            )
            val result = AppUpdateService(client = redirectingClient).downloadApk(info, tempDir) { _, _, _ -> }
            assertTrue(result.isFailure)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
