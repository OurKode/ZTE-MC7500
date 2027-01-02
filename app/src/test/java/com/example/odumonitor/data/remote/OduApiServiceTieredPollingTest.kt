package com.example.odumonitor.data.remote

import com.example.odumonitor.data.local.RouterCredentials
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OduApiServiceTieredPollingTest {

    private val creds = RouterCredentials(
        host = "192.168.254.1",
        username = "Admin",
        password = "secret",
        isLoginEnabled = true
    )

    @Before
    fun setUp() {
        OduApiService(context = null, client = OkHttpClient()).resetSessionForTesting()
        OduApiService.clearReauthCooldown()
    }

    @After
    fun tearDown() {
        OduApiService(context = null, client = OkHttpClient()).resetSessionForTesting()
        OduApiService.clearReauthCooldown()
    }

    @Test
    fun `second poll sends only fast calls while preserving cached sim and slow payloads`() = runTest {
        val batchMethods = mutableListOf<List<String>>()
        val extrasBatchMethods = mutableListOf<List<String>>()
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val arr = Json.parseToJsonElement(buffer.readUtf8()).jsonArray
            val methods = arr.map { it.jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content }
            if (methods.firstOrNull() == "nwinfo_get_netinfo") {
                batchMethods.add(methods)
            } else if (request.header("Z-Tag") == "odu_slow_extras") {
                extrasBatchMethods.add(methods)
            }
            val respJson = arr.map { el ->
                val id = el.jsonObject.getValue("id").jsonPrimitive.content
                val method = el.jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content
                when (method) {
                    "web_login_info" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"zte_web_sault":"SALT"}]}"""
                    "web_login" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"result":0,"ubus_rpc_session":"tok_tier"}]}"""
                    "web_developer_option_login" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"result":0}]}"""
                    "nwinfo_get_netinfo" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"network_type":"ENDC","nr5g_action_band":"n40"}]}"""
                    "router_get_status" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"mwan_wanlan1_wan_ipaddr":"10.0.0.1"}]}"""
                    "get_wwandst" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"real_rx_speed":1000,"real_tx_speed":500}]}"""
                    "get_sim_info" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"msisdn":"+6281111"}]}"""
                    "router_get_user_list_num" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"access_total_num":2}]}"""
                    "get_cpu_temp" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"cpuss_temp":51}]}"""
                    "get_device_info" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"device_uptime":"1234","meminfo":{"total":"84600","free":"11984","avaliable":"30508"}}]}"""
                    "get" -> {
                        val section = el.jsonObject.getValue("params").jsonArray[3].jsonObject["section"]?.jsonPrimitive?.content
                        when (section) {
                            "odu_as_mode" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"values":{"as_mode":"auto"}}]}"""
                            "watchdog" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"values":{"enable":"1","url":"8.8.8.8","time_gap":"60","ping_times":"3"}}]}"""
                            "reboot_schedule" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"values":{"reboot_schedule_enable":"1","reboot_schedule_mode":"2","reboot_dow":"1","reboot_hour1":"4","reboot_min1":"0"}}]}"""
                            else -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"values":{"wa_inner_version":"BD_MC7500_V1.0.0B08","hardware_version":"MC7500HW_1.0.0","model_name":"MC7500","device_market_name":"G5 Plus"}}]}"""
                        }
                    }
                    "get_wwaniface" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"connect_status":"ppp_connected"}]}"""
                    else -> """{"jsonrpc":"2.0","id":$id,"result":[0,{}]}"""
                }
            }.joinToString(prefix = "[", postfix = "]", separator = ",")
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val api = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val first = api.fetchTelemetry(creds).getOrThrow()
        val second = api.fetchTelemetry(creds).getOrThrow()
        val forced = api.fetchTelemetry(creds, forceSlowRefresh = true).getOrThrow()

        assertEquals(3, batchMethods.size)
        assertEquals(8, batchMethods[0].size)
        assertEquals(listOf("nwinfo_get_netinfo", "router_get_status", "get_wwandst"), batchMethods[1])
        assertEquals(8, batchMethods[2].size)
        assertEquals(2, extrasBatchMethods.size)
        assertEquals(listOf("get", "get", "get_wwaniface", "get"), extrasBatchMethods[0])
        assertEquals(listOf("get", "get", "get_wwaniface", "get"), extrasBatchMethods[1])

        assertEquals("+6281111", first.simInfo?.msisdn)
        assertEquals("+6281111", second.simInfo?.msisdn)
        assertEquals(2, second.userListNum?.accessTotalNum)
        assertEquals("51", second.thermal?.cpussTemp)
        assertEquals("BD_MC7500_V1.0.0B08", second.commonConfig?.waInnerVersion)
        assertEquals("MC7500HW_1.0.0", second.commonConfig?.hardwareVersion)
        assertEquals("auto", second.antennaMode?.asMode)
        assertEquals("1", second.watchdog?.enable)
        assertEquals("ppp_connected", second.wwanIface?.connectStatus)
        assertEquals("2", second.rebootSchedule?.rebootScheduleMode)
        assertEquals("4", second.rebootSchedule?.rebootHour1)
        assertTrue(forced.isLoggedIn)
    }

    @Test
    fun `guest poll fetches common_config once and caches it without auth`() = runTest {
        val batchMethods = mutableListOf<List<String>>()
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val arr = Json.parseToJsonElement(buffer.readUtf8()).jsonArray
            batchMethods.add(arr.map { it.jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content })
            val respJson = arr.map { el ->
                val id = el.jsonObject.getValue("id").jsonPrimitive.content
                val method = el.jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content
                when (method) {
                    "nwinfo_get_netinfo" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"network_type":"ENDC"}]}"""
                    "get" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"values":{"wa_inner_version":"BD_GUEST_FW","model_name":"MC7500"}}]}"""
                    else -> """{"jsonrpc":"2.0","id":$id,"result":[0,{}]}"""
                }
            }.joinToString(prefix = "[", postfix = "]", separator = ",")
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val guestCreds = creds.copy(isLoginEnabled = false, password = "")
        val api = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val first = api.fetchTelemetry(guestCreds).getOrThrow()
        val second = api.fetchTelemetry(guestCreds).getOrThrow()

        assertEquals(listOf("nwinfo_get_netinfo", "get"), batchMethods[0])
        assertEquals(listOf("nwinfo_get_netinfo"), batchMethods[1])
        assertEquals("BD_GUEST_FW", first.commonConfig?.waInnerVersion)
        assertEquals("BD_GUEST_FW", second.commonConfig?.waInnerVersion)
    }

    @Test
    fun `telemetry poll retries once with Connection close after ProtocolException`() = runTest {
        var attempts = 0
        var secondHadClose = false
        val interceptor = Interceptor { chain ->
            attempts++
            if (attempts == 1) {
                throw java.net.ProtocolException("Unexpected status line: 0")
            }
            secondHadClose = chain.request().header("Connection") == "close"
            val respJson = """[{"jsonrpc":"2.0","id":1,"result":[0,{"network_type":"ENDC"}]},{"jsonrpc":"2.0","id":8,"result":[0,{"values":{"wa_inner_version":"FW_OK"}}]}]"""
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val guestCreds = creds.copy(isLoginEnabled = false, password = "")
        val api = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val result = api.fetchTelemetry(guestCreds).getOrThrow()

        assertEquals(2, attempts)
        assertTrue(secondHadClose)
        assertEquals("ENDC", result.netInfo.networkType)
    }

    @Test
    fun `guest poll does not retry on timeout`() = runTest {
        var attempts = 0
        val interceptor = Interceptor {
            attempts++
            throw java.net.SocketTimeoutException("connect timed out")
        }
        val guestCreds = creds.copy(isLoginEnabled = false, password = "")
        val api = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val result = api.fetchTelemetry(guestCreds)

        assertTrue(result.isFailure)
        assertEquals(1, attempts)
    }

    @Test
    fun `authenticated login timeout short-circuits without guest fallback`() = runTest {
        var attempts = 0
        val interceptor = Interceptor {
            attempts++
            throw java.net.SocketTimeoutException("connect timed out")
        }
        val api = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val result = api.fetchTelemetry(creds)

        assertTrue(result.isFailure)
        assertEquals(1, attempts)
    }

    @Test
    fun `authenticated fetch timeout does not fall back to guest polling`() = runTest {
        var telemetryAttempts = 0
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val arr = Json.parseToJsonElement(buffer.readUtf8()).jsonArray
            val firstMethod = arr.first().jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content
            if (firstMethod == "nwinfo_get_netinfo") {
                telemetryAttempts++
                throw java.net.SocketTimeoutException("read timed out")
            }
            val respJson = arr.map { el ->
                val id = el.jsonObject.getValue("id").jsonPrimitive.content
                val method = el.jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content
                when (method) {
                    "web_login_info" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"zte_web_sault":"SALT"}]}"""
                    "web_login" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"result":0,"ubus_rpc_session":"tok_timeout"}]}"""
                    "web_developer_option_login" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"result":0}]}"""
                    else -> """{"jsonrpc":"2.0","id":$id,"result":[0,{}]}"""
                }
            }.joinToString(prefix = "[", postfix = "]", separator = ",")
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val api = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val result = api.fetchTelemetry(creds)

        assertTrue(result.isFailure)
        assertEquals(1, telemetryAttempts)
    }

    @Test
    fun `authenticated fetch session failure still falls back to guest polling`() = runTest {
        val tokensSeen = mutableListOf<String>()
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val arr = Json.parseToJsonElement(buffer.readUtf8()).jsonArray
            val firstParams = arr.first().jsonObject.getValue("params").jsonArray
            val firstToken = firstParams[0].jsonPrimitive.content
            val firstMethod = firstParams[2].jsonPrimitive.content
            if (firstMethod == "nwinfo_get_netinfo") {
                tokensSeen.add(firstToken)
            }
            val respJson = arr.map { el ->
                val id = el.jsonObject.getValue("id").jsonPrimitive.content
                val token = el.jsonObject.getValue("params").jsonArray[0].jsonPrimitive.content
                val method = el.jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content
                when {
                    method == "web_login_info" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"zte_web_sault":"SALT"}]}"""
                    method == "web_login" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"result":0,"ubus_rpc_session":"tok_exp"}]}"""
                    method == "web_developer_option_login" -> """{"jsonrpc":"2.0","id":$id,"result":[0,{"result":0}]}"""
                    method == "nwinfo_get_netinfo" && token != "00000000000000000000000000000000" ->
                        """{"jsonrpc":"2.0","id":$id,"error":{"code":-32002,"message":"Access denied"}}"""
                    method == "nwinfo_get_netinfo" ->
                        """{"jsonrpc":"2.0","id":$id,"result":[0,{"network_type":"ENDC"}]}"""
                    else -> """{"jsonrpc":"2.0","id":$id,"result":[0,{}]}"""
                }
            }.joinToString(prefix = "[", postfix = "]", separator = ",")
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val api = OduApiService(context = null, client = OkHttpClient.Builder().addInterceptor(interceptor).build())

        val result = api.fetchTelemetry(creds).getOrThrow()

        assertEquals(false, result.isLoggedIn)
        assertEquals("ENDC", result.netInfo.networkType)
        assertTrue(tokensSeen.contains("00000000000000000000000000000000"))
    }
}
