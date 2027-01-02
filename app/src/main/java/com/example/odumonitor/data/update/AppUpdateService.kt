package com.example.odumonitor.data.update

import com.example.odumonitor.util.runCatchingCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Checks GitHub Releases for newer APKs and downloads them over standard HTTPS
 * using system CA trust anchors (never the router's TOFU trust manager).
 */
class AppUpdateService(
    private val releasesUrl: String = DEFAULT_RELEASES_URL,
    private val json: Json = DefaultJson,
    private val client: OkHttpClient = sharedClient
) {
    private val noRedirectClient: OkHttpClient by lazy {
        client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    suspend fun checkForUpdate(currentVersion: String): Result<AppUpdateInfo?> =
        withContext(Dispatchers.IO) {
            val ctx = currentCoroutineContext()
            runCatchingCancellable {
                if (!isAllowedDownloadUrl(releasesUrl)) {
                    throw IOException("Rejected untrusted releases URL")
                }

                val body = executeWithValidatedRedirects(
                    initialUrl = releasesUrl,
                    acceptHeader = "application/vnd.github+json",
                    userAgent = "ZTE-MC7500-Android/$currentVersion",
                    extraHeaders = mapOf("X-GitHub-Api-Version" to "2022-11-28"),
                    cancelJob = ctx.job
                ) { response ->
                    if (!response.isSuccessful) {
                        throw IOException("GitHub API error (HTTP ${response.code})")
                    }
                    val source = response.body?.source()
                        ?: throw IOException("Empty response from GitHub Releases")
                    source.request(MAX_RELEASE_JSON_BYTES + 1)
                    val buffer = source.buffer
                    if (buffer.size > MAX_RELEASE_JSON_BYTES) {
                        throw IOException("GitHub Releases response exceeds maximum allowed size")
                    }
                    buffer.readUtf8()
                }
                if (body.isBlank()) {
                    throw IOException("Empty response from GitHub Releases")
                }

                val release = json.decodeFromString<GitHubReleaseDto>(body)
                if (release.draft || release.prerelease) return@runCatchingCancellable null

                val parsedTag = SemanticVersion.parse(release.tag_name) ?: return@runCatchingCancellable null
                if (!SemanticVersion.isNewerThan(currentVersion, release.tag_name)) {
                    return@runCatchingCancellable null
                }

                val apkAsset = selectApkAsset(release.assets)
                    ?: throw IOException("Release ${release.tag_name} does not contain an APK asset")

                if (!isAllowedDownloadUrl(apkAsset.browser_download_url)) {
                    throw IOException("Rejected untrusted download URL")
                }

                val expectedSha256 = parseSha256Digest(apkAsset.digest)
                    ?: throw IOException("Release ${release.tag_name} is missing a valid SHA-256 digest")

                AppUpdateInfo(
                    versionName = parsedTag.toString(),
                    tagName = release.tag_name,
                    releaseNotes = release.body?.trim().orEmpty(),
                    downloadUrl = apkAsset.browser_download_url,
                    htmlUrl = release.html_url,
                    assetName = apkAsset.name,
                    assetSizeBytes = apkAsset.size,
                    expectedSha256 = expectedSha256
                )
            }
        }

    suspend fun downloadApk(
        info: AppUpdateInfo,
        targetDir: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val ctx = currentCoroutineContext()
        var tempFile: File? = null
        try {
            if (!isAllowedDownloadUrl(info.downloadUrl)) {
                return@withContext Result.failure(IOException("Rejected untrusted download URL"))
            }

            val expectedSha256 = parseSha256Digest(info.expectedSha256)
                ?: return@withContext Result.failure(
                    IOException("Update metadata is missing a valid SHA-256 digest")
                )

            if (!targetDir.exists() && !targetDir.mkdirs()) {
                return@withContext Result.failure(IOException("Could not create update directory"))
            }

            targetDir.listFiles()?.forEach { existing ->
                if (existing.isFile && (existing.name.endsWith(".apk") || existing.name.endsWith(".tmp"))) {
                    existing.delete()
                }
            }

            val safeTag = info.tagName.replace(Regex("""[^0-9A-Za-z._-]"""), "_")
            val finalFile = File(targetDir, "update-$safeTag.apk")
            val stagingFile = File(targetDir, "update-$safeTag.apk.tmp")
            tempFile = stagingFile

            val digest = MessageDigest.getInstance("SHA-256")

            executeWithValidatedRedirects(
                initialUrl = info.downloadUrl,
                acceptHeader = "application/octet-stream",
                userAgent = "ZTE-MC7500-Android/${info.versionName}",
                extraHeaders = emptyMap(),
                cancelJob = ctx.job
            ) { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: throw IOException("Download response was empty")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.assetSizeBytes
                if (totalBytes > MAX_APK_BYTES) {
                    throw IOException("Update APK exceeds maximum allowed size")
                }

                var downloaded = 0L
                var lastReportedPercent = -1

                body.byteStream().use { input ->
                    FileOutputStream(stagingFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            ctx.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IOException("Update APK exceeds maximum allowed size")
                            }
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)

                            val percent = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (percent != lastReportedPercent || downloaded == totalBytes) {
                                lastReportedPercent = percent
                                onProgress(downloaded, totalBytes, percent)
                            }
                        }
                        output.flush()
                    }
                }
            }

            val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHex.equals(expectedSha256, ignoreCase = true)) {
                stagingFile.delete()
                return@withContext Result.failure(
                    IOException("Downloaded APK checksum mismatch")
                )
            }

            if (finalFile.exists()) finalFile.delete()
            if (!stagingFile.renameTo(finalFile)) {
                stagingFile.copyTo(finalFile, overwrite = true)
                stagingFile.delete()
            }

            Result.success(finalFile)
        } catch (e: Exception) {
            tempFile?.delete()
            if (e is CancellationException) throw e
            ctx.ensureActive()
            Result.failure(e)
        }
    }

    /** Follows HTTP 3xx hops manually so every redirect target passes host validation before dialing. */
    private fun <T> executeWithValidatedRedirects(
        initialUrl: String,
        acceptHeader: String,
        userAgent: String,
        extraHeaders: Map<String, String>,
        cancelJob: kotlinx.coroutines.Job,
        consume: (Response) -> T
    ): T {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS + 1) { hop ->
            val requestBuilder = Request.Builder()
                .url(currentUrl)
                .get()
                .header("Accept", acceptHeader)
                .header("User-Agent", userAgent)
            extraHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }

            val call = noRedirectClient.newCall(requestBuilder.build())
            val cancelHandle = cancelJob.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }
            val nextRedirectUrl: String?
            try {
                nextRedirectUrl = call.execute().use { response ->
                    if (!isAllowedDownloadUrl(response.request.url.toString())) {
                        throw IOException("Rejected untrusted redirect URL")
                    }
                    if (response.code in REDIRECT_CODES) {
                        if (hop >= MAX_REDIRECTS) {
                            throw IOException("Too many redirects while contacting update server")
                        }
                        val location = response.header("Location")?.trim()
                        if (location.isNullOrEmpty()) {
                            throw IOException("Redirect response missing Location header")
                        }
                        val resolved = response.request.url.resolve(location)
                            ?: throw IOException("Rejected invalid redirect URL")
                        if (!isAllowedDownloadUrl(resolved.toString())) {
                            throw IOException("Rejected untrusted redirect URL")
                        }
                        resolved.toString()
                    } else {
                        return consume(response)
                    }
                }
            } finally {
                cancelHandle.dispose()
            }
            currentUrl = nextRedirectUrl ?: throw IOException("Unexpected redirect state")
        }
        throw IOException("Too many redirects while contacting update server")
    }

    companion object {
        const val DEFAULT_RELEASES_URL =
            "https://api.github.com/repos/OurKode/ZTE-MC7500/releases/latest"

        private val ALLOWED_DOWNLOAD_HOSTS = setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )

        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private const val MAX_REDIRECTS = 5

        private val SHA256_REGEX = Regex("""^[0-9a-fA-F]{64}$""")

        val DefaultJson = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

        private const val MAX_RELEASE_JSON_BYTES = 2L * 1024L * 1024L
        private const val MAX_APK_BYTES = 50L * 1024L * 1024L

        private val sharedClient: OkHttpClient by lazy { buildDefaultClient() }

        private fun buildDefaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        internal fun selectApkAsset(assets: List<GitHubAssetDto>): GitHubAssetDto? {
            val preferred = assets.firstOrNull {
                it.name.equals("app-release.apk", ignoreCase = true)
            }
            return preferred ?: assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true)
            }
        }

        internal fun isAllowedDownloadUrl(rawUrl: String): Boolean {
            val parsed = rawUrl.toHttpUrlOrNull() ?: return false
            if (!parsed.scheme.equals("https", ignoreCase = true)) return false
            if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return false
            return parsed.host.lowercase() in ALLOWED_DOWNLOAD_HOSTS
        }

        internal fun parseSha256Digest(rawDigest: String?): String? {
            if (rawDigest.isNullOrBlank()) return null
            val stripped = rawDigest.trim().removePrefix("sha256:").removePrefix("SHA256:")
            return stripped.lowercase().takeIf { SHA256_REGEX.matches(it) }
        }
    }
}
