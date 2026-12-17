package com.kryptx.hud

import android.Manifest
import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.Choreographer
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

data class RecentAppInfo(
    val appName: String,
    val packageName: String,
    val statusLabel: String,
    val isHeavy: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KryptxApp()
        }
    }
}

@Composable
fun KryptxApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("kryptx_prefs", Context.MODE_PRIVATE) }

    var showSplash by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showPerformanceScreen by remember { mutableStateOf(false) }

    var liteMode by remember { mutableStateOf(prefs.getBoolean("lite_mode", false)) }
    var soundFx by remember { mutableStateOf(prefs.getBoolean("sound_fx", true)) }
    var sidebarEdge by remember { mutableStateOf(prefs.getString("sidebar_edge", "LEFT") ?: "LEFT") }
    var hudOpacity by remember { mutableFloatStateOf(prefs.getFloat("hud_opacity", 0.92f)) }
    var hudSize by remember { mutableStateOf(prefs.getString("hud_size", "M") ?: "M") }
    var lockPosition by remember { mutableStateOf(prefs.getBoolean("lock_pos", false)) }

    var perfProfile by remember { mutableStateOf(prefs.getString("perf_profile", "PRO") ?: "PRO") }
    var autoCheck by remember { mutableStateOf(prefs.getBoolean("auto_check", true)) }
    var tempAlert by remember { mutableStateOf(prefs.getBoolean("temp_alert", true)) }
    var autoDnd by remember { mutableStateOf(prefs.getBoolean("auto_dnd", true)) }

    if (showSplash) {
        SplashScreen(
            liteMode = liteMode,
            onFinished = { showSplash = false }
        )
    } else {
        MainShell(
            selectedTab = selectedTab,
            onSelectTab = {
                showPerformanceScreen = false
                selectedTab = it
            },
            showPerformanceScreen = showPerformanceScreen,
            onOpenPerformance = { showPerformanceScreen = true },
            onClosePerformance = { showPerformanceScreen = false },
            liteMode = liteMode,
            onLiteModeChange = {
                liteMode = it
                prefs.edit().putBoolean("lite_mode", it).apply()
            },
            soundFx = soundFx,
            onSoundFxChange = {
                soundFx = it
                prefs.edit().putBoolean("sound_fx", it).apply()
                refreshOverlayIfRunning(context)
            },
            sidebarEdge = sidebarEdge,
            onSidebarEdgeChange = {
                sidebarEdge = it
                prefs.edit().putString("sidebar_edge", it).apply()
                refreshOverlayIfRunning(context)
            },
            hudOpacity = hudOpacity,
            onHudOpacityChange = {
                hudOpacity = it
                prefs.edit().putFloat("hud_opacity", it).apply()
                refreshOverlayIfRunning(context)
            },
            hudSize = hudSize,
            onHudSizeChange = {
                hudSize = it
                prefs.edit().putString("hud_size", it).apply()
                refreshOverlayIfRunning(context)
            },
            lockPosition = lockPosition,
            onLockPositionChange = {
                lockPosition = it
                prefs.edit().putBoolean("lock_pos", it).apply()
                refreshOverlayIfRunning(context)
            },
            perfProfile = perfProfile,
            onPerfProfileChange = {
                perfProfile = it
                prefs.edit().putString("perf_profile", it).apply()
                if (it == "ECO") {
                    liteMode = true
                    prefs.edit().putBoolean("lite_mode", true).apply()
                }
            },
            autoCheck = autoCheck,
            onAutoCheckChange = {
                autoCheck = it
                prefs.edit().putBoolean("auto_check", it).apply()
            },
            tempAlert = tempAlert,
            onTempAlertChange = {
                tempAlert = it
                prefs.edit().putBoolean("temp_alert", it).apply()
            },
            autoDnd = autoDnd,
            onAutoDndChange = {
                autoDnd = it
                prefs.edit().putBoolean("auto_dnd", it).apply()
            }
        )
    }
}

