# NP2 KAI | Re

Android 向け 2画面 / 1画面対応 PC-9801 / PC-9821 エミュレータ（Neko Project II kai ベース）。  
Dual-screen / single-screen PC-9801 / PC-9821 emulator for Android (based on Neko Project II kai).

Copyright (c) 2026 **Retro-reing** — <retro@nextwired.com>

---

## 日本語 (Japanese)

### 主な特徴
- **2画面ネイティブ対応（1画面フォールバックあり）**: 上画面に PC-98 ディスプレイ、下画面にフルキーボード・タッチパッド・ドライブ／設定パネルを分離表示（上下画面入替対応）。
- **クリーンな音源・構成**: **FMGen および GPL コンポーネントを完全排除**。NP2 標準 BSD-3-Clause 音源（OPNGEN / PSG / Rhythm / ADPCM）および `sound/mamebsd`（ymfm BSD-3-Clause）のみを搭載し、個人利用・メーカー同梱とも同一のクリーン構成です。
- **多彩な高解像度化・CRT シェーダー**: OpenGL ES 3.0 による Super-xBR、xBR-lv2、Sharp Bilinear、Jinc2-Sharper、CRT-Lottes、CRT-Easymode、LCD-Grid 等（400ライン走査線切替対応）。
- **2種類の倍速モード**: `FF`（BGM等速の 2倍速）および `SKIP`（無音・最速スキップ）。
- **快適なメディア・セーブ管理**:
  - FDD (`.d88`/`.fdi`/`.hdm`/`.nfd`/`.dcp`/`.fim`/`.fix`)、HDD (`.hdi`/`.nhd`/`.vhd`/`.thd`)、CD-ROM (`.iso`/`.cue`/`.ccd`/`.mds`) 対応
  - フォーマット済み 2HD `USERDISK` 自動作成機能
  - ROM ごとのステートセーブ（6スロット、SAF 外部フォルダ保存対応）
  - BIOSフォルダ・最後に開いた ROM フォルダ・ステート保存先のパス引き継ぎ（Android Auto Backup + `np2kai_re_paths.json`）
- **フォント切替**: 実機 BIOS フォルダのフォント / BIZ UDGothic 改変 16×16 ビットマップフォント（SIL OFL 1.1）
- **Android ARM64 コア安定化パッチ（独自改良）**: 上流の `NP2kai-master` ソースを一切変更せず、CMake ビルド時パッチと Android 側制御により、Android ARM64 環境・HDI（MS-DOS 6.20 のプロテクトモード／VM86）での安定性を大幅に改善しています。
  - プロテクトモード／VM86（`VEM486.EXE` / `EMM386.EXE`）割り込み時の `siglongjmp` スタック安全化、例外戻り時の `CPU_REMCLOCK <= 0` ループ防止、`sigsetjmp(..., 0)` 化によるシステムコール負荷削減
  - CS4231（WSS）DMA の符号なしアンダーフローによる無限ループ（ANR）修正、および `dmach == 0xff` 時の範囲外メモリ書き込み防止
  - `ideio` の `exit(1)` によるプロセス強制終了の回避（`cmdabort` 処理へ変更）と、DOS VM86 環境での `biosioemu` 再入競合回避
  - `nevent` のゼロ／負クロック防止、`_NOP` のクロック計上、`pccore_exec` フレーム単位ウォッチドッグ
  - 非ブロッキング UI 入力キュー（`inputMutex`）、`vmMutex` 公平譲歩、大容量 HDI / CD イメージ読み込みのバックグラウンド非同期化
- **UI 言語切替**: 日本語 / English

### 動作環境・対応デバイス
- **OS**: Android 9.0 (API 28) 以上
- **ABI**: `arm64-v8a` / `armeabi-v7a`
- **グラフィックス**: OpenGL ES 3.0 必須
- **動作確認済み端末 (Verified)**:
  - **Retroid Pocket Duo Lite**（2画面 UI、FDD イメージ、MS-DOS 6.20 プロテクトモード／VM86 系 HDI イメージ［`VEM486.EXE` / `EMM386.EXE`］、音声、ステートセーブ確認済み）

### ヒント・既知の注意点
- **86音源専用ソフトの画面表示について**: 音源設定が `86+PCM` または `118`（WSS / CS4231 有効）のままだと、`PPZ8` 等を使う 86音源専用ソフトで画面右上に `01110111` のようなデバッグビットが表示される場合があります。PC-98 本体設定の音源を **`86`** に切り替えて再起動すると表示されず、本来の 86音源で動作します。
- **今後の調整予定**: 一部のソフトにおいて音楽・効果音に軽微な音割れ感が出ることがあります。ミキサーバランス等の音質調整はリリース後のアップデートで改善予定です。

### BIOS / ROM に関する注意
本アプリには NEC PC-9801 / PC-9821 の BIOS・FONT・SOUND・2608 WAV ファイルは**一切同梱されていません**。  
内蔵 HLE BIOS でも動作しますが、実機 ROM を使用する場合はご自身で適法に吸い出したファイルを指定してください。

### ビルド方法（開発者向け）
Android Studio で `android/` フォルダを開いてビルドするか、以下のコマンドを実行してください（Gradle 9.1+ / JDK 17 / Android NDK 28.2）。
```powershell
gradle -p android assembleDebug
```
※ 必要に応じて `android/tools/generate_bizud_font.py --zip <path/to/BIZ_UDGothic.zip>` でフォント BMP を再生成できます。

