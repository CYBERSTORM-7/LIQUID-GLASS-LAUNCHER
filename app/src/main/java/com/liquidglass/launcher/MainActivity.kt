package com.liquidglass.launcher

import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.content.Context
import kotlin.math.roundToInt
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GlassWhite = Color.White.copy(alpha = 0.14f)
private val GlassBorder = Color.White.copy(alpha = 0.26f)
private val TextWhite = Color.White
private val MutedWhite = Color.White.copy(alpha = 0.72f)

data class LauncherApp(
    val label: String,
    val packageName: String,
    val icon: Drawable
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT

        setContent {
            LiquidLauncher()
        }
    }
}

@Composable
private fun LiquidLauncher() {
    val context = LocalContext.current
    val pm = remember(context) { context.packageManager }
    var apps by remember { mutableStateOf(emptyList<LauncherApp>()) }
    var drawerOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("liquid_glass_settings", Context.MODE_PRIVATE) }
    var glassStrength by remember { mutableFloatStateOf(prefs.getFloat("glass_alpha", 0.16f)) }
    var glassBlur by remember { mutableFloatStateOf(prefs.getFloat("glass_blur", 12f)) }
    var darkGlass by remember { mutableStateOf(prefs.getBoolean("dark_glass", true)) }
    var editMode by remember { mutableStateOf(false) }
    var homePositions by remember { mutableStateOf(loadPositions(prefs)) }
    LaunchedEffect(glassStrength, glassBlur, darkGlass) {
        prefs.edit().putFloat("glass_alpha", glassStrength).putFloat("glass_blur", glassBlur)
            .putBoolean("dark_glass", darkGlass).apply()
    }

    LaunchedEffect(Unit) {
        apps = loadLaunchableApps(pm, context.packageName)
    }

    BackHandler(drawerOpen || searchOpen || settingsOpen) {
        when {
            settingsOpen -> settingsOpen = false
            searchOpen -> { searchOpen = false; query = "" }
            drawerOpen -> drawerOpen = false
        }
    }

    val drawerProgress by animateFloatAsState(
        targetValue = if (drawerOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "drawerProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .pointerInput(drawerOpen) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { _, amount -> totalDrag += amount },
                    onDragEnd = {
                        if (!drawerOpen && totalDrag < -65f) drawerOpen = true
                        if (drawerOpen && totalDrag > 65f) drawerOpen = false
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f }
                )
            }
    ) {
        // Wallpaper is supplied by Android because FLAG_SHOW_WALLPAPER is enabled.
        // This gradient adds a subtle cinematic tint without replacing it.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.42f))
                )
            )
        )

        HomeScreen(
            apps = apps,
            onOpenApp = { launchApp(context, it.packageName) },
            onOpenDrawer = { drawerOpen = true },
            onSearch = { searchOpen = true },
            onSettings = { settingsOpen = true },
            editMode = editMode,
            onEditModeChange = { editMode = it },
            positions = homePositions,
            onPositionChange = { pkg, x, y ->
                homePositions = homePositions + (pkg to (x to y))
                savePositions(prefs, homePositions)
            },
            onResetLayout = { homePositions = emptyMap(); prefs.edit().remove("positions").apply() },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn(tween(120)) + slideInVertically(initialOffsetY = { it / 3 }),
            exit = fadeOut(tween(100)) + slideOutVertically(targetOffsetY = { it / 3 })
        ) {
            AppDrawer(
                apps = apps,
                query = query,
                onQueryChange = { query = it },
                onClose = { drawerOpen = false },
                onOpenApp = { launchApp(context, it.packageName) },
                glassAlpha = glassStrength,
                blurAmount = glassBlur
            )
        }

        if (searchOpen) {
            SearchOverlay(
                apps = apps,
                query = query,
                onQueryChange = { query = it },
                onClose = { searchOpen = false; query = "" },
                onOpenApp = { launchApp(context, it.packageName) }
            )
        }

        if (settingsOpen) {
            LauncherSettings(
                glassStrength = glassStrength,
                onGlassStrengthChange = { glassStrength = it },
                glassBlur = glassBlur,
                onGlassBlurChange = { glassBlur = it },
                darkGlass = darkGlass,
                onDarkGlassChange = { darkGlass = it },
                onClose = { settingsOpen = false }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    apps: List<LauncherApp>,
    onOpenApp: (LauncherApp) -> Unit,
    onOpenDrawer: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    editMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    positions: Map<String, Pair<Float, Float>>,
    onPositionChange: (String, Float, Float) -> Unit,
    onResetLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val time = remember { mutableStateOf(currentTime()) }
    LaunchedEffect(Unit) { while (true) { time.value = currentTime(); kotlinx.coroutines.delay(1000) } }
    val dockApps = apps.take(4)
    val homeApps = apps.drop(4).take(12)
    BoxWithConstraints(modifier.padding(horizontal = 18.dp).padding(top = 42.dp, bottom = 16.dp)) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Text(if (editMode) "Arrange icons · drag freely" else "", color = Color.White.copy(alpha=.78f), fontSize=12.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onEditModeChange(!editMode) }) {
                    Icon(Icons.Default.Settings, if (editMode) "Done arranging" else "Arrange home", tint=Color.White)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(time.value, color=TextWhite, fontSize=68.sp, fontWeight=FontWeight.Light, letterSpacing=(-3).sp)
            Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), color=MutedWhite, fontSize=16.sp)
            Spacer(Modifier.height(22.dp))
            GlassPanel(Modifier.fillMaxWidth().height(52.dp), .17f, 8f, RoundedCornerShape(28.dp)) {
                Row(Modifier.fillMaxSize().clickable { onSearch() }.padding(horizontal=16.dp), verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, tint=TextWhite.copy(alpha=.85f)); Spacer(Modifier.width(10.dp))
                    Text("Search apps", color=MutedWhite, modifier=Modifier.weight(1f)); Icon(Icons.Default.Widgets, null, tint=MutedWhite)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // Samsung-style free placement: no fixed grid and icons can be moved independently.
                homeApps.forEachIndexed { index, app ->
                    val defaultX = ((index % 3) * .31f + .03f).coerceIn(0f, .78f)
                    val defaultY = ((index / 3) * .19f + .04f).coerceIn(0f, .78f)
                    val pos = positions[app.packageName] ?: (defaultX to defaultY)
                    var dragOffset by remember(app.packageName) { mutableStateOf(Offset.Zero) }
                    val px = (pos.first * widthPx + dragOffset.x).roundToInt()
                    val py = (pos.second * heightPx + dragOffset.y).roundToInt()
                    Box(Modifier.offset { IntOffset(px, py) }.width(76.dp)
                        .pointerInput(editMode, app.packageName) {
                            if (editMode) detectDragGestures(onDragEnd={
                                val nx=(pos.first + dragOffset.x/widthPx).coerceIn(0f,.82f)
                                val ny=(pos.second + dragOffset.y/heightPx).coerceIn(0f,.86f)
                                onPositionChange(app.packageName,nx,ny); dragOffset=Offset.Zero
                            }, onDragCancel={dragOffset=Offset.Zero}) { change, amount -> change.consume(); dragOffset += amount }
                        }
                        .pointerInput(editMode) { detectTapGestures(onTap={ if (!editMode) onOpenApp(app) }) }) {
                        AppIcon(app, onClick={ if (!editMode) onOpenApp(app) })
                        if (editMode) Box(Modifier.align(Alignment.TopEnd).size(13.dp).clip(CircleShape).background(Color.White.copy(alpha=.8f)))
                    }
                }
            }
            GlassPanel(Modifier.fillMaxWidth().height(90.dp), .21f, 10f, RoundedCornerShape(32.dp)) {
                Row(Modifier.fillMaxSize().padding(horizontal=6.dp), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceEvenly) {
                    dockApps.forEach { app -> AppIcon(app, compact=true, onClick={onOpenApp(app)}) }
                    GlassIconButton(Icons.Default.Apps,"App drawer",onOpenDrawer)
                }
            }
            Spacer(Modifier.height(8.dp)); Box(Modifier.width(104.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha=.5f)))
            if (editMode) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick=onResetLayout) { Text("Reset positions", color=Color.White) }
                    TextButton(onClick=onSettings) { Text("Customize", color=Color.White) }
                }
            }
        }
    }
}

