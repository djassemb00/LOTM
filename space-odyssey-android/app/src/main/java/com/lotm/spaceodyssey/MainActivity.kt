package com.lotm.spaceodyssey

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var hudView: GameHudView
    private lateinit var soundEngine: SoundEngine
    private lateinit var engine: GameEngine

    private var sensorManager: SensorManager? = null
    private var gyroSensor: Sensor? = null
    private var lastGyroNs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        soundEngine = SoundEngine()
        engine = GameEngine(soundEngine)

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
        if (loaded != null) {
            engine.language = loaded.language
            engine.gyroEnabled = loaded.gyroEnabled
            engine.flightAssist = loaded.flightAssist
            soundEngine.muted = loaded.muted
        }

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            preserveEGLContextOnPause = true
            setRenderer(SpaceRenderer(engine, assets))
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        hudView = GameHudView(this, engine, this)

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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
        updateGyroListener(engine.gyroEnabled)
    }

    override fun onPause() {
        saveProgress()
        updateGyroListener(false)
        glSurfaceView.onPause()
        super.onPause()
    }

    private fun updateGyroListener(enable: Boolean) {
        val sm = sensorManager ?: return
        sm.unregisterListener(this)
        lastGyroNs = 0L
        if (enable && gyroSensor != null) {
            sm.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !engine.gyroEnabled || engine.paused) return
        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            if (lastGyroNs != 0L) {
                val dt = ((event.timestamp - lastGyroNs) * 1e-9f).coerceIn(0f, 0.05f)
                val yawRate = event.values[0] * 0.75f
                val pitchRate = -event.values[1] * 0.75f
                if (kotlin.math.abs(yawRate) > 0.03f || kotlin.math.abs(pitchRate) > 0.03f) {
                    engine.addLookDelta(yawRate * dt, pitchRate * dt)
                }
            }
            lastGyroNs = event.timestamp
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun saveProgress() {
        synchronized(engine.stateLock) {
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
                    SaveManager.clearPrefs(this)
                    engine.resetNewGame()
                    saveProgress()
                },
                onSaved = { saveProgress() }
            )
        }
    }
}
