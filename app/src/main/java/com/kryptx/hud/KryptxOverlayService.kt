package com.kryptx.hud

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs

object OverlayState {
    var isRunning by mutableStateOf(false)
    var isHudVisible by mutableStateOf(false)
}

class KryptxOverlayService : Service() {

    companion object {
        const val ACTION_START = "com.kryptx.hud.ACTION_START"
        const val ACTION_STOP = "com.kryptx.hud.ACTION_STOP"
        const val ACTION_REFRESH = "com.kryptx.hud.ACTION_REFRESH"
        const val ACTION_TOGGLE_HUD = "com.kryptx.hud.ACTION_TOGGLE_HUD"
        const val ACTION_RUN_CLEAN = "com.kryptx.hud.ACTION_RUN_CLEAN"
        private const val CHANNEL_ID = "kryptx_overlay_channel"
        private const val NOTIF_ID = 1001
    }

    private lateinit var wm: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var handleView: View? = null
    private var sidebarView: View? = null
    private var hudView: View? = null
    private var hudTextView: TextView? = null
    private var cleanBannerView: View? = null

    private var fpsGauge: OverlayDoubleGaugeView? = null
    private var batteryGauge: OverlayDoubleGaugeView? = null
    private var tempGauge: OverlayDoubleGaugeView? = null

    private var dndTile: TextView? = null
    private var hudTile: TextView? = null
    private var soundTile: TextView? = null
    private var lockTile: TextView? = null

    private var currentFps = 60
    private var currentBattery = 0
    private var currentTemp = 0f
    private var isSidebarOpen = false
    private var isFpsLoopActive = false

    private var lastFrameNs = 0L
    private var frameCount = 0

