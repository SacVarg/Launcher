package com.sacvarg.noirblush

import android.app.role.RoleManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.appwidget.AppWidgetHostView
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore by preferencesDataStore(name = "launcher_settings")
private val Pink = Color(0xFFF4AFC0)
private val Ink = Color(0xFF090909)
private val Muted = Color(0xFF9C9295)

private data class LaunchableApp(val label: String, val packageName: String, val icon: Drawable)

class MainActivity : ComponentActivity() {
    lateinit var appWidgetHost: AppWidgetHost
        private set
    private lateinit var appWidgetManager: AppWidgetManager
    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetProvider: AppWidgetProviderInfo? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetHost = AppWidgetHost(this, APP_WIDGET_HOST_ID)
        appWidgetManager = AppWidgetManager.getInstance(this)
        setContent { NoirBlushApp() }
    }

    override fun onStart() {
        super.onStart()
        appWidgetHost.startListening()
    }

    override fun onStop() {
        appWidgetHost.stopListening()
        super.onStop()
    }

    @Suppress("DEPRECATION")
    fun addWidget(provider: AppWidgetProviderInfo) {
        pendingWidgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetProvider = provider
        if (appWidgetManager.bindAppWidgetIdIfAllowed(pendingWidgetId, provider.provider)) {
            completeWidgetBinding(pendingWidgetId, provider)
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            startActivityForResult(bindIntent, REQUEST_BIND_WIDGET)
        }
    }

    fun removeWidget(widgetId: Int) {
        appWidgetHost.deleteAppWidgetId(widgetId)
        lifecycleScope.launch {
            dataStore.edit { prefs ->
                val idsKey = stringSetPreferencesKey("widget_ids")
                prefs[idsKey] = (prefs[idsKey] ?: emptySet<String>()) - widgetId.toString()
                prefs.remove(intPreferencesKey("widget_height_$widgetId"))
                val orderKey = stringPreferencesKey("widget_order")
                prefs[orderKey] = (prefs[orderKey] ?: "").split(",")
                    .filter { it.isNotBlank() && it != widgetId.toString() }.joinToString(",")
                if (prefs[intPreferencesKey("widget_id")] == widgetId) {
                    prefs.remove(intPreferencesKey("widget_id"))
                }
            }
        }
    }

    fun moveWidget(widgetId: Int, direction: Int) {
        lifecycleScope.launch {
            dataStore.edit { prefs ->
                val idsKey = stringSetPreferencesKey("widget_ids")
                val savedIds = (prefs[idsKey] ?: emptySet<String>()).mapNotNull { it.toIntOrNull() }.toSet()
                val savedOrder = (prefs[stringPreferencesKey("widget_order")] ?: "")
                    .split(",").mapNotNull { it.toIntOrNull() }.filter { it in savedIds }
                val ids = (savedOrder + savedIds.filter { it !in savedOrder }).toMutableList()
                val index = ids.indexOf(widgetId)
                val target = index + direction
                if (index >= 0 && target in ids.indices) {
                    val moved = ids.removeAt(index)
                    ids.add(target, moved)
                    prefs[stringPreferencesKey("widget_order")] = ids.joinToString(",")
                }
            }
        }
    }

    fun updateHostedWidgetSize(view: AppWidgetHostView, widthDp: Float, heightDp: Int) {
        val safeWidth = widthDp.coerceAtLeast(1f)
        val safeHeight = heightDp.coerceAtLeast(80)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            view.updateAppWidgetSize(Bundle(), listOf(SizeF(safeWidth, safeHeight.toFloat())))
        } else {
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(
                Bundle(),
                safeWidth.toInt(),
                safeHeight,
                safeWidth.toInt(),
                safeHeight
            )
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_BIND_WIDGET -> {
                val id = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                    ?: pendingWidgetId
                val provider = appWidgetManager.getAppWidgetInfo(id) ?: pendingWidgetProvider
                if (resultCode == RESULT_OK && id >= 0 && provider != null) {
                    completeWidgetBinding(id, provider)
                } else {
                    if (id >= 0) appWidgetHost.deleteAppWidgetId(id)
                    clearPendingWidget()
                }
            }
            REQUEST_CONFIGURE_WIDGET -> {
                val id = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
                    ?: pendingWidgetId
                if (resultCode == RESULT_OK && id >= 0) {
                    persistWidgetId(id)
                } else if (id >= 0) {
                    appWidgetHost.deleteAppWidgetId(id)
                }
                clearPendingWidget()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun completeWidgetBinding(id: Int, provider: AppWidgetProviderInfo) {
        pendingWidgetId = id
        pendingWidgetProvider = provider
        val configure = provider.configure
        if (configure == null) {
            persistWidgetId(id)
            clearPendingWidget()
            return
        }

        val configureIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .setComponent(configure)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        try {
            startActivityForResult(configureIntent, REQUEST_CONFIGURE_WIDGET)
        } catch (_: ActivityNotFoundException) {
            persistWidgetId(id)
            clearPendingWidget()
        }
    }

    private fun persistWidgetId(id: Int) {
        lifecycleScope.launch {
            dataStore.edit { prefs ->
                val idsKey = stringSetPreferencesKey("widget_ids")
                val ids = (prefs[idsKey] ?: emptySet<String>()).toMutableSet()
                prefs[intPreferencesKey("widget_id")]?.let { ids.add(it.toString()) }
                ids.add(id.toString())
                prefs[idsKey] = ids
                val orderKey = stringPreferencesKey("widget_order")
                val currentOrder = (prefs[orderKey] ?: "").split(",").mapNotNull { it.toIntOrNull() }
                val numericIds = ids.mapNotNull { it.toIntOrNull() }.toSet()
                prefs[orderKey] = (currentOrder.filter { it in numericIds } + numericIds.filter { it !in currentOrder }).distinct().joinToString(",")
                prefs.remove(intPreferencesKey("widget_id"))
            }
        }
    }

    private fun clearPendingWidget() {
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetProvider = null
    }

    companion object {
        private const val APP_WIDGET_HOST_ID = 0x4E4F4952
        private const val REQUEST_BIND_WIDGET = 4101
        private const val REQUEST_CONFIGURE_WIDGET = 4102
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoirBlushApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences by context.dataStore.data.collectAsState(initial = emptyPreferences())
    var backupMessage by remember { mutableStateOf("") }

    var wallpaperBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    try { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
                    catch (_: Exception) { null }
                }
                wallpaperBitmap = decoded
                context.dataStore.edit { it[stringPreferencesKey("wallpaper_uri")] = uri.toString() }
            }
        }
    }
    LaunchedEffect(preferences[stringPreferencesKey("wallpaper_uri")]) {
        val savedUri = preferences[stringPreferencesKey("wallpaper_uri")]
        if (wallpaperBitmap == null && !savedUri.isNullOrBlank()) {
            wallpaperBitmap = withContext(Dispatchers.IO) {
                try { context.contentResolver.openInputStream(android.net.Uri.parse(savedUri))?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
                catch (_: Exception) { null }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val backupJson = JSONObject()
                .put("format_version", 1)
                .put("show_labels", preferences[booleanPreferencesKey("show_labels")] ?: true)
                .put("show_dock", preferences[booleanPreferencesKey("show_dock")] ?: true)
                .put("grid_columns", preferences[intPreferencesKey("grid_columns")] ?: 4)
                .put("icon_size", preferences[intPreferencesKey("icon_size")] ?: 42)
                .put("widget_height_dp", preferences[intPreferencesKey("widget_height_dp")] ?: 160)
                .put("theme_mode", preferences[stringPreferencesKey("theme_mode")] ?: "system")
                .put("accent_palette", preferences[stringPreferencesKey("accent_palette")] ?: "blush")
                .put("favorite_packages", JSONArray((preferences[stringSetPreferencesKey("favorite_packages")] ?: emptySet()).sorted()))
                .put("hidden_packages", JSONArray((preferences[stringSetPreferencesKey("hidden_packages")] ?: emptySet()).sorted()))

            scope.launch {
                backupMessage = try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("Unable to open destination")
                        output.use { it.write(backupJson.toString(2).toByteArray(Charsets.UTF_8)) }
                    }
                    "Backup exported"
                } catch (_: Exception) {
                    "Could not export backup"
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupMessage = try {
                    val rawJson = withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: error("Unable to open backup")
                        input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    }
                    val json = JSONObject(rawJson)
                    require(json.optInt("format_version", 0) == 1) { "Unsupported backup" }
                    val requestedTheme = json.optString("theme_mode", "system")
                        .takeIf { it in setOf("system", "light", "dark") } ?: "system"
                    val requestedAccent = json.optString("accent_palette", "blush")
                        .takeIf { it in setOf("blush", "lavender", "mint", "sky") } ?: "blush"

                    context.dataStore.edit { prefs ->
                        prefs[booleanPreferencesKey("show_labels")] = json.optBoolean("show_labels", true)
                        prefs[booleanPreferencesKey("show_dock")] = json.optBoolean("show_dock", true)
                        prefs[intPreferencesKey("grid_columns")] = json.optInt("grid_columns", 4).coerceIn(3, 6)
                        prefs[intPreferencesKey("icon_size")] = json.optInt("icon_size", 42).coerceIn(28, 64)
                        prefs[intPreferencesKey("widget_height_dp")] = json.optInt("widget_height_dp", 160).coerceIn(100, 360)
                        prefs[stringPreferencesKey("theme_mode")] = requestedTheme
                        prefs[stringPreferencesKey("accent_palette")] = requestedAccent
                        prefs[stringSetPreferencesKey("favorite_packages")] = json.readPackageSet("favorite_packages")
                        prefs[stringSetPreferencesKey("hidden_packages")] = json.readPackageSet("hidden_packages")
                    }
                    "Backup restored"
                } catch (_: Exception) {
                    "Could not restore backup"
                }
            }
        }
    }

    val showLabels = preferences[booleanPreferencesKey("show_labels")] ?: true
    val gridColumns = preferences[intPreferencesKey("grid_columns")] ?: 4
    val iconSize = preferences[intPreferencesKey("icon_size")] ?: 42
    val favoritePackages = preferences[stringSetPreferencesKey("favorite_packages")] ?: emptySet()
    val hiddenPackages = preferences[stringSetPreferencesKey("hidden_packages")] ?: emptySet()
    val showDock = preferences[booleanPreferencesKey("show_dock")] ?: true
    val dockWidgets = preferences[booleanPreferencesKey("dock_widgets")] ?: true
    val dockApps = preferences[booleanPreferencesKey("dock_apps")] ?: true
    val dockSettings = preferences[booleanPreferencesKey("dock_settings")] ?: true
    val fontStyle = preferences[stringPreferencesKey("font_style")] ?: "default"
    val gestureUp = preferences[stringPreferencesKey("gesture_up")] ?: "drawer"
    val themeMode = preferences[stringPreferencesKey("theme_mode")] ?: "system"
    val accentPalette = preferences[stringPreferencesKey("accent_palette")] ?: "blush"
    val accentColor = when (accentPalette) {
        "lavender" -> Color(0xFFC7B5E5)
        "mint" -> Color(0xFFB9D8C4)
        "sky" -> Color(0xFFB9D7E8)
        else -> Pink
    }
    val systemDark = isSystemInDarkTheme()
    val darkMode = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val surfaceColor = if (darkMode) Ink else Color(0xFFF8F2F4)
    val onSurfaceColor = if (darkMode) Color.White else Ink
    val mutedSurfaceColor = if (darkMode) Muted else Color(0xFF6D6266)
    val dividerColor = if (darkMode) Color.DarkGray else Color(0xFFDED2D6)
    val legacyWidgetId = preferences[intPreferencesKey("widget_id")] ?: AppWidgetManager.INVALID_APPWIDGET_ID
    val savedWidgetIds = (preferences[stringSetPreferencesKey("widget_ids")] ?: emptySet())
        .mapNotNull { it.toIntOrNull() }.toSet() +
        if (legacyWidgetId >= 0) setOf(legacyWidgetId) else emptySet()
    val savedOrder = (preferences[stringPreferencesKey("widget_order")] ?: "")
        .split(",").mapNotNull { it.toIntOrNull() }
    val widgetIds = (savedOrder.filter { it in savedWidgetIds } + savedWidgetIds.filter { it !in savedOrder })
        .distinct()
    val defaultWidgetHeightDp = preferences[intPreferencesKey("widget_height_dp")] ?: 160
    val widgetHeights = widgetIds.associateWith { id ->
        preferences[intPreferencesKey("widget_height_$id")] ?: defaultWidgetHeightDp
    }

    var drawerOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var widgetsOpen by remember { mutableStateOf(false) }
    var hiddenAppsOpen by remember { mutableStateOf(false) }
    var overviewOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var homePage by remember { mutableStateOf(0) }
    var apps by remember { mutableStateOf(emptyList<LaunchableApp>()) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(legacyWidgetId, widgetIds) {
        if (legacyWidgetId >= 0) {
            context.dataStore.edit { prefs ->
                val key = stringSetPreferencesKey("widget_ids")
                prefs[key] = (prefs[key] ?: emptySet<String>()) + legacyWidgetId.toString()
                prefs.remove(intPreferencesKey("widget_id"))
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        apps = queryLaunchableApps(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                apps = queryLaunchableApps(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(apps) {
        if (apps.isNotEmpty()) {
            val installedPackages = apps.map { it.packageName }.toSet()
            context.dataStore.edit { prefs ->
                val favoritesKey = stringSetPreferencesKey("favorite_packages")
                val hiddenKey = stringSetPreferencesKey("hidden_packages")
                prefs[favoritesKey] = (prefs[favoritesKey] ?: emptySet()).intersect(installedPackages)
                prefs[hiddenKey] = (prefs[hiddenKey] ?: emptySet()).intersect(installedPackages)
            }
        }
    }

    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val weekday = remember(now) {
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(now)).uppercase(Locale.getDefault())
    }
    val day = remember(now) { SimpleDateFormat("dd", Locale.getDefault()).format(Date(now)) }
    val visibleApps = remember(apps, search, hiddenPackages) { apps.filter { it.packageName !in hiddenPackages && it.label.contains(search, ignoreCase = true) } }
    val pinnedApps = remember(apps, favoritePackages) { apps.filter { it.packageName in favoritePackages } }
    val homePageCount = maxOf(1, (pinnedApps.size + 3) / 4)
    LaunchedEffect(homePageCount) { homePage = homePage.coerceIn(0, homePageCount - 1) }
    val appsOnPage = pinnedApps.drop(homePage * 4).take(4)

    val launcherColorScheme = if (darkMode) {
        darkColorScheme(primary = accentColor, tertiary = accentColor, background = surfaceColor, surface = surfaceColor, onSurface = onSurfaceColor)
    } else {
        lightColorScheme(primary = Ink, tertiary = accentColor, background = surfaceColor, surface = surfaceColor, onSurface = onSurfaceColor)
    }

    MaterialTheme(colorScheme = launcherColorScheme) {
        SideEffect {
            (context as? ComponentActivity)?.window?.let { window ->
                @Suppress("DEPRECATION")
                run {
                    window.decorView.systemUiVisibility = if (darkMode) {
                        0
                    } else {
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    }
                }
                window.statusBarColor = surfaceColor.toArgb()
                window.navigationBarColor = surfaceColor.toArgb()
            }
        }

        Box(
            Modifier.fillMaxSize()
                .background(surfaceColor)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            if (!drawerOpen && !settingsOpen && !widgetsOpen && !hiddenAppsOpen && !overviewOpen && wallpaperBitmap != null) {
                Image(
                    painter = BitmapPainter(wallpaperBitmap!!),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    alpha = 0.28f
                )
            }
            when {
                overviewOpen -> HomeOverviewScreen(
                    pageCount = homePageCount,
                    currentPage = homePage,
                    accentColor = accentColor,
                    surfaceColor = surfaceColor,
                    onSelectPage = { homePage = it; overviewOpen = false },
                    onBack = { overviewOpen = false }
                )

                hiddenAppsOpen -> HiddenAppsScreen(
                    apps = apps,
                    hiddenPackages = hiddenPackages,
                    surfaceColor = surfaceColor,
                    onSurfaceColor = onSurfaceColor,
                    mutedColor = mutedSurfaceColor,
                    dividerColor = dividerColor,
                    onToggleHidden = { packageName ->
                        scope.launch {
                            context.dataStore.edit { prefs ->
                                val key = stringSetPreferencesKey("hidden_packages")
                                val updated = (prefs[key] ?: emptySet<String>()).toMutableSet()
                                if (!updated.add(packageName)) updated.remove(packageName)
                                prefs[key] = updated
                            }
                        }
                    },
                    onBack = { hiddenAppsOpen = false }
                )

                widgetsOpen -> (context as? MainActivity)?.let { activity ->
                    WidgetScreen(
                        activity = activity,
                        widgetIds = widgetIds,
                        widgetHeights = widgetHeights,
                        accentColor = accentColor,
                        onHeightChange = { widgetId, value ->
                            scope.launch {
                                context.dataStore.edit { it[intPreferencesKey("widget_height_$widgetId")] = value }
                            }
                        },
                        onMove = { widgetId, direction -> activity.moveWidget(widgetId, direction) },
                        onBack = { widgetsOpen = false }
                    )
                }

                settingsOpen -> SettingsScreen(
                    showLabels = showLabels,
                    gridColumns = gridColumns,
                    iconSize = iconSize,
                    themeMode = themeMode,
                    accentPalette = accentPalette,
                    showDock = showDock,
                    dockWidgets = dockWidgets,
                    dockApps = dockApps,
                    dockSettings = dockSettings,
                    fontStyle = fontStyle,
                    gestureUp = gestureUp,
                    onWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                    backupMessage = backupMessage,
                    surfaceColor = surfaceColor,
                    onSurfaceColor = onSurfaceColor,
                    mutedColor = mutedSurfaceColor,
                    dividerColor = dividerColor,
                    onThemeModeChange = { mode ->
                        scope.launch { context.dataStore.edit { it[stringPreferencesKey("theme_mode")] = mode } }
                    },
                    onAccentPaletteChange = { palette ->
                        scope.launch { context.dataStore.edit { it[stringPreferencesKey("accent_palette")] = palette } }
                    },
                    onShowDockChange = { enabled ->
                        scope.launch { context.dataStore.edit { it[booleanPreferencesKey("show_dock")] = enabled } }
                    },
                    onDockWidgetsChange = { enabled -> scope.launch { context.dataStore.edit { it[booleanPreferencesKey("dock_widgets")] = enabled } } },
                    onDockAppsChange = { enabled -> scope.launch { context.dataStore.edit { it[booleanPreferencesKey("dock_apps")] = enabled } } },
                    onDockSettingsChange = { enabled -> scope.launch { context.dataStore.edit { it[booleanPreferencesKey("dock_settings")] = enabled } } },
                    onFontStyleChange = { style -> scope.launch { context.dataStore.edit { it[stringPreferencesKey("font_style")] = style } } },
                    onGestureUpChange = { gesture -> scope.launch { context.dataStore.edit { it[stringPreferencesKey("gesture_up")] = gesture } } },
                    onManageHiddenApps = { hiddenAppsOpen = true },
                    onManageWidgets = { widgetsOpen = true },
                    onExportBackup = { exportBackupLauncher.launch("noir-blush-settings.json") },
                    onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "text/json")) },
                    onLabelsChange = { enabled ->
                        scope.launch { context.dataStore.edit { it[booleanPreferencesKey("show_labels")] = enabled } }
                    },
                    onGridColumnsChange = { value ->
                        scope.launch { context.dataStore.edit { it[intPreferencesKey("grid_columns")] = value } }
                    },
                    onIconSizeChange = { value ->
                        scope.launch { context.dataStore.edit { it[intPreferencesKey("icon_size")] = value } }
                    },
                    onSetDefault = { requestDefaultHome(context) },
                    onBack = { settingsOpen = false }
                )

                drawerOpen -> Column(
                    Modifier.fillMaxSize().background(surfaceColor).padding(horizontal = 22.dp, vertical = 26.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("APPLICATIONS", color = MaterialTheme.colorScheme.tertiary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { drawerOpen = false }) { Text("CLOSE", color = MaterialTheme.colorScheme.tertiary) }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search apps", color = mutedSurfaceColor) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = onSurfaceColor,
                            unfocusedTextColor = onSurfaceColor,
                            focusedBorderColor = MaterialTheme.colorScheme.tertiary,
                            unfocusedBorderColor = dividerColor,
                            cursorColor = MaterialTheme.colorScheme.tertiary
                        )
                    )
                    Spacer(Modifier.height(14.dp))
                    if (visibleApps.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                if (apps.isEmpty()) "NO LAUNCHABLE APPS FOUND" else "NO MATCHING APPS",
                                color = mutedSurfaceColor, fontSize = 11.sp, letterSpacing = 1.5.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns.coerceIn(3, 6)),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(visibleApps, key = { it.packageName }) { app ->
                                AppTile(
                                    app = app,
                                    iconSize = iconSize,
                                    showLabel = showLabels,
                                    isPinned = app.packageName in favoritePackages,
                                    labelColor = onSurfaceColor,
                                    onClick = {
                                        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                                    },
                                    onLongClick = {
                                        scope.launch {
                                            context.dataStore.edit { prefs ->
                                                val key = stringSetPreferencesKey("favorite_packages")
                                                val updated = (prefs[key] ?: emptySet<String>()).toMutableSet()
                                                if (!updated.add(app.packageName)) updated.remove(app.packageName)
                                                prefs[key] = updated
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                else -> Row(
                    Modifier.fillMaxSize()
                        .pointerInput(drawerOpen) {
                            var distance = 0f
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, amount -> distance += amount },
                                onDragEnd = {
                                    if (distance < -55f) when (gestureUp) {
                                        "drawer" -> drawerOpen = true
                                        "widgets" -> widgetsOpen = true
                                        "settings" -> settingsOpen = true
                                    }
                                    if (distance > 55f && drawerOpen) drawerOpen = false
                                    distance = 0f
                                }
                            )
                        }
                        .combinedClickable(onClick = {}, onLongClick = { settingsOpen = true })
                ) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().background(accentColor.copy(alpha = if (wallpaperBitmap != null) 0.82f else 1f))
                            .padding(start = 22.dp, top = 34.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("TIME", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Row(verticalAlignment = Alignment.Top) {
                                Text(time.take(2), color = Ink, fontSize = 76.sp, lineHeight = 78.sp, fontWeight = FontWeight.Black, fontFamily = when (fontStyle) { "serif" -> FontFamily.Serif; "mono" -> FontFamily.Monospace; "sans" -> FontFamily.SansSerif; else -> FontFamily.Default })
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
                        Modifier.weight(1f).fillMaxHeight().background(surfaceColor.copy(alpha = if (wallpaperBitmap != null) 0.82f else 1f))
                            .padding(horizontal = 18.dp, vertical = 30.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            if (widgetIds.isNotEmpty()) {
                                (context as? MainActivity)?.let { activity ->
                                    HomeWidgetSurface(
                                        activity = activity,
                                        widgetIds = widgetIds,
                                        widgetHeights = widgetHeights
                                    )
                                }
                            } else {
                                Text("●  THE NOVA SETUP", color = MaterialTheme.colorScheme.tertiary, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(24.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    repeat(8) { index ->
                                        Box(Modifier.weight(1f).height(3.dp).background(if (index < 5) onSurfaceColor else dividerColor))
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("A QUIETER WAY TO BEGIN.", color = mutedSurfaceColor, fontSize = 9.sp, letterSpacing = 1.sp)
                            }
                        }
                        Column(
                            Modifier.pointerInput(homePage, homePageCount) {
                                var horizontalDistance = 0f
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { _, amount -> horizontalDistance += amount },
                                    onDragEnd = {
                                        if (horizontalDistance < -45f) homePage = (homePage + 1).coerceAtMost(homePageCount - 1)
                                        if (horizontalDistance > 45f) homePage = (homePage - 1).coerceAtLeast(0)
                                        horizontalDistance = 0f
                                    }
                                )
                            },
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (pinnedApps.isEmpty()) {
                                Text(
                                    "LONG-PRESS AN APP TO PIN IT",
                                    color = mutedSurfaceColor, fontSize = 9.sp, letterSpacing = 1.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                                )
                            } else {
                                appsOnPage.chunked(2).forEach { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        pair.forEach { app ->
                                            PinnedAppAction(app = app, iconSize = iconSize, showLabel = showLabels, labelColor = onSurfaceColor) {
                                                context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                                            }
                                        }
                                    }
                                }
                                if (homePageCount > 1) {
                                    Text(
                                        "${homePage + 1} / $homePageCount",
                                        color = mutedSurfaceColor, fontSize = 9.sp, letterSpacing = 1.5.sp,
                                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            if (showDock && (dockWidgets || dockApps || dockSettings)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    if (dockWidgets) ShortcutGlyph(Icons.Outlined.Widgets, "Widgets", onSurfaceColor) { widgetsOpen = true }
                                    if (dockApps) ShortcutGlyph(Icons.Outlined.Apps, "Open app drawer", onSurfaceColor) { drawerOpen = true }
                                    if (dockSettings) ShortcutGlyph(Icons.Outlined.Settings, "Open settings", onSurfaceColor) { settingsOpen = true }
                                }
                            }
                            Text("OVERVIEW", color = mutedSurfaceColor, fontSize = 8.sp, letterSpacing = 1.5.sp,
                                modifier = Modifier.fillMaxWidth().clickable { overviewOpen = true }.padding(top = 4.dp), textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            if (!drawerOpen && !settingsOpen) {
                Text(
                    "HOLD FOR SETTINGS  ·  SWIPE UP FOR APPS",
                    color = mutedSurfaceColor, fontSize = 8.sp, letterSpacing = 1.2.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeWidgetSurface(activity: MainActivity, widgetIds: List<Int>, widgetHeights: Map<Int, Int>) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        widgetIds.forEach { widgetId ->
            key(widgetId) {
                val provider = remember(widgetId) { manager.getAppWidgetInfo(widgetId) }
                val hostView = remember(widgetId, provider) {
                    provider?.let { activity.appWidgetHost.createView(context, widgetId, it) }
                }
                if (hostView != null) {
                    val widgetHeightDp = widgetHeights[widgetId] ?: 160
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
                    Text(
                        "WIDGET UNAVAILABLE · OPEN WIDGET SETTINGS",
                        color = Muted, fontSize = 9.sp, letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppTile(
    app: LaunchableApp,
    iconSize: Int,
    showLabel: Boolean,
    isPinned: Boolean,
    labelColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val iconBitmap = remember(app.packageName) { app.icon.toBitmapImage() }
    Column(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = BitmapPainter(iconBitmap),
            contentDescription = app.label,
            modifier = Modifier.size(iconSize.coerceIn(28, 64).dp)
        )
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                app.label + if (isPinned) "  ★" else "",
                color = if (isPinned) MaterialTheme.colorScheme.tertiary else labelColor,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun PinnedAppAction(app: LaunchableApp, iconSize: Int, showLabel: Boolean, labelColor: Color, onClick: () -> Unit) {
    val iconBitmap = remember(app.packageName) { app.icon.toBitmapImage() }
    Column(
        Modifier.widthIn(min = 52.dp, max = 100.dp).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = BitmapPainter(iconBitmap),
            contentDescription = app.label,
            modifier = Modifier.size(iconSize.coerceIn(28, 64).dp)
        )
        if (showLabel) {
            Spacer(Modifier.height(4.dp))
            Text(
                app.label, color = labelColor, fontSize = 9.sp, lineHeight = 11.sp,
                textAlign = TextAlign.Center, maxLines = 1
            )
        }
    }
}

@Composable
private fun ShortcutGlyph(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun SettingsScreen(
    showLabels: Boolean,
    gridColumns: Int,
    iconSize: Int,
    themeMode: String,
    accentPalette: String,
    showDock: Boolean,
    dockWidgets: Boolean,
    dockApps: Boolean,
    dockSettings: Boolean,
    fontStyle: String,
    gestureUp: String,
    onWallpaper: () -> Unit,
    backupMessage: String,
    surfaceColor: Color,
    onSurfaceColor: Color,
    mutedColor: Color,
    dividerColor: Color,
    onThemeModeChange: (String) -> Unit,
    onAccentPaletteChange: (String) -> Unit,
    onShowDockChange: (Boolean) -> Unit,
    onDockWidgetsChange: (Boolean) -> Unit,
    onDockAppsChange: (Boolean) -> Unit,
    onDockSettingsChange: (Boolean) -> Unit,
    onFontStyleChange: (String) -> Unit,
    onGestureUpChange: (String) -> Unit,
    onManageHiddenApps: () -> Unit,
    onManageWidgets: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onLabelsChange: (Boolean) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onIconSizeChange: (Int) -> Unit,
    onSetDefault: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(surfaceColor)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SETTINGS", color = MaterialTheme.colorScheme.tertiary, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("DONE", color = MaterialTheme.colorScheme.tertiary) }
        }
        Spacer(Modifier.height(18.dp))
        Text("Make it yours.", color = onSurfaceColor, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(26.dp))
        Text("APPEARANCE", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("system" to "SYSTEM", "light" to "LIGHT", "dark" to "DARK").forEach { (mode, label) ->
                FilterChip(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    label = { Text(label, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiary,
                        selectedLabelColor = Ink,
                        labelColor = onSurfaceColor
                    )
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("ACCENT PALETTE", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "blush" to "BLUSH",
                "lavender" to "LAVENDER",
                "mint" to "MINT",
                "sky" to "SKY"
            ).forEach { (palette, label) ->
                FilterChip(
                    selected = accentPalette == palette,
                    onClick = { onAccentPaletteChange(palette) },
                    label = { Text(label, fontSize = 9.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiary,
                        selectedLabelColor = Ink,
                        labelColor = onSurfaceColor
                    )
                )
            }
        }
        Text("WALLPAPER", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        TextButton(onClick = onWallpaper) { Text("CHOOSE PHOTO WALLPAPER", color = MaterialTheme.colorScheme.tertiary) }
        Spacer(Modifier.height(8.dp))
        Text("TYPE STYLE", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            listOf("default" to "DEFAULT", "serif" to "SERIF", "sans" to "SANS", "mono" to "MONO").forEach { (value, label) ->
                FilterChip(selected = fontStyle == value, onClick = { onFontStyleChange(value) }, label = { Text(label, fontSize = 9.sp) })
            }
        }
        Text("SWIPE UP ACTION", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            listOf("drawer" to "APPS", "widgets" to "WIDGETS", "settings" to "SETTINGS", "none" to "OFF").forEach { (value, label) ->
                FilterChip(selected = gestureUp == value, onClick = { onGestureUpChange(value) }, label = { Text(label, fontSize = 9.sp) })
            }
        }
        Text("HOME SCREEN", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Home controls", color = onSurfaceColor, fontSize = 15.sp)
                Text("Show widget, apps and settings shortcuts", color = mutedColor, fontSize = 12.sp)
            }
            Switch(checked = showDock, onCheckedChange = onShowDockChange)
        }
        if (showDock) {
            listOf(Triple("Widgets shortcut", dockWidgets, onDockWidgetsChange), Triple("App drawer shortcut", dockApps, onDockAppsChange), Triple("Settings shortcut", dockSettings, onDockSettingsChange)).forEach { (label, enabled, callback) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = onSurfaceColor, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = callback)
                }
            }
        }
        HorizontalDivider(color = dividerColor)
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onManageHiddenApps).padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Hidden applications", color = onSurfaceColor, fontSize = 15.sp)
                Text("Choose which apps appear in the drawer", color = mutedColor, fontSize = 12.sp)
            }
            Text("MANAGE", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        HorizontalDivider(color = dividerColor)
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onManageWidgets).padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Home-screen widget", color = onSurfaceColor, fontSize = 15.sp)
                Text("Add, configure or remove the hosted widget", color = mutedColor, fontSize = 12.sp)
            }
            Text("MANAGE", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        HorizontalDivider(color = dividerColor)
        Text("APP DRAWER", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("App labels", color = onSurfaceColor, fontSize = 15.sp)
                Text("Show names under app icons", color = mutedColor, fontSize = 12.sp)
            }
            Switch(checked = showLabels, onCheckedChange = onLabelsChange)
        }
        HorizontalDivider(color = dividerColor)
        Spacer(Modifier.height(16.dp))
        Text("GRID COLUMNS  ·  $gridColumns", color = onSurfaceColor, fontSize = 13.sp)
        Slider(
            value = gridColumns.toFloat(),
            onValueChange = { onGridColumnsChange(it.toInt()) },
            valueRange = 3f..6f,
            steps = 2,
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.tertiary, activeTrackColor = MaterialTheme.colorScheme.tertiary)
        )
        Spacer(Modifier.height(8.dp))
        Text("ICON SIZE  ·  $iconSize DP", color = onSurfaceColor, fontSize = 13.sp)
        Slider(
            value = iconSize.toFloat(),
            onValueChange = { onIconSizeChange(it.toInt()) },
            valueRange = 28f..64f,
            steps = 8,
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.tertiary, activeTrackColor = MaterialTheme.colorScheme.tertiary)
        )
        Spacer(Modifier.height(22.dp))
        Text("BACKUP & RESTORE", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(onClick = onExportBackup) { Text("EXPORT", color = MaterialTheme.colorScheme.tertiary) }
            TextButton(onClick = onImportBackup) { Text("IMPORT", color = MaterialTheme.colorScheme.tertiary) }
        }
        Text(
            "Saves appearance, layout, pinned and hidden app preferences. Android widget bindings are device-specific and are not included.",
            color = mutedColor, fontSize = 11.sp, lineHeight = 16.sp
        )
        if (backupMessage.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(backupMessage, color = onSurfaceColor, fontSize = 11.sp)
        }
        Spacer(Modifier.height(22.dp))
        Text("ANDROID", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onSetDefault).padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Set as default launcher", color = onSurfaceColor, fontSize = 15.sp)
                Text("Choose NOIR / BLUSH as your Home app", color = mutedColor, fontSize = 12.sp)
            }
            Text("OPEN", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        HorizontalDivider(color = dividerColor)
        Spacer(Modifier.height(24.dp))
        Text("NOIR / BLUSH  ·  VERSION 0.1.0", color = mutedColor, fontSize = 9.sp, letterSpacing = 1.5.sp)
    }
}

@Composable
private fun HomeOverviewScreen(
    pageCount: Int,
    currentPage: Int,
    accentColor: Color,
    surfaceColor: Color,
    onSelectPage: (Int) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(surfaceColor).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HOME OVERVIEW", color = accentColor, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("DONE", color = accentColor) }
        }
        Spacer(Modifier.height(24.dp))
        Text("Your pages.", color = MaterialTheme.colorScheme.onSurface, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("Choose a page to return to it.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(24.dp))
        for (page in 0 until pageCount) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp).clickable { onSelectPage(page) },
                color = if (page == currentPage) accentColor.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                border = if (page == currentPage) androidx.compose.foundation.BorderStroke(1.dp, accentColor) else null
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("0${page + 1}", color = accentColor, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(16.dp))
                    Text("HOME PAGE ${page + 1}", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, letterSpacing = 1.5.sp)
                    Spacer(Modifier.weight(1f))
                    if (page == currentPage) Text("CURRENT", color = accentColor, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
private fun HiddenAppsScreen(
    apps: List<LaunchableApp>,
    hiddenPackages: Set<String>,
    surfaceColor: Color,
    onSurfaceColor: Color,
    mutedColor: Color,
    dividerColor: Color,
    onToggleHidden: (String) -> Unit,
    onBack: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filteredApps = remember(apps, search) {
        apps.filter { it.label.contains(search, ignoreCase = true) }
    }

    Column(
        Modifier.fillMaxSize().background(surfaceColor).padding(horizontal = 22.dp, vertical = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HIDDEN APPS", color = MaterialTheme.colorScheme.tertiary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("DONE", color = MaterialTheme.colorScheme.tertiary) }
        }
        Spacer(Modifier.height(20.dp))
        Text("Keep the drawer quiet.", color = onSurfaceColor, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Hidden apps stay installed and can still be opened from pinned shortcuts.", color = mutedColor, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Find an app", color = mutedColor) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = onSurfaceColor,
                unfocusedTextColor = onSurfaceColor,
                focusedBorderColor = MaterialTheme.colorScheme.tertiary,
                unfocusedBorderColor = dividerColor,
                cursorColor = MaterialTheme.colorScheme.tertiary
            )
        )
        Spacer(Modifier.height(10.dp))
        Text("${hiddenPackages.size} HIDDEN", color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp, letterSpacing = 2.sp)
        if (filteredApps.isEmpty()) {
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("NO MATCHING APPS", color = mutedColor, fontSize = 11.sp, letterSpacing = 1.5.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val bitmap = remember(app.packageName) { app.icon.toBitmapImage() }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = BitmapPainter(bitmap),
                            contentDescription = app.label,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(app.label, color = onSurfaceColor, fontSize = 14.sp)
                            Text(app.packageName, color = mutedColor, fontSize = 9.sp, maxLines = 1)
                        }
                        Switch(
                            checked = app.packageName in hiddenPackages,
                            onCheckedChange = { onToggleHidden(app.packageName) }
                        )
                    }
                    HorizontalDivider(color = dividerColor)
                }
            }
        }
    }
}

private fun JSONObject.readPackageSet(key: String): Set<String> {
    val array: JSONArray = optJSONArray(key) ?: return emptySet()
    return buildSet {
        for (index in 0 until array.length()) {
            val packageName = array.optString(index)
            if (packageName.isNotBlank()) add(packageName)
        }
    }
}

@Suppress("DEPRECATION")
private fun queryLaunchableApps(context: Context): List<LaunchableApp> {
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(launcherIntent, 0)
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

private fun requestDefaultHome(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
            !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
        ) {
            context.startActivity(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        }
    } else {
        context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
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
