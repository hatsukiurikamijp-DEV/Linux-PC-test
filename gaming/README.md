# Gaming component stack

This experimental profile targets **ARM64 Debian in PRoot**.

| Category | Component | Purpose |
|---|---|---|
| Compatibility Layer | Wine x86_64 | Runs Windows applications |
| CPU Translator | Box64 | Translates x86_64 userspace to ARM64 |
| GPU Driver | Turnip | Adreno Vulkan driver, only when host/GPU ABI matches |
| DirectX / Vulkan Wrapper | DXVK + VKD3D-Proton | Maps Direct3D 9/10/11 and 12 to Vulkan |
| Windows Runtime | VC++ 2022 (`vcrun2022`) | Visual C++ runtime DLLs |

Curated GameHub references and compatibility metadata are in [components.json](components.json). The GameHub source list is a snapshot generated on **2026-02-08**. Treat it as a catalogue, not as a trusted package manager; CDN `.tzst` payloads are not blindly extracted.

## Setup

Run as root inside Debian:

```sh
bash /opt/urikami-os/gaming/setup-gaming.sh urikami
```

The optional script builds Box64 from upstream v0.4.4, downloads an amd64 Wine build, pins Winetricks to revision `f3890f670867b5ffbc3938726db45c0f7d16c8ba`, and installs `vcrun2022`, `dxvk` and `vkd3d` into one Wine prefix. It is resource-intensive and is not part of the APK's first-launch Debian download. A successful install does not guarantee that a particular game will run.

## Uploaded archive compatibility

- `Box64-0.4.5-1c0aab0b8-Native.zip`: its executable uses Android's `/system/bin/linker64` and Bionic libraries. It is not the glibc Box64 executable expected inside Debian; the installer builds Box64 from upstream source instead.
- `mainline-turnip-V32.zip`: its Vulkan library links Android system libraries and targets Android API 34. It belongs to a host-driver integration, not Debian's `/usr/lib`.
- `Turnip-v27.0.0-20261217-r2-A8xx-Linux.zip`: its metadata limits it to Qualcomm Adreno 8xx / Snapdragon 8 Elite-class hardware and glibc 2.38 minimum. The current Bookworm rootfs does not meet that minimum, so the installer skips it.

The uploaded Box64/Turnip binaries are not redistributed in the public repository or APK. Turnip is not installed by the script: Android owns the GPU driver stack, and PRoot cannot replace the host Vulkan driver. DXVK/VKD3D need a working Vulkan implementation.
