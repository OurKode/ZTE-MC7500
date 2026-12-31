package com.example.odumonitor.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Request bodies for the zte_nwinfo_api, zwrt_data, zwrt_router.api, and
 * zwrt_mc.device.manager write methods, kept as pure functions so exact key
 * names can be asserted in unit tests. Payloads match the MC7500 (MC8830
 * firmware) web UI (service_rpc.js / developer_options.js).
 */
object UbusPayloads {

    val ANTENNA_MODES = listOf("auto", "front_directional", "rear_directional", "omni")

    /** nwinfo_set_netselect: bearer mode identifier as a string. */
    fun networkSelect(mode: String): String = """{"net_select":"$mode"}"""

    /**
     * nwinfo_set_lte_ext_band: comma-separated LTE band numbers (e.g. "1,3,8,40").
     * Verified on MC7500 developer_options.js (nwinfo_set_gwl_bandlock is not exposed).
     */
    fun lock4gBands(bandsCommaSeparated: String): String =
        """{"lte_band":"$bandsCommaSeparated"}"""

    /**
     * nwinfo_set_sa_bandlock: comma-separated 5G NR SA band numbers (e.g. "1,3,28,40,78").
     * Verified on MC7500 developer_options.js (nwinfo_set_nrbandlock is not exposed).
     */
    fun lock5gBands(bandsCommaSeparated: String): String =
        """{"nr5g_sa_band_lock":"$bandsCommaSeparated"}"""

    /**
     * nwinfo_set_sa_bandlock (NSA): comma-separated 5G NR NSA band numbers with nr5g_type="1".
     * Verified directly from MC7500 developer_options.js (`saveNr5gNsa` -> `setNr5gSaOrNsaBandSelect`).
     */
    fun lock5gNsaBands(bandsCommaSeparated: String): String =
        """{"nr5g_band":"$bandsCommaSeparated","nr5g_type":"1"}"""

    /** nwinfo_lock_lte_cell: PCI and EARFCN as strings plus source_module. Zero means unlock. */
    fun lock4gCell(pci: Int, earfcn: Int): String =
        """{"lock_lte_pci":"$pci","lock_lte_earfcn":"$earfcn","source_module":"web"}"""

    /**
     * nwinfo_lock_nr_cell: the firmware accepts lock_nr_pci / lock_nr_earfcn /
     * lock_nr_cell_band as strings plus source_module. Zero means unlock.
     */
    fun lock5gCell(pci: Int, earfcn: Int, band: Int): String =
        """{"lock_nr_pci":"$pci","lock_nr_earfcn":"$earfcn","lock_nr_cell_band":"$band","source_module":"web"}"""

    /**
     * nwinfo_reset_band_cell_setting: clears all band and cell locks in one call.
     * Verified in MC7500 service_rpc.js (`setNetworkUnlock` + `network_unlock_confirm`).
     */
    fun resetBandAndCellSettings(): String = "{}"

    /**
     * nwinfo_set_odu_as_mode: switches ODU antenna mode (debugging; resets on reboot).
     */
    fun setAntennaMode(mode: String): String {
        require(mode in ANTENNA_MODES) { "Unsupported antenna mode: $mode" }
        return """{"odu_as_mode":"$mode"}"""
    }

    /** zwrt_data / set_wwaniface: bring cellular data session up (true) or down (false). */
    fun setWwanEnabled(enabled: Boolean): String =
        """{"source_module":"web","cid":1,"enable":${if (enabled) 1 else 0}}"""

    /** zwrt_mc.device.manager / device_reboot & device_poweroff. */
    fun devicePowerAction(): String = """{"moduleName":"web"}"""

    /** zwrt_router.api / router_set_watchdog. */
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

    /** zwrt_mc.device.manager / set_device_info: wraps key/value map under deviceInfoList. */
    fun setDeviceInfo(fields: Map<String, String>): String {
        val inner = JsonObject(fields.mapValues { JsonPrimitive(it.value) })
        return buildJsonObject {
            put("deviceInfoList", inner)
        }.toString()
    }
}