    private val prefs by lazy { getSharedPreferences("kryptx_prefs", Context.MODE_PRIVATE) }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent ?: return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) {
                currentBattery = (level * 100) / scale
            }
            val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            currentTemp = tempTenths / 10f
            updateTelemetryViews()
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isFpsLoopActive) return
            if (lastFrameNs == 0L) {
                lastFrameNs = frameTimeNanos
            } else {
                frameCount++
                val elapsed = frameTimeNanos - lastFrameNs
                if (elapsed >= 1_000_000_000L) {
                    currentFps = ((frameCount * 1_000_000_000L) / elapsed).toInt().coerceIn(1, 240)
                    frameCount = 0
                    lastFrameNs = frameTimeNanos
                    updateTelemetryViews()
                }
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        val sticky = ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (sticky != null) {
            batteryReceiver.onReceive(this, sticky)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH -> {
                if (OverlayState.isRunning) refreshEdgeAndVisuals()
                return START_STICKY
            }
            ACTION_TOGGLE_HUD -> {
                if (OverlayState.isRunning) toggleCompactHud()
                return START_STICKY
            }
            ACTION_RUN_CLEAN -> {
                if (OverlayState.isRunning) runCleanWithBanner()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely()
        OverlayState.isRunning = true

        if (handleView == null && sidebarView == null) {
            showEdgeHandle()
        } else {
            refreshEdgeAndVisuals()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        stopFpsMonitor()
        removeViewSafe(handleView)
        removeViewSafe(sidebarView)
        removeViewSafe(hudView)
        removeViewSafe(cleanBannerView)
        handleView = null
        sidebarView = null
        hudView = null
        cleanBannerView = null
        OverlayState.isRunning = false
        OverlayState.isHudVisible = false
        try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun startForegroundSafely() {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = Intent(this, KryptxOverlayService::class.java).apply { action = ACTION_STOP }
        val pendingStop = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_kryptx_logo)
            .setContentTitle("KRYPTX Sidebar Active")
            .setContentText("Tap glowing edge handle to open gaming panel")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingOpen)
            .addAction(0, "STOP", pendingStop)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "KRYPTX Floating Sidebar", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun isRightEdge(): Boolean = (prefs.getString("sidebar_edge", "LEFT") ?: "LEFT") == "RIGHT"
    private fun isLocked(): Boolean = prefs.getBoolean("lock_pos", false)
    private fun isSoundOn(): Boolean = prefs.getBoolean("sound_fx", true)
    private fun getOpacity(): Float = prefs.getFloat("hud_opacity", 0.92f).coerceIn(0.4f, 1.0f)
    private fun getHudSize(): String = prefs.getString("hud_size", "M") ?: "M"

    private fun showEdgeHandle() {
        removeViewSafe(handleView)
        isSidebarOpen = false
        updateFpsMonitorState()

        val container = FrameLayout(this).apply {
            setPadding(4.dp(), 14.dp(), 4.dp(), 14.dp())
        }

        val pill = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF7AF2FF"), Color.parseColor("#FF00D8FF"), Color.parseColor("#FFFF8C24"))
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 10.dp().toFloat()
            }
            layoutParams = FrameLayout.LayoutParams(6.dp(), 84.dp(), Gravity.CENTER)
        }
        container.addView(pill)
        container.alpha = getOpacity()

        val gravityEdge = if (isRightEdge()) Gravity.END else Gravity.START
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = gravityEdge or Gravity.TOP
            x = 0
            y = prefs.getInt("handle_y", 250.dp())
        }

        var initialY = 0
        var initialTouchY = 0f
        var initialTouchX = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    initialTouchX = event.rawX
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - initialTouchY
                    val dx = event.rawX - initialTouchX
                    if (abs(dy) > 12 && !isLocked()) {
                        moved = true
                        params.y = (initialY + dy.toInt()).coerceIn(60.dp(), resources.displayMetrics.heightPixels - 140.dp())
                        try { wm.updateViewLayout(container, params) } catch (_: Exception) {}
                    } else if (abs(dx) > 34) {
                        moved = true
                        openSidebar()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) openSidebar()
                    else prefs.edit().putInt("handle_y", params.y).apply()
                    true
                }
                else -> false
            }
        }

        handleView = container
        addViewSafe(container, params)
    }

    private fun openSidebar() {
        if (isSidebarOpen) return
        playTickSound()
        removeViewSafe(handleView)
        handleView = null
        isSidebarOpen = true
        updateFpsMonitorState()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(), 12.dp(), 12.dp(), 12.dp())
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#F2131926"), Color.parseColor("#F50A0D13"))
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 20.dp().toFloat()
                setStroke(2.dp(), Color.parseColor("#CC00D8FF"))
            }
            alpha = getOpacity()
        }

        // Header with metallic K badge
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logoView = OverlayMetallicKView(this).apply {
            layoutParams = LinearLayout.LayoutParams(32.dp(), 32.dp())
        }
        val title = TextView(this).apply {
            text = "KRYPTX"
            setTextColor(Color.parseColor("#F3F7FF"))
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.14f
            setPadding(9.dp(), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#00D8FF"))
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(10.dp(), 2.dp(), 4.dp(), 2.dp())
            setOnClickListener { collapseSidebar() }
        }
        header.addView(logoView)
        header.addView(title)
        header.addView(closeBtn)
        root.addView(header)

        // Beveled Telemetry Box with Double Concentric Neon Gauges
        val gaugesBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(6.dp(), 8.dp(), 6.dp(), 8.dp())
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#FF192233"), Color.parseColor("#FF101520"))
            ).apply {
                cornerRadius = 14.dp().toFloat()
                setStroke(1.dp(), Color.parseColor("#FF2B384F"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10.dp() }
        }

        fpsGauge = OverlayDoubleGaugeView(this, "FPS", Color.parseColor("#7AF2FF"), Color.parseColor("#00D8FF")).apply {
            layoutParams = LinearLayout.LayoutParams(62.dp(), 78.dp())
        }
        batteryGauge = OverlayDoubleGaugeView(this, "BATTERY", Color.parseColor("#00D8FF"), Color.parseColor("#FF8C24")).apply {
            layoutParams = LinearLayout.LayoutParams(62.dp(), 78.dp())
        }
        tempGauge = OverlayDoubleGaugeView(this, "TEMP", Color.parseColor("#FF8C24"), Color.parseColor("#FF4D1A")).apply {
            layoutParams = LinearLayout.LayoutParams(62.dp(), 78.dp())
        }
        gaugesBox.addView(fpsGauge)
        gaugesBox.addView(batteryGauge)
        gaugesBox.addView(tempGauge)
        root.addView(gaugesBox)

        // Glowing CLEAN Pill Button (exact cyan-to-amber neon highlight)
        val cleanBtn = TextView(this).apply {
            text = "✦  CLEAN"
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
            setPadding(0, 11.dp(), 0, 11.dp())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#4000D8FF"), Color.parseColor("#77FF8C24"))
            ).apply {
                cornerRadius = 14.dp().toFloat()
                setStroke(2.dp(), Color.parseColor("#FFFF8C24"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10.dp() }
            setOnClickListener { runCleanWithBanner() }
        }
        root.addView(cleanBtn)

        // 2x2 Action Tiles
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10.dp() }
        }
        dndTile = createTile("DND", isDndActiveNow()) {
            toggleDndFromOverlay()
            updateTileStyles()
        }
        hudTile = createTile("HUD", OverlayState.isHudVisible) {
            toggleCompactHud()
            updateTileStyles()
        }
        row1.addView(dndTile, tileParams(endMargin = 6.dp()))
        row1.addView(hudTile, tileParams(startMargin = 6.dp()))
        root.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8.dp() }
        }
        soundTile = createTile("SOUND", isSoundOn()) {
            prefs.edit().putBoolean("sound_fx", !isSoundOn()).apply()
            playTickSound()
            updateTileStyles()
        }
        lockTile = createTile("LOCK", isLocked()) {
            prefs.edit().putBoolean("lock_pos", !isLocked()).apply()
            playTickSound()
            updateTileStyles()
        }
        row2.addView(soundTile, tileParams(endMargin = 6.dp()))
        row2.addView(lockTile, tileParams(startMargin = 6.dp()))
        root.addView(row2)

        val opacityLabel = TextView(this).apply {
            text = "OPACITY"
            setTextColor(Color.parseColor("#8C9AB3"))
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10.dp() }
        }
        root.addView(opacityLabel)

        val seekBar = SeekBar(this).apply {
            max = 60
            progress = ((getOpacity() - 0.4f) * 100f).toInt().coerceIn(0, 60)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    val alphaVal = 0.4f + (value / 100f)
                    prefs.edit().putFloat("hud_opacity", alphaVal).apply()
                    root.alpha = alphaVal
                    hudView?.alpha = alphaVal
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(seekBar)

        root.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                collapseSidebar()
                true
            } else {
                false
            }
        }

        val gravityEdge = if (isRightEdge()) Gravity.END else Gravity.START
        val params = WindowManager.LayoutParams(
            224.dp(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = gravityEdge or Gravity.CENTER_VERTICAL
            x = 8.dp()
            y = 0
        }

        sidebarView = root
        addViewSafe(root, params)
        updateTelemetryViews()
        updateTileStyles()
    }

    private fun collapseSidebar() {
        if (!isSidebarOpen) return
        removeViewSafe(sidebarView)
        sidebarView = null
        fpsGauge = null
        batteryGauge = null
        tempGauge = null
        isSidebarOpen = false
        showEdgeHandle()
    }

    private fun toggleCompactHud() {
        playTickSound()
        if (OverlayState.isHudVisible) {
            removeViewSafe(hudView)
            hudView = null
            hudTextView = null
            OverlayState.isHudVisible = false
            updateFpsMonitorState()
        } else {
            showCompactHud()
        }
    }

    private fun showCompactHud() {
        removeViewSafe(hudView)
        val sizeScale = when (getHudSize()) {
            "S" -> 11f
            "L" -> 15f
            else -> 13f
        }
        val tv = TextView(this).apply {
            setTextColor(Color.parseColor("#7AF2FF"))
            textSize = sizeScale
            typeface = Typeface.MONOSPACE
            setPadding(12.dp(), 6.dp(), 12.dp(), 6.dp())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#E60B0E14"), Color.parseColor("#E6141C29"))
            ).apply {
                cornerRadius = 16.dp().toFloat()
                setStroke(1.6f.dp(), Color.parseColor("#00D8FF"))
            }
            alpha = getOpacity()
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("hud_x", 24.dp())
            y = prefs.getInt("hud_y", 42.dp())
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f

        tv.setOnTouchListener { _, event ->
            if (isLocked()) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - touchX).toInt()
                    params.y = initY + (event.rawY - touchY).toInt()
                    try { wm.updateViewLayout(tv, params) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    prefs.edit().putInt("hud_x", params.x).putInt("hud_y", params.y).apply()
                    true
                }
                else -> false
            }
        }

        hudView = tv
        hudTextView = tv
        OverlayState.isHudVisible = true
        addViewSafe(tv, params)
        updateTelemetryViews()
        updateFpsMonitorState()
    }

    private fun runCleanWithBanner() {
        playCleanSound()
        val freedMb = performBackgroundClean()
        collapseSidebar()
        showCleaned100Banner(freedMb)
    }

    private fun showCleaned100Banner(freedMb: Int) {
        removeViewSafe(cleanBannerView)

        val outerAura = FrameLayout(this).apply {
            setPadding(8.dp(), 8.dp(), 8.dp(), 8.dp())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#4400D8FF"), Color.parseColor("#44FF8C24"))
            ).apply {
                cornerRadius = 36.dp().toFloat()
            }
            scaleX = 0.78f
            scaleY = 0.78f
            alpha = 0f
        }

        val capsule = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16.dp(), 10.dp(), 22.dp(), 10.dp())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#F50E1726"), Color.parseColor("#F51E1519"))
            ).apply {
                cornerRadius = 30.dp().toFloat()
                setStroke(2.dp(), Color.parseColor("#00D8FF"))
            }
        }

        val ring = CleanCheckRingView(this).apply {
            layoutParams = LinearLayout.LayoutParams(46.dp(), 46.dp())
        }
        capsule.addView(ring)

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(), 0, 0, 0)
        }
        val titleTv = TextView(this).apply {
            text = "CLEANING 1%"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
        }
        val subTv = TextView(this).apply {
            text = "OPTIMIZING BACKGROUND"
            setTextColor(Color.parseColor("#00D8FF"))
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.07f
        }
        textCol.addView(titleTv)
        textCol.addView(subTv)
        capsule.addView(textCol)
        outerAura.addView(capsule)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 26.dp()
        }

        cleanBannerView = outerAura
        addViewSafe(outerAura, params)

        outerAura.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(260)
            .setInterpolator(DecelerateInterpolator())
            .start()

        // Smooth 1 -> 100% counting burst in banner
        ValueAnimator.ofInt(1, 100).apply {
            duration = 850
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val pct = anim.animatedValue as Int
                ring.progress = pct / 100f
                ring.invalidate()
                if (pct < 100) {
                    titleTv.text = "CLEANING $pct%"
                } else {
                    titleTv.text = "CLEANED 100%"
                    subTv.text = if (freedMb > 0) "FREED ~${freedMb} MB • READY TO PLAY" else "READY TO PLAY"
                    subTv.setTextColor(Color.parseColor("#7AF2FF"))
                }
            }
            start()
        }

        mainHandler.postDelayed({
            if (cleanBannerView === outerAura) {
                outerAura.animate()
                    .alpha(0f)
                    .translationY(-22.dp().toFloat())
                    .setDuration(320)
                    .withEndAction {
                        if (cleanBannerView === outerAura) {
                            removeViewSafe(outerAura)
                            cleanBannerView = null
                        }
                    }
                    .start()
            }
        }, 2400)
    }

    private fun refreshEdgeAndVisuals() {
        if (isSidebarOpen) collapseSidebar() else showEdgeHandle()
        if (OverlayState.isHudVisible) showCompactHud()
    }

    private fun updateTelemetryViews() {
        fpsGauge?.update("$currentFps", (currentFps / 120f).coerceIn(0.12f, 1f))
        batteryGauge?.update("$currentBattery%", (currentBattery / 100f).coerceIn(0.08f, 1f))
        tempGauge?.update("${"%.0f".format(currentTemp)}°C", ((currentTemp - 20f) / 35f).coerceIn(0.15f, 1f))
        hudTextView?.text = "$currentFps FPS  |  ${"%.1f".format(currentTemp)}°C  |  $currentBattery%"
    }

    private fun updateTileStyles() {
        styleTile(dndTile, isDndActiveNow(), Color.parseColor("#00D8FF"))
        styleTile(hudTile, OverlayState.isHudVisible, Color.parseColor("#00D8FF"))
        styleTile(soundTile, isSoundOn(), Color.parseColor("#00D8FF"))
        styleTile(lockTile, isLocked(), Color.parseColor("#FF8C24"))
    }

    private fun createTile(label: String, active: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 12.dp(), 0, 12.dp())
            setOnClickListener { onClick() }
        }.also { styleTile(it, active, Color.parseColor("#00D8FF")) }
    }

    private fun styleTile(tile: TextView?, active: Boolean, accent: Int) {
        tile ?: return
        tile.setTextColor(if (active) Color.WHITE else Color.parseColor("#8C9AB3"))
        tile.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (active) intArrayOf(Color.parseColor("#FF1B3347"), Color.parseColor("#FF111C2B"))
            else intArrayOf(Color.parseColor("#FF1A2232"), Color.parseColor("#FF101520"))
        ).apply {
            cornerRadius = 12.dp().toFloat()
            setStroke(
                if (active) 1.8f.dp() else 1.dp(),
                if (active) accent else Color.parseColor("#FF2B384F")
            )
        }
    }

    private fun tileParams(startMargin: Int = 0, endMargin: Int = 0): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = startMargin
            marginEnd = endMargin
        }
    }

    private fun isDndActiveNow(): Boolean {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) return false
        return nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }

    private fun toggleDndFromOverlay() {
        playTickSound()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            return
        }
        val enable = nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
        nm.setInterruptionFilter(
            if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
            else NotificationManager.INTERRUPTION_FILTER_ALL
        )
    }

    private fun performBackgroundClean(): Int {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = ActivityManager.MemoryInfo()
        am.getMemoryInfo(before)
        val packages = packageManager.getInstalledApplications(0)
        for (app in packages) {
            if (app.packageName != packageName) {
                try { am.killBackgroundProcesses(app.packageName) } catch (_: Exception) {}
            }
        }
        val after = ActivityManager.MemoryInfo()
        am.getMemoryInfo(after)
        return ((after.availMem - before.availMem) / (1024L * 1024L)).toInt().coerceAtLeast(0)
    }

    private fun updateFpsMonitorState() {
        val shouldRun = isSidebarOpen || OverlayState.isHudVisible
        if (shouldRun && !isFpsLoopActive) {
            isFpsLoopActive = true
            lastFrameNs = 0L
            frameCount = 0
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else if (!shouldRun && isFpsLoopActive) {
            stopFpsMonitor()
        }
    }

    private fun stopFpsMonitor() {
        isFpsLoopActive = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    private fun playTickSound() {
        if (!isSoundOn()) return
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 45)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 45)
            mainHandler.postDelayed({ try { tg.release() } catch (_: Exception) {} }, 120)
        } catch (_: Exception) {}
    }

    private fun playCleanSound() {
        if (!isSoundOn()) return
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 160)
            mainHandler.postDelayed({ try { tg.release() } catch (_: Exception) {} }, 250)
        } catch (_: Exception) {}
    }

    private fun addViewSafe(view: View, params: WindowManager.LayoutParams) {
        try { wm.addView(view, params) } catch (_: Exception) {}
    }

    private fun removeViewSafe(view: View?) {
        view ?: return
        try { wm.removeView(view) } catch (_: Exception) {}
    }

    private fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()
    private fun Float.dp(): Int = (this * resources.displayMetrics.density).toInt()
}

