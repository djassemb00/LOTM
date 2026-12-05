package com.lotm.spaceodyssey.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.lotm.spaceodyssey.R
import com.lotm.spaceodyssey.game.HudAccessibility
import com.lotm.spaceodyssey.game.WingMarkerPolicy
import com.lotm.spaceodyssey.game.WingMarkerShape
import com.lotm.spaceodyssey.game.HudAccessAction
import android.view.MotionEvent
import android.view.View
import com.lotm.spaceodyssey.game.CameraMode
import com.lotm.spaceodyssey.game.GameEventBus
import com.lotm.spaceodyssey.game.FlightDomain
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.HudSnapshot
import com.lotm.spaceodyssey.game.Localization
import com.lotm.spaceodyssey.game.NavigationSystem
import com.lotm.spaceodyssey.game.PowerFocus
import com.lotm.spaceodyssey.game.ProgressionMode
import com.lotm.spaceodyssey.game.SessionPrivacy
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

interface HudCallbacks {
    fun onDockClicked()
    fun onMapClicked()
    fun onNavClicked()
    fun onMissionsClicked()
    fun onMiningClicked()
    fun onScienceClicked()
    fun onStationClicked()
    fun onTrafficClicked()
    fun onStoryClicked()
    fun onGraphicsClicked()
    fun onAudioClicked()
    fun onUiStudioClicked()
    fun onProgressClicked()
    fun onNetworkClicked()
    fun onPerfClicked()
    fun onMenuClicked()
}

