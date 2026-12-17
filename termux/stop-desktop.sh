#!/usr/bin/env bash
# urikami-stop — tắt desktop, X11 và âm thanh trong Termux.
set +e

# Đóng cửa sổ Termux:X11 trước, sau đó dừng server.
am broadcast -a com.termux.x11.ACTION_STOP -p com.termux.x11 >/dev/null 2>&1
pkill -f 'startplasma' 2>/dev/null
pkill -f 'plasmashell' 2>/dev/null
pkill -f 'kwin_x11' 2>/dev/null
pkill -f 'virgl_test_server' 2>/dev/null
pkill -f 'termux-x11' 2>/dev/null
pkill pulseaudio 2>/dev/null
pkill -f 'proot.*urikami' 2>/dev/null

command -v termux-wake-unlock >/dev/null 2>&1 && termux-wake-unlock
echo "Đã tắt desktop."
