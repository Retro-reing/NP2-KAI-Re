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

    private fun t(ja: String, enText: String): String = UiStrings.t(prefs.isEnglish, ja, enText)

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

    private fun styleChip(btn: Button, selected: Boolean, accentHex: String = "#2563EB") {
        btn.background = GradientDrawable().apply {
            setColor(Color.parseColor(if (selected) accentHex else "#262D3B"))
            cornerRadius = dp(6).toFloat()
            setStroke(1, Color.parseColor(if (selected) "#60A5FA" else "#3B465B"))
        }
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
            .setMessage(t("Save${slot}にセーブしますか？", "Save state to Save${slot}?"))
            .setPositiveButton("Yes") { _, _ ->
                val ok = EmulatorController.saveSnapshotSlot(context, slot)
                Toast.makeText(
                    context,
                    if (ok) t("Save${slot}にステート保存しました", "Saved state to Save${slot}")
                    else t("Save${slot}の保存に失敗しました", "Failed to save state to Save${slot}"),
                    Toast.LENGTH_SHORT
                ).show()
                refreshState()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun confirmLoad(slot: Int) {
        AlertDialog.Builder(context)
            .setMessage(t("Save${slot}をロードしますか？", "Load state from Save${slot}?"))
            .setPositiveButton("Yes") { _, _ ->
                val msg = if (!EmulatorController.hasSnapshotSlot(context, slot)) {
                    t("Save${slot}にセーブデータがありません", "No saved data in Save${slot}")
                } else if (EmulatorController.loadSnapshotSlot(context, slot)) {
                    t("Save${slot}をロードしました", "Loaded state from Save${slot}")
                } else {
                    t("Save${slot}のロードに失敗しました", "Failed to load state from Save${slot}")
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                refreshState()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun confirmHardwareReboot(onConfirm: () -> Unit, onCancel: () -> Unit = {}) {
        AlertDialog.Builder(context)
            .setTitle(t("再起動の確認", "Reboot Confirmation"))
            .setMessage(
                t(
                    "本体設定を変更すると強制的に再起動します。よろしいですか？",
                    "Changing hardware settings will force a reboot. Continue?"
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
            t("ライセンス文書の読み込みに失敗しました: ${e.message}", "Failed to load license notices: ${e.message}")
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
            .setTitle(t("ライセンス（LICENSE）/クレジット（CREDIT）", "Licenses / Credits"))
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
            detailToggleBtn.text = t("画像の詳細設定 ▲", "Display Details ▲")
        }
        refreshState()
        post { scrollTo(0, savedScrollY) }
    }

    private fun buildUi() {
        val en = prefs.isEnglish
        builtLang = prefs.uiLanguage

        // 1. Quick Actions & Snapshot Slots 1..6
        val actCard = makeCard(t("クイック操作 / ステートセーブ", "Quick Actions / State Save"))
        val actRow1 = makeRow(actCard)
        pauseBtn = makeChipButton(t("一時停止", "Pause")) {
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
        val resetBtn = makeChipButton(t("リセット", "Reset")) { EmulatorController.reset() }
        val swapBtn = makeChipButton(t("上下画面入替", "Swap Screens")) { callbacks?.onSwapDisplays() }
        val actionWeights = listOf(
            pauseBtn to 1.0f,
            ffBtn to 0.72f,
            skipBtn to 0.82f,
            resetBtn to 1.0f,
            swapBtn to 1.15f
        )
        for ((idx, pair) in actionWeights.withIndex()) {
            val (b, w) = pair
            b.textSize = 10.5f
            b.maxLines = 1
            b.setPadding(dp(2), dp(2), dp(2), dp(2))
            styleChip(b, false)
            actRow1.addView(
                b,
                LinearLayout.LayoutParams(0, dp(36), w).apply {
                    if (idx != actionWeights.lastIndex) marginEnd = dp(4)
                }
            )
        }

        val speedHint = TextView(context).apply {
            text = t("FF: BGM等速 2倍速 / SKIP: 無音 最速スキップ", "FF: 2x Speed (1x BGM) / SKIP: Silent Max Speed")
            textSize = 10f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, dp(4))
        }
        actCard.addView(speedHint)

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
                styleChip(saveB, false)
                styleChip(loadB, false)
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
            t("ステート保存フォルダ選択 (ROMフォルダ指定可)", "Select State Save Folder (ROM Folder OK)")
        ) {
            callbacks?.onPickStateSaveFolder()
        }.apply {
            textSize = 10.5f
        }
        stateFolderResetBtn = makeChipButton(t("標準に戻す", "Default")) {
            EmulatorController.clearStateSaveFolder(context)
            Toast.makeText(
                context,
                t("ステート保存先をアプリ標準フォルダに戻しました", "Restored default app state folder"),
                Toast.LENGTH_SHORT
            ).show()
            refreshState()
        }.apply {
            textSize = 10.5f
        }
        styleChip(stateFolderBtn, true, "#0284C7")
        styleChip(stateFolderResetBtn, false)
        stateFolderRow.addView(stateFolderBtn, LinearLayout.LayoutParams(0, dp(34), 2.5f).apply { marginEnd = dp(4) })
        stateFolderRow.addView(stateFolderResetBtn, LinearLayout.LayoutParams(0, dp(34), 1f))

        // 2. Drives: FDD 1/2, HDD 1/2, CD-ROM
        val diskCard = makeCard(t("ドライブ (FDD / HDD / CD-ROM)", "Drives (FDD / HDD / CD-ROM)"))

        fdd1StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#E2E8F0")) }
        diskCard.addView(fdd1StatusText)
        val f1Row = makeRow(diskCard)
        val f1Mount = makeChipButton(
            t("FDD 1 選択 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)", "Select FDD 1 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)")
        ) { callbacks?.onPickFddFile(0) }
        val f1Eject = makeChipButton(t("取出し", "Eject")) { EmulatorController.unmountFdd(0) }
        styleChip(f1Mount, true, "#1D4ED8")
        styleChip(f1Eject, false)
        f1Row.addView(f1Mount, LinearLayout.LayoutParams(0, dp(36), 2.6f).apply { marginEnd = dp(4) })
        f1Row.addView(f1Eject, LinearLayout.LayoutParams(0, dp(36), 1f))

        fdd2StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#E2E8F0")) }
        diskCard.addView(fdd2StatusText)
        val f2Row = makeRow(diskCard)
        val f2Mount = makeChipButton(
            t("FDD 2 選択 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)", "Select FDD 2 (.d88/.fdi/.hdm/.nfd/.dcp/.fim/.fix)")
        ) { callbacks?.onPickFddFile(1) }
        val f2Eject = makeChipButton(t("取出し", "Eject")) { EmulatorController.unmountFdd(1) }
        styleChip(f2Mount, true, "#1D4ED8")
        styleChip(f2Eject, false)
        f2Row.addView(f2Mount, LinearLayout.LayoutParams(0, dp(36), 2.6f).apply { marginEnd = dp(4) })
        f2Row.addView(f2Eject, LinearLayout.LayoutParams(0, dp(36), 1f))

        hdd1StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#FDE68A")) }
        diskCard.addView(hdd1StatusText)
        val h1Row = makeRow(diskCard)
        val h1Mount = makeChipButton(
            t("HDD 1 選択 (.hdi/.nhd/.vhd/.thd)", "Select HDD 1 (.hdi/.nhd/.vhd/.thd)")
        ) { callbacks?.onPickHddFile(0) }
        val h1Eject = makeChipButton(t("取出し", "Eject")) { EmulatorController.unmountHdd(0) }
        styleChip(h1Mount, false)
        styleChip(h1Eject, false)
        h1Row.addView(h1Mount, LinearLayout.LayoutParams(0, dp(34), 2.6f).apply { marginEnd = dp(4) })
        h1Row.addView(h1Eject, LinearLayout.LayoutParams(0, dp(34), 1f))

        hdd2StatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#FDE68A")) }
        diskCard.addView(hdd2StatusText)
        val h2Row = makeRow(diskCard)
        val h2Mount = makeChipButton(
            t("HDD 2 選択 (.hdi/.nhd/.vhd/.thd)", "Select HDD 2 (.hdi/.nhd/.vhd/.thd)")
        ) { callbacks?.onPickHddFile(1) }
        val h2Eject = makeChipButton(t("取出し", "Eject")) { EmulatorController.unmountHdd(1) }
        styleChip(h2Mount, false)
        styleChip(h2Eject, false)
        h2Row.addView(h2Mount, LinearLayout.LayoutParams(0, dp(34), 2.6f).apply { marginEnd = dp(4) })
        h2Row.addView(h2Eject, LinearLayout.LayoutParams(0, dp(34), 1f))

        cdStatusText = TextView(context).apply { textSize = 11f; setTextColor(Color.parseColor("#CBD5E1")) }
        diskCard.addView(cdStatusText)
        val cdRow = makeRow(diskCard)
        val cdMount = makeChipButton(
            t("CD-ROM 選択 (.iso/.cue/.ccd/.mds)", "Select CD-ROM (.iso/.cue/.ccd/.mds)")
        ) { callbacks?.onPickCdFile() }
        val cdEject = makeChipButton(t("取出し", "Eject")) { EmulatorController.unmountCd() }
        styleChip(cdMount, false)
        styleChip(cdEject, false)
        cdRow.addView(cdMount, LinearLayout.LayoutParams(0, dp(34), 2.6f).apply { marginEnd = dp(4) })
        cdRow.addView(cdEject, LinearLayout.LayoutParams(0, dp(34), 1f))

        val userDiskBtn = makeChipButton(
            t("USERDISK作成 (2HDフォーマット済)", "Create USERDISK (Formatted 2HD)")
        ) {
            callbacks?.onCreateUserDisk()
        }
        styleChip(userDiskBtn, true, "#0F766E")
        diskCard.addView(
            userDiskBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)).apply { topMargin = dp(2) }
        )

        // 3. High-Res / Shader Filter Section
        val filterCard = makeCard(t("高解像度化/シェーダーフィルタ", "Upscaling / Shader Filters"))
        val filterGrid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        filterCard.addView(filterGrid)

        for (pair in EmulatorController.FILTERS.chunked(2)) {
            val row = makeRow(filterGrid)
            for (info in pair) {
                val fName = UiStrings.filterName(info, en)
                val fDesc = UiStrings.filterDesc(info, en)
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
            NP2Native.ASPECT_4_3 to t("4:3 (実機CRT)", "4:3 (CRT)"),
            NP2Native.ASPECT_16_10 to "16:10 (1:1)",
            NP2Native.ASPECT_INTEGER to t("整数倍", "Integer"),
            NP2Native.ASPECT_STRETCH to t("全画面", "Stretch")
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

        detailToggleBtn = makeChipButton(t("画像の詳細設定 ▼", "Display Details ▼")) {
            detailExpanded = !detailExpanded
            detailPanel.visibility = if (detailExpanded) View.VISIBLE else View.GONE
            detailToggleBtn.text = if (detailExpanded) t("画像の詳細設定 ▲", "Display Details ▲") else t("画像の詳細設定 ▼", "Display Details ▼")
        }
        styleChip(detailToggleBtn, false)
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
            text = t("※スライダー変更はリアルタイムに上画面へ反映されます", "* Slider changes apply live to the display")
            textSize = 10.5f
            setTextColor(Color.parseColor("#93C5FD"))
            setPadding(0, 0, 0, dp(6))
        }
        detailPanel.addView(liveNote)

        seekScanline = addSlider(
            detailPanel,
            t("走査線 (Scanline)", "Scanline Strength"),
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
        seekMask = addSlider(detailPanel, t("マスク / グリッド", "Mask / Grid"), 100, (prefs.maskStrength * 100f).roundToInt(), { "$it%" }) {
            if (isSyncingUi) return@addSlider
            prefs.maskStrength = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekSharpness = addSlider(detailPanel, t("輪郭シャープネス", "Sharpness"), 100, (prefs.sharpness * 100f).roundToInt(), { "$it%" }) {
            if (isSyncingUi) return@addSlider
            prefs.sharpness = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekCurvature = addSlider(detailPanel, t("画面湾曲 (Curvature)", "Curvature"), 30, (prefs.curvatureAmount * 100f).roundToInt(), { "%.2f".format(it / 100f) }) {
            if (isSyncingUi) return@addSlider
            prefs.curvatureAmount = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekVignette = addSlider(detailPanel, t("ビネット (周辺減光)", "Vignette"), 100, (prefs.vignetteStrength * 100f).roundToInt(), { "$it%" }) {
            if (isSyncingUi) return@addSlider
            prefs.vignetteStrength = it / 100f
            EmulatorController.pushShaderParams()
        }
        seekAberration = addSlider(detailPanel, t("色収差 (Aberration)", "Chromatic Aberration"), 40, (prefs.aberrationPx * 10f).roundToInt(), { "%.1fpx".format(it / 10f) }) {
            if (isSyncingUi) return@addSlider
            prefs.aberrationPx = it / 10f
            EmulatorController.pushShaderParams()
        }

        val crtOptsRow = makeRow(detailPanel)
        smoothCb = CheckBox(context).apply {
            text = t("Smoothstep補間", "Smoothstep")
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
            text = t("400ライン走査線", "400-line Scanlines")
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
        val resetSlidersBtn = makeChipButton(t("スライダーをデフォルトに戻す", "Reset Sliders to Default")) {
            prefs.resetFilterParamsToDefault(prefs.filterId)
            syncSlidersFromPrefs()
            EmulatorController.pushShaderParams()
        }
        val clearEffectsBtn = makeChipButton(t("効果すべてOFF", "All Effects OFF")) {
            prefs.clearFilterEffects()
            syncSlidersFromPrefs()
            EmulatorController.pushShaderParams()
        }
        styleChip(resetSlidersBtn, false)
        styleChip(clearEffectsBtn, false)
        sliderResetRow.addView(resetSlidersBtn, LinearLayout.LayoutParams(0, dp(34), 1.6f).apply { marginEnd = dp(4) })
        sliderResetRow.addView(clearEffectsBtn, LinearLayout.LayoutParams(0, dp(34), 1f))

        // 4. PC-98 Hardware Settings (independent card with reboot warning & confirmation)
        val sysCard = makeCardWithWarning(
            t("PC-98本体設定", "PC-98 Hardware Settings"),
            t("設定を変えると強制的に再起動します。", "Changes force a reboot.")
        )

        val modelRow = makeRow(sysCard)
        val models = listOf(
            NP2Native.MODEL_PC9821 to "PC-9821",
            NP2Native.MODEL_PC9801 to "PC-9801",
            NP2Native.MODEL_EPSON to "EPSON"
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
            modelButtons.add(btn)
            modelRow.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(4) })
        }

        val clkRow = makeRow(sysCard)
        val clocks = listOf(
            4 to "10MHz",
            8 to "20MHz",
            13 to "33MHz",
            27 to "66MHz",
            41 to "100MHz",
            81 to "200MHz"
        )
        for ((mult, label) in clocks) {
            val btn = makeChipButton(label) {
                if (prefs.cpuMultiple == mult) return@makeChipButton
                confirmHardwareReboot(
                    onConfirm = { prefs.cpuMultiple = mult }
                )
            }
            btn.tag = mult
            btn.textSize = 10f
            clockButtons.add(btn)
            clkRow.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(3) })
        }

        val sndRow = makeRow(sysCard)
        val sounds = listOf(
            NP2Native.SOUND_86_WSS to "86+PCM",
            NP2Native.SOUND_86 to t("86音源", "86 Sound"),
            NP2Native.SOUND_118 to "118",
            NP2Native.SOUND_26K to "26K",
            NP2Native.SOUND_SB16 to "SB16",
            NP2Native.SOUND_NONE to t("なし", "None")
        )
        for ((sid, label) in sounds) {
            val btn = makeChipButton(label) {
                if (prefs.soundBoardId == sid) return@makeChipButton
                confirmHardwareReboot(
                    onConfirm = { prefs.soundBoardId = sid }
                )
            }
            btn.tag = sid
            btn.textSize = 10f
            soundButtons.add(btn)
            sndRow.addView(btn, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(3) })
        }

        val hwCbRow = makeRow(sysCard)
        pegcCb = CheckBox(context).apply {
            text = t("PEGC 256色", "PEGC 256-Color")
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
            text = "GDC 5MHz"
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
        val padRomCard = makeCard(t("ゲームパッド / BIOS・FONT", "Gamepad / BIOS & FONT"))

        val padRow = makeRow(padRomCard)
        val padModes = listOf(
            0 to t("Pad: ジョイスティック", "Pad: Joystick"),
            1 to t("Pad: テンキー＆ZX", "Pad: Numpad + ZX"),
            2 to t("Pad: カーソル＆Spc/Ret", "Pad: Cursor + Spc/Ret"),
            3 to t("Pad: テンキー＆Spc/Ret", "Pad: Numpad + Spc/Ret")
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
            text = t("表示フォント切替 (次回起動またはリセット時に反映)", "Display Font (Applies on Next Boot / Reset)")
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(2), 0, dp(4))
        }
        padRomCard.addView(fontLabel)

        val fontRow = makeRow(padRomCard)
        val fontOptions = listOf(
            NP2Native.FONT_SOURCE_BIOS to t("BIOSフォルダのフォント", "BIOS Folder Font"),
            NP2Native.FONT_SOURCE_BIZUD to t("UDゴシック (BIZ UDGothic改変)", "UD Gothic (BIZ UDGothic mod)")
        )
        for ((fid, label) in fontOptions) {
            val btn = makeChipButton(label) {
                prefs.fontSource = fid
                EmulatorController.applyFontSource(context)
                Toast.makeText(
                    context,
                    t("フォントを「${label}」に設定しました（次回起動またはリセット時に反映）", "Font set to \"$label\" (applies on next boot or reset)"),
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
                "Select BIOS / FONT Folder (bios.rom / font.bmp / FONT.ROM / 2608_*.wav)"
            )
        ) {
            callbacks?.onPickRomFolder()
        }
        styleChip(romBtn, true, "#059669")
        padRomCard.addView(romBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38)))

        // 6. Language Switch (above License button) & Licenses / Credits Card
        val infoCard = makeCard(t("言語 / ライセンス", "Language / Licenses"))

        val langLabel = TextView(context).apply {
            text = t("表示言語 / Language", "UI Language / 表示言語")
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, 0, 0, dp(4))
        }
        infoCard.addView(langLabel)

        val langRow = makeRow(infoCard)
        val languages = listOf(0 to "日本語", 1 to "English")
        for ((lid, label) in languages) {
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
                    if (lid == 0) marginEnd = dp(4)
                }
            )
        }

        val licenseBtn = makeChipButton(t("ライセンス（LICENSE）/クレジット（CREDIT）", "Licenses / Credits")) {
            showLicensesDialog()
        }
        styleChip(licenseBtn, false)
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
        for (btn in filterButtons) styleChip(btn, (btn.tag as Int) == currentFilter, "#2563EB")

        val currentAspect = prefs.aspectMode
        for (btn in aspectButtons) styleChip(btn, (btn.tag as Int) == currentAspect, "#0284C7")

        val currentModel = prefs.modelId
        for (btn in modelButtons) styleChip(btn, (btn.tag as Int) == currentModel, "#7C3AED")

        val currentClk = prefs.cpuMultiple
        for (btn in clockButtons) styleChip(btn, (btn.tag as Int) == currentClk, "#0284C7")

        val currentSnd = prefs.soundBoardId
        for (btn in soundButtons) styleChip(btn, (btn.tag as Int) == currentSnd, "#7C3AED")

        val currentPad = prefs.gamepadMode
        for (btn in gamepadButtons) styleChip(btn, (btn.tag as Int) == currentPad, "#0D9488")

        val currentFont = prefs.fontSource
        for (btn in fontButtons) styleChip(btn, (btn.tag as Int) == currentFont, "#059669")

        val currentLang = prefs.uiLanguage
        for (btn in languageButtons) styleChip(btn, (btn.tag as Int) == currentLang, "#0284C7")

        for (btn in loadButtons) {
            val slot = btn.tag as Int
            val exists = EmulatorController.hasSnapshotSlot(context, slot)
            styleChip(btn, exists, "#059669")
            slotLampViews[slot]?.let { styleSlotLamp(it, exists) }
        }
        stateSaveInfoText.text =
            "${t("対象ROM", "Target ROM")}: ${EmulatorController.getActiveRomDisplayName()}\n" +
            "${t("保存先", "Save Path")}: ${EmulatorController.getStateSaveLocationDisplay(context)}"
        styleChip(stateFolderResetBtn, EmulatorController.hasCustomStateSaveFolder(context), "#475569")

        styleChip(pauseBtn, EmulatorController.isPaused, "#DC2626")
        pauseBtn.text = if (EmulatorController.isPaused) t("再開", "Resume") else t("一時停止", "Pause")
        styleChip(ffBtn, EmulatorController.isFf2xBgm, "#D97706")
        styleChip(skipBtn, EmulatorController.isSkipMax, "#DC2626")

        val emptyLabel = t("(空)", "(Empty)")
        val notConnectedLabel = t("(未接続)", "(Not Connected)")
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
            biosLoadedBadgeText.text = t("✓ BIOS読込済", "✓ BIOS Loaded")
            biosLoadedBadgeText.setTextColor(Color.parseColor("#EF4444"))
            biosLoadedBadgeText.background = GradientDrawable().apply {
                setColor(Color.parseColor("#2A1418"))
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1), Color.parseColor("#EF4444"))
            }
        } else {
            biosLoadedBadgeText.text = t("・BIOS未読込 (内蔵HLE動作中)", "· BIOS Not Loaded (Built-in HLE)")
            biosLoadedBadgeText.setTextColor(Color.parseColor("#94A3B8"))
            biosLoadedBadgeText.background = GradientDrawable().apply {
                setColor(Color.parseColor("#161C26"))
                cornerRadius = dp(6).toFloat()
                setStroke(dp(1), Color.parseColor("#334155"))
            }
        }
        val biosSrc = EmulatorController.getBiosFolderDisplay(context)
        val fontLabel = if (prefs.fontSource == NP2Native.FONT_SOURCE_BIZUD) {
            t("UDゴシック (BIZ UDGothic改変)", "UD Gothic (BIZ UDGothic mod)")
        } else {
            t("BIOSフォルダ", "BIOS Folder")
        }
        fun mark(bit: Int, name: String) = if ((mask and bit) != 0) "✓$name" else "・$name"
        romStatusText.text =
            "${t("ROM/FONT (任意・内蔵HLE動作可)", "ROM/FONT (Optional; built-in HLE supported)")}: " +
            "${mark(NP2Native.ROM_BIOS, "BIOS")} ${mark(NP2Native.ROM_FONT, "FONT")} " +
            "${mark(NP2Native.ROM_ITF, "ITF")} ${mark(NP2Native.ROM_SOUND, "SOUND")} " +
            "${mark(NP2Native.ROM_RHYTHM, "2608WAV")}\n" +
            "${t("使用フォント", "Font")}: $fontLabel | ${t("BIOS元", "BIOS Source")}: $biosSrc"
    }
}