private class OverlayMetallicKView(context: Context) : View(context) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * resources.displayMetrics.density
    }
    private val cyanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00D8FF") }
    private val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF8C24") }
    private val rect = RectF()
    private val kPath = Path()
    private val legPath = Path()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val d = resources.displayMetrics.density
        rect.set(1.5f * d, 1.5f * d, w - 1.5f * d, h - 1.5f * d)
        bgPaint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor("#232D40"), Color.parseColor("#0B0E14"), Shader.TileMode.CLAMP)
        borderPaint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor("#00D8FF"), Color.parseColor("#FF8C24"), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val r = width * 0.24f
        canvas.drawRoundRect(rect, r, r, bgPaint)
        canvas.drawRoundRect(rect, r, r, borderPaint)

        val w = width.toFloat()
        val h = height.toFloat()
        kPath.reset()
        kPath.moveTo(w * 0.26f, h * 0.22f)
        kPath.lineTo(w * 0.40f, h * 0.22f)
        kPath.lineTo(w * 0.40f, h * 0.47f)
        kPath.lineTo(w * 0.64f, h * 0.22f)
        kPath.lineTo(w * 0.78f, h * 0.22f)
        kPath.lineTo(w * 0.50f, h * 0.52f)
        kPath.lineTo(w * 0.40f, h * 0.60f)
        kPath.lineTo(w * 0.40f, h * 0.78f)
        kPath.lineTo(w * 0.26f, h * 0.78f)
        kPath.close()
        canvas.drawPath(kPath, cyanPaint)

        legPath.reset()
        legPath.moveTo(w * 0.49f, h * 0.50f)
        legPath.lineTo(w * 0.78f, h * 0.78f)
        legPath.lineTo(w * 0.62f, h * 0.78f)
        legPath.lineTo(w * 0.42f, h * 0.57f)
        legPath.close()
        canvas.drawPath(legPath, amberPaint)
    }
}

