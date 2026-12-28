package com.example.odumonitor.data.remote

import android.content.Context
import android.util.Log
import com.example.odumonitor.R
import com.example.odumonitor.data.local.CertificatePinChecker
import com.example.odumonitor.data.local.CertificatePinStore
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.EOFException
import java.io.IOException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.*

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

class OduApiService(
    private val context: Context? = null,
    private val json: Json = SharedJson,
    client: OkHttpClient? = null
) {
    private val client: OkHttpClient =
        client ?: getOrCreateSharedClient(context)

    private val writeClient: OkHttpClient = this.client.newBuilder()
        .readTimeout(WRITE_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private fun text(resId: Int, fallback: String, vararg args: Any): String =
        context?.let { com.example.odumonitor.util.LocaleHelper.wrap(it).getString(resId, *args) } ?: fallback

    companion object {
        val SharedJson = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

        private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        /**
         * Client for the router.
         *
         * TLS cannot use the system trust anchors: the router presents a self-signed
         * vendor certificate. Instead [RouterTrustManager] pins the first certificate
         * seen per peer and rejects any later change. Hostname verification is still
         * disabled because the certificate CN does not match the router address; the
         * pin is what actually authenticates the peer.
         */
        internal val sharedCookieJar = RouterCookieJar()

        @Volatile
        private var sharedRouterClient: OkHttpClient? = null

        private fun getOrCreateSharedClient(context: Context?): OkHttpClient {
            if (context == null) return buildClient(null)
            return sharedRouterClient ?: synchronized(this) {
                sharedRouterClient ?: buildClient(CertificatePinStore(context.applicationContext))
                    .also { sharedRouterClient = it }
            }
        }

        private fun buildClient(pins: CertificatePinChecker?): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .cookieJar(sharedCookieJar)
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .writeTimeout(4, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)

            runCatching {
                val trustManager = RouterTrustManager(pins)
                val sslContext = SSLContext.getInstance("TLS").apply {
                    init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
                }
                builder.sslSocketFactory(sslContext.socketFactory, trustManager)
                    .hostnameVerifier { _, _ -> true }
            }
            return builder.build()
        }

        fun sha256HexUpper(input: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02X".format(it) }
        }

        fun computeZtePasswordHash(password: String, salt: String): String {
            val passHash = sha256HexUpper(password)
            return sha256HexUpper(passHash + salt)
        }

        private const val TAG = "OduApiService"

        private const val DEFAULT_HOST = "192.168.254.1"

        internal fun sanitizeHost(rawHost: String): String {
            val trimmed = rawHost.trim()
            val withoutScheme = trimmed
                .removePrefix("https://")
                .removePrefix("HTTPS://")
                .removePrefix("http://")
                .removePrefix("HTTP://")
            val hostOnly = withoutScheme
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .trim()
            return hostOnly.ifBlank { DEFAULT_HOST }
        }

        private const val ZERO_TOKEN = "00000000000000000000000000000000"

        // One router session per process. The foreground service and the dashboard each
        // build their own OduApiService; if they kept private sessions, opening the app
        // logged in a second session and the service kept polling on a dead one.
        @Volatile
        private var sessionToken: String = ZERO_TOKEN

        @Volatile
        private var sessionHost: String? = null

        @Volatile
        var isCurrentlyLoggedIn: Boolean = false
            private set

        @Volatile
        private var isDeveloperElevated: Boolean = false

        private val loginMutex = Mutex()

        private val activeWriteCommands = AtomicInteger(0)

        private const val REAUTH_COOLDOWN_MS = 60_000L

        // Writes get the same retry budget the vendor script uses for spurious -32002.
        private const val WRITE_MAX_ATTEMPTS = 5
        private const val WRITE_RETRY_DELAY_MS = 200L
        private const val WRITE_READ_TIMEOUT_SECONDS = 30L
        private const val VERIFY_MAX_ATTEMPTS = 12
        private const val VERIFY_POLL_DELAY_MS = 2_000L
        private const val VERIFY_ONLINE_MISMATCH_LIMIT = 5
        private const val DEV_ELEVATE_MAX_ATTEMPTS = 2

        internal fun isPostSendRestartDisconnect(error: Throwable?): Boolean {
            if (error == null) return false
            val causes = generateSequence(error) { it.cause }
            return causes.any { cause ->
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

        @Volatile
        private var lastReauthAtMs = 0L

        private const val MAX_CONFIG_BYTES = 262_144L
        private const val SLOW_POLL_INTERVAL_MS = 45_000L

        @Volatile
        private var cachedBandCaps: Pair<String, RouterBandCapabilities>? = null

        @Volatile
        private var cachedMetaHost: String? = null

        @Volatile
        private var cachedMetaSession: String? = null

        @Volatile
        private var cachedSimInfo: OduSimInfoPayload? = null

        @Volatile
        private var cachedUserListNum: OduUserListNumPayload? = null

        @Volatile
        private var cachedThermal: OduThermalPayload? = null

        @Volatile
        private var cachedDeviceInfo: OduDeviceInfoPayload? = null

        @Volatile
        private var cachedCommonConfigHost: String? = null

        @Volatile
        private var cachedCommonConfig: OduCommonConfigValues? = null

        @Volatile
        private var lastSlowFetchAtMs: Long = 0L

        internal fun clearTelemetryMetaCache() {
            cachedMetaHost = null
            cachedMetaSession = null
            cachedSimInfo = null
            cachedUserListNum = null
            cachedThermal = null
            cachedDeviceInfo = null
            cachedCommonConfigHost = null
            cachedCommonConfig = null
            lastSlowFetchAtMs = 0L
        }

        internal fun clearBandCapabilitiesCache() {
            cachedBandCaps = null
        }

        @Volatile
        private var authBlockedBadCredentials: Boolean = false

        @Volatile
        private var nextAuthAllowedAtMs: Long = 0L

        @Volatile
        private var consecutiveAuthFailures: Int = 0

        private fun inReauthCooldown(): Boolean =
            System.currentTimeMillis() - lastReauthAtMs < REAUTH_COOLDOWN_MS

        private fun canAttemptAutoAuth(): Boolean =
            !authBlockedBadCredentials && System.currentTimeMillis() >= nextAuthAllowedAtMs

        private fun recordTransientAuthFailure() {
            consecutiveAuthFailures++
            val backoffMs = when (consecutiveAuthFailures) {
                1 -> 5_000L
                2 -> 15_000L
                3 -> 30_000L
                else -> 60_000L
            }
            nextAuthAllowedAtMs = System.currentTimeMillis() + backoffMs
        }

        private fun resetAuthFailureState() {
            authBlockedBadCredentials = false
            nextAuthAllowedAtMs = 0L
            consecutiveAuthFailures = 0
        }

        fun clearReauthCooldown() {
            lastReauthAtMs = 0L
            resetAuthFailureState()
        }
    }

    private fun resetSessionLocked() {
        sessionToken = ZERO_TOKEN
        sessionHost = null
        isCurrentlyLoggedIn = false
        isDeveloperElevated = false
        sharedCookieJar.clear()
        clearTelemetryMetaCache()
    }

    fun resetSession() {
        resetSessionLocked()
    }

    suspend fun login(host: String, username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        loginMutex.withLock {
            lastReauthAtMs = 0L
            resetAuthFailureState()
            loginLocked(host, username, password)
        }
    }

    private suspend fun loginLocked(host: String, username: String, password: String): Result<String> {
        return runCatching {
            if (password.isBlank()) {
                isCurrentlyLoggedIn = false
                isDeveloperElevated = false
                sessionToken = ZERO_TOKEN
                throw IOException(text(R.string.api_password_missing, "No router password configured. Set one in Settings."))
            }
            val timestamp = System.currentTimeMillis()
            val cleanHost = sanitizeHost(host)

            // 1. Request Salt
            val saltPayload = """[{"jsonrpc":"2.0","id":1,"method":"call","params":["00000000000000000000000000000000","zwrt_web","web_login_info",{}]}]"""
            val saltResp = executeRpc(cleanHost, "web_login_info", saltPayload, timestamp)
            val saltJson = json.decodeFromString<List<UbusResponse>>(saltResp)
            val loginInfo = saltJson.firstOrNull()?.extractPayload<OduLoginInfoPayload>(json)
                ?: throw IOException(text(R.string.api_salt_failed, "Could not read the login salt from the router."))

            val lockSeconds = loginInfo.loginFailLockLefttime ?: 0
            if (lockSeconds > 0) {
                isCurrentlyLoggedIn = false
                isDeveloperElevated = false
                sessionToken = ZERO_TOKEN
                throw LoginLockedException(
                    lockSeconds,
                    text(
                        R.string.api_login_locked,
                        "Router login is temporarily locked. Try again in $lockSeconds seconds.",
                        lockSeconds
                    )
                )
            }

            val salt = loginInfo.zteWebSault
            if (salt.isNullOrBlank()) {
                throw IOException(text(R.string.api_salt_empty, "The router did not return zte_web_sault."))
            }

            // 2. Compute Double-SHA256 Uppercase Hash
            val passwordHash = computeZtePasswordHash(password, salt)

            // 3. Submit Web Login
            val escapedUsername = JsonPrimitive(username).toString()
            val escapedPasswordHash = JsonPrimitive(passwordHash).toString()
            val loginPayload = """[{"jsonrpc":"2.0","id":2,"method":"call","params":["00000000000000000000000000000000","zwrt_web","web_login",{"username":$escapedUsername,"password":$escapedPasswordHash}]}]"""
            val loginResp = executeRpc(cleanHost, "web_login", loginPayload, timestamp + 1)
            val loginJson = json.decodeFromString<List<UbusResponse>>(loginResp)
            val loginResult = loginJson.firstOrNull()?.extractPayload<OduLoginResultPayload>(json)
                ?: throw IOException(text(R.string.api_login_parse_failed, "Could not parse the router login response."))

            if (loginResult.result == 0 && !loginResult.ubusRpcSession.isNullOrBlank()) {
                sessionToken = loginResult.ubusRpcSession
                sessionHost = cleanHost
                isCurrentlyLoggedIn = true
                isDeveloperElevated = false
                resetAuthFailureState()
                elevateDeveloperSessionLocked(cleanHost, sessionToken, password)
                sessionToken
            } else {
                isCurrentlyLoggedIn = false
                isDeveloperElevated = false
                sessionToken = ZERO_TOKEN
                throw BadCredentialsException(
                    text(
                        R.string.api_bad_credentials,
                        "Wrong credentials (router response code ${loginResult.result}).",
                        loginResult.result.toString()
                    )
                )
            }
        }
    }

    private suspend fun elevateDeveloperSessionLocked(host: String, token: String, password: String): Boolean {
        repeat(DEV_ELEVATE_MAX_ATTEMPTS) { attempt ->
            var shouldRetry = false
            val elevated = runCatching {
                val timestamp = System.currentTimeMillis()
                val saltPayload = """[{"jsonrpc":"2.0","id":1,"method":"call","params":["$token","zwrt_web","web_login_info",{}]}]"""
                val saltResp = executeRpc(host, "web_login_info", saltPayload, timestamp)
                val saltResponseObj = json.decodeFromString<List<UbusResponse>>(saltResp).firstOrNull()
                if (saltResponseObj?.isAccessDenied() == true) {
                    shouldRetry = true
                    if (context != null) {
                        runCatching { Log.w(TAG, "Developer elevation salt returned -32002 (attempt ${attempt + 1})") }
                    }
                    return@runCatching false
                }
                val salt = saltResponseObj?.extractPayload<OduLoginInfoPayload>(json)?.zteWebSault
                if (salt.isNullOrBlank()) {
                    if (context != null) {
                        runCatching { Log.w(TAG, "Developer elevation salt empty (attempt ${attempt + 1})") }
                    }
                    return@runCatching false
                }

                val passwordHash = computeZtePasswordHash(password, salt)
                val devPayload = """[{"jsonrpc":"2.0","id":2,"method":"call","params":["$token","zwrt_web","web_developer_option_login",{"password":"$passwordHash"}]}]"""
                val devResp = executeRpc(host, "web_developer_option_login", devPayload, timestamp + 1)
                val devResponseObj = json.decodeFromString<List<UbusResponse>>(devResp).firstOrNull()
                if (devResponseObj?.isAccessDenied() == true) {
                    shouldRetry = true
                    if (context != null) {
                        runCatching { Log.w(TAG, "Developer login returned -32002 (attempt ${attempt + 1})") }
                    }
                    return@runCatching false
                }
                val devResult = devResponseObj?.extractPayload<OduLoginResultPayload>(json)
                if (devResult?.result == 0) {
                    isDeveloperElevated = true
                    true
                } else {
                    if (context != null) {
                        runCatching {
                            Log.w(TAG, "Developer login returned non-zero result: ${devResult?.result}")
                        }
                    }
                    false
                }
            }.getOrElse { err ->
                if (context != null) {
                    runCatching { Log.w(TAG, "Developer elevation failed: ${err.javaClass.simpleName}") }
                }
                false
            }

            if (elevated) return true
            if (!shouldRetry || attempt >= DEV_ELEVATE_MAX_ATTEMPTS - 1) return false
            delay(WRITE_RETRY_DELAY_MS)
        }
        return false
    }

    suspend fun fetchTelemetry(
        creds: RouterCredentials,
        forceSlowRefresh: Boolean = false
    ): Result<OduTelemetryBundle> = withContext(Dispatchers.IO) {
        val cleanHost = sanitizeHost(creds.host)
        val canAuth = creds.isLoginEnabled && creds.password.isNotBlank()

        // If login is enabled and password is provided, try authenticating first.
        // A single mutex-guarded login keeps the dashboard and the service from opening
        // competing router sessions (the second login invalidates the first).
        if (canAuth && !inReauthCooldown() && canAttemptAutoAuth()) {
            val needsLogin = (sessionHost != null && sessionHost != cleanHost) ||
                !isCurrentlyLoggedIn ||
                sessionToken == ZERO_TOKEN
            if (needsLogin) {
                loginMutex.withLock {
                    if (sessionHost != null && sessionHost != cleanHost) resetSessionLocked()
                    if (canAttemptAutoAuth() && (!isCurrentlyLoggedIn || sessionToken == ZERO_TOKEN)) {
                        loginLocked(cleanHost, creds.username, creds.password).onFailure { err ->
                            // Stop automatic retries on bad credentials; respect router lockout timer;
                            // back off on transient network/offline failures.
                            when (err) {
                                is BadCredentialsException -> authBlockedBadCredentials = true
                                is LoginLockedException ->
                                    nextAuthAllowedAtMs = System.currentTimeMillis() + (err.lockSeconds + 5L) * 1000L
                                else -> recordTransientAuthFailure()
                            }
                            resetSessionLocked()
                        }
                    }
                }
            }
        }

        val usedToken = if (canAuth && isCurrentlyLoggedIn) sessionToken else ZERO_TOKEN
        val attemptedAuth = canAuth && usedToken != ZERO_TOKEN
        var attemptResult = fetchTelemetryInternal(cleanHost, attemptedAuth, usedToken, forceSlowRefresh)

        // Auto-reconnect if session timed out (-32002 Access Denied)
        if (attemptResult.isFailure && attemptedAuth) {
            val err = attemptResult.exceptionOrNull()?.message ?: ""
            if (err.contains("-32002") || err.contains("Access denied") || err.contains("session")) {
                if (activeWriteCommands.get() > 0) {
                    // Do not disturb the session while an authenticated radio write is running.
                    // Fall through to unauthenticated RF polling for this tick.
                } else {
                    val relogin = loginMutex.withLock {
                        if (isCurrentlyLoggedIn && sessionToken != ZERO_TOKEN && sessionToken != usedToken) {
                            // Another coroutine already rotated the session; reuse it.
                            Result.success(sessionToken)
                        } else if (inReauthCooldown()) {
                            // The router accepted a fresh login but still rejects traffic; stop
                            // hammering it with a login every poll and serve RF-only samples.
                            resetSessionLocked()
                            Result.failure(IOException("Reauth cooldown"))
                        } else {
                            lastReauthAtMs = System.currentTimeMillis()
                            resetSessionLocked()
                            loginLocked(cleanHost, creds.username, creds.password)
                        }
                    }
                    relogin.onSuccess { freshToken ->
                        attemptResult = fetchTelemetryInternal(cleanHost, isAuth = true, token = freshToken, forceSlowRefresh = true)
                    }
                }
            }
        }

        // Final fallback: if authenticated fetch still failed, try unauthenticated RF polling
        if (attemptResult.isFailure) {
            attemptResult = fetchTelemetryInternal(cleanHost, isAuth = false, token = ZERO_TOKEN)
        }

        attemptResult
    }

    private fun fetchTelemetryInternal(
        host: String,
        isAuth: Boolean,
        token: String = if (isAuth) sessionToken else ZERO_TOKEN,
        forceSlowRefresh: Boolean = false
    ): Result<OduTelemetryBundle> {
        return runCatching {
            val timestamp = System.currentTimeMillis()
            val activeToken = if (isAuth) token else ZERO_TOKEN

            val sessionChanged = isAuth && (cachedMetaHost != host || cachedMetaSession != activeToken)
            if (sessionChanged) {
                clearTelemetryMetaCache()
                cachedMetaHost = host
                cachedMetaSession = activeToken
            }

            val needSim = isAuth && (forceSlowRefresh || cachedSimInfo == null)
            val needCommonConfig = forceSlowRefresh || cachedCommonConfigHost != host || cachedCommonConfig == null
            val needSlow = isAuth && (
                forceSlowRefresh ||
                    lastSlowFetchAtMs == 0L ||
                    timestamp - lastSlowFetchAtMs >= SLOW_POLL_INTERVAL_MS
                )

            val commonConfigCall =
                """{"jsonrpc":"2.0","id":8,"method":"call","params":["$activeToken","uci","get",{"config":"zwrt_common_info","section":"common_config"}]}"""

            val payload = if (isAuth) {
                // Fast calls run every tick; slow calls (users, temp, uptime) run every 45s;
                // static SIM and device/firmware metadata run once per session/host (or on manual refresh).
                buildList {
                    add("""{"jsonrpc":"2.0","id":1,"method":"call","params":["$activeToken","zte_nwinfo_api","nwinfo_get_netinfo",{}]}""")
                    add("""{"jsonrpc":"2.0","id":2,"method":"call","params":["$activeToken","zwrt_router.api","router_get_status",{}]}""")
                    add("""{"jsonrpc":"2.0","id":3,"method":"call","params":["$activeToken","zwrt_data","get_wwandst",{"source_module":"web","cid":1,"type":4}]}""")
                    if (needSim) {
                        add("""{"jsonrpc":"2.0","id":4,"method":"call","params":["$activeToken","zwrt_zte_mdm.api","get_sim_info",{}]}""")
                    }
                    if (needSlow) {
                        add("""{"jsonrpc":"2.0","id":5,"method":"call","params":["$activeToken","zwrt_router.api","router_get_user_list_num",{}]}""")
                        add("""{"jsonrpc":"2.0","id":6,"method":"call","params":["$activeToken","zwrt_bsp.thermal","get_cpu_temp",{}]}""")
                        add("""{"jsonrpc":"2.0","id":7,"method":"call","params":["$activeToken","zwrt_mc.device.manager","get_device_info",{}]}""")
                    }
                    if (needCommonConfig) {
                        add(commonConfigCall)
                    }
                }.joinToString(prefix = "[", postfix = "]", separator = ",")
            } else {
                buildList {
                    add("""{"jsonrpc":"2.0","id":1,"method":"call","params":["00000000000000000000000000000000","zte_nwinfo_api","nwinfo_get_netinfo",{}]}""")
                    if (needCommonConfig) {
                        add(commonConfigCall)
                    }
                }.joinToString(prefix = "[", postfix = "]", separator = ",")
            }

            val tag = if (isAuth) "router_get_status" else "nwinfo_get_netinfo"
            val respString = executeRpc(host, tag, payload, timestamp, retryOnStaleSocket = true)
            val responses = json.decodeFromString<List<UbusResponse>>(respString)

            // netinfo and get_wwandst both need a live session. A rejected call (non-zero
            // result or an error object) used to decode to a null traffic payload and pass
            // as success, which is why the app kept showing ADMIN while traffic stayed 0.
            if (isAuth) {
                val criticalFailure = responses.firstOrNull { (it.id == 1 || it.id == 3) && it.isFailed() }
                if (criticalFailure != null) {
                    throw IOException("Session expired (-32002)")
                }
            }

            val netInfo = responses.find { it.id == 1 }?.extractPayload<OduNetInfoPayload>(json)
                ?: throw IOException(text(R.string.api_netinfo_missing, "Could not read netinfo from the router."))

            val routerStatus = if (isAuth) responses.find { it.id == 2 }?.extractPayload<OduRouterStatusPayload>(json) else null
            val traffic = if (isAuth) responses.find { it.id == 3 }?.extractPayload<OduTrafficPayload>(json) else null

            if (needSim) {
                responses.find { it.id == 4 }
                    ?.takeIf { !it.isFailed() }
                    ?.extractPayload<OduSimInfoPayload>(json)
                    ?.let { cachedSimInfo = it }
            }
            if (needSlow) {
                var anySlowSuccess = false
                responses.find { it.id == 5 }
                    ?.takeIf { !it.isFailed() }
                    ?.extractPayload<OduUserListNumPayload>(json)
                    ?.let {
                        cachedUserListNum = it
                        anySlowSuccess = true
                    }
                responses.find { it.id == 6 }
                    ?.takeIf { !it.isFailed() }
                    ?.extractPayload<OduThermalPayload>(json)
                    ?.let {
                        cachedThermal = it
                        anySlowSuccess = true
                    }
                responses.find { it.id == 7 }
                    ?.takeIf { !it.isFailed() }
                    ?.extractPayload<OduDeviceInfoPayload>(json)
                    ?.let {
                        cachedDeviceInfo = it
                        anySlowSuccess = true
                    }
                if (anySlowSuccess) {
                    lastSlowFetchAtMs = timestamp
                }
            }

            if (needCommonConfig) {
                responses.find { it.id == 8 }
                    ?.takeIf { !it.isFailed() }
                    ?.extractPayload<OduUciCommonConfigPayload>(json)
                    ?.values
                    ?.let {
                        cachedCommonConfigHost = host
                        cachedCommonConfig = it
                    }
            }

            OduTelemetryBundle(
                netInfo = netInfo,
                routerStatus = routerStatus,
                traffic = traffic,
                simInfo = if (isAuth) cachedSimInfo else null,
                userListNum = if (isAuth) cachedUserListNum else null,
                thermal = if (isAuth) cachedThermal else null,
                deviceInfo = if (isAuth) cachedDeviceInfo else null,
                commonConfig = if (cachedCommonConfigHost == host) cachedCommonConfig else null,
                isLoggedIn = isAuth
            )
        }
    }

    private fun executeRpc(
        host: String,
        tag: String,
        jsonBody: String,
        timestamp: Long,
        httpClient: OkHttpClient = client,
        retryOnStaleSocket: Boolean = false
    ): String {
        // HTTPS only. The old code retried over plain HTTP whenever TLS failed, which
        // let anyone on the network force the login hash and session token through
        // unencrypted. A router without HTTPS is now a visible error, not a downgrade.
        val cleanHost = sanitizeHost(host)
        val url = "https://$cleanHost/ubus/?t=$timestamp"
        return executeRequest(url, tag, jsonBody, cleanHost, httpClient, retryOnStaleSocket)
    }

    fun getCachedBandCapabilities(host: String): RouterBandCapabilities? {
        val cached = cachedBandCaps
        return if (cached?.first == sanitizeHost(host)) cached.second else null
    }

    suspend fun fetchSupportedBands(host: String, forceRefresh: Boolean = false): Result<RouterBandCapabilities> =
        withContext(Dispatchers.IO) {
            val cleanHost = sanitizeHost(host)
            val cached = cachedBandCaps
            if (!forceRefresh && cached?.first == cleanHost) {
                return@withContext Result.success(cached.second)
            }
            runCatching {
                val baseJs = executeGet("https://$cleanHost/js/config/config.js", cleanHost)
                val base = RouterConfigParser.parseBandCapabilities(baseJs)
                val devicePath = RouterConfigParser.parseDevicePath(baseJs)
                val override = if (devicePath != null) {
                    runCatching {
                        val devJs = executeGet("https://$cleanHost/js/config/$devicePath/config.js", cleanHost)
                        RouterConfigParser.parseBandCapabilities(devJs)
                    }.getOrNull()
                } else {
                    null
                }
                val merged = if (override != null) {
                    RouterConfigParser.merge(base, override)
                } else {
                    base
                }
                cachedBandCaps = cleanHost to merged
                merged
            }
        }

    private fun executeGet(targetUrl: String, host: String, httpClient: OkHttpClient = client): String {
        val isHttps = targetUrl.startsWith("https", ignoreCase = true)
        val scheme = if (isHttps) "https" else "http"
        val origin = "$scheme://$host"
        val referer = "$scheme://$host/"

        val request = Request.Builder()
            .url(targetUrl)
            .get()
            .header("Accept", "*/*")
            .header("Origin", origin)
            .header("Referer", referer)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP error ${response.code}")
            }
            val source = response.body?.source()
                ?: throw IOException(text(R.string.api_empty_response, "The router returned an empty response."))
            source.request(MAX_CONFIG_BYTES + 1)
            val buffer = source.buffer
            if (buffer.size > MAX_CONFIG_BYTES) {
                throw IOException("Router config response exceeded $MAX_CONFIG_BYTES bytes")
            }
            val bodyString = buffer.readUtf8()
            if (bodyString.isBlank()) {
                throw IOException(text(R.string.api_empty_response, "The router returned an empty response."))
            }
            return bodyString
        }
    }

    private fun executeRequest(
        targetUrl: String,
        tag: String,
        jsonBody: String,
        host: String,
        httpClient: OkHttpClient = client,
        retryOnStaleSocket: Boolean = false
    ): String {
        val isHttps = targetUrl.startsWith("https", ignoreCase = true)
        val scheme = if (isHttps) "https" else "http"
        val origin = "$scheme://$host"
        val referer = "$scheme://$host/"

        fun runOnce(forceClose: Boolean): String {
            val builder = Request.Builder()
                .url(targetUrl)
                .post(jsonBody.toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "application/json, text/javascript, */*; q=0.01")
                .header("Origin", origin)
                .header("Referer", referer)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Z-Mode", "1")
                .header("Z-Tag", tag)
            if (forceClose) {
                builder.header("Connection", "close")
            }
            httpClient.newCall(builder.build()).execute().use { response ->
                val bodyString = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    throw IOException("HTTP error ${response.code}")
                }
                if (bodyString.isBlank()) {
                    throw IOException(text(R.string.api_empty_response, "The router returned an empty response."))
                }
                return bodyString
            }
        }

        return try {
            runOnce(forceClose = false)
        } catch (err: ProtocolException) {
            // ZTE's embedded HTTP server occasionally leaves a trailing chunk line
            // ("0") on a reused keep-alive socket. Drop the pool and retry once on a
            // clean connection for read-only telemetry polls.
            httpClient.connectionPool.evictAll()
            if (retryOnStaleSocket) {
                runOnce(forceClose = true)
            } else {
                throw err
            }
        }
    }

    suspend fun executeAuthenticatedCommand(
        creds: RouterCredentials,
        service: String,
        method: String,
        paramsJson: String,
        tag: String,
        verifyApplied: ((OduNetInfoPayload) -> Boolean)? = null,
        verifyPollDelayMs: Long = VERIFY_POLL_DELAY_MS
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (creds.password.isBlank()) {
            return@withContext Result.failure(
                IOException(text(R.string.api_auth_required, "This command needs a router login."))
            )
        }
        val cleanHost = sanitizeHost(creds.host)

        activeWriteCommands.incrementAndGet()
        try {
            // Ensure session is alive and developer-elevated
            var activeToken: String = ZERO_TOKEN
            val initLoginResult = loginMutex.withLock {
                if (sessionHost != null && sessionHost != cleanHost) resetSessionLocked()
                if (!isCurrentlyLoggedIn || sessionToken == ZERO_TOKEN) {
                    val res = loginLocked(cleanHost, creds.username, creds.password)
                    if (res.isFailure) return@withLock res
                } else if (!isDeveloperElevated) {
                    elevateDeveloperSessionLocked(cleanHost, sessionToken, creds.password)
                }
                activeToken = sessionToken
                Result.success(activeToken)
            }
            if (initLoginResult.isFailure) {
                return@withContext Result.failure(
                    initLoginResult.exceptionOrNull()
                        ?: IOException(text(R.string.api_auth_required, "This command needs a router login."))
                )
            }

            val firstAttempt = attemptWriteWithRetries(cleanHost, activeToken, service, method, paramsJson, tag)
            if (firstAttempt.isSuccess) return@withContext firstAttempt

            val firstError = firstAttempt.exceptionOrNull()
            if (firstError !is AccessDeniedException) {
                if (verifyApplied != null && isPostSendRestartDisconnect(firstError)) {
                    if (verifyWriteAppliedAfterRestart(cleanHost, verifyApplied, verifyPollDelayMs)) {
                        return@withContext Result.success(true)
                    }
                }
                return@withContext firstAttempt
            }

            // First retry: developer elevation may have expired or silently failed while the
            // regular web session stayed alive. Re-elevate on the same token before forcing a
            // full re-login (which would invalidate the poller's active token).
            val reelevated = loginMutex.withLock {
                if (sessionToken == activeToken && isCurrentlyLoggedIn) {
                    isDeveloperElevated = false
                    elevateDeveloperSessionLocked(cleanHost, activeToken, creds.password)
                } else {
                    false
                }
            }
            if (reelevated) {
                val secondAttempt = attemptWriteWithRetries(cleanHost, activeToken, service, method, paramsJson, tag)
                if (secondAttempt.isSuccess) return@withContext secondAttempt
                val secondError = secondAttempt.exceptionOrNull()
                if (secondError !is AccessDeniedException) {
                    if (verifyApplied != null && isPostSendRestartDisconnect(secondError)) {
                        if (verifyWriteAppliedAfterRestart(cleanHost, verifyApplied, verifyPollDelayMs)) {
                            return@withContext Result.success(true)
                        }
                    }
                    return@withContext secondAttempt
                }
            }

            // Every retry was access-denied, so the session probably is gone for real.
            // Re-authenticate once and give the write a final retry budget.
            val relogin = loginMutex.withLock {
                if (sessionToken == activeToken || !isCurrentlyLoggedIn) {
                    resetSessionLocked()
                    loginLocked(cleanHost, creds.username, creds.password)
                } else {
                    isDeveloperElevated = false
                    elevateDeveloperSessionLocked(cleanHost, sessionToken, creds.password)
                    Result.success(sessionToken)
                }
            }
            if (relogin.isFailure) {
                return@withContext Result.failure(
                    relogin.exceptionOrNull()
                        ?: firstError
                )
            }

            val refreshedToken = relogin.getOrDefault(sessionToken)
            val finalAttempt = attemptWriteWithRetries(cleanHost, refreshedToken, service, method, paramsJson, tag)
            if (finalAttempt.isFailure && verifyApplied != null && isPostSendRestartDisconnect(finalAttempt.exceptionOrNull())) {
                if (verifyWriteAppliedAfterRestart(cleanHost, verifyApplied, verifyPollDelayMs)) {
                    return@withContext Result.success(true)
                }
            }
            finalAttempt
        } finally {
            activeWriteCommands.decrementAndGet()
        }
    }

    private suspend fun verifyWriteAppliedAfterRestart(
        host: String,
        verifyApplied: (OduNetInfoPayload) -> Boolean,
        pollDelayMs: Long
    ): Boolean {
        var onlinePollsWithoutMatch = 0
        repeat(VERIFY_MAX_ATTEMPTS) { attempt ->
            if (attempt > 0 && pollDelayMs > 0L) delay(pollDelayMs)
            val probe = fetchTelemetryInternal(host, isAuth = false, token = ZERO_TOKEN)
            val netInfo = probe.getOrNull()?.netInfo
            if (netInfo != null) {
                if (verifyApplied(netInfo)) {
                    loginMutex.withLock { resetSessionLocked() }
                    return true
                }
                onlinePollsWithoutMatch++
                if (onlinePollsWithoutMatch >= VERIFY_ONLINE_MISMATCH_LIMIT) {
                    return false
                }
            }
        }
        return false
    }

    private suspend fun attemptWriteWithRetries(
        host: String,
        token: String,
        service: String,
        method: String,
        paramsJson: String,
        tag: String
    ): Result<Boolean> {
        var lastException: Throwable? = null

        // -32002 is not only "session expired": the ZTE web server also answers a
        // perfectly valid write with it, which is why the vendor script retries the
        // same call. Re-logging in here invalidates the token the 3s poller is using
        // and the retry fails again, so retry the request first and only touch the
        // session after every attempt was denied.
        repeat(WRITE_MAX_ATTEMPTS) { attempt ->
            val result = runCatching { executeWriteOnce(host, token, service, method, paramsJson, tag) }

            if (result.isSuccess) return Result.success(true)

            val error = result.exceptionOrNull()
            lastException = error
            if (error !is AccessDeniedException) {
                // A real rejection or a transport error is not fixed by repeating it.
                return Result.failure(
                    error ?: IOException(text(R.string.api_command_failed, "Could not run the command.", method))
                )
            }
            if (attempt < WRITE_MAX_ATTEMPTS - 1) kotlinx.coroutines.delay(WRITE_RETRY_DELAY_MS)
        }

        return Result.failure(
            lastException ?: AccessDeniedException()
        )
    }

    /** One authenticated write attempt. Throws [AccessDeniedException] on -32002. */
    private fun executeWriteOnce(
        host: String,
        token: String,
        service: String,
        method: String,
        paramsJson: String,
        tag: String
    ): Boolean {
        val timestamp = System.currentTimeMillis()
        val payload = """[{"jsonrpc":"2.0","id":1,"method":"call","params":["$token","$service","$method",$paramsJson]}]"""
        val respStr = executeRpc(host, tag, payload, timestamp, httpClient = writeClient)
        val resp = json.decodeFromString<List<UbusResponse>>(respStr).firstOrNull()
            ?: throw IOException(text(R.string.api_empty_response, "The router returned an empty response."))

        if (resp.isAccessDenied()) {
            if (context != null) {
                runCatching { Log.w(TAG, "Write $method returned -32002 (Access denied)") }
            }
            throw AccessDeniedException()
        }

        if (resp.isFailed()) {
            val code = resp.callStatus()
            if (context != null) {
                runCatching { Log.w(TAG, "Write $method failed with status=$code error=${resp.error != null}") }
            }
            throw IOException(
                if (code != null) {
                    text(
                        R.string.api_config_rejected,
                        "The router rejected the change (response code $code).",
                        code.toString()
                    )
                } else {
                    text(R.string.api_command_failed, "Could not run the command.", method)
                }
            )
        }
        return true
    }

    private class AccessDeniedException : IOException("Access denied (-32002)")
    private class BadCredentialsException(message: String) : IOException(message)
    private class LoginLockedException(val lockSeconds: Int, message: String) : IOException(message)

    suspend fun fetchNetInfo(): Result<OduNetInfoPayload> = withContext(Dispatchers.IO) {
        fetchTelemetry(RouterCredentials(isLoginEnabled = false)).map { it.netInfo }
    }
}
