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

checks = {
    "app does not request Termux RUN_COMMAND permission": "com.termux.permission.RUN_COMMAND" not in manifest,
    "app-owned Debian image is pulled from Docker Registry": "registry-1.docker.io" in runtime,
    "runtime supports ARM64 image selection": 'optString("architecture") == "arm64"' in runtime,
    "PRoot executable is read from APK native libraries": "nativeLibraryDir" in runtime and '"libproot.so"' in runtime,
    "PRoot loader is read from APK native libraries": '"libproot-loader.so"' in runtime and "prootLoader(context)" in runtime,
    "Linux process launches with APK-bundled PRoot": "ProcessBuilder(command)" in runtime and "PROOT_LOADER" in runtime,
    "Linux console is an internal Activity": 'android:name=".LinuxTerminalActivity"' in manifest,
    "main app has internal Linux and Stream Deck pages": '"linux"' in activity and '"deck"' in activity,
    "Stream Deck page is virtual-only": "Urikami Stream Deck · 15 phím" in activity and "Kết nối Stream Deck thật" not in activity,
    "virtual Stream Deck contains 15 software keys": "for (rowIndex in 0 until 3)" in activity and "for (column in 0 until 5)" in activity,
    "interactive console sends commands to in-app shell": "writer?.apply" in terminal,
}
for label, ok in checks.items():
    print(("OK: " if ok else "FAIL: ") + label)
if not all(checks.values()):
    raise SystemExit(1)
