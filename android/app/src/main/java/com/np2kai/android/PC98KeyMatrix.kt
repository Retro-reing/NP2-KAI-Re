package com.np2kai.android

import android.view.KeyEvent

object PC98KeyMatrix {

    enum class KeyStyle {
        NORMAL,
        MODIFIER,
        FUNCTION,
        ACTION,
        TOGGLE,
        SPACEBAR
    }

    data class KeyDef(
        val id: String,
        val scancode: Int,
        val primary: String,
        val shift: String? = null,
        val kana: String? = null,
        val widthWeight: Float = 1.0f,
        val style: KeyStyle = KeyStyle.NORMAL,
        val isToggle: Boolean = false,
        val isStickyModifier: Boolean = false
    )

    private fun k(
        scancode: Int,
        primary: String,
        shift: String? = null,
        kana: String? = null,
        w: Float = 1.0f,
        style: KeyStyle = KeyStyle.NORMAL,
        toggle: Boolean = false,
        sticky: Boolean = false
    ): KeyDef {
        val id = "${scancode}_${primary}"
        return KeyDef(id, scancode, primary, shift, kana, w, style, toggle, sticky)
    }

    // Full PC-9801/9821 layout (5 rows + function strip) using PC-98 scancodes from keystat.h
    val FULL_ROWS: List<List<KeyDef>> = listOf(
        // Row 0: System + Function keys (STOP, COPY, f.1..f.10, ROLL UP/DOWN, INS, DEL, HOME CLR)
        listOf(
            k(0x60, "STOP", w = 1.15f, style = KeyStyle.ACTION),
            k(0x61, "COPY", w = 1.1f, style = KeyStyle.MODIFIER),
            k(0x62, "f.1", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x63, "f.2", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x64, "f.3", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x65, "f.4", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x66, "f.5", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x67, "f.6", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x68, "f.7", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x69, "f.8", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x6A, "f.9", w = 1.0f, style = KeyStyle.FUNCTION),
            k(0x6B, "f.10", w = 1.05f, style = KeyStyle.FUNCTION),
            k(0x36, "R.UP", w = 1.0f, style = KeyStyle.MODIFIER),
            k(0x37, "R.DN", w = 1.0f, style = KeyStyle.MODIFIER),
            k(0x38, "INS", w = 0.95f, style = KeyStyle.MODIFIER),
            k(0x39, "DEL", w = 0.95f, style = KeyStyle.MODIFIER),
            k(0x3E, "CLR", w = 1.0f, style = KeyStyle.MODIFIER)
        ),
        // Row 1: ESC, 1..0, -, ^, ¥, BS
        listOf(
            k(0x00, "ESC", w = 1.15f, style = KeyStyle.ACTION),
            k(0x01, "1", "!", "ヌ"),
            k(0x02, "2", "\"", "フ"),
            k(0x03, "3", "#", "ア"),
            k(0x04, "4", "$", "ウ"),
            k(0x05, "5", "%", "エ"),
            k(0x06, "6", "&", "オ"),
            k(0x07, "7", "'", "ヤ"),
            k(0x08, "8", "(", "ユ"),
            k(0x09, "9", ")", "ヨ"),
            k(0x0A, "0", null, "ワ"),
            k(0x0B, "-", "=", "ホ"),
            k(0x0C, "^", "~", "ヘ"),
            k(0x0D, "¥", "|", "ー"),
            k(0x0E, "BS", w = 1.45f, style = KeyStyle.MODIFIER)
        ),
        // Row 2: TAB, Q..P, @, [, RETURN
        listOf(
            k(0x0F, "TAB", w = 1.35f, style = KeyStyle.MODIFIER),
            k(0x10, "Q", null, "タ"),
            k(0x11, "W", null, "テ"),
            k(0x12, "E", null, "イ"),
            k(0x13, "R", null, "ス"),
            k(0x14, "T", null, "カ"),
            k(0x15, "Y", null, "ン"),
            k(0x16, "U", null, "ナ"),
            k(0x17, "I", null, "ニ"),
            k(0x18, "O", null, "ラ"),
            k(0x19, "P", null, "セ"),
            k(0x1A, "@", "`", "゛"),
            k(0x1B, "[", "{", "゜"),
            k(0x1C, "RET", w = 1.85f, style = KeyStyle.ACTION)
        ),
        // Row 3: CTRL, A..L, ;, :, ], HELP
        listOf(
            k(0x74, "CTRL", w = 1.55f, style = KeyStyle.MODIFIER, sticky = true),
            k(0x1D, "A", null, "チ"),
            k(0x1E, "S", null, "ト"),
            k(0x1F, "D", null, "シ"),
            k(0x20, "F", null, "ハ"),
            k(0x21, "G", null, "キ"),
            k(0x22, "H", null, "ク"),
            k(0x23, "J", null, "マ"),
            k(0x24, "K", null, "ノ"),
            k(0x25, "L", null, "リ"),
            k(0x26, ";", "+", "レ"),
            k(0x27, ":", "*", "ケ"),
            k(0x28, "]", "}", "ム"),
            k(0x3F, "HELP", w = 1.35f, style = KeyStyle.MODIFIER)
        ),
        // Row 4: SHIFT, Z..M, ,, ., /, _, SHIFT, ↑
        listOf(
            k(0x70, "SHIFT", w = 1.75f, style = KeyStyle.MODIFIER, sticky = true),
            k(0x29, "Z", null, "ツ"),
            k(0x2A, "X", null, "サ"),
            k(0x2B, "C", null, "ソ"),
            k(0x2C, "V", null, "ヒ"),
            k(0x2D, "B", null, "コ"),
            k(0x2E, "N", null, "ミ"),
            k(0x2F, "M", null, "モ"),
            k(0x30, ",", "<", "ネ"),
            k(0x31, ".", ">", "ル"),
            k(0x32, "/", "?", "メ"),
            k(0x33, "_", null, "ロ"),
            k(0x70, "SHIFT", w = 1.25f, style = KeyStyle.MODIFIER, sticky = true),
            k(0x3A, "↑", w = 1.15f, style = KeyStyle.MODIFIER)
        ),
        // Row 5: CAPS, カナ, GRPH, NFER, SPACE, XFER, ←, ↓, →
        listOf(
            k(0x71, "CAPS", w = 1.15f, style = KeyStyle.TOGGLE, toggle = true),
            k(0x72, "カナ", w = 1.15f, style = KeyStyle.TOGGLE, toggle = true),
            k(0x73, "GRPH", w = 1.25f, style = KeyStyle.MODIFIER, sticky = true),
            k(0x51, "NFER", w = 1.15f, style = KeyStyle.MODIFIER),
            k(0x34, "SPACE", w = 5.4f, style = KeyStyle.SPACEBAR),
            k(0x35, "XFER", w = 1.15f, style = KeyStyle.MODIFIER),
            k(0x3B, "←", w = 1.1f, style = KeyStyle.MODIFIER),
            k(0x3D, "↓", w = 1.1f, style = KeyStyle.MODIFIER),
            k(0x3C, "→", w = 1.1f, style = KeyStyle.MODIFIER)
        )
    )

