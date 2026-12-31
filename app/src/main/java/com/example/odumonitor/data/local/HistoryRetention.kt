package com.example.odumonitor.data.local

enum class HistoryRetention(val label: String, val durationMillis: Long) {
    ONE_HOUR("1 hour", 60 * 60 * 1000L),
    SIX_HOURS("6 hours", 6 * 60 * 60 * 1000L),
    TWENTY_FOUR_HOURS("24 hours", 24 * 60 * 60 * 1000L);

    companion object {
        fun fromName(name: String?): HistoryRetention {
            return values().firstOrNull { it.name == name } ?: TWENTY_FOUR_HOURS
        }
    }
}

enum class ChartTimeRange(val shortLabel: String, val fullLabel: String, val durationMillis: Long) {
    ONE_MINUTE("1m", "1 minute", 60 * 1000L),
    FIVE_MINUTES("5m", "5 minutes", 5 * 60 * 1000L),
    FIFTEEN_MINUTES("15m", "15 minutes", 15 * 60 * 1000L),
    ONE_HOUR("1h", "1 hour", 60 * 60 * 1000L),
    SIX_HOURS("6h", "6 hours", 6 * 60 * 60 * 1000L),
    TWENTY_FOUR_HOURS("24h", "24 hours", 24 * 60 * 60 * 1000L);

    companion object {
        fun fromName(name: String?): ChartTimeRange {
            return values().firstOrNull { it.name == name } ?: FIVE_MINUTES
        }

        fun availableRanges(saveToStorage: Boolean): List<ChartTimeRange> =
            if (saveToStorage) {
                entries
            } else {
                entries.filter { it.durationMillis <= InMemorySignalHistoryBuffer.DEFAULT_MAX_AGE_MS }
            }

        fun clampForStorageMode(range: ChartTimeRange, saveToStorage: Boolean): ChartTimeRange =
            if (!saveToStorage && range.durationMillis > InMemorySignalHistoryBuffer.DEFAULT_MAX_AGE_MS) {
                FIFTEEN_MINUTES
            } else {
                range
            }
    }
}
