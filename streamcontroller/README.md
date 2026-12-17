# StreamController 1.5.0-beta.16 reference

The uploaded `StreamController-1.5.0-beta.16.zip` is a Linux desktop application source archive. Its README describes a GTK-based Stream Deck application; the archive declares **GPL-3.0**.

It is not copied into the Android APK or modified in this repository. UrikamiOS keeps its built-in 15-key virtual deck as the Android UI. StreamController is an optional separate Linux desktop application, not an Android Activity.

The archive's Flatpak manifest and Python requirements show dependencies on a GTK/GNOME desktop, Wayland or X11, D-Bus, PulseAudio, DRI, PyGObject, pyudev, pyusb, usb-monitor and evdev. Its hardware access model requires host device access and udev/logind support.

The supplied udev rule is stored under `udev/`. To apply it on a full Linux PC, run `sudo bash udev/install-rules.sh`. It cannot grant Android app access and has no effect inside unprivileged PRoot. Android must enumerate Elgato VID `0x0fd9` with `UsbManager` and request per-device permission.

No StreamController source, artwork or executable from the GPL-3.0 archive is redistributed here. Any future bundling/modification requires the complete corresponding source and GPL-3.0 notices.
