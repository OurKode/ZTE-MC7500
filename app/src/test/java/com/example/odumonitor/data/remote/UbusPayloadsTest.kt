package com.example.odumonitor.data.remote

import com.example.odumonitor.util.FrequencyConverter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** Locks write payload key names and value types to the MC7500 firmware contract. */
class UbusPayloadsTest {

    private fun fields(payload: String) = Json.parseToJsonElement(payload).jsonObject

    @Test
    fun `5g cell lock uses script key names and string values`() {
        val obj = fields(UbusPayloads.lock5gCell(pci = 412, earfcn = 627264, band = 78))

        assertEquals(setOf("lock_nr_pci", "lock_nr_earfcn", "lock_nr_cell_band", "source_module"), obj.keys)
        assertEquals("412", obj.getValue("lock_nr_pci").jsonPrimitive.content)
        assertEquals("627264", obj.getValue("lock_nr_earfcn").jsonPrimitive.content)
        assertEquals("78", obj.getValue("lock_nr_cell_band").jsonPrimitive.content)
        assertEquals("web", obj.getValue("source_module").jsonPrimitive.content)
    }

    @Test
    fun `5g cell unlock sends zeroes on the same payload shape`() {
        val obj = fields(UbusPayloads.lock5gCell(0, 0, 0))

        assertEquals("0", obj.getValue("lock_nr_pci").jsonPrimitive.content)
        assertEquals("0", obj.getValue("lock_nr_earfcn").jsonPrimitive.content)
        assertEquals("0", obj.getValue("lock_nr_cell_band").jsonPrimitive.content)
        assertEquals("web", obj.getValue("source_module").jsonPrimitive.content)
    }

    @Test
    fun `legacy 5g cell keys must not reappear`() {
        val payload = UbusPayloads.lock5gCell(412, 627264, 78)

        listOf("nr5g_CellLockType", "nr5g_pci", "nr5g_arfcn", "nr5g_band", "nr5g_scs").forEach { key ->
            assert(!payload.contains(key)) { "legacy key $key is still present in $payload" }
        }
    }

    @Test
    fun `4g cell lock sends pci and earfcn as strings with source_module`() {
        val obj = fields(UbusPayloads.lock4gCell(pci = 137, earfcn = 1650))

        assertEquals(setOf("lock_lte_pci", "lock_lte_earfcn", "source_module"), obj.keys)
        assertEquals("137", obj.getValue("lock_lte_pci").jsonPrimitive.content)
        assertEquals("1650", obj.getValue("lock_lte_earfcn").jsonPrimitive.content)
        assertEquals("web", obj.getValue("source_module").jsonPrimitive.content)
    }

    @Test
    fun `4g band lock uses MC7500 lte_band CSV key without legacy mask keys`() {
        val payload = UbusPayloads.lock4gBands("1,3,8")
        val obj = fields(payload)

        assertEquals(setOf("lte_band"), obj.keys)
        assertEquals("1,3,8", obj.getValue("lte_band").jsonPrimitive.content)
        listOf("is_gw_band", "gw_band_mask", "is_lte_band", "lte_band_mask").forEach { key ->
            assert(!payload.contains(key)) { "legacy key $key is still present in $payload" }
        }
    }

    @Test
    fun `4g band mask sets one bit per band index`() {
        assertEquals(1L, FrequencyConverter.calculate4gBandMask(listOf(1)))
        assertEquals(4L, FrequencyConverter.calculate4gBandMask(listOf(3)))
        assertEquals(1L or 4L or 128L, FrequencyConverter.calculate4gBandMask(listOf(1, 3, 8)))
        assertEquals(0L, FrequencyConverter.calculate4gBandMask(emptyList()))
    }

    @Test
    fun `4g band mask round trips through the parser`() {
        val bands = listOf(1, 3, 8, 40)
        val mask = FrequencyConverter.calculate4gBandMask(bands)

        assertEquals(bands, FrequencyConverter.parse4gActiveBands(mask).sorted())
    }