@Composable
fun SplashScreen(liteMode: Boolean, onFinished: () -> Unit) {
    // Exact 1, 2, 3, 4 ... 100% counting animation
    var percent by remember { mutableIntStateOf(1) }

    val infinite = rememberInfiniteTransition(label = "splash_ring")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_angle"
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_angle"
    )

    LaunchedEffect(Unit) {
        for (count in 1..100) {
            percent = count
            delay(24L)
        }
        delay(280L)
        onFinished()
    }

    val progress = percent / 100f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
            .drawBehind {
                if (!liteMode) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(CyanGlow.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.42f, size.height * 0.42f),
                            radius = size.width * 0.72f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(AmberGlow.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.62f, size.height * 0.50f),
                            radius = size.width * 0.65f
                        )
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(230.dp)) {
                Canvas(modifier = Modifier.size(224.dp)) {
                    // Outer glowing cyber ring
                    drawArc(
                        color = CyanGlow.copy(alpha = 0.20f),
                        startAngle = outerAngle,
                        sweepAngle = 150f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.linearGradient(listOf(CyanBright, CyanGlow)),
                        startAngle = outerAngle,
                        sweepAngle = 150f,
                        useCenter = false,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = AmberGlow.copy(alpha = 0.20f),
                        startAngle = outerAngle + 185f,
                        sweepAngle = 125f,
                        useCenter = false,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.linearGradient(listOf(AmberGlow, AmberHot)),
                        startAngle = outerAngle + 185f,
                        sweepAngle = 125f,
                        useCenter = false,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Counter-rotating inner thin ring
                    val inset = 16.dp.toPx()
                    drawArc(
                        color = CyanGlow.copy(alpha = 0.55f),
                        startAngle = innerAngle,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = AmberGlow.copy(alpha = 0.55f),
                        startAngle = innerAngle + 180f,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                KryptxMetallicLogo(size = 132.dp, liteMode = liteMode)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "KRYPTX",
                color = TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 6.sp
            )

            Spacer(modifier = Modifier.height(34.dp))

            // Medium glowing progress bar with leading neon spark
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(14.dp)
                    .drawBehind {
                        if (!liteMode) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(CyanGlow.copy(alpha = 0.25f), AmberGlow.copy(alpha = 0.25f))
                                ),
                                topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                                size = Size(size.width * progress + 6.dp.toPx(), size.height + 6.dp.toPx()),
                                cornerRadius = CornerRadius(10.dp.toPx())
                            )
                        }
                    }
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF141B29))
                    .border(1.dp, CardBorder, RoundedCornerShape(7.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Brush.horizontalGradient(listOf(CyanGlow, CyanBright, AmberGlow)))
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "$percent%",
                color = if (percent >= 90) AmberGlow else CyanBright,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
        }
    }
}

