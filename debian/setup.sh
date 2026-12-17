#!/usr/bin/env bash
# Chạy TRONG Debian (proot), quyền root: cài KDE Plasma, công cụ và theme.
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
. "$HERE/config/urikami.conf"
[ -f "$HERE/config/runtime.conf" ] && . "$HERE/config/runtime.conf"
export DEBIAN_FRONTEND=noninteractive
say()  { printf '\033[1;36m[debian]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[cảnh báo]\033[0m %s\n' "$*" >&2; }
install_pkgs() {
  if apt-get install -y --no-install-recommends "$@"; then return 0; fi
  warn "Cài cả cụm bị lỗi, thử từng gói…"
  local p
  for p in "$@"; do apt-get install -y --no-install-recommends "$p" || warn "Bỏ qua gói: $p"; done
}
say "Cập nhật danh sách gói…"
apt-get update
apt-get -y upgrade
say "Cài hệ thống nền…"
install_pkgs sudo locales procps dbus dbus-x11 xdg-utils xdg-user-dirs \
  ca-certificates curl wget git python3 python3-pyqt6 librsvg2-bin \
  x11-utils x11-xserver-utils mesa-utils libgl1-mesa-dri \
  pulseaudio-utils fonts-noto fonts-noto-color-emoji
say "Cài KDE Plasma (rút gọn, không có màn hình đăng nhập)…"
install_pkgs plasma-desktop plasma-workspace kwin-x11 systemsettings \
  breeze breeze-icon-theme kde-cli-tools kde-config-gtk-style \
  dolphin konsole kwrite plasma-pa kdialog kwin-wayland xwayland plasma-workspace-wayland
say "Cài công cụ gõ tiếng Việt…"
install_pkgs fcitx5 fcitx5-unikey fcitx5-frontend-gtk3 fcitx5-frontend-qt6

say "Cài Firefox ESR…"
install_pkgs firefox-esr

say "Cài Google Chrome Stable theo kiến trúc Debian…"
install_google_chrome() {
  local arch deb
  arch="$(dpkg --print-architecture)"
  case "$arch" in
    amd64|arm64) ;;
    *)
      warn "Google Chrome Stable không có gói cho kiến trúc $arch; Firefox ESR vẫn được cài."
      return 0
      ;;
  esac

  deb="/tmp/google-chrome-stable-${arch}.deb"
  if ! curl -fL --retry 3 --connect-timeout 20 \
    "https://dl.google.com/linux/direct/google-chrome-stable_current_${arch}.deb" \
    -o "$deb"; then
    rm -f "$deb"
    warn "Không tải được Google Chrome Stable cho $arch; Firefox ESR vẫn dùng được."
    return 0
  fi

  if apt-get install -y --no-install-recommends "$deb"; then
    say "Đã cài Google Chrome Stable ($arch)."
  else
    warn "Cài Google Chrome Stable thất bại; Firefox ESR vẫn dùng được."
  fi
  rm -f "$deb"
}
install_google_chrome
say "Ngôn ngữ và múi giờ…"
sed -i 's/^# *\(en_US.UTF-8\)/\1/; s/^# *\(vi_VN.UTF-8\)/\1/' /etc/locale.gen
locale-gen || warn "locale-gen lỗi (không nghiêm trọng)"
ln -sf /usr/share/zoneinfo/Asia/Ho_Chi_Minh /etc/localtime || true
echo "LANG=vi_VN.UTF-8" > /etc/default/locale
say "Tạo tài khoản $LINUX_USER…"
# Một số minimal rootfs không có sẵn các nhóm audio/video.
for group in sudo audio video; do
  getent group "$group" >/dev/null 2>&1 || groupadd "$group"
done
if ! id "$LINUX_USER" >/dev/null 2>&1; then
  useradd -m -s /bin/bash -G sudo,audio,video "$LINUX_USER"
  passwd -d "$LINUX_USER" >/dev/null
else
  usermod -aG sudo,audio,video "$LINUX_USER"
fi
echo "$LINUX_USER ALL=(ALL) NOPASSWD:ALL" > /etc/sudoers.d/urikami
chmod 440 /etc/sudoers.d/urikami
say "Cấu hình phù hợp proot…"
install -Dm644 "$HERE/debian/xdg/kscreenlockerrc" /etc/xdg/kscreenlockerrc
install -Dm644 "$HERE/debian/xdg/baloofilerc" /etc/xdg/baloofilerc
install -Dm755 "$HERE/debian/session.sh" /opt/urikami-os/debian/session.sh
say "Cài công cụ UrikamiOS…"
install -Dm755 "$HERE/os/common/urikami-switch" /usr/local/bin/urikami-switch
install -Dm755 "$HERE/os/common/urikami-bench" /usr/local/bin/urikami-bench
install -Dm755 "$HERE/os/common/urikami-perf" /usr/local/bin/urikami-perf
install -Dm644 "$HERE/os/common/urikami-switch.desktop" /usr/share/applications/urikami-switch.desktop
install -Dm644 "$HERE/os/common/urikami-firstrun.desktop" /etc/xdg/autostart/urikami-firstrun.desktop
say "Sinh tài nguyên giao diện (SVG → PNG, bảng màu, icon)…"
python3 "$HERE/tools/gen_assets.py"
say "Cài giao diện: $OS_CHOICE (mặc định: $DEFAULT_OS)…"
bash "$HERE/debian/install-os.sh" "$OS_CHOICE" "$DEFAULT_OS"
if [ "${INSTALL_GAMING:-no}" = yes ]; then
  say "Cài môi trường chơi game (thử nghiệm)…"
  bash "$HERE/gaming/setup-gaming.sh" "$LINUX_USER" || warn "Cài game chưa xong; có thể chạy lại script setup-gaming.sh."
fi
apt-get clean
say "Hoàn tất cài đặt trong Debian."
