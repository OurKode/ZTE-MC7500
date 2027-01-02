package com.example.odumonitor.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Constructs JSON-RPC ubus payloads structurally so tokens, service names, method names,
 * and credentials are always properly JSON-escaped.
 */
internal object UbusRpcBuilder {
    private val emptyObject = JsonObject(emptyMap())

    fun call(
        id: Int,
        token: String,
        service: String,
        method: String,
        params: JsonElement = emptyObject
    ): JsonObject = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", id)
        put("method", "call")
        put("params", buildJsonArray {
            add(JsonPrimitive(token))
            add(JsonPrimitive(service))
            add(JsonPrimitive(method))
            add(params)
        })
    }

    fun uciGet(id: Int, token: String, config: String, section: String): JsonObject =
        call(
            id = id,
            token = token,
            service = "uci",
            method = "get",
            params = buildJsonObject {
                put("config", config)
                put("section", section)
            }
        )

    fun batch(calls: List<JsonObject>): String = buildJsonArray {
        calls.forEach(::add)
    }.toString()

    fun single(
        id: Int,
        token: String,
        service: String,
        method: String,
        params: JsonElement = emptyObject
    ): String = buildJsonArray {
        add(call(id, token, service, method, params))
    }.toString()

    fun singleRawParams(
        json: Json,
        id: Int,
        token: String,
        service: String,
        method: String,
        paramsJson: String
    ): String = single(
        id = id,
        token = token,
        service = service,
        method = method,
        params = json.parseToJsonElement(paramsJson)
    )

    fun telemetryBatch(
        activeToken: String,
        zeroToken: String,
        isAuth: Boolean,
        needSim: Boolean,
        needSlow: Boolean,
        needCommonConfig: Boolean
    ): String {
        val commonConfigCall = uciGet(8, activeToken, "zwrt_common_info", "common_config")
        val calls = if (isAuth) {
            buildList {
                add(call(1, activeToken, "zte_nwinfo_api", "nwinfo_get_netinfo"))
                add(call(2, activeToken, "zwrt_router.api", "router_get_status"))
                add(
                    call(
                        id = 3,
                        token = activeToken,
                        service = "zwrt_data",
                        method = "get_wwandst",
                        params = buildJsonObject {
                            put("source_module", "web")
                            put("cid", 1)
                            put("type", 4)
                        }
                    )
                )
                if (needSim) add(call(4, activeToken, "zwrt_zte_mdm.api", "get_sim_info"))
                if (needSlow) {
                    add(call(5, activeToken, "zwrt_router.api", "router_get_user_list_num"))
                    add(call(6, activeToken, "zwrt_bsp.thermal", "get_cpu_temp"))
                    add(call(7, activeToken, "zwrt_mc.device.manager", "get_device_info"))
                }
                if (needCommonConfig) add(commonConfigCall)
            }
        } else {
            buildList {
                add(call(1, zeroToken, "zte_nwinfo_api", "nwinfo_get_netinfo"))
                if (needCommonConfig) add(commonConfigCall)
            }
        }
        return batch(calls)
    }

    fun slowExtrasBatch(activeToken: String): String = batch(
        listOf(
            uciGet(9, activeToken, "zte_nwinfo", "odu_as_mode"),
            uciGet(10, activeToken, "zwrt_router", "watchdog"),
            call(
                id = 11,
                token = activeToken,
                service = "zwrt_data",
                method = "get_wwaniface",
                params = buildJsonObject {
                    put("source_module", "web")
                    put("cid", 1)
                    put("connect_status", "")
                }
            ),
            uciGet(12, activeToken, "zwrt_zte_mc", "reboot_schedule")
        )
    )
}
