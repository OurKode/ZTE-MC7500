package com.example.odumonitor.data.local

import android.content.Context

/**
 * Trust-on-first-use (TOFU) certificate pins keyed by peer socket address.
 * Any later certificate change is rejected until cleared by the user.
 */
class CertificatePinStore(context: Context) : CertificatePinChecker {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    @Synchronized
    override fun pinFor(host: String): String? = prefs.getString(key(host), null)

    @Synchronized
    override fun storePin(host: String, fingerprint: String) {
        prefs.edit().putString(key(host), fingerprint.lowercase()).apply()
    }

    @Synchronized
    override fun hasPins(): Boolean =
        prefs.all.keys.any { it.startsWith(KEY_PREFIX) }

    @Synchronized
    override fun anyPinMatches(fingerprint: String): Boolean =
        prefs.all.entries.any { (name, value) ->
            name.startsWith(KEY_PREFIX) &&
                (value as? String)?.equals(fingerprint, ignoreCase = true) == true
        }

    @Synchronized
    fun forget(host: String) {
        prefs.edit().remove(key(host)).apply()
    }

    @Synchronized
    fun forgetAll() {
        prefs.edit().clear().apply()
    }

    private fun key(host: String) = KEY_PREFIX + host.trim().lowercase()

    private companion object {
        const val PREF_NAME = "router_certificate_pins"
        const val KEY_PREFIX = "pin_"
    }
}

interface CertificatePinChecker {
    fun pinFor(host: String): String?
    fun storePin(host: String, fingerprint: String)
    fun hasPins(): Boolean
    fun anyPinMatches(fingerprint: String): Boolean
}
