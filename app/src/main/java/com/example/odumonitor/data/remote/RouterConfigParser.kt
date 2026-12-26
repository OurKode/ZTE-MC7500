package com.example.odumonitor.data.remote

/**
 * Supported LTE/NR bands advertised by the router's own web UI configuration
 * (`/js/config/config.js` and `/js/config/<DEVICE>/config.js`).
 */
data class RouterBandCapabilities(
    val lte4gBands: List<Int> = emptyList(),
    val nr5gSaBands: List<Int> = emptyList(),
    val nr5gNsaBands: List<Int> = emptyList()
) {
    val effective5gBands: List<Int>
        get() = (nr5gSaBands + nr5gNsaBands).distinct().sorted()

    val isPopulated: Boolean
        get() = lte4gBands.isNotEmpty() || nr5gSaBands.isNotEmpty() || nr5gNsaBands.isNotEmpty()
}

object RouterConfigParser {

    private val DEVICE_PATH_REGEX = Regex("""\bDEVICE\s*:\s*["']([^"']+)["']""")
    private val SAFE_DEVICE_PATH_REGEX = Regex("""^[A-Za-z0-9_./-]+$""")

    private val LTE_4G_REGEX = Regex("""\bFREQUENCY_TYPE_4G\s*:\s*\[([^\]]*)\]""")
    private val NR_SA_REGEX = Regex("""\bFREQUENCY_TYPE_SA\s*:\s*\[([^\]]*)\]""")
    private val NR_NSA_REGEX = Regex("""\bFREQUENCY_TYPE_NSA\s*:\s*\[([^\]]*)\]""")

    private val TOKEN_REGEX = Regex("""["']?\s*(?:[BbNn])?(\d{1,3})\s*["']?""")

    fun parseDevicePath(configJs: String): String? {
        val raw = DEVICE_PATH_REGEX.find(configJs)?.groupValues?.getOrNull(1)?.trim() ?: return null
        if (raw.isEmpty() || raw.startsWith("/") || raw.contains("..") || raw.contains("\\")) {
            return null
        }
        return raw.takeIf { SAFE_DEVICE_PATH_REGEX.matches(it) }
    }

    fun parseBandCapabilities(configJs: String): RouterBandCapabilities {
        val lte = parseBandArray(configJs, LTE_4G_REGEX, 1..62)
        val sa = parseBandArray(configJs, NR_SA_REGEX, 1..261)
        val nsa = parseBandArray(configJs, NR_NSA_REGEX, 1..261)
        return RouterBandCapabilities(
            lte4gBands = lte,
            nr5gSaBands = sa,
            nr5gNsaBands = nsa
        )
    }

    fun merge(base: RouterBandCapabilities, override: RouterBandCapabilities): RouterBandCapabilities =
        RouterBandCapabilities(
            lte4gBands = override.lte4gBands.ifEmpty { base.lte4gBands },
            nr5gSaBands = override.nr5gSaBands.ifEmpty { base.nr5gSaBands },
            nr5gNsaBands = override.nr5gNsaBands.ifEmpty { base.nr5gNsaBands }
        )

    private fun parseBandArray(configJs: String, arrayRegex: Regex, validRange: IntRange): List<Int> {
        val body = arrayRegex.find(configJs)?.groupValues?.getOrNull(1) ?: return emptyList()
        if (body.isBlank()) return emptyList()
        return body.split(",")
            .mapNotNull { token ->
                val match = TOKEN_REGEX.matchEntire(token.trim()) ?: return@mapNotNull null
                match.groupValues[1].toIntOrNull()?.takeIf { it in validRange }
            }
            .distinct()
            .sorted()
    }
}
