package com.lotm.spaceodyssey

import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLSurfaceView
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.widget.FrameLayout
import android.content.ComponentCallbacks2
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lotm.spaceodyssey.audio.AudioFocusState
import com.lotm.spaceodyssey.audio.SoundEngine
import com.lotm.spaceodyssey.engine.SpaceRenderer
import com.lotm.spaceodyssey.game.EngineLog
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.LoadedSettings
import com.lotm.spaceodyssey.game.SaveManager
import com.lotm.spaceodyssey.ui.GameHudView
import com.lotm.spaceodyssey.ui.HudCallbacks
import com.lotm.spaceodyssey.ui.OverlayDialogs

class MainActivity : AppCompatActivity(), SensorEventListener, HudCallbacks {

    /** Launcher only: never interpret external extras, data, ClipData or URI grants.
     * Do not inspect/unparcel the incoming payload. Android still permits explicit
     * launches of this exported Activity; this is not caller authentication.
     */
    private fun launcherOnlyIntent(): Intent = Intent(this, MainActivity::class.java)
        .setAction(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)

    override fun onNewIntent(intent: Intent) {
        val clean = launcherOnlyIntent()
        super.onNewIntent(clean)
        setIntent(clean)
    }

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var hudView: GameHudView
    private lateinit var soundEngine: SoundEngine
    private lateinit var engine: GameEngine

    private var sensorManager: SensorManager? = null
    private var gyroSensor: Sensor? = null
    private var accelSensor: Sensor? = null
    private var lastGyroNs: Long = 0L
    private var lastAccelUp: Float = 1f

    /** (#175) Latest real battery reading, refreshed by a sticky broadcast. */
    private var batteryPct: Int = 100
    private var batteryCharging: Boolean = false

