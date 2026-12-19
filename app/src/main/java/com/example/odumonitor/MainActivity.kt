package com.example.odumonitor

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.odumonitor.ui.dashboard.DashboardScreen
import com.example.odumonitor.ui.dashboard.DashboardViewModel
import com.example.odumonitor.ui.theme.OduMonitorTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DashboardViewModel by viewModels {
        DashboardViewModel.Factory(applicationContext)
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
                    onReorderCard = viewModel::reorderCard,
                    onUpdateCustom4gBands = viewModel::setCustom4gBands,
                    onUpdateCustom5gBands = viewModel::setCustom5gBands,
                    onUpdateHistoryRetention = viewModel::updateHistoryRetention,
                    onClearHistory = viewModel::clearSignalHistory,
                    onAppearanceConfigChanged = viewModel::updateAppearanceConfig,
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
                    onClearRadioMessage = viewModel::clearRadioCommandMessage,
                    onClearRadioSuccessDialog = viewModel::clearRadioSuccessDialog
                )
            }
        }
    }
}
