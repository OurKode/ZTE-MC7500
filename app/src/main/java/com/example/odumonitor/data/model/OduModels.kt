package com.example.odumonitor.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put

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
    @SerialName("nrca") val nrCaString: String? = null,
    @SerialName("nr_neighbor_cell") val nrNeighborCell: String? = null,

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
data class OduMemInfoPayload(
    val total: String? = null,
    val free: String? = null,
    // Vendor firmware spells "available" as "avaliable".
    @SerialName("avaliable") val available: String? = null
)

@Serializable
data class OduFlashInfoPayload(
    val size: String? = null,
    val used: String? = null,
    val avail: String? = null,
    val use: String? = null,
    @SerialName("mounted_on") val mountedOn: String? = null
)

@Serializable(with = OduDeviceInfoPayloadSerializer::class)
data class OduDeviceInfoPayload(
    @SerialName("device_uptime") val deviceUptime: Long? = null,
    @SerialName("hardware_version") val hardwareVersion: String? = null,
    @SerialName("software_version") val softwareVersion: String? = null,
    @SerialName("wa_version") val waVersion: String? = null,
    @SerialName("wa_inner_version") val waInnerVersion: String? = null,
    val meminfo: OduMemInfoPayload? = null,
    val flashinfo: OduFlashInfoPayload? = null,
    @SerialName("reboot_schedule_enable") val rebootScheduleEnable: String? = null,
    @SerialName("reboot_schedule_mode") val rebootScheduleMode: String? = null,
    @SerialName("reboot_hour1") val rebootHour1: String? = null,
    @SerialName("reboot_min1") val rebootMin1: String? = null,
    @SerialName("poweronoff_schedule_enable") val powerOnOffScheduleEnable: String? = null,
    @SerialName("poweron_schedule_hour") val powerOnHour: String? = null,
    @SerialName("poweron_schedule_min") val powerOnMin: String? = null,
    @SerialName("poweroff_schedule_hour") val powerOffHour: String? = null,
    @SerialName("poweroff_schedule_min") val powerOffMin: String? = null
)

private fun JsonObject.primitiveString(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content

private fun JsonObject.primitiveLong(key: String): Long? =
    primitiveString(key)?.trim()?.let { raw ->
        raw.toLongOrNull() ?: raw.toDoubleOrNull()?.toLong()
    }

private fun resolveFlashObject(element: kotlinx.serialization.json.JsonElement?): JsonObject? =
    when (element) {
        is JsonObject -> element
        is JsonArray -> {
            val objects = element.mapNotNull { it as? JsonObject }
            objects.firstOrNull { it.primitiveString("mounted_on") == "/overlay" }
                ?: objects.firstOrNull {
                    it.primitiveString("size") != null && it.primitiveString("used") != null
                }
                ?: objects.firstOrNull()
        }
        else -> null
    }

/**
 * Decodes `get_device_info` field-by-field so an unexpected type on an optional
 * schedule/metadata key (object, array, boolean, number) never discards uptime,
 * RAM, or overlay telemetry. Handles `flashinfo` as either an array of mounts
 * (live MC7500 format, preferring `/overlay`) or a single object.
 */
object OduDeviceInfoPayloadSerializer : KSerializer<OduDeviceInfoPayload> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("OduDeviceInfoPayload")

    override fun deserialize(decoder: Decoder): OduDeviceInfoPayload {
        val obj = (decoder as? JsonDecoder)?.decodeJsonElement() as? JsonObject
            ?: return OduDeviceInfoPayload()
        val memObj = obj["meminfo"] as? JsonObject
        val flashObj = resolveFlashObject(obj["flashinfo"])
        return OduDeviceInfoPayload(
            deviceUptime = obj.primitiveLong("device_uptime"),
            hardwareVersion = obj.primitiveString("hardware_version"),
            softwareVersion = obj.primitiveString("software_version"),
            waVersion = obj.primitiveString("wa_version"),
            waInnerVersion = obj.primitiveString("wa_inner_version"),
            meminfo = memObj?.let {
                OduMemInfoPayload(
                    total = it.primitiveString("total"),
                    free = it.primitiveString("free"),
                    available = it.primitiveString("avaliable") ?: it.primitiveString("available")
                )
            },
            flashinfo = flashObj?.let {
                OduFlashInfoPayload(
                    size = it.primitiveString("size"),
                    used = it.primitiveString("used"),
                    avail = it.primitiveString("avail"),
                    use = it.primitiveString("use"),
                    mountedOn = it.primitiveString("mounted_on")
                )
            },
            rebootScheduleEnable = obj.primitiveString("reboot_schedule_enable"),
            rebootScheduleMode = obj.primitiveString("reboot_schedule_mode"),
            rebootHour1 = obj.primitiveString("reboot_hour1"),
            rebootMin1 = obj.primitiveString("reboot_min1"),
            powerOnOffScheduleEnable = obj.primitiveString("poweronoff_schedule_enable"),
            powerOnHour = obj.primitiveString("poweron_schedule_hour"),
            powerOnMin = obj.primitiveString("poweron_schedule_min"),
            powerOffHour = obj.primitiveString("poweroff_schedule_hour"),
            powerOffMin = obj.primitiveString("poweroff_schedule_min")
        )
    }

    override fun serialize(encoder: Encoder, value: OduDeviceInfoPayload) {
        val jsonEncoder = encoder as JsonEncoder
        jsonEncoder.encodeJsonElement(
            buildJsonObject {
                value.deviceUptime?.let { put("device_uptime", it) }
                value.hardwareVersion?.let { put("hardware_version", it) }
                value.softwareVersion?.let { put("software_version", it) }
                value.waVersion?.let { put("wa_version", it) }
                value.waInnerVersion?.let { put("wa_inner_version", it) }
                value.meminfo?.let { mem ->
                    put("meminfo", buildJsonObject {
                        mem.total?.let { put("total", it) }
                        mem.free?.let { put("free", it) }
                        mem.available?.let { put("avaliable", it) }
                    })
                }
                value.flashinfo?.let { fl ->
                    put("flashinfo", buildJsonObject {
                        fl.size?.let { put("size", it) }
                        fl.used?.let { put("used", it) }
                        fl.avail?.let { put("avail", it) }
                        fl.use?.let { put("use", it) }
                        fl.mountedOn?.let { put("mounted_on", it) }
                    })
                }
                value.rebootScheduleEnable?.let { put("reboot_schedule_enable", it) }
                value.rebootScheduleMode?.let { put("reboot_schedule_mode", it) }
                value.rebootHour1?.let { put("reboot_hour1", it) }
                value.rebootMin1?.let { put("reboot_min1", it) }
                value.powerOnOffScheduleEnable?.let { put("poweronoff_schedule_enable", it) }
                value.powerOnHour?.let { put("poweron_schedule_hour", it) }
                value.powerOnMin?.let { put("poweron_schedule_min", it) }
                value.powerOffHour?.let { put("poweroff_schedule_hour", it) }
                value.powerOffMin?.let { put("poweroff_schedule_min", it) }
            }
        )
    }
}

