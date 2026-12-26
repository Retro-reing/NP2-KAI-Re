#!/usr/bin/env python3
# Copyright (c) 2026 Retro-reing <retro@nextwired.com>
"""
Generate a zlib-compressed BIZ UDGothic font overlay for NEC PC-9801 / PC-9821 (0x84000 bytes).

Uses the exact same rasterization settings as X68K | Re's gen_x68k_bizud_cgrom.py:
  - Pillow FreeType grayscale antialiasing with threshold 96 (fallback for thin strokes)
    for height > 8; crisp 1bpp for height <= 8
  - Horizontal centering via getbbox(..., anchor="ls") and centered vertical baseline
  - Font sizes: 8x8 -> 8px, 8x16 -> 14px, 16x16 -> 15px

Output format (pc98_bizud_font.zbin):
  - 16-byte header: b"PC98UD01" + uint32_le(0x84000) + uint32_le(0x2100)
  - zlib stream (level 9) containing:
      * 0x84000 bytes: PC-98 fontrom-layout glyph bitmaps (bit=1 is foreground ink, MSB-left)
      * 0x02100 bytes: chunk validity mask (1 bit per 8-byte chunk; LSB first per byte)

Only glyphs that are explicitly rendered here have their mask bits set.
Non-covered regions (control codes, NEC special 0x29..0x2C, Gaiji 0x76..0x77,
chargraph 0x81000..0x81FFF and odd 8-byte slots of 0x82000..0x82FFF, unmapped
blocks, and JIS Ku 8 box-drawing lines) keep the user's original BIOS font intact
during live overlay.

JIS Ku 8 (0x2821..0x2840) box-drawing lines are rendered into the payload WITHOUT
setting mask bits so HLE-only users (whose base Ku 8 is all zeros) still get crisp
box-drawing fallback glyphs while real FONT.ROM / font.bmp Ku 8 stays untouched.
"""

from __future__ import annotations

import argparse
import os
import struct
import tempfile
import zipfile
import zlib
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

DEFAULT_FONT_PATH = r"C:\Windows\Fonts\BIZ-UDGothicR.ttc"
SCRIPT_DIR = Path(__file__).resolve().parent
ANDROID_DIR = SCRIPT_DIR.parent
DEFAULT_OUT_PATH = ANDROID_DIR / "app" / "src" / "main" / "assets" / "fonts" / "pc98_bizud_font.zbin"
DEFAULT_OFL_PATH = ANDROID_DIR / "app" / "src" / "main" / "assets" / "fonts" / "BIZUDGothic_OFL.txt"

FONTROM_SIZE = 0x84000
MASK_SIZE = FONTROM_SIZE // 8 // 8  # 0x2100 (1 bit per 8-byte chunk)

# Exclude table identical to NP2kai-master/font/fontmake.c
DELTABLE = [
    [0x0F, 0x5F],
    [0x01, 0x10, 0x1A, 0x21, 0x3B, 0x41, 0x5B, 0x5F],
    [0x54, 0x5F],
    [0x57, 0x5F],
    [0x19, 0x21, 0x39, 0x5F],
    [0x22, 0x31, 0x52, 0x5F],
    [0x01, 0x5F],
    [0x01, 0x5F],
    [0x01, 0x5F],
    [0x01, 0x5F],
    [0x01, 0x5F],
    [0x1F, 0x20, 0x37, 0x3F, 0x5D, 0x5F],
]

JIS7883 = {
    0x3646: 0x7421, 0x7421: 0x3646,
    0x4B6A: 0x7422, 0x7422: 0x4B6A,
    0x4D5A: 0x7423, 0x7423: 0x4D5A,
    0x596A: 0x7424, 0x7424: 0x596A,
}

