package com.example.odumonitor.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Pure builders for MC7500 (MC8830 firmware) ubus write payloads. Exact key names and
 * value types match `service_rpc.js` and `developer_options.js`.
 */
object UbusPayloads {

    val ANTENNA_MODES = listOf("auto", "front_directional", "rear_directional", "omni")

    fun networkSelect(mode: String): String =
        buildJsonObject { put("net_select", mode) }.toString()

    // MC7500 firmware does not expose nwinfo_set_gwl_bandlock.
    fun lock4gBands(bandsCommaSeparated: String): String =
        buildJsonObject { put("lte_band", bandsCommaSeparated) }.toString()

    // MC7500 firmware does not expose nwinfo_set_nrbandlock.
    fun lock5gBands(bandsCommaSeparated: String): String =
        buildJsonObject { put("nr5g_sa_band_lock", bandsCommaSeparated) }.toString()

    fun lock5gNsaBands(bandsCommaSeparated: String): String =
        buildJsonObject {
            put("nr5g_band", bandsCommaSeparated)
            put("nr5g_type", "1")
        }.toString()

    /** Zero values unlock the cell. */
    fun lock4gCell(pci: Int, earfcn: Int): String =
        buildJsonObject {
            put("lock_lte_pci", pci.toString())
            put("lock_lte_earfcn", earfcn.toString())
            put("source_module", "web")
        }.toString()

    /** Zero values unlock the cell. */
    fun lock5gCell(pci: Int, earfcn: Int, band: Int): String =
        buildJsonObject {
            put("lock_nr_pci", pci.toString())
            put("lock_nr_earfcn", earfcn.toString())
            put("lock_nr_cell_band", band.toString())
            put("source_module", "web")
        }.toString()

    fun resetBandAndCellSettings(): String = "{}"

    fun setAntennaMode(mode: String): String {
        require(mode in ANTENNA_MODES) { "Unsupported antenna mode: $mode" }
        return buildJsonObject { put("odu_as_mode", mode) }.toString()
    }

    fun setWwanEnabled(enabled: Boolean): String =
        buildJsonObject {
            put("source_module", "web")
            put("cid", 1)
            put("enable", if (enabled) 1 else 0)
        }.toString()

    fun devicePowerAction(): String =
        buildJsonObject { put("moduleName", "web") }.toString()

    fun setWatchdog(
        enabled: Boolean,
        url: String = "",
        pingTimes: Int = 3,
        timeGapSec: Int = 60
    ): String = buildJsonObject {
        put("enable", if (enabled) 1 else 0)
        if (enabled) {
            put("url", url.trim())
            put("ping_times", pingTimes.coerceAtLeast(1))
            put("time_gap", timeGapSec.coerceAtLeast(10))
        }
    }.toString()

    fun setDeviceInfo(fields: Map<String, String>): String {
        val inner = JsonObject(fields.mapValues { JsonPrimitive(it.value) })
        return buildJsonObject {
            put("deviceInfoList", inner)
        }.toString()
    }
}
