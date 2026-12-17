#!/usr/bin/env python3
"""Behavior tests for urikami-doctor using isolated Termux command stubs."""
import os
import pathlib
import stat
import subprocess
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
DOCTOR = ROOT / "termux" / "doctor.sh"
DOCTOR_SOURCE = DOCTOR.read_text(encoding="utf-8")


def write_executable(path, content):
    path.write_text(content, encoding="utf-8")
    path.chmod(path.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)


def run_case(*, free_kb=8_000_000, ram_mb=6144, debian_ready=True,
             x11_installed=True, gpu_server=True):
    with tempfile.TemporaryDirectory() as temp:
        base = pathlib.Path(temp)
        home = base / "home"
        prefix = base / "prefix"
        stubs = base / "stubs"
        share = home / ".local" / "share" / "urikami"
        conf = home / ".config" / "urikami"
        rootfs = prefix / "var" / "lib" / "proot-distro" / "containers" / "debian" / "rootfs"
        for directory in (share, conf, stubs, rootfs / "etc"):
            directory.mkdir(parents=True, exist_ok=True)

        (conf / "runtime.conf").write_text(
            'DISTRO="debian"\nLINUX_USER="urikami"\nGPU_MODE="virgl"\n',
            encoding="utf-8",
        )
        (share / "detect-device.sh").write_text(
            'urikami_detect() {\n'
            '  DEV_VENDOR=qualcomm; DEV_GPU=adreno; DEV_CORES=8;\n'
            f'  DEV_RAM_MB={ram_mb}; DEV_SDK=35; REC_GPU_MODE=virgl;\n'
            '  DEV_NOTE="test device";\n'
            '}\n',
            encoding="utf-8",
        )

        write_executable(stubs / "df",
            f'#!/bin/sh\necho "Filesystem 1024-blocks Used Available Capacity Mounted"\n'
            f'echo "/dev/test 10000000 1 {free_kb} 1% /"\n')
        write_executable(stubs / "uname", '#!/bin/sh\necho aarch64\n')
        write_executable(stubs / "proot-distro",
            '#!/bin/sh\n[ "$1" = login ] || exit 2\n'
            + ('exit 0\n' if debian_ready else 'exit 1\n'))
        write_executable(stubs / "termux-x11", "#!/bin/sh\nexit 0\n")
        write_executable(stubs / "pulseaudio", "#!/bin/sh\nexit 0\n")
        write_executable(stubs / "pm",
            '#!/bin/sh\nif [ "$1" = path ] && [ "$2" = com.termux.x11 ]; then '
            + ('echo "package:/termux-x11.apk"; exit 0; fi\n' if x11_installed
               else 'exit 1; fi\n')
            + 'exit 1\n')
        if gpu_server:
            write_executable(stubs / "virgl_test_server_android", "#!/bin/sh\nexit 0\n")

        env = dict(os.environ)
        env.update({
            "HOME": str(home),
            "PREFIX": str(prefix),
            "PATH": str(stubs) + os.pathsep + os.environ.get("PATH", ""),
        })
        return subprocess.run(
            ["bash", str(DOCTOR)], env=env, text=True,
            stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=20,
        )


def main():
    assert "test -f /opt/urikami-os/debian/session.sh" in DOCTOR_SOURCE
    assert "test -x /opt/urikami-os/debian/session.sh" not in DOCTOR_SOURCE
    healthy = run_case()
    assert healthy.returncode == 0, healthy.stdout + healthy.stderr
    assert "RAM đạt mức khuyến nghị" in healthy.stdout
    assert "Tài khoản urikami, script phiên và KDE Plasma sẵn sàng" in healthy.stdout

    borderline = run_case(free_kb=7_999_999, ram_mb=4096)
    assert borderline.returncode != 0
    assert "Cần tối thiểu 8.000.000 KB" in borderline.stdout
    assert "RAM 4–6 GB" in borderline.stdout

    missing_desktop = run_case(debian_ready=False)
    assert missing_desktop.returncode != 0
    assert "Không xác minh được tài khoản urikami" in missing_desktop.stdout

    no_gpu = run_case(gpu_server=False)
    assert no_gpu.returncode == 0
    assert "software rendering" in no_gpu.stdout

    print("Doctor behavior tests passed")


if __name__ == "__main__":
    main()
