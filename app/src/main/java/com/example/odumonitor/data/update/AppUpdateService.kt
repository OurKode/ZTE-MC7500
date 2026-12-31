package com.example.odumonitor.data.update

import com.example.odumonitor.util.runCatchingCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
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
    suspend fun checkForUpdate(currentVersion: String): Result<AppUpdateInfo?> =
        withContext(Dispatchers.IO) {
            runCatchingCancellable {
                val request = Request.Builder()
                    .url(releasesUrl)
                    .get()
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("User-Agent", "ZTE-MC7500-Android/$currentVersion")
                    .build()

                val body = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("GitHub API error (HTTP ${response.code})")
                    }
                    response.body?.string().orEmpty()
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

                AppUpdateInfo(
                    versionName = parsedTag.toString(),
                    tagName = release.tag_name,
                    releaseNotes = release.body?.trim().orEmpty(),
                    downloadUrl = apkAsset.browser_download_url,
                    htmlUrl = release.html_url,
                    assetName = apkAsset.name,
                    assetSizeBytes = apkAsset.size,
                    expectedSha256 = parseSha256Digest(apkAsset.digest)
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

            if (!targetDir.exists() && !targetDir.mkdirs()) {
                return@withContext Result.failure(IOException("Could not create update directory"))
            }

            // Clean stale APK/temp files before starting a fresh download.
            targetDir.listFiles()?.forEach { existing ->
                if (existing.isFile && (existing.name.endsWith(".apk") || existing.name.endsWith(".tmp"))) {
                    existing.delete()
                }
            }

            val safeTag = info.tagName.replace(Regex("""[^0-9A-Za-z._-]"""), "_")
            val finalFile = File(targetDir, "update-$safeTag.apk")
            val stagingFile = File(targetDir, "update-$safeTag.apk.tmp")
            tempFile = stagingFile

            val request = Request.Builder()
                .url(info.downloadUrl)
                .get()
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "ZTE-MC7500-Android/${info.versionName}")
                .build()

            val digest = MessageDigest.getInstance("SHA-256")

            client.newCall(request).execute().use { response ->
                if (!isAllowedDownloadUrl(response.request.url.toString())) {
                    throw IOException("Rejected untrusted redirect URL")
                }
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

            val expected = info.expectedSha256
            if (!expected.isNullOrBlank()) {
                val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHex.equals(expected, ignoreCase = true)) {
                    stagingFile.delete()
                    return@withContext Result.failure(
                        IOException("Downloaded APK checksum mismatch")
                    )
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!stagingFile.renameTo(finalFile)) {
                stagingFile.copyTo(finalFile, overwrite = true)
                stagingFile.delete()
            }

            Result.success(finalFile)
        } catch (e: Exception) {
            tempFile?.delete()
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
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

        private val SHA256_REGEX = Regex("""^[0-9a-fA-F]{64}$""")

        val DefaultJson = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

        private const val MAX_APK_BYTES = 50L * 1024L * 1024L

        private val sharedClient: OkHttpClient by lazy { buildDefaultClient() }

        private fun buildDefaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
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
            val host = parsed.host.lowercase()
            return host in ALLOWED_DOWNLOAD_HOSTS || host.endsWith(".githubusercontent.com")
        }

        internal fun parseSha256Digest(rawDigest: String?): String? {
            if (rawDigest.isNullOrBlank()) return null
            val stripped = rawDigest.trim().removePrefix("sha256:").removePrefix("SHA256:")
            return stripped.lowercase().takeIf { SHA256_REGEX.matches(it) }
        }
    }
}