### ライセンス
- **独自開発部分**: [LICENSE](LICENSE) を参照してください。個人・非商用利用は公式 GitHub からの直接ダウンロードに限り無料です。改変版／フォーク版の公開・再配布、無断の商用同梱は禁止されています。
- **メーカー・販売者向け同梱ライセンス**: 契約書不要で、対象モデル／エディションごとに **実機 2台提供（送料・関税送付元負担・返却不要）または USD $1,000 送金** により永久同梱ライセンスが自動付与されます。詳細は [LICENSE](LICENSE) をご確認ください。
- **サードパーティ**: [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES) を参照してください。

### 連絡先
- Email: <retro@nextwired.com>

---

## English

### Features
- **Native Dual-Screen Support (with Single-Screen Fallback)**: Dedicated PC-98 display on the upper screen and a full keyboard, touchpad, and drive/settings deck on the lower screen (supports swapping displays).
- **Clean BSD-Only Audio & Zero GPL**: **FMGen and all GPL-licensed components are completely excluded** (including `dosbox-fpu`, `sound/mame`, and `rsemaphore.c`). Audio synthesis uses NP2's BSD-3-Clause OPNGEN / PSG / Rhythm / ADPCM and `sound/mamebsd` (ymfm BSD-3-Clause) only — a single clean build variant for both personal use and manufacturer bundling.
- **OpenGL ES 3.0 Upscaling & CRT Shaders**: Super-xBR, xBR-lv2, Sharp Bilinear, Jinc2-Sharper, CRT-Lottes, CRT-Easymode, LCD-Grid, and 400-line scanline toggle.
- **Dual Fast-Forward Modes**: `FF` (2× speed with 1× BGM) and `SKIP` (silent max-speed skip).
- **Media, Save & Convenience Features**:
  - Supports FDD (`.d88`/`.fdi`/`.hdm`/`.nfd`/`.dcp`/`.fim`/`.fix`), HDD (`.hdi`/`.nhd`/`.vhd`/`.thd`), and CD-ROM (`.iso`/`.cue`/`.ccd`/`.mds`)
  - Built-in formatted 2HD `USERDISK` image creator
  - Per-ROM state save slots (6 slots, optional SAF external folder)
  - Persistent BIOS folder, last ROM folder, and state save path across updates/reinstalls (Android Auto Backup + `np2kai_re_paths.json`)
- **Font Selection**: BIOS folder font or modified BIZ UDGothic 16×16 bitmap font (SIL OFL 1.1)
- **Android ARM64 Core Stability Patches**: Keeps upstream `NP2kai-master` completely untouched while applying CMake configure-time patches and Android-side safeguards to fix real-world crashes and ANRs on Android ARM64, especially with MS-DOS 6.20 Protected Mode / VM86 HDI images:
  - Protected Mode / VM86 (`VEM486.EXE` / `EMM386.EXE`) interrupt `siglongjmp` stack-safety fix, `CPU_REMCLOCK <= 0` exception-return loop guard, and `sigsetjmp(..., 0)` syscall-overhead reduction
  - CS4231 (WSS) DMA unsigned-underflow infinite loop (ANR) fix and `dmach == 0xff` out-of-bounds memory write guard
  - Removal of `ideio` `exit(1)` process termination (safe `cmdabort` fallback) and DOS VM86 `biosioemu` re-entrancy avoidance
  - `nevent` zero/negative clock guards, `_NOP` clock accounting, and `pccore_exec` frame watchdog
  - Non-blocking Android UI input queue (`inputMutex`), `vmMutex` fairness yield, and background-thread media copying to prevent ANRs on large HDI / CD images
- **UI Language Toggle**: Japanese / English

### System Requirements & Compatibility
- **OS**: Android 9.0 (API 28) or higher
- **ABIs**: `arm64-v8a`, `armeabi-v7a`
- **Graphics**: OpenGL ES 3.0 required
- **Verified Devices**:
  - **Retroid Pocket Duo Lite** (verified dual-screen UI, FDD images, MS-DOS 6.20 Protected Mode / VM86 HDI images with `VEM486.EXE` & `EMM386.EXE`, audio, and state saves)

### Tips & Known Notes
- **86-sound-only software overlay**: When WSS (`86+PCM` or `118`) is enabled, some 86-sound-only software using drivers such as `PPZ8` may print debug bits like `01110111` in the top-right corner of the screen. Switch the sound board to **`86`** in PC-98 Machine Settings and reboot to avoid WSS detection.
- **Planned post-release tuning**: Minor audio clipping / harshness may occur on some titles; mixer and output tuning is planned for a post-release update.

### BIOS / ROM Notice
No NEC PC-9801 / PC-9821 BIOS, FONT, SOUND, or 2608 WAV files are bundled with this application.  
Built-in HLE BIOS works out of the box. If you use real ROM files, please supply your own legally obtained backups.

### Building from Source
Open the `android/` directory in Android Studio, or run (Gradle 9.1+, JDK 17, Android NDK 28.2):
```powershell
gradle -p android assembleDebug
```
To regenerate the modified BIZ UDGothic bitmap font if needed:
```powershell
python android/tools/generate_bizud_font.py --zip <path/to/BIZ_UDGothic.zip>
```

### License
- **Original Work (`NP2 KAI | Re`)**: See [LICENSE](LICENSE). Free for personal, non-commercial use via direct download from the official GitHub repository. Unauthorized forks, redistribution, mirrors, and commercial bundling are prohibited.
- **Manufacturer & Seller Bundling License**: No separate written contract required. Provide **two (2) retail units (shipping/duties prepaid, non-returnable) OR USD $1,000** per Covered Model / edition to receive an automatic perpetual bundling license for unmodified official builds. See [LICENSE](LICENSE) for details.
- **Third-Party Components**: See [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES).

### Contact
- Email: <retro@nextwired.com>
