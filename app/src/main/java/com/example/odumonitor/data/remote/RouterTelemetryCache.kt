package com.example.odumonitor.data.remote

import com.example.odumonitor.data.model.OduAntennaModeValues
import com.example.odumonitor.data.model.OduCommonConfigValues
import com.example.odumonitor.data.model.OduDeviceInfoPayload
import com.example.odumonitor.data.model.OduRebootScheduleValues
import com.example.odumonitor.data.model.OduSimInfoPayload
import com.example.odumonitor.data.model.OduThermalPayload
import com.example.odumonitor.data.model.OduUserListNumPayload
import com.example.odumonitor.data.model.OduWatchdogValues
import com.example.odumonitor.data.model.OduWwanIfacePayload

/** Process-wide cache for tiered telemetry metadata and per-host band capabilities. */
internal object RouterTelemetryCache {
    @Volatile
    var bandCaps: Pair<String, RouterBandCapabilities>? = null

    @Volatile
    var metaHost: String? = null

    @Volatile
    var metaSession: String? = null

    @Volatile
    var simInfo: OduSimInfoPayload? = null

    @Volatile
    var userListNum: OduUserListNumPayload? = null

    @Volatile
    var thermal: OduThermalPayload? = null

    @Volatile
    var deviceInfo: OduDeviceInfoPayload? = null

    @Volatile
    var antennaMode: OduAntennaModeValues? = null

    @Volatile
    var watchdog: OduWatchdogValues? = null

    @Volatile
    var wwanIface: OduWwanIfacePayload? = null

    @Volatile
    var rebootSchedule: OduRebootScheduleValues? = null

    @Volatile
    var commonConfigHost: String? = null

    @Volatile
    var commonConfig: OduCommonConfigValues? = null

    @Volatile
    var lastSlowFetchAtMs: Long = 0L

    fun clearMeta() {
        metaHost = null
        metaSession = null
        simInfo = null
        userListNum = null
        thermal = null
        deviceInfo = null
        antennaMode = null
        watchdog = null
        wwanIface = null
        rebootSchedule = null
        commonConfigHost = null
        commonConfig = null
        lastSlowFetchAtMs = 0L
    }

    fun clearBandCapabilities() {
        bandCaps = null
    }
}
