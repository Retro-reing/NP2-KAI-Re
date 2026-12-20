#!/usr/bin/env python3
"""
Generate a PC-98 2048x2048 1bpp font.bmp from BIZUDGothic-Regular.ttf,
patching PC-98 hardware control, semi-graphic, and box-drawing (keisen) blocks
from NP2kai-master/font/fontdata.res.
"""

from __future__ import annotations

import argparse
import ctypes
import ctypes.wintypes as wt
import os
import platform
import re
import struct
import tempfile
import zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

BMP_WIDTH = 2048
BMP_HEIGHT = 2048
BMP_LINE_BYTES = BMP_WIDTH // 8  # 256 bytes/row
BMP_DATA_SIZE = BMP_LINE_BYTES * BMP_HEIGHT  # 524,288 bytes

SCRIPT_DIR = Path(__file__).resolve().parent
ANDROID_DIR = SCRIPT_DIR.parent
REPO_ROOT = ANDROID_DIR.parent
DEFAULT_FONTDATA_RES_PATH = REPO_ROOT / "NP2kai-master" / "font" / "fontdata.res"
DEFAULT_OUT_DIR = ANDROID_DIR / "app" / "src" / "main" / "assets" / "fonts"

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
    if h in (0x2E, 0x2F, 0x74, 0x75, 0x76, 0x77, 0x78, 0x7D, 0x7E, 0x7F):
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


def parse_fontdata_arrays(res_path: Path) -> dict[str, bytes]:
    text = res_path.read_text(encoding="utf-8", errors="ignore")
    arrays: dict[str, bytes] = {}
    pattern = re.compile(r"const\s+UINT8\s+(fontdata_\w+)\s*\[[^\]]*\]\s*=\s*\{(.*?)\};", re.S)
    hex_pat = re.compile(r"0x[0-9a-fA-F]+|\d+")
    for match in pattern.finditer(text):
        name = match.group(1)
        body = match.group(2)
        vals = bytes(int(tok, 0) & 0xFF for tok in hex_pat.findall(body))
        arrays[name] = vals
    return arrays


def write_topdown_byte(buf: bytearray, x_byte: int, y_top: int, byte_val: int) -> None:
    """Write 1 packed byte into bottom-up 2048x2048 1bpp BMP pixel buffer."""
    buf[(BMP_HEIGHT - 1 - y_top) * BMP_LINE_BYTES + x_byte] = byte_val & 0xFF


def read_topdown_byte(buf: bytearray, x_byte: int, y_top: int) -> int:
    return buf[(BMP_HEIGHT - 1 - y_top) * BMP_LINE_BYTES + x_byte]


def _should_skip_dejag(ch: str) -> bool:
    if len(ch) != 1:
        return True
    cp = ord(ch)
    return (0x2190 <= cp <= 0x21FF) or (0x2500 <= cp <= 0x259F)


def _is_simple_8_point(grid: list[list[int]], x: int, y: int, w: int, h: int) -> bool:
    neighbors: list[tuple[int, int]] = []
    for dy in (-1, 0, 1):
        ny = y + dy
        if not (0 <= ny < h):
            continue
        for dx in (-1, 0, 1):
            if dx == 0 and dy == 0:
                continue
            nx = x + dx
            if 0 <= nx < w and grid[ny][nx]:
                neighbors.append((nx, ny))

    if len(neighbors) < 2:
        return False

    nbr_set = set(neighbors)
    visited = {neighbors[0]}
    stack = [neighbors[0]]
    while stack:
        cx, cy = stack.pop()
        for ny in (cy - 1, cy, cy + 1):
            for nx in (cx - 1, cx, cx + 1):
                if (nx, ny) in nbr_set and (nx, ny) not in visited:
                    visited.add((nx, ny))
                    stack.append((nx, ny))
    return len(visited) == len(nbr_set)


