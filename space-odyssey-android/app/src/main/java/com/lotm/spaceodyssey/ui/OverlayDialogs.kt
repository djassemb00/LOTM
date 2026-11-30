package com.lotm.spaceodyssey.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.lotm.spaceodyssey.engine.AstronomicalUnits
import com.lotm.spaceodyssey.engine.OrbitalMechanics
import com.lotm.spaceodyssey.engine.Vec3d
import com.lotm.spaceodyssey.game.AlienHybridModule
import com.lotm.spaceodyssey.game.ArmorComposite
import com.lotm.spaceodyssey.game.EngineerSpecialist
import com.lotm.spaceodyssey.game.FactionStandingTier
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.GovernmentType
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.Localization
import com.lotm.spaceodyssey.game.MajorFaction
import com.lotm.spaceodyssey.game.NpcRole
import com.lotm.spaceodyssey.game.ProceduralGalaxy
import com.lotm.spaceodyssey.game.ResourceType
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

    private fun makeButton(
        ctx: Context,
        text: String,
        bgColor: Int = 0xFF0E7490.toInt(),
        textColor: Int = Color.WHITE,
        enabled: Boolean = true,
        onClick: () -> Unit
    ): Button {
        return Button(ctx).apply {
            this.text = text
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
            if (sys.companionStar != null) {
                append(if (sys.companionStar!!.isContactBinary) " | ⇄ Contact Binary" else " | ★ Binary")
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

        dialog = AlertDialog.Builder(ctx).setView(root).create()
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
                Localization.tabGalNetDiplomacy(lang)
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
            .setView(root)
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
            val b = makeButton(ctx, Localization.text(lang, paint.nameAr.split(" ").first(), paint.nameEn.split(" ").first()), if (eq) 0xFF15803D.toInt() else 0xFF1E293B.toInt()) {
                if (engine.equipPaintJob(paint)) onChanged()
            }
            paintRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(paintRow)

        val thrRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 2, 0, 10) }
        for (tc in ThrusterColor.entries) {
            val eq = p.thrusterColor == tc
            val b = makeButton(ctx, Localization.text(lang, tc.nameAr.split(" ").first(), tc.nameEn.split(" ").first()), if (eq) 0xFF0E7490.toInt() else 0xFF1E293B.toInt()) {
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
            val b = makeButton(ctx, Localization.text(lang, sc.nameAr.split(" ").take(2).joinToString(" "), sc.nameEn.split(" ").first()), if (eq) 0xFF15803D.toInt() else 0xFF1E293B.toInt()) {
                if (engine.buyOrEquipShieldClass(sc)) onChanged()
            }
            shRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(shRow)

        val armRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 2, 0, 6) }
        for (arm in ArmorComposite.entries) {
            val eq = p.armorComposite == arm
            val b = makeButton(ctx, Localization.text(lang, arm.nameAr.split(" ").first(), arm.nameEn.split(" ").first()), if (eq) 0xFF15803D.toInt() else 0xFF1E293B.toInt()) {
                if (engine.buyOrEquipArmorComposite(arm)) onChanged()
            }
            armRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(3, 0, 3, 0) })
        }
        box.addView(armRow)

        val wepRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 2, 0, 10) }
        for (wm in WeaponMountMode.entries) {
            val eq = p.weaponMountMode == wm
            val b = makeButton(ctx, Localization.text(lang, wm.nameAr.split(" ").first(), wm.nameEn.split(" ").first()), if (eq) 0xFF0284C7.toInt() else 0xFF1E293B.toInt()) {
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
        dlg = AlertDialog.Builder(ctx).setView(root).create()
        dlg.setOnDismissListener { engine.paused = false; onSaved() }
        refresh()
        dlg.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.86f).toInt()
        dlg.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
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
            val btn = makeButton(ctx, "${role.portraitEmoji} ${Localization.text(lang, role.titleAr.split(" ").first(), role.titleEn.split(" ").first())}", 0xFF1E293B.toInt()) {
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

        npcDlg = AlertDialog.Builder(ctx).setView(root).create()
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
        dlg = AlertDialog.Builder(ctx).setView(root).create()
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

        dialog = AlertDialog.Builder(ctx).setView(root).create()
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

        dialog = AlertDialog.Builder(ctx).setView(root).create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        refresh()
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.86f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun showPauseMenu(
        ctx: Context,
        engine: GameEngine,
        onToggleGyro: (Boolean) -> Unit,
        onReset: () -> Unit,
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
            val lyStr = String.format("%,.1f ly", p.totalLyTraveled)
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
            addMenuBtn(Localization.toggleLang(lang), 0xFF4F46E5.toInt()) {
                engine.language = if (engine.language == Language.AR) Language.EN else Language.AR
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
                onReset()
                dialog.dismiss()
            }
        }

        dialog = AlertDialog.Builder(ctx).setView(root).create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        rebuild()
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.78f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}
