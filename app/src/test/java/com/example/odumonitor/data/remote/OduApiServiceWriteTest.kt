package com.example.odumonitor.data.remote

import com.example.odumonitor.data.local.RouterCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class OduApiServiceWriteTest {

    private data class RecordedCall(
        val sessionToken: String,
        val service: String,
        val method: String,
        val paramsKeys: Set<String>
    )

    private lateinit var recordedCalls: MutableList<RecordedCall>

    @Before
    fun setUp() {
        recordedCalls = java.util.Collections.synchronizedList(mutableListOf())
        OduApiService(context = null, client = OkHttpClient()).resetSessionForTesting()
        OduApiService.clearReauthCooldown()
        OduApiService.clearBandCapabilitiesCache()
    }

    @After
    fun tearDown() {
        OduApiService(context = null, client = OkHttpClient()).resetSessionForTesting()
        OduApiService.clearReauthCooldown()
        OduApiService.clearBandCapabilitiesCache()
    }

    private fun buildMockService(responder: (RecordedCall, Int) -> String): OduApiService {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val bodyStr = buffer.readUtf8()
            val arr = Json.parseToJsonElement(bodyStr).jsonArray
            val first = arr[0].jsonObject
            val params = first.getValue("params").jsonArray
            val call = RecordedCall(
                sessionToken = params[0].jsonPrimitive.content,
                service = params[1].jsonPrimitive.content,
                method = params[2].jsonPrimitive.content,
                paramsKeys = params[3].jsonObject.keys
            )
            recordedCalls.add(call)
            val respJson = responder(call, recordedCalls.size)
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val client = OkHttpClient.Builder().addInterceptor(interceptor).build()
        return OduApiService(context = null, client = client)
    }

    @Test
    fun `login elevates developer session and tolerates non-zero developer login result`() = runTest {
        var devCalls = 0
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_primary_1"}]}]"""
                "web_developer_option_login" -> {
                    devCalls++
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":-1}]}]"""
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val res = service.login("192.168.254.1", "Admin", "secret")

        assertTrue(res.isSuccess)
        assertEquals("tok_primary_1", res.getOrNull())
        assertEquals(1, devCalls)
        assertEquals(
            listOf("web_login_info", "web_login", "web_login_info", "web_developer_option_login"),
            recordedCalls.map { it.method }
        )
        assertEquals("00000000000000000000000000000000", recordedCalls[0].sessionToken)
        assertEquals("00000000000000000000000000000000", recordedCalls[1].sessionToken)
        assertEquals("tok_primary_1", recordedCalls[2].sessionToken)
        assertEquals("tok_primary_1", recordedCalls[3].sessionToken)
        assertEquals(setOf("password"), recordedCalls[3].paramsKeys)
        assertFalse(recordedCalls[3].paramsKeys.contains("username"))
    }

    @Test
    fun `executeAuthenticatedCommand retries spurious -32002 without re-logging in`() = runTest {
        var writeAttempts = 0
        var loginCount = 0
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> {
                    loginCount++
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_1"}]}]"""
                }
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_netselect" -> {
                    writeAttempts++
                    if (writeAttempts < 3) {
                        """[{"jsonrpc":"2.0","id":1,"error":{"code":-32002,"message":"Access denied"}}]"""
                    } else {
                        """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
                    }
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        val res = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_netselect",
            paramsJson = UbusPayloads.networkSelect("Only_5G"),
            tag = "nwinfo_set_netselect"
        )

        assertTrue(res.isSuccess)
        assertEquals(1, loginCount)
        assertEquals(3, writeAttempts)
    }

    @Test
    fun `executeAuthenticatedCommand re-elevates then re-authenticates after repeated -32002s`() = runTest {
        var loginCount = 0
        var devLoginCount = 0
        var writeAttempts = 0
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> {
                    loginCount++
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_$loginCount"}]}]"""
                }
                "web_developer_option_login" -> {
                    devLoginCount++
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                }
                "nwinfo_set_netselect" -> {
                    writeAttempts++
                    if (writeAttempts <= 11) {
                        """[{"jsonrpc":"2.0","id":1,"error":{"code":-32002,"message":"Access denied"}}]"""
                    } else {
                        """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
                    }
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        val res = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_netselect",
            paramsJson = UbusPayloads.networkSelect("Only_5G"),
            tag = "nwinfo_set_netselect"
        )

        assertTrue(res.isSuccess)
        assertEquals(2, loginCount)
        assertEquals(3, devLoginCount)
        assertEquals(12, writeAttempts)
        val writeTokens = recordedCalls.filter { it.method == "nwinfo_set_netselect" }.map { it.sessionToken }
        assertEquals(List(10) { "tok_1" } + listOf("tok_2", "tok_2"), writeTokens)
    }

    @Test
    fun `login fails fast when router reports login_fail_lock_lefttime`() = runTest {
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234","login_fail_num":3,"login_fail_lock_lefttime":45}]}]"""
                else -> error("Should not call ${call.method} while locked")
            }
        }

        val res = service.login("192.168.254.1", "Admin", "secret")

        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("45") == true)
        assertEquals(listOf("web_login_info"), recordedCalls.map { it.method })
    }

    @Test
    fun `concurrent fetchTelemetry receiving -32002 on stale token does not re-login or kill refreshed token`() = runTest {
        val loginCount = AtomicInteger(0)
        val pollStarted = CountDownLatch(1)
        val writeFinished = CountDownLatch(1)
        val validNetInfoJson = """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC","signalbar":"5","lte_rsrp":-80,"lte_rsrq":-8,"lte_snr":"15","nr5g_rsrp":-78,"nr5g_rsrq":-10,"nr5g_snr":"18"}]}]"""
        val expiredBatchJson = """[{"jsonrpc":"2.0","id":1,"error":{"code":-32002,"message":"Access denied"}}]"""

        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> {
                    val count = loginCount.incrementAndGet()
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_$count"}]}]"""
                }
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_netselect" -> {
                    if (call.sessionToken == "tok_1") {
                        """[{"jsonrpc":"2.0","id":1,"error":{"code":-32002,"message":"Access denied"}}]"""
                    } else {
                        """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
                    }
                }
                "nwinfo_get_netinfo" -> {
                    if (call.sessionToken == "tok_1") {
                        pollStarted.countDown()
                        assertTrue("Timed out waiting for write rotation", writeFinished.await(5, TimeUnit.SECONDS))
                        expiredBatchJson
                    } else {
                        validNetInfoJson
                    }
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        assertTrue(service.login(creds.host, creds.username, creds.password).isSuccess)
        assertEquals(1, loginCount.get())

        val pollDeferred = async(Dispatchers.IO) { service.fetchTelemetry(creds) }
        assertTrue("Timed out waiting for stale poll start", pollStarted.await(5, TimeUnit.SECONDS))

        val writeRes = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_netselect",
            paramsJson = UbusPayloads.networkSelect("Only_5G"),
            tag = "nwinfo_set_netselect"
        )
        assertTrue(writeRes.isSuccess)
        assertEquals(2, loginCount.get())

        writeFinished.countDown()
        val pollRes = pollDeferred.await()

        assertTrue(pollRes.isSuccess)
        assertEquals(true, pollRes.getOrNull()?.isLoggedIn)
        assertEquals(2, loginCount.get())
        assertTrue(OduApiService.isCurrentlyLoggedIn)
    }

    @Test
    fun `fetchTelemetry does not reset session on -32002 while write command is active`() = runTest {
        val loginCount = AtomicInteger(0)
        val writeInFlight = CountDownLatch(1)
        val pollFinished = CountDownLatch(1)
        val validNetInfoJson = """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC","signalbar":"5","lte_rsrp":-80}]}]"""
        val expiredBatchJson = """[{"jsonrpc":"2.0","id":1,"error":{"code":-32002,"message":"Access denied"}}]"""

        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> {
                    val count = loginCount.incrementAndGet()
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_$count"}]}]"""
                }
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_netselect" -> {
                    writeInFlight.countDown()
                    assertTrue("Timed out waiting for poll completion", pollFinished.await(5, TimeUnit.SECONDS))
                    """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
                }
                "nwinfo_get_netinfo" -> {
                    if (call.sessionToken == "00000000000000000000000000000000") {
                        validNetInfoJson
                    } else {
                        expiredBatchJson
                    }
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        assertTrue(service.login(creds.host, creds.username, creds.password).isSuccess)
        assertEquals(1, loginCount.get())

        val writeDeferred = async(Dispatchers.IO) {
            service.executeAuthenticatedCommand(
                creds = creds,
                service = "zte_nwinfo_api",
                method = "nwinfo_set_netselect",
                paramsJson = UbusPayloads.networkSelect("Only_5G"),
                tag = "nwinfo_set_netselect"
            )
        }
        assertTrue("Timed out waiting for write to start", writeInFlight.await(5, TimeUnit.SECONDS))

        val pollRes = service.fetchTelemetry(creds)
        pollFinished.countDown()
        val writeRes = writeDeferred.await()

        assertTrue(pollRes.isSuccess)
        assertEquals(false, pollRes.getOrNull()?.isLoggedIn)
        assertTrue(writeRes.isSuccess)
        assertEquals(1, loginCount.get())
        assertTrue(OduApiService.isCurrentlyLoggedIn)
    }

    @Test
    fun `executeAuthenticatedCommand sends MC7500 band lock methods and keys`() = runTest {
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_band"}]}]"""
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_lte_ext_band",
                "nwinfo_set_sa_bandlock" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        val res4g = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_lte_ext_band",
            paramsJson = UbusPayloads.lock4gBands("1,3,8"),
            tag = "nwinfo_set_lte_ext_band"
        )
        val res5g = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_sa_bandlock",
            paramsJson = UbusPayloads.lock5gBands("40,78"),
            tag = "nwinfo_set_sa_bandlock"
        )

        assertTrue(res4g.isSuccess)
        assertTrue(res5g.isSuccess)
        val bandCalls = recordedCalls.filter {
            it.method == "nwinfo_set_lte_ext_band" || it.method == "nwinfo_set_sa_bandlock"
        }
        assertEquals(2, bandCalls.size)
        assertEquals("zte_nwinfo_api", bandCalls[0].service)
        assertEquals("nwinfo_set_lte_ext_band", bandCalls[0].method)
        assertEquals(setOf("lte_band"), bandCalls[0].paramsKeys)
        assertEquals("zte_nwinfo_api", bandCalls[1].service)
        assertEquals("nwinfo_set_sa_bandlock", bandCalls[1].method)
        assertEquals(setOf("nr5g_sa_band_lock"), bandCalls[1].paramsKeys)
    }

    @Test
    fun `routerCookieJar stores quoted webtoken, rotates, isolates hosts, and clears on reset`() {
        val jar = OduApiService.sharedCookieJar
        jar.clear()
        val routerUrl = "https://192.168.254.1/ubus/?t=1".toHttpUrl()
        val otherUrl = "https://192.168.1.1/ubus/?t=1".toHttpUrl()

        val initialCookie = Cookie.parse(
            routerUrl,
            """webtoken="D926CCA3E059A3E9A021F257A3505BD55B5583C8A23395A0DB4721BF83D0CF14";path=/;HttpOnly"""
        )!!
        jar.saveFromResponse(routerUrl, listOf(initialCookie))

        val loaded = jar.loadForRequest(routerUrl)
        assertEquals(1, loaded.size)
        assertEquals("webtoken", loaded[0].name)
        assertEquals(""""D926CCA3E059A3E9A021F257A3505BD55B5583C8A23395A0DB4721BF83D0CF14"""", loaded[0].value)
        assertTrue(jar.loadForRequest(otherUrl).isEmpty())

        val rotatedCookie = Cookie.parse(
            routerUrl,
            """webtoken="NEWTOKEN1234";path=/;HttpOnly"""
        )!!
        jar.saveFromResponse(routerUrl, listOf(rotatedCookie))
        val afterRotate = jar.loadForRequest(routerUrl)
        assertEquals(1, afterRotate.size)
        assertEquals(""""NEWTOKEN1234"""", afterRotate[0].value)

        OduApiService(context = null, client = OkHttpClient()).resetSessionForTesting()
        assertTrue(jar.loadForRequest(routerUrl).isEmpty())
    }

    @Test
    fun `executeAuthenticatedCommand verifies applied state after read timeout on router restart`() = runTest {
        var netinfoProbes = 0
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_rst"}]}]"""
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_lte_ext_band" -> throw SocketTimeoutException("timeout")
                "nwinfo_get_netinfo" -> {
                    netinfoProbes++
                    if (netinfoProbes == 1) throw SocketTimeoutException("failed to connect to /192.168.254.1")
                    """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC","lte_band_lock":"0x000000014","wan_active_band":"LTE BAND 3"}]}]"""
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        val res = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_lte_ext_band",
            paramsJson = UbusPayloads.lock4gBands("3,5"),
            tag = "nwinfo_set_lte_ext_band",
            verifyApplied = { it.lteBandLock == "0x000000014" },
            verifyPollDelayMs = 0L
        )

        assertTrue(res.isSuccess)
        assertEquals(2, netinfoProbes)
        assertFalse(OduApiService.isCurrentlyLoggedIn)
    }

    @Test
    fun `executeAuthenticatedCommand does not verify on connect timeout`() = runTest {
        var netinfoProbes = 0
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_conn"}]}]"""
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_lte_ext_band" -> throw SocketTimeoutException("failed to connect to /192.168.254.1")
                "nwinfo_get_netinfo" -> {
                    netinfoProbes++
                    """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC","lte_band_lock":"0x000000014"}]}]"""
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        val res = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_lte_ext_band",
            paramsJson = UbusPayloads.lock4gBands("3,5"),
            tag = "nwinfo_set_lte_ext_band",
            verifyApplied = { it.lteBandLock == "0x000000014" },
            verifyPollDelayMs = 0L
        )

        assertTrue(res.isFailure)
        assertEquals(0, netinfoProbes)
    }

    @Test
    fun `executeAuthenticatedCommand fails verification when router comes back with old band lock`() = runTest {
        var netinfoProbes = 0
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_old"}]}]"""
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_lte_ext_band" -> throw SocketTimeoutException("timeout")
                "nwinfo_get_netinfo" -> {
                    netinfoProbes++
                    """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC","lte_band_lock":"0x000000010"}]}]"""
                }
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        val res = service.executeAuthenticatedCommand(
            creds = creds,
            service = "zte_nwinfo_api",
            method = "nwinfo_set_lte_ext_band",
            paramsJson = UbusPayloads.lock4gBands("3,5"),
            tag = "nwinfo_set_lte_ext_band",
            verifyApplied = { it.lteBandLock == "0x000000014" },
            verifyPollDelayMs = 0L
        )

        assertTrue(res.isFailure)
        assertEquals(5, netinfoProbes)
    }

    @Test
    fun `sanitizeHost strips scheme path query and rejects malformed hosts`() {
        assertEquals("192.168.254.1", OduApiService.sanitizeHost("192.168.254.1"))
        assertEquals("192.168.254.1", OduApiService.sanitizeHost("  https://192.168.254.1/  "))
        assertEquals("192.168.254.1", OduApiService.sanitizeHost("http://192.168.254.1/ubus?x=1"))
        assertEquals("192.168.254.1", OduApiService.sanitizeHost("   "))
        assertEquals("192.168.254.1:8443", OduApiService.sanitizeHost("https://192.168.254.1:8443/ubus"))
        assertEquals("[fe80::1]:8443", OduApiService.sanitizeHost("https://[fe80::1]:8443/ubus"))
        assertEquals("[2001:db8::1]", OduApiService.sanitizeHost("2001:db8::1"))
        assertTrue(runCatching { OduApiService.sanitizeHost("user:pass@192.168.254.1") }.isFailure)
        assertTrue(runCatching { OduApiService.sanitizeHost("192.168.254.1 extra") }.isFailure)
        assertTrue(runCatching { OduApiService.sanitizeHost("192.168.254.1\r\nX:1") }.isFailure)
    }

    @Test
    fun `fetchTelemetry stops auto-login after wrong credentials until cleared`() = runTest {
        val loginAttempts = AtomicInteger(0)
        val validNetInfoJson = """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC","signalbar":"5","lte_rsrp":-80}]}]"""
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> {
                    loginAttempts.incrementAndGet()
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":3}]}]"""
                }
                "nwinfo_get_netinfo" -> validNetInfoJson
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "wrong", isLoginEnabled = true)
        assertTrue(service.fetchTelemetry(creds).isSuccess)
        assertTrue(service.fetchTelemetry(creds).isSuccess)
        assertTrue(service.fetchTelemetry(creds).isSuccess)
        assertEquals(1, loginAttempts.get())

        OduApiService.clearReauthCooldown()
        assertTrue(service.fetchTelemetry(creds).isSuccess)
        assertEquals(2, loginAttempts.get())
    }

    @Test
    fun `fetchTelemetry respects router login_fail_lock_lefttime without retrying immediately`() = runTest {
        val saltAttempts = AtomicInteger(0)
        val validNetInfoJson = """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC","signalbar":"5","lte_rsrp":-80}]}]"""
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> {
                    saltAttempts.incrementAndGet()
                    """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234","login_fail_lock_lefttime":60}]}]"""
                }
                "nwinfo_get_netinfo" -> validNetInfoJson
                else -> error("Unexpected method: ${call.method}")
            }
        }

        val creds = RouterCredentials(host = "192.168.254.1", username = "Admin", password = "secret", isLoginEnabled = true)
        assertTrue(service.fetchTelemetry(creds).isSuccess)
        assertTrue(service.fetchTelemetry(creds).isSuccess)
        assertEquals(1, saltAttempts.get())
    }

    @Test
    fun `fetchSupportedBands caches MC8830 device config and avoids repeat fetches`() = runTest {
        val requestedUrls = mutableListOf<String>()
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val url = request.url.toString()
            requestedUrls.add(url)
            val body = when {
                url.endsWith("/js/config/config.js") -> """define(function(){var e={DEVICE:"cpe/MC8830"};return e;});"""
                url.endsWith("/js/config/cpe/MC8830/config.js") ->
                    """define(function(){return{FREQUENCY_TYPE_4G:[3,5],FREQUENCY_TYPE_SA:[40,41],FREQUENCY_TYPE_NSA:[40,41]};});"""
                else -> error("Unexpected URL: $url")
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/javascript".toMediaType()))
                .build()
        }
        val service = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val first = service.fetchSupportedBands("192.168.254.1")
        val second = service.fetchSupportedBands("192.168.254.1")

        assertTrue(first.isSuccess)
        assertTrue(second.isSuccess)
        assertEquals(listOf(3, 5), first.getOrNull()?.lte4gBands)
        assertEquals(listOf(40, 41), first.getOrNull()?.effective5gBands)
        assertEquals(2, requestedUrls.size)
    }

    @Test
    fun `fetchSupportedBands rejects config response larger than 256 KB`() = runTest {
        val oversized = "a".repeat(262_145)
        val interceptor = Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(oversized.toResponseBody("application/javascript".toMediaType()))
                .build()
        }
        val service = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val result = service.fetchSupportedBands("192.168.254.1")

        assertTrue(result.isFailure)
    }
}
