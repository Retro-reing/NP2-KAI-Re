// Copyright (c) 2026 Retro-reing <retro@nextwired.com>
package com.np2kai.android

import android.content.Context

object UiStrings {
    const val LANG_JA = 0
    const val LANG_EN = 1
    const val LANG_ZH = 2

    fun lang(context: Context): Int = EmulatorController.getPrefs(context).uiLanguage

    fun t(lang: Int, ja: String, enText: String, zhText: String): String = when (lang) {
        LANG_EN -> enText
        LANG_ZH -> zhText
        else -> ja
    }

    fun filterName(info: EmulatorController.FilterInfo, lang: Int): String {
        if (lang == LANG_JA) return info.name
        if (lang == LANG_ZH) {
            return when (info.id) {
                NP2Native.FILTER_NEAREST -> "Nearest (原始像素)"
                NP2Native.FILTER_SHARP_BILINEAR -> "Sharp Bilinear"
                NP2Native.FILTER_SUPER_XBR -> "Super-xBR 2-Pass (超分辨率)"
                NP2Native.FILTER_XBR_LV2 -> "xBR-lv2 (超分辨率)"
                NP2Native.FILTER_SCALE2X -> "Scale2x / EPX"
                NP2Native.FILTER_JINC2_SHARPER -> "Jinc2-Sharper"
                NP2Native.FILTER_CRT_GAMMA -> "PC-98 CRT (伽马校正)"
                NP2Native.FILTER_CRT_LOTTES -> "CRT-Lottes"
                NP2Native.FILTER_CRT_EASYMODE -> "CRT-Easymode"
                NP2Native.FILTER_LCD_GRID -> "LCD-Grid"
                else -> info.name
            }
        }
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

    fun filterDesc(info: EmulatorController.FilterInfo, lang: Int): String {
        if (lang == LANG_JA) return info.shortDesc
        if (lang == LANG_ZH) {
            return when (info.id) {
                NP2Native.FILTER_NEAREST -> "无插值锐利像素显示"
                NP2Native.FILTER_SHARP_BILINEAR -> "整数预缩放，极低模糊清晰显示"
                NP2Native.FILTER_SUPER_XBR -> "双通道斜向插值与边缘增强"
                NP2Native.FILTER_XBR_LV2 -> "5x5 邻域边缘检测高清缩放"
                NP2Native.FILTER_SCALE2X -> "面向像素画的2倍边缘插值"
                NP2Native.FILTER_JINC2_SHARPER -> "高质量窗函数Sinc插值 (汉字/CG)"
                NP2Native.FILTER_CRT_GAMMA -> "带 EOTF/OETF 伽马校正的锐利 CRT"
                NP2Native.FILTER_CRT_LOTTES -> "高斯扫描线与光栅曲面效果"
                NP2Native.FILTER_CRT_EASYMODE -> "文字清晰的 PC 显示器风格 CRT"
                NP2Native.FILTER_LCD_GRID -> "掌机风格 RGB 子像素网格"
                else -> info.shortDesc
            }
        }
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
