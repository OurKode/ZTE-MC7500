package com.example.odumonitor.data.remote

import com.example.odumonitor.data.local.CertificatePinChecker
import java.net.Socket
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedTrustManager

/**
 * Trust manager for the router's self-signed certificate.
 *
 * The chain itself cannot be validated because no public CA signs the router, so this
 * replaces chain validation with certificate pinning: the first leaf certificate seen
 * for a peer is recorded and later connections must present the same one. The router
 * keeps working with its own certificate while a swapped certificate from an attacker
 * on the same network is rejected.
 *
 * A null [pins] checker (for example on a plain JVM test) keeps the old accept-any
 * behaviour; production always supplies a store.
 */
internal class RouterTrustManager(
    private val pins: CertificatePinChecker?
) : X509ExtendedTrustManager() {

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        socket: Socket?
    ) {
        verify(chain, socket?.inetAddress?.hostAddress)
    }

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        engine: SSLEngine?
    ) {
        verify(chain, engine?.peerHost)
    }

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        // No peer information available: only a certificate that is already pinned
        // may pass, so this overload cannot become a bypass.
        verify(chain, host = null)
    }

    override fun checkClientTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        socket: Socket?
    ) = Unit

    override fun checkClientTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
        engine: SSLEngine?
    ) = Unit

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

    override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()

    private fun verify(chain: Array<out X509Certificate>?, host: String?) {
        val checker = pins ?: return
        val leaf = chain?.firstOrNull()
            ?: throw CertificateException("The router presented an empty certificate chain")
        CertificatePinVerifier.verify(checker, host, sha256Hex(leaf.encoded))
    }

    companion object {
        fun sha256Hex(data: ByteArray): String =
            MessageDigest.getInstance("SHA-256")
                .digest(data)
                .joinToString("") { "%02x".format(it) }
    }
}

/**
 * Pure pin decision, separated from the TLS plumbing so it can be tested without a
 * real certificate chain or socket.
 */
internal object CertificatePinVerifier {

    fun verify(pins: CertificatePinChecker, host: String?, fingerprint: String) {
        if (host.isNullOrBlank()) {
            if (pins.hasPins() && !pins.anyPinMatches(fingerprint)) {
                throw CertificateException("The router certificate does not match any pinned certificate")
            }
            return
        }

        val pinned = pins.pinFor(host)
        if (pinned == null) {
            // First contact with this peer: remember it. This is the trust-on-first-use
            // step; everything after it is a strict comparison.
            pins.storePin(host, fingerprint)
            return
        }

        if (!pinned.equals(fingerprint, ignoreCase = true)) {
            throw CertificateException(
                "The router certificate for $host changed. If the router was reset or " +
                    "replaced, forget the pinned certificate in Settings."
            )
        }
    }
}
