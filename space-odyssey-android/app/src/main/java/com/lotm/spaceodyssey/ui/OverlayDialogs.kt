package com.lotm.spaceodyssey.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.lotm.spaceodyssey.game.GameEngine
import com.lotm.spaceodyssey.game.Language
import com.lotm.spaceodyssey.game.Localization
import com.lotm.spaceodyssey.game.ResourceType
import com.lotm.spaceodyssey.game.ShipHullType
import com.lotm.spaceodyssey.game.UpgradeType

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
            textSize = 12f
            isAllCaps = false
            isEnabled = enabled
            background = sciFiCardBg(
                fill = if (enabled) bgColor else 0xFF1E293B.toInt(),
                stroke = if (enabled) 0xFF38BDF8.toInt() else 0xFF334155.toInt()
            )
            setPadding(22, 10, 22, 10)
            setOnClickListener { onClick() }
        }
    }

    private fun makeText(
        ctx: Context,
        str: String,
        sizeSp: Float = 14f,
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

    fun showStationDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        var activeTab = 0

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(28, 22, 28, 22)
        }

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = makeText(ctx, Localization.stationTitle(engine.language), 17f, 0xFF38BDF8.toInt(), true)
        val creditsTv = makeText(ctx, "", 14f, 0xFFFACC15.toInt(), true)
        headerRow.addView(titleTv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(creditsTv)
        root.addView(headerRow)

        val tabRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 14, 0, 14)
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
                Localization.tabService(lang)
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
                    setMargins(6, 0, 6, 0)
                }
                tabRow.addView(b, lp)
            }

            contentBox.removeAllViews()
            when (activeTab) {
                0 -> buildMarketTab(ctx, engine, contentBox) { refresh(); onSaved() }
                1 -> buildUpgradesTab(ctx, engine, contentBox) { refresh(); onSaved() }
                2 -> buildShipyardTab(ctx, engine, contentBox) { refresh(); onSaved() }
                3 -> buildServiceTab(ctx, engine, contentBox) { refresh(); onSaved() }
            }
        }

        val closeBtn = makeButton(ctx, Localization.close(engine.language), 0xFF334155.toInt()) {
            dialog.dismiss()
        }
        val closeLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = 14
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
        if (engine.player.usedCargo() > 0) {
            val sellAllBtn = makeButton(ctx, Localization.sellAll(lang), 0xFF15803D.toInt()) {
                val earned = engine.sellAllCargo()
                if (earned > 0) {
                    engine.showBanner("+$earned CR")
                    onChanged()
                }
            }
            box.addView(sellAllBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 12
            })
        }

        for (res in ResourceType.entries) {
            val price = engine.priceAtCurrentStation(res)
            val owned = engine.player.cargo[res] ?: 0
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(0xFF0F172A.toInt(), 0xFF1E293B.toInt())
                setPadding(16, 12, 16, 12)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, Localization.text(lang, res.nameAr, res.nameEn), 13.5f, Color.WHITE, true))
            info.addView(makeText(ctx, "${price} CR  |  ${Localization.text(lang, "لديك", "Owned")}: $owned", 11.5f, 0xFF94A3B8.toInt()))
            row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val buyBtn = makeButton(ctx, "${Localization.buy(lang)} +1", 0xFF0369A1.toInt(), enabled = engine.player.credits >= price && engine.player.freeCargo() >= 1) {
                if (engine.buyResource(res, 1)) onChanged()
            }
            val sellBtn = makeButton(ctx, "${Localization.sell(lang)} -1", 0xFFB45309.toInt(), enabled = owned > 0) {
                if (engine.sellResource(res, 1)) onChanged()
            }
            row.addView(buyBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = 8
            })
            row.addView(sellBtn)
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
                setPadding(16, 12, 16, 12)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, "${Localization.text(lang, upg.nameAr, upg.nameEn)}  [Lv $lvl/5]", 13.5f, Color.WHITE, true))
            val bars = "■".repeat(lvl) + "□".repeat(5 - lvl)
            info.addView(makeText(ctx, bars, 13f, 0xFF22D3EE.toInt()))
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
                setPadding(16, 14, 16, 14)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            info.addView(makeText(ctx, Localization.text(lang, ship.nameAr, ship.nameEn), 14f, 0xFF38BDF8.toInt(), true))
            info.addView(makeText(ctx, Localization.text(lang, ship.descAr, ship.descEn), 11.5f, 0xFFCBD5E1.toInt()))
            info.addView(
                makeText(
                    ctx,
                    "SPD:${ship.baseMaxSpeed.toInt()} | HULL:${ship.baseHull.toInt()} | SHD:${ship.baseShield.toInt()} | CARGO:${ship.baseCargo}",
                    11f,
                    0xFFFACC15.toInt()
                )
            )
            card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val btnText = when {
                equipped -> Localization.equipped(lang)
                unlocked -> Localization.equip(lang)
                else -> "${Localization.buy(lang)} (${ship.price} CR)"
            }
            val canAct = !equipped && (unlocked || engine.player.credits >= ship.price)
            val btn = makeButton(ctx, btnText, if (equipped) 0xFF15803D.toInt() else 0xFF0284C7.toInt(), enabled = canAct) {
                if (engine.buyOrEquipShip(ship)) onChanged()
            }
            card.addView(btn)
            box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 10
            })
        }
    }

    private fun buildServiceTab(ctx: Context, engine: GameEngine, box: LinearLayout, onChanged: () -> Unit) {
        val lang = engine.language
        val cost = engine.serviceCost()
        val statusText = "${Localization.hullLabel(lang)}: ${engine.player.hull.toInt()}/${engine.player.maxHull().toInt()}  |  " +
            "${Localization.fuelLabel(lang)}: ${engine.player.fuel.toInt()}/${engine.player.maxFuel.toInt()}  |  " +
            "${Localization.btnMissile(lang)}: ${engine.player.missiles}/${engine.player.maxMissiles()}"
        box.addView(makeText(ctx, statusText, 13f, Color.WHITE).apply { setPadding(0, 12, 0, 18) })

        val label = "${Localization.repairHull(lang)} + ${Localization.refuelShip(lang)} ($cost CR)"
        val btn = makeButton(ctx, label, 0xFF15803D.toInt(), enabled = engine.player.credits >= cost) {
            if (engine.repairAndRefuel()) onChanged()
        }
        box.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun showGalaxyMapDialog(ctx: Context, engine: GameEngine, onSaved: () -> Unit) {
        engine.clearHeldInputs()
        engine.paused = true
        val lang = engine.language

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF050B18.toInt())
            setPadding(28, 22, 28, 22)
            layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        root.addView(makeText(ctx, Localization.galaxyMapTitle(lang), 17f, 0xFFC084FC.toInt(), true))
        root.addView(makeText(ctx, "${Localization.fuelLabel(lang)}: ${engine.player.fuel.toInt()}%  (Hyperjump cost: 18%)", 12f, 0xFFFACC15.toInt()).apply {
            setPadding(0, 6, 0, 12)
        })

        val scrollHeight = (ctx.resources.displayMetrics.heightPixels * 0.48f).toInt().coerceAtLeast(220)
        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, scrollHeight)
        }
        val listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listBox)
        root.addView(scroll)

        lateinit var dialog: AlertDialog

        for (sys in engine.systems) {
            val isCurrent = sys.index == engine.player.currentSystemIndex
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = sciFiCardBg(
                    fill = if (isCurrent) 0xFF1E1B4B.toInt() else 0xFF0F172A.toInt(),
                    stroke = if (isCurrent) 0xFFC084FC.toInt() else 0xFF1E293B.toInt()
                )
                setPadding(16, 14, 16, 14)
            }
            val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            val stars = "★".repeat(sys.dangerLevel)
            info.addView(makeText(ctx, "${Localization.text(lang, sys.nameAr, sys.nameEn)}  $stars", 14.5f, Color.WHITE, true))
            info.addView(makeText(ctx, Localization.text(lang, sys.descAr, sys.descEn), 11.5f, 0xFFCBD5E1.toInt()))
            val scanned = sys.planets.count { it.scanned }
            info.addView(makeText(ctx, "${Localization.text(lang, "كواكب ممسوحة", "Planets Scanned")}: $scanned/${sys.planets.size}", 11f, 0xFF38BDF8.toInt()))
            card.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

            val btn = makeButton(
                ctx,
                if (isCurrent) Localization.currentHere(lang) else Localization.jumpToSystem(lang),
                bgColor = if (isCurrent) 0xFF334155.toInt() else 0xFF7E22CE.toInt(),
                enabled = !isCurrent && engine.player.fuel >= 18f
            ) {
                if (engine.triggerWarpToSystem(sys.index)) {
                    dialog.dismiss()
                }
            }
            card.addView(btn)
            listBox.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 10
            })
        }

        val closeBtn = makeButton(ctx, Localization.close(lang), 0xFF334155.toInt()) { dialog.dismiss() }
        root.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 })

        dialog = AlertDialog.Builder(ctx).setView(root).create()
        dialog.setOnDismissListener {
            engine.paused = false
            onSaved()
        }
        dialog.show()
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.86f).toInt()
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
                    setPadding(16, 14, 16, 14)
                }
                val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                info.addView(makeText(ctx, Localization.text(lang, m.titleAr, m.titleEn), 14f, Color.WHITE, true))
                info.addView(makeText(ctx, Localization.text(lang, m.descAr, m.descEn), 11.5f, 0xFFCBD5E1.toInt()))
                info.addView(makeText(ctx, "${m.progress}/${m.targetCount}  |  +${m.rewardCredits} CR  +${m.rewardXp} XP", 11.5f, 0xFFFACC15.toInt()))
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
                    bottomMargin = 10
                })
            }
        }

        val closeBtn = makeButton(ctx, Localization.close(engine.language), 0xFF334155.toInt()) { dialog.dismiss() }
        root.addView(closeBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 })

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
            setPadding(32, 26, 32, 26)
        }
        lateinit var dialog: AlertDialog

        fun rebuild() {
            val lang = engine.language
            root.layoutDirection = if (lang == Language.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            root.removeAllViews()
            root.addView(makeText(ctx, Localization.title(lang), 18f, 0xFF38BDF8.toInt(), true))
            root.addView(makeText(ctx, Localization.pauseTitle(lang), 13f, 0xFF94A3B8.toInt()).apply { setPadding(0, 4, 0, 16) })

            fun addMenuBtn(text: String, color: Int, onClick: () -> Unit) {
                val b = makeButton(ctx, text, color, onClick = onClick)
                root.addView(b, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 10
                })
            }

            addMenuBtn(Localization.resume(lang), 0xFF0284C7.toInt()) { dialog.dismiss() }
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
        val dlgW = (ctx.resources.displayMetrics.widthPixels * 0.72f).toInt()
        dialog.window?.setLayout(dlgW, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}
