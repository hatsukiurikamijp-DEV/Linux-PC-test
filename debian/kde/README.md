# KDE Plasma runtime

Official KDE source archive index: https://download.kde.org/stable/plasma/

The current upstream directory lists Plasma **6.8.4** source archives and detached signatures. These `.tar.xz` files are source releases, not standalone ARM64 Debian packages. Building the complete workspace from source also requires a matched Qt 6, KDE Frameworks 6, compiler toolchain and many libraries.

UrikamiOS therefore installs Plasma from Debian's signed APT repositories inside the Bookworm rootfs. The package set includes `plasma-desktop`, `plasma-workspace`, `kwin-x11`, Breeze, System Settings, Dolphin, Konsole and supporting packages. Optional Wayland packages are attempted when available.

This avoids mixing individual KDE source tarballs with a Debian binary package set. The Android app still needs its in-app Plasma renderer; installing desktop packages alone does not yet make KDE visible inside the APK.
