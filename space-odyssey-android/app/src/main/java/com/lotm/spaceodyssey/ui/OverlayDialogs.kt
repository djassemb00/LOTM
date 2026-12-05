package com.lotm.spaceodyssey.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.ViewTreeObserver
import com.lotm.spaceodyssey.R
import com.lotm.spaceodyssey.game.DialogPalette
import com.lotm.spaceodyssey.game.DialogTextPolicy
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.lotm.spaceodyssey.audio.MusicMood
import com.lotm.spaceodyssey.game.ColorblindMode
import com.lotm.spaceodyssey.game.ControlScheme
import com.lotm.spaceodyssey.game.EngineLog
import com.lotm.spaceodyssey.game.GraphicsBackend
import com.lotm.spaceodyssey.game.HapticPattern
import com.lotm.spaceodyssey.game.RenderQualityTier
import com.lotm.spaceodyssey.game.CrewRole
import com.lotm.spaceodyssey.game.ProgressionMode
import com.lotm.spaceodyssey.game.RankTrack
import com.lotm.spaceodyssey.game.SkillBranch
import com.lotm.spaceodyssey.game.StarterPack
import com.lotm.spaceodyssey.game.PowerPreset
import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.OrbitalMechanics
import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.game.AlienHybridModule
import com.lotm.spaceodyssey.game.ArmorComposite
import com.lotm.spaceodyssey.game.AuctionLot
import com.lotm.spaceodyssey.game.CargoCondition
import com.lotm.spaceodyssey.game.ConsumableType
import com.lotm.spaceodyssey.game.CraftingRecipe
import com.lotm.spaceodyssey.game.HaulContract
import com.lotm.spaceodyssey.game.OreGrade
import com.lotm.spaceodyssey.game.MiningLaserType
import com.lotm.spaceodyssey.game.PlayerModuleKind
import com.lotm.spaceodyssey.game.MegastructureKind
import com.lotm.spaceodyssey.game.StationConcourse
import com.lotm.spaceodyssey.game.PassengerContract
import com.lotm.spaceodyssey.game.RareGood
import com.lotm.spaceodyssey.game.ResourceType
import com.lotm.spaceodyssey.game.ShipBlueprint
import com.lotm.spaceodyssey.game.StationSpecialization
import com.lotm.spaceodyssey.game.StockSector
import com.lotm.spaceodyssey.game.EngineerSpecialist
import com.lotm.spaceodyssey.game.FactionStandingTier
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.GovernmentType
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.Localization
import com.lotm.spaceodyssey.game.MajorFaction
import com.lotm.spaceodyssey.game.NpcRole
import com.lotm.spaceodyssey.game.ProceduralGalaxy
import com.lotm.spaceodyssey.game.ShieldClass
import com.lotm.spaceodyssey.game.ShipHullType
import com.lotm.spaceodyssey.game.ShipPaintJob
import com.lotm.spaceodyssey.game.SpaceEntityKind
import com.lotm.spaceodyssey.game.StarKind
import com.lotm.spaceodyssey.game.StarMegastructureType
import com.lotm.spaceodyssey.game.StarSummary
import com.lotm.spaceodyssey.game.SupernovaShellType
import com.lotm.spaceodyssey.game.SystemEconState
import com.lotm.spaceodyssey.game.SystemLawLevel
import com.lotm.spaceodyssey.game.ThrusterColor
import com.lotm.spaceodyssey.game.UpgradeType
import com.lotm.spaceodyssey.game.WeaponMountMode
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

object OverlayDialogs {

