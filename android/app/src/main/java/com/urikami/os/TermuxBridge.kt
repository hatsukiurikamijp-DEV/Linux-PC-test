package com.urikami.os

import android.content.Context
import android.content.Intent

/** Gọi lệnh trong Termux qua intent RUN_COMMAND (Termux phải bật allow-external-apps). */
object TermuxBridge {

    const val PKG = "com.termux"
    const val PERM = "com.termux.permission.RUN_COMMAND"

    private const val HOME = "/data/data/com.termux/files/home"
    private const val BASH = "/data/data/com.termux/files/usr/bin/bash"

    const val DEFAULT_REPO = "hatsukiurikamijp-DEV/Linux-PC-test"
    const val DEFAULT_BRANCH = "feature/urikami-hybrid-plasma"

    const val ENABLE_EXTERNAL_APPS_CMD =
        "mkdir -p ~/.termux && " +
            "if grep -q '^allow-external-apps=' ~/.termux/termux.properties 2>/dev/null; then " +
            "sed -i 's/^allow-external-apps=.*/allow-external-apps=true/' ~/.termux/termux.properties; " +
            "else echo 'allow-external-apps=true' >> ~/.termux/termux.properties; fi && " +
            "termux-reload-settings"

    private val REPO_RE = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val BRANCH_RE = Regex("^[A-Za-z0-9_./-]+$")
    private val OS_CHOICES = setOf("urikami", "miku", "both")

    fun isRepoPlaceholder(repo: String) = repo.startsWith("OWNER/")
    fun isValidRepo(repo: String) = REPO_RE.matches(repo)
    fun isValidBranch(branch: String) = BRANCH_RE.matches(branch) && !branch.contains("..")

    /** Chạy script trong phiên Termux. */
    fun run(context: Context, script: String, keepOpen: Boolean = true): Result<Unit> = runCatching {
        val body = if (keepOpen) {
            """
            (
            $script
            )
            code=${'$'}?
            echo
            echo "[Xong, mã thoát: ${'$'}code]"
            read -r -p "Nhấn Enter để đóng… " _
            """.trimIndent()
        } else script

        val intent = Intent("com.termux.RUN_COMMAND").apply {
            setClassName(PKG, "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", BASH)
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", body))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", HOME)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
            putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
        }
        context.startService(intent)
        Unit
    }

    /** Tải mã nguồn từ GitHub về Termux rồi chạy install.sh. */
    fun installScript(repo: String, branch: String, os: String): String {
        require(isValidRepo(repo)) { "Tên repo không hợp lệ: $repo" }
        require(isValidBranch(branch)) { "Tên nhánh không hợp lệ: $branch" }
        require(os in OS_CHOICES) { "OS không hợp lệ: $os" }
        return """
            set -e
            pkg install -y curl tar git
            D="${'$'}HOME/urikami-work/urikami-os"
            rm -rf "${'$'}D"
            mkdir -p "${'$'}D"
            echo "Đang tải $repo ($branch)…"
            if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
              gh repo clone "$repo" "${'$'}D" -- --branch "$branch" --depth 1
            else
              if ! curl -fL "https://github.com/$repo/archive/refs/heads/$branch.tar.gz" |
                   tar xz --strip-components=1 -C "${'$'}D"; then
                echo "Không tải được repo. Nếu repo private, chạy: pkg install gh && gh auth login"
                exit 1
              fi
            fi
            cd "${'$'}D"
            [ -f install.sh ] || { echo "Không thấy install.sh trong repo $repo"; exit 1; }
            bash install.sh --os $os
        """.trimIndent()
    }

    const val START_SCRIPT = "urikami-start"
    const val STOP_SCRIPT = "urikami-stop"
    const val DOCTOR_SCRIPT = "urikami-doctor"
}
