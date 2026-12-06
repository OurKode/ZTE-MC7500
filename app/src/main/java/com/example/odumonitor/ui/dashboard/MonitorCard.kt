package com.example.odumonitor.ui.dashboard

/**
 * Stable ids for the monitor cards whose collapsed state is persisted. The
 * strings are storage keys, so they must not be renamed without a migration.
 */
object MonitorCard {
    const val CONNECTION = "connection"
    const val TRAFFIC = "traffic"
    const val PACKETS = "packets"
    const val NR = "nr"
    const val LTE = "lte"
    const val CA = "ca"
    const val GATEWAY = "gateway"

    val all: Set<String> = setOf(CONNECTION, TRAFFIC, PACKETS, NR, LTE, CA, GATEWAY)
}
