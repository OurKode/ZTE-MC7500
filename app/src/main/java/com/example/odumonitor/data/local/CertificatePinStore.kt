package com.example.odumonitor.data.local

import android.content.Context

/**
 * Trust-on-first-use certificate pins for the router.
 *
 * The router ships a self-signed certificate, so a public trust chain cannot be
 * validated. Instead the first certificate seen for a peer is remembered and every
 * later connection must present the same one. A different certificate is treated as
 * a possible man-in-the-middle, not as a routine renewal.
 *
 * Pins are keyed by the peer address used for the TLS socket, so they survive a
 * change to the configured host name and are kept per router.
 */
class CertificatePinStore(context: Context) : CertificatePinChecker {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    override fun pinFor(host: String): String? = prefs.getString(key(host), null)

    override fun storePin(host: String, fingerprint: String) {
        prefs.edit().putString(key(host), fingerprint.lowercase()).apply()
    }

    override fun hasPins(): Boolean =
        prefs.all.keys.any { it.startsWith(KEY_PREFIX) }

    override fun anyPinMatches(fingerprint: String): Boolean =
        prefs.all.entries.any { (name, value) ->
            name.startsWith(KEY_PREFIX) &&
                (value as? String)?.equals(fingerprint, ignoreCase = true) == true
        }

    fun forget(host: String) {
        prefs.edit().remove(key(host)).apply()
    }

    fun forgetAll() {
        prefs.edit().clear().apply()
    }

    private fun key(host: String) = KEY_PREFIX + host.trim().lowercase()

    private companion object {
        const val PREF_NAME = "router_certificate_pins"
        const val KEY_PREFIX = "pin_"
    }
}

/**
 * Storage the trust manager needs. Kept separate from [CertificatePinStore] so the
 * pinning decision can be unit tested on the JVM without Android preferences.
 */
interface CertificatePinChecker {
    fun pinFor(host: String): String?
    fun storePin(host: String, fingerprint: String)
    fun hasPins(): Boolean
    fun anyPinMatches(fingerprint: String): Boolean
}
