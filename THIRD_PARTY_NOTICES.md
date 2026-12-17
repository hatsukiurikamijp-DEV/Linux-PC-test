# Third-party notices

## PRoot static Android runtime

The APK build compiles and redistributes PRoot from the following pinned source tree:

- Project: https://github.com/berilevi/proot-static
- Source revision: 6f8ebfd8e24887dfba64c3f2d7d5fe9dc059b60e
- Complete corresponding source: https://codeload.github.com/berilevi/proot-static/tar.gz/6f8ebfd8e24887dfba64c3f2d7d5fe9dc059b60e
- License: GNU General Public License, version 2 (GPL-2.0), as supplied in the upstream COPYING file.
- Build script: tools/build-static-aarch64.sh in that source tree.

The workflow copies the upstream COPYING file into the APK at assets/licenses/PROOT-COPYING. The PRoot program is distributed under its upstream license; no warranty is provided by this project for that component.

## Debian

The app downloads the official Debian Bookworm slim ARM64 OCI image from Docker Registry at runtime. Debian packages and files retain their respective Debian and upstream licenses. The root filesystem is stored in the app-private directory and is not embedded in the APK.

## Elgato Stream Deck

The direct USB implementation follows the publicly documented Elgato Stream Deck HID protocol. UrikamiOS is an independent project and is not affiliated with or endorsed by Elgato.

## DroidDeck

DroidDeck is not bundled, launched, or required by the Android app. No DroidDeck source code or binary is included.
