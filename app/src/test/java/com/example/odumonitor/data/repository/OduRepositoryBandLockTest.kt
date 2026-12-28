package com.example.odumonitor.data.repository

import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.remote.OduApiService
import kotlinx.coroutines.runBlocking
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

class OduRepositoryBandLockTest {

    private data class RecordedCall(
        val method: String,
        val paramsJson: String
    )

    private lateinit var recordedCalls: MutableList<RecordedCall>

    private val testCreds = RouterCredentials(
        host = "192.168.254.1",
        username = "Admin",
        password = "secret",
        isLoginEnabled = true
    )

    @Before
    fun setUp() {
        recordedCalls = java.util.Collections.synchronizedList(mutableListOf())
        OduApiService(context = null, client = OkHttpClient()).resetSession()
        OduApiService.clearReauthCooldown()
    }

    @After
    fun tearDown() {
        OduApiService(context = null, client = OkHttpClient()).resetSession()
        OduApiService.clearReauthCooldown()
    }

    private fun buildMockRepository(
        netInfoResponder: () -> String,
        saBandlockResponder: (RecordedCall) -> String
    ): OduRepository {
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val bodyStr = buffer.readUtf8()
            val arr = Json.parseToJsonElement(bodyStr).jsonArray
            val firstParams = arr[0].jsonObject.getValue("params").jsonArray
            val firstMethod = firstParams[2].jsonPrimitive.content
            val firstParamsJson = firstParams[3].toString()

            val call = RecordedCall(firstMethod, firstParamsJson)
            recordedCalls.add(call)

            val respJson = if (arr.size > 1) {
                arr.map { el ->
                    val id = el.jsonObject.getValue("id").jsonPrimitive.content
                    val m = el.jsonObject.getValue("params").jsonArray[2].jsonPrimitive.content
                    when (m) {
                        "nwinfo_get_netinfo" -> """{"jsonrpc":"2.0","id":$id,"result":[0,${netInfoResponder()}]}"""
                        else -> """{"jsonrpc":"2.0","id":$id,"result":[0,{}]}"""
                    }
                }.joinToString(prefix = "[", postfix = "]", separator = ",")
            } else {
                when (firstMethod) {
                    "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                    "web_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_5g"}]}]"""
                    "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                    "nwinfo_get_netinfo" -> """[{"jsonrpc":"2.0","id":1,"result":[0,${netInfoResponder()}]}]"""
                    "nwinfo_set_sa_bandlock" -> saBandlockResponder(call)
                    else -> """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
                }
            }

            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val client = OkHttpClient.Builder().addInterceptor(interceptor).build()
        val apiService = OduApiService(context = null, client = client)
        return OduRepository(
            context = null,
            apiService = apiService,
            credentialsProvider = { testCreds }
        )
    }

    @Test
    fun `set5gBandLock on MC7500 sends only nr5g_sa_band_lock and succeeds`() = runBlocking {
        val repo = buildMockRepository(
            netInfoResponder = {
                """{"network_type":"ENDC","nr5g_nsa_band_lock":"","nr5g_sa_band_lock":"41,40"}"""
            },
            saBandlockResponder = { """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]""" }
        )

        repo.fetchCurrentSignalOnce()
        val result = repo.set5gBandLock("40")

        assertTrue(result.isSuccess)
        val bandCalls = recordedCalls.filter { it.method == "nwinfo_set_sa_bandlock" }
        assertEquals(1, bandCalls.size)
        assertEquals("""{"nr5g_sa_band_lock":"40"}""", bandCalls[0].paramsJson)
    }

    @Test
    fun `set5gBandLock syncs best-effort NSA lock when firmware reports non-empty nr5g_nsa_band_lock`() = runBlocking {
        val repo = buildMockRepository(
            netInfoResponder = {
                """{"network_type":"ENDC","nr5g_nsa_band_lock":"41","nr5g_sa_band_lock":"41"}"""
            },
            saBandlockResponder = { call ->
                if (call.paramsJson.contains("nr5g_type")) {
                    """[{"jsonrpc":"2.0","id":1,"result":[1,{}]}]"""
                } else {
                    """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
                }
            }
        )

        repo.fetchCurrentSignalOnce()
        val result = repo.set5gBandLock("40")

        assertTrue(result.isSuccess)
        val bandCalls = recordedCalls.filter { it.method == "nwinfo_set_sa_bandlock" }
        assertEquals(2, bandCalls.size)
        assertEquals("""{"nr5g_sa_band_lock":"40"}""", bandCalls[0].paramsJson)
        assertEquals("""{"nr5g_band":"40","nr5g_type":"1"}""", bandCalls[1].paramsJson)
    }

    @Test
    fun `resetAllLocks unlocks 4g cell, 5g cell, 4g bands, and 5g bands using verified payloads`() = runBlocking {
        val repo = buildMockRepository(
            netInfoResponder = {
                """{"network_type":"ENDC","nr5g_nsa_band_lock":"","nr5g_sa_band_lock":"40","lte_band_lock":"5"}"""
            },
            saBandlockResponder = { """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]""" }
        )

        val result = repo.resetAllLocks(
            effective4gBands = listOf(3, 5),
            effective5gBands = listOf(40, 41)
        )

        assertTrue(result.isSuccess)
        val writes = recordedCalls.filter {
            it.method in setOf(
                "nwinfo_lock_lte_cell",
                "nwinfo_lock_nr_cell",
                "nwinfo_set_lte_ext_band",
                "nwinfo_set_sa_bandlock"
            )
        }
        assertEquals(
            listOf(
                RecordedCall("nwinfo_lock_lte_cell", """{"lock_lte_pci":"0","lock_lte_earfcn":"0","source_module":"web"}"""),
                RecordedCall("nwinfo_lock_nr_cell", """{"lock_nr_pci":"0","lock_nr_earfcn":"0","lock_nr_cell_band":"0","source_module":"web"}"""),
                RecordedCall("nwinfo_set_lte_ext_band", """{"lte_band":"3,5"}"""),
                RecordedCall("nwinfo_set_sa_bandlock", """{"nr5g_sa_band_lock":"40,41"}""")
            ),
            writes
        )
    }
}
