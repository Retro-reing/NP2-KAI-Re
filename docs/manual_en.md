# NP2 KAI | Re — User Manual & Feature Guide

> **Language:** [日本語](manual_ja.md) | **English** | [简体中文](manual_zh.md)

Target Version: **v1.1.0** (Android)

This manual is a **text-based guide to controls and features** written to be easy to follow even if you are unfamiliar with GitHub. All details are based solely on behavior verified in the actual app source code.

---

## 1. Overview

**NP2 KAI | Re** is an emulator app that lets you run NEC **PC-9801 / PC-9821** retro computer software (floppy disk, hard disk, and CD-ROM images) on **Android phones and handheld gaming devices**.  
Based on **Neko Project II kai (NP2kai)**, it is designed to work comfortably on both dual-screen Android handhelds (such as the Retroid Pocket Duo Lite) and standard single-screen phones/tablets.

> * No real PC-98 BIOS, fonts, or game software are **included** with this app.  
> * Even without real BIOS files, you can boot and test using the built-in HLE BIOS and built-in BIZ UDGothic font.

---

## 2. Key Features

- **Native Dual-Screen Support (with Single-Screen Fallback)**
  - Dual-screen devices: Displays the PC-98 screen on the upper display and the keyboard, touchpad, and settings deck (`DISK / Settings`) on the lower display. Supports swapping displays.
  - Single-screen devices: Vertical split with the PC-98 display on top and the control panel on the bottom (toggle the bottom panel on/off using the keyboard icon in the top-right corner).
  - Screen orientation is locked to landscape (`sensorLandscape`).
- **Clean Audio Engine + Audio DSP**
  - Excludes all GPL / LGPL code and FMGen, using only permissively licensed audio cores.
  - Live-toggle **Warm Sound** (analog-style low-mid warmth shelf + 3.6 kHz low-pass filter) and **Mono (PC-98 SP)** (internal speaker voicing).
- **Two Fast-Forward Modes**
  - `FF`: Locked **2× speed** with 1× (normal-speed) BGM (lock-free SPSC + 4-point Hermite DRC reduces crackling and dropouts during disk loading).
  - `SKIP`: **Silent, maximum-speed** skip.
- **10 Upscaling / CRT Shader Filters**
  - OpenGL ES 3.0 shaders including Super-xBR, xBR-lv2, Sharp Bilinear, Jinc2-Sharper, CRT presets, and LCD-Grid, with live-adjustable scanlines, curvature, and more.
- **Broad Media Support & Convenience Tools**
  - Supports FDD (2 drives), HDD (2 slots), and CD-ROM (1 drive).
  - One-tap creation of formatted 2HD blank disks (`USERDISK1.d88`, etc.).
  - Per-ROM state saves (6 slots, optional external folder via SAF).
  - Remembers BIOS folder, last ROM folder, and state save location across updates and reinstalls (Android Auto Backup + `np2kai_re_paths.json`).
- **Live Font Switching (BIOS Font ⇄ UD Gothic)**
  - Switch display fonts with no reboot required.
  - **When BIOS or FONT is not loaded, the built-in UD Gothic (BIZ UDGothic) font is used by default.**
- **Versatile Input Options**
  - Full-layout PC-98 touch keyboard, multi-touch mouse touchpad, 4-mode physical gamepad support, and external USB / Bluetooth keyboards.
- **3-Language UI**
  - Switch instantly between **Japanese (`日本語`) / English / Simplified Chinese (`简体中文`)** across tabs, buttons, dialogs, shader descriptions, and the touchpad.

---

## 3. Requirements & What You Need to Provide

### System Requirements

| Item | Requirement |
| --- | --- |
| OS | Android 9.0 (API 28) or higher |
| CPU Architecture (ABI) | `arm64-v8a` / `armeabi-v7a` |
| Graphics | **OpenGL ES 3.0 required** |
| Orientation | Landscape (`sensorLandscape`) |
| Verified Device (from README) | Retroid Pocket Duo Lite |

