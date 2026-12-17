#!/usr/bin/env bash
# urikami-doctor — kiểm tra máy và phiên Debian trước khi mở desktop.
set -uo pipefail

SHARE="$HOME/.local/share/urikami"
CONF="${URIKAMI_CONF:-$HOME/.config/urikami/runtime.conf}"
[ -f "$CONF" ] && . "$CONF"
DISTRO="${DISTRO:-debian}"
LINUX_USER="${LINUX_USER:-urikami}"
GPU_MODE="${GPU_MODE:-auto}"
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"

ok()   { printf '  \033[1;32m✔\033[0m %s\n' "$*"; }
bad()  { printf '  \033[1;31m✘\033[0m %s\n' "$*"; FAIL=1; }
note() { printf '  \033[1;33m!\033[0m %s\n' "$*"; }
FAIL=0

if [ -f "$SHARE/detect-device.sh" ]; then
  # shellcheck disable=SC1090
  . "$SHARE/detect-device.sh"
else
  # shellcheck disable=SC1091
  . "$(dirname "$0")/detect-device.sh"
fi
urikami_detect

echo "== Thiết bị =="
echo "  Hãng chip: $DEV_VENDOR · GPU: $DEV_GPU · $DEV_CORES nhân · ${DEV_RAM_MB} MB RAM · Android SDK ${DEV_SDK:-?}"
echo "  $DEV_NOTE"
if [ "${DEV_RAM_MB:-0}" -ge 6144 ] 2>/dev/null; then
  ok "RAM đạt mức khuyến nghị (từ 6 GB)"
elif [ "${DEV_RAM_MB:-0}" -ge 4096 ] 2>/dev/null; then
  note "RAM 4–6 GB: có thể chạy desktop nhưng đa nhiệm sẽ hạn chế."
else
  note "RAM dưới 4 GB: KDE có thể chậm hoặc thiếu bộ nhớ."
fi
[ "$(uname -m)" = aarch64 ] && ok "Kiến trúc aarch64" || bad "Cần máy 64-bit (aarch64)."

echo "== Dung lượng =="
# Cùng ngưỡng 8.000.000 KB với install.sh để doctor không báo sai sau khi cài.
free_kb="$(df -Pk "$HOME" 2>/dev/null | awk 'NR==2{print $4}')"
case "$free_kb" in ''|*[!0-9]*) free_kb=0 ;; esac
free_mb=$((free_kb / 1024))
[ "$free_kb" -ge 8000000 ] && ok "Còn trống khoảng ${free_mb} MB" || bad "Cần tối thiểu 8.000.000 KB trống; hiện còn khoảng ${free_mb} MB."

echo "== Thành phần Termux =="
command -v proot-distro >/dev/null 2>&1 && ok "proot-distro" || bad "Thiếu proot-distro (chạy lại install.sh)"
command -v termux-x11 >/dev/null 2>&1 && ok "gói termux-x11-nightly" || bad "Thiếu gói termux-x11-nightly"
command -v pulseaudio >/dev/null 2>&1 && ok "PulseAudio" || note "Thiếu PulseAudio; âm thanh desktop sẽ không hoạt động."

if command -v pm >/dev/null 2>&1 && pm path com.termux.x11 >/dev/null 2>&1; then
  ok "Ứng dụng Termux:X11 đã cài"
else
  note "Chưa xác nhận được APK Termux:X11; hãy cài ứng dụng Android riêng."
fi

if [ -f "$HOME/.termux/termux.properties" ] &&
   grep -Eq '^[[:space:]]*allow-external-apps=true[[:space:]]*$' "$HOME/.termux/termux.properties"; then
  ok "Termux cho phép ứng dụng ngoài gọi RUN_COMMAND"
else
  note "Android app cần allow-external-apps=true trong ~/.termux/termux.properties."
fi

echo "== Debian và KDE =="
if [ -d "$PREFIX/var/lib/proot-distro/containers/$DISTRO/rootfs/etc" ] ||
   [ -d "$PREFIX/var/lib/proot-distro/installed-rootfs/$DISTRO/etc" ]; then
  ok "Rootfs Debian tồn tại"
else
  bad "Chưa tìm thấy Debian rootfs."
fi

if command -v proot-distro >/dev/null 2>&1 &&
   proot-distro login "$DISTRO" --user "$LINUX_USER" -- bash -c '
     test -f /opt/urikami-os/debian/session.sh &&
     command -v startplasma-x11 >/dev/null 2>&1 &&
     command -v dbus-launch >/dev/null 2>&1
   ' >/dev/null 2>&1; then
  ok "Tài khoản $LINUX_USER, script phiên và KDE Plasma sẵn sàng"
else
  bad "Không xác minh được tài khoản $LINUX_USER hoặc KDE/session.sh; chạy lại install.sh."
fi

echo "== Đồ họa =="
case "$GPU_MODE" in
  auto) GPU_MODE="${REC_GPU_MODE:-virgl}" ;;
esac
case "$GPU_MODE" in
  software) ok "Chế độ software được chọn" ;;
  zink)
    if command -v virgl_test_server >/dev/null 2>&1; then
      ok "Zink/VirGL server có sẵn"
    else
      note "Thiếu virgl_test_server; urikami-start sẽ thử fallback."
    fi
    ;;
  virgl|*)
    if command -v virgl_test_server_android >/dev/null 2>&1; then
      ok "VirGL server có sẵn"
    else
      note "Thiếu VirGL server; desktop sẽ dùng software rendering."
    fi
    ;;
esac

echo "== Android 12 trở lên =="
if [ "${DEV_SDK:-0}" -ge 31 ] 2>/dev/null; then
  note "Tắt tối ưu pin cho Termux và cho phép chạy nền để hạn chế Android dừng phiên desktop."
else
  ok "Android dưới 12"
fi

echo
if [ "$FAIL" = 0 ]; then
  echo "Kiểm tra xong. Chạy: urikami-start"
else
  echo "Có mục ✘ cần xử lý trước khi chạy desktop."
  exit 1
fi
