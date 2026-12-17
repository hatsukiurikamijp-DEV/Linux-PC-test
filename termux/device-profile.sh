#!/usr/bin/env bash
# Print a conservative device capability profile for logs and diagnostics.
set -u
SHARE="$HOME/.local/share/urikami"
if [ -f "$SHARE/detect-device.sh" ]; then
  # shellcheck disable=SC1090
  . "$SHARE/detect-device.sh"
else
  . "$(dirname "$0")/detect-device.sh"
fi
urikami_detect
printf 'UrikamiOS device profile\n'
printf 'SoC vendor: %s\nGPU family: %s\nCPU cores: %s\nRAM: %s MB\nAndroid SDK: %s\nGPU recommendation: %s\n' \
  "$DEV_VENDOR" "$DEV_GPU" "$DEV_CORES" "$DEV_RAM_MB" "$DEV_SDK" "$REC_GPU_MODE"
printf 'Note: capability detection is advisory; actual GPU/Vulkan support must be tested at runtime.\n'