### Required (Game / Disk Images)

Please provide your own legally obtained backups in one of the following formats:

| Type | Supported Extensions | Notes |
| --- | --- | --- |
| FDD (Floppy Disk) | `.d88` / `.fdi` / `.hdm` / `.nfd` / `.dcp` / `.fim` / `.fix` | Supports 2 drives (`FDD 1` / `FDD 2`). Depending on their internal headers, `.fim`/`.fix` files are automatically copied internally as `*_conv.xdf` / `.dcp` / `.fdi` / `.d88`. |
| HDD (Hard Disk) | `.hdi` / `.nhd` / `.vhd` / `.thd` | Supports 2 slots (`HDD 1` / `HDD 2`). |
| CD-ROM | `.iso` / `.cue` / `.ccd` / `.mds` | Supports 1 drive. |

### Optional (Real BIOS / FONT / SOUND / Rhythm Audio)

The app works with the **built-in HLE BIOS + built-in UD Gothic font** without real BIOS files. If you want higher compatibility or authentic hardware sound, place your own legally dumped files into a single folder and load them (filenames are case-insensitive):

| Label (in UI) | Recognized Filenames | Purpose |
| --- | --- | --- |
| `BIOS` | `bios.rom` | Real PC-98 BIOS |
| `FONT` | `font.bmp` / `FONT.ROM` / `font.rom` | Real PC-98 font (falls back to built-in UD Gothic when absent) |
| `ITF` | `itf.rom` | Real ITF ROM |
| `SOUND` | `sound.rom` / `sound86.rom` / `sound26.rom` / `sound118.rom` | Sound board ROM |
| `2608WAV` | `2608_bd.wav` and other `2608_*.wav` | OPNA (YM2608) rhythm WAV samples (folder import copies `.rom`, `.wav`, `.bmp`, and `.bin` files) |

> * Files imported from the folder are copied into the app's internal `roms` directory.

---

## 4. Quick Start (From Install to First Boot)

1. **Install the App**  
   Download the APK from the official GitHub **Releases** page and install it on your Android device.
2. **Launch the App**  
   Tap the **NP2 KAI | Re** icon on your home screen.  
   - Dual-screen devices: The control panel (`Keyboard` / `Touchpad` / `DISK / Settings`) opens automatically on the lower display.
   - Single-screen devices: Tap the **`DISK / Settings`** tab at the bottom of the screen.
3. **(Optional) Load Your Real BIOS / FONT Folder**  
   If you have real ROM files, scroll down in `DISK / Settings`, tap **`Select BIOS / FONT Folder`**, and choose the folder containing your ROMs. Once loaded, the app reboots automatically and shows **`✓ BIOS Loaded`**.  
   * If you do not have ROM files, you can skip this step (the built-in HLE BIOS + UD Gothic font will be used).
4. **Select a Game / OS Disk Image**  
   Under `Drives (FDD / HDD / CD-ROM)` in `DISK / Settings`, tap the button for your media (e.g., `Select FDD 1`, `Select HDD 1`, or `Select CD-ROM`) and pick a file.  
   - The file is copied to the app's internal `disks` directory in the background and then mounted.
5. **Boot and Play**  
   If the software does not start automatically after inserting a disk, tap **`↻ Reset`** at the top of `DISK / Settings`.  
   - If needed, adjust the model, CPU clock, or sound board in `PC-98 Hardware Settings` (changing these asks for confirmation and reboots).

---

## 5. Controls & UI Guide

### 5.1 Screen Layout & Top-Right HUD

A compact overlay (HUD) appears in the top-right corner of the game display:

| Element | Meaning / Action |
| --- | --- |
| Speed Badge (left) | Hidden at normal speed. Shows actual speed in yellow during `FF` or red during `SKIP` (e.g., `FF 2.0x` / `SKIP 5.4x`). |
| Drive Access Lamps (center) | Three unlabeled lamps from left to right: **FDD 1 / FDD 2 / HDD**. See the color table below. |
| Blue Keyboard Icon Button (right) | **Dual-screen**: Opens / brings up the lower control screen.<br>**Single-screen**: Shows / hides the bottom control panel. |

