#!/usr/bin/env bash
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RULE_SOURCE="$SCRIPT_DIR/99-urikami-streamdeck.rules"
RULE_TARGET="/etc/udev/rules.d/99-urikami-streamdeck.rules"

if [ -n "${ANDROID_ROOT:-}" ] || [ -n "${TERMUX_VERSION:-}" ] || [ -d /system/bin ]; then
  echo "This rule is for a full Linux host; Android/PRoot must use UsbManager permissions." >&2
  exit 2
fi
[ "$(id -u)" -eq 0 ] || {
  echo "Run as root: sudo bash udev/install-rules.sh" >&2
  exit 1
}
[ -f "$RULE_SOURCE" ] || { echo "Missing rule: $RULE_SOURCE" >&2; exit 1; }
command -v udevadm >/dev/null 2>&1 || {
  echo "udevadm is not installed; install the host udev package first." >&2
  exit 1
}
install -m 0644 "$RULE_SOURCE" "$RULE_TARGET"
udevadm control --reload-rules
udevadm trigger --subsystem-match=usb
echo "Installed $RULE_TARGET. Reconnect the Stream Deck."