def dejag_glyph_rows(rows: list[int], width: int, height: int) -> list[int]:
    """Remove redundant 2px L-shaped stair-step elbows on curves/diagonals while preserving 8-connectivity and square corners."""
    grid: list[list[int]] = [
        [1 if (row_bits & (1 << (width - 1 - x))) else 0 for x in range(width)]
        for row_bits in rows
    ]

    def at(gx: int, gy: int) -> int:
        if 0 <= gx < width and 0 <= gy < height:
            return grid[gy][gx]
        return 0

    for y in range(height):
        for x in range(width):
            if not grid[y][x]:
                continue

            deg4 = at(x - 1, y) + at(x + 1, y) + at(x, y - 1) + at(x, y + 1)
            if deg4 != 2:
                continue

            matched_dx = 0
            matched_dy = 0
            for dx in (-1, 1):
                for dy in (-1, 1):
                    if at(x + dx, y) == 1 and at(x, y + dy) == 1 and at(x - dx, y) == 0 and at(x, y - dy) == 0:
                        matched_dx = dx
                        matched_dy = dy
                        break
                if matched_dx != 0:
                    break

            if matched_dx == 0:
                continue

            # Reject solid 2x2 interior blocks and outer 3-way junctions.
            if at(x + matched_dx, y + matched_dy) != 0 or at(x - matched_dx, y - matched_dy) != 0:
                continue

            # Require a diagonal continuation indicating a curved/slanted stroke elbow.
            if at(x + matched_dx, y - matched_dy) == 0 and at(x - matched_dx, y + matched_dy) == 0:
                continue

            # Guard square architectural corners (e.g. 口, 田, E, L, コ, ロ).
            if at(x + 2 * matched_dx, y) == 1 and at(x, y + 2 * matched_dy) == 1:
                continue

            if not _is_simple_8_point(grid, x, y, width, height):
                continue

            grid[y][x] = 0

    out_rows: list[int] = []
    for y in range(height):
        acc = 0
        for x in range(width):
            if grid[y][x]:
                acc |= 1 << (width - 1 - x)
        out_rows.append(acc)
    return out_rows


def render_glyph_1bpp(
    font: ImageFont.FreeTypeFont,
    ch: str,
    width: int,
    height: int,
    y_offset: int,
    mono_mode: bool = True,
    threshold: int = 112,
) -> list[int]:
    """Render character into width (8 or 16) x height (16) bitmap rows, bit-packed MSB-left, bit=1 for ink."""
    if mono_mode:
        img = Image.new("1", (width, height), 0)
        draw = ImageDraw.Draw(img)
        draw.fontmode = "1"
        draw.text((0, y_offset), ch, font=font, fill=1)
        px = img.load()
        rows: list[int] = []
        for y in range(height):
            acc = 0
            for x in range(width):
                if px[x, y]:
                    acc |= 1 << (width - 1 - x)
            rows.append(acc)
        return rows
    else:
        img = Image.new("L", (width, height), 0)
        draw = ImageDraw.Draw(img)
        draw.text((0, y_offset), ch, font=font, fill=255)
        px = img.load()
        rows = []
        for y in range(height):
            acc = 0
            for x in range(width):
                if px[x, y] >= threshold:
                    acc |= 1 << (width - 1 - x)
            rows.append(acc)
        return rows


