package com.example.odumonitor.data.local

/** Pure predicate for one-time migration from legacy plaintext preferences. */
internal object CredentialMigration {

    /** Includes host/username so users without a saved password still keep their router config. */
    fun hasLegacyValues(
        host: String?,
        username: String?,
        password: String?,
        loginEnabled: Boolean?
    ): Boolean = host != null || username != null || password != null || loginEnabled != null
}
