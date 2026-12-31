package com.example.odumonitor.ui.odu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchdogHostValidatorTest {

    @Test
    fun validIpv4AndHostnames_pass() {
        assertNull(validateWatchdogHost("1.1.1.1"))
        assertNull(validateWatchdogHost("8.8.8.8"))
        assertNull(validateWatchdogHost("  9.9.9.9  "))
        assertNull(validateWatchdogHost("192.168.1.1"))
        assertNull(validateWatchdogHost("google.com"))
        assertNull(validateWatchdogHost("connectivitycheck.gstatic.com"))
        assertNull(validateWatchdogHost("dns-1.example.co.id"))
    }

    @Test
    fun invalidInputs_returnSpecificErrors() {
        assertEquals(WatchdogHostError.EMPTY, validateWatchdogHost("   "))
        assertEquals(WatchdogHostError.HAS_SCHEME_OR_PATH, validateWatchdogHost("https://google.com"))
        assertEquals(WatchdogHostError.HAS_SCHEME_OR_PATH, validateWatchdogHost("8.8.8.8/ping"))
        assertEquals(WatchdogHostError.HAS_SCHEME_OR_PATH, validateWatchdogHost("8.8.8.8:53"))
        assertEquals(WatchdogHostError.HAS_SCHEME_OR_PATH, validateWatchdogHost("8.8.8.8 extra"))
        assertEquals(WatchdogHostError.HAS_SCHEME_OR_PATH, validateWatchdogHost("2606:4700:4700::1111"))
        assertEquals(WatchdogHostError.INVALID_CHARS, validateWatchdogHost("bad_host.com"))
        assertEquals(WatchdogHostError.INVALID_IPV4, validateWatchdogHost("999.999.999.999"))
        assertEquals(WatchdogHostError.INVALID_IPV4, validateWatchdogHost("1.2.3"))
        assertEquals(WatchdogHostError.INVALID_IPV4, validateWatchdogHost("01.2.3.4"))
        assertEquals(WatchdogHostError.INVALID_HOSTNAME, validateWatchdogHost("asalaja"))
        assertEquals(WatchdogHostError.INVALID_HOSTNAME, validateWatchdogHost("-bad.com"))
        assertEquals(WatchdogHostError.INVALID_HOSTNAME, validateWatchdogHost("bad..com"))
        assertEquals(WatchdogHostError.INVALID_HOSTNAME, validateWatchdogHost("foo.123"))
    }
}