#### Drive Access Lamp Colors

| State | FDD (2D / 2DD) | FDD (2HD) | HDD |
| --- | --- | --- | --- |
| Empty / Unmounted | Dark slate gray | Dark slate gray | Dark slate gray |
| Mounted (idle) | Dark red | Dark green | Dark amber |
| Active (reading/writing) | Bright red (glow) | Bright yellow-green (glow) | Bright amber (glow) |

#### Lower Display Top Bar (Dual-Screen Devices)

From left to right: **Drive Lamps** / **Active Shader Name (or speed badge during FF/SKIP)** / **Tab Buttons (`Keyboard` / `Touchpad` / `DISK / Settings`)** / **Clock & Battery (`⚡` when charging)**.  
* On single-screen devices, the bottom strip shows only the 3 tab buttons.

---

### 5.2 Button Color Coding (Unified Theme)

Buttons inside `DISK / Settings` are color-coded by function:

| Color | Role | Examples |
| --- | --- | --- |
| **Blue (`#2563EB`)** | Exclusive / live toggle (no reboot) | Shaders, aspect ratio, gamepad mode, display font, language, Mono / Warm Sound, top tabs |
| **Red (`#DC2626`) + `↻`** | Confirm & reboot (or Reset) | `↻ Reset`, model (PC-9821/PC-9801/EPSON), CPU clock, sound board |
| **Teal (`#0D9488`)** | Frequent per-session actions | `Swap Screens`, `Save1–6`, `Load1–6` (dark green `#059669` + green lamp when data exists), drive selectors, `Create USERDISK` |
| **Amber / Red (Active Alert)** | Stateful running controls | `Pause` (red when paused), `FF` (amber `#D97706` when active), `SKIP` (red `#DC2626` when active) |
| **Slate Gray (`#475569` / `#262D3B`)** | Rare setup & secondary actions | State folder picker / Default, BIOS folder picker, Display Details, slider reset, Licenses, Eject |

---

### 5.3 Touch Keyboard (`Keyboard` Tab)

Features the **full 6-row PC-9801 / PC-9821 layout**, including the top row with `STOP`, `COPY`, `f.1`–`f.10`, `R.UP`, `R.DN`, `INS`, `DEL`, and `CLR`.

| Action / Key | Behavior |
| --- | --- |
| Tap a normal key | Presses / releases the corresponding PC-98 key (multi-touch supported). |
| Slide across keys | Releases the previous key and presses the newly touched key. |
| **Sticky Modifiers** (`CTRL` / `SHIFT` / `GRPH`) | Tap once to latch (**highlighted orange**); automatically releases after pressing the next regular key. Tap again to cancel manually. |
| **Lock Keys** (`CAPS` / `カナ`) | Tap to toggle ON / OFF. A round **green LED** lights up in the top-right corner of the keycap when ON. |

---

### 5.4 Touchpad / PC-98 Bus Mouse (`Touchpad` Tab)

Opening the `Touchpad` tab automatically enables PC-98 mouse input (switching to another tab disables it).

| Gesture / Control | Action |
| --- | --- |
| Drag on pad surface | Moves the mouse cursor. |
| Short single-finger tap | Momentary **Left Click** (under 220 ms, small movement). |
| Short two-finger tap | Momentary **Right Click** (under 220 ms, small movement). |
| Bottom `LEFT CLICK` / `RIGHT CLICK` buttons | Supports hold and drag. |
| Top-right `Sens` button | Cycles sensitivity: **`Low` (0.75×) → `Med` (1.25×, default) → `High` (2.0×)**. |

---

### 5.5 Physical Gamepad

Supports Bluetooth / USB controllers and built-in handheld gamepads. Directions accept the **D-pad, left analog stick, and hat switch**.

#### Common Buttons (All Modes)

