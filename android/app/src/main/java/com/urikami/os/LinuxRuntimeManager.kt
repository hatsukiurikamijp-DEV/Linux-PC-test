package com.urikami.os

import android.content.Context
import android.net.ConnectivityManager
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.Paths
import java.security.MessageDigest

/** App-owned Debian runtime. No Termux app or external Linux launcher is used. */
object LinuxRuntimeManager {
    private const val IMAGE = "bookworm-slim"
    @Volatile private var installInProgress = false

    fun isInstalling(): Boolean = installInProgress
    private const val TOKEN_URL = "https://auth.docker.io/token"
    private const val REGISTRY = "https://registry-1.docker.io"
    private const val ACCEPT = "application/vnd.oci.image.index.v1+json, " +
        "application/vnd.docker.distribution.manifest.list.v2+json, " +
        "application/vnd.oci.image.manifest.v1+json, " +
        "application/vnd.docker.distribution.manifest.v2+json"

    data class Progress(val message: String, val percent: Int?)

    fun isSupportedDevice(): Boolean = android.os.Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }

    fun isInstalled(context: Context): Boolean {
        val root = rootfs(context)
        return proot(context).isFile && proot(context).canExecute() &&
            prootLoader(context).isFile && prootLoader(context).canExecute() &&
            File(root, "etc/debian_version").isFile &&
            File(root, "bin/bash").exists()
    }

    fun install(context: Context, onProgress: (Progress) -> Unit, onComplete: (Result<Unit>) -> Unit) {
        synchronized(this) {
            if (installInProgress) {
                onComplete(Result.failure(IllegalStateException("Linux Runtime is already installing.")))
                return
            }
            installInProgress = true
        }
        Thread {
            val result = try {
                runCatching {
                require(isSupportedDevice()) {
                    "Bản runtime hiện tại chỉ hỗ trợ Android ARM64 (arm64-v8a)."
                }
                onProgress(Progress("Chuẩn bị PRoot tích hợp trong APK…", null))
                installProot(context)

                val base = File(context.filesDir, "linux")
                if (!base.exists() && !base.mkdirs()) throw IOException("Không tạo được thư mục Linux runtime.")
                val pending = File(base, "debian.pending")
                val target = rootfs(context)
                pending.deleteRecursively()
                if (!pending.mkdirs()) throw IOException("Không tạo được thư mục rootfs tạm.")

                try {
                    val token = dockerToken()
                    onProgress(Progress("Đang lấy manifest Debian ARM64…", 2))
                    var manifest = registryJson("$REGISTRY/v2/library/debian/manifests/$IMAGE", token)
                    if (manifest.has("manifests")) {
                        val descriptors = manifest.getJSONArray("manifests")
                        var selected: JSONObject? = null
                        for (i in 0 until descriptors.length()) {
                            val item = descriptors.getJSONObject(i)
                            val platform = item.optJSONObject("platform") ?: continue
                            if (platform.optString("os") == "linux" &&
                                platform.optString("architecture") == "arm64") {
                                selected = item
                                break
                            }
                        }
                        val digest = selected?.optString("digest").orEmpty()
                        require(digest.startsWith("sha256:")) {
                            "Debian registry không cung cấp manifest ARM64."
                        }
                        manifest = registryJson("$REGISTRY/v2/library/debian/manifests/$digest", token)
                    }

                    val layers = manifest.getJSONArray("layers")
                    require(layers.length() > 0) { "Manifest Debian không có layer rootfs." }
                    for (index in 0 until layers.length()) {
                        val layer = layers.getJSONObject(index)
                        val digest = layer.getString("digest")
                        require(digest.startsWith("sha256:")) { "Digest layer không hợp lệ." }
                        val part = index + 1
                        val count = layers.length()
                        val archive = File(base, "layer-$part.tmp")
                        onProgress(Progress("Đang tải Debian layer $part/$count…", 5 + (part - 1) * 70 / count))
                        downloadBlob(digest, token, archive) { downloaded, total ->
                            val pct = if (total > 0L) (downloaded * 100L / total).toInt() else -1
                            onProgress(Progress(
                                "Đang tải Debian layer $part/$count…",
                                if (pct >= 0) (5 + (part - 1) * 70 / count + pct * 70 / count / 100).coerceAtMost(78) else null
                            ))
                        }
                        onProgress(Progress("Đang giải nén Debian layer $part/$count…", 10 + part * 70 / count))
                        extractLayer(archive, pending, layer.optString("mediaType"))
                        archive.delete()
                    }
                    require(File(pending, "etc/debian_version").isFile) {
                        "Root filesystem tải về không phải Debian hợp lệ."
                    }
                    onProgress(Progress("Hoàn tất Debian rootfs…", 94))
                    target.deleteRecursively()
                    if (!pending.renameTo(target)) throw IOException("Không thể kích hoạt Debian rootfs.")
                    onProgress(Progress("Linux Runtime đã sẵn sàng.", 100))
                } catch (error: Throwable) {
                    pending.deleteRecursively()
                    throw error
                }
                }
            } finally {
                installInProgress = false
            }
            onComplete(result)
        }.start()
    }


    /**
     * Starts an app-bundled setup script inside the private Debian rootfs.
     * The app supplies the script and Android's current DNS servers; the user
     * never needs to open a shell or type commands.
     */
    fun startBundledScript(context: Context, component: String): Process {
        check(isInstalled(context)) { "Linux Runtime chưa được cài đặt." }
        val (assetName, guestScript) = when (component) {
            "kde" -> "installers/install-kde.sh" to "/tmp/urikami-install-kde.sh"
            "gaming" -> "installers/setup-gaming.sh" to "/tmp/urikami-setup-gaming.sh"
            else -> throw IllegalArgumentException("Unknown component setup.")
        }

        val scriptDirectory = File(context.filesDir, "component-scripts")
        if (!scriptDirectory.exists() && !scriptDirectory.mkdirs()) {
            throw IOException("Không tạo được thư mục script.")
        }
        val scriptFile = File(scriptDirectory, assetName)
        scriptFile.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) throw IOException("Không tạo được thư mục script.")
        }
        context.assets.open(assetName).use { input ->
            FileOutputStream(scriptFile).use { output -> input.copyTo(output) }
        }

        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val dnsServers = connectivity.getLinkProperties(connectivity.activeNetwork)
            ?.dnsServers.orEmpty()
            .mapNotNull { it.hostAddress?.substringBefore('%') }
            .distinct()
        if (dnsServers.isEmpty()) throw IOException("Android chưa cung cấp máy chủ DNS. Hãy kiểm tra kết nối mạng.")

        val resolverFile = File(context.cacheDir, "urikami-resolv.conf")
        resolverFile.writeText(dnsServers.joinToString("\n") { "nameserver $it" } + "\n")

        val command = mutableListOf(
            proot(context).absolutePath, "--link2symlink", "--kill-on-exit", "-0",
            "-r", rootfs(context).absolutePath,
            "-b", "/dev", "-b", "/proc",
            "-b", "${scriptFile.absolutePath}:$guestScript",
            "-b", "${resolverFile.absolutePath}:/tmp/urikami-resolv.conf",
            "/usr/bin/env", "-i", "HOME=/root", "PWD=/root", "USER=root", "LOGNAME=root",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "LANG=C.UTF-8", "TERM=xterm-256color", "DEBIAN_FRONTEND=noninteractive",
            "/bin/bash", "--noprofile", "--norc", "-c",
            "cp /tmp/urikami-resolv.conf /etc/resolv.conf 2>/dev/null || { rm -f /etc/resolv.conf; cp /tmp/urikami-resolv.conf /etc/resolv.conf; }; exec /bin/bash --noprofile --norc $guestScript"
        )
        return ProcessBuilder(command)
            .directory(guestWorkingDirectory(context))
            .redirectErrorStream(true)
            .apply {
                environment()["PROOT_LOADER"] = prootLoader(context).absolutePath
                environment()["PROOT_NO_SECCOMP"] = "1"
                environment()["PROOT_TMP_DIR"] = File(context.cacheDir, "proot-tmp").apply { mkdirs() }.absolutePath
            }
            .start()
    }


    fun isKdeDesktopReady(context: Context): Boolean {
        val root = rootfs(context)
        return File(root, "usr/bin/Xvfb").canExecute() &&
            File(root, "usr/bin/x11vnc").canExecute() &&
            File(root, "usr/bin/startplasma-x11").canExecute()
    }

    /**
     * Starts Xvfb, the loopback-only framebuffer bridge and KDE Plasma inside
     * the app-owned Debian rootfs. The Android Activity is the only viewer.
     */
    fun startDesktop(context: Context): Process {
        check(isKdeDesktopReady(context)) {
            "KDE chưa được cài đủ. Hãy cài KDE trong mục Components trước."
        }
        val scriptDirectory = File(context.filesDir, "desktop-session")
        if (!scriptDirectory.exists() && !scriptDirectory.mkdirs()) {
            throw IOException("Không tạo được thư mục phiên desktop.")
        }
        val scriptFile = File(scriptDirectory, "start-kde-desktop.sh")
        context.assets.open("installers/start-kde-desktop.sh").use { input ->
            FileOutputStream(scriptFile).use { output -> input.copyTo(output) }
        }
        val guestScript = "/tmp/urikami-start-kde-desktop.sh"
        val command = mutableListOf(
            proot(context).absolutePath, "--link2symlink", "--kill-on-exit", "-0",
            "-r", rootfs(context).absolutePath,
            "-b", "/dev", "-b", "/proc",
            "-b", "${scriptFile.absolutePath}:$guestScript",
            "/usr/bin/env", "-i", "HOME=/root", "PWD=/root", "USER=root", "LOGNAME=root",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "LANG=C.UTF-8", "TERM=xterm-256color", "/bin/bash", guestScript
        )
        return ProcessBuilder(command)
            .directory(guestWorkingDirectory(context))
            .redirectErrorStream(true)
            .apply {
                environment()["PROOT_LOADER"] = prootLoader(context).absolutePath
                environment()["PROOT_NO_SECCOMP"] = "1"
                environment()["PROOT_TMP_DIR"] = File(context.cacheDir, "proot-tmp").apply { mkdirs() }.absolutePath
            }
            .start()
    }

    fun startShell(context: Context): Process {
        check(isInstalled(context)) { "Linux Runtime chưa được cài đặt." }
        val root = rootfs(context).absolutePath
        val command = mutableListOf(
            proot(context).absolutePath, "--link2symlink", "--kill-on-exit", "-0",
            "-r", root, "-b", "/dev", "-b", "/proc"
            "/usr/bin/env", "-i", "HOME=/root", "PWD=/root", "USER=root", "LOGNAME=root",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "LANG=C.UTF-8", "TERM=xterm-256color", "/bin/bash", "--login"
        )
        return ProcessBuilder(command)
            .directory(guestWorkingDirectory(context))
            .redirectErrorStream(true)
            .apply {
                environment()["PROOT_LOADER"] = prootLoader(context).absolutePath
                environment()["PROOT_NO_SECCOMP"] = "1"
                environment()["PROOT_TMP_DIR"] = File(context.cacheDir, "proot-tmp").apply { mkdirs() }.absolutePath
            }
            .start()
    }

    private fun rootfs(context: Context) = File(context.filesDir, "linux/debian")

    /** Use a real directory inside the guest rootfs as the host process cwd.
     * This avoids inheriting Android app storage as a virtual cwd in PRoot,
     * which can make guest shells fail while resolving getcwd().
     */
    private fun guestWorkingDirectory(context: Context): File {
        val directory = File(rootfs(context), "root")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Không tạo được thư mục làm việc /root trong Debian.")
        }
        return directory
    }

    // Android 10+ denies execve() for binaries copied into app data on modern target SDKs.
    // APK jniLibs are extracted into nativeLibraryDir with executable permissions.
    private fun proot(context: Context) =
        File(context.applicationInfo.nativeLibraryDir, "libproot.so")

    private fun prootLoader(context: Context) =
        File(context.applicationInfo.nativeLibraryDir, "libproot-loader.so")

    private fun installProot(context: Context) {
        val executable = proot(context)
        val loader = prootLoader(context)
        if (!executable.isFile || !executable.canExecute()) {
            throw IOException("PRoot không có quyền thực thi trong APK nativeLibraryDir. Hãy cài lại APK mới.")
        }
        if (!loader.isFile || !loader.canExecute()) {
            throw IOException("PRoot loader không có trong APK nativeLibraryDir. Hãy cài lại APK mới.")
        }
    }

    private fun dockerToken(): String {
        val query = "service=registry.docker.io&scope=" +
            URLEncoder.encode("repository:library/debian:pull", "UTF-8")
        val json = JSONObject(getText("$TOKEN_URL?$query"))
        return json.optString("token").ifBlank { json.optString("access_token") }
            .also { require(it.isNotBlank()) { "Không lấy được quyền tải Debian từ Docker Registry." } }
    }

    private fun registryJson(url: String, token: String): JSONObject =
        JSONObject(getText(url, mapOf("Authorization" to "Bearer $token", "Accept" to ACCEPT)))

    private fun getText(url: String, headers: Map<String, String> = emptyMap()): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 45000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "UrikamiOS/0.2 LinuxRuntime")
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                val details = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IOException("HTTP $code khi tải runtime. ${details.take(180)}")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadBlob(digest: String, token: String, target: File, progress: (Long, Long) -> Unit) {
        val connection = (URL("$REGISTRY/v2/library/debian/blobs/$digest")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("User-Agent", "UrikamiOS/0.2 LinuxRuntime")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Không tải được Debian layer (HTTP $code).")
            val total = connection.contentLengthLong
            val sha256 = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var received = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        sha256.update(buffer, 0, count)
                        received += count
                        progress(received, total)
                    }
                }
            }
            val actualDigest = "sha256:" + sha256.digest().joinToString("") { "%02x".format(it) }
            if (actualDigest != digest) {
                target.delete()
                throw IOException("Debian layer SHA-256 không khớp; đã hủy file tải.")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun extractLayer(archive: File, destination: File, mediaType: String) {
        val raw = BufferedInputStream(archive.inputStream())
        val decoded = if (mediaType.contains("gzip", ignoreCase = true)) GzipCompressorInputStream(raw) else raw
        val root = destination.canonicalPath + File.separator
        TarArchiveInputStream(decoded).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                val rawName = entry.name.removePrefix("./")
                if (rawName.startsWith("/")) throw IOException("Từ chối đường dẫn tuyệt đối trong Debian layer.")
                if (rawName.isBlank() || rawName == ".") continue
                val relative = Paths.get(rawName).normalize()
                if (relative.isAbsolute || relative.startsWith("..")) {
                    throw IOException("Từ chối đường dẫn không an toàn trong Debian layer.")
                }
                val parentPath = relative.parent
                val parent = if (parentPath == null) destination else destination.toPath().resolve(parentPath).toFile()
                if (!parent.exists()) parent.mkdirs()
                if (!parent.canonicalPath.startsWith(root) && parent.canonicalPath != destination.canonicalPath) {
                    throw IOException("Debian layer chứa đường dẫn thoát khỏi rootfs.")
                }
                val fileName = relative.fileName.toString()
                if (fileName == ".wh..wh..opq") {
                    parent.listFiles()?.forEach { it.deleteRecursively() }
                    continue
                }
                if (fileName.startsWith(".wh.")) {
                    File(parent, fileName.removePrefix(".wh.")).deleteRecursively()
                    continue
                }

                val output = destination.toPath().resolve(relative).toFile()
                if (!output.canonicalPath.startsWith(root) && output.canonicalPath != destination.canonicalPath) {
                    throw IOException("Từ chối ghi file ngoài rootfs.")
                }
                when {
                    entry.isDirectory -> output.mkdirs()
                    entry.isSymbolicLink -> {
                        output.delete()
                        Files.createSymbolicLink(output.toPath(), Paths.get(entry.linkName))
                    }
                    entry.isLink -> {
                        val link = Paths.get(entry.linkName).normalize()
                        if (!link.isAbsolute && !link.startsWith("..")) {
                            val source = destination.toPath().resolve(link)
                            if (Files.exists(source)) {
                                output.parentFile?.mkdirs()
                                Files.copy(source, output.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                            }
                        }
                    }
                    entry.isFile -> {
                        output.parentFile?.mkdirs()
                        FileOutputStream(output).use { out ->
                            var remaining = entry.size
                            val buffer = ByteArray(32 * 1024)
                            while (remaining > 0L) {
                                val count = tar.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                if (count < 0) throw IOException("Debian layer bị cắt giữa file.")
                                out.write(buffer, 0, count)
                                remaining -= count
                            }
                        }
                        output.setReadable(true, false)
                        output.setWritable(true, true)
                        if ((entry.mode and 73) != 0) output.setExecutable(true, false)
                    }
                }
            }
        }
    }
}
