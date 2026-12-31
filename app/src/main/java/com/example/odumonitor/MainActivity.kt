package com.example.odumonitor

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.odumonitor.data.local.AppLanguage
import com.example.odumonitor.data.update.AppUpdateInstaller
import com.example.odumonitor.data.update.InstallResult
import com.example.odumonitor.ui.dashboard.DashboardScreen
import com.example.odumonitor.ui.dashboard.DashboardViewModel
import com.example.odumonitor.ui.theme.OduMonitorTheme
import com.example.odumonitor.util.LocaleHelper

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels {
        DashboardViewModel.Factory(applicationContext)
    }

    private var appliedLanguage: AppLanguage = AppLanguage.SYSTEM
    private var pendingInstallApkPath: String? = null

    override fun attachBaseContext(newBase: Context) {
        appliedLanguage = LocaleHelper.readSavedLanguage(newBase)
        super.attachBaseContext(LocaleHelper.wrap(newBase, appliedLanguage))
    }

    private val unknownSourcesLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val apkPath = pendingInstallApkPath ?: return@registerForActivityResult
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            packageManager.canRequestPackageInstalls()
        ) {
            pendingInstallApkPath = null
            launchApkInstall(apkPath)
        } else {
            viewModel.reportUpdateError(getString(R.string.ota_permission_needed))
        }
    }

    private fun launchApkInstall(apkPath: String) {
        when (val result = AppUpdateInstaller.install(this, apkPath)) {
            is InstallResult.Launched -> {
                pendingInstallApkPath = null
            }
            is InstallResult.PermissionRequired -> {
                pendingInstallApkPath = apkPath
                unknownSourcesLauncher.launch(result.settingsIntent)
            }
            is InstallResult.Failed -> {
                pendingInstallApkPath = null
                viewModel.reportUpdateError(result.reason)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onUiStarted()
    }

    override fun onStop() {
        viewModel.onUiStopped()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Request notification permission on Android 13+ (API 33+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            OduMonitorTheme(appearanceConfig = uiState.appearanceConfig) {
                DashboardScreen(
                    uiState = uiState,
                    onRefresh = viewModel::refreshImmediately,
                    onPollingIntervalSelected = viewModel::setPollingInterval,
                    onChartTimeRangeSelected = viewModel::setChartTimeRange,
                    onSelect5gMetric = viewModel::setSelected5gMetric,
                    onSelect4gMetric = viewModel::setSelected4gMetric,
                    onSelectTab = viewModel::setSelectedTab,
                    onToggleCardCollapsed = viewModel::toggleCardCollapsed,
                    onToggleCardHidden = viewModel::toggleCardHidden,
                    onToggleGatewayMetricHidden = viewModel::toggleGatewayMetricHidden,
                    onResetMonitorLayout = viewModel::resetMonitorLayout,
                    onReorderCard = viewModel::reorderCard,
                    onSelectMonitorPreset = viewModel::applyPreset,
                    onSetNrChartStyle = viewModel::setNrChartStyle,
                    onSetLteChartStyle = viewModel::setLteChartStyle,
                    onSetTrafficChartStyle = viewModel::setTrafficChartStyle,
                    onUpdateHistoryRetention = viewModel::updateHistoryRetention,
                    onSaveHistoryToStorageChanged = viewModel::setSaveHistoryToStorage,
                    onClearHistory = viewModel::clearSignalHistory,
                    onAppearanceConfigChanged = { config ->
                        val languageChanged = config.language != appliedLanguage
                        viewModel.updateAppearanceConfig(config)
                        if (languageChanged) {
                            recreate()
                        }
                    },
                    onWidgetConfigChanged = viewModel::updateWidgetConfig,
                    onRouterCredentialsChanged = viewModel::updateRouterCredentials,
                    onTestRouterLogin = viewModel::testRouterLogin,
                    onForgetCertificatePin = viewModel::forgetPinnedCertificate,
                    onNotificationConfigChanged = viewModel::updateNotificationConfig,
                    onSetNetworkSelect = viewModel::setNetworkSelect,
                    onSet4gBandLock = viewModel::set4gBandLock,
                    onSet5gBandLock = viewModel::set5gBandLock,
                    onLock4gCell = viewModel::lock4gCell,
                    onUnlock4gCell = viewModel::unlock4gCell,
                    onLock5gCell = viewModel::lock5gCell,
                    onUnlock5gCell = viewModel::unlock5gCell,
                    onResetAllLocks = viewModel::resetAllLocks,
                    onSetAntennaMode = viewModel::setAntennaMode,
                    onSetWwanEnabled = viewModel::setWwanEnabled,
                    onReconnectDataSession = viewModel::reconnectDataSession,
                    onRebootDevice = viewModel::rebootDevice,
                    onPowerOffDevice = viewModel::powerOffDevice,
                    onSetWatchdog = viewModel::setWatchdog,
                    onSetRebootSchedule = viewModel::setRebootSchedule,
                    onSetPowerOnOffSchedule = viewModel::setPowerOnOffSchedule,
                    onClearRadioMessage = viewModel::clearRadioCommandMessage,
                    onClearRadioSuccessDialog = viewModel::clearRadioSuccessDialog,
                    onCheckForAppUpdate = { viewModel.checkForAppUpdate(silent = false) },
                    onDownloadAppUpdate = viewModel::downloadAppUpdate,
                    onCancelAppUpdate = viewModel::cancelAppUpdateDownload,
                    onInstallAppUpdate = ::launchApkInstall,
                    onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                    onDismissUpdateDialog = viewModel::dismissUpdateDialog
                )
            }
        }
    }
}
