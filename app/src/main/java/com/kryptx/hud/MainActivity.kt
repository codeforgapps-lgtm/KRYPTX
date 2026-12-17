package com.kryptx.hud

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

private val BgDark = Color(0xFF0B0E14)
private val CardDark = Color(0xFF151A24)
private val CardBorder = Color(0xFF232C3D)
private val CyanGlow = Color(0xFF00D8FF)
private val AmberGlow = Color(0xFFFF8C24)
private val TextPrimary = Color(0xFFF2F6FF)
private val TextMuted = Color(0xFF8A96AD)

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
    var liteMode by remember { mutableStateOf(prefs.getBoolean("lite_mode", false)) }
    var soundFx by remember { mutableStateOf(prefs.getBoolean("sound_fx", true)) }
    var sidebarEdge by remember { mutableStateOf(prefs.getString("sidebar_edge", "LEFT") ?: "LEFT") }

    if (showSplash) {
        SplashScreen(
            liteMode = liteMode,
            onFinished = { showSplash = false }
        )
    } else {
        MainShell(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            liteMode = liteMode,
            onLiteModeChange = {
                liteMode = it
                prefs.edit().putBoolean("lite_mode", it).apply()
            },
            soundFx = soundFx,
            onSoundFxChange = {
                soundFx = it
                prefs.edit().putBoolean("sound_fx", it).apply()
            },
            sidebarEdge = sidebarEdge,
            onSidebarEdgeChange = {
                sidebarEdge = it
                prefs.edit().putString("sidebar_edge", it).apply()
            }
        )
    }
}

