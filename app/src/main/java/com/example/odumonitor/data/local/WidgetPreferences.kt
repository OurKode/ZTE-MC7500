package com.example.odumonitor.data.local

import android.content.Context
import android.content.SharedPreferences

enum class RetroSkin(val label: String) {
    SYSTEM("System"),
    CREAM("Cream"),
    CHARCOAL("Charcoal")
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    INDONESIAN("in"),
    ENGLISH("en");

    companion object {
        fun fromName(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

data class AppearanceConfig(
    val skin: RetroSkin = RetroSkin.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val showTrafficChart: Boolean = true,
    val show5gChart: Boolean = true,
    val show4gChart: Boolean = true,
    val showCarrierAggregationCard: Boolean = true
)

data class WidgetConfig(
    val show5g: Boolean = true,
    val show4g: Boolean = true,
    val showProviderStatus: Boolean = true,
    val showPciTower: Boolean = true,
    val showBandInfo: Boolean = true,
    val showSinrRsrq: Boolean = true,
    val showTimestamp: Boolean = true,
    val showPacketIntegrity: Boolean = true,
    val showTrafficGateway: Boolean = true,
    val updateIntervalMinutes: Int = 15 // Options: 15, 30, 60, 180, 360, -1 (manual)
)

data class RouterCredentials(
    val host: String = "192.168.254.1",
    val username: String = "Admin",
    val password: String = "",
    val isLoginEnabled: Boolean = true
)

data class NotificationConfig(
    val isServiceEnabled: Boolean = true,
    val notifyBandChange: Boolean = true,
    val notifyWanIpChange: Boolean = true,
    val notifyOduOffline: Boolean = true
)

data class UiPreferences(
    val pollingIntervalMs: Long = 3000L,
    val chartTimeRange: ChartTimeRange = ChartTimeRange.FIVE_MINUTES,
    val selected5gMetric: String = "SINR",
    val selected4gMetric: String = "SINR",
    val lastSelectedTab: Int = 0,
    val collapsedCards: Set<String> = emptySet(),
    val cardOrder: List<String> = emptyList()
)

class WidgetPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    /** Credentials are the one secret in the app, so they live in their own encrypted file. */
    private val credentialStore = SecureCredentialStore(context)

    companion object {
        private const val PREF_NAME = "widget_preferences"

        // Appearance Configuration Keys
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_RETRO_SKIN = "retro_skin"
        const val KEY_APP_LANGUAGE = "app_language"
        const val PREF_NAME_PUBLIC = "widget_preferences"
        private const val KEY_SHOW_TRAFFIC_CHART = "show_traffic_chart"
        private const val KEY_SHOW_5G_CHART = "show_5g_chart"
        private const val KEY_SHOW_4G_CHART = "show_4g_chart"
        private const val KEY_SHOW_CA_CARD = "show_ca_card"

        // Homescreen Widget Keys
        private const val KEY_SHOW_5G = "show_5g"
        private const val KEY_SHOW_4G = "show_4g"
        private const val KEY_SHOW_PROVIDER_STATUS = "show_provider_status"
        private const val KEY_SHOW_PCI_TOWER = "show_pci_tower"
        private const val KEY_SHOW_BAND_INFO = "show_band_info"
        private const val KEY_SHOW_SINR_RSRQ = "show_sinr_rsrq"
        private const val KEY_SHOW_TIMESTAMP = "show_timestamp"
        private const val KEY_SHOW_PACKET_INTEGRITY = "show_packet_integrity"
        private const val KEY_SHOW_TRAFFIC_GATEWAY = "show_traffic_gateway"
        private const val KEY_UPDATE_INTERVAL = "update_interval_minutes"

        private const val KEY_RETENTION_SETTING = "history_retention_setting"

        private const val KEY_ENABLE_MONITOR_SERVICE = "enable_monitor_service"
        private const val KEY_NOTIFY_BAND_CHANGE = "notify_band_change"
        private const val KEY_NOTIFY_WAN_IP_CHANGE = "notify_wan_ip_change"
        private const val KEY_NOTIFY_ODU_OFFLINE = "notify_odu_offline"

        // User UI Preferences
        private const val KEY_POLLING_INTERVAL_MS = "ui_polling_interval_ms"
        private const val KEY_CHART_TIME_RANGE = "ui_chart_time_range"
        private const val KEY_SELECTED_5G_METRIC = "ui_selected_5g_metric"
        private const val KEY_SELECTED_4G_METRIC = "ui_selected_4g_metric"
        private const val KEY_LAST_SELECTED_TAB = "ui_last_selected_tab"
        private const val KEY_COLLAPSED_CARDS = "ui_collapsed_cards"
        private const val KEY_CARD_ORDER = "ui_card_order"

        // OTA Update Check Throttle
        private const val KEY_LAST_OTA_CHECK_MS = "last_ota_check_ms"
    }

    fun getAppearanceConfig(): AppearanceConfig {
        val skinRaw = prefs.getString(KEY_RETRO_SKIN, null)
        val explicitSkin = skinRaw?.let { runCatching { RetroSkin.valueOf(it) }.getOrNull() }
        val skin = explicitSkin ?: when (prefs.getString(KEY_THEME_MODE, null)) {
            "DARK" -> RetroSkin.CHARCOAL
            "LIGHT" -> RetroSkin.CREAM
            else -> RetroSkin.SYSTEM
        }

        val language = AppLanguage.fromName(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.SYSTEM.name))

        return AppearanceConfig(
            skin = skin,
            language = language,
            showTrafficChart = prefs.getBoolean(KEY_SHOW_TRAFFIC_CHART, true),
            show5gChart = prefs.getBoolean(KEY_SHOW_5G_CHART, true),
            show4gChart = prefs.getBoolean(KEY_SHOW_4G_CHART, true),
            showCarrierAggregationCard = prefs.getBoolean(KEY_SHOW_CA_CARD, true)
        )
    }

    fun saveAppearanceConfig(config: AppearanceConfig) {
        prefs.edit().apply {
            putString(KEY_RETRO_SKIN, config.skin.name)
            putString(KEY_APP_LANGUAGE, config.language.name)
            putBoolean(KEY_SHOW_TRAFFIC_CHART, config.showTrafficChart)
            putBoolean(KEY_SHOW_5G_CHART, config.show5gChart)
            putBoolean(KEY_SHOW_4G_CHART, config.show4gChart)
            putBoolean(KEY_SHOW_CA_CARD, config.showCarrierAggregationCard)
            apply()
        }
    }

    fun getUiPreferences(): UiPreferences {
        val collapsed = prefs.getString(KEY_COLLAPSED_CARDS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val order = prefs.getString(KEY_CARD_ORDER, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return UiPreferences(
            pollingIntervalMs = prefs.getLong(KEY_POLLING_INTERVAL_MS, 3000L).coerceIn(1000L, 60000L),
            chartTimeRange = ChartTimeRange.fromName(prefs.getString(KEY_CHART_TIME_RANGE, ChartTimeRange.FIVE_MINUTES.name)),
            selected5gMetric = prefs.getString(KEY_SELECTED_5G_METRIC, "SINR") ?: "SINR",
            selected4gMetric = prefs.getString(KEY_SELECTED_4G_METRIC, "SINR") ?: "SINR",
            lastSelectedTab = prefs.getInt(KEY_LAST_SELECTED_TAB, 0).coerceIn(0, 2),
            collapsedCards = collapsed,
            cardOrder = order
        )
    }

    fun saveUiPreferences(uiPrefs: UiPreferences) {
        prefs.edit().apply {
            putLong(KEY_POLLING_INTERVAL_MS, uiPrefs.pollingIntervalMs)
            putString(KEY_CHART_TIME_RANGE, uiPrefs.chartTimeRange.name)
            putString(KEY_SELECTED_5G_METRIC, uiPrefs.selected5gMetric)
            putString(KEY_SELECTED_4G_METRIC, uiPrefs.selected4gMetric)
            putInt(KEY_LAST_SELECTED_TAB, uiPrefs.lastSelectedTab)
            putString(KEY_COLLAPSED_CARDS, uiPrefs.collapsedCards.joinToString(","))
            putString(KEY_CARD_ORDER, uiPrefs.cardOrder.joinToString(","))
            apply()
        }
    }

    fun getNotificationConfig(): NotificationConfig {
        return NotificationConfig(
            isServiceEnabled = prefs.getBoolean(KEY_ENABLE_MONITOR_SERVICE, true),
            notifyBandChange = prefs.getBoolean(KEY_NOTIFY_BAND_CHANGE, true),
            notifyWanIpChange = prefs.getBoolean(KEY_NOTIFY_WAN_IP_CHANGE, true),
            notifyOduOffline = prefs.getBoolean(KEY_NOTIFY_ODU_OFFLINE, true)
        )
    }

    fun saveNotificationConfig(config: NotificationConfig) {
        prefs.edit().apply {
            putBoolean(KEY_ENABLE_MONITOR_SERVICE, config.isServiceEnabled)
            putBoolean(KEY_NOTIFY_BAND_CHANGE, config.notifyBandChange)
            putBoolean(KEY_NOTIFY_WAN_IP_CHANGE, config.notifyWanIpChange)
            putBoolean(KEY_NOTIFY_ODU_OFFLINE, config.notifyOduOffline)
            apply()
        }
    }

    fun getRouterCredentials(): RouterCredentials = credentialStore.load()

    fun saveRouterCredentials(creds: RouterCredentials) = credentialStore.save(creds)

    fun getWidgetConfig(): WidgetConfig {
        return WidgetConfig(
            show5g = prefs.getBoolean(KEY_SHOW_5G, true),
            show4g = prefs.getBoolean(KEY_SHOW_4G, true),
            showProviderStatus = prefs.getBoolean(KEY_SHOW_PROVIDER_STATUS, true),
            showPciTower = prefs.getBoolean(KEY_SHOW_PCI_TOWER, true),
            showBandInfo = prefs.getBoolean(KEY_SHOW_BAND_INFO, true),
            showSinrRsrq = prefs.getBoolean(KEY_SHOW_SINR_RSRQ, true),
            showTimestamp = prefs.getBoolean(KEY_SHOW_TIMESTAMP, true),
            showPacketIntegrity = prefs.getBoolean(KEY_SHOW_PACKET_INTEGRITY, true),
            showTrafficGateway = prefs.getBoolean(KEY_SHOW_TRAFFIC_GATEWAY, true),
            updateIntervalMinutes = prefs.getInt(KEY_UPDATE_INTERVAL, 15)
        )
    }

    fun saveWidgetConfig(config: WidgetConfig) {
        prefs.edit().apply {
            putBoolean(KEY_SHOW_5G, config.show5g)
            putBoolean(KEY_SHOW_4G, config.show4g)
            putBoolean(KEY_SHOW_PROVIDER_STATUS, config.showProviderStatus)
            putBoolean(KEY_SHOW_PCI_TOWER, config.showPciTower)
            putBoolean(KEY_SHOW_BAND_INFO, config.showBandInfo)
            putBoolean(KEY_SHOW_SINR_RSRQ, config.showSinrRsrq)
            putBoolean(KEY_SHOW_TIMESTAMP, config.showTimestamp)
            putBoolean(KEY_SHOW_PACKET_INTEGRITY, config.showPacketIntegrity)
            putBoolean(KEY_SHOW_TRAFFIC_GATEWAY, config.showTrafficGateway)
            putInt(KEY_UPDATE_INTERVAL, config.updateIntervalMinutes)
            apply()
        }
    }

    fun getHistoryRetention(): HistoryRetention {
        val name = prefs.getString(KEY_RETENTION_SETTING, HistoryRetention.TWENTY_FOUR_HOURS.name)
        return HistoryRetention.fromName(name)
    }

    fun saveHistoryRetention(retention: HistoryRetention) {
        prefs.edit().putString(KEY_RETENTION_SETTING, retention.name).apply()
    }

    fun getLastOtaCheckMs(): Long = prefs.getLong(KEY_LAST_OTA_CHECK_MS, 0L)

    fun saveLastOtaCheckMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_OTA_CHECK_MS, timestampMs).apply()
    }
}