private class OverlayDoubleGaugeView(
    context: Context,
    private val labelText: String,
    private val startColor: Int,
    private val endColor: Int
) : View(context) {

    private var valueText = "--"
    private var progress = 0.5f
    private val d = resources.displayMetrics.density

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * d
        color = Color.parseColor("#232E42")
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 9f * d
        strokeCap = Paint.Cap.ROUND
        color = startColor
        alpha = 55
    }
    private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.8f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11f * resources.displayMetrics.scaledDensity
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = endColor
        textSize = 8.5f * resources.displayMetrics.scaledDensity
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val outerOval = RectF()
    private val innerOval = RectF()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
        outerPaint.shader = shader
        innerPaint.shader = shader
    }

    fun update(value: String, pct: Float) {
        valueText = value
        progress = pct
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val pad = 7f * d
        val ringSize = (width - pad * 2).coerceAtMost(height - 20f * d)
        val left = (width - ringSize) / 2f
        val top = 4f * d
        outerOval.set(left, top, left + ringSize, top + ringSize)
        val inset = 5.5f * d
        innerOval.set(left + inset, top + inset, left + ringSize - inset, top + ringSize - inset)

        canvas.drawArc(outerOval, -90f, 360f, false, trackPaint)
        canvas.drawArc(outerOval, -90f, 360f * progress, false, glowPaint)
        canvas.drawArc(outerOval, -90f, 360f * progress, false, outerPaint)
        canvas.drawArc(innerOval, -90f, 360f * (progress * 0.85f), false, innerPaint)

        val cx = width / 2f
        val cy = top + ringSize / 2f - (valPaint.descent() + valPaint.ascent()) / 2f
        canvas.drawText(valueText, cx, cy, valPaint)
        canvas.drawText(labelText, cx, top + ringSize + 13f * d, lblPaint)
    }
}

