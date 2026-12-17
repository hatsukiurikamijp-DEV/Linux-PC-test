#!/usr/bin/env bash
# Môi trường chơi game THỬ NGHIỆM trong Debian (proot): box64 + Wine x86_64.
# Chạy lại: sudo bash /opt/urikami-os/gaming/setup-gaming.sh [tên-user]
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
USER_NAME="${1:-${LINUX_USER:-urikami}}"
say() { printf '\033[1;36m[game]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[cảnh báo]\033[0m %s\n' "$*" >&2; }
[ "$(id -u)" = 0 ] || { echo "Cần chạy bằng root (sudo)." >&2; exit 1; }
[ "$(uname -m)" = aarch64 ] || { echo "Chỉ dành cho ARM64." >&2; exit 1; }
say "Cài công cụ nền…"
apt-get update
apt-get install -y --no-install-recommends ca-certificates curl wget git cmake build-essential python3 xz-utils winbind cabextract || true
if ! command -v box64 >/dev/null 2>&1; then
  if ! apt-get install -y --no-install-recommends box64; then
    say "Kho Debian không có box64, build từ mã nguồn…"
    tmp="$(mktemp -d)"
    git clone --depth 1 https://github.com/ptitSeb/box64 "$tmp/box64"
    mkdir -p "$tmp/box64/build"
    (cd "$tmp/box64/build" && cmake .. -DARM_DYNAREC=ON -DCMAKE_BUILD_TYPE=RelWithDebInfo && make -j"$(nproc)" && make install)
    rm -rf "$tmp"
  fi
fi
command -v box64 >/dev/null 2>&1 || { warn "Cài box64 thất bại."; exit 1; }
dpkg --add-architecture amd64 || true
apt-get update || true
apt-get install -y --no-install-recommends libc6:amd64 libstdc++6:amd64 libx11-6:amd64 libxext6:amd64 libfreetype6:amd64 libgl1:amd64 2>/dev/null || warn "Thiếu một số thư viện amd64."
WINE_DIR=/opt/wine-x86_64
if [ ! -x "$WINE_DIR/bin/wine64" ]; then
  url="$(python3 - <<'PY'
import json, re, urllib.request
req=urllib.request.Request("https://api.github.com/repos/Kron4ek/Wine-Builds/releases?per_page=30",headers={"User-Agent":"urikami-os"})
for rel in json.load(urllib.request.urlopen(req,timeout=30)):
 for a in rel.get("assets",[]):
  if re.fullmatch(r"wine-[\d.]+-amd64\.tar\.xz",a["name"]):
   print(a["browser_download_url"]);raise SystemExit
PY
)"
  [ -n "$url" ] || { warn "Không tìm thấy bản Wine phù hợp."; exit 1; }
  tmp="$(mktemp -d)"; wget -q -O "$tmp/wine.tar.xz" "$url"; mkdir -p "$WINE_DIR"; tar -xJf "$tmp/wine.tar.xz" -C "$WINE_DIR" --strip-components=1; rm -rf "$tmp"
fi
cat > /usr/local/bin/urikami-wine <<'EOS'
#!/usr/bin/env bash
export WINEPREFIX="${WINEPREFIX:-$HOME/.wine-urikami}"
export WINEDEBUG="${WINEDEBUG:--all}"
export BOX64_LOG=0 BOX64_NOBANNER=1 BOX64_DYNAREC=1
exec box64 /opt/wine-x86_64/bin/wine64 "$@"
EOS
chmod 755 /usr/local/bin/urikami-wine
say "Wine thử nghiệm đã được cài cho tài khoản $USER_NAME."
