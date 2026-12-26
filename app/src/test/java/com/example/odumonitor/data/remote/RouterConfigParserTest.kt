package com.example.odumonitor.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterConfigParserTest {

    @Test
    fun `parseDevicePath extracts safe relative path and rejects traversal`() {
        assertEquals("cpe/MC8830", RouterConfigParser.parseDevicePath("""var e={DEVICE:"cpe/MC8830",HAS_WIFI:!0}"""))
        assertNull(RouterConfigParser.parseDevicePath("""var e={DEVICE:"../etc/passwd"}"""))
        assertNull(RouterConfigParser.parseDevicePath("""var e={DEVICE:"/abs/path"}"""))
        assertNull(RouterConfigParser.parseDevicePath("""var e={DEVICE:"cpe\\MC8830"}"""))
    }

    @Test
    fun `parseBandCapabilities parses integer and quoted arrays`() {
        val mc8830 = """
            define(function(){return{
              FREQUENCY_TYPE_4G:[3,5],
              FREQUENCY_TYPE_SA:[40,41],
              FREQUENCY_TYPE_NSA:[40,41]
            }});
        """.trimIndent()
        val parsed = RouterConfigParser.parseBandCapabilities(mc8830)
        assertEquals(listOf(3, 5), parsed.lte4gBands)
        assertEquals(listOf(40, 41), parsed.nr5gSaBands)
        assertEquals(listOf(40, 41), parsed.nr5gNsaBands)
        assertEquals(listOf(40, 41), parsed.effective5gBands)
        assertTrue(parsed.isPopulated)

        val quoted = """{FREQUENCY_TYPE_4G:["B8","3","3","b1"],FREQUENCY_TYPE_SA:["n41","40"]}"""
        val parsedQuoted = RouterConfigParser.parseBandCapabilities(quoted)
        assertEquals(listOf(1, 3, 8), parsedQuoted.lte4gBands)
        assertEquals(listOf(40, 41), parsedQuoted.nr5gSaBands)
    }

    @Test
    fun `merge prefers non-empty override and falls back to base`() {
        val base = RouterBandCapabilities(
            lte4gBands = listOf(1, 3, 5),
            nr5gSaBands = listOf(40, 41, 78),
            nr5gNsaBands = emptyList()
        )
        val override = RouterBandCapabilities(
            lte4gBands = listOf(3, 5),
            nr5gSaBands = emptyList(),
            nr5gNsaBands = listOf(40, 41)
        )
        val merged = RouterConfigParser.merge(base, override)
        assertEquals(listOf(3, 5), merged.lte4gBands)
        assertEquals(listOf(40, 41, 78), merged.nr5gSaBands)
        assertEquals(listOf(40, 41), merged.nr5gNsaBands)
    }
}