JIS8390 = {
    0x724D: 0x3033, 0x3033: 0x724D,
    0x7274: 0x3229, 0x3229: 0x7274,
    0x695A: 0x3342, 0x3342: 0x695A,
    0x5978: 0x3349, 0x3349: 0x5978,
    0x635E: 0x3376, 0x3376: 0x635E,
    0x5E75: 0x3443, 0x3443: 0x5E75,
    0x6B5D: 0x3452, 0x3452: 0x6B5D,
    0x7074: 0x375B, 0x375B: 0x7074,
    0x6268: 0x395C, 0x395C: 0x6268,
    0x6922: 0x3C49, 0x3C49: 0x6922,
    0x7057: 0x3F59, 0x3F59: 0x7057,
    0x6C4D: 0x4128, 0x4128: 0x6C4D,
    0x5464: 0x445B, 0x445B: 0x5464,
    0x626A: 0x4557, 0x4557: 0x626A,
    0x5B6D: 0x456E, 0x456E: 0x5B6D,
    0x5E39: 0x4573, 0x4573: 0x5E39,
    0x6D6E: 0x4676, 0x4676: 0x6D6E,
    0x6A24: 0x4768, 0x4768: 0x6A24,
    0x5B58: 0x4930, 0x4930: 0x5B58,
    0x5056: 0x4B79, 0x4B79: 0x5056,
    0x692E: 0x4C79, 0x4C79: 0x692E,
    0x6446: 0x4F36, 0x4F36: 0x6446,
}


def is_pc98_jis(jis: int) -> bool:
    h = jis >> 8
    l = jis & 0xFF
    if 0x22 <= h <= 0x2D:
        tbl = DELTABLE[h - 0x22]
        tmp = l - 0x20
        for idx in range(0, len(tbl), 2):
            if tbl[idx] <= tmp < tbl[idx + 1]:
                return False
        return True
    if h == 0x4F:
        return l < 0x54
    if h == 0x7C:
        return l not in (0x6F, 0x70)
    if h in (0x2E, 0x2F, 0x75, 0x76, 0x77, 0x78, 0x7D, 0x7E, 0x7F):
        return False
    return True


def jis2sjis(jis: int) -> int:
    low = jis & 0x7F
    high = (jis >> 8) & 0x7F
    low += ((high & 1) - 1) & 0x5E
    if low >= 0x60:
        low += 1
    high += 0x121
    low += 0x1F
    high >>= 1
    high ^= 0x20
    return ((high & 0xFF) << 8) | (low & 0xFF)


def mark_chunk(mask: bytearray, offset: int, length: int) -> None:
    start_chunk = offset // 8
    end_chunk = (offset + length - 1) // 8
    for c in range(start_chunk, end_chunk + 1):
        mask[c >> 3] |= 1 << (c & 7)


def write_glyph(buf: bytearray, mask: bytearray, offset: int, data: bytes, set_mask: bool = True) -> None:
    buf[offset : offset + len(data)] = data
    if set_mask:
        mark_chunk(mask, offset, len(data))