private fun loadPositions(prefs: android.content.SharedPreferences): Map<String, Pair<Float, Float>> {
    val raw = prefs.getString("positions", "") ?: ""
    if (raw.isBlank()) return emptyMap()
    return raw.split(";").mapNotNull { item ->
        val p=item.split("|"); if (p.size != 3) null else runCatching { p[0] to (p[1].toFloat() to p[2].toFloat()) }.getOrNull()
    }.toMap()
}
private fun savePositions(prefs: android.content.SharedPreferences, positions: Map<String, Pair<Float, Float>>) {
    val raw=positions.entries.joinToString(";") { "${it.key}|${it.value.first}|${it.value.second}" }
    prefs.edit().putString("positions",raw).apply()
}

@Composable
private fun AppDrawer(
    apps: List<LauncherApp>,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onOpenApp: (LauncherApp) -> Unit,
    glassAlpha: Float,
    blurAmount: Float
) {
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query, ignoreCase = true) }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
        Column(
            Modifier.fillMaxSize()
                .padding(top = 28.dp, start = 16.dp, end = 16.dp, bottom = 12.dp)
        ) {
            GlassPanel(
                modifier = Modifier.fillMaxWidth().height(58.dp),
                alpha = glassAlpha,
                blurAmount = blurAmount,
                shape = RoundedCornerShape(30.dp)
            ) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = TextWhite)
                    Spacer(Modifier.width(10.dp))
                    GlassSearchField(query, onQueryChange, "Search all apps", Modifier.weight(1f))
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, "Close app drawer", tint = TextWhite)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                if (query.isBlank()) "All apps" else "${filtered.size} results",
                color = TextWhite.copy(alpha = 0.85f),
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp, bottom = 10.dp)
            )

            GlassPanel(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                alpha = glassAlpha * 0.85f,
                blurAmount = blurAmount,
                shape = RoundedCornerShape(30.dp)
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 76.dp),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        AppIcon(app, onClick = { onOpenApp(app) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchOverlay(
    apps: List<LauncherApp>,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onOpenApp: (LauncherApp) -> Unit
) {
    val results = remember(apps, query) {
        if (query.isBlank()) apps.take(12) else apps.filter { it.label.contains(query, true) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 58.dp)
        ) {
            GlassPanel(Modifier.fillMaxWidth().height(58.dp), 0.22f, 12f, RoundedCornerShape(30.dp)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, tint = TextWhite)
                    Spacer(Modifier.width(10.dp))
                    GlassSearchField(query, onQueryChange, "Search", Modifier.weight(1f))
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, null, tint = TextWhite) }
                }
            }
            Spacer(Modifier.height(10.dp))
            GlassPanel(Modifier.fillMaxWidth().heightIn(max = 420.dp), 0.20f, 12f, RoundedCornerShape(26.dp)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(results, key = { it.packageName }) { app ->
                        AppIcon(app, onClick = { onOpenApp(app) })
                    }
                }
            }
        }
    }
}

