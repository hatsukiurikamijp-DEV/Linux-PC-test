#!/usr/bin/env bash
# Private KDE X11 session. The app embeds its own RFB display surface;
# x11vnc is bound to loopback only and is not a LAN/remote desktop service.
set -euo pipefail

DISPLAY=:0
export DISPLAY
XVFB_LOG=/tmp/urikami-xvfb.log
VNC_LOG=/tmp/urikami-x11vnc.log
RUNTIME_DIR=/tmp/urikami-runtime-1000

for command in Xvfb x11vnc dbus-run-session runuser startplasma-x11; do
  command -v "$command" >/dev/null 2>&1 || {
    echo "[desktop] Missing $command. Run KDE component installation first." >&2
    exit 10
  }
done

if ! id urikami >/dev/null 2>&1; then
  echo "[desktop] Linux desktop user is missing. Reinstall KDE components." >&2
  exit 11
fi

mkdir -p "$RUNTIME_DIR"
chown urikami:urikami "$RUNTIME_DIR"
chmod 0700 "$RUNTIME_DIR"
rm -f /tmp/.X0-lock

Xvfb "$DISPLAY" -screen 0 1280x800x24 -nolisten tcp -ac -noreset -extension MIT-SHM >"$XVFB_LOG" 2>&1 &
XVFB_PID=$!

cleanup() {
  kill "${VNC_PID:-}" "$XVFB_PID" 2>/dev/null || true
  wait "${VNC_PID:-}" "$XVFB_PID" 2>/dev/null || true
}
trap cleanup EXIT INT TERM

ready=0
for attempt in $(seq 1 60); do
  if ! kill -0 "$XVFB_PID" 2>/dev/null; then
    cat "$XVFB_LOG" >&2 || true
    echo "[desktop] Xvfb stopped before the display became ready." >&2
    exit 12
  fi
  if DISPLAY="$DISPLAY" xdpyinfo >/dev/null 2>&1; then
    ready=1
    break
  fi
  sleep 0.25
done
[ "$ready" = 1 ] || { echo "[desktop] Xvfb display timed out." >&2; exit 13; }

x11vnc -display "$DISPLAY" -rfbport 5901 -localhost -nopw -shared -forever \
  -noxdamage -ncache 0 -repeat -encodings raw -quiet >"$VNC_LOG" 2>&1 &
VNC_PID=$!

for attempt in $(seq 1 40); do
  if ! kill -0 "$VNC_PID" 2>/dev/null; then
    cat "$VNC_LOG" >&2 || true
    echo "[desktop] Local display bridge stopped." >&2
    exit 14
  fi
  if grep -q "PORT=5901" "$VNC_LOG" 2>/dev/null; then break; fi
  sleep 0.25
done

# Disable KWin compositing for Xvfb. Mesa llvmpipe provides a safe software path
# when Android does not expose a DRM device to the unprivileged guest.
if command -v kwriteconfig5 >/dev/null 2>&1; then
  runuser -u urikami -- env HOME=/home/urikami \
    kwriteconfig5 --file /home/urikami/.config/kwinrc \
    --group Compositing --key Enabled false || true
fi

mkdir -p /home/urikami/.cache
chown -R urikami:urikami /home/urikami/.cache
echo "[desktop] Starting KDE Plasma on private display :0 (1280x800)."
runuser -u urikami -- env \
  HOME=/home/urikami USER=urikami LOGNAME=urikami SHELL=/bin/bash \
  DISPLAY="$DISPLAY" XDG_RUNTIME_DIR="$RUNTIME_DIR" \
  XDG_SESSION_TYPE=x11 XDG_CURRENT_DESKTOP=KDE KDE_FULL_SESSION=true \
  DESKTOP_SESSION=plasma LANG=C.UTF-8 QT_X11_NO_MITSHM=1 \
  LIBGL_ALWAYS_SOFTWARE=1 KWIN_COMPOSE=Q \
  dbus-run-session -- startplasma-x11