| Button | Action |
| --- | --- |
| `L1` | Toggle `FF` (2× speed, 1× BGM) |
| `R1` | `SHIFT` key |
| `START` | `RETURN` key |
| `SELECT` | `ESC` key |

#### Mode Assignments (Switch in `DISK / Settings`)

| Mode Name | Directions | A | B | X | Y |
| --- | --- | --- | --- | --- | --- |
| `Pad: Joystick` (default) | Joypad directions | Btn1 | Btn3 | Btn4 | Btn2 |
| `Pad: Numpad + ZX` | Numpad `8/2/4/6` | `Z` | `X` | `SPACE` | `RETURN` |
| `Pad: Cursor + Spc/Ret` | Arrow keys `↑/↓/←/→` | `SPACE` | `RETURN` | `ESC` | `SHIFT` |
| `Pad: Numpad + Spc/Ret` | Numpad `8/2/4/6` | `SPACE` | `RETURN` | `Z` | `X` |

---

### 5.6 External Physical Keyboard (USB / Bluetooth)

In addition to letters (`A–Z`), digits (`0–9`), numpad keys (`0–9`, `*`, `+`, `.`, `-`, `/`, `=`, `,`, `Enter`), and core keys (`Enter`, `Space`, `Esc`, `Tab`, `Backspace`), the following PC-98 special keys are mapped:

| Physical Keyboard | PC-98 Key |
| --- | --- |
| `F1`–`F10` | `f.1`–`f.10` |
| `F11` / `Break` | `STOP` |
| `F12` | `COPY` |
| `Delete` | `DEL` |
| `Insert` | `INS` |
| `Home` | `CLR` (HOME CLR) |
| `End` | `HELP` |
| `PageUp` / `PageDown` | `R.UP` / `R.DN` (ROLL UP / DOWN) |
| `Shift` / `Ctrl` / `Alt` | `SHIFT` / `CTRL` / `GRPH` |
| `CapsLock` / `ScrollLock` | `CAPS` / `カナ` (toggle) |
| `-` / `=` / `[` / `]` / `\` / `;` / `'` | `-` / `^` / `@` / `[` / `]` / `;` / `:` |
| `,` / `.` / `/` | `,` / `.` / `/` |

> * Physical keyboard arrow keys (`DPAD_*`) are handled by the gamepad mapper rather than the hardware keyboard matrix. For cursor-key input, use the on-screen touch keyboard or select `Pad: Cursor + Spc/Ret`.

---

## 6. Settings Reference (`DISK / Settings` Tab)

`DISK / Settings` is organized into 6 cards from top to bottom.

### 1) Quick Actions / State Save

| Item | Description |
| --- | --- |
| `Pause` / `Resume` | Pauses or resumes emulation and audio. |
| `FF` | Runs at **locked 2× speed** while keeping BGM at normal speed (press again for 1×). |
| `SKIP` | **Silent maximum-speed** skip (press again for 1×). |
| `↻ Reset` | Resets the PC-98 with current settings and mounted media. |
| `Swap Screens` | On dual-screen devices, swaps which display shows the PC-98 screen and control screen. |
| `Mono` (default OFF) | Applies internal chassis mono speaker voicing (280 Hz HPF + 950 Hz resonance + 2.9 kHz LPF), loudness-matched with OFF. |
| `Warm Sound` (default ON) | Adds a low-mid warmth shelf (360 Hz) + 4-pole 24 dB/oct 3.6 kHz low-pass filter for a softer, analog-like sound. |
| `Save1–6` / `Load1–6` | Saves or loads snapshots in slots 1–6 (shows a confirmation dialog). Slots containing data show a **green lamp + dark green `Load` button**. |
| Active ROM Naming | The `<ROM>` prefix in `<ROM>_slot1..6.np2` is chosen in priority order: **HDD 1 → FDD 1 → CD-ROM → HDD 2 → FDD 2** (falls back to `default`). |
| `Select State Save Folder` / `Default` | Optionally save states to a custom external folder (the ROM folder is also allowed). Files are written internally first and then copied to the selected folder. |

