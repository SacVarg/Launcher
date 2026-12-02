package com.sacvarg.noirblush

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private val WidgetInk = Color(0xFF090909)
private val WidgetMuted = Color(0xFF9C9295)

@Composable
internal fun WidgetScreen(
    activity: MainActivity,
    widgetId: Int,
    widgetHeightDp: Int,
    accentColor: Color,
    onHeightChange: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    val provider = remember(widgetId) {
        if (widgetId >= 0) manager.getAppWidgetInfo(widgetId) else null
    }
    val providers = remember(context) {
        manager.installedProviders.sortedBy {
            it.loadLabel(context.packageManager).toString().lowercase()
        }
    }
    var pickerOpen by remember { mutableStateOf(false) }
    val hostView = remember(widgetId, provider) {
        if (provider != null && widgetId >= 0) {
            activity.appWidgetHost.createView(context, widgetId, provider)
        } else null
    }

    Column(
        Modifier.fillMaxSize().background(WidgetInk).padding(horizontal = 22.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("WIDGETS", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("DONE", color = accentColor) }
        }
        Spacer(Modifier.height(24.dp))
        Text("A little more space.", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))

        if (provider != null && hostView != null) {
            Text("ACTIVE WIDGET", color = accentColor, fontSize = 10.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(12.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val widthDp = maxWidth.value
                LaunchedEffect(hostView, widthDp, widgetHeightDp) {
                    activity.updateHostedWidgetSize(hostView, widthDp, widgetHeightDp)
                }
                AndroidView(
                    factory = { hostView },
                    modifier = Modifier.fillMaxWidth().height(widgetHeightDp.coerceIn(100, 360).dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("WIDGET HEIGHT  ·  $widgetHeightDp DP", color = Color.White, fontSize = 11.sp, letterSpacing = 1.sp)
            Slider(
                value = widgetHeightDp.toFloat(),
                onValueChange = { onHeightChange(it.toInt()) },
                valueRange = 100f..360f,
                steps = 12,
                colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { activity.removeWidget(widgetId) }) {
                Text("REMOVE WIDGET", color = accentColor)
            }
        } else {
            Text(
                "No widget is placed yet. Add a widget from an installed provider below.",
                color = WidgetMuted, fontSize = 13.sp, lineHeight = 19.sp
            )
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { pickerOpen = true },
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = WidgetInk)
        ) {
            Text("ADD WIDGET", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Spacer(Modifier.weight(1f))
        Text(
            "WIDGETS ARE PROVIDED BY INSTALLED ANDROID APPS",
            color = WidgetMuted, fontSize = 9.sp, letterSpacing = 1.sp
        )
    }

    if (pickerOpen) {
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text("Choose a widget", color = Color.White) },
            text = {
                if (providers.isEmpty()) {
                    Text("No installed apps provide home-screen widgets.", color = WidgetMuted)
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(providers, key = { it.provider.flattenToString() }) { info ->
                            WidgetProviderRow(info = info) {
                                pickerOpen = false
                                activity.addWidget(info)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickerOpen = false }) { Text("CLOSE", color = accentColor) }
            },
            containerColor = Color(0xFF171315),
            titleContentColor = Color.White
        )
    }
}

@Composable
private fun WidgetProviderRow(info: AppWidgetProviderInfo, onClick: () -> Unit) {
    val context = LocalContext.current
    val label = remember(info) { info.loadLabel(context.packageManager).toString() }
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp)
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(info.provider.packageName, color = WidgetMuted, fontSize = 10.sp)
        HorizontalDivider(color = Color(0xFF393336))
    }
}
