#!/usr/bin/env bash
# Install a coherent KDE Plasma package set from Debian's signed repositories.
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive

[ "$(id -u)" -eq 0 ] || { echo "Run inside the app-managed Debian rootfs as root." >&2; exit 1; }

install_group() {
  local package
  if apt-get install -y --no-install-recommends "$@"; then
    return 0
  fi
  echo "[kde] Retrying package group individually; unavailable optional packages will be skipped." >&2
  for package in "$@"; do
    apt-get install -y --no-install-recommends "$package" ||       echo "[kde] Optional package unavailable: $package" >&2
  done
}

echo "[kde] Refreshing Debian package indexes…"
apt-get update
echo "[kde] Installing required in-app X11 display services…"
apt-get install -y --no-install-recommends dbus dbus-x11 xvfb x11vnc x11-utils xauth util-linux passwd
echo "[kde] Installing X11 and Plasma desktop packages…"
install_group xdg-utils xdg-user-dirs xwayland   plasma-desktop plasma-workspace kwin-x11 systemsettings   breeze breeze-icon-theme kde-cli-tools dolphin konsole kwrite   plasma-pa kdialog
echo "[kde] Trying optional Wayland session packages…"
install_group kwin-wayland plasma-workspace-wayland
echo "[kde] Installing fonts and session utilities…"
install_group fonts-noto fonts-noto-color-emoji x11-xserver-utils mesa-utils libgl1-mesa-dri   pulseaudio-utils
if ! id urikami >/dev/null 2>&1; then
  useradd -m -s /bin/bash urikami
fi
for group in audio video; do
  getent group "$group" >/dev/null 2>&1 || groupadd "$group"
done
usermod -aG audio,video urikami
install -d -o urikami -g urikami /home/urikami/.config
apt-get clean
echo "[kde] KDE package installation completed. UrikamiOS can start an in-app desktop session."
