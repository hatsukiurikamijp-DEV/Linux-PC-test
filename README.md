# UrikamiOS + MikuOS

**An Android-integrated Debian environment and Stream Deck workspace. / Androidに統合されたDebian環境とStream Deckワークスペース。**

[English](#english) | [日本語](#日本語)

---

## English

UrikamiOS + MikuOS is a customizable Linux environment for Android, with two desktop identities:

| | UrikamiOS | MikuOS |
|---|---|---|
| Style | Amber / dark, classic bottom-panel layout | Teal / pink, centered floating dock |
| Desktop theme | KDE Plasma customization assets | KDE Plasma customization assets |

### Android app architecture

The Android app no longer requires Termux, Termux:X11, DroidDeck, or a GitHub checkout at runtime.

- **App-managed Debian:** On first launch, the app downloads the official Debian Bookworm ARM64 slim image directly from Docker Registry and installs it into the app-private data directory.
- **Bundled PRoot:** The APK build workflow compiles a static Android ARM64 PRoot runtime and packages it with the app.
- **In-app Linux console:** Start a Debian shell directly inside UrikamiOS. The Debian filesystem and process runtime are owned by the app.
- **Stream Deck workspace:** A built-in 15-key software deck supports editable labels and actions. Long-press a key to configure it.
- **Direct USB support:** The app uses Android USB Host APIs to connect to supported Elgato Stream Deck 15-key models without a separate app.

### Current implementation status

The Debian base runtime and in-app shell are implemented. **The embedded KDE Plasma graphical renderer is not complete yet**, so this build runs Linux commands in the app's console rather than presenting the full Plasma desktop inside an Activity. KDE theme assets and the existing Debian setup scripts remain in the repository for the next integration stage.

Direct physical Stream Deck protocol support currently covers these 15-key models:

- Stream Deck 2019 (PID 0x006D)
- Stream Deck Mk.2 (PID 0x0080)
- Stream Deck Mk.2 Scissor (PID 0x00A5)
- Stream Deck 15-Key Module (PID 0x00B9)

The first-generation PID 0x0060, Stream Deck Mini, XL and Stream Deck + are detected only as unsupported models until their specific protocols are implemented. USB OTG and Android's USB permission prompt are required. See the [official Elgato HID protocol](https://docs.elgato.com/streamdeck/hid/intro/) and [15-key device reference](https://docs.elgato.com/streamdeck/hid/stream-deck-classic/).

### Requirements

- ARM64 Android device (arm64-v8a).
- Internet access for the first Debian runtime download.
- USB OTG for physical Stream Deck hardware.
- Enough free storage for the Debian root filesystem and any Linux packages installed later.

### Build

The GitHub Actions workflow installs Android SDK and NDK, builds the static ARM64 PRoot binary and loader from pinned upstream source, runs repository smoke tests, builds the debug APK and uploads it as an Actions artifact.

The PRoot source is pinned to commit 6f8ebfd8e24887dfba64c3f2d7d5fe9dc059b60e from [berilevi/proot-static](https://github.com/berilevi/proot-static). Its GPL-2.0 notice is packaged in the APK under assets/licenses/PROOT-COPYING; see THIRD_PARTY_NOTICES.md.

Debug APKs are for testing. A release APK requires signing credentials kept outside the repository.

### Important limitations

- Android continues to own the kernel and physical hardware. Debian runs as an unprivileged PRoot userspace; it is not a bootable Linux kernel or virtual machine.
- KDE Plasma/X11 is not yet rendered inside the app.
- The Stream Deck driver is model-specific; unsupported models are not claimed to work.
- Real-device USB, graphics, suspend/resume and performance testing is still required.

---

## 日本語

UrikamiOS + MikuOSは、Android向けにカスタマイズできるLinux環境です。2種類のデスクトップデザインを用意しています。

| | UrikamiOS | MikuOS |
|---|---|---|
| デザイン | アンバー／ダーク、従来型の下部パネル | ティール／ピンク、中央配置のフローティングドック |
| デスクトップテーマ | KDE Plasmaカスタマイズ素材 | KDE Plasmaカスタマイズ素材 |

### Androidアプリの構成

Androidアプリの実行にTermux、Termux:X11、DroidDeck、GitHubからのソース取得は必要ありません。

- **アプリ内Debian:** 初回起動時にDocker Registryから公式Debian Bookworm ARM64 slimイメージを直接ダウンロードし、アプリ専用領域へ展開します。
- **同梱PRoot:** APKのビルド時にAndroid ARM64向け静的PRootとloaderをコンパイルし、APKへ含めます。
- **アプリ内Linuxコンソール:** UrikamiOSから直接Debianシェルを起動できます。
- **Stream Deckワークスペース:** 15キーのソフトウェアデッキを内蔵し、キー名とアクションを編集できます。キーを長押しして設定します。
- **USB直接接続:** Android USB Host APIを使用し、対応するElgato Stream Deckを別アプリなしで接続します。

### 現在の実装状況

Debianベースランタイムとアプリ内シェルは実装済みです。**KDE Plasmaのグラフィカル表示機能はまだ完成していません。** そのため、現在のビルドではActivity内のコンソールでLinuxコマンドを実行します。KDEテーマ素材と既存のDebianセットアップスクリプトは、次の統合作業に向けてリポジトリに残しています。

実機Stream Deckの直接操作は、現在次の15キー機種に対応しています。

- Stream Deck 2019（PID 0x006D）
- Stream Deck Mk.2（PID 0x0080）
- Stream Deck Mk.2 Scissor（PID 0x00A5）
- Stream Deck 15-Key Module（PID 0x00B9）

初代モデルPID 0x0060、Stream Deck Mini、XL、Stream Deck +は、専用プロトコルが実装されるまで未対応として表示します。実機接続にはUSB OTGとAndroidのUSB権限が必要です。[Elgato公式HIDプロトコル](https://docs.elgato.com/streamdeck/hid/intro/)と[15キー機種の仕様](https://docs.elgato.com/streamdeck/hid/stream-deck-classic/)を参照してください。

### 必要環境

- ARM64対応Android端末（arm64-v8a）。
- Debianランタイム初回ダウンロード用のインターネット接続。
- 実機Stream Deckを使う場合はUSB OTG。
- Debian rootfsおよび追加Linuxパッケージ用の空きストレージ。

### ビルド

GitHub ActionsはAndroid SDKとNDKをセットアップし、固定した上流ソースからARM64向け静的PRootとloaderをビルドします。その後、スモークテストとdebug APKのビルドを行い、Actions artifactとして保存します。

PRootのソースは[berilevi/proot-static](https://github.com/berilevi/proot-static)のcommit 6f8ebfd8e24887dfba64c3f2d7d5fe9dc059b60eに固定しています。GPL-2.0のライセンス表示はAPKのassets/licenses/PROOT-COPYINGに含まれます。詳細はTHIRD_PARTY_NOTICES.mdを参照してください。

debug APKはテスト用です。release APKには、リポジトリ外で安全に管理する署名情報が必要です。

### 重要な制限事項

- カーネルと物理ハードウェアは引き続きAndroidが管理します。Debianはroot権限なしのPRoot userspaceで動作し、起動可能なLinuxカーネルや仮想マシンではありません。
- KDE Plasma/X11の画面表示はまだアプリ内に統合されていません。
- Stream Deckのドライバーは機種ごとに異なり、未対応モデルの動作は保証しません。
- USB、グラフィックス、スリープ復帰、性能について実機テストが必要です。

---

## License / ライセンス

See THIRD_PARTY_NOTICES.md for third-party components and license information. / サードパーティ製コンポーネントとライセンスについてはTHIRD_PARTY_NOTICES.mdを参照してください。