    private fun sciFiCardBg(fill: Int = 0xFF0F172A.toInt(), stroke: Int = 0xFF22D3EE.toInt()): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = 18f
            setStroke(2, stroke)
        }
    }

    private data class TextBaseline(val sp: Float, val extra: Float, val spacing: Float)

    /** Apply only to native text descendants, never canvas geometry or system dialog chrome. */
    private fun withDialogText(root: View, engine: GameEngine): View {
        fun apply(view: View) {
            if (view is TextView) {
                val baseline = (view.getTag(R.id.dialog_text_baseline) as? TextBaseline)
                    ?: TextBaseline(if (android.os.Build.VERSION.SDK_INT >= 34)
                        TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, view.textSize, view.resources.displayMetrics)
                        else view.textSize / view.resources.displayMetrics.scaledDensity,
                        view.lineSpacingExtra, view.lineSpacingMultiplier).also {
                        view.setTag(R.id.dialog_text_baseline, it)
                    }
                val sp = DialogTextPolicy.sizeSp(baseline.sp, engine.player.textScalePreset,
                    engine.player.accessibility.largeTextEnabled)
                val wantedPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp,
                    view.resources.displayMetrics)
                if (kotlin.math.abs(view.textSize - wantedPx) > 0.1f) {
                    view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
                }
                val spacing = maxOf(baseline.spacing, engine.player.textScalePreset.lineSpacingMult)
                if (view.lineSpacingMultiplier != spacing) view.setLineSpacing(baseline.extra, spacing)
            }
            if (view is ViewGroup) for (i in 0 until view.childCount) apply(view.getChildAt(i))
        }
        apply(root)
        // Rebuilt rows and changed presets are updated without multiplying an already-scaled size.
        val listener = ViewTreeObserver.OnGlobalLayoutListener { apply(root) }
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                if (v.viewTreeObserver.isAlive) v.viewTreeObserver.removeOnGlobalLayoutListener(listener)
                v.removeOnAttachStateChangeListener(this)
            }
        })
        return root
    }

    private fun makeButton(
        ctx: Context,
        text: String,
        bgColor: Int = DialogPalette.buttonBackground,
        textColor: Int = DialogPalette.buttonText,
        enabled: Boolean = true,
        onClick: () -> Unit
    ): Button {
        return Button(ctx).apply {
            this.text = text // Native Button exposes its visible text as its accessible name.
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            isFocusable = true
            val minTargetPx = kotlin.math.ceil(48.0 * resources.displayMetrics.density).toInt()
            minWidth = minTargetPx
            minHeight = minTargetPx
            setTextColor(if (enabled) textColor else 0xFF64748B.toInt())
            textSize = 11.5f
            isAllCaps = false
            isEnabled = enabled
            background = sciFiCardBg(
                fill = if (enabled) bgColor else 0xFF1E293B.toInt(),
                stroke = if (enabled) 0xFF38BDF8.toInt() else 0xFF334155.toInt()
            )
            setPadding(20, 10, 20, 10)
            setOnClickListener { onClick() }
        }
    }

    private fun makeText(
        ctx: Context,
        str: String,
        sizeSp: Float = 13.5f,
        color: Int = Color.WHITE,
        bold: Boolean = false
    ): TextView {
        return TextView(ctx).apply {
            text = str
            textSize = sizeSp
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    }

    /**
     * Interactive 100,000 Light-Year Milky Way Galaxy Spiral Map Canvas
     */
    private class GalaxyMapCanvasView(
        ctx: Context,
        private val engine: GameEngine,
        private val onSectorSelected: (Vec3d) -> Unit
    ) : View(ctx) {

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(4, 8, 22) }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.5f * resources.displayMetrics.density
        }

        var cursorGalLy: Vec3d = engine.currentSystem().galPosLy

        private val armPoints = ArrayList<Triple<Float, Float, Int>>().apply {
            val rMax = AstronomicalUnits.GALAXY_RADIUS_LY
            for (arm in 0 until 4) {
                for (step in 1..95) {
                    val frac = step / 95f
                    val r = 2_500.0 + frac * (rMax - 3_500.0)
                    val angle = ln((r / 3_500.0).coerceAtLeast(1.0)) * 2.4 + arm * (Math.PI * 0.5)
                    val spread = ((step * 37) % 19 - 9) * 0.045
                    val x = (cos(angle + spread) * r / rMax).toFloat()
                    val z = (sin(angle + spread) * r / rMax).toFloat()
                    val c = if (r < 10_000.0) Color.argb(145, 253, 224, 71) else Color.argb(115, 56, 189, 248)
                    add(Triple(x, z, c))
                }
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w * 0.5f
            val cy = h * 0.5f
            val radiusPx = (minOf(w, h) * 0.44f).coerceAtLeast(30f)

            canvas.drawRect(0f, 0f, w, h, bgPaint)

            strokePaint.color = Color.argb(65, 148, 163, 184)
            canvas.drawCircle(cx, cy, radiusPx * 0.5f, strokePaint)
            canvas.drawCircle(cx, cy, radiusPx, strokePaint)

            // Sagittarius A* Supermassive Black Hole core glow
            dotPaint.color = Color.argb(90, 249, 115, 22)
            canvas.drawCircle(cx, cy, radiusPx * 0.14f, dotPaint)
            dotPaint.color = Color.BLACK
            canvas.drawCircle(cx, cy, 5f, dotPaint)

            for ((nx, nz, col) in armPoints) {
                dotPaint.color = col
                canvas.drawCircle(cx + nx * radiusPx, cy + nz * radiusPx, 2.3f, dotPaint)
            }

            val rMax = AstronomicalUnits.GALAXY_RADIUS_LY.toFloat()
            for (s in engine.storySystems) {
                val sx = cx + (s.galPosLy.x.toFloat() / rMax) * radiusPx
                val sy = cy + (s.galPosLy.z.toFloat() / rMax) * radiusPx
                // Faction sphere of influence aura (#351, #396)
                val fc = s.controllingFaction.bannerColorInt
                dotPaint.color = Color.argb(42, Color.red(fc), Color.green(fc), Color.blue(fc))
                canvas.drawCircle(sx, sy, 22f, dotPaint)
                strokePaint.color = Color.argb(120, Color.red(fc), Color.green(fc), Color.blue(fc))
                canvas.drawCircle(sx, sy, 22f, strokePaint)
                dotPaint.color = if (s.starKind == StarKind.BLACK_HOLE) Color.rgb(249, 115, 22) else fc
                canvas.drawCircle(sx, sy, 5.5f, dotPaint)
            }

            val cur = engine.currentSystem().galPosLy
            val px = cx + (cur.x.toFloat() / rMax) * radiusPx
            val py = cy + (cur.z.toFloat() / rMax) * radiusPx
            strokePaint.color = Color.rgb(34, 197, 94)
            canvas.drawCircle(px, py, 9f, strokePaint)

            val selX = cx + (cursorGalLy.x.toFloat() / rMax) * radiusPx
            val selY = cy + (cursorGalLy.z.toFloat() / rMax) * radiusPx
            strokePaint.color = Color.rgb(34, 211, 238)
            canvas.drawCircle(selX, selY, 12f, strokePaint)

            canvas.drawText("100,000 ly (~100B Stars)", 12f, h - 10f, labelPaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_UP) {
                val w = width.toFloat()
                val h = height.toFloat()
                val cx = w * 0.5f
                val cy = h * 0.5f
                val radiusPx = (minOf(w, h) * 0.44f).coerceAtLeast(30f)
                val nx = ((event.x - cx) / radiusPx).coerceIn(-0.96f, 0.96f)
                val nz = ((event.y - cy) / radiusPx).coerceIn(-0.96f, 0.96f)
                val rMax = AstronomicalUnits.GALAXY_RADIUS_LY
                cursorGalLy = Vec3d(nx * rMax, 0.0, nz * rMax)
                invalidate()
                if (event.action == MotionEvent.ACTION_UP) {
                    onSectorSelected(cursorGalLy)
                }
            }
            return true
        }
    }

    /**
     * §3 (244-#248, #254, #255) — One place that owns dialog pause semantics.
     *
     * Eighteen call sites each did `engine.clearHeldInputs(); engine.paused = true`
     * and most of them remembered to unpause in a dismiss listener. Four did not, so
     * closing those dialogs left the game frozen with no way back. Ownership now
     * lives here:
     *
     *  * [open] pauses once and enters a modal, so the renderer can stop drawing the
     *    scene underneath (#297, #299);
     *  * [close] is idempotent, so a double-dismiss cannot un-pause a *different*
     *    dialog that is legitimately open (#248);
     *  * a guard rejects a second copy of a dialog that is already on screen (#247, #248);
     *  * every dialog gets a back-button path (#246) and is dismissed from `finally`
     *    so an exception cannot strand the pause flag.
     */
    private val openDialogs = HashSet<String>()
    private val dialogLock = Any()

    private fun openDialog(
        ctx: Context,
        engine: GameEngine,
        key: String,
        onSaved: () -> Unit,
        build: (dismiss: () -> Unit) -> AlertDialog
    ) {
        synchronized(dialogLock) {
            if (!openDialogs.add(key)) {
                // Already on screen: refusing is better than stacking two pauses.
                return
            }
        }
        engine.clearHeldInputs()
        engine.paused = true
        engine.openUiModal()
        val lang = engine.language
        var dismissed = false
        val dismiss = {
            if (!dismissed) {
                dismissed = true
                synchronized(dialogLock) { openDialogs.remove(key) }
                engine.closeUiModal()
                engine.paused = false
                onSaved()
            }
        }
        try {
            val dialog = build(dismiss)
            dialog.setOnDismissListener { dismiss() }
            dialog.setOnCancelListener { dismiss() }
            dialog.setCanceledOnTouchOutside(false)
            dialog.show()
            // (#246) Back closes the dialog through the same path as the close button.
            dialog.setOnKeyListener { _, keyCode, event ->
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                    dialog.dismiss()
                    true
                } else false
            }
        } catch (e: Exception) {
            EngineLog.error("Overlay", "dialog '$key' failed to build", e)
            dismiss()
        }
    }

    /**
     * (#254, #255) A destructive or credit-spending button runs once and asks first.
     * A double tap used to charge the player twice; nothing asked before a sale or a
     * save deletion.
     */
    private fun guardedAction(
        ctx: Context,
        titleAr: String,
        titleEn: String,
        messageAr: String,
        messageEn: String,
        lang: Language,
        confirmAr: String = "تأكيد",
        confirmEn: String = "Confirm",
        onConfirm: () -> Unit
    ) {
        AlertDialog.Builder(ctx)
            .setTitle(Localization.text(lang, titleAr, titleEn))
            .setMessage(Localization.text(lang, messageAr, messageEn))
            .setPositiveButton(Localization.text(lang, confirmAr, confirmEn)) { _, _ -> onConfirm() }
            .setNegativeButton(Localization.text(lang, "إلغاء", "Cancel"), null)
            .show()
    }

    fun showSystemNavDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val sys = engine.currentSystem()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(26, 20, 26, 20)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, Localization.systemNavTitle(lang), 16f, 0xFF38BDF8.toInt(), true))
        val kindTag = Localization.starKindLabel(lang, sys.starKind)
        val extraTags = buildString {
            if (sys.supernovaShell != SupernovaShellType.NONE) append(" | 💥 ${sys.supernovaShell.name}")
            if (sys.megaType != StarMegastructureType.NONE) append(" | ⬡ ${Localization.text(lang, sys.megaType.nameAr, sys.megaType.nameEn)}")
            else if (sys.hasDysonStructure) append(" | ⬡ Dyson Sphere")
            if (sys.cepheidPeriodSec > 0f) append(" | ✦ Cepheid")
            if (sys.novaThreatActive) append(" | ⚠ NOVA THREAT")
            sys.companionStar?.let { comp ->
                append(if (comp.isContactBinary) " | ⇄ Contact Binary" else " | ★ Binary")
            }
        }
        val facName = Localization.text(lang, sys.controllingFaction.nameAr, sys.controllingFaction.nameEn)
        val govName = Localization.text(lang, sys.government.nameAr, sys.government.nameEn)
        val econName = Localization.text(lang, sys.econState.nameAr, sys.econState.nameEn)
        val lawName = Localization.text(lang, sys.lawLevel.nameAr, sys.lawLevel.nameEn)
        val forbStr = if (sys.forbiddenResources.isNotEmpty()) {
            val names = sys.forbiddenResources.joinToString(", ") { Localization.text(lang, it.nameAr, it.nameEn) }
            "\n🚫 ${Localization.text(lang, "بضائع ممنوعة (Contraband)", "Contraband")}: $names"
        } else ""
        root.addView(
            makeText(
                ctx,
                "${Localization.text(lang, sys.nameAr, sys.nameEn)} [$kindTag] | R=${String.format("%,.0f", sys.sunRadiusMeters / 1000.0)} km$extraTags\n🏛 $facName ($govName) | 📊 $econName | ⚖ $lawName$forbStr\n${sys.scientificStarReport(lang)}",
                10.8f,
                0xFFFACC15.toInt()
            ).apply { setPadding(0, 4, 0, 8) }
        )

        val actionBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 8)
        }
        val solarBtn = makeButton(
            ctx,
            Localization.btnSolarArray(lang, engine.player.solarCollectorsActive),
            if (engine.player.solarCollectorsActive) 0xFF0284C7.toInt() else 0xFF1E293B.toInt()
        ) {
            engine.toggleSolarCollectors()
        }
        actionBar.addView(solarBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(actionBar)

        val scrollH = (ctx.resources.displayMetrics.heightPixels * 0.48f).toInt().coerceAtLeast(220)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollH)
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll)

        lateinit var dialog: AlertDialog

        fun addNavRow(id: String, name: String, details: String, distM: Double, accent: Int, indent: Boolean = false) {
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), accent)
                setPadding(14, 10, 14, 10)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, "$name  (${AstronomicalUnits.formatDistance(distM)})", 12.6f, Color.WHITE, true))
            info.addView(makeText(ctx, details, 10.8f, 0xFF94A3B8.toInt()))
            card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val lockBtn = makeButton(ctx, Localization.lockDestination(lang), 0xFF0284C7.toInt()) {
                engine.lockNavigationTarget(id)
                engine.showBanner("${Localization.lockDestination(lang)}: $name", 2.0f)
                dialog.dismiss()
            }
            card.addView(lockBtn)
            box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
                if (indent) marginStart = 28
            })
        }

        for (st in sys.stations) {
            addNavRow(
                st.id,
                Localization.text(lang, st.nameAr, st.nameEn),
                Localization.text(lang, "محطة فضائية (عرض 3.6 كم)", "Orbital Station (3.6 km wide)"),
                st.pos.distanceTo(engine.player.pos),
                0xFF22C55E.toInt()
            )
        }
        for (wg in sys.warpGates) {
            addNavRow(
                wg.id,
                Localization.text(lang, wg.nameAr, wg.nameEn),
                Localization.text(lang, "بوابة قفز مجري", "Galactic Warp Gate"),
                wg.pos.distanceTo(engine.player.pos),
                0xFFA855F7.toInt()
            )
        }
        for (wh in sys.wormholes) {
            addNavRow(
                wh.id,
                "🌀 ${Localization.text(lang, wh.nameAr, wh.nameEn)}",
                Localization.text(lang, "ثقب دودي طبيعي (عبور مجاني فوري)", "Natural Einstein-Rosen Wormhole (Zero-Fuel)"),
                wh.pos.distanceTo(engine.player.pos),
                0xFFEC4899.toInt()
            )
        }
        for (c in sys.comets) {
            val cScan = if (c.scanned) "✓" else ""
            addNavRow(
                c.id,
                "☄ ${Localization.text(lang, c.nameAr, c.nameEn)} $cScan",
                Localization.text(lang, "مذنب إهليلجي بذيل أيوني", "Elliptical Comet with Ion & Dust Tails"),
                c.pos.distanceTo(engine.player.pos),
                0xFF22D3EE.toInt()
            )
        }
        for (sb in sys.signalBeacons) {
            if (!sb.salvaged) {
                addNavRow(
                    sb.id,
                    "⚠ ${Localization.text(lang, sb.nameAr, sb.nameEn)}",
                    Localization.text(lang, "إشارة حطام قابلة للإنقاذ", "Salvageable Distress Wreck"),
                    sb.pos.distanceTo(engine.player.pos),
                    0xFFF59E0B.toInt()
                )
            }
        }
        for (p in sys.planets) {
            val orbitAu = String.format("%.2f AU", p.orbitRadiusMeters / AstronomicalUnits.AU_METERS)
            val radKm = String.format("%,.0f km", p.radiusMeters / 1000.0)
            val scannedStr = if (p.scanned) "✓" else ""
            val typeStr = Localization.planetTypeLabel(lang, p.type)
            val playerOrbitR = engine.player.pos.length().coerceAtLeast(sys.sunRadiusMeters * 2.0)
            val hohmannDeg = OrbitalMechanics.hohmannTransferPhaseDeg(playerOrbitR, p.orbitRadiusMeters)
            val traits = buildString {
                if (p.isTidallyLocked) append(" | 🔒")
                if (p.hasRadiationBelt) append(" | ☢")
                if (p.hasRingGap) append(" | ◎")
                if (p.verticalRings) append(" | 90°◎")
                if (p.isLandable()) append(" | 🌍 ${String.format("%.2fg", p.surfaceGravityG())}")
                if (p.eccentricity > 0.05) append(" | e=${String.format("%.2f", p.eccentricity)}")
                append(" | ${Localization.hohmannHint(lang, hohmannDeg)}")
            }
            addNavRow(
                p.id,
                "${Localization.text(lang, p.nameAr, p.nameEn)} $scannedStr",
                "$typeStr | R=$radKm | $orbitAu$traits\n${p.scientificReport(lang)}",
                p.pos.distanceTo(engine.player.pos),
                0xFF38BDF8.toInt()
            )
            for (m in p.moons) {
                val mRadKm = String.format("%,.0f km", m.radiusMeters / 1000.0)
                val mOrbKm = String.format("%,.0f km", m.orbitRadiusFromParentMeters / 1000.0)
                val mScan = if (m.scanned) "✓" else ""
                val mTraits = buildString {
                    if (m.hasCryoGeysers) append(" ❄Geysers")
                    if (m.hasVolcanoes) append(" 🌋Volcano")
                    if (m.isShepherdMoon) append(" ◎Shepherd")
                }
                addNavRow(
                    m.id,
                    "☾ ${Localization.text(lang, m.nameAr, m.nameEn)} $mScan",
                    "Moon R=$mRadKm | Orbit=$mOrbKm$mTraits",
                    m.pos.distanceTo(engine.player.pos),
                    0xFF93C5FD.toInt(),
                    indent = true
                )
            }
        }
        for (lp in sys.lagrangePoints) {
            addNavRow(
                lp.id,
                "⊕ ${lp.label}",
                Localization.text(lang, "نقطة توازن لاغرانج الجاذبية", "Lagrange Gravitational Equilibrium Point"),
                lp.pos.distanceTo(engine.player.pos),
                0xFF2DD4BF.toInt()
            )
        }
        for (ms in sys.motherships) {
            if (ms.alive) {
                addNavRow(
                    ms.id,
                    "🛸 ${Localization.text(lang, ms.nameAr, ms.nameEn)}",
                    Localization.text(lang, "سفينة أم فضائية عملاقة", "Alien Capital Mothership"),
                    ms.pos.distanceTo(engine.player.pos),
                    if (ms.isHostile) 0xFFEF4444.toInt() else 0xFF2DD4BF.toInt()
                )
            }
        }
        for (ab in sys.asteroidBases) {
            addNavRow(
                ab.id,
                "🪨 ${Localization.text(lang, ab.nameAr, ab.nameEn)}",
                Localization.text(lang, "قاعدة كويكب مخفية + سوق سوداء", "Hidden Asteroid Base & Black Market"),
                ab.pos.distanceTo(engine.player.pos),
                0xFFF97316.toInt()
            )
        }
        for (mon in sys.monuments) {
            val done = if (mon.scanned) "✓" else ""
            addNavRow(
                mon.id,
                "⛩ ${Localization.text(lang, mon.nameAr, mon.nameEn)} $done",
                Localization.text(lang, mon.storyAr, mon.storyEn),
                mon.pos.distanceTo(engine.player.pos),
                0xFFA855F7.toInt()
            )
        }
        for (env in sys.envoyShips) {
            if (env.alive) {
                addNavRow(
                    env.id,
                    "🛰 ${Localization.text(lang, env.nameAr, env.nameEn)}",
                    Localization.text(lang, env.faction.nameAr, env.faction.nameEn),
                    env.pos.distanceTo(engine.player.pos),
                    0xFFFACC15.toInt()
                )
            }
        }

        val closeBtn = makeButton(ctx, Localization.close(lang), 0xFF334155.toInt()) { dialog.dismiss() }
        root.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })

        dialog = AlertDialog.Builder(ctx).setView(withDialogText(root, engine)).create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.86f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun showStationDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        // (#414, #429) Police cargo scan, docking/storage fees & automatic contract deliveries.
        engine.performDockingProcedure()
        var activeTab = if (engine.canDockAtCurrentStation()) 0 else 5

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(28, 22, 28, 22)
        }

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = makeText(ctx, Localization.stationTitle(engine.language), 16.5f, 0xFF38BDF8.toInt(), true)
        val creditsTv = makeText(ctx, "", 13.5f, 0xFFFACC15.toInt(), true)
        headerRow.addView(titleTv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(creditsTv)
        root.addView(headerRow)

        val tabRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 12)
        }
        root.addView(tabRow)

        val scrollHeight = (ctx.resources.displayMetrics.heightPixels * 0.48f).toInt().coerceAtLeast(240)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollHeight)
        }
        val contentBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(contentBox)
        root.addView(scroll)

        lateinit var dialog: AlertDialog

        fun refresh() {
            val lang = engine.language
            root.layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            titleTv.text = Localization.stationTitle(lang)
            creditsTv.text = "${Localization.creditsLabel(lang)}: ${engine.player.credits} CR  |  ${Localization.cargoLabel(lang)}: ${engine.player.usedCargo()}/${engine.player.maxCargo()}"

            tabRow.removeAllViews()
            val tabs = listOf(
                Localization.tabMarket(lang),
                Localization.tabUpgrades(lang),
                Localization.tabShipyard(lang),
                Localization.tabService(lang),
                Localization.tabShipyardEngineering(lang),
                Localization.tabGalNetDiplomacy(lang),
                Localization.tabEconomy(lang)
            )
            tabs.forEachIndexed { idx, label ->
                val b = makeButton(
                    ctx, label,
                    bgColor = if (activeTab == idx) 0xFF0284C7.toInt() else 0xFF0F172A.toInt()
                ) {
                    activeTab = idx
                    refresh()
                }
                val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(3, 0, 3, 0)
                }
                tabRow.addView(b, lp)
            }

            contentBox.removeAllViews()
            when (activeTab) {
                0 -> buildMarketTab(ctx, engine, contentBox) { refresh(); onSaved() }
                1 -> buildUpgradesTab(ctx, engine, contentBox) { refresh(); onSaved() }
                2 -> buildShipyardTab(ctx, engine, contentBox) { refresh(); onSaved() }
                3 -> buildServiceTab(ctx, engine, contentBox) { refresh(); onSaved() }
                4 -> buildEngineeringTab(ctx, engine, contentBox, inStation = true) { refresh(); onSaved() }
                5 -> buildGalNetDiplomacyTab(ctx, engine, contentBox) { refresh(); onSaved() }
                6 -> buildEconomyTab(ctx, engine, contentBox) { refresh(); onSaved() }
            }
        }

        val closeBtn = makeButton(ctx, Localization.close(engine.language), 0xFF334155.toInt()) {
            dialog.dismiss()
        }
        val closeLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 12
        }
        root.addView(closeBtn, closeLp)

        dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setCancelable(true)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        refresh()
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.88f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun buildMarketTab(ctx: Context, engine: GameEngine, box: LinearLayout, onChanged: () -> Unit) {
        val lang = engine.language
        val sys = engine.currentSystem()
        val st = sys.stations.firstOrNull()
        val canDock = engine.canDockAtCurrentStation()
        val blackMarketAvail = st?.hasBlackMarket == true || engine.nearestAsteroidBaseInRange() != null

        if (!canDock) {
            box.addView(
                makeText(
                    ctx,
                    Localization.text(
                        lang,
                        "⚠ السوق الرسمي مقيد حالياً (${sys.econState.nameAr} / ${engine.player.factionTier(sys.controllingFaction).nameAr})! يمكنك تسوية الوضع من تبويب الفصائل والدبلوماسية.",
                        "⚠ Official Market Restricted (${sys.econState.nameEn} / ${engine.player.factionTier(sys.controllingFaction).nameEn})! Settle fines or medical clearance in Factions & GalNet."
                    ),
                    11.5f,
                    0xFFF87171.toInt(),
                    true
                ).apply { setPadding(0, 4, 0, 10) }
            )
        }

        if (canDock && engine.player.usedCargo() > 0) {
            val sellAllBtn = makeButton(ctx, Localization.sellAll(lang), 0xFF15803D.toInt()) {
                val earned = engine.sellAllCargo()
                if (earned > 0) {
                    engine.showBanner("+$earned CR")
                    onChanged()
                }
            }
            box.addView(sellAllBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 10
            })
        }

        for (res in ResourceType.entries) {
            val price = engine.priceAtCurrentStation(res)
            val owned = engine.player.cargo[res] ?: 0
            val isContraband = sys.forbiddenResources.contains(res)
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), if (isContraband) 0xFFEF4444.toInt() else 0xFF1E293B.toInt())
                setPadding(16, 10, 16, 10)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            val cTag = if (isContraband) " 🚫" else ""
            info.addView(makeText(ctx, "${Localization.text(lang, res.nameAr, res.nameEn)}$cTag", 13f, if (isContraband) 0xFFFCA5A5.toInt() else Color.WHITE, true))
            info.addView(makeText(ctx, "$price CR  |  ${Localization.text(lang, "لديك", "Owned")}: $owned", 11f, 0xFF94A3B8.toInt()))
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val buyBtn = makeButton(ctx, "${Localization.buy(lang)} +1", 0xFF0369A1.toInt(), enabled = canDock && engine.player.credits >= price && engine.player.freeCargo() >= 1) {
                if (engine.buyResource(res, 1)) onChanged()
            }
            val sellBtn = makeButton(ctx, "${Localization.sell(lang)} -1", 0xFFB45309.toInt(), enabled = canDock && owned > 0) {
                if (engine.sellResource(res, 1)) onChanged()
            }
            row.addView(buyBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = 6
            })
            row.addView(sellBtn)
            if (blackMarketAvail && owned > 0) {
                val bmBtn = makeButton(ctx, Localization.text(lang, "سوق سوداء", "BM +45%"), 0xFF7E22CE.toInt()) {
                    val payout = engine.sellContrabandAtBlackMarket(res, 1)
                    if (payout > 0) {
                        engine.showBanner("+$payout CR (Black Market)")
                        onChanged()
                    }
                }
                row.addView(bmBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = 6
                })
            }
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
            })
        }
    }

    private fun buildUpgradesTab(ctx: Context, engine: GameEngine, box: LinearLayout, onChanged: () -> Unit) {
        val lang = engine.language
        for (upg in UpgradeType.entries) {
            val lvl = engine.player.upgrades[upg] ?: 1
            val cost = engine.upgradeCost(upg)
            val isMax = lvl >= 5

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF1E293B.toInt())
                setPadding(16, 10, 16, 10)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            val maxDisplay = lvl.coerceAtLeast(5)
            info.addView(makeText(ctx, "${Localization.text(lang, upg.nameAr, upg.nameEn)}  [Lv $lvl/$maxDisplay]", 13f, Color.WHITE, true))
            val bars = "■".repeat(lvl.coerceAtMost(6)) + "□".repeat((5 - lvl).coerceAtLeast(0))
            info.addView(makeText(ctx, bars, 13f, if (lvl >= 6) 0xFFC084FC.toInt() else 0xFF22D3EE.toInt()))
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val btnLabel = if (isMax) Localization.maxLevel(lang) else "${Localization.upgrade(lang)} ($cost CR)"
            val btn = makeButton(ctx, btnLabel, 0xFF6D28D9.toInt(), enabled = !isMax && engine.player.credits >= cost) {
                if (engine.upgradeSubsystem(upg)) onChanged()
            }
            row.addView(btn)
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
            })
        }
    }

    private fun buildShipyardTab(ctx: Context, engine: GameEngine, box: LinearLayout, onChanged: () -> Unit) {
        val lang = engine.language
        for (ship in ShipHullType.entries) {
            val unlocked = engine.player.unlockedShips.contains(ship)
            val equipped = engine.player.hullType == ship
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(
                    fill = if (equipped) 0xFF0C243D.toInt() else 0xFF0F172A.toInt(),
                    stroke = if (equipped) 0xFF22D3EE.toInt() else 0xFF1E293B.toInt()
                )
                setPadding(16, 12, 16, 12)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, Localization.text(lang, ship.nameAr, ship.nameEn), 13.5f, 0xFF38BDF8.toInt(), true))
            info.addView(makeText(ctx, Localization.text(lang, ship.descAr, ship.descEn), 11f, 0xFFCBD5E1.toInt()))
            info.addView(
                makeText(
                    ctx,
                    "SPD:${ship.baseMaxSpeed.toInt()} m/s | MASS:${ship.dryMassTons.toInt()}t | HULL:${ship.baseHull.toInt()} | SHD:${ship.baseShield.toInt()} | CARGO:${ship.baseCargo}",
                    10.5f,
                    0xFFFACC15.toInt()
                )
            )
            card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val effPrice = engine.shipEffectivePrice(ship)
            val discountNote = if (effPrice < ship.price) " (${ship.price} CR)" else ""
            val btnText = when {
                equipped -> Localization.equipped(lang)
                unlocked -> Localization.equip(lang)
                else -> "${Localization.buy(lang)} ($effPrice CR$discountNote)"
            }
            val canAct = !equipped && (unlocked || engine.player.credits >= effPrice)
            val btn = makeButton(ctx, btnText, if (equipped) 0xFF15803D.toInt() else 0xFF0284C7.toInt(), enabled = canAct) {
                if (engine.buyOrEquipShip(ship)) onChanged()
            }
            card.addView(btn)
            box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
            })
        }
    }

    private fun buildServiceTab(ctx: Context, engine: GameEngine, box: LinearLayout, onChanged: () -> Unit) {
        val lang = engine.language
        val cost = engine.serviceCost()
        val statusText = "${Localization.hullLabel(lang)}: ${engine.player.hull.toInt()}/${engine.player.maxHull().toInt()}  |  " +
            "${Localization.fuelLabel(lang)}: ${engine.player.fuel.toInt()}/${engine.player.maxFuel.toInt()}  |  " +
            "${Localization.btnMissile(lang)}: ${engine.player.missiles}/${engine.player.maxMissiles()}" +
            if (engine.player.solarPanelsBroken) "  |  ⚠ Solar Array Damaged" else ""
        box.addView(makeText(ctx, statusText, 13f, Color.WHITE).apply { setPadding(0, 8, 0, 12) })

        val label = "${Localization.repairHull(lang)} + ${Localization.refuelShip(lang)} ($cost CR)"
        val btn = makeButton(ctx, label, 0xFF15803D.toInt(), enabled = engine.player.credits >= cost) {
            if (engine.repairAndRefuel()) onChanged()
        }
        box.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = 16
        })

        // Autonomous Wingman Escort Section
        val wOwned = engine.wingman.owned
        val wLvl = engine.wingman.level
        val wCost = engine.wingmanCost()
        val wMax = wOwned && wLvl >= 5
        val wingCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF34D399.toInt())
            setPadding(16, 12, 16, 12)
        }
        val wTitle = if (wOwned) {
            "${Localization.wingmanUpgrade(lang)} [Lv $wLvl/5]"
        } else {
            Localization.wingmanHire(lang)
        }
        wingCard.addView(makeText(ctx, "✈ $wTitle", 13.5f, 0xFF34D399.toInt(), true))
        wingCard.addView(
            makeText(
                ctx,
                Localization.text(
                    lang,
                    "طائرة مرافقة تقاتل بجانبك وتهاجم القراصنة تلقائياً عبر المجرة",
                    "Autonomous escort fighter flying in formation & firing plasma at nearby raiders"
                ),
                11f,
                0xFFCBD5E1.toInt()
            ).apply { setPadding(0, 4, 0, 8) }
        )
        val wBtnText = if (wMax) Localization.maxLevel(lang) else "${if (wOwned) Localization.upgrade(lang) else Localization.buy(lang)} ($wCost CR)"
        val wBtn = makeButton(ctx, wBtnText, 0xFF0F766E.toInt(), enabled = !wMax && engine.player.credits >= wCost) {
            if (engine.hireOrUpgradeWingman()) onChanged()
        }
        wingCard.addView(wBtn)

        // Section 7 (#317): Expand Wingman Squadron up to 3 Fighters (V-Formation)
        if (wOwned) {
            val sqCount = engine.wingman.squadCount
            val sqMax = sqCount >= 3
            val sqCost = 2200 * sqCount
            val sqBtnText = if (sqMax) {
                Localization.text(lang, "تشكيل V-Formation مكتمل (3/3)", "V-Formation Squadron Full (3/3)")
            } else {
                Localization.text(lang, "إضافة مقاتلة للسرب ($sqCount/3) - $sqCost CR", "Add Squadron Wingman ($sqCount/3) - $sqCost CR")
            }
            val sqBtn = makeButton(ctx, sqBtnText, 0xFF0284C7.toInt(), enabled = !sqMax && engine.player.credits >= sqCost) {
                if (engine.expandWingmanSquadron()) onChanged()
            }
            wingCard.addView(sqBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 })
        }
        box.addView(wingCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 12 })

        // Section 7 (#327, #328, #329): Notoriety & Black-Market Bounty Clearing
        val notLv = engine.player.notorietyLevel
        val btyCr = engine.player.playerBountyCredits
        val bCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), if (notLv > 0) 0xFFEF4444.toInt() else 0xFF38BDF8.toInt())
            setPadding(16, 12, 16, 12)
        }
        bCard.addView(
            makeText(
                ctx,
                Localization.text(
                    lang,
                    "☠ السجل الأمني: سمعة إجرامية [$notLv/5] | باونتي عليك: $btyCr CR",
                    "☠ Security Record: Notoriety [$notLv/5] | Bounty on Head: $btyCr CR"
                ),
                12.5f,
                if (notLv > 0) 0xFFF87171.toInt() else 0xFF93C5FD.toInt(),
                true
            )
        )
        val launderFee = (btyCr * 0.65f).toInt().coerceAtLeast(150)
        val launderBtn = makeButton(
            ctx,
            Localization.text(lang, "تبييض السجل الجنائي بالسوق السوداء (-$launderFee CR)", "Launder Bounty via Black Market (-$launderFee CR)"),
            0xFFB91C1C.toInt(),
            enabled = (notLv > 0 || btyCr > 0) && engine.player.credits >= launderFee
        ) {
            if (engine.launderBountyAtBlackMarket()) onChanged()
        }
        bCard.addView(launderBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 })
        box.addView(bCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun buildEngineeringTab(ctx: Context, engine: GameEngine, box: LinearLayout, inStation: Boolean, onChanged: () -> Unit) {
        val lang = engine.language
        val p = engine.player

        // 1. Live Watt Power Grid (#254, #287, #294)
        val gridCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), if (p.powerOverloadPenalty()) 0xFFEF4444.toInt() else 0xFF22D3EE.toInt())
            setPadding(16, 12, 16, 12)
        }
        gridCard.addView(
            makeText(
                ctx,
                Localization.text(
                    lang,
                    "⚡ شبكة الطاقة (الواط): ${p.powerUsedWatts()} / ${p.powerCapacityWatts()} W ${if (p.powerOverloadPenalty()) "(حمل زائد!)" else "(مستقر)"}",
                    "⚡ POWER GRID (Watts): ${p.powerUsedWatts()} / ${p.powerCapacityWatts()} W ${if (p.powerOverloadPenalty()) "(OVERLOAD!)" else "(NOMINAL)"}"
                ),
                13f,
                if (p.powerOverloadPenalty()) 0xFFF87171.toInt() else 0xFF38BDF8.toInt(),
                true
            )
        )
        val pwrGridRow1 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 8, 0, 4) }
        fun addPwrToggle(row: LinearLayout, label: String, on: Boolean, onClick: () -> Unit) {
            val b = makeButton(ctx, label, if (on) 0xFF0E7490.toInt() else 0xFF1E293B.toInt()) { onClick(); onChanged() }
            row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(4, 0, 4, 0) })
        }
        addPwrToggle(pwrGridRow1, Localization.text(lang, "دروع:${if (p.shieldsPowered) "✓" else "✕"}", "SHD:${if (p.shieldsPowered) "ON" else "OFF"}"), p.shieldsPowered) { engine.toggleSubsystemPower("SHIELDS") }
        addPwrToggle(pwrGridRow1, Localization.text(lang, "أسلحة:${if (p.weaponsPowered) "✓" else "✕"}", "WEP:${if (p.weaponsPowered) "ON" else "OFF"}"), p.weaponsPowered) { engine.toggleSubsystemPower("WEAPONS") }
        addPwrToggle(pwrGridRow1, Localization.text(lang, "ماسح:${if (p.scannerPowered) "✓" else "✕"}", "SCN:${if (p.scannerPowered) "ON" else "OFF"}"), p.scannerPowered) { engine.toggleSubsystemPower("SCANNER") }
        gridCard.addView(pwrGridRow1)

        val pwrGridRow2 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 4, 0, 4) }
        addPwrToggle(pwrGridRow2, Localization.text(lang, "أكسجين:${if (p.lifeSupportPowered) "✓" else "✕"}", "O2:${if (p.lifeSupportPowered) "ON" else "OFF"}"), p.lifeSupportPowered) { engine.toggleSubsystemPower("LIFE") }
        addPwrToggle(pwrGridRow2, Localization.text(lang, "دفاع نقطي:${if (p.pointDefenseActive) "✓" else "✕"}", "PD:${if (p.pointDefenseActive) "ON" else "OFF"}"), p.pointDefenseActive) { engine.toggleSubsystemPower("PD") }
        addPwrToggle(pwrGridRow2, Localization.text(lang, "كسر مفاعل", "OVERCLOCK"), p.reactorOverclock) { engine.toggleReactorOverclock() }
        gridCard.addView(pwrGridRow2)

        // Tactical Field Operations (#263, #264, #292, #293, #295, #297)
        val fieldRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 6, 0, 0) }
        addPwrToggle(fieldRow, Localization.text(lang, "إصلاح Limpet (${p.limpetCharges})", "Limpet (${p.limpetCharges})"), p.limpetCharges > 0) { engine.deployRepairLimpet() }
        addPwrToggle(fieldRow, Localization.text(lang, "مقاتلة الحظيرة", "Fighter Bay"), engine.fighterDrone.active) { engine.toggleFighterBay() }
        addPwrToggle(fieldRow, Localization.btnAutoDock(lang, p.autoDockingActive), p.autoDockingActive) { engine.toggleAutoDocking() }
        gridCard.addView(fieldRow)

        val fieldRow2 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 6, 0, 0) }
        addPwrToggle(fieldRow2, Localization.text(lang, "بطارية طوارئ", "Emerg. Batt"), p.emergencyBatteryActive) { engine.activateEmergencyBattery() }
        addPwrToggle(fieldRow2, Localization.btnDistress(lang, p.distressBeaconActive), p.distressBeaconActive) { engine.toggleDistressBeacon() }
        addPwrToggle(fieldRow2, Localization.text(lang, "تأمين:${if (p.shipInsurancePaid) "✓" else "✕"}", "Insure:${if (p.shipInsurancePaid) "ON" else "OFF"}"), p.shipInsurancePaid) { engine.toggleInsurance() }
        gridCard.addView(fieldRow2)

        box.addView(gridCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 })

        // 2. Fleet Carrier Command (#293)
        val fcCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFC084FC.toInt())
            setPadding(16, 10, 16, 10)
        }
        val fcInfo = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        fcInfo.addView(makeText(ctx, Localization.text(lang, "★ حاملة الأسطول الفضائية (Fleet Carrier)", "★ Mobile Fleet Carrier Battleship"), 13f, 0xFFC084FC.toInt(), true))
        fcInfo.addView(makeText(ctx, Localization.text(lang, "قاعدة فضائية عملاقة تتحرك معك وتتيح إطلاق المقاتلات", "Capital mobile dock allowing Fighter Hangar deployment anywhere"), 10.5f, 0xFFCBD5E1.toInt()))
        fcCard.addView(fcInfo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val fcBtn = makeButton(
            ctx,
            if (p.fleetCarrierOwned) Localization.text(lang, "استدعاء للموقع", "WARP CARRIER") else "${Localization.buy(lang)} (15000 CR)",
            if (p.fleetCarrierOwned) 0xFF6D28D9.toInt() else 0xFF0284C7.toInt(),
            enabled = p.fleetCarrierOwned || (inStation && p.credits >= 15000)
        ) {
            if (engine.buyFleetCarrier()) onChanged()
        }
        fcCard.addView(fcBtn)
        box.addView(fcCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 })

        if (!inStation) {
            box.addView(makeText(ctx, Localization.text(lang, "ℹ للدهان، الدروع المتخصصة والهندسة المتقدمة ارسُ في أقرب محطة.", "ℹ Dock at any Space Station to customize Paint, Shields, Armor & Hardpoints."), 11f, 0xFFFACC15.toInt()))
            return
        }

        // 3. Paint Jobs & Thruster Colors (#260, #273)
        box.addView(makeText(ctx, Localization.text(lang, "🎨 طلاء الهيكل وألوان الدفع", "🎨 Hull Paint Jobs & Thruster Exhaust"), 13f, 0xFF38BDF8.toInt(), true))
        val paintRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 6, 0, 8) }
        for (paint in ShipPaintJob.entries) {
            val eq = p.paintJob == paint
            val b = makeButton(ctx, Localization.text(lang, paint.nameAr.split(" ").firstOrNull() ?: paint.nameAr, paint.nameEn.split(" ").firstOrNull() ?: paint.nameEn), if (eq) 0xFF15803D.toInt() else 0xFF1E293B.toInt()) {
                if (engine.equipPaintJob(paint)) onChanged()
            }
            paintRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(paintRow)

        val thrRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 2, 0, 10) }
        for (tc in ThrusterColor.entries) {
            val eq = p.thrusterColor == tc
            val b = makeButton(ctx, Localization.text(lang, tc.nameAr.split(" ").firstOrNull() ?: tc.nameAr, tc.nameEn.split(" ").firstOrNull() ?: tc.nameEn), if (eq) 0xFF0E7490.toInt() else 0xFF1E293B.toInt()) {
                if (engine.equipThrusterColor(tc)) onChanged()
            }
            thrRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(thrRow)

        // 4. Shield Class, Composite Armor & Weapon Mounts (#266, #271, #272)
        box.addView(makeText(ctx, Localization.text(lang, "🛡 فئات الدروع والتدريع المركب والأسلحة", "🛡 Shield Classes, Composite Armor & Hardpoints"), 13f, 0xFF34D399.toInt(), true))
        val shRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 6, 0, 6) }
        for (sc in ShieldClass.entries) {
            val eq = p.shieldClass == sc
            val b = makeButton(ctx, Localization.text(lang, sc.nameAr.split(" ").take(2).joinToString(" "), sc.nameEn.split(" ").firstOrNull() ?: sc.nameEn), if (eq) 0xFF15803D.toInt() else 0xFF1E293B.toInt()) {
                if (engine.buyOrEquipShieldClass(sc)) onChanged()
            }
            shRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(shRow)

        val armRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 2, 0, 6) }
        for (arm in ArmorComposite.entries) {
            val eq = p.armorComposite == arm
            val b = makeButton(ctx, Localization.text(lang, arm.nameAr.split(" ").firstOrNull() ?: arm.nameAr, arm.nameEn.split(" ").firstOrNull() ?: arm.nameEn), if (eq) 0xFF15803D.toInt() else 0xFF1E293B.toInt()) {
                if (engine.buyOrEquipArmorComposite(arm)) onChanged()
            }
            armRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(armRow)

        val wepRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 2, 0, 10) }
        for (wm in WeaponMountMode.entries) {
            val eq = p.weaponMountMode == wm
            val b = makeButton(ctx, Localization.text(lang, wm.nameAr.split(" ").firstOrNull() ?: wm.nameAr, wm.nameEn.split(" ").firstOrNull() ?: wm.nameEn), if (eq) 0xFF0284C7.toInt() else 0xFF1E293B.toInt()) {
                if (engine.equipWeaponMountMode(wm)) onChanged()
            }
            wepRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(wepRow)

        // 5. Internal Engineering Modules (#286, #288, #290, #296, #298, #300)
        fun addEngModule(title: String, status: String, cost: Int, maxed: Boolean, act: () -> Boolean) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF1E293B.toInt())
                setPadding(14, 8, 14, 8)
            }
            val inf = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            inf.addView(makeText(ctx, title, 12.5f, Color.WHITE, true))
            inf.addView(makeText(ctx, status, 10.5f, 0xFF94A3B8.toInt()))
            row.addView(inf, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val btn = makeButton(ctx, if (maxed) "MAX" else "$cost CR", 0xFF6D28D9.toInt(), enabled = !maxed && p.credits >= cost) {
                if (act()) onChanged()
            }
            row.addView(btn)
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 6 })
        }

        addEngModule(Localization.text(lang, "مضخم درع (Shield Booster)", "Shield Booster (+28 SHD)"), "${p.shieldBoostersCount}/4", 650, p.shieldBoostersCount >= 4) { engine.buyShieldBooster() }
        addEngModule(Localization.text(lang, "خزان وقود إضافي (Fuel Tank)", "Extra Fuel Tank (+40 Max)"), "${p.extraFuelTanksCount}/3", 520, p.extraFuelTanksCount >= 3) { engine.buyExtraFuelTank() }
        addEngModule(Localization.text(lang, "تطوير قفز FSD المهندس", "Engineered FSD Range"), "Lv ${p.fsdEngLevel}/4", 1100, p.fsdEngLevel >= 4) { engine.upgradeFsdEngineering() }
        addEngModule(Localization.text(lang, "عزل نبضات EMP والمغناطير", "EMP Pulse Hardening"), "Lv ${p.empHardeningLevel}/3", 780, p.empHardeningLevel >= 3) { engine.upgradeEmpHardening() }
        addEngModule(Localization.text(lang, "مرشح سحب وقود الشمس", "Solar Fuel Scoop Filter"), if (p.fuelScoopFilterOwned) "✓" else "0/1", 720, p.fuelScoopFilterOwned) { engine.buyFuelScoopFilter() }
        addEngModule(Localization.text(lang, "محركات منخفضة الحرارة", "Cold Stealth Thrusters"), if (p.coldThrustersOwned) "✓" else "0/1", 840, p.coldThrustersOwned) { engine.buyColdThrusters() }
    }

    fun showEngineeringDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(24, 18, 24, 18)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        val titleTv = makeText(ctx, Localization.tabShipyardEngineering(lang), 16f, 0xFF38BDF8.toInt(), true)
        root.addView(titleTv)
        val scroll = ScrollView(ctx).apply {
            val h = (ctx.resources.displayMetrics.heightPixels * 0.58f).toInt().coerceAtLeast(240)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h)
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll)

        lateinit var dlg: AlertDialog
        fun refresh() {
            box.removeAllViews()
            buildEngineeringTab(ctx, engine, box, inStation = engine.nearestStationInDockRange() != null) {
                refresh()
                onSaved()
            }
        }
        val closeBtn = makeButton(ctx, Localization.close(lang), 0xFF334155.toInt()) { dlg.dismiss() }
        root.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })
        dlg = AlertDialog.Builder(ctx).setView(withDialogText(root, engine)).create()
        dlg.setOnDismissListener { engine.paused = false; onSaved() }
        refresh()
        dlg.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.86f).toInt()
        dlg.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    // =========================================================================
    // Section 9 (#401-#450): Economy, Trade, Industry & Manufacturing tab
    // =========================================================================
    private fun sectionHeader(ctx: Context, lang: Language, title: String, accent: Int = 0xFF38BDF8.toInt()): TextView =
        makeText(ctx, title, 13f, accent, true).apply {
            setPadding(0, 14, 0, 6)
        }

    private fun buildEconomyTab(ctx: Context, engine: GameEngine, box: LinearLayout, onChanged: () -> Unit) {
        val lang = engine.language
        val sys = engine.currentSystem()
        val st = sys.stations.firstOrNull()

        if (st != null) {
            val specName = Localization.text(lang, st.specialization.nameAr, st.specialization.nameEn)
            val header = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = sciFiCardBg(0xFF0B1B2E.toInt(), 0xFF22D3EE.toInt())
                setPadding(16, 12, 16, 12)
            }
            header.addView(
                makeText(
                    ctx,
                    "${st.specialization.icon} ${Localization.specLabel(lang)}: $specName  |  ${Localization.tierLabel(lang)}: ${st.techTier}/4",
                    12.5f, 0xFF38BDF8.toInt(), true
                )
            )
            header.addView(
                makeText(
                    ctx,
                    "🗓 ${Localization.text(lang, "يوم السوق", "Market Day")}: ${sys.marketDay}  |  ⛽ ${Localization.text(lang, "احتياطي الوقود", "Fuel reserve")}: ${st.fuelReservesPct.toInt()}%  |  🚀 ${Localization.text(lang, "سفن راسية", "Docked ships")}: ${st.dockedShipsHere}",
                    11f, 0xFFCBD5E1.toInt()
                )
            )
            if (sys.stationFuelShortage) {
                header.addView(
                    makeText(ctx, "⚠ " + Localization.text(lang, "نقص وقود — أسعار الهيدروجين مرتفعة!", "Fuel shortage — hydrogen prices surging!"), 11f, 0xFFF87171.toInt())
                )
            }
            box.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            })
        }

        // ----------------------------------------------------------------
        // 1. Live supply & demand market with 7-day history & neighbours (#401, #404, #422, #426, #416)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "📈 ${Localization.marketTitle(lang)}"))
        if (st != null) {
            val sellAllBtn = makeButton(ctx, Localization.sellAll(lang), 0xFF15803D.toInt()) {
                val earned = engine.sellAllCargo()
                if (earned > 0) {
                    engine.showBanner("+$earned CR")
                    onChanged()
                }
            }
            box.addView(sellAllBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
            })

            val neighborsBtn = makeButton(ctx, "🔭 ${Localization.neighborsLabel(lang)}", 0xFF0E7490.toInt()) {
                engine.showBanner(
                    engine.neighbouringStationPrices(ResourceType.HYDRO_FOOD, 3)
                        .joinToString("  |  ") { "${it.first}: ${it.second} CR" }
                        .ifEmpty { Localization.text(lang, "لا توجد محطات مجاورة", "No neighbouring stations") },
                    4.0f
                )
            }
            box.addView(neighborsBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 10
            })

            for (res in ResourceType.entries) {
                val price = engine.priceAtCurrentStation(res)
                val owned = engine.player.cargo[res] ?: 0
                val supply = st.stock[res] ?: 0
                val demand = st.demand[res] ?: 0
                val trend = st.priceTrend(res)
                val isContraband = sys.forbiddenResources.contains(res) || res.isContrabandDefault
                val grade = engine.player.gradeOf(res)
                val gradeTxt = if (res.appliesPurityGrades) " ${grade.badge}${grade.nameEn.substringBefore(' ')}" else ""
                val trendTxt = when {
                    trend > 2f -> "▲ ${trend.toInt()}%"
                    trend < -2f -> "▼ ${(-trend).toInt()}%"
                    else -> "◆"
                }
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    background = sciFiCardBg(0xFF0F172A.toInt(), if (isContraband) 0xFFEF4444.toInt() else 0xFF1E293B.toInt())
                    setPadding(14, 9, 14, 9)
                }
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                info.addView(
                    makeText(
                        ctx,
                        "${Localization.text(lang, res.nameAr, res.nameEn)}$gradeTxt${if (isContraband) " 🚫" else ""}",
                        12.5f,
                        if (isContraband) 0xFFFCA5A5.toInt() else Color.WHITE,
                        true
                    )
                )
                info.addView(
                    makeText(
                        ctx,
                        "$price CR $trendTxt  |  ${Localization.text(lang, "لديك", "Owned")}: $owned  |  ${Localization.supplyLabel(lang)}: $supply ${Localization.demandLabel(lang)}: $demand",
                        10.5f, 0xFF94A3B8.toInt()
                    )
                )
                row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                val buyBtn = makeButton(
                    ctx, "${Localization.buyBtn(lang)} +1", 0xFF0369A1.toInt(),
                    enabled = engine.player.credits >= engine.negotiatedBuyPrice(res) && engine.player.freeCargo() >= 1 &&
                        (!res.isRadioactive || engine.player.radiationShieldingOwned)
                ) {
                    if (engine.buyResource(res, 1)) onChanged()
                }
                val sellBtn = makeButton(ctx, "${Localization.sell(lang)} -1", 0xFFB45309.toInt(), enabled = owned > 0) {
                    if (engine.sellResource(res, 1)) onChanged()
                }
                row.addView(buyBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = 5
                })
                row.addView(sellBtn)
                card.addView(row)

                if (owned > 0) {
                    val actionRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(0, 6, 0, 0)
                    }
                    val bmAvail = st.hasBlackMarket || engine.nearestAsteroidBaseInRange() != null
                    if (bmAvail) {
                        val cond = if ((engine.player.stolenCargoLots[res] ?: 0) > 0) CargoCondition.STOLEN
                        else if ((engine.player.contaminatedLots[res] ?: 0) > 0) CargoCondition.CONTAMINATED
                        else CargoCondition.CLEAN
                        val bmPrice = engine.blackMarketPrice(res, cond)
                        actionRow.addView(
                            makeButton(ctx, "🕶 $bmPrice CR", 0xFF7E22CE.toInt()) {
                                val payout = engine.sellToBlackMarket(res, 1)
                                if (payout > 0) onChanged()
                            },
                            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 4 }
                        )
                    }
                    actionRow.addView(
                        makeButton(ctx, "📦 ${Localization.depositBtn(lang)}", 0xFF0F766E.toInt()) {
                            if (engine.depositToVault(res, 1)) onChanged()
                        },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 4 }
                    )
                    actionRow.addView(
                        makeButton(ctx, "🗑 ${Localization.jettisonBtn(lang)}", 0xFF7F1D1D.toInt()) {
                            if (engine.jettisonCargo(res, 1) > 0) onChanged()
                        },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    card.addView(actionRow)
                }
                card.addView(sparklineView(ctx, st.priceHistory[res] ?: emptyList()))
                box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 6
                })
            }
        }

        // ----------------------------------------------------------------
        // 2. Trade route planner (#403)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🧭 ${Localization.tradeRoutesTitle(lang)}", 0xFFFACC15.toInt()))
        val routes = engine.computeTradeRoutes(5)
        if (routes.isEmpty()) {
            box.addView(makeText(ctx, Localization.text(lang, "لا توجد مسارات مربحة حالياً", "No profitable routes right now"), 11f, 0xFF94A3B8.toInt()))
        } else {
            for (r in routes) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFFACC15.toInt())
                    setPadding(14, 8, 14, 8)
                }
                val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                info.addView(makeText(ctx, Localization.text(lang, r.resource.nameAr, r.resource.nameEn), 12f, 0xFFFACC15.toInt(), true))
                info.addView(
                    makeText(
                        ctx,
                        "${Localization.text(lang, r.fromStationAr, r.fromStationEn)} → ${Localization.text(lang, r.toStationAr, r.toStationEn)}",
                        10.5f, 0xFFCBD5E1.toInt()
                    )
                )
                row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(makeText(ctx, "+${r.profitPerTon} CR/t\n${String.format("%.1f", r.distanceLy)} ly", 10.5f, 0xFF34D399.toInt(), true))
                box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 5
                })
            }
        }

        // ----------------------------------------------------------------
        // 3. Crafting / Refinery / Workshop (#406, #407, #408, #425)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🏭 ${Localization.industryTitle(lang)}", 0xFFA855F7.toInt()))
        for (recipe in engine.craftingRecipes) {
            val inputsTxt = recipe.inputs.entries.joinToString(", ") { (res, qty) -> "${Localization.text(lang, res.nameAr, res.nameEn)} x$qty" }
            val affordable = recipe.inputs.all { (res, qty) -> (engine.player.cargo[res] ?: 0) >= qty }
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), if (affordable) 0xFFA855F7.toInt() else 0xFF334155.toInt())
                setPadding(14, 8, 14, 8)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, Localization.text(lang, recipe.nameAr, recipe.nameEn), 12f, 0xFFC084FC.toInt(), true))
            info.addView(makeText(ctx, inputsTxt, 10f, 0xFF94A3B8.toInt()))
            card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            card.addView(
                makeButton(ctx, Localization.craftBtn(lang), 0xFF6D28D9.toInt(), enabled = affordable) {
                    if (engine.craft(recipe) != null) onChanged()
                }
            )
            box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }
        box.addView(
            makeButton(ctx, "⛽ ${Localization.emergencyFuelBtn(lang)}", 0xFF0F766E.toInt()) {
                if (engine.synthesizeEmergencyFuel()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
            }
        )

        // ----------------------------------------------------------------
        // 4. Station vault & secure blueprints (#409, #442)
        // ----------------------------------------------------------------
        if (st != null) {
            box.addView(sectionHeader(ctx, lang, "🔐 ${Localization.vaultTitle(lang)}", 0xFF34D399.toInt()))
            val stored = st.vault.entries.filter { it.value > 0 }
            if (stored.isEmpty()) {
                box.addView(makeText(ctx, Localization.text(lang, "المستودع فارغ — أودع بضائعك من السوق", "Vault empty — deposit cargo from the market"), 11f, 0xFF94A3B8.toInt()))
            } else {
                for ((res, qty) in stored) {
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF34D399.toInt())
                        setPadding(14, 7, 14, 7)
                    }
                    row.addView(
                        makeText(ctx, "${Localization.text(lang, res.nameAr, res.nameEn)} x$qty", 12f, Color.WHITE, true),
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    )
                    row.addView(
                        makeButton(ctx, Localization.withdrawBtn(lang), 0xFF15803D.toInt()) {
                            if (engine.withdrawFromVault(res, 1)) onChanged()
                        }
                    )
                    box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = 5
                    })
                }
            }
            val bps = engine.availableBlueprints()
            if (bps.isNotEmpty()) {
                box.addView(sectionHeader(ctx, lang, "📜 ${Localization.blueprintVaultTitle(lang)}", 0xFFFACC15.toInt()))
                for (bp in bps) {
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFFACC15.toInt())
                        setPadding(14, 8, 14, 8)
                    }
                    val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                    info.addView(makeText(ctx, Localization.text(lang, bp.nameAr, bp.nameEn), 11.5f, 0xFFFACC15.toInt(), true))
                    info.addView(makeText(ctx, Localization.text(lang, bp.descAr, bp.descEn), 10f, 0xFF94A3B8.toInt()))
                    row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    row.addView(
                        makeButton(ctx, "${bp.price} CR", 0xFFB45309.toInt(), enabled = engine.player.credits >= bp.price) {
                            if (engine.buyBlueprint(bp)) onChanged()
                        }
                    )
                    box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = 5
                    })
                }
            }
        }

        // ----------------------------------------------------------------
        // 5. Stock exchange (#412)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "📊 ${Localization.stockMarketTitle(lang)}", 0xFF22D3EE.toInt()))
        for (listing in engine.stockListings()) {
            val holding = engine.player.stockHoldings[listing.sector]
            val trend = listing.trendPct
            val color = if (trend >= 0f) 0xFF34D399.toInt() else 0xFFF87171.toInt()
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF22D3EE.toInt())
                setPadding(14, 8, 14, 8)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, Localization.text(lang, listing.sector.nameAr, listing.sector.nameEn), 11.5f, 0xFF67E8F9.toInt(), true))
            info.addView(
                makeText(
                    ctx,
                    "${listing.price.toInt()} CR (${if (trend >= 0f) "+" else ""}${String.format("%.1f", trend)}%) | ${Localization.text(lang, "أسهمك", "Shares")}: ${holding?.shares ?: 0}",
                    10f, color
                )
            )
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(
                makeButton(ctx, Localization.buyBtn(lang), 0xFF0369A1.toInt(), enabled = engine.player.credits >= listing.price.toInt()) {
                    if (engine.buyShares(listing.sector, 1)) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = 4 }
            )
            row.addView(
                makeButton(ctx, Localization.sellSharesBtn(lang), 0xFFB45309.toInt(), enabled = (holding?.shares ?: 0) > 0) {
                    if (engine.sellShares(listing.sector, 1) > 0) onChanged()
                }
            )
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }

        // ----------------------------------------------------------------
        // 6. Bank loans & trade license (#417, #418)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🏦 ${Localization.bankTitle(lang)}", 0xFFF59E0B.toInt()))
        val offer = engine.loanOffer()
        val creditRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFF59E0B.toInt())
            setPadding(14, 9, 14, 9)
        }
        val creditInfo = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        creditInfo.addView(
            makeText(
                ctx,
                "${Localization.text(lang, "تقييم ائتماني", "Credit Score")}: ${engine.player.loanCreditScore}  |  ${Localization.text(lang, "دين قائم", "Outstanding debt")}: ${engine.player.loanDebtTotal()} CR",
                11.5f, 0xFFFACC15.toInt(), true
            )
        )
        creditInfo.addView(makeText(ctx, "${Localization.text(lang, "عرض قرض متاح", "Available loan offer")}: $offer CR", 10.5f, 0xFFCBD5E1.toInt()))
        creditRow.addView(creditInfo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        creditRow.addView(
            makeButton(ctx, "${Localization.takeLoanBtn(lang)} +$offer", 0xFFB45309.toInt(), enabled = engine.player.bankLoans.size < 2) {
                if (engine.takeBankLoan(offer)) onChanged()
            }
        )
        box.addView(creditRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = 5
        })
        for (loan in engine.player.bankLoans) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF1B0F0F.toInt(), 0xFFEF4444.toInt())
                setPadding(14, 7, 14, 7)
            }
            row.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, "متبقي", "Remaining")}: ${loan.remaining} CR | ${String.format("%.1f", loan.interestRatePct)}% | ${Localization.text(lang, "أيام", "days")}: ${loan.daysLeft}",
                    11f, if (loan.daysOverdue > 0) 0xFFFCA5A5.toInt() else Color.WHITE, true
                ),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(
                makeButton(ctx, Localization.repayLoanBtn(lang), 0xFF15803D.toInt(), enabled = engine.player.credits >= loan.remaining) {
                    if (engine.repayLoan(loan.remaining)) onChanged()
                }
            )
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }
        box.addView(
            makeButton(
                ctx,
                if (engine.player.tradeLicense) "✅ ${Localization.licenseLabel(lang)}" else "📜 ${Localization.licenseLabel(lang)} (3200 CR)",
                0xFF0E7490.toInt(),
                enabled = !engine.player.tradeLicense && engine.player.credits >= 3200
            ) {
                if (engine.buyTradeLicense()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            }
        )
        // Negotiation training (#430)
        val skillRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF38BDF8.toInt())
            setPadding(14, 9, 14, 9)
        }
        skillRow.addView(
            makeText(ctx, "${Localization.tradeSkillLabel(lang)}: ${engine.player.tradeSkillLevel}/6", 12f, 0xFF38BDF8.toInt(), true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val trainCost = 800 * engine.player.tradeSkillLevel
        skillRow.addView(
            makeButton(
                ctx, "${Localization.trainSkillLabel(lang)} (${trainCost} CR)", 0xFF0284C7.toInt(),
                enabled = engine.player.tradeSkillLevel < 6 && engine.player.credits >= trainCost
            ) {
                if (engine.trainTradeSkill()) onChanged()
            }
        )
        box.addView(skillRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = 6
        })

        // ----------------------------------------------------------------
        // 7. Haul, courier, passenger contracts (#413, #427, #433, #434)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "📋 ${Localization.contractBoardTitle(lang)}", 0xFFFACC15.toInt()))
        for (contract in engine.generateHaulContracts()) {
            if (contract.completed) continue
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFFACC15.toInt())
                setPadding(14, 8, 14, 8)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, contract.resource.nameAr, contract.resource.nameEn)} — ${contract.requiredTons} t",
                    11.5f, 0xFFFACC15.toInt(), true
                )
            )
            info.addView(
                makeText(
                    ctx,
                    "→ ${Localization.text(lang, contract.destNameAr, contract.destNameEn)} | ${contract.rewardPerTon} CR/t | ⏱ ${contract.hoursLeft.toInt()}h",
                    10f, 0xFFCBD5E1.toInt()
                )
            )
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(
                makeButton(
                    ctx, Localization.acceptBtn(lang), 0xFF0F766E.toInt(),
                    enabled = !contract.accepted
                ) {
                    if (engine.acceptHaulContract(contract.id)) onChanged()
                }
            )
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }
        for (active in engine.player.haulContracts.filter { !it.completed }) {
            box.addView(
                makeButton(
                    ctx,
                    "${Localization.deliverBtn(lang)} ${active.resource.nameEn} (${active.deliveredTons}/${active.requiredTons})",
                    0xFF15803D.toInt(),
                    enabled = active.destSeed == engine.player.currentSystemSeed && (engine.player.cargo[active.resource] ?: 0) > 0
                ) {
                    if (engine.deliverHaulCargo(active.id) > 0) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 5
                }
            )
        }
        for (courier in engine.generateCourierContracts()) {
            if (courier.delivered) continue
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF22D3EE.toInt())
                setPadding(14, 7, 14, 7)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, Localization.text(lang, courier.titleAr, courier.titleEn), 11.5f, 0xFF67E8F9.toInt(), true))
            info.addView(
                makeText(
                    ctx,
                    "${courier.rewardCredits} CR → ${Localization.text(lang, courier.destNameAr, courier.destNameEn)} | ⏱ ${courier.hoursLeft.toInt()}h",
                    10f, 0xFF94A3B8.toInt()
                )
            )
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(
                makeButton(ctx, Localization.acceptBtn(lang), 0xFF0284C7.toInt(), enabled = !courier.accepted) {
                    if (engine.acceptCourierContract(courier.id)) onChanged()
                }
            )
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }
        if (engine.player.courierContracts.any { it.destSeed == engine.player.currentSystemSeed }) {
            box.addView(
                makeButton(ctx, "📨 ${Localization.deliverBtn(lang)} (${Localization.courierTitle(lang)})", 0xFF15803D.toInt()) {
                    if (engine.deliverCourierContracts() > 0) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 6
                }
            )
        }

        // ----------------------------------------------------------------
        // 8. Passengers, cabbins & in-flight requests (#432, #433, #434)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🛏 ${Localization.passengerTitle(lang)}", 0xFFC084FC.toInt()))
        box.addView(
            makeButton(
                ctx,
                "${Localization.text(lang, "تركيب مقصورة ركاب", "Install passenger cabin")} (${engine.player.passengerCabins}/3)",
                0xFF7E22CE.toInt(),
                enabled = engine.player.passengerCabins < 3 && engine.player.credits >= 1600 + engine.player.passengerCabins * 900
            ) {
                if (engine.buyPassengerCabin()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            }
        )
        for (pax in engine.pendingPassengerOffers().take(3)) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFC084FC.toInt())
                setPadding(14, 8, 14, 8)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, "${pax.nameEn}", 11.5f, 0xFFE9D5FF.toInt(), true))
            info.addView(
                makeText(
                    ctx,
                    "${pax.rewardCredits} CR → ${Localization.text(lang, pax.destNameAr, pax.destNameEn)}\n${Localization.text(lang, pax.requestAr, pax.requestEn)}",
                    10f, 0xFF94A3B8.toInt()
                )
            )
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(
                makeButton(ctx, Localization.acceptBtn(lang), 0xFF6D28D9.toInt(), enabled = engine.player.hasPassengerCargoSpace()) {
                    if (engine.acceptPassengerContract(pax.id)) onChanged()
                }
            )
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }
        for (pax in engine.player.passengerContracts.filter { it.accepted && !it.delivered }) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(14, 5, 14, 5)
            }
            row.addView(
                makeText(
                    ctx,
                    "${pax.nameEn} ❤ ${pax.satisfaction}% → ${pax.destNameEn}",
                    10.5f, 0xFFE9D5FF.toInt()
                ),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            if (!pax.requestFulfilled) {
                row.addView(
                    makeButton(ctx, "✅ ${Localization.text(lang, "لبّ الطلب", "Fulfil")}", 0xFF15803D.toInt()) {
                        if (engine.fulfilPassengerRequest(pax.id)) onChanged()
                    }
                )
            }
            box.addView(row)
        }
        if (engine.player.passengerContracts.any { it.destSeed == engine.player.currentSystemSeed }) {
            box.addView(
                makeButton(ctx, "🚏 ${Localization.deliverBtn(lang)} ${Localization.passengerTitle(lang)}", 0xFF0F766E.toInt()) {
                    if (engine.deliverPassengers() > 0) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = 4
                    bottomMargin = 6
                }
            )
        }

        // ----------------------------------------------------------------
        // 9. Automated trade fleet & P&L (#410, #411, #447)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🚚 ${Localization.fleetTitle(lang)}", 0xFF34D399.toInt()))
        box.addView(
            makeButton(
                ctx,
                "${Localization.text(lang, "شراء سفينة شحن آلي", "Buy automated trade ship")} (${engine.tradeShipPrice(engine.player.tradeFleetShips.size)} CR)",
                0xFF0F766E.toInt(),
                enabled = engine.player.tradeFleetShips.size < 3 &&
                    engine.player.credits >= engine.tradeShipPrice(engine.player.tradeFleetShips.size)
            ) {
                if (engine.buyTradeFleetShip()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            }
        )
        for ((idx, ship) in engine.player.tradeFleetShips.withIndex()) {
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF34D399.toInt())
                setPadding(14, 8, 14, 8)
            }
            card.addView(makeText(ctx, "${Localization.text(lang, ship.nameAr, ship.nameEn)} — ${Localization.text(lang, ship.captainAr, ship.captainEn)}", 11.5f, 0xFF6EE7B7.toInt(), true))
            card.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, ship.resource.nameAr, ship.resource.nameEn)} | ${ship.cargoTons} t | ${Localization.text(lang, "أرباح كلية", "Total profit")}: ${ship.earnedTotal} CR | ${Localization.text(lang, "آخر رحلة", "Last run")}: ${ship.lastRunProfit} CR",
                    10f, 0xFFCBD5E1.toInt()
                )
            )
            card.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, "هجمات قراصنة", "Pirate attacks")}: ${ship.attackedRuns} | ${Localization.text(lang, "أضرار", "Damage")}: ${ship.damagedPct.toInt()}%",
                    10f, if (ship.attackedRuns > 0) 0xFFFCA5A5.toInt() else 0xFF94A3B8.toInt()
                )
            )
            card.addView(
                makeButton(ctx, "🔄 ${Localization.text(lang, "تغيير خط الشحن", "Reassign route")}", 0xFF0369A1.toInt()) {
                    val next = ResourceType.entries[(ship.resource.ordinal + 1) % ResourceType.entries.size]
                    if (engine.setTradeFleetRoute(idx, next)) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = 4
                }
            )
            box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }
        box.addView(sectionHeader(ctx, lang, "📉 ${Localization.pnlTitle(lang)}", 0xFFF87171.toInt()))
        for (entry in engine.player.pnlLedger.takeLast(5).reversed()) {
            val netColor = if (entry.net >= 0) 0xFF34D399.toInt() else 0xFFF87171.toInt()
            box.addView(
                makeText(
                    ctx,
                    "D${entry.day} — ${Localization.text(lang, "إيراد", "Revenue")}: ${entry.revenue} | ${Localization.text(lang, "مصروف", "Expense")}: ${entry.expenses} | ${Localization.text(lang, "صافي", "Net")}: ${entry.net}",
                    10.5f, netColor
                )
            )
        }
        val stats = engine.tradeStatistics()
        box.addView(
            makeText(
                ctx,
                "${Localization.statsTitle(lang)}: ${stats.totalTons} t | ${Localization.text(lang, "أغلى صفقة", "Biggest deal")}: ${stats.biggestDealCredits} CR | ${Localization.text(lang, "ربح/سنة ضوئية", "Profit/ly")}: ${String.format("%.1f", stats.profitPerLy)}",
                10.5f, 0xFFFACC15.toInt()
            ).apply { setPadding(0, 4, 0, 10) }
        )

        // ----------------------------------------------------------------
        // 10. Consumable shop & component maintenance (#428, #421, #432, #449)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🧰 ${Localization.shopTitle(lang)}", 0xFF38BDF8.toInt()))
        for (type in ConsumableType.entries) {
            if (st != null && st.techTier < type.minTechTier) continue
            val affordable = if (type.engineerPrice > 0) engine.player.secondaryCurrency >= type.engineerPrice
            else engine.player.credits >= type.price
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF38BDF8.toInt())
                setPadding(14, 7, 14, 7)
            }
            row.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, type.nameAr, type.nameEn)} — ${if (type.engineerPrice > 0) "${type.engineerPrice} ${Localization.eliteCreditsLabel(lang)}" else "${type.price} CR"}",
                    11f, Color.WHITE, true
                ),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(
                makeButton(ctx, Localization.buyBtn(lang), 0xFF0369A1.toInt(), enabled = affordable) {
                    if (engine.buyConsumable(type)) onChanged()
                }
            )
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 4
            })
        }
        if (!engine.player.radiationShieldingOwned) {
            box.addView(
                makeButton(
                    ctx, "☢ ${Localization.text(lang, "حاويات رصاصية للحمولات الإشعاعية", "Lead-shielded radioactive cargo racks")} (2400 CR)",
                    0xFFB45309.toInt(),
                    enabled = engine.player.credits >= 2400
                ) {
                    if (engine.buyRadiationShielding()) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = 2
                    bottomMargin = 6
                }
            )
        }
        box.addView(
            makeButton(ctx, "⚡ ${Localization.quickRearmBtn(lang)} (420 CR)", 0xFF0F766E.toInt(), enabled = engine.player.credits >= 420) {
                if (engine.quickRearm()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 8
            }
        )

        box.addView(sectionHeader(ctx, lang, "🔧 ${Localization.maintenanceTitle(lang)}", 0xFFF59E0B.toInt()))
        for (comp in engine.player.wearComponents) {
            val color = when {
                comp.wearPct >= 85f -> 0xFFF87171.toInt()
                comp.wearPct >= 55f -> 0xFFFACC15.toInt()
                else -> 0xFF34D399.toInt()
            }
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(14, 5, 14, 5)
            }
            row.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, comp.nameAr, comp.nameEn)} — ${comp.wearPct.toInt()}% ${if (comp.needsReplacement) "⚠" else ""}",
                    11f, color, true
                ),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(
                makeButton(
                    ctx, "${Localization.text(lang, "تبديل", "Replace")} (${comp.replacementCost})",
                    0xFFB45309.toInt(),
                    enabled = comp.wearPct > 5f && engine.player.credits >= comp.replacementCost
                ) {
                    if (engine.replaceWornComponent(comp.id)) onChanged()
                }
            )
            box.addView(row)
        }

        // ----------------------------------------------------------------
        // 11. Auctions, sieges, sabotage, salvage, charity, home station (#420, #424, #438, #440, #441, #448, #450)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🔨 ${Localization.auctionTitle(lang)}", 0xFFFACC15.toInt()))
        val auctions = sys.auctions.filter { !it.sold }
        if (auctions.isEmpty()) {
            box.addView(makeText(ctx, Localization.text(lang, "لا مزادات نشطة حالياً", "No active auctions"), 11f, 0xFF94A3B8.toInt()))
        } else {
            for (lot in auctions) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFFACC15.toInt())
                    setPadding(14, 7, 14, 7)
                }
                val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                info.addView(makeText(ctx, Localization.text(lang, lot.titleAr, lot.titleEn), 11f, 0xFFFACC15.toInt(), true))
                info.addView(makeText(ctx, "${Localization.text(lang, "المزايدة الحالية", "Current bid")}: ${lot.currentBid} CR | ⏱ ${lot.hoursLeft.toInt()}h", 10f, 0xFF94A3B8.toInt()))
                row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(
                    makeButton(
                        ctx, Localization.bidBtn(lang), 0xFFB45309.toInt(),
                        enabled = engine.player.credits >= lot.currentBid + 60
                    ) {
                        if (engine.placeAuctionBid(lot.id, lot.currentBid + 120)) onChanged()
                    }
                )
                box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 5
                })
            }
        }

        box.addView(sectionHeader(ctx, lang, "⚔ ${Localization.siegeTitle(lang)}", 0xFFEF4444.toInt()))
        for (res in listOf(ResourceType.HYDROGEN_FUEL, ResourceType.MED_SUPPLIES, ResourceType.WEAPONS)) {
            val active = sys.marketSieges.any { it.resource == res }
            box.addView(
                makeButton(
                    ctx,
                    "${if (active) "🔥" else "🧨"} ${Localization.seizeStationBtn(lang)}: ${Localization.text(lang, res.nameAr, res.nameEn)}",
                    0xFF7F1D1D.toInt(),
                    enabled = !active
                ) {
                    if (engine.launchMarketSiege(res)) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 4
                }
            )
        }
        box.addView(
            makeButton(ctx, "🏴‍☠️ ${Localization.sabotageTitle(lang)}", 0xFF7E22CE.toInt(), enabled = sys.giantHaulers.any { it.alive }) {
                if (engine.sabotageRivalConvoy()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            }
        )
        box.addView(sectionHeader(ctx, lang, "♻ ${Localization.salvageTitle(lang)}", 0xFF34D399.toInt()))
        for (kind in listOf("weapon", "engine", "module")) {
            val label = when (kind) {
                "weapon" -> Localization.text(lang, "تدوير أسلحة غير مستخدمة", "Recycle unused weapons")
                "engine" -> Localization.text(lang, "تدوير محركات قديمة", "Recycle old engines")
                else -> Localization.text(lang, "تدوير وحدات نخبوية", "Recycle elite modules")
            }
            box.addView(
                makeButton(ctx, "♻ $label", 0xFF0F766E.toInt()) {
                    if (engine.recycleModules(kind) > 0) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 4
                }
            )
        }
        box.addView(sectionHeader(ctx, lang, "❤ ${Localization.charitiesTitle(lang)}", 0xFFEC4899.toInt()))
        box.addView(
            makeButton(ctx, Localization.donateBtn(lang), 0xFFBE185D.toInt(), enabled = engine.player.credits >= 500) {
                if (engine.donateToCharity(500)) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            }
        )
        val isHome = st != null && engine.player.homeStationId == st.id
        box.addView(
            makeButton(
                ctx,
                if (isHome) "🏠 ${Localization.text(lang, "محطتك الأم", "Your home station")} (${engine.player.homeStationLoyaltyPts}/40)"
                else "🏠 ${Localization.homeStationBtn(lang)}",
                0xFF0284C7.toInt(),
                enabled = !isHome
            ) {
                if (engine.setHomeStation()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 6
            }
        )

        // ----------------------------------------------------------------
        // 12. Rare goods, geo data, mining rights, escort, refuel jobs (#435, #443, #444, #445, #419)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "💎 ${Localization.rareGoodsTitle(lang)}", 0xFFF472B6.toInt()))
        for (good in sys.rareGoodsMarket) {
            val held = engine.player.rareGoodsHeld[good.id] ?: 0
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFFF472B6.toInt())
                setPadding(14, 7, 14, 7)
            }
            row.addView(
                makeText(ctx, "${Localization.text(lang, good.nameAr, good.nameEn)} (+${good.exportBonus} CR) ×$held", 11f, 0xFFFBCFE8.toInt(), true),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(
                makeButton(ctx, Localization.buyBtn(lang), 0xFF0369A1.toInt(), enabled = engine.player.credits >= 220 && engine.player.freeCargo() >= 1) {
                    if (engine.buyRareGood(good.id)) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = 4 }
            )
            row.addView(
                makeButton(ctx, Localization.text(lang, "تصدير", "Export"), 0xFFBE185D.toInt(), enabled = held > 0) {
                    if (engine.sellRareGoods(good.id, 1) > 0) onChanged()
                }
            )
            box.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            })
        }

        box.addView(sectionHeader(ctx, lang, "🗺 ${Localization.geoDataTitle(lang)}", 0xFF22D3EE.toInt()))
        box.addView(
            makeButton(ctx, "🛰 ${Localization.text(lang, "مسح وإدراج بيانات كوكب", "Scan & list planet data")}", 0xFF0E7490.toInt()) {
                if (engine.listGeographicData() > 0) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 5
            }
        )
        for (listing in engine.player.geoDataListings) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(14, 5, 14, 5)
            }
            row.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, listing.planetNameAr, listing.planetNameEn)} — ${listing.valueCredits * (if (listing.rare) 2 else 1)} CR${if (listing.rare) " ⭐" else ""}",
                    10.5f, 0xFF67E8F9.toInt()
                ),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(
                makeButton(ctx, Localization.text(lang, "بيع", "Sell"), 0xFFB45309.toInt()) {
                    if (engine.sellGeoData(listing.id) > 0) onChanged()
                }
            )
            box.addView(row)
        }

        box.addView(sectionHeader(ctx, lang, "⛏ ${Localization.miningRightsTitle(lang)}", 0xFFF59E0B.toInt()))
        box.addView(
            makeButton(ctx, "${Localization.text(lang, "شراء حقوق تنقيب حصرية", "Buy exclusive mining rights")} (2100 CR)", 0xFFB45309.toInt(), enabled = engine.player.credits >= 2100) {
                if (engine.buyMiningRights()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 4
            }
        )
        for (claim in engine.player.miningRightsClaims) {
            box.addView(
                makeText(
                    ctx,
                    "⛏ ${Localization.text(lang, claim.nameAr, claim.nameEn)} — ${Localization.text(lang, claim.resource.nameAr, claim.resource.nameEn)} +${claim.dailyYield}/day (${claim.daysLeft}d)",
                    10.5f, 0xFFFCD34D.toInt()
                )
            )
        }

        box.addView(sectionHeader(ctx, lang, "🛡 ${Localization.escrowTitle(lang)}", 0xFFA855F7.toInt()))
        box.addView(
            makeButton(ctx, "🛡 ${Localization.text(lang, "استئجار مرافقة مسلحة", "Hire armed escort")} (980 CR)", 0xFF6D28D9.toInt(), enabled = engine.player.credits >= 980 && engine.player.escortContracts.size < 2) {
                if (engine.hireEscort()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 4
            }
        )
        for (escort in engine.player.escortContracts) {
            box.addView(
                makeText(
                    ctx,
                    "🛡 ${Localization.text(lang, escort.callsignAr, escort.callsignEn)} — FP ${escort.firepower} | ${escort.daysLeft}d",
                    10.5f, 0xFFD8B4FE.toInt()
                )
            )
        }
        if (sys.refuelJobs.any { !it.rescued }) {
            box.addView(
                makeButton(ctx, "⛽ ${Localization.text(lang, "إنقاذ وتزويد سفينة منقطعة", "Rescue & refuel stranded ship")}", 0xFF15803D.toInt()) {
                    if (engine.rescueStrandedShip() > 0) onChanged()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = 4
                    bottomMargin = 6
                }
            )
        }

        // ----------------------------------------------------------------
        // 13. Smuggling & contraband handling (#414, #432, #416)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🕶 ${Localization.text(lang, "التهريب والتخفي", "Smuggling & Stealth")}", 0xFFEF4444.toInt()))
        if (engine.contrabandAboardCheck()) {
            box.addView(makeText(ctx, Localization.contrabandWarn(lang), 11f, 0xFFF87171.toInt(), true).apply { setPadding(0, 0, 0, 6) })
        }
        box.addView(
            makeButton(ctx, "🕶 ${Localization.smugglerBtn(lang)}", 0xFF7F1D1D.toInt()) {
                if (engine.armStealthSmuggling()) onChanged()
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 4
            }
        )

        // ----------------------------------------------------------------
        // 14. Station-tier ship availability (#450)
        // ----------------------------------------------------------------
        box.addView(sectionHeader(ctx, lang, "🚀 ${Localization.text(lang, "توفر السفن بحسب تطور المحطة", "Ship availability by station tier")}", 0xFF38BDF8.toInt()))
        for ((hull, available) in engine.stationShipCatalog()) {
            box.addView(
                makeText(
                    ctx,
                    "${if (available) "✅" else "🚫"} ${Localization.text(lang, hull.nameAr, hull.nameEn)}",
                    10.5f,
                    if (available) 0xFF34D399.toInt() else 0xFF64748B.toInt()
                )
            )
        }
    }

    /** (#404) Tiny 7-day sparkline chart for a commodity price history. */
    private fun sparklineView(ctx: Context, history: List<com.lotm.spaceodyssey.game.PriceHistoryPoint>): View {
        val barHolder = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 6, 0, 0)
        }
        if (history.isEmpty()) return barHolder
        val maxPrice = history.maxOf { it.price }.coerceAtLeast(1)
        val minPrice = history.minOf { it.price }
        val span = (maxPrice - minPrice).coerceAtLeast(1)
        for (p in history) {
            val frac = ((p.price - minPrice).toFloat() / span).coerceIn(0f, 1f)
            val col = if (frac > 0.66f) 0xFF34D399.toInt() else if (frac > 0.33f) 0xFFFACC15.toInt() else 0xFFF87171.toInt()
            val bar = View(ctx).apply { setBackgroundColor(col) }
            barHolder.addView(bar, LinearLayout.LayoutParams(0, (10 + (frac * 26).toInt()), 1f).apply {
                marginEnd = 2
            })
        }
        return barHolder
    }

    private fun buildGalNetDiplomacyTab(ctx: Context, engine: GameEngine, box: LinearLayout, onChanged: () -> Unit) {
        val lang = engine.language
        val sys = engine.currentSystem()
        val p = engine.player

        // 1. System Power, Economy, Law, Colonization & War Card
        val sysCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), sys.controllingFaction.bannerColorInt)
            setPadding(14, 10, 14, 10)
        }
        val facStr = Localization.text(lang, sys.controllingFaction.nameAr, sys.controllingFaction.nameEn)
        val govStr = Localization.text(lang, sys.government.nameAr, sys.government.nameEn)
        val econStr = Localization.text(lang, sys.econState.nameAr, sys.econState.nameEn)
        val lawStr = Localization.text(lang, sys.lawLevel.nameAr, sys.lawLevel.nameEn)
        sysCard.addView(makeText(ctx, "🏛 $facStr ($govStr)", 13.5f, sys.controllingFaction.bannerColorInt, true))
        sysCard.addView(
            makeText(
                ctx,
                "📊 $econStr | ⚖ $lawStr | 🛰 ${Localization.text(lang, "تقدم الاستعمار", "Colonization")}: ${p.colonizationProgress}% | 🏅 ${Localization.text(lang, "رتبة المستكشفين", "Explorers Rank")}: ${p.explorersGuildRank}",
                10.8f,
                0xFFCBD5E1.toInt()
            ).apply { setPadding(0, 4, 0, 6) }
        )

        val quickRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        if (sys.festivalRaceActive) {
            val raceBtn = makeButton(ctx, Localization.btnFestivalRace(lang), 0xFFB45309.toInt()) {
                if (engine.startFestivalRace()) onChanged()
            }
            quickRow.addView(raceBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 6 })
        }
        if (sys.atBorderWarWith != null) {
            val warBtn = makeButton(ctx, Localization.text(lang, "⚔ إنهاء معركة الحدود", "⚔ Advance Border War"), 0xFF991B1B.toInt()) {
                engine.advanceBorderWarTick()
                onChanged()
            }
            quickRow.addView(warBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 6 })
        }
        if (!p.miningSyndicateMember) {
            val mineBtn = makeButton(ctx, Localization.text(lang, "⛏ انضمام لنقابة التعدين (600 CR)", "⛏ Join Mining Syndicate (600 CR)"), 0xFFB45309.toInt(), enabled = p.credits >= 600) {
                if (engine.joinMiningSyndicate()) onChanged()
            }
            quickRow.addView(mineBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 6 })
        }
        if (p.playerBountyCredits > 0 || p.notorietyLevel > 0) {
            val fee = (p.playerBountyCredits * 1.15f).toInt().coerceAtLeast(250)
            val brkBtn = makeButton(ctx, Localization.text(lang, "⚖ تسوية الوسطاء (-$fee CR)", "⚖ Broker Settle (-$fee CR)"), 0xFF6D28D9.toInt(), enabled = p.credits >= fee) {
                if (engine.payBountiesViaInterstellarBroker()) onChanged()
            }
            quickRow.addView(brkBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        if (quickRow.childCount > 0) sysCard.addView(quickRow)
        box.addView(sysCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 })

        // 2. GalNet Live News Ticker (#399)
        box.addView(makeText(ctx, Localization.text(lang, "📡 نشرة أخبار المجرة الحية (GalNet)", "📡 GalNet Live Galactic News"), 13f, 0xFFFACC15.toInt(), true))
        val newsItems = p.activeGalNetNews.take(4)
        if (newsItems.isEmpty()) {
            box.addView(makeText(ctx, Localization.text(lang, "لا توجد نشرات عاجلة حالياً — استكشف المجرة!", "No breaking GalNet dispatches yet."), 10.5f, 0xFF94A3B8.toInt()))
        } else {
            for (n in newsItems) {
                val nCard = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF334155.toInt())
                    setPadding(12, 8, 12, 8)
                }
                nCard.addView(makeText(ctx, "[${n.timestampLabel}] ${Localization.text(lang, n.headlineAr, n.headlineEn)}", 11.5f, 0xFF38BDF8.toInt(), true))
                nCard.addView(makeText(ctx, Localization.text(lang, n.bodyAr, n.bodyEn), 10.2f, 0xFFCBD5E1.toInt()))
                box.addView(nCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 4; bottomMargin = 4 })
            }
        }

        // 3. NPC Branched Diplomacy & Conversations (#371, #374, #383, #398)
        box.addView(makeText(ctx, Localization.text(lang, "💬 المحادثات الدبلوماسية والعملاء", "💬 Diplomatic Envoys & Faction Leaders"), 13f, 0xFF34D399.toInt(), true).apply { setPadding(0, 8, 0, 4) })
        val npcRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        for (role in NpcRole.entries) {
            val btn = makeButton(ctx, "${role.portraitEmoji} ${Localization.text(lang, role.titleAr.split(" ").firstOrNull() ?: role.titleAr, role.titleEn.split(" ").firstOrNull() ?: role.titleEn)}", 0xFF1E293B.toInt()) {
                showNpcRoleDialog(ctx, engine, role, onChanged)
            }
            npcRow.addView(btn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(2, 0, 2, 0) })
        }
        box.addView(npcRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 })

        // 4. Alien Language Lexicon & Ancient Guardian Artifacts (#379, #380)
        val lexPct = (p.alienLexiconWords * 10).coerceIn(0, 100)
        val sampleTrans = engine.decodeAlienSpeech("السلام عبر النجوم لقادة التحالف", "Peace across stars for worthy commanders")
        val alienCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF2DD4BF.toInt())
            setPadding(12, 10, 12, 10)
        }
        alienCard.addView(
            makeText(
                ctx,
                Localization.text(
                    lang,
                    "📖 قاموس أوريليا: ${p.alienLexiconWords} مفردة ($lexPct%) | ⛩ آثار الحارس القديم: ${p.guardianArtifactsCollected}/5",
                    "📖 Aurelian Lexicon: ${p.alienLexiconWords} words ($lexPct%) | ⛩ Guardian Artifacts: ${p.guardianArtifactsCollected}/5"
                ),
                12f,
                0xFF2DD4BF.toInt(),
                true
            )
        )
        alienCard.addView(makeText(ctx, "💬 $sampleTrans", 10.8f, 0xFFA7F3D0.toInt()).apply { setPadding(0, 4, 0, 6) })
        for (hm in AlienHybridModule.entries) {
            val unlocked = p.unlockedHybridModules.contains(hm)
            val relics = p.cargo[ResourceType.ALIEN_RELICS] ?: 0
            val hmRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 4, 0, 4)
            }
            val hmInf = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            hmInf.addView(makeText(ctx, Localization.text(lang, hm.nameAr, hm.nameEn), 11.5f, Color.WHITE, true))
            hmInf.addView(makeText(ctx, "${Localization.text(lang, hm.descAr, hm.descEn)} (${hm.relicCost} Relics + ${hm.creditCost} CR)", 10f, 0xFF94A3B8.toInt()))
            hmRow.addView(hmInf, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val hmBtn = makeButton(
                ctx,
                if (unlocked) "✓ ${Localization.equipped(lang)}" else Localization.buy(lang),
                if (unlocked) 0xFF15803D.toInt() else 0xFF0F766E.toInt(),
                enabled = !unlocked && relics >= hm.relicCost && p.credits >= hm.creditCost
            ) {
                if (engine.unlockAlienHybridModule(hm)) onChanged()
            }
            hmRow.addView(hmBtn)
            alienCard.addView(hmRow)
        }
        box.addView(alienCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 })

        // 5. Secret Grade-6 Engineers (#375)
        box.addView(makeText(ctx, Localization.text(lang, "🔧 المهندسون السريون (ترقية فوق-قياسية Lv 6)", "🔧 Secret Galactic Engineers (Grade-6 Overdrive)"), 13f, 0xFFC084FC.toInt(), true))
        val engCost = 1_600 + p.engineerOverdriveCount * 750
        for (spec in EngineerSpecialist.entries) {
            val curLvl = p.upgrades[spec.upgradeTarget] ?: 1
            val sRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF1E293B.toInt())
                setPadding(12, 8, 12, 8)
            }
            val sInf = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            sInf.addView(makeText(ctx, "${Localization.text(lang, spec.nameAr, spec.nameEn)} [Lv $curLvl/6]", 11.8f, Color.WHITE, true))
            sInf.addView(makeText(ctx, Localization.text(lang, spec.specialtyAr, spec.specialtyEn), 10f, 0xFFCBD5E1.toInt()))
            sRow.addView(sInf, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val sBtn = makeButton(ctx, if (curLvl >= 6) "MAX G6" else "$engCost CR", 0xFF6D28D9.toInt(), enabled = curLvl < 6 && p.credits >= engCost) {
                if (engine.engineerOverdriveUpgrade(spec)) onChanged()
            }
            sRow.addView(sBtn)
            box.addView(sRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 4 })
        }

        // 6. All 9 Major Factions Standings, Ranks, Permits & Exploration Data Delivery (#351-#370)
        box.addView(makeText(ctx, Localization.text(lang, "⭐ سمعة الفصائل التسعة والتصاريح", "⭐ 9 Major Faction Standings & Permits"), 13f, 0xFF38BDF8.toInt(), true).apply { setPadding(0, 10, 0, 4) })
        for (fac in MajorFaction.entries) {
            val rep = p.factionReputation[fac] ?: 0
            val rank = p.factionMilitaryRank[fac] ?: 0
            val tier = p.factionTier(fac)
            val hasPerm = p.grantedPermits.contains(fac)
            val fRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), fac.bannerColorInt)
                setPadding(12, 8, 12, 8)
            }
            val fInf = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            val permIcon = if (hasPerm) "🔓" else "🔒"
            fInf.addView(makeText(ctx, "$permIcon ${Localization.text(lang, fac.nameAr, fac.nameEn)}", 12f, fac.bannerColorInt, true))
            fInf.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, tier.nameAr, tier.nameEn)} ($rep) | ${Localization.text(lang, "الرتبة", "Rank")} $rank | -${tier.discountPct}%",
                    10.2f,
                    tier.badgeColor
                )
            )
            fRow.addView(fInf, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val dataBtn = makeButton(ctx, Localization.text(lang, "تسليم بيانات", "Sell Data"), 0xFF0284C7.toInt()) {
                val earned = engine.deliverExplorationDataToFaction(fac)
                engine.showBanner("+$earned CR (${Localization.text(lang, fac.nameAr, fac.nameEn)})")
                onChanged()
            }
            fRow.addView(dataBtn)
            box.addView(fRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 4 })
        }
    }

    private fun showNpcRoleDialog(ctx: Context, engine: GameEngine, role: NpcRole, onChanged: () -> Unit) {
        val lang = engine.language
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(24, 18, 24, 18)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, "${role.portraitEmoji} ${Localization.text(lang, role.titleAr, role.titleEn)}", 16f, role.moodColor, true))
        val introText = if (role == NpcRole.ALIEN_ENVOY) {
            engine.decodeAlienSpeech(
                "مرحباً بك أيها القائد البشري نحن نبحث عن حلفاء للعلم والسلام في المجرة",
                "Greetings human commander we seek worthy allies for cosmic harmony and star wisdom"
            )
        } else {
            Localization.text(
                lang,
                "قناة تواصل مشفرة مفتوحة. اختر مسارك الدبلوماسي بحذر:",
                "Encrypted diplomatic hail open. Choose your response carefully:"
            )
        }
        val msgTv = makeText(ctx, introText, 12f, 0xFFCBD5E1.toInt()).apply { setPadding(0, 8, 0, 12) }
        root.addView(msgTv)

        lateinit var npcDlg: AlertDialog
        val options = engine.buildNpcDialogOptions(role)
        for (opt in options) {
            val btn = makeButton(ctx, Localization.text(lang, opt.labelAr, opt.labelEn), 0xFF0E7490.toInt()) {
                val result = engine.applyNpcDialogChoice(role, opt)
                msgTv.text = result
                msgTv.setTextColor(0xFF34D399.toInt())
                engine.showBanner(result, 3.0f)
                onChanged()
            }
            root.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 8 })
        }
        val closeBtn = makeButton(ctx, Localization.close(lang), 0xFF334155.toInt()) { npcDlg.dismiss() }
        root.addView(closeBtn)

        npcDlg = AlertDialog.Builder(ctx).setView(withDialogText(root, engine)).create()
        npcDlg.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.80f).toInt()
        npcDlg.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun showFactionsGalNetDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(24, 18, 24, 18)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, Localization.tabGalNetDiplomacy(lang), 16f, 0xFFC084FC.toInt(), true))
        val scroll = ScrollView(ctx).apply {
            val h = (ctx.resources.displayMetrics.heightPixels * 0.58f).toInt().coerceAtLeast(240)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h)
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll)

        lateinit var dlg: AlertDialog
        fun refresh() {
            box.removeAllViews()
            buildGalNetDiplomacyTab(ctx, engine, box) {
                refresh()
                onSaved()
            }
        }
        val closeBtn = makeButton(ctx, Localization.close(lang), 0xFF334155.toInt()) { dlg.dismiss() }
        root.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })
        dlg = AlertDialog.Builder(ctx).setView(withDialogText(root, engine)).create()
        dlg.setOnDismissListener { engine.paused = false; onSaved() }
        refresh()
        dlg.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.88f).toInt()
        dlg.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun showGalaxyMapDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(24, 18, 24, 18)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, Localization.galaxyMapTitle(lang), 15.5f, 0xFFC084FC.toInt(), true))
        val subTv = makeText(
            ctx,
            Localization.text(
                lang,
                "اضغط على أي منطقة في المجرة لمسح النجوم أو اختر نظاماً للقفز الفائق | الوقود: ${engine.player.fuel.toInt()}%",
                "Tap anywhere in the Milky Way to scan sectors (~100B Stars) | Fuel: ${engine.player.fuel.toInt()}%"
            ),
            11f,
            0xFFFACC15.toInt()
        ).apply { setPadding(0, 4, 0, 8) }
        root.addView(subTv)

        val bodyRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            val h = (ctx.resources.displayMetrics.heightPixels * 0.50f).toInt().coerceAtLeast(220)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h)
        }

        val listScroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.15f)
        }
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        listScroll.addView(listBox)

        lateinit var dialog: AlertDialog

        fun populateStars(stars: List<StarSummary>) {
            listBox.removeAllViews()
            val curSeed = engine.currentSystem().seed
            val curPosLy = engine.currentSystem().galPosLy

            for (st in stars) {
                val isCurrent = st.seed == curSeed
                val distLy = st.galPosLy.distanceTo(curPosLy)
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = sciFiCardBg(
                        fill = if (isCurrent) 0xFF1E1B4B.toInt() else 0xFF0F172A.toInt(),
                        stroke = when {
                            st.starKind == StarKind.BLACK_HOLE -> 0xFFF97316.toInt()
                            st.starKind == StarKind.QUASAR -> 0xFF38BDF8.toInt()
                            st.starKind == StarKind.MAGNETAR || st.starKind == StarKind.PULSAR -> 0xFFA855F7.toInt()
                            st.starKind == StarKind.WOLF_RAYET -> 0xFF2DD4BF.toInt()
                            st.starKind == StarKind.RED_SUPERGIANT -> 0xFFEF4444.toInt()
                            st.storyIndex >= 0 -> 0xFFFACC15.toInt()
                            else -> 0xFF334155.toInt()
                        }
                    )
                    setPadding(12, 10, 12, 10)
                }
                val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                val starsStr = "★".repeat(st.dangerLevel)
                val icon = when (st.starKind) {
                    StarKind.BLACK_HOLE -> "⚫ "
                    StarKind.QUASAR -> "◈ "
                    StarKind.MAGNETAR -> "✦ "
                    StarKind.PULSAR -> "⚡ "
                    StarKind.WHITE_DWARF -> "◇ "
                    StarKind.RED_SUPERGIANT -> "🔴 "
                    StarKind.WOLF_RAYET -> "💠 "
                    StarKind.BROWN_DWARF -> "🟤 "
                    StarKind.CARBON_STAR -> "♦ "
                    StarKind.BLACK_DWARF -> "◆ "
                    StarKind.NOVA_REMNANT -> "💥 "
                    StarKind.NORMAL -> ""
                }
                info.addView(makeText(ctx, "$icon${Localization.text(lang, st.nameAr, st.nameEn)} $starsStr", 12.2f, Color.WHITE, true))
                val facShort = Localization.text(lang, st.controllingFaction.nameAr, st.controllingFaction.nameEn)
                val econShort = Localization.text(lang, st.econState.nameAr, st.econState.nameEn)
                val permitNeed = st.requiresPermit && st.permitFaction != null && !engine.player.grantedPermits.contains(st.permitFaction)
                val permTag = if (permitNeed) " | 🔒 ${Localization.text(lang, "يتطلب تصريح", "PERMIT")}" else ""
                info.addView(makeText(ctx, "${String.format("%,.1f ly", distLy)} | ${st.spectralClass} | ${st.tempKelvin}K | ${String.format("%.1f M☉", st.massSolar)}", 10.2f, 0xFF38BDF8.toInt()))
                info.addView(makeText(ctx, "$facShort · $econShort$permTag", 9.8f, if (permitNeed) 0xFFF87171.toInt() else st.controllingFaction.bannerColorInt))
                card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

                val canJump = !isCurrent && !permitNeed && (engine.player.fuel >= 18f || engine.player.fsdSupercharge >= 3.5f)
                val btn = makeButton(
                    ctx,
                    when {
                        isCurrent -> Localization.currentHere(lang)
                        permitNeed -> "🔒 ${Localization.text(lang, "مغلق بتصريح", "PERMIT REQ")}"
                        engine.player.fsdSupercharge >= 3.5f -> "⚡ 400% ${Localization.jumpToSystem(lang)}"
                        else -> Localization.jumpToSystem(lang)
                    },
                    bgColor = when {
                        isCurrent -> 0xFF334155.toInt()
                        permitNeed -> 0xFF991B1B.toInt()
                        engine.player.fsdSupercharge >= 3.5f -> 0xFF0284C7.toInt()
                        else -> 0xFF7E22CE.toInt()
                    },
                    enabled = canJump
                ) {
                    if (engine.triggerWarpToSummary(st)) {
                        dialog.dismiss()
                    }
                }
                card.addView(btn)
                listBox.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 7
                })
            }
        }

        val storySummaries = engine.storySystems.map { s ->
            StarSummary(
                seed = s.seed, storyIndex = s.index,
                nameAr = s.nameAr, nameEn = s.nameEn,
                descAr = s.descAr, descEn = s.descEn,
                spectralClass = s.spectralClass, starKind = s.starKind,
                dangerLevel = s.dangerLevel, galPosLy = s.galPosLy,
                sunRadiusMeters = s.sunRadiusMeters,
                starCoreColor = s.starCoreColor, starEdgeColor = s.starEdgeColor,
                sunLightColor = s.sunLightColor, nebulaA = s.nebulaA, nebulaB = s.nebulaB,
                tempKelvin = s.tempKelvin, massSolar = s.massSolar,
                luminositySolar = s.luminositySolar, ageBillionYears = s.ageBillionYears,
                controllingFaction = s.controllingFaction, econState = s.econState,
                lawLevel = s.lawLevel, requiresPermit = s.requiresPermit, permitFaction = s.permitFaction
            )
        }

        val galaxyCanvas = GalaxyMapCanvasView(ctx, engine) { clickedLy ->
            val nearby = ProceduralGalaxy.findStarsNear(clickedLy, sectorRadius = 2, maxCount = 14)
            populateStars((nearby + storySummaries).distinctBy { it.seed })
        }
        galaxyCanvas.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        galaxyCanvas.contentDescription = com.lotm.spaceodyssey.game.HudAccessibility.mapOverview(
            lang, if (lang == Language.AR) engine.currentSystem().nameAr else engine.currentSystem().nameEn)
        galaxyCanvas.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.85f).apply {
            marginEnd = 12
        }

        bodyRow.addView(galaxyCanvas)
        bodyRow.addView(listScroll)
        root.addView(bodyRow)

        val initialNearby = ProceduralGalaxy.findStarsNear(engine.currentSystem().galPosLy, sectorRadius = 1, maxCount = 8)
        populateStars((storySummaries + initialNearby).distinctBy { it.seed })

        val closeBtn = makeButton(ctx, Localization.close(lang), 0xFF334155.toInt()) { dialog.dismiss() }
        root.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })

        dialog = AlertDialog.Builder(ctx).setView(withDialogText(root, engine)).create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.92f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun showMissionsDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(28, 22, 28, 22)
        }
        val titleTv = makeText(ctx, Localization.missionsTitle(engine.language), 17f, 0xFF34D399.toInt(), true)
        root.addView(titleTv)

        val scrollHeight = (ctx.resources.displayMetrics.heightPixels * 0.48f).toInt().coerceAtLeast(220)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollHeight).apply { topMargin = 12 }
        }
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listBox)
        root.addView(scroll)

        lateinit var dialog: AlertDialog

        fun refresh() {
            val lang = engine.language
            root.layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            listBox.removeAllViews()
            for (m in engine.missions) {
                val card = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = sciFiCardBg(0xFF0F172A.toInt(), if (m.isCompleted && !m.claimed) 0xFF34D399.toInt() else 0xFF1E293B.toInt())
                    setPadding(16, 12, 16, 12)
                }
                val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                info.addView(makeText(ctx, Localization.text(lang, m.titleAr, m.titleEn), 13.5f, Color.WHITE, true))
                info.addView(makeText(ctx, Localization.text(lang, m.descAr, m.descEn), 11f, 0xFFCBD5E1.toInt()))
                info.addView(makeText(ctx, "${m.progress}/${m.targetCount}  |  +${m.rewardCredits} CR  +${m.rewardXp} XP", 11f, 0xFFFACC15.toInt()))
                card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

                val actionBtn = when {
                    m.claimed -> makeButton(ctx, "✓", 0xFF1E293B.toInt(), enabled = false) {}
                    m.isCompleted -> makeButton(ctx, Localization.claimReward(lang), 0xFF15803D.toInt()) {
                        if (engine.claimMission(m.id)) {
                            refresh()
                            onSaved()
                        }
                    }
                    m.accepted -> makeButton(ctx, Localization.activeQuest(lang), 0xFF0369A1.toInt(), enabled = false) {}
                    else -> makeButton(ctx, Localization.acceptQuest(lang), 0xFF0284C7.toInt()) {
                        engine.acceptMission(m.id)
                        refresh()
                        onSaved()
                    }
                }
                card.addView(actionBtn)
                listBox.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 8
                })
            }
        }

        val closeBtn = makeButton(ctx, Localization.close(engine.language), 0xFF334155.toInt()) { dialog.dismiss() }
        root.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })

        dialog = AlertDialog.Builder(ctx).setView(withDialogText(root, engine)).create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        refresh()
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.86f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun showLocalPrivacy(ctx: Context, engine: GameEngine, onSaved: () -> Unit): AlertDialog {
        val lang = engine.language
        fun updateConsent(enabled: Boolean) {
            val confirmed = com.lotm.spaceodyssey.SpaceOdysseyApp.setDiagnosticsEnabled(ctx, enabled)
            engine.player.crashReporting.enabled = com.lotm.spaceodyssey.SpaceOdysseyApp.diagnosticsEnabled(ctx)
            if (!engine.player.crashReporting.enabled) engine.clearLocalDiagnosticEntries()
            onSaved()
            if (!confirmed) android.widget.Toast.makeText(ctx, Localization.text(lang,
                "تعذر تأكيد حفظ الموافقة أو مسح السجلات. التشخيصات معطلة لهذه الجلسة؛ تحقق بعد إعادة التشغيل.",
                "Consent storage or record deletion could not be confirmed. Diagnostics are off for this session; check again after restarting."),
                android.widget.Toast.LENGTH_LONG).show()
        }
        return AlertDialog.Builder(ctx)
            .setTitle(Localization.text(lang, "الخصوصية والتشخيصات المحلية", "Privacy & local diagnostics"))
            .setMessage(Localization.text(lang,
                "لا خدمة تحليلات أو رفع أعطال مهيأة. عند التفعيل يحفظ التطبيق فئة آخر عطل وتوقيته لمدة 14 يوماً، وتُحذف عند البدء أو القراءة. أسباب المحرك جلسية بحد 20 سجلاً و256 نقطة ترميز لكل لغة؛ لا تدخل حفظ التقدم وتُمسح عند تحميله، دون مؤقت احتفاظ. ليست منقحة من البيانات الشخصية. في Release يسجل EngineLog علامات ثابتة فقط بعد التفعيل؛ Debug قد يسجل تفاصيل تطوير. قد يسجل Android أعطاله مستقلاً. تعطيل التشخيصات يحذف سجلاتها الحالية ولا يحذف الحفظ أو نسخ النظام. حذف سجلات التشخيص وحده ليس حذف كل بياناتك.",
                "No analytics or crash-upload service is configured. Opting in stores the last fatal category and time for 14 days, purged at launch/read. Engine reasons are session-local, capped at 20 entries and 256 code points per language, excluded from progress saves and cleared on load, without timed expiry. They are not personal-data redacted. Release EngineLog emits only fixed markers after opt-in; Debug may log development details. Android may log crashes independently. Disabling deletes current diagnostic records, not saves or system backups. Clearing diagnostics is not full data erasure."))
            .setPositiveButton(Localization.text(lang, "تفعيل محلي", "Enable locally")) { _, _ ->
                updateConsent(true)
            }
            .setNegativeButton(Localization.text(lang, "تعطيل وحذف السجلات", "Disable & clear records")) { _, _ ->
                updateConsent(false)
            }
            .setNeutralButton(Localization.close(lang), null)
            .show().apply {
                // Long localized actions need landscape width; the message remains scrollable.
                window?.setLayout((ctx.resources.displayMetrics.widthPixels * 0.95f).toInt(),
                    ViewGroup.LayoutParams.WRAP_CONTENT)
            }
    }

    /** Confirmation is separate from reset; Cancel/Back never invokes the destructive callback. */
    fun showNewGameConfirmation(
        ctx: Context,
        language: Language,
        onReset: () -> Boolean,
        onConfirmed: () -> Unit
    ): AlertDialog = AlertDialog.Builder(ctx)
        .setTitle(Localization.text(language, "بدء لعبة جديدة؟", "Start a new game?"))
        .setMessage(Localization.text(language,
            "سيُستبدل التقدم الرئيسي الحالي. لن تُحذف الخانات أو تفضيل الخصوصية أو نسخ Android. لا يمكن التراجع من هذا الحوار.",
            "Current main progress will be replaced. Slots, privacy preference and Android backups will NOT be deleted. This dialog cannot undo the reset."))
        .setNegativeButton(Localization.text(language, "إلغاء", "Cancel"), null)
        .setPositiveButton(Localization.text(language, "بدء لعبة جديدة", "Start new game")) { _, _ ->
            val confirmed = try { onReset() } catch (_: Exception) { false }
            if (confirmed) onConfirmed() else AlertDialog.Builder(ctx)
                .setTitle(Localization.text(language, "لم يُؤكّد بدء اللعبة", "New game not confirmed"))
                .setMessage(Localization.text(language,
                    "فشل مسح الحفظ الرئيسي أو حفظ البداية الجديدة. قد تكون حالة الجلسة أو التخزين تغيّرت؛ لا نفترض استعادة التقدم السابق. تحقق قبل المتابعة. الخانات منفصلة.",
                    "Clearing main progress or saving the new run failed. Session or stored state may already have changed; previous progress is not assumed restored. Check before continuing. Slots are separate."))
                .setPositiveButton(Localization.close(language), null)
                .show()
        }
        .show()

    fun showPauseMenu(
        ctx: Context,
        engine: GameEngine,
        onToggleGyro: (Boolean) -> Unit,
        onReset: () -> Boolean,
        onSaved: () -> Unit
    ) {
        engine.clearHeldInputs()
        engine.paused = true
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(30, 22, 30, 22)
        }
        lateinit var dialog: AlertDialog

        fun rebuild() {
            val lang = engine.language
            root.layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            root.removeAllViews()
            root.addView(makeText(ctx, Localization.title(lang), 17f, 0xFF38BDF8.toInt(), true))
            root.addView(makeText(ctx, Localization.pauseTitle(lang), 12f, 0xFF94A3B8.toInt()).apply { setPadding(0, 4, 0, 10) })

            // Galactic Exploration Codex card
            val codexCard = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF38BDF8.toInt())
                setPadding(14, 10, 14, 10)
            }
            val p = engine.player
            val lyStr = com.lotm.spaceodyssey.game.NumericText.quantity(p.totalLyTraveled.toDouble(),
                com.lotm.spaceodyssey.game.DisplayUnit.LIGHT_YEAR, 1, lang)
            codexCard.addView(
                makeText(
                    ctx,
                    Localization.text(
                        lang,
                        "◈ سجل الاستكشاف: الأنظمة ${p.visitedSeeds.size} | المسافة $lyStr | كواكب/أقمار/مذنبات ${p.planetsScannedCount} | أعداء ${p.enemiesDefeatedCount} | إشارات ${p.signalsRescuedCount}\n★ السجل الفلكي (12 فئة نجمية H-R • 11 بيئة كوكبية • مستعرات ناسا • ثقوب دودية • كرات دايسون • أشعة غاما • تبريد الكسوف)",
                        "◈ CODEX: Systems ${p.visitedSeeds.size} | Distance $lyStr | Scanned ${p.planetsScannedCount} | Hostiles ${p.enemiesDefeatedCount} | Rescues ${p.signalsRescuedCount}\n★ Astrophysics Catalog: 12 H-R Star Classes • 11 Planet Biomes • NASA Supernovas • Wormholes • Dyson Spheres • GRB & Eclipse Shielding"
                    ),
                    10.8f,
                    0xFFA7F3D0.toInt()
                )
            )
            root.addView(codexCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 10
            })

            fun addMenuBtn(text: String, color: Int, onClick: () -> Unit) {
                val b = makeButton(ctx, text, color, onClick = onClick)
                root.addView(b, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 8
                })
            }

            addMenuBtn(Localization.resume(lang), 0xFF0284C7.toInt()) { dialog.dismiss() }
            addMenuBtn(Localization.tabGalNetDiplomacy(lang), 0xFF6D28D9.toInt()) {
                dialog.dismiss()
                showFactionsGalNetDialog(ctx, engine, onSaved)
            }
            addMenuBtn(Localization.tabShipyardEngineering(lang), 0xFF0E7490.toInt()) {
                dialog.dismiss()
                showEngineeringDialog(ctx, engine, onSaved)
            }
            addMenuBtn(Localization.text(lang, "الخصوصية والتشخيصات المحلية", "Privacy & local diagnostics"), 0xFF334155.toInt()) {
                showLocalPrivacy(ctx, engine, onSaved)
            }
            addMenuBtn(Localization.toggleLang(lang), 0xFF4F46E5.toInt()) {
                engine.switchLanguage(if (engine.language == Language.AR) Language.EN else Language.AR)
                rebuild()
                onSaved()
            }
            addMenuBtn(Localization.toggleGyro(lang, engine.gyroEnabled), 0xFF0F766E.toInt()) {
                engine.gyroEnabled = !engine.gyroEnabled
                onToggleGyro(engine.gyroEnabled)
                rebuild()
                onSaved()
            }
            addMenuBtn(Localization.toggleFlightAssist(lang, engine.flightAssist), 0xFF0F766E.toInt()) {
                engine.flightAssist = !engine.flightAssist
                rebuild()
                onSaved()
            }
            val muted = engine.soundEngine?.muted ?: false
            addMenuBtn(Localization.toggleSound(lang, muted), 0xFF334155.toInt()) {
                engine.soundEngine?.let { it.muted = !it.muted }
                rebuild()
                onSaved()
            }
            addMenuBtn(Localization.resetSave(lang), 0xFF991B1B.toInt()) {
                showNewGameConfirmation(ctx, engine.language, onReset) { dialog.dismiss() }
            }
        }

        // Menu actions must remain reachable on short landscape windows and large text.
        val menuScroll = ScrollView(ctx).apply { addView(root) }
        dialog = AlertDialog.Builder(ctx).setView(withDialogText(menuScroll, engine)).create()
        dialog.setOnDismissListener {
            // Persist while the renderer still sees a paused world; do not race
            // a resumed render's engine lock from the dismiss callback.
            onSaved()
            engine.paused = false
        }
        rebuild()
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.78f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    // =========================================================================
    // Section 10: Advanced Mining & Resource Extraction dialog (451-500)
    // =========================================================================
    fun showMiningDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(24, 18, 24, 14)
        }
        lateinit var dialog: AlertDialog

        val titleTv = makeText(ctx, Localization.miningDialogTitle(engine.language), 16f, 0xFF34D399.toInt(), true)
        root.addView(titleTv)
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)

        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(tabRow)
        val bodyScroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.52f).toInt().coerceAtLeast(280)
            ).apply { topMargin = 10 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        bodyScroll.addView(body)
        root.addView(bodyScroll)

        val tabsAr = listOf(
            Localization.mineTabCore(engine.language),
            Localization.mineTabDrones(engine.language),
            Localization.mineTabRefinery(engine.language),
            Localization.mineTabField(engine.language),
            Localization.mineTabSalvage(engine.language),
            Localization.mineTabCareer(engine.language)
        )
        var activeTab = 0

        fun refreshStatus() {
            val lang = engine.language
            val p = engine.player
            statusTv.text = Localization.text(
                lang,
                "خام ${p.extractedOreTons} طن • حرارة الليزر ${p.miningHeatPct.toInt()}% • الرتبة ${p.miningSkillLevel} • مسابر ${p.limpetsOwned} • منصات ${p.miningPlatforms.size}",
                "Ore ${p.extractedOreTons} t • Laser heat ${p.miningHeatPct.toInt()}% • Rank ${p.miningSkillLevel} • Limpets ${p.limpetsOwned} • Platforms ${p.miningPlatforms.size}"
            )
        }

        fun sectionTitle(txt: String, color: Int = 0xFF22D3EE.toInt()) {
            body.addView(makeText(ctx, txt, 13f, color, true))
        }

        fun actionButton(label: String, color: Int = 0xFF0E7490.toInt(), onAction: () -> String) {
            val b = makeButton(ctx, label, bgColor = color) {
                val msg = onAction()
                statusTv.text = msg
                onSaved()
            }
            b.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
            body.addView(b)
        }

        fun detail(txt: String) {
            body.addView(makeText(ctx, txt, 11.5f, 0xFFCBD5E1.toInt()).apply { setPadding(0, 2, 0, 6) })
        }

        fun infoCard(txt: String, stroke: Int = 0xFF1E293B.toInt()) {
            val tv = makeText(ctx, txt, 11.5f, 0xFFF1F5F9.toInt())
            tv.background = sciFiCardBg(0xFF0B1224.toInt(), stroke)
            tv.setPadding(14, 10, 14, 10)
            tv.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }
            body.addView(tv)
        }

        fun buildTab() {
            val lang = engine.language
            root.layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            body.removeAllViews()
            val p = engine.player
            val sys = engine.currentSystem()
            when (activeTab) {
                0 -> {
                    // ---------- Core & fragments: seismic, displacement, abrasion, x-ray, hammer
                    sectionTitle(Localization.mineTabCore(lang))
                    val ast = engine.nearestMineableAsteroid()
                    if (ast == null) {
                        infoCard(
                            Localization.text(
                                lang,
                                "لا يوجد كويكب في مدى التعدين — اقترب من حزام الكويكبات",
                                "No asteroid within mining range — approach the belt"
                            ), 0xFFF59E0B.toInt()
                        )
                    } else {
                        val cls = engine.asteroidClassOf(ast)
                        val interior = sys.asteroidInteriors[ast.id]
                        val resName = Localization.text(lang, ast.oreType.nameAr, ast.oreType.nameEn)
                        infoCard(
                            Localization.text(
                                lang,
                                "هدف: $resName\n${Localization.asteroidClassLabel(lang, cls.nameAr, cls.nameEn)}\n" +
                                    (interior?.veinSummary(lang) ?: Localization.text(lang, "لم يُمسح باطنياً بعد", "Interior not scanned yet")) +
                                    "\nالصلابة ×${String.format("%.2f", cls.hardnessMult)} • الإنتاجية ×${String.format("%.2f", cls.yieldMult)}",
                                "Target: $resName\n${Localization.asteroidClassLabel(lang, cls.nameAr, cls.nameEn)}\n" +
                                    (interior?.veinSummary(lang) ?: "Interior not scanned yet") +
                                    "\nHardness ×${String.format("%.2f", cls.hardnessMult)} • Yield ×${String.format("%.2f", cls.yieldMult)}"
                            ), 0xFF22D3EE.toInt()
                        )
                    }
                    actionButton(Localization.btnSeismicCharge(lang)) { engine.fireSeismicCharge() }
                    actionButton(Localization.btnDisplacementMissile(lang)) { engine.detonateSubsurfacePocket() }
                    actionButton(Localization.btnAbrasionBlaster(lang)) { engine.pulseAbrasionBlaster() }
                    actionButton(Localization.btnXrayScan(lang)) { engine.xrayScanAsteroid() }
                    actionButton(Localization.btnHammerStrike(lang)) { engine.hammerStrike() }
                    actionButton(Localization.btnPulseAnalyzer(lang)) { engine.pulseWaveAnalyze() }
                    detail(
                        Localization.text(
                            lang,
                            "نصيحة: اشحن الشحنة الزلزالية مرتين لتفتيت الكويكب وكشف لبه الماسي. احترس من جيوب الغاز المتفجرة!",
                            "Tip: charge twice to fracture the asteroid and expose a diamond core. Beware volatile gas pockets!"
                        )
                    )
                }
                1 -> {
                    // ---------- Drones & lasers
                    sectionTitle(Localization.mineTabDrones(lang))
                    actionButton(Localization.btnProspectorDrone(lang)) { engine.launchProspectorDrone() }
                    actionButton(Localization.btnCollectorDrone(lang)) { engine.deployCollectorDrone() }
                    actionButton(Localization.btnTractorBeam(lang)) { engine.toggleTractorBeam() }
                    actionButton(Localization.btnFabricateField(lang)) { engine.fabricateFieldProbe() }
                    sectionTitle(Localization.lasersTitle(lang), 0xFFF59E0B.toInt())
                    for (laser in MiningLaserType.entries) {
                        val fitted = p.equippedMiningLaser == laser
                        val label = (if (fitted) "✓ " else "") + Localization.text(lang, laser.nameAr, laser.nameEn) +
                            " — ${laser.price} CR"
                        actionButton(label, if (fitted) 0xFF166534.toInt() else 0xFF1E293B.toInt()) {
                            engine.buyMiningLaser(laser)
                        }
                        detail(Localization.text(lang, laser.descAr, laser.descEn))
                    }
                    sectionTitle("${Localization.miningCareerTitle(lang)}: ${engine.miningRankTitle()}", 0xFF34D399.toInt())
                    val readings = p.prospectorReadings.takeLast(4)
                    if (readings.isEmpty()) {
                        detail(Localization.text(lang, "لا توجد قراءات مسابر بعد", "No prospector readings yet"))
                    } else {
                        for (r in readings) {
                            infoCard(
                                Localization.text(
                                    lang,
                                    "قراءة مسبار: ${r.resource.nameAr} نقاء ${r.purityPct}% (${r.grade.nameAr}) غزارة ${String.format("%.2f", r.richness)}",
                                    "Prospector: ${r.resource.nameEn} purity ${r.purityPct}% (${r.grade.nameEn}) richness ${String.format("%.2f", r.richness)}"
                                )
                            )
                        }
                    }
                    detail(
                        Localization.text(
                            lang,
                            "المسابر النشطة: ${p.collectorDrones.size}/4 — كل مسبار يجمع الشظايا تلقائياً لمدة دقيقة",
                            "Active collectors: ${p.collectorDrones.size}/4 — each sweeps fragments for a minute"
                        )
                    )
                }
                2 -> {
                    // ---------- Refinery
                    sectionTitle(Localization.refineryTitle(lang))
                    infoCard(
                        Localization.text(
                            lang,
                            Localization.refineryNetValueLabel(lang, engine.refineryNetValue()),
                            Localization.refineryNetValueLabel(lang, engine.refineryNetValue())
                        ), 0xFF34D399.toInt()
                    )
                    val hopperTxt = if (p.extractedOrePool.isEmpty()) {
                        Localization.text(lang, "الحظيرة فارغة — استخرج شظايا أولاً", "Hopper empty — extract fragments first")
                    } else {
                        p.extractedOrePool.entries.joinToString("\n") { (r, a) ->
                            Localization.text(lang, "${r.nameAr}: $a", "${r.nameEn}: $a")
                        }
                    }
                    infoCard(hopperTxt)
                    val binsTxt = if (p.refineryBins.isEmpty()) {
                        Localization.text(lang, "خانات الفصل فارغة", "Separation bins empty")
                    } else {
                        p.refineryBins.entries.joinToString("\n") { (r, a) ->
                            Localization.text(lang, "${r.nameAr}: $a وحدة", "${r.nameEn}: $a units")
                        }
                    }
                    infoCard(binsTxt)
                    infoCard(
                        Localization.text(
                            lang,
                            "حرارة المصفاة ${p.refineryHeatPct.toInt()}% • الكفاءة ${p.refineryEfficiencyPct.toInt()}% • ${if (p.refineryRunning) "تعمل" else "متوقفة"}",
                            "Refinery heat ${p.refineryHeatPct.toInt()}% • Efficiency ${p.refineryEfficiencyPct.toInt()}% • ${if (p.refineryRunning) "RUNNING" else "IDLE"}"
                        )
                    )
                    actionButton(Localization.btnDumpRefinery(lang)) { engine.dumpOreIntoRefinery() }
                    actionButton(Localization.btnRunRefinery(lang), 0xFF166534.toInt()) { engine.runRefinery() }
                    val hist = p.oreQualityHistory.takeLast(10)
                    if (hist.isNotEmpty()) {
                        detail(
                            Localization.text(
                                lang,
                                "سجل النقاء: ${hist.joinToString(" ")}",
                                "Purity log: ${hist.joinToString(" ")}"
                            )
                        )
                    }
                }
                3 -> {
                    // ---------- Field & sites
                    sectionTitle(Localization.mineTabField(lang))
                    infoCard(
                        Localization.text(
                            lang,
                            "فئة الموقع: ${sys.extractionSiteTier.nameAr} ${sys.extractionSiteTier.badge}\n" +
                                "مكافأة إنتاج ×${String.format("%.2f", sys.extractionSiteTier.yieldMult)} • خطر قراصنة ×${String.format("%.2f", sys.extractionSiteTier.pirateMult)}",
                            "Site tier: ${sys.extractionSiteTier.nameEn} ${sys.extractionSiteTier.badge}\n" +
                                "Yield ×${String.format("%.2f", sys.extractionSiteTier.yieldMult)} • Pirate threat ×${String.format("%.2f", sys.extractionSiteTier.pirateMult)}"
                        ), 0xFFF59E0B.toInt()
                    )
                    actionButton(Localization.btnDeployPlatform(lang)) { engine.deployMiningPlatform() }
                    actionButton(Localization.btnCollectPlatform(lang), 0xFF166534.toInt()) { engine.collectPlatformYield() }
                    actionButton(Localization.btnRingHotspotScan(lang)) { engine.scanRingHotspots() }
                    actionButton(Localization.btnHailMiningTruck(lang)) { engine.hailMiningTruck() }
                    actionButton(Localization.btnSellAsteroidMap(lang)) { engine.sellAsteroidMap() }
                    for (pl in p.miningPlatforms) {
                        infoCard(
                            Localization.text(
                                lang,
                                "منصة ${pl.resource.nameAr}: ${pl.storedOre} طن • ${String.format("%.1f", pl.ratePerMin)} طن/دقيقة",
                                "Platform ${pl.resource.nameEn}: ${pl.storedOre} t • ${String.format("%.1f", pl.ratePerMin)} t/min"
                            )
                        )
                    }
                    for (hs in p.ringHotspots.takeLast(4)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "بقعة: ${hs.planetNameAr} — ${hs.resource.nameAr} ×${String.format("%.2f", hs.richness)}",
                                "Hotspot: ${hs.planetNameEn} — ${hs.resource.nameEn} ×${String.format("%.2f", hs.richness)}"
                            ), 0xFF38BDF8.toInt()
                        )
                    }
                    val rival = sys.rivalMiners.firstOrNull { it.alive }
                    if (rival != null) {
                        detail(
                            Localization.text(
                                lang,
                                "عامل تعدين قريب: ${rival.callsignAr} (استخرج ${rival.tonsMined} طن)${if (rival.hostile) " — معادٍ!" else ""}",
                                "Rival miner nearby: ${rival.callsignEn} (${rival.tonsMined} t mined)${if (rival.hostile) " — HOSTILE!" else ""}"
                            )
                        )
                    }
                }
                4 -> {
                    // ---------- Salvage & gas
                    sectionTitle(Localization.mineTabSalvage(lang))
                    actionButton(Localization.btnGasHarvest(lang)) { engine.harvestGasPocket() }
                    actionButton(Localization.btnCometHarvest(lang)) { engine.harvestCometTail() }
                    actionButton(Localization.btnSalvageCut(lang)) { engine.cutSalvageWreck() }
                    actionButton(Localization.btnDarkMatterScoop(lang), 0xFF7C3AED.toInt()) { engine.scoopDarkMatter() }
                    val gasList = sys.gasGiantPockets.take(3)
                    if (gasList.isEmpty()) {
                        detail(Localization.text(lang, "لا توجد عمالقة غازية هنا", "No gas giants in this system"))
                    }
                    for (g in gasList) {
                        val distKm = (g.pos.distanceTo(engine.player.pos) / 1000.0).toInt()
                        infoCard(
                            Localization.text(
                                lang,
                                "${g.planetNameAr}: ${g.gas.nameAr} • كثافة ${(g.density * 100).toInt()}% • ${distKm} كم" +
                                    " • محصود ${g.harvested}/${g.maxHarvest}",
                                "${g.planetNameEn}: ${g.gas.nameEn} • density ${(g.density * 100).toInt()}% • ${distKm} km" +
                                    " • harvested ${g.harvested}/${g.maxHarvest}"
                            )
                        )
                    }
                    for (d in sys.neutronDebrisDisks) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${d.starKindLabelAr}: ${d.resource.nameAr} غزارة ×${String.format("%.2f", d.richness)} — محصود ${d.chunksScooped}",
                                "${d.starKindLabelEn}: ${d.resource.nameEn} richness ×${String.format("%.2f", d.richness)} — scooped ${d.chunksScooped}"
                            ), 0xFF7C3AED.toInt()
                        )
                    }
                    for (w in sys.salvageWrecks.take(3)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${w.nameAr}: ${w.scrapAmount} خردة + ${w.rareComponent.nameAr} • قُطع ${(w.cutProgress * 100).toInt()}%",
                                "${w.nameEn}: ${w.scrapAmount} scrap + ${w.rareComponent.nameEn} • cut ${(w.cutProgress * 100).toInt()}%"
                            ), if (w.salvaged) 0xFF334155.toInt() else 0xFFF87171.toInt()
                        )
                    }
                    detail(
                        Localization.text(
                            lang,
                            "الحصاد الغازي يتطلب الغوص تحت 320 كم من سطح العملاق. حصاد المادة المظلمة يستهلك الهيكل!",
                            "Gas harvesting needs a dive under 320 km above the cloud deck. Dark-matter scooping damages the hull!"
                        )
                    )
                }
                else -> {
                    // ---------- Career, contests & codex
                    sectionTitle("${Localization.miningCareerTitle(lang)}: ${engine.miningRankTitle()}", 0xFF34D399.toInt())
                    infoCard(
                        Localization.text(
                            lang,
                            "خبرة التعدين ${p.miningSkillXp} • المستوى ${p.miningSkillLevel}/12 • إجمالي ${p.totalTonsMined} طن • قيمة الجلسة ${p.miningSessionCredits} CR",
                            "Mining XP ${p.miningSkillXp} • Level ${p.miningSkillLevel}/12 • Total ${p.totalTonsMined} t • Session value ${p.miningSessionCredits} CR"
                        )
                    )
                    actionButton(Localization.btnJoinContest(lang)) { engine.joinMiningContest() }
                    for (c in p.miningContests) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${c.nameAr}\n${c.progressTons}/${c.targetTons} طن • نقابة منافسة ${c.rivalGuildProgress} طن • جائزة ${c.rewardCredits} CR",
                                "${c.nameEn}\n${c.progressTons}/${c.targetTons} t • rival guild ${c.rivalGuildProgress} t • reward ${c.rewardCredits} CR"
                            ), if (c.completed) 0xFF34D399.toInt() else 0xFF1E293B.toInt()
                        )
                    }
                    actionButton(Localization.btnMiningTutorial(lang)) { engine.advanceMiningTutorial() }
                    sectionTitle(Localization.codexMiningTitle(lang), 0xFFF59E0B.toInt())
                    for (entry in engine.mineralCodexEntries()) {
                        detail("• $entry")
                    }
                    infoCard(
                        Localization.text(
                            lang,
                            "خرائط الكويكبات المباعة: ${p.asteroidMapListings.count { it.sold }} • بقع ممسوحة: ${p.hotspotScanCount} • تلوث حمضي: ${engine.acidCorrosionPct.toInt()}%",
                            "Asteroid maps sold: ${p.asteroidMapListings.count { it.sold }} • hotspots scanned: ${p.hotspotScanCount} • acid corrosion: ${engine.acidCorrosionPct.toInt()}%"
                        )
                    )
                }
            }
            refreshStatus()
        }

        fun rebuildTabs() {
            tabRow.removeAllViews()
            for (i in tabsAr.indices) {
                val label = Localization.text(
                    engine.language,
                    listOf("لب", "مسابر", "مصفاة", "حقل", "حطام", "مهنة")[i],
                    listOf("CORE", "DRONES", "REFINERY", "FIELD", "SALVAGE", "CAREER")[i]
                )
                val b = makeButton(
                    ctx, label,
                    bgColor = if (i == activeTab) 0xFF0E7490.toInt() else 0xFF1E293B.toInt()
                ) {
                    activeTab = i
                    rebuildTabs()
                    buildTab()
                }
                b.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = 4
                }
                tabRow.addView(b)
            }
        }

        rebuildTabs()
        buildTab()

        dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(engine.language, "إغلاق", "CLOSE"), null)
            .create()

        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }


    // =========================================================================
    // Section 11: Scientific Research, Survey & Astronomy dialog (501-550)
    // =========================================================================
    fun showScienceDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(24, 18, 24, 14)
        }
        lateinit var dialog: AlertDialog

        root.addView(makeText(ctx, Localization.scienceDialogTitle(engine.language), 16f, 0xFF38BDF8.toInt(), true))
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)

        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(tabRow)
        val bodyScroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.54f).toInt().coerceAtLeast(280)
            ).apply { topMargin = 10 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        bodyScroll.addView(body)
        root.addView(bodyScroll)

        val tabLabels = listOf(
            Localization.sciTabScanner(engine.language),
            Localization.sciTabSurvey(engine.language),
            Localization.sciTabSignals(engine.language),
            Localization.sciTabLab(engine.language),
            Localization.sciTabArchive(engine.language),
            Localization.sciTabCareer(engine.language)
        )
        val shortLabels = listOf(
            Localization.text(engine.language, "ماسح", "SCAN"),
            Localization.text(engine.language, "مسح", "SURVEY"),
            Localization.text(engine.language, "إشارات", "SIGNALS"),
            Localization.text(engine.language, "مختبر", "LAB"),
            Localization.text(engine.language, "أرشيف", "ARCHIVE"),
            Localization.text(engine.language, "سجل", "LOG")
        )
        var activeTab = 0

        fun refreshStatus() {
            val lang = engine.language
            val p = engine.player
            statusTv.text = Localization.text(
                lang,
                "نطاق ${p.activeRadioBand.baseFreqHz.toInt()} MHz • اكتشافات ${p.discoveries.size} • ESI عالمي • إشعاع ${p.cosmicRadiationDose.toInt()} mSv • تلسكوب ${String.format("%.0f", p.opticalZoomLevel)}×",
                "Band ${p.activeRadioBand.baseFreqHz.toInt()} MHz • ${p.discoveries.size} discoveries • ${p.cosmicRadiationDose.toInt()} mSv • ${String.format("%.0f", p.opticalZoomLevel)}× scope"
            )
        }

        fun sectionTitle(txt: String, color: Int = 0xFF38BDF8.toInt()) {
            body.addView(makeText(ctx, txt, 13f, color, true).apply { setPadding(0, 6, 0, 4) })
        }

        fun actionButton(label: String, color: Int = 0xFF0E7490.toInt(), onAction: () -> String) {
            val b = makeButton(ctx, label, bgColor = color) {
                statusTv.text = onAction()
                onSaved()
            }
            b.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
            body.addView(b)
        }

        fun detail(txt: String) {
            body.addView(makeText(ctx, txt, 11.5f, 0xFFCBD5E1.toInt()).apply { setPadding(0, 2, 0, 6) })
        }

        fun infoCard(txt: String, stroke: Int = 0xFF1E293B.toInt()) {
            val tv = makeText(ctx, txt, 11.5f, 0xFFF1F5F9.toInt())
            tv.background = sciFiCardBg(0xFF0B1224.toInt(), stroke)
            tv.setPadding(14, 10, 14, 10)
            tv.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }
            body.addView(tv)
        }

        fun buildTab() {
            val lang = engine.language
            root.layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            body.removeAllViews()
            val p = engine.player
            val sys = engine.currentSystem()
            when (activeTab) {
                0 -> {
                    sectionTitle(Localization.sciTabScanner(lang))
                    infoCard(
                        Localization.text(
                            lang,
                            "النطاق النشط: ${p.activeRadioBand.nameAr}\nالتردد: ${p.fssFrequencyTuned.toInt()} MHz\nمعايرة FSS: ${(p.scanTuningProgress * 100).toInt()}%\nأجرام ممسوحة: ${p.fssTunedPlanets}",
                            "Active band: ${p.activeRadioBand.nameEn}\nFrequency: ${p.fssFrequencyTuned.toInt()} MHz\nFSS tuning: ${(p.scanTuningProgress * 100).toInt()}%\nBodies resolved: ${p.fssTunedPlanets}"
                        ), 0xFF38BDF8.toInt()
                    )
                    actionButton(Localization.btnCycleBand(lang)) { engine.cycleRadioBand() }
                    actionButton(Localization.btnFssTune(lang)) { engine.adjustFssTuning(18f) }
                    actionButton(Localization.btnFssScan(lang), 0xFF166534.toInt()) { engine.runFullSpectrumScan() }
                    actionButton(Localization.btnZoom(lang)) { engine.adjustOpticalZoom(2f) }
                    actionButton(Localization.btnThermalCompare(lang)) { engine.compareStarThermal() }
                    infoCard(
                        Localization.text(
                            lang,
                            "${Localization.sciMetallicityLabel(lang, sys.metallicity)}\n" +
                                "المنطقة الصالحة للسكن: ${String.format("%.2f", sys.habitableZoneInnerAu)}–${String.format("%.2f", sys.habitableZoneOuterAu)} AU\n" +
                                "موجات ثقالية: ${sys.gravitationalWaveCount}",
                            "Stellar metallicity: ${String.format("%.3f", sys.metallicity)}\n" +
                                "Habitable zone: ${String.format("%.2f", sys.habitableZoneInnerAu)}–${String.format("%.2f", sys.habitableZoneOuterAu)} AU\n" +
                                "Gravitational-wave events: ${sys.gravitationalWaveCount}"
                        )
                    )
                    for (line in engine.orreryReport().take(8)) detail("• $line")
                }
                1 -> {
                    sectionTitle(Localization.sciTabSurvey(lang))
                    actionButton(Localization.btnMapProbe(lang)) { engine.launchSurfaceMappingProbe() }
                    actionButton(Localization.btnSuicideProbe(lang), 0xFF7C3AED.toInt()) {
                        val body = sys.planets.minByOrNull { it.pos.distanceSqTo(engine.player.pos) }
                        if (body == null) Localization.text(lang, "لا جرم قريب", "No body nearby")
                        else engine.launchSuicideProbe(body.id, Localization.text(lang, body.nameAr, body.nameEn))
                    }
                    actionButton(Localization.btnTrackSample(lang)) { engine.trackAndSample() }
                    actionButton(Localization.btnBioSurvey(lang)) { engine.surveyBioSignatures() }
                    actionButton(Localization.btnGoldilocks(lang)) { engine.detectGoldilocksBodies() }
                    actionButton(Localization.btnWobble(lang)) { engine.detectWobbleMoons() }
                    actionButton(Localization.btnIceCore(lang)) { engine.extractIceCore() }
                    sectionTitle(Localization.sciOrreryTitle(lang), 0xFFF59E0B.toInt())
                    for (line in engine.orreryReport()) detail("• $line")
                    if (p.surfaceMappedBodies.isNotEmpty()) {
                        detail(Localization.text(lang, "أجرام خرائطها مكتملة: ${p.surfaceMappedBodies.size}", "Fully mapped bodies: ${p.surfaceMappedBodies.size}"))
                    }
                }
                2 -> {
                    sectionTitle(Localization.sciTabSignals(lang))
                    actionButton(Localization.btnDeepScan(lang)) { engine.scanForDeepSpaceSignals() }
                    actionButton(Localization.btnTriangulate(lang)) { engine.triangulateSignal() }
                    actionButton(Localization.btnXenoDecode(lang)) { engine.decodeXenoInscription() }
                    actionButton(Localization.btnGeiger(lang), 0xFFF59E0B.toInt()) { engine.measureRadiationDose() }
                    actionButton(Localization.btnCmbScan(lang), 0xFF7C3AED.toInt()) { engine.scanCmbMap() }
                    sectionTitle(Localization.sciSignalTitle(lang), 0xFF34D399.toInt())
                    val signals = sys.anomalySites
                    if (signals.isEmpty()) detail(Localization.text(lang, "لا إشارات في هذا النظام", "No signals in this system"))
                    for (s in signals.take(6)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${s.nameAr}\n${s.band.nameAr} @ ${s.freqHz.toInt()} MHz • قوة ${s.strengthPct.toInt()}% • تثليث ${s.triangulationCount}/3${if (s.sourceResolved) " ✓" else ""}",
                                "${s.nameEn}\n${s.band.nameEn} @ ${s.freqHz.toInt()} MHz • strength ${s.strengthPct.toInt()}% • triangulation ${s.triangulationCount}/3${if (s.sourceResolved) " ✓" else ""}"
                            ), if (s.sourceResolved) 0xFF34D399.toInt() else 0xFF1E293B.toInt()
                        )
                    }
                    detail(
                        Localization.text(
                            lang,
                            "الماسح الكاشف للشذوذ الزمكاني: ${if (engine.spaceTimeAnomalyDetected()) "يهتز — مصدر قريب!" else "هادئ"}",
                            "Spacetime anomaly detector: ${if (engine.spaceTimeAnomalyDetected()) "vibrating — source nearby!" else "quiet"}"
                        )
                    )
                }
                3 -> {
                    sectionTitle(Localization.sciTabLab(lang))
                    actionButton(Localization.btnLabCollect(lang)) { engine.collectLabSample() }
                    actionButton(Localization.btnLabAnalyse(lang), 0xFF166534.toInt()) { engine.analyseLabSamples() }
                    actionButton(Localization.btnDeploySatellites(lang)) { engine.deployObservationSatellites() }
                    actionButton(Localization.btnPredictEvent(lang)) { engine.predictNextScienceEvent() }
                    actionButton(Localization.btnObserveEvent(lang), 0xFFF59E0B.toInt()) { engine.observeScienceEvent() }
                    infoCard(
                        Localization.text(
                            lang,
                            "عينات في المختبر: ${p.labSamples.size} (غير محللة ${p.labSamples.count { !it.analysed }})\nقيمة مضاعفة ×${p.labAnalysisBoost.toInt()} • أنوية جليدية: ${p.iceCoreSamples}",
                            "Samples in lab: ${p.labSamples.size} (${p.labSamples.count { !it.analysed }} unanalysed)\nAnalysis boost ×${p.labAnalysisBoost.toInt()} • ice cores: ${p.iceCoreSamples}"
                        ), 0xFF34D399.toInt()
                    )
                    for (s in p.labSamples.takeLast(5)) {
                        detail(
                            Localization.text(
                                lang,
                                "• ${s.nameAr} — ${s.baseValue} CR ${if (s.analysed) "(محللة ×3)" else "(بانتظار)"}",
                                "• ${s.nameEn} — ${s.baseValue} CR ${if (s.analysed) "(analysed ×3)" else "(pending)"}"
                            )
                        )
                    }
                    sectionTitle(Localization.text(lang, "أحداث علمية متوقعة", "Predicted Science Events"), 0xFFF59E0B.toInt())
                    for (ev in p.scienceEvents) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${ev.nameAr}\n${ev.predictionAr}\nالعد التنازلي: ${String.format("%.1f", ev.hoursUntil)} ساعة • ${ev.rewardCredits} CR",
                                "${ev.nameEn}\n${ev.predictionEn}\nCountdown: ${String.format("%.1f", ev.hoursUntil)} h • ${ev.rewardCredits} CR"
                            ), if (ev.observed) 0xFF34D399.toInt() else 0xFF1E293B.toInt()
                        )
                    }
                }
                4 -> {
                    sectionTitle(Localization.sciTabArchive(lang))
                    actionButton(Localization.btnPhotoMode(lang)) { engine.togglePhotoMode() }
                    actionButton(Localization.btnPhotoCapture(lang)) { engine.capturePhoto() }
                    actionButton(Localization.btnAperture(lang)) { engine.adjustPhotoAperture(1.4f) }
                    actionButton(Localization.btnMultiSpectral(lang)) { engine.captureMultiSpectral() }
                    actionButton(Localization.btnObservatory(lang)) { engine.recoverObservatoryArchive() }
                    infoCard(
                        Localization.text(
                            lang,
                            "أرشيف الصور: ${p.photoArchive.size} لقطة • طيفي: ${p.multiSpectralCaptures}\nفتحة f/${String.format("%.1f", p.photoAperture)} • ${if (p.photoModeActive) "وضع التصوير مفعّل" else "الواجهة عادية"}",
                            "Photo archive: ${p.photoArchive.size} shots • spectral: ${p.multiSpectralCaptures}\nf/${String.format("%.1f", p.photoAperture)} • ${if (p.photoModeActive) "photo mode active" else "normal HUD"}"
                        ), 0xFF7C3AED.toInt()
                    )
                    for (ph in p.photoArchive.takeLast(6)) {
                        detail(
                            Localization.text(
                                lang,
                                "• ${ph.titleAr} — ${ph.systemNameAr} (يوم ${ph.dayCaptured}) ×${String.format("%.1f", ph.zoomLevel)}",
                                "• ${ph.titleEn} — ${ph.systemNameEn} (day ${ph.dayCaptured}) ×${String.format("%.1f", ph.zoomLevel)}"
                            )
                        )
                    }
                    sectionTitle(Localization.text(lang, "مراصد محطمة", "Derelict Observatories"), 0xFFF59E0B.toInt())
                    if (sys.observatoryArchives.isEmpty()) detail(Localization.text(lang, "لا مراصد محطمة هنا", "No derelict observatories here"))
                    for (line in engine.observatoryArchiveList()) detail("• $line")
                    detail(engine.ringSpectrography())
                    detail(engine.magneticFieldMap())
                    detail(engine.atmosphericProfile())
                }
                else -> {
                    sectionTitle(Localization.sciTabCareer(lang))
                    infoCard(
                        Localization.text(
                            lang,
                            "اكتشافات مسجّلة: ${p.discoveries.size} • قيمة علمية مكتسبة: ${p.scienceCreditsEarned} CR\n" +
                                "أبعد مسافة: ${String.format("%.1f", p.furthestDistanceLy)} سنة ضوئية • أجرام ممسوحة: ${p.planetsScannedCount}\n" +
                                "كوكبة مرئية: ${engine.currentConstellation()?.nameAr ?: "—"}",
                            "Discovery records: ${p.discoveries.size} • science credits earned: ${p.scienceCreditsEarned} CR\n" +
                                "Furthest travelled: ${String.format("%.1f", p.furthestDistanceLy)} ly • bodies scanned: ${p.planetsScannedCount}\n" +
                                "Constellation overhead: ${engine.currentConstellation()?.nameEn ?: "—"}"
                        ), 0xFF38BDF8.toInt()
                    )
                    actionButton(Localization.btnSellDiscoveryData(lang), 0xFF166534.toInt()) { engine.sellDiscoveryData() }
                    actionButton(Localization.btnRecords(lang)) { engine.claimAstronomyRecord() }
                    actionButton(Localization.btnRarePhenomena(lang)) { engine.logRarePhenomenon() }
                    actionButton(Localization.btnHonorName(lang)) { engine.honorHistoricName() }
                    actionButton(Localization.btnExportLog(lang)) { engine.exportExpeditionLog() }
                    for (line in engine.astronomyRecords()) detail("• $line")
                    sectionTitle(Localization.sciRoutesTitle(lang), 0xFFF59E0B.toInt())
                    for (r in engine.scienceRoutingSuggestions()) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${r.systemNameAr} — ${String.format("%.1f", r.distanceLy)} سنة ضوئية\n${r.reasonAr} (ربح متوقع ${r.rewardPotential} CR)",
                                "${r.systemNameEn} — ${String.format("%.1f", r.distanceLy)} ly\n${r.reasonEn} (potential ${r.rewardPotential} CR)"
                            )
                        )
                    }
                    sectionTitle(Localization.sciCodexTitle(lang), 0xFF34D399.toInt())
                    val models = engine.codexModelList()
                    if (models.isEmpty()) detail(Localization.text(lang, "امسح أجراماً لإضافتها للكوديكس", "Scan bodies to fill the codex"))
                    for (m in models.take(10)) detail("• $m")
                    sectionTitle(Localization.sciWaypointTitle(lang), 0xFF7C3AED.toInt())
                    if (p.customWaypoints.isEmpty()) {
                        detail(Localization.text(lang, "لا علامات مخصصة بعد", "No custom waypoints yet"))
                    } else {
                        for (w in p.customWaypoints.takeLast(6)) detail("• ${w.labelAr.ifBlank { w.noteAr }}")
                    }
                    if (p.expeditionLog.isNotEmpty()) {
                        detail(Localization.text(lang, "سجل الرحلة: ${p.expeditionLog.size} مدخل", "Expedition log: ${p.expeditionLog.size} entries"))
                    }
                }
            }
            refreshStatus()
            body.addView(
                makeButton(ctx, Localization.text(lang, "إضافة علامة هنا", "Pin waypoint here"), bgColor = 0xFF1E293B.toInt()) {
                    statusTv.text = engine.addCustomWaypoint(
                        "علامة ${sys.nameAr}",
                        "Marker ${sys.nameEn}",
                        "ملاحظة على ${sys.nameAr}",
                        "Note on ${sys.nameEn}"
                    )
                    onSaved()
                }
            )
        }

        fun rebuildTabs() {
            tabRow.removeAllViews()
            for (i in tabLabels.indices) {
                val b = makeButton(
                    ctx, shortLabels[i],
                    bgColor = if (i == activeTab) 0xFF0E7490.toInt() else 0xFF1E293B.toInt()
                ) {
                    activeTab = i
                    rebuildTabs()
                    buildTab()
                }
                b.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = 4
                }
                tabRow.addView(b)
            }
        }

        rebuildTabs()
        buildTab()

        dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(engine.language, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }


    // =========================================================================
    // Section 12: Space Stations & Living Megastructures dialog (551-600)
    // =========================================================================
    fun showStationMegaDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(24, 18, 24, 14)
        }
        lateinit var dialog: AlertDialog
        root.addView(makeText(ctx, Localization.stationDialogTitle(engine.language), 16f, 0xFFF59E0B.toInt(), true))
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(tabRow)
        val bodyScroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.54f).toInt().coerceAtLeast(280)
            ).apply { topMargin = 10 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        bodyScroll.addView(body)
        root.addView(bodyScroll)

        val shortLabels = listOf("DOCK", "INSIDE", "MEGA", "INDUSTRY", "SPECIAL", "BUILD")
        val shortLabelsAr = listOf("إرساء", "داخل", "هياكل", "صناعة", "خاص", "بناء")
        var activeTab = 0

        fun refreshStatus() {
            val lang = engine.language
            val p = engine.player
            val st = engine.nearestStationPublic()
            statusTv.text = Localization.text(
                lang,
                "محطة: ${st?.let { Localization.text(lang, it.nameAr, it.nameEn) } ?: "—"} • رصيف ${p.assignedPadIndex} • غرامات ${p.trafficFinesPaid} CR • هياكل مزارة ${p.megastructuresVisited.size}",
                "Station: ${st?.nameEn ?: "—"} • pad ${p.assignedPadIndex} • fines ${p.trafficFinesPaid} CR • ${p.megastructuresVisited.size} megastructures visited"
            )
        }

        fun sectionTitle(txt: String, color: Int = 0xFFF59E0B.toInt()) {
            body.addView(makeText(ctx, txt, 13f, color, true).apply { setPadding(0, 6, 0, 4) })
        }

        fun actionButton(label: String, color: Int = 0xFF0E7490.toInt(), onAction: () -> String) {
            val b = makeButton(ctx, label, bgColor = color) {
                statusTv.text = onAction()
                onSaved()
            }
            b.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
            body.addView(b)
        }

        fun detail(txt: String) {
            body.addView(makeText(ctx, txt, 11.5f, 0xFFCBD5E1.toInt()).apply { setPadding(0, 2, 0, 6) })
        }

        fun infoCard(txt: String, stroke: Int = 0xFF1E293B.toInt()) {
            val tv = makeText(ctx, txt, 11.5f, 0xFFF1F5F9.toInt())
            tv.background = sciFiCardBg(0xFF0B1224.toInt(), stroke)
            tv.setPadding(14, 10, 14, 10)
            tv.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }
            body.addView(tv)
        }

        fun buildTab() {
            val lang = engine.language
            root.layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            body.removeAllViews()
            val p = engine.player
            val sys = engine.currentSystem()
            val st = engine.nearestStationPublic()
            when (activeTab) {
                0 -> {
                    sectionTitle(Localization.stnTabDocking(lang))
                    if (st == null) {
                        infoCard(Localization.text(lang, "لا محطة في هذا النظام", "No station in this system"), 0xFFF59E0B.toInt())
                    } else {
                        infoCard(
                            Localization.text(
                                lang,
                                "${st.nameAr}\n${st.architecture.nameAr}\n${Localization.stationSpinLabel(lang, st.spinRpm)}\n" +
                                    "فتحة إرساء: ${if (st.hasMailSlot) "متاحة" else "غير متاحة (جناح مغناطيسي)"}",
                                "${st.nameEn}\n${st.architecture.nameEn}\nStation spin: ${String.format("%.2f", st.spinRpm)} rpm\n" +
                                    "Mail slot: ${if (st.hasMailSlot) "available" else "none (magnetic wing)"}"
                            ), 0xFF38BDF8.toInt()
                        )
                        actionButton(Localization.btnBillboard(lang)) { engine.stationBillboard() }
                        actionButton(Localization.btnRequestDocking(lang)) { engine.requestDockingPermission() }
                        actionButton(Localization.btnMailSlotEntry(lang), 0xFF166534.toInt()) { engine.attemptMailSlotDocking() }
                        actionButton(Localization.btnHangarGuide(lang)) { engine.hangarAlignmentReport() }
                        val seq = p.dockingSequence
                        if (seq != null) {
                            infoCard(
                                Localization.text(
                                    lang,
                                    "${Localization.stationDockingTitle(lang)}\nالرصيف: #${seq.padIndex.toString().padStart(2, '0')}\n" +
                                        "المحاذاة: ${seq.alignedPct.toInt()}% · مطابقة الدوران: ${seq.rotationMatchPct.toInt()}%\n" +
                                        "المهلة المتبقية: ${seq.secondsRemaining.toInt()} ثانية / 90",
                                    "${Localization.text(lang, "Live Docking Telemetry", "Live Docking Telemetry")}\nPad: #${seq.padIndex.toString().padStart(2, '0')}\n" +
                                        "Alignment: ${seq.alignedPct.toInt()}% · rotation match: ${seq.rotationMatchPct.toInt()}%\n" +
                                        "Time left: ${seq.secondsRemaining.toInt()} s / 90"
                                ), 0xFF34D399.toInt()
                            )
                        }
                        sectionTitle(Localization.stationPadsTitle(lang), 0xFF22D3EE.toInt())
                        val pads = sys.stationPads[st.id] ?: emptyList()
                        for (pad in pads.take(10)) {
                            detail(
                                Localization.text(
                                    lang,
                                    "• ${pad.nameAr} — ${pad.lightColorAr()}${if (pad.assignedToPlayer) " ← مخصص لك" else if (pad.occupied) " (مشغول)" else " (متاح)"}",
                                    "• ${pad.nameEn} — ${pad.lightColorEn()}${if (pad.assignedToPlayer) " ← yours" else if (pad.occupied) " (occupied)" else " (free)"}"
                                )
                            )
                        }
                        detail(Localization.text(lang, "غرامات مرورية مدفوعة: ${p.trafficFinesPaid} CR • مرات دخول الفتحة: ${p.mailslotEntries}", "Traffic fines paid: ${p.trafficFinesPaid} CR • mail-slot entries: ${p.mailslotEntries}"))
                    }
                }
                1 -> {
                    sectionTitle(Localization.stnTabInterior(lang))
                    if (st == null) {
                        detail(Localization.text(lang, "لا محطة قريبة", "No station nearby"))
                    } else {
                        actionButton(Localization.btnWalkStation(lang, Localization.venueWorkshop(lang))) { engine.walkStationConcourse("workshop") }
                        actionButton(Localization.btnWalkStation(lang, Localization.venueCafe(lang))) { engine.walkStationConcourse("cafe") }
                        actionButton(Localization.btnWalkStation(lang, Localization.venueMarket(lang))) { engine.walkStationConcourse("market") }
                        actionButton(Localization.btnWalkStation(lang, Localization.venueObservation(lang))) { engine.walkStationConcourse("observation") }
                        if (st.casinoAvailable) actionButton(Localization.btnCasino(lang), 0xFF7C3AED.toInt()) { engine.playStationCasino(500) }
                        val concourse = p.concourseVisits[st.id]
                        infoCard(
                            Localization.text(
                                lang,
                                "المدينة المصغرة داخل الأسطوانة:\n" +
                                    "ورشة ${if (concourse?.workshopVisited == true) "✓" else "—"} · مقهى ${if (concourse?.cafeVisited == true) "✓" else "—"} · " +
                                    "سوق ${if (concourse?.marketVisited == true) "✓" else "—"} · نافذة مراقبة ${if (concourse?.observationDeckVisited == true) "✓" else "—"}\n" +
                                    "أفضلية سعرية: ${String.format("%.1f", concourse?.tradeBonusPct ?: 0f)}%",
                                "Micro-city inside the cylinder:\n" +
                                    "workshop ${if (concourse?.workshopVisited == true) "✓" else "—"} · café ${if (concourse?.cafeVisited == true) "✓" else "—"} · " +
                                    "market ${if (concourse?.marketVisited == true) "✓" else "—"} · observation ${if (concourse?.observationDeckVisited == true) "✓" else "—"}\n" +
                                    "Price bonus: ${String.format("%.1f", concourse?.tradeBonusPct ?: 0f)}%"
                            ), 0xFF34D399.toInt()
                        )
                        detail(engine.stationPopulationReport())
                        actionButton(Localization.btnEmergency(lang), 0xFFF87171.toInt()) { engine.respondToStationEmergency() }
                        for (em in sys.emergencies.take(4)) {
                            infoCard(
                                Localization.text(
                                    lang,
                                    "طوارئ: ${em.kindAr} في ${em.nameAr}\nطاقم محاصر ${em.crewTrapped - em.rescued} · حرارة ${em.heatLevelPct.toInt()}% · ${if (em.resolved) "مُعالجة ✓" else "نشطة"}",
                                    "Emergency: ${em.kindEn} at ${em.nameEn}\ntrapped crew ${em.crewTrapped - em.rescued} · heat ${em.heatLevelPct.toInt()}% · ${if (em.resolved) "resolved ✓" else "active"}"
                                ), if (em.resolved) 0xFF334155.toInt() else 0xFFF87171.toInt()
                            )
                        }
                    }
                }
                2 -> {
                    sectionTitle(Localization.stnTabMega(lang))
                    if (sys.megastructures.isEmpty()) detail(Localization.text(lang, "لا هياكل عملاقة في هذا النظام", "No megastructures in this system"))
                    for (m in sys.megastructures.take(8)) {
                        val distKm = (m.pos.distanceTo(p.pos) / 1000.0).toInt()
                        infoCard(
                            Localization.text(
                                lang,
                                "${m.nameAr}\n${m.kind.nameAr} · نصف قطر ${(m.radiusMeters / 1000).toInt()} كم · ${distKm} كم منك\n" +
                                    "السكان: ${m.populationMillions} مليون${if (m.built) "" else " · بناء ميت"}",
                                "${m.nameEn}\n${m.kind.nameEn} · radius ${(m.radiusMeters / 1000).toInt()} km · ${distKm} km away\n" +
                                    "Population: ${m.populationMillions}M${if (m.built) "" else " · dead ruin"}"
                            ),
                            if (m.kind == MegastructureKind.RINGWORLD) 0xFF7C3AED.toInt() else 0xFF38BDF8.toInt()
                        )
                    }
                    actionButton(Localization.btnRideElevator(lang)) { engine.rideSpaceElevator() }
                    actionButton(Localization.btnTransitRing(lang)) { engine.transitOrbitalRing() }
                    actionButton(Localization.btnMegalith(lang), 0xFF7C3AED.toInt()) { engine.scanMegalith() }
                    actionButton(Localization.btnHyperlane(lang), 0xFF166534.toInt()) { engine.useHyperlaneRing() }
                    actionButton(Localization.btnSalvageGraveyard(lang)) { engine.salvageGraveyard() }
                    if (sys.graveyards.isNotEmpty()) {
                        for (g in sys.graveyards.take(3)) {
                            infoCard(
                                Localization.text(
                                    lang,
                                    "${g.nameAr}: ${g.wreckCount} حطام · سُلب ${g.salvageProgressPct.toInt()}%${if (g.isSplitStation) " · أضواء طوارئ" else ""}",
                                    "${g.nameEn}: ${g.wreckCount} wrecks · ${g.salvageProgressPct.toInt()}% salvaged${if (g.isSplitStation) " · emergency lights" else ""}"
                                )
                            )
                        }
                    }
                }
                3 -> {
                    sectionTitle(Localization.stnTabIndustry(lang))
                    actionButton(Localization.btnShipyard(lang)) { engine.useOrbitalShipyard() }
                    actionButton(Localization.btnQuickRefuel(lang), 0xFF166534.toInt()) { engine.quickRefuelAtDepot() }
                    actionButton(Localization.btnSupplyProject(lang)) { engine.supplyConstructionProject() }
                    actionButton(Localization.btnMaintenanceWing(lang)) { engine.requestMaintenanceWing() }
                    actionButton(Localization.btnSolarMirrors(lang)) { engine.alignSolarMirrors() }
                    actionButton(Localization.btnSubspaceRelay(lang)) { engine.boostSubspaceRelay() }
                    actionButton(Localization.btnAsteroidSettlement(lang)) { engine.dockAtAsteroidSettlement() }
                    actionButton(Localization.btnCloudCity(lang)) { engine.harvestCloudCity() }
                    actionButton(Localization.btnDishArray(lang)) { engine.tuneRadioDishArray() }
                    for (pr in sys.constructionProjects.take(3)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${pr.nameAr}\nالمرحلة ${pr.stage + 1}/${pr.totalStages}: ${pr.stageNameAr()} — ${pr.progressPct.toInt()}%\nقوافل القطع: ${pr.convoyShips}",
                                "${pr.nameEn}\nStage ${pr.stage + 1}/${pr.totalStages}: ${pr.stageNameEn()} — ${pr.progressPct.toInt()}%\npart convoys: ${pr.convoyShips}"
                            ), if (pr.completed) 0xFF34D399.toInt() else 0xFF1E293B.toInt()
                        )
                    }
                    sys.orbitalShipyards.firstOrNull()?.let { y ->
                        detail(Localization.text(lang, "حوض البناء: ${y.slipways} مسلبة · ${y.buildProgressPct.toInt()}% على ${y.hullUnderConstruction?.nameAr ?: "—"}", "Shipyard: ${y.slipways} slipways · ${y.buildProgressPct.toInt()}% on ${y.hullUnderConstruction?.nameEn ?: "—"}"))
                    }
                    sys.radioArrays.firstOrNull()?.let { a ->
                        detail(Localization.text(lang, "مصفوفة راديوية: ${a.dishCount} طبقاً بأذرع ${(a.armLengthMeters / 1000).toInt()} كم — ${a.lastSignalAr.ifBlank { "هادئة" }}", "Radio array: ${a.dishCount} dishes on ${(a.armLengthMeters / 1000).toInt()} km arms — ${a.lastSignalEn.ifBlank { "quiet" }}"))
                    }
                }
                4 -> {
                    sectionTitle(Localization.stnTabSpecial(lang))
                    actionButton(Localization.btnPenalColony(lang), 0xFFF87171.toInt()) { engine.liberatePenalColony() }
                    actionButton(Localization.btnBioLab(lang), 0xFF7C3AED.toInt()) { engine.secureBiohazardSamples() }
                    actionButton(Localization.btnPolarStation(lang)) { engine.visitPolarResearchStation() }
                    actionButton(Localization.btnPirateBase(lang), 0xFFF87171.toInt()) { engine.raidPirateBase() }
                    actionButton(Localization.btnVonNeumann(lang)) { engine.harvestVonNeumannParts() }
                    actionButton(Localization.btnDerelictGenerator(lang)) { engine.restartDerelictGenerator() }
                    actionButton(Localization.btnAntimatter(lang), 0xFFF59E0B.toInt()) { engine.serviceAntimatterPlant() }
                    actionButton(Localization.btnGasTanks(lang), 0xFFF87171.toInt()) { engine.sabotageGasTanks() }
                    for (col in sys.penalColonies) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${col.nameAr}\nألغام على نصف قطر ${(col.minefieldRadiusMeters / 1000).toInt()} كم · ${col.patrolCount} دورية\nأسرى ${col.liberatedPrisoners}/${col.prisonersHeld} محررون",
                                "${col.nameEn}\nminefield radius ${(col.minefieldRadiusMeters / 1000).toInt()} km · ${col.patrolCount} patrols\nprisoners freed ${col.liberatedPrisoners}/${col.prisonersHeld}"
                            ), 0xFFF87171.toInt()
                        )
                    }
                    for (lab in sys.bioHazardLabs) {
                        detail(Localization.text(lang, "حجر بيولوجي: احتواء ${lab.containmentPct.toInt()}% · خطر ${lab.hazardLevel}/5 · ${lab.samplesSecured} عينة مؤمّنة", "Biohazard lab: containment ${lab.containmentPct.toInt()}% · hazard ${lab.hazardLevel}/5 · ${lab.samplesSecured} samples secured"))
                    }
                    for (g in sys.gasTankFarms) {
                        detail(Localization.text(lang, "خزانات غاز: ${g.destroyedTanks}/${g.tankCount} مدمرة", "Gas tanks: ${g.destroyedTanks}/${g.tankCount} destroyed"))
                    }
                }
                else -> {
                    sectionTitle(Localization.stnTabBuild(lang))
                    infoCard(
                        Localization.text(
                            lang,
                            "${Localization.stationModulesTitle(lang)}: ${p.playerStationName}\n" +
                                "قطع صناعية: ${p.playerStationParts} · وحدات مكتملة: ${p.stationModulePlans.count { it.built }}/${p.stationModulePlans.size}\n" +
                                "إنجازات: ${p.raceRunsCompleted} سباق · ${p.tugDispatches} قطر · ${p.stationEmergenciesResolved} طوارئ",
                            "Your station: ${p.playerStationName}\n" +
                                "industrial parts: ${p.playerStationParts} · modules built ${p.stationModulePlans.count { it.built }}/${p.stationModulePlans.size}\n" +
                                "records: ${p.raceRunsCompleted} races · ${p.tugDispatches} tugs · ${p.stationEmergenciesResolved} emergencies"
                        ), 0xFF34D399.toInt()
                    )
                    for (kind in PlayerModuleKind.entries) {
                        val mod = p.stationModulePlans.firstOrNull { it.kind == kind }
                        val built = mod?.built == true
                        actionButton(
                            Localization.btnBuildModule(lang, Localization.text(lang, kind.labelAr, kind.labelEn)) +
                                " — ${mod?.costCredits ?: 0} CR / ${mod?.costParts ?: 0} قطعة" + (if (built) " ✓" else ""),
                            if (built) 0xFF166534.toInt() else 0xFF0E7490.toInt()
                        ) { engine.buildPlayerStationModule(kind) }
                    }
                    actionButton(Localization.btnRunRace(lang), 0xFF7C3AED.toInt()) { engine.runStationRace() }
                    actionButton(Localization.btnRecoveryTug(lang), 0xFFF59E0B.toInt()) { engine.callRecoveryTug() }
                    for (r in sys.raceCourses) {
                        val best = p.raceBestTimes[r.id]
                        infoCard(
                            Localization.text(
                                lang,
                                "${r.nameAr}: ${r.gateCount} بوابة · ${if (r.active) "جارٍ (${r.gatesPassed}/${r.gateCount})" else "جاهز"}" +
                                    (if (best != null) " · أفضل ${String.format("%.1f", best)} ث" else ""),
                                "${r.nameEn}: ${r.gateCount} gates · ${if (r.active) "running (${r.gatesPassed}/${r.gateCount})" else "ready"}" +
                                    (if (best != null) " · best ${String.format("%.1f", best)} s" else "")
                            )
                        )
                    }
                    detail(Localization.text(lang, "هياكل مزارة: ${p.megastructuresVisited.size} · مصاعد: ${p.elevatorRides} · عبور حلقات: ${p.ringTransits}", "megastructures visited: ${p.megastructuresVisited.size} · elevator rides: ${p.elevatorRides} · ring transits: ${p.ringTransits}"))
                }
            }
            refreshStatus()
        }

        fun rebuildTabs() {
            tabRow.removeAllViews()
            for (i in shortLabels.indices) {
                val lang = engine.language
                val b = makeButton(
                    ctx,
                    Localization.text(lang, shortLabelsAr[i], shortLabels[i]),
                    bgColor = if (i == activeTab) 0xFF0E7490.toInt() else 0xFF1E293B.toInt()
                ) {
                    activeTab = i
                    rebuildTabs()
                    buildTab()
                }
                b.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 4 }
                tabRow.addView(b)
            }
        }

        rebuildTabs()
        buildTab()
        dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(engine.language, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }


    // =========================================================================
    // Section 13: Navigation AI & Living Space Traffic dialog (601-650)
    // =========================================================================
    fun showTrafficDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF04070F.toInt())
            setPadding(24, 18, 24, 14)
        }
        val lang = engine.language
        root.addView(makeText(ctx, Localization.trafficDialogTitle(lang), 16f, 0xFF34D399.toInt(), true))
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(tabRow)
        val bodyScroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.55f).toInt().coerceAtLeast(300)
            ).apply { topMargin = 10 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        bodyScroll.addView(body)
        root.addView(bodyScroll)

        val shortAr = listOf("جهات", "آثار", "حوادث", "اتصالات", "رفيق", "سجل")
        val shortEn = listOf("CONTACTS", "WAKES", "EVENTS", "COMMS", "WING", "LOG")
        var activeTab = 0
        lateinit var dialog: AlertDialog

        fun infoCard(txt: String, stroke: Int = 0xFF1E293B.toInt()) {
            val tv = makeText(ctx, txt, 11.5f, 0xFFF1F5F9.toInt())
            tv.background = sciFiCardBg(0xFF0A1120.toInt(), stroke)
            tv.setPadding(14, 10, 14, 10)
            tv.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }
            body.addView(tv)
        }

        fun sectionTitle(txt: String, color: Int = 0xFF34D399.toInt()) {
            body.addView(makeText(ctx, txt, 13f, color, true).apply { setPadding(0, 6, 0, 4) })
        }

        fun actionButton(label: String, color: Int = 0xFF0E7490.toInt(), onAction: () -> String) {
            val b = makeButton(ctx, label, bgColor = color) {
                statusTv.text = onAction()
                onSaved()
            }
            b.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
            body.addView(b)
        }

        fun refreshStatus() {
            val p = engine.player
            val sys = engine.currentSystem()
            statusTv.text = Localization.text(
                lang,
                "${sys.trafficVessels.size} سفينة · ${sys.wakeClouds.size} أثر · ${p.shipsScannedTotal} سفينة ممسوحة · سمعة مرورية ${p.trafficReputation}",
                "${sys.trafficVessels.size} vessels · ${sys.wakeClouds.size} wakes · ${p.shipsScannedTotal} scanned · traffic rep ${p.trafficReputation}"
            )
        }

        fun buildTab() {
            body.removeAllViews()
            val sys = engine.currentSystem()
            val p = engine.player
            when (activeTab) {
                0 -> {
                    sectionTitle(Localization.trfTrafficTitle(lang))
                    val flow = sys.trafficFlow
                    infoCard(
                        Localization.text(
                            lang,
                            "نشطة: ${flow.vesselsActive} · راسية: ${flow.vesselsDocked} · في الطابور: ${flow.vesselsQueuedAtGate}\n" +
                                "متوسط السرعة: ${flow.avgTrafficSpeedMps.toInt()} م/ث · حوادث: ${flow.incidentsActive}",
                            "Active: ${flow.vesselsActive} · docked: ${flow.vesselsDocked} · queued: ${flow.vesselsQueuedAtGate}\n" +
                                "Avg speed: ${flow.avgTrafficSpeedMps.toInt()} m/s · incidents: ${flow.incidentsActive}"
                        ), 0xFF22D3EE.toInt()
                    )
                    sectionTitle(Localization.trfIffTitle(lang), 0xFF38BDF8.toInt())
                    actionButton(Localization.btnHailVessel(lang)) { engine.hailNearestVessel() }
                    actionButton(Localization.btnScanVessel(lang), 0xFF166534.toInt()) { engine.scanTrafficVessel() }
                    actionButton(Localization.btnBrandish(lang), 0xFFF87171.toInt()) { engine.brandishWeaponsAtTraffic() }
                    val nearest = sys.trafficVessels.minByOrNull { it.pos.distanceTo(p.pos) }
                    for (v in sys.trafficVessels
                        .filter { it.pos.distanceTo(p.pos) < 120_000.0 }
                        .sortedBy { it.pos.distanceTo(p.pos) }
                        .take(10)) {
                        val iff = engine.iffFor(v)
                        val distKm = (v.pos.distanceTo(p.pos) / 1000.0).toInt()
                        infoCard(
                            Localization.text(
                                lang,
                                "${v.nameAr} [${iff.nameAr}]\n${v.role.nameAr} · ${v.transponder} · $distKm كم\n" +
                                    "سرعة ${v.vel.length().toInt()} م/ث${if (v.scannedByPlayer) " · ممسوحة ✓" else ""}",
                                "${v.nameEn} [${iff.nameEn}]\n${v.role.nameEn} · ${v.transponder} · $distKm km\n" +
                                    "speed ${v.vel.length().toInt()} m/s${if (v.scannedByPlayer) " · scanned ✓" else ""}"
                            ),
                            iff.colorArgb
                        )
                    }
                    if (nearest == null) infoCard(Localization.trfNoTraffic(lang), 0xFFF59E0B.toInt())
                }
                1 -> {
                    sectionTitle(Localization.trfTabWakes(lang))
                    actionButton(Localization.btnScanWakeCloud(lang)) { engine.scanWakeCloud() }
                    actionButton(Localization.btnFollowWake(lang), 0xFF7C3AED.toInt()) { engine.followWakeCloud() }
                    actionButton(Localization.btnLowWake(lang)) { engine.emitLowWake() }
                    if (sys.wakeClouds.isEmpty()) {
                        infoCard(Localization.trfWakesNone(lang), 0xFF334155.toInt())
                    } else {
                        for (w in sys.wakeClouds.sortedBy { it.pos.distanceTo(p.pos) }.take(8)) {
                            val distKm = (w.pos.distanceTo(p.pos) / 1000.0).toInt()
                            infoCard(
                                Localization.text(
                                    lang,
                                    "${if (w.isHighWake) "قفز عالٍ" else "قفز منخفض"} · ${w.ownerNameAr}\n$distKm كم · يتبقى ${w.lifeSeconds.toInt()} ثانية${if (w.scanned) " · ممسوح ✓" else ""}",
                                    "${if (w.isHighWake) "High wake" else "Low wake"} · ${w.ownerNameEn}\n$distKm km · ${w.lifeSeconds.toInt()} s left${if (w.scanned) " · scanned ✓" else ""}"
                                ), if (w.isHighWake) 0xFFA855F7.toInt() else 0xFF38BDF8.toInt()
                            )
                        }
                    }
                    infoCard(
                        Localization.text(
                            lang,
                            "آثار ممسوحة: ${p.wakeScansMade} · آثار متتبعة: ${p.wakesFollowed}",
                            "wakes scanned: ${p.wakeScansMade} · wakes followed: ${p.wakesFollowed}"
                        )
                    )
                }
                2 -> {
                    sectionTitle(Localization.trfTabIncidents(lang))
                    actionButton(Localization.btnJoinIncident(lang), 0xFFF87171.toInt()) { engine.joinTrafficIncident() }
                    actionButton(Localization.btnCollectDebris(lang)) { engine.collectTrafficDebris() }
                    actionButton(Localization.btnTraderReward(lang), 0xFF166534.toInt()) { engine.receiveTraderReward() }
                    actionButton(Localization.btnDistress(lang), 0xFFF59E0B.toInt()) { engine.sendDistressSignal() }
                    for (inc in sys.trafficIncidents) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${inc.kindAr}\n${if (inc.resolved) "انتهى" else "جارٍ"} · ${inc.elapsed.toInt()}/${inc.durationSeconds.toInt()} ث\n${if (inc.playerInvolved) "شاركت فيه" else "لم تشارك"}",
                                "${inc.kindEn}\n${if (inc.resolved) "concluded" else "ongoing"} · ${inc.elapsed.toInt()}/${inc.durationSeconds.toInt()} s\n${if (inc.playerInvolved) "you joined" else "not joined"}"
                            ), if (inc.resolved) 0xFF334155.toInt() else 0xFFF87171.toInt()
                        )
                    }
                    infoCard(
                        Localization.text(
                            lang,
                            "حطام قابل للسلب: ${sys.lootDebrisCount} · غنائم مجمّعة: ${p.trafficLootCollected} طن\n" +
                                "حوادث شاركت فيها: ${p.trafficIncidentsJoined} · إنقاذات: ${p.trafficRescuesMade}",
                            "lootable debris: ${sys.lootDebrisCount} · loot collected: ${p.trafficLootCollected} t\n" +
                                "incidents joined: ${p.trafficIncidentsJoined} · rescues: ${p.trafficRescuesMade}"
                        )
                    )
                    sectionTitle(Localization.trfQueueLabel(lang, sys.gateQueueSize), 0xFFFACC15.toInt())
                    actionButton(Localization.btnGateClearance(lang)) { engine.requestGateClearance() }
                    actionButton(Localization.btnGhostScan(lang), 0xFFA855F7.toInt()) { engine.investigateGhostContact() }
                }
                3 -> {
                    sectionTitle(Localization.trfChatterTitle(lang))
                    if (sys.radioChatters.isEmpty()) {
                        infoCard(
                            Localization.text(lang, "الراديو هادئ… استمع لمحطة الحركة", "Radio is quiet… tune to traffic control"),
                            0xFF334155.toInt()
                        )
                    }
                    for (c in sys.radioChatters.reversed().take(8)) {
                        infoCard(
                            "[${c.channel}] ${Localization.text(lang, c.speakerAr, c.speakerEn)}:\n" +
                                Localization.text(lang, c.lineAr, c.lineEn)
                        )
                    }
                    actionButton(Localization.btnFlashLights(lang)) { engine.flashShipLightsAtTraffic() }
                    actionButton(Localization.btnHailVessel(lang)) { engine.hailNearestVessel() }
                }
                4 -> {
                    sectionTitle(Localization.trfTabWingman(lang))
                    val w = p.wingmanTactics
                    infoCard(
                        Localization.text(
                            lang,
                            "وضع الحماية: ${if (w.bodyguardMode) "مفعّل" else "مطفأ"}\n" +
                                "هدف التركيز: ${w.focusTargetId ?: "—"}\n" +
                                "اعتراضات: ${w.interceptionsMade} · تعليقات: ${w.commentsHeard}",
                            "Bodyguard: ${if (w.bodyguardMode) "ON" else "OFF"}\n" +
                                "Focus target: ${w.focusTargetId ?: "—"}\n" +
                                "interceptions: ${w.interceptionsMade} · comments: ${w.commentsHeard}"
                        ), 0xFF22D3EE.toInt()
                    )
                    actionButton(Localization.btnFocusFire(lang), 0xFFF87171.toInt()) { engine.focusWingmanOnTarget() }
                    actionButton(Localization.btnBodyguard(lang), 0xFF166534.toInt()) { engine.orderWingmanBodyguard() }
                    sectionTitle(Localization.trfSkillTitle(lang), 0xFFF59E0B.toInt())
                    val sk = sys.aiSkill
                    infoCard(
                        Localization.text(
                            lang,
                            "خطورة النظام: ${sk.systemDanger}/5\n" +
                                "دقة التصويب: ${sk.aimAccuracyPct}% · المناورة: ${sk.manoeuvreSkillPct}%\n" +
                                "نيران مركزة: ${sk.focusFirePct}% · زمن رد الفعل: ${String.format("%.2f", sk.reactionSeconds)} ث\n" +
                                "تصعيد الزعماء: ${sk.bossEscalationPct}%",
                            "System danger: ${sk.systemDanger}/5\n" +
                                "Aim accuracy: ${sk.aimAccuracyPct}% · manoeuvre: ${sk.manoeuvreSkillPct}%\n" +
                                "Focus fire: ${sk.focusFirePct}% · reaction: ${String.format("%.2f", sk.reactionSeconds)} s\n" +
                                "Boss escalation: ${sk.bossEscalationPct}%"
                        ), 0xFFF59E0B.toInt()
                    )
                    for (r in sys.rivalCaptains.take(4)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${r.nameAr} — ${r.titleAr}\nعداء ${r.grudgeLevel}/5 · جائزة ${r.bountyOnPlayer} CR عليك",
                                "${r.nameEn} — ${r.titleEn}\ngrudge ${r.grudgeLevel}/5 · ${r.bountyOnPlayer} CR on you"
                            ), 0xFFEF4444.toInt()
                        )
                    }
                }
                else -> {
                    sectionTitle(Localization.trfTabLog(lang))
                    if (p.trafficLogEntries.isEmpty()) {
                        infoCard(Localization.trfLogEmpty(lang), 0xFF334155.toInt())
                    } else {
                        infoCard(
                            Localization.text(
                                lang,
                                "سفن قابلتها: ${p.shipsMetTotal} · سفن ممسوحة: ${p.shipsScannedTotal}\n" +
                                    "إنذارات نيران صديقة: ${p.friendlyFireWarnings} · إشارات ضوئية: ${p.lightSignalsSent}",
                                "ships met: ${p.shipsMetTotal} · ships scanned: ${p.shipsScannedTotal}\n" +
                                    "friendly-fire warnings: ${p.friendlyFireWarnings} · light signals: ${p.lightSignalsSent}"
                            ), 0xFF22D3EE.toInt()
                        )
                        for (e in p.trafficLogEntries.reversed().take(12)) {
                            infoCard(
                                Localization.text(
                                    lang,
                                    "${e.nameAr} [${e.iff.nameAr}]\n${e.roleAr} · يوم ${e.dayMet} · ${e.timesSeen} مرة\nمسح ${e.scannedPct}%",
                                    "${e.nameEn} [${e.iff.nameEn}]\n${e.roleEn} · day ${e.dayMet} · ${e.timesSeen}x\nscanned ${e.scannedPct}%"
                                ), e.iff.colorArgb
                            )
                        }
                    }
                }
            }
            refreshStatus()
        }

        fun rebuildTabs() {
            tabRow.removeAllViews()
            for (i in shortAr.indices) {
                val b = makeButton(
                    ctx,
                    Localization.text(lang, shortAr[i], shortEn[i]),
                    bgColor = if (i == activeTab) 0xFF0E7490.toInt() else 0xFF1E293B.toInt()
                ) {
                    activeTab = i
                    rebuildTabs()
                    buildTab()
                }
                b.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 4 }
                tabRow.addView(b)
            }
        }

        rebuildTabs()
        buildTab()
        dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }


    // =========================================================================
    // Section 14: Story, Narrative & Branching Missions dialog (651-700)
    // =========================================================================
    fun showStoryDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0A0710.toInt())
            setPadding(24, 18, 24, 14)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, Localization.storyDialogTitle(lang), 16f, 0xFFA855F7.toInt(), true))
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(tabRow)
        val bodyScroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.56f).toInt().coerceAtLeast(300)
            ).apply { topMargin = 10 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        bodyScroll.addView(body)
        root.addView(bodyScroll)

        val shortAr = listOf("فصول", "عقود", "رفاق", "مجلة", "بريد", "أسرار")
        val shortEn = listOf("CHAPTERS", "CONTRACTS", "CREW", "LOG", "INBOX", "SECRETS")
        var activeTab = 0
        lateinit var dialog: AlertDialog

        fun infoCard(txt: String, stroke: Int = 0xFF1E293B.toInt()) {
            val tv = makeText(ctx, txt, 11.5f, 0xFFF1F5F9.toInt())
            tv.background = sciFiCardBg(0xFF120A1C.toInt(), stroke)
            tv.setPadding(14, 10, 14, 10)
            tv.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }
            body.addView(tv)
        }

        fun sectionTitle(txt: String, color: Int = 0xFFA855F7.toInt()) {
            body.addView(makeText(ctx, txt, 13f, color, true).apply { setPadding(0, 6, 0, 4) })
        }

        fun actionButton(label: String, color: Int = 0xFF6D28D9.toInt(), onAction: () -> String) {
            val b = makeButton(ctx, label, bgColor = color) {
                statusTv.text = onAction()
                onSaved()
            }
            b.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
            body.addView(b)
        }

        fun refreshStatus() {
            val p = engine.player
            statusTv.text = Localization.text(
                lang,
                "الفصل ${p.storyChaptersCompleted + 1}/21 · المسار: ${Localization.text(lang, p.storyPath.nameAr, p.storyPath.nameEn)} · عقود ${p.contractsCompletedTotal} · مفاتيح ${p.ancientKeys.keysFound}/${p.ancientKeys.keysTotal}",
                "Chapter ${p.storyChaptersCompleted + 1}/21 · path: ${p.storyPath.nameEn} · contracts ${p.contractsCompletedTotal} · keys ${p.ancientKeys.keysFound}/${p.ancientKeys.keysTotal}"
            )
        }

        fun buildTab() {
            body.removeAllViews()
            val p = engine.player
            val sys = engine.currentSystem()
            when (activeTab) {
                0 -> {
                    val chapter = engine.activeChapter()
                    sectionTitle(Localization.storyTabChapters(lang))
                    if (chapter != null) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${chapter.titleAr}\n${chapter.synopsisAr}\n\nالهدف: ${chapter.objectiveAr}\nالتقدم: ${chapter.objectiveProgress}/${chapter.objectiveTarget}",
                                "${chapter.titleEn}\n${chapter.synopsisEn}\n\nObjective: ${chapter.objectiveEn}\nProgress: ${chapter.objectiveProgress}/${chapter.objectiveTarget}"
                            ), 0xFFA855F7.toInt()
                        )
                        val options = engine.storyDecisionOptions(chapter.index)
                        val alreadyDecided = p.storyDecisions.any { it.chapterIndex == chapter.index }
                        if (!alreadyDecided) {
                            sectionTitle(Localization.text(lang, "قرار مصيري", "Fateful Decision"), 0xFFF59E0B.toInt())
                            // (#80) A chapter without options must render quietly, not throw.
                            options.firstOrNull()?.let { first ->
                                infoCard(Localization.text(lang, first.promptAr, first.promptEn))
                            }
                            for ((i, opt) in options.withIndex()) {
                                actionButton(Localization.text(lang, opt.choiceAr, opt.choiceEn)) {
                                    engine.makeStoryDecision(i)
                                }
                            }
                        } else {
                            p.storyDecisions.firstOrNull { it.chapterIndex == chapter.index }?.let { dec ->
                                infoCard(
                                    Localization.text(
                                        lang,
                                        "قرارك: ${dec.choiceAr}\n${dec.consequencesAr}",
                                        "Your choice: ${dec.choiceEn}\n${dec.consequencesEn}"
                                    ), 0xFF22C55E.toInt()
                                )
                            }
                        }
                        actionButton(Localization.btnAdvanceChapter(lang)) { engine.advanceStoryChapter(1) }
                    } else {
                        infoCard(
                            Localization.text(
                                lang,
                                "أكملت كل الفصول! ${if (p.endlessModeUnlocked) Localization.storyEndlessUnlocked(lang) else ""}",
                                "All chapters complete! ${if (p.endlessModeUnlocked) Localization.storyEndlessUnlocked(lang) else ""}"
                            ), 0xFF22C55E.toInt()
                        )
                    }
                    actionButton(Localization.btnPlayCinematic(lang), 0xFF7C3AED.toInt()) { engine.playCinematic() }
                    for (c in sys.cinematics.takeLast(3)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${c.titleAr} · ${c.durationSeconds.toInt()} ث ${if (c.played) "✓" else ""}",
                                "${c.titleEn} · ${c.durationSeconds.toInt()} s ${if (c.played) "✓" else ""}"
                            )
                        )
                    }
                    infoCard(
                        Localization.text(
                            lang,
                            "قرارات: ${p.storyDecisions.size} · ألقاب: ${p.storyTitlesEarned.size} · شرف: ${p.storyHonourPoints}",
                            "decisions: ${p.storyDecisions.size} · titles: ${p.storyTitlesEarned.size} · honour: ${p.storyHonourPoints}"
                        )
                    )
                }
                1 -> {
                    sectionTitle(Localization.storyTabContracts(lang))
                    if (p.storyContracts.isEmpty()) infoCard(Localization.storyNoContracts(lang))
                    // (#695) Contracts grouped by track.
                    val grouped = p.storyContracts.filter { it.kind.trackAr.isNotBlank() }.groupBy { it.kind.trackAr }
                    for ((track, list) in grouped) {
                        val first = list.firstOrNull() ?: continue
                        sectionTitle(Localization.text(lang, track, first.kind.trackEn), 0xFF38BDF8.toInt())
                        for (c in list.take(6)) {
                            val state = when {
                                c.completed -> "✔"
                                c.failed -> "✖"
                                c.accepted -> "⏳"
                                else -> "•"
                            }
                            infoCard(
                                Localization.text(
                                    lang,
                                    "$state ${c.titleAr}\n${c.briefAr}\n${c.rewardCredits} CR · ${c.progress}/${c.targetCount}" +
                                        (if (c.timerTotalSeconds > 0f) " · ⏱ ${c.timerSeconds.toInt()} ث" else ""),
                                    "$state ${c.titleEn}\n${c.briefEn}\n${c.rewardCredits} CR · ${c.progress}/${c.targetCount}" +
                                        (if (c.timerTotalSeconds > 0f) " · ⏱ ${c.timerSeconds.toInt()} s" else "")
                                ), if (c.completed) 0xFF22C55E.toInt() else if (c.failed) 0xFFEF4444.toInt() else 0xFF1E293B.toInt()
                            )
                            if (!c.accepted && !c.completed && !c.failed) {
                                actionButton(Localization.btnAcceptContract(lang, Localization.text(lang, c.titleAr, c.titleEn))) {
                                    engine.acceptStoryContract(c.id)
                                }
                            }
                        }
                    }
                    actionButton(Localization.btnBetrayContract(lang), 0xFFEF4444.toInt()) { engine.betrayStoryContract() }
                    for ((i, off) in p.betrayalOffers.withIndex()) {
                        if (off.accepted) continue
                        infoCard(
                            Localization.text(
                                lang,
                                "عرض ${off.rivalNameAr}: ${off.payoutCredits} CR مقابل خيانة العقد (-${off.reputationCost} سمعة)",
                                "${off.rivalNameEn} offer: ${off.payoutCredits} CR to betray the contract (-${off.reputationCost} rep)"
                            ), 0xFFEF4444.toInt()
                        )
                        actionButton(Localization.btnConfirmBetrayal(lang), 0xFFB91C1C.toInt()) { engine.confirmBetrayal(i) }
                    }
                    sectionTitle(Localization.text(lang, "عقود خاصة", "Special Contracts"), 0xFFF59E0B.toInt())
                    actionButton(Localization.btnPrototype(lang)) { engine.testPrototypeHull() }
                    actionButton(Localization.btnSatelliteRescue(lang)) { engine.recoverFallingSatellite() }
                    actionButton(Localization.btnRadiationRescue(lang), 0xFFEF4444.toInt()) { engine.rescueIrradiatedCrew() }
                    actionButton(Localization.btnEcology(lang), 0xFF22C55E.toInt()) { engine.restoreBiosphereEcology() }
                    actionButton(Localization.btnPhotoSurvey(lang)) { engine.photoSurveyBody() }
                    actionButton(Localization.btnNegotiate(lang), 0xFF0E7490.toInt()) { engine.negotiateEnemySurrender() }
                }
                2 -> {
                    sectionTitle(Localization.storyTabCompanions(lang))
                    for (c in p.companions) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${c.nameAr} — ${c.roleAr}\n${c.backstoryAr}\nولاء ${c.loyaltyLevel}/4 (${c.loyaltyPoints}/100)${if (c.personalQuestDone) " · مهمته الشخصية مكتملة ✓" else ""}",
                                "${c.nameEn} — ${c.roleEn}\n${c.backstoryEn}\nloyalty ${c.loyaltyLevel}/4 (${c.loyaltyPoints}/100)${if (c.personalQuestDone) " · personal quest done ✓" else ""}"
                            ), 0xFF38BDF8.toInt()
                        )
                        actionButton(Localization.btnCompanionQuest(lang, Localization.text(lang, c.nameAr, c.nameEn))) {
                            engine.progressCompanionQuest(c.id)
                        }
                    }
                    sectionTitle("${p.shipAi.name}", 0xFFA855F7.toInt())
                    infoCard(
                        Localization.text(
                            lang,
                            "ذكاء السفينة: ثقة ${p.shipAi.trustLevel}/100 · أسلوب ${p.shipAi.learnedStyle}\n" +
                                "فكاهة ${p.shipAi.humourPct}% · رسمية ${p.shipAi.formalityPct}% · قتالية ${p.shipAi.combatBiasPct}%\n" +
                                "محادثات: ${p.shipAi.conversationCount}",
                            "Ship AI: trust ${p.shipAi.trustLevel}/100 · style ${p.shipAi.learnedStyle}\n" +
                                "humour ${p.shipAi.humourPct}% · formality ${p.shipAi.formalityPct}% · combat ${p.shipAi.combatBiasPct}%\n" +
                                "conversations: ${p.shipAi.conversationCount}"
                        ), 0xFFA855F7.toInt()
                    )
                    actionButton(Localization.btnTalkAi(lang), 0xFF7C3AED.toInt()) { engine.talkToShipAi("status") }
                    actionButton(Localization.btnAiJoke(lang)) { engine.talkToShipAi("joke") }
                }
                3 -> {
                    sectionTitle(Localization.storyTabLog(lang))
                    val today = engine.todaysCaptainLog()
                    if (today.isEmpty()) infoCard(Localization.storyLogEmpty(lang), 0xFF334155.toInt())
                    for (e in today.take(12)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "[يوم ${e.day}] ${e.kindAr} — ${e.systemNameAr}\n${e.bodyAr}",
                                "[Day ${e.day}] ${e.kindEn} — ${e.systemNameEn}\n${e.bodyEn}"
                            )
                        )
                    }
                    infoCard(
                        Localization.text(
                            lang,
                            "إجمالي المدخلات: ${p.captainLog.size} · اليوم: ${today.size}",
                            "total entries: ${p.captainLog.size} · today: ${today.size}"
                        )
                    )
                }
                4 -> {
                    sectionTitle(Localization.storyTabInbox(lang))
                    val unread = p.inboxMessages.count { !it.read }
                    infoCard(
                        Localization.text(lang, "رسائل غير مقروءة: $unread", "unread messages: $unread"),
                        if (unread > 0) 0xFFF59E0B.toInt() else 0xFF334155.toInt()
                    )
                    actionButton(Localization.btnReadInbox(lang)) { engine.readNextInboxMessage() }
                    for (m in p.inboxMessages.take(8)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${if (m.read) "✓" else "●"} ${m.senderAr}: ${m.subjectAr}\n${m.bodyAr}",
                                "${if (m.read) "✓" else "●"} ${m.senderEn}: ${m.subjectEn}\n${m.bodyEn}"
                            ), if (m.read) 0xFF334155.toInt() else 0xFFF59E0B.toInt()
                        )
                    }
                }
                else -> {
                    sectionTitle(Localization.storyTabMysteries(lang))
                    infoCard(
                        Localization.text(
                            lang,
                            "مفاتيح الحضارة: ${p.ancientKeys.keysFound}/${p.ancientKeys.keysTotal}\n" +
                                "رموز مفكوكة: ${p.ancientKeys.glyphsDecoded}/${p.ancientKeys.glyphsTotal}\n" +
                                "إحداثيات البوابة: ${if (p.ancientKeys.gateCoordinatesKnown) "معروفة ✓" else "مجهولة"}",
                            "Ancient keys: ${p.ancientKeys.keysFound}/${p.ancientKeys.keysTotal}\n" +
                                "glyphs decoded: ${p.ancientKeys.glyphsDecoded}/${p.ancientKeys.glyphsTotal}\n" +
                                "gate coordinates: ${if (p.ancientKeys.gateCoordinatesKnown) "known ✓" else "unknown"}"
                        ), 0xFFA855F7.toInt()
                    )
                    actionButton(Localization.btnCantinaRumor(lang)) { engine.hearCantinaRumor() }
                    actionButton(Localization.btnDigTreasure(lang), 0xFFF59E0B.toInt()) { engine.digRumorTreasure() }
                    actionButton(Localization.btnRecoverBlackBox(lang)) { engine.recoverBlackBox() }
                    for (enc in sys.storyEncounters.filter { !it.resolved }.take(2)) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${enc.titleAr}\n${enc.descriptionAr}\n${(enc.pos.distanceTo(p.pos) / 1000.0).toInt()} كم",
                                "${enc.titleEn}\n${enc.descriptionEn}\n${(enc.pos.distanceTo(p.pos) / 1000.0).toInt()} km"
                            )
                        )
                        for (i in enc.optionEn.indices) {
                            actionButton(Localization.text(lang, enc.optionAr.getOrElse(i) { "?" }, enc.optionEn[i])) {
                                engine.resolveSpaceEncounter(i)
                            }
                        }
                    }
                    sectionTitle(Localization.text(lang, "أقفال الشيفرة", "Cipher Locks"), 0xFF38BDF8.toInt())
                    val puzzle = p.cipherPuzzles.firstOrNull { !it.solved }
                    if (puzzle != null) {
                        infoCard(
                            Localization.text(
                                lang,
                                "${puzzle.siteNameAr} — أدخل ${puzzle.sequence.size} أرقام بالترتيب الصحيح (${puzzle.entered.size}/${puzzle.sequence.size})",
                                "${puzzle.siteNameEn} — enter ${puzzle.sequence.size} digits in order (${puzzle.entered.size}/${puzzle.sequence.size})"
                            )
                        )
                        for (d in 1..4) {
                            actionButton(Localization.btnCipherDigit(lang, d), 0xFF1E293B.toInt()) {
                                engine.enterCipherDigit(d)
                            }
                        }
                    }
                    sectionTitle(Localization.text(lang, "آثار ومعارض", "Relics & Museum"), 0xFFF59E0B.toInt())
                    actionButton(Localization.btnScanRelic(lang)) { engine.scanHistoricRelic() }
                    actionButton(Localization.btnDonateRelic(lang), 0xFF22C55E.toInt()) { engine.donateRelicToMuseum() }
                    infoCard(
                        Localization.text(
                            lang,
                            "آثار ممسوحة: ${p.historicRelicsScanned.size} · معروضات المتحف: ${p.museumExhibits.size}\n" +
                                "سفن جيلية: ${p.generationShipsFound} · صناديق سوداء: ${p.blackBoxesRecovered}",
                            "relics scanned: ${p.historicRelicsScanned.size} · museum exhibits: ${p.museumExhibits.size}\n" +
                                "generation ships: ${p.generationShipsFound} · black boxes: ${p.blackBoxesRecovered}"
                        )
                    )
                    p.uniqueMerchant?.let { m ->
                        infoCard(
                            Localization.text(
                                lang,
                                "${m.nameAr} — ${m.specialtyAr}\nيعرض ${m.offerItemAr} مقابل ${m.offerCredits} CR",
                                "${m.nameEn} — ${m.specialtyEn}\noffers ${m.offerItemEn} for ${m.offerCredits} CR"
                            ), 0xFF22C55E.toInt()
                        )
                        actionButton(Localization.btnUniqueMerchant(lang), 0xFF166534.toInt()) { engine.dealWithUniqueMerchant() }
                    }
                    sectionTitle(Localization.text(lang, "أزمة المجرة", "Galactic Crisis"), 0xFFEF4444.toInt())
                    actionButton(Localization.btnCrisisStart(lang), 0xFFB91C1C.toInt()) { engine.triggerGalacticCrisis() }
                    actionButton(Localization.btnCrisisUnite(lang), 0xFF0E7490.toInt()) {
                        engine.uniteFactionForCrisis(sys.controllingFaction)
                    }
                    actionButton(Localization.btnCrisisResolve(lang), 0xFFF59E0B.toInt()) { engine.resolveGalacticCrisis() }
                }
            }
            refreshStatus()
        }

        fun rebuildTabs() {
            tabRow.removeAllViews()
            for (i in shortAr.indices) {
                val b = makeButton(
                    ctx,
                    Localization.text(lang, shortAr[i], shortEn[i]),
                    bgColor = if (i == activeTab) 0xFF6D28D9.toInt() else 0xFF1E293B.toInt()
                ) {
                    activeTab = i
                    rebuildTabs()
                    buildTab()
                }
                b.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = 4 }
                tabRow.addView(b)
            }
        }

        rebuildTabs()
        buildTab()
        dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }

    // =========================================================================
    // Section 15: Graphics, Visual Effects & Engine dialog (701-750)
    // =========================================================================
    fun showGraphicsDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val player = engine.player
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF070A12.toInt())
            setPadding(24, 18, 24, 14)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(
            makeText(
                ctx,
                Localization.text(lang, "استوديو الرسوميات والمؤثرات", "GRAPHICS & VISUAL FX STUDIO"),
                16f, 0xFF38BDF8.toInt(), true
            )
        )
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.66f).toInt().coerceAtLeast(320)
            ).apply { topMargin = 10 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        root.addView(scroll)

        fun row(labelAr: String, labelEn: String, action: () -> String) {
            val b = makeButton(
                ctx,
                Localization.text(lang, labelAr, labelEn),
                bgColor = 0xFF0F2A3B.toInt()
            ) {
                statusTv.text = action()
                onSaved()
            }
            body.addView(b)
        }

        fun header(ar: String, en: String) {
            body.addView(
                makeText(ctx, Localization.text(lang, ar, en), 13f, 0xFFF59E0B.toInt(), true).apply {
                    setPadding(0, 12, 0, 2)
                }
            )
        }

        header("— خط الأنابيب الفيزيائي PBR —", "— PBR MATERIAL PIPELINE —")
        row("تبديل خط PBR (معدنية/خشونة/AO)", "Toggle PBR (metallic/roughness/AO)") { engine.togglePbrPipeline() }
        row("معدنية +10%", "Metallic +10%") { engine.setMaterialChannel("metallic", player.metallicPct + 10f) }
        row("خشونة -10%", "Roughness -10%") { engine.setMaterialChannel("roughness", player.roughnessPct - 10f) }
        row("خرائط الإطباق الطبيعي", "Normal maps") {
            player.normalMapsEnabled = !player.normalMapsEnabled
            Localization.text(lang, "خرائط الإطباق: ${if (player.normalMapsEnabled) "مفعّلة" else "مطفأة"}",
                "Normal maps: ${if (player.normalMapsEnabled) "on" else "off"}")
        }
        row("خرائط الإضاءة الذاتية للمحركات", "Emissive engine maps") {
            engine.setMaterialChannel("emissive", if (player.emissiveThrustersPct > 50f) 30f else 90f)
        }
        row("مسبار الانعكاس والرقائق الذهبية", "Reflection probe & gold foil") { engine.tuneReflectionProbe(0.2f) }

        header("— الظلال والإضاءة —", "— SHADOWS & LIGHTING —")
        row("ظلال فورية (تتابع متعدد)", "Real-time cascade shadows") { engine.toggleShadows() }
        row("ظلال النجمين في الأنظمة الثنائية", "Binary-star dual shadows") { engine.binaryLightingReport() }
        row("انعكاس النجم على الكواكب المحيطية", "Star reflection on oceans") { engine.oceanReflectionReport() }
        row("تشتت الحلقات الأمامي", "Ring forward-scattering") { engine.ringScatteringReport() }
        row("عمق معكوس Reverse-Z", "Reverse-Z depth buffer") { engine.toggleReverseDepth() }

        header("— المعالجة البعدية —", "— POST PROCESSING —")
        row("شدّة الوهج HDR Bloom +10%", "HDR bloom +10%") { engine.adjustPostFx("bloom", 0.1f) }
        row("هالة العدسة Lens Flare +10%", "Lens flare +10%") { engine.adjustPostFx("flare", 0.1f) }
        row("الشريط الضوئي المتباين", "Anamorphic streak +10%") { engine.adjustPostFx("anamorphic", 0.1f) }
        row("تشتت لوني (نبضة)", "Chromatic aberration pulse") { engine.triggerChromaticPulse() }
        row("ضبابية حركية طرفية", "Radial motion blur") {
            engine.applyBoostVisuals(player.postProcess.motionBlurRadial < 0.1f)
        }
        row("عمق الميدان في القوائم", "Menu depth-of-field") { engine.menuDepthOfField(player.postProcess.depthOfField < 0.1f) }
        row("تدرج ACES السينمائي", "ACES filmic tone mapping") { engine.toggleToneMapping() }
        row("تكيّف التعرض التلقائي (نجم ساطع)", "Auto-exposure toward a bright star") { engine.adaptExposure(true) }
        row("تكيّف التعرض التلقائي (فضاء مظلم)", "Auto-exposure in dark space") { engine.adaptExposure(false) }
        row("نطاق ألوان واسع HDR10", "HDR10 wide colour gamut") { engine.toggleWideColour() }
        row("لقطة شاشة سينمائية", "Cinematic screenshot") { engine.captureScreenshot() }

        header("— جودة العرض —", "— RENDER QUALITY —")
        row("تبديل مستوى الجودة (MSAA / تظليل / تضليع)", "Cycle quality tier (MSAA/shadows/tessellation)") {
            engine.cycleRenderQuality()
        }
        row("كثافة السديم الحجمي +10%", "Volumetric nebula +10%") { engine.adjustNebulaVolume(10f) }
        row("الأشعة الإلهية الحجمية", "Volumetric god-rays") { engine.toggleGodRays() }
        row("شريط درب التبانة الإجرائي", "Procedural Milky Way band") { engine.milkyWayDensityReport() }
        row("عدسة الجاذبية حول الثقب الأسود", "Gravitational lensing") { engine.gravitationalLensingReport() }

        header("— المؤثرات الحيّة —", "— LIVE EFFECTS —")
        row("إطلاق شرر عند نقطة الملامسة", "Emit contact sparks") {
            engine.emitContactSparks(player.pos + player.orientation.forwardDouble() * 30.0, 12, true)
        }
        row("موجة صدمية متوسعة", "Spawn shockwave") {
            engine.spawnShockwave(player.pos + player.orientation.forwardDouble() * 400.0, 900.0)
        }
        row("تموّج سداسي على الدرع", "Hex shield ripple") {
            engine.spawnShieldRipple(player.pos + player.orientation.forwardDouble() * 20.0)
        }
        row("قوس كهربائي بين الحطام", "Lightning arc") { engine.spawnLightningArc() }
        row("شبكة مسح هولوغرافية", "Holographic scan grid") { engine.drawScanGrid() }
        row("أثر حرق على الهيكل", "Scorch decal on hull") { engine.applyScorchDecal() }
        row("تناثر شظايا طافية", "Scatter floating debris") {
            engine.spawnDebrisField(player.pos + player.orientation.forwardDouble() * 600.0, 12)
        }
        row("تشويه حراري خلف الفوهات", "Heat haze behind nozzles") { engine.triggerHeatHaze(85f) }
        row("دخول نفق فرط فضائي", "Enter hyperspace tunnel") { engine.enterHyperspaceTunnel() }
        row("انفجار المفاعل المتسلسل", "Reactor split cascade") { engine.triggerReactorCascade() }

        header("— قمرة القيادة والزجاج —", "— COCKPIT & GLASS —")
        row("عرض الطيار والشاشات الهولوغرامية", "Pilot avatar & holographic screens") {
            engine.toggleCockpitPresentation()
        }
        row("تحريك يدَي الطيار", "Animate pilot hands") { engine.animateCockpitControls(0.6f, -0.4f) }
        row("إسقاط اسم النجم على الزجاج", "Diegetic star projection") { engine.diegeticStarProjection() }
        row("صقيع وتكاثف على الزجاج", "Frost & condensation on glass") { engine.updateCockpitFrost(4f) }
        row("إذابة الجليد وبخار", "Melt ice into steam") { engine.meltCockpitIce() }
        row("تشقق الزجاج مع الانكسار", "Crack the canopy (refraction)") { engine.crackCockpitGlass() }
        row("إصلاح زجاج القمرة (1400 CR)", "Repair canopy glass (1400 CR)") { engine.repairCockpitGlass() }
        row("لون الليزر المخصص", "Custom laser colour") { engine.cycleLaserColour() }

        val stats = engine.createHudSnapshot().graphicsHud
        statusTv.text = Localization.text(
            lang,
            "الجودة ${stats.qualityTier.nameAr} · ${stats.frameTimeMs.let { String.format("%.1f", it) }} مللي/إطار · تأثيرات ${stats.activeEffects} · شظايا ${stats.floatingDebris} · آثار ${stats.decalsActive}",
            "Quality ${stats.qualityTier.nameEn} · ${String.format("%.1f", stats.frameTimeMs)} ms/frame · ${stats.activeEffects} FX · ${stats.floatingDebris} debris · ${stats.decalsActive} decals"
        )

        val dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }

    // =========================================================================
    // Section 16: Audio, Music & Sound Mixing dialog (751-800)
    // =========================================================================
    fun showAudioDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val player = engine.player
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF080B12.toInt())
            setPadding(24, 18, 24, 14)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(
            makeText(
                ctx,
                Localization.text(lang, "استوديو الصوت والموسيقى", "AUDIO & MUSIC STUDIO"),
                16f, 0xFF22D3EE.toInt(), true
            )
        )
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val meterTv = makeText(ctx, "", 11f, 0xFF38BDF8.toInt())
        root.addView(meterTv)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.6f).toInt().coerceAtLeast(320)
            ).apply { topMargin = 8 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        root.addView(scroll)

        lateinit var refreshMeter: () -> Unit

        fun row(labelAr: String, labelEn: String, action: () -> String) {
            body.addView(
                makeButton(ctx, Localization.text(lang, labelAr, labelEn), bgColor = 0xFF0C2B33.toInt()) {
                    statusTv.text = action()
                    refreshMeter()
                    onSaved()
                }
            )
        }

        fun fader(busName: String, labelAr: String, labelEn: String) {
            val rowLayout = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 2, 0, 2)
            }
            val label = makeText(
                ctx,
                Localization.text(lang, labelAr, labelEn) + "  " + engine.audioBusPercent(busName).toInt() + "%",
                11.5f, 0xFFE2E8F0.toInt()
            )
            label.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            rowLayout.addView(label)
            fun mkChip(txt: String, delta: Float) = makeButton(ctx, txt, bgColor = 0xFF134E4A.toInt()) {
                val next = (engine.audioBusPercent(busName) + delta).coerceIn(0f, 100f)
                statusTv.text = engine.setAudioBus(busName, next)
                label.text = Localization.text(lang, labelAr, labelEn) + "  " + next.toInt() + "%"
                refreshMeter()
                onSaved()
            }
            rowLayout.addView(mkChip("-", -10f))
            rowLayout.addView(mkChip("+", 10f))
            body.addView(rowLayout)
        }

        fun header(ar: String, en: String) {
            body.addView(
                makeText(ctx, Localization.text(lang, ar, en), 13f, 0xFFF59E0B.toInt(), true).apply {
                    setPadding(0, 12, 0, 2)
                }
            )
        }

        header("— منزلقات المستويات المستقلة (#778) —", "— INDEPENDENT BUS FADERS (#778) —")
        fader("MASTER", "الرئيسي", "Master")
        fader("MUSIC", "الموسيقى", "Music")
        fader("SFX", "المؤثرات", "SFX")
        fader("SHIP_AI", "حاسوب السفينة", "Ship AI")
        fader("AMBIENCE", "البيئة", "Ambience")
        fader("RADIO", "الراديو", "Radio")
        fader("UI", "واجهة", "UI")

        header("— الموسيقى التكيفية (#751-753, #772) —", "— ADAPTIVE SCORE (#751-753, #772) —")
        row("مزاج استكشاف", "Exploration mood") { engine.setMusicMood(MusicMood.EXPLORATION) }
        row("مزاج قتال", "Combat mood") { engine.setMusicMood(MusicMood.COMBAT) }
        row("مزاج مركز المجرة", "Galactic Core mood") { engine.setMusicMood(MusicMood.CORE) }
        row("مزاج الزعيم", "Boss mood") { engine.setMusicMood(MusicMood.BOSS) }
        row("مزاج النظام الثنائي", "Binary system mood") { engine.setMusicMood(MusicMood.BINARY) }
        row("رفع شدة الموسيقى إلى 90%", "Ramp intensity to 90%") { engine.rampMusicIntensity(90f) }
        row("تهدئة الموسيقى إلى 15%", "Calm intensity to 15%") { engine.rampMusicIntensity(15f) }
        row("تمدد زمني موسيقي عند القفز", "Musical time-stretch on jump") { engine.musicJumpTransition() }

        header("— الراديو المجري (#779) —", "— GALACTIC RADIO (#779) —")
        row("فتح/إغلاق المشغل", "Open / close player") { engine.toggleRadioPlayer() }
        row("تشغيل المحطة الحالية", "Tune current station") { engine.tuneRadio(true) }
        row("إيقاف البث", "Stop broadcast") { engine.tuneRadio(false) }
        row("المحطة التالية", "Next station") { engine.nextRadioStation() }
        row("المقطع التالي", "Next track") { engine.nextRadioTrack() }

        header("— صوت حاسوب السفينة والمراقبة (#756, #757, #787) —", "— SHIP AI & CONTROL (#756, #757, #787) —")
        row("«تم شحن الدروع»", "\"Shields recharged\"") { engine.shipAiAnnounce("shields") }
        row("«تحذير حرارة مرتفعة»", "\"Warning: high heat\"") { engine.shipAiAnnounce("heat") }
        row("«٤..٣..٢..١.. قفز!»", "\"4..3..2..1.. Jump!\"") { engine.shipAiAnnounce("jump") }
        row("بث برج المراقبة: اقتراب", "Control: approach") { engine.stationControlAnnouncement(0, "approach") }
        row("بث برج المراقبة: رسو", "Control: docking") { engine.stationControlAnnouncement(0, "dock") }
        row("بث برج المراقبة: إقلاع", "Control: departure") { engine.stationControlAnnouncement(0, "depart") }
        row("نداء المرافق الآلي", "Wingman callout") { engine.wingmanCallout("engaging") }

        header("— المحرك والهيكل (#758-761, #775) —", "— ENGINE & HULL (#758-761, #775) —")
        row("بصمة صوت محرك السفينة", "Hull engine voice") { engine.engineVoiceReport(65f) }
        row("تمريرة دوبلر سريعة", "Fast Doppler fly-by") { engine.dopplerFlyBy(640f) }
        row("صرير الهيكل عند مناورة 4g", "Hull creak at 4g") { engine.hullCreak(4.2f) }
        row("نفثة RCS", "RCS puff") { engine.rcsPuffAudio() }
        row("خرير الدرع", "Shield crackle") { engine.shieldAudio(true) }

        header("— قمرة القيادة والصوت الفيزيائي (#763, #793) —", "— COCKPIT & PHYSICAL AUDIO (#763, #793) —")
        row("تحطم الزجاج وتسرب الهواء", "Canopy breach & air loss") { engine.breachCanopy() }
        row("إعادة ضغط القمرة", "Re-pressurise cabin") { engine.recompressCabin() }
        row("وضع الواقعية الفيزيائية الصوتية", "Physical audio realism") { engine.toggleVacuumRealism() }
        row("تقرير صمت الفضاء", "Vacuum silence report") { engine.vacuumSilenceReport() }

        header("— الأسلحة والتعدين (#764, #766, #783) —", "— WEAPONS & MINING (#764, #766, #783) —")
        row("صوت ريلغن", "Railgun voice") { engine.weaponVoice("railgun") }
        row("صوت بلازما", "Plasma voice") { engine.weaponVoice("plasma") }
        row("صوت رشاش آلي", "Autocannon voice") { engine.weaponVoice("autocannon") }
        row("تفتّت صخري عادي", "Rock fracture") { engine.rockFractureAudio(false) }
        row("تكسّر بلورات ثمينة", "Precious crystal shatter") { engine.rockFractureAudio(true) }
        row("أزيز تعدين على عرق ثمين", "Mining hum on rich vein") { engine.miningLaserAudio(true) }

        header("— البيئة والمحيط (#754, #755, #765, #777, #784, #794) —", "— ENVIRONMENT (#754, #755, #765, #777, #784, #794) —")
        row("نقرات النابض الراديوية", "Pulsar radio clicks") { engine.listenPulsarRadio() }
        row("همهمة الجاذبية تحت‑الصوتية", "Sub-bass gravity rumble") { engine.feelGravityRumble() }
        row("صدى داخل المحطة", "Station interior ambience") { engine.stationInteriorAmbience() }
        row("همسات الآثار القديمة", "Ancient ruins whispers") { engine.ruinsAmbience() }
        row("عاصفة أيونية في السديم", "Ion storm inside the nebula") { engine.nebulaStormAudio() }
        row("رعد كوكبي", "Planetary thunder") { engine.planetaryThunderAudio() }
        row("تأثير حاصد الوقود", "Fuel scoop whoosh") { engine.fuelScoopAudio() }

        header("— تنبيهات وإشارات (#768, #769, #786, #795) —", "— ALERTS & SIGNALS (#768, #769, #786, #795) —")
        row("تنبيه منخفض الخطورة", "Low-severity alert") { engine.severityAlert(0) }
        row("تنبيه صاروخ", "Missile warning") { engine.severityAlert(1) }
        row("صفارة طوارئ", "Emergency siren") { engine.severityAlert(2) }
        row("التقاط بث مورس", "Intercept Morse burst") { engine.interceptRadioSignal() }
        row("فك تشفير الإشارة", "Decode the signal") { engine.decodeRadioSignal() }
        row("اهتزاز الهيكل عند الانفجار", "Hull impact shudder") { engine.impactShudderAudio() }
        row("إنذار قرب (85%)", "Proximity alert (85%)") { engine.proximityAlertAudio(85f) }

        header("— العمليات والصيانة (#765, #774, #780-782, #785, #789-791, #799) —", "— OPS & MAINTENANCE (#765, #774, #780-782, #785, #789-791, #799) —")
        row("هبوط: انغلاق البوابات المعدنية", "Landing: airlock seal") { engine.airlockLandingSequence() }
        row("طرد حطام حراري", "Eject heat sink") { engine.heatSinkEjectAudio() }
        row("مشابك الإرساء وتعبئة الصواريخ", "Docking clamps & reload") { engine.dockingAudioConfirm() }
        row("الدرع متصل", "Shields online") { engine.shieldsOnlineAudio() }
        row("أجنحة تبريد / حماية حرارية", "Cooling wings / thermal") { engine.thermalProtectionAudio() }
        row("إطفاء/تشغيل الأنظمة (تسلل)", "Power down / up") { engine.stealthPowerSequence(true) }
        row("فانفير ترقية", "Level-up fanfare") { engine.levelUpAudio() }
        row("شراء سفينة جديدة", "Ship purchase jingle") { engine.shipPurchaseAudio() }
        row("نغمة مسح الطيف", "Spectrum scan ping") { engine.spectrumScanAudio(3) }
        row("بووم صوتي عند دخول الغلاف", "Atmospheric sonic boom") { engine.atmosphericEntryAudio() }

        header("— المزج والتزامن (#770, #776, #788, #792, #796, #798, #800) —", "— MIXING & SYNC (#770, #776, #788, #792, #796, #798, #800) —")
        row("نطاق ديناميكي / وضع الليل", "Night mode / dynamic range") { engine.toggleNightModeAudio() }
        row("تبديل مخرج الصوت", "Cycle output mode") { engine.cycleAudioOutputMode() }
        row("تقرير سرقة الأصوات والخفض", "Voice stealing & ducking report") { engine.audioMixingReport() }
        row("تقرير التوزيع المجسّم", "3D spatial panning report") { engine.spatialAudioReport() }
        row("نغمة تحويم الخريطة (ثقب أسود)", "Map hover tone (black hole)") { engine.mapHoverTone("black_hole") }
        row("نغمة تحويم الخريطة (خطير)", "Map hover tone (danger)") { engine.mapHoverTone("danger") }
        row("نغمة تحويم الخريطة (نابض)", "Map hover tone (pulsar)") { engine.mapHoverTone("pulsar") }
        row("تقرير تزامن الإطارات", "Frame-sync report") { engine.audioSyncReport(16.67f) }

        refreshMeter = {
            val h = engine.createHudSnapshot().audioHud
            meterTv.text = Localization.text(
                lang,
                "🎵 ${h.musicMoodLabel ?: "-"} · ${h.bpm} نبضة · شدة ${h.musicIntensityPct.toInt()}% · 📻 ${h.radioStationName ?: "مغلق"} · أصوات ${h.voicesActive} · تأخير ${String.format("%.1f", h.latencyMs)} مللي",
                "🎵 ${h.musicMoodLabel ?: "-"} · ${h.bpm} BPM · intensity ${h.musicIntensityPct.toInt()}% · 📻 ${h.radioStationName ?: "off"} · ${h.voicesActive} voices · ${String.format("%.1f", h.latencyMs)} ms"
            )
        }
        refreshMeter()
        statusTv.text = Localization.text(
            lang,
            "كل منزلق مستقل — الموسيقى والمؤثرات وحاسوب السفينة والبيئة والراديو.",
            "Every fader is independent — music, SFX, ship computer, ambience and radio."
        )

        val dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }

    // =========================================================================
    // Section 17: UI, Gameplay Flow & Controls dialog (801-850)
    // =========================================================================
    fun showUiStudioDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val player = engine.player
        engine.ensureGalaxyMapData()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF070912.toInt())
            setPadding(24, 18, 24, 14)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(
            makeText(
                ctx,
                Localization.text(lang, "استوديو الواجهة والتحكم", "UI & CONTROLS STUDIO"),
                16f, 0xFFE879F9.toInt(), true
            )
        )
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val infoTv = makeText(ctx, "", 11f, 0xFF38BDF8.toInt())
        root.addView(infoTv)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (ctx.resources.displayMetrics.heightPixels * 0.62f).toInt().coerceAtLeast(320)
            ).apply { topMargin = 8 }
        }
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        root.addView(scroll)

        lateinit var refreshInfo: () -> Unit

        fun row(labelAr: String, labelEn: String, action: () -> String) {
            body.addView(
                makeButton(ctx, Localization.text(lang, labelAr, labelEn), bgColor = 0xFF2B0F3B.toInt()) {
                    statusTv.text = action()
                    refreshInfo()
                    onSaved()
                }
            )
        }

        fun header(ar: String, en: String) {
            body.addView(
                makeText(ctx, Localization.text(lang, ar, en), 13f, 0xFFF59E0B.toInt(), true).apply {
                    setPadding(0, 12, 0, 2)
                }
            )
        }

        header("— خريطة المجرة ثلاثية الأبعاد (#801, #802, #830) —", "— 3D GALAXY MAP (#801, #802, #830) —")
        row("دوران الخريطة (سحب)", "Rotate the map (drag)") { engine.rotateGalaxyMap(60f, -20f, 1f) }
        row("تكبير الخريطة", "Zoom in") { engine.rotateGalaxyMap(0f, 0f, 1.25f) }
        row("تصغير الخريطة", "Zoom out") { engine.rotateGalaxyMap(0f, 0f, 0.8f) }
        row("بحث بالاسم: Sol / Tauri", "Search by name") { engine.searchGalaxyMap("Taur") }
        row("فلتر: نجوم عادية فقط", "Filter: normal stars") { engine.setGalaxyMapFilter("star", "NORMAL") }
        row("فلتر: ثقوب سوداء فقط", "Filter: black holes") { engine.setGalaxyMapFilter("star", "BLACK_HOLE") }
        row("فلتر: أمان عالٍ", "Filter: high security") { engine.setGalaxyMapFilter("security", "HIGH") }
        row("فلتر: أنظمة غير مستكشَفة", "Filter: unexplored only") { engine.setGalaxyMapFilter("unexplored", "ON") }
        row("مسح كل الفلاتر", "Clear all filters") {
            engine.setGalaxyMapFilter("star", "ALL") + " · " + engine.setGalaxyMapFilter("security", "ALL") +
                " · " + engine.setGalaxyMapFilter("unexplored", "OFF")
        }

        header("— مخطط المسارات والقفزات (#803, #822, #847) —", "— ROUTE PLANNER (#803, #822, #847) —")
        row("احسب مساراً إلى أبعد نظام", "Compute route to the farthest system") {
            engine.planJumpRoute(engine.player.mapStars.lastOrNull()?.summarySeed ?: -1L)
        }
        row("احسب مساراً إلى أقرب نظام", "Compute route to the nearest system") {
            val cur = engine.currentSystem()
            val near = engine.player.mapStars
                .filter { it.summarySeed != cur.seed }
                .minByOrNull { it.pos.distanceTo(cur.galPosLy) }
            engine.planJumpRoute(near?.summarySeed ?: -1L)
        }
        row("تسجيل المسار التاريخي (خط أزرق)", "Record the historic trail") { engine.recordHistoricTrail() }

        header("— الرادار والأهداف (#804, #805, #812, #825, #827, #833, #844) —", "— RADAR & TARGETING (#804, #805, #812, #825, #827, #833, #844) —")
        row("تقرير الرادار الكروي ثلاثي الأبعاد", "3D spherical radar report") { engine.sphericalRadarReport() }
        row("تمييز الكويكبات البلورية على الرادار", "Crystal asteroid radar contrast") { engine.asteroidCrystalRadar() }
        row("مجسم الهدف الهولوغرافي", "Target wireframe hologram") { engine.targetHologramReport() }
        row("أسهم الاتجاه خارج الشاشة", "Off-screen direction arrows") { engine.offScreenArrowsReport() }
        row("أرقام الأضرار على الهدف", "Damage numbers on the target") { engine.toggleDamageNumbers() }
        row("لون التصويب حسب المدى", "Range-based crosshair colour") { engine.rangeCrosshairState() }
        row("قفل أعلى تهديد", "Lock the highest threat") { engine.targetHighestThreat() }
        row("قفل بالنقر على العالم", "Tap-to-lock in the world") { engine.tapToLock(ctx.resources.displayMetrics.widthPixels / 2f, ctx.resources.displayMetrics.heightPixels / 2f) }

        header("— التحكم والأجهزة (#806-810, #834, #846, #850) —", "— CONTROLS & DEVICES (#806-810, #834, #846, #850) —")
        row("عصوان افتراضيان", "Dual virtual sticks") { engine.setControlScheme(ControlScheme.DUAL_STICKS) }
        row("إمالة متدرجة", "Graded tilt") { engine.setControlScheme(ControlScheme.TILT_GRADED) }
        row("تصويب باللمس المباشر", "Direct touch aim") { engine.setControlScheme(ControlScheme.TOUCH_AIM) }
        row("معايرة الجيروسكوب والمنحنيات", "Calibrate gyro & response curves") {
            engine.calibrateControls(72f, 9f, true, 58f, 64f, 50f)
        }
        row("حفظ ملف تحكم «قتالي»", "Save a \"Combat\" control profile") {
            engine.saveControlProfile("قتالي شرس", "Aggressive")
        }
        row("تحميل ملف التحكم الأول", "Load the first control profile") {
            engine.loadControlProfile(player.controlProfiles.firstOrNull()?.id ?: "")
        }
        row("ذارع تحكم متصل / غير متصل", "Toggle gamepad connection") {
            engine.connectGamepad(!player.gamepadConnected)
        }
        row("إعادة تخصيص زر A → صاروخ", "Rebind button A to missile") {
            engine.rebindGamepadButton("A", "MISSILE", "صاروخ", "Missile")
        }
        row("ترتيب باليد الواحدة", "One-handed layout") { engine.setThumbLayout(true) }
        row("ترتيب الإبهامين", "Two-thumb layout") { engine.setThumbLayout(false) }
        row("اختصارات لوحة المفاتيح", "Keyboard shortcuts") { engine.keyboardShortcutReport() }
        row("تخطيط الأجهزة القابلة للطي", "Foldable / tablet layout") { engine.toggleFoldableLayout(true) }

        header("— الواجهة والمؤثرات (#807, #811, #823, #824, #836, #842) —", "— HUD & OVERLAYS (#807, #811, #823, #824, #836, #842) —")
        row("محرر تخطيط الواجهة: تحريك الرادار", "HUD editor: move radar") {
            engine.editHudElement("radar", 0.46f, 0.12f, 110f, 95f, true)
        }
        row("محرر تخطيط الواجهة: تكبير الأسلحة", "HUD editor: enlarge weapons pad") {
            engine.editHudElement("weapons", 0.80f, 0.70f, 130f, 80f, true)
        }
        row("فتح شاشة MFD للسوق", "Open the Market MFD") { engine.toggleMfdPanel("mfd_market") }
        row("قلب صفحة شاشة الخريطة", "Flip the Map MFD page") { engine.cycleMfdPage("mfd_map") }
        row("واجهة نظيفة للتصوير", "Clean HUD for screenshots") { engine.toggleCleanHud() }
        row("إرسال تنبيه تجريبي", "Push a test toast") {
            engine.pushToast("تم استلام شحنة من المحطة", "Shipment received from the station", "INFO", "📡")
        }
        row("سجل الاتصالات", "Comms history") { engine.commsHistoryReport(6) }
        row("مساعدة واختصارات", "Help & shortcuts") { engine.toggleHelpOverlay() }
        row("الموضوع التالي في المساعدة", "Next help topic") { engine.nextHelpTopic() }
        row("نصيحة شاشة التحميل", "Loading-screen tip") { engine.nextLoadingTip() }
        row("مخطط النظام (كواكب/محطات/حطام)", "System map diagram") { engine.systemMapDiagram() }

        header("— الطيران والكاميرا (#809, #813, #828-832, #843) —", "— FLIGHT & CAMERA (#809, #813, #828-832, #843) —")
        row("الخانق 0%", "Throttle 0%") { engine.setThrottlePercent(0f) }
        row("الخانق 100%", "Throttle 100%") { engine.setThrottlePercent(100f) }
        row("كبح/رجوع -30%", "Brake / reverse -30%") { engine.setThrottlePercent(-30f) }
        row("مؤشرا المسار التقدّمي/التراجعي", "Prograde / retrograde markers") { engine.flightVectorMarkers() }
        row("تسريع الزمن ×2", "Time warp ×2") { engine.setTimeWarp(2) }
        row("تسريع الزمن ×4", "Time warp ×4") { engine.setTimeWarp(4) }
        row("إلغاء تسريع الزمن", "Cancel time warp") { engine.setTimeWarp(1) }
        row("توزيع الطاقة: أنظمة", "Power preset SYS") { engine.setPowerPreset(PowerPreset.SYS) }
        row("توزيع الطاقة: محركات", "Power preset ENG") { engine.setPowerPreset(PowerPreset.ENG) }
        row("توزيع الطاقة: أسلحة", "Power preset WEP") { engine.setPowerPreset(PowerPreset.WEP) }
        row("كاميرا مدارية (سحب)", "Orbit camera (drag)") { engine.orbitCamera(120f, 30f, 20f) }
        row("ضبط مجال الرؤية 78°", "Set FOV to 78°") { engine.setFov(78f) }
        row("كاميرا الصاروخ", "Missile cam") { engine.launchMissileCam() }
        row("الوصول المتوقع ETA", "Estimated time of arrival") { engine.etaReport() }
        row("استهلاك الطاقة بالثانية", "Power drain per second") { engine.powerDrainReport() }

        header("— الحوض والإحصاءات (#814, #815, #821) —", "— SHIPYARD & CAREER (#814, #815, #821) —")
        row("مقارنة Vanguard ↔ Titan", "Compare Vanguard ↔ Titan") {
            engine.compareShips(ShipHullType.VANGUARD, ShipHullType.TITAN)
        }
        row("معاينة دوّارة للسفينة", "Rotating ship preview") {
            engine.previewShip3D(player.hullType, 120f)
        }
        row("نافذة إحصاءات المسيرة", "Career statistics window") { engine.careerStatsReport() }

        header("— الأكاديمية والإتاحة (#817, #818, #819) —", "— ACADEMY & ACCESSIBILITY (#817, #818, #819) —")
        row("بدء أكاديمية الطيران", "Start the flight academy") { engine.startFlightAcademy() }
        row("إنهاء الدرس الحالي", "Complete the current lesson") { engine.completeAcademyStep() }
        row("عمى الألوان: Deuteranopia", "Colour-blind: deuteranopia") {
            engine.setAccessibility(ColorblindMode.DEUTERANOPIA, player.textScalePreset, player.reduceFlicker, player.reduceScreenShake)
        }
        row("تباين عالٍ + تقليل الوميض", "High contrast + reduced flicker") {
            engine.setAccessibility(ColorblindMode.HIGH_CONTRAST, player.textScalePreset, true, true)
        }
        row("زيادة حجم النص", "Increase text size") { engine.adjustTextScale(1) }
        row("تصغير حجم النص", "Decrease text size") { engine.adjustTextScale(-1) }

        header("— الاقتصاد والسلامة (#820, #837, #839, #840, #841, #843, #848, #849) —", "— ECONOMY & SAFETY (#820, #837, #839, #840, #841, #843, #848, #849) —")
        row("تصفية المهام حسب الربح", "Filter missions by profit") { engine.filterMissions("", "PROFIT") }
        row("تصفية المهام حسب المسافة", "Filter missions by distance") { engine.filterMissions("", "DISTANCE") }
        row("أيقونات الذخيرة والموارد", "Ammo & resource icons") { engine.consumableIconReport() }
        row("تنبيه امتلاء الشحن", "Cargo fill alert") { engine.checkCargoFillAlert() }
        row("تلميح الربح لسلعة", "Market profit preview") { engine.marketProfitPreview("GOLD") }
        row("إمساك زر التدمير الذاتي +50%", "Hold self-destruct +50%") { engine.holdSelfDestruct(50f) }
        row("إلغاء الإجراء التدميري", "Cancel destructive action") { engine.cancelDestructiveAction() }
        row("أقرب محطة", "Nearest station") { engine.findNearestService("station") }
        row("أقرب بائع", "Nearest vendor") { engine.findNearestService("vendor") }
        row("مؤقت بقاء الغنائم", "Loot despawn timers") { engine.lootTimerReport() }

        refreshInfo = {
            val ui = engine.createHudSnapshot().uiHud
            infoTv.text = Localization.text(
                lang,
                "🧭 ${ui.controlScheme.nameAr}${ui.controlProfileName?.let { " · $it" } ?: ""} · 🗺️ ${ui.routeHops} قفزة/${ui.routeFuelPct.toInt()}% · 🎯 ${ui.targetingMode} · ⏱️ ${ui.etaLabel ?: "--:--"} · 📦 ${ui.cargoFillPct.toInt()}% · ⏳ ×${ui.timeWarpFactor}",
                "🧭 ${ui.controlScheme.nameEn}${ui.controlProfileName?.let { " · $it" } ?: ""} · 🗺️ ${ui.routeHops} hops/${ui.routeFuelPct.toInt()}% · 🎯 ${ui.targetingMode} · ⏱️ ${ui.etaLabel ?: "--:--"} · 📦 ${ui.cargoFillPct.toInt()}% · ⏳ ×${ui.timeWarpFactor}"
            )
        }
        refreshInfo()
        statusTv.text = Localization.text(
            lang,
            "الخريطة تدور باللمس، المسارات تُرسم تلقائياً، وكل زر هنا قابل للتخصيص.",
            "The map spins under your finger, routes compute themselves, and every control here is rebindable."
        )

        val dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }

    fun showProgressionDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val player = engine.player
        engine.ensureSkillTree()
        engine.ensureAchievements()
        engine.ensureTitles()
        engine.ensureMilestones()
        engine.ensureAbilities()
        engine.ensureOrnaments()
        engine.ensureCodex()
        engine.ensureTraits()
        engine.ensureChallenges()
        engine.ensureLegendaryChallenges()
        engine.ensureSecretPermits()
        engine.ensureRareDiscoveries()
        engine.ensureReputationStore()
        engine.ensureDirective()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF070912.toInt())
            setPadding(24, 18, 24, 14)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(
            makeText(
                ctx,
                Localization.btnProgressTitle(lang),
                16f, 0xFFF59E0B.toInt(), true
            )
        )
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val infoTv = makeText(ctx, "", 11f, 0xFF38BDF8.toInt())
        root.addView(infoTv)

        val scrollH = (ctx.resources.displayMetrics.heightPixels * 0.52f).toInt().coerceAtLeast(240)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollH)
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll)

        fun refreshInfo() {
            val ranks = engine.rankReport()
            val ach = "${player.achievements.count { it.unlocked }}/${player.achievements.size}"
            infoTv.text = Localization.text(
                lang,
                "$ranks\nمستوى ${player.level} · نقاط مهارة ${player.skillPoints} · إنجازات $ach · كارما ${player.karma} (${player.alignment.nameAr})",
                "$ranks\nLevel ${player.level} · ${player.skillPoints} skill points · achievements $ach · karma ${player.karma} (${player.alignment.nameEn})"
            )
        }

        fun section(titleAr: String, titleEn: String) {
            box.addView(
                makeText(ctx, Localization.text(lang, titleAr, titleEn), 13f, 0xFFE879F9.toInt(), true)
            )
        }

        fun actionBtn(ar: String, en: String, onClick: () -> Unit) {
            box.addView(
                makeButton(ctx, Localization.text(lang, ar, en), 0xFF0E7490.toInt()) { onClick() }
            )
        }

        // --- Skill tree (#851) ---
        section("شجرة المهارات (4 فروع)", "SKILL TREE (4 BRANCHES)")
        for (branch in SkillBranch.entries) {
            val nodes = player.skillNodes.filter { it.branch == branch }.sortedBy { it.tier }
            if (nodes.isEmpty()) continue
            box.addView(
                makeText(
                    ctx,
                    "${branch.icon} ${Localization.text(lang, branch.nameAr, branch.nameEn)}",
                    12f, 0xFFFACC15.toInt(), true
                )
            )
            for (node in nodes) {
                val label = Localization.text(
                    lang,
                    "${node.nameAr} — رتبة ${node.spentPoints}/${node.maxRank} (${node.costPoints} نقطة، مستوى ${node.requiredLevel})",
                    "${node.nameEn} — rank ${node.spentPoints}/${node.maxRank} (${node.costPoints} pts, lv ${node.requiredLevel})"
                )
                box.addView(
                    makeButton(
                        ctx, label,
                        if (node.spentPoints > 0) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                    ) {
                        statusTv.text = engine.unlockSkillNode(node.id)
                        refreshInfo()
                        onSaved()
                    }
                )
            }
        }
        actionBtn("+5 نقاط مهارة (تدريب)", "+5 SKILL POINTS (TRAINING)") {
            statusTv.text = engine.grantSkillPoints(5)
            refreshInfo(); onSaved()
        }

        // --- Ranks (#852) ---
        section("الرتب المجرية", "GALACTIC RANKS")
        actionBtn("نقاط قتال +500", "AWARD +500 COMBAT XP") {
            statusTv.text = engine.awardRankXp(RankTrack.COMBAT, 500)
            refreshInfo(); onSaved()
        }
        actionBtn("نقاط تجارة +500", "AWARD +500 TRADE XP") {
            statusTv.text = engine.awardRankXp(RankTrack.TRADE, 500)
            refreshInfo(); onSaved()
        }
        actionBtn("نقاط استكشاف +500", "AWARD +500 EXPLORER XP") {
            statusTv.text = engine.awardRankXp(RankTrack.EXPLORER, 500)
            refreshInfo(); onSaved()
        }

        // --- Achievements (#853) ---
        section("الإنجازات والتحدي اليومي", "ACHIEVEMENTS & DAILY CHALLENGE")
        actionBtn("فحص كل الإنجازات", "SCAN ALL ACHIEVEMENTS") {
            statusTv.text = engine.checkAllAchievements()
            refreshInfo(); onSaved()
        }
        actionBtn("استلام مكافأة اليوم (#861)", "CLAIM DAILY LOGIN (#861)") {
            statusTv.text = engine.claimDailyLogin()
            refreshInfo(); onSaved()
        }
        for (ach in player.achievements.take(14)) {
            box.addView(
                makeText(
                    ctx,
                    "${if (ach.unlocked) "🏆" else "▫"} ${Localization.text(lang, ach.nameAr, ach.nameEn)} — ${ach.progress}/${ach.targetValue} (${ach.pct.toInt()}%)",
                    10.5f,
                    if (ach.unlocked) 0xFFFBBF24.toInt() else 0xFF94A3B8.toInt()
                )
            )
        }
        actionBtn("عرض الإنجاز التالي", "REPORT NEXT ACHIEVEMENT") {
            val next = player.achievements.firstOrNull { !it.unlocked }
            statusTv.text = if (next == null) {
                Localization.text(lang, "كل الإنجازات مفتوحة!", "Every achievement unlocked!")
            } else {
                engine.reportAchievement(next.id, next.progress)
            }
            refreshInfo(); onSaved()
        }

        // --- Titles (#854) ---
        section("الألقاب", "TITLES")
        for (t in player.honorTitles) {
            box.addView(
                makeButton(
                    ctx,
                    "${if (t.equipped) "★ " else ""}${Localization.text(lang, t.nameAr, t.nameEn)} — ${Localization.text(lang, t.requirementAr, t.requirementEn)}",
                    if (t.earned) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.equipTitle(t.id)
                    refreshInfo(); onSaved()
                }
            )
        }

        // --- Crew (#855, #856) ---
        section("الطاقم", "CREW")
        actionBtn("وظّف ملاحاً", "HIRE NAVIGATOR") {
            statusTv.text = engine.hireCrew(CrewRole.NAVIGATOR); refreshInfo(); onSaved()
        }
        actionBtn("وظّف مهندساً", "HIRE ENGINEER") {
            statusTv.text = engine.hireCrew(CrewRole.ENGINEER); refreshInfo(); onSaved()
        }
        actionBtn("وظّف مدفعياً", "HIRE GUNNER") {
            statusTv.text = engine.hireCrew(CrewRole.GUNNER); refreshInfo(); onSaved()
        }
        actionBtn("تدريب الطاقم +100", "TRAIN CREW +100") {
            statusTv.text = engine.trainCrew(100); refreshInfo(); onSaved()
        }
        for (c in player.crew) {
            box.addView(
                makeText(
                    ctx,
                    "• ${Localization.text(lang, c.nameAr, c.nameEn)} — ${Localization.text(lang, c.role.nameAr, c.role.nameEn)} · Lv ${c.level} · مهارة ${c.overallSkill} · ${c.salaryPerDay} CR/يوم${if (c.lost) " ☠" else ""}",
                    10.5f, if (c.lost) 0xFFEF4444.toInt() else Color.WHITE
                )
            )
        }

        // --- Karma / alignment (#857) ---
        section("الكارما والمظهر", "KARMA & ALIGNMENT")
        actionBtn("عمل خيِر (+50)", "GOOD DEED (+50)") {
            statusTv.text = engine.adjustKarma(50, "عمل خير", "Good deed"); refreshInfo(); onSaved()
        }
        actionBtn("عمل شرير (-50)", "EVIL DEED (-50)") {
            statusTv.text = engine.adjustKarma(-50, "عمل شرير", "Evil deed"); refreshInfo(); onSaved()
        }

        // --- Modes (#858, #859) ---
        section("نمط اللعب", "GAME MODE")
        for (mode in ProgressionMode.entries) {
            box.addView(
                makeButton(
                    ctx,
                    (if (player.progressionMode == mode) "✔ " else "") + Localization.text(lang, mode.nameAr, mode.nameEn),
                    if (player.progressionMode == mode) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.setProgressionMode(mode); refreshInfo(); onSaved()
                }
            )
        }

        // --- Dossier / card (#860, #899) ---
        section("ملف الطيار وبطاقة الهوية", "PILOT DOSSIER & ID CARD")
        actionBtn("تحديث الملف " + player.dossier.callsign, "UPDATE DOSSIER " + player.dossier.callsign) {
            statusTv.text = engine.updateDossier(engine.player.callsignState.callsign)
            refreshInfo(); onSaved()
        }
        actionBtn("توليد بطاقة المشاركة (#899)", "GENERATE SHARE CARD (#899)") {
            statusTv.text = engine.generatePilotIdCard()
            refreshInfo(); onSaved()
        }
        actionBtn("بث النداء (#884)", "TRANSMIT CALLSIGN (#884)") {
            statusTv.text = engine.transmitCallsign(); refreshInfo(); onSaved()
        }

        // --- Directives (#861) ---
        section("التوجيه المجتمعي الأسبوعي", "WEEKLY COMMUNITY DIRECTIVE")
        val dir = player.directives.firstOrNull()
        if (dir != null) {
            box.addView(
                makeText(
                    ctx,
                    "${Localization.text(lang, dir.titleAr, dir.titleEn)} — ${dir.deliveredUnits}/${dir.targetUnits} (${dir.pct.toInt()}%)",
                    11f, 0xFF34D399.toInt()
                )
            )
        }
        actionBtn("سلّم 500 وحدة", "DELIVER 500 UNITS") {
            statusTv.text = engine.contributeToDirective(500); refreshInfo(); onSaved()
        }

        // --- Prestige (#862) ---
        section("البرستيج و New Game+", "PRESTIGE & NEW GAME+")
        actionBtn("بدء Deep Core+ (برستيج ${player.prestige.prestigeLevel})", "START DEEP CORE+ (prestige ${player.prestige.prestigeLevel})") {
            statusTv.text = engine.startNewGamePlus(); refreshInfo(); onSaved()
        }

        // --- Ship mastery / registration (#863, #881) ---
        section("إتقان السفينة والتسجيل", "SHIP MASTERY & REGISTRATION")
        actionBtn("إتقان السفينة +250 خبرة", "SHIP MASTERY +250 XP") {
            statusTv.text = engine.awardShipMastery(250); refreshInfo(); onSaved()
        }
        actionBtn("تسجيل هيكل جديد", "NEW HULL REGISTRATION") {
            statusTv.text = engine.setShipRegistration(
                player.hullType.nameEn + "-" + (player.shipRegistration.renameCount + 1),
                "SO-" + (1000 + player.shipRegistration.renameCount * 7)
            )
            refreshInfo(); onSaved()
        }
        actionBtn("مقارنة بمرجع الفئة (#892)", "CLASS BENCHMARK (#892)") {
            statusTv.text = engine.compareToClassReference(); onSaved()
        }

        // --- Research (#864) ---
        section("مختبر الأبحاث", "RESEARCH LAB")
        actionBtn("+10 نقاط بحث", "+10 RESEARCH POINTS") {
            statusTv.text = engine.gainResearchPoints(10); refreshInfo(); onSaved()
        }
        actionBtn("فتح تقنية تبريد متقدم", "UNLOCK ADVANCED COOLING") {
            statusTv.text = engine.unlockResearchTech("tech_cooling", "تبريد متقدم", "Advanced Cooling", 20)
            refreshInfo(); onSaved()
        }
        actionBtn("فتح مستشعر عميق", "UNLOCK DEEP SENSOR") {
            statusTv.text = engine.unlockResearchTech("tech_sensor", "مستشعر عميق", "Deep Sensor", 30)
            refreshInfo(); onSaved()
        }

        // --- Trophies & ornaments (#865, #866) ---
        section("تذكارات القمرة والزينة", "COCKPIT TROPHIES & ORNAMENTS")
        actionBtn("إضافة تذكار زعيم", "ADD BOSS TROPHY") {
            statusTv.text = engine.addBossTrophy("زعيم الأسطول", "Fleet Warlord"); refreshInfo(); onSaved()
        }
        for (o in player.ornaments) {
            box.addView(
                makeButton(
                    ctx,
                    "${if (o.equipped) "★ " else ""}${o.icon} ${Localization.text(lang, o.nameAr, o.nameEn)}",
                    if (o.equipped) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.equipOrnament(o.id); refreshInfo(); onSaved()
                }
            )
        }

        // --- Abilities (#867) ---
        section("القدرات النشطة", "ACTIVE ABILITIES")
        for (ab in player.abilities) {
            box.addView(
                makeButton(
                    ctx,
                    "${Localization.text(lang, ab.nameAr, ab.nameEn)} — ${if (ab.ready) Localization.text(lang, "جاهزة", "READY") else "${ab.cooldownRemaining.toInt()}s"}",
                    if (ab.ready) 0xFF0E7490.toInt() else 0xFF1E293B.toInt(),
                    enabled = ab.ready
                ) {
                    statusTv.text = engine.activateAbility(ab.id); refreshInfo(); onSaved()
                }
            )
        }

        // --- Traits (#868) ---
        section("سمات الشخصية", "CHARACTER TRAITS")
        for (t in player.traits) {
            box.addView(
                makeButton(
                    ctx,
                    "${if (t.selected) "✔ " else ""}${Localization.text(lang, t.nameAr, t.nameEn)} — ${Localization.text(lang, t.descAr, t.descEn)}",
                    if (t.selected) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.chooseTrait(t.id); refreshInfo(); onSaved()
                }
            )
        }

        // --- Certificates (#869) ---
        section("شهادات الاستكشاف", "EXPLORER CERTIFICATES")
        actionBtn("فحص شهادة 100 ألف سنة ضوئية (#869)", "CHECK 100K LY CERTIFICATE (#869)") {
            statusTv.text = engine.checkExplorerCertificate(); refreshInfo(); onSaved()
        }

        // --- Reputation store (#870) ---
        section("متجر السمعة", "REPUTATION STORE")
        for (item in player.reputationStore) {
            box.addView(
                makeButton(
                    ctx,
                    "${Localization.text(lang, item.nameAr, item.nameEn)} — ${item.repCost} سمعة${if (item.purchased) " ✔" else ""}",
                    if (item.purchased) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.buyReputationItem(item.id); refreshInfo(); onSaved()
                }
            )
        }

        // --- Codex (#871) ---
        section("الموسوعة الفلكية", "GALACTIC CODEX")
        for (c in player.codexCategories) {
            box.addView(
                makeButton(
                    ctx,
                    "${Localization.text(lang, c.nameAr, c.nameEn)} — ${c.discoveredEntries}/${c.totalEntries} (${c.pct.toInt()}%)",
                    0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.discoverCodexEntry(c.id); refreshInfo(); onSaved()
                }
            )
        }
        actionBtn("تسجيل عينة علمية (#890)", "LOG SCIENCE SAMPLE (#890)") {
            statusTv.text = engine.logScienceSample(); onSaved()
        }
        actionBtn("بدء سباق البيانات (#890)", "START SCIENCE RACE (#890)") {
            statusTv.text = engine.startScienceRace(); onSaved()
        }

        // --- Challenges (#873, #874, #885) ---
        section("التحديات", "CHALLENGES")
        for (c in player.skillChallenges) {
            box.addView(
                makeButton(
                    ctx,
                    "${Localization.text(lang, c.nameAr, c.nameEn)} — أفضل ${c.bestScore}${if (c.completed) " ✔" else ""}",
                    if (c.completed) 0xFF166534.toInt() else 0xFF0E7490.toInt()
                ) {
                    statusTv.text = engine.runSkillChallenge(c.id); refreshInfo(); onSaved()
                }
            )
        }
        actionBtn("تحقق من تحدي التقشف (#874)", "VALIDATE AUSTERITY RUN (#874)") {
            statusTv.text = engine.validateAusterityRun(player.hullType, 0); onSaved()
        }
        for (lg in player.legendaryChallenges) {
            box.addView(
                makeButton(
                    ctx,
                    "${if (lg.unlocked) "🗝 " else "🔒 "}${Localization.text(lang, lg.nameAr, lg.nameEn)} (${lg.requiredCodexEntries} مدخل)",
                    if (lg.unlocked) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.solveLegendaryRiddle(lg.id); refreshInfo(); onSaved()
                }
            )
        }

        // --- Milestones (#875) ---
        section("المحطات البارزة", "MILESTONES")
        actionBtn("تحديث المحطات", "REFRESH MILESTONES") {
            statusTv.text = engine.updateMilestones(); refreshInfo(); onSaved()
        }
        for (m in player.milestones) {
            box.addView(
                makeText(
                    ctx,
                    "${if (m.reached) "✦" else "○"} ${Localization.text(lang, m.nameAr, m.nameEn)} — ${m.currentValue}/${m.targetValue}",
                    10.5f, if (m.reached) 0xFFFBBF24.toInt() else 0xFF94A3B8.toInt()
                )
            )
        }

        // --- Station & showroom (#876, #877) ---
        section("المقر وقاعة العرض", "HEADQUARTERS & SHOWROOM")
        actionBtn("بناء مقر الأسطول (500,000 CR)", "BUILD FLEET HQ (500,000 CR)") {
            statusTv.text = engine.buildPersonalStation(); refreshInfo(); onSaved()
        }
        actionBtn("فتح قاعة العرض", "OPEN SHOWROOM") {
            statusTv.text = engine.openHangarShowroom(); refreshInfo(); onSaved()
        }
        actionBtn("تمويل محطة حدودية (50,000 CR)", "FUND FRONTIER STATION (50,000 CR)") {
            statusTv.text = engine.donateToStation(50_000); refreshInfo(); onSaved()
        }

        // --- Threat scaling (#878) ---
        section("تصعيد التهديد", "THREAT SCALING")
        actionBtn("تحديث تصعيد التهديد", "REFRESH THREAT SCALING") {
            statusTv.text = engine.updateThreatScaling(); refreshInfo(); onSaved()
        }

        // --- Secret permits (#879) ---
        section("التصاريح السرية", "SECRET PERMITS")
        for (p in player.secretPermits) {
            box.addView(
                makeButton(
                    ctx,
                    "${if (p.granted) "✔ " else ""}${Localization.text(lang, p.orgAr, p.orgEn)} — ${Localization.text(lang, p.requirementAr, p.requirementEn)}",
                    if (p.granted) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.requestSecretPermit(p.id); refreshInfo(); onSaved()
                }
            )
        }

        // --- Mission grading (#880) ---
        section("تقييم المهام", "MISSION GRADING")
        actionBtn("تقييم مهمة (S/A/B/C/D)", "GRADE MISSION (S/A/B/C/D)") {
            statusTv.text = engine.gradeMission("mission_${player.campaignDay}", 92f, 45f, 90f)
            refreshInfo(); onSaved()
        }

        // --- Physiology (#883) ---
        section("فسيولوجيا الطيار", "PILOT PHYSIOLOGY")
        actionBtn("تحديث الترقيات الفسيولوجية", "REFRESH PHYSIOLOGY UPGRADES") {
            statusTv.text = engine.applyPhysiologyUpgrades(); onSaved()
        }

        // --- Iron streak / rescuer / negotiation (#886, #887, #888) ---
        section("الاستمرارية والإنقاذ والوساطة", "STREAKS, RESCUE & NEGOTIATION")
        actionBtn("تسجيل سلسلة نجاة (#886)", "LOG IRON STREAK (#886)") {
            statusTv.text = engine.registerSurvivalStreak(); refreshInfo(); onSaved()
        }
        actionBtn("فتح تخصص المنقذ (#887)", "UNLOCK RESCUER (#887)") {
            statusTv.text = engine.unlockRescuerSpecialisation(); refreshInfo(); onSaved()
        }
        actionBtn("الرد على إشارة إنقاذ (#887)", "ANSWER RESCUE SIGNAL (#887)") {
            statusTv.text = engine.answerRescueSignal(); refreshInfo(); onSaved()
        }
        actionBtn("وساطة مع تحالف الأرض (#888)", "NEGOTIATE WITH TERRAN ALLIANCE (#888)") {
            statusTv.text = engine.negotiateDeal(MajorFaction.TERRAN_ALLIANCE); refreshInfo(); onSaved()
        }
        actionBtn("تقرير التحليل المجري (#889)", "GALACTIC ANALYSIS (#889)") {
            statusTv.text = engine.galacticAnalysisReport(); onSaved()
        }

        // --- Loadouts (#891) ---
        section("تجهيزات محفوظة", "LOADOUT PRESETS")
        actionBtn("حفظ تجهيز قتالي", "SAVE COMBAT LOADOUT") {
            statusTv.text = engine.saveLoadoutPreset("قتالي", "Combat", "BURST", "SHIELDED", "LIGHT")
            refreshInfo(); onSaved()
        }
        for (p in player.loadoutPresets) {
            box.addView(
                makeButton(ctx, Localization.text(lang, p.nameAr, p.nameEn), 0xFF1E293B.toInt()) {
                    statusTv.text = engine.applyLoadoutPreset(p.id); onSaved()
                }
            )
        }

        // --- Hull fault log (#893) ---
        section("سجل الأعطال", "HULL FAULT LOG")
        actionBtn("تسجيل عطل مُصلح", "LOG REPAIRED FAULT") {
            statusTv.text = engine.logHullFault("تسرب في المبرد", "Coolant leak", true, 4_500, "حصار حراري", "Thermal siege")
            onSaved()
        }

        // --- Menu theme (#894) ---
        section("خلفية القائمة الديناميكية", "DYNAMIC MENU THEME")
        actionBtn("تحديث الثيم حسب النظام", "REFRESH THEME FROM SYSTEM") {
            statusTv.text = engine.updateMenuTheme(); refreshInfo(); onSaved()
        }

        // --- Rare discoveries (#895, #872) ---
        section("الاكتشافات النادرة والتذكارات", "RARE DISCOVERIES & RELICS")
        for (rd in player.rareDiscoveries) {
            box.addView(
                makeButton(
                    ctx,
                    "${if (rd.found) "✨ " else ""}${Localization.text(lang, rd.nameAr, rd.nameEn)}",
                    if (rd.found) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.registerRareDiscovery(rd.id); refreshInfo(); onSaved()
                }
            )
        }
        actionBtn("استعادة تذكار فريد (#872)", "RECOVER HIDDEN RELIC (#872)") {
            statusTv.text = engine.recoverHiddenRelic(); refreshInfo(); onSaved()
        }

        // --- Weapon diversity (#896) ---
        section("تنوّع الأسلحة", "WEAPON DIVERSITY")
        actionBtn("تسجيل استخدام ريلغن", "LOG RAILGUN USE") {
            statusTv.text = engine.recordWeaponUse("railgun", true); refreshInfo(); onSaved()
        }
        actionBtn("تسجيل استخدام صواريخ", "LOG MISSILE USE") {
            statusTv.text = engine.recordWeaponUse("missile"); refreshInfo(); onSaved()
        }
        actionBtn("تسجيل استخدام ليزر", "LOG LASER USE") {
            statusTv.text = engine.recordWeaponUse("laser"); refreshInfo(); onSaved()
        }

        // --- Starter packs (#898) ---
        section("حزم البداية", "STARTER PACKS")
        for (pack in StarterPack.entries) {
            box.addView(
                makeButton(
                    ctx,
                    (if (player.starterPack == pack) "✔ " else "") + Localization.text(lang, pack.nameAr, pack.nameEn),
                    if (player.starterPack == pack) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.applyStarterPack(pack); refreshInfo(); onSaved()
                }
            )
        }

        // --- Elite Horizon (#900) ---
        section("أفق النخبة", "ELITE HORIZON")
        actionBtn("احتفال ألعاب نارية Elite Horizon (#900)", "ELITE HORIZON FIREWORKS (#900)") {
            statusTv.text = engine.celebrateEliteHorizon(); refreshInfo(); onSaved()
        }
        actionBtn("ملخص التقدّم الكامل (#897)", "FULL PROGRESSION SUMMARY (#897)") {
            statusTv.text = engine.progressionSummary(); refreshInfo(); onSaved()
        }

        refreshInfo()
        statusTv.text = Localization.text(
            lang,
            "كل شيء هنا مرتبط بمحرك اللعبة ويُحفظ تلقائياً: المهارات، الرتب، الإنجازات، الطاقم، الكارما، الأوضاع، الأبحاث والتحف.",
            "Everything here is wired to the live engine and saved automatically: skills, ranks, achievements, crew, karma, modes, research and trophies."
        )

        val dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }

    fun showNetworkDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val player = engine.player
        engine.ensureNetworkData()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF070912.toInt())
            setPadding(24, 18, 24, 14)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, Localization.btnNetworkTitle(lang), 16f, 0xFF38BDF8.toInt(), true))
        root.addView(makeText(ctx, Localization.text(lang,
            "تجربة محلية فقط: الطيارون والنتائج والسحابة محاكاة؛ لا اتصال بلاعبين أو خادم.",
            "LOCAL SIMULATION ONLY: pilots, scores and cloud are local; no players or server are connected."),
            13f, 0xFFFBBF24.toInt(), true))
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val infoTv = makeText(ctx, "", 11f, 0xFF34D399.toInt())
        root.addView(infoTv)

        val scrollH = (ctx.resources.displayMetrics.heightPixels * 0.52f).toInt().coerceAtLeast(240)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollH)
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll)

        fun refreshInfo() {
            val net = engine.createHudSnapshot().networkHud
            infoTv.text = Localization.text(
                lang,
                "${engine.wingReport()}\n${engine.networkQualityLabel()} · نسخ محلية فقط (لا سحابة) · أصدقاء ${net.friendsOnline} · إشعارات ${net.notificationsPending}",
                "${engine.wingReport()}\n${engine.networkQualityLabel()} · local copies only (no cloud) · friends ${net.friendsOnline} · notifications ${net.notificationsPending}"
            )
        }

        fun section(ar: String, en: String) {
            box.addView(makeText(ctx, Localization.text(lang, ar, en), 13f, 0xFFE879F9.toInt(), true))
        }

        fun act(ar: String, en: String, run: () -> String) {
            box.addView(
                makeButton(ctx, Localization.text(lang, "تجربة محلية: $ar", "Local prototype: $en"), 0xFF0E7490.toInt()) {
                    statusTv.text = run()
                    refreshInfo()
                    onSaved()
                }
            )
        }

        section("السرب المشترك", "CO-OP WING")
        act("بدء سرب (طياران)", "START WING (2 PILOTS)") { engine.startWingSession(2) }
        act("بدء سرب كامل (4 طيارين)", "START FULL WING (4)") { engine.startWingSession(4) }
        act("انضمام طيار جديد", "JOIN A PILOT") { engine.joinPilot("LYRA-9", 63) }
        act("مسار عشوائي في الفضاء المفتوح (#905)", "OPEN PLAY ENCOUNTER (#905)") { engine.openPlayEncounter() }
        act("تحية طيار قريب (#905)", "GREET A PILOT (#905)") { engine.greetPilot("KESTREL-3") }

        section("مهام الأسراب", "WING MISSIONS")
        act("إنشاء مهمة سرب مشتركة (#902)", "CREATE WING MISSION (#902)") {
            engine.createWingMission("تحرير محطة محاصرة", "Relieve the besieged station", 3, 600_000)
        }
        act("الانضمام/تقدم المهمة (#902)", "JOIN/ADVANCE MISSION (#902)") {
            engine.joinWingMission(engine.player.wingMissions.lastOrNull()?.id ?: "")
        }
        act("إطلاق المهمة (#902)", "LAUNCH MISSION (#902)") {
            engine.advanceWingMission(engine.player.wingMissions.lastOrNull()?.id ?: "", 60f)
        }
        act("صيد بارجة (4-8 طيارين) (#945)", "CAPITAL SHIP HUNT (#945)") {
            engine.startCapitalShipHunt(4)
        }
        act("وابل منسّق (#945)", "COORDINATED VOLLEY (#945)") {
            engine.fireCoordinatedVolley(engine.player.netPilots.size.coerceAtLeast(4))
        }
        act("مقعد متعدد الطاقم — مقاتلة (#903)", "MULTICREW — FIGHTER (#903)") {
            engine.assignMulticrewSeat("NOVA-1", "FIGHTER")
        }
        act("مقعد متعدد الطاقم — برج (#903)", "MULTICREW — TURRET (#903)") {
            engine.assignMulticrewSeat("NOVA-1", "TURRET")
        }

        section("الساحة التنافسية (#904)", "PVP ARENA (#904)")
        act("دخول حلبة CQC", "ENTER CQC ARENA") { engine.enterArena("CQC") }
        act("لعب جولة فائزة", "PLAY A WON ROUND") {
            engine.playArenaRound(engine.player.arenaMatches.firstOrNull()?.id ?: "arena_cqc", true, 88f)
        }

        section("الكتيبة والحاملة", "SQUADRON & CARRIER")
        act("تأسيس الكتيبة (#906)", "FOUND SQUADRON (#906)") {
            engine.foundSquadron("أجنحة أوريون", "Orion Wings", "ORIW")
        }
        act("تغيير الشعار (#906)", "SET EMBLEM (#906)") { engine.setSquadronEmblem("🦅") }
        act("هدف جماعي للكتيبة (#906)", "POST SQUADRON GOAL (#906)") {
            engine.postSquadronGoal("بناء حاملة أسطول", "Build a squadron carrier", 20f)
        }
        act("حماية النظام الحالي (#906)", "PROTECT CURRENT SYSTEM (#906)") { engine.protectSystem() }
        act("شراء حاملة الأسطول (#907)", "BUY FLEET CARRIER (#907)") { engine.purchaseSquadronCarrier() }
        act("قفز الحاملة (#907)", "JUMP THE CARRIER (#907)") { engine.jumpCarrier() }
        act("تبرع معادن للمحطة (#932)", "DONATE METALS (#932)") { engine.donateMetalsToCarrier(5) }

        section("الاقتصاد المشترك", "SHARED ECONOMY")
        act("مزامنة أسعار المحطات (#908/#927)", "SYNC STATION PRICES (#908/#927)") { engine.syncSharedEconomy() }
        act("تقرير الاقتصاد العالمي (#908)", "SHARED ECONOMY REPORT (#908)") { engine.sharedEconomyReport() }
        act("تدقيق مكافحة الغش (#931)", "ANTI-CHEAT AUDIT (#931)") { engine.runAntiCheatAudit() }

        section("الحفظ السحابي", "CLOUD SAVE")
        act("رفع الحفظ للسحابة (#909)", "PUSH CLOUD SAVE (#909)") { engine.pushCloudSave() }
        act("سحب حفظ من الحاسوب (#909)", "PULL DESKTOP SAVE (#909)") { engine.pullCloudSave("cloud_pc") }
        act("ربط Google Play Games (#930)", "LINK PLAY GAMES (#930)") { engine.connectPlayGames("OdysseyPilot") }

        section("لوحات الصدارة", "LEADERBOARDS")
        act("إرسال أفضل رحلة (#910)", "SUBMIT RACE SCORE (#910)") {
            engine.submitLeaderboardScore("sagittarius", 1_190L)
        }
        act("إرسال الثروة التجارية (#910)", "SUBMIT WEALTH (#910)") {
            engine.submitLeaderboardScore("trade", engine.player.credits.toLong())
        }
        act("عرض أفضل 5 — استكشاف (#910/#934)", "TOP 5 — EXPLORATION (#910/#934)") {
            engine.leaderboardReport("explore")
        }
        act("تسجيل أول مكتشف عالمي (#911)", "CLAIM FIRST DISCOVERY (#911)") {
            engine.claimFirstDiscovery("عالم المرجان", "Coral World")
        }

        section("الرسائل والفضاء المشترك", "BEACONS & OPEN PLAY")
        act("إسقاط رسالة شبح (#912)", "DROP GHOST BEACON (#912)") {
            engine.dropGhostBeacon("حظاً سعيداً أيها الطيار", "Godspeed, commander", "TIP")
        }
        act("مسح الشواحل (#912)", "SWEEP BEACONS (#912)") { engine.scanGhostBeacons() }
        act("قراءة رسالة شبح (#912)", "READ A BEACON (#912)") {
            engine.readGhostBeacon(engine.player.ghostBeacons.firstOrNull()?.id ?: "")
        }
        act("دردشة مترجمة فورية (#918)", "INSTANT-TRANSLATE CHAT (#918)") {
            engine.addChatLine("HALCYON-8", "هل تحتاج مساعدة يا صديقي؟", "Do you need help, friend?", "SYSTEM")
        }
        act("سجل الدردشة (#918)", "CHAT TRANSCRIPT (#918)") { engine.chatTranscript(6) }
        act("فتح الدردشة الصوتية القريبة (#919)", "OPEN PROXIMITY VOICE (#919)") {
            engine.toggleProximityVoice(true)
        }
        act("ضبط مدى الصوت (#919)", "TUNE VOICE RANGE (#919)") { engine.tuneVoiceChannel(3_500f, 60f) }

        section("التجارة والمكافآت والمبارزات", "TRADE, BOUNTIES & DUELS")
        act("عرض مقايضة بين اللاعبين (#913)", "PROPOSE PLAYER TRADE (#913)") {
            engine.proposeTrade("KESTREL-3", 25_000, 42_000)
        }
        act("قبول المقايضة (#913)", "ACCEPT TRADE (#913)") {
            engine.acceptTrade(engine.player.tradeOffers.lastOrNull()?.id ?: "")
        }
        act("نشر مكافأة على قرصان (#914)", "POST PLAYER BOUNTY (#914)") {
            engine.postPlayerBounty("OUTLAW-9", 60_000, "اعتداء على مدنيين", "Assault on civilians")
        }
        act("تحصيل المكافأة (#914)", "CLAIM BOUNTY (#914)") {
            engine.claimPlayerBounty(engine.player.playerBounties.lastOrNull()?.id ?: "")
        }
        act("طلب مبارزة سلمية (#920)", "REQUEST SAFE DUEL (#920)") { engine.requestDuel("NOVA-1", 3) }
        act("خوض جولة مبارزة (#920)", "PLAY DUEL ROUND (#920)") {
            engine.resolveDuelRound(engine.player.duelRequests.lastOrNull()?.id ?: "", true)
        }

        section("الإنقاذ المجتمعي", "COMMUNITY RESCUE")
        act("نداء استغاثة (Fuel Rats) (#915)", "SEND DISTRESS CALL (#915)") { engine.sendRescueCall() }
        act("استجابة منقذ حقيقي (#915)", "A RESCUER RESPONDS (#915)") {
            engine.respondToRescueCall(engine.player.rescueCalls.lastOrNull()?.id ?: "", "FUEL-RAT-7")
        }
        act("قفل الملاحة على منارة صديق (#943)", "WING BEACON NAV-LOCK (#943)") {
            engine.engageWingBeaconNavLock("KESTREL-3", true)
        }
        act("إكمال قفزة النجدة (#943)", "COMPLETE RESCUE DROP (#943)") { engine.completeBeaconDropIn() }
        act("إسقاط صندوق مؤونة (#942)", "DROP SUPPLY POD (#942)") { engine.dropSupplyPod(40_000) }
        act("استلام صندوق مؤونة (#942)", "CLAIM SUPPLY POD (#942)") {
            engine.claimSupplyPod(engine.player.supplyDrops.lastOrNull()?.id ?: "")
        }

        section("الأهداف المجتمعية", "COMMUNITY GOALS")
        act("المساهمة ببناء المحطة (#916)", "CONTRIBUTE TO STATION GOAL (#916)") {
            engine.contributeToCommunityGoal("cg_station", 4_000)
        }
        act("المساهمة بأدوية الوباء (#916)", "CONTRIBUTE TO PLAGUE GOAL (#916)") {
            engine.contributeToCommunityGoal("cg_plague", 2_500)
        }
        act("استطلاع رأي مجتمعي (#938)", "COMMUNITY POLL (#938)") { engine.createCommunityPoll() }
        act("التصويت على اسم المحطة (#938)", "VOTE ON STATION NAME (#938)") {
            val poll = engine.player.communityPolls.firstOrNull()
            engine.voteInCommunityPoll(poll?.id ?: "poll_1", 2)
        }

        section("السباقات والمشاهد", "RACES & SPECTATING")
        act("دخول سباق جماعي (#917)", "ENTER A LIVE RACE (#917)") { engine.enterRaceEvent() }
        act("تسجيل لفة + شبح (#917)", "RECORD LAP + GHOST (#917)") { engine.recordRaceLap(58.4f) }
        act("إعادة الشبح (#917)", "GHOST REPLAY (#917)") { engine.playbackGhostReplay() }
        act("طائرة المشاهد (#926)", "SPECTATOR DRONE (#926)") {
            engine.engageSpectatorDrone("NOVA-1", true)
        }
        act("تبديل كاميرا المشاهد (#926)", "CYCLE SPECTATOR CAM (#926)") { engine.cycleSpectatorMode() }

        section("محتوى المجتمع", "COMMUNITY CONTENT")
        act("إنشاء مشهد مخصص (#921)", "CREATE SCENARIO (#921)") {
            engine.createCustomScenario("كمين السديم", "Nebula Ambush", 3)
        }
        act("نشر المشهد (#921)", "PUBLISH SCENARIO (#921)") {
            engine.publishCustomScenario(engine.player.customScenarios.lastOrNull()?.id ?: "")
        }
        act("تشغيل المشهد (#921)", "PLAY SCENARIO (#921)") {
            engine.playCustomScenario(engine.player.customScenarios.lastOrNull()?.id ?: "")
        }
        act("نشر صورة في أخبار المحطة (#922)", "SUBMIT PHOTO TO NEWS (#922)") {
            engine.submitGalleryPhoto("شروق فوق المحطة", "Sunrise over the station")
        }
        act("الإعجاب بصورة (#922)", "LIKE A PHOTO (#922)") {
            engine.likeGalleryPhoto(engine.player.galleryPhotos.lastOrNull()?.id ?: "")
        }

        section("السياسة الحية", "POWERPLAY")
        act("منافسة على سيطرة النظام (#923)", "CONTEST SYSTEM CONTROL (#923)") {
            engine.contestSystemControl(9f)
        }
        act("تقرير المناوشات (#923)", "POWERPLAY REPORT (#923)") { engine.powerplayReport() }

        section("الأصدقاء والجلسات المحلية", "FRIENDS & LAN")
        act("إضافة صديق (#924)", "ADD FRIEND (#924)") { engine.addFriend("VEGA-5") }
        act("دعوة صديق للسرب (#924)", "INVITE FRIEND TO WING (#924)") {
            engine.inviteFriendToSquad(engine.player.friends.lastOrNull()?.callsign ?: "VEGA-5")
        }
        act("قائمة الأصدقاء (#924)", "FRIENDS REPORT (#924)") { engine.friendsReport() }
        act("استضافة جلسة محلية (#925)", "HOST LAN SESSION (#925)") { engine.hostLanSession() }
        act("الانضمام لجلسة محلية (#925)", "JOIN LAN SESSION (#925)") { engine.joinLanSession("LAN-441") }

        section("الخصوصية والإرشاد", "PRIVACY & MENTORSHIP")
        act("تفعيل اللعب الفردي (#929)", "ENABLE SOLO MODE (#929)") { engine.setSoloMode(true, true) }
        act("تفعيل الفضاء المشترك (#905)", "ENABLE OPEN PLAY (#905)") { engine.setSoloMode(false, false) }
        act("إرشاد طيار جديد (#928)", "MENTOR A NEW PILOT (#928)") { engine.mentorNewPilot("ROOKIE-1") }
        act("طريق تجارة آمن (#928)", "CREATE SAFE TRADE ROUTE (#928)") { engine.createSafeTradeRoute() }
        act("قفل فعالية برمز (#937)", "LOCK AN EVENT (#937)") {
            engine.lockEvent("سباق الكتيبة", "Squadron race", "4821")
        }
        act("فتح الفعالية بالرمز (#937)", "UNLOCK THE EVENT (#937)") {
            engine.unlockEvent(engine.player.privacyLocks.lastOrNull()?.id ?: "", "4821")
        }

        section("الرحلات والمساهمات", "EXPEDITIONS & CONTRIBUTIONS")
        act("إطلاق رحلة مجرية (#935)", "LAUNCH EXPEDITION (#935)") {
            engine.launchExpedition("رحلة الأذرع الأربعة", "Four Arms Expedition", 6)
        }
        act("الانضمام للرحلة (#935)", "JOIN EXPEDITION (#935)") {
            engine.joinExpedition(engine.player.expeditions.lastOrNull()?.id ?: "")
        }
        act("التقدم لنقطة تالية (#935)", "ADVANCE WAYPOINT (#935)") {
            engine.advanceExpedition(engine.player.expeditions.lastOrNull()?.id ?: "")
        }
        act("تسجيل مساهمة إمداد (#939)", "LOG SUPPLY CONTRIBUTION (#939)") {
            engine.recordCoopContribution("SUPPLY", 25)
        }
        act("غرفة تدريب مشتركة (#940)", "SHARED TRAINING ROOM (#940)") {
            engine.openTrainingRoom("COMBAT")
        }
        act("تسجيل نتيجة تدريب (#940)", "SCORE TRAINING (#940)") {
            engine.scoreTrainingSession("tr_combat", 2_450)
        }
        act("إنشاء علامة محلية (#936)", "CREATE LOCAL BOOKMARK (#936)") { engine.shareCoordinates("rare world") }
        act("معاينة علامة محلية (#936)", "PREVIEW LOCAL BOOKMARK (#936)") {
            engine.openCoordinateLink(engine.player.coordinateLinks.lastOrNull()?.code ?: "SO-1")
        }

        section("الخرائط والمسبارات", "HEATMAP & PROBES")
        act("تحديث خريطة الحركة (#941)", "REFRESH TRAFFIC HEATMAP (#941)") {
            engine.refreshTrafficHeatmap()
        }
        act("نشر مسبار استكشاف (#948)", "DEPLOY SCOUT PROBE (#948)") { engine.deployScoutProbe() }
        act("استقبال بيانات المسبار (#948)", "PING SCOUT PROBE (#948)") {
            engine.pingScoutProbe(engine.player.scoutProbes.lastOrNull()?.id ?: "")
        }
        act("رادار السرب الأزرق (#949)", "WING RADAR BLIPS (#949)") { engine.buildWingRadarBlips() }
        act("تزامن الساعة المركزية (#944)", "SYNC SERVER CLOCK (#944)") { engine.syncServerClock() }
        act("نافذة التقارب المداري (#944)", "ORBITAL CONVERGENCE (#944)") {
            engine.orbitalConvergenceReport()
        }
        act("تفعيل اللعب عبر المنصات (#947)", "ENABLE CROSS-PLAY (#947)") {
            engine.enableCrossPlatformPlay(true)
        }
        act("بوابة الويب العامة (#950)", "PUBLISH WEB PORTAL (#950)") { engine.publishWebPortal(true) }

        section("أحداث محلية والسلوك", "LOCAL EVENTS & CONDUCT")
        act("تفضيلات أحداث محلية — لا إشعارات Android", "LOCAL EVENT PREFERENCES — NO ANDROID NOTIFICATIONS") {
            engine.configureNotifications(true, false)
        }
        act("تنبيه هجوم على القاعدة (#933)", "BASE ATTACK ALERT (#933)") { engine.notifyEvent("BASE_ATTACK") }
        act("تنبيه وصول قافلة (#933)", "CONVOY ALERT (#933)") { engine.notifyEvent("CONVOY") }
        act("تقرير سلوك ضد مخرب (#946)", "FILE CONDUCT REPORT (#946)") {
            engine.fileBehaviourReport("TROLL-1", "GRIEFING", "تخريب عند بوابة الإرساء", "Griefing at the docking bay")
        }
        act("مراجعة التقرير (#946)", "REVIEW REPORT (#946)") {
            engine.reviewBehaviourReport(engine.player.behaviourReports.lastOrNull()?.id ?: "")
        }
        act("إثناء على طيار (#946)", "COMMEND A PILOT (#946)") { engine.commendPilot("KESTREL-3") }

        refreshInfo()
        statusTv.text = Localization.text(
            lang,
            "كل شيء هنا مرتبط بمحرك اللعبة ويُحفظ تلقائياً: السرب، الكتيبة، الحاملة، الحفظ السحابي، لوحات الصدارة، الدردشة والحماية.",
            "Everything here is wired to the live engine and saved automatically: wings, squadron, carrier, cloud saves, leaderboards, chat and conduct."
        )

        val dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }

    fun showPerformanceDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language
        val player = engine.player
        engine.ensureLodTiers()
        engine.ensureSaveSlots()
        engine.ensureAssetPacks()
        engine.ensureThumbnails()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF070912.toInt())
            setPadding(24, 18, 24, 14)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, Localization.btnPerfTitle(lang), 16f, 0xFF22D3EE.toInt(), true))
        val statusTv = makeText(ctx, "", 11.5f, 0xFF94A3B8.toInt())
        root.addView(statusTv)
        val infoTv = makeText(ctx, "", 11f, 0xFFFBBF24.toInt())
        root.addView(infoTv)

        val scrollH = (ctx.resources.displayMetrics.heightPixels * 0.52f).toInt().coerceAtLeast(240)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollH)
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll)

        fun refreshInfo() {
            val p = engine.createHudSnapshot().perfHud
            infoTv.text = Localization.text(
                lang,
                "${p.fps.toInt()} fps · ${String.format("%.1f", p.frameTimeMs)}ms · ${p.backend.nameEn} · جودة ${p.qualityLabel} · حرارة ${p.thermalLabel} · ${if (p.buildHealthy) "بناء سليم" else "تحت المراجعة"}",
                "${p.fps.toInt()} fps · ${String.format("%.1f", p.frameTimeMs)}ms · ${p.backend.nameEn} · ${p.qualityLabel} quality · thermal ${p.thermalLabel} · ${if (p.buildHealthy) "build healthy" else "needs review"}"
            )
        }

        fun section(ar: String, en: String) {
            box.addView(makeText(ctx, Localization.text(lang, ar, en), 13f, 0xFFE879F9.toInt(), true))
        }

        fun act(ar: String, en: String, run: () -> String) {
            box.addView(
                makeButton(ctx, Localization.text(lang, ar, en), 0xFF0E7490.toInt()) {
                    statusTv.text = run()
                    refreshInfo()
                    onSaved()
                }
            )
        }

        section("المحرك الرسومي", "GRAPHICS BACKEND")
        act("OpenGL ES 3.0 (#951)", "OPENGL ES 3.0 (#951)") { engine.setGraphicsBackend(GraphicsBackend.OPENGL_ES_3) }
        act("فولكان تجريبي (#951)", "VULKAN EXPERIMENTAL (#951)") { engine.setGraphicsBackend(GraphicsBackend.VULKAN) }

        section("مستويات التفاصيل والاقتطاع", "LOD & CULLING")
        act("تحديث LOD 0/1/2/3 (#952)", "REFRESH LOD TIERS (#952)") { engine.updateLodSelection() }
        act("تشغيل الاقتطاع الشامل (#953)", "RUN FRUSTUM CULLING (#953)") { engine.runCullingPass() }
        act("بناء دفعات الرسم المُجمّع (#954)", "BUILD INSTANCE BATCHES (#954)") { engine.buildInstanceBatches() }

        section("الذاكرة والنسيج", "VRAM & MEMORY")
        act("ضغط الأنسجة ASTC/ETC2 (#955)", "COMPRESS TEXTURES ASTC/ETC2 (#955)") { engine.compressTextures() }
        act("تجميع المخازن بلا GC (#956)", "VERTEX POOLING ZERO-GC (#956)") { engine.poolVertexBuffers() }
        act("ذاكرة أنسجة الكواكب (#959)", "PLANET TEXTURE CACHE (#959)") { engine.cachePlanetTexture("New Planet") }
        act("تدقيق تسرب الذاكرة (#987)", "LEAK AUDIT (#987)") { engine.runLeakAudit() }
        act("تدفق/تفريغ الأصول (#980)", "STREAM/UNLOAD ASSETS (#980)") { engine.streamAssets(12, 4) }

        section("التحميل والخيوط", "LOADING & THREADS")
        act("بدء تحميل غير متجمد (#957)", "START ASYNC PRELOAD (#957)") { engine.startAsyncPreload() }
        act("تقدّم مرحلة تحميل (#957)", "ADVANCE PRELOAD STAGE (#957)") { engine.advancePreload() }
        act("توليد المجرة على خيط خلفي (#958)", "OFFLOAD GENERATION (#958)") { engine.offloadGalaxyGeneration() }

        // (#23, #44, #45, #84, #99) Diagnostics that report measured values.
        section("تشخيصات حقيقية", "HONEST DIAGNOSTICS")
        act("مخزون التوثيق المُقاس (#44)", "MEASURED DOC INVENTORY (#44)") { engine.documentationInventoryReport() }
        act("تشخيص وقت التشغيل (#23)", "RUNTIME DIAGNOSTICS (#23)") { engine.runtimeDiagnosticsReport() }
        act("إرسال الخيوط الحقيقي (#49)", "REAL THREAD DISPATCH (#49)") { engine.backgroundDispatchReport() }
        act("سجل الأحداث الأخير (#84)", "RECENT ENGINE LOG (#84)") {
            val lines = EngineLog.recent()
            if (lines.isEmpty()) {
                Localization.text(lang, "السجل فارغ", "Log is empty")
            } else {
                lines.takeLast(6).joinToString(" · ")
            }
        }

        section("إعدادات الرسوميات", "GRAPHICS SETTINGS")
        for (tier in RenderQualityTier.entries) {
            box.addView(
                makeButton(
                    ctx,
                    (if (player.graphicsSettings.quality == tier) "✔ " else "") + Localization.text(lang, tier.nameAr, tier.nameEn),
                    if (player.graphicsSettings.quality == tier) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.applyGraphicsPreset(tier)
                    refreshInfo(); onSaved()
                }
            )
        }
        for (fps in listOf(30, 60, 90, 120)) {
            box.addView(
                makeButton(
                    ctx,
                    "$fps FPS",
                    if (player.frameRate.selectedFps == fps) 0xFF166534.toInt() else 0xFF1E293B.toInt()
                ) {
                    statusTv.text = engine.setTargetFrameRate(fps)
                    refreshInfo(); onSaved()
                }
            )
        }
        act("وضع توفير البطارية (#961)", "BATTERY SAVER MODE (#961)") { engine.setTargetFrameRate(60, true) }
        act("قياس الأداء الحي (#962)", "SAMPLE LIVE PERF (#962)") { engine.samplePerformance(0.0166f) }
        act("طبقة التشخيص (#962)", "TOGGLE TELEMETRY OVERLAY (#962)") { engine.toggleTelemetryOverlay() }

        section("الاهتزاز الحسي", "HAPTICS")
        for (pattern in HapticPattern.entries) {
            box.addView(
                makeButton(ctx, Localization.text(lang, pattern.nameAr, pattern.nameEn), 0xFF0E7490.toInt()) {
                    statusTv.text = engine.fireHaptic(pattern)
                    refreshInfo(); onSaved()
                }
            )
        }
        act("شدة 100% (#963)", "INTENSITY 100% (#963)") { engine.configureHaptics(true, 100f) }

        section("الحفظ والنسخ الاحتياطي", "SAVES & BACKUP")
        for (slot in player.saveSlots) {
            box.addView(
                makeButton(
                    ctx,
                    "${slot.labelAr} — ${if (slot.used) "يوم ${slot.day} · ${slot.credits} CR" else "فارغة"}",
                    0xFF0E7490.toInt()
                ) {
                    statusTv.text = engine.saveToSlot(slot.index)
                    refreshInfo(); onSaved()
                }
            )
        }
        act("حفظ تلقائي في السجل (#964)", "PUSH AUTO-SAVE (#964)") { engine.pushAutoSaveHistory("قبل القفز", "Before jump") }
        act("تراجع عن الخسارة (#964)", "ROLL BACK AUTO-SAVE (#964)") { engine.rollbackToAutoSave() }
        act("تصدير نسخة JSON (#965)", "EXPORT JSON BACKUP (#965)") { engine.exportJsonBackup() }
        act("استيراد نسخة JSON (#965)", "IMPORT JSON BACKUP (#965)") {
            engine.importJsonBackup("{\"schema\":20,\"day\":3}")
        }
        act("نقطة استعادة طارئة (#991)", "CREATE RESTORE POINT (#991)") {
            engine.createRestorePoint("قفزة فائقة", "Supercruise jump")
        }
        act("العودة لنقطة الاستعادة (#991)", "RESTORE FROM POINT (#991)") { engine.restoreFromPoint() }
        act("ترحيل مخطط الحفظ (#973)", "MIGRATE SAVE SCHEMA (#973)") { engine.migrateSaveSchema(14, 3) }

        section("الاستقرار والحياة", "STABILITY & LIFECYCLE")
        act("فقدان سياق EGL (#966)", "HANDLE EGL CONTEXT LOSS (#966)") { engine.handleContextLoss() }
        act("مكالمة واردة (#967)", "INCOMING CALL AUTOPAUSE (#967)") { engine.evaluateAutoPause("CALL") }
        act("بطارية 3% (#967)", "BATTERY 3% AUTOPAUSE (#967)") { engine.evaluateAutoPause("BATTERY", 3) }
        act("استئناف اللعب (#967)", "RESUME PLAY (#967)") { engine.resumeFromAutoPause() }
        act("خفض الإطارات في المحطة (#968)", "THROTTLE IN STATION (#968)") { engine.applyThrottleProfile("STATION") }
        act("خفض الإطارات في القوائم (#968)", "THROTTLE IN MENUS (#968)") { engine.applyThrottleProfile("MENU") }
        act("حماية القرص على الخيط الرئيسي (#985)", "MAIN-THREAD I/O GUARD (#985)") { engine.auditMainThreadIo(2) }
        act("فحص حرارة الجهاز (#998)", "THERMAL SAMPLE (#998)") { engine.sampleThermalStatus(52f) }
        act("حاجز الرام المنخفضة (#992)", "LOW-RAM GUARD (#992)") { engine.checkLowMemoryGuard(2.5f) }

        section("الشاشة والتخطيط", "DISPLAY & LAYOUT")
        act("هوامش ثقب الكاميرا (#969)", "APPLY SAFE INSETS (#969)") { engine.applySafeInsets(0, 96, 0, 48, true) }
        act("اختبار نسب الأبعاد (#970)", "VALIDATE ASPECT RATIOS (#970)") { engine.validateAspectLayouts() }
        act("تدقيق RTL أفقي (#997)", "RTL LANDSCAPE AUDIT (#997)") { engine.auditRtlLayout() }
        act("تدقيق الترجمة (#971)", "LOCALISATION AUDIT (#971)") { engine.runLocalisationAudit() }
        act("تدقيق الوصولية (#972)", "ACCESSIBILITY AUDIT (#972)") { engine.runAccessibilityAudit() }
        act("وضع التباين العالي (#972)", "HIGH-CONTRAST MODE (#972)") { engine.setContrastMode(true) }

        section("المحرك الفيزيائي والدقة", "PHYSICS & PRECISION")
        act("خطوة فيزياء ثابتة (#983)", "FIXED TIMESTEP STEP (#983)") { engine.stepFixedPhysics(0.032f) }
        act("تطبيع الدوران (#984)", "RENORMALISE ORIENTATION (#984)") { engine.renormaliseOrientation() }
        act("فهرس مكاني (#982)", "REBUILD SPATIAL INDEX (#982)") { engine.rebuildSpatialIndex() }
        act("استعلام مكاني (#982)", "SPATIAL QUERY (#982)") { engine.spatialQueryNearby() }
        act("إزاحة نقطة الأصل (#996)", "FLOATING ORIGIN SHIFT (#996)") { engine.performFloatingOriginShift() }
        act("معايرة الجيروسكوب (#988)", "CALIBRATE GYRO (#988)") { engine.calibrateGyro() }
        act("أربعة أصابع (#989)", "FOUR-FINGER TOUCH (#989)") { engine.configureMultiTouch(0, 1, 2, 3) }

        section("التوافق والأصول", "COMPATIBILITY & ASSETS")
        act("بديل دقة Mali/PowerVR (#981)", "SHADER PRECISION FALLBACK (#981)") { engine.applyShaderPrecisionFallback("Mali") }
        act("فحص ملفات GLB (#978)", "VALIDATE GLB ASSETS (#978)") { engine.validateAssets() }
        act("تنزيل حزمة أصول (#986)", "DOWNLOAD ASSET PACK (#986)") { engine.downloadAssetPack("pack_galaxy") }
        act("أيقونات جاهزة (#993)", "PRE-BAKED THUMBNAILS (#993)") { engine.ensureThumbnails() }
        act("طلب صورة سفينة (#993)", "REQUEST SHIP THUMBNAIL (#993)") { engine.requestThumbnail("SHIPS") }

        section("الاختبارات والتشخيص", "TESTS & DIAGNOSTICS")
        act("تشغيل اختبارات آلية (#976/#977)", "RUN AUTOMATED TESTS (#976/#977)") { engine.runAutomatedTests() }
        act("اختبار إجهاد 10 ساعات (#999)", "10-HOUR STRESS TEST (#999)") { engine.runStressTest(10f) }
        act("تسجيل عطل محلي (#979)", "LOG LOCAL CRASH (#979)") { engine.logCrash("انقطاع القيمة", "Null interruption") }
        act("تصدير سجلات الأعطال (#979)", "EXPORT CRASH LOGS (#979)") { engine.exportCrashLogs() }
        act("تشخيص شامل (#1000)", "ALL-IN-ONE DIAGNOSTICS (#1000)") { engine.runSettingsHubDiagnostics() }
        act("التحقق من تحديث APK (#1000)", "CHECK APK UPDATE (#1000)") { engine.checkForUpdates("1.1.0") }

        section("التغليف والتوثيق", "PACKAGING & DOCS")
        act("تقرير حزمة المتجر (#974)", "STORE PACKAGING REPORT (#974)") { engine.packagingReport() }
        act("توقيع الإصدار (#975)", "SIGN RELEASE BUILD (#975)") { engine.signRelease("space-odyssey-release") }
        act("تغطية KDoc (#990)", "KDOC COVERAGE (#990)") { engine.kdocReport() }
        act("خريطة الطريق (#1000)", "ROADMAP (#1000)") { engine.roadmapReport() }
        act("وحدة تحكم المطور (#994)", "DEBUG CONSOLE (#994)") { engine.toggleDebugConsole(true) }
        act("توليد كويكب تجريبي (#994)", "SANDBOX SPAWN (#994)") { engine.debugSpawn("spawn asteroid") }

        refreshInfo()
        statusTv.text = Localization.text(
            lang,
            "تضم هذه اللوحة إعدادات وتقارير وتجارب محلية. بعض الأفعال غير متاحة أو تستخدم عينات ثابتة؛ رسالة الزر ليست إثبات قياس أو توقيع أو تحديث أو تنفيذ اختبار.",
            "This panel mixes settings, reports and local experiments. Some actions are unavailable or use fixed samples; a button message is not proof of measurement, signing, updates or test execution."
        )

        val dialog = AlertDialog.Builder(ctx)
            .setView(withDialogText(root, engine))
            .setPositiveButton(Localization.text(lang, "إغلاق", "CLOSE"), null)
            .create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
    }

}
