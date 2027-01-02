package com.example.odumonitor.ui.dashboard

import android.content.Context
import com.example.odumonitor.BuildConfig
import com.example.odumonitor.R
import com.example.odumonitor.data.local.WidgetPreferences
import com.example.odumonitor.data.update.AppUpdateService
import com.example.odumonitor.data.update.AppUpdateState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

internal class AppUpdateController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<DashboardUiState>,
    private val widgetPrefs: WidgetPreferences,
    private val updateService: AppUpdateService = AppUpdateService()
) {
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null

    fun maybeAutoCheck() {
        val elapsedSinceLastCheck = System.currentTimeMillis() - widgetPrefs.getLastOtaCheckMs()
        if (elapsedSinceLastCheck >= OTA_AUTO_CHECK_INTERVAL_MS) {
            checkForAppUpdate(silent = true)
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (updateCheckJob?.isActive == true || updateDownloadJob?.isActive == true) return
        if (!silent) {
            uiState.update {
                it.copy(
                    appUpdateState = AppUpdateState.Checking,
                    isUpdateBannerDismissed = false
                )
            }
        }
        updateCheckJob = scope.launch {
            val result = updateService.checkForUpdate(BuildConfig.VERSION_NAME)
            result.onSuccess { info ->
                widgetPrefs.saveLastOtaCheckMs(System.currentTimeMillis())
                uiState.update { state ->
                    state.copy(
                        appUpdateState = if (info != null) {
                            AppUpdateState.Available(info)
                        } else if (!silent) {
                            AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                        } else {
                            AppUpdateState.Idle
                        },
                        isUpdateBannerDismissed = if (info != null) false else state.isUpdateBannerDismissed,
                        showUpdateDialog = info != null && !silent
                    )
                }
            }.onFailure { err ->
                if (!silent) {
                    uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.Error(
                                err.message ?: context.getString(R.string.ota_error_generic)
                            )
                        )
                    }
                }
            }
        }
    }

    fun downloadAppUpdate() {
        val currentState = uiState.value.appUpdateState
        val info = when (currentState) {
            is AppUpdateState.Available -> currentState.info
            is AppUpdateState.Error -> currentState.info
            else -> null
        } ?: return
        if (updateDownloadJob?.isActive == true) return

        uiState.update {
            it.copy(
                showUpdateDialog = false,
                appUpdateState = AppUpdateState.Downloading(
                    info = info,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = info.assetSizeBytes
                )
            )
        }
        val updatesDir = File(context.cacheDir, "updates")
        updateDownloadJob = scope.launch {
            try {
                val result = updateService.downloadApk(
                    info = info,
                    targetDir = updatesDir
                ) { downloaded, total, percent ->
                    uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.Downloading(
                                info = info,
                                progressPercent = percent,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        )
                    }
                }
                result.onSuccess { apkFile ->
                    uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.ReadyToInstall(info, apkFile.absolutePath)
                        )
                    }
                }.onFailure { err ->
                    uiState.update {
                        it.copy(
                            appUpdateState = AppUpdateState.Error(
                                message = err.message ?: context.getString(R.string.ota_download_failed),
                                info = info
                            )
                        )
                    }
                }
            } catch (_: CancellationException) {
                uiState.update {
                    it.copy(appUpdateState = AppUpdateState.Available(info))
                }
            }
        }
    }

    fun cancelAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
    }

    fun dismissUpdateBanner() {
        uiState.update { it.copy(isUpdateBannerDismissed = true) }
    }

    fun openUpdateDialog() {
        uiState.update { state ->
            if (state.appUpdateState is AppUpdateState.Available) {
                state.copy(showUpdateDialog = true)
            } else {
                state
            }
        }
    }

    fun dismissUpdateDialog() {
        uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun reportUpdateError(message: String) {
        uiState.update { state ->
            val info = when (val update = state.appUpdateState) {
                is AppUpdateState.ReadyToInstall -> update.info
                is AppUpdateState.Available -> update.info
                is AppUpdateState.Error -> update.info
                else -> null
            }
            state.copy(appUpdateState = AppUpdateState.Error(message, info))
        }
    }

    private companion object {
        const val OTA_AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
    }
}