@Composable
fun MainShell(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    showPerformanceScreen: Boolean,
    onOpenPerformance: () -> Unit,
    onClosePerformance: () -> Unit,
    liteMode: Boolean,
    onLiteModeChange: (Boolean) -> Unit,
    soundFx: Boolean,
    onSoundFxChange: (Boolean) -> Unit,
    sidebarEdge: String,
    onSidebarEdgeChange: (String) -> Unit,
    hudOpacity: Float,
    onHudOpacityChange: (Float) -> Unit,
    hudSize: String,
    onHudSizeChange: (String) -> Unit,
    lockPosition: Boolean,
    onLockPositionChange: (Boolean) -> Unit,
    perfProfile: String,
    onPerfProfileChange: (String) -> Unit,
    autoCheck: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
    tempAlert: Boolean,
    onTempAlertChange: (Boolean) -> Unit,
    autoDnd: Boolean,
    onAutoDndChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var batteryPct by remember { mutableIntStateOf(0) }
    var tempC by remember { mutableFloatStateOf(0f) }
    var ramPct by remember { mutableIntStateOf(0) }
    var fps by remember { mutableIntStateOf(60) }
    var lastTempAlertMs by remember { mutableLongStateOf(0L) }

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasDnd by remember { mutableStateOf(checkDndAccess(context)) }
    var isDndActive by remember { mutableStateOf(checkDndActive(context)) }
    var hasUsage by remember { mutableStateOf(checkUsageAccess(context)) }
    var hasBatteryUnrestricted by remember { mutableStateOf(checkBatteryUnrestricted(context)) }

    var recentApps by remember { mutableStateOf(queryRecentBackgroundApps(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        startOverlayService(context)
    }

    fun toggleSidebarService(forceStart: Boolean = false) {
        if (OverlayState.isRunning && !forceStart) {
            stopOverlayService(context)
            Toast.makeText(context, "KRYPTX Sidebar OFF", Toast.LENGTH_SHORT).show()
            return
        }
        if (!Settings.canDrawOverlays(context)) {
            Toast.makeText(context, "KRYPTX ko 'Display over other apps' allow karo", Toast.LENGTH_LONG).show()
            openOverlaySettings(context)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startOverlayService(context)
        }
    }

    DisposableEffect(context, tempAlert) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                intent ?: return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (level >= 0 && scale > 0) {
                    batteryPct = (level * 100) / scale
                }
                val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                tempC = tempTenths / 10f

                val now = System.currentTimeMillis()
                if (tempAlert && tempC >= 42f && now - lastTempAlertMs > 60_000L) {
                    lastTempAlertMs = now
                    Toast.makeText(context, "KRYPTX Temp Alert: ${"%.1f".format(tempC)}°C", Toast.LENGTH_LONG).show()
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (sticky != null) {
            receiver.onReceive(context, sticky)
        }
        onDispose {
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }
    }

    LaunchedEffect(Unit) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        while (true) {
            am.getMemoryInfo(memInfo)
            if (memInfo.totalMem > 0) {
                ramPct = (((memInfo.totalMem - memInfo.availMem) * 100L) / memInfo.totalMem).toInt()
            }
            delay(2000)
        }
    }

    DisposableEffect(Unit) {
        var lastNs = 0L
        var frames = 0
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (lastNs == 0L) {
                    lastNs = frameTimeNanos
                } else {
                    frames++
                    val elapsed = frameTimeNanos - lastNs
                    if (elapsed >= 1_000_000_000L) {
                        fps = ((frames * 1_000_000_000L) / elapsed).toInt().coerceIn(1, 240)
                        frames = 0
                        lastNs = frameTimeNanos
                    }
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        Choreographer.getInstance().postFrameCallback(callback)
        onDispose { Choreographer.getInstance().removeFrameCallback(callback) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
                hasDnd = checkDndAccess(context)
                isDndActive = checkDndActive(context)
                hasUsage = checkUsageAccess(context)
                hasBatteryUnrestricted = checkBatteryUnrestricted(context)
                recentApps = queryRecentBackgroundApps(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            if (!showPerformanceScreen) {
                NavigationBar(
                    containerColor = Color(0xFF0D111A),
                    tonalElevation = 0.dp
                ) {
                    val items = listOf(
                        Triple("HOME", Icons.Filled.Home, 0),
                        Triple("HUD", Icons.Filled.Tune, 1),
                        Triple("SETTINGS", Icons.Filled.Settings, 2)
                    )
                    items.forEach { (label, icon, index) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { onSelectTab(index) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CyanGlow,
                                selectedTextColor = CyanGlow,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted,
                                indicatorColor = Color(0xFF152538)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgDark)
                .drawBehind {
                    if (!liteMode) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(CyanGlow.copy(alpha = 0.08f), Color.Transparent),
                                center = Offset(size.width * 0.2f, 0f),
                                radius = size.width * 0.9f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(AmberGlow.copy(alpha = 0.06f), Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.3f),
                                radius = size.width * 0.8f
                            )
                        )
                    }
                }
                .padding(innerPadding)
        ) {
            if (showPerformanceScreen) {
                GamePerformanceScreen(
                    perfProfile = perfProfile,
                    onProfileChange = onPerfProfileChange,
                    hasUsage = hasUsage,
                    recentApps = recentApps,
                    autoCheck = autoCheck,
                    onAutoCheckChange = onAutoCheckChange,
                    tempAlert = tempAlert,
                    onTempAlertChange = onTempAlertChange,
                    autoDnd = autoDnd,
                    onAutoDndChange = onAutoDndChange,
                    liteMode = liteMode,
                    onBack = onClosePerformance,
                    onGrantUsage = { openUsageSettings(context) },
                    onCheckNow = {
                        recentApps = queryRecentBackgroundApps(context)
                        Toast.makeText(context, "Scan complete: ${recentApps.size} recent apps", Toast.LENGTH_SHORT).show()
                    },
                    onManageApp = { pkg -> openAppInfoSettings(context, pkg) },
                    onStartGaming = {
                        if (autoDnd && hasDnd && !checkDndActive(context)) {
                            isDndActive = toggleRealDnd(context)
                        }
                        if (autoCheck) {
                            cleanBackgroundMemory(context)
                        }
                        toggleSidebarService(forceStart = true)
                        if (OverlayState.isRunning) {
                            triggerCleanBannerOverlay(context)
                        }
                        onClosePerformance()
                    }
                )
            } else {
                when (selectedTab) {
                    0 -> HomeScreen(
                        fps = fps,
                        batteryPct = batteryPct,
                        tempC = tempC,
                        ramPct = ramPct,
                        isSidebarRunning = OverlayState.isRunning,
                        isDndActive = isDndActive,
                        liteMode = liteMode,
                        onOpenSettings = { onSelectTab(2) },
                        onOpenPerformance = onOpenPerformance,
                        onToggleSidebar = { toggleSidebarService() },
                        onToggleDnd = {
                            if (!hasDnd) openDndSettings(context)
                            else isDndActive = toggleRealDnd(context)
                        },
                        onCleanNow = {
                            if (OverlayState.isRunning) {
                                triggerCleanBannerOverlay(context)
                            } else {
                                val freedMb = cleanBackgroundMemory(context)
                                Toast.makeText(
                                    context,
                                    if (freedMb > 0) "CLEANED 100% • Freed ~${freedMb} MB" else "CLEANED 100% • Ready to Play",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )

                    1 -> HudControlScreen(
                        fps = fps,
                        batteryPct = batteryPct,
                        tempC = tempC,
                        hasOverlay = hasOverlay,
                        isSidebarRunning = OverlayState.isRunning,
                        isHudVisible = OverlayState.isHudVisible,
                        sidebarEdge = sidebarEdge,
                        hudOpacity = hudOpacity,
                        hudSize = hudSize,
                        lockPosition = lockPosition,
                        liteMode = liteMode,
                        onToggleSidebar = { toggleSidebarService() },
                        onToggleCompactHud = {
                            if (!OverlayState.isRunning) toggleSidebarService(forceStart = true)
                            else toggleCompactHudService(context)
                        },
                        onOpacityChange = onHudOpacityChange,
                        onSizeChange = onHudSizeChange,
                        onLockChange = onLockPositionChange,
                        onGrantOverlay = { openOverlaySettings(context) }
                    )

                    2 -> SettingsScreen(
                        sidebarEdge = sidebarEdge,
                        onSidebarEdgeChange = onSidebarEdgeChange,
                        liteMode = liteMode,
                        onLiteModeChange = onLiteModeChange,
                        soundFx = soundFx,
                        onSoundFxChange = onSoundFxChange,
                        hasOverlay = hasOverlay,
                        hasDnd = hasDnd,
                        hasUsage = hasUsage,
                        hasBatteryUnrestricted = hasBatteryUnrestricted,
                        onGrantOverlay = { openOverlaySettings(context) },
                        onGrantDnd = { openDndSettings(context) },
                        onGrantUsage = { openUsageSettings(context) },
                        onGrantBattery = { openBatteryOptimizationSettings(context) }
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    fps: Int,
    batteryPct: Int,
    tempC: Float,
    ramPct: Int,
    isSidebarRunning: Boolean,
    isDndActive: Boolean,
    liteMode: Boolean,
    onOpenSettings: () -> Unit,
    onOpenPerformance: () -> Unit,
    onToggleSidebar: () -> Unit,
    onToggleDnd: () -> Unit,
    onCleanNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KryptxMetallicLogo(size = 44.dp, liteMode = liteMode)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "KRYPTX",
                    color = TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.5.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF151C29))
                    .border(1.dp, CyanGlow.copy(alpha = 0.55f), CircleShape)
                    .clickable { onOpenSettings() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = CyanGlow, modifier = Modifier.size(22.dp))
            }
        }

        // Glowing Telemetry Double-Ring Gauges Card
        BeveledCard(
            modifier = Modifier.fillMaxWidth(),
            borderBrush = Brush.horizontalGradient(listOf(CyanGlow.copy(alpha = 0.65f), CardBorder, AmberGlow.copy(alpha = 0.65f))),
            glowColor = CyanGlow,
            liteMode = liteMode
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    NeonDoubleGauge(
                        valueText = "$fps",
                        label = "FPS",
                        progress = (fps / 120f).coerceIn(0.12f, 1f),
                        startColor = CyanBright,
                        endColor = CyanGlow,
                        labelColor = CyanGlow,
                        liteMode = liteMode
                    )
                    NeonDoubleGauge(
                        valueText = "$batteryPct%",
                        label = "BATTERY",
                        progress = (batteryPct / 100f).coerceIn(0.08f, 1f),
                        startColor = CyanGlow,
                        endColor = AmberGlow,
                        labelColor = TextPrimary,
                        liteMode = liteMode
                    )
                    NeonDoubleGauge(
                        valueText = "${"%.0f".format(tempC)}°C",
                        label = "TEMP",
                        progress = ((tempC - 20f) / 35f).coerceIn(0.15f, 1f),
                        startColor = AmberGlow,
                        endColor = AmberHot,
                        labelColor = AmberGlow,
                        liteMode = liteMode
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live RAM progress bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("LIVE RAM LOAD", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("$ramPct%", color = CyanBright, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(BgDeep)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((ramPct / 100f).coerceIn(0.05f, 1f))
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.horizontalGradient(listOf(CyanGlow, AmberGlow)))
                    )
                }
            }
        }

        // Primary Glowing Launch Pill
        GlowPillButton(
            text = if (isSidebarRunning) "SIDEBAR ACTIVE • STOP" else "LAUNCH GAMING SIDEBAR",
            active = isSidebarRunning,
            liteMode = liteMode,
            onClick = onToggleSidebar
        )

        // 2x2 Glowing Notched Tiles
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NotchedToggleTile(
                title = "SIDEBAR",
                subtitle = if (isSidebarRunning) "RUNNING LIVE" else "EDGE HANDLE",
                icon = Icons.Filled.Layers,
                checked = isSidebarRunning,
                liteMode = liteMode,
                onCheckedChange = { onToggleSidebar() },
                modifier = Modifier.weight(1f)
            )
            NotchedToggleTile(
                title = "DND MODE",
                subtitle = if (isDndActive) "ALERTS MUTED" else "TAP TO MUTE",
                icon = Icons.Filled.NotificationsOff,
                checked = isDndActive,
                liteMode = liteMode,
                onCheckedChange = { onToggleDnd() },
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NotchedActionTile(
                title = "CLEAN BG",
                subtitle = "100% BURST",
                icon = Icons.Filled.CleaningServices,
                accent = AmberGlow,
                liteMode = liteMode,
                onClick = onCleanNow,
                modifier = Modifier.weight(1f)
            )
            NotchedActionTile(
                title = "PERFORMANCE",
                subtitle = "BG CHECK",
                icon = Icons.Filled.Speed,
                accent = CyanGlow,
                liteMode = liteMode,
                onClick = onOpenPerformance,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun GamePerformanceScreen(
    perfProfile: String,
    onProfileChange: (String) -> Unit,
    hasUsage: Boolean,
    recentApps: List<RecentAppInfo>,
    autoCheck: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
    tempAlert: Boolean,
    onTempAlertChange: (Boolean) -> Unit,
    autoDnd: Boolean,
    onAutoDndChange: (Boolean) -> Unit,
    liteMode: Boolean,
    onBack: () -> Unit,
    onGrantUsage: () -> Unit,
    onCheckNow: () -> Unit,
    onManageApp: (String) -> Unit,
    onStartGaming: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header matching exact Game Performance image
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = CyanGlow,
                modifier = Modifier
                    .size(28.dp)
                    .clickable { onBack() }
            )
            Spacer(modifier = Modifier.width(10.dp))
            KryptxMetallicLogo(size = 38.dp, liteMode = liteMode)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "GAME PERFORMANCE",
                color = TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
        }

        // PROFILE Card (ECO / BALANCED / PRO)
        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("PROFILE", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgDeep)
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(3.dp)
                ) {
                    listOf("ECO", "BALANCED", "PRO").forEach { item ->
                        val active = perfProfile == item
                        val accent = if (item == "PRO") AmberGlow else CyanGlow
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                                .border(
                                    width = if (active) 1.5.dp else 0.dp,
                                    color = if (active) accent else Color.Transparent,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable { onProfileChange(item) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item,
                                color = if (active) TextPrimary else TextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        // BACKGROUND CHECK Card
        Text("BACKGROUND CHECK", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
        BeveledCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = CyanGlow,
            liteMode = liteMode
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeonDoubleGauge(
                            valueText = "${recentApps.size}",
                            label = "APPS",
                            progress = (recentApps.size / 6f).coerceIn(0.15f, 1f),
                            startColor = CyanBright,
                            endColor = CyanGlow,
                            labelColor = TextMuted,
                            size = 76.dp,
                            liteMode = liteMode
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("BACKGROUND", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            Text("APPS", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    GlowStatusBadge(
                        text = if (hasUsage) "CHECK NOW" else "ALLOW ACCESS",
                        accent = if (hasUsage) CyanGlow else AmberGlow,
                        onClick = { if (hasUsage) onCheckNow() else onGrantUsage() }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = CardBorder)
                Spacer(modifier = Modifier.height(10.dp))

                if (!hasUsage) {
                    Text(
                        text = "Real background apps scan ke liye Usage Access allow karo.",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                } else if (recentApps.isEmpty()) {
                    Text(
                        text = "No heavy recent background apps detected.",
                        color = CyanGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    recentApps.forEachIndexed { idx, app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Memory, contentDescription = null, tint = TextMuted, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(app.appName.uppercase(), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(app.statusLabel, color = if (app.isHeavy) AmberGlow else TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            GlowStatusBadge(
                                text = if (app.isHeavy) "MANAGE" else "OK",
                                accent = if (app.isHeavy) AmberGlow else CyanGlow,
                                onClick = { onManageApp(app.packageName) }
                            )
                        }
                        if (idx < recentApps.lastIndex) {
                            HorizontalDivider(color = CardBorder.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // GAME PROTECTION Card
        Text("GAME PROTECTION", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingSwitchRow("AUTO CHECK", autoCheck, CyanGlow, onAutoCheckChange)
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                SettingSwitchRow("TEMP ALERT 42°C", tempAlert, AmberGlow, onTempAlertChange)
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                SettingSwitchRow("AUTO DND", autoDnd, CyanGlow, onAutoDndChange)
            }
        }

        GlowPillButton(
            text = "START GAMING",
            liteMode = liteMode,
            onClick = onStartGaming
        )
    }
}

@Composable
fun HudControlScreen(
    fps: Int,
    batteryPct: Int,
    tempC: Float,
    hasOverlay: Boolean,
    isSidebarRunning: Boolean,
    isHudVisible: Boolean,
    sidebarEdge: String,
    hudOpacity: Float,
    hudSize: String,
    lockPosition: Boolean,
    liteMode: Boolean,
    onToggleSidebar: () -> Unit,
    onToggleCompactHud: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onSizeChange: (String) -> Unit,
    onLockChange: (Boolean) -> Unit,
    onGrantOverlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KryptxMetallicLogo(size = 40.dp, liteMode = liteMode)
            Spacer(modifier = Modifier.width(12.dp))
            Text("HUD CONTROL", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
        }

        BeveledCard(
            modifier = Modifier.fillMaxWidth(),
            borderBrush = Brush.horizontalGradient(listOf(CyanGlow.copy(alpha = 0.7f), AmberGlow.copy(alpha = 0.7f))),
            glowColor = CyanGlow,
            liteMode = liteMode
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("LIVE FLOATING PREVIEW • $sidebarEdge EDGE", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(BgDeep)
                        .border(1.6.dp, Brush.horizontalGradient(listOf(CyanGlow, AmberGlow)), RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "$fps FPS  |  ${"%.1f".format(tempC)}°C  |  $batteryPct%",
                        color = CyanBright,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingSwitchRow("FLOATING SIDEBAR", isSidebarRunning, CyanGlow) { onToggleSidebar() }
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                SettingSwitchRow("COMPACT FPS BAR", isHudVisible, CyanGlow) { onToggleCompactHud() }
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                SettingSwitchRow("LOCK POSITION", lockPosition, AmberGlow, onLockChange)
            }
        }

        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("OPACITY", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    Text("${(hudOpacity * 100).toInt()}%", color = CyanGlow, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
                Slider(
                    value = hudOpacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.4f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = CyanBright,
                        activeTrackColor = CyanGlow,
                        inactiveTrackColor = CardBorder
                    )
                )
            }
        }

        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("HUD SIZE", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("S", "M", "L").forEach { sz ->
                        val active = hudSize == sz
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) AmberGlow.copy(alpha = 0.22f) else BgDeep)
                                .border(1.5.dp, if (active) AmberGlow else CardBorder, RoundedCornerShape(10.dp))
                                .clickable { onSizeChange(sz) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(sz, color = if (active) AmberGlow else TextMuted, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        if (!hasOverlay) {
            BeveledCard(
                modifier = Modifier.fillMaxWidth(),
                borderBrush = Brush.horizontalGradient(listOf(AmberGlow, AmberHot)),
                liteMode = liteMode
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("OVERLAY ACCESS REQUIRED", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    GlowStatusBadge("GRANT", AmberGlow, onGrantOverlay)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    sidebarEdge: String,
    onSidebarEdgeChange: (String) -> Unit,
    liteMode: Boolean,
    onLiteModeChange: (Boolean) -> Unit,
    soundFx: Boolean,
    onSoundFxChange: (Boolean) -> Unit,
    hasOverlay: Boolean,
    hasDnd: Boolean,
    hasUsage: Boolean,
    hasBatteryUnrestricted: Boolean,
    onGrantOverlay: () -> Unit,
    onGrantDnd: () -> Unit,
    onGrantUsage: () -> Unit,
    onGrantBattery: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Exact Settings Header matching design image
        Row(verticalAlignment = Alignment.CenterVertically) {
            KryptxMetallicLogo(size = 42.dp, liteMode = liteMode)
            Spacer(modifier = Modifier.width(12.dp))
            Text("SETTINGS", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
        }

        Text("DISPLAY & EDGE", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SIDEBAR EDGE", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(BgDeep)
                            .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                            .padding(3.dp)
                    ) {
                        listOf("LEFT", "RIGHT").forEach { side ->
                            val active = sidebarEdge == side
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (active) CyanGlow.copy(alpha = 0.22f) else Color.Transparent)
                                    .border(
                                        width = if (active) 1.3.dp else 0.dp,
                                        color = if (active) CyanGlow else Color.Transparent,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onSidebarEdgeChange(side) }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(side, color = if (active) CyanBright else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                SettingSwitchRow("LITE MODE", liteMode, CyanGlow, onLiteModeChange)
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                SettingSwitchRow("SOUND FX", soundFx, CyanGlow, onSoundFxChange)
            }
        }

        Text("PERMISSIONS", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PermissionRow("OVERLAY ACCESS", hasOverlay, onGrantOverlay)
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                PermissionRow("DND ACCESS", hasDnd, onGrantDnd)
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                PermissionRow("USAGE ACCESS", hasUsage, onGrantUsage)
                HorizontalDivider(color = CardBorder.copy(alpha = 0.5f))
                PermissionRow("BATTERY UNRESTRICTED", hasBatteryUnrestricted, onGrantBattery)
            }
        }

        BeveledCard(modifier = Modifier.fillMaxWidth(), liteMode = liteMode) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("APP VERSION", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("3.0", color = CyanGlow, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BgDeep,
                checkedTrackColor = accent,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = Color(0xFF232E42)
            )
        )
    }
}

@Composable
fun PermissionRow(title: String, granted: Boolean, onGrant: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        GlowStatusBadge(
            text = if (granted) "ON" else "GRANT",
            accent = if (granted) CyanGlow else AmberGlow,
            onClick = onGrant
        )
    }
}

private fun startOverlayService(context: Context) {
    val intent = Intent(context, KryptxOverlayService::class.java).apply {
        action = KryptxOverlayService.ACTION_START
    }
    ContextCompat.startForegroundService(context, intent)
    Toast.makeText(context, "KRYPTX Sidebar ON — kinare par cyan handle dekho!", Toast.LENGTH_SHORT).show()
}

private fun stopOverlayService(context: Context) {
    val intent = Intent(context, KryptxOverlayService::class.java).apply {
        action = KryptxOverlayService.ACTION_STOP
    }
    context.startService(intent)
}

private fun refreshOverlayIfRunning(context: Context) {
    if (!OverlayState.isRunning) return
    val intent = Intent(context, KryptxOverlayService::class.java).apply {
        action = KryptxOverlayService.ACTION_REFRESH
    }
    context.startService(intent)
}

private fun toggleCompactHudService(context: Context) {
    val intent = Intent(context, KryptxOverlayService::class.java).apply {
        action = KryptxOverlayService.ACTION_TOGGLE_HUD
    }
    context.startService(intent)
}

private fun triggerCleanBannerOverlay(context: Context) {
    val intent = Intent(context, KryptxOverlayService::class.java).apply {
        action = KryptxOverlayService.ACTION_RUN_CLEAN
    }
    context.startService(intent)
}

private fun checkDndAccess(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    return nm.isNotificationPolicyAccessGranted
}

private fun checkDndActive(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (!nm.isNotificationPolicyAccessGranted) return false
    return nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
}

private fun toggleRealDnd(context: Context): Boolean {
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (!nm.isNotificationPolicyAccessGranted) return false
    val enable = nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
    nm.setInterruptionFilter(
        if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
        else NotificationManager.INTERRUPTION_FILTER_ALL
    )
    return enable
}

private fun checkUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun checkBatteryUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

private fun queryRecentBackgroundApps(context: Context): List<RecentAppInfo> {
    if (!checkUsageAccess(context)) return emptyList()
    return try {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 30 * 60 * 1000L, now)
        val pm = context.packageManager
        stats.orEmpty()
            .filter { it.packageName != context.packageName && it.lastTimeUsed > now - 30 * 60 * 1000L }
            .sortedByDescending { it.lastTimeUsed }
            .distinctBy { it.packageName }
            .mapNotNull { stat ->
                try {
                    val info = pm.getApplicationInfo(stat.packageName, 0)
                    val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    if (isSystem) return@mapNotNull null
                    val label = pm.getApplicationLabel(info).toString()
                    val minsAgo = ((now - stat.lastTimeUsed) / 60_000L).coerceAtLeast(0)
                    val isHeavy = minsAgo <= 5
                    RecentAppInfo(
                        appName = label,
                        packageName = stat.packageName,
                        statusLabel = if (isHeavy) "ACTIVE • ${minsAgo}m AGO" else "IDLE • ${minsAgo}m AGO",
                        isHeavy = isHeavy
                    )
                } catch (_: Exception) {
                    null
                }
            }
            .take(5)
    } catch (_: Exception) {
        emptyList()
    }
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
    context.startActivity(intent)
}

private fun openDndSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
}

private fun openUsageSettings(context: Context) {
    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
}

private fun openAppInfoSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
    context.startActivity(intent)
}

private fun openBatteryOptimizationSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

private fun cleanBackgroundMemory(context: Context): Int {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val before = ActivityManager.MemoryInfo()
    am.getMemoryInfo(before)
    val packages = context.packageManager.getInstalledApplications(0)
    for (app in packages) {
        if (app.packageName != context.packageName) {
            try {
                am.killBackgroundProcesses(app.packageName)
            } catch (_: Exception) {}
        }
    }
    val after = ActivityManager.MemoryInfo()
    am.getMemoryInfo(after)
    return ((after.availMem - before.availMem) / (1024L * 1024L)).toInt().coerceAtLeast(0)
}
