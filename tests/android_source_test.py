#!/usr/bin/env python3
"""Static checks for Android source and build integration."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
read = lambda path: (ROOT / path).read_text(encoding="utf-8")

manifest = read("android/app/src/main/AndroidManifest.xml")
main = read("android/app/src/main/java/com/urikami/os/MainActivity.kt")
device = read("android/app/src/main/java/com/urikami/os/DeviceInfo.kt")
gradle = read("android/app/build.gradle.kts")
workflow = read(".github/workflows/build-apk.yml")
readme = read("README.md")

assert "android.permission.INTERNET" in manifest
assert "com.termux" not in manifest
assert "TermuxBridge" not in main
assert "DROIDDECK" not in main.upper()
assert "termux" not in device.lower()
assert "commons-compress" in gradle
assert "ndk;28.2.13676358" in workflow
assert "Build static Android PRoot runtime" in workflow
assert "assets/runtime/aarch64" in workflow
assert "jniLibs/arm64-v8a" in workflow
assert "nativeLibraryDir" in read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")
assert "KDE Plasma/X11" in readme and "not complete yet" in readme
print("Android source integration checks passed")