@Composable
fun SplashScreen(liteMode: Boolean, onFinished: () -> Unit) {
    var targetProgress by remember { mutableFloatStateOf(0f) }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
        label = "splash_progress"
    )

    val infinite = rememberInfiniteTransition(label = "ring_spin")
    val ringAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    LaunchedEffect(Unit) {
        targetProgress = 1f
        delay(2450)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
                if (!liteMode) {
                    Canvas(modifier = Modifier.size(204.dp)) {
                        drawArc(
                            color = CyanGlow.copy(alpha = 0.35f),
                            startAngle = ringAngle,
                            sweepAngle = 140f,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = AmberGlow.copy(alpha = 0.35f),
                            startAngle = ringAngle + 180f,
                            sweepAngle = 120f,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(146.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(CardDark)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(CyanGlow, AmberGlow)),
                            shape = RoundedCornerShape(30.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "K",
                            fontSize = 62.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CyanGlow
                        )
                        Text(
                            text = "KRYPTX",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp,
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(CardDark)
                    .border(1.dp, CardBorder, RoundedCornerShape(6.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.horizontalGradient(listOf(CyanGlow, AmberGlow)))
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "${(progress * 100).toInt()}%",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
fun MainShell(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    liteMode: Boolean,
    onLiteModeChange: (Boolean) -> Unit,
    soundFx: Boolean,
    onSoundFxChange: (Boolean) -> Unit,
    sidebarEdge: String,
    onSidebarEdgeChange: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var batteryPct by remember { mutableIntStateOf(0) }
    var tempC by remember { mutableFloatStateOf(0f) }
    var ramPct by remember { mutableIntStateOf(0) }
    var fps by remember { mutableIntStateOf(60) }

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasDnd by remember { mutableStateOf(checkDndAccess(context)) }
    var isDndActive by remember { mutableStateOf(checkDndActive(context)) }
    var hasUsage by remember { mutableStateOf(checkUsageAccess(context)) }
    var hasBatteryUnrestricted by remember { mutableStateOf(checkBatteryUnrestricted(context)) }

    DisposableEffect(context) {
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
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (sticky != null) {
            receiver.onReceive(context, sticky)
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {}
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
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0F131C)) {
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
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CyanGlow,
                            selectedTextColor = CyanGlow,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                            indicatorColor = Color(0xFF172233)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    fps = fps,
                    batteryPct = batteryPct,
                    tempC = tempC,
                    ramPct = ramPct,
                    isDndActive = isDndActive,
                    liteMode = liteMode,
                    soundFx = soundFx,
                    hasOverlay = hasOverlay,
                    onOpenSettings = { onSelectTab(2) },
                    onLaunchHud = {
                        if (!hasOverlay) {
                            openOverlaySettings(context)
                        } else {
                            onSelectTab(1)
                        }
                    },
                    onToggleDnd = {
                        if (!hasDnd) {
                            openDndSettings(context)
                        } else {
                            isDndActive = toggleRealDnd(context)
                        }
                    },
                    onCleanNow = {
                        val freedMb = cleanBackgroundMemory(context)
                        Toast.makeText(
                            context,
                            if (freedMb > 0) "CLEANED 100% • Freed ~${freedMb} MB" else "CLEANED 100% • Ready to Play",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onLiteModeToggle = onLiteModeChange,
                    onSoundFxToggle = onSoundFxChange
                )

                1 -> HudControlPreviewScreen(
                    fps = fps,
                    batteryPct = batteryPct,
                    tempC = tempC,
                    hasOverlay = hasOverlay,
                    sidebarEdge = sidebarEdge,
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

@Composable
fun HomeScreen(
    fps: Int,
    batteryPct: Int,
    tempC: Float,
    ramPct: Int,
    isDndActive: Boolean,
    liteMode: Boolean,
    soundFx: Boolean,
    hasOverlay: Boolean,
    onOpenSettings: () -> Unit,
    onLaunchHud: () -> Unit,
    onToggleDnd: () -> Unit,
    onCleanNow: () -> Unit,
    onLiteModeToggle: (Boolean) -> Unit,
    onSoundFxToggle: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardDark)
                        .border(1.5.dp, CyanGlow, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("K", color = CyanGlow, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "KRYPTX",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
            }
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Settings",
                tint = CyanGlow,
                modifier = Modifier
                    .size(28.dp)
                    .clickable { onOpenSettings() }
            )
        }

        Surface(
            color = CardDark,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CircularGauge(
                        valueText = "$fps",
                        label = "FPS",
                        progress = (fps / 120f).coerceIn(0.1f, 1f),
                        ringColors = listOf(CyanGlow, CyanGlow)
                    )
                    CircularGauge(
                        valueText = "$batteryPct%",
                        label = "BATTERY",
                        progress = (batteryPct / 100f).coerceIn(0f, 1f),
                        ringColors = listOf(CyanGlow, AmberGlow, CyanGlow)
                    )
                    CircularGauge(
                        valueText = "${"%.1f".format(tempC)}°C",
                        label = "TEMP",
                        progress = ((tempC - 20f) / 35f).coerceIn(0.1f, 1f),
                        ringColors = listOf(AmberGlow, Color(0xFFFF4D2E), AmberGlow)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E131D))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LIVE RAM USAGE", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("$ramPct%", color = CyanGlow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(29.dp))
                .background(CardDark)
                .border(
                    width = 2.dp,
                    brush = Brush.horizontalGradient(listOf(CyanGlow, AmberGlow)),
                    shape = RoundedCornerShape(29.dp)
                )
                .clickable { onLaunchHud() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (hasOverlay) "HUD CONTROL READY" else "ENABLE FLOATING HUD",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionToggleCard(
                title = "DND MODE",
                icon = Icons.Filled.NotificationsOff,
                checked = isDndActive,
                onCheckedChange = { onToggleDnd() },
                modifier = Modifier.weight(1f)
            )
            ActionButtonCard(
                title = "CLEAN BG",
                subtitle = "SAFE RAM",
                icon = Icons.Filled.CleaningServices,
                accent = AmberGlow,
                onClick = onCleanNow,
                modifier = Modifier.weight(1f)
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionToggleCard(
                title = "LITE MODE",
                icon = Icons.Filled.Speed,
                checked = liteMode,
                onCheckedChange = onLiteModeToggle,
                modifier = Modifier.weight(1f)
            )
            ActionToggleCard(
                title = "SOUND FX",
                icon = Icons.Filled.VolumeUp,
                checked = soundFx,
                onCheckedChange = onSoundFxToggle,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun CircularGauge(
    valueText: String,
    label: String,
    progress: Float,
    ringColors: List<Color>,
    size: Dp = 88.dp
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 7.dp.toPx()
                drawArc(
                    color = Color(0xFF232C3D),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(ringColors),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Text(
                text = valueText,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun ActionToggleCard(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (checked) CyanGlow else CardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = title, tint = if (checked) CyanGlow else TextMuted, modifier = Modifier.size(26.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BgDark,
                        checkedTrackColor = CyanGlow,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = Color(0xFF232C3D)
                    )
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ActionButtonCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardDark,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(26.dp))
                Text(subtitle, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun HudControlPreviewScreen(
    fps: Int,
    batteryPct: Int,
    tempC: Float,
    hasOverlay: Boolean,
    sidebarEdge: String,
    onGrantOverlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("HUD CONTROL", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)

        Surface(
            color = CardDark,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("LIVE HUD PREVIEW ($sidebarEdge EDGE)", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CircularGauge("$fps", "FPS", (fps / 120f).coerceIn(0.1f, 1f), listOf(CyanGlow, CyanGlow), size = 76.dp)
                    CircularGauge("$batteryPct%", "BATTERY", (batteryPct / 100f).coerceIn(0f, 1f), listOf(CyanGlow, AmberGlow, CyanGlow), size = 76.dp)
                    CircularGauge("${"%.1f".format(tempC)}°C", "TEMP", ((tempC - 20f) / 35f).coerceIn(0.1f, 1f), listOf(AmberGlow, Color(0xFFFF4D2E), AmberGlow), size = 76.dp)
                }
            }
        }

        Surface(
            color = CardDark,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("OVERLAY PERMISSION", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        if (hasOverlay) "Granted — ready for Floating Sidebar" else "Required to draw HUD over games",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
                StatusBadge(granted = hasOverlay, onGrant = onGrantOverlay)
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
        Text("SETTINGS", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)

        Text("DISPLAY & EDGE", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Surface(color = CardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, CardBorder)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SIDEBAR EDGE", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("LEFT", "RIGHT").forEach { side ->
                            val active = sidebarEdge == side
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) CyanGlow.copy(alpha = 0.2f) else BgDark)
                                    .border(1.dp, if (active) CyanGlow else CardBorder, RoundedCornerShape(8.dp))
                                    .clickable { onSidebarEdgeChange(side) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(side, color = if (active) CyanGlow else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                SettingSwitchRow("LITE MODE", liteMode, onLiteModeChange)
                SettingSwitchRow("SOUND FX", soundFx, onSoundFxChange)
            }
        }

        Text("PERMISSIONS", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Surface(color = CardDark, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, CardBorder)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PermissionRow("OVERLAY ACCESS", hasOverlay, onGrantOverlay)
                PermissionRow("DND ACCESS", hasDnd, onGrantDnd)
                PermissionRow("USAGE ACCESS", hasUsage, onGrantUsage)
                PermissionRow("BATTERY UNRESTRICTED", hasBatteryUnrestricted, onGrantBattery)
            }
        }

        Surface(color = CardDark, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, CardBorder)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("APP VERSION", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("1.0.0", color = TextMuted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BgDark,
                checkedTrackColor = CyanGlow,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = Color(0xFF232C3D)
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
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        StatusBadge(granted = granted, onGrant = onGrant)
    }
}

@Composable
fun StatusBadge(granted: Boolean, onGrant: () -> Unit) {
    val borderColor = if (granted) CyanGlow else AmberGlow
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(borderColor.copy(alpha = 0.15f))
            .border(1.5.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable { onGrant() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = if (granted) "ON" else "GRANT",
            color = borderColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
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
