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
- **Bundled PRoot:** The APK build workflow compiles a static Android ARM64 PRoot executable and loader, then packages them as extracted APK native libraries. This avoids Android 10+ exec restrictions on binaries copied into the app's ordinary data directory.
- **In-app KDE Plasma:** The app starts a private Xvfb display and Plasma session inside Debian, then renders the local framebuffer in its own Android View with an internal RFB client. No external X11 or VNC application is needed.
- **Stream Deck workspace:** A built-in 15-key software deck supports editable labels and actions. Long-press a key to configure it.
- **Virtual Stream Deck:** A 15-key software deck runs inside the app. This build focuses on the virtual interface; physical USB hardware is outside the current scope.

### Current implementation status

The Debian base runtime and in-app shell are implemented. The KDE desktop is started in a private Xvfb display and shown in an Android View through an in-app RFB client; no external desktop/VNC app is required. This initial backend uses software rendering (llvmpipe), so it is a compatibility renderer, not yet a direct native Android/Wayland GPU compositor.

The virtual Stream Deck provides a 5×3 key grid with editable labels and action assignments. Account sign-in is not wired yet because the identity provider still needs to be confirmed.


### KDE and Windows compatibility components

The app's **Components** tab can now launch the bundled KDE package installer and the optional Windows compatibility setup directly inside the app-managed Debian rootfs. KDE packages come from Debian's signed APT repositories; see [KDE setup notes](debian/kde/README.md) and the [official KDE source archive index](https://download.kde.org/stable/plasma/). The gaming setup includes Wine, Box64, DXVK, VKD3D and Visual C++ 2022 through Winetricks. Component metadata is in [gaming/components.json](gaming/components.json).

These installers are opt-in because they require large downloads, storage and build time. After installing KDE packages, the Linux tab can launch the desktop inside UrikamiOS. The current backend is software-rendered; direct Vulkan/Turnip acceleration remains a separate host-driver integration. Turnip drivers are not copied into PRoot because they must match the Android host GPU/driver ABI.

For Elgato hardware on a full Linux PC, see [the udev rule](udev/99-urikami-streamdeck.rules). Android instead uses its USB Host permission flow; udev rules do not apply inside Android/PRoot. [StreamController notes](streamcontroller/README.md) document the separate GPL-3.0 Linux app reference.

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
- The first in-app KDE backend uses software rendering via Mesa llvmpipe; Vulkan/Turnip GPU acceleration is not wired into the Android host.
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

Debianベースランタイムとアプリ内シェルは実装済みです。**KDE PlasmaはUrikamiOS内で表示できます。** Debian内のXvfb上でPlasmaを起動し、内蔵RFBクライアントが画面をAndroid Viewに描画します。初期バックエンドはllvmpipeによるソフトウェア描画です。

実機Stream Deckの直接操作は、現在次の15キー機種に対応しています。

- Stream Deck 2019（PID 0x006D）
- Stream Deck Mk.2（PID 0x0080）
- Stream Deck Mk.2 Scissor（PID 0x00A5）
- Stream Deck 15-Key Module（PID 0x00B9）

初代モデルPID 0x0060、Stream Deck Mini、XL、Stream Deck +は、専用プロトコルが実装されるまで未対応として表示します。実機接続にはUSB OTGとAndroidのUSB権限が必要です。[Elgato公式HIDプロトコル](https://docs.elgato.com/streamdeck/hid/intro/)と[15キー機種の仕様](https://docs.elgato.com/streamdeck/hid/stream-deck-classic/)を参照してください。


### KDEとWindows互換コンポーネント

アプリの**Components**タブから、アプリ管理Debian rootfs内へKDEパッケージとWindows互換環境を直接インストールできます。KDEはDebian署名付きAPTリポジトリを使用します。[KDEセットアップ](debian/kde/README.md)と[公式KDEソース一覧](https://download.kde.org/stable/plasma/)を参照してください。Windows環境はWine、Box64、DXVK、VKD3D、WinetricksのVisual C++ 2022で構成します。

これらのインストールは大容量ダウンロードとストレージを必要とするため、ユーザーが明示的に実行します。KDEはPlasmaパッケージのインストール後、LinuxタブからUrikamiOS内で起動できます。初期バックエンドはソフトウェア描画で、Turnip/VulkanによるGPUアクセラレーションはまだ統合されていません。TurnipドライバーはAndroidホストのGPU/ABIに依存するため、PRootへ無条件にコピーしません。

フルLinux PCでElgato機器を使う場合は[udevルール](udev/99-urikami-streamdeck.rules)を参照してください。Android/PRootではudevではなくUSB Host APIの権限を使用します。[StreamControllerの説明](streamcontroller/README.md)も参照してください。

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
- KDEの初期表示バックエンドはllvmpipeによるソフトウェア描画です。
- Stream Deckのドライバーは機種ごとに異なり、未対応モデルの動作は保証しません。
- USB、グラフィックス、スリープ復帰、性能について実機テストが必要です。

---

## License / ライセンス

See THIRD_PARTY_NOTICES.md for third-party components and license information. / サードパーティ製コンポーネントとライセンスについてはTHIRD_PARTY_NOTICES.mdを参照してください。