def render_glyph_1bit(
    ch: str,
    width: int,
    height: int,
    font: ImageFont.FreeTypeFont,
    baseline_y: int,
    threshold: int,
    allow_blank: bool = False,
) -> bytes | None:
    img = Image.new("L", (width, height), 0)
    draw = ImageDraw.Draw(img)

    # Center horizontally based on glyph advance/bbox so thin chars and wide chars sit cleanly
    try:
        bbox = font.getbbox(ch, anchor="ls")
    except Exception:
        bbox = None

    if bbox is None:
        return b"\x00" * (((width + 7) // 8) * height) if allow_blank else None

    gw = bbox[2] - bbox[0]
    gh = bbox[3] - bbox[1]
    if gw <= 0 or gh <= 0:
        if allow_blank:
            return b"\x00" * (((width + 7) // 8) * height)
        return None

    # Horizontal centering with gentle clamping so strokes stay inside the cell
    if gw >= width:
        draw_x = -bbox[0]
    else:
        draw_x = (width - gw) // 2 - bbox[0]

    # Use baseline alignment, clamped only if a glyph extends past top/bottom
    draw_y = baseline_y
    if draw_y + bbox[1] < 0:
        draw_y = -bbox[1]
    if draw_y + bbox[3] > height:
        draw_y = height - bbox[3]

    # Disable antialiasing for very small pixel cells to keep stems crisp;
    # otherwise threshold antialiased grayscale for balanced stroke weight.
    if height <= 8:
        img = Image.new("1", (width, height), 0)
        draw = ImageDraw.Draw(img)
        draw.text((draw_x, draw_y), ch, font=font, fill=1, anchor="ls")
        px = img.load()
        row_bytes = (width + 7) // 8
        out = bytearray(row_bytes * height)
        any_on = False
        for y in range(height):
            for x in range(width):
                if px[x, y]:
                    out[y * row_bytes + (x >> 3)] |= 0x80 >> (x & 7)
                    any_on = True
    else:
        draw.text((draw_x, draw_y), ch, font=font, fill=255, anchor="ls")
        px = img.load()
        row_bytes = (width + 7) // 8
        out = bytearray(row_bytes * height)
        any_on = False
        max_val = 0
        for y in range(height):
            for x in range(width):
                v = px[x, y]
                if v > max_val:
                    max_val = v
                if v >= threshold:
                    out[y * row_bytes + (x >> 3)] |= 0x80 >> (x & 7)
                    any_on = True
        if not any_on and not allow_blank and max_val > 0:
            # Fallback for very thin strokes like U+203E overline ('‾')
            fb_thresh = max(16, max_val // 2)
            for y in range(height):
                for x in range(width):
                    if px[x, y] >= fb_thresh:
                        out[y * row_bytes + (x >> 3)] |= 0x80 >> (x & 7)
                        any_on = True

    if not any_on and not allow_blank:
        return None
    return bytes(out)


def decode_ank(code: int) -> str | None:
    if 0x20 <= code <= 0x7E:
        if code == 0x5C:
            return "\u00a5"  # ¥
        if code == 0x7E:
            return "\u203e"  # ‾
        return chr(code)
    if 0xA1 <= code <= 0xDF:
        try:
            return bytes([code]).decode("cp932")
        except UnicodeDecodeError:
            return None
    return None


def decode_pc98_jis(jis: int) -> str | None:
    jis_m = JIS7883.get(jis, jis)
    jis_m = JIS8390.get(jis_m, jis_m)
    sjis = jis2sjis(jis_m)
    b = bytes([(sjis >> 8) & 0xFF, sjis & 0xFF])
    try:
        ch = b.decode("cp932")
        if len(ch) == 1:
            return ch
    except UnicodeDecodeError:
        pass
    # Fallback via EUC-JP (covers e.g. Ku 84 0x7421..0x7426)
    h = (jis_m >> 8) & 0x7F
    l = jis_m & 0x7F
    try:
        ch = bytes([0x80 | h, 0x80 | l]).decode("euc_jp")
        if len(ch) == 1:
            return ch
    except UnicodeDecodeError:
        pass
    return None


def print_ank_sample(buf: bytearray, code: int, label: str) -> None:
    print(f"--- ANK 8x16 0x{code:02X} ({label}) ---")
    off = 0x80000 + code * 16
    for y in range(16):
        b = buf[off + y]
        print("".join("#" if (b & (0x80 >> x)) else "." for x in range(8)))


def print_jis_sample(buf: bytearray, jis: int, label: str) -> None:
    h = jis >> 8
    l = jis & 0xFF
    off_l = (l << 12) + ((h - 0x20) << 4)
    off_r = off_l + 0x800
    print(f"--- JIS 16x16 0x{jis:04X} ({label}) ---")
    for y in range(16):
        word = (buf[off_l + y] << 8) | buf[off_r + y]
        print("".join("#" if (word & (0x8000 >> x)) else "." for x in range(16)))


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Generate PC-98 zlib-compressed BIZ UDGothic overlay (pc98_bizud_font.zbin)."
    )
    src_group = parser.add_mutually_exclusive_group(required=False)
    src_group.add_argument(
        "--zip",
        type=Path,
        help="Path to BIZ_UDGothic.zip containing BIZUDGothic-Regular.ttf and OFL.txt.",
    )
    src_group.add_argument(
        "--ttf",
        type=Path,
        help="Path to BIZUDGothic-Regular.ttf or BIZ-UDGothicR.ttc directly.",
    )
    parser.add_argument(
        "--index",
        type=int,
        default=0,
        help="Font index for TTC collections (default: 0 for BIZ UDGothic Regular).",
    )
    parser.add_argument(
        "--ofl",
        type=Path,
        default=None,
        help="Optional path to OFL.txt to copy to assets/fonts/BIZUDGothic_OFL.txt.",
    )
    parser.add_argument(
        "--out",
        type=Path,
        default=DEFAULT_OUT_PATH,
        help=f"Output zbin path (default: {DEFAULT_OUT_PATH})",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    out_path: Path = args.out
    temp_ttf: Path | None = None

    try:
        if args.zip is not None:
            with zipfile.ZipFile(args.zip, "r") as zf:
                DEFAULT_OFL_PATH.parent.mkdir(parents=True, exist_ok=True)
                DEFAULT_OFL_PATH.write_bytes(zf.read("OFL.txt"))
                ttf_bytes = zf.read("BIZUDGothic-Regular.ttf")
            with tempfile.NamedTemporaryFile(suffix=".ttf", delete=False) as tf:
                tf.write(ttf_bytes)
                font_path = str(Path(tf.name))
                temp_ttf = Path(font_path)
            font_index = 0
        elif args.ttf is not None:
            font_path = str(args.ttf)
            font_index = args.index
            if args.ofl is not None:
                DEFAULT_OFL_PATH.parent.mkdir(parents=True, exist_ok=True)
                DEFAULT_OFL_PATH.write_bytes(args.ofl.read_bytes())
        else:
            font_path = DEFAULT_FONT_PATH
            font_index = args.index
            if not os.path.exists(font_path):
                raise FileNotFoundError(f"Font not found: {font_path}")

        def make_font(px_size: int) -> ImageFont.FreeTypeFont:
            return ImageFont.truetype(font_path, size=px_size, index=font_index)

        def center_baseline(cell_h: int, f: ImageFont.FreeTypeFont) -> int:
            ascent, descent = f.getmetrics()
            total = ascent + descent
            return (cell_h - total) // 2 + ascent

        f_8x8 = make_font(8)
        f_8x16 = make_font(14)
        f_16x16 = make_font(15)
        print(f"Loaded font: {f_16x16.getname()} (index={font_index})")

        base_8x8 = center_baseline(8, f_8x8)
        base_8x16 = center_baseline(16, f_8x16)
        base_16x16 = center_baseline(16, f_16x16)

        fontrom_buf = bytearray(FONTROM_SIZE)
        mask_buf = bytearray(MASK_SIZE)

        # 1. ANK 8x8 and 8x16 (only 0x20..0x7E and 0xA1..0xDF; control/extended kept untouched)
        ank_counts = {"8x8": 0, "8x16": 0}
        for code in list(range(0x20, 0x7F)) + list(range(0xA1, 0xE0)):
            ch = decode_ank(code)
            if ch is None:
                continue
            is_space = (code == 0x20)

            # ANK 8x8 at 0x82000 + code * 16 (ONLY first 8 bytes; bytes [8..15] are chargraph!)
            g8 = render_glyph_1bit(ch, 8, 8, f_8x8, base_8x8, 96, allow_blank=is_space)
            if g8 is not None:
                write_glyph(fontrom_buf, mask_buf, 0x82000 + code * 16, g8, set_mask=True)
                ank_counts["8x8"] += 1

            # ANK 8x16 at 0x80000 + code * 16 (16 bytes)
            g16 = render_glyph_1bit(ch, 8, 16, f_8x16, base_8x16, 120, allow_blank=is_space)
            if g16 is not None:
                write_glyph(fontrom_buf, mask_buf, 0x80000 + code * 16, g16, set_mask=True)
                ank_counts["8x16"] += 1

        # 2. JIS 16x16 regions
        #    Masked: 0x21..0x27, 0x2D, 0x30..0x74, 0x79..0x7C
        #    Keisen fallback (unmasked): 0x28 (l=0x21..0x40)
        jis_regions = (
            list(range(0x21, 0x28))
            + [0x2D]
            + list(range(0x30, 0x75))
            + list(range(0x79, 0x7D))
        )

        jis_count = 0
        for h in jis_regions:
            for l in range(0x21, 0x7F):
                jis = (h << 8) | l
                if not is_pc98_jis(jis):
                    continue
                ch = decode_pc98_jis(jis)
                if ch is None:
                    continue
                is_space = (jis == 0x2121)
                g16 = render_glyph_1bit(ch, 16, 16, f_16x16, base_16x16, 120, allow_blank=is_space)
                if g16 is None:
                    continue
                # Split row-major 32-byte [r0_L, r0_R, r1_L, r1_R, ...] into PC-98 left/right 16-byte halves
                left_16 = bytes(g16[0::2])
                right_16 = bytes(g16[1::2])
                off_l = (l << 12) + ((h - 0x20) << 4)
                off_r = off_l + 0x800
                write_glyph(fontrom_buf, mask_buf, off_l, left_16, set_mask=True)
                write_glyph(fontrom_buf, mask_buf, off_r, right_16, set_mask=True)
                jis_count += 1

        # Ku 8 (h=0x28, l=0x21..0x40) box-drawing lines: written WITHOUT mask bits
        # so real FONT.ROM / font.bmp stays untouched while HLE-only users get crisp keisen fallback.
        keisen_fallback_count = 0
        for l in range(0x21, 0x41):
            jis = 0x2800 | l
            ch = decode_pc98_jis(jis)
            if ch is None:
                continue
            g16 = render_glyph_1bit(ch, 16, 16, f_16x16, base_16x16, 120, allow_blank=False)
            if g16 is None:
                continue
            left_16 = bytes(g16[0::2])
            right_16 = bytes(g16[1::2])
            off_l = (l << 12) + ((0x28 - 0x20) << 4)
            off_r = off_l + 0x800
            write_glyph(fontrom_buf, mask_buf, off_l, left_16, set_mask=False)
            write_glyph(fontrom_buf, mask_buf, off_r, right_16, set_mask=False)
            keisen_fallback_count += 1

        payload = bytes(fontrom_buf) + bytes(mask_buf)
        compressed = zlib.compress(payload, level=9)
        header = b"PC98UD01" + struct.pack("<II", FONTROM_SIZE, MASK_SIZE)

        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_bytes(header + compressed)

        mask_bits = sum(b.bit_count() for b in mask_buf)
        print(f"ANK counts: {ank_counts}")
        print(f"JIS 16x16 masked: {jis_count}, Ku 8 keisen fallback (unmasked): {keisen_fallback_count}")
        print(f"Mask chunks set: {mask_bits}/{MASK_SIZE * 8}")
        print(f"Wrote {out_path} ({len(header) + len(compressed):,} bytes compressed, {len(payload):,} bytes raw)")

        print_ank_sample(fontrom_buf, ord("A"), "A")
        print_ank_sample(fontrom_buf, ord("g"), "g")
        print_ank_sample(fontrom_buf, ord("0"), "0")
        print_ank_sample(fontrom_buf, 0x5C, "YEN")
        print_ank_sample(fontrom_buf, 0xB1, "ｱ")
        print_jis_sample(fontrom_buf, 0x2422, "あ")
        print_jis_sample(fontrom_buf, 0x3441, "漢")
        print_jis_sample(fontrom_buf, 0x4545, "電")
        print_jis_sample(fontrom_buf, 0x3F39, "森")
    finally:
        if temp_ttf is not None:
            temp_ttf.unlink(missing_ok=True)


if __name__ == "__main__":
    main()