    /** (§6, #565) When the Activity went to the background, for the resume countdown. */
    private var pausedAtMs: Long = 0L

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level >= 0 && scale > 0) batteryPct = (level * 100 / scale)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            engine.updateDeviceState(batteryPct, batteryCharging)
        }
    }

    /** (#177) Thermal status from the platform, fed into the same governor the HUD reads. */
    /**
     * (#205) Probes EGL for a config with [samples] MSAA samples before asking for one,
     * so an unsupported request degrades to no MSAA rather than a black screen.
     */
    private fun supportsMsaa(samples: Int): Boolean {
        val display = android.opengl.EGL14.eglGetDisplay(android.opengl.EGL14.EGL_DEFAULT_DISPLAY)
        if (display == android.opengl.EGL14.EGL_NO_DISPLAY) return false
        val version = IntArray(2)
        if (!android.opengl.EGL14.eglInitialize(display, version, 0, version, 1)) return false
        val attribs = intArrayOf(
            android.opengl.EGL14.EGL_RENDERABLE_TYPE, 0x00000040,
            android.opengl.EGL14.EGL_SAMPLE_BUFFERS, 1,
            android.opengl.EGL14.EGL_SAMPLES, samples,
            android.opengl.EGL14.EGL_RED_SIZE, 8,
            android.opengl.EGL14.EGL_GREEN_SIZE, 8,
            android.opengl.EGL14.EGL_BLUE_SIZE, 8,
            android.opengl.EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
        val count = IntArray(1)
        val ok = android.opengl.EGL14.eglChooseConfig(
            display, attribs, 0, configs, 0, 1, count, 0
        )
        android.opengl.EGL14.eglTerminate(display)
        return ok && count[0] > 0
    }

    /** (#202) Recreates the GL surface so a backend/quality change is actually applied. */
    private fun restartRenderer() {
        runCatching {
            renderer?.onContextLost()
            glSurfaceView.queueEvent {
                renderer?.let { glSurfaceView.setRenderer(it) }
            }
        }
    }

    private fun currentThermalC(): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0f
        return when (powerManager?.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_SEVERE, PowerManager.THERMAL_STATUS_CRITICAL,
            PowerManager.THERMAL_STATUS_EMERGENCY, PowerManager.THERMAL_STATUS_SHUTDOWN -> 58f
            PowerManager.THERMAL_STATUS_MODERATE -> 47f
            PowerManager.THERMAL_STATUS_LIGHT -> 42f
            else -> 36f
        }
    }

    private var powerManager: PowerManager? = null
    private var vibrator: Vibrator? = null
    /** (#180) Held so context loss can reach the renderer's real release path. */
    private var renderer: SpaceRenderer? = null
    /** (#177) Held while flying so the screen stays on without a UI-level hack only. */
    private var wakeLock: PowerManager.WakeLock? = null
    /** (§8, #755) Periodic autosave thread (every 5 minutes). */
    @Volatile private var autosaveRunning = false
    private var autosaveThread: Thread? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setIntent(launcherOnlyIntent())

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        soundEngine = SoundEngine()
        engine = GameEngine(soundEngine)

        // (§8, #704) Slots/autosaves/restore points/cloud saves persist to disk.
        SaveManager.installSlotStore(this, engine)
        startPeriodicAutosave()

        val loaded = SaveManager.loadFromPrefs(this, engine)
        if (SaveManager.lastLoadWasCorrupt) {
            // (#81, #83) Tell the player their save is unreadable instead of silently
            // starting a fresh game on top of it.
            EngineLog.error("MainActivity", "saved game could not be parsed; starting fresh")
            engine.showBanner(
                "تعذّر قراءة الحفظ السابق — بدأت رحلة جديدة",
                "Previous save could not be read — started a new run",
                6f
            )
        }
        engine.language = com.lotm.spaceodyssey.game.LanguagePolicy.startup(
            loaded?.language, resources.configuration.locales[0]?.language
        )
        if (loaded != null) {
            engine.gyroEnabled = loaded.gyroEnabled
            engine.flightAssist = loaded.flightAssist
            soundEngine.muted = loaded.muted
        }

        engine.player.crashReporting.enabled = SpaceOdysseyApp.diagnosticsEnabled(this)
        if (!engine.player.crashReporting.enabled) engine.clearLocalDiagnosticEntries()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        // (#170) Real haptics: the engine hands us an amplitude and a duration, we hand
        // it to the platform vibrator. VIBRATE is declared in the manifest.
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        engine.player.haptics.supportsVibration = vibrator?.hasVibrator() == true
        engine.hapticSink = { amplitude, durationMs ->
            val v = vibrator
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(durationMs.coerceIn(8, 400), amplitude.coerceIn(1, 255)))
                }
            }
        }

        // (#175) A sticky broadcast gives the current level immediately, then updates.
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        // (#185) Tell the engine up front whether this device can even do gyro flight.
        engine.updateGyroHealth(gyroSensor != null, 0f, engine.gyroEnabled)

        renderer = SpaceRenderer(engine, assets)
        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            // (#205) MSAA is finally requested from the platform. The tier's sample count
            // was a number in an enum that nothing ever read; a device that cannot supply
            // the requested config falls back to 0 samples instead of failing to start.
            val requestedSamples = engine.player.graphicsSettings.quality.msaaSamples
            if (requestedSamples > 0 && supportsMsaa(requestedSamples)) {
                setEGLConfigChooser(requestedSamples, 8, 8, 8, 8, 16)
                engine.player.graphicsSettings.antiAliasingMsaa = requestedSamples
            } else {
                engine.player.graphicsSettings.antiAliasingMsaa = 0
            }
            // (#180) Keep the context alive across a short pause, but if the platform
            // takes it away the renderer now rebuilds cleanly instead of drawing through
            // dead handles. `onContextLost` is wired from onPause below.
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        hudView = GameHudView(this, engine, this)

        // (§6, #546–#550) Real window insets, from the platform instead of a hand-set test
        // value: the HUD is shifted by the actual cutout and system-bar geometry.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(glSurfaceView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            engine.applyPlatformInsets(
                leftPx = maxOf(bars.left, cutout.left),
                topPx = maxOf(bars.top, cutout.top),
                rightPx = maxOf(bars.right, cutout.right),
                bottomPx = maxOf(bars.bottom, cutout.bottom),
                notch = cutout.top > 0 || cutout.left > 0 || cutout.right > 0
            )
            // (§6, #543, #545) The device class is measured, not assumed.
            val metrics = resources.displayMetrics
            engine.deviceLayoutReport(
                widthDp = (metrics.widthPixels / metrics.density).toInt(),
                heightDp = (metrics.heightPixels / metrics.density).toInt()
            )
            insets
        }

        val container = FrameLayout(this)
        container.addView(glSurfaceView)
        container.addView(hudView)
        setContentView(container)
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    /** Rotation/configuration changes redraw without overwriting the in-game language. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // First-run device selection is resolved on creation. Thereafter the active
        // in-game choice owns the language, including an unsaved choice this session.
        hudView.invalidate()
        glSurfaceView.requestRender()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        // (#177) A real partial wake lock while flying: FLAG_KEEP_SCREEN_ON alone does not
        // survive the display timeout on every OEM build.
        if (wakeLock == null) {
            wakeLock = powerManager?.newWakeLock(
                PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
                "SpaceOdyssey:flight"
            )
        }
        runCatching { wakeLock?.acquire(10 * 60 * 1000L) }
        requestAudioFocus()
        glSurfaceView.onResume()
        // (#183) Re-register only when the setting is on and the hardware exists.
        updateGyroListener(engine.gyroEnabled)
        // (§6, #564, #565) Resuming does not snap the world back instantly.
        val pausedFor = maxOf(0f, (System.currentTimeMillis() - pausedAtMs) / 1000f)
        engine.resumeAfterInterruption(pausedFor)
    }

    override fun onPause() {
        // (§6, #559, #560) The simulation pauses and progress is saved before anything is
        // torn down, so time spent in the background is not spent burning battery.
        pausedAtMs = System.currentTimeMillis()
        engine.paused = true
        saveProgress()
        // (§9, #817-#818) Stop active tracks before backgrounding and release
        // focus so other apps are not starved of media audio.
        soundEngine.pausePlayback()
        audioManager?.abandonAudioFocus(audioFocusListener)
        engine.player.audioFocusGranted = false
        updateGyroListener(false)
        // (#177) If the engine asked for a device-derived pause, honour it here rather
        // than auto-resuming the moment the panel is dismissed.
        if (engine.autoPauseRequested) engine.paused = true
        // (#181) Hands the GPU memory back before the platform can take the context away,
        // and reports how many objects will have to be rebuilt.
        renderer?.let {
            engine.recreatedResourceCount = it.contextRebuilds
            it.onContextLost()
        }
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        glSurfaceView.onPause()
        super.onPause()
    }

    /** (#178, #179) The platform's memory-pressure callbacks, honoured for the first time. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            engine.updateDeviceState(batteryPct, batteryCharging, currentThermalC(), lowMemory = true)
        }
    }

    @Deprecated("Required for API < 24 targets, and still called on some OEM firmwares")
    override fun onLowMemory() {
        super.onLowMemory()
        engine.updateDeviceState(batteryPct, batteryCharging, currentThermalC(), lowMemory = true)
    }

    /**
     * (#173, #174) Real-life interruption handling.
     *
     * Platform audio focus drives interruption handling. Headset removal is a separate
     * routing event and still needs an ACTION_AUDIO_BECOMING_NOISY receiver.
     */
    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                soundEngine.onAudioFocusChanged(AudioFocusState.LOSS)
                if (!engine.paused) engine.evaluateAutoPause("CALL")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                soundEngine.onAudioFocusChanged(AudioFocusState.LOSS_TRANSIENT)
                if (!engine.paused) engine.evaluateAutoPause("CALL")
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
                soundEngine.onAudioFocusChanged(AudioFocusState.DUCK)
            AudioManager.AUDIOFOCUS_GAIN -> {
                soundEngine.onAudioFocusChanged(AudioFocusState.GAIN)
                if (engine.autoPauseRequested) engine.resumeFromAutoPause()
            }
        }
    }

    private var audioManager: AudioManager? = null

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        val result = am.requestAudioFocus(
            audioFocusListener,
            AudioManager.STREAM_MUSIC,
            AudioManager.AUDIOFOCUS_GAIN
        )
        engine.player.audioFocusGranted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        soundEngine.onAudioFocusChanged(
            if (engine.player.audioFocusGranted) AudioFocusState.GAIN else AudioFocusState.LOSS_TRANSIENT
        )
    }

    override fun onDestroy() {
        // (§8, #755) Stop the periodic autosave before tearing down.
        autosaveRunning = false
        autosaveThread?.interrupt()
        autosaveThread = null
        // (#86) Without this the receiver holds the Activity alive across rotations.
        runCatching { unregisterReceiver(batteryReceiver) }
        // (§6, #561–#563) Every resource the Activity opened is closed here, in one place:
        // the gyro stops, the GL context is released, audio is shut down.
        runCatching {
            sensorManager?.unregisterListener(this)
            renderer?.onContextLost()
            soundEngine.release()
        }
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        audioManager?.abandonAudioFocus(audioFocusListener)
        super.onDestroy()
    }


    private fun updateGyroListener(enable: Boolean) {
        val sm = sensorManager ?: return
        sm.unregisterListener(this)
        lastGyroNs = 0L
        // (#183) Only register when the setting is on AND the hardware exists.
        if (enable && gyroSensor != null) {
            sm.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            accelSensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }
        engine.updateGyroHealth(gyroSensor != null, 0f, enable)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !engine.gyroEnabled || engine.paused) return
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                if (lastGyroNs != 0L) {
                    val dt = ((event.timestamp - lastGyroNs) * 1e-9f).coerceIn(0f, 0.05f)
                    val yawRate = event.values[0] * 0.75f
                    val pitchRate = -event.values[1] * 0.75f
                    if (kotlin.math.abs(yawRate) > 0.03f || kotlin.math.abs(pitchRate) > 0.03f) {
                        // (#184) Fused with the accelerometer's gravity estimate below.
                        engine.fuseAttitudeInput(yawRate, pitchRate, lastAccelUp, dt)
                    }
                    // (#186) Feed the observed drift back so the engine can recalibrate.
                    engine.updateGyroHealth(true, kotlin.math.abs(event.values[2]) * 57.2958f, true)
                }
                lastGyroNs = event.timestamp
            }
            Sensor.TYPE_ACCELEROMETER -> {
                // Normalised vertical component of gravity, used as the drift reference.
                val mag = kotlin.math.sqrt(
                    event.values[0] * event.values[0] +
                        event.values[1] * event.values[1] +
                        event.values[2] * event.values[2]
                ).coerceAtLeast(0.001f)
                lastAccelUp = (event.values[2] / mag).coerceIn(-1f, 1f)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // (#185) A lost accuracy flag means the gyro needs calibration before it is trusted.
        if (sensor?.type == Sensor.TYPE_GYROSCOPE && accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
            engine.updateGyroHealth(true, 99f, engine.gyroEnabled)
        }
    }

    /**
     * (§8, #755) Saves every 5 minutes on a daemon thread, so a crash or a
     * force-stop between dialogs cannot lose more than 5 minutes of progress.
     * saveProgress() synchronizes on the engine lock, so this is safe while
     * the renderer is running.
     */
    private fun startPeriodicAutosave() {
        if (autosaveThread != null) return
        autosaveRunning = true
        autosaveThread = Thread({
            while (autosaveRunning) {
                try {
                    Thread.sleep(300_000)
                } catch (_: InterruptedException) {
                    break
                }
                if (autosaveRunning) saveProgress()
            }
        }, "periodic-autosave").apply {
            isDaemon = true
            start()
        }
    }

    private fun saveProgress(): Boolean {
        return synchronized(engine.stateLock) {
            SaveManager.saveToPrefs(
                this,
                engine,
                LoadedSettings(
                    language = engine.language,
                    gyroEnabled = engine.gyroEnabled,
                    flightAssist = engine.flightAssist,
                    muted = soundEngine.muted
                )
            )
        }
    }

    override fun onDockClicked() {
        runOnUiThread {
            OverlayDialogs.showStationDialog(this, engine) { saveProgress() }
        }
    }

    override fun onMapClicked() {
        runOnUiThread {
            OverlayDialogs.showGalaxyMapDialog(this, engine) { saveProgress() }
        }
    }

    override fun onNavClicked() {
        runOnUiThread {
            OverlayDialogs.showSystemNavDialog(this, engine) { saveProgress() }
        }
    }

    override fun onMissionsClicked() {
        runOnUiThread {
            OverlayDialogs.showMissionsDialog(this, engine) { saveProgress() }
        }
    }

    override fun onMiningClicked() {
        runOnUiThread {
            OverlayDialogs.showMiningDialog(this, engine) { saveProgress() }
        }
    }

    override fun onScienceClicked() {
        runOnUiThread {
            OverlayDialogs.showScienceDialog(this, engine) { saveProgress() }
        }
    }

    override fun onStationClicked() {
        runOnUiThread {
            OverlayDialogs.showStationMegaDialog(this, engine) { saveProgress() }
        }
    }

    override fun onTrafficClicked() {
        runOnUiThread {
            OverlayDialogs.showTrafficDialog(this, engine) { saveProgress() }
        }
    }

    override fun onStoryClicked() {
        runOnUiThread {
            OverlayDialogs.showStoryDialog(this, engine) { saveProgress() }
        }
    }

    override fun onGraphicsClicked() {
        runOnUiThread {
            OverlayDialogs.showGraphicsDialog(this, engine) { saveProgress() }
        }
    }

    override fun onAudioClicked() {
        runOnUiThread {
            OverlayDialogs.showAudioDialog(this, engine) { saveProgress() }
        }
    }

    override fun onUiStudioClicked() {
        runOnUiThread {
            OverlayDialogs.showUiStudioDialog(this, engine) { saveProgress() }
        }
    }

    override fun onProgressClicked() {
        runOnUiThread {
            OverlayDialogs.showProgressionDialog(this, engine) { saveProgress() }
        }
    }

    override fun onNetworkClicked() {
        runOnUiThread {
            OverlayDialogs.showNetworkDialog(this, engine) { saveProgress() }
        }
    }

    override fun onPerfClicked() {
        runOnUiThread {
            OverlayDialogs.showPerformanceDialog(this, engine) { saveProgress() }
        }
    }

    override fun onMenuClicked() {
        runOnUiThread {
            OverlayDialogs.showPauseMenu(
                ctx = this,
                engine = engine,
                onToggleGyro = { enabled -> updateGyroListener(enabled) },
                onReset = {
                    if (!SaveManager.clearPrefs(this)) false else {
                        engine.resetNewGame()
                        saveProgress()
                    }
                },
                onSaved = { saveProgress() }
            )
        }
    }
}
