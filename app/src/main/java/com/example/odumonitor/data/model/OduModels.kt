package com.example.odumonitor.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

@Serializable
data class UbusResponse(
    @SerialName("jsonrpc") val jsonrpc: String? = null,
    @SerialName("id") val id: Int? = null,
    @SerialName("result") val result: JsonArray? = null,
    @SerialName("error") val error: kotlinx.serialization.json.JsonElement? = null
) {
    /** UBUS call status: result[0] is 0 on success, non-zero on a rejected call. */
    fun callStatus(): Int? =
        (result?.firstOrNull() as? JsonPrimitive)?.content?.toIntOrNull()

    /**
     * A call failed when the envelope carries an error object or the result status
     * is non-zero. The firmware reports an expired session through either shape,
     * so both must be treated as failure instead of silently yielding a null payload.
     */
    fun isFailed(): Boolean {
        val err = error
        return (err != null && err !is JsonNull) || callStatus() != 0
    }

    /**
     * -32002 means "Access denied". The router uses it for a genuinely expired
     * session, but the ZTE web server also returns it spuriously for a valid
     * request (the vendor script retries the same call for exactly this reason).
     */
    fun isAccessDenied(): Boolean =
        callStatus() == ACCESS_DENIED || (error?.toString()?.contains(ACCESS_DENIED.toString()) == true)

    inline fun <reified T> extractPayload(json: Json): T? {
        return try {
            result?.getOrNull(1)?.let {
                json.decodeFromJsonElement<T>(it)
            }
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        const val ACCESS_DENIED = -32002
    }
}

@Serializable
data class OduNetInfoPayload(
    @SerialName("network_type") val networkType: String = "UNKNOWN",
    @SerialName("network_provider") val networkProvider: String? = null,
    @SerialName("network_provider_fullname") val networkProviderFullname: String? = null,
    @SerialName("signalbar") val signalBar: String? = "0",
    
    // 5G Metrics
    @SerialName("nr5g_rsrp") val nr5gRsrp: Int? = null,
    @SerialName("nr5g_rsrq") val nr5gRsrq: Int? = null,
    @SerialName("nr5g_snr") val nr5gSnr: String? = null,
    @SerialName("nr5g_action_band") val nr5gActionBand: String? = null,
    @SerialName("nr5g_pci") val nr5gPci: Int? = null,
    @SerialName("nr5g_cell_id") val nr5gCellId: Long? = null,
    @SerialName("nr5g_action_channel") val nr5gActionChannel: String? = null,
    @SerialName("nr5g_bandwidth") val nr5gBandwidth: String? = null,
    
    // 4G Metrics
    @SerialName("lte_rsrp") val lteRsrp: Int? = null,
    @SerialName("lte_rsrq") val lteRsrq: Int? = null,
    @SerialName("lte_snr") val lteSnr: String? = null,
    @SerialName("wan_active_band") val wanActiveBand: String? = null,
    @SerialName("cell_id") val cellId: Long? = null,
    @SerialName("lte_pci") val ltePci: Int? = null,
    @SerialName("lte_action_channel") val lteActionChannel: String? = null,
    @SerialName("lte_bandwidth") val lteBandwidth: String? = null,
    
    // CA & Neighbors
    @SerialName("lteca_state") val lteCaState: Int? = 0,
    @SerialName("lteca") val lteCaString: String? = null,
    @SerialName("lte_neighbor_cell") val lteNeighborCell: String? = null,

    // Radio Selection & Cell Locks
    @SerialName("net_select") val netSelect: String? = null,
    @SerialName("lte_band_lock") val lteBandLock: String? = null,
    @SerialName("nr_band_lock") val nrBandLock: String? = null,
    @SerialName("nr5g_sa_band_lock") val nr5gSaBandLock: String? = null,
    @SerialName("nr5g_nsa_band_lock") val nr5gNsaBandLock: String? = null,
    @SerialName("lock_lte_cell") val lockLteCell: String? = null,
    @SerialName("lock_nr_cell") val lockNrCell: String? = null
)

@Serializable
data class OduThermalPayload(
    @SerialName("cpuss_temp") val cpussTemp: String? = null
)

@Serializable
data class OduDeviceInfoPayload(
    @SerialName("device_uptime") val deviceUptime: Long? = null,
    @SerialName("hardware_version") val hardwareVersion: String? = null,
    @SerialName("software_version") val softwareVersion: String? = null,
    @SerialName("wa_version") val waVersion: String? = null,
    @SerialName("wa_inner_version") val waInnerVersion: String? = null
)

@Serializable
data class OduUciCommonConfigPayload(
    val values: OduCommonConfigValues? = null
)

@Serializable
data class OduCommonConfigValues(
    @SerialName("wa_inner_version") val waInnerVersion: String? = null,
    @SerialName("integrate_version") val integrateVersion: String? = null,
    @SerialName("hardware_version") val hardwareVersion: String? = null,
    @SerialName("model_name") val modelName: String? = null,
    @SerialName("device_market_name") val deviceMarketName: String? = null
)

@Serializable
data class OduRouterStatusPayload(
    @SerialName("current_wan_status") val currentWanStatus: String? = null,
    @SerialName("opms_wan_mode") val opmsWanMode: String? = null,
    @SerialName("mwan_wanlan1_wan_ipaddr") val wanIp: String? = null,
    @SerialName("mwan_wanlan1_ipv6_wan_ipaddr") val wanIpv6: String? = null
)

@Serializable
data class OduTrafficPayload(
    @SerialName("real_time") val realTime: Long? = null,
    @SerialName("real_tx_speed") val realTxSpeed: Long? = null,
    @SerialName("real_rx_speed") val realRxSpeed: Long? = null,
    @SerialName("real_max_tx_speed") val realMaxTxSpeed: Long? = null,
    @SerialName("real_max_rx_speed") val realMaxRxSpeed: Long? = null,
    @SerialName("day_time") val dayTime: Long? = null,
    @SerialName("day_rx_bytes") val dayRxBytes: Long? = null,
    @SerialName("day_tx_bytes") val dayTxBytes: Long? = null,
    @SerialName("day_rx_packets") val dayRxPackets: Long? = null,
    @SerialName("day_tx_packets") val dayTxPackets: Long? = null,
    @SerialName("day_rx_error_packets") val dayRxErrorPackets: Long? = null,
    @SerialName("day_tx_error_packets") val dayTxErrorPackets: Long? = null,
    @SerialName("day_rx_drop_packets") val dayRxDropPackets: Long? = null,
    @SerialName("day_tx_drop_packets") val dayTxDropPackets: Long? = null,
    @SerialName("month_rx_bytes") val monthRxBytes: Long? = null,
    @SerialName("month_tx_bytes") val monthTxBytes: Long? = null,
    @SerialName("total_rx_bytes") val totalRxBytes: Long? = null,
    @SerialName("total_tx_bytes") val totalTxBytes: Long? = null
)

@Serializable
data class OduSimInfoPayload(
    @SerialName("msisdn") val msisdn: String? = null,
    @SerialName("sim_states") val simStates: String? = null,
    @SerialName("sim_iccid") val simIccid: String? = null
)

@Serializable
data class OduUserListNumPayload(
    @SerialName("access_total_num") val accessTotalNum: Int? = null,
    @SerialName("wireless_num") val wirelessNum: Int? = null,
    @SerialName("lan_num") val lanNum: Int? = null
)

@Serializable
data class OduLoginInfoPayload(
    @SerialName("zte_web_sault") val zteWebSault: String? = null,
    @SerialName("login_fail_num") val loginFailNum: Int? = null,
    @SerialName("login_fail_lock_lefttime") val loginFailLockLefttime: Int? = null
)

@Serializable
data class OduLoginResultPayload(
    @SerialName("result") val result: Int? = null,
    @SerialName("ubus_rpc_session") val ubusRpcSession: String? = null,
    @SerialName("timeout") val timeout: Int? = null
)

data class OduTelemetryBundle(
    val netInfo: OduNetInfoPayload,
    val routerStatus: OduRouterStatusPayload? = null,
    val traffic: OduTrafficPayload? = null,
    val simInfo: OduSimInfoPayload? = null,
    val userListNum: OduUserListNumPayload? = null,
    val thermal: OduThermalPayload? = null,
    val deviceInfo: OduDeviceInfoPayload? = null,
    val commonConfig: OduCommonConfigValues? = null,
    val isLoggedIn: Boolean = false
)

data class OduSignalState(
    val isConnected: Boolean = false,
    val connectionType: String = "Disconnected",
    val provider: String = "-",
    val signalBar: Int = 0,
    
    // Parsed Metrics
    val lteRsrp: Int = 0,
    val lteRsrq: Int = 0,
    val lteSinr: Float = 0f,
    val lteBand: String = "-",
    val ltePci: Int = 0,
    val lteCellId: Long = 0L,
    val lteEarfcn: Int? = null,
    val lteDlFreqMhz: Float? = null,
    val lteBandwidth: String? = null,
    
    val nrRsrp: Int = 0,
    val nrRsrq: Int = 0,
    val nrSinr: Float = 0f,
    val nrBand: String = "-",
    val nrPci: Int = 0,
    val nrCellId: Long = 0L,
    val nrArfcn: Int? = null,
    val nrDlFreqMhz: Float? = null,
    val nrBandwidth: String? = null,
    
    val isCaActive: Boolean = false,
    val caDetails: String = "-",
    val neighborCells: String = "-",
    val errorMessage: String? = null,
    val lastUpdated: Long = System.currentTimeMillis(),

    // Authenticated Router Status & Traffic Metrics
    val isRouterLoggedIn: Boolean = false,
    val wanIp: String? = null,
    val wanIpv6: String? = null,
    val wanStatus: String? = null,
    val wanMode: String? = null,
    val downloadSpeedBps: Long = 0L,
    val uploadSpeedBps: Long = 0L,
    /**
     * False when the router did not return traffic counters (unauthenticated poll or a
     * rejected get_wwandst call). Without this flag a missing sample is indistinguishable
     * from a genuine 0 B/s sample and gets drawn as a fake zero line.
     */
    val trafficAvailable: Boolean = false,
    val dayRxBytes: Long = 0L,
    val monthRxBytes: Long = 0L,
    val connectedDevicesCount: Int = 0,
    val simPhoneNumber: String? = null,

    // Deep Diagnostics Telemetry
    val cpuTemp: String? = null,
    val deviceUptimeSeconds: Long? = null,
    val softwareVersion: String? = null,
    val hardwareVersion: String? = null,
    val modelName: String? = null,

    // Radio Selection & Cell Locks
    val netSelect: String? = null,
    val lteBandLock: String? = null,
    val nrBandLock: String? = null,
    val lockLteCell: String? = null,
    val lockNrCell: String? = null,

    // Traffic counters (field names verified live on MC7500 via zwrt_data/get_wwandst)
    val dayTxBytes: Long = 0L,
    val monthTxBytes: Long = 0L,
    val totalRxBytes: Long = 0L,
    val totalTxBytes: Long = 0L,
    val dayRxPackets: Long = 0L,
    val dayTxPackets: Long = 0L,
    val dayRxErrorPackets: Long = 0L,
    val dayTxErrorPackets: Long = 0L,
    val dayRxDropPackets: Long = 0L,
    val dayTxDropPackets: Long = 0L,
    val connectionDurationSeconds: Long = 0L,
    val peakDownloadSpeedBps: Long = 0L,
    val peakUploadSpeedBps: Long = 0L
)