### 2) Drives (FDD / HDD / CD-ROM)

| Item | Description |
| --- | --- |
| `Select FDD 1` / `Select FDD 2` / `Eject` | Mount or eject floppy images (`.d88`/`.fdi`/`.hdm`/`.nfd`/`.dcp`/`.fim`/`.fix`). |
| `Select HDD 1` / `Select HDD 2` / `Eject` | Mount or unmount hard disk images (`.hdi`/`.nhd`/`.vhd`/`.thd`). |
| `Select CD-ROM` / `Eject` | Mount or eject CD-ROM images (`.iso`/`.cue`/`.ccd`/`.mds`). |
| `Create USERDISK` | Creates a **formatted 2HD (1.25 MB, FAT12) `.d88` image** in the chosen folder, auto-numbered as `USERDISK1.d88`, `USERDISK2.d88`, etc. (asks for confirmation first). |

### 3) Upscaling / Shader Filters

| Shader Name | Description |
| --- | --- |
| `Nearest (Pixel)` | Crisp integer-free raw pixels |
| `Sharp Bilinear` | Integer prescale with minimal blur |
| `Super-xBR 2-Pass (Hi-Res)` (default) | 2-pass diagonal & edge enhancement |
| `xBR-lv2 (Hi-Res)` | 5×5 edge-directed hi-res scaling |
| `Scale2x / EPX` | 2× pixel-art edge interpolation |
| `Jinc2-Sharper` | Windowed-Sinc upscale (great for Kanji / CG) |
| `PC-98 CRT (Gamma)` | Sharp CRT with EOTF/OETF gamma |
| `CRT-Lottes` | Gaussian scanlines & aperture grille |
| `CRT-Easymode` | Readable sharp PC-monitor CRT |
| `LCD-Grid` | Handheld-style RGB subpixel grid |

| Option | Values / Range | Default |
| --- | --- | --- |
| Aspect Ratio | `4:3 (CRT)` / `16:10 (1:1)` / `Integer` / `Stretch` | `4:3 (CRT)` |
| `Display Details` (collapsible) | Shows live sliders and checkboxes below (all apply immediately). | Collapsed |
| Scanline Strength | 0–100% | 0% (OFF) |
| Mask / Grid | 0–100% | 10% |
| Sharpness | 0–100% | 65% |
| Curvature | 0.00–0.30 | 0.00 |
| Vignette | 0–100% | 8% |
| Chromatic Aberration | 0.0–4.0px | 0.2px |
| `Smoothstep` | ON / OFF | ON |
| `400-line Scanlines` | ON / OFF | OFF |
| `Reset Sliders to Default` / `All Effects OFF` | Restores defaults for the active shader / turns all effects to 0 & OFF. | — |

### 4) PC-98 Hardware Settings (Changes Force a Reboot)

Changing any option here shows a confirmation dialog; tapping **Yes** applies the setting and **forces a reboot** (selecting `PC-9821` automatically enables PEGC 256-Color and GDC 5MHz).

| Item | Options | Default |
| --- | --- | --- |
| Model | `↻ PC-9821` / `↻ PC-9801` / `↻ EPSON` | `PC-9821` |
| CPU Clock | `↻10MHz` / `↻20MHz` / `↻33MHz` / `↻66MHz` / `↻100MHz` / `↻200MHz` | `66MHz` |
| Sound Board | `↻86+PCM` / `↻86` / `↻118` / `↻26K` / `↻SB16` / `↻None` | `86+PCM` |
| `↻ PEGC 256-Color` | ON / OFF | ON |
| `↻ GDC 5MHz` | ON / OFF | ON |

> * Extended memory is internally initialized to **13 MB** (no UI toggle is provided).

### 5) Gamepad / BIOS & FONT