class _GdiGlyphRenderer:
    """Windows GDI renderer executing TrueType bytecode hints identically to Windows np21w."""

    def __init__(self, ttf_path: Path, face_name: str = "BIZ UDGothic", height: int = 16) -> None:
        self.gdi32 = ctypes.windll.gdi32
        self.ttf_path = str(ttf_path)
        self.fr_private = 0x10
        added = self.gdi32.AddFontResourceExW(self.ttf_path, self.fr_private, 0)
        if added <= 0:
            raise RuntimeError(f"AddFontResourceExW failed for {self.ttf_path}")

        class LOGFONTW(ctypes.Structure):
            _fields_ = [
                ("lfHeight", wt.LONG),
                ("lfWidth", wt.LONG),
                ("lfEscapement", wt.LONG),
                ("lfOrientation", wt.LONG),
                ("lfWeight", wt.LONG),
                ("lfItalic", wt.BYTE),
                ("lfUnderline", wt.BYTE),
                ("lfStrikeOut", wt.BYTE),
                ("lfCharSet", wt.BYTE),
                ("lfOutPrecision", wt.BYTE),
                ("lfClipPrecision", wt.BYTE),
                ("lfQuality", wt.BYTE),
                ("lfPitchAndFamily", wt.BYTE),
                ("lfFaceName", wt.WCHAR * 32),
            ]

        class BITMAPINFOHEADER(ctypes.Structure):
            _fields_ = [
                ("biSize", wt.DWORD),
                ("biWidth", wt.LONG),
                ("biHeight", wt.LONG),
                ("biPlanes", wt.WORD),
                ("biBitCount", wt.WORD),
                ("biCompression", wt.DWORD),
                ("biSizeImage", wt.DWORD),
                ("biXPelsPerMeter", wt.LONG),
                ("biYPelsPerMeter", wt.LONG),
                ("biClrUsed", wt.DWORD),
                ("biClrImportant", wt.DWORD),
            ]

        self.hdc = self.gdi32.CreateCompatibleDC(0)
        lf = LOGFONTW()
        lf.lfHeight = -height
        lf.lfWeight = 400
        lf.lfCharSet = 128  # SHIFTJIS_CHARSET
        lf.lfQuality = 3    # NONANTIALIASED_QUALITY
        lf.lfPitchAndFamily = 1  # FIXED_PITCH
        lf.lfFaceName = face_name

        self.hfont = self.gdi32.CreateFontIndirectW(ctypes.byref(lf))
        self.old_font = self.gdi32.SelectObject(self.hdc, self.hfont)

        selected = ctypes.create_unicode_buffer(64)
        self.gdi32.GetTextFaceW(self.hdc, 64, selected)
        if selected.value != face_name:
            self.close()
            raise RuntimeError(f"GDI selected '{selected.value}' instead of '{face_name}'")

        self.dib_w = 32
        self.dib_h = 24
        bmi = BITMAPINFOHEADER()
        bmi.biSize = ctypes.sizeof(BITMAPINFOHEADER)
        bmi.biWidth = self.dib_w
        bmi.biHeight = -self.dib_h  # top-down
        bmi.biPlanes = 1
        bmi.biBitCount = 32
        self.bits = ctypes.c_void_p()
        self.hbmp = self.gdi32.CreateDIBSection(
            self.hdc, ctypes.byref(bmi), 0, ctypes.byref(self.bits), 0, 0
        )
        self.old_bmp = self.gdi32.SelectObject(self.hdc, self.hbmp)
        self.gdi32.SetBkMode(self.hdc, 2)  # OPAQUE
        self.gdi32.SetBkColor(self.hdc, 0x000000)
        self.gdi32.SetTextColor(self.hdc, 0xFFFFFF)

    def render(self, ch: str, width: int, height: int = 16) -> list[int]:
        ctypes.memset(self.bits, 0, self.dib_w * self.dib_h * 4)
        self.gdi32.TextOutW(self.hdc, 0, 0, ch, len(ch))
        raw = ctypes.string_at(self.bits, self.dib_w * height * 4)
        rows: list[int] = []
        for y in range(height):
            acc = 0
            row_off = y * self.dib_w * 4
            for x in range(width):
                idx = row_off + x * 4
                lum = (raw[idx + 2] * 77 + raw[idx + 1] * 150 + raw[idx] * 29) >> 8
                if lum >= 128:
                    acc |= 1 << (width - 1 - x)
            rows.append(acc)
        return rows

    def close(self) -> None:
        if getattr(self, "old_bmp", None):
            self.gdi32.SelectObject(self.hdc, self.old_bmp)
            self.old_bmp = None
        if getattr(self, "hbmp", None):
            self.gdi32.DeleteObject(self.hbmp)
            self.hbmp = None
        if getattr(self, "old_font", None):
            self.gdi32.SelectObject(self.hdc, self.old_font)
            self.old_font = None
        if getattr(self, "hfont", None):
            self.gdi32.DeleteObject(self.hfont)
            self.hfont = None
        if getattr(self, "hdc", None):
            self.gdi32.DeleteDC(self.hdc)
            self.hdc = None
        if getattr(self, "ttf_path", None):
            self.gdi32.RemoveFontResourceExW(self.ttf_path, self.fr_private, 0)
            self.ttf_path = ""


def decode_pc98_ank(code: int) -> str | None:
    if code == 0x5C:
        return "¥"
    if code == 0x7E:
        return "~"
    try:
        return bytes([code]).decode("cp932")
    except UnicodeDecodeError:
        return None


def decode_sjis_char(sjis: int) -> str | None:
    b = bytes([(sjis >> 8) & 0xFF, sjis & 0xFF])
    try:
        ch = b.decode("cp932")
        if len(ch) == 1:
            return ch
        return None
    except UnicodeDecodeError:
        return None


def print_ank_sample(buf: bytearray, code: int, label: str) -> None:
    print(f"--- ANK 0x{code:02X} ({label}) ---")
    for y in range(16):
        inv = read_topdown_byte(buf, code, y) ^ 0xFF
        print("".join("#" if (inv & (0x80 >> x)) else "." for x in range(8)))


