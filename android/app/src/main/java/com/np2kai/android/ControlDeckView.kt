// Copyright (c) 2026 Retro-reing <retro@nextwired.com>
package com.np2kai.android

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class ControlDeckView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ScrollView(context, attrs) {

    interface HostCallbacks {
        fun onPickRomFolder()
        fun onPickFddFile(drive: Int)
        fun onPickHddFile(slot: Int)
        fun onPickCdFile()
        fun onCreateUserDisk()
        fun onPickStateSaveFolder()
        fun onSwapDisplays()
    }

    var callbacks: HostCallbacks? = null

    private val prefs = EmulatorController.getPrefs(context)
    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(16))
    }

    private val filterButtons = ArrayList<Button>()
    private val aspectButtons = ArrayList<Button>()
    private val modelButtons = ArrayList<Button>()
    private val soundButtons = ArrayList<Button>()
    private val clockButtons = ArrayList<Button>()
    private val gamepadButtons = ArrayList<Button>()
    private val fontButtons = ArrayList<Button>()
    private val languageButtons = ArrayList<Button>()
    private val saveButtons = ArrayList<Button>()
    private val loadButtons = ArrayList<Button>()
    private val slotLampViews = HashMap<Int, View>()

    private lateinit var stateSaveInfoText: TextView
    private lateinit var stateFolderResetBtn: Button
    private lateinit var biosLoadedBadgeText: TextView
    private lateinit var romStatusText: TextView
    private lateinit var fdd1StatusText: TextView
    private lateinit var fdd2StatusText: TextView
    private lateinit var hdd1StatusText: TextView
    private lateinit var hdd2StatusText: TextView
    private lateinit var cdStatusText: TextView
    private lateinit var pauseBtn: Button
    private lateinit var ffBtn: Button
    private lateinit var skipBtn: Button
    private lateinit var monoBtn: Button
    private lateinit var warmLpfBtn: Button

    // Collapsible filter detail controls
    private lateinit var detailToggleBtn: Button
    private lateinit var detailPanel: LinearLayout
    private var detailExpanded = false
    private var builtLang = -1

    private lateinit var seekScanline: SeekBar
    private lateinit var seekMask: SeekBar
    private lateinit var seekSharpness: SeekBar
    private lateinit var seekCurvature: SeekBar
    private lateinit var seekVignette: SeekBar
    private lateinit var seekAberration: SeekBar
    private lateinit var smoothCb: CheckBox
    private lateinit var scan400Cb: CheckBox
    private lateinit var pegcCb: CheckBox
    private lateinit var gdcCb: CheckBox
    private var isSyncingUi = false

    init {
        setBackgroundColor(Color.parseColor("#11141B"))
        addView(container, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        buildUi()
        refreshState()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun t(ja: String, enText: String, zhText: String): String =
        UiStrings.t(prefs.uiLanguage, ja, enText, zhText)

    private fun makeCard(title: String): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A1F29"))
                cornerRadius = dp(8).toFloat()
                setStroke(1, Color.parseColor("#2E3748"))
            }
        }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        container.addView(card, lp)

        val hdr = TextView(context).apply {
            text = title
            textSize = 13f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(Color.parseColor("#93C5FD"))
            setPadding(0, 0, 0, dp(6))
        }
        card.addView(hdr)
        return card
    }

    private fun makeCardWithWarning(title: String, warning: String): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A1F29"))
                cornerRadius = dp(8).toFloat()
                setStroke(1, Color.parseColor("#2E3748"))
            }
        }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        container.addView(card, lp)

        val hdrRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        val hdr = TextView(context).apply {
            text = title
            textSize = 13f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(Color.parseColor("#93C5FD"))
        }
        val warn = TextView(context).apply {
            text = warning
            textSize = 11f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(Color.parseColor("#F87171"))
            setPadding(dp(8), 0, 0, 0)
        }
        hdrRow.addView(hdr)
        hdrRow.addView(warn)
        card.addView(hdrRow)
        return card
    }

    private fun makeRow(parent: LinearLayout): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }
        parent.addView(row, lp)
        return row
    }

    private fun makeChipButton(label: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            textSize = 11f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            minHeight = dp(34)
            minimumHeight = dp(34)
            setOnClickListener { onClick() }
        }
    }

    private fun styleRole(
        btn: Button,
        role: ButtonTheme.Role,
        active: Boolean,
        customBg: String? = null,
        customStroke: String? = null
    ) {
        ButtonTheme.apply(btn, role, active, resources.displayMetrics.density, customBg, customStroke)
    }

    private fun styleSlotLamp(lamp: View, hasData: Boolean) {
        lamp.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(if (hasData) "#22C55E" else "#334155"))
            setStroke(dp(1), Color.parseColor(if (hasData) "#BBF7D0" else "#1E293B"))
        }
    }

    private fun addSlider(
        parent: LinearLayout,
        label: String,
        maxSteps: Int,
        initialStep: Int,
        formatValue: (Int) -> String,
        onChanged: (Int) -> Unit
    ): SeekBar {
        val row = makeRow(parent)
        val lbl = TextView(context).apply {
            text = "$label: ${formatValue(initialStep)}"
            textSize = 11f
            setTextColor(Color.parseColor("#E2E8F0"))
            width = dp(165)
        }
        val seek = SeekBar(context).apply {
            max = maxSteps
            progress = initialStep.coerceIn(0, maxSteps)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    lbl.text = "$label: ${formatValue(p)}"
                    if (fromUser) onChanged(p)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        row.addView(lbl)
        row.addView(seek, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        return seek
    }

    private fun confirmSave(slot: Int) {
        AlertDialog.Builder(context)
            .setMessage(t("Save${slot}にセーブしますか？", "Save state to Save${slot}?", "确定要保存到 Save${slot} 吗？"))
            .setPositiveButton("Yes") { _, _ ->
                val ok = EmulatorController.saveSnapshotSlot(context, slot)
                Toast.makeText(
                    context,
                    if (ok) t("Save${slot}にステート保存しました", "Saved state to Save${slot}", "已保存到 Save${slot}")
                    else t("Save${slot}の保存に失敗しました", "Failed to save state to Save${slot}", "保存 Save${slot} 失败"),
                    Toast.LENGTH_SHORT
                ).show()
                refreshState()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun confirmLoad(slot: Int) {
        AlertDialog.Builder(context)
            .setMessage(t("Save${slot}をロードしますか？", "Load state from Save${slot}?", "确定要读取 Save${slot} 吗？"))
            .setPositiveButton("Yes") { _, _ ->
                val msg = if (!EmulatorController.hasSnapshotSlot(context, slot)) {
                    t("Save${slot}にセーブデータがありません", "No saved data in Save${slot}", "Save${slot} 没有存档数据")
                } else if (EmulatorController.loadSnapshotSlot(context, slot)) {
                    t("Save${slot}をロードしました", "Loaded state from Save${slot}", "已读取 Save${slot}")
                } else {
                    t("Save${slot}のロードに失敗しました", "Failed to load state from Save${slot}", "读取 Save${slot} 失败")
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                refreshState()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun confirmHardwareReboot(onConfirm: () -> Unit, onCancel: () -> Unit = {}) {
        AlertDialog.Builder(context)
            .setTitle(t("再起動の確認", "Reboot Confirmation", "重启确认"))
            .setMessage(
                t(
                    "本体設定を変更すると強制的に再起動します。よろしいですか？",
                    "Changing hardware settings will force a reboot. Continue?",
                    "更改主机设置将强制重启，是否继续？"
                )
            )
            .setPositiveButton("Yes") { _, _ ->
                onConfirm()
                EmulatorController.applyMachineConfig()
                refreshState()
            }
            .setNegativeButton("No") { _, _ ->
                onCancel()
            }
            .setOnCancelListener {
                onCancel()
            }
            .show()
    }

    private fun showLicensesDialog() {
        val text = try {
            val base = context.assets.open("licenses/THIRD_PARTY_LICENSES.txt").bufferedReader().use { it.readText() }
            val ofl = context.assets.open("fonts/BIZUDGothic_OFL.txt").bufferedReader().use { it.readText() }
            "$base\n$ofl"
        } catch (e: Exception) {
            t(
                "ライセンス文書の読み込みに失敗しました: ${e.message}",
                "Failed to load license notices: ${e.message}",
                "读取许可证文件失败: ${e.message}"
            )
        }

        val scroll = ScrollView(context)
        val tv = TextView(context).apply {
            this.text = text
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#E2E8F0"))
            setBackgroundColor(Color.parseColor("#0F1218"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setTextIsSelectable(true)
        }
        scroll.addView(tv)

        AlertDialog.Builder(context)
            .setTitle(t("ライセンス（LICENSE）/クレジット（CREDIT）", "Licenses / Credits", "许可证 (LICENSE) / 致谢 (CREDIT)"))
            .setView(scroll)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun syncSlidersFromPrefs() {
        isSyncingUi = true
        seekScanline.progress = if (prefs.scanlineEnabled) {
            (prefs.scanlineStrength * 100f).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
        seekMask.progress = (prefs.maskStrength * 100f).roundToInt().coerceIn(0, 100)
        seekSharpness.progress = (prefs.sharpness * 100f).roundToInt().coerceIn(0, 100)
        seekCurvature.progress = (prefs.curvatureAmount * 100f).roundToInt().coerceIn(0, 30)
        seekVignette.progress = (prefs.vignetteStrength * 100f).roundToInt().coerceIn(0, 100)
        seekAberration.progress = (prefs.aberrationPx * 10f).roundToInt().coerceIn(0, 40)
        smoothCb.isChecked = prefs.smoothstepEnabled
        scan400Cb.isChecked = prefs.scanlineEnabled
        isSyncingUi = false
    }

    private fun rebuildForLanguage() {
        val savedScrollY = scrollY
        container.removeAllViews()
        filterButtons.clear()
        aspectButtons.clear()
        modelButtons.clear()
        soundButtons.clear()
        clockButtons.clear()
        gamepadButtons.clear()
        fontButtons.clear()
        languageButtons.clear()
        saveButtons.clear()
        loadButtons.clear()
        slotLampViews.clear()
        buildUi()
        if (detailExpanded) {
            detailPanel.visibility = View.VISIBLE
            detailToggleBtn.text = t("画像の詳細設定 ▲", "Display Details ▲", "画面详细设置 ▲")
        }
        refreshState()
        post { scrollTo(0, savedScrollY) }
    }

    private fun buildUi() {
        val lang = prefs.uiLanguage
        builtLang = lang

        // 1. Quick Actions & Snapshot Slots 1..6
        val actCard = makeCard(t("クイック操作 / ステートセーブ", "Quick Actions / State Save", "快捷操作 / 即时存档"))
        val actRow1 = makeRow(actCard)
        pauseBtn = makeChipButton(t("一時停止", "Pause", "暂停")) {
            EmulatorController.togglePause()
            refreshState()
        }
        ffBtn = makeChipButton("FF") {
            EmulatorController.toggleFf2xBgm()
            refreshState()
        }
        skipBtn = makeChipButton("SKIP") {
            EmulatorController.toggleSkipMax()
            refreshState()
        }
        val resetBtn = makeChipButton(t("↻ リセット", "↻ Reset", "↻ 重置")) { EmulatorController.reset() }
        val swapBtn = makeChipButton(t("上下画面入替", "Swap Screens", "上下屏互换")) { callbacks?.onSwapDisplays() }
        val actionWeights = listOf(
            Triple(pauseBtn, 1.0f, ButtonTheme.Role.ACTION_WARN),
            Triple(ffBtn, 0.72f, ButtonTheme.Role.ACTION_WARN),
            Triple(skipBtn, 0.82f, ButtonTheme.Role.ACTION_WARN),
            Triple(resetBtn, 1.05f, ButtonTheme.Role.REBOOT),
            Triple(swapBtn, 1.15f, ButtonTheme.Role.ACTION)
        )
        for ((idx, triple) in actionWeights.withIndex()) {
            val (b, w, role) = triple
            b.textSize = 10.2f
            b.maxLines = 1
            b.setPadding(dp(2), dp(2), dp(2), dp(2))
            styleRole(b, role, false)
            actRow1.addView(
                b,
                LinearLayout.LayoutParams(0, dp(36), w).apply {
                    if (idx != actionWeights.lastIndex) marginEnd = dp(4)
                }
            )
        }

        val speedHint = TextView(context).apply {
            text = t(
                "FF: BGM等速 2倍速 / SKIP: 無音 最速スキップ",
                "FF: 2x Speed (1x BGM) / SKIP: Silent Max Speed",
                "FF: 2倍速 (BGM原速) / SKIP: 静音最高速跳过"
            )
            textSize = 10f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, dp(4))
        }
        actCard.addView(speedHint)

        // Live Audio Quick Toggles: Real Internal Mono Speaker + Analog Warm Low-Pass Filter
        val audioRow = makeRow(actCard)
        monoBtn = makeChipButton(t("モノラル (実機SP)", "Mono (PC-98 SP)", "单声道 (实机扬声器)")) {
            prefs.monoAudio = !prefs.monoAudio
            EmulatorController.applyAudioConfig()
            refreshState()
        }.apply {
            textSize = 10.5f
            maxLines = 1
        }
        warmLpfBtn = makeChipButton(t("サウンド・ウォーム", "Warm Sound", "暖色调音效")) {
            prefs.warmLpf = !prefs.warmLpf
            EmulatorController.applyAudioConfig()
            refreshState()
        }.apply {
            textSize = 10.5f
            maxLines = 1
        }
        styleRole(monoBtn, ButtonTheme.Role.EXCLUSIVE, prefs.monoAudio)
        styleRole(warmLpfBtn, ButtonTheme.Role.EXCLUSIVE, prefs.warmLpf)
        audioRow.addView(monoBtn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(4) })
        audioRow.addView(warmLpfBtn, LinearLayout.LayoutParams(0, dp(34), 1.15f))

        for (rowRange in listOf(1..3, 4..6)) {
            val snapRow = makeRow(actCard)
            for (slot in rowRange) {
                val slotBox = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(3), dp(4), dp(3))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#131822"))
                        cornerRadius = dp(6).toFloat()
                        setStroke(1, Color.parseColor("#2E3748"))
                    }
                }
                val lamp = View(context)
                styleSlotLamp(lamp, false)
                slotLampViews[slot] = lamp
                slotBox.addView(
                    lamp,
                    LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(4) }
                )

                val saveB = makeChipButton("Save$slot") { confirmSave(slot) }.apply {
                    textSize = 10f
                    maxLines = 1
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                }
                val loadB = makeChipButton("Load$slot") { confirmLoad(slot) }.apply {
                    textSize = 10f
                    maxLines = 1
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                }
                saveB.tag = slot
                loadB.tag = slot
                saveButtons.add(saveB)
                loadButtons.add(loadB)
                styleRole(saveB, ButtonTheme.Role.ACTION, false)
                styleRole(loadB, ButtonTheme.Role.ACTION, false)
                slotBox.addView(saveB, LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(3) })
                slotBox.addView(loadB, LinearLayout.LayoutParams(0, dp(32), 1f))

                snapRow.addView(
                    slotBox,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (slot != rowRange.last) marginEnd = dp(4)
                    }
                )
            }
        }

        stateSaveInfoText = TextView(context).apply {
            textSize = 10.5f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(3), 0, dp(4))
        }
        actCard.addView(stateSaveInfoText)

        val stateFolderRow = makeRow(actCard)
        val stateFolderBtn = makeChipButton(
            t(
                "ステート保存フォルダ選択 (ROMフォルダ指定可)",
                "Select State Save Folder (ROM Folder OK)",
                "选择即时存档文件夹 (可指定ROM目录)"
            )
        ) {
            callbacks?.onPickStateSaveFolder()
        }.apply {
            textSize = 10.5f
        }
        stateFolderResetBtn = makeChipButton(t("標準に戻す", "Default", "恢复默认")) {
            EmulatorController.clearStateSaveFolder(context)
            Toast.makeText(
                context,
                t(
                    "ステート保存先をアプリ標準フォルダに戻しました",
                    "Restored default app state folder",
                    "已将即时存档目录恢复为默认"
                ),
                Toast.LENGTH_SHORT
            ).show()
            refreshState()
        }.apply {
            textSize = 10.5f
        }
        styleRole(stateFolderBtn, ButtonTheme.Role.SETUP, true)
        styleRole(stateFolderResetBtn, ButtonTheme.Role.SETUP, false)
        stateFolderRow.addView(stateFolderBtn, LinearLayout.LayoutParams(0, dp(34), 2.5f).apply { marginEnd = dp(4) })
        stateFolderRow.addView(stateFolderResetBtn, LinearLayout.LayoutParams(0, dp(34), 1f))

        // 2. Drives: FDD 1/2, HDD 1/2, CD-ROM
        val diskCard = makeCard(t("ドライブ (FDD / HDD / CD-ROM)", "Drives (FDD / HDD / CD-ROM)", "驱动器 (FDD / HDD / CD-ROM)"))

        fdd1StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#E2E8F0")) }
        diskCard.addView(fdd1StatusText)
        val f1Row = makeRow(diskCard)
        val f1Mount = makeChipButton(
            t(
                "FDD 1 選択 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)",
                "Select FDD 1 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)",
                "选择 FDD 1 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)"
            )
        ) { callbacks?.onPickFddFile(0) }
        f1Mount.textSize = 10f
        val f1Eject = makeChipButton(t("取出し", "Eject", "弹出")) { EmulatorController.unmountFdd(0) }
        styleRole(f1Mount, ButtonTheme.Role.ACTION, true)
        styleRole(f1Eject, ButtonTheme.Role.ACTION_SUB, false)
        f1Row.addView(f1Mount, LinearLayout.LayoutParams(0, dp(36), 2.6f).apply { marginEnd = dp(4) })
        f1Row.addView(f1Eject, LinearLayout.LayoutParams(0, dp(36), 1f))

        fdd2StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#E2E8F0")) }
        diskCard.addView(fdd2StatusText)
        val f2Row = makeRow(diskCard)
        val f2Mount = makeChipButton(
            t(
                "FDD 2 選択 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)",
                "Select FDD 2 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)",
                "选择 FDD 2 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)"
            )
        ) { callbacks?.onPickFddFile(1) }
        f2Mount.textSize = 10f
        val f2Eject = makeChipButton(t("取出し", "Eject", "弹出")) { EmulatorController.unmountFdd(1) }
        styleRole(f2Mount, ButtonTheme.Role.ACTION, true)
        styleRole(f2Eject, ButtonTheme.Role.ACTION_SUB, false)
        f2Row.addView(f2Mount, LinearLayout.LayoutParams(0, dp(36), 2.6f).apply { marginEnd = dp(4) })
        f2Row.addView(f2Eject, LinearLayout.LayoutParams(0, dp(36), 1f))

        hdd1StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#99F6E4")) }
        diskCard.addView(hdd1StatusText)
        val h1Row = makeRow(diskCard)
        val h1Mount = makeChipButton(
            t(
                "HDD 1 選択 (.hdi/.nhd/.vhd/.thd)",
                "Select HDD 1 (.hdi/.nhd/.vhd/.thd)",
                "选择 HDD 1 (.hdi/.nhd/.vhd/.thd)"
            )
        ) { callbacks?.onPickHddFile(0) }
        val h1Eject = makeChipButton(t("取出し", "Eject", "弹出")) { EmulatorController.unmountHdd(0) }
        styleRole(h1Mount, ButtonTheme.Role.ACTION, true)
        styleRole(h1Eject, ButtonTheme.Role.ACTION_SUB, false)
        h1Row.addView(h1Mount, LinearLayout.LayoutParams(0, dp(34), 2.6f).apply { marginEnd = dp(4) })
        h1Row.addView(h1Eject, LinearLayout.LayoutParams(0, dp(34), 1f))

        hdd2StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#99F6E4")) }
        diskCard.addView(hdd2StatusText)
        val h2Row = makeRow(diskCard)
        val h2Mount = makeChipButton(
            t(
                "HDD 2 選択 (.hdi/.nhd/.vhd/.thd)",
                "Select HDD 2 (.hdi/.nhd/.vhd/.thd)",
                "选择 HDD 2 (.hdi/.nhd/.vhd/.thd)"
            )
        ) { callbacks?.onPickHddFile(1) }
        val h2Eject = makeChipButton(t("取出し", "Eject", "弹出")) { EmulatorController.unmountHdd(1) }
        styleRole(h2Mount, ButtonTheme.Role.ACTION, true)
        styleRole(h2Eject, ButtonTheme.Role.ACTION_SUB, false)
        h2Row.addView(h2Mount, LinearLayout.LayoutParams(0, dp(34), 2.6f).apply { marginEnd = dp(4) })
        h2Row.addView(h2Eject, LinearLayout.LayoutParams(0, dp(34), 1f))

        cdStatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#CBD5E1")) }
        diskCard.addView(cdStatusText)
        val cdRow = makeRow(diskCard)
        val cdMount = makeChipButton(
            t(
                "CD-ROM 選択 (.iso/.cue/.ccd/.mds)",
                "Select CD-ROM (.iso/.cue/.ccd/.mds)",
                "选择 CD-ROM (.iso/.cue/.ccd/.mds)"
            )
        ) { callbacks?.onPickCdFile() }
        val cdEject = makeChipButton(t("取出し", "Eject", "弹出")) { EmulatorController.unmountCd() }
        styleRole(cdMount, ButtonTheme.Role.ACTION, true)
        styleRole(cdEject, ButtonTheme.Role.ACTION_SUB, false)
        cdRow.addView(cdMount, LinearLayout.LayoutParams(0, dp(34), 2.6f).apply { marginEnd = dp(4) })
        cdRow.addView(cdEject, LinearLayout.LayoutParams(0, dp(34), 1f))

        val userDiskBtn = makeChipButton(
            t(
                "USERDISK作成 (2HDフォーマット済)",
                "Create USERDISK (Formatted 2HD)",
                "创建 USERDISK (已格式化 2HD)"
            )
        ) {
            callbacks?.onCreateUserDisk()
        }
        styleRole(userDiskBtn, ButtonTheme.Role.ACTION, true)
        diskCard.addView(
            userDiskBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)).apply { topMargin = dp(2) }
        )

        // 3. High-Res / Shader Filter Section
        val filterCard = makeCard(t("高解像度化/シェーダーフィルタ", "Upscaling / Shader Filters", "超分辨率 / 着色器滤镜"))
        val filterGrid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        filterCard.addView(filterGrid)

        for (pair in EmulatorController.FILTERS.chunked(2)) {
            val row = makeRow(filterGrid)
            for (info in pair) {
                val fName = UiStrings.filterName(info, lang)
                val fDesc = UiStrings.filterDesc(info, lang)
                val btn = makeChipButton("$fName\n$fDesc") {
                    prefs.filterId = info.id
                    if (prefs.isCrtFilter(info.id) && prefs.maskStrength == 0f) {
                        prefs.resetFilterParamsToDefault(info.id)
                        syncSlidersFromPrefs()
                    } else if (info.id == NP2Native.FILTER_LCD_GRID && prefs.maskStrength == 0f) {
                        prefs.maskStrength = 0.50f
                        syncSlidersFromPrefs()
                    }
                    EmulatorController.pushShaderParams()
                    EmulatorController.notifyListeners()
                    refreshState()
                }
                btn.tag = info.id
                btn.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                btn.textSize = 10.5f
                filterButtons.add(btn)
                row.addView(btn, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(4) })
            }
            if (pair.size == 1) {
                row.addView(View(context), LinearLayout.LayoutParams(0, dp(46), 1f))
            }
        }

        val aspectRow = makeRow(filterCard)
        val aspects = listOf(
            NP2Native.ASPECT_4_3 to t("4:3 (実機CRT)", "4:3 (CRT)", "4:3 (实机CRT)"),
            NP2Native.ASPECT_16_10 to "16:10 (1:1)",
            NP2Native.ASPECT_INTEGER to t("整数倍", "Integer", "整数倍"),
            NP2Native.ASPECT_STRETCH to t("全画面", "Stretch", "拉伸全屏")
        )
        for ((mode, title) in aspects) {
            val btn = makeChipButton(title) {
                prefs.aspectMode = mode
                EmulatorController.pushShaderParams()
                refreshState()
            }
            btn.tag = mode
            aspectButtons.add(btn)
            aspectRow.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(4) })
        }

        detailToggleBtn = makeChipButton(t("画像の詳細設定 ▼", "Display Details ▼", "画面详细设置 ▼")) {
            detailExpanded = !detailExpanded
            detailPanel.visibility = if (detailExpanded) View.VISIBLE else View.GONE
            detailToggleBtn.text = if (detailExpanded) {
                t("画像の詳細設定 ▲", "Display Details ▲", "画面详细设置 ▲")
            } else {
                t("画像の詳細設定 ▼", "Display Details ▼", "画面详细设置 ▼")
            }
        }
        styleRole(detailToggleBtn, ButtonTheme.Role.SETUP, false)
        filterCard.addView(
            detailToggleBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply { bottomMargin = dp(4) }
        )

        detailPanel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(4), dp(4), dp(4), dp(2))
        }
        filterCard.addView(detailPanel)

        val liveNote = TextView(context).apply {
            text = t(
                "※スライダー変更はリアルタイムに上画面へ反映されます",
                "* Slider changes apply live to the display",
                "* 滑块更改将实时反映到画面"
            )
            textSize = 10.5f
            setTextColor(Color.parseColor("#93C5FD"))
            setPadding(0, 0, 0, dp(6))
        }
        detailPanel.addView(liveNote)

        seekScanline = addSlider(
            detailPanel,
            t("走査線 (Scanline)", "Scanline Strength", "扫描线 (Scanline)"),
            100,
            if (prefs.scanlineEnabled) (prefs.scanlineStrength * 100f).roundToInt() else 0,
            { "$it%" }
        ) {
            if (isSyncingUi) return@addSlider
            prefs.scanlineStrength = it / 100f
            prefs.scanlineEnabled = (it > 0)
            prefs.scanlineNativeHeight = 400f
            isSyncingUi = true
            scan400Cb.isChecked = (it > 0)
            isSyncingUi = false
            EmulatorController.pushShaderParams()
        }
        seekMask = addSlider(detailPanel, t("マスク / グリッド", "Mask / Grid", "遮罩 / 网格"), 100, (prefs.maskStrength * 100f).roundToInt(), { "$it%" }) {
            if (isSyncingUi) return@addSlider
            prefs.maskStrength = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekSharpness = addSlider(detailPanel, t("輪郭シャープネス", "Sharpness", "轮廓锐度"), 100, (prefs.sharpness * 100f).roundToInt(), { "$it%" }) {
            if (isSyncingUi) return@addSlider
            prefs.sharpness = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekCurvature = addSlider(detailPanel, t("画面湾曲 (Curvature)", "Curvature", "屏幕曲率 (Curvature)"), 30, (prefs.curvatureAmount * 100f).roundToInt(), { "%.2f".format(it / 100f) }) {
            if (isSyncingUi) return@addSlider
            prefs.curvatureAmount = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekVignette = addSlider(detailPanel, t("ビネット (周辺減光)", "Vignette", "暗角 (Vignette)"), 100, (prefs.vignetteStrength * 100f).roundToInt(), { "$it%" }) {
            if (isSyncingUi) return@addSlider
            prefs.vignetteStrength = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekAberration = addSlider(detailPanel, t("色収差 (Aberration)", "Chromatic Aberration", "色差 (Aberration)"), 40, (prefs.aberrationPx * 10f).roundToInt(), { "%.1fpx".format(it / 10f) }) {
            if (isSyncingUi) return@addSlider
            prefs.aberrationPx = it / 10f
            EmulatorController.pushShaderParams()
        }

        val crtOptsRow = makeRow(detailPanel)
        smoothCb = CheckBox(context).apply {
            text = t("Smoothstep補間", "Smoothstep", "Smoothstep 插值")
            textSize = 11f
            setTextColor(Color.WHITE)
            isChecked = prefs.smoothstepEnabled
            setOnCheckedChangeListener { _, checked ->
                if (isSyncingUi) return@setOnCheckedChangeListener
                prefs.smoothstepEnabled = checked
                EmulatorController.pushShaderParams()
            }
        }
        scan400Cb = CheckBox(context).apply {
            text = t("400ライン走査線", "400-line Scanlines", "400行扫描线")
            textSize = 11f
            setTextColor(Color.WHITE)
            isChecked = prefs.scanlineEnabled
            setOnCheckedChangeListener { _, checked ->
                if (isSyncingUi) return@setOnCheckedChangeListener
                prefs.scanlineEnabled = checked
                prefs.scanlineNativeHeight = 400f
                if (checked) {
                    if (prefs.scanlineStrength <= 0.01f) {
                        prefs.scanlineStrength = if (prefs.isCrtFilter()) 0.36f else 0.25f
                    }
                    isSyncingUi = true
                    seekScanline.progress = (prefs.scanlineStrength * 100f).roundToInt().coerceIn(0, 100)
                    isSyncingUi = false
                } else {
                    prefs.scanlineStrength = 0.0f
                    isSyncingUi = true
                    seekScanline.progress = 0
                    isSyncingUi = false
                }
                EmulatorController.pushShaderParams()
            }
        }
        crtOptsRow.addView(smoothCb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        crtOptsRow.addView(scan400Cb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val sliderResetRow = makeRow(detailPanel)
        val resetSlidersBtn = makeChipButton(t("スライダーをデフォルトに戻す", "Reset Sliders to Default", "恢复默认滑块")) {
            prefs.resetFilterParamsToDefault(prefs.filterId)
            syncSlidersFromPrefs()
            EmulatorController.pushShaderParams()
        }
        val clearEffectsBtn = makeChipButton(t("効果すべてOFF", "All Effects OFF", "关闭全部效果")) {
            prefs.clearFilterEffects()
            syncSlidersFromPrefs()
            EmulatorController.pushShaderParams()
        }
        styleRole(resetSlidersBtn, ButtonTheme.Role.SETUP, false)
        styleRole(clearEffectsBtn, ButtonTheme.Role.SETUP, false)
        sliderResetRow.addView(resetSlidersBtn, LinearLayout.LayoutParams(0, dp(34), 1.6f).apply { marginEnd = dp(4) })
        sliderResetRow.addView(clearEffectsBtn, LinearLayout.LayoutParams(0, dp(34), 1f))

        // 4. PC-98 Hardware Settings (all confirm & force reboot -> Red REBOOT role with ↻)
        val sysCard = makeCardWithWarning(
            t("PC-98本体設定", "PC-98 Hardware Settings", "PC-98 主机设置"),
            t("設定を変えると強制的に再起動します。", "Changes force a reboot.", "更改设置将强制重启。")
        )

        val modelRow = makeRow(sysCard)
        val models = listOf(
            NP2Native.MODEL_PC9821 to "↻ PC-9821",
            NP2Native.MODEL_PC9801 to "↻ PC-9801",
            NP2Native.MODEL_EPSON to "↻ EPSON"
        )
        for ((mid, label) in models) {
            val btn = makeChipButton(label) {
                if (prefs.modelId == mid) return@makeChipButton
                confirmHardwareReboot(
                    onConfirm = {
                        prefs.modelId = mid
                        if (mid == NP2Native.MODEL_PC9821) {
                            prefs.pegcEnabled = true
                            prefs.gdc5MHz = true
                            isSyncingUi = true
                            pegcCb.isChecked = true
                            gdcCb.isChecked = true
                            isSyncingUi = false
                        }
                    }
                )
            }
            btn.tag = mid
            btn.maxLines = 1
            modelButtons.add(btn)
            modelRow.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(4) })
        }

        val clkRow = makeRow(sysCard)
        val clocks = listOf(
            4 to "↻10MHz",
            8 to "↻20MHz",
            13 to "↻33MHz",
            27 to "↻66MHz",
            41 to "↻100MHz",
            81 to "↻200MHz"
        )
        for ((mult, label) in clocks) {
            val btn = makeChipButton(label) {
                if (prefs.cpuMultiple == mult) return@makeChipButton
                confirmHardwareReboot(
                    onConfirm = { prefs.cpuMultiple = mult }
                )
            }
            btn.tag = mult
            btn.textSize = 9.5f
            btn.maxLines = 1
            btn.setPadding(dp(2), dp(2), dp(2), dp(2))
            clockButtons.add(btn)
            clkRow.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(3) })
        }

        val sndRow = makeRow(sysCard)
        val sounds = listOf(
            NP2Native.SOUND_86_WSS to "↻86+PCM",
            NP2Native.SOUND_86 to t("↻86音源", "↻86", "↻86声卡"),
            NP2Native.SOUND_118 to "↻118",
            NP2Native.SOUND_26K to "↻26K",
            NP2Native.SOUND_SB16 to "↻SB16",
            NP2Native.SOUND_NONE to t("↻なし", "↻None", "↻无")
        )
        for ((sid, label) in sounds) {
            val btn = makeChipButton(label) {
                if (prefs.soundBoardId == sid) return@makeChipButton
                confirmHardwareReboot(
                    onConfirm = { prefs.soundBoardId = sid }
                )
            }
            btn.tag = sid
            btn.textSize = 9.5f
            btn.maxLines = 1
            btn.setPadding(dp(2), dp(2), dp(2), dp(2))
            soundButtons.add(btn)
            sndRow.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(3) })
        }

        val hwCbRow = makeRow(sysCard)
        pegcCb = CheckBox(context).apply {
            text = t("↻ PEGC 256色", "↻ PEGC 256-Color", "↻ PEGC 256色")
            textSize = 11f
            setTextColor(Color.WHITE)
            isChecked = prefs.pegcEnabled
            setOnCheckedChangeListener { _, c ->
                if (isSyncingUi) return@setOnCheckedChangeListener
                confirmHardwareReboot(
                    onConfirm = { prefs.pegcEnabled = c },
                    onCancel = {
                        isSyncingUi = true
                        isChecked = !c
                        isSyncingUi = false
                    }
                )
            }
        }
        gdcCb = CheckBox(context).apply {
            text = "↻ GDC 5MHz"
            textSize = 11f
            setTextColor(Color.WHITE)
            isChecked = prefs.gdc5MHz
            setOnCheckedChangeListener { _, c ->
                if (isSyncingUi) return@setOnCheckedChangeListener
                confirmHardwareReboot(
                    onConfirm = { prefs.gdc5MHz = c },
                    onCancel = {
                        isSyncingUi = true
                        isChecked = !c
                        isSyncingUi = false
                    }
                )
            }
        }
        hwCbRow.addView(pegcCb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        hwCbRow.addView(gdcCb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // 5. Gamepad & BIOS/FONT Card
        val padRomCard = makeCard(t("ゲームパッド / BIOS・FONT", "Gamepad / BIOS & FONT", "手柄 / BIOS・字体"))

        val padRow = makeRow(padRomCard)
        val padModes = listOf(
            0 to t("Pad: ジョイスティック", "Pad: Joystick", "手柄: 摇杆"),
            1 to t("Pad: テンキー＆ZX", "Pad: Numpad + ZX", "手柄: 小键盘+ZX"),
            2 to t("Pad: カーソル＆Spc/Ret", "Pad: Cursor + Spc/Ret", "手柄: 方向键+空格/回车"),
            3 to t("Pad: テンキー＆Spc/Ret", "Pad: Numpad + Spc/Ret", "手柄: 小键盘+空格/回车")
        )
        for ((pm, label) in padModes) {
            val btn = makeChipButton(label) {
                prefs.gamepadMode = pm
                refreshState()
            }
            btn.tag = pm
            btn.textSize = 9.5f
            gamepadButtons.add(btn)
            padRow.addView(btn, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(3) })
        }

        val fontLabel = TextView(context).apply {
            text = t(
                "表示フォント切替 (ライブ反映・BIOS未読込時はUD標準)",
                "Display Font (Live / Defaults to UD without BIOS)",
                "显示字体切换 (实时生效・未加载BIOS时默认UD)"
            )
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(2), 0, dp(4))
        }
        padRomCard.addView(fontLabel)

        val fontRow = makeRow(padRomCard)
        val fontOptions = listOf(
            NP2Native.FONT_SOURCE_BIOS to t("BIOSフォルダのフォント", "BIOS Folder Font", "BIOS 文件夹字体"),
            NP2Native.FONT_SOURCE_BIZUD to t("UDゴシック (BIZ UDGothic)", "UD Gothic (BIZ UDGothic)", "UD 黑体 (BIZ UDGothic)")
        )
        for ((fid, label) in fontOptions) {
            val btn = makeChipButton(label) {
                prefs.fontSource = fid
                EmulatorController.applyFontSource(context)
                Toast.makeText(
                    context,
                    t(
                        "フォントを「${label}」に切り替えました",
                        "Font switched to \"$label\"",
                        "已切换字体为“${label}”"
                    ),
                    Toast.LENGTH_SHORT
                ).show()
                refreshState()
            }
            btn.tag = fid
            btn.textSize = 10.5f
            fontButtons.add(btn)
            fontRow.addView(
                btn,
                LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (fid == NP2Native.FONT_SOURCE_BIOS) marginEnd = dp(4)
                }
            )
        }

        biosLoadedBadgeText = TextView(context).apply {
            textSize = 11.5f
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        padRomCard.addView(
            biosLoadedBadgeText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(2)
            }
        )

        romStatusText = TextView(context).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(2), 0, dp(6))
        }
        padRomCard.addView(romStatusText)

        val romBtn = makeChipButton(
            t(
                "BIOS / FONTフォルダを選択 (bios.rom / font.bmp / FONT.ROM / 2608_*.wav)",
                "Select BIOS / FONT Folder (bios.rom / font.bmp / FONT.ROM / 2608_*.wav)",
                "选择 BIOS / FONT 文件夹 (bios.rom / font.bmp / FONT.ROM / 2608_*.wav)"
            )
        ) {
            callbacks?.onPickRomFolder()
        }
        styleRole(romBtn, ButtonTheme.Role.SETUP, true)
        padRomCard.addView(romBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)))

        // 6. Language Switch (above License button) & Licenses / Credits Card
        val infoCard = makeCard(t("言語 / ライセンス", "Language / Licenses", "语言 / 许可证"))

        val langLabel = TextView(context).apply {
            text = t(
                "表示言語 / Language / 界面语言",
                "UI Language / 表示言語 / 界面语言",
                "界面语言 / Language / 表示言語"
            )
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, 0, 0, dp(4))
        }
        infoCard.addView(langLabel)

        val langRow = makeRow(infoCard)
        val languages = listOf(0 to "日本語", 1 to "English", 2 to "简体中文")
        for ((idx, pair) in languages.withIndex()) {
            val (lid, label) = pair
            val btn = makeChipButton(label) {
                if (prefs.uiLanguage != lid) {
                    prefs.uiLanguage = lid
                    EmulatorController.notifyListeners()
                    rebuildForLanguage()
                }
            }
            btn.tag = lid
            languageButtons.add(btn)
            langRow.addView(
                btn,
                LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (idx != languages.lastIndex) marginEnd = dp(4)
                }
            )
        }

        val licenseBtn = makeChipButton(
            t(
                "ライセンス（LICENSE）/クレジット（CREDIT）",
                "Licenses / Credits",
                "许可证 (LICENSE) / 致谢 (CREDIT)"
            )
        ) {
            showLicensesDialog()
        }
        styleRole(licenseBtn, ButtonTheme.Role.SETUP, false)
        infoCard.addView(
            licenseBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)).apply { topMargin = dp(2) }
        )
    }

    fun refreshState() {
        if (builtLang != prefs.uiLanguage) {
            rebuildForLanguage()
            return
        }

        val currentFilter = prefs.filterId
        for (btn in filterButtons) styleRole(btn, ButtonTheme.Role.EXCLUSIVE, (btn.tag as Int) == currentFilter)

        val currentAspect = prefs.aspectMode
        for (btn in aspectButtons) styleRole(btn, ButtonTheme.Role.EXCLUSIVE, (btn.tag as Int) == currentAspect)

        val currentModel = prefs.modelId
        for (btn in modelButtons) styleRole(btn, ButtonTheme.Role.REBOOT, (btn.tag as Int) == currentModel)

        val currentClk = prefs.cpuMultiple
        for (btn in clockButtons) styleRole(btn, ButtonTheme.Role.REBOOT, (btn.tag as Int) == currentClk)

        val currentSnd = prefs.soundBoardId
        for (btn in soundButtons) styleRole(btn, ButtonTheme.Role.REBOOT, (btn.tag as Int) == currentSnd)

        val currentPad = prefs.gamepadMode
        for (btn in gamepadButtons) styleRole(btn, ButtonTheme.Role.EXCLUSIVE, (btn.tag as Int) == currentPad)

        val effectiveFont = EmulatorController.getEffectiveFontSource(context)
        for (btn in fontButtons) styleRole(btn, ButtonTheme.Role.EXCLUSIVE, (btn.tag as Int) == effectiveFont)

        val currentLang = prefs.uiLanguage
        for (btn in languageButtons) styleRole(btn, ButtonTheme.Role.EXCLUSIVE, (btn.tag as Int) == currentLang)

        for (btn in loadButtons) {
            val slot = btn.tag as Int
            val exists = EmulatorController.hasSnapshotSlot(context, slot)
            styleRole(btn, ButtonTheme.Role.ACTION, exists, customBg = "#059669", customStroke = "#6EE7B7")
            slotLampViews[slot]?.let { styleSlotLamp(it, exists) }
        }
        stateSaveInfoText.text =
            "${t("対象ROM", "Target ROM", "目标ROM")}: ${EmulatorController.getActiveRomDisplayName()}\n" +
            "${t("保存先", "Save Path", "保存路径")}: ${EmulatorController.getStateSaveLocationDisplay(context)}"
        styleRole(stateFolderResetBtn, ButtonTheme.Role.SETUP, EmulatorController.hasCustomStateSaveFolder(context))

        styleRole(pauseBtn, ButtonTheme.Role.ACTION_WARN, EmulatorController.isPaused, "#DC2626", "#FCA5A5")
        pauseBtn.text = if (EmulatorController.isPaused) t("再開", "Resume", "继续") else t("一時停止", "Pause", "暂停")
        styleRole(ffBtn, ButtonTheme.Role.ACTION_WARN, EmulatorController.isFf2xBgm, "#D97706", "#FCD34D")
        styleRole(skipBtn, ButtonTheme.Role.ACTION_WARN, EmulatorController.isSkipMax, "#DC2626", "#FCA5A5")

        styleRole(monoBtn, ButtonTheme.Role.EXCLUSIVE, prefs.monoAudio)
        monoBtn.text = if (prefs.monoAudio) {
            t("モノラル: ON (実機SP)", "Mono: ON (PC-98 SP)", "单声道: 开 (实机SP)")
        } else {
            t("モノラル: OFF", "Mono: OFF", "单声道: 关")
        }
        styleRole(warmLpfBtn, ButtonTheme.Role.EXCLUSIVE, prefs.warmLpf)
        warmLpfBtn.text = if (prefs.warmLpf) {
            t("サウンド・ウォーム: ON", "Warm Sound: ON", "暖色调音效: 开")
        } else {
            t("サウンド・ウォーム: OFF", "Warm Sound: OFF", "暖色调音效: 关")
        }

        val emptyLabel = t("(空)", "(Empty)", "(空)")
        val notConnectedLabel = t("(未接続)", "(Not Connected)", "(未连接)")
        val f1 = EmulatorController.getFddInfo(0)
        fdd1StatusText.text = if (f1.path != null) "FDD 1: ${f1.fileName}" else "FDD 1: $emptyLabel"
        val f2 = EmulatorController.getFddInfo(1)
        fdd2StatusText.text = if (f2.path != null) "FDD 2: ${f2.fileName}" else "FDD 2: $emptyLabel"

        val h1 = EmulatorController.getHddInfo(0)
        hdd1StatusText.text = if (h1.path != null) "HDD 1: ${h1.fileName}" else "HDD 1: $notConnectedLabel"
        val h2 = EmulatorController.getHddInfo(1)
        hdd2StatusText.text = if (h2.path != null) "HDD 2: ${h2.fileName}" else "HDD 2: $notConnectedLabel"

        val cd = EmulatorController.cdMedia
        cdStatusText.text = if (cd.path != null) "CD-ROM: ${cd.fileName}" else "CD-ROM: $emptyLabel"

        val mask = EmulatorController.getRomStatusMask()
        val hasBios = (mask and NP2Native.ROM_BIOS) != 0
        if (hasBios) {
            biosLoadedBadgeText.text = t("✓ BIOS読込済", "✓ BIOS Loaded", "✓ BIOS 已加载")
            biosLoadedBadgeText.setTextColor(Color.parseColor("#EF4444"))
            biosLoadedBadgeText.background = GradientDrawable().apply {
                setColor(Color.parseColor("#2A1418"))
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1), Color.parseColor("#EF4444"))
            }
        } else {
            biosLoadedBadgeText.text = t(
                "・BIOS未読込 (内蔵HLE動作中)",
                "· BIOS Not Loaded (Built-in HLE)",
                "· BIOS 未加载 (内置 HLE 运行中)"
            )
            biosLoadedBadgeText.setTextColor(Color.parseColor("#94A3B8"))
            biosLoadedBadgeText.background = GradientDrawable().apply {
                setColor(Color.parseColor("#161C26"))
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1), Color.parseColor("#334155"))
            }
        }
        val biosSrc = EmulatorController.getBiosFolderDisplay(context)
        val fontLabel = if (effectiveFont == NP2Native.FONT_SOURCE_BIZUD) {
            t("UDゴシック (BIZ UDGothic)", "UD Gothic (BIZ UDGothic)", "UD 黑体 (BIZ UDGothic)")
        } else {
            t("BIOSフォルダ", "BIOS Folder", "BIOS 文件夹")
        }
        fun mark(bit: Int, name: String) = if ((mask and bit) != 0) "✓$name" else "・$name"
        romStatusText.text =
            "${t("ROM/FONT (任意・内蔵HLE動作可)", "ROM/FONT (Optional; built-in HLE supported)", "ROM/字体 (可选・支持内置 HLE)")}: " +
            "${mark(NP2Native.ROM_BIOS, "BIOS")} ${mark(NP2Native.ROM_FONT, "FONT")} " +
            "${mark(NP2Native.ROM_ITF, "ITF")} ${mark(NP2Native.ROM_SOUND, "SOUND")} " +
            "${mark(NP2Native.ROM_RHYTHM, "2608WAV")}\n" +
            "${t("使用フォント", "Font", "当前字体")}: $fontLabel | ${t("BIOS元", "BIOS Source", "BIOS 来源")}: $biosSrc"
    }
}
