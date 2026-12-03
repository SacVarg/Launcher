package com.sacvarg.noirblush

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
    widgetIds: List<Int>,
    widgetHeights: Map<Int, Int>,
    accentColor: Color,
    onHeightChange: (Int, Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    val providers = remember(context) {
        manager.installedProviders.sortedBy {
            it.loadLabel(context.packageManager).toString().lowercase()
        }
    }
    var pickerOpen by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(WidgetInk).padding(horizontal = 22.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("WIDGETS", color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("DONE", color = accentColor) }
        }
        Spacer(Modifier.height(24.dp))
        Text("A little more space.", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "${widgetIds.size} WIDGET${if (widgetIds.size == 1) "" else "S"} ON YOUR HOME SCREEN",
            color = accentColor, fontSize = 10.sp, letterSpacing = 2.sp
        )
        Spacer(Modifier.height(16.dp))

        if (widgetIds.isEmpty()) {
            Text(
                "No widgets are placed yet. Add widgets from installed apps below.",
                color = WidgetMuted, fontSize = 13.sp, lineHeight = 19.sp
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                items(widgetIds, key = { it }) { widgetId ->
                    val widgetHeightDp = widgetHeights[widgetId] ?: 160
                    val widgetIndex = widgetIds.indexOf(widgetId)
                    val provider = remember(widgetId) { manager.getAppWidgetInfo(widgetId) }
                    val hostView = remember(widgetId, provider) {
                        provider?.let { activity.appWidgetHost.createView(context, widgetId, it) }
                    }
                    Column {
                        var dragDistance by remember(widgetId) { mutableFloatStateOf(0f) }
                        val dragThreshold = with(LocalDensity.current) { 54.dp.toPx() }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                provider?.loadLabel(context.packageManager)?.toString() ?: "Unavailable widget",
                                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "⠿  HOLD + DRAG",
                                color = accentColor,
                                fontSize = 9.sp,
                                letterSpacing = 1.sp,
                                modifier = Modifier.pointerInput(widgetId, widgetIds) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragDistance = 0f },
                                        onDragEnd = { dragDistance = 0f },
                                        onDragCancel = { dragDistance = 0f }
                                    ) { change, amount ->
                                        change.consume()
                                        dragDistance += amount.y
                                        if (dragDistance >= dragThreshold) {
                                            onMove(widgetId, 1)
                                            dragDistance = 0f
                                        } else if (dragDistance <= -dragThreshold) {
                                            onMove(widgetId, -1)
                                            dragDistance = 0f
                                        }
                                    }
                                }.padding(8.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (hostView != null) {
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
                        } else {
                            Text("This widget is no longer available.", color = WidgetMuted, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { activity.moveWidget(widgetId, -1) },
                                enabled = widgetIndex > 0
                            ) { Text("MOVE UP", color = accentColor, fontSize = 10.sp) }
                            TextButton(
                                onClick = { activity.moveWidget(widgetId, 1) },
                                enabled = widgetIndex < widgetIds.lastIndex
                            ) { Text("MOVE DOWN", color = accentColor, fontSize = 10.sp) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { activity.removeWidget(widgetId) }) {
                                Text("REMOVE", color = accentColor, fontSize = 10.sp, letterSpacing = 1.sp)
                            }
                        }
                        Text("HEIGHT  ·  $widgetHeightDp DP", color = Color.White, fontSize = 10.sp, letterSpacing = 1.sp)
                        Slider(
                            value = widgetHeightDp.toFloat(),
                            onValueChange = { onHeightChange(widgetId, it.toInt()) },
                            valueRange = 100f..360f,
                            steps = 12,
                            colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor)
                        )
                        HorizontalDivider(color = Color(0xFF393336))
                    }
                }
             }
        }

        Button(
            onClick = { pickerOpen = true },
            modifier = Modifier.padding(top = 12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = WidgetInk)
        ) {
            Text("ADD WIDGET", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(8.dp))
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
