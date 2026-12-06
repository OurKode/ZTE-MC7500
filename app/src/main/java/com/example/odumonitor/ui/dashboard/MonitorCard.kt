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
    val defaultOrder: List<String> = listOf(TRAFFIC, PACKETS, NR, LTE, CA, GATEWAY)

    val all: Set<String> = defaultOrder.toSet() + CONNECTION
}
