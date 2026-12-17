# KDE Plasma runtime

Official KDE source archive index: https://download.kde.org/stable/plasma/

The current upstream directory lists Plasma **6.8.4** source archives and detached signatures. These `.tar.xz` files are source releases, not standalone ARM64 Debian packages. Building the complete workspace from source also requires a matched Qt 6, KDE Frameworks 6, compiler toolchain and many libraries.

UrikamiOS therefore installs Plasma from Debian's signed APT repositories inside the Bookworm rootfs. The package set includes `plasma-desktop`, `plasma-workspace`, `kwin-x11`, Breeze, System Settings, Dolphin, Konsole and supporting packages. Optional Wayland packages are attempted when available.

The in-app desktop backend uses Xvfb as a private X11 display, starts Plasma in that display, and exports frames through a loopback-only x11vnc endpoint. UrikamiOS contains its own small RFB client and draws the desktop into an Android View; no separate VNC/X11 application is launched. This first renderer uses Mesa llvmpipe software rendering because PRoot cannot replace Android's host GPU driver. Expect lower frame rates on high-resolution screens.
