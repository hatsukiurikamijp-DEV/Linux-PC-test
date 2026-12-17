#!/usr/bin/env bash
# UrikamiOS / MikuOS — bộ cài chạy trong Termux, không cần root.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
. "$ROOT/config/urikami.conf"
DRY_RUN=0
say() { printf '\033[1;36m[urikami]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[cảnh báo]\033[0m %s\n' "$*" >&2; }
die() { printf '\033[1;31m[lỗi]\033[0m %s\n' "$*" >&2; exit 1; }
run() { if [ "$DRY_RUN" = 1 ]; then printf '+ %s\n' "$*"; else "$@"; fi; }

# Cập nhật source theo kiểu giao dịch: giữ bản cũ cho tới khi setup Debian hoàn tất.
INSTALL_TARGET=""
INSTALL_STAGE=""
INSTALL_BACKUP=""
INSTALL_ROLLBACK_ACTIVE=0
INSTALL_HAD_PREVIOUS=0
cleanup_install() {
  local status=$?
  if [ "$DRY_RUN" = 0 ] && [ "$INSTALL_ROLLBACK_ACTIVE" = 1 ]; then
    if [ -n "$INSTALL_TARGET" ]; then rm -rf "$INSTALL_TARGET" || true; fi
    if [ "$INSTALL_HAD_PREVIOUS" = 1 ] && [ -n "$INSTALL_BACKUP" ] &&
       { [ -e "$INSTALL_BACKUP" ] || [ -L "$INSTALL_BACKUP" ]; }; then
      mv "$INSTALL_BACKUP" "$INSTALL_TARGET" ||
        warn "Không tự khôi phục được source cũ; bản dự phòng còn tại: $INSTALL_BACKUP"
    fi
  fi
  if [ "$DRY_RUN" = 0 ] && [ -n "$INSTALL_STAGE" ]; then
    rm -rf "$INSTALL_STAGE" || true
  fi
  return "$status"
}
trap cleanup_install EXIT
while [ $# -gt 0 ]; do
  case "$1" in
    --os) OS_CHOICE="${2:-}"; shift 2 ;;
    --default) DEFAULT_OS="${2:-}"; shift 2 ;;
    --gpu) GPU_MODE="${2:-}"; shift 2 ;;
    --user) LINUX_USER="${2:-}"; shift 2 ;;
    --gaming) INSTALL_GAMING=yes; shift ;;
    --dry-run) DRY_RUN=1; shift ;;
    -h|--help) echo "Dùng: bash install.sh [--os urikami|miku|both] [--default urikami|miku] [--gpu auto|virgl|zink|software] [--user TEN] [--gaming] [--dry-run]"; exit 0 ;;
    *) die "Tham số không hợp lệ: $1" ;;
  esac
done
case "$OS_CHOICE" in urikami|miku|both) ;; *) die "--os phải là urikami, miku hoặc both" ;; esac
case "$DEFAULT_OS" in urikami|miku) ;; *) die "--default phải là urikami hoặc miku" ;; esac
case "$GPU_MODE" in auto|virgl|zink|software) ;; *) die "--gpu không hợp lệ" ;; esac
[[ "$LINUX_USER" =~ ^[a-z_][a-z0-9_-]{0,30}$ ]] || die "Tên người dùng không hợp lệ: $LINUX_USER"
[ "$OS_CHOICE" = both ] || DEFAULT_OS="$OS_CHOICE"
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
if [ "$DRY_RUN" != 1 ]; then
  [ -d /data/data/com.termux/files/usr ] || die "Hãy chạy trong Termux (F-Droid/GitHub)."
  [ "$(uname -m)" = aarch64 ] || die "Cần Android ARM64; kiến trúc hiện tại: $(uname -m)."
  free_kb="$(df -Pk "$HOME" | awk 'NR==2{print $4}')"
  [ "${free_kb:-0}" -ge 8000000 ] || die "Cần ít nhất 8 GB trống."
fi
say "Cài OS=$OS_CHOICE · mặc định=$DEFAULT_OS · GPU=$GPU_MODE · user=$LINUX_USER · gaming=$INSTALL_GAMING"
run pkg update -y
run pkg upgrade -y
run pkg install -y x11-repo
run pkg update -y
run pkg install -y termux-x11-nightly proot-distro pulseaudio virglrenderer-android wget curl python tar procps
if [ "$GPU_MODE" = zink ]; then
  # Các gói Zink cho Termux được phân phối qua TUR.
  run pkg install -y tur-repo
  run pkg update -y
  run pkg install -y mesa-zink virglrenderer-mesa-zink vulkan-loader-android || die "Không cài được Zink; hãy dùng --gpu virgl hoặc software."
