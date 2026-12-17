#!/usr/bin/env python3
import io, os, re, stat, subprocess, sys, tarfile, tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
KT = os.path.join(ROOT, "android/app/src/main/java/com/urikami/os/TermuxBridge.kt")

def template():
    src = open(KT, encoding="utf-8").read()
    m = re.search(r'return """\n(.*?)\n\s*""".trimIndent\(\)', src, re.S)
    assert m, "không tìm thấy script mẫu trong TermuxBridge.kt"
    lines = m.group(1).split("\n")
    indent = min(len(line) - len(line.lstrip()) for line in lines if line.strip())
    return "\n".join(line[indent:] for line in lines)

def render(tpl):
    return tpl.replace("${'$'}", "$").replace("$repo", "alice/urikami-os") \
              .replace("$branch", "main").replace("$os", "both")

def make_tar(files):
    buf = io.BytesIO()
    with tarfile.open(fileobj=buf, mode="w:gz") as archive:
        for name, data in files.items():
            item = tarfile.TarInfo(f"repo-main/{name}")
            item.size = len(data)
            archive.addfile(item, io.BytesIO(data))
    return buf.getvalue()

def run_case(files, private=False):
    script = render(template())
    with tempfile.TemporaryDirectory() as tmp:
        home, stubs = os.path.join(tmp, "home"), os.path.join(tmp, "stubs")
        os.makedirs(home)
        os.makedirs(stubs)
        archive_path = os.path.join(tmp, "repo.tar.gz")
        with open(archive_path, "wb") as f:
            f.write(make_tar(files))
        stubs_src = {
            "pkg": "#!/bin/sh\nexit 0\n",
            "curl": f'#!/bin/sh\ncat "{archive_path}"\n',
        }
        if private:
            stubs_src["gh"] = "\n".join([
                "#!/bin/sh",
                'if [ "$1" = "auth" ] && [ "$2" = "status" ]; then exit 0; fi',
                'if [ "$1" = "repo" ] && [ "$2" = "clone" ]; then',
                '  mkdir -p "$4"',
                '  printf "%s\\n" "#!/bin/bash" \'echo "PRIVATE INSTALL ARGS: $*"\' > "$4/install.sh"',
                "  exit 0",
                "fi",
                "exit 2",
                "",
            ])
        for name, source in stubs_src.items():
            path = os.path.join(stubs, name)
            with open(path, "w", encoding="utf-8") as f:
                f.write(source)
            os.chmod(path, os.stat(path).st_mode | stat.S_IEXEC)
        env = dict(os.environ, HOME=home, PATH=stubs + os.pathsep + os.environ["PATH"])
        return subprocess.run(["bash", "-c", script], env=env, capture_output=True,
                               text=True, timeout=30)

def check(label, condition, result):
    print(("  ok   " if condition else "  FAIL ") + label)
    if not condition:
        print(result.stdout)
        print(result.stderr)

def main():
    script = template()
    for placeholder in ("$repo", "$branch", "$os"):
        assert placeholder in script, f"mẫu thiếu {placeholder}"
    r = run_case({"install.sh": b'#!/bin/bash\necho "PUBLIC INSTALL ARGS: $*"\n'})
    good = r.returncode == 0 and "PUBLIC INSTALL ARGS: --os both" in r.stdout
    check("repo public tải archive và chạy installer", good, r)
    r = run_case({}, private=True)
    good = r.returncode == 0 and "PRIVATE INSTALL ARGS: --os both" in r.stdout
    check("repo private dùng GitHub CLI đã đăng nhập", good, r)
    r = run_case({"README.md": b"not a project"})
    good = r.returncode != 0 and "Không thấy install.sh" in r.stdout
    check("repo sai báo lỗi rõ", good, r)
    return 0 if good else 1

if __name__ == "__main__":
    sys.exit(main())
