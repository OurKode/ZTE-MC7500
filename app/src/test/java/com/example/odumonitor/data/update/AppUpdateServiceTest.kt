package com.example.odumonitor.data.update

import kotlinx.coroutines.test.runTest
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
    fun checkForUpdateReturnsNewerReleaseWithSha256() = runTest {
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
    fun checkForUpdateIgnoresDraftAndPrerelease() = runTest {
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
    fun checkForUpdateRejectsUntrustedDownloadHost() = runTest {
        val digest = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val json = """
            {
              "tag_name": "v1.8.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://evil.example.com/app-release.apk",
                  "size": 100,
                  "digest": "sha256:$digest"
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateService(client = clientReturning(body = json)).checkForUpdate("1.7.6")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("download URL") == true)
    }

    @Test
    fun checkForUpdateRejectsMissingOrInvalidSha256() = runTest {
        val missingDigestJson = """
            {
              "tag_name": "v1.8.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk",
                  "size": 100
                }
              ]
            }
        """.trimIndent()
        val badDigestJson = missingDigestJson.replace(
            "\"size\": 100",
            "\"size\": 100, \"digest\": \"sha256:not-valid\""
        )

        val missingResult = AppUpdateService(client = clientReturning(body = missingDigestJson)).checkForUpdate("1.7.6")
        val badResult = AppUpdateService(client = clientReturning(body = badDigestJson)).checkForUpdate("1.7.6")
        assertTrue(missingResult.isFailure)
        assertTrue(missingResult.exceptionOrNull()?.message?.contains("SHA-256") == true)
        assertTrue(badResult.isFailure)
        assertTrue(badResult.exceptionOrNull()?.message?.contains("SHA-256") == true)
    }

    @Test
    fun isAllowedDownloadUrlRejectsWildcardGithubUserContentHosts() {
        assertTrue(AppUpdateService.isAllowedDownloadUrl("https://github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk"))
        assertTrue(AppUpdateService.isAllowedDownloadUrl("https://api.github.com/repos/OurKode/ZTE-MC7500/releases/latest"))
        assertTrue(AppUpdateService.isAllowedDownloadUrl("https://objects.githubusercontent.com/asset"))
        assertTrue(AppUpdateService.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/asset"))

        assertTrue(!AppUpdateService.isAllowedDownloadUrl("https://raw.githubusercontent.com/OurKode/ZTE-MC7500/main/app.apk"))
        assertTrue(!AppUpdateService.isAllowedDownloadUrl("https://evil.githubusercontent.com/app.apk"))
        assertTrue(!AppUpdateService.isAllowedDownloadUrl("http://github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk"))
        assertTrue(!AppUpdateService.isAllowedDownloadUrl("https://user:pass@github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk"))
    }

    @Test
    fun checkForUpdateRejectsWildcardDownloadHost() = runTest {
        val digest = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        val json = """
            {
              "tag_name": "v1.8.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "app-release.apk",
                  "browser_download_url": "https://raw.githubusercontent.com/OurKode/ZTE-MC7500/main/app-release.apk",
                  "size": 100,
                  "digest": "sha256:$digest"
                }
              ]
            }
        """.trimIndent()

        val result = AppUpdateService(client = clientReturning(body = json)).checkForUpdate("1.7.6")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("download URL") == true)
    }

    @Test
    fun checkForUpdateRejectsOversizedJsonResponse() = runTest {
        val oversized = " ".repeat(2 * 1024 * 1024 + 1)
        val result = AppUpdateService(client = clientReturning(body = oversized)).checkForUpdate("1.7.6")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("maximum allowed size") == true)
    }

    @Test
    fun downloadApkVerifiesSha256AndFailsOnMismatchOrMissingDigest() = runTest {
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

            val missingInfo = goodInfo.copy(expectedSha256 = null)
            val missingResult = service.downloadApk(missingInfo, tempDir) { _, _, _ -> }
            assertTrue(missingResult.isFailure)
            assertTrue(missingResult.exceptionOrNull()?.message?.contains("SHA-256") == true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun downloadApkRejectsUntrustedRedirectHost() = runTest {
        val payload = "evil".toByteArray()
        val validHash = sha256Hex(payload)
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
                    .body(payload.toResponseBody("application/octet-stream".toMediaType()))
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
                assetSizeBytes = payload.size.toLong(),
                expectedSha256 = validHash
            )
            val result = AppUpdateService(client = redirectingClient).downloadApk(info, tempDir) { _, _, _ -> }
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("redirect") == true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun downloadApkRejectsHttp302RedirectBeforeFollowing() = runTest {
        val requestedUrls = mutableListOf<String>()
        val payload = "ok".toByteArray()
        val redirectingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                requestedUrls.add(chain.request().url.toString())
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(302)
                    .message("Found")
                    .header("Location", "https://evil.githubusercontent.com/app-release.apk")
                    .body(ByteArray(0).toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()
        val tempDir: File = Files.createTempDirectory("ota-302-test").toFile()
        try {
            val info = AppUpdateInfo(
                versionName = "1.8.0",
                tagName = "v1.8.0",
                releaseNotes = "",
                downloadUrl = "https://github.com/OurKode/ZTE-MC7500/releases/download/v1.8.0/app-release.apk",
                htmlUrl = "",
                assetName = "app-release.apk",
                assetSizeBytes = payload.size.toLong(),
                expectedSha256 = sha256Hex(payload)
            )
            val result = AppUpdateService(client = redirectingClient).downloadApk(info, tempDir) { _, _, _ -> }
            assertTrue(result.isFailure)
            assertEquals(1, requestedUrls.size)
            assertTrue(result.exceptionOrNull()?.message?.contains("redirect") == true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
