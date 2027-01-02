package com.example.odumonitor.data.remote

import android.content.Context
import android.util.Log
import com.example.odumonitor.data.local.CertificatePinChecker
import com.example.odumonitor.data.local.CertificatePinStore
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.ProtocolException
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class RouterCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val hostCookies = store.getOrPut(url.host) { ConcurrentHashMap() }
        val now = System.currentTimeMillis()
        for (cookie in cookies) {
            if (cookie.expiresAt < now) {
                hostCookies.remove(cookie.name)
            } else {
                hostCookies[cookie.name] = cookie
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val hostCookies = store[url.host] ?: return emptyList()
        val now = System.currentTimeMillis()
        val active = mutableListOf<Cookie>()
        for ((name, cookie) in hostCookies) {
            if (cookie.expiresAt < now) {
                hostCookies.remove(name)
            } else if (cookie.matches(url)) {
                active.add(cookie)
            }
        }
        return active
    }

    fun clear() {
        store.clear()
    }
}

internal object RouterHttpClient {
    private const val TAG = "RouterHttpClient"
    private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
    const val MAX_CONFIG_BYTES = 262_144L
    const val MAX_RPC_BYTES = 1L * 1024L * 1024L

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val sharedCookieJar = RouterCookieJar()

    @Volatile
    private var sharedRouterClient: OkHttpClient? = null

    fun getOrCreateSharedClient(context: Context?): OkHttpClient {
        if (context == null) return buildClient(pins = null)
        return sharedRouterClient ?: synchronized(this) {
            sharedRouterClient ?: buildClient(CertificatePinStore(context.applicationContext))
                .also { sharedRouterClient = it }
        }
    }

    /**
     * Builds the router client pinned via [RouterTrustManager]. Hostname verification is
     * bypassed because the router's self-signed certificate CN does not match its IP;
     * the TOFU certificate pin authenticates the peer instead. Redirects are disabled
     * so credentials and RPC payloads never leave the configured router host.
     */
    fun buildClient(pins: CertificatePinChecker?): OkHttpClient {
        val trustManager = RouterTrustManager(pins)
        val sslContext = try {
            SSLContext.getInstance("TLS").apply {
                init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
            }
        } catch (e: GeneralSecurityException) {
            runCatching { Log.e(TAG, "Failed to initialize router TLS context: ${e.javaClass.simpleName}") }
            throw IllegalStateException("Failed to initialize router TLS context", e)
        }

        return OkHttpClient.Builder()
            .cookieJar(sharedCookieJar)
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    suspend fun <T> OkHttpClient.executeCancellable(
        request: Request,
        transform: (Response) -> T
    ): T = suspendCancellableCoroutine { cont ->
        val call = newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val result = response.use(transform)
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                } catch (e: Exception) {
                    if (cont.isActive) {
                        cont.resumeWithException(e)
                    }
                }
            }
        })
    }

    suspend fun executeGet(
        httpClient: OkHttpClient,
        targetUrl: String,
        host: String,
        emptyResponseError: () -> IOException
    ): String {
        val origin = originFor(targetUrl, host)

        suspend fun runOnce(forceClose: Boolean): String {
            val builder = Request.Builder()
                .url(targetUrl)
                .get()
                .header("Accept", "*/*")
                .header("Origin", origin)
                .header("Referer", "$origin/")
                .header("User-Agent", USER_AGENT)
            if (forceClose) {
                builder.header("Connection", "close")
            }
            return httpClient.executeCancellable(builder.build()) { response ->
                readBoundedBody(
                    response = response,
                    maxBytes = MAX_CONFIG_BYTES,
                    exceededLabel = "Router config response",
                    emptyResponseError = emptyResponseError
                )
            }
        }

        return try {
            runOnce(forceClose = false)
        } catch (_: ProtocolException) {
            httpClient.connectionPool.evictAll()
            runOnce(forceClose = true)
        }
    }

    suspend fun executePost(
        httpClient: OkHttpClient,
        targetUrl: String,
        tag: String,
        jsonBody: String,
        host: String,
        retryOnStaleSocket: Boolean,
        emptyResponseError: () -> IOException
    ): String {
        val origin = originFor(targetUrl, host)

        suspend fun runOnce(forceClose: Boolean): String {
            val builder = Request.Builder()
                .url(targetUrl)
                .post(jsonBody.toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("Origin", origin)
                .header("Referer", "$origin/")
                .header("User-Agent", USER_AGENT)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Z-Mode", "1")
                .header("Z-Tag", tag)
            if (forceClose) {
                builder.header("Connection", "close")
            }
            return httpClient.executeCancellable(builder.build()) { response ->
                readBoundedBody(
                    response = response,
                    maxBytes = MAX_RPC_BYTES,
                    exceededLabel = "Router RPC response",
                    emptyResponseError = emptyResponseError
                )
            }
        }

        return try {
            runOnce(forceClose = false)
        } catch (err: ProtocolException) {
            // Embedded HTTP server occasionally leaves a trailing chunk line ("0") on a
            // reused keep-alive socket; retry read-only polls once on a clean connection.
            httpClient.connectionPool.evictAll()
            if (retryOnStaleSocket) {
                runOnce(forceClose = true)
            } else {
                throw err
            }
        }
    }

    private fun readBoundedBody(
        response: Response,
        maxBytes: Long,
        exceededLabel: String,
        emptyResponseError: () -> IOException
    ): String {
        if (!response.isSuccessful) {
            throw IOException("HTTP error ${response.code}")
        }
        val source = response.body?.source() ?: throw emptyResponseError()
        source.request(maxBytes + 1)
        val buffer = source.buffer
        if (buffer.size > maxBytes) {
            throw IOException("$exceededLabel exceeded $maxBytes bytes")
        }
        val bodyString = buffer.readUtf8()
        if (bodyString.isBlank()) {
            throw emptyResponseError()
        }
        return bodyString
    }

    private fun originFor(targetUrl: String, host: String): String {
        val scheme = if (targetUrl.startsWith("https", ignoreCase = true)) "https" else "http"
        return "$scheme://$host"
    }
}
