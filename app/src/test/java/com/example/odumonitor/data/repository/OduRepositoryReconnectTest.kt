package com.example.odumonitor.data.repository

import com.example.odumonitor.data.local.RouterCredentials
import com.example.odumonitor.data.remote.OduApiService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
import org.junit.Before
import org.junit.Test
import java.util.Collections

class OduRepositoryReconnectTest {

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
    fun `reconnectDataSession finishes re-enable even if caller job is cancelled`() = runTest {
        val wwanEnableValues = Collections.synchronizedList(mutableListOf<Int>())
        val interceptor = Interceptor { chain ->
            val request = chain.request()
            val buffer = Buffer()
            request.body?.writeTo(buffer)
            val arr = Json.parseToJsonElement(buffer.readUtf8()).jsonArray
            val params = arr[0].jsonObject.getValue("params").jsonArray
            val method = params[2].jsonPrimitive.content
            if (method == "set_wwaniface") {
                val enableVal = params[3].jsonObject.getValue("enable").jsonPrimitive.content.toInt()
                wwanEnableValues.add(enableVal)
            }
            val respJson = when (method) {
                "web_login_info" -> """[{"jsonrpc":"2.0","id":1,"result":[0,{"zte_web_sault":"SALT"}]}]"""
                "web_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0,"ubus_rpc_session":"tok_recon"}]}]"""
                "web_developer_option_login" -> """[{"jsonrpc":"2.0","id":2,"result":[0,{"result":0}]}]"""
                else -> """[{"jsonrpc":"2.0","id":1,"result":[0,{}]}]"""
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        val apiService = OduApiService(
            context = null,
            client = OkHttpClient.Builder().addInterceptor(interceptor).build()
        )
        val repository = OduRepository(
            context = null,
            apiService = apiService,
            credentialsProvider = { creds }
        )

        val callerJob = launch {
            repository.reconnectDataSession()
        }
        delay(1_000L)
        callerJob.cancel()
        callerJob.join()

        assertEquals(listOf(0, 1), wwanEnableValues.toList())
    }
}
