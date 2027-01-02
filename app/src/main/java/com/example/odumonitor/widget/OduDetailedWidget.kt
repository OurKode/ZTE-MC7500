package com.example.odumonitor.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.odumonitor.MainActivity
import com.example.odumonitor.data.local.AppearanceConfig
import com.example.odumonitor.data.local.WidgetConfig
import com.example.odumonitor.data.model.OduSignalState
import com.example.odumonitor.data.repository.OduTelemetryHub
import com.example.odumonitor.di.AppContainer
import com.example.odumonitor.ui.common.formatTimeHms
import com.example.odumonitor.worker.WidgetUpdateManager

class OduDetailedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OduDetailedWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val prefs = AppContainer.get(context).widgetPreferences
        val notif = runCatching { prefs.getNotificationConfig() }.getOrNull()
        if (notif?.isServiceEnabled == true) return
        val config = runCatching { prefs.getWidgetConfig() }
            .getOrDefault(WidgetConfig())
        WidgetUpdateManager.scheduleWidgetUpdates(context, config.updateIntervalMinutes)
    }
}

class OduDetailedWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = AppContainer.get(context).widgetPreferences
        val config = runCatching { prefs.getWidgetConfig() }.getOrDefault(WidgetConfig())
        val appearance = runCatching { prefs.getAppearanceConfig() }.getOrDefault(AppearanceConfig())
        val colors = widgetColors(appearance.skin, appearance.accentPalette)
        val initialSignal = loadWidgetSignal(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            val liveSignal by OduTelemetryHub.widgetSignal.collectAsState(initial = initialSignal)
            val signal = liveSignal?.takeIf { it.lastUpdated >= initialSignal.lastUpdated } ?: initialSignal
            val text = widgetText(context, signal, config, detailed = true)
            GlanceTheme {
                DetailedWidgetContent(signal, config, text, colors, launchIntent)
            }
        }
    }
}

class RefreshDetailedWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val fresh = loadWidgetSignal(context, forceNetwork = true)
        OduTelemetryHub.publishWidgetSignal(fresh)
        OduDetailedWidget().update(context, glanceId)
    }
}

