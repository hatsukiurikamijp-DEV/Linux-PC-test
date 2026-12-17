package com.urikami.os

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private var page = "linux"
    private var runtimeBusy = false
    private var runtimeStatus = "Chưa cài Debian Runtime."
    private var runtimeProgress: Int? = null
    private var runtimeError: String? = null
    private val prefs by lazy { getSharedPreferences("urikami", MODE_PRIVATE) }

    private val amber = Color.rgb(255, 176, 0)
    private val teal = Color.rgb(57, 197, 187)
    private val dark = Color.rgb(15, 17, 22)
    private val panel = Color.rgb(29, 33, 41)
    private val white = Color.rgb(242, 244, 248)
    private val muted = Color.rgb(160, 169, 181)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
        if (LinuxRuntimeManager.isSupportedDevice() && !LinuxRuntimeManager.isInstalled(this)) {
            startRuntimeInstall()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) render()
    }

    private fun registerUsbReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(usbAction)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
    private fun render() {
        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(26))
            setBackgroundColor(dark)
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(text("UrikamiOS", 29f, amber, true))
        root.addView(text("Linux Runtime · Stream Deck · Android", 13f, muted))
        root.addView(gap(14))
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabButton(tabs, "Linux", if (page == "linux") amber else Color.DKGRAY) {
            page = "linux"; render()
        }
        tabButton(tabs, "Stream Deck", if (page == "deck") teal else Color.DKGRAY) {
            page = "deck"; render()
        }
        root.addView(tabs)
        root.addView(gap(10))
        if (page == "linux") renderLinux() else renderDeck()
        root.addView(gap(10))
        root.addView(text(
            "Android vẫn quản lý kernel và phần cứng. Linux chạy trong Debian userspace riêng của APK; " +
                "không cần Termux hoặc ứng dụng Stream Deck trung gian.",
            11f, muted
        ))
    }

    private fun renderLinux() {
        val device = card("Thiết bị")
        val soc = listOf(DeviceInfo.socManufacturer(), DeviceInfo.socModel())
            .filter { it.isNotBlank() }.joinToString(" ").ifBlank { Build.HARDWARE }
        device.addView(text("SoC: $soc", 14f, white))
        device.addView(text("RAM: ${DeviceInfo.ramMb(this)} MB · Android API ${Build.VERSION.SDK_INT}", 13f, white))
        device.addView(text("Mạng: ${DeviceInfo.networkSummary(this)}", 12f, teal))

        val runtime = card("Linux Runtime · Debian ARM64")
        val ready = LinuxRuntimeManager.isInstalled(this)
        runtime.addView(text(
            when {
                ready -> "Đã cài Debian rootfs và PRoot trong vùng dữ liệu UrikamiOS."
                runtimeBusy -> runtimeStatus
                !LinuxRuntimeManager.isSupportedDevice() -> "Thiết bị hiện tại không phải ARM64; runtime chưa hỗ trợ ABI này."
                else -> runtimeError ?: runtimeStatus
            },
            13f, if (ready) Color.rgb(123, 216, 143) else if (runtimeBusy) teal else muted
        ))
        if (runtimeBusy) {
            val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
            progress.isIndeterminate = runtimeProgress == null
            runtimeProgress?.let { progress.progress = it }
            runtime.addView(progress, LinearLayout.LayoutParams(-1, dp(8)).apply {
                topMargin = dp(8); bottomMargin = dp(8)
            })
        }
        button(runtime, if (runtimeBusy) "Đang tải Linux Runtime…" else "Tải / cài Linux Runtime", amber,
            !runtimeBusy && LinuxRuntimeManager.isSupportedDevice()) { startRuntimeInstall() }
        button(runtime, "Mở Linux Terminal trong app", teal, ready) { openLinuxTerminal() }
        runtime.addView(text(
            "Lần đầu mở ứng dụng, UrikamiOS tự tải Debian ARM64 từ Docker Registry chính thức. " +
                "Dữ liệu được lưu trong bộ nhớ riêng của APK; không tải source từ repository GitHub của dự án.",
            12f, muted
        ))

        val desktop = card("Linux Desktop")
        desktop.addView(text(
            "Bản này đã có Debian shell chạy trực tiếp trong app. Bộ hiển thị KDE Plasma/X11 nhúng " +
                "vào Activity chưa hoàn thành; nút desktop sẽ chỉ được bật sau khi có renderer nội bộ.",
            12f, muted
        ))
        button(desktop, "Mở Debian Terminal", teal, ready) { openLinuxTerminal() }
    }

    private fun renderDeck() {
        val software = card("Urikami Stream Deck · 15 phím")
        software.addView(text(
            "Bàn phím Stream Deck ảo chạy ngay trong UrikamiOS. Chạm để chạy tác vụ; nhấn giữ để đổi tên và gán hành động.",
            12f, muted
        ))
        for (rowIndex in 0 until 3) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER
            }
            for (column in 0 until 5) {
                val index = rowIndex * 5 + column
                val key = Button(this).apply {
                    text = deckLabel(index)
                    isAllCaps = false
                    textSize = 10f
                    setTextColor(if (index == 0) Color.BLACK else Color.WHITE)
                    minHeight = dp(62)
                    background = rounded(
                        when (index) {
                            0 -> amber
                            1 -> teal
                            else -> Color.rgb(54, 61, 73)
                        }, 10
                    )
                    setOnClickListener { runDeckAction(index) }
                    setOnLongClickListener { editDeckKey(index); true }
                }
                row.addView(key, LinearLayout.LayoutParams(0, dp(76), 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            software.addView(row)
        }

        val account = card("Tài khoản Stream")
        account.addView(text(
            "Chưa kết nối tài khoản. Phần đăng nhập sẽ được nối sau khi xác định đúng nhà cung cấp tài khoản.",
            12f, muted
        ))
    }

    private fun startRuntimeInstall() {
        if (runtimeBusy || LinuxRuntimeManager.isInstalled(this)) {
            render()
            return
        }
        runtimeBusy = true
        runtimeError = null
        runtimeStatus = "Đang chuẩn bị Linux Runtime…"
        runtimeProgress = null
        render()
        LinuxRuntimeManager.install(this, { progress ->
            runOnUiThread {
                runtimeStatus = progress.message
                runtimeProgress = progress.percent
                render()
            }
        }, { result ->
            runOnUiThread {
                runtimeBusy = false
                runtimeProgress = null
                result.onSuccess {
                    runtimeStatus = "Linux Runtime đã sẵn sàng."
                    runtimeError = null
                    toast("Đã cài Debian ARM64 trong UrikamiOS.")
                }.onFailure {
                    runtimeStatus = "Không cài được Linux Runtime."
                    runtimeError = it.message ?: "Lỗi không xác định."
                    toast(runtimeError ?: "Lỗi cài runtime.")
                }
                render()
            }
        })
    }

    private fun openLinuxTerminal() {
        if (!LinuxRuntimeManager.isInstalled(this)) {
            toast("Linux Runtime chưa sẵn sàng.")
            return
        }
        startActivity(Intent(this, LinuxTerminalActivity::class.java))
    }

    private fun deckLabel(index: Int): String =
        prefs.getString("deck_label_$index", when (index) {
            0 -> "Linux Terminal"
            1 -> "Install Linux"
            2 -> "Device Info"
            else -> "Key ${index + 1}"
        }) ?: "Key ${index + 1}"

    private fun deckAction(index: Int): String =
        prefs.getString("deck_action_$index", when (index) {
            0 -> "terminal"
            1 -> "runtime"
            2 -> "status"
            else -> "none"
        }) ?: "none"

    private fun runDeckAction(index: Int) {
        when (deckAction(index)) {
            "terminal" -> openLinuxTerminal()
            "runtime" -> startRuntimeInstall()
            "status" -> toast("UrikamiOS · ${Build.MODEL} · ${DeviceInfo.ramMb(this)} MB RAM")
            else -> toast("${deckLabel(index)} · chưa gán tác vụ")
        }
    }

    private fun editDeckKey(index: Int) {
        val label = EditText(this).apply {
            setText(deckLabel(index))
            setSelection(text.length)
            hint = "Tên phím"
        }
        val choices = listOf(
            "Không làm gì", "Mở Linux Terminal", "Cài Linux Runtime", "Thông tin thiết bị"
        )
        val values = listOf("none", "terminal", "runtime", "status")
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, choices)
            setSelection(values.indexOf(deckAction(index)).coerceAtLeast(0))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(label)
            addView(spinner)
        }
        AlertDialog.Builder(this)
            .setTitle("Cấu hình phím ${index + 1}")
            .setView(content)
            .setPositiveButton("Lưu") { _, _ ->
                val name = label.text.toString().trim().take(24).ifBlank { "Key ${index + 1}" }
                prefs.edit()
                    .putString("deck_label_$index", name)
                    .putString("deck_action_$index", values[spinner.selectedItemPosition])
                    .apply()
                render()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun card(title: String): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
            background = rounded(panel, 14)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
        }
        c.addView(text(title, 16f, amber, true))
        root.addView(c)
        return c
    }

    private fun button(
        parent: LinearLayout,
        title: String,
        color: Int = amber,
        enabled: Boolean = true,
        action: () -> Unit
    ) {
        val b = Button(this).apply {
            text = title
            isAllCaps = false
            isEnabled = enabled
            setTextColor(if (enabled) Color.BLACK else muted)
            background = rounded(if (enabled) color else Color.DKGRAY, 9)
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    }

    private fun tabButton(parent: LinearLayout, title: String, color: Int, action: () -> Unit) {
        val b = Button(this).apply {
            text = title
            isAllCaps = false
            setTextColor(Color.BLACK)
            background = rounded(color, 9)
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun gap(height: Int) = android.view.View(this).apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(height))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()
}
