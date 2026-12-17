#!/usr/bin/env bash
# Experimental ARM64 Windows compatibility stack for Debian/PRoot.
# Run as root: bash gaming/setup-gaming.sh [linux-user]
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive

USER_NAME="${1:-${LINUX_USER:-root}}"
BOX64_TAG="${BOX64_TAG:-v0.4.4}"
WINETRICKS_COMMIT="f3890f670867b5ffbc3938726db45c0f7d16c8ba"
WINE_DIR="/opt/wine-x86_64"
WINETRICKS_URL="https://raw.githubusercontent.com/Winetricks/winetricks/${WINETRICKS_COMMIT}/src/winetricks"

say()  { printf '\033[1;36m[game]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[warning]\033[0m %s\n' "$*" >&2; }
die()  { printf '\033[1;31m[error]\033[0m %s\n' "$*" >&2; exit 1; }

[ "$(id -u)" = 0 ] || die "Run as root inside Debian."
[ "$(dpkg --print-architecture)" = "arm64" ] || die "This profile targets Debian ARM64."
id "$USER_NAME" >/dev/null 2>&1 || die "Linux user does not exist: $USER_NAME"

say "Installing build tools and Windows component helpers…"
apt-get update
apt-get install -y --no-install-recommends ca-certificates curl wget git cmake build-essential python3 xz-utils zstd winbind cabextract unzip p7zip-full util-linux
command -v git >/dev/null 2>&1 || die "git could not be installed; check Debian package sources and network access."

if ! command -v box64 >/dev/null 2>&1; then
  say "Building upstream Box64 ${BOX64_TAG} for Debian ARM64…"
  tmp="$(mktemp -d)"
  git clone --depth 1 --branch "$BOX64_TAG" https://github.com/ptitSeb/box64.git "$tmp/box64"
  cmake -S "$tmp/box64" -B "$tmp/box64/build" -DARM_DYNAREC=ON -DCMAKE_BUILD_TYPE=Release
  cmake --build "$tmp/box64/build" --parallel "$(nproc)"
  cmake --install "$tmp/box64/build"
  rm -rf "$tmp"
fi
command -v box64 >/dev/null 2>&1 || die "Box64 build did not produce an executable."

say "Enabling amd64 libraries for the x86_64 Wine build…"
dpkg --add-architecture amd64
apt-get update
apt-get install -y --no-install-recommends libc6:amd64 libstdc++6:amd64 libgcc-s1:amd64 libx11-6:amd64 libxext6:amd64 libxrender1:amd64 libxrandr2:amd64 libfreetype6:amd64 libgl1:amd64 libasound2:amd64 || warn "Some optional amd64 libraries were unavailable."

if [ ! -x "$WINE_DIR/bin/wine64" ]; then
  say "Resolving an amd64 Wine build…"
  tmp="$(mktemp -d)"
  python3 - <<'PY' >"$tmp/wine-url"
import json
import re
import urllib.request

url = "https://api.github.com/repos/Kron4ek/Wine-Builds/releases?per_page=30"
request = urllib.request.Request(url, headers={"User-Agent": "UrikamiOS-gaming-setup"})
with urllib.request.urlopen(request, timeout=30) as response:
    releases = json.load(response)

for release in releases:
    for asset in release.get("assets", []):
        if re.fullmatch(r"wine-[0-9.]+-amd64\.tar\.xz", asset.get("name", "")):
            print(asset["browser_download_url"])
            raise SystemExit(0)
raise SystemExit("No amd64 Wine archive found.")
PY
  wine_url="$(cat "$tmp/wine-url")"
  [ -n "$wine_url" ] || die "No compatible amd64 Wine package was found."
  curl -fL --retry 3 "$wine_url" -o "$tmp/wine.tar.xz"
  mkdir -p "$WINE_DIR"
  tar -xJf "$tmp/wine.tar.xz" -C "$WINE_DIR" --strip-components=1
  rm -rf "$tmp"
fi
[ -x "$WINE_DIR/bin/wine64" ] || die "Wine archive is missing bin/wine64."

say "Installing pinned Winetricks…"
curl -fL --retry 3 "$WINETRICKS_URL" -o /usr/local/bin/winetricks
chmod 0755 /usr/local/bin/winetricks

cat > /usr/local/bin/urikami-wine <<'EOS'
#!/usr/bin/env bash
set -euo pipefail
export PATH="/opt/wine-x86_64/bin:/usr/local/bin:$PATH"
export WINEPREFIX="${WINEPREFIX:-$HOME/.wine-urikami}"
export WINEDEBUG="${WINEDEBUG:--all}"
export BOX64_LOG=0 BOX64_NOBANNER=1 BOX64_DYNAREC=1
exec box64 /opt/wine-x86_64/bin/wine64 "$@"
EOS
chmod 0755 /usr/local/bin/urikami-wine
ln -sf urikami-wine /usr/local/bin/wine
ln -sf urikami-wine /usr/local/bin/wine64

USER_HOME="$(getent passwd "$USER_NAME" | cut -d: -f6)"
[ -n "$USER_HOME" ] || die "Cannot locate home directory for $USER_NAME."
install -d -o "$USER_NAME" -g "$USER_NAME" "$USER_HOME/.wine-urikami"
say "Installing VC++ 2022, DXVK and VKD3D into the selected Wine prefix…"
if [ "$USER_NAME" = "root" ]; then
  env HOME="$USER_HOME" PATH="$WINE_DIR/bin:/usr/local/bin:/usr/bin:/bin" \
    WINE="/usr/local/bin/urikami-wine" \
    WINEPREFIX="$USER_HOME/.wine-urikami" WINEARCH=win64 \
    BOX64_LOG=0 BOX64_NOBANNER=1 BOX64_DYNAREC=1 \
    /usr/local/bin/winetricks -q vcrun2022 dxvk vkd3d
elif command -v runuser >/dev/null 2>&1; then
  runuser -u "$USER_NAME" -- env HOME="$USER_HOME" PATH="$WINE_DIR/bin:/usr/local/bin:/usr/bin:/bin" \
    WINE="/usr/local/bin/urikami-wine" \
    WINEPREFIX="$USER_HOME/.wine-urikami" WINEARCH=win64 \
    BOX64_LOG=0 BOX64_NOBANNER=1 BOX64_DYNAREC=1 \
    /usr/local/bin/winetricks -q vcrun2022 dxvk vkd3d
else
  die "runuser is required when installing for a non-root Linux user."
fi

say "Installed: Box64 + Wine + VC++ 2022 + DXVK + VKD3D."
warn "Turnip is a host GPU driver; it is deliberately not copied into the Debian rootfs."
warn "Actual Windows app/game compatibility and Vulkan performance still require device testing."
