package com.example.odumonitor

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
                    onRefresh = { viewModel.refreshImmediately() },
                    onPollingIntervalSelected = { viewModel.setPollingInterval(it) },
                    onChartTimeRangeSelected = { viewModel.setChartTimeRange(it) },
                    onSelect5gMetric = { viewModel.setSelected5gMetric(it) },
                    onSelect4gMetric = { viewModel.setSelected4gMetric(it) },
                    onSelectTab = { viewModel.setSelectedTab(it) },
                    onToggleCardCollapsed = { viewModel.toggleCardCollapsed(it) },
                    onReorderCard = { from, to -> viewModel.reorderCard(from, to) },
                    onUpdateCustom4gBands = { viewModel.setCustom4gBands(it) },
                    onUpdateCustom5gBands = { viewModel.setCustom5gBands(it) },
                    onUpdateHistoryRetention = { viewModel.updateHistoryRetention(it) },
                    onClearHistory = { viewModel.clearSignalHistory() },
                    onAppearanceConfigChanged = { viewModel.updateAppearanceConfig(it) },
                    onWidgetConfigChanged = { viewModel.updateWidgetConfig(it) },
                    onRouterCredentialsChanged = { viewModel.updateRouterCredentials(it) },
                    onTestRouterLogin = { viewModel.testRouterLogin(it) },
                    onForgetCertificatePin = { viewModel.forgetPinnedCertificate() },
                    onNotificationConfigChanged = { viewModel.updateNotificationConfig(it) },
                    onSetNetworkSelect = { viewModel.setNetworkSelect(it) },
                    onSet4gBandLock = { mask, label -> viewModel.set4gBandLock(mask, label) },
                    onSet5gBandLock = { bands, label -> viewModel.set5gBandLock(bands, label) },
                    onLock4gCell = { pci, earfcn -> viewModel.lock4gCell(pci, earfcn) },
                    onUnlock4gCell = { viewModel.unlock4gCell() },
                    onLock5gCell = { pci, arfcn, band -> viewModel.lock5gCell(pci, arfcn, band) },
                    onUnlock5gCell = { viewModel.unlock5gCell() },
                    onClearRadioMessage = { viewModel.clearRadioCommandMessage() },
                    onClearRadioSuccessDialog = { viewModel.clearRadioSuccessDialog() }
                )
            }
        }
    }
}