@Composable
fun DetailedWidgetContent(
    signal: OduSignalState,
    config: WidgetConfig,
    text: WidgetText,
    colors: WidgetColors,
    launchIntent: Intent
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(colors.shell)
            .cornerRadius(16.dp)
            .padding(10.dp)
            .clickable(actionStartActivity(launchIntent))
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (config.showProviderStatus) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = GlanceModifier.defaultWeight()
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .width(6.dp)
                                .height(6.dp)
                                .background(if (signal.isConnected) colors.good else colors.bad)
                                .cornerRadius(3.dp)
                        ) {}
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = text.status,
                            style = TextStyle(
                                color = if (signal.isConnected) colors.ink else colors.bad,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                } else {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                }

                if (config.showTimestamp) {
                    Text(
                        text = formatTimeHms(signal.lastUpdated),
                        style = TextStyle(color = colors.ink2, fontSize = 10.sp),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }

                Box(
                    modifier = GlanceModifier
                        .width(36.dp)
                        .height(28.dp)
                        .cornerRadius(6.dp)
                        .clickable(actionRunCallback<RefreshDetailedWidgetAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "\u21bb",
                        style = TextStyle(
                            color = colors.ink,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(5.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.hairline)
            ) {}
            Spacer(modifier = GlanceModifier.height(6.dp))

            if (!signal.isConnected) {
                HairlinePlate(
                    colors = colors,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    outerCorner = 12.dp,
                    innerCorner = 11.dp,
                    innerPadding = 12.dp,
                    background = colors.inset
                ) {
                    Column(
                        modifier = GlanceModifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = text.offlineHeadline,
                            style = TextStyle(
                                color = colors.bad,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = GlanceModifier.height(3.dp))
                        Text(
                            text = text.offlineDetail,
                            style = TextStyle(color = colors.ink2, fontSize = 10.sp),
                            maxLines = 2
                        )
                    }
                }
            } else {
                val hasRow1 = text.fiveG != null || text.fourG != null
                val hasRow2 = text.packets != null || text.traffic != null

                Column(modifier = GlanceModifier.fillMaxSize()) {
                    if (hasRow1) {
                        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                            text.fiveG?.let { fiveG ->
                                DetailedSignalCard(
                                    section = fiveG,
                                    isFiveG = true,
                                    colors = colors,
                                    modifier = GlanceModifier.fillMaxHeight().defaultWeight()
                                )
                            }
                            if (text.fiveG != null && text.fourG != null) {
                                Spacer(modifier = GlanceModifier.width(6.dp))
                            }
                            text.fourG?.let { fourG ->
                                DetailedSignalCard(
                                    section = fourG,
                                    isFiveG = false,
                                    colors = colors,
                                    modifier = GlanceModifier.fillMaxHeight().defaultWeight()
                                )
                            }
                        }
                    }

                    if (hasRow1 && hasRow2) {
                        Spacer(modifier = GlanceModifier.height(6.dp))
                    }

                    if (hasRow2) {
                        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                            text.packets?.let { packets ->
                                PacketIntegrityBentoCard(
                                    packets = packets,
                                    colors = colors,
                                    modifier = GlanceModifier.fillMaxHeight().defaultWeight()
                                )
                            }
                            if (text.packets != null && text.traffic != null) {
                                Spacer(modifier = GlanceModifier.width(6.dp))
                            }
                            text.traffic?.let { traffic ->
                                TrafficGatewayBentoCard(
                                    traffic = traffic,
                                    colors = colors,
                                    modifier = GlanceModifier.fillMaxHeight().defaultWeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailedSignalCard(
    section: WidgetSectionText,
    isFiveG: Boolean,
    colors: WidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    HairlinePlate(
        colors = colors,
        modifier = modifier,
        outerCorner = 12.dp,
        innerCorner = 11.dp,
        innerPadding = 8.dp
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = section.title,
                    style = TextStyle(
                        color = colors.ink2,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                section.band?.let { band ->
                    PastelPill(
                        text = band,
                        background = if (isFiveG) colors.accentContainer else colors.inset,
                        foreground = if (isFiveG) colors.accent else colors.ink2
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(3.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = section.rsrpNumber,
                    style = TextStyle(
                        color = colors.ink,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(3.dp))
                Text(
                    text = section.rsrpUnit,
                    style = TextStyle(color = colors.ink2, fontSize = 10.sp),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                section.rsrpLevel?.let { level ->
                    Box(
                        modifier = GlanceModifier
                            .width(7.dp)
                            .height(7.dp)
                            .background(colors.signalInk(level))
                            .cornerRadius(3.5.dp)
                    ) {}
                }
            }

            val qualityLine = listOfNotNull(
                section.snr?.removeSuffix(" dB"),
                section.rsrq?.removeSuffix(" dB")
            ).distinct().joinToString(" · ")
            if (qualityLine.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = qualityLine,
                    style = TextStyle(color = colors.ink2, fontSize = 9.sp),
                    maxLines = 1
                )
            }
            section.pci?.let { pci ->
                Text(
                    text = pci,
                    style = TextStyle(color = colors.ink2, fontSize = 9.sp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PacketIntegrityBentoCard(
    packets: WidgetPacketText,
    colors: WidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    HairlinePlate(
        colors = colors,
        modifier = modifier,
        outerCorner = 12.dp,
        innerCorner = 11.dp,
        innerPadding = 8.dp
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = packets.title,
                    style = TextStyle(
                        color = colors.ink2,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                val sev = packets.severity
                PastelPill(
                    text = packets.badge,
                    background = if (sev != null) colors.signalBg(sev) else colors.inset,
                    foreground = if (sev != null) colors.signalInk(sev) else colors.ink2
                )
            }

            Spacer(modifier = GlanceModifier.height(3.dp))

            Text(
                text = packets.lossValue,
                style = TextStyle(
                    color = colors.ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )

            Spacer(modifier = GlanceModifier.height(2.dp))

            val summaryLine = if (packets.errorLine.isNotEmpty()) {
                "${packets.dropLine} · ${packets.errorLine}"
            } else {
                packets.dropLine
            }
            Text(
                text = summaryLine,
                style = TextStyle(color = colors.ink2, fontSize = 9.sp),
                maxLines = 1
            )
            packets.splitLine?.let { split ->
                Text(
                    text = split,
                    style = TextStyle(color = colors.ink2, fontSize = 9.sp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TrafficGatewayBentoCard(
    traffic: WidgetTrafficText,
    colors: WidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    HairlinePlate(
        colors = colors,
        modifier = modifier,
        outerCorner = 12.dp,
        innerCorner = 11.dp,
        innerPadding = 8.dp
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = traffic.title,
                    style = TextStyle(
                        color = colors.ink2,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                PastelPill(
                    text = traffic.quotaBadge,
                    background = colors.inset,
                    foreground = colors.ink2
                )
            }

            Spacer(modifier = GlanceModifier.height(3.dp))

            Text(
                text = "\u2193 ${traffic.dlSpeed}",
                style = TextStyle(
                    color = colors.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(1.dp))
            Text(
                text = "\u2191 ${traffic.ulSpeed}",
                style = TextStyle(
                    color = colors.ink2,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )

            Spacer(modifier = GlanceModifier.height(3.dp))

            val footerText = if (traffic.thermalLine != null) {
                "${traffic.gatewayLine} · ${traffic.thermalLine}"
            } else {
                traffic.gatewayLine
            }
            Text(
                text = footerText,
                style = TextStyle(color = colors.ink2, fontSize = 9.sp),
                maxLines = 1
            )
        }
    }
}
