#!/usr/bin/env python3
"""Static checks for Android source and build integration."""
from pathlib import Path
import json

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
assert "in-app RFB client" in readme and "software rendering" in readme
print("Android source integration checks passed")

# Optional Linux desktop component metadata and host USB policy.
catalog = json.loads(read("gaming/components.json"))
category_ids = {item["id"] for item in catalog["categories"]}
assert {"compatibility-layer", "cpu-translator", "gpu-driver", "directx-vulkan-wrapper", "windows-runtime"} <= category_ids
assert "vcrun2022" in read("gaming/setup-gaming.sh")
assert "dxvk" in read("gaming/setup-gaming.sh") and "vkd3d" in read("gaming/setup-gaming.sh")
assert 'ATTRS{idVendor}=="0fd9"' in read("udev/99-urikami-streamdeck.rules")
assert "Android USB Host" in read("streamcontroller/README.md") or "UsbManager" in read("streamcontroller/README.md")

assert "ComponentInstallerActivity" in manifest
assert "ComponentInstallerActivity" in main
assert "renderComponents()" in main
assert "startBundledScript" in read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")
assert "vcrun2022" in read("gaming/setup-gaming.sh")

assert "LinuxDesktopActivity" in manifest
assert "isKdeDesktopReady" in read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")
assert "startDesktop" in read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")
assert "installers/start-kde-desktop.sh" in read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")
assert "RFB" in read("android/app/src/main/java/com/urikami/os/LinuxDesktopActivity.kt")
assert "Xvfb" in read("debian/kde/start-desktop.sh")
assert "x11vnc" in read("debian/kde/start-desktop.sh")
assert "xvfb" in read("debian/kde/install.sh") and "x11vnc" in read("debian/kde/install.sh")
assert "passwd" in read("debian/kde/install.sh")
assert 'assets.srcDir("../../gaming")' not in gradle

assert read("android/app/src/main/assets/installers/install-kde.sh") == read("debian/kde/install.sh")
assert read("android/app/src/main/assets/installers/start-kde-desktop.sh") == read("debian/kde/start-desktop.sh")
assert read("android/app/src/main/assets/installers/setup-gaming.sh") == read("gaming/setup-gaming.sh")
assert "scriptFile.parentFile" in read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")

# Regression checks for Android PRoot working directory and Windows installer dependencies.
runtime = read("android/app/src/main/java/com/urikami/os/LinuxRuntimeManager.kt")
gaming = read("gaming/setup-gaming.sh")
assert runtime.count(".directory(guestWorkingDirectory(context))") == 3
assert runtime.count('"PWD=/root"') == 3
assert '"--noprofile", "--norc", "-c"' in runtime
assert gaming.index("apt-get install -y --no-install-recommends ca-certificates curl wget git") < gaming.index("command -v git >/dev/null")
