package com.example.odumonitor.ui.dashboard

/**
 * Stable ids for the monitor cards. The strings are storage keys, so they must
 * not be renamed without a migration.
 *
 * The connection plate is fixed at the top; every other card lives in the
 * user's order and can be dragged.
 */
object MonitorCard {
    const val CONNECTION = "connection"
    const val TRAFFIC = "traffic"
    const val PACKETS = "packets"
    const val NR = "nr"
    const val LTE = "lte"
    const val CA = "ca"
    const val GATEWAY = "gateway"

    /** Factory order, also used for cards missing from an older saved order. */
    val defaultOrder: List<String> = listOf(TRAFFIC, NR, LTE, PACKETS, CA, GATEWAY)

    val all: Set<String> = defaultOrder.toSet() + CONNECTION
}

/** Stable ids for individual metrics inside GatewayDetailsCard. */
object GatewayMetricId {
    const val WAN_IP = "wan_ip"
    const val SIM_NO = "sim_no"
    const val DEVICES = "devices"
    const val TODAY = "today"
    const val MONTH = "month"
    const val CPU_TEMP = "cpu_temp"
    const val UPTIME = "uptime"
    const val SESSION = "session"
    const val RAM = "ram"
    const val OVERLAY = "overlay"

    val all: Set<String> = setOf(
        WAN_IP, SIM_NO, DEVICES, TODAY, MONTH, CPU_TEMP, UPTIME, SESSION, RAM, OVERLAY
    )
}
