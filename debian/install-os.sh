#!/usr/bin/env bash
# Cài gói giao diện cho 1 hoặc cả 2 OS rồi ghi trạng thái vào /etc/urikami/state.conf.
#   install-os.sh urikami|miku|both [urikami|miku]
# Chạy lại với OS khác để thêm OS đó (danh sách OS đã cài được gộp lại).
# Biến URIKAMI_ROOT (mặc định /) để thử nghiệm vào thư mục khác.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST="${URIKAMI_ROOT:-}"
choice="${1:-both}"
default_os="${2:-urikami}"

case "$choice" in urikami|miku|both) ;; *) echo "Dùng: $0 urikami|miku|both [urikami|miku]" >&2; exit 2 ;; esac
case "$default_os" in urikami|miku) ;; *) echo "OS mặc định phải là urikami hoặc miku" >&2; exit 2 ;; esac

install_one() {
  local name="$1" src="$HERE/os/$1"
  [ -d "$src" ] || { echo "Không thấy $src" >&2; exit 1; }
  mkdir -p "$DEST/usr/share/plasma/look-and-feel" "$DEST/usr/share/color-schemes" \
           "$DEST/usr/share/wallpapers" "$DEST/usr/share/icons/hicolor/scalable/apps"
  cp -a "$src/look-and-feel/." "$DEST/usr/share/plasma/look-and-feel/"
  cp -a "$src/color-schemes/." "$DEST/usr/share/color-schemes/"
  cp -a "$src/wallpapers/."    "$DEST/usr/share/wallpapers/"
  cp -a "$src/icons/."         "$DEST/usr/share/icons/hicolor/scalable/apps/"
  echo "  đã cài $name"
}

want=()
case "$choice" in
  both) want=(urikami miku) ;;
  *)    want=("$choice") ;;
esac
for n in "${want[@]}"; do install_one "$n"; done

state="$DEST/etc/urikami/state.conf"
mkdir -p "$(dirname "$state")"
old=""
if [ -f "$state" ]; then
  old="$(sed -n 's/^INSTALLED="\(.*\)"$/\1/p' "$state")"
fi
merged=""
for n in $old "${want[@]}"; do
  case " $merged " in *" $n "*) ;; *) merged="${merged:+$merged }$n" ;; esac
done
case " $merged " in *" $default_os "*) ;; *) default_os="${merged%% *}" ;; esac
printf 'INSTALLED="%s"\nDEFAULT_OS="%s"\n' "$merged" "$default_os" > "$state"

if [ -z "$DEST" ] && command -v gtk-update-icon-cache >/dev/null 2>&1; then
  gtk-update-icon-cache -f -t /usr/share/icons/hicolor >/dev/null 2>&1 || true
fi
echo "Đã cài: $merged · mặc định: $default_os"
