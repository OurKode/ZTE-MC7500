package com.example.odumonitor.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesFormatterTest {

    @Test
    fun formatsHeadingsBulletsBoldCodeAndLinksWithoutRawMarkdown() {
        val raw = "### Added\r\n" +
            "- **In-app OTA**: checks [GitHub Releases](https://github.com/OurKode/ZTE-MC7500) using `SHA-256`.\r\n" +
            "\r\n" +
            "### Fixed\r\n" +
            "* **5G NSA lock**: sends `nr5g_band` and `nr5g_type`."

        val plain = ReleaseNotesFormatter.toPlainText(raw)
        assertFalse("Should not contain raw ###", plain.contains("###"))
        assertFalse("Should not contain raw **", plain.contains("**"))
        assertFalse("Should not contain backticks", plain.contains("`"))
        assertFalse("Should not contain raw link URL", plain.contains("https://"))

        assertTrue(plain.contains("Added"))
        assertTrue(plain.contains("\u2022 In-app OTA: checks GitHub Releases using SHA-256."))
        assertTrue(plain.contains("Fixed"))
        assertTrue(plain.contains("\u2022 5G NSA lock: sends nr5g_band and nr5g_type."))

        val blocks = ReleaseNotesFormatter.parse(raw)
        assertEquals(true, blocks.first().isHeading)
        assertEquals("Added", blocks.first().segments.first().text)
        assertTrue(blocks[1].segments.any { it.bold && it.text == "In-app OTA" })
        assertTrue(blocks[1].segments.any { it.code && it.text == "SHA-256" })
    }
}
