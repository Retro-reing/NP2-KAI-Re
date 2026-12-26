package com.np2kai.android

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity(), EmulatorController.StateListener {

    private lateinit var prefs: AppPrefs
    private lateinit var glView: NP2GLView
    private lateinit var rootLayout: LinearLayout
    private lateinit var screenContainer: FrameLayout
    private lateinit var bottomPane: LinearLayout

    // Single-screen fallback UI
    private var singleKeyboardView: PC98KeyboardView? = null
    private var singleTouchpadView: PC98TouchpadView? = null
    private var singleControlDeck: ControlDeckView? = null
    private val singleTabButtons = ArrayList<Button>()
    private lateinit var hudBar: LinearLayout
    private lateinit var speedHudBadge: TextView
    private lateinit var toggleBottomBtn: ImageButton
    private lateinit var driveLampView: DriveLampView

    private var launchedDualDisplayId: Int? = null
    private val uiHandler = Handler(Looper.getMainLooper())
    private var pendingPickType = 0 // 0=FDD, 1=HDD, 2=CD
    private var pendingPickSlot = 0

    private val romFolderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            EmulatorController.importRomFolder(this, uri)
            singleControlDeck?.refreshState()
        }
    }

    private val mediaPicker = registerForActivityResult(EmulatorController.OpenDocumentWithInitialUri()) { uri ->
        if (uri != null) {
            val type = pendingPickType
            val slot = pendingPickSlot
            EmulatorController.importAndMountMediaAsync(this, uri, type, slot)
        }
    }

    private val userDiskFolderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            EmulatorController.handleUserDiskFolderPicked(this, uri)
        }
    }

    private val stateSaveFolderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val ok = EmulatorController.setStateSaveFolder(this, uri)
            val lang = prefs.uiLanguage
            Toast.makeText(
                this,
                if (ok) UiStrings.t(lang, "ステート保存先フォルダを設定しました", "State save folder updated", "已设置即时存档文件夹")
                else UiStrings.t(lang, "このフォルダへの書込権限を取得できませんでした", "Failed to get write permission for folder", "无法获取该文件夹的写入权限"),
                Toast.LENGTH_SHORT
            ).show()
            singleControlDeck?.refreshState()
        }
    }

    private val statusPoller = object : Runnable {
        override fun run() {
            if (EmulatorController.isCoreInitialized) {
                val st = NP2Native.nativeGetStatusFlags()
                val caps = (st and NP2Native.STATUS_CAPS_LED) != 0
                val kana = (st and NP2Native.STATUS_KANA_LED) != 0
                singleKeyboardView?.updateLockLeds(caps, kana)
                driveLampView.updateFromStatusFlags(st)
                val speedLabel = EmulatorController.getActualSpeedLabel()
                if (speedLabel.isNotEmpty()) {
                    speedHudBadge.text = speedLabel
                    speedHudBadge.setTextColor(
                        Color.parseColor(if (EmulatorController.isSkipMax) "#FCA5A5" else "#FCD34D")
                    )
                    speedHudBadge.visibility = View.VISIBLE
                } else {
                    speedHudBadge.visibility = View.GONE
                }
            }
            uiHandler.postDelayed(this, 100L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        prefs = EmulatorController.getPrefs(this)
        EmulatorController.ensureInit(this)

        buildLayout()
        enableImmersiveMode()

        DualDisplayManager.registerListener(this) {
            uiHandler.post { updateDisplayTopology() }
        }
        updateDisplayTopology()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildLayout() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        screenContainer = FrameLayout(this)
        glView = NP2GLView(this)
        screenContainer.addView(
            glView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        // Compact floating HUD overlay (top-right): FDD1/2 + HDD lamps + keyboard icon button
        hudBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.argb(175, 16, 20, 28))
                cornerRadius = dp(8).toFloat()
            }
        }
        speedHudBadge = TextView(this).apply {
            text = ""
            textSize = 11f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(Color.parseColor("#FCD34D"))
            visibility = View.GONE
            setPadding(dp(2), 0, dp(6), 0)
        }
        driveLampView = DriveLampView(this)
        toggleBottomBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_keyboard)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = UiStrings.t(prefs.uiLanguage, "キーボード", "Keyboard", "键盘")
            setPadding(dp(6), dp(4), dp(6), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2563EB"))
                cornerRadius = dp(6).toFloat()
            }
            setOnClickListener {
                val secId = DualDisplayManager.getSecondaryDisplayId(this@MainActivity)
                if (secId != null && prefs.dualScreenEnabled) {
                    DualDisplayManager.launchKeyboardOnDisplay(this@MainActivity, secId)
                } else {
                    prefs.singleScreenShowKeyboard = !prefs.singleScreenShowKeyboard
                    updateDisplayTopology()
                }
            }
        }
        hudBar.addView(speedHudBadge)
        hudBar.addView(driveLampView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(8)
        })
        hudBar.addView(toggleBottomBtn, LinearLayout.LayoutParams(dp(34), dp(28)))

        val hudLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        ).apply {
            topMargin = dp(6)
            marginEnd = dp(8)
        }
        screenContainer.addView(hudBar, hudLp)

        // Bottom pane (only shown on single-screen devices or when dual-screen is off)
        bottomPane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#14171D"))
            visibility = View.GONE
        }

        rootLayout.addView(
            screenContainer,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        rootLayout.addView(
            bottomPane,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        setContentView(rootLayout)
    }

    private fun ensureSingleBottomContent() {
        if (singleKeyboardView != null) return

        val tabStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#0F1218"))
            setPadding(dp(6), dp(3), dp(6), dp(3))
        }

        val kbView = PC98KeyboardView(this).apply {
            hapticEnabled = prefs.hapticFeedback
            stickyModifiersEnabled = prefs.stickyModifiers
        }
        val tpView = PC98TouchpadView(this)
        val deck = ControlDeckView(this).apply {
            callbacks = object : ControlDeckView.HostCallbacks {
                override fun onPickRomFolder() = romFolderPicker.launch(EmulatorController.getBiosFolderInitialUri(this@MainActivity))
                override fun onPickFddFile(drive: Int) {
                    pendingPickType = 0
                    pendingPickSlot = drive
                    mediaPicker.launch(EmulatorController.OpenDocRequest(arrayOf("*/*"), EmulatorController.getLastRomFolderInitialUri(this@MainActivity)))
                }
                override fun onPickHddFile(slot: Int) {
                    pendingPickType = 1
                    pendingPickSlot = slot
                    mediaPicker.launch(EmulatorController.OpenDocRequest(arrayOf("*/*"), EmulatorController.getLastRomFolderInitialUri(this@MainActivity)))
                }
                override fun onPickCdFile() {
                    pendingPickType = 2
                    pendingPickSlot = 0
                    mediaPicker.launch(EmulatorController.OpenDocRequest(arrayOf("*/*"), EmulatorController.getLastRomFolderInitialUri(this@MainActivity)))
                }
                override fun onCreateUserDisk() {
                    userDiskFolderPicker.launch(EmulatorController.getFdd1InitialFolderUri(this@MainActivity))
                }
                override fun onPickStateSaveFolder() {
                    stateSaveFolderPicker.launch(EmulatorController.getStateFolderInitialUri(this@MainActivity))
                }
                override fun onSwapDisplays() {
                    prefs.swapDisplays = !prefs.swapDisplays
                    DualDisplayManager.relaunchForSwap(this@MainActivity, prefs.swapDisplays)
                }
            }
        }
        singleKeyboardView = kbView
        singleTouchpadView = tpView
        singleControlDeck = deck

        fun selectTab(tab: Int) {
            prefs.bottomTab = tab
            when (tab) {
                0 -> {
                    kbView.visibility = View.VISIBLE
                    tpView.visibility = View.GONE
                    deck.visibility = View.GONE
                    EmulatorController.setTouchpadMouseActive(false)
                }
                1 -> {
                    kbView.visibility = View.GONE
                    tpView.visibility = View.VISIBLE
                    deck.visibility = View.GONE
                    EmulatorController.setTouchpadMouseActive(true)
                }
                else -> {
                    kbView.visibility = View.GONE
                    tpView.visibility = View.GONE
                    deck.visibility = View.VISIBLE
                    EmulatorController.setTouchpadMouseActive(false)
                    deck.refreshState()
                }
            }
            for ((idx, btn) in singleTabButtons.withIndex()) {
                ButtonTheme.apply(btn, ButtonTheme.Role.EXCLUSIVE, idx == tab, resources.displayMetrics.density)
            }
        }

        singleTabButtons.clear()
        val lang = prefs.uiLanguage
        val tabs = listOf(
            0 to UiStrings.t(lang, "キーボード", "Keyboard", "键盘"),
            1 to UiStrings.t(lang, "タッチパッド", "Touchpad", "触控板"),
            2 to UiStrings.t(lang, "DISK・設定", "DISK / Settings", "磁盘 / 设置")
        )
        for ((idx, label) in tabs) {
            val b = Button(this).apply {
                text = label
                textSize = 11f
                isAllCaps = false
                setTextColor(Color.WHITE)
                minHeight = dp(30)
                minimumHeight = dp(30)
                setPadding(dp(8), dp(2), dp(8), dp(2))
                setOnClickListener { selectTab(idx) }
            }
            ButtonTheme.apply(b, ButtonTheme.Role.EXCLUSIVE, idx == prefs.bottomTab, resources.displayMetrics.density)
            singleTabButtons.add(b)
            tabStrip.addView(b, LinearLayout.LayoutParams(0, dp(30), 1f).apply { marginEnd = dp(4) })
        }

        bottomPane.addView(tabStrip, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36)))
        val contentFrame = FrameLayout(this)
        contentFrame.addView(kbView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        contentFrame.addView(tpView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        contentFrame.addView(deck, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        bottomPane.addView(contentFrame, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        selectTab(prefs.bottomTab)
    }

    private fun updateDisplayTopology() {
        val secId = DualDisplayManager.getSecondaryDisplayId(this)
        if (secId != null && prefs.dualScreenEnabled) {
            bottomPane.visibility = View.GONE
            (screenContainer.layoutParams as LinearLayout.LayoutParams).weight = 1f
            screenContainer.requestLayout()

            if (launchedDualDisplayId != secId || DualDisplayManager.keyboardAutoHiddenByMain) {
                launchedDualDisplayId = secId
                DualDisplayManager.launchKeyboardOnDisplay(this, secId)
            }
        } else {
            launchedDualDisplayId = null
            if (prefs.singleScreenShowKeyboard) {
                ensureSingleBottomContent()
                bottomPane.visibility = View.VISIBLE
                (screenContainer.layoutParams as LinearLayout.LayoutParams).weight = 1.15f
                (bottomPane.layoutParams as LinearLayout.LayoutParams).weight = 1.0f
            } else {
                bottomPane.visibility = View.GONE
                (screenContainer.layoutParams as LinearLayout.LayoutParams).weight = 1f
            }
            rootLayout.requestLayout()
        }
    }

    override fun onEmulatorStateChanged() {
        uiHandler.post {
            val lang = prefs.uiLanguage
            if (singleTabButtons.size >= 3) {
                singleTabButtons[0].text = UiStrings.t(lang, "キーボード", "Keyboard", "键盘")
                singleTabButtons[1].text = UiStrings.t(lang, "タッチパッド", "Touchpad", "触控板")
                singleTabButtons[2].text = UiStrings.t(lang, "DISK・設定", "DISK / Settings", "磁盘 / 设置")
            }
            toggleBottomBtn.contentDescription = UiStrings.t(lang, "キーボード", "Keyboard", "键盘")
            singleTouchpadView?.invalidate()
            singleControlDeck?.refreshState()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableImmersiveMode()
            EmulatorController.ensureAudioRunning(this)
        }
    }

    override fun onStart() {
        super.onStart()
        EmulatorController.addListener(this)
        EmulatorController.onMainActivityStarted(this)
        glView.onResume()
        uiHandler.post(statusPoller)
        updateDisplayTopology()
        singleControlDeck?.refreshState()
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
        EmulatorController.ensureAudioRunning(this)
    }

    override fun onStop() {
        uiHandler.removeCallbacks(statusPoller)
        glView.onPause()
        EmulatorController.removeListener(this)
        if (!isChangingConfigurations && !DualDisplayManager.isSwappingDisplays) {
            EmulatorController.onMainActivityStopped()
            DualDisplayManager.moveKeyboardToBackgroundIfVisible()
        }
        super.onStop()
    }

    override fun onDestroy() {
        DualDisplayManager.unregisterListener()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (EmulatorController.handleKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (EmulatorController.handleMotionEvent(ev)) return true
        return super.dispatchGenericMotionEvent(ev)
    }

    private fun enableImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { ctrl ->
                ctrl.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                ctrl.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        }
    }
}
