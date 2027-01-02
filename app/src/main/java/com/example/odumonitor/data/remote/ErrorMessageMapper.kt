package com.example.odumonitor.data.remote

import android.content.Context
import com.example.odumonitor.R
import kotlinx.serialization.SerializationException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

/** Maps network, TLS, serialization, and router exceptions to user-facing messages. */
object ErrorMessageMapper {

    fun toUserMessage(context: Context?, throwable: Throwable?): String {
        val causes = generateSequence(throwable) { it.cause }.toList()

        val certProblem = causes.any { it is CertificateException } ||
            causes.any {
                it is SSLHandshakeException &&
                    (it.message?.contains("certificate", ignoreCase = true) == true ||
                        it.message?.contains("pin", ignoreCase = true) == true)
            }
        if (certProblem) {
            return text(
                context,
                R.string.err_cert_changed,
                "Router certificate changed. Open Settings and tap \"Forget pinned certificate\"."
            )
        }

        if (causes.any { it is SSLException }) {
            return text(
                context,
                R.string.err_ssl_failed,
                "Secure connection (HTTPS) to the router failed. Check the router address."
            )
        }

        if (causes.any { it is SocketTimeoutException }) {
            return text(
                context,
                R.string.err_timeout,
                "The router took too long to respond. Check your Wi-Fi or LAN connection."
            )
        }

        if (causes.any { it is UnknownHostException || it is ConnectException || it is NoRouteToHostException }) {
            return text(
                context,
                R.string.err_unreachable,
                "Cannot reach the router. Check the router IP and Wi-Fi or LAN link."
            )
        }

        if (causes.any { it is SerializationException }) {
            return text(
                context,
                R.string.err_unexpected_response,
                "Received an unexpected response from the router."
            )
        }

        val typedUserError = causes.firstOrNull {
            it is OduApiService.BadCredentialsException ||
                it is OduApiService.LoginLockedException ||
                it is OduApiService.UserFacingApiException
        }
        if (typedUserError != null && !typedUserError.message.isNullOrBlank()) {
            return typedUserError.message!!
        }

        val rawMsg = throwable?.message.orEmpty()
        if (rawMsg.contains("-32002") || rawMsg.contains("Access denied", ignoreCase = true)) {
            return text(
                context,
                R.string.err_access_denied,
                "Router denied access. Sign in again in Settings, or check if this firmware restricts the command."
            )
        }

        if (rawMsg.contains("HTTP error", ignoreCase = true)) {
            return text(
                context,
                R.string.err_http,
                "The router returned a server error. Try again in a moment."
            )
        }

        if (rawMsg.contains("zte_web_sault", ignoreCase = true) ||
            rawMsg.contains("login salt", ignoreCase = true) ||
            rawMsg.contains("parse the router login", ignoreCase = true)
        ) {
            return text(
                context,
                R.string.err_login_handshake,
                "Could not start login with the router. Check the router address and try again."
            )
        }

        val alreadyFriendly = listOf(
            "temporarily locked",
            "Wrong credentials",
            "No router password",
            "needs a router login",
            "rejected the change",
            "empty response"
        ).any { rawMsg.contains(it, ignoreCase = true) }

        if (alreadyFriendly && rawMsg.isNotBlank()) {
            return rawMsg
        }

        return text(
            context,
            R.string.err_generic,
            "Could not communicate with the router. Check your connection and try again."
        )
    }

    private fun text(context: Context?, resId: Int, fallback: String): String =
        context?.getString(resId) ?: fallback
}
