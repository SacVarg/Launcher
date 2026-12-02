package com.sacvarg.noirblush

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val android.content.Context.dataStore by preferencesDataStore(name = "launcher_settings")
private val PINK = Color(0xFFF4AFC0)
private val INK = Color(0xFF090909)
private val MUTED = Color(0xFF9C9295)

data class LaunchableApp(val label: String, val packageName: String, val icon: android.graphics.drawable.Drawable)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NoirBlushApp() }
    }
}

@Composable
private fun NoirBlushApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by context.dataStore.data.collectAsState(initial = androidx.datastore.preferences.core.emptyPreferences())
    val showLabels = prefs[booleanPreferencesKey("show_labels")] ?: true
    val accentMode = prefs[stringPreferencesKey("accent_mode")] ?: "blush"
    var drawerOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf(emptyList<LaunchableApp>()) }

    LaunchedEffect(Unit) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        apps = context.packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) null else LaunchableApp(
                    info.loadLabel(context.packageManager).toString(), pkg, info.loadIcon(context.packageManager)
                )
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    val filteredApps = apps.filter { it.label.contains(query, ignoreCase = true) }
    val clock = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val date = remember { SimpleDateFormat("EEEE", Locale.getDefault()) }
    val day = remember { SimpleDateFormat("dd", Locale.getDefault()) }

    MaterialTheme(colorScheme = darkColorScheme(background = INK, surface = INK, primary = PINK)) {
        Box(
            Modifier.fillMaxSize().background(INK)
                .pointerInput(drawerOpen, settingsOpen) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, drag -> total += drag },
                        onDragEnd = {
                            if (total < -55f) drawerOpen = true
                            if (total > 55f) drawerOpen = false
                            total = 0f
                        }
                    )
                }
        ) {
            if (settingsOpen) {
                SettingsScreen(
                    showLabels = showLabels,
                    onLabelsChange = { value -> scope.launch { context.dataStore.edit { it[booleanPreferencesKey("show_labels")] = value } } },
                    onBack = { settingsOpen = false }
                )
            } else if (drawerOpen) {
                Column(Modifier.fillMaxSize().background(INK).padding(horizontal = 24.dp, vertical = 28.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("APPLICATIONS", color = PINK, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { drawerOpen = false }) { Text("×", color = Color.White, fontSize = 28.sp) }
                    }
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search apps", color = MUTED) },
                        leadingIcon = { Icon(Icons.Outlined.Search, null, tint = PINK) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedBorderColor = PINK, unfocusedBorderColor = Color.DarkGray,
                            cursorColor = PINK
                        )
                    )
                    Spacer(Modifier.height(16.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            Row(
                                Modifier.fillMaxWidth().height(60.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                androidx.compose.foundation.Image(
                                    painter = androidx.compose.ui.graphics.painter.BitmapPainter(app.icon.toBitmapImage()),
                                    contentDescription = app.label,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(app.label, color = Color.White, fontSize = 15.sp)
                                Spacer(Modifier.weight(1f))
                                Text("OPEN", color = PINK, fontSize = 10.sp, letterSpacing = 1.sp)
                                Spacer(Modifier.width(8.dp))
                                androidx.compose.foundation.clickableNoop()
                            }
                            androidx.compose.foundation.clickable(
                                onClick = {
                                    val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                    if (launch != null) context.startActivity(launch)
                                }
                            ) {}
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().background(PINK).padding(start = 22.dp, top = 34.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("TIME", color = INK, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Row(verticalAlignment = Alignment.Top) {
                                Text(clock.format(Date()).take(2), color = INK, fontSize = 76.sp, lineHeight = 78.sp, fontWeight = FontWeight.Black)
                                Text(clock.format(Date()).drop(3), color = INK, fontSize = 23.sp, modifier = Modifier.padding(top = 18.dp, start = 5.dp))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(date.format(Date()).uppercase(Locale.getDefault()), color = INK, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.width(2.dp).height(48.dp).background(INK))
                            Text(day.format(Date()), color = INK, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 9.dp))
                        }
                    }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().background(INK).padding(horizontal = 20.dp, vertical = 30.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("●   THE NOVA SETUP", color = PINK, fontSize = 11.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(24.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                repeat(8) { Box(Modifier.weight(1f).height(3.dp).background(if (it < 5) Color.White else Color.DarkGray)) }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("A QUIETER WAY TO BEGIN.", color = MUTED, fontSize = 9.sp, letterSpacing = 1.sp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                                HomeAction("✉") { drawerOpen = true }
                                HomeAction("◎") { drawerOpen = true }
                            }
                            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                                HomeAction("⌕") { drawerOpen = true }
                                HomeAction("◌") { drawerOpen = true }
                            }
                            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                                HomeAction("⌂") { drawerOpen = true }
                                HomeAction("≡") { settingsOpen = true }
                            }
                        }
                    }
                }
                Text(
                    "HOLD FOR SETTINGS  ·  SWIPE UP FOR APPS",
                    color = Color(0xFF756D70), fontSize = 8.sp, letterSpacing = 1.5.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                )
                androidx.compose.foundation.combinedClickablePlaceholder(
                    onLongClick = { settingsOpen = true }
                )
            }
        }
    }
}

@Composable
private fun HomeAction(glyph: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(glyph, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Light)
    }
}

@Composable
private fun SettingsScreen(showLabels: Boolean, onLabelsChange: (Boolean) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(INK).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SETTINGS", color = PINK, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("DONE", color = PINK) }
        }
        Spacer(Modifier.height(34.dp))
        Text("Make it yours.", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))
        Text("HOME SCREEN", color = PINK, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("App labels", color = Color.White, fontSize = 16.sp)
                Text("Show names beneath shortcuts", color = MUTED, fontSize = 12.sp)
            }
            Switch(checked = showLabels, onCheckedChange = onLabelsChange)
        }
        Divider(color = Color.DarkGray)
        Spacer(Modifier.height(20.dp))
        Text("GESTURES", color = PINK, fontSize = 10.sp, letterSpacing = 2.sp)
        Text("Swipe up · Open app drawer", color = Color.White, modifier = Modifier.padding(top = 18.dp))
        Text("Long press · Open settings", color = Color.White, modifier = Modifier.padding(top = 14.dp))
        Text("Swipe down · Close app drawer", color = Color.White, modifier = Modifier.padding(top = 14.dp))
        Spacer(Modifier.weight(1f))
        Text("NOIR / BLUSH   ·   VERSION 0.1.0", color = MUTED, fontSize = 9.sp, letterSpacing = 1.5.sp)
    }
}

private fun android.graphics.drawable.Drawable.toBitmapImage(): androidx.compose.ui.graphics.ImageBitmap {
    val bmp = android.graphics.Bitmap.createBitmap(
        intrinsicWidth.coerceAtLeast(1), intrinsicHeight.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888
    )
    val canvas = android.graphics.Canvas(bmp)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bmp.asImageBitmap()
}