| Item | Description |
| --- | --- |
| Gamepad Modes (4) | See Section 5.5 above. |
| Display Font | Live-switch between **`BIOS Folder Font`** and **`UD Gothic (BIZ UDGothic)`** (no reboot needed). Unless you choose manually, **UD Gothic is automatically used when BIOS and FONT are not both loaded.** |
| Status Badge | Shows red-bordered **`✓ BIOS Loaded`** when `bios.rom` is present, or **`· BIOS Not Loaded (Built-in HLE)`** otherwise. |
| ROM / FONT Status | Shows presence (`✓` / `·`) of `BIOS`, `FONT`, `ITF`, `SOUND`, and `2608WAV`, the active font, and the BIOS folder source. |
| `Select BIOS / FONT Folder` | Picks a folder containing real ROM files, imports them internally, and reboots. |

### 6) Language / Licenses

| Item | Description |
| --- | --- |
| UI Language | `日本語` / `English` / `简体中文` (switches immediately). |
| `Licenses / Credits` | Opens the full in-app license dialog covering NP2 KAI | Re, upstream/third-party components, and the BIZ UDGothic font (SIL OFL 1.1). |

---

## 7. FAQ & Troubleshooting

### Q1. Can I use the app without real BIOS files?
Yes. It boots using the built-in HLE BIOS and built-in UD Gothic font (BIZ UDGothic, SIL OFL 1.1). Only use **`Select BIOS / FONT Folder`** if you want to load your own real ROM dumps.

### Q2. Some 86-sound-only games show debug bits like `01110111` in the top-right corner
When WSS / CS4231 (`86+PCM` or `118`) is enabled, some 86-sound-only titles using drivers such as `PPZ8` may display debug bits. Switch the sound board in `PC-98 Hardware Settings` to **`↻86`** and reboot.

### Q3. I selected a floppy or HDD image, but it did not boot
Tap **`↻ Reset`** at the top of `DISK / Settings`. For older software, switching the model (`PC-9801`), clock (`10MHz`/`20MHz`), or sound board (`26K`/`86`) may also help.

### Q4. How do I create a blank floppy disk for game saves?
Tap **`Create USERDISK (Formatted 2HD)`** in `DISK / Settings` and pick a destination folder. It creates a PC-98-ready 1.25 MB FAT12 `.d88` image named `USERDISK1.d88` (auto-numbered if existing files are found). Mount it in `FDD 2`, etc.

### Q5. Where are state saves stored? Will different games overwrite each other?
Snapshots are automatically separated per game using the filename `<ROM>_slot1..6.np2`. By default, they are saved under the app's `snapshots/<ROM>/` directory. You can also designate an external folder via **`Select State Save Folder`**. Folder paths are preserved across updates via `np2kai_re_paths.json` and Android Auto Backup.

### Q6. Text looks jagged. Which shader is recommended?
Because real PC-98 fonts use a low **16×16 dot matrix** (8×16 half-width), diagonal strokes naturally show pixel steps. For the cleanest text readability, try **`Jinc2-Sharper`** or **`Sharp Bilinear`**.

### Q7. How do I hide the bottom controls on a single-screen phone?
Tap the **blue keyboard icon button** in the top-right corner to toggle the bottom panel on or off.

### Q8. On a dual-screen device, pressing Back hid the lower screen
Pressing Back inside the lower screen (`KeyboardActivity`) moves it to the background instead of closing the app. Tap the **blue keyboard icon button** in the top-right corner of the upper display to bring it back.

### Q9. Can I load older `.np2` state saves?
Yes. Legacy `.np2` snapshots containing older FPU struct layouts or legacy FMGen data are automatically migrated into a compatible temporary copy before loading. If a snapshot fails to load, the emulator resets cleanly to prevent freezing.

### Q10. Why does opening a `.fim` or `.fix` disk create a `*_conv.*` file?
`.fim`/`.fix` images with non-default 256-byte headers or internal DCP/FDI/D88 structures are automatically copied internally as `<name>_conv.<ext>` for compatibility before mounting. Your original file is never modified.
