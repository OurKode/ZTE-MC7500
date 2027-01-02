package com.example.odumonitor.data.remote

import kotlinx.coroutines.sync.Mutex
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.EOFException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLException

/**
 * Shared process-wide router session state so the dashboard and foreground service
 * reuse one login instead of invalidating each other's ubus session.
 */
internal object RouterSessionState {
    const val DEFAULT_HOST = "192.168.254.1"
    const val ZERO_TOKEN = "00000000000000000000000000000000"
    private const val REAUTH_COOLDOWN_MS = 60_000L

    @Volatile
    var sessionToken: String = ZERO_TOKEN

    @Volatile
    var sessionHost: String? = null

    @Volatile
    var isCurrentlyLoggedIn: Boolean = false

    @Volatile
    var isDeveloperElevated: Boolean = false

    val loginMutex = Mutex()
    val activeWriteCommands = AtomicInteger(0)

    @Volatile
    var lastReauthAtMs = 0L

    @Volatile
    var authBlockedBadCredentials: Boolean = false

    @Volatile
    var nextAuthAllowedAtMs: Long = 0L

    @Volatile
    private var consecutiveAuthFailures: Int = 0

    fun inReauthCooldown(): Boolean =
        System.currentTimeMillis() - lastReauthAtMs < REAUTH_COOLDOWN_MS

    fun canAttemptAutoAuth(): Boolean =
        !authBlockedBadCredentials && System.currentTimeMillis() >= nextAuthAllowedAtMs

    fun recordTransientAuthFailure() {
        consecutiveAuthFailures++
        val backoffMs = when (consecutiveAuthFailures) {
            1 -> 5_000L
            2 -> 15_000L
            3 -> 30_000L
            else -> 60_000L
        }
        nextAuthAllowedAtMs = System.currentTimeMillis() + backoffMs
    }

    fun resetAuthFailureState() {
        authBlockedBadCredentials = false
        nextAuthAllowedAtMs = 0L
        consecutiveAuthFailures = 0
    }

    fun clearReauthCooldown() {
        lastReauthAtMs = 0L
        resetAuthFailureState()
    }

    fun resetSessionLocked() {
        sessionToken = ZERO_TOKEN
        sessionHost = null
        isCurrentlyLoggedIn = false
        isDeveloperElevated = false
        RouterHttpClient.sharedCookieJar.clear()
        RouterTelemetryCache.clearMeta()
    }

    fun sanitizeHost(rawHost: String): String {
        val trimmed = rawHost.trim()
        if (trimmed.isEmpty()) return DEFAULT_HOST
        val withoutScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
            else -> trimmed
        }
        val authority = withoutScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .trim()
        if (authority.isEmpty()) return DEFAULT_HOST
        require(
            !authority.contains('@') &&
                !authority.contains('\\') &&
                authority.none { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }
        ) { "Invalid router host" }

        val candidate = if (
            authority.contains(':') &&
            !authority.startsWith('[') &&
            authority.count { it == ':' } > 1
        ) {
            "[$authority]"
        } else {
            authority
        }
        val parsed = "https://$candidate".toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid router host")
        if (parsed.host.isBlank()) throw IllegalArgumentException("Invalid router host")
        return candidate
    }

    fun isTransportOrTlsFailure(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            cause is SocketTimeoutException ||
                cause is ConnectException ||
                cause is NoRouteToHostException ||
                cause is UnknownHostException ||
                cause is SSLException ||
                cause is CertificateException
        }
    }

    fun isPostSendRestartDisconnect(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            when (cause) {
                is EOFException -> true
                is SocketTimeoutException -> {
                    val msg = cause.message.orEmpty()
                    !msg.contains("failed to connect", ignoreCase = true) &&
                        !msg.contains("connect timed out", ignoreCase = true)
                }
                is SocketException -> {
                    val msg = cause.message.orEmpty()
                    msg.contains("reset", ignoreCase = true) ||
                        msg.contains("closed", ignoreCase = true) ||
                        msg.contains("broken pipe", ignoreCase = true)
                }
                else -> false
            }
        }
    }
}
