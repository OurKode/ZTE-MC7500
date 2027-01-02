package com.example.odumonitor.data.remote

import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

class ErrorMessageMapperTest {

    @Test
    fun `maps SocketTimeoutException to timeout message`() {
        val msg = ErrorMessageMapper.toUserMessage(null, SocketTimeoutException("connect timed out"))
        assertTrue(msg.contains("too long to respond"))
    }

    @Test
    fun `maps ConnectException and UnknownHostException to unreachable message`() {
        val connMsg = ErrorMessageMapper.toUserMessage(null, ConnectException("ECONNREFUSED"))
        val hostMsg = ErrorMessageMapper.toUserMessage(null, UnknownHostException("192.168.254.1"))
        assertTrue(connMsg.contains("Cannot reach the router"))
        assertTrue(hostMsg.contains("Cannot reach the router"))
    }

    @Test
    fun `maps wrapped CertificateException to certificate changed hint`() {
        val wrapped = SSLHandshakeException("Handshake failed").apply {
            initCause(CertificateException("The router certificate does not match any pinned certificate"))
        }
        val msg = ErrorMessageMapper.toUserMessage(null, wrapped)
        assertTrue(msg.contains("Forget pinned certificate"))
    }

    @Test
    fun `maps generic SSLException to HTTPS failure message`() {
        val msg = ErrorMessageMapper.toUserMessage(null, SSLException("Protocol error"))
        assertTrue(msg.contains("HTTPS"))
    }

    @Test
    fun `maps -32002 and HTTP errors to friendly messages`() {
        val deniedMsg = ErrorMessageMapper.toUserMessage(null, IOException("Access denied (-32002)"))
        val httpMsg = ErrorMessageMapper.toUserMessage(null, IOException("HTTP error 500"))
        assertTrue(deniedMsg.contains("denied access"))
        assertTrue(httpMsg.contains("server error"))
    }

    @Test
    fun `maps raw salt error to friendly login handshake message`() {
        val msg = ErrorMessageMapper.toUserMessage(null, IOException("The router did not return zte_web_sault."))
        assertTrue(msg.contains("Could not start login"))
    }

    @Test
    fun `maps SerializationException to unexpected response`() {
        val msg = ErrorMessageMapper.toUserMessage(null, SerializationException("Unexpected JSON token"))
        assertTrue(msg.contains("unexpected response"))
    }

    @Test
    fun `preserves already friendly lockout message`() {
        val lockout = "Router login is temporarily locked. Try again in 45 seconds."
        assertEquals(lockout, ErrorMessageMapper.toUserMessage(null, IOException(lockout)))
    }

    @Test
    fun `preserves localized typed API exceptions without English matching`() {
        val idUserFacing = "Kata sandi router belum dikonfigurasi."
        val idBadCreds = "Kredensial salah (kode respons router 3)."
        val idLocked = "Login router terkunci sementara. Coba lagi dalam 30 detik."

        assertEquals(
            idUserFacing,
            ErrorMessageMapper.toUserMessage(null, OduApiService.UserFacingApiException(idUserFacing))
        )
        assertEquals(
            idBadCreds,
            ErrorMessageMapper.toUserMessage(null, OduApiService.BadCredentialsException(idBadCreds))
        )
        assertEquals(
            idLocked,
            ErrorMessageMapper.toUserMessage(null, OduApiService.LoginLockedException(30, idLocked))
        )
    }
}
