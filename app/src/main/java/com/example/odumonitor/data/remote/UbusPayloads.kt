package com.example.odumonitor.data.remote

/**
 * Request bodies for the zte_nwinfo_api write methods, kept as pure functions so
 * the exact byte-for-byte payload can be asserted in unit tests. These are the
 * only place where a key name is allowed to be written; band-lock and cell-lock
 * payloads match the MC7500 (MC8830 firmware) web UI (service_rpc.js /
 * developer_options.js), which supersedes zte-script-ng.js where they differ.
 */
object UbusPayloads {

    /** nwinfo_set_netselect: bearer mode identifier as a string. */
    fun networkSelect(mode: String): String = """{"net_select":"$mode"}"""

    /**
     * nwinfo_set_lte_ext_band: comma-separated LTE band numbers (e.g. "1,3,8,40").
     * Verified on MC7500 developer_options.js (nwinfo_set_gwl_bandlock is not exposed).
     */
    fun lock4gBands(bandsCommaSeparated: String): String =
        """{"lte_band":"$bandsCommaSeparated"}"""

    /**
     * nwinfo_set_sa_bandlock: comma-separated 5G NR SA band numbers (e.g. "1,3,28,40,78").
     * Verified on MC7500 developer_options.js (nwinfo_set_nrbandlock is not exposed).
     */
    fun lock5gBands(bandsCommaSeparated: String): String =
        """{"nr5g_sa_band_lock":"$bandsCommaSeparated"}"""

    /**
     * nwinfo_set_sa_bandlock (NSA): comma-separated 5G NR NSA band numbers with nr5g_type="1".
     * Verified directly from MC7500 developer_options.js (`saveNr5gNsa` -> `setNr5gSaOrNsaBandSelect`).
     */
    fun lock5gNsaBands(bandsCommaSeparated: String): String =
        """{"nr5g_band":"$bandsCommaSeparated","nr5g_type":"1"}"""

    /** nwinfo_lock_lte_cell: PCI and EARFCN as strings plus source_module. Zero means unlock. */
    fun lock4gCell(pci: Int, earfcn: Int): String =
        """{"lock_lte_pci":"$pci","lock_lte_earfcn":"$earfcn","source_module":"web"}"""

    /**
     * nwinfo_lock_nr_cell: the firmware accepts lock_nr_pci / lock_nr_earfcn /
     * lock_nr_cell_band as strings plus source_module. Zero means unlock.
     */
    fun lock5gCell(pci: Int, earfcn: Int, band: Int): String =
        """{"lock_nr_pci":"$pci","lock_nr_earfcn":"$earfcn","lock_nr_cell_band":"$band","source_module":"web"}"""
}
