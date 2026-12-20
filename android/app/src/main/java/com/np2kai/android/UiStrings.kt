package com.np2kai.android

import android.content.Context

object UiStrings {
    fun isEn(context: Context): Boolean = EmulatorController.getPrefs(context).isEnglish

    fun t(en: Boolean, ja: String, enText: String): String = if (en) enText else ja

    fun filterName(info: EmulatorController.FilterInfo, en: Boolean): String {
        if (!en) return info.name
        return when (info.id) {
            NP2Native.FILTER_NEAREST -> "Nearest (Pixel)"
            NP2Native.FILTER_SHARP_BILINEAR -> "Sharp Bilinear"
            NP2Native.FILTER_SUPER_XBR -> "Super-xBR 2-Pass (Hi-Res)"
            NP2Native.FILTER_XBR_LV2 -> "xBR-lv2 (Hi-Res)"
            NP2Native.FILTER_SCALE2X -> "Scale2x / EPX"
            NP2Native.FILTER_JINC2_SHARPER -> "Jinc2-Sharper"
            NP2Native.FILTER_CRT_GAMMA -> "PC-98 CRT (Gamma)"
            NP2Native.FILTER_CRT_LOTTES -> "CRT-Lottes"
            NP2Native.FILTER_CRT_EASYMODE -> "CRT-Easymode"
            NP2Native.FILTER_LCD_GRID -> "LCD-Grid"
            else -> info.name
        }
    }

    fun filterDesc(info: EmulatorController.FilterInfo, en: Boolean): String {
        if (!en) return info.shortDesc
        return when (info.id) {
            NP2Native.FILTER_NEAREST -> "Crisp integer-free raw pixels"
            NP2Native.FILTER_SHARP_BILINEAR -> "Integer prescale with minimal blur"
            NP2Native.FILTER_SUPER_XBR -> "2-pass diagonal & edge enhancement"
            NP2Native.FILTER_XBR_LV2 -> "5x5 edge-directed hi-res scaling"
            NP2Native.FILTER_SCALE2X -> "2x pixel-art edge interpolation"
            NP2Native.FILTER_JINC2_SHARPER -> "Windowed-Sinc upscale (Kanji/CG)"
            NP2Native.FILTER_CRT_GAMMA -> "Sharp CRT with EOTF/OETF gamma"
            NP2Native.FILTER_CRT_LOTTES -> "Gaussian scanlines & aperture grille"
            NP2Native.FILTER_CRT_EASYMODE -> "Readable sharp PC-monitor CRT"
            NP2Native.FILTER_LCD_GRID -> "Handheld-style RGB subpixel grid"
            else -> info.shortDesc
        }
    }
}
