package com.example.odumonitor.data.remote

import com.example.odumonitor.data.local.CertificatePinChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.cert.CertificateException

/**
 * The router certificate is self-signed, so pinning replaces chain validation. These
 * tests cover the decision that decides whether a TLS handshake is allowed.
 */
class CertificatePinVerifierTest {

    private class FakePins(
        initial: Map<String, String> = emptyMap()
    ) : CertificatePinChecker {
        val pins = initial.toMutableMap()

        override fun pinFor(host: String): String? = pins[host]

        override fun storePin(host: String, fingerprint: String) {
            pins[host] = fingerprint
        }

        override fun hasPins(): Boolean = pins.isNotEmpty()

        override fun anyPinMatches(fingerprint: String): Boolean =
            pins.values.any { it.equals(fingerprint, ignoreCase = true) }
    }

    @Test
    fun firstContact_storesPinAndAccepts() {
        val pins = FakePins()

        CertificatePinVerifier.verify(pins, "192.168.254.1", "aa11")

        assertEquals("aa11", pins.pinFor("192.168.254.1"))
    }

    @Test
    fun sameCertificate_isAcceptedOnLaterConnections() {
        val pins = FakePins(mapOf("192.168.254.1" to "aa11"))

        CertificatePinVerifier.verify(pins, "192.168.254.1", "AA11")
    }

    @Test
    fun changedCertificate_isRejected() {
        val pins = FakePins(mapOf("192.168.254.1" to "aa11"))

        assertThrows(CertificateException::class.java) {
            CertificatePinVerifier.verify(pins, "192.168.254.1", "bb22")
        }
    }

    @Test
    fun unknownHostWithoutPins_isAcceptedOnce() {
        val pins = FakePins()

        CertificatePinVerifier.verify(pins, host = null, fingerprint = "aa11")

        assertTrue(pins.pins.isEmpty())
    }

    @Test
    fun unknownHostWithMatchingPin_isAccepted() {
        val pins = FakePins(mapOf("192.168.254.1" to "aa11"))

        CertificatePinVerifier.verify(pins, host = null, fingerprint = "aa11")
    }

    @Test
    fun unknownHostWithUnpinnedCertificate_isRejected() {
        val pins = FakePins(mapOf("192.168.254.1" to "aa11"))

        assertThrows(CertificateException::class.java) {
            CertificatePinVerifier.verify(pins, host = null, fingerprint = "bb22")
        }
    }

    @Test
    fun sha256Hex_isLowercaseHexOfDigest() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            RouterTrustManager.sha256Hex(ByteArray(0))
        )
    }
}
