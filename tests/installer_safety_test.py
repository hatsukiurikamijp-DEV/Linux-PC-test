#!/usr/bin/env python3
"""Static regression checks for safe, rollback-capable source deployment."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
source = (ROOT / "install.sh").read_text(encoding="utf-8")

def need(fragment, message):
    if fragment not in source:
        raise SystemExit("FAIL: " + message)
    print("OK: " + message)

stage_copy = source.index('tar -C "$ROOT" --exclude=.git -cf - . | tar -C "$INSTALL_STAGE" -xf -')
stage_validate = source.index('[ -f "$INSTALL_STAGE/debian/setup.sh" ]')
backup_old = source.index('mv "$INSTALL_TARGET" "$INSTALL_BACKUP"')
promote_new = source.index('mv "$INSTALL_STAGE" "$INSTALL_TARGET"')
setup = source.index('run proot-distro login "$DISTRO" -- bash /opt/urikami-os/debian/setup.sh')

assert stage_copy < stage_validate < backup_old < promote_new < setup, (
    "deployment order must be copy -> validate -> backup -> promote -> Debian setup"
)
need("trap cleanup_install EXIT", "installer always runs rollback/temporary cleanup")
need('INSTALL_ROLLBACK_ACTIVE=1', "rollback becomes active before replacing the installed source")
need('mv "$INSTALL_BACKUP" "$INSTALL_TARGET"', "failed setup restores the previous source tree")
need('rm -rf "$INSTALL_STAGE"', "failed staging is cleaned up")
need('printf \'%b\\n\' "$RUNTIME_CONF" > "$INSTALL_STAGE/config/runtime.conf"',
     "runtime settings are written into staged source before promotion")
need('runtime.conf.tmp.$$', "temporary config filename is unique per installer process")
need('UrikamiOS.tmp.$$', "shortcut replacement uses a unique temporary filename")
success_marker = source.index("INSTALL_ROLLBACK_ACTIVE=0", source.index("shortcut_tmp="))
backup_cleanup = source.index('rm -rf "$INSTALL_BACKUP"', source.index("shortcut_tmp="))
assert success_marker < backup_cleanup, "rollback must be disabled before deleting the retained backup"
need('mv "$conf_tmp" "$HOME/.config/urikami/runtime.conf"',
     "Termux runtime configuration is replaced atomically")
print("Installer safety checks passed")
