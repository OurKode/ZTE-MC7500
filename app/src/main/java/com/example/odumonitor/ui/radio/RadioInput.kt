package com.example.odumonitor.ui.radio

import com.example.odumonitor.util.FrequencyConverter

/**
 * Parsing for the free-form radio fields. The vendor script accepts `1+3+20`
 * or `1,3,20` and only checks that every token is a number; this keeps the same
 * loose shape but makes the failure modes explicit so the screen can explain
 * them.
 */

enum class BandListError {
    EMPTY,
    INVALID_TOKEN,
    DUPLICATE,
    OUT_OF_RANGE
}

data class BandListParse(
    val bands: List<Int> = emptyList(),
    val error: BandListError? = null,
    val offending: String? = null,
    val unknownBands: List<Int> = emptyList()
) {
    val isValid: Boolean get() = error == null && bands.isNotEmpty()
}

/**
 * LTE bits are packed into a 64-bit mask, so bands above 62 cannot be encoded.
 * 1..44 is the range the vendor script reads back; anything above it still
 * parses, but is surfaced as an unknown band rather than silently dropped.
 */
val KNOWN_4G_BANDS: Set<Int> = (1..44).toSet()

/**
 * Bands this app already knows how to label. A number outside this set is not
 * rejected, because some firmware builds support bands this list predates.
 */
val KNOWN_5G_BANDS: Set<Int> = setOf(
    1, 3, 5, 7, 8, 20, 28, 38, 40, 41, 75, 77, 78, 79, 257, 258, 260, 261
)

private val SEPARATORS = Regex("[+,;\\s]+")

fun parseBandList(raw: String, maxBand: Int, knownBands: Set<Int>): BandListParse {
    val tokens = raw.split(SEPARATORS).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) {
        return BandListParse(error = BandListError.EMPTY)
    }

    val numbers = mutableListOf<Int>()
    for (token in tokens) {
        if (!token.isAsciiDigits()) {
            return BandListParse(error = BandListError.INVALID_TOKEN, offending = token)
        }
        val value = token.toIntOrNull()
            ?: return BandListParse(error = BandListError.INVALID_TOKEN, offending = token)
        if (value < 1 || value > maxBand) {
            return BandListParse(error = BandListError.OUT_OF_RANGE, offending = token)
        }
        numbers.add(value)
    }

    val duplicates = numbers.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    if (duplicates.isNotEmpty()) {
        return BandListParse(
            error = BandListError.DUPLICATE,
            offending = duplicates.sorted().joinToString(", ")
        )
    }

    val sorted = numbers.sorted()
    return BandListParse(
        bands = sorted,
        unknownBands = sorted.filter { it !in knownBands }
    )
}

/**
 * A cell-lock field is a single positive integer. Zero is how the firmware
 * spells "unlock", and the screen has a dedicated button for that, so a typed
 * zero is treated as missing input.
 */
fun parsePositiveInt(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || !trimmed.isAsciiDigits()) return null
    return trimmed.toIntOrNull()?.takeIf { it >= 1 }
}

private fun String.isAsciiDigits(): Boolean = all { it in '0'..'9' }

private val BAND_EXTRACT_SEPARATORS = Regex("[+,;/\\s_]+")
private val BAND_TOKEN_REGEX = Regex("^(?:[BbNn])?(\\d{1,3})$")

fun extractBandNumbers(raw: String?, maxBand: Int): List<Int> {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() && it != "-" } ?: return emptyList()
    return trimmed.split(BAND_EXTRACT_SEPARATORS)
        .mapNotNull { token ->
            val match = BAND_TOKEN_REGEX.matchEntire(token.trim()) ?: return@mapNotNull null
            match.groupValues[1].toIntOrNull()?.takeIf { it in 1..maxBand }
        }
        .distinct()
        .sorted()
}

fun active4gBandsFromState(
    lteBandLock: String?,
    lteBand: String,
    supportedBands: List<Int> = FrequencyConverter.SUPPORTED_4G_BANDS
): List<Int> {
    val target = supportedBands.ifEmpty { FrequencyConverter.SUPPORTED_4G_BANDS }
    val locked = FrequencyConverter.parse4gActiveBands(lteBandLock)
    if (!locked.isNullOrEmpty() && !locked.containsAll(target)) {
        return locked.distinct().sorted()
    }
    return extractBandNumbers(lteBand, 62)
}

fun active5gBandsFromState(
    nrBandLock: String?,
    nrBand: String,
    supportedBands: List<String> = FrequencyConverter.FULL_5G_BANDS
): List<Int> {
    val target = supportedBands.ifEmpty { FrequencyConverter.FULL_5G_BANDS }
    val locked = FrequencyConverter.parse5gActiveBands(nrBandLock)
    if (locked.isNotEmpty() && !locked.containsAll(target)) {
        val parsed = locked.mapNotNull { it.toIntOrNull()?.takeIf { b -> b in 1..261 } }
            .distinct()
            .sorted()
        if (parsed.isNotEmpty()) return parsed
    }
    return extractBandNumbers(nrBand, 261)
}