    @Test
    fun `5g band lock uses MC7500 nr5g_sa_band_lock key without legacy keys`() {
        val payload = UbusPayloads.lock5gBands("1,3,28,40,78")
        val obj = fields(payload)

        assertEquals(setOf("nr5g_sa_band_lock"), obj.keys)
        assertEquals("1,3,28,40,78", obj.getValue("nr5g_sa_band_lock").jsonPrimitive.content)
        listOf("nr5g_type", "nr5g_band").forEach { key ->
            assert(!payload.contains(key)) { "legacy key $key is still present in $payload" }
        }
    }

    @Test
    fun `5g nsa band lock uses MC7500 nr5g_band and nr5g_type keys`() {
        val payload = UbusPayloads.lock5gNsaBands("1,3,28,40,41")
        val obj = fields(payload)

        assertEquals(setOf("nr5g_band", "nr5g_type"), obj.keys)
        assertEquals("1,3,28,40,41", obj.getValue("nr5g_band").jsonPrimitive.content)
        assertEquals("1", obj.getValue("nr5g_type").jsonPrimitive.content)
        assert(!payload.contains("nr5g_nsa_band_lock")) {
            "read-only netinfo key nr5g_nsa_band_lock must not be used in write payload $payload"
        }
    }

    @Test
    fun `network select sends the mode as a string`() {
        val obj = fields(UbusPayloads.networkSelect("9"))

        assertEquals("9", obj.getValue("net_select").jsonPrimitive.content)
    }

    @Test
    fun `reset band and cell settings sends empty object`() {
        assertEquals("{}", UbusPayloads.resetBandAndCellSettings())
    }

    @Test
    fun `antenna mode accepts verified modes and rejects unknown`() {
        listOf("auto", "front_directional", "rear_directional", "omni").forEach { mode ->
            val obj = fields(UbusPayloads.setAntennaMode(mode))
            assertEquals(mode, obj.getValue("odu_as_mode").jsonPrimitive.content)
        }
        val rejected = runCatching { UbusPayloads.setAntennaMode("invalid") }.isFailure
        assert(rejected) { "Unknown antenna mode must throw" }
    }

    @Test
    fun `wwan enable sends source_module, cid, and numeric enable`() {
        val up = fields(UbusPayloads.setWwanEnabled(true))
        assertEquals("web", up.getValue("source_module").jsonPrimitive.content)
        assertEquals("1", up.getValue("cid").jsonPrimitive.content)
        assertEquals("1", up.getValue("enable").jsonPrimitive.content)

        val down = fields(UbusPayloads.setWwanEnabled(false))
        assertEquals("0", down.getValue("enable").jsonPrimitive.content)
    }

    @Test
    fun `device power action sends web moduleName`() {
        val obj = fields(UbusPayloads.devicePowerAction())
        assertEquals("web", obj.getValue("moduleName").jsonPrimitive.content)
    }

    @Test
    fun `watchdog payload matches service_rpc contract`() {
        val on = fields(UbusPayloads.setWatchdog(true, "8.8.8.8", pingTimes = 3, timeGapSec = 60))
        assertEquals("1", on.getValue("enable").jsonPrimitive.content)
        assertEquals("8.8.8.8", on.getValue("url").jsonPrimitive.content)
        assertEquals("3", on.getValue("ping_times").jsonPrimitive.content)
        assertEquals("60", on.getValue("time_gap").jsonPrimitive.content)

        val off = fields(UbusPayloads.setWatchdog(false, "8.8.8.8"))
        assertEquals(setOf("enable"), off.keys)
        assertEquals("0", off.getValue("enable").jsonPrimitive.content)
    }

    @Test
    fun `setDeviceInfo wraps fields in deviceInfoList`() {
        val obj = fields(UbusPayloads.setDeviceInfo(mapOf("reboot_schedule_enable" to "1", "reboot_hour1" to "4")))
        val inner = obj.getValue("deviceInfoList").jsonObject
        assertEquals("1", inner.getValue("reboot_schedule_enable").jsonPrimitive.content)
        assertEquals("4", inner.getValue("reboot_hour1").jsonPrimitive.content)
    }

    @Test
    fun `network select escapes special JSON characters safely`() {
        val special = "LTE\"\\test\nmode"
        val obj = fields(UbusPayloads.networkSelect(special))
        assertEquals(special, obj.getValue("net_select").jsonPrimitive.content)
    }
}
