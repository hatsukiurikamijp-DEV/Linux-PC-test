# UrikamiOS + MikuOS

**A customizable Linux desktop environment running inside Android. / Android上で動作する、カスタマイズ可能なLinuxデスクトップ環境です。**

[English](#english) | [日本語](#日本語)

---

## English

UrikamiOS + MikuOS provides a Debian ARM64 environment with KDE Plasma inside Android, without requiring root access. It includes two switchable desktop themes:

| | UrikamiOS | MikuOS |
|---|---|---|
| Style | Bottom panel, left-side Start menu, system tray and clock | Centered floating dock and waveform-inspired Start button |
| Colors | Amber on a dark background | Teal and pink |
| Desktop | Customized KDE Plasma | Customized KDE Plasma |

> **Important:** This project does not replace Android or run as a full hardware-controlling virtual machine. Android retains control of the kernel and hardware. Linux runs through Termux and proot-distro, with graphics displayed through Termux:X11.

### Requirements

- ARM64 Android device; 6 GB RAM and 8 GB free storage or more are recommended.
- The Debian desktop setup preinstalls **Google Chrome Stable** and **Firefox ESR**.
- Termux installed from [F-Droid](https://f-droid.org/packages/com.termux/) or its [official GitHub releases](https://github.com/termux/termux-app/releases). Do not use the Google Play build.
- The separate **Termux:X11 Android APK** from [official releases](https://github.com/termux/termux-x11/releases). The installer installs the `termux-x11-nightly` companion package inside Termux.
- A Bluetooth or USB keyboard and mouse are recommended for desktop use.

### Installation

In Termux, run:

```bash
pkg update -y
pkg install -y git
git clone https://github.com/hatsukiurikamijp-DEV/Linux-PC-test.git
cd Linux-PC-test
bash install.sh --os both
```

The repository is public, so no GitHub CLI or access token is needed to clone it.

Optional installer arguments:

```bash
bash install.sh --os urikami       # UrikamiOS only
bash install.sh --os miku          # MikuOS only
bash install.sh --os both --default miku
bash install.sh --gpu virgl        # or zink / software
bash install.sh --gaming           # experimental Box64 + Wine
bash install.sh --dry-run          # print planned commands only
```

The first installation downloads Debian and KDE Plasma. Installation time depends on your device and network. Updates are staged with a backup of the previous source; if Debian setup fails, the installer attempts to restore the previous source.

### Daily use

Run the diagnostic command before starting the desktop:

```bash
urikami-doctor
urikami-start
urikami-stop
```

Switch desktop themes from the KDE menu (**Settings → Switch OS**) or run:

```bash
urikami-switch --to urikami
urikami-switch --to miku
```

### Android companion app

The Kotlin Android app provides:

- Device, SoC, RAM and Android-reported Wi-Fi/mobile network information.
- Debian + KDE Plasma installation through Termux, desktop start/stop and diagnostics.
- USB HID discovery, Elgato Stream Deck vendor-ID recognition and Android USB permission requests.
- An option to open DroidDeck if it is installed separately.

Android remains responsible for Wi-Fi, Bluetooth and USB hardware. Debian uses the network connection shared by Android. USB discovery and permission handling do **not** mean that full Stream Deck key or LCD support is implemented.

### Performance and gaming

- `urikami-bench` measures CPU, memory, storage and available GPU information within Android/proot limitations. It does not unlock hardware or imitate AnTuTu scores.
- `urikami-perf status|env|boost` reports performance settings and environment variables. Governor changes require a rooted device and kernel support.
- VirGL is the default GPU path when compatible. Software rendering is the fallback. `--gpu zink` installs Zink packages from TUR and requires a compatible Vulkan driver. Actual acceleration depends on the Android driver, GPU and Mesa.
- `--gaming` installs experimental Box64 + Wine. Proton, Steam and FEX are not automatically integrated. Windows x86/x64 applications are not guaranteed to work on ARM64.

### GitHub Actions and APK

The **Build UrikamiOS APK** workflow runs on pushes to `main` and `feature/**`, pull requests targeting `main`, and manual dispatch. It validates scripts, generates wallpaper assets, builds a debug APK and uploads an artifact with a SHA-256 checksum when successful.

No verified release APK is included in this repository yet. Check the repository's **Actions** tab for the latest build status and available artifacts. Debug APKs are for testing; a release build requires a signing key managed securely outside the source tree.

### Known limitations

- The project has not been validated across a broad range of physical Android devices. KDE, X11 and GPU behavior may vary by manufacturer.
- Stream Deck support currently covers USB HID discovery and Android permission requests only. Button input, LCD output, profiles and bidirectional communication require model-specific protocol implementation.
- Proton and FEX are not automatically installed. ABI compatibility, Vulkan support, drivers and translation layers need further validation.
- Benchmark tools do not overclock devices, bypass thermal limits or increase a phone's physical hardware performance.

### DroidDeck and licensing

DroidDeck is a third-party project whose source package identifies GPL-3.0 licensing. UrikamiOS treats it as an optional external application and reference; DroidDeck source code and binaries are not bundled in this APK. Any future integration of GPL-3.0 code must comply with the license, copyright notices and corresponding source-distribution requirements. See `THIRD_PARTY_NOTICES.md`.

---

## 日本語

UrikamiOS + MikuOSは、root権限を必要とせず、Android上でDebian ARM64とKDE Plasmaを動作させるプロジェクトです。2種類のデスクトップテーマを切り替えて使用できます。

| | UrikamiOS | MikuOS |
|---|---|---|
| デザイン | 下部パネル、左側のスタートメニュー、システムトレイと時計 | 中央に配置されたフローティングドックと波形をイメージしたスタートボタン |
| カラー | ダーク背景にアンバー | ティールとピンク |
| デスクトップ | カスタマイズされたKDE Plasma | カスタマイズされたKDE Plasma |

> **重要:** このプロジェクトはAndroidを置き換えるOSでも、ハードウェア全体を直接制御する仮想マシンでもありません。カーネルとハードウェアはAndroidが管理します。Linux環境はTermuxとproot-distro上で動作し、画面表示にはTermux:X11を使用します。

### 必要環境

- ARM64対応Android端末。RAM 6 GB以上、空きストレージ8 GB以上を推奨します。
- Debianデスクトップ環境には**Google Chrome Stable**と**Firefox ESR**があらかじめインストールされます。
- [F-Droid版Termux](https://f-droid.org/packages/com.termux/)または[公式GitHubリリース](https://github.com/termux/termux-app/releases)からインストールしたTermux。Google Play版は使用しないでください。
- [公式リリース](https://github.com/termux/termux-x11/releases)から別途インストールする**Termux:X11 Android APK**。Termux内のcompanion package `termux-x11-nightly`はインストーラーが導入します。
- デスクトップ操作にはBluetoothまたはUSBキーボード・マウスを推奨します。

### インストール

Termuxを開き、次のコマンドを実行してください。

```bash
pkg update -y
pkg install -y git
git clone https://github.com/hatsukiurikamijp-DEV/Linux-PC-test.git
cd Linux-PC-test
bash install.sh --os both
```

このリポジトリは公開されているため、cloneにGitHub CLIやアクセストークンは必要ありません。

インストーラーのオプション:

```bash
bash install.sh --os urikami       # UrikamiOSのみ
bash install.sh --os miku          # MikuOSのみ
bash install.sh --os both --default miku
bash install.sh --gpu virgl        # zink / softwareも選択可能
bash install.sh --gaming           # 実験的なBox64 + Wine
bash install.sh --dry-run          # 実行予定コマンドの表示のみ
```

初回インストールではDebianとKDE Plasmaをダウンロードします。所要時間は端末とネットワーク環境によって異なります。アップデート時は新しいソースを一時領域に展開し、以前のソースをバックアップします。Debianのセットアップに失敗した場合、以前のソースへの復元を試みます。

### 日常的な使い方

デスクトップを起動する前に診断コマンドを実行してください。

```bash
urikami-doctor
urikami-start
urikami-stop
```

KDEメニューの **設定 → OS切り替え**、または次のコマンドでテーマを切り替えられます。

```bash
urikami-switch --to urikami
urikami-switch --to miku
```

### Androidコンパニオンアプリ

Kotlin製Androidアプリには次の機能があります。

- 端末、SoC、RAM、Androidが提供するWi-Fi／モバイルネットワーク情報の表示。
- Termux経由でのDebian + KDE Plasmaのインストール、デスクトップの起動・停止、診断。
- USB HIDデバイスの検出、Elgato Stream DeckのVendor ID認識、AndroidのUSB権限リクエスト。
- DroidDeckが別途インストールされている場合に起動する機能。

Wi-Fi、Bluetooth、USBなどのハードウェアは引き続きAndroidが管理します。DebianはAndroidから共有されたネットワークを使用します。USBデバイスの検出や権限取得は、Stream DeckのボタンやLCDが完全にサポートされていることを意味しません。

### パフォーマンスとゲーム

- `urikami-bench`はAndroid/prootの制限内でCPU、メモリ、ストレージ、利用可能なGPU情報を測定します。ハードウェアの制限を解除したり、AnTuTuのスコアを再現したりするものではありません。
- `urikami-perf status|env|boost`でパフォーマンス設定と環境変数を確認できます。CPU governorの変更にはroot権限とカーネル側の対応が必要です。
- 互換性がある場合、GPU描画にはVirGLを使用します。非対応時はソフトウェアレンダリングに切り替えます。`--gpu zink`はTURからZinkパッケージを追加し、対応するVulkanドライバーが必要です。実際のGPUアクセラレーションはAndroid側のドライバー、GPU、Mesaに依存します。
- `--gaming`は実験的なBox64 + Wineをインストールします。Proton、Steam、FEXは自動統合されません。ARM64端末でWindows x86/x64アプリが動作する保証はありません。

### GitHub ActionsとAPK

**Build UrikamiOS APK**ワークフローは、`main`および`feature/**`へのpush、`main`を対象とするPull Request、手動実行で起動します。スクリプトの検証、壁紙アセットの生成、debug APKのビルドを行い、成功するとSHA-256チェックサム付きのartifactをアップロードします。

現時点で、このリポジトリには検証済みのリリースAPKは含まれていません。最新のビルド状況とartifactはGitHubの**Actions**タブで確認してください。debug APKはテスト用です。リリースビルドには、ソースコードとは別に安全に管理された署名鍵が必要です。

### 現在の制限事項

- 多数の実機Android端末での動作検証はまだ完了していません。KDE、X11、GPUの動作はメーカーや機種によって異なる場合があります。
- Stream Deckは現在、USB HIDの検出とAndroidの権限リクエストまで対応しています。ボタン入力、LCD表示、プロファイル、双方向通信には機種ごとのプロトコル実装が必要です。
- ProtonとFEXは自動インストールされません。ABI互換性、Vulkan対応、ドライバー、命令変換レイヤーの追加検証が必要です。
- ベンチマークツールは端末のオーバークロック、熱制限の回避、スマートフォン本来のハードウェア性能の向上を行いません。

### DroidDeckとライセンス

DroidDeckはサードパーティ製プロジェクトであり、提供されたソースパッケージにはGPL-3.0ライセンスが記載されています。UrikamiOSでは任意の外部アプリケーションおよび参考プロジェクトとして扱い、このAPKにDroidDeckのソースコードやバイナリは同梱していません。将来GPL-3.0コードを統合する場合は、ライセンス、著作権表示、対応するソースコード提供義務を遵守する必要があります。詳細は`THIRD_PARTY_NOTICES.md`を参照してください。

---

## License / ライセンス

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for third-party components and their licenses. / サードパーティ製コンポーネントとライセンスについては[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)を参照してください。