@Serializable
data class OduUciAntennaModePayload(
    val values: OduAntennaModeValues? = null
)

@Serializable
data class OduAntennaModeValues(
    @SerialName("as_mode") val asMode: String? = null
)

@Serializable
data class OduUciWatchdogPayload(
    val values: OduWatchdogValues? = null
)

@Serializable
data class OduWatchdogValues(
    val enable: String? = null,
    val url: String? = null,
    @SerialName("time_gap") val timeGap: String? = null,
    @SerialName("ping_times") val pingTimes: String? = null
)

@Serializable
data class OduUciRebootSchedulePayload(
    val values: OduRebootScheduleValues? = null
)

@Serializable
data class OduRebootScheduleValues(
    @SerialName("reboot_schedule_enable") val rebootScheduleEnable: String? = null,
    @SerialName("reboot_schedule_mode") val rebootScheduleMode: String? = null,
    @SerialName("reboot_dow") val rebootDow: String? = null,
    @SerialName("reboot_dod") val rebootDod: String? = null,
    @SerialName("reboot_hour1") val rebootHour1: String? = null,
    @SerialName("reboot_min1") val rebootMin1: String? = null,
    @SerialName("reboot_hour2") val rebootHour2: String? = null,
    @SerialName("reboot_min2") val rebootMin2: String? = null
)

@Serializable
data class OduWwanIfacePayload(
    @SerialName("connect_status") val connectStatus: String? = null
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
    val antennaMode: OduAntennaModeValues? = null,
    val watchdog: OduWatchdogValues? = null,
    val wwanIface: OduWwanIfacePayload? = null,
    val rebootSchedule: OduRebootScheduleValues? = null,
    val isLoggedIn: Boolean = false
)

@Immutable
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
    val nrCaDetails: String = "-",
    val nrNeighborCells: String = "-",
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
    val memTotalKb: Long? = null,
    val memAvailableKb: Long? = null,
    val flashSizeKb: Long? = null,
    val flashUsedKb: Long? = null,
    val flashUsePercent: String? = null,
    val antennaMode: String? = null,
    val wwanConnectStatus: String? = null,
    val rebootScheduleEnabled: Boolean = false,
    val rebootScheduleMode: String? = null,
    val rebootScheduleDow: String? = null,
    val rebootScheduleHour: String? = null,
    val rebootScheduleMin: String? = null,
    val powerOnOffEnabled: Boolean = false,
    val powerOnHour: String? = null,
    val powerOnMin: String? = null,
    val powerOffHour: String? = null,
    val powerOffMin: String? = null,
    val watchdogEnabled: Boolean = false,
    val watchdogUrl: String? = null,
    val watchdogTimeGapSec: Int? = null,
    val watchdogPingTimes: Int? = null,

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
