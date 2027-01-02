package com.example.odumonitor.data.remote

import android.content.Context
import android.util.Log
import com.example.odumonitor.R
import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.model.OduDeviceInfoPayload
import com.example.odumonitor.data.model.OduLoginInfoPayload
import com.example.odumonitor.data.model.OduLoginResultPayload
import com.example.odumonitor.data.model.OduNetInfoPayload
import com.example.odumonitor.data.model.OduRouterStatusPayload
import com.example.odumonitor.data.model.OduSimInfoPayload
import com.example.odumonitor.data.model.OduTelemetryBundle
import com.example.odumonitor.data.model.OduThermalPayload
import com.example.odumonitor.data.model.OduTrafficPayload
import com.example.odumonitor.data.model.OduUciAntennaModePayload
import com.example.odumonitor.data.model.OduUciCommonConfigPayload
import com.example.odumonitor.data.model.OduUciRebootSchedulePayload
import com.example.odumonitor.data.model.OduUciWatchdogPayload
import com.example.odumonitor.data.model.OduUserListNumPayload
import com.example.odumonitor.data.model.OduWwanIfacePayload
import com.example.odumonitor.data.model.UbusResponse
import com.example.odumonitor.util.LocaleHelper
import com.example.odumonitor.util.runCatchingCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class OduApiService(
    private val context: Context? = null,
    private val json: Json = SharedJson,
    client: OkHttpClient? = null
) {
    private val client: OkHttpClient =
        client ?: RouterHttpClient.getOrCreateSharedClient(context)

    private val writeClient: OkHttpClient = this.client.newBuilder()
        .readTimeout(WRITE_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private fun text(resId: Int, fallback: String, vararg args: Any): String =
        context?.let { LocaleHelper.wrap(it).getString(resId, *args) } ?: fallback

    private fun emptyResponseError(): IOException =
        UserFacingApiException(text(R.string.api_empty_response, "The router returned an empty response."))

    private fun logWarn(message: String) {
        if (context != null) runCatching { Log.w(TAG, message) }
    }

    companion object {
        val SharedJson = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

        internal val sharedCookieJar: RouterCookieJar = RouterHttpClient.sharedCookieJar

        val isCurrentlyLoggedIn: Boolean
            get() = RouterSessionState.isCurrentlyLoggedIn

        fun sha256HexUpper(input: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02X".format(it) }
        }

        fun computeZtePasswordHash(password: String, salt: String): String =
            sha256HexUpper(sha256HexUpper(password) + salt)

        internal fun sanitizeHost(rawHost: String): String = RouterSessionState.sanitizeHost(rawHost)
        internal fun isTransportOrTlsFailure(error: Throwable?): Boolean = RouterSessionState.isTransportOrTlsFailure(error)
        internal fun isPostSendRestartDisconnect(error: Throwable?): Boolean = RouterSessionState.isPostSendRestartDisconnect(error)
        internal fun clearTelemetryMetaCache() = RouterTelemetryCache.clearMeta()
        internal fun clearBandCapabilitiesCache() = RouterTelemetryCache.clearBandCapabilities()
        fun clearReauthCooldown() = RouterSessionState.clearReauthCooldown()

        private const val TAG = "OduApiService"
        private const val ZERO_TOKEN = RouterSessionState.ZERO_TOKEN
        private const val SLOW_POLL_INTERVAL_MS = 45_000L

        // Writes mirror the vendor script retry budget for spurious -32002 responses.
        private const val WRITE_MAX_ATTEMPTS = 5
        private const val WRITE_RETRY_DELAY_MS = 200L
        private const val WRITE_READ_TIMEOUT_SECONDS = 30L
        private const val VERIFY_MAX_ATTEMPTS = 12
        private const val VERIFY_POLL_DELAY_MS = 2_000L
        private const val VERIFY_ONLINE_MISMATCH_LIMIT = 5
        private const val DEV_ELEVATE_MAX_ATTEMPTS = 2
    }

    suspend fun resetSession() {
        RouterSessionState.loginMutex.withLock { RouterSessionState.resetSessionLocked() }
    }

    internal fun resetSessionForTesting() {
        RouterSessionState.resetSessionLocked()
    }

    suspend fun login(host: String, username: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        RouterSessionState.loginMutex.withLock {
            RouterSessionState.lastReauthAtMs = 0L
            RouterSessionState.resetAuthFailureState()
            loginLocked(host, username, password)
        }
    }

    private suspend fun loginLocked(host: String, username: String, password: String): Result<String> =
        runCatchingCancellable {
            if (password.isBlank()) {
                RouterSessionState.isCurrentlyLoggedIn = false
                RouterSessionState.isDeveloperElevated = false
                RouterSessionState.sessionToken = ZERO_TOKEN
                throw UserFacingApiException(
                    text(R.string.api_password_missing, "No router password configured. Set one in Settings.")
                )
            }
            val timestamp = System.currentTimeMillis()
            val cleanHost = sanitizeHost(host)

            val saltPayload = UbusRpcBuilder.single(1, ZERO_TOKEN, "zwrt_web", "web_login_info")
            val saltResp = executeRpc(cleanHost, "web_login_info", saltPayload, timestamp)
            val loginInfo = json.decodeFromString<List<UbusResponse>>(saltResp)
                .firstOrNull()
                ?.extractPayload<OduLoginInfoPayload>(json)
                ?: throw IOException(text(R.string.api_salt_failed, "Could not read the login salt from the router."))

            val lockSeconds = loginInfo.loginFailLockLefttime ?: 0
            if (lockSeconds > 0) {
                RouterSessionState.isCurrentlyLoggedIn = false
                RouterSessionState.isDeveloperElevated = false
                RouterSessionState.sessionToken = ZERO_TOKEN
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

            val loginPayload = UbusRpcBuilder.single(
                id = 2,
                token = ZERO_TOKEN,
                service = "zwrt_web",
                method = "web_login",
                params = buildJsonObject {
                    put("username", username)
                    put("password", computeZtePasswordHash(password, salt))
                }
            )
            val loginResp = executeRpc(cleanHost, "web_login", loginPayload, timestamp + 1)
            val loginResult = json.decodeFromString<List<UbusResponse>>(loginResp)
                .firstOrNull()
                ?.extractPayload<OduLoginResultPayload>(json)
                ?: throw IOException(text(R.string.api_login_parse_failed, "Could not parse the router login response."))

            if (loginResult.result == 0 && !loginResult.ubusRpcSession.isNullOrBlank()) {
                RouterSessionState.sessionToken = loginResult.ubusRpcSession
                RouterSessionState.sessionHost = cleanHost
                RouterSessionState.isCurrentlyLoggedIn = true
                RouterSessionState.isDeveloperElevated = false
                RouterSessionState.resetAuthFailureState()
                elevateDeveloperSessionLocked(cleanHost, RouterSessionState.sessionToken, password)
                RouterSessionState.sessionToken
            } else {
                RouterSessionState.isCurrentlyLoggedIn = false
                RouterSessionState.isDeveloperElevated = false
                RouterSessionState.sessionToken = ZERO_TOKEN
                throw BadCredentialsException(
                    text(
                        R.string.api_bad_credentials,
                        "Wrong credentials (router response code ${loginResult.result}).",
                        loginResult.result.toString()
                    )
                )
            }
        }

    private suspend fun elevateDeveloperSessionLocked(host: String, token: String, password: String): Boolean {
        repeat(DEV_ELEVATE_MAX_ATTEMPTS) { attempt ->
            var shouldRetry = false
            val elevated = runCatchingCancellable {
                val timestamp = System.currentTimeMillis()
                val saltPayload = UbusRpcBuilder.single(1, token, "zwrt_web", "web_login_info")
                val saltResponseObj = json.decodeFromString<List<UbusResponse>>(
                    executeRpc(host, "web_login_info", saltPayload, timestamp)
                ).firstOrNull()
                if (saltResponseObj?.isAccessDenied() == true) {
                    shouldRetry = true
                    logWarn("Developer elevation salt returned -32002 (attempt ${attempt + 1})")
                    return@runCatchingCancellable false
                }
                val salt = saltResponseObj?.extractPayload<OduLoginInfoPayload>(json)?.zteWebSault
                if (salt.isNullOrBlank()) {
                    logWarn("Developer elevation salt empty (attempt ${attempt + 1})")
                    return@runCatchingCancellable false
                }

                val devPayload = UbusRpcBuilder.single(
                    id = 2,
                    token = token,
                    service = "zwrt_web",
                    method = "web_developer_option_login",
                    params = buildJsonObject { put("password", computeZtePasswordHash(password, salt)) }
                )
                val devResponseObj = json.decodeFromString<List<UbusResponse>>(
                    executeRpc(host, "web_developer_option_login", devPayload, timestamp + 1)
                ).firstOrNull()
                if (devResponseObj?.isAccessDenied() == true) {
                    shouldRetry = true
                    logWarn("Developer login returned -32002 (attempt ${attempt + 1})")
                    return@runCatchingCancellable false
                }
                val devResult = devResponseObj?.extractPayload<OduLoginResultPayload>(json)
                if (devResult?.result == 0) {
                    RouterSessionState.isDeveloperElevated = true
                    true
                } else {
                    logWarn("Developer login returned non-zero result: ${devResult?.result}")
                    false
                }
            }.getOrElse { err ->
                logWarn("Developer elevation failed: ${err.javaClass.simpleName}")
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
        val cleanHost = try {
            sanitizeHost(creds.host)
        } catch (e: IllegalArgumentException) {
            return@withContext Result.failure(e)
        }
        val canAuth = creds.isLoginEnabled && creds.password.isNotBlank()

        if (canAuth && !RouterSessionState.inReauthCooldown() && RouterSessionState.canAttemptAutoAuth()) {
            val needsLogin = (RouterSessionState.sessionHost != null && RouterSessionState.sessionHost != cleanHost) ||
                !RouterSessionState.isCurrentlyLoggedIn ||
                RouterSessionState.sessionToken == ZERO_TOKEN
            if (needsLogin) {
                var authTransportError: Throwable? = null
                RouterSessionState.loginMutex.withLock {
                    if (RouterSessionState.sessionHost != null && RouterSessionState.sessionHost != cleanHost) {
                        RouterSessionState.resetSessionLocked()
                    }
                    if (RouterSessionState.canAttemptAutoAuth() &&
                        (!RouterSessionState.isCurrentlyLoggedIn || RouterSessionState.sessionToken == ZERO_TOKEN)
                    ) {
                        loginLocked(cleanHost, creds.username, creds.password).onFailure { err ->
                            when (err) {
                                is BadCredentialsException -> RouterSessionState.authBlockedBadCredentials = true
                                is LoginLockedException ->
                                    RouterSessionState.nextAuthAllowedAtMs =
                                        System.currentTimeMillis() + (err.lockSeconds + 5L) * 1000L
                                else -> {
                                    RouterSessionState.recordTransientAuthFailure()
                                    if (isTransportOrTlsFailure(err)) authTransportError = err
                                }
                            }
                            RouterSessionState.resetSessionLocked()
                        }
                    }
                }
                if (authTransportError != null) return@withContext Result.failure(authTransportError!!)
            }
        }

        val usedToken = if (canAuth && RouterSessionState.isCurrentlyLoggedIn) {
            RouterSessionState.sessionToken
        } else {
            ZERO_TOKEN
        }
        val attemptedAuth = canAuth && usedToken != ZERO_TOKEN
        var attemptResult = fetchTelemetryInternal(cleanHost, attemptedAuth, usedToken, forceSlowRefresh)

        if (attemptResult.isFailure && attemptedAuth) {
            val err = attemptResult.exceptionOrNull()?.message ?: ""
            if (err.contains("-32002") || err.contains("Access denied") || err.contains("session")) {
                // Do not rotate the session while an authenticated radio write is in flight.
                if (RouterSessionState.activeWriteCommands.get() == 0) {
                    val relogin = RouterSessionState.loginMutex.withLock {
                        if (RouterSessionState.isCurrentlyLoggedIn &&
                            RouterSessionState.sessionToken != ZERO_TOKEN &&
                            RouterSessionState.sessionToken != usedToken
                        ) {
                            Result.success(RouterSessionState.sessionToken)
                        } else if (RouterSessionState.inReauthCooldown()) {
                            RouterSessionState.resetSessionLocked()
                            Result.failure(IOException("Reauth cooldown"))
                        } else {
                            RouterSessionState.lastReauthAtMs = System.currentTimeMillis()
                            RouterSessionState.resetSessionLocked()
                            loginLocked(cleanHost, creds.username, creds.password)
                        }
                    }
                    relogin.onSuccess { freshToken ->
                        attemptResult = fetchTelemetryInternal(
                            cleanHost,
                            isAuth = true,
                            token = freshToken,
                            forceSlowRefresh = true
                        )
                    }
                }
            }
        }

        // Fall back to guest RF polling only on non-transport failures (e.g., rejected session).
        if (attemptResult.isFailure && attemptedAuth && !isTransportOrTlsFailure(attemptResult.exceptionOrNull())) {
            attemptResult = fetchTelemetryInternal(cleanHost, isAuth = false, token = ZERO_TOKEN)
        }

        attemptResult
    }

    private suspend fun fetchTelemetryInternal(
        host: String,
        isAuth: Boolean,
        token: String = if (isAuth) RouterSessionState.sessionToken else ZERO_TOKEN,
        forceSlowRefresh: Boolean = false
    ): Result<OduTelemetryBundle> = runCatchingCancellable {
        val timestamp = System.currentTimeMillis()
        val activeToken = if (isAuth) token else ZERO_TOKEN

        if (isAuth && (RouterTelemetryCache.metaHost != host || RouterTelemetryCache.metaSession != activeToken)) {
            clearTelemetryMetaCache()
            RouterTelemetryCache.metaHost = host
            RouterTelemetryCache.metaSession = activeToken
        }

        val needSim = isAuth && (forceSlowRefresh || RouterTelemetryCache.simInfo == null)
        val needCommonConfig = forceSlowRefresh ||
            RouterTelemetryCache.commonConfigHost != host ||
            RouterTelemetryCache.commonConfig == null
        val needSlow = isAuth && (
            forceSlowRefresh ||
                RouterTelemetryCache.lastSlowFetchAtMs == 0L ||
                timestamp - RouterTelemetryCache.lastSlowFetchAtMs >= SLOW_POLL_INTERVAL_MS
            )

        val payload = UbusRpcBuilder.telemetryBatch(
            activeToken = activeToken,
            zeroToken = ZERO_TOKEN,
            isAuth = isAuth,
            needSim = needSim,
            needSlow = needSlow,
            needCommonConfig = needCommonConfig
        )
        val tag = if (isAuth) "router_get_status" else "nwinfo_get_netinfo"
        val responses = json.decodeFromString<List<UbusResponse>>(
            executeRpc(host, tag, payload, timestamp, retryOnStaleSocket = true)
        )

        if (isAuth && responses.any { (it.id == 1 || it.id == 3) && it.isFailed() }) {
            throw IOException("Session expired (-32002)")
        }

        val netInfo = responses.find { it.id == 1 }?.extractPayload<OduNetInfoPayload>(json)
            ?: throw UserFacingApiException(
                text(R.string.api_netinfo_missing, "Could not read netinfo from the router.")
            )
        val routerStatus = if (isAuth) responses.find { it.id == 2 }?.extractPayload<OduRouterStatusPayload>(json) else null
        val traffic = if (isAuth) responses.find { it.id == 3 }?.extractPayload<OduTrafficPayload>(json) else null

        if (needSim) {
            responses.find { it.id == 4 }?.takeIf { !it.isFailed() }
                ?.extractPayload<OduSimInfoPayload>(json)
                ?.let { RouterTelemetryCache.simInfo = it }
        }
        if (needSlow) {
            fetchAndCacheSlowTelemetry(host, activeToken, timestamp, responses)
        }
        if (needCommonConfig) {
            responses.find { it.id == 8 }?.takeIf { !it.isFailed() }
                ?.extractPayload<OduUciCommonConfigPayload>(json)?.values
                ?.let {
                    RouterTelemetryCache.commonConfigHost = host
                    RouterTelemetryCache.commonConfig = it
                }
        }

        OduTelemetryBundle(
            netInfo = netInfo,
            routerStatus = routerStatus,
            traffic = traffic,
            simInfo = if (isAuth) RouterTelemetryCache.simInfo else null,
            userListNum = if (isAuth) RouterTelemetryCache.userListNum else null,
            thermal = if (isAuth) RouterTelemetryCache.thermal else null,
            deviceInfo = if (isAuth) RouterTelemetryCache.deviceInfo else null,
            commonConfig = if (RouterTelemetryCache.commonConfigHost == host) RouterTelemetryCache.commonConfig else null,
            antennaMode = if (isAuth) RouterTelemetryCache.antennaMode else null,
            watchdog = if (isAuth) RouterTelemetryCache.watchdog else null,
            wwanIface = if (isAuth) RouterTelemetryCache.wwanIface else null,
            rebootSchedule = if (isAuth) RouterTelemetryCache.rebootSchedule else null,
            isLoggedIn = isAuth
        )
    }

    private suspend fun fetchAndCacheSlowTelemetry(
        host: String,
        activeToken: String,
        timestamp: Long,
        responses: List<UbusResponse>
    ) {
        var anySlowSuccess = false
        responses.find { it.id == 5 }?.takeIf { !it.isFailed() }
            ?.extractPayload<OduUserListNumPayload>(json)
            ?.let { RouterTelemetryCache.userListNum = it; anySlowSuccess = true }
        responses.find { it.id == 6 }?.takeIf { !it.isFailed() }
            ?.extractPayload<OduThermalPayload>(json)
            ?.let { RouterTelemetryCache.thermal = it; anySlowSuccess = true }
        val devInfoResp = responses.find { it.id == 7 }
        val devInfo = devInfoResp?.takeIf { !it.isFailed() }?.extractPayload<OduDeviceInfoPayload>(json)
        if (devInfo != null) {
            RouterTelemetryCache.deviceInfo = devInfo
            anySlowSuccess = true
        } else {
            logWarn(
                "get_device_info unavailable: present=${devInfoResp != null} " +
                    "status=${devInfoResp?.callStatus()} hasError=${devInfoResp?.error != null}"
            )
        }

        // Keep extra slow calls separate so the main 8-call batch stays within uhttpd limits.
        runCatchingCancellable {
            val extrasResp = executeRpc(
                host = host,
                tag = "odu_slow_extras",
                jsonBody = UbusRpcBuilder.slowExtrasBatch(activeToken),
                timestamp = timestamp,
                retryOnStaleSocket = true
            )
            val extras = json.decodeFromString<List<UbusResponse>>(extrasResp)
            extras.find { it.id == 9 }?.takeIf { !it.isFailed() }
                ?.extractPayload<OduUciAntennaModePayload>(json)?.values
                ?.let { RouterTelemetryCache.antennaMode = it; anySlowSuccess = true }
            extras.find { it.id == 10 }?.takeIf { !it.isFailed() }
                ?.extractPayload<OduUciWatchdogPayload>(json)?.values
                ?.let { RouterTelemetryCache.watchdog = it; anySlowSuccess = true }
            extras.find { it.id == 11 }?.takeIf { !it.isFailed() }
                ?.extractPayload<OduWwanIfacePayload>(json)
                ?.let { RouterTelemetryCache.wwanIface = it; anySlowSuccess = true }
            extras.find { it.id == 12 }?.takeIf { !it.isFailed() }
                ?.extractPayload<OduUciRebootSchedulePayload>(json)?.values
                ?.let { RouterTelemetryCache.rebootSchedule = it; anySlowSuccess = true }
        }
        if (anySlowSuccess) {
            RouterTelemetryCache.lastSlowFetchAtMs = timestamp
        }
    }

    // HTTPS only: never downgrade router credentials or RPC traffic to plain HTTP.
    private suspend fun executeRpc(
        host: String,
        tag: String,
        jsonBody: String,
        timestamp: Long,
        httpClient: OkHttpClient = client,
        retryOnStaleSocket: Boolean = false
    ): String {
        val cleanHost = sanitizeHost(host)
        return RouterHttpClient.executePost(
            httpClient = httpClient,
            targetUrl = "https://$cleanHost/ubus/?t=$timestamp",
            tag = tag,
            jsonBody = jsonBody,
            host = cleanHost,
            retryOnStaleSocket = retryOnStaleSocket,
            emptyResponseError = ::emptyResponseError
        )
    }

    fun getCachedBandCapabilities(host: String): RouterBandCapabilities? {
        val cleanHost = runCatching { sanitizeHost(host) }.getOrNull() ?: return null
        val cached = RouterTelemetryCache.bandCaps
        return if (cached?.first == cleanHost) cached.second else null
    }

    suspend fun fetchSupportedBands(host: String, forceRefresh: Boolean = false): Result<RouterBandCapabilities> =
        withContext(Dispatchers.IO) {
            val cleanHost = try {
                sanitizeHost(host)
            } catch (e: IllegalArgumentException) {
                return@withContext Result.failure(e)
            }
            val cached = RouterTelemetryCache.bandCaps
            if (!forceRefresh && cached?.first == cleanHost) return@withContext Result.success(cached.second)
            runCatchingCancellable {
                val baseJs = RouterHttpClient.executeGet(
                    client,
                    "https://$cleanHost/js/config/config.js",
                    cleanHost,
                    ::emptyResponseError
                )
                val base = RouterConfigParser.parseBandCapabilities(baseJs)
                val devicePath = RouterConfigParser.parseDevicePath(baseJs)
                val override = devicePath?.let { path ->
                    runCatchingCancellable {
                        val devJs = RouterHttpClient.executeGet(
                            client,
                            "https://$cleanHost/js/config/$path/config.js",
                            cleanHost,
                            ::emptyResponseError
                        )
                        RouterConfigParser.parseBandCapabilities(devJs)
                    }.getOrNull()
                }
                val merged = if (override != null) RouterConfigParser.merge(base, override) else base
                RouterTelemetryCache.bandCaps = cleanHost to merged
                merged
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
                UserFacingApiException(text(R.string.api_auth_required, "This command needs a router login."))
            )
        }
        val cleanHost = try {
            sanitizeHost(creds.host)
        } catch (e: IllegalArgumentException) {
            return@withContext Result.failure(e)
        }

        RouterSessionState.activeWriteCommands.incrementAndGet()
        try {
            var activeToken = ZERO_TOKEN
            val initLoginResult = RouterSessionState.loginMutex.withLock {
                if (RouterSessionState.sessionHost != null && RouterSessionState.sessionHost != cleanHost) {
                    RouterSessionState.resetSessionLocked()
                }
                if (!RouterSessionState.isCurrentlyLoggedIn || RouterSessionState.sessionToken == ZERO_TOKEN) {
                    val res = loginLocked(cleanHost, creds.username, creds.password)
                    if (res.isFailure) return@withLock res
                } else if (!RouterSessionState.isDeveloperElevated) {
                    elevateDeveloperSessionLocked(cleanHost, RouterSessionState.sessionToken, creds.password)
                }
                activeToken = RouterSessionState.sessionToken
                Result.success(activeToken)
            }
            if (initLoginResult.isFailure) {
                return@withContext Result.failure(
                    initLoginResult.exceptionOrNull()
                        ?: UserFacingApiException(
                            text(R.string.api_auth_required, "This command needs a router login.")
                        )
                )
            }

            val firstAttempt = attemptWriteWithRetries(cleanHost, activeToken, service, method, paramsJson, tag)
            if (firstAttempt.isSuccess) return@withContext firstAttempt

            val firstError = firstAttempt.exceptionOrNull()
            if (firstError !is AccessDeniedException) {
                if (verifyApplied != null && isPostSendRestartDisconnect(firstError) &&
                    verifyWriteAppliedAfterRestart(cleanHost, verifyApplied, verifyPollDelayMs)
                ) {
                    return@withContext Result.success(true)
                }
                return@withContext firstAttempt
            }

            // Re-elevate on the existing token before forcing a re-login that invalidates the poller.
            val reelevated = RouterSessionState.loginMutex.withLock {
                if (RouterSessionState.sessionToken == activeToken && RouterSessionState.isCurrentlyLoggedIn) {
                    RouterSessionState.isDeveloperElevated = false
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
                    if (verifyApplied != null && isPostSendRestartDisconnect(secondError) &&
                        verifyWriteAppliedAfterRestart(cleanHost, verifyApplied, verifyPollDelayMs)
                    ) {
                        return@withContext Result.success(true)
                    }
                    return@withContext secondAttempt
                }
            }

            val relogin = RouterSessionState.loginMutex.withLock {
                if (RouterSessionState.sessionToken == activeToken || !RouterSessionState.isCurrentlyLoggedIn) {
                    RouterSessionState.resetSessionLocked()
                    loginLocked(cleanHost, creds.username, creds.password)
                } else {
                    RouterSessionState.isDeveloperElevated = false
                    elevateDeveloperSessionLocked(cleanHost, RouterSessionState.sessionToken, creds.password)
                    Result.success(RouterSessionState.sessionToken)
                }
            }
            if (relogin.isFailure) return@withContext Result.failure(relogin.exceptionOrNull() ?: firstError)

            val refreshedToken = relogin.getOrDefault(RouterSessionState.sessionToken)
            val finalAttempt = attemptWriteWithRetries(cleanHost, refreshedToken, service, method, paramsJson, tag)
            if (finalAttempt.isFailure && verifyApplied != null &&
                isPostSendRestartDisconnect(finalAttempt.exceptionOrNull()) &&
                verifyWriteAppliedAfterRestart(cleanHost, verifyApplied, verifyPollDelayMs)
            ) {
                return@withContext Result.success(true)
            }
            finalAttempt
        } finally {
            RouterSessionState.activeWriteCommands.decrementAndGet()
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
            val netInfo = fetchTelemetryInternal(host, isAuth = false, token = ZERO_TOKEN).getOrNull()?.netInfo
            if (netInfo != null) {
                if (verifyApplied(netInfo)) {
                    RouterSessionState.loginMutex.withLock { RouterSessionState.resetSessionLocked() }
                    return true
                }
                onlinePollsWithoutMatch++
                if (onlinePollsWithoutMatch >= VERIFY_ONLINE_MISMATCH_LIMIT) return false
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
        repeat(WRITE_MAX_ATTEMPTS) { attempt ->
            val result = runCatchingCancellable {
                executeWriteOnce(host, token, service, method, paramsJson, tag)
            }
            if (result.isSuccess) return Result.success(true)
            val error = result.exceptionOrNull()
            lastException = error
            if (error !is AccessDeniedException) {
                return Result.failure(
                    error ?: UserFacingApiException(
                        text(R.string.api_command_failed, "Could not run the command.", method)
                    )
                )
            }
            if (attempt < WRITE_MAX_ATTEMPTS - 1) delay(WRITE_RETRY_DELAY_MS)
        }
        return Result.failure(lastException ?: AccessDeniedException())
    }

    private suspend fun executeWriteOnce(
        host: String,
        token: String,
        service: String,
        method: String,
        paramsJson: String,
        tag: String
    ): Boolean {
        val timestamp = System.currentTimeMillis()
        val payload = UbusRpcBuilder.singleRawParams(json, 1, token, service, method, paramsJson)
        val resp = json.decodeFromString<List<UbusResponse>>(
            executeRpc(host, tag, payload, timestamp, httpClient = writeClient)
        ).firstOrNull() ?: throw emptyResponseError()

        if (resp.isAccessDenied()) {
            logWarn("Write $method returned -32002 (Access denied)")
            throw AccessDeniedException()
        }
        if (resp.isFailed()) {
            val code = resp.callStatus()
            logWarn("Write $method failed with status=$code error=${resp.error != null}")
            throw UserFacingApiException(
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
    internal open class UserFacingApiException(message: String, cause: Throwable? = null) : IOException(message, cause)
    internal class BadCredentialsException(message: String) : UserFacingApiException(message)
    internal class LoginLockedException(val lockSeconds: Int, message: String) : UserFacingApiException(message)

    suspend fun fetchNetInfo(): Result<OduNetInfoPayload> = withContext(Dispatchers.IO) {
        fetchTelemetry(RouterCredentials(isLoginEnabled = false)).map { it.netInfo }
    }
}
