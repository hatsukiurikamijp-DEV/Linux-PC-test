#!/usr/bin/env bash
# urikami-start — mở desktop UrikamiOS/MikuOS (chạy trong Termux).
set -u

CONF="${URIKAMI_CONF:-$HOME/.config/urikami/runtime.conf}"
SHARE="$HOME/.local/share/urikami"
# shellcheck disable=SC1090
[ -f "$CONF" ] && . "$CONF"
DISTRO="${DISTRO:-debian}"
LINUX_USER="${LINUX_USER:-urikami}"
GPU_MODE="${GPU_MODE:-auto}"
TMP="${TMPDIR:-${PREFIX:-/data/data/com.termux/files/usr}/tmp}"

say() { printf '\033[1;36m[urikami]\033[0m %s\n' "$*"; }

# Nhận diện SoC/GPU và chọn đường render mặc định.
# shellcheck disable=SC1091
[ -f "$SHARE/detect-device.sh" ] && . "$SHARE/detect-device.sh" && urikami_detect
if [ "$GPU_MODE" = auto ]; then
  GPU_MODE="${REC_GPU_MODE:-virgl}"
fi

cleanup() {
  say "Đang dọn dẹp…"
  am broadcast -a com.termux.x11.ACTION_STOP -p com.termux.x11 >/dev/null 2>&1
  pkill -f 'virgl_test_server' 2>/dev/null
  pkill -f 'termux-x11' 2>/dev/null
  pkill pulseaudio 2>/dev/null
  command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

command -v proot-distro >/dev/null 2>&1 || { echo "Chưa cài proot-distro. Hãy chạy install.sh trước."; exit 1; }
command -v termux-wake-lock >/dev/null 2>&1 && termux-wake-lock

# Dọn tiến trình cũ nếu lần trước thoát không sạch.
pkill -f 'virgl_test_server' 2>/dev/null
pkill -f 'termux-x11' 2>/dev/null
pkill pulseaudio 2>/dev/null
sleep 1

# Âm thanh: Debian kết nối tới PulseAudio qua localhost.
pulseaudio --start --exit-idle-time=-1 \
  --load="module-native-protocol-tcp auth-ip-acl=127.0.0.1 auth-anonymous=1" \
  --load="module-sles-sink" 2>/dev/null

# Máy chủ đồ họa Android-side.
start_gpu_server() {
  case "$GPU_MODE" in
    zink)
      if command -v virgl_test_server >/dev/null 2>&1; then
        MESA_LOADER_DRIVER_OVERRIDE=zink GALLIUM_DRIVER=zink ZINK_DESCRIPTORS=lazy \
          MESA_NO_ERROR=1 MESA_GL_VERSION_OVERRIDE=4.3COMPAT MESA_GLES_VERSION_OVERRIDE=3.2 \
          virgl_test_server --use-egl-surfaceless --use-gles >/dev/null 2>&1 &
        return 0
      fi
      say "Không có máy chủ Zink/VirGL; chuyển sang VirGL."
      GPU_MODE=virgl
      ;&
    virgl)
      if command -v virgl_test_server_android >/dev/null 2>&1; then
        virgl_test_server_android >/dev/null 2>&1 &
        return 0
      fi
      say "Không có VirGL; chuyển sang phần mềm."
      GPU_MODE=software
      ;;
  esac
  return 0
}
start_gpu_server
say "Chế độ đồ họa: $GPU_MODE"

# X server Termux:X11.
termux-x11 :0 >/dev/null 2>&1 &
for _ in $(seq 1 30); do
  [ -S "$TMP/.X11-unix/X0" ] && break
  sleep 0.5
done
if [ ! -S "$TMP/.X11-unix/X0" ]; then
  say "Termux:X11 không khởi động. Hãy cài APK Termux:X11 và chạy urikami-doctor."
  exit 1
fi
am start --user 0 -n com.termux.x11/com.termux.x11.MainActivity >/dev/null 2>&1

say "Đang vào desktop bằng tài khoản $LINUX_USER…"
proot-distro login "$DISTRO" --user "$LINUX_USER" --shared-tmp -- \
  env DISPLAY=:0 PULSE_SERVER=127.0.0.1 URIKAMI_GPU="$GPU_MODE" \
  bash /opt/urikami-os/debian/session.sh
