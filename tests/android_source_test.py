#!/usr/bin/env python3
"""Static checks for Android/Termux integration points that can run without an SDK."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(path):
    return (ROOT / path).read_text(encoding="utf-8")

def require(condition, message):
    if not condition:
        raise SystemExit("FAIL: " + message)
    print("OK: " + message)

manifest = read("android/app/src/main/AndroidManifest.xml")
bridge = read("android/app/src/main/java/com/urikami/os/TermuxBridge.kt")
activity = read("android/app/src/main/java/com/urikami/os/MainActivity.kt")
usb = read("android/app/src/main/java/com/urikami/os/UsbDevices.kt")
device = read("android/app/src/main/java/com/urikami/os/DeviceInfo.kt")
bench = read("os/common/urikami-bench")
session = read("debian/session.sh")
installer = read("install.sh")

require('com.termux.permission.RUN_COMMAND' in manifest,
        "Android manifest declares Termux RUN_COMMAND permission")
require('android.permission.ACCESS_NETWORK_STATE' in manifest,
        "Android manifest declares network-state permission")
require("context.startService(intent)" in bridge and "startForegroundService" not in bridge,
        "Termux bridge uses the documented RUN_COMMAND service launch")
require("allow-external-apps=true" in bridge and "sed -i" in bridge,
        "Termux bridge can change an existing allow-external-apps=false setting")
require("gh repo clone" in bridge and "gh auth status" in bridge,
        "Private repository install uses an already-authenticated GitHub CLI")
require("registerUsbPermissionReceiver()" in activity and "override fun onDestroy()" in activity,
        "USB permission receiver stays registered across the system permission dialog")
require("Context.RECEIVER_NOT_EXPORTED" in activity,
        "USB permission receiver is not exported on Android 13+")
require("0x0fd9" in usb and "requestPermission" in usb,
        "USB helper detects Elgato vendor ID and requests per-device permission")
require("networkSummary" in device and "TRANSPORT_WIFI" in device,
        "Android network summary detects Wi-Fi transport")
for pattern in (
    r'OpenGL renderer string:\s*(.+)',
    r'glmark2 Score:\s*(\d+)',
    r'=\s*([\d.]+)\s*FPS',
):
    require(pattern in bench, "GPU benchmark contains working regex " + pattern)
require("GALLIUM_DRIVER=virpipe" in session and "VTEST_SOCKET_NAME=/tmp/.virgl_test" in session,
        "Debian session uses the VirGL guest socket configuration")
require('pkg install -y tur-repo' in installer and 'virglrenderer-mesa-zink' in installer,
        "Opt-in Zink setup enables its package repository")

print("Android source integration checks passed")
