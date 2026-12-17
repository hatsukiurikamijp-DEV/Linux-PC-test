package com.urikami.os

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private var receiverRegistered = false

    private val amber = Color.rgb(255, 176, 0)
    private val teal = Color.rgb(57, 197, 187)
    private val dark = Color.rgb(18, 18, 18)
    private val panel = Color.rgb(30, 30, 30)
    private val white = Color.rgb(242, 242, 242)
    private val muted = Color.rgb(163, 163, 163)

    private val prefs by lazy { getSharedPreferences("urikami", MODE_PRIVATE) }
    private var repo: String
        get() = prefs.getString("repo", TermuxBridge.DEFAULT_REPO) ?: TermuxBridge.DEFAULT_REPO
        set(v) { prefs.edit().putString("repo", v).apply() }
    private var branch: String
        get() = prefs.getString("branch", TermuxBridge.DEFAULT_BRANCH) ?: TermuxBridge.DEFAULT_BRANCH
        set(v) { prefs.edit().putString("branch", v).apply() }
    private var forceGaming: Boolean
        get() = prefs.getBoolean("force_gaming", false)
        set(v) { prefs.edit().putBoolean("force_gaming", v).apply() }

    private val usbAction: String
        get() = "${packageName}.USB_PERMISSION"

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != usbAction) return
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            val device = usbDevice(intent)
            val name = device?.let { UsbDevices.displayName(it) } ?: "thiết bị USB"
            toast(if (granted) "Đã cấp quyền USB cho $name. Giao thức nút/LCD cần driver riêng."
                else "Chưa được cấp quyền USB cho $name.")
            render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerUsbPermissionReceiver()
        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            try { unregisterReceiver(usbReceiver) } catch (_: IllegalArgumentException) { }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    private fun registerUsbPermissionReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(usbAction)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(usbReceiver, filter)
        }
        receiverRegistered = true
    }

    @Suppress("DEPRECATION")
    private fun usbDevice(intent: Intent): UsbDevice? =
        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)

    private fun render() {
        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(28))
            setBackgroundColor(dark)
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(text("UrikamiOS", 29f, amber, true))
        root.addView(text("Hybrid Linux Desktop · Debian ARM64 · KDE Plasma", 14f, muted))
        root.addView(gap(12))
        deviceCard()
        usbCard()
        termuxCard()
        installCard()
        desktopCard()
        sourceCard()
        root.addView(text(
            "Android giữ quyền quản lý Wi-Fi, Bluetooth và USB. Debian nhận mạng được Android chia sẻ. " +
                "Stream Deck hiện mới hỗ trợ dò HID và xin quyền USB; điều khiển nút/LCD chưa hoàn thiện.",
            12f, muted
        ))
    }

    private fun deviceCard() {
        val c = card("Thiết bị và mạng")
        val soc = listOf(DeviceInfo.socManufacturer(), DeviceInfo.socModel())
            .filter { it.isNotBlank() }.joinToString(" ").ifBlank { Build.HARDWARE }
        c.addView(text("Chip: $soc", 14f, white))
        c.addView(text("RAM: ${DeviceInfo.ramMb(this)} MB · Android API ${Build.VERSION.SDK_INT}", 13f, white))
        c.addView(text("Mạng: ${DeviceInfo.networkSummary(this)}", 13f, teal))
        val support = DeviceInfo.gamingSupport()
        val color = when (support.level) {
            Support.OK -> Color.rgb(123, 216, 143)
            Support.UNKNOWN -> Color.rgb(245, 166, 35)
            Support.NO -> Color.rgb(240, 96, 93)
        }
        c.addView(text("Gaming: ${support.reason}", 12f, color))
        c.addView(text(
            if (DeviceInfo.isInstalled(this, "com.termux.x11")) "Termux:X11: đã cài" else "Termux:X11: chưa thấy",
            12f, if (DeviceInfo.isInstalled(this, "com.termux.x11")) Color.rgb(123, 216, 143) else muted
        ))
    }

    private fun usbCard() {
        val c = card("USB / Stream Deck")
        val devices = UsbDevices.hidDevices(this)
        if (devices.isEmpty()) {
            c.addView(text("Chưa thấy USB HID. Hãy cắm thiết bị qua USB OTG rồi làm mới.", 13f, muted))
        } else {
            devices.forEach { d ->
                val deck = UsbDevices.isStreamDeck(d)
                val allowed = UsbDevices.hasPermission(this, d)
                c.addView(text(
                    "${if (deck) "Elgato Stream Deck" else "USB HID"} · ${UsbDevices.displayName(d)}",
                    14f, if (deck) teal else white, deck
                ))
                c.addView(text(UsbDevices.identity(d), 12f, muted))
                if (allowed) {
                    c.addView(text("Android đã cấp quyền cho thiết bị.", 12f, Color.rgb(123, 216, 143)))
                } else {
                    button(c, "Xin quyền truy cập USB", teal) {
                        UsbDevices.requestPermission(this, d, usbAction)
                    }
                }
            }
        }
        button(c, "Làm mới danh sách USB", Color.DKGRAY) { render() }
        c.addView(text(
            "Phần này mới dò thiết bị HID và xin quyền Android. Đẩy ảnh lên phím, nhận sự kiện nút và profile " +
                "cần giao thức riêng cho từng mẫu Stream Deck.",
            12f, muted
        ))
    }

    private fun termuxCard() {
        val c = card("Termux")
        val installed = DeviceInfo.termuxInstalled(this)
        val allowed = installed && DeviceInfo.termuxPermissionGranted(this)
        c.addView(text(if (installed) "Termux đã cài" else "Chưa cài Termux (F-Droid/GitHub)", 13f,
            if (installed) Color.rgb(123, 216, 143) else Color.rgb(240, 96, 93)))
        c.addView(text(if (allowed) "Quyền RUN_COMMAND: đã cấp" else "Quyền RUN_COMMAND: chưa cấp", 13f, muted))
        if (installed && !allowed) {
            button(c, "Mở cài đặt quyền RUN_COMMAND", teal) {
                val settings = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
                startActivity(settings)
            }
            c.addView(text(
                "Trong App Info → Permissions → Additional permissions, bật quyền " +
                    "\"Run commands in Termux environment\" rồi quay lại app.",
                12f, muted
            ))
        }
        if (installed) {
            button(c, "Sao chép lệnh bật allow-external-apps", teal) {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("urikami", TermuxBridge.ENABLE_EXTERNAL_APPS_CMD))
                toast("Đã sao chép. Mở Termux, dán và chạy lệnh.")
            }
            button(c, "Mở Termux") { openPackage(TermuxBridge.PKG) }
        }
    }

    private fun installCard() {
        val c = card("Cài Debian + KDE Plasma")
        c.addView(text("Cài một hoặc cả hai giao diện UrikamiOS/MikuOS. Cần khoảng 8 GB trống; lần đầu tải KDE khá lớn.", 12f, muted))
        val ready = DeviceInfo.termuxInstalled(this) && DeviceInfo.termuxPermissionGranted(this)
        button(c, "Cài UrikamiOS", amber, ready) { confirmInstall("urikami", "UrikamiOS") }
        button(c, "Cài MikuOS", teal, ready) { confirmInstall("miku", "MikuOS") }
        button(c, "Cài cả hai giao diện", amber, ready) { confirmInstall("both", "cả hai giao diện") }
    }

    private fun desktopCard() {
        val c = card("Desktop và Gaming")
        val ready = DeviceInfo.termuxInstalled(this) && DeviceInfo.termuxPermissionGranted(this)
        button(c, "Mở KDE Plasma", amber, ready) { runTermux(TermuxBridge.START_SCRIPT, false) }
        button(c, "Dừng desktop", Color.DKGRAY, ready) { runTermux(TermuxBridge.STOP_SCRIPT, true) }
        button(c, "Kiểm tra hệ thống", Color.DKGRAY, ready) { runTermux(TermuxBridge.DOCTOR_SCRIPT, true) }
        button(c, "Mở Gaming Mode (DroidDeck)", teal) { openGaming() }
        if (!DeviceInfo.isInstalled(this, DeviceInfo.DROIDDECK_PKG)) {
            c.addView(text("DroidDeck chưa cài; đây là ứng dụng bên thứ ba GPL-3.0, không được đóng gói trong APK.", 12f, muted))
        }
    }

    private fun sourceCard() {
        val c = card("Nguồn cài đặt GitHub")
        c.addView(text("Repository private cần đăng nhập GitHub CLI trong Termux: pkg install gh && gh auth login. Không nhúng token vào APK.", 12f, muted))
        val repoInput = edit("owner/repo", repo)
        val branchInput = edit("branch", branch)
        c.addView(repoInput)
        c.addView(branchInput)
        button(c, "Lưu repository và nhánh", teal) {
            val r = repoInput.text.toString().trim()
            val b = branchInput.text.toString().trim().ifBlank { TermuxBridge.DEFAULT_BRANCH }
            if (!TermuxBridge.isValidRepo(r) || !TermuxBridge.isValidBranch(b)) {
                toast("Tên repo hoặc nhánh không hợp lệ.")
            } else {
                repo = r
                branch = b
                toast("Đã lưu.")
                render()
            }
        }
    }

    private fun confirmInstall(os: String, name: String) {
        AlertDialog.Builder(this)
            .setTitle("Cài $name?")
            .setMessage("Tải mã từ github.com/$repo ($branch), sau đó cài Debian và KDE Plasma. Repository private cần gh auth login trong Termux.")
            .setPositiveButton("Cài") { _, _ ->
                try { runTermux(TermuxBridge.installScript(repo, branch, os), true) }
                catch (e: IllegalArgumentException) { toast(e.message ?: "Thông số không hợp lệ") }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun runTermux(script: String, keepOpen: Boolean) {
        TermuxBridge.run(this, script, keepOpen).onFailure {
            toast("Không gọi được Termux. Hãy bật allow-external-apps và cấp quyền RUN_COMMAND.")
        }
    }

    private fun openPackage(pkg: String) {
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) } ?: toast("Chưa cài $pkg")
    }

    private fun openGaming() {
        val intent = packageManager.getLaunchIntentForPackage(DeviceInfo.DROIDDECK_PKG)
        if (intent != null) startActivity(intent)
        else AlertDialog.Builder(this)
            .setTitle("Chưa cài DroidDeck")
            .setMessage("DroidDeck là ứng dụng bên thứ ba theo GPL-3.0. Mã và APK không được gộp trong UrikamiOS.")
            .setPositiveButton("Mở trang tải") { _, _ ->
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DeviceInfo.DROIDDECK_RELEASES)))
            }.setNegativeButton("Đóng", null).show()
    }

    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }

    private fun gap(height: Int) = android.view.View(this).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(height))
    }

    private fun card(title: String): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
            background = GradientDrawable().apply {
                setColor(panel)
                cornerRadius = dp(14).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        c.addView(text(title, 16f, amber, true))
        root.addView(c)
        return c
    }

    private fun button(parent: LinearLayout, title: String, color: Int = amber, enabled: Boolean = true, run: () -> Unit) {
        val b = Button(this).apply {
            text = title
            isAllCaps = false
            isEnabled = enabled
            setTextColor(if (enabled) Color.BLACK else muted)
            background = GradientDrawable().apply {
                setColor(if (enabled) color else Color.DKGRAY)
                cornerRadius = dp(9).toFloat()
            }
            setOnClickListener { run() }
        }
        parent.addView(b, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(7) })
    }

    private fun edit(hintText: String, value: String) = EditText(this).apply {
        hint = hintText
        setText(value)
        setTextColor(white)
        setHintTextColor(muted)
        setSingleLine()
        inputType = InputType.TYPE_CLASS_TEXT
    }
}