@Composable
private fun LauncherSettings(
    glassStrength: Float,
    onGlassStrengthChange: (Float) -> Unit,
    glassBlur: Float,
    onGlassBlurChange: (Float) -> Unit,
    darkGlass: Boolean,
    onDarkGlassChange: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)), contentAlignment = Alignment.Center) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            alpha = 0.24f,
            blurAmount = 14f,
            shape = RoundedCornerShape(32.dp)
        ) {
            Column(Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Liquid Glass", color = TextWhite, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, null, tint = TextWhite) }
                }
                Text("Glass opacity", color = MutedWhite)
                Slider(value = glassStrength, onValueChange = onGlassStrengthChange, valueRange = 0.05f..0.38f)
                Text("Blur intensity", color = MutedWhite)
                Slider(value = glassBlur, onValueChange = onGlassBlurChange, valueRange = 0f..24f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark glass tint", color = TextWhite, modifier = Modifier.weight(1f))
                    Switch(checked = darkGlass, onCheckedChange = onDarkGlassChange)
                }
                Text("Changes save automatically.", color = MutedWhite, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onClose(); runCatching { context.startActivity(Intent(Intent.ACTION_SET_WALLPAPER)) } }) { Text("Change wallpaper") }
                Text("Free-position icons can be rearranged from the home screen's edit mode.", color=MutedWhite, fontSize=12.sp)
            }
        }
    }
}

@Composable
private fun GlassSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, color = MutedWhite)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = TextWhite, fontSize = 16.sp),
            cursorBrush = Brush.verticalGradient(listOf(Color.White, Color.White)),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AppIcon(
    app: LauncherApp,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val bitmap = remember(app.packageName) {
        runCatching { app.icon.toBitmap(144, 144).asImageBitmap() }.getOrNull()
    }
    val iconSize = if (compact) 48.dp else 54.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = app.label,
                modifier = Modifier.size(iconSize).clip(RoundedCornerShape(if (compact) 16.dp else 18.dp))
            )
        } else {
            Box(Modifier.size(iconSize).background(GlassWhite, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Text(app.label.take(1), color = TextWhite, fontSize = 22.sp)
            }
        }
        if (!compact) {
            Spacer(Modifier.height(5.dp))
            Text(
                app.label,
                color = TextWhite,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Box(
        Modifier.size(58.dp).clip(CircleShape)
            .background(GlassWhite)
            .border(1.dp, GlassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = TextWhite, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun GlassPanel(
    modifier: Modifier = Modifier,
    alpha: Float = 0.18f,
    blurAmount: Float = 10f,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier.clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = alpha + 0.06f),
                        Color.White.copy(alpha = alpha * 0.72f),
                        Color.Black.copy(alpha = alpha * 0.20f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
    ) {
        // Blur modifier blurs this material's subtle internal highlight.
        // The window displays the live system wallpaper underneath.
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().height(1.dp)
                    .background(Color.White.copy(alpha = 0.30f))
            )
            content()
        }
    }
}

private fun loadLaunchableApps(pm: android.content.pm.PackageManager, ownPackage: String): List<LauncherApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .mapNotNull { resolve ->
            val info = resolve.activityInfo ?: return@mapNotNull null
            if (info.packageName == ownPackage) return@mapNotNull null
            runCatching {
                LauncherApp(
                    label = resolve.loadLabel(pm).toString(),
                    packageName = info.packageName,
                    icon = resolve.loadIcon(pm)
                )
            }.getOrNull()
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

private fun launchApp(context: android.content.Context, app: LauncherApp) {
    val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
    if (intent != null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

private fun currentTime(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
