#!/usr/bin/env bash
# Kiểm tra tĩnh và smoke tests trên Ubuntu runner; không cần thiết bị Android thật.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
echo "== Shell syntax =="
for f in install.sh termux/*.sh debian/*.sh gaming/*.sh; do bash -n "$f"; done
echo "OK: shell scripts"
echo "== Python syntax =="
python3 - <<'PY'
import ast, pathlib
for p in [*pathlib.Path("os/common").glob("urikami-*"), pathlib.Path("tools/gen_assets.py"), *pathlib.Path("tests").glob("*.py")]:
    if p.is_file() and (p.suffix == ".py" or p.name in {"urikami-switch","urikami-bench","urikami-perf"}):
        ast.parse(p.read_text(encoding="utf-8"), filename=str(p))
print("OK: Python sources")
PY
echo "== XML and JSON =="
python3 - <<'PY'
import json, pathlib, xml.etree.ElementTree as ET
for p in [pathlib.Path("android/app/src/main/AndroidManifest.xml"), *pathlib.Path("android/app/src/main/res").rglob("*.xml")]:
    ET.parse(p)
for p in [*pathlib.Path("os").glob("*/look-and-feel/*/metadata.json"), *pathlib.Path("os").glob("*/wallpapers/*/metadata.json")]:
    json.loads(p.read_text(encoding="utf-8"))
print("OK: XML and JSON")
PY
echo "== Installer safety checks =="
python3 tests/installer_safety_test.py
echo "== Android app and install bridge =="
python3 tests/android_script_test.py
echo "== Android source integration checks =="
python3 tests/android_source_test.py
echo "== Doctor behavior tests =="
python3 tests/doctor_test.py
echo "== Device detector =="
device_output="$(bash termux/detect-device.sh)"
if [[ "$device_output" != *"REC_GPU_MODE"* ]]; then
  echo "FAIL: device detector did not report REC_GPU_MODE" >&2
  exit 1
fi
echo "== Installer dry run =="
installer_output="$(bash install.sh --dry-run --os both --gpu virgl)"
if [[ "$installer_output" != *"proot-distro login"* ]]; then
  echo "FAIL: installer dry run did not reach the Debian login step" >&2
  exit 1
fi
echo "== Benchmark smoke test =="
python3 os/common/urikami-bench --quick --no-disk --no-gpu --json | python3 -c 'import json,sys; d=json.load(sys.stdin); assert d["cpu_multi_mb_s"]>0 and d["cores"]>=1'
echo "ALL TESTS PASSED"
