package com.example.odumonitor.ui.dashboard

import android.content.Context
import android.os.SystemClock
import com.example.odumonitor.R
import com.example.odumonitor.data.remote.ErrorMessageMapper
import com.example.odumonitor.data.repository.OduRepository
import com.example.odumonitor.util.FrequencyConverter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class DashboardRadioController(
    private val scope: CoroutineScope,
    private val uiState: MutableStateFlow<DashboardUiState>,
    private val repository: OduRepository,
    private val localizedContext: () -> Context,
    private val onRefreshImmediately: () -> Unit
) {
    private var lastRadioActionFinishedAtMs: Long = 0L

    private fun executeRadioAction(actionName: String, block: suspend () -> Result<Boolean>) {
        if (uiState.value.isExecutingRadioCommand) return
        val now = SystemClock.elapsedRealtime()
        if (lastRadioActionFinishedAtMs > 0L && now - lastRadioActionFinishedAtMs < RADIO_ACTION_COOLDOWN_MS) {
            return
        }
        scope.launch {
            val lctx = localizedContext()
            uiState.update {
                it.copy(
                    isExecutingRadioCommand = true,
                    radioCommandMessage = lctx.getString(R.string.vm_applying, actionName),
                    radioCommandSucceeded = null
                )
            }
            val res = block()
            lastRadioActionFinishedAtMs = SystemClock.elapsedRealtime()
            val msg = if (res.isSuccess) {
                lctx.getString(R.string.vm_applied, actionName)
            } else {
                val friendlyErr = ErrorMessageMapper.toUserMessage(lctx, res.exceptionOrNull())
                lctx.getString(R.string.vm_apply_failed, actionName, friendlyErr)
            }
            uiState.update {
                it.copy(
                    isExecutingRadioCommand = false,
                    radioCommandMessage = msg,
                    radioCommandSucceeded = res.isSuccess,
                    radioSuccessDialogMessage = if (res.isSuccess) msg else it.radioSuccessDialogMessage
                )
            }
            if (res.isSuccess) {
                delay(1200)
                onRefreshImmediately()
            }
        }
    }

    fun setNetworkSelect(mode: String) {
        val label = FrequencyConverter.formatBearerModeName(mode)
        executeRadioAction(localizedContext().getString(R.string.vm_action_network_mode, label)) {
            repository.setNetworkSelect(mode)
        }
    }

    fun set4gBandLock(bandsStr: String, label: String) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_lock_4g_band, label)) {
            repository.set4gBandLock(bandsStr)
        }
    }

    fun set5gBandLock(bandsStr: String, label: String) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_lock_5g_band, label)) {
            repository.set5gBandLock(bandsStr)
        }
    }

    fun lock4gCell(pci: Int, earfcn: Int) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_lock_4g_cell, pci, earfcn)) {
            repository.lock4gCell(pci, earfcn)
        }
    }

    fun unlock4gCell() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_unlock_4g_cell)) {
            repository.unlock4gCell()
        }
    }

    fun lock5gCell(pci: Int, earfcnOrArfcn: Int, bandNumber: Int) {
        executeRadioAction(
            localizedContext().getString(R.string.vm_action_lock_5g_cell, pci, earfcnOrArfcn, bandNumber)
        ) {
            repository.lock5gCell(pci, earfcnOrArfcn, bandNumber)
        }
    }

    fun unlock5gCell() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_unlock_5g_cell)) {
            repository.unlock5gCell()
        }
    }

    fun resetAllLocks() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_reset_all_locks)) {
            repository.resetAllLocks()
        }
    }

    fun setAntennaMode(mode: String) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_antenna_mode, mode)) {
            repository.setAntennaMode(mode)
        }
    }

    fun setWwanEnabled(enabled: Boolean) {
        val labelRes = if (enabled) R.string.vm_action_wwan_connect else R.string.vm_action_wwan_disconnect
        executeRadioAction(localizedContext().getString(labelRes)) {
            repository.setWwanEnabled(enabled)
        }
    }

    fun reconnectDataSession() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_wwan_reconnect)) {
            repository.reconnectDataSession()
        }
    }

    fun rebootDevice() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_reboot)) {
            repository.rebootDevice()
        }
    }

    fun powerOffDevice() {
        executeRadioAction(localizedContext().getString(R.string.vm_action_poweroff)) {
            repository.powerOffDevice()
        }
    }

    fun setWatchdog(enabled: Boolean, url: String, pingTimes: Int, timeGapSec: Int) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_watchdog)) {
            repository.setWatchdog(enabled, url, pingTimes, timeGapSec)
        }
    }

    fun setRebootSchedule(enabled: Boolean, mode: String, dow: String?, hour: Int, minute: Int) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_reboot_schedule)) {
            repository.setRebootSchedule(enabled, mode, dow, hour, minute)
        }
    }

    fun setPowerOnOffSchedule(
        enabled: Boolean,
        powerOnHour: Int,
        powerOnMin: Int,
        powerOffHour: Int,
        powerOffMin: Int
    ) {
        executeRadioAction(localizedContext().getString(R.string.vm_action_power_schedule)) {
            repository.setPowerOnOffSchedule(enabled, powerOnHour, powerOnMin, powerOffHour, powerOffMin)
        }
    }

    fun clearRadioCommandMessage() {
        uiState.update {
            it.copy(
                radioCommandMessage = null,
                radioCommandSucceeded = null
            )
        }
    }

    fun clearRadioSuccessDialog() {
        uiState.update { it.copy(radioSuccessDialogMessage = null) }
    }

    private companion object {
        const val RADIO_ACTION_COOLDOWN_MS = 2_000L
    }
}
