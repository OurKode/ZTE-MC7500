package com.example.odumonitor.data.remote

import com.example.odumonitor.data.local.CertificatePinChecker
import java.net.Socket
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedTrustManager

/**
 * Replaces CA chain validation with trust-on-first-use (TOFU) leaf certificate pinning
 * for the router's self-signed certificate. Passing null [pins] is allowed only for
 * plain JVM tests; production always supplies a persistent pin store.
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

/** Pure TOFU pin verification logic decoupled from TLS sockets for JVM unit tests. */
internal object CertificatePinVerifier {
    private val tofuLock = Any()

    fun verify(pins: CertificatePinChecker, host: String?, fingerprint: String) {
        if (host.isNullOrBlank()) {
            if (!pins.hasPins()) {
                throw CertificateException("Cannot verify router certificate without peer host")
            }
            if (!pins.anyPinMatches(fingerprint)) {
                throw CertificateException("The router certificate does not match any pinned certificate")
            }
            return
        }

        // Serialize check-and-store so concurrent first-contact handshakes cannot race.
        synchronized(tofuLock) {
            val pinned = pins.pinFor(host)
            if (pinned == null) {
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
}