class GameHudView(
    context: Context,
    private val engine: GameEngine,
    private val callbacks: HudCallbacks
) : View(context) {

    private val density = resources.displayMetrics.density

    private val bgPanelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(178, 8, 16, 36)
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(200, 34, 211, 238)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 12.2f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(148, 163, 184)
        textSize = 10.0f * density
    }
    private val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 15, 23, 42)
        style = Paint.Style.FILL
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    private val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(110, 56, 189, 248)
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        pathEffect = DashPathEffect(floatArrayOf(6f * density, 5f * density), 0f)
    }

    private var w = 1280f
    private var h = 720f

    private var stickCenterX = 0f
    private var stickCenterY = 0f
    private var stickRadius = 0f
    private var tapLockCooldown = 0
    private val btnSys = RectF()
    private val btnEng = RectF()
    private val btnWep = RectF()
    private val btnThreat = RectF()
    private val btnWarp = RectF()
    private var stickKnobX = 0f
    private var stickKnobY = 0f
    private var stickPointerId = -1

    private val throttleRect = RectF()
    private var throttlePointerId = -1

    private var lookPointerId = -1
    private var lastLookX = 0f
    private var lastLookY = 0f

    // Right thumb buttons
    // (#164, #166, #167) Input safety: debounce for command buttons and a ghost-touch guard.
    private val lastCommandFireSec = HashMap<String, Float>()
    private var firstPointerX = 0f
    private var firstPointerY = 0f
    private var firstPointerActive = false
    private var suppressedGhostTouches = 0
    /** (#191) Real frame duration, so input can be expressed per second. */
    private var frameDtSec = 1f / 60f
    private var lastFrameNanos = 0L
    private var debouncedPresses = 0

    /**
     * (#236, #237) The manual `textScale` setting finally reaches hand-drawn HUD text.
     * `textSizePreset` used to scale only the framework widgets, so a player who needed
     * larger type got larger dialogs and an unchanged HUD.
     */
    private fun applyTextScale() {
        val scale = HudTextCache.textScale
        // (#233) The smallest HUD label was authored at 7.5sp, below the 9.5sp floor.
        subTextPaint.textSize = HudTextCache.legibleSp(10.0f) * density * scale
        textPaint.textSize = HudTextCache.legibleSp(12.2f) * density * scale
    }

    private val btnLaser = RectF()
    private val btnMissile = RectF()
    private val btnMine = RectF()
    private val btnBoost = RectF()
    private val btnLock = RectF()
    private val btnFsd = RectF()

    // Tactical pills (left-top below info box)
    private val btnPwr = RectF()
    private val btnAuto = RectF()
    private val btnAssist = RectF()
    private val btnPurge = RectF()
    private val btnProbe = RectF()
    private val btnSurfBeacon = RectF()
    private val btnSurfExtra = RectF()

    // 6-DoF Vertical Strafe RCS buttons
    private val btnStrafeUp = RectF()
    private val btnStrafeDn = RectF()

    // Section 6: Engineering & Countermeasure Quick Pills
    private val btnSubTarget = RectF()
    private val btnSilent = RectF()
    private val btnChaff = RectF()
    private val btnFlare = RectF()
    private val btnScb = RectF()
    private val btnAfmu = RectF()
    private val btnCloak = RectF()
    private val btnLights = RectF()
    private val btnScoop = RectF()
    private val btnInterior = RectF()
    private val btnFireGroup = RectF()

    // Section 7: Space Combat Weapons, Ordnance, Wingman Squad & Tactical Maneuver Pills
    private val btnWeaponType = RectF()
    private val btnOrdnanceType = RectF()
    private val btnWingCmd = RectF()
    private val btnFlip180 = RectF()
    private val btnBoarding = RectF()
    private val btnScanWake = RectF()

    // Top-right mini buttons
    private val btnCam = RectF()
    private val btnNav = RectF()
    private val btnMap = RectF()
    private val btnQuests = RectF()
    private val btnMining = RectF()
    private val btnScience = RectF()
    private val btnStation = RectF()
    private val btnTraffic = RectF()
    private val btnStory = RectF()
    private val btnGraphics = RectF()
    private val btnAudio = RectF()
    private val btnUiStudio = RectF()
    private val btnProgress = RectF()
    private val btnNetwork = RectF()
    private val btnPerf = RectF()
    private val btnMenu = RectF()

    // Context action button
    private val btnContext = RectF()
    private var contextMode = ContextMode.NONE

    private val touchPointers = TouchPointerTracker()
    private val pointerButtons = HashMap<Int, String>()
    private var lastSnapshot: HudSnapshot? = null

    private enum class ContextMode {
        NONE, DOCK, WARP, WORMHOLE, ORBITAL, SIGNAL, LAND_PLANET, SURFACE_POI, WELD_SHIP, STARPORT, RANSOM, SECTION8, FESTIVAL_RACE, REFUEL_SHIP
    }

    /**
     * (#24) Event-driven repaint.
     *
     * The view used to invalidate itself on a hard-coded 16 ms timer whether or not
     * anything had changed, which meant a full 218-field snapshot allocation plus a
     * complete redraw every frame for a HUD that rarely changes. It now wakes on
     * engine events, and the timer only runs as a slow keep-alive for values that
     * move continuously (speed, hull, heat).
     */
    private val frameInvalidateRunnable = object : Runnable {
        override fun run() {
            // A paused world behind a modal has no moving telemetry. Avoid repeatedly
            // allocating snapshots and competing with dialog input for the engine lock.
            if (!engine.paused && windowVisibility == VISIBLE && isShown) invalidate()
            // 60 ms is imperceptible for bar/telemetry movement and cuts wake-ups by ~4x.
            postDelayed(this, 60L)
        }
    }

    private val eventListener = GameEventBus.Listener { _, _ ->
        // Events may be published by the GL thread; marshal the invalidation safely.
        postInvalidate()
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isFocusable = true
        isClickable = true
        GameEventBus.register(eventListener)
        post(frameInvalidateRunnable)
    }

    private fun accessActions() = linkedMapOf(
        R.id.hud_access_menu to HudAccessAction.MENU,
        R.id.hud_access_map to HudAccessAction.MAP,
        R.id.hud_access_navigation to HudAccessAction.NAVIGATION,
        R.id.hud_access_missions to HudAccessAction.MISSIONS
    )

    private fun dispatchAccessAction(action: HudAccessAction) {
        // Use the same Activity callbacks as touch; do not bypass dialog/lifecycle handling.
        when (action) {
            HudAccessAction.MENU -> callbacks.onMenuClicked()
            HudAccessAction.MAP -> callbacks.onMapClicked()
            HudAccessAction.NAVIGATION -> callbacks.onNavClicked()
            HudAccessAction.MISSIONS -> callbacks.onMissionsClicked()
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        val snapshot = engine.createHudSnapshot()
        info.contentDescription = HudAccessibility.summary(snapshot)
        // On-demand text only: no per-frame announcements of changing speed/FPS.
        accessActions().forEach { (id, action) ->
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(id,
                HudAccessibility.label(action, snapshot.language)))
        }
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(
            AccessibilityNodeInfo.ACTION_CLICK,
            HudAccessibility.label(HudAccessAction.MENU, snapshot.language)))
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val command = if (action == AccessibilityNodeInfo.ACTION_CLICK) HudAccessAction.MENU
            else accessActions()[action]
        if (command != null) {
            dispatchAccessAction(command)
            return true
        }
        return super.performAccessibilityAction(action, arguments)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // Do not intercept modified shortcuts or repeat a dialog-opening key.
        if (event.hasNoModifiers()) {
            val command = when (keyCode) {
                KeyEvent.KEYCODE_M -> HudAccessAction.MENU
                KeyEvent.KEYCODE_G -> HudAccessAction.MAP
                KeyEvent.KEYCODE_N -> HudAccessAction.NAVIGATION
                KeyEvent.KEYCODE_Q -> HudAccessAction.MISSIONS
                else -> null
            }
            if (command != null) {
                if (event.repeatCount == 0) dispatchAccessAction(command)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDetachedFromWindow() {
        // (#86) Without this the view, and through it the activity, could never be collected.
        releaseAllTouchInputs()
        GameEventBus.unregister(eventListener)
        removeCallbacks(frameInvalidateRunnable)
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) {
            releaseAllTouchInputs()
        }
    }

    private fun releaseAllTouchInputs() {
        touchPointers.cancel()
        pointerButtons.clear()
        firstPointerActive = false
        stickPointerId = -1
        throttlePointerId = -1
        lookPointerId = -1
        stickKnobX = stickCenterX
        stickKnobY = stickCenterY
        engine.clearHeldInputs()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        this.w = w.toFloat().coerceAtLeast(100f)
        this.h = h.toFloat().coerceAtLeast(100f)

        val d = density
        stickRadius = min(this.w, this.h) * 0.125f
        stickCenterX = 36f * d + stickRadius + 44f * d
        stickCenterY = this.h - 28f * d - stickRadius
        stickKnobX = stickCenterX
        stickKnobY = stickCenterY

        throttleRect.set(
            14f * d,
            this.h * 0.39f,
            46f * d,
            this.h - 28f * d
        )

        btnPwr.set(12f * d, 114f * d, 114f * d, 140f * d)
        btnAuto.set(120f * d, 114f * d, 204f * d, 140f * d)
        btnAssist.set(210f * d, 114f * d, 272f * d, 140f * d)
        btnPurge.set(12f * d, 146f * d, 86f * d, 170f * d)
        btnProbe.set(92f * d, 146f * d, 166f * d, 170f * d)
        btnSurfBeacon.set(172f * d, 146f * d, 232f * d, 170f * d)
        btnSurfExtra.set(238f * d, 146f * d, 304f * d, 170f * d)

        // Section 6 Tactical Countermeasures & Subsystems Row (left)
        btnSubTarget.set(12f * d, 175f * d, 92f * d, 199f * d)
        btnSilent.set(97f * d, 175f * d, 162f * d, 199f * d)
        btnChaff.set(167f * d, 175f * d, 224f * d, 199f * d)
        btnFlare.set(229f * d, 175f * d, 286f * d, 199f * d)
        btnScb.set(12f * d, 204f * d, 76f * d, 228f * d)
        btnAfmu.set(81f * d, 204f * d, 152f * d, 228f * d)
        btnCloak.set(157f * d, 204f * d, 218f * d, 228f * d)
        btnLights.set(223f * d, 204f * d, 284f * d, 228f * d)

        // Section 7 Combat Arsenal & Tactical Maneuvers Rows (left)
        btnWeaponType.set(12f * d, 233f * d, 102f * d, 257f * d)
        btnOrdnanceType.set(107f * d, 233f * d, 194f * d, 257f * d)
        btnWingCmd.set(199f * d, 233f * d, 268f * d, 257f * d)
        btnFlip180.set(12f * d, 262f * d, 86f * d, 286f * d)
        btnBoarding.set(91f * d, 262f * d, 160f * d, 286f * d)
        btnScanWake.set(165f * d, 262f * d, 236f * d, 286f * d)

        // Section 17 (#829, #833, #828): direct power presets, threat lock, time warp.
        btnSys.set(12f * d, 291f * d, 62f * d, 313f * d)
        btnEng.set(67f * d, 291f * d, 117f * d, 313f * d)
        btnWep.set(122f * d, 291f * d, 172f * d, 313f * d)
        btnThreat.set(177f * d, 291f * d, 240f * d, 313f * d)
        btnWarp.set(245f * d, 291f * d, 305f * d, 313f * d)

        btnStrafeUp.set(52f * d, this.h * 0.42f, 84f * d, this.h * 0.42f + 34f * d)
        btnStrafeDn.set(52f * d, this.h * 0.42f + 42f * d, 84f * d, this.h * 0.42f + 76f * d)

        val btnSize = 58f * d
        val bigSize = 72f * d
        val rightEdge = this.w - 18f * d
        val bottomEdge = this.h - 18f * d

        btnLaser.set(rightEdge - bigSize, bottomEdge - bigSize, rightEdge, bottomEdge)
        btnMine.set(rightEdge - bigSize - 12f * d - btnSize, bottomEdge - btnSize, rightEdge - bigSize - 12f * d, bottomEdge)
        btnMissile.set(rightEdge - btnSize, bottomEdge - bigSize - 12f * d - btnSize, rightEdge, bottomEdge - bigSize - 12f * d)
        btnBoost.set(rightEdge - bigSize - 12f * d - btnSize, bottomEdge - btnSize - 12f * d - btnSize, rightEdge - bigSize - 12f * d, bottomEdge - btnSize - 12f * d)
        btnLock.set(btnMine.left - 12f * d - 54f * d, bottomEdge - 54f * d, btnMine.left - 12f * d, bottomEdge)
        btnFsd.set(btnLock.left, btnLock.top - 12f * d - 54f * d, btnLock.right, btnLock.top - 12f * d)

        val topBtnW = 50f * d
        val topBtnH = 31f * d
        val topY = 12f * d
        btnMenu.set(this.w - 12f * d - topBtnW, topY, this.w - 12f * d, topY + topBtnH)
        btnQuests.set(btnMenu.left - 6f * d - topBtnW, topY, btnMenu.left - 6f * d, topY + topBtnH)
        // Section 10: Advanced Mining dialog button sits beside Missions.
        btnMining.set(btnQuests.left - 6f * d - 62f * d, topY + topBtnH + 5f * d, btnQuests.left - 6f * d, topY + topBtnH + 28f * d)
        btnScience.set(btnMining.left, btnMining.top - 5f * d - 23f * d, btnMining.right, btnMining.top - 5f * d)
        btnStation.set(btnScience.left, btnScience.top - 5f * d - 23f * d, btnScience.right, btnScience.top - 5f * d)
        btnTraffic.set(btnStation.left, btnStation.top - 5f * d - 23f * d, btnStation.right, btnStation.top - 5f * d)
        btnStory.set(btnTraffic.left, btnTraffic.top - 5f * d - 23f * d, btnTraffic.right, btnTraffic.top - 5f * d)
        // Section 15: Graphics & Visual FX dialog button.
        btnGraphics.set(btnStory.left, btnStory.top - 5f * d - 23f * d, btnStory.right, btnStory.top - 5f * d)
        // Section 16: Audio & Music studio button.
        btnAudio.set(btnGraphics.left, btnGraphics.top - 5f * d - 23f * d, btnGraphics.right, btnGraphics.top - 5f * d)
        // Section 17: UI & Controls studio button.
        btnUiStudio.set(btnAudio.left, btnAudio.top - 5f * d - 23f * d, btnAudio.right, btnAudio.top - 5f * d)
        btnProgress.set(btnUiStudio.left, btnUiStudio.top - 5f * d - 23f * d, btnUiStudio.right, btnUiStudio.top - 5f * d)
        btnNetwork.set(btnProgress.left, btnProgress.top - 5f * d - 23f * d, btnProgress.right, btnProgress.top - 5f * d)
        btnPerf.set(btnNetwork.left, btnNetwork.top - 5f * d - 23f * d, btnNetwork.right, btnNetwork.top - 5f * d)
        btnMap.set(btnQuests.left - 6f * d - topBtnW, topY, btnQuests.left - 6f * d, topY + topBtnH)
        btnNav.set(btnMap.left - 6f * d - topBtnW, topY, btnMap.left - 6f * d, topY + topBtnH)
        btnCam.set(btnNav.left - 6f * d - topBtnW, topY, btnNav.left - 6f * d, topY + topBtnH)
        btnInterior.set(btnCam.left - 6f * d - 54f * d, topY, btnCam.left - 6f * d, topY + topBtnH)
        btnScoop.set(btnInterior.left - 6f * d - 54f * d, topY, btnInterior.left - 6f * d, topY + topBtnH)
        btnFireGroup.set(btnCam.left, topY + topBtnH + 5f * d, btnCam.right, topY + topBtnH + 28f * d)

        btnContext.set(
            this.w * 0.5f - 125f * d,
            this.h - 68f * d,
            this.w * 0.5f + 125f * d,
            this.h - 22f * d
        )
    }

    override fun onDraw(canvas: Canvas) {
        sampleFrameDelta()
        applyTextScale()
        val snap = engine.createHudSnapshot()
        lastSnapshot = snap

        // Section 17 (#823): clean HUD hides every overlay except the restore hint.
        if (snap.uiHud.cleanHudActive) {
            drawCleanHudHint(canvas, snap)
            return
        }
        draw3DMarkers(canvas, snap)
        drawOffScreenArrows(canvas, snap)
        drawCrosshairAndCockpit(canvas, snap)
        drawTargetHologram(canvas, snap)
        drawUiTelemetry(canvas, snap)
        drawProgressionStrip(canvas, snap)
        drawNetworkStrip(canvas, snap)
        drawPerformanceOverlay(canvas, snap)
        drawToastFeed(canvas, snap)
        drawTopLeftInfo(canvas, snap)
        drawTacticalPills(canvas, snap)
        drawTopRightStats(canvas, snap)
        draw3DRadar(canvas, snap)
        drawTopButtons(canvas, snap)
        drawStatusBanner(canvas, snap)
        drawContextButton(canvas, snap)
        drawLeftControls(canvas, snap)
        drawRightActionButtons(canvas, snap)
        drawWarpEffectOverlay(canvas, snap)
    }

    private fun draw3DMarkers(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val margin = 28f * d
        for (m in snap.markers) {
            val proj = m.projection
            if (proj.onScreen) {
                val r = if (m.isLocked) 19f * d else 12f * d
                strokePaint.color = m.color
                strokePaint.strokeWidth = if (m.isLocked) 2.5f * d else 1.5f * d
                val x = proj.x
                val y = proj.y
                val len = r * 0.55f
                canvas.drawLine(x - r, y - r, x - r + len, y - r, strokePaint)
                canvas.drawLine(x - r, y - r, x - r, y - r + len, strokePaint)
                canvas.drawLine(x + r, y - r, x + r - len, y - r, strokePaint)
                canvas.drawLine(x + r, y - r, x + r, y - r + len, strokePaint)
                canvas.drawLine(x - r, y + r, x - r + len, y + r, strokePaint)
                canvas.drawLine(x - r, y + r, x - r, y + r - len, strokePaint)
                canvas.drawLine(x + r, y + r, x + r - len, y + r, strokePaint)
                canvas.drawLine(x + r, y + r, x + r, y + r - len, strokePaint)

                subTextPaint.color = m.color
                subTextPaint.textAlign = Paint.Align.CENTER
                canvas.drawText("${m.label} · ${m.formattedDistance}", x, y - r - 6f * d, subTextPaint)

                if (m.hpFraction >= 0f) {
                    val bw = 34f * d
                    val bh = 4f * d
                    canvas.drawRect(x - bw * 0.5f, y + r + 4f * d, x + bw * 0.5f, y + r + 4f * d + bh, barBgPaint)
                    fillPaint.color = m.color
                    canvas.drawRect(
                        x - bw * 0.5f,
                        y + r + 4f * d,
                        x - bw * 0.5f + bw * m.hpFraction,
                        y + r + 4f * d + bh,
                        fillPaint
                    )
                }
            } else if (m.isLocked || m.color == Color.rgb(34, 197, 94) || m.color == Color.rgb(192, 132, 252) || m.color == Color.rgb(245, 158, 11) || m.color == Color.rgb(236, 72, 153)) {
                val dx = proj.x - w * 0.5f
                val dy = proj.y - h * 0.5f
                val ang = atan2(dy, dx)
                val edgeX = (w * 0.5f + cos(ang) * (w * 0.45f)).coerceIn(margin, w - margin)
                val edgeY = (h * 0.5f + sin(ang) * (h * 0.42f)).coerceIn(margin + 40f * d, h - margin)

                fillPaint.color = m.color
                canvas.save()
                canvas.translate(edgeX, edgeY)
                canvas.rotate(Math.toDegrees(ang.toDouble()).toFloat())
                val arrow = Path().apply {
                    moveTo(9f * d, 0f)
                    lineTo(-6f * d, -5f * d)
                    lineTo(-6f * d, 5f * d)
                    close()
                }
                canvas.drawPath(arrow, fillPaint)
                canvas.restore()
            }
        }
        subTextPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawCrosshairAndCockpit(canvas: Canvas, snap: HudSnapshot) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        val d = density
        strokePaint.color = when {
            snap.autopilotActive -> Color.argb(215, 52, 211, 153)
            snap.supercruiseActive -> Color.argb(215, 192, 132, 252)
            else -> Color.argb(175, 56, 189, 248)
        }
        strokePaint.strokeWidth = 1.6f * d
        canvas.drawCircle(cx, cy, 14f * d, strokePaint)
        canvas.drawLine(cx - 24f * d, cy, cx - 10f * d, cy, strokePaint)
        canvas.drawLine(cx + 10f * d, cy, cx + 24f * d, cy, strokePaint)
        canvas.drawLine(cx, cy - 24f * d, cx, cy - 10f * d, strokePaint)
        canvas.drawLine(cx, cy + 10f * d, cx, cy + 24f * d, strokePaint)

        // Cockpit HUD brackets in First-Person mode & Canopy Cracks (#269)
        if (snap.cameraMode == CameraMode.COCKPIT) {
            strokePaint.color = Color.argb(120, 56, 189, 248)
            strokePaint.strokeWidth = 2.2f * d
            canvas.drawLine(w * 0.22f, h * 0.85f, w * 0.30f, h * 0.28f, strokePaint)
            canvas.drawLine(w * 0.78f, h * 0.85f, w * 0.70f, h * 0.28f, strokePaint)
            canvas.drawLine(w * 0.30f, h * 0.28f, w * 0.70f, h * 0.28f, strokePaint)
        }
        if (snap.canopyCracked) {
            strokePaint.color = Color.argb(185, 224, 242, 254)
            strokePaint.strokeWidth = 2.0f * d
            canvas.drawLine(w * 0.25f, h * 0.22f, w * 0.36f, h * 0.44f, strokePaint)
            canvas.drawLine(w * 0.36f, h * 0.44f, w * 0.29f, h * 0.62f, strokePaint)
            canvas.drawLine(w * 0.76f, h * 0.20f, w * 0.64f, h * 0.39f, strokePaint)
            canvas.drawLine(w * 0.64f, h * 0.39f, w * 0.71f, h * 0.56f, strokePaint)
            textPaint.color = Color.rgb(248, 113, 113)
            textPaint.textSize = 11.5f * d
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("⚠ CANOPY BREACH O2: ${snap.canopyOxygenTimer.toInt()}s", w * 0.5f, h * 0.25f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }
        if (snap.rearThreatDist != null) {
            textPaint.color = Color.rgb(239, 68, 68)
            textPaint.textSize = 11.2f * d
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("⚠ REAR THREAT: ${snap.rearThreatDist}", w * 0.5f, h * 0.86f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        if (snap.miningActive) {
            strokePaint.color = Color.rgb(34, 211, 238)
            strokePaint.strokeWidth = 3f * d
            val arcRect = RectF(cx - 24f * d, cy - 24f * d, cx + 24f * d, cy + 24f * d)
            canvas.drawArc(arcRect, -90f, snap.miningProgress * 360f, false, strokePaint)
        }

        // Section 2 (#100): Second-order Ballistic Intercept Lead Indicator Reticle
        val lp = snap.leadProj
        if (lp != null && lp.onScreen) {
            strokePaint.color = Color.rgb(34, 211, 238)
            strokePaint.strokeWidth = 2f * d
            canvas.drawCircle(lp.x, lp.y, 11f * d, strokePaint)
            canvas.drawLine(lp.x - 16f * d, lp.y, lp.x + 16f * d, lp.y, strokePaint)
            canvas.drawLine(lp.x, lp.y - 16f * d, lp.x, lp.y + 16f * d, strokePaint)
            subTextPaint.color = Color.rgb(165, 243, 252)
            subTextPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("LEAD", lp.x, lp.y - 14f * d, subTextPaint)
            subTextPaint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawTopLeftInfo(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val box = RectF(12f * d, 12f * d, 272f * d, 108f * d)
        canvas.drawRoundRect(box, 10f * d, 10f * d, bgPanelPaint)
        borderPaint.color = Color.argb(180, 56, 189, 248)
        canvas.drawRoundRect(box, 10f * d, 10f * d, borderPaint)

        textPaint.color = Color.rgb(56, 189, 248)
        textPaint.textSize = 12f * d
        textPaint.textAlign = Paint.Align.LEFT
        val stars = "★".repeat(snap.dangerLevel.coerceIn(1, 5))
        val titleLine = if (snap.flightDomain != FlightDomain.SPACE && snap.surfacePlanetName != null) {
            "🌍 ${snap.surfacePlanetName} (${String.format("%.2fg", snap.surfaceGravityG)})"
        } else {
            "${snap.systemName} [${snap.spectralClass}] $stars"
        }
        canvas.drawText(titleLine, 20f * d, 30f * d, textPaint)

        subTextPaint.color = Color.rgb(192, 132, 252)
        val domainStr = when (snap.flightDomain) {
            FlightDomain.SPACE -> snap.galCoordLabel
            FlightDomain.ATMOSPHERIC_FLIGHT -> Localization.text(snap.language, "طيران جوي | تحليق سطحي", "ATMOSPHERIC FLIGHT")
            FlightDomain.LANDED_IN_SHIP -> Localization.text(snap.language, "السفينة راسية على السطح", "LANDED ON SURFACE")
            FlightDomain.ROVER -> Localization.text(snap.language, "المركبة البرمائية Rover", "SURFACE ROVER ACTIVE")
            FlightDomain.EVA_FOOT -> Localization.text(snap.language, "مشياً ببدلة الفضاء EVA", "EVA ON FOOT (JETPACK)")
        }
        canvas.drawText(domainStr, 20f * d, 46f * d, subTextPaint)

        textPaint.color = Color.rgb(250, 204, 21)
        textPaint.textSize = 11.6f * d
        canvas.drawText("${Localization.creditsLabel(snap.language)}: ${snap.credits} CR", 20f * d, 63f * d, textPaint)

        subTextPaint.color = Color.rgb(203, 213, 225)
        canvas.drawText(
            "${Localization.levelLabel(snap.language)} ${snap.level}  |  ${Localization.cargoLabel(snap.language)}: ${snap.cargoUsed}/${snap.cargoMax}",
            20f * d,
            79f * d,
            subTextPaint
        )

        val bottomLine = snap.canyonRaceText
            ?: snap.lockedTargetLabel?.let { "⌖ $it" }
            ?: snap.activeNebulaHazard?.let { "☁ $it" }
            ?: snap.activeMissionText?.let { "◈ $it" }
        if (bottomLine != null) {
            subTextPaint.color = if (snap.activeNebulaHazard != null && snap.lockedTargetLabel == null) {
                Color.rgb(103, 232, 249)
            } else {
                Color.rgb(167, 243, 208)
            }
            canvas.drawText(bottomLine, 20f * d, 96f * d, subTextPaint)
        }
    }

    private fun drawTacticalPills(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val pwrColor = when (snap.powerFocus) {
            PowerFocus.BALANCED -> Color.rgb(56, 189, 248)
            PowerFocus.SYS -> Color.rgb(34, 211, 238)
            PowerFocus.ENG -> Color.rgb(250, 204, 21)
            PowerFocus.WEP -> Color.rgb(248, 113, 113)
        }
        fillPaint.color = Color.argb(180, 10, 20, 42)
        canvas.drawRoundRect(btnPwr, 8f * d, 8f * d, fillPaint)
        strokePaint.color = pwrColor
        strokePaint.strokeWidth = 1.6f * d
        canvas.drawRoundRect(btnPwr, 8f * d, 8f * d, strokePaint)
        textPaint.color = pwrColor
        textPaint.textSize = 10.2f * d
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(Localization.btnPowerFocus(snap.language, snap.powerFocus), btnPwr.centerX(), btnPwr.centerY() + 3.5f * d, textPaint)

        fillPaint.color = if (snap.autopilotActive) Color.argb(210, 6, 95, 70) else Color.argb(180, 10, 20, 42)
        canvas.drawRoundRect(btnAuto, 8f * d, 8f * d, fillPaint)
        strokePaint.color = if (snap.autopilotActive) Color.rgb(52, 211, 153) else Color.rgb(100, 116, 139)
        canvas.drawRoundRect(btnAuto, 8f * d, 8f * d, strokePaint)
        textPaint.color = Color.WHITE
        canvas.drawText(Localization.btnAutopilot(snap.language, snap.autopilotActive), btnAuto.centerX(), btnAuto.centerY() + 3.5f * d, textPaint)

        // Flight Assist ON/OFF Pill (#58)
        fillPaint.color = if (snap.flightAssist) Color.argb(180, 10, 20, 42) else Color.argb(210, 124, 45, 18)
        canvas.drawRoundRect(btnAssist, 8f * d, 8f * d, fillPaint)
        strokePaint.color = if (snap.flightAssist) Color.rgb(56, 189, 248) else Color.rgb(251, 146, 60)
        canvas.drawRoundRect(btnAssist, 8f * d, 8f * d, strokePaint)
        textPaint.color = if (snap.flightAssist) Color.WHITE else Color.rgb(253, 186, 116)
        canvas.drawText(Localization.btnFlightAssist(snap.language, snap.flightAssist), btnAssist.centerX(), btnAssist.centerY() + 3.5f * d, textPaint)

        if (snap.flightDomain == FlightDomain.SPACE) {
            // Fuel Purge Decoy/Cooling Pill (#95)
            val purgeReady = snap.purgeCooldown <= 0f && snap.fuel >= 8f
            fillPaint.color = if (purgeReady) Color.argb(190, 153, 27, 27) else Color.argb(150, 30, 41, 59)
            canvas.drawRoundRect(btnPurge, 7f * d, 7f * d, fillPaint)
            strokePaint.color = if (purgeReady) Color.rgb(249, 115, 22) else Color.rgb(71, 85, 105)
            canvas.drawRoundRect(btnPurge, 7f * d, 7f * d, strokePaint)
            textPaint.color = if (purgeReady) Color.WHITE else Color.rgb(148, 163, 184)
            canvas.drawText(Localization.btnPurge(snap.language), btnPurge.centerX(), btnPurge.centerY() + 3.5f * d, textPaint)

            // Staging Recon Probe Pill (#99)
            val probeReady = snap.probeCooldown <= 0f
            fillPaint.color = if (probeReady) Color.argb(190, 14, 116, 144) else Color.argb(150, 30, 41, 59)
            canvas.drawRoundRect(btnProbe, 7f * d, 7f * d, fillPaint)
            strokePaint.color = if (probeReady) Color.rgb(34, 211, 238) else Color.rgb(71, 85, 105)
            canvas.drawRoundRect(btnProbe, 7f * d, 7f * d, strokePaint)
            textPaint.color = if (probeReady) Color.WHITE else Color.rgb(148, 163, 184)
            canvas.drawText(Localization.btnProbe(snap.language), btnProbe.centerX(), btnProbe.centerY() + 3.5f * d, textPaint)

            // Thermal Infrared Scanner Pill (#184)
            fillPaint.color = if (snap.thermalScannerActive) Color.argb(210, 185, 28, 28) else Color.argb(170, 15, 23, 42)
            canvas.drawRoundRect(btnSurfBeacon, 7f * d, 7f * d, fillPaint)
            strokePaint.color = if (snap.thermalScannerActive) Color.rgb(250, 204, 21) else Color.rgb(148, 163, 184)
            canvas.drawRoundRect(btnSurfBeacon, 7f * d, 7f * d, strokePaint)
            textPaint.color = if (snap.thermalScannerActive) Color.rgb(254, 240, 138) else Color.WHITE
            canvas.drawText(Localization.btnThermalIr(snap.language, snap.thermalScannerActive), btnSurfBeacon.centerX(), btnSurfBeacon.centerY() + 3.5f * d, textPaint)

            // Heat Sink Launcher Pill (#237)
            val hsReady = snap.heatSinkCharges > 0
            fillPaint.color = if (hsReady) Color.argb(190, 12, 74, 110) else Color.argb(150, 30, 41, 59)
            canvas.drawRoundRect(btnSurfExtra, 7f * d, 7f * d, fillPaint)
            strokePaint.color = if (hsReady) Color.rgb(103, 232, 249) else Color.rgb(71, 85, 105)
            canvas.drawRoundRect(btnSurfExtra, 7f * d, 7f * d, strokePaint)
            textPaint.color = if (hsReady) Color.rgb(165, 243, 252) else Color.rgb(148, 163, 184)
            canvas.drawText(Localization.btnHeatSink(snap.language, snap.heatSinkCharges), btnSurfExtra.centerX(), btnSurfExtra.centerY() + 3.5f * d, textPaint)
        } else if (snap.flightDomain == FlightDomain.ATMOSPHERIC_FLIGHT) {
            // Landing Gear + Escape Orbit buttons (#101, #108)
            fillPaint.color = if (snap.landingGearDown) Color.argb(210, 21, 128, 61) else Color.argb(180, 15, 23, 42)
            canvas.drawRoundRect(btnPurge, 7f * d, 7f * d, fillPaint)
            strokePaint.color = if (snap.landingGearDown) Color.rgb(74, 222, 128) else Color.rgb(148, 163, 184)
            canvas.drawRoundRect(btnPurge, 7f * d, 7f * d, strokePaint)
            textPaint.color = Color.WHITE
            canvas.drawText(Localization.btnGear(snap.language, snap.landingGearDown), btnPurge.centerX(), btnPurge.centerY() + 3.5f * d, textPaint)

            fillPaint.color = Color.argb(190, 88, 28, 135)
            canvas.drawRoundRect(btnProbe, 7f * d, 7f * d, fillPaint)
            strokePaint.color = Color.rgb(192, 132, 252)
            canvas.drawRoundRect(btnProbe, 7f * d, 7f * d, strokePaint)
            textPaint.color = Color.WHITE
            canvas.drawText(Localization.btnOrbitEscape(snap.language), btnProbe.centerX(), btnProbe.centerY() + 3.5f * d, textPaint)
        } else {
            // Surface Exploration Controls: ROVER, EVA, BEACON, OUTPOST / RECALL (#110, #123, #124, #135, #143)
            fillPaint.color = if (snap.flightDomain == FlightDomain.ROVER) Color.argb(210, 14, 116, 144) else Color.argb(180, 15, 23, 42)
            canvas.drawRoundRect(btnPurge, 7f * d, 7f * d, fillPaint)
            strokePaint.color = Color.rgb(56, 189, 248)
            canvas.drawRoundRect(btnPurge, 7f * d, 7f * d, strokePaint)
            textPaint.color = Color.WHITE
            canvas.drawText(Localization.btnRover(snap.language, snap.roverDeployed), btnPurge.centerX(), btnPurge.centerY() + 3.5f * d, textPaint)

            fillPaint.color = if (snap.flightDomain == FlightDomain.EVA_FOOT) Color.argb(210, 21, 128, 61) else Color.argb(180, 15, 23, 42)
            canvas.drawRoundRect(btnProbe, 7f * d, 7f * d, fillPaint)
            strokePaint.color = Color.rgb(52, 211, 153)
            canvas.drawRoundRect(btnProbe, 7f * d, 7f * d, strokePaint)
            textPaint.color = Color.WHITE
            canvas.drawText(Localization.btnEva(snap.language, snap.flightDomain == FlightDomain.EVA_FOOT), btnProbe.centerX(), btnProbe.centerY() + 3.5f * d, textPaint)

            fillPaint.color = Color.argb(180, 15, 23, 42)
            canvas.drawRoundRect(btnSurfBeacon, 7f * d, 7f * d, fillPaint)
            strokePaint.color = Color.rgb(45, 212, 191)
            canvas.drawRoundRect(btnSurfBeacon, 7f * d, 7f * d, strokePaint)
            textPaint.color = Color.WHITE
            canvas.drawText(Localization.btnBeacon(snap.language), btnSurfBeacon.centerX(), btnSurfBeacon.centerY() + 3.5f * d, textPaint)

            fillPaint.color = if (snap.canRecallShip) Color.argb(200, 180, 83, 9) else Color.argb(180, 15, 23, 42)
            canvas.drawRoundRect(btnSurfExtra, 7f * d, 7f * d, fillPaint)
            strokePaint.color = if (snap.canRecallShip) Color.rgb(251, 191, 36) else Color.rgb(250, 204, 21)
            canvas.drawRoundRect(btnSurfExtra, 7f * d, 7f * d, strokePaint)
            textPaint.color = Color.WHITE
            val extraTxt = if (snap.canRecallShip) Localization.btnRecallShip(snap.language) else Localization.btnOutpost(snap.language)
            canvas.drawText(extraTxt, btnSurfExtra.centerX(), btnSurfExtra.centerY() + 3.5f * d, textPaint)
        }

        // Section 6: Countermeasures, Sub-Target, Silent Running, Cloak & Floodlights
        if (snap.flightDomain == FlightDomain.SPACE) {
            fun drawSec6Pill(rect: RectF, label: String, active: Boolean, accent: Int) {
                fillPaint.color = if (active) Color.argb(205, Color.red(accent) / 2, Color.green(accent) / 2, Color.blue(accent) / 2) else Color.argb(165, 10, 20, 42)
                canvas.drawRoundRect(rect, 6.5f * d, 6.5f * d, fillPaint)
                strokePaint.color = if (active) accent else Color.argb(140, Color.red(accent), Color.green(accent), Color.blue(accent))
                strokePaint.strokeWidth = 1.3f * d
                canvas.drawRoundRect(rect, 6.5f * d, 6.5f * d, strokePaint)
                textPaint.color = Color.WHITE
                textPaint.textSize = 9.2f * d
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(label, rect.centerX(), rect.centerY() + 3.2f * d, textPaint)
            }

            drawSec6Pill(btnSubTarget, Localization.btnSubTarget(snap.language, snap.subTarget), false, Color.rgb(248, 113, 113))
            drawSec6Pill(btnSilent, Localization.btnSilent(snap.language, snap.silentRunning), snap.silentRunning, Color.rgb(56, 189, 248))
            drawSec6Pill(btnChaff, Localization.btnChaff(snap.language, snap.chaffCharges), snap.chaffCharges > 0, Color.rgb(165, 243, 252))
            drawSec6Pill(btnFlare, Localization.btnFlare(snap.language, snap.flareCharges), snap.flareCharges > 0, Color.rgb(251, 146, 60))
            drawSec6Pill(btnScb, Localization.btnScb(snap.language, snap.scbCharges), snap.scbCharges > 0, Color.rgb(34, 211, 238))
            drawSec6Pill(btnAfmu, Localization.btnAfmu(snap.language, snap.afmuCharges), snap.afmuCharges > 0, Color.rgb(52, 211, 153))
            drawSec6Pill(btnCloak, Localization.btnCloak(snap.language, snap.cloakActive), snap.cloakActive, Color.rgb(192, 132, 252))
            drawSec6Pill(btnLights, Localization.btnLights(snap.language, snap.headlightsOn), snap.headlightsOn, Color.rgb(250, 204, 21))

            // Section 7 Tactical Combat Arsenal & Wingman Squadron Controls
            drawSec6Pill(btnWeaponType, Localization.btnWeaponType(snap.language, snap.equippedWeapon), true, Color.rgb(34, 211, 238))
            drawSec6Pill(btnOrdnanceType, Localization.btnOrdnanceType(snap.language, snap.equippedOrdnance, snap), true, Color.rgb(249, 115, 22))
            drawSec6Pill(btnWingCmd, Localization.btnWingCmd(snap.language, snap.wingmanCommand, snap.wingmanSquadCount), snap.wingmanSquadCount > 0, Color.rgb(52, 211, 153))
            drawSec6Pill(btnFlip180, Localization.btnFlip180(snap.language), false, Color.rgb(250, 204, 21))
            drawSec6Pill(btnBoarding, Localization.btnBoarding(snap.language), false, Color.rgb(244, 63, 94))
            drawSec6Pill(btnScanWake, Localization.btnScanWake(snap.language), snap.wakeAnomalyNear, Color.rgb(168, 85, 247))
        }
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawTopRightStats(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val boxRight = w - 12f * d
        val boxLeft = boxRight - 252f * d
        val boxTop = 49f * d
        val boxBottom = 214f * d
        val box = RectF(boxLeft, boxTop, boxRight, boxBottom)
        canvas.drawRoundRect(box, 10f * d, 10f * d, bgPanelPaint)
        canvas.drawRoundRect(box, 10f * d, 10f * d, borderPaint)

        fun drawStatBar(y: Float, label: String, cur: Float, max: Float, color: Int) {
            val barL = boxLeft + 74f * d
            val barR = boxRight - 12f * d
            subTextPaint.color = Color.rgb(226, 232, 240)
            subTextPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(label, boxLeft + 10f * d, y + 9f * d, subTextPaint)
            canvas.drawRoundRect(RectF(barL, y, barR, y + 9.5f * d), 4f * d, 4f * d, barBgPaint)
            fillPaint.color = color
            val frac = (cur / max.coerceAtLeast(1f)).coerceIn(0f, 1f)
            canvas.drawRoundRect(RectF(barL, y, barL + (barR - barL) * frac, y + 9.5f * d), 4f * d, 4f * d, fillPaint)
        }

        drawStatBar(boxTop + 10f * d, Localization.shieldLabel(snap.language), snap.shield, snap.maxShield, Color.rgb(34, 211, 238))
        drawStatBar(boxTop + 26f * d, Localization.hullLabel(snap.language), snap.hull, snap.maxHull, Color.rgb(34, 197, 94))
        drawStatBar(
            boxTop + 42f * d,
            if (snap.scoopingFuel) "☀ ${Localization.fuelLabel(snap.language)}" else Localization.fuelLabel(snap.language),
            snap.fuel,
            snap.maxFuel,
            if (snap.scoopingFuel) Color.rgb(253, 224, 71) else Color.rgb(245, 158, 11)
        )
        if (snap.flightDomain == FlightDomain.EVA_FOOT) {
            drawStatBar(
                boxTop + 58f * d,
                Localization.o2Label(snap.language),
                snap.oxygen,
                snap.maxOxygen,
                if (snap.oxygen < 25f) Color.rgb(239, 68, 68) else Color.rgb(103, 232, 249)
            )
        } else {
            val heatShown = if (snap.flightDomain == FlightDomain.ATMOSPHERIC_FLIGHT && snap.reentryHeat > snap.heat) snap.reentryHeat else snap.heat
            drawStatBar(
                boxTop + 58f * d,
                Localization.heatLabel(snap.language),
                heatShown,
                150f,
                when {
                    heatShown > 100f -> Color.rgb(239, 68, 68)
                    heatShown > 75f -> Color.rgb(249, 115, 22)
                    else -> Color.rgb(56, 189, 248)
                }
            )
        }

        textPaint.color = when {
            snap.supercruiseActive -> Color.rgb(192, 132, 252)
            snap.boosting -> Color.rgb(251, 146, 60)
            else -> Color.WHITE
        }
        textPaint.textSize = 10.8f * d
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(
            "${Localization.speedLabel(snap.language)}: ${snap.speedFormatted}  |  🚀 ${snap.missiles}/${snap.maxMissiles}",
            boxLeft + 10f * d,
            boxTop + 86f * d,
            textPaint
        )

        if (snap.flightDomain != FlightDomain.SPACE) {
            subTextPaint.color = Color.rgb(125, 211, 252)
            canvas.drawText(
                "${Localization.altLabel(snap.language)}: ${snap.altitudeMeters.toInt()} m | V/S: ${snap.verticalSpeedMps.toInt()} m/s",
                boxLeft + 10f * d,
                boxTop + 104f * d,
                subTextPaint
            )
            subTextPaint.color = if (snap.pullUpWarning) Color.rgb(248, 113, 113) else Color.rgb(167, 243, 208)
            canvas.drawText(
                "G: ${String.format("%.2fg", snap.surfaceGravityG)} | Slope: ${snap.terrainSlopeDeg.toInt()}° | ${if (snap.landingGearDown) "GEAR DN" else "GEAR UP"}",
                boxLeft + 10f * d,
                boxTop + 121f * d,
                subTextPaint
            )
        } else {
            // Section 2 Orbital Telemetry: Delta-V, Mass, Oberth, Time Dilation, Periapsis/Apoapsis
            subTextPaint.color = Color.rgb(125, 211, 252)
            val extraInfo = buildString {
                append("${Localization.deltaVLabel(snap.language)}: ${snap.deltaVFormatted} | ${snap.massTons.toInt()}t")
                if (snap.oberthBonusPct > 0) append(" | +${snap.oberthBonusPct}% Ob")
            }
            canvas.drawText(extraInfo, boxLeft + 10f * d, boxTop + 104f * d, subTextPaint)

            val orbitLine = buildString {
                if (snap.periapsisLabel != null) append(snap.periapsisLabel)
                if (snap.apoapsisLabel != null) append(" · ${snap.apoapsisLabel}")
                val radW = if (snap.radiationFluxWatts >= 1000.0) String.format("%.1fkW", snap.radiationFluxWatts / 1000.0) else String.format("%.0fW", snap.radiationFluxWatts)
                append(" | ☀$radW")
                if (snap.fsdSupercharge >= 3.5f) append(" | ⚡FSD 400%")
                if (snap.eclipseShielded) append(" | 🛡ECLIPSE")
                if (snap.timeDilationFactor < 0.99) append(" | τ=${String.format("%.2fx", snap.timeDilationFactor)}")
                if (snap.signalBlackout) append(" | 📡 ${Localization.blackoutTag(snap.language)}")
            }
            if (orbitLine.isNotEmpty()) {
                subTextPaint.color = when {
                    snap.inExclusionZone || snap.signalBlackout -> Color.rgb(248, 113, 113)
                    snap.fsdSupercharge >= 3.5f -> Color.rgb(103, 232, 249)
                    else -> Color.rgb(167, 243, 208)
                }
                canvas.drawText(orbitLine, boxLeft + 10f * d, boxTop + 121f * d, subTextPaint)
            }
            val wattOverload = snap.usedWatts > snap.totalWatts
            subTextPaint.color = if (wattOverload || snap.hullStressPct > 70f || snap.notorietyLevel > 0 || snap.noFireZoneActive) Color.rgb(248, 113, 113) else Color.rgb(148, 163, 184)
            val sec7Status = buildString {
                append("⚡${snap.usedWatts}/${snap.totalWatts}W")
                if (snap.fleetCarrierOwned) append(" ★FC")
                if (snap.killStreak >= 2) append(" 🔥${snap.killStreak}x")
                if (snap.notorietyLevel > 0) append(" ☠N${snap.notorietyLevel}")
                if (snap.noFireZoneActive) append(" [NO-FIRE]")
                if (snap.stationUnderSiege) append(" [SIEGE!]")
                if (snap.fleetBattleActive) append(" [FLEET]")
            }
            canvas.drawText(
                sec7Status,
                boxLeft + 10f * d,
                boxTop + 135f * d,
                subTextPaint
            )

            val fTag = Localization.text(snap.language, snap.controllingFaction.nameAr, snap.controllingFaction.nameEn).take(16)
            val eTag = Localization.text(snap.language, snap.systemEconState.nameAr, snap.systemEconState.nameEn).take(14)
            val sec8Status = buildString {
                append("$fTag · $eTag")
                if (snap.alienLexiconWords > 0) append(" | 📖${snap.alienLexiconWords}")
                if (snap.guardianArtifacts > 0) append(" | ⛩${snap.guardianArtifacts}/5")
                if (snap.hyperdictionActive) append(" | 👽HYPERDICT!")
            }
            subTextPaint.color = if (snap.hyperdictionActive) Color.rgb(248, 113, 113) else snap.controllingFaction.bannerColorInt
            canvas.drawText(
                sec8Status,
                boxLeft + 10f * d,
                boxTop + 148f * d,
                subTextPaint
            )

            // Section 9 (#401-#450): live economy, trade fleet & smuggling telemetry
            val specTag = Localization.text(snap.language, snap.stationSpecialization.nameAr, snap.stationSpecialization.nameEn).take(12)
            val sec9Status = buildString {
                append("${snap.stationSpecialization.icon}$specTag T${snap.stationTechTier} · 🗓${snap.marketDay}")
                if (snap.tradeSkillLevel > 1) append(" · 🤝${snap.tradeSkillLevel}")
                if (snap.fleetShipCount > 0) append(" · 🚚${snap.fleetShipCount}")
                if (snap.stolenLotsCount > 0) append(" · ☠${snap.stolenLotsCount}")
                if (snap.contrabandAboard) append(" · 🚫SMUGGLE")
                if (snap.volatileCargoActive) append(" · ☢${snap.volatileIntegrityPct.toInt()}%")
                if (snap.passengerContractsActive > 0) append(" · 🛏${snap.passengerContractsActive}")
                if (snap.loanDebtTotal > 0) append(" · 🏦${snap.loanDebtTotal}")
                if (snap.wearAlertActive) append(" · ⚠WEAR")
            }
            subTextPaint.color = when {
                snap.contrabandAboard || snap.wearAlertActive || snap.volatileIntegrityPct < 40f -> Color.rgb(248, 113, 113)
                snap.fleetShipCount > 0 -> Color.rgb(52, 211, 153)
                else -> Color.rgb(250, 204, 21)
            }
            canvas.drawText(
                sec9Status,
                boxLeft + 10f * d,
                boxTop + 161f * d,
                subTextPaint
            )
            if (snap.nearGiantHaulerName != null || snap.strandedShipNearby) {
                val alert = snap.nearGiantHaulerName?.let {
                    "🚢 " + Localization.text(snap.language, "قافلة عملاقة قريبة", "Giant convoy nearby")
                } ?: "⛽ " + Localization.text(snap.language, "سفينة منقطعة تحتاج وقوداً", "Stranded ship needs fuel")
                subTextPaint.color = Color.rgb(125, 211, 252)
                canvas.drawText(alert, boxLeft + 10f * d, boxTop + 174f * d, subTextPaint)
            }
        }
    }

    private fun draw3DRadar(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val cx = w * 0.5f
        val cy = 54f * d
        val rx = 56f * d
        val ry = 32f * d

        fillPaint.color = Color.argb(165, 6, 15, 34)
        canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), fillPaint)
        borderPaint.color = Color.argb(190, 34, 211, 238)
        canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), borderPaint)
        canvas.drawOval(RectF(cx - rx * 0.5f, cy - ry * 0.5f, cx + rx * 0.5f, cy + ry * 0.5f), dashedPaint)
        canvas.drawLine(cx - rx, cy, cx + rx, cy, dashedPaint)
        canvas.drawLine(cx, cy - ry, cx, cy + ry, dashedPaint)

        for (b in snap.radarBlips) {
            val bx = cx + b.dx * rx * 0.92f
            val baseBy = cy + b.dz * ry * 0.92f
            val elevY = baseBy - b.dy * 16f * d
            strokePaint.color = Color.argb(130, Color.red(b.color), Color.green(b.color), Color.blue(b.color))
            strokePaint.strokeWidth = 1f * d
            canvas.drawLine(bx, baseBy, bx, elevY, strokePaint)
            fillPaint.color = b.color
            canvas.drawCircle(bx, elevY, b.size * 0.65f * d, fillPaint)
        }

        fillPaint.color = Color.WHITE
        canvas.drawCircle(cx, cy, 2.8f * d, fillPaint)
    }

    private fun drawTopButtons(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        fun drawMiniBtn(rect: RectF, label: String, active: Boolean = false) {
            fillPaint.color = if (active) Color.argb(210, 14, 116, 144) else Color.argb(180, 15, 23, 42)
            canvas.drawRoundRect(rect, 7f * d, 7f * d, fillPaint)
            canvas.drawRoundRect(rect, 7f * d, 7f * d, borderPaint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 10f * d
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(label, rect.centerX(), rect.centerY() + 4f * d, textPaint)
        }

        drawMiniBtn(btnScoop, Localization.btnScoop(snap.language, snap.cargoScoopOpen), snap.cargoScoopOpen)
        drawMiniBtn(btnInterior, Localization.btnInterior(snap.language, snap.inShipInterior), snap.inShipInterior)
        drawMiniBtn(btnFireGroup, Localization.btnFireGroup(snap.fireGroup), snap.fireGroup.ordinal == 1)
        drawMiniBtn(btnCam, Localization.btnCamera(snap.language))
        drawMiniBtn(btnNav, Localization.btnNav(snap.language))
        drawMiniBtn(btnMap, Localization.btnMap(snap.language))
        drawMiniBtn(btnQuests, Localization.btnMissions(snap.language))
        drawMiniBtn(btnMining, Localization.btnMiningDialog(snap.language), snap.miningHeatPct > 80f)
        drawMiniBtn(btnScience, Localization.btnScienceDialog(snap.language), snap.radiationDanger)
        drawMiniBtn(btnStation, Localization.btnStationDialog(snap.language), snap.stationHud.stationEmergencyActive)
        drawMiniBtn(btnTraffic, Localization.btnTrafficDialog(snap.language), snap.trafficHud.nearVesselHostile)
        drawMiniBtn(btnStory, Localization.btnStoryDialog(snap.language), snap.storyHud.crisisActive)
        drawMiniBtn(btnGraphics, Localization.btnGraphicsDialog(snap.language), snap.graphicsHud.hyperspaceActive)
        drawMiniBtn(btnAudio, Localization.btnAudioDialog(snap.language), snap.audioHud.proximityAlert)
        drawMiniBtn(btnUiStudio, Localization.btnUiDialog(snap.language), snap.uiHud.helpVisible)
        drawMiniBtn(btnProgress, Localization.btnProgressDialog(snap.language), snap.progressionHud.eliteReached)
        drawMiniBtn(btnNetwork, Localization.btnNetworkDialog(snap.language), snap.networkHud.online)
        drawMiniBtn(btnPerf, Localization.btnPerfDialog(snap.language), snap.perfHud.telemetryOverlay)
        drawMiniBtn(btnMenu, Localization.btnPause(snap.language))
        // Section 17 quick-action row
        drawMiniBtn(btnSys, Localization.text(snap.language, "أنظمة", "SYS"), snap.uiHud.powerPreset == com.lotm.spaceodyssey.game.PowerPreset.SYS)
        drawMiniBtn(btnEng, Localization.text(snap.language, "محركات", "ENG"), snap.uiHud.powerPreset == com.lotm.spaceodyssey.game.PowerPreset.ENG)
        drawMiniBtn(btnWep, Localization.text(snap.language, "أسلحة", "WEP"), snap.uiHud.powerPreset == com.lotm.spaceodyssey.game.PowerPreset.WEP)
        drawMiniBtn(btnThreat, Localization.text(snap.language, "تهديد", "THREAT"), snap.uiHud.nearestHostileName != null)
        drawMiniBtn(btnWarp, Localization.text(snap.language, "زمن ×${snap.uiHud.timeWarpFactor}", "WARP ×${snap.uiHud.timeWarpFactor}"), snap.uiHud.timeWarpFactor > 1)
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawStatusBanner(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val msg = snap.statusBanner ?: if (snap.hyperdictionActive) {
            Localization.text(snap.language, "⚠ اعتراض قفز فضائي مجهول! قف في وضع الاستعداد", "⚠ ALIEN HYPERDICTION IN PROGRESS!")
        } else return

        textPaint.textSize = 12.2f * d
        val tw = textPaint.measureText(msg) + 34f * d
        val rect = RectF(w * 0.5f - tw * 0.5f, 96f * d, w * 0.5f + tw * 0.5f, 126f * d)
        fillPaint.color = Color.argb(200, 15, 23, 42)
        canvas.drawRoundRect(rect, 8f * d, 8f * d, fillPaint)
        borderPaint.color = if (snap.heat >= 86f || snap.activeHazardWarning != null) Color.rgb(239, 68, 68) else Color.rgb(250, 204, 21)
        canvas.drawRoundRect(rect, 8f * d, 8f * d, borderPaint)
        borderPaint.color = Color.argb(200, 34, 211, 238)
        textPaint.color = Color.rgb(254, 240, 138)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(msg, w * 0.5f, 116f * d, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawContextButton(canvas: Canvas, snap: HudSnapshot) {
        val label: String?
        val color: Int
        when {
            snap.canWeldShip -> {
                contextMode = ContextMode.WELD_SHIP
                label = Localization.btnWeldShip(snap.language)
                color = Color.rgb(34, 211, 238)
            }
            snap.pirateDemandActive -> {
                contextMode = ContextMode.RANSOM
                label = Localization.btnRansom(snap.language)
                color = Color.rgb(250, 204, 21)
            }
            snap.nearSurfacePoiLabel != null -> {
                contextMode = ContextMode.SURFACE_POI
                label = "${Localization.btnSurfaceInteract(snap.language)}: ${snap.nearSurfacePoiLabel}"
                color = Color.rgb(250, 204, 21)
            }
            snap.nearStarportService -> {
                contextMode = ContextMode.STARPORT
                label = Localization.btnStarportService(snap.language)
                color = Color.rgb(34, 197, 94)
            }
            snap.nearStationName != null -> {
                contextMode = ContextMode.DOCK
                if (engine.canDockAtCurrentStation()) {
                    label = "${Localization.btnDock(snap.language)}: ${snap.nearStationName}"
                    color = Color.rgb(34, 197, 94)
                } else {
                    label = Localization.btnQuarantineLocked(snap.language)
                    color = Color.rgb(239, 68, 68)
                }
            }
            snap.strandedShipNearby && snap.flightDomain == FlightDomain.SPACE -> {
                contextMode = ContextMode.REFUEL_SHIP
                label = "⛽ " + Localization.text(snap.language, "إنقاذ سفينة منقطعة", "REFUEL STRANDED SHIP")
                color = Color.rgb(249, 115, 22)
            }
            snap.nearEntityInteractLabel != null -> {
                contextMode = ContextMode.SECTION8
                label = snap.nearEntityInteractLabel
                color = Color.rgb(45, 212, 191)
            }
            snap.nearWarpGateName != null -> {
                contextMode = ContextMode.WARP
                label = "${Localization.btnWarp(snap.language)}: ${snap.nearWarpGateName}"
                color = Color.rgb(168, 85, 247)
            }
            snap.nearWormholeName != null -> {
                contextMode = ContextMode.WORMHOLE
                label = "${Localization.btnWormhole(snap.language)}: ${snap.nearWormholeName}"
                color = Color.rgb(236, 72, 153)
            }
            snap.nearSignalName != null -> {
                contextMode = ContextMode.SIGNAL
                label = "${Localization.btnSalvageSignal(snap.language)}: ${snap.nearSignalName}"
                color = Color.rgb(245, 158, 11)
            }
            snap.nearOrbitalCanHarvest && snap.nearOrbitalPlanetName != null -> {
                contextMode = ContextMode.ORBITAL
                label = "${Localization.btnOrbitalHarvest(snap.language)} (${snap.nearOrbitalPlanetName})"
                color = Color.rgb(56, 189, 248)
            }
            snap.nearOrbitalPlanetName != null -> {
                contextMode = ContextMode.LAND_PLANET
                label = "${Localization.btnLandPlanet(snap.language)}: ${snap.nearOrbitalPlanetName}"
                color = Color.rgb(52, 211, 153)
            }
            snap.festivalRaceAvailable -> {
                contextMode = ContextMode.FESTIVAL_RACE
                label = Localization.btnFestivalRace(snap.language)
                color = Color.rgb(250, 204, 21)
            }
            else -> {
                contextMode = ContextMode.NONE
                return
            }
        }

        val d = density
        fillPaint.color = Color.argb(220, Color.red(color) / 4, Color.green(color) / 4, Color.blue(color) / 4)
        canvas.drawRoundRect(btnContext, 12f * d, 12f * d, fillPaint)
        strokePaint.color = color
        strokePaint.strokeWidth = 2.2f * d
        canvas.drawRoundRect(btnContext, 12f * d, 12f * d, strokePaint)
        textPaint.color = Color.WHITE
        textPaint.textSize = 12f * d
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, btnContext.centerX(), btnContext.centerY() + 5f * d, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawLeftControls(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        canvas.drawRoundRect(throttleRect, 8f * d, 8f * d, bgPanelPaint)
        canvas.drawRoundRect(throttleRect, 8f * d, 8f * d, borderPaint)
        val normThrottle = ((snap.throttle + 0.3f) / 1.3f).coerceIn(0f, 1f)
        val fillTop = throttleRect.bottom - throttleRect.height() * normThrottle
        fillPaint.color = if (snap.throttle >= 0f) Color.argb(210, 34, 211, 238) else Color.argb(210, 245, 158, 11)
        canvas.drawRoundRect(
            RectF(throttleRect.left + 3f * d, fillTop, throttleRect.right - 3f * d, throttleRect.bottom - 3f * d),
            5f * d, 5f * d, fillPaint
        )
        subTextPaint.color = Color.WHITE
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("THR", throttleRect.centerX(), throttleRect.top - 5f * d, subTextPaint)

        fillPaint.color = Color.argb(95, 15, 23, 42)
        canvas.drawCircle(stickCenterX, stickCenterY, stickRadius, fillPaint)
        strokePaint.color = Color.argb(175, 56, 189, 248)
        strokePaint.strokeWidth = 2f * d
        canvas.drawCircle(stickCenterX, stickCenterY, stickRadius, strokePaint)

        fillPaint.color = Color.argb(200, 56, 189, 248)
        canvas.drawCircle(stickKnobX, stickKnobY, stickRadius * 0.38f, fillPaint)

        // 6-DoF Vertical Strafe RCS buttons (#59)
        fun drawRcsStrafe(rect: RectF, label: String, active: Boolean) {
            fillPaint.color = if (active) Color.argb(210, 14, 116, 144) else Color.argb(170, 15, 23, 42)
            canvas.drawRoundRect(rect, 7f * d, 7f * d, fillPaint)
            canvas.drawRoundRect(rect, 7f * d, 7f * d, borderPaint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 12f * d
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(label, rect.centerX(), rect.centerY() + 4.5f * d, textPaint)
        }
        drawRcsStrafe(btnStrafeUp, Localization.btnRcsUp(), engine.strafeY > 0.1f)
        drawRcsStrafe(btnStrafeDn, Localization.btnRcsDown(), engine.strafeY < -0.1f)
        textPaint.textAlign = Paint.Align.LEFT
        subTextPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawRightActionButtons(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        fun drawRoundBtn(rect: RectF, label: String, accent: Int, active: Boolean) {
            fillPaint.color = if (active) {
                Color.argb(210, Color.red(accent), Color.green(accent), Color.blue(accent))
            } else {
                Color.argb(155, 10, 20, 42)
            }
            canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() * 0.5f, fillPaint)
            strokePaint.color = accent
            strokePaint.strokeWidth = 2.2f * d
            canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() * 0.5f, strokePaint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 10f * d
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(label, rect.centerX(), rect.centerY() + 4f * d, textPaint)
        }

        drawRoundBtn(btnLaser, Localization.btnFireLaser(snap.language), Color.rgb(34, 211, 238), engine.fireLaserHeld)
        drawRoundBtn(btnMine, Localization.btnMineScan(snap.language), Color.rgb(52, 211, 153), engine.mineScanHeld)
        drawRoundBtn(btnMissile, Localization.btnOrdnanceType(snap.language, snap.equippedOrdnance, snap), Color.rgb(249, 115, 22), false)
        drawRoundBtn(btnBoost, Localization.btnBoost(snap.language), Color.rgb(250, 204, 21), engine.boostHeld)
        drawRoundBtn(btnLock, Localization.btnLockTarget(snap.language), Color.rgb(248, 113, 113), false)
        drawRoundBtn(btnFsd, Localization.btnSupercruise(snap.language, snap.supercruiseActive), Color.rgb(192, 132, 252), snap.supercruiseActive)
        textPaint.textAlign = Paint.Align.LEFT
    }

    /** Section 17 (#812): coloured off-screen direction arrows. */
    private fun drawOffScreenArrows(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val ui = snap.uiHud
        if (ui.offScreenArrows <= 0) return
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = min(w, h) * 0.34f
        var i = 0
        for (arrow in engine.player.offScreenArrows) {
            if (i >= 4) break
            i++
            val ang = arrow.angleRad
            val ax = cx + cos(ang) * radius
            val ay = cy + sin(ang) * radius
            val col = if (arrow.isHostile) Color.rgb(248, 113, 113) else Color.rgb(74, 222, 128)
            fillPaint.color = col
            val path = Path()
            val dirX = cos(ang)
            val dirY = sin(ang)
            val perpX = -dirY
            val perpY = dirX
            val tip = 13f * d
            path.moveTo(ax + dirX * tip, ay + dirY * tip)
            path.lineTo(ax - dirX * 5f * d + perpX * 7f * d, ay - dirY * 5f * d + perpY * 7f * d)
            path.lineTo(ax - dirX * 5f * d - perpX * 7f * d, ay - dirY * 5f * d - perpY * 7f * d)
            path.close()
            canvas.drawPath(path, fillPaint)
            if (i == 1) {
                subTextPaint.color = col
                subTextPaint.textAlign = Paint.Align.CENTER
                val tx = (cx + dirX * (radius + 34f * d)).coerceIn(48f * d, w - 48f * d)
                val ty = (cy + dirY * (radius + 30f * d)).coerceIn(48f * d, h - 30f * d)
                canvas.drawText("${arrow.label} ${arrow.distanceLabel}", tx, ty, subTextPaint)
                subTextPaint.textAlign = Paint.Align.LEFT
            }
        }
    }

    /** Section 17 (#824): non-intrusive toast feed in the corner. */
    private fun drawToastFeed(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val toasts = engine.player.toasts.filter { it.alive }
        if (toasts.isEmpty()) return
        var y = h * 0.30f
        for (t in toasts.takeLast(4)) {
            val alpha = (t.alpha * 210).toInt().coerceIn(0, 210)
            val colour = when (t.severity) {
                "WARN" -> Color.argb(alpha, 250, 204, 21)
                "CRIT" -> Color.argb(alpha, 248, 113, 113)
                else -> Color.argb(alpha, 125, 211, 252)
            }
            fillPaint.color = Color.argb((alpha * 0.55f).toInt(), 6, 15, 34)
            val rect = RectF(w * 0.42f, y - 13f * d, w - 10f * d, y + 5f * d)
            canvas.drawRoundRect(rect, 6f * d, 6f * d, fillPaint)
            subTextPaint.color = colour
            subTextPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("${t.icon} ${Localization.text(snap.language, t.textAr, t.textEn)}", rect.right - 8f * d, y, subTextPaint)
            y += 22f * d
        }
        subTextPaint.textAlign = Paint.Align.LEFT
    }

    /** Section 17 (#832, #835, #837, #839, #843): flight telemetry strip. */
    private fun drawUiTelemetry(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val ui = snap.uiHud
        if (ui.cleanHudActive) return
        var y = h * 0.20f
        val x = w - 12f * d
        subTextPaint.textAlign = Paint.Align.RIGHT
        subTextPaint.color = Color.rgb(125, 211, 252)
        ui.etaLabel?.let { label ->
            canvas.drawText("ETA $label", x, y, subTextPaint)
            y += 14f * d
        }
        if (ui.timeWarpFactor > 1) {
            subTextPaint.color = Color.rgb(250, 204, 21)
            canvas.drawText("×${ui.timeWarpFactor} TIME WARP", x, y, subTextPaint)
            y += 14f * d
        }
        // Per-weapon heat bars (#835)
        var hx = w - 12f * d
        for (wp in engine.player.weaponHeats) {
            val barW = 34f * d
            val barH = 4f * d
            fillPaint.color = Color.argb(150, 15, 23, 42)
            canvas.drawRect(hx - barW, y, hx, y + barH, fillPaint)
            fillPaint.color = when {
                wp.heatPct > 90f -> Color.rgb(248, 113, 113)
                wp.heatPct > 65f -> Color.rgb(250, 204, 21)
                else -> Color.rgb(52, 211, 153)
            }
            canvas.drawRect(hx - barW, y, hx - barW + barW * (wp.heatPct / 100f), y + barH, fillPaint)
            hx -= barW + 4f * d
        }
        y += 10f * d
        // Missile / resource icons (#837)
        subTextPaint.color = if (ui.missilesLow) Color.rgb(248, 113, 113) else Color.rgb(148, 163, 184)
        canvas.drawText("🚀 ${ui.missilesLeft}  ❄ ${engine.player.heatSinkCharges}  🤖 ${engine.player.limpetsOwned}", x, y, subTextPaint)
        y += 14f * d
        if (ui.cargoWarning) {
            subTextPaint.color = Color.rgb(250, 204, 21)
            canvas.drawText("📦 ${ui.cargoFillPct.toInt()}% FULL", x, y, subTextPaint)
        }
        subTextPaint.textAlign = Paint.Align.LEFT
        subTextPaint.color = Color.rgb(148, 163, 184)
    }

    /** Section 17 (#805, #827): locked target hologram card. */
    private fun drawTargetHologram(canvas: Canvas, snap: HudSnapshot) {
        val d = density
        val holo = engine.player.targetHologram
        if (holo.targetId == null || holo.targetName.isEmpty()) return
        val boxW = 116f * d
        val boxH = 62f * d
        val left = 10f * d
        val top = h * 0.30f
        fillPaint.color = Color.argb(150, 6, 15, 34)
        borderPaint.color = when {
            holo.inLaserRange -> Color.argb(210, 74, 222, 128)
            holo.inMissileRange -> Color.argb(210, 250, 204, 21)
            else -> Color.argb(200, 248, 113, 113)
        }
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 7f * d, 7f * d, fillPaint)
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), 7f * d, 7f * d, borderPaint)
        subTextPaint.color = Color.WHITE
        canvas.drawText(holo.targetName.take(16), left + 6f * d, top + 13f * d, subTextPaint)
        // Rotating wireframe diamond
        val cxp = left + boxW - 22f * d
        val cyp = top + 26f * d
        val r = 13f * d
        val path = Path()
        for (k in 0 until 8) {
            val ang = holo.rotationRad + k * (Math.PI / 4).toFloat()
            val px = cxp + cos(ang) * r
            val py = cyp + sin(ang) * r * 0.6f
            if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        strokePaint.color = Color.argb(220, 34, 211, 238)
        strokePaint.strokeWidth = 1.2f * d
        canvas.drawPath(path, strokePaint)
        // Hull & shield bars
        fillPaint.color = Color.rgb(15, 23, 42)
        canvas.drawRect(left + 6f * d, top + 20f * d, left + boxW - 44f * d, top + 25f * d, fillPaint)
        fillPaint.color = Color.rgb(248, 113, 113)
        canvas.drawRect(left + 6f * d, top + 20f * d, left + 6f * d + (boxW - 50f * d) * holo.hullPct / 100f, top + 25f * d, fillPaint)
        fillPaint.color = Color.rgb(15, 23, 42)
        canvas.drawRect(left + 6f * d, top + 28f * d, left + boxW - 44f * d, top + 33f * d, fillPaint)
        fillPaint.color = Color.rgb(56, 189, 248)
        canvas.drawRect(left + 6f * d, top + 28f * d, left + 6f * d + (boxW - 50f * d) * holo.shieldPct / 100f, top + 33f * d, fillPaint)
        subTextPaint.color = Color.rgb(148, 163, 184)
        canvas.drawText("${holo.disabledSystems} sys off", left + 6f * d, top + 44f * d, subTextPaint)
        canvas.drawText(String.format("%.1f km", holo.distanceMeters / 1000.0), left + 6f * d, top + 56f * d, subTextPaint)
    }

    /** Section 17 (#823): hide everything when the clean-HUD toggle is active. */
    private fun drawCleanHudHint(canvas: Canvas, snap: HudSnapshot) {
        if (!snap.uiHud.cleanHudActive) return
        val d = density
        subTextPaint.color = Color.argb(140, 148, 163, 184)
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            Localization.text(snap.language, "واجهة نظيفة — المس لإعادة العرض", "Clean HUD — tap to restore"),
            w * 0.5f, h - 16f * d, subTextPaint
        )
        subTextPaint.textAlign = Paint.Align.LEFT
    }

    /** Section 18 (#851-#900): rank, karma, achievement and crew telemetry strip. */
    private fun drawProgressionStrip(canvas: Canvas, snap: HudSnapshot) {
        val prg = snap.progressionHud
        val d = density
        val left = 12f * d
        val top = 74f * d
        subTextPaint.textAlign = Paint.Align.LEFT
        subTextPaint.color = Color.argb(220, 250, 204, 21)
        val rankLine = Localization.text(
            snap.language,
            "رتبة ${prg.combatRank ?: "-"} · نقاط ${prg.skillPoints} · إنجازات ${prg.achievementsUnlocked}/${prg.achievementsTotal}",
            "${prg.combatRank ?: "-"} rank · ${prg.skillPoints} pts · ${prg.achievementsUnlocked}/${prg.achievementsTotal} trophies"
        )
        canvas.drawText(rankLine, left, top, subTextPaint)

        var y = top + 13f * d
        subTextPaint.color = Color.argb(200, 148, 163, 184)
        val modeLabel = when (prg.progressionMode) {
            ProgressionMode.STANDARD -> Localization.text(snap.language, "قياسي", "Standard")
            ProgressionMode.IRONMAN -> Localization.text(snap.language, "حياة واحدة", "Ironman")
            ProgressionMode.SANDBOX -> Localization.text(snap.language, "حرية", "Sandbox")
            ProgressionMode.NEW_GAME_PLUS -> Localization.text(snap.language, "عميق +", "Deep Core+")
        }
        val karmaLine = Localization.text(
            snap.language,
            "كارما ${prg.karma} · $modeLabel · تهديد ${prg.threatLevel} · كوديكس ${prg.codexCompletionPct.toInt()}%",
            "Karma ${prg.karma} · $modeLabel · threat ${prg.threatLevel} · codex ${prg.codexCompletionPct.toInt()}%"
        )
        canvas.drawText(karmaLine, left, y, subTextPaint)

        y += 13f * d
        if (prg.crewAboard > 0) {
            subTextPaint.color = Color.argb(190, 56, 189, 248)
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "طاقم ${prg.crewAboard} · مهارة ${prg.crewAvgSkill} · ${prg.crewSalaryPerDay} CR/يوم",
                    "Crew ${prg.crewAboard} · skill ${prg.crewAvgSkill} · ${prg.crewSalaryPerDay} CR/day"
                ),
                left, y, subTextPaint
            )
            y += 13f * d
        }

        // Ability cooldown arc bottom-left above the context button.
        val ab = prg.activeAbility
        val cx = w * 0.5f - 150f * d
        val cy = h - 96f * d
        if (ab != null) {
            arcPaint.style = Paint.Style.STROKE
            arcPaint.strokeWidth = 2.4f * d
            arcPaint.color = Color.argb(90, 148, 163, 184)
            canvas.drawCircle(cx, cy, 13f * d, arcPaint)
            arcPaint.color = if (prg.abilityReady) Color.argb(235, 52, 211, 153) else Color.argb(210, 251, 191, 36)
            canvas.drawArc(
                cx - 13f * d, cy - 13f * d, cx + 13f * d, cy + 13f * d,
                -90f, (prg.abilityCooldownPct / 100f * 360f).coerceIn(0f, 360f), false, arcPaint
            )
            subTextPaint.color = Color.argb(225, 226, 232, 240)
            subTextPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("⚡", cx, cy + 4f * d, subTextPaint)
            subTextPaint.textAlign = Paint.Align.LEFT
        }

        // Title / prestige badge line.
        if (prg.equippedTitle != null || prg.prestigeLevel > 0) {
            subTextPaint.color = Color.argb(200, 232, 121, 249)
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "«${prg.equippedTitle ?: "-"}» · برستيج ${prg.prestigeLevel} · سلسلة ${prg.ironStreak}",
                    "\"${prg.equippedTitle ?: "-"}\" · prestige ${prg.prestigeLevel} · streak ${prg.ironStreak}"
                ),
                w - 12f * d, 26f * d, subTextPaint
            )
        }
    }

    /** Section 19 (#901-#950): session, wing and social telemetry strip + wing radar blips. */
    /** (#228) Bearing → unit vector, quantised to 2° so the cache stays small. */
    private val bearingCache = HashMap<Int, Pair<Float, Float>>()

    private fun blipUnitVector(bearingDeg: Float): Pair<Float, Float> {
        val bucket = ((bearingDeg % 360f + 360f) % 360f / 2f).toInt()
        return bearingCache.getOrPut(bucket) {
            val rad = Math.toRadians(bucket * 2.0)
            kotlin.math.cos(rad).toFloat() to kotlin.math.sin(rad).toFloat()
        }
    }

    private fun drawNetworkStrip(canvas: Canvas, snap: HudSnapshot) {
        val net = snap.networkHud
        val d = density
        val right = w - 12f * d
        val top = h - 150f * d
        subTextPaint.textAlign = Paint.Align.RIGHT
        subTextPaint.color = if (net.online) Color.argb(230, 56, 189, 248) else Color.argb(170, 148, 163, 184)
        val session = when (net.privacy) {
            SessionPrivacy.SOLO -> Localization.text(snap.language, "فردي", "Solo")
            SessionPrivacy.FRIENDS -> Localization.text(snap.language, "أصدقاء", "Friends")
            SessionPrivacy.SQUADRON -> Localization.text(snap.language, "كتيبة", "Squadron")
            SessionPrivacy.OPEN -> Localization.text(snap.language, "مفتوح", "Open")
        }
        canvas.drawText(
            Localization.text(
                snap.language,
                "محاكاة محلية · $session · سرب ${net.pilotsInWing}/${net.wingSize} · لا قياس شبكة",
                "Local simulation · $session · wing ${net.pilotsInWing}/${net.wingSize} · no network measurement"
            ),
            right, top, subTextPaint
        )
        var y = top + 12f * d
        subTextPaint.color = Color.argb(200, 148, 163, 184)
        if (net.squadronTag != null) {
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "[${net.squadronTag}] أعضاء محليون فقط${if (net.carrierOwned) " · حاملة" else ""}",
                    "[${net.squadronTag}] local members only${if (net.carrierOwned) " · carrier" else ""}"
                ),
                right, y, subTextPaint
            )
            y += 12f * d
        }
        if (net.wingMissionName != null) {
            subTextPaint.color = Color.argb(220, 250, 204, 21)
            canvas.drawText("${net.wingMissionName} ${net.wingMissionPct.toInt()}%", right, y, subTextPaint)
            y += 12f * d
        }
        if (net.communityGoalName != null) {
            subTextPaint.color = Color.argb(210, 52, 211, 153)
            canvas.drawText(
                "${net.communityGoalName} ${net.communityGoalPct.toInt()}%",
                right, y, subTextPaint
            )
            y += 12f * d
        }
        if (net.chatUnread > 0 || net.voiceActive) {
            subTextPaint.color = if (net.voiceActive) Color.argb(225, 232, 121, 249) else Color.argb(200, 226, 232, 240)
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "💬 ${net.chatUnread}${if (net.voiceActive) " · 🎙 ${net.voiceTalking}" else ""}${if (net.ghostBeaconsNearby > 0) " · 👻 ${net.ghostBeaconsNearby}" else ""}",
                    "💬 ${net.chatUnread}${if (net.voiceActive) " · 🎙 ${net.voiceTalking}" else ""}${if (net.ghostBeaconsNearby > 0) " · 👻 ${net.ghostBeaconsNearby}" else ""}"
                ),
                right, y, subTextPaint
            )
        }
        subTextPaint.textAlign = Paint.Align.LEFT

        // (#949) Wingmates drawn in friendly blue around the radar ring.
        if (net.wingBlips.isNotEmpty()) {
            val cx = w * 0.5f + 118f * d
            val cy = h * 0.5f
            val radius = 46f * d
            fillPaint.color = Color.argb(70, 14, 116, 144)
            canvas.drawCircle(cx, cy, radius + 8f * d, fillPaint)
            // (#228) Bearing trig used to be recomputed for every wingmate every frame.
            // Bearings only change when the radar data changes, so the unit vectors are
            // cached per bearing and reused across frames.
            for (blip in net.wingBlips) {
                val unit = blipUnitVector(blip.bearingDeg)
                val r = radius * (blip.distanceMeters / 3_000f).coerceIn(0.25f, 1f)
                val bx = cx + unit.first * r
                val by = cy + unit.second * r
                fillPaint.color = if (blip.voiceActive) Color.argb(240, 232, 121, 249) else Color.argb(235, 56, 189, 248)
                // Role has a shape cue independent of friendly/voice colors.
                when (WingMarkerPolicy.shape(blip.isLeader)) {
                    WingMarkerShape.SQUARE -> canvas.drawRect(bx - 4.2f * d, by - 4.2f * d,
                        bx + 4.2f * d, by + 4.2f * d, fillPaint)
                    WingMarkerShape.CIRCLE -> canvas.drawCircle(bx, by, 3.2f * d, fillPaint)
                }
                if (blip.isLeader) {
                    arcPaint.style = Paint.Style.STROKE
                    arcPaint.strokeWidth = 1.2f * d
                    arcPaint.color = Color.argb(180, 125, 211, 252)
                    canvas.drawCircle(bx, by, 7f * d, arcPaint)
                }
                subTextPaint.color = Color.argb(210, 147, 197, 253)
                // (#233) 7.5sp was below the legibility floor and is what made callsigns
                // unreadable; the label now respects the shared minimum.
                subTextPaint.textSize = HudTextCache.legibleSp(9.5f) * d
                subTextPaint.textAlign = Paint.Align.CENTER
                // (#238) A long callsign is truncated instead of overlapping neighbours.
                val label = HudTextCache.fit(subTextPaint, blip.callsign, 40f * d)
                canvas.drawText(label, bx, by - 6f * d, subTextPaint)
            }
            subTextPaint.textSize = HudTextCache.legibleSp(10f) * d
            subTextPaint.textAlign = Paint.Align.LEFT
        }
    }

    /** Section 20 (#951-#1000): live performance, thermal and loading telemetry overlay. */
    private fun drawPerformanceOverlay(canvas: Canvas, snap: HudSnapshot) {
        val perf = snap.perfHud
        val d = density
        val showCompact = perf.telemetryOverlay || perf.loadingActive || perf.autoPaused || perf.thermalLevel >= 2
        if (!showCompact) return
        val left = 12f * d
        val top = h * 0.5f - 60f * d
        subTextPaint.textAlign = Paint.Align.LEFT
        var y = top
        if (perf.loadingActive) {
            subTextPaint.color = Color.argb(235, 56, 189, 248)
            canvas.drawText(
                Localization.text(snap.language, "⏳ تحميل ${perf.loadingPct.toInt()}% — ${perf.loadingTip ?: ""}", "⏳ Loading ${perf.loadingPct.toInt()}% — ${perf.loadingTip ?: ""}"),
                left, y, subTextPaint
            )
            fillPaint.color = Color.argb(120, 15, 23, 42)
            canvas.drawRoundRect(left, y + 4f * d, left + 180f * d, y + 9f * d, 3f * d, 3f * d, fillPaint)
            fillPaint.color = Color.argb(230, 56, 189, 248)
            canvas.drawRoundRect(left, y + 4f * d, left + 180f * d * (perf.loadingPct / 100f), y + 9f * d, 3f * d, 3f * d, fillPaint)
            y += 18f * d
        }
        if (perf.autoPaused) {
            subTextPaint.color = Color.argb(240, 251, 191, 36)
            canvas.drawText(
                Localization.text(snap.language, "⏸ إيقاف تلقائي: ${perf.autoPauseReason ?: ""}", "⏸ Auto-paused: ${perf.autoPauseReason ?: ""}"),
                left, y, subTextPaint
            )
            y += 14f * d
        }
        if (perf.thermalLevel >= 2) {
            subTextPaint.color = Color.argb(235, 248, 113, 113)
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "🌡 ${perf.thermalLabel ?: ""} — كثافة بصرية -${perf.thermalDensityPct.toInt()}%",
                    "🌡 ${perf.thermalLabel ?: ""} — density -${perf.thermalDensityPct.toInt()}%"
                ),
                left, y, subTextPaint
            )
            y += 14f * d
        }
        // (#104, #111, #136, #137) Physics and device state, shown when the overlay is on
        // or when something is genuinely wrong (high g, radiation, FSD cooldown).
        val showPhysics = perf.telemetryOverlay || perf.gForceBand >= 2 ||
            perf.radiationDosePct > 40f || perf.fsdCooldownRemaining > 0f
        if (showPhysics) {
            val bandColor = when (perf.gForceBand) {
                3 -> Color.argb(240, 248, 113, 113)
                2 -> Color.argb(235, 251, 191, 36)
                else -> Color.argb(215, 148, 163, 184)
            }
            subTextPaint.color = bandColor
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "⚖ ${String.format("%.1f", perf.gForce)}g · ☢ ${perf.radiationDosePct.toInt()}% · 🧭 FSD ${String.format("%.0f", perf.fsdCooldownRemaining)}s · 🔋 ${perf.batteryPct}%${if (perf.batteryCharging) "⚡" else ""}",
                    "⚖ ${String.format("%.1f", perf.gForce)}g · ☢ ${perf.radiationDosePct.toInt()}% · 🧭 FSD ${String.format("%.0f", perf.fsdCooldownRemaining)}s · 🔋 ${perf.batteryPct}%${if (perf.batteryCharging) "⚡" else ""}"
                ),
                left, y, subTextPaint
            )
            y += 14f * d
        }
        if (perf.telemetryOverlay) {
            subTextPaint.color = Color.argb(225, 226, 232, 240)
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "📊 ${perf.fps.toInt()} fps · ${String.format("%.1f", perf.frameTimeMs)}ms · ذاكرة ${perf.memoryUsedMb.toInt()}MB (${perf.memoryPct.toInt()}%)",
                    "📊 ${perf.fps.toInt()} fps · ${String.format("%.1f", perf.frameTimeMs)}ms · ${perf.memoryUsedMb.toInt()}MB (${perf.memoryPct.toInt()}%)"
                ),
                left, y, subTextPaint
            )
            y += 13f * d
            subTextPaint.color = Color.argb(200, 148, 163, 184)
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "🎯 ${perf.drawCalls} استدعاء · ${perf.triangles / 1000}K مثلث · LOD${perf.lodActiveTier} · اقتراع ${perf.frustumCulledPct.toInt()}%",
                    "🎯 ${perf.drawCalls} calls · ${perf.triangles / 1000}K tris · LOD${perf.lodActiveTier} · culled ${perf.frustumCulledPct.toInt()}%"
                ),
                left, y, subTextPaint
            )
            y += 13f * d
            canvas.drawText(
                Localization.text(
                    snap.language,
                    "🧠 ${perf.textureFormat} ${perf.vramUsedMb.toInt()}MB (-${perf.vramSavedPct.toInt()}%) · صفر-GC ${perf.zeroGcPct.toInt()}% · ${perf.physicsSteps} خطوة",
                    "🧠 ${perf.textureFormat} ${perf.vramUsedMb.toInt()}MB (-${perf.vramSavedPct.toInt()}%) · zero-GC ${perf.zeroGcPct.toInt()}% · ${perf.physicsSteps} steps"
                ),
                left, y, subTextPaint
            )
        }
    }

    private fun drawWarpEffectOverlay(canvas: Canvas, snap: HudSnapshot) {
        if (snap.warpTimer <= 0f) return
        val intensity = ((1.4f - snap.warpTimer) / 1.4f).coerceIn(0f, 1f)
        val alpha = (intensity * intensity * 165).toInt().coerceIn(0, 210)
        canvas.drawColor(Color.argb(alpha, 165, 243, 252))
    }

    /** (#191) Measures the real frame duration so pointer deltas can be made per-second. */
    private fun sampleFrameDelta() {
        val now = System.nanoTime()
        if (lastFrameNanos != 0L) {
            frameDtSec = ((now - lastFrameNanos) * 1e-9f).coerceIn(1f / 240f, 0.25f)
        }
        lastFrameNanos = now
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        // Cancellation applies to the entire gesture, even with zero pointers.
        if (action == MotionEvent.ACTION_CANCEL) {
            releaseAllTouchInputs()
            return true
        }
        if (event.pointerCount <= 0 || event.actionIndex !in 0 until event.pointerCount) return true
        if (action == MotionEvent.ACTION_DOWN) releaseAllTouchInputs()
        val idx = event.actionIndex
        val pid = event.getPointerId(idx)

        // (#166) A second pointer landing on top of the first, inside the same control, is
        // the same press reported twice — the classic ghost touch that fired two commands.
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            val x = event.getX(idx)
            val y = event.getY(idx)
            if (firstPointerActive && NavigationSystem.isGhostTouch(
                    firstPointerX, firstPointerY, x, y, resources.displayMetrics.densityDpi.toFloat()
                )
            ) {
                suppressedGhostTouches += 1
                return true
            }
        }
        if (action == MotionEvent.ACTION_DOWN) {
            firstPointerX = event.getX(idx)
            firstPointerY = event.getY(idx)
            firstPointerActive = true
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            firstPointerActive = false
        }

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (touchPointers.down(pid)) handlePointerDown(pid, event.getX(idx), event.getY(idx))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val movingId = event.getPointerId(i)
                    if (touchPointers.contains(movingId)) handlePointerMove(movingId, event.getX(i), event.getY(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (touchPointers.up(pid)) handlePointerUp(pid)
            }
        }
        return true
    }

    /**
     * (#167) Every HUD command button used to fire on `ACTION_DOWN` with no debounce, so a
     * two-finger gesture could run two commands in the same millisecond. Button commands
     * are now rate-limited per button id.
     */
    private fun commandAllowed(buttonId: String): Boolean {
        val now = lastSnapshot?.simTimeSec ?: 0f
        val last = lastCommandFireSec[buttonId] ?: -100f
        if (!NavigationSystem.mayFireCommand(now, last)) {
            debouncedPresses += 1
            return false
        }
        lastCommandFireSec[buttonId] = now
        return true
    }

    private fun handlePointerDown(pid: Int, x: Float, y: Float) {
        when {
            btnScoop.contains(x, y) -> { engine.toggleCargoScoop(); return }
            btnInterior.contains(x, y) -> {
                if (lastSnapshot?.inShipInterior == true && (lastSnapshot?.interiorRoomIdx ?: 0) < 2) {
                    engine.stepInteriorRoom(1)
                } else {
                    engine.toggleShipInterior()
                }
                return
            }
            btnFireGroup.contains(x, y) -> { engine.toggleFireGroup(); return }
            btnCam.contains(x, y) -> { engine.toggleCameraMode(); return }
            btnNav.contains(x, y) -> { callbacks.onNavClicked(); return }
            btnMap.contains(x, y) -> { callbacks.onMapClicked(); return }
            btnQuests.contains(x, y) -> { callbacks.onMissionsClicked(); return }
            btnMining.contains(x, y) -> { callbacks.onMiningClicked(); return }
            btnScience.contains(x, y) -> { callbacks.onScienceClicked(); return }
            btnStation.contains(x, y) -> { callbacks.onStationClicked(); return }
            btnTraffic.contains(x, y) -> { callbacks.onTrafficClicked(); return }
            btnStory.contains(x, y) -> { callbacks.onStoryClicked(); return }
            btnGraphics.contains(x, y) -> { callbacks.onGraphicsClicked(); return }
            btnAudio.contains(x, y) -> { callbacks.onAudioClicked(); return }
            btnUiStudio.contains(x, y) -> { callbacks.onUiStudioClicked(); return }
            btnProgress.contains(x, y) -> { callbacks.onProgressClicked(); return }
            btnNetwork.contains(x, y) -> { callbacks.onNetworkClicked(); return }
            btnPerf.contains(x, y) -> { callbacks.onPerfClicked(); return }
            btnMenu.contains(x, y) -> { callbacks.onMenuClicked(); return }
            btnSys.contains(x, y) -> { engine.setPowerPreset(com.lotm.spaceodyssey.game.PowerPreset.SYS); return }
            btnEng.contains(x, y) -> { engine.setPowerPreset(com.lotm.spaceodyssey.game.PowerPreset.ENG); return }
            btnWep.contains(x, y) -> { engine.setPowerPreset(com.lotm.spaceodyssey.game.PowerPreset.WEP); return }
            btnThreat.contains(x, y) -> { engine.targetHighestThreat(); return }
            btnWarp.contains(x, y) -> {
                val next = when (engine.player.timeWarpFactor) {
                    1 -> 2
                    2 -> 4
                    else -> 1
                }
                engine.setTimeWarp(next)
                return
            }
            btnPwr.contains(x, y) -> { engine.cyclePowerFocus(); return }
            btnAuto.contains(x, y) -> { engine.toggleAutopilot(); return }
            btnAssist.contains(x, y) -> { engine.toggleFlightAssist(); return }
            btnSubTarget.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.cycleSubTarget(); return }
            btnSilent.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.toggleSilentRunning(); return }
            btnChaff.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.launchChaff(); return }
            btnFlare.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.launchFlare(); return }
            btnScb.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.activateShieldCellBank(); return }
            btnAfmu.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.activateAfmuRepair(); return }
            btnCloak.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.toggleCloakingDevice(); return }
            btnLights.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.toggleHeadlights(); return }
            btnWeaponType.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.cycleWeaponType(); return }
            btnOrdnanceType.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.cycleOrdnanceType(); return }
            btnWingCmd.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.cycleWingmanCommand(); return }
            btnFlip180.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.performBoostFlip180(); return }
            btnBoarding.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.launchBoardingPod(); return }
            btnScanWake.contains(x, y) && lastSnapshot?.flightDomain == FlightDomain.SPACE -> { engine.scanHighWake(); return }
            btnPurge.contains(x, y) -> {
                when (lastSnapshot?.flightDomain) {
                    FlightDomain.SPACE, null -> engine.triggerFuelPurge()
                    FlightDomain.ATMOSPHERIC_FLIGHT -> engine.toggleLandingGear()
                    else -> engine.deployOrDockRover()
                }
                return
            }
            btnProbe.contains(x, y) -> {
                when (lastSnapshot?.flightDomain) {
                    FlightDomain.SPACE, null -> engine.launchStagingProbe()
                    FlightDomain.ATMOSPHERIC_FLIGHT -> engine.returnToSpaceFromAtmosphere()
                    else -> engine.toggleEvaOnFoot()
                }
                return
            }
            btnSurfBeacon.contains(x, y) -> {
                if (lastSnapshot?.flightDomain == FlightDomain.SPACE || lastSnapshot?.flightDomain == null) {
                    engine.toggleThermalScanner()
                    return
                } else if (lastSnapshot?.flightDomain != FlightDomain.ATMOSPHERIC_FLIGHT) {
                    engine.placeSurfaceBeacon()
                    return
                }
            }
            btnSurfExtra.contains(x, y) -> {
                if (lastSnapshot?.flightDomain == FlightDomain.SPACE || lastSnapshot?.flightDomain == null) {
                    engine.launchHeatSink()
                    return
                } else if (lastSnapshot?.flightDomain != FlightDomain.ATMOSPHERIC_FLIGHT) {
                    if (lastSnapshot?.canRecallShip == true) {
                        engine.recallShipToRover()
                    } else {
                        engine.buildSurfaceOutpost()
                    }
                    return
                }
            }
            btnStrafeUp.contains(x, y) -> {
                pointerButtons[pid] = "strafe_up"
                engine.strafeY = 1f
                return
            }
            btnStrafeDn.contains(x, y) -> {
                pointerButtons[pid] = "strafe_dn"
                engine.strafeY = -1f
                return
            }
            contextMode != ContextMode.NONE && btnContext.contains(x, y) -> {
                when (contextMode) {
                    ContextMode.DOCK -> callbacks.onDockClicked()
                    ContextMode.WARP -> {
                        val target = lastSnapshot?.nearWarpTargetIndex ?: -1
                        if (target >= 0) engine.triggerWarpToStorySystem(target)
                    }
                    ContextMode.WORMHOLE -> {
                        engine.enterNearestWormhole()
                    }
                    ContextMode.SIGNAL -> engine.salvageNearestSignal()
                    ContextMode.ORBITAL -> engine.harvestOrbitalAnomaly()
                    ContextMode.LAND_PLANET -> engine.enterNearestLandableSurface()
                    ContextMode.SURFACE_POI -> engine.interactNearestSurfacePoi()
                    ContextMode.WELD_SHIP -> engine.weldShipHullOnSurface()
                    ContextMode.STARPORT -> callbacks.onDockClicked()
                    ContextMode.RANSOM -> { engine.acceptPirateSurrender() }
                    ContextMode.SECTION8 -> { engine.interactWithNearestSection8Entity() }
                    ContextMode.FESTIVAL_RACE -> { engine.startFestivalRace() }
                    ContextMode.REFUEL_SHIP -> { engine.rescueStrandedShip() }
                    ContextMode.NONE -> Unit
                }
                return
            }
            btnLaser.contains(x, y) -> {
                pointerButtons[pid] = "laser"
                engine.fireLaserHeld = true
                // (#172) The first press of a held control now has a tactile confirmation.
                engine.fireHaptic(com.lotm.spaceodyssey.game.HapticPattern.LASER_IMPACT)
                return
            }
            btnMine.contains(x, y) -> {
                pointerButtons[pid] = "mine"
                engine.mineScanHeld = true
                if (lastSnapshot?.flightDomain != FlightDomain.SPACE) {
                    engine.interactNearestSurfacePoi()
                }
                return
            }
            btnBoost.contains(x, y) -> {
                pointerButtons[pid] = "boost"
                engine.boostHeld = true
                engine.fireHaptic(com.lotm.spaceodyssey.game.HapticPattern.MISSILE)
                return
            }
            btnMissile.contains(x, y) -> {
                if (commandAllowed("missile")) {
                    engine.fireMissile()
                    engine.fireHaptic(com.lotm.spaceodyssey.game.HapticPattern.MISSILE)
                }
                return
            }
            btnLock.contains(x, y) -> {
                engine.cycleLockTarget()
                return
            }
            btnFsd.contains(x, y) -> {
                engine.toggleSupercruise()
                return
            }
        }

        val expandedThrottle = RectF(throttleRect.left - 18f, throttleRect.top - 16f, throttleRect.right + 18f, throttleRect.bottom + 16f)
        if (expandedThrottle.contains(x, y) && throttlePointerId == -1) {
            throttlePointerId = pid
            updateThrottleFromY(y)
            return
        }

        if (x < w * 0.44f && stickPointerId == -1) {
            val dStick = hypot(x - stickCenterX, y - stickCenterY)
            if (dStick <= stickRadius * 2.1f) {
                stickPointerId = pid
                updateStickFromXY(x, y)
                return
            }
        }

        if (lastSnapshot?.uiHud?.cleanHudActive == true) {
            engine.toggleCleanHud()
            return
        }
        // Section 17 (#816): double-tap style tap-lock on the world centre region.
        if (hypot(x - w * 0.5f, y - h * 0.45f) < min(w, h) * 0.18f && x > w * 0.44f) {
            tapLockCooldown -= 1
            if (tapLockCooldown <= 0) {
                tapLockCooldown = 12
                engine.tapToLock(x, y)
                return
            }
        }
        if (lookPointerId == -1) {
            lookPointerId = pid
            lastLookX = x
            lastLookY = y
        }
    }

    private fun handlePointerMove(pid: Int, x: Float, y: Float) {
        when (pid) {
            throttlePointerId -> updateThrottleFromY(y)
            stickPointerId -> updateStickFromXY(x, y)
            lookPointerId -> {
                val dx = x - lastLookX
                val dy = y - lastLookY
                lastLookX = x
                lastLookY = y
                // (#191) Convert the finger displacement into a rotation *rate* and let
                // the engine integrate it with the real frame time. Applying the raw pixel
                // delta per frame made the same drag turn twice as far at 120 fps.
                val sens = 0.0038f
                val rateYaw = if (frameDtSec > 0f) (-dx * sens / frameDtSec) else 0f
                val ratePitch = if (frameDtSec > 0f) (-dy * sens / frameDtSec) else 0f
                val limitedYaw = NavigationSystem.rotationForFrame(rateYaw, frameDtSec)
                val limitedPitch = NavigationSystem.rotationForFrame(ratePitch, frameDtSec)
                engine.addLookDelta(-limitedYaw, -limitedPitch)
            }
        }
    }

    private fun handlePointerUp(pid: Int) {
        when (pointerButtons.remove(pid)) {
            "laser" -> engine.fireLaserHeld = false
            "mine" -> engine.mineScanHeld = false
            "boost" -> engine.boostHeld = false
            "strafe_up", "strafe_dn" -> engine.strafeY = 0f
            else -> Unit
        }
        if (pid == throttlePointerId) throttlePointerId = -1
        if (pid == stickPointerId) {
            stickPointerId = -1
            stickKnobX = stickCenterX
            stickKnobY = stickCenterY
            engine.stickX = 0f
            engine.stickY = 0f
        }
        if (pid == lookPointerId) lookPointerId = -1
    }

    private fun updateThrottleFromY(y: Float) {
        val norm = ((throttleRect.bottom - y) / throttleRect.height()).coerceIn(0f, 1f)
        engine.throttle = -0.3f + norm * 1.3f
    }

    private fun updateStickFromXY(x: Float, y: Float) {
        var dx = x - stickCenterX
        var dy = y - stickCenterY
        val dist = hypot(dx, dy)
        if (dist > stickRadius) {
            dx = dx / dist * stickRadius
            dy = dy / dist * stickRadius
        }
        stickKnobX = stickCenterX + dx
        stickKnobY = stickCenterY + dy
        engine.stickX = (dx / stickRadius).coerceIn(-1f, 1f)
        engine.stickY = (-dy / stickRadius).coerceIn(-1f, 1f)
    }
}
