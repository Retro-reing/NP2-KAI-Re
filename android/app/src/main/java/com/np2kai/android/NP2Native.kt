package com.np2kai.android

object NP2Native {
    init {
        System.loadLibrary("np2android")
    }

    // Filter IDs (match GLRenderer::FilterId)
    const val FILTER_NEAREST = 0
    const val FILTER_SHARP_BILINEAR = 1
    const val FILTER_SUPER_XBR = 2
    const val FILTER_XBR_LV2 = 3
    const val FILTER_SCALE2X = 4
    const val FILTER_JINC2_SHARPER = 5
    const val FILTER_CRT_GAMMA = 6
    const val FILTER_CRT_LOTTES = 7
    const val FILTER_CRT_EASYMODE = 8
    const val FILTER_LCD_GRID = 9

    // Aspect modes
    const val ASPECT_4_3 = 0
    const val ASPECT_16_10 = 1
    const val ASPECT_INTEGER = 2
    const val ASPECT_STRETCH = 3

    // PC-98 Models
    const val MODEL_PC9821 = 0
    const val MODEL_PC9801 = 1
    const val MODEL_EPSON = 2

    // Sound Boards (match pccore.h SOUNDID_*)
    const val SOUND_NONE = 0x00
    const val SOUND_26K = 0x02
    const val SOUND_86 = 0x04
    const val SOUND_86_WSS = 0x64
    const val SOUND_118 = 0x08
    const val SOUND_SPEAKBOARD = 0x20
    const val SOUND_SB16 = 0x41

    // Font sources
    const val FONT_SOURCE_BIOS = 0
    const val FONT_SOURCE_BIZUD = 1

    // Key sources
    const val KEY_SRC_TOUCH = 0
    const val KEY_SRC_HARDWARE = 1

    // ROM mask bits
    const val ROM_BIOS = 1 shl 0
    const val ROM_FONT = 1 shl 1
    const val ROM_ITF = 1 shl 2
    const val ROM_SOUND = 1 shl 3
    const val ROM_RHYTHM = 1 shl 4

    // Status mask bits
    const val STATUS_FD1_ACTIVE = 1 shl 0
    const val STATUS_FD2_ACTIVE = 1 shl 1
    const val STATUS_HDD_ACTIVE = 1 shl 2
    const val STATUS_FD1_HD = 1 shl 3
    const val STATUS_FD2_HD = 1 shl 4
    const val STATUS_HDD_MOUNTED = 1 shl 5
    const val STATUS_FD1_MOUNTED = 1 shl 6
    const val STATUS_FD2_MOUNTED = 1 shl 7
    const val STATUS_CAPS_LED = 1 shl 8
    const val STATUS_KANA_LED = 1 shl 9
    const val STATUS_PAUSED = 1 shl 10
    const val STATUS_FAST_FORWARD = 1 shl 11
    const val STATUS_SKIP_MODE = 1 shl 12

    // Speed modes (match AndroidCore::SPEED_*)
    const val SPEED_NORMAL = 0
    const val SPEED_FF_2X_BGM = 1
    const val SPEED_SKIP_MAX = 2

    @JvmStatic external fun nativeInit(romDir: String): Boolean
    @JvmStatic external fun nativeSetRomDir(romDir: String)
    @JvmStatic external fun nativeSetUdFontConfig(enabled: Boolean, path: String)
    @JvmStatic external fun nativeSetAudioConfig(warmLpf: Boolean, monoOutput: Boolean)
    @JvmStatic external fun nativeReloadRomsAndReset()
    @JvmStatic external fun nativeShutdown()
    @JvmStatic external fun nativeReset()
    @JvmStatic external fun nativeSetPaused(paused: Boolean)
    @JvmStatic external fun nativeSetFastForward(ff: Boolean)
    @JvmStatic external fun nativeSetSpeedMode(mode: Int)
    @JvmStatic external fun nativeGetActualSpeedX100(): Int

    @JvmStatic external fun nativeMountFdd(drive: Int, path: String, readOnly: Boolean): Boolean
    @JvmStatic external fun nativeUnmountFdd(drive: Int): Boolean
    @JvmStatic external fun nativeMountHdd(slot: Int, path: String): Boolean
    @JvmStatic external fun nativeUnmountHdd(slot: Int): Boolean
    @JvmStatic external fun nativeMountCd(path: String): Boolean
    @JvmStatic external fun nativeUnmountCd(): Boolean
    @JvmStatic external fun nativeGetFddPath(drive: Int): String
    @JvmStatic external fun nativeGetHddPath(slot: Int): String

    @JvmStatic external fun nativeSaveSnapshot(path: String): Boolean
    @JvmStatic external fun nativeLoadSnapshot(path: String): Boolean

    @JvmStatic external fun nativeSetMachineConfig(
        cpuMultiple: Int,
        soundBoardId: Int,
        modelId: Int,
        pegcEnabled: Boolean,
        gdc5MHz: Boolean,
        extMemMb: Int
    )

    @JvmStatic external fun nativeSetKey(source: Int, scancode: Int, pressed: Boolean)
    @JvmStatic external fun nativeToggleLockKey(scancode: Int): Boolean
    @JvmStatic external fun nativeClearKeys(source: Int)
    @JvmStatic external fun nativeSetPadState(direction: Int, button: Int)
    @JvmStatic external fun nativeSetMouseEnabled(enabled: Boolean)
    @JvmStatic external fun nativeAddMouseDelta(dx: Int, dy: Int)
    @JvmStatic external fun nativeSetMouseButtons(btnMask: Int)
    @JvmStatic external fun nativeEnsureAudioActive()
    @JvmStatic external fun nativeReopenAudio()

    @JvmStatic external fun nativeGetStatusFlags(): Int
    @JvmStatic external fun nativeGetRomStatus(): Int

    @JvmStatic external fun nativeGlSurfaceCreated()
    @JvmStatic external fun nativeGlSurfaceChanged(width: Int, height: Int)
    @JvmStatic external fun nativeGlDrawFrame()
    @JvmStatic external fun nativeSetShaderParams(
        filterId: Int,
        aspectMode: Int,
        scanlineStrength: Float,
        vignetteStrength: Float,
        aberrationPx: Float,
        curvatureAmount: Float,
        sharpness: Float,
        maskStrength: Float,
        smoothstepEnabled: Boolean,
        scanlineNativeHeight: Float
    )
}