def print_jis_sample(buf: bytearray, jis: int, label: str) -> None:
    h = (jis >> 8) - 0x20
    l = jis & 0xFF
    print(f"--- JIS 0x{jis:04X} ({label}) ---")
    for y in range(16):
        b0 = read_topdown_byte(buf, h * 2, l * 16 + y) ^ 0xFF
        b1 = read_topdown_byte(buf, h * 2 + 1, l * 16 + y) ^ 0xFF
        word = (b0 << 8) | b1
        print("".join("#" if (word & (0x8000 >> x)) else "." for x in range(16)))


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Generate PC-98 2048x2048 1bpp font.bmp from BIZ UDGothic."
    )
    src_group = parser.add_mutually_exclusive_group(required=True)
    src_group.add_argument(
        "--zip",
        type=Path,
        help="Path to BIZ_UDGothic.zip containing BIZUDGothic-Regular.ttf and OFL.txt.",
    )
    src_group.add_argument(
        "--ttf",
        type=Path,
        help="Path to BIZUDGothic-Regular.ttf directly.",
    )
    parser.add_argument(
        "--ofl",
        type=Path,
        default=None,
        help="Optional path to OFL.txt when using --ttf.",
    )
    parser.add_argument(
        "--fontdata",
        type=Path,
        default=DEFAULT_FONTDATA_RES_PATH,
        help=f"Path to NP2kai fontdata.res (default: {DEFAULT_FONTDATA_RES_PATH})",
    )
    parser.add_argument(
        "--out-dir",
        type=Path,
        default=DEFAULT_OUT_DIR,
        help=f"Output directory for bizud_font.bmp and BIZUDGothic_OFL.txt (default: {DEFAULT_OUT_DIR})",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    fontdata_res_path: Path = args.fontdata
    out_dir: Path = args.out_dir
    out_bmp_path = out_dir / "bizud_font.bmp"
    out_ofl_path = out_dir / "BIZUDGothic_OFL.txt"

    out_dir.mkdir(parents=True, exist_ok=True)
    fontdata = parse_fontdata_arrays(fontdata_res_path)
    for k in ("fontdata_16", "fontdata_29", "fontdata_2a", "fontdata_2b", "fontdata_2c"):
        if k not in fontdata:
            raise RuntimeError(f"Missing {k} in {fontdata_res_path}")

    temp_ttf: Path | None = None
    if args.zip is not None:
        with zipfile.ZipFile(args.zip, "r") as zf:
            out_ofl_path.write_bytes(zf.read("OFL.txt"))
            ttf_bytes = zf.read("BIZUDGothic-Regular.ttf")
        with tempfile.NamedTemporaryFile(suffix=".ttf", delete=False) as tf:
            tf.write(ttf_bytes)
            ttf_path = Path(tf.name)
            temp_ttf = ttf_path
    else:
        ttf_path = args.ttf
        if args.ofl is not None:
            out_ofl_path.write_bytes(args.ofl.read_bytes())

    gdi_renderer: _GdiGlyphRenderer | None = None
    try:
        if platform.system() == "Windows":
            gdi_renderer = _GdiGlyphRenderer(ttf_path, "BIZ UDGothic", 16)
            print("Using Windows GDI NONANTIALIASED_QUALITY @16px (BIZ UDGothic)")
            render_fn = lambda ch, w, h: gdi_renderer.render(ch, w, h)
        else:
            font16 = ImageFont.truetype(str(ttf_path), 16)
            ascent, descent = font16.getmetrics()
            print(f"Using Pillow FreeType fallback @16px metrics: ascent={ascent}, descent={descent}")
            y_off = 0 if ascent <= 14 else -(ascent - 14)
            render_fn = lambda ch, w, h: render_glyph_1bpp(font16, ch, w, h, y_off, mono_mode=True)

        # White background = all bits 1 in font.bmp (fontpc98_read inverts with ~*p)
        buf = bytearray([0xFF]) * BMP_DATA_SIZE

        # 1. Render printable ANK 0x20..0x7E and half-width katakana 0xA1..0xDF
        ank_rendered = 0
        for code in list(range(0x20, 0x7F)) + list(range(0xA1, 0xE0)):
            ch = decode_pc98_ank(code)
            if not ch:
                continue
            rows = render_fn(ch, 8, 16)
            if not _should_skip_dejag(ch):
                rows = dejag_glyph_rows(rows, 8, 16)
            for y, row_bits in enumerate(rows):
                write_topdown_byte(buf, code, y, (~row_bits) & 0xFF)
            ank_rendered += 1

        # 2. Patch PC-98 control / graphic / extended ANK (0x00..0x1F, 0x80..0x9F, 0xE0..0xFF)
        f16 = fontdata["fontdata_16"]
        for block_idx, start_code in enumerate((0x00, 0x80, 0xE0)):
            base = block_idx * 32 * 16
            for offset in range(32):
                code = start_code + offset
                for y in range(16):
                    b = f16[base + offset * 16 + y]
                    write_topdown_byte(buf, code, y, (~b) & 0xFF)

        # 3. Render JIS X 0208 Kanji & symbols (0x21..0x7F x 0x21..0x7E)
        jis_rendered = 0
        for h in range(0x21, 0x80):
            x_idx = h - 0x20
            for l in range(0x21, 0x7F):
                jis = (h << 8) | l
                if not is_pc98_jis(jis):
                    continue
                jis_m = JIS7883.get(jis, jis)
                jis_m = JIS8390.get(jis_m, jis_m)
                sjis = jis2sjis(jis_m)
                ch = decode_sjis_char(sjis)
                if not ch:
                    continue
                rows = render_fn(ch, 16, 16)
                if not _should_skip_dejag(ch):
                    rows = dejag_glyph_rows(rows, 16, 16)
                y_base = l * 16
                for y, word_bits in enumerate(rows):
                    inv = (~word_bits) & 0xFFFF
                    write_topdown_byte(buf, x_idx * 2, y_base + y, (inv >> 8) & 0xFF)
                    write_topdown_byte(buf, x_idx * 2 + 1, y_base + y, inv & 0xFF)
                jis_rendered += 1

        # 4. Patch NEC PC-98 special blocks (0x29/0x2A semi-graphics, 0x2B keisen/box drawing, 0x2C half-width kana/chars)
        def patch_ext_ank(arr: bytes, pos: int) -> None:
            idx = 0
            for j in range(0x21, 0x7F):
                for k in range(16):
                    b = arr[idx]
                    idx += 1
                    write_topdown_byte(buf, pos * 2, j * 16 + k, (~b) & 0xFF)

        patch_ext_ank(fontdata["fontdata_29"], 0x09)
        patch_ext_ank(fontdata["fontdata_2a"], 0x0A)
        patch_ext_ank(fontdata["fontdata_2b"], 0x0B)

        f2c = fontdata["fontdata_2c"]
        idx = 0
        for j in range(0x24, 0x70):
            for k in range(16):
                b0 = f2c[idx]
                b1 = f2c[idx + 1]
                idx += 2
                write_topdown_byte(buf, 0x0C * 2, j * 16 + k, (~b0) & 0xFF)
                write_topdown_byte(buf, 0x0C * 2 + 1, j * 16 + k, (~b1) & 0xFF)

        # 5. Build standard 62-byte 1bpp BMP header + 524,288-byte pixel data
        # BITMAPFILEHEADER (14 bytes)
        bf_header = struct.pack(
            "<2sIHHI",
            b"BM",
            14 + 40 + 8 + BMP_DATA_SIZE,  # 524,350 bytes
            0,
            0,
            14 + 40 + 8,  # 62 bytes
        )
        # BITMAPINFOHEADER (40 bytes)
        bi_header = struct.pack(
            "<IiiHHIIiiII",
            40,
            BMP_WIDTH,
            BMP_HEIGHT,
            1,
            1,
            0,
            BMP_DATA_SIZE,
            0,
            0,
            2,
            0,
        )
        palette = bytes([0x00, 0x00, 0x00, 0x00, 0xFF, 0xFF, 0xFF, 0x00])

        with open(out_bmp_path, "wb") as f:
            f.write(bf_header)
            f.write(bi_header)
            f.write(palette)
            f.write(buf)

        print(f"Generated {out_bmp_path} ({out_bmp_path.stat().st_size} bytes)")
        print(f"ANK rendered: {ank_rendered}, JIS rendered: {jis_rendered}")

        # Verify PC-98 reader section coverage & inspect samples
        print_ank_sample(buf, ord("A"), "A")
        print_ank_sample(buf, ord("g"), "g")
        print_ank_sample(buf, ord("0"), "0")
        print_ank_sample(buf, 0x5C, "YEN")
        print_ank_sample(buf, 0xB1, "ｱ")
        print_jis_sample(buf, 0x2422, "あ")
        print_jis_sample(buf, 0x3441, "漢")
        print_jis_sample(buf, 0x4545, "電")
        print_jis_sample(buf, 0x3F39, "森")
    finally:
        if gdi_renderer is not None:
            gdi_renderer.close()
        if temp_ttf is not None:
            temp_ttf.unlink(missing_ok=True)


if __name__ == "__main__":
    main()
