package com.example.odumonitor.data.update

import kotlinx.serialization.Serializable

@Serializable
data class GitHubReleaseDto(
    val tag_name: String = "",
    val name: String? = null,
    val body: String? = null,
    val html_url: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val published_at: String? = null,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    val name: String = "",
    val browser_download_url: String = "",
    val size: Long = 0L,
    val digest: String? = null,
    val content_type: String? = null
)

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val htmlUrl: String,
    val assetName: String,
    val assetSizeBytes: Long,
    val expectedSha256: String?
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class Available(val info: AppUpdateInfo) : AppUpdateState
    data class Downloading(
        val info: AppUpdateInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class ReadyToInstall(
        val info: AppUpdateInfo,
        val apkFilePath: String
    ) : AppUpdateState
    data class Error(
        val message: String,
        val info: AppUpdateInfo? = null
    ) : AppUpdateState
}
