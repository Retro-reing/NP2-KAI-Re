package com.np2kai.android

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContract
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.InflaterInputStream

object EmulatorController {

    data class FilterInfo(
        val id: Int,
        val name: String,
        val shortDesc: String
    )

    val FILTERS = listOf(
        FilterInfo(NP2Native.FILTER_NEAREST, "Nearest (原寸ドット)", "補間なしのくっきりドット表示"),
        FilterInfo(NP2Native.FILTER_SHARP_BILINEAR, "Sharp Bilinear", "整数プリスケールで滲み最小の鮮明表示"),
        FilterInfo(NP2Native.FILTER_SUPER_XBR, "Super-xBR 2-Pass (高解像度化)", "2パス斜め補間+輪郭強調で滑らか高精細化"),
        FilterInfo(NP2Native.FILTER_XBR_LV2, "xBR-lv2 (高解像度化)", "5x5近傍エッジ検出の高解像度スケーリング"),
        FilterInfo(NP2Native.FILTER_SCALE2X, "Scale2x / EPX", "ドット絵向け2倍エッジ補間"),
        FilterInfo(NP2Native.FILTER_JINC2_SHARPER, "Jinc2-Sharper", "高品質Windowed-Sinc補間 (漢字・CG向け)"),
        FilterInfo(NP2Native.FILTER_CRT_GAMMA, "PC-98 CRT (ガンマ補正)", "EOTF/OETFガンマ補正付きシャープCRT"),
        FilterInfo(NP2Native.FILTER_CRT_LOTTES, "CRT-Lottes", "ガウシアン走査線+アパーチャグリル+湾曲"),
        FilterInfo(NP2Native.FILTER_CRT_EASYMODE, "CRT-Easymode", "文字が読みやすいPCモニタ風シャープCRT"),
        FilterInfo(NP2Native.FILTER_LCD_GRID, "LCD-Grid", "携帯機風RGBサブピクセル格子")
    )

    data class MediaInfo(
        val path: String? = null,
        val fileName: String = ""
    )

    interface StateListener {
        fun onEmulatorStateChanged()
    }

    private val listeners = CopyOnWriteArrayList<StateListener>()
    private var appContext: Context? = null
    private lateinit var prefs: AppPrefs

    @Volatile var isCoreInitialized: Boolean = false
        private set
    @Volatile var isPaused: Boolean = false
        private set
    @Volatile var speedMode: Int = NP2Native.SPEED_NORMAL
        private set
    val isFf2xBgm: Boolean
        get() = speedMode == NP2Native.SPEED_FF_2X_BGM
    val isSkipMax: Boolean
        get() = speedMode == NP2Native.SPEED_SKIP_MAX
    val isFastForward: Boolean
        get() = speedMode != NP2Native.SPEED_NORMAL
    @Volatile var lastError: String? = null
        private set

    @Volatile var isMainScreenActive: Boolean = false
        private set
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioFocusRequest: AudioFocusRequest? = null

    private val fddDrives = Array(2) { MediaInfo() }
    private val hddDrives = Array(2) { MediaInfo() }
    var cdMedia = MediaInfo()
        private set

    @Volatile var fdd1SourceUri: Uri? = null
    @Volatile var lastMediaSourceUri: Uri? = null
    @Volatile var isMouseActive: Boolean = false
        private set

    private var cachedSlotCacheKey: String? = null
    private var cachedExistingSlots: Set<Int> = emptySet()

    // Gamepad state bits
    private var padDirDpad = 0
    private var padDirAxis = 0
    private var padButtons = 0

    // Keyboard-mapped gamepad state
    private var gpUp = false
    private var gpDown = false
    private var gpLeft = false
    private var gpRight = false
    private var gpBtnA = false
    private var gpBtnB = false
    private var gpBtnX = false
    private var gpBtnY = false

    data class OpenDocRequest(
        val mimeTypes: Array<String> = arrayOf("*/*"),
        val initialUri: Uri? = null
    )

    class OpenDocumentWithInitialUri : ActivityResultContract<OpenDocRequest, Uri?>() {
        override fun createIntent(context: Context, input: OpenDocRequest): Intent {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = if (input.mimeTypes.size == 1) input.mimeTypes[0] else "*/*"
                if (input.mimeTypes.size > 1) {
                    putExtra(Intent.EXTRA_MIME_TYPES, input.mimeTypes)
                }
                if (input.initialUri != null) {
                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, input.initialUri)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            return intent
        }

