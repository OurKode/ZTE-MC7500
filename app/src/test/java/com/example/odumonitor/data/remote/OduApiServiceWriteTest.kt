package com.example.odumonitor.data.remote

import com.example.odumonitor.data.local.RouterCredentials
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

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
        recordedCalls = mutableListOf()
        OduApiService(context = null, client = OkHttpClient()).resetSession()
        OduApiService.clearReauthCooldown()
    }

    @After
    fun tearDown() {
        OduApiService(context = null, client = OkHttpClient()).resetSession()
        OduApiService.clearReauthCooldown()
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
    fun `login elevates developer session and tolerates non-zero developer login result`() = runBlocking {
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
        // Developer salt + developer login must use the newly issued session token, not ZERO_TOKEN
        assertEquals("00000000000000000000000000000000", recordedCalls[0].sessionToken)
        assertEquals("00000000000000000000000000000000", recordedCalls[1].sessionToken)
        assertEquals("tok_primary_1", recordedCalls[2].sessionToken)
        assertEquals("tok_primary_1", recordedCalls[3].sessionToken)
        assertEquals(setOf("password"), recordedCalls[3].paramsKeys)
        assertFalse(recordedCalls[3].paramsKeys.contains("username"))
    }

    @Test
    fun `executeAuthenticatedCommand retries spurious -32002 without re-logging in`() = runBlocking {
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
    fun `executeAuthenticatedCommand re-authenticates after 5 -32002s and retries with fresh token`() = runBlocking {
        var loginCount = 0
        var writeAttempts = 0
        val service = buildMockService { call, _ ->
            when (call.method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT1234"}]}]"""
                "web_login" -> {
                    loginCount++
                    """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_$loginCount"}]}]"""
                }
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                "nwinfo_set_netselect" -> {
                    writeAttempts++
                    // First 5 attempts fail with -32002 on tok_1; after relogin (tok_2), 6th fails -32002, 7th succeeds
                    if (writeAttempts <= 6) {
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
        assertEquals(7, writeAttempts)
        val writeTokens = recordedCalls.filter { it.method == "nwinfo_set_netselect" }.map { it.sessionToken }
        assertEquals(listOf("tok_1", "tok_1", "tok_1", "tok_1", "tok_1", "tok_2", "tok_2"), writeTokens)
    }

    @Test
    fun `login fails fast when router reports login_fail_lock_lefttime`() = runBlocking {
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
}
