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
import com.example.odumonitor.worker.WidgetUpdateManager

class OduCompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OduCompactWidget()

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

class OduCompactWidget : GlanceAppWidget() {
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
            val text = widgetText(context, signal, config, detailed = false)
            GlanceTheme {
                CompactWidgetContent(signal, text, colors, launchIntent)
            }
        }
    }
}

class RefreshCompactWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val fresh = loadWidgetSignal(context, forceNetwork = true)
        OduTelemetryHub.publishWidgetSignal(fresh)
        OduCompactWidget().update(context, glanceId)
    }
}

@Composable
fun CompactWidgetContent(
    signal: OduSignalState,
    text: WidgetText,
    colors: WidgetColors,
    launchIntent: Intent
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(colors.shell)
            .cornerRadius(14.dp)
            .padding(10.dp)
            .clickable(actionStartActivity(launchIntent))
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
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
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                Box(
                    modifier = GlanceModifier
                        .width(32.dp)
                        .height(26.dp)
                        .cornerRadius(6.dp)
                        .clickable(actionRunCallback<RefreshCompactWidgetAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "\u21bb",
                        style = TextStyle(
                            color = colors.ink,
                            fontSize = 15.sp,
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
                    background = colors.inset,
                    innerPadding = 10.dp
                ) {
                    Column(
                        modifier = GlanceModifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = text.offlineHeadline,
                            style = TextStyle(
                                color = colors.bad,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = text.offlineDetail,
                            style = TextStyle(color = colors.ink2, fontSize = 10.sp),
                            maxLines = 2
                        )
                    }
                }
            } else {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    text.fiveG?.let { fiveG ->
                        CompactNetworkCard(
                            section = fiveG,
                            isFiveG = true,
                            colors = colors,
                            modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                        )
                    }

                    if (text.fiveG != null && text.fourG != null) {
                        Spacer(modifier = GlanceModifier.height(6.dp))
                    }

                    text.fourG?.let { fourG ->
                        CompactNetworkCard(
                            section = fourG,
                            isFiveG = false,
                            colors = colors,
                            modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactNetworkCard(
    section: WidgetSectionText,
    isFiveG: Boolean,
    colors: WidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    HairlinePlate(
        colors = colors,
        modifier = modifier,
        outerCorner = 10.dp,
        innerCorner = 9.dp,
        innerPadding = 8.dp
    ) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = section.title,
                    style = TextStyle(
                        color = colors.ink2,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                section.band?.let { band ->
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    PastelPill(
                        text = band,
                        background = if (isFiveG) colors.accentContainer else colors.inset,
                        foreground = if (isFiveG) colors.accent else colors.ink2
                    )
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                section.rsrpLevel?.let { level ->
                    Box(
                        modifier = GlanceModifier
                            .width(6.dp)
                            .height(6.dp)
                            .background(colors.signalInk(level))
                            .cornerRadius(3.dp)
                    ) {}
                }
            }

            Spacer(modifier = GlanceModifier.height(2.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = section.rsrpNumber,
                    style = TextStyle(
                        color = colors.ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(modifier = GlanceModifier.width(3.dp))
                Text(
                    text = section.rsrpUnit,
                    style = TextStyle(color = colors.ink2, fontSize = 9.sp),
                    maxLines = 1
                )
            }

            section.compactMeta?.let { meta ->
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = meta,
                    style = TextStyle(color = colors.ink2, fontSize = 9.sp),
                    maxLines = 1
                )
            }
        }
    }
}
