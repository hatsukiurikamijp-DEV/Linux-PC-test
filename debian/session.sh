#!/usr/bin/env bash
# Khởi động phiên KDE Plasma X11 bên trong Debian/proot.
set -euo pipefail

GPU="${URIKAMI_GPU:-virgl}"
export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/tmp/runtime-$(id -u)}"
mkdir -p "$XDG_RUNTIME_DIR"
chmod 700 "$XDG_RUNTIME_DIR"

export XDG_SESSION_TYPE=x11
export XDG_CURRENT_DESKTOP=KDE
export KDE_FULL_SESSION=true
export DESKTOP_SESSION=plasma
export LANG="${LANG:-vi_VN.UTF-8}"
export XMODIFIERS=@im=fcitx
export QT_IM_MODULE=fcitx
export GTK_IM_MODULE=fcitx

case "$GPU" in
  virgl|zink)
    # Guest-side virpipe talks to the Android-side VirGL/Zink server.
    export GALLIUM_DRIVER=virpipe
    export VTEST_SOCKET_NAME=/tmp/.virgl_test
    export MESA_GL_VERSION_OVERRIDE=4.3COMPAT
    export MESA_GLES_VERSION_OVERRIDE=3.2
    export MESA_NO_ERROR=1
    export LIBGL_DRI3_DISABLE=1
    export KWIN_COMPOSE=O2
    ;;
  *)
    export LIBGL_ALWAYS_SOFTWARE=1
    export GALLIUM_DRIVER=llvmpipe
    export MESA_LOADER_DRIVER_OVERRIDE=llvmpipe
    export KWIN_COMPOSE=Q
    ;;
esac

export MAKEFLAGS="-j$(nproc 2>/dev/null || echo 4)"
(
  sleep 8
  command -v fcitx5 >/dev/null 2>&1 && fcitx5 -d >/dev/null 2>&1
) &
exec dbus-launch --exit-with-session startplasma-x11