private class CleanCheckRingView(context: Context) : View(context) {
    var progress: Float = 0f
    private val d = resources.displayMetrics.density

    private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * d
        color = Color.parseColor("#232E42")
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f * d
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#4400D8FF")
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.2f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * d
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    private val oval = RectF()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val p = 5f * d
        oval.set(p, p, w - p, h - p)
        ringPaint.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            Color.parseColor("#00D8FF"), Color.parseColor("#FF8C24"),
            Shader.TileMode.CLAMP
        )
        auraPaint.shader = RadialGradient(
            w / 2f, h / 2f, w * 0.5f,
            Color.parseColor("#4400D8FF"), Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawCircle(width / 2f, height / 2f, width * 0.48f, auraPaint)
        canvas.drawArc(oval, -90f, 360f, false, trackPaint)
        canvas.drawArc(oval, -90f, 360f * progress.coerceIn(0f, 1f), false, glowPaint)
        canvas.drawArc(oval, -90f, 360f * progress.coerceIn(0f, 1f), false, ringPaint)

        if (progress >= 0.95f) {
            val w = width.toFloat()
            val h = height.toFloat()
            canvas.drawLine(w * 0.28f, h * 0.52f, w * 0.44f, h * 0.67f, checkPaint)
            canvas.drawLine(w * 0.44f, h * 0.67f, w * 0.72f, h * 0.35f, checkPaint)
        }
    }
}
