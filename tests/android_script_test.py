#!/usr/bin/env python3
"""Static checks for the app-owned Linux runtime and Stream Deck integration."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(path):
    return (ROOT / path).read_text(encoding="utf-8")

manifest = read("android/app/src/main/AndroidManifest.xml")
activity = read("android/app/src/main/java/com/urikami/os/MainActivity.kt")
runtime = read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")
terminal = read("android/app/src/main/java/com/urikami/os/LinuxTerminalActivity.kt")
usb = read("android/app/src/main/java/com/urikami/os/UsbDevices.kt")
deck = read("android/app/src/main/java/com/urikami/os/StreamDeckController.kt")

checks = {
    "app does not request Termux RUN_COMMAND permission": "com.termux.permission.RUN_COMMAND" not in manifest,
    "app-owned Debian image is pulled from Docker Registry": "registry-1.docker.io" in runtime,
    "runtime supports ARM64 image selection": 'optString("architecture") == "arm64"' in runtime,
    "Linux process launches from app-owned PRoot": "ProcessBuilder(command)" in runtime and "PROOT_LOADER" in runtime,
    "Linux console is an internal Activity": 'android:name=".LinuxTerminalActivity"' in manifest,
    "main app has internal Linux and Stream Deck pages": '"linux"' in activity and '"deck"' in activity,
    "USB Stream Deck access is requested from Android": "requestPermission" in usb,
    "supported Elgato model IDs are restricted": all(pid in deck for pid in ("0x006d", "0x0080", "0x00a5", "0x00b9")),
    "15-key image report is implemented": "packet[1] = 0x07" in deck and "REPORT_SIZE = 1024" in deck,
    "interactive console sends commands to in-app shell": "writer?.apply" in terminal,
}
for label, ok in checks.items():
    print(("OK: " if ok else "FAIL: ") + label)
if not all(checks.values()):
    raise SystemExit(1)
