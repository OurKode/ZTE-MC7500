package com.example.odumonitor.data.repository

import android.content.Context
import android.util.Log
import com.example.odumonitor.R
import com.example.odumonitor.data.local.ChartTimeRange
import com.example.odumonitor.data.local.CertificatePinStore
import com.example.odumonitor.data.local.HistoryRetention
import com.example.odumonitor.data.local.InMemorySignalHistoryBuffer
import com.example.odumonitor.data.local.OduDatabaseHelper
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.local.StorageStats
import com.example.odumonitor.data.local.WidgetPreferences
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.model.OduTelemetryBundle
import com.example.odumonitor.data.remote.OduApiService
import com.example.odumonitor.data.remote.UbusPayloads
import com.example.odumonitor.util.runCatchingCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class OduRepository(
    private val context: Context? = null,
    private val apiService: OduApiService = OduApiService(context),
    private val credentialsProvider: (() -> RouterCredentials)? = null,
    widgetPreferences: WidgetPreferences? = null
) {
    private companion object {
        const val TAG = "OduRepository"
        const val PRUNE_INTERVAL_MS = 60_000L
    }

    @Volatile
    private var routerUsesSeparateNsaLock: Boolean = false

    private fun currentCredentials(): RouterCredentials =
        credentialsProvider?.invoke() ?: widgetPrefs?.getRouterCredentials() ?: RouterCredentials()
    private fun localizedContext(): Context? =
        context?.let { com.example.odumonitor.util.LocaleHelper.wrap(it) }

    private fun text(resId: Int, fallback: String, vararg args: Any): String =
        localizedContext()?.getString(resId, *args) ?: fallback

    private val dbHelper = context?.let { OduDatabaseHelper.getInstance(it) }
    private val widgetPrefs = widgetPreferences ?: context?.let { WidgetPreferences(it) }
    private val ramHistoryBuffer = InMemorySignalHistoryBuffer()

    suspend fun fetchCurrentSignalOnce(forceSlowRefresh: Boolean = false): OduSignalState {
        val creds = currentCredentials()
        val result = apiService.fetchTelemetry(creds, forceSlowRefresh = forceSlowRefresh)
        return if (result.isSuccess) {
            val mapped = mapPayloadToDomain(result.getOrNull()!!)
            saveAndPruneSignalHistory(mapped)
            mapped
        } else {
            Log.w(TAG, "Telemetry fetch failed for ${creds.host}", result.exceptionOrNull())
            val friendlyErr = com.example.odumonitor.data.remote.ErrorMessageMapper.toUserMessage(
                localizedContext(),
                result.exceptionOrNull()
            )
            OduSignalState(
                isConnected = false,
                connectionType = text(R.string.repo_disconnected, "Disconnected"),
                provider = text(R.string.repo_offline_provider, "ODU offline"),
                errorMessage = text(R.string.repo_link_error, "Cannot reach the ODU at ${creds.host}. $friendlyErr", creds.host, friendlyErr),
                lastUpdated = System.currentTimeMillis()
            )
        }
    }

    suspend fun testLogin(creds: RouterCredentials): Result<String> {
        return apiService.login(creds.host, creds.username, creds.password)
    }

    suspend fun resetAuthSession() {
        routerUsesSeparateNsaLock = false
        apiService.resetSession()
        com.example.odumonitor.data.remote.OduApiService.clearReauthCooldown()
    }

    fun getLastCachedSignal(): OduSignalState? {
        return dbHelper?.getHistory(limit = 1)?.firstOrNull()
    }

    @Volatile
    private var lastPruneAtMs = 0L

    private suspend fun saveAndPruneSignalHistory(state: OduSignalState) = withContext(Dispatchers.IO) {
        if (!isHistoryStorageEnabled()) {
            ramHistoryBuffer.record(state)
            return@withContext
        }
        dbHelper?.let { db ->
            if (!db.insertSignal(state)) {
                Log.w(TAG, "Signal sample was not persisted")
            }
            val now = System.currentTimeMillis()
            if (now - lastPruneAtMs >= PRUNE_INTERVAL_MS) {
                lastPruneAtMs = now
                val retention = widgetPrefs?.getHistoryRetention() ?: HistoryRetention.TWENTY_FOUR_HOURS
                db.pruneOldHistory(retention)
            }
        }
    }

    fun getHistoryList(): List<OduSignalState> {
        return dbHelper?.getHistory(limit = 300) ?: emptyList()
    }

    fun getHistoryForRange(range: ChartTimeRange, maxPoints: Int = 60): List<OduSignalState> {
        val sinceMs = System.currentTimeMillis() - range.durationMillis
        return if (!isHistoryStorageEnabled()) {
            ramHistoryBuffer.query(
                sinceTimestampMs = sinceMs,
                windowDurationMs = range.durationMillis,
                maxPoints = maxPoints
            )
        } else {
            dbHelper?.getHistorySince(
                sinceTimestampMs = sinceMs,
                windowDurationMs = range.durationMillis,
                maxPoints = maxPoints
            ) ?: emptyList()
        }
    }

    fun clearAllHistory(): Int {
        ramHistoryBuffer.clear()
        return dbHelper?.clearAllHistory() ?: 0
    }

    fun getStorageStats(): StorageStats {
        return dbHelper?.getStorageStats() ?: StorageStats()
    }

    /** Clears all pinned router certificates; the next HTTPS handshake re-pins (TOFU). */
    fun forgetPinnedCertificates() {
        context?.let { CertificatePinStore(it).forgetAll() }
    }

    fun getHistoryRetention(): HistoryRetention {
        return widgetPrefs?.getHistoryRetention() ?: HistoryRetention.TWENTY_FOUR_HOURS
    }

    fun saveHistoryRetention(retention: HistoryRetention) {
        widgetPrefs?.saveHistoryRetention(retention)
        if (isHistoryStorageEnabled()) {
            dbHelper?.pruneOldHistory(retention)
        }
    }

    fun isHistoryStorageEnabled(): Boolean {
        return widgetPrefs?.isHistoryStorageEnabled() ?: true
    }

    fun saveHistoryStorageEnabled(enabled: Boolean) {
        widgetPrefs?.saveHistoryStorageEnabled(enabled)
        if (enabled) {
            ramHistoryBuffer.clear()
        }
    }

    private fun mapPayloadToDomain(bundle: OduTelemetryBundle): OduSignalState {
        val p = bundle.netInfo
        val lteSinrVal = p.lteSnr?.toFloatOrNull() ?: 0f
        val nrSinrVal = p.nr5gSnr?.toFloatOrNull() ?: 0f
        val signalBars = p.signalBar?.toIntOrNull() ?: 0

        val caPrimaryParts = p.lteCaString?.split(";")?.firstOrNull()?.split(",")?.map { it.trim() }
        val lteEarfcnInt = p.lteActionChannel?.toIntOrNull()
            ?: caPrimaryParts?.getOrNull(3)?.toIntOrNull()
        val lteFreq = lteEarfcnInt?.let { com.example.odumonitor.util.FrequencyConverter.convert4gEarfcnToMhz(it) }
        val rawLteBw = p.lteBandwidth ?: caPrimaryParts?.getOrNull(4)
        val lteBwFormatted = rawLteBw?.let { if (it.endsWith("MHz", true)) it else "${it} MHz" }

        val nrArfcnInt = p.nr5gActionChannel?.toIntOrNull()
        val nrFreq = nrArfcnInt?.let { com.example.odumonitor.util.FrequencyConverter.convert5gArfcnToMhz(it) }

        val cpuTempRaw = bundle.thermal?.cpussTemp?.let { if (it.isNotBlank() && it != "0") it else null }
        routerUsesSeparateNsaLock = !p.nr5gNsaBandLock.isNullOrBlank()

        return OduSignalState(
            isConnected = true,
            connectionType = p.networkType.ifBlank { "LTE/5G" },
            provider = p.networkProviderFullname ?: p.networkProvider ?: "ZTE MC7500",
            signalBar = signalBars,

            lteRsrp = p.lteRsrp ?: 0,
            lteRsrq = p.lteRsrq ?: 0,
            lteSinr = lteSinrVal,
            lteBand = p.wanActiveBand ?: "-",
            ltePci = p.ltePci ?: 0,
            lteCellId = p.cellId ?: 0L,
            lteEarfcn = lteEarfcnInt,
            lteDlFreqMhz = lteFreq,
            lteBandwidth = lteBwFormatted,

            nrRsrp = p.nr5gRsrp ?: 0,
            nrRsrq = p.nr5gRsrq ?: 0,
            nrSinr = nrSinrVal,
            nrBand = p.nr5gActionBand ?: "-",
            nrPci = p.nr5gPci ?: 0,
            nrCellId = p.nr5gCellId ?: 0L,
            nrArfcn = nrArfcnInt,
            nrDlFreqMhz = nrFreq,
            nrBandwidth = p.nr5gBandwidth?.let { if (it.endsWith("MHz", true)) it else "${it} MHz" },

            isCaActive = (p.lteCaState ?: 0) > 0,
            caDetails = p.lteCaString ?: "-",
            neighborCells = p.lteNeighborCell ?: "-",
            nrCaDetails = p.nrCaString?.takeIf { it.isNotBlank() } ?: "-",
            nrNeighborCells = p.nrNeighborCell?.takeIf { it.isNotBlank() } ?: "-",
            errorMessage = null,
            lastUpdated = System.currentTimeMillis(),

            // Router Telemetry & Traffic
            isRouterLoggedIn = bundle.isLoggedIn,
            wanIp = bundle.routerStatus?.wanIp,
            wanIpv6 = bundle.routerStatus?.wanIpv6,
            wanStatus = bundle.routerStatus?.currentWanStatus,
            wanMode = bundle.routerStatus?.opmsWanMode,
            // Empty get_wwandst decodes with null rates; treat as unavailable rather than 0 B/s.
            trafficAvailable = bundle.traffic?.let { it.realRxSpeed != null || it.realTxSpeed != null } == true,
            downloadSpeedBps = bundle.traffic?.realRxSpeed ?: 0L,
            uploadSpeedBps = bundle.traffic?.realTxSpeed ?: 0L,
            dayRxBytes = bundle.traffic?.dayRxBytes ?: 0L,
            dayTxBytes = bundle.traffic?.dayTxBytes ?: 0L,
            monthRxBytes = bundle.traffic?.monthRxBytes ?: 0L,
            monthTxBytes = bundle.traffic?.monthTxBytes ?: 0L,
            totalRxBytes = bundle.traffic?.totalRxBytes ?: 0L,
            totalTxBytes = bundle.traffic?.totalTxBytes ?: 0L,
            dayRxPackets = bundle.traffic?.dayRxPackets ?: 0L,
            dayTxPackets = bundle.traffic?.dayTxPackets ?: 0L,
            dayRxErrorPackets = bundle.traffic?.dayRxErrorPackets ?: 0L,
            dayTxErrorPackets = bundle.traffic?.dayTxErrorPackets ?: 0L,
            dayRxDropPackets = bundle.traffic?.dayRxDropPackets ?: 0L,
            dayTxDropPackets = bundle.traffic?.dayTxDropPackets ?: 0L,
            connectionDurationSeconds = bundle.traffic?.realTime ?: 0L,
            peakDownloadSpeedBps = bundle.traffic?.realMaxRxSpeed ?: 0L,
            peakUploadSpeedBps = bundle.traffic?.realMaxTxSpeed ?: 0L,
            connectedDevicesCount = bundle.userListNum?.accessTotalNum ?: 0,
            simPhoneNumber = bundle.simInfo?.msisdn,

            // Deep Diagnostics Telemetry
            cpuTemp = cpuTempRaw,
            deviceUptimeSeconds = bundle.deviceInfo?.deviceUptime,
            softwareVersion = bundle.commonConfig?.waInnerVersion?.takeIf { it.isNotBlank() }
                ?: bundle.commonConfig?.integrateVersion?.takeIf { it.isNotBlank() }
                ?: bundle.deviceInfo?.waVersion?.takeIf { it.isNotBlank() }
                ?: bundle.deviceInfo?.softwareVersion?.takeIf { it.isNotBlank() }
                ?: bundle.deviceInfo?.waInnerVersion?.takeIf { it.isNotBlank() },
            hardwareVersion = bundle.commonConfig?.hardwareVersion?.takeIf { it.isNotBlank() }
                ?: bundle.deviceInfo?.hardwareVersion?.takeIf { it.isNotBlank() },
            modelName = formatModelName(
                bundle.commonConfig?.modelName,
                bundle.commonConfig?.deviceMarketName
            ),
            memTotalKb = bundle.deviceInfo?.meminfo?.total?.toLongOrNull(),
            memAvailableKb = bundle.deviceInfo?.meminfo?.available?.toLongOrNull(),
            flashSizeKb = bundle.deviceInfo?.flashinfo?.size?.toLongOrNull(),
            flashUsedKb = bundle.deviceInfo?.flashinfo?.used?.toLongOrNull(),
            flashUsePercent = bundle.deviceInfo?.flashinfo?.use?.takeIf { it.isNotBlank() },
            antennaMode = bundle.antennaMode?.asMode?.takeIf { it.isNotBlank() },
            wwanConnectStatus = bundle.wwanIface?.connectStatus?.takeIf { it.isNotBlank() },
            rebootScheduleEnabled = (bundle.rebootSchedule?.rebootScheduleEnable
                ?: bundle.deviceInfo?.rebootScheduleEnable) == "1",
            rebootScheduleMode = (bundle.rebootSchedule?.rebootScheduleMode
                ?: bundle.deviceInfo?.rebootScheduleMode)?.takeIf { it.isNotBlank() },
            rebootScheduleDow = bundle.rebootSchedule?.rebootDow?.takeIf { it.isNotBlank() },
            rebootScheduleHour = (bundle.rebootSchedule?.rebootHour1
                ?: bundle.deviceInfo?.rebootHour1)?.takeIf { it.isNotBlank() },
            rebootScheduleMin = (bundle.rebootSchedule?.rebootMin1
                ?: bundle.deviceInfo?.rebootMin1)?.takeIf { it.isNotBlank() },
            powerOnOffEnabled = bundle.deviceInfo?.powerOnOffScheduleEnable == "1",
            powerOnHour = bundle.deviceInfo?.powerOnHour?.takeIf { it.isNotBlank() },
            powerOnMin = bundle.deviceInfo?.powerOnMin?.takeIf { it.isNotBlank() },
            powerOffHour = bundle.deviceInfo?.powerOffHour?.takeIf { it.isNotBlank() },
            powerOffMin = bundle.deviceInfo?.powerOffMin?.takeIf { it.isNotBlank() },
            watchdogEnabled = bundle.watchdog?.enable == "1",
            watchdogUrl = bundle.watchdog?.url?.takeIf { it.isNotBlank() },
            watchdogTimeGapSec = bundle.watchdog?.timeGap?.toIntOrNull(),
            watchdogPingTimes = bundle.watchdog?.pingTimes?.toIntOrNull(),

            // Radio Selection & Cell Locks
            netSelect = p.netSelect,
            lteBandLock = p.lteBandLock,
            nrBandLock = if (p.netSelect.equals("Only_5G", ignoreCase = true)) {
                p.nr5gSaBandLock?.takeIf { it.isNotBlank() }
                    ?: p.nrBandLock?.takeIf { it.isNotBlank() }
                    ?: p.nr5gNsaBandLock
            } else {
                p.nr5gNsaBandLock?.takeIf { it.isNotBlank() }
                    ?: p.nrBandLock?.takeIf { it.isNotBlank() }
                    ?: p.nr5gSaBandLock
            },
            lockLteCell = p.lockLteCell,
            lockNrCell = p.lockNrCell
        )
    }

    suspend fun setNetworkSelect(mode: String): Result<Boolean> {
        val creds = currentCredentials()
        return apiService.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_netselect",
            paramsJson = UbusPayloads.networkSelect(mode),
            tag = "nwinfo_set_netselect",
            verifyApplied = { it.netSelect?.trim().equals(mode.trim(), ignoreCase = true) }
        )
    }

    suspend fun fetchSupportedBands(forceRefresh: Boolean = false): com.example.odumonitor.data.remote.RouterBandCapabilities? {
        val creds = currentCredentials()
        return apiService.fetchSupportedBands(creds.host, forceRefresh).getOrNull()
    }

    suspend fun set4gBandLock(bandsCommaSeparated: String): Result<Boolean> {
        val creds = currentCredentials()
        val supported4g = apiService.getCachedBandCapabilities(creds.host)
            ?.lte4gBands
            ?.takeIf { it.isNotEmpty() }
            ?: com.example.odumonitor.util.FrequencyConverter.SUPPORTED_4G_BANDS
        val expectedBands = com.example.odumonitor.util.FrequencyConverter
            .parse4gActiveBands(bandsCommaSeparated)
            ?.toSet()
            ?: bandsCommaSeparated.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        val isUnlockAll = expectedBands.containsAll(supported4g)
        return apiService.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_lte_ext_band",
            paramsJson = UbusPayloads.lock4gBands(bandsCommaSeparated),
            tag = "nwinfo_set_lte_ext_band",
            verifyApplied = { netInfo ->
                val actual = com.example.odumonitor.util.FrequencyConverter
                    .parse4gActiveBands(netInfo.lteBandLock)
                    ?.toSet()
                actual != null && (
                    actual == expectedBands ||
                        (isUnlockAll && (actual.isEmpty() || actual.containsAll(supported4g)))
                    )
            }
        )
    }

    suspend fun set5gBandLock(bandsCommaSeparated: String): Result<Boolean> {
        val creds = currentCredentials()
        val supported5g = apiService.getCachedBandCapabilities(creds.host)
            ?.effective5gBands
            ?.map { it.toString() }
            ?.takeIf { it.isNotEmpty() }
            ?: com.example.odumonitor.util.FrequencyConverter.FULL_5G_BANDS
        val expectedBands = com.example.odumonitor.util.FrequencyConverter
            .parse5gActiveBands(bandsCommaSeparated)
            .toSet()
        val isUnlockAll = expectedBands.containsAll(supported5g)

        val saResult = apiService.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_sa_bandlock",
            paramsJson = UbusPayloads.lock5gBands(bandsCommaSeparated),
            tag = "nwinfo_set_sa_bandlock",
            verifyApplied = { netInfo ->
                val raw = netInfo.nr5gSaBandLock?.takeIf { it.isNotBlank() } ?: netInfo.nrBandLock
                val actual = com.example.odumonitor.util.FrequencyConverter.parse5gActiveBands(raw).toSet()
                actual == expectedBands ||
                    (isUnlockAll && (actual.isEmpty() || actual.containsAll(supported5g)))
            }
        )
        if (saResult.isFailure) return saResult

        if (routerUsesSeparateNsaLock) {
            runCatchingCancellable {
                apiService.executeAuthenticatedCommand(
                    creds = creds,
                    service = "zte_nwinfo_api",
                    method = "nwinfo_set_sa_bandlock",
                    paramsJson = UbusPayloads.lock5gNsaBands(bandsCommaSeparated),
                    tag = "nwinfo_set_sa_bandlock",
                    verifyApplied = { netInfo ->
                        val actual = com.example.odumonitor.util.FrequencyConverter
                            .parse5gActiveBands(netInfo.nr5gNsaBandLock)
                            .toSet()
                        actual == expectedBands ||
                            (isUnlockAll && (actual.isEmpty() || actual.containsAll(supported5g)))
                    }
                )
            }
        }
        return saResult
    }

    suspend fun lock4gCell(pci: Int, earfcn: Int): Result<Boolean> {
        val creds = currentCredentials()
        return apiService.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_lock_lte_cell",
            paramsJson = UbusPayloads.lock4gCell(pci, earfcn),
            tag = "nwinfo_lock_lte_cell",
            verifyApplied = { netInfo ->
                val raw = netInfo.lockLteCell?.trim().orEmpty()
                if (pci == 0 && earfcn == 0) {
                    raw.isEmpty() || raw == "0" || raw == "0,0"
                } else {
                    raw.contains(pci.toString()) && raw.contains(earfcn.toString())
                }
            }
        )
    }

    suspend fun unlock4gCell(): Result<Boolean> {
        return lock4gCell(0, 0)
    }

    /**
     * Payload contract uses lock_nr_pci / lock_nr_earfcn / lock_nr_cell_band as strings.
     * Legacy nr5g_* keys are rejected by this firmware.
     */
    suspend fun lock5gCell(pci: Int, earfcnOrArfcn: Int, bandNumber: Int): Result<Boolean> {
        val creds = currentCredentials()
        return apiService.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_lock_nr_cell",
            paramsJson = UbusPayloads.lock5gCell(pci, earfcnOrArfcn, bandNumber),
            tag = "nwinfo_lock_nr_cell",
            verifyApplied = { netInfo ->
                val raw = netInfo.lockNrCell?.trim().orEmpty()
                if (pci == 0 && earfcnOrArfcn == 0 && bandNumber == 0) {
                    raw.isEmpty() || raw == "0" || raw == "0,0,0"
                } else {
                    raw.contains(pci.toString()) && raw.contains(earfcnOrArfcn.toString())
                }
            }
        )
    }

    suspend fun unlock5gCell(): Result<Boolean> {
        return lock5gCell(0, 0, 0)
    }

    suspend fun resetAllLocks(): Result<Boolean> {
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zte_nwinfo_api",
            method = "nwinfo_reset_band_cell_setting",
            paramsJson = UbusPayloads.resetBandAndCellSettings(),
            tag = "nwinfo_reset_band_cell_setting"
        )
    }

    suspend fun setAntennaMode(mode: String): Result<Boolean> {
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zte_nwinfo_api",
            method = "nwinfo_set_odu_as_mode",
            paramsJson = UbusPayloads.setAntennaMode(mode),
            tag = "nwinfo_set_odu_as_mode"
        )
    }

    suspend fun setWwanEnabled(enabled: Boolean): Result<Boolean> {
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zwrt_data",
            method = "set_wwaniface",
            paramsJson = UbusPayloads.setWwanEnabled(enabled),
            tag = "set_wwaniface"
        )
    }

    suspend fun reconnectDataSession(): Result<Boolean> {
        val creds = currentCredentials()
        if (creds.password.isBlank()) {
            return Result.failure(java.io.IOException("This command needs a router login."))
        }
        // Run down -> wait -> re-enable under NonCancellable so cancelling the UI scope
        // cannot leave cellular data disabled after port 443 resets.
        return withContext(NonCancellable) {
            val down = setWwanEnabled(false)
            val downErr = down.exceptionOrNull()
            if (downErr is OduApiService.BadCredentialsException ||
                downErr is OduApiService.LoginLockedException
            ) {
                return@withContext down
            }
            kotlinx.coroutines.delay(5_000L)
            var lastResult: Result<Boolean> = Result.failure(java.io.IOException("Reconnect did not complete."))
            repeat(4) { attempt ->
                val up = setWwanEnabled(true)
                if (up.isSuccess) return@withContext up
                val upErr = up.exceptionOrNull()
                if (upErr is OduApiService.BadCredentialsException ||
                    upErr is OduApiService.LoginLockedException
                ) {
                    return@withContext up
                }
                lastResult = up
                if (attempt < 3) {
                    kotlinx.coroutines.delay(4_000L)
                }
            }
            lastResult
        }
    }

    suspend fun rebootDevice(): Result<Boolean> {
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zwrt_mc.device.manager",
            method = "device_reboot",
            paramsJson = UbusPayloads.devicePowerAction(),
            tag = "device_reboot"
        )
    }

    suspend fun powerOffDevice(): Result<Boolean> {
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zwrt_mc.device.manager",
            method = "device_poweroff",
            paramsJson = UbusPayloads.devicePowerAction(),
            tag = "device_poweroff"
        )
    }

    suspend fun setWatchdog(
        enabled: Boolean,
        url: String,
        pingTimes: Int = 3,
        timeGapSec: Int = 60
    ): Result<Boolean> {
        if (enabled) {
            val validationError = com.example.odumonitor.ui.odu.validateWatchdogHost(url)
            if (validationError != null) {
                return Result.failure(
                    IllegalArgumentException("Invalid watchdog host: $validationError")
                )
            }
        }
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zwrt_router.api",
            method = "router_set_watchdog",
            paramsJson = UbusPayloads.setWatchdog(enabled, url, pingTimes, timeGapSec),
            tag = "router_set_watchdog"
        )
    }

    suspend fun setRebootSchedule(
        enabled: Boolean,
        mode: String = "2",
        dow: String? = null,
        hour: Int,
        minute: Int
    ): Result<Boolean> {
        val normalizedMode = if (mode == "1") "1" else "2"
        val fields = if (enabled) {
            buildMap {
                put("reboot_schedule_enable", "1")
                put("reboot_schedule_mode", normalizedMode)
                if (normalizedMode == "1" && !dow.isNullOrBlank()) {
                    put("reboot_dow", dow.trim())
                }
                put("reboot_hour1", hour.coerceIn(0, 23).toString())
                put("reboot_min1", minute.coerceIn(0, 59).toString())
            }
        } else {
            mapOf("reboot_schedule_enable" to "0")
        }
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zwrt_mc.device.manager",
            method = "set_device_info",
            paramsJson = UbusPayloads.setDeviceInfo(fields),
            tag = "set_device_info"
        )
    }

    suspend fun setPowerOnOffSchedule(
        enabled: Boolean,
        powerOnHour: Int,
        powerOnMin: Int,
        powerOffHour: Int,
        powerOffMin: Int
    ): Result<Boolean> {
        val fields = if (enabled) {
            mapOf(
                "poweronoff_schedule_enable" to "1",
                "poweron_schedule_hour" to powerOnHour.coerceIn(0, 23).toString(),
                "poweron_schedule_min" to powerOnMin.coerceIn(0, 59).toString(),
                "poweroff_schedule_hour" to powerOffHour.coerceIn(0, 23).toString(),
                "poweroff_schedule_min" to powerOffMin.coerceIn(0, 59).toString()
            )
        } else {
            mapOf("poweronoff_schedule_enable" to "0")
        }
        return apiService.executeAuthenticatedCommand(
            creds = currentCredentials(),
            service = "zwrt_mc.device.manager",
            method = "set_device_info",
            paramsJson = UbusPayloads.setDeviceInfo(fields),
            tag = "set_device_info"
        )
    }

    private fun formatModelName(model: String?, marketName: String?): String? {
        val m = model?.trim().orEmpty()
        val k = marketName?.trim().orEmpty()
        return when {
            m.isNotEmpty() && k.isNotEmpty() && !k.equals(m, ignoreCase = true) -> "$m ($k)"
            m.isNotEmpty() -> m
            k.isNotEmpty() -> k
            else -> null
        }
    }
}
