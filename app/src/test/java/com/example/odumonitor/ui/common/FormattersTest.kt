package com.example.odumonitor.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun formatBytesDetailed_handlesZeroMbGbAndTb() {
        assertEquals("0 B", formatBytesDetailed(0L))
        assertEquals("512.0 MB", formatBytesDetailed(512L * 1024 * 1024))
        assertEquals("14.52 GB", formatBytesDetailed((14.52 * 1024 * 1024 * 1024).toLong()))
        assertEquals("1.12 TB (1,147 GB)", formatBytesDetailed(1_231_581_839_360L))
    }
}