    fun mapAndroidKeyCode(keyCode: Int): KeyDef? {
        return when (keyCode) {
            KeyEvent.KEYCODE_A -> KeyDef("hw_a", 0x1D, "A")
            KeyEvent.KEYCODE_B -> KeyDef("hw_b", 0x2D, "B")
            KeyEvent.KEYCODE_C -> KeyDef("hw_c", 0x2B, "C")
            KeyEvent.KEYCODE_D -> KeyDef("hw_d", 0x1F, "D")
            KeyEvent.KEYCODE_E -> KeyDef("hw_e", 0x12, "E")
            KeyEvent.KEYCODE_F -> KeyDef("hw_f", 0x20, "F")
            KeyEvent.KEYCODE_G -> KeyDef("hw_g", 0x21, "G")
            KeyEvent.KEYCODE_H -> KeyDef("hw_h", 0x22, "H")
            KeyEvent.KEYCODE_I -> KeyDef("hw_i", 0x17, "I")
            KeyEvent.KEYCODE_J -> KeyDef("hw_j", 0x23, "J")
            KeyEvent.KEYCODE_K -> KeyDef("hw_k", 0x24, "K")
            KeyEvent.KEYCODE_L -> KeyDef("hw_l", 0x25, "L")
            KeyEvent.KEYCODE_M -> KeyDef("hw_m", 0x2F, "M")
            KeyEvent.KEYCODE_N -> KeyDef("hw_n", 0x2E, "N")
            KeyEvent.KEYCODE_O -> KeyDef("hw_o", 0x18, "O")
            KeyEvent.KEYCODE_P -> KeyDef("hw_p", 0x19, "P")
            KeyEvent.KEYCODE_Q -> KeyDef("hw_q", 0x10, "Q")
            KeyEvent.KEYCODE_R -> KeyDef("hw_r", 0x13, "R")
            KeyEvent.KEYCODE_S -> KeyDef("hw_s", 0x1E, "S")
            KeyEvent.KEYCODE_T -> KeyDef("hw_t", 0x14, "T")
            KeyEvent.KEYCODE_U -> KeyDef("hw_u", 0x16, "U")
            KeyEvent.KEYCODE_V -> KeyDef("hw_v", 0x2C, "V")
            KeyEvent.KEYCODE_W -> KeyDef("hw_w", 0x11, "W")
            KeyEvent.KEYCODE_X -> KeyDef("hw_x", 0x2A, "X")
            KeyEvent.KEYCODE_Y -> KeyDef("hw_y", 0x15, "Y")
            KeyEvent.KEYCODE_Z -> KeyDef("hw_z", 0x29, "Z")

            KeyEvent.KEYCODE_0 -> KeyDef("hw_0", 0x0A, "0")
            KeyEvent.KEYCODE_1 -> KeyDef("hw_1", 0x01, "1")
            KeyEvent.KEYCODE_2 -> KeyDef("hw_2", 0x02, "2")
            KeyEvent.KEYCODE_3 -> KeyDef("hw_3", 0x03, "3")
            KeyEvent.KEYCODE_4 -> KeyDef("hw_4", 0x04, "4")
            KeyEvent.KEYCODE_5 -> KeyDef("hw_5", 0x05, "5")
            KeyEvent.KEYCODE_6 -> KeyDef("hw_6", 0x06, "6")
            KeyEvent.KEYCODE_7 -> KeyDef("hw_7", 0x07, "7")
            KeyEvent.KEYCODE_8 -> KeyDef("hw_8", 0x08, "8")
            KeyEvent.KEYCODE_9 -> KeyDef("hw_9", 0x09, "9")

            KeyEvent.KEYCODE_NUMPAD_0 -> KeyDef("hw_n0", 0x4E, "N0")
            KeyEvent.KEYCODE_NUMPAD_1 -> KeyDef("hw_n1", 0x4A, "N1")
            KeyEvent.KEYCODE_NUMPAD_2 -> KeyDef("hw_n2", 0x4B, "N2")
            KeyEvent.KEYCODE_NUMPAD_3 -> KeyDef("hw_n3", 0x4C, "N3")
            KeyEvent.KEYCODE_NUMPAD_4 -> KeyDef("hw_n4", 0x46, "N4")
            KeyEvent.KEYCODE_NUMPAD_5 -> KeyDef("hw_n5", 0x47, "N5")
            KeyEvent.KEYCODE_NUMPAD_6 -> KeyDef("hw_n6", 0x48, "N6")
            KeyEvent.KEYCODE_NUMPAD_7 -> KeyDef("hw_n7", 0x42, "N7")
            KeyEvent.KEYCODE_NUMPAD_8 -> KeyDef("hw_n8", 0x43, "N8")
            KeyEvent.KEYCODE_NUMPAD_9 -> KeyDef("hw_n9", 0x44, "N9")
            KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> KeyDef("hw_nm", 0x45, "N*")
            KeyEvent.KEYCODE_NUMPAD_ADD -> KeyDef("hw_na", 0x49, "N+")
            KeyEvent.KEYCODE_NUMPAD_DOT -> KeyDef("hw_nd", 0x50, "N.")
            KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> KeyDef("hw_ns", 0x40, "N-")
            KeyEvent.KEYCODE_NUMPAD_DIVIDE -> KeyDef("hw_nv", 0x41, "N/")
            KeyEvent.KEYCODE_NUMPAD_EQUALS -> KeyDef("hw_neq", 0x4D, "N=")
            KeyEvent.KEYCODE_NUMPAD_COMMA -> KeyDef("hw_ncm", 0x4F, "N,")
            KeyEvent.KEYCODE_NUMPAD_ENTER -> KeyDef("hw_ne", 0x1C, "NRET")

            KeyEvent.KEYCODE_ENTER -> KeyDef("hw_ret", 0x1C, "RET")
            KeyEvent.KEYCODE_SPACE -> KeyDef("hw_spc", 0x34, "SPACE")
            KeyEvent.KEYCODE_ESCAPE -> KeyDef("hw_esc", 0x00, "ESC")
            KeyEvent.KEYCODE_TAB -> KeyDef("hw_tab", 0x0F, "TAB")
            KeyEvent.KEYCODE_DEL -> KeyDef("hw_bs", 0x0E, "BS")
            KeyEvent.KEYCODE_FORWARD_DEL -> KeyDef("hw_del", 0x39, "DEL")
            KeyEvent.KEYCODE_INSERT -> KeyDef("hw_ins", 0x38, "INS")
            KeyEvent.KEYCODE_MOVE_HOME -> KeyDef("hw_clr", 0x3E, "CLR")
            KeyEvent.KEYCODE_MOVE_END -> KeyDef("hw_hlp", 0x3F, "HELP")
            KeyEvent.KEYCODE_PAGE_UP -> KeyDef("hw_rup", 0x36, "RUP")
            KeyEvent.KEYCODE_PAGE_DOWN -> KeyDef("hw_rdn", 0x37, "RDN")

            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyDef("hw_sh", 0x70, "SHIFT")
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> KeyDef("hw_ctl", 0x74, "CTRL")
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> KeyDef("hw_grph", 0x73, "GRPH")

            KeyEvent.KEYCODE_MINUS -> KeyDef("hw_min", 0x0B, "-")
            KeyEvent.KEYCODE_EQUALS -> KeyDef("hw_hat", 0x0C, "^")
            KeyEvent.KEYCODE_LEFT_BRACKET -> KeyDef("hw_at", 0x1A, "@")
            KeyEvent.KEYCODE_RIGHT_BRACKET -> KeyDef("hw_lb", 0x1B, "[")
            KeyEvent.KEYCODE_BACKSLASH -> KeyDef("hw_rb", 0x28, "]")
            KeyEvent.KEYCODE_SEMICOLON -> KeyDef("hw_sc", 0x26, ";")
            KeyEvent.KEYCODE_APOSTROPHE -> KeyDef("hw_cl", 0x27, ":")
            KeyEvent.KEYCODE_COMMA -> KeyDef("hw_cm", 0x30, ",")
            KeyEvent.KEYCODE_PERIOD -> KeyDef("hw_pd", 0x31, ".")
            KeyEvent.KEYCODE_SLASH -> KeyDef("hw_sl", 0x32, "/")

            KeyEvent.KEYCODE_F1 -> KeyDef("hw_f1", 0x62, "F1")
            KeyEvent.KEYCODE_F2 -> KeyDef("hw_f2", 0x63, "F2")
            KeyEvent.KEYCODE_F3 -> KeyDef("hw_f3", 0x64, "F3")
            KeyEvent.KEYCODE_F4 -> KeyDef("hw_f4", 0x65, "F4")
            KeyEvent.KEYCODE_F5 -> KeyDef("hw_f5", 0x66, "F5")
            KeyEvent.KEYCODE_F6 -> KeyDef("hw_f6", 0x67, "F6")
            KeyEvent.KEYCODE_F7 -> KeyDef("hw_f7", 0x68, "F7")
            KeyEvent.KEYCODE_F8 -> KeyDef("hw_f8", 0x69, "F8")
            KeyEvent.KEYCODE_F9 -> KeyDef("hw_f9", 0x6A, "F9")
            KeyEvent.KEYCODE_F10 -> KeyDef("hw_f10", 0x6B, "F10")
            KeyEvent.KEYCODE_F11, KeyEvent.KEYCODE_BREAK -> KeyDef("hw_stop", 0x60, "STOP")
            KeyEvent.KEYCODE_F12 -> KeyDef("hw_copy", 0x61, "COPY")
            KeyEvent.KEYCODE_CAPS_LOCK -> KeyDef("hw_caps", 0x71, "CAPS", isToggle = true)
            KeyEvent.KEYCODE_SCROLL_LOCK -> KeyDef("hw_kana", 0x72, "カナ", isToggle = true)

            else -> null
        }
    }
}
