package com.example.odumonitor.ui.odu

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.UnknownHostException

val WATCHDOG_HOST_PRESETS: List<String> = listOf(
    "1.1.1.1",
    "8.8.8.8",
    "9.9.9.9",
    "google.com"
)

enum class WatchdogHostError {
    EMPTY,
    HAS_SCHEME_OR_PATH,
    INVALID_CHARS,
    INVALID_IPV4,
    INVALID_HOSTNAME
}

sealed interface WatchdogHostProbeResult {
    data object Reachable : WatchdogHostProbeResult
    data class ResolvedNoPingReply(val ip: String) : WatchdogHostProbeResult
    data object Unresolvable : WatchdogHostProbeResult
    data class Invalid(val error: WatchdogHostError) : WatchdogHostProbeResult
}

private val ALLOWED_HOST_CHARS = Regex("^[A-Za-z0-9.-]+$")
private val DIGITS_AND_DOTS = Regex("^[0-9.]+$")
private val TLD_PATTERN = Regex("^[A-Za-z]{2,63}$")

/** Validates an IPv4 address or FQDN hostname for the ODU ping watchdog. */
fun validateWatchdogHost(raw: String): WatchdogHostError? {
    val host = raw.trim()
    if (host.isEmpty()) return WatchdogHostError.EMPTY
    if (host.contains("://") ||
        host.contains('/') ||
        host.contains('\\') ||
        host.contains('?') ||
        host.contains('#') ||
        host.contains(':') ||
        host.any(Char::isWhitespace)
    ) {
        return WatchdogHostError.HAS_SCHEME_OR_PATH
    }
    if (!ALLOWED_HOST_CHARS.matches(host)) {
        return WatchdogHostError.INVALID_CHARS
    }
    if (DIGITS_AND_DOTS.matches(host)) {
        val parts = host.split('.')
        if (parts.size != 4) return WatchdogHostError.INVALID_IPV4
        val validOctets = parts.all { octet ->
            if (octet.isEmpty() || octet.length > 3) return@all false
            if (octet.length > 1 && octet.startsWith('0')) return@all false
            val num = octet.toIntOrNull() ?: return@all false
            num in 0..255
        }
        return if (validOctets) null else WatchdogHostError.INVALID_IPV4
    }

    if (host.length > 253 || host.startsWith('.') || host.endsWith('.') || host.contains("..")) {
        return WatchdogHostError.INVALID_HOSTNAME
    }
    val labels = host.split('.')
    if (labels.size < 2) return WatchdogHostError.INVALID_HOSTNAME
    if (!TLD_PATTERN.matches(labels.last())) return WatchdogHostError.INVALID_HOSTNAME
    val validLabels = labels.all { label ->
        label.length in 1..63 && !label.startsWith('-') && !label.endsWith('-')
    }
    return if (validLabels) null else WatchdogHostError.INVALID_HOSTNAME
}

/**
 * Checks host DNS resolution and ICMP reachability from the Android device.
 * Note: routers on strict ISP networks may still resolve/ping differently from the phone.
 */
suspend fun probeWatchdogHost(
    raw: String,
    timeoutMs: Int = 2_000
): WatchdogHostProbeResult = withContext(Dispatchers.IO) {
    val validationError = validateWatchdogHost(raw)
    if (validationError != null) {
        return@withContext WatchdogHostProbeResult.Invalid(validationError)
    }
    val host = raw.trim()
    val address = try {
        InetAddress.getByName(host)
    } catch (e: CancellationException) {
        throw e
    } catch (_: UnknownHostException) {
        return@withContext WatchdogHostProbeResult.Unresolvable
    } catch (_: Exception) {
        return@withContext WatchdogHostProbeResult.Unresolvable
    }
    val reachable = runCatching { address.isReachable(timeoutMs) }.getOrDefault(false)
    if (reachable) {
        WatchdogHostProbeResult.Reachable
    } else {
        WatchdogHostProbeResult.ResolvedNoPingReply(address.hostAddress ?: host)
    }
}
