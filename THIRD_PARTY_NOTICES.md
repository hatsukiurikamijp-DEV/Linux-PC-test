# Third-party notices

## PRoot static Android runtime

The APK build compiles and redistributes PRoot from the following pinned source tree:

- Project: https://github.com/berilevi/proot-static
- Source revision: 6f8ebfd8e24887dfba64c3f2d7d5fe9dc059b60e
- Complete corresponding source: https://codeload.github.com/berilevi/proot-static/tar.gz/6f8ebfd8e24887dfba64c3f2d7d5fe9dc059b60e
- License: GNU General Public License, version 2 (GPL-2.0), as supplied in the upstream COPYING file.
- Build script: tools/build-static-aarch64.sh in that source tree.

The workflow copies the upstream COPYING file into the APK at assets/licenses/PROOT-COPYING. The PRoot executable and loader are packaged under the APK native-library directory so Android can execute them on modern API levels. The PRoot program is distributed under its upstream license; no warranty is provided by this project for that component.

## Debian

The app downloads the official Debian Bookworm slim ARM64 OCI image from Docker Registry at runtime. Debian packages and files retain their respective Debian and upstream licenses. The root filesystem is stored in the app-private directory and is not embedded in the APK.

## Stream Deck interface

The current app implements a virtual software-key interface. It does not include an Elgato hardware driver and is not affiliated with or endorsed by Elgato.

## DroidDeck

DroidDeck is not bundled, launched, or required by the Android app. Its GPL-3.0 repository was reviewed only for general UI and architecture inspiration. No DroidDeck source code, UI artwork, or binary is included in UrikamiOS; the app's implementation and visual assets are independently authored.

## Optional component installers

- KDE Plasma source releases: https://download.kde.org/stable/plasma/ . UrikamiOS installs Debian binary packages from signed APT repositories rather than mixing KDE source tarballs into Bookworm.
- GameHub component reference list: https://github.com/The412Banner/Gamehub-Components . The checked-in `gaming/components.json` is metadata only and does not redistribute GameHub CDN payloads.
- Box64 is built from upstream release v0.4.4: https://github.com/ptitSeb/box64/releases/tag/v0.4.4
- Winetricks is downloaded at pinned revision `f3890f670867b5ffbc3938726db45c0f7d16c8ba`: https://github.com/Winetricks/winetricks/tree/f3890f670867b5ffbc3938726db45c0f7d16c8ba . Winetricks is LGPL-2.1-or-later.
- The uploaded StreamController 1.5.0-beta.16 archive declares GPL-3.0. It is not included or modified; see `streamcontroller/README.md`.
- User-uploaded Box64/Turnip archives are compatibility references only. They are not bundled in the APK or repository because their binary ABIs and GPU requirements differ.


## In-app KDE display backend

The KDE installer adds Xvfb and x11vnc from the Debian signed package repositories. x11vnc is started with loopback-only binding and no external network listener; the Android APK includes an original minimal RFB client and input bridge that connects to that local endpoint. No VNC viewer APK or third-party Android display application is bundled.
