package com.sacvarg.noirblush

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore by preferencesDataStore(name = "launcher_settings")
private val Pink = Color(0xFFF4AFC0)
private val Ink = Color(0xFF090909)
private val Muted = Color(0xFF9C9295)

private data class LaunchableApp(val label: String, val packageName: String, val icon: Drawable)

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
    val preferences by context.dataStore.data.collectAsState(initial = emptyPreferences())
    val showLabels = preferences[booleanPreferencesKey("show_labels")] ?: true
    var drawerOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf(emptyList<LaunchableApp>()) }

    LaunchedEffect(Unit) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        apps = context.packageManager.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) null else LaunchableApp(
                    info.loadLabel(context.packageManager).toString(),
                    packageName,
                    info.loadIcon(context.packageManager)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    val weekday = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()).uppercase(Locale.getDefault())
    val day = SimpleDateFormat("dd", Locale.getDefault()).format(Date())
    val visibleApps = apps.filter { it.label.contains(search, ignoreCase = true) }

    MaterialTheme(colorScheme = darkColorScheme(primary = Pink, background = Ink, surface = Ink)) {
        Box(
            Modifier.fillMaxSize()
                .background(Ink)
                .pointerInput(drawerOpen) {
                    var distance = 0f
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, amount -> distance += amount },
                        onDragEnd = {
                            if (distance < -55f) drawerOpen = true
                            if (distance > 55f) drawerOpen = false
                            distance = 0f
                        }
                    )
                }
                .combinedClickable(onClick = {}, onLongClick = { settingsOpen = true })
        ) {
            when {
                settingsOpen -> SettingsScreen(
                    showLabels = showLabels,
                    onLabelsChange = { enabled ->
                        scope.launch { context.dataStore.edit { it[booleanPreferencesKey("show_labels")] = enabled } }
                    },
                    onBack = { settingsOpen = false }
                )
                drawerOpen -> Column(
                    Modifier.fillMaxSize().background(Ink).padding(horizontal = 24.dp, vertical = 28.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("APPLICATIONS", color = Pink, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { drawerOpen = false }) { Text("CLOSE", color = Pink) }
                    }
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search apps", color = Muted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Pink,
                            unfocusedBorderColor = Color.DarkGray,
                            cursorColor = Pink
                        )
                    )
                    Spacer(Modifier.height(14.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(visibleApps, key = { it.packageName }) { app ->
                            Row(
                                Modifier.fillMaxWidth().height(58.dp)
                                    .clickable {
                                        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = BitmapPainter(app.icon.toBitmapImage()),
                                    contentDescription = app.label,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(Modifier.width(16.dp))
                                Text(app.label, color = Color.White, fontSize = 15.sp)
                                Spacer(Modifier.weight(1f))
                                Text("OPEN", color = Pink, fontSize = 10.sp, letterSpacing = 1.sp)
                            }
                        }
                    }
                }
                else -> Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().background(Pink)
                            .padding(start = 22.dp, top = 34.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("TIME", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Row(verticalAlignment = Alignment.Top) {
                                Text(time.take(2), color = Ink, fontSize = 76.sp, lineHeight = 78.sp, fontWeight = FontWeight.Black)
                                Text(time.drop(3), color = Ink, fontSize = 23.sp, modifier = Modifier.padding(top = 18.dp, start = 5.dp))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(weekday, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.width(2.dp).height(48.dp).background(Ink))
                            Text(day, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 9.dp))
                        }
                    }
                    Column(
                        Modifier.weight(1f).fillMaxHeight().background(Ink)
                            .padding(horizontal = 18.dp, vertical = 30.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("●  THE NOVA SETUP", color = Pink, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(24.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                repeat(8) { index ->
                                    Box(Modifier.weight(1f).height(3.dp).background(if (index < 5) Color.White else Color.DarkGray))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("A QUIETER WAY TO BEGIN.", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                ShortcutGlyph("✉", "Open apps") { drawerOpen = true }
                                ShortcutGlyph("◎", "Open apps") { drawerOpen = true }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                ShortcutGlyph("⌕", "Open apps") { drawerOpen = true }
                                ShortcutGlyph("◌", "Open apps") { drawerOpen = true }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                ShortcutGlyph("⌂", "Open apps") { drawerOpen = true }
                                ShortcutGlyph("≡", "Settings") { settingsOpen = true }
                            }
                        }
                    }
                }
            }

            if (!drawerOpen && !settingsOpen) {
                Text(
                    "HOLD FOR SETTINGS  ·  SWIPE UP FOR APPS",
                    color = Color(0xFF756D70), fontSize = 8.sp, letterSpacing = 1.2.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ShortcutGlyph(glyph: String, description: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(glyph, color = Color.White, fontSize = 31.sp, fontWeight = FontWeight.Light)
    }
}

@Composable
private fun SettingsScreen(showLabels: Boolean, onLabelsChange: (Boolean) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Ink).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SETTINGS", color = Pink, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("DONE", color = Pink) }
        }
        Spacer(Modifier.height(34.dp))
        Text("Make it yours.", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))
        Text("HOME SCREEN", color = Pink, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("App labels", color = Color.White, fontSize = 16.sp)
                Text("Show names beneath shortcuts", color = Muted, fontSize = 12.sp)
            }
            Switch(checked = showLabels, onCheckedChange = onLabelsChange)
        }
        HorizontalDivider(color = Color.DarkGray)
        Spacer(Modifier.height(20.dp))
        Text("GESTURES", color = Pink, fontSize = 10.sp, letterSpacing = 2.sp)
        Text("Swipe up · Open app drawer", color = Color.White, modifier = Modifier.padding(top = 18.dp))
        Text("Long press · Open settings", color = Color.White, modifier = Modifier.padding(top = 14.dp))
        Text("Swipe down · Close app drawer", color = Color.White, modifier = Modifier.padding(top = 14.dp))
        Spacer(Modifier.weight(1f))
        Text("NOIR / BLUSH  ·  VERSION 0.1.0", color = Muted, fontSize = 9.sp, letterSpacing = 1.5.sp)
    }
}

private fun Drawable.toBitmapImage(): androidx.compose.ui.graphics.ImageBitmap {
    val bitmap = Bitmap.createBitmap(
        intrinsicWidth.coerceAtLeast(1), intrinsicHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888
    )
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap.asImageBitmap()
}