        override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
            return if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
        }
    }

    private const val UD_FONT_DATA_SIZE = 0x84000
    private const val UD_FONT_MASK_SIZE = 0x2100
    private const val UD_FONT_RAW_SIZE = UD_FONT_DATA_SIZE + UD_FONT_MASK_SIZE // 549,120 bytes
    private const val PATH_HINTS_FILE_NAME = "np2kai_re_paths.json"

    fun ensureInit(context: Context): Boolean {
        if (appContext == null) {
            appContext = context.applicationContext
            prefs = AppPrefs(appContext!!)
        }
        pushShaderParams()

        if (isCoreInitialized) {
            return true
        }

        val ctx = appContext!!
        tryRestorePathHintsFromPersistedTrees(ctx)

        val romDir = getRomDir(ctx)
        if (!hasAnyRomFiles(romDir)) {
            val savedBiosTree = prefs.biosFolderTreeUri
            if (!savedBiosTree.isNullOrEmpty()) {
                try {
                    importRomFolder(ctx, Uri.parse(savedBiosTree), silent = true)
                } catch (_: Exception) {
                }
            }
        }

        NP2Native.nativeSetRomDir(romDir.absolutePath)
        applyAudioConfig()

        requestGameAudioFocus(ctx)
        val ok = NP2Native.nativeInit(romDir.absolutePath)
        isCoreInitialized = ok
        if (ok) {
            lastError = null
            applyMachineConfig()
            applyFontSource(ctx, notify = false)
        } else {
            val lang = prefs.uiLanguage
            lastError = UiStrings.t(
                lang,
                "NP2kaiコアの初期化に失敗しました",
                "Failed to initialize NP2kai core",
                "NP2kai 核心初始化失败"
            )
        }
        notifyListeners()
        return ok
    }

    fun getEffectiveFontSource(context: Context): Int {
        val p = getPrefs(context)
        if (p.isFontSourceUserSet) {
            return p.fontSource
        }
        val mask = getRomStatusMask()
        val hasBios = (mask and NP2Native.ROM_BIOS) != 0
        val hasFont = (mask and NP2Native.ROM_FONT) != 0
        return if (hasBios && hasFont) NP2Native.FONT_SOURCE_BIOS else NP2Native.FONT_SOURCE_BIZUD
    }

    private fun ensureUdFontExtracted(context: Context): File? {
        return try {
            val fontDir = File(context.applicationContext.filesDir, "fonts")
            if (!fontDir.exists()) fontDir.mkdirs()
            for (legacyName in arrayOf("bizud_font.bmp", "bizud_font_v2.bmp", "bizud_font_v3.bmp", "pc98_bizud_font_v1.bin")) {
                val legacyFile = File(fontDir, legacyName)
                if (legacyFile.exists()) legacyFile.delete()
            }
            val outFile = File(fontDir, "pc98_bizud_font_v2.bin")
            if (outFile.exists() && outFile.length() == UD_FONT_RAW_SIZE.toLong()) {
                return outFile
            }
            val tmpFile = File(fontDir, "pc98_bizud_font_v2.bin.tmp")
            context.applicationContext.assets.open("fonts/pc98_bizud_font.zbin").use { raw ->
                val hdr = ByteArray(16)
                var read = 0
                while (read < hdr.size) {
                    val r = raw.read(hdr, read, hdr.size - read)
                    if (r <= 0) return null
                    read += r
                }
                val magic = String(hdr, 0, 8, Charsets.US_ASCII)
                val dataLen = readLeUint32(hdr, 8).toInt()
                val maskLen = readLeUint32(hdr, 12).toInt()
                if (magic != "PC98UD01" || dataLen != UD_FONT_DATA_SIZE || maskLen != UD_FONT_MASK_SIZE) {
                    return null
                }
                InflaterInputStream(raw).use { zin ->
                    FileOutputStream(tmpFile).use { out ->
                        zin.copyTo(out)
                        out.flush()
                    }
                }
            }
            if (tmpFile.length() != UD_FONT_RAW_SIZE.toLong()) {
                tmpFile.delete()
                return null
            }
            if (outFile.exists()) outFile.delete()
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            outFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun applyFontSource(context: Context, notify: Boolean = true) {
        val effective = getEffectiveFontSource(context)
        if (effective == NP2Native.FONT_SOURCE_BIZUD) {
            val file = ensureUdFontExtracted(context)
            if (file != null) {
                NP2Native.nativeSetUdFontConfig(true, file.absolutePath)
            } else {
                NP2Native.nativeSetUdFontConfig(false, "")
            }
        } else {
            NP2Native.nativeSetUdFontConfig(false, "")
        }
        if (notify) {
            notifyListeners()
        }
    }

    fun applyAudioConfig() {
        if (!::prefs.isInitialized) return
        NP2Native.nativeSetAudioConfig(prefs.warmLpf, prefs.monoAudio)
    }

    fun getPrefs(context: Context): AppPrefs {
        if (appContext == null) {
            appContext = context.applicationContext
            prefs = AppPrefs(appContext!!)
        }
        return prefs
    }

    fun getRomDir(context: Context): File {
        val ext = context.getExternalFilesDir("roms")
        val dir = ext ?: File(context.filesDir, "roms")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getDisksDir(context: Context): File {
        val ext = context.getExternalFilesDir("disks")
        val dir = ext ?: File(context.filesDir, "disks")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getSnapshotsDir(context: Context): File {
        val ext = context.getExternalFilesDir("snapshots")
        val dir = ext ?: File(context.filesDir, "snapshots")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getRomStatusMask(): Int {
        return NP2Native.nativeGetRomStatus()
    }

    fun onMainActivityStarted(context: Context) {
        ensureInit(context)
        isMainScreenActive = true
        requestGameAudioFocus(context)
        if (isCoreInitialized && !isPaused) {
            NP2Native.nativeSetPaused(false)
            NP2Native.nativeEnsureAudioActive()
        }
    }

    fun onMainActivityStopped() {
        isMainScreenActive = false
        if (isCoreInitialized) {
            NP2Native.nativeSetPaused(true)
            NP2Native.nativeClearKeys(NP2Native.KEY_SRC_TOUCH)
            NP2Native.nativeClearKeys(NP2Native.KEY_SRC_HARDWARE)
        }
    }

    fun onKeyboardActivityStarted(context: Context) {
        ensureInit(context)
        ensureAudioRunning(context)
    }

    fun onKeyboardActivityStopped(context: Context) {
        if (isCoreInitialized) {
            NP2Native.nativeClearKeys(NP2Native.KEY_SRC_TOUCH)
        }
        setTouchpadMouseActive(false)
        onSecondaryClosed(context)
    }

    fun onSecondaryClosed(context: Context) {
        val appCtx = context.applicationContext
        if (isMainScreenActive && isCoreInitialized && !isPaused) {
            ensureAudioRunning(appCtx)
            mainHandler.postDelayed({ ensureAudioRunning(appCtx) }, 120L)
            mainHandler.postDelayed({ ensureAudioRunning(appCtx) }, 400L)
        }
    }

    fun ensureAudioRunning(context: Context) {
        if (!isMainScreenActive || !isCoreInitialized || isPaused) return
        requestGameAudioFocus(context)
        NP2Native.nativeEnsureAudioActive()
    }

    fun reopenAudioAfterSwap(context: Context) {
        if (!isCoreInitialized || isPaused) return
        requestGameAudioFocus(context)
        NP2Native.nativeReopenAudio()
    }

    private fun requestGameAudioFocus(context: Context) {
        try {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (audioFocusRequest == null) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener { focusChange ->
                        if (focusChange == AudioManager.AUDIOFOCUS_GAIN ||
                            focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
                        ) {
                            if (isMainScreenActive && isCoreInitialized && !isPaused) {
                                mainHandler.post {
                                    appContext?.let { ctx ->
                                        audioFocusRequest?.let { req ->
                                            val audioMgr = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                            audioMgr.requestAudioFocus(req)
                                        }
                                    }
                                    NP2Native.nativeEnsureAudioActive()
                                }
                            }
                        }
                    }
                    .build()
            }
            audioFocusRequest?.let { am.requestAudioFocus(it) }
        } catch (_: Exception) {
        }
    }

    fun setTouchpadMouseActive(active: Boolean) {
        if (isMouseActive != active) {
            isMouseActive = active
            if (isCoreInitialized) {
                NP2Native.nativeSetMouseEnabled(active)
            }
        }
    }

    fun shutdown() {
        if (isCoreInitialized) {
            NP2Native.nativeShutdown()
            isCoreInitialized = false
        }
    }

    fun reset() {
        if (isCoreInitialized) {
            NP2Native.nativeReset()
            notifyListeners()
        }
    }

    fun togglePause(): Boolean {
        isPaused = !isPaused
        if (isCoreInitialized) {
            NP2Native.nativeSetPaused(isPaused)
        }
        notifyListeners()
        return isPaused
    }

    fun setSpeedMode(mode: Int) {
        val next = when (mode) {
            NP2Native.SPEED_FF_2X_BGM, NP2Native.SPEED_SKIP_MAX -> mode
            else -> NP2Native.SPEED_NORMAL
        }
        speedMode = next
        if (isCoreInitialized) {
            NP2Native.nativeSetSpeedMode(next)
        }
        notifyListeners()
    }

    fun toggleFf2xBgm(): Boolean {
        val next = if (speedMode == NP2Native.SPEED_FF_2X_BGM) NP2Native.SPEED_NORMAL else NP2Native.SPEED_FF_2X_BGM
        setSpeedMode(next)
        return isFf2xBgm
    }

    fun toggleSkipMax(): Boolean {
        val next = if (speedMode == NP2Native.SPEED_SKIP_MAX) NP2Native.SPEED_NORMAL else NP2Native.SPEED_SKIP_MAX
        setSpeedMode(next)
        return isSkipMax
    }

    fun toggleFastForward(): Boolean {
        return toggleFf2xBgm()
    }

    fun getActualSpeedLabel(): String {
        return when (speedMode) {
            NP2Native.SPEED_FF_2X_BGM -> {
                val x100 = if (isCoreInitialized) NP2Native.nativeGetActualSpeedX100() else 200
                String.format(java.util.Locale.US, "FF %.1fx", x100 / 100.0)
            }
            NP2Native.SPEED_SKIP_MAX -> {
                val x100 = if (isCoreInitialized) NP2Native.nativeGetActualSpeedX100() else 0
                String.format(java.util.Locale.US, "SKIP %.1fx", x100 / 100.0)
            }
            else -> ""
        }
    }

    fun applyMachineConfig() {
        if (!::prefs.isInitialized || !isCoreInitialized) return
        NP2Native.nativeSetMachineConfig(
            prefs.cpuMultiple,
            prefs.soundBoardId,
            prefs.modelId,
            prefs.pegcEnabled,
            prefs.gdc5MHz,
            prefs.extMemMb
        )
        notifyListeners()
    }

    fun pushShaderParams() {
        if (!::prefs.isInitialized) return
        val effectiveScanline = if (prefs.scanlineEnabled) prefs.scanlineStrength else 0.0f
        NP2Native.nativeSetShaderParams(
            prefs.filterId,
            prefs.aspectMode,
            effectiveScanline,
            prefs.vignetteStrength,
            prefs.aberrationPx,
            prefs.curvatureAmount,
            prefs.sharpness,
            prefs.maskStrength,
            prefs.smoothstepEnabled,
            400f
        )
    }

    fun getFddInfo(drive: Int): MediaInfo = fddDrives.getOrElse(drive) { MediaInfo() }
    fun getHddInfo(slot: Int): MediaInfo = hddDrives.getOrElse(slot) { MediaInfo() }

    private fun readLeUint32(buf: ByteArray, offset: Int): Long {
        return (buf[offset].toLong() and 0xFFL) or
            ((buf[offset + 1].toLong() and 0xFFL) shl 8) or
            ((buf[offset + 2].toLong() and 0xFFL) shl 16) or
            ((buf[offset + 3].toLong() and 0xFFL) shl 24)
    }

    private fun writeConvertedFddCopy(src: File, skipBytes: Int, targetExt: String): File {
        val base = src.nameWithoutExtension
        val dst = File(src.parentFile, "${base}_conv.$targetExt")
        FileInputStream(src).use { input ->
            var remainingSkip = skipBytes.toLong()
            while (remainingSkip > 0) {
                val skipped = input.skip(remainingSkip)
                if (skipped <= 0) break
                remainingSkip -= skipped
            }
            FileOutputStream(dst).use { output ->
                val buf = ByteArray(65536)
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    output.write(buf, 0, r)
                }
            }
        }
        return dst
    }

    private fun prepareFddImageForMount(file: File): File {
        val ext = file.extension.lowercase()
        if (ext != "fim" && ext != "fix") {
            return file
        }
        val size = file.length()
        if (size <= 0L) return file

        // Standard sizes already handled directly by NP2kai fdd_set_xdf (including 256-byte header 2HD)
        val nativeXdfSizes = longArrayOf(
            1_261_568L, // 2HD 8sec
            1_228_800L, // 2HC 15sec
            1_474_560L, // 1.44MB
            1_720_320L, // DMF
            1_025_024L, // 2HD 26sec x 256
            1_419_264L, // 2HD 9sec
            655_360L,   // 2DD 8sec
            737_280L,   // 2DD 9sec
            1_261_824L, // 256 + 1,261,568 (FIM/DIP)
            1_025_280L  // 256 + 1,025,024 (FIM)
        )
        if (nativeXdfSizes.contains(size)) {
            return file
        }

        return try {
            val hdr = ByteArray(minOf(size, 688L).toInt())
            FileInputStream(file).use { input ->
                var off = 0
                while (off < hdr.size) {
                    val r = input.read(hdr, off, hdr.size - off)
                    if (r <= 0) break
                    off += r
                }
            }

            // 1. Check 256-byte headered raw image variants beyond NP2kai's 2 default FIM sizes
            val rawWithout256 = size - 256L
            val otherRawSizes = longArrayOf(
                1_228_800L, 1_474_560L, 1_720_320L, 1_419_264L,
                655_360L, 737_280L, 1_021_952L
            )
            if (rawWithout256 > 0L && otherRawSizes.contains(rawWithout256)) {
                return writeConvertedFddCopy(file, 256, "xdf")
            }

            // 2. Check DCP/DCU-structured header stored under .fim/.fix extension
            if (hdr.size >= 162) {
                val mediaType = hdr[0].toInt() and 0xFF
                val supportedDcpTypes = intArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x08, 0x11, 0x19, 0x21)
                val allTrackFlg = hdr[161].toInt() and 0xFF
                val validTrackMap = (1..160).all { (hdr[it].toInt() and 0xFF) <= 1 }
                if (supportedDcpTypes.contains(mediaType) && validTrackMap && (allTrackFlg == 0 || allTrackFlg == 1)) {
                    return writeConvertedFddCopy(file, 0, "dcp")
                }
            }

            // 3. Check FDI-structured header stored under .fim/.fix extension
            if (hdr.size >= 32) {
                val magicZero = readLeUint32(hdr, 0)
                val hdrSize = readLeUint32(hdr, 8)
                val secSize = readLeUint32(hdr, 16)
                val sectors = readLeUint32(hdr, 20)
                val surfaces = readLeUint32(hdr, 24)
                val cylinders = readLeUint32(hdr, 28)
                if (magicZero == 0L && hdrSize in 32L..size &&
                    secSize in 128L..4096L && sectors in 1L..255L &&
                    surfaces == 2L && cylinders in 1L..127L &&
                    hdrSize + secSize * sectors * surfaces * cylinders == size
                ) {
                    return writeConvertedFddCopy(file, 0, "fdi")
                }
            }

            // 4. Check D88-structured header stored under .fim/.fix extension
            if (hdr.size >= 688) {
                val diskType = hdr[27].toInt() and 0xFF
                val diskSize = readLeUint32(hdr, 28)
                if (diskSize == size && diskType in intArrayOf(0x00, 0x10, 0x20, 0x30)) {
                    return writeConvertedFddCopy(file, 0, "d88")
                }
            }

            file
        } catch (e: Exception) {
            e.printStackTrace()
            file
        }
    }

    fun mountFdd(drive: Int, path: String, readOnly: Boolean = false): Boolean {
        if (!isCoreInitialized || drive !in 0..1) return false
        val origFile = File(path)
        val mountFile = prepareFddImageForMount(origFile)
        val ok = NP2Native.nativeMountFdd(drive, mountFile.absolutePath, readOnly)
        if (ok) {
            fddDrives[drive] = MediaInfo(path = mountFile.absolutePath, fileName = origFile.name)
            invalidateSnapshotSlotCache()
            notifyListeners()
        } else {
            appContext?.let { ctx ->
                val lang = getPrefs(ctx).uiLanguage
                mainHandler.post {
                    Toast.makeText(
                        ctx,
                        UiStrings.t(
                            lang,
                            "ディスクの読み込みに失敗しました（未対応形式または破損）",
                            "Failed to load disk image (unsupported or corrupted)",
                            "磁盘镜像读取失败（不支持的格式或文件已损坏）"
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
        return ok
    }

    fun unmountFdd(drive: Int) {
        if (drive !in 0..1) return
        if (isCoreInitialized) {
            NP2Native.nativeUnmountFdd(drive)
        }
        fddDrives[drive] = MediaInfo()
        invalidateSnapshotSlotCache()
        notifyListeners()
    }

    fun mountHdd(slot: Int, path: String): Boolean {
        if (!isCoreInitialized || slot !in 0..1) return false
        val ok = NP2Native.nativeMountHdd(slot, path)
        if (ok) {
            hddDrives[slot] = MediaInfo(path = path, fileName = File(path).name)
            invalidateSnapshotSlotCache()
            notifyListeners()
        }
        return ok
    }

    fun unmountHdd(slot: Int) {
        if (slot !in 0..1) return
        if (isCoreInitialized) {
            NP2Native.nativeUnmountHdd(slot)
        }
        hddDrives[slot] = MediaInfo()
        invalidateSnapshotSlotCache()
        notifyListeners()
    }

    fun mountCd(path: String): Boolean {
        if (!isCoreInitialized) return false
        val ok = NP2Native.nativeMountCd(path)
        if (ok) {
            cdMedia = MediaInfo(path = path, fileName = File(path).name)
            invalidateSnapshotSlotCache()
            notifyListeners()
        }
        return ok
    }

    fun unmountCd() {
        if (isCoreInitialized) {
            NP2Native.nativeUnmountCd()
        }
        cdMedia = MediaInfo()
        invalidateSnapshotSlotCache()
        notifyListeners()
    }

    fun invalidateSnapshotSlotCache() {
        cachedSlotCacheKey = null
        cachedExistingSlots = emptySet()
    }

    private fun findActiveMediaBaseName(): String? {
        val candidates = listOf(hddDrives[0], fddDrives[0], cdMedia, hddDrives[1], fddDrives[1])
        for (m in candidates) {
            if (m.path != null && m.fileName.isNotBlank()) {
                val base = m.fileName.substringBeforeLast('.')
                return if (base.isNotBlank()) base else m.fileName
            }
        }
        return null
    }

    fun getActiveRomDisplayName(): String {
        val lang = if (::prefs.isInitialized) prefs.uiLanguage else UiStrings.LANG_JA
        return findActiveMediaBaseName() ?: UiStrings.t(lang, "(ROM未読込・標準)", "(None / Default)", "(未加载 / 默认)")
    }

    fun getActiveRomKey(): String {
        val base = findActiveMediaBaseName() ?: return "default"
        val sanitized = base
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .trim()
            .trimEnd('.')
            .take(64)
        return if (sanitized.isNotEmpty()) sanitized else "default"
    }

    fun getSnapshotFileName(slot: Int, romKey: String = getActiveRomKey()): String {
        return "${romKey}_slot${slot}.np2"
    }

    fun getPerRomSnapshotsDir(context: Context, romKey: String = getActiveRomKey()): File {
        val dir = File(getSnapshotsDir(context), romKey)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun setStateSaveFolder(context: Context, treeUri: Uri): Boolean {
        return try {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val docDir = DocumentFile.fromTreeUri(context, treeUri)
            if (docDir == null || !docDir.canWrite()) {
                return false
            }
            getPrefs(context).stateSaveTreeUri = treeUri.toString()
            persistPathHintsToExternal(context)
            invalidateSnapshotSlotCache()
            notifyListeners()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun clearStateSaveFolder(context: Context) {
        getPrefs(context).stateSaveTreeUri = null
        invalidateSnapshotSlotCache()
        notifyListeners()
    }

    fun hasCustomStateSaveFolder(context: Context): Boolean {
        return !getPrefs(context).stateSaveTreeUri.isNullOrEmpty()
    }

    fun getStateSaveLocationDisplay(context: Context): String {
        val uriStr = getPrefs(context).stateSaveTreeUri
        if (!uriStr.isNullOrEmpty()) {
            return describeTreeUri(context, Uri.parse(uriStr))
        }
        return getPerRomSnapshotsDir(context).absolutePath
    }

    private fun toInitialDocumentUri(uri: Uri?): Uri? {
        val target = uri ?: return null
        return try {
            if (DocumentsContract.isTreeUri(target)) {
                val treeDocId = DocumentsContract.getTreeDocumentId(target)
                DocumentsContract.buildDocumentUri(target.authority, treeDocId)
            } else {
                target
            }
        } catch (_: Exception) {
            target
        }
    }

    fun getStateFolderInitialUri(context: Context? = appContext): Uri? {
        val p = context?.let { getPrefs(it) }
        val raw = resolveParentFolderUri(lastMediaSourceUri ?: fdd1SourceUri)
            ?: p?.stateSaveTreeUri?.let { Uri.parse(it) }
            ?: p?.lastMediaFolderUri?.let { Uri.parse(it) }
            ?: p?.fdd1FolderUri?.let { Uri.parse(it) }
        return toInitialDocumentUri(raw)
    }

    fun getBiosFolderInitialUri(context: Context? = appContext): Uri? {
        val p = context?.let { getPrefs(it) }
        val raw = p?.biosFolderTreeUri?.let { Uri.parse(it) }
            ?: p?.lastMediaFolderUri?.let { Uri.parse(it) }
            ?: resolveParentFolderUri(lastMediaSourceUri ?: fdd1SourceUri)
        return toInitialDocumentUri(raw)
    }

    fun getLastRomFolderInitialUri(context: Context? = appContext): Uri? {
        val p = context?.let { getPrefs(it) }
        val raw = resolveParentFolderUri(lastMediaSourceUri ?: fdd1SourceUri)
            ?: p?.lastMediaFolderUri?.let { Uri.parse(it) }
            ?: p?.fdd1FolderUri?.let { Uri.parse(it) }
            ?: p?.stateSaveTreeUri?.let { Uri.parse(it) }
            ?: p?.biosFolderTreeUri?.let { Uri.parse(it) }
        return toInitialDocumentUri(raw)
    }

    fun getBiosFolderDisplay(context: Context): String {
        val uriStr = getPrefs(context).biosFolderTreeUri
        if (!uriStr.isNullOrEmpty()) {
            return describeTreeUri(context, Uri.parse(uriStr))
        }
        return getRomDir(context).absolutePath
    }

    fun recordPickedMediaUri(context: Context, uri: Uri, isFdd1: Boolean) {
        lastMediaSourceUri = uri
        if (isFdd1) {
            fdd1SourceUri = uri
        }
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        }
        val parent = resolveParentFolderUri(uri)?.toString()
        if (!parent.isNullOrEmpty()) {
            val p = getPrefs(context)
            p.lastMediaFolderUri = parent
            if (isFdd1) {
                p.fdd1FolderUri = parent
            }
            persistPathHintsToExternal(context)
        }
    }

    private fun hasAnyRomFiles(dir: File): Boolean {
        val files = dir.listFiles() ?: return false
        return files.any { f ->
            if (!f.isFile || f.length() <= 0L) return@any false
            val lower = f.name.lowercase()
            lower.endsWith(".rom") || lower.endsWith(".bmp") || lower.endsWith(".bin") || lower.endsWith(".wav")
        }
    }

    private fun persistPathHintsToExternal(context: Context) {
        val p = getPrefs(context)
        val json = try {
            JSONObject().apply {
                p.biosFolderTreeUri?.let { put("biosFolderTreeUri", it) }
                p.stateSaveTreeUri?.let { put("stateSaveTreeUri", it) }
                p.lastMediaFolderUri?.let { put("lastMediaFolderUri", it) }
                p.fdd1FolderUri?.let { put("fdd1FolderUri", it) }
            }.toString()
        } catch (_: Exception) {
            return
        }

        val trees = listOfNotNull(p.stateSaveTreeUri, p.biosFolderTreeUri).distinct()
        for (treeStr in trees) {
            try {
                val docDir = DocumentFile.fromTreeUri(context, Uri.parse(treeStr)) ?: continue
                if (!docDir.canWrite()) continue
                val existing = docDir.listFiles().firstOrNull {
                    it.isFile && it.name.equals(PATH_HINTS_FILE_NAME, ignoreCase = true)
                }
                val target = existing ?: docDir.createFile("application/json", PATH_HINTS_FILE_NAME) ?: continue
                context.contentResolver.openOutputStream(target.uri, "wt")?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun tryRestorePathHintsFromPersistedTrees(context: Context) {
        val p = getPrefs(context)
        val trees = listOfNotNull(p.stateSaveTreeUri, p.biosFolderTreeUri).distinct()
        for (treeStr in trees) {
            try {
                val docDir = DocumentFile.fromTreeUri(context, Uri.parse(treeStr)) ?: continue
                val file = docDir.listFiles().firstOrNull {
                    it.isFile && it.name.equals(PATH_HINTS_FILE_NAME, ignoreCase = true)
                } ?: continue
                val raw = context.contentResolver.openInputStream(file.uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: continue
                val obj = JSONObject(raw)
                if (p.biosFolderTreeUri.isNullOrEmpty()) {
                    obj.optString("biosFolderTreeUri").takeIf { it.isNotEmpty() }?.let { p.biosFolderTreeUri = it }
                }
                if (p.stateSaveTreeUri.isNullOrEmpty()) {
                    obj.optString("stateSaveTreeUri").takeIf { it.isNotEmpty() }?.let { p.stateSaveTreeUri = it }
                }
                if (p.lastMediaFolderUri.isNullOrEmpty()) {
                    obj.optString("lastMediaFolderUri").takeIf { it.isNotEmpty() }?.let { p.lastMediaFolderUri = it }
                }
                if (p.fdd1FolderUri.isNullOrEmpty()) {
                    obj.optString("fdd1FolderUri").takeIf { it.isNotEmpty() }?.let { p.fdd1FolderUri = it }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun saveSnapshotSlot(context: Context, slot: Int): Boolean {
        if (!isCoreInitialized) return false
        val romKey = getActiveRomKey()
        val fileName = getSnapshotFileName(slot, romKey)
        val localFile = File(getPerRomSnapshotsDir(context, romKey), fileName)
        val ok = NP2Native.nativeSaveSnapshot(localFile.absolutePath)
        if (!ok) return false

        val treeUriStr = getPrefs(context).stateSaveTreeUri
        if (!treeUriStr.isNullOrEmpty()) {
            val safOk = try {
                val docDir = DocumentFile.fromTreeUri(context, Uri.parse(treeUriStr))
                if (docDir == null || !docDir.canWrite()) {
                    false
                } else {
                    val existing = docDir.listFiles().firstOrNull {
                        it.isFile && it.name.equals(fileName, ignoreCase = true)
                    }
                    var written = false
                    if (existing != null) {
                        try {
                            context.contentResolver.openOutputStream(existing.uri, "wt")?.use { out ->
                                FileInputStream(localFile).use { input -> input.copyTo(out) }
                                out.flush()
                                written = true
                            }
                        } catch (_: Exception) {
                            written = false
                        }
                        if (!written) {
                            existing.delete()
                        }
                    }
                    if (!written) {
                        val created = docDir.createFile("application/octet-stream", fileName)
                        if (created != null) {
                            context.contentResolver.openOutputStream(created.uri)?.use { out ->
                                FileInputStream(localFile).use { input -> input.copyTo(out) }
                                out.flush()
                                written = true
                            }
                        }
                    }
                    written
                }
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
            if (!safOk) {
                invalidateSnapshotSlotCache()
                notifyListeners()
                return false
            }
        }

        invalidateSnapshotSlotCache()
        notifyListeners()
        return true
    }

    fun loadSnapshotSlot(context: Context, slot: Int): Boolean {
        if (!isCoreInitialized) return false
        val romKey = getActiveRomKey()
        val fileName = getSnapshotFileName(slot, romKey)
        val localFile = File(getPerRomSnapshotsDir(context, romKey), fileName)

        val treeUriStr = getPrefs(context).stateSaveTreeUri
        if (!treeUriStr.isNullOrEmpty()) {
            try {
                val docDir = DocumentFile.fromTreeUri(context, Uri.parse(treeUriStr))
                val remote = docDir?.listFiles()?.firstOrNull {
                    it.isFile && it.name.equals(fileName, ignoreCase = true) && it.length() > 0L
                }
                if (remote != null) {
                    context.contentResolver.openInputStream(remote.uri)?.use { input ->
                        FileOutputStream(localFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (!localFile.exists() || localFile.length() <= 0L) return false
        val ok = NP2Native.nativeLoadSnapshot(localFile.absolutePath)
        if (ok) {
            for (d in 0..1) {
                val p = NP2Native.nativeGetFddPath(d)
                fddDrives[d] = if (p.isNotEmpty()) MediaInfo(p, File(p).name) else MediaInfo()
            }
            for (s in 0..1) {
                val p = NP2Native.nativeGetHddPath(s)
                hddDrives[s] = if (p.isNotEmpty()) MediaInfo(p, File(p).name) else MediaInfo()
            }
            invalidateSnapshotSlotCache()
            notifyListeners()
        }
        return ok
    }

    fun hasSnapshotSlot(context: Context, slot: Int): Boolean {
        val romKey = getActiveRomKey()
        val treeUriStr = getPrefs(context).stateSaveTreeUri ?: ""
        val cacheKey = "$treeUriStr|$romKey"
        if (cachedSlotCacheKey != cacheKey) {
            val found = HashSet<Int>()
            val perRomDir = getPerRomSnapshotsDir(context, romKey)
            for (s in 1..6) {
                val f = File(perRomDir, getSnapshotFileName(s, romKey))
                if (f.exists() && f.length() > 0L) {
                    found.add(s)
                }
            }
            if (treeUriStr.isNotEmpty()) {
                try {
                    val docDir = DocumentFile.fromTreeUri(context, Uri.parse(treeUriStr))
                    val children = docDir?.listFiles()
                    if (children != null) {
                        for (s in 1..6) {
                            if (found.contains(s)) continue
                            val target = getSnapshotFileName(s, romKey)
                            if (children.any { it.isFile && it.name.equals(target, ignoreCase = true) && it.length() > 0L }) {
                                found.add(s)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }
            cachedExistingSlots = found
            cachedSlotCacheKey = cacheKey
        }
        return cachedExistingSlots.contains(slot)
    }

    fun importRomFolder(context: Context, treeUri: Uri, silent: Boolean = false): Int {
        if (!silent) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                }
            }
            getPrefs(context).biosFolderTreeUri = treeUri.toString()
            persistPathHintsToExternal(context)
        }
        val docDir = DocumentFile.fromTreeUri(context, treeUri) ?: return 0
        val destDir = getRomDir(context)
        var copied = 0
        for (doc in docDir.listFiles()) {
            if (!doc.isFile) continue
            val name = doc.name ?: continue
            val lower = name.lowercase()
            if (lower.endsWith(".rom") || lower.endsWith(".wav") || lower.endsWith(".bmp") || lower.endsWith(".bin")) {
                val outFile = File(destDir, name)
                try {
                    context.contentResolver.openInputStream(doc.uri)?.use { input ->
                        FileOutputStream(outFile).use { output ->
                            input.copyTo(output)
                            copied++
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
        if (copied > 0) {
            NP2Native.nativeSetRomDir(destDir.absolutePath)
            applyFontSource(context, notify = false)
            if (!silent && isCoreInitialized) {
                NP2Native.nativeReloadRomsAndReset()
            }
            if (!silent) {
                val lang = getPrefs(context).uiLanguage
                mainHandler.post {
                    Toast.makeText(
                        context,
                        UiStrings.t(
                            lang,
                            "${copied}個のROM/FONTを読み込み再起動しました",
                            "Loaded $copied ROM/FONT file(s) and rebooted",
                            "已加载 $copied 个 ROM/FONT 文件并重启"
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            notifyListeners()
        } else if (!silent) {
            val lang = getPrefs(context).uiLanguage
            mainHandler.post {
                Toast.makeText(
                    context,
                    UiStrings.t(
                        lang,
                        "対象のROM/FONTファイルが見つかりませんでした",
                        "No matching ROM/FONT files found",
                        "未找到符合条件的 ROM/FONT 文件"
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        return copied
    }

    private fun resolveParentFolderUri(uri: Uri?): Uri? {
        val target = uri ?: return null
        val ctx = appContext ?: return target
        return try {
            if (target.authority == "com.android.externalstorage.documents" && DocumentsContract.isDocumentUri(ctx, target)) {
                val docId = DocumentsContract.getDocumentId(target)
                val parentDocId = when {
                    docId.contains('/') -> docId.substringBeforeLast('/')
                    docId.contains(':') -> docId.substringBefore(':') + ":"
                    else -> docId
                }
                DocumentsContract.buildDocumentUri(target.authority, parentDocId)
            } else {
                target
            }
        } catch (_: Exception) {
            target
        }
    }

    fun getFdd1InitialFolderUri(context: Context? = appContext): Uri? {
        val p = context?.let { getPrefs(it) }
        val raw = resolveParentFolderUri(fdd1SourceUri)
            ?: p?.fdd1FolderUri?.let { Uri.parse(it) }
            ?: p?.lastMediaFolderUri?.let { Uri.parse(it) }
        return toInitialDocumentUri(raw)
    }

    fun buildFormatted2hdD88Bytes(title: String): ByteArray {
        val headerSize = 688
        val numTracks = 154 // 77 cylinders x 2 heads
        val sectorsPerTrack = 8
        val sectorSize = 1024
        val sectorEntrySize = 16 + sectorSize
        val trackSize = sectorsPerTrack * sectorEntrySize
        val totalSize = headerSize + numTracks * trackSize
        val data = ByteArray(totalSize)

        // D88 header
        val titleBytes = title.toByteArray(Charsets.US_ASCII)
        System.arraycopy(titleBytes, 0, data, 0, minOf(titleBytes.size, 16))
        data[26] = 0x00 // protect = false
        data[27] = 0x20 // disktype = 2HD (0x20)
        // fd_size little-endian
        data[28] = (totalSize and 0xFF).toByte()
        data[29] = ((totalSize ushr 8) and 0xFF).toByte()
        data[30] = ((totalSize ushr 16) and 0xFF).toByte()
        data[31] = ((totalSize ushr 24) and 0xFF).toByte()

        // Track offset table + sector headers
        for (t in 0 until numTracks) {
            val trackOff = headerSize + t * trackSize
            val tblPos = 32 + t * 4
            data[tblPos] = (trackOff and 0xFF).toByte()
            data[tblPos + 1] = ((trackOff ushr 8) and 0xFF).toByte()
            data[tblPos + 2] = ((trackOff ushr 16) and 0xFF).toByte()
            data[tblPos + 3] = ((trackOff ushr 24) and 0xFF).toByte()

            val cyl = t / 2
            val head = t % 2
            for (s in 0 until sectorsPerTrack) {
                val secOff = trackOff + s * sectorEntrySize
                data[secOff + 0] = cyl.toByte()            // C
                data[secOff + 1] = head.toByte()           // H
                data[secOff + 2] = (s + 1).toByte()        // R (1..8)
                data[secOff + 3] = 3                       // N (1024 bytes)
                data[secOff + 4] = sectorsPerTrack.toByte() // nsec low
                data[secOff + 5] = 0                       // nsec high
                data[secOff + 6] = 0x00                    // MFM
                data[secOff + 7] = 0x00                    // normal data mark
                data[secOff + 8] = 0x00                    // status = OK
                data[secOff + 14] = (sectorSize and 0xFF).toByte()
                data[secOff + 15] = ((sectorSize ushr 8) and 0xFF).toByte()
            }
        }

        fun logicalSectorDataOffset(lba: Int): Int {
            val t = lba / sectorsPerTrack
            val s = lba % sectorsPerTrack
            return headerSize + t * trackSize + s * sectorEntrySize + 16
        }

        // LBA 0: PC-98 1.25MB 2HD FAT12 Boot Sector (1024 bytes/sector)
        val bpb = logicalSectorDataOffset(0)
        data[bpb + 0] = 0xEB.toByte()
        data[bpb + 1] = 0x3C.toByte()
        data[bpb + 2] = 0x90.toByte()
        val oem = "NEC 2.0 ".toByteArray(Charsets.US_ASCII)
        System.arraycopy(oem, 0, data, bpb + 3, oem.size)
        // bytesPerSector = 1024 (0x0400)
        data[bpb + 11] = 0x00
        data[bpb + 12] = 0x04
        // sectorsPerCluster = 1
        data[bpb + 13] = 0x01
        // reservedSectors = 1
        data[bpb + 14] = 0x01
        data[bpb + 15] = 0x00
        // numFATs = 2
        data[bpb + 16] = 0x02
        // rootEntries = 192 (0x00C0)
        data[bpb + 17] = 0xC0.toByte()
        data[bpb + 18] = 0x00
        // totalSectors = 1232 (0x04D0)
        data[bpb + 19] = 0xD0.toByte()
        data[bpb + 20] = 0x04
        // mediaDescriptor = 0xFE (2HD 8-sector)
        data[bpb + 21] = 0xFE.toByte()
        // sectorsPerFAT = 2
        data[bpb + 22] = 0x02
        data[bpb + 23] = 0x00
        // sectorsPerTrack = 8
        data[bpb + 24] = 0x08
        data[bpb + 25] = 0x00
        // numHeads = 2
        data[bpb + 26] = 0x02
        data[bpb + 27] = 0x00
        // Extended BPB
        data[bpb + 38] = 0x29
        data[bpb + 39] = 0x98.toByte()
        data[bpb + 40] = 0x21
        val volLabel = "USERDISK   ".toByteArray(Charsets.US_ASCII)
        System.arraycopy(volLabel, 0, data, bpb + 43, volLabel.size)
        val fsType = "FAT12   ".toByteArray(Charsets.US_ASCII)
        System.arraycopy(fsType, 0, data, bpb + 54, fsType.size)
        // Minimal safe HLT loop in case a boot attempt reaches offset 0x3E
        data[bpb + 62] = 0xF4.toByte()
        data[bpb + 63] = 0xEB.toByte()
        data[bpb + 64] = 0xFD.toByte()
        data[bpb + 510] = 0x55
        data[bpb + 511] = 0xAA.toByte()
        data[bpb + 1022] = 0x55
        data[bpb + 1023] = 0xAA.toByte()

        // LBA 1 (FAT1) and LBA 3 (FAT2): media byte FE FF FF
        for (fatSector in intArrayOf(1, 3)) {
            val fOff = logicalSectorDataOffset(fatSector)
            data[fOff + 0] = 0xFE.toByte()
            data[fOff + 1] = 0xFF.toByte()
            data[fOff + 2] = 0xFF.toByte()
        }

        return data
    }

    fun findNextAvailableUserDiskName(docDir: DocumentFile): Pair<String, String> {
        val existing = HashSet<String>()
        for (child in docDir.listFiles()) {
            child.name?.lowercase()?.let { existing.add(it) }
        }
        var n = 1
        while (true) {
            val fileName = "USERDISK$n.d88"
            val diskTitle = "USERDISK$n"
            if (!existing.contains(fileName.lowercase()) && !existing.contains(diskTitle.lowercase())) {
                return fileName to diskTitle
            }
            n++
        }
    }

    fun createFormatted2hdUserDiskInTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        diskTitle: String
    ): DocumentFile? {
        val docDir = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        if (docDir.listFiles().any { it.name.equals(fileName, ignoreCase = true) }) {
            return null
        }
        return try {
            val created = docDir.createFile("application/octet-stream", fileName) ?: return null
            val bytes = buildFormatted2hdD88Bytes(diskTitle)
            context.contentResolver.openOutputStream(created.uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return null
            created
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun describeTreeUri(context: Context, treeUri: Uri): String {
        return try {
            val lang = getPrefs(context).uiLanguage
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            if (docId.startsWith("primary:")) {
                UiStrings.t(lang, "内部ストレージ/", "Internal Storage/", "内部存储/") + docId.removePrefix("primary:")
            } else {
                docId
            }
        } catch (_: Exception) {
            DocumentFile.fromTreeUri(context, treeUri)?.name ?: treeUri.toString()
        }
    }

    fun handleUserDiskFolderPicked(context: Context, treeUri: Uri) {
        val lang = getPrefs(context).uiLanguage
        val docDir = DocumentFile.fromTreeUri(context, treeUri)
        if (docDir == null || !docDir.canWrite()) {
            Toast.makeText(
                context,
                UiStrings.t(lang, "このフォルダには書き込み権限がありません", "No write permission for this folder", "没有该文件夹的写入权限"),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val (fileName, diskTitle) = findNextAvailableUserDiskName(docDir)
        val folderDesc = describeTreeUri(context, treeUri)

        AlertDialog.Builder(context)
            .setTitle(UiStrings.t(lang, "USERDISK作成の確認", "Create USERDISK", "创建 USERDISK 确认"))
            .setMessage(
                UiStrings.t(
                    lang,
                    "このフォルダに${diskTitle}を作成します。よろしいですか？\n\n保存先: $folderDesc\nファイル名: $fileName\n形式: 2HD フォーマット済 (1.25MB)",
                    "Create ${diskTitle} in this folder?\n\nDestination: $folderDesc\nFile name: $fileName\nFormat: Formatted 2HD (1.25MB)",
                    "确定要在此文件夹创建 ${diskTitle} 吗？\n\n保存位置: $folderDesc\n文件名: $fileName\n格式: 已格式化 2HD (1.25MB)"
                )
            )
            .setPositiveButton("Yes") { _, _ ->
                val created = createFormatted2hdUserDiskInTree(context, treeUri, fileName, diskTitle)
                if (created != null) {
                    Toast.makeText(
                        context,
                        UiStrings.t(lang, "$fileName を作成しました", "Created $fileName", "已创建 $fileName"),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        UiStrings.t(
                            lang,
                            "作成に失敗しました（同名ファイルが存在するか書込不可です）",
                            "Failed to create disk image (exists or read-only)",
                            "创建失败（同名文件已存在或目录只读）"
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("No", null)
            .show()
    }

    fun importAndMountMediaAsync(context: Context, uri: Uri, pickType: Int, pickSlot: Int) {
        val appCtx = context.applicationContext
        recordPickedMediaUri(appCtx, uri, pickType == 0 && pickSlot == 0)
        val lang = getPrefs(appCtx).uiLanguage
        Thread({
            val file = importFileToDisks(appCtx, uri)
            mainHandler.post {
                if (file != null) {
                    when (pickType) {
                        0 -> mountFdd(pickSlot, file.absolutePath, false)
                        1 -> mountHdd(pickSlot, file.absolutePath)
                        2 -> mountCd(file.absolutePath)
                    }
                } else {
                    Toast.makeText(
                        appCtx,
                        UiStrings.t(lang, "ファイルの読み込みに失敗しました", "Failed to load media file", "媒体文件读取失败"),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }, "NP2MediaImport").start()
    }

    fun importFileToDisks(context: Context, uri: Uri): File? {
        val name = queryFileName(context, uri) ?: "disk_${System.currentTimeMillis()}.d88"
        val outFile = File(getDisksDir(context), name)
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            outFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    fun addListener(listener: StateListener) {
        listeners.addIfAbsent(listener)
    }

    fun removeListener(listener: StateListener) {
        listeners.remove(listener)
    }

    fun notifyListeners() {
        for (l in listeners) {
            l.onEmulatorStateChanged()
        }
    }

    // Physical Gamepad + USB/Bluetooth Keyboard handling shared across MainActivity & KeyboardActivity
    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (!isCoreInitialized) return false
        val pressed = (event.action == KeyEvent.ACTION_DOWN)
        if (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) {
            return false
        }
        if (event.repeatCount > 0 && pressed) {
            return isGamepadOrMappedKey(event.keyCode)
        }

        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                return handleGamepadKey(event.keyCode, pressed)
            }
        }

        val mapped = PC98KeyMatrix.mapAndroidKeyCode(event.keyCode)
        if (mapped != null) {
            if (mapped.isToggle) {
                if (pressed) {
                    NP2Native.nativeToggleLockKey(mapped.scancode)
                    notifyListeners()
                }
            } else {
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, mapped.scancode, pressed)
            }
            return true
        }
        return false
    }

    private fun isGamepadOrMappedKey(keyCode: Int): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_BUTTON_SELECT -> true
            else -> PC98KeyMatrix.mapAndroidKeyCode(keyCode) != null
        }
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        if (!isCoreInitialized) return false
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD
        ) {
            return false
        }
        if (event.action != MotionEvent.ACTION_MOVE) return false

        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val stickX = event.getAxisValue(MotionEvent.AXIS_X)
        val stickY = event.getAxisValue(MotionEvent.AXIS_Y)

        val ax = if (kotlin.math.abs(hatX) > 0.4f) hatX else stickX
        val ay = if (kotlin.math.abs(hatY) > 0.4f) hatY else stickY

        val up = ay < -0.45f
        val down = ay > 0.45f
        val left = ax < -0.45f
        val right = ax > 0.45f

        var dir = 0
        if (up) dir = dir or 1
        if (down) dir = dir or 2
        if (left) dir = dir or 4
        if (right) dir = dir or 8

        padDirAxis = dir
        syncPadOrMappedKeys(up, down, left, right)
        return true
    }

    private fun handleGamepadKey(keyCode: Int, pressed: Boolean): Boolean {
        val mode = if (::prefs.isInitialized) prefs.gamepadMode else 0
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> {
                padDirDpad = if (pressed) (padDirDpad or 1) else (padDirDpad and 1.inv())
                gpUp = pressed
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                padDirDpad = if (pressed) (padDirDpad or 2) else (padDirDpad and 2.inv())
                gpDown = pressed
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                padDirDpad = if (pressed) (padDirDpad or 4) else (padDirDpad and 4.inv())
                gpLeft = pressed
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                padDirDpad = if (pressed) (padDirDpad or 8) else (padDirDpad and 8.inv())
                gpRight = pressed
            }
            KeyEvent.KEYCODE_BUTTON_A -> {
                padButtons = if (pressed) (padButtons or 1) else (padButtons and 1.inv())
                gpBtnA = pressed
            }
            KeyEvent.KEYCODE_BUTTON_B -> {
                padButtons = if (pressed) (padButtons or 2) else (padButtons and 2.inv())
                gpBtnB = pressed
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                padButtons = if (pressed) (padButtons or 4) else (padButtons and 4.inv())
                gpBtnX = pressed
            }
            KeyEvent.KEYCODE_BUTTON_Y -> {
                padButtons = if (pressed) (padButtons or 8) else (padButtons and 8.inv())
                gpBtnY = pressed
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                if (pressed) toggleFastForward()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x70, pressed) // SHIFT
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START -> {
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x1C, pressed) // RETURN
                return true
            }
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x00, pressed) // ESC
                return true
            }
            else -> return false
        }

        if (mode == 0) {
            NP2Native.nativeSetPadState(padDirDpad or padDirAxis, padButtons)
        } else {
            syncMappedKeysFromState()
        }
        return true
    }

    private fun syncPadOrMappedKeys(axisUp: Boolean, axisDown: Boolean, axisLeft: Boolean, axisRight: Boolean) {
        val mode = if (::prefs.isInitialized) prefs.gamepadMode else 0
        if (mode == 0) {
            NP2Native.nativeSetPadState(padDirDpad or padDirAxis, padButtons)
        } else {
            syncMappedKeysFromState(axisUp, axisDown, axisLeft, axisRight)
        }
    }

    private fun syncMappedKeysFromState(
        axisUp: Boolean = (padDirAxis and 1) != 0,
        axisDown: Boolean = (padDirAxis and 2) != 0,
        axisLeft: Boolean = (padDirAxis and 4) != 0,
        axisRight: Boolean = (padDirAxis and 8) != 0
    ) {
        val mode = if (::prefs.isInitialized) prefs.gamepadMode else 0
        val u = gpUp || axisUp
        val d = gpDown || axisDown
        val l = gpLeft || axisLeft
        val r = gpRight || axisRight

        when (mode) {
            1 -> {
                // Numpad 8/2/4/6 + Z(A) / X(B) / SPACE(X) / RETURN(Y)
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x43, u) // KP_8
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x4B, d) // KP_2
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x46, l) // KP_4
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x48, r) // KP_6
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x29, gpBtnA) // Z
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x2A, gpBtnB) // X
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x34, gpBtnX) // SPACE
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x1C, gpBtnY) // RETURN
            }
            2 -> {
                // Arrow keys + SPACE(A) / RETURN(B) / ESC(X) / SHIFT(Y)
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x3A, u) // Up
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x3D, d) // Down
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x3B, l) // Left
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x3C, r) // Right
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x34, gpBtnA) // SPACE
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x1C, gpBtnB) // RETURN
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x00, gpBtnX) // ESC
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x70, gpBtnY) // SHIFT
            }
            else -> {
                // Numpad 8/2/4/6 + SPACE(A) / RETURN(B) / Z(X) / X(Y)
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x43, u) // KP_8
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x4B, d) // KP_2
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x46, l) // KP_4
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x48, r) // KP_6
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x34, gpBtnA) // SPACE
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x1C, gpBtnB) // RETURN
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x29, gpBtnX) // Z
                NP2Native.nativeSetKey(NP2Native.KEY_SRC_HARDWARE, 0x2A, gpBtnY) // X
            }
        }
    }
}
