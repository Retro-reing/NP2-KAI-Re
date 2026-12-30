# NP2 KAI | Re

> [📖 日本語マニュアル](docs/manual_ja.md) | [English Manual](docs/manual_en.md) | [中文说明](docs/manual_zh.md)

Android 向け 2画面 / 1画面対応 PC-9801 / PC-9821 エミュレータ（Neko Project II kai ベース）。  
Dual-screen / single-screen PC-9801 / PC-9821 emulator for Android (based on Neko Project II kai).

**Version**: `1.1.0` | **Developer**: **Retro-reing** — <retro@nextwired.com>  
**姉妹プロジェクト (Retro-reing Clean Series)**: [**QUASI88 | Re** (NEC PC-8801)](https://github.com/Retro-reing/QUASI88-Re) | [**X68K | Re** (Sharp X68000)](https://github.com/Retro-reing/X68K-Re)

If you enjoy the **| Re** series, consider supporting ongoing development on Ko-fi!  
「| Re」シリーズを気に入っていただけましたら、Ko-fi からの応援がとても励みになります。

[![Support on Ko-fi](https://img.shields.io/badge/Ko--fi-Support%20Retro--reing-ff5c9a?style=for-the-badge&logo=ko-fi&logoColor=white)](https://ko-fi.com/retro_reing)
---

## V1.1.0 更新内容 (Changelog)

- **オーディオ DSP ライブ切替＆FF 2倍速安定化**（`X68K | Re` 共通設計）
  - **サウンド・ウォーム（ウォーム LPF）**: 低中域ウォームシェルフ（360Hz）＋ 4次 24dB/oct 3.6kHz アナログ風ローパスフィルタ
  - **モノラル（実機SP）**: 実機内蔵モノラルスピーカー特性（280Hz HPF ＋ 950Hz 筐体共鳴 ＋ 2.9kHz 紙コーン LPF、ON/OFF 聴感音量均一化済み）
  - **ロックフリー SPSC リングバッファ ＋ 4点 Hermite 補間 DRC ＋ アンダーラン・ヒステリシス**: DC ブロッカー、ソフトニークリッパー、クリックレスフェードを搭載し、読み込み集中時の音割れ・途切れを防止
  - **FF（2.0倍速固定）安定化**: スレッド優先度向上・クロック適応ヒステリシス・端数ドリフト防止・FF 中の 2イテレーション毎描画・バッファ低下時の即時キャッチアップに対応
- **UI 3言語対応**: **日本語 / English / 简体中文**（全タブ・全ボタン・セクション・ダイアログ・トースト・シェーダー説明・タッチパッド画面をローカライズ）
- **BIZ UDGothic フォントの品質改善＆ライブ切替（SIL OFL 1.1）**
  - `X68K | Re` と同一の FreeType グレースケール＋しきい値ラスタライズ品質（16×16 / 8×16 は視認性向上のため `threshold=120` 調整）で `assets/fonts/pc98_bizud_font.zbin`（半角 8×8・8×16 / 全角 16×16）を生成
  - ライブマスクオーバーレイ方式へ刷新し、制御コード・NEC 特殊領域（`0x29..0x2C`）・外字（`0x76..0x77`）・キャラクタグラフィック・未収録領域・JIS 8区罫線を実機フォントのまま維持（HLE 動作時は 8区罫線フォールバックを自動適用）
  - **BIOS / FONT 未読込時は UD ゴシックフォントをデフォルトで使用**
- **統一 5カテゴリ ボタンカラーテーマ（`ButtonTheme.kt`）**: `X68K | Re` と共通の色分けに統一
  - **Blue `#2563EB`**: 排他の選択肢（ライブ反映・再起動不要）
  - **Red `#DC2626`**（`↻`）: 変更時に確認・再起動が必要（機種 / クロック / 音源 / PEGC / GDC / リセット）
  - **Teal `#0D9488`**（Load有 `#059669` / 警告 `#D97706`）: 都度の操作（FDD / HDD / CD / Save・Load / 画面入替 / FF・SKIP）
  - **Slate `#475569`**: 普段変えない設定（BIOS / 保存先 / 画像詳細 / ライセンス）
  - **Purple `#7C3AED`⇄`#9333EA`**（`⇄` 太枠）: 2回押しモード切替用（シリーズ共通定義）
- **シリーズ統一 Commercial Bundling ライセンス反映**: 単体（1タイトル）・2タイトルバンドル・3タイトルバンドル（PC-98 + PC-88 + X68000）および同一モデル実機上限 2台ルールを [LICENSE](LICENSE) / [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES) / アプリ内ライセンス表示へ反映

---

## 日本語 (Japanese)

### 主な特徴
- **2画面ネイティブ対応（1画面フォールバックあり）**: 上画面に PC-98 ディスプレイ、下画面にフルキーボード・タッチパッド・ドライブ／設定パネルを分離表示（上下画面入替対応）。
- **クリーンな音源・構成**: **FMGen および GPL コンポーネントを完全排除**。NP2 標準 BSD-3-Clause 音源（OPNGEN / PSG / Rhythm / ADPCM）および `sound/mamebsd`（ymfm BSD-3-Clause）のみを搭載し、個人利用・メーカー同梱とも同一のクリーン構成です。
- **オーディオ DSP（ライブ切替）**: サウンド・ウォーム（低中域シェルフ＋4次 24dB/oct 3.6kHz LPF）および実機モノラルスピーカー特性（280Hz HPF＋950Hz 共鳴＋2.9kHz LPF）をコントロールデッキからリアルタイムに切替可能。
- **多彩な高解像度化・CRT シェーダー**: OpenGL ES 3.0 による Super-xBR、xBR-lv2、Sharp Bilinear、Jinc2-Sharper、CRT-Lottes、CRT-Easymode、LCD-Grid 等（400ライン走査線切替対応）。
- **2種類の倍速モード**: `FF`（BGM等速の 2倍速）および `SKIP`（無音・最速スキップ）。
- **快適なメディア・セーブ管理**:
  - FDD (`.d88`/`.fdi`/`.hdm`/`.nfd`/`.dcp`/`.fim`/`.fix`)、HDD (`.hdi`/`.nhd`/`.vhd`/`.thd`)、CD-ROM (`.iso`/`.cue`/`.ccd`/`.mds`) 対応
  - フォーマット済み 2HD `USERDISK` 自動作成機能
  - ROM ごとのステートセーブ（6スロット、SAF 外部フォルダ保存対応）
  - BIOSフォルダ・最後に開いた ROM フォルダ・ステート保存先のパス引き継ぎ（Android Auto Backup + `np2kai_re_paths.json`）
- **フォントライブ切替**: 実機 BIOS フォルダのフォント ⇄ BIZ UDGothic オーバーレイ `pc98_bizud_font.zbin`（SIL OFL 1.1、BIOS 未読込時はデフォルトで UD フォントを使用、罫線・外字・未収録領域は実機フォントを維持）
- **Android ARM64 コア安定化パッチ（独自改良）**: 上流の `NP2kai-master` ソースを一切変更せず、CMake ビルド時パッチと Android 側制御により、Android ARM64 環境・HDI（MS-DOS 6.20 のプロテクトモード／VM86）での安定性を大幅に改善しています。
  - プロテクトモード／VM86（`VEM486.EXE` / `EMM386.EXE`）割り込み時の `siglongjmp` スタック安全化、例外戻り時の `CPU_REMCLOCK <= 0` ループ防止、`sigsetjmp(..., 0)` 化によるシステムコール負荷削減
  - CS4231（WSS）DMA の符号なしアンダーフローによる無限ループ（ANR）修正、および `dmach == 0xff` 時の範囲外メモリ書き込み防止
  - `ideio` の `exit(1)` によるプロセス強制終了の回避（`cmdabort` 処理へ変更）と、DOS VM86 環境での `biosioemu` 再入競合回避
  - `nevent` のゼロ／負クロック防止、`_NOP` のクロック計上、`pccore_exec` フレーム単位ウォッチドッグ
  - 非ブロッキング UI 入力キュー（`inputMutex`）、`vmMutex` 公平譲歩、大容量 HDI / CD イメージ読み込みのバックグラウンド非同期化
- **UI 言語切替**: 日本語 / English / 简体中文

### 動作環境・対応デバイス
- **OS**: Android 9.0 (API 28) 以上
- **ABI**: `arm64-v8a` / `armeabi-v7a`
- **グラフィックス**: OpenGL ES 3.0 必須
- **動作確認済み端末 (Verified)**:
  - **Retroid Pocket Duo Lite**（2画面 UI、FDD イメージ、MS-DOS 6.20 プロテクトモード／VM86 系 HDI イメージ［`VEM486.EXE` / `EMM386.EXE`］、音声、ステートセーブ確認済み）

### ヒント・既知の注意点
- **86音源専用ソフトの画面表示について**: 音源設定が `86+PCM` または `118`（WSS / CS4231 有効）のままだと、`PPZ8` 等を使う 86音源専用ソフトで画面右上に `01110111` のようなデバッグビットが表示される場合があります。PC-98 本体設定の音源を **`86`** に切り替えて再起動すると表示されず、本来の 86音源で動作します。

### BIOS / ROM に関する注意
本アプリには NEC PC-9801 / PC-9821 の BIOS・FONT・SOUND・2608 WAV ファイルは**一切同梱されていません**。  
内蔵 HLE BIOS（および UD ゴシックフォント）でも動作しますが、実機 ROM を使用する場合はご自身で適法に吸い出したファイルを指定してください。

### ビルド方法（開発者向け）
Android Studio で `android/` フォルダを開いてビルドするか、以下のコマンドを実行してください（Gradle 9.1+ / JDK 17 / Android NDK 28.2）。
```powershell
gradle -p android assembleDebug
```
※ 必要に応じて `python android/tools/generate_bizud_font.py`（または `--zip <path/to/BIZ_UDGothic.zip>`）で `pc98_bizud_font.zbin` を再生成できます。

### ライセンス
- **独自開発部分**: [LICENSE](LICENSE) を参照してください。個人・非商用利用は公式 GitHub からの直接ダウンロードに限り無料です。改変版／フォーク版の公開・再配布、無断の商用同梱は禁止されています。
- **メーカー・販売者向け同梱ライセンス（シリーズ統一・契約書不要）**:
  - **単体（1タイトル）**: 実機 2台提供（送料・関税送付元負担・返却不要） または USD $1,000
  - **2タイトルバンドル**: 実機 2台 ＋ USD $750 または USD $1,800
  - **3タイトルバンドル（PC-98 + PC-88 + X68000）**: 実機 2台 ＋ USD $1,500 または USD $2,500
  - 同一モデルの実機提供はシリーズ全体で**上限 2台**まで（提供済みモデルの追加タイトルは送金オプションまたは差額）。詳細は [LICENSE](LICENSE) をご確認ください。
- **サードパーティ**: [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES) および `android/app/src/main/assets/fonts/BIZUDGothic_OFL.txt` を参照してください。

### 関連プロジェクト
- [**QUASI88 | Re**](https://github.com/Retro-reing/QUASI88-Re) — Android 向け 2画面対応 NEC PC-8801 エミュレータ（100% パーミッシブライセンス構成）
- [**X68K | Re**](https://github.com/Retro-reing/X68K-Re) — Android 向け 2画面対応 Sharp X68000 エミュレータ（100% パーミッシブライセンス構成）

### 連絡先
- Email: <retro@nextwired.com>

---

## English

**Version**: `1.1.0` | **Sister Projects**: [**QUASI88 | Re** (NEC PC-8801)](https://github.com/Retro-reing/QUASI88-Re) | [**X68K | Re** (Sharp X68000)](https://github.com/Retro-reing/X68K-Re)

### What's New in V1.1.0
- **Live Audio DSP Toggles & FF 2.0× Stabilization** (shared with `X68K | Re`):
  - **Warm Sound (Warm LPF)**: Low-mid warmth shelf (360 Hz) + 4-pole 24 dB/oct 3.6 kHz analog-style LPF
  - **Mono (PC-98 SP)**: Internal chassis mono speaker voicing (280 Hz HPF + 950 Hz resonance + 2.9 kHz cone LPF, loudness matched)
  - **Lock-free SPSC ring buffer + 4-point Hermite DRC + underrun hysteresis**: Includes DC blocker, soft-knee clipper, and clickless fade-in/out to prevent crackling during heavy disk I/O
  - **Locked FF 2.0× pacing**: Elevated emulation thread priority, hysteresis-guarded clock adaptation, exact integer audio-clock scaling, 2:1 visual decimation during FF, and immediate buffer catch-up
- **3-Language UI**: **Japanese / English / Simplified Chinese (`简体中文`)** across tabs, buttons, cards, dialogs, toasts, shader names/descriptions, and touchpad
- **Upgraded BIZ UDGothic CGROM Overlay (SIL OFL 1.1)**: Rebuilt as `assets/fonts/pc98_bizud_font.zbin` using the exact same FreeType grayscale rasterization quality as `X68K | Re` (tuned to `threshold=120` for crisper 16×16 / 8×16 PC-98 cells), with live masked switching preserving control blocks, NEC special chars, Gaiji, chargraph, unmapped areas, and JIS Ku 8 box-drawing lines (with automatic Ku 8 fallback in HLE mode). **Defaults to UD Gothic when no BIOS/FONT is loaded.**
- **Unified 5-Category Button Color Theme (`ButtonTheme.kt`)**: Blue (live exclusive), Red (`↻`, confirm & reboot), Teal (per-session actions), Slate (rare setup), Purple (`⇄`, dual-press toggle)
- **Series-Unified Commercial Bundling License**: Updated 1 / 2 / 3-title bundle terms and 2-unit cap across the Retro-reing clean series

### Features
- **Native Dual-Screen Support (with Single-Screen Fallback)**: Dedicated PC-98 display on the upper screen and a full keyboard, touchpad, and drive/settings deck on the lower screen (supports swapping displays).
- **Clean BSD-Only Audio & Zero GPL**: **FMGen and all GPL-licensed components are completely excluded** (including `dosbox-fpu`, `sound/mame`, and `rsemaphore.c`). Audio synthesis uses NP2's BSD-3-Clause OPNGEN / PSG / Rhythm / ADPCM and `sound/mamebsd` (ymfm BSD-3-Clause) only.
- **OpenGL ES 3.0 Upscaling & CRT Shaders**: Super-xBR, xBR-lv2, Sharp Bilinear, Jinc2-Sharper, CRT-Lottes, CRT-Easymode, LCD-Grid, and 400-line scanline toggle.
- **Dual Fast-Forward Modes**: `FF` (2× speed with 1× BGM) and `SKIP` (silent max-speed skip).
- **Media, Save & Convenience Features**:
  - Supports FDD (`.d88`/`.fdi`/`.hdm`/`.nfd`/`.dcp`/`.fim`/`.fix`), HDD (`.hdi`/`.nhd`/`.vhd`/`.thd`), and CD-ROM (`.iso`/`.cue`/`.ccd`/`.mds`)
  - Built-in formatted 2HD `USERDISK` image creator
  - Per-ROM state save slots (6 slots, optional SAF external folder)
  - Persistent BIOS folder, last ROM folder, and state save path across updates/reinstalls (Android Auto Backup + `np2kai_re_paths.json`)
- **Live Font Selection**: BIOS folder font ⇄ BIZ UDGothic CGROM overlay (`pc98_bizud_font.zbin`, SIL OFL 1.1; defaults to UD Gothic when BIOS/FONT is not loaded)
- **Android ARM64 Core Stability Patches**: Keeps upstream `NP2kai-master` completely untouched while applying CMake configure-time patches and Android-side safeguards for MS-DOS 6.20 Protected Mode / VM86 HDI images (`VEM486.EXE` / `EMM386.EXE`), CS4231 DMA underflow, `ideio` `exit(1)`, `nevent` clock guards, and non-blocking UI input queues.
- **UI Language Toggle**: Japanese / English / Simplified Chinese

### System Requirements & Compatibility
- **OS**: Android 9.0 (API 28) or higher
- **ABIs**: `arm64-v8a`, `armeabi-v7a`
- **Graphics**: OpenGL ES 3.0 required
- **Verified Devices**:
  - **Retroid Pocket Duo Lite** (verified dual-screen UI, FDD images, MS-DOS 6.20 Protected Mode / VM86 HDI images with `VEM486.EXE` & `EMM386.EXE`, audio, and state saves)

### Tips & Known Notes
- **86-sound-only software overlay**: When WSS (`86+PCM` or `118`) is enabled, some 86-sound-only software using drivers such as `PPZ8` may print debug bits like `01110111` in the top-right corner of the screen. Switch the sound board to **`86`** in PC-98 Machine Settings and reboot to avoid WSS detection.

### BIOS / ROM Notice
No NEC PC-9801 / PC-9821 BIOS, FONT, SOUND, or 2608 WAV files are bundled with this application.  
Built-in HLE BIOS (with BIZ UDGothic default font) works out of the box. If you use real ROM files, please supply your own legally obtained backups.

### Building from Source
Open the `android/` directory in Android Studio, or run (Gradle 9.1+, JDK 17, Android NDK 28.2):
```powershell
gradle -p android assembleDebug
```
To regenerate the compressed BIZ UDGothic font overlay if needed:
```powershell
python android/tools/generate_bizud_font.py
```

### License
- **Original Work (`NP2 KAI | Re`)**: See [LICENSE](LICENSE). Free for personal, non-commercial use via direct download from the official GitHub repository. Unauthorized forks, redistribution, mirrors, and commercial bundling are prohibited.
- **Manufacturer & Seller Bundling License (Series-Unified, No Contract)**:
  - **Single Title (1 Title)**: **2 retail units** (shipping/duties prepaid, non-returnable) OR **USD $1,000**
  - **Series Bundle (2 Titles)**: **2 retail units + USD $750** OR **USD $1,800**
  - **Series Bundle (3 Titles: PC-98 + PC-88 + X68000)**: **2 retail units + USD $1,500** OR **USD $2,500**
  - Maximum 2 retail units per Covered Model across the entire Retro-reing series. See [LICENSE](LICENSE) for full terms.
- **Third-Party Components**: See [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES) and `android/app/src/main/assets/fonts/BIZUDGothic_OFL.txt`.

### Related Projects
- [**QUASI88 | Re**](https://github.com/Retro-reing/QUASI88-Re) — Clean, 100% permissive-licensed dual-screen NEC PC-8801 emulator for Android
- [**X68K | Re**](https://github.com/Retro-reing/X68K-Re) — Clean, 100% permissive-licensed dual-screen Sharp X68000 emulator for Android

### Contact
- Email: <retro@nextwired.com>