fi
find_rootfs() {
  local d
  for d in "$PREFIX/var/lib/proot-distro/containers/$DISTRO/rootfs" "$PREFIX/var/lib/proot-distro/installed-rootfs/$DISTRO"; do
    if [ -d "$d/etc" ] || [ -d "$d/usr" ]; then printf '%s' "$d"; return 0; fi
  done
  return 1
}
ROOTFS="$(find_rootfs || true)"
if [ -n "$ROOTFS" ]; then say "Debian đã có, dùng lại."; else run proot-distro install "$DISTRO" || proot-distro list 2>/dev/null | grep -qw "$DISTRO" || die "Cài Debian thất bại."; fi
ROOTFS="$(find_rootfs || true)"
if [ "$DRY_RUN" = 1 ] && [ -z "$ROOTFS" ]; then ROOTFS="$PREFIX/var/lib/proot-distro/containers/$DISTRO/rootfs"; fi
[ -n "$ROOTFS" ] || die "Không tìm thấy Debian rootfs."
RUNTIME_CONF="OS_CHOICE=\"$OS_CHOICE\"\nDEFAULT_OS=\"$DEFAULT_OS\"\nLINUX_USER=\"$LINUX_USER\"\nGPU_MODE=\"$GPU_MODE\"\nINSTALL_GAMING=\"$INSTALL_GAMING\"\nDISTRO=\"$DISTRO\""
run mkdir -p "$ROOTFS/opt"
if [ "$DRY_RUN" = 1 ]; then
  echo "+ tạo thư mục staging trong $ROOTFS/opt"
  echo "+ tar source -> $ROOTFS/opt/.urikami-os-staging"
  echo "+ kiểm tra debian/setup.sh và ghi config/runtime.conf"
  echo "+ đổi tên atomic urikami-os cũ -> backup, staging -> urikami-os"
else
  INSTALL_TARGET="$ROOTFS/opt/urikami-os"
  INSTALL_STAGE="$ROOTFS/opt/.urikami-os-staging-$$"
  INSTALL_BACKUP="$ROOTFS/opt/.urikami-os-backup-$$"
  mkdir -p "$ROOTFS/opt"
  rm -rf "$INSTALL_STAGE" "$INSTALL_BACKUP"
  mkdir -p "$INSTALL_STAGE"
  if ! tar -C "$ROOT" --exclude=.git -cf - . | tar -C "$INSTALL_STAGE" -xf -; then
    die "Không thể chép source vào thư mục staging; bản cài hiện tại chưa bị thay đổi."
  fi
  [ -f "$INSTALL_STAGE/debian/setup.sh" ] ||
    die "Source staging thiếu debian/setup.sh; bản cài hiện tại chưa bị thay đổi."
  printf '%b\n' "$RUNTIME_CONF" > "$INSTALL_STAGE/config/runtime.conf"

  if [ -e "$INSTALL_TARGET" ] || [ -L "$INSTALL_TARGET" ]; then
    mv "$INSTALL_TARGET" "$INSTALL_BACKUP" ||
      die "Không thể tạo bản dự phòng source hiện tại."
    INSTALL_HAD_PREVIOUS=1
  fi
  INSTALL_ROLLBACK_ACTIVE=1
  mv "$INSTALL_STAGE" "$INSTALL_TARGET" ||
    die "Không thể đưa source mới vào vị trí cài đặt."
fi

if [ "$DRY_RUN" = 1 ]; then
  echo "+ kiểm tra $ROOTFS/opt/urikami-os/debian/setup.sh"
else
  [ -f "$INSTALL_TARGET/debian/setup.sh" ] || die "Thiếu debian/setup.sh sau khi triển khai."
fi
run proot-distro login "$DISTRO" -- bash /opt/urikami-os/debian/setup.sh
run mkdir -p "$HOME/.local/share/urikami" "$HOME/.shortcuts"
run install -Dm755 "$ROOT/termux/detect-device.sh" "$HOME/.local/share/urikami/detect-device.sh"
run install -Dm755 "$ROOT/termux/start-desktop.sh" "$PREFIX/bin/urikami-start"
run install -Dm755 "$ROOT/termux/stop-desktop.sh" "$PREFIX/bin/urikami-stop"
run install -Dm755 "$ROOT/termux/doctor.sh" "$PREFIX/bin/urikami-doctor"
if [ "$DRY_RUN" != 1 ]; then
  mkdir -p "$HOME/.config/urikami"
  conf_tmp="$HOME/.config/urikami/runtime.conf.tmp.$$"
  printf '%b\n' "$RUNTIME_CONF" > "$conf_tmp"
  mv "$conf_tmp" "$HOME/.config/urikami/runtime.conf"

  shortcut_tmp="$HOME/.shortcuts/UrikamiOS.tmp.$$"
  printf '#!/data/data/com.termux/files/usr/bin/bash\nexec urikami-start\n' > "$shortcut_tmp"
  chmod +x "$shortcut_tmp"
  mv "$shortcut_tmp" "$HOME/.shortcuts/UrikamiOS"

  # Cài đặt đã hoàn tất; vô hiệu hóa rollback trước khi dọn backup.
  INSTALL_ROLLBACK_ACTIVE=0
  if [ "$INSTALL_HAD_PREVIOUS" = 1 ]; then
    rm -rf "$INSTALL_BACKUP" ||
      warn "Không xóa được bản dự phòng cũ: $INSTALL_BACKUP"
  fi
fi
say "Cài đặt xong. Chạy urikami-doctor, sau đó urikami-start. Cần cài Termux:X11 APK riêng."
