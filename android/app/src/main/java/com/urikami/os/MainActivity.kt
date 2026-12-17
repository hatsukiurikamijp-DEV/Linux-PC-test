package com.urikami.os

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/**
 * Lightweight native dashboard. UI updates are incremental during downloads:
 * never rebuild the complete view tree for every network progress callback.
 */
class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private var page = "linux"
    private var runtimeBusy = false
    private var runtimeStatus = "Chưa cài Debian Runtime."
    private var runtimeProgress: Int? = null
    private var runtimeError: String? = null
    private var lastProgressKey = ""

    private var runtimeStatusView: TextView? = null
    private var runtimeProgressBar: ProgressBar? = null
    private var runtimeInstallButton: TextView? = null
    private var runtimeReadyDot: View? = null

    private val prefs by lazy { getSharedPreferences("urikami", MODE_PRIVATE) }

    private val amber = Color.rgb(255, 181, 72)
    private val teal = Color.rgb(77, 220, 204)
    private val dark = Color.rgb(10, 13, 19)
    private val panel = Color.rgb(22, 28, 39)
    private val panelRaised = Color.rgb(29, 37, 50)
    private val white = Color.rgb(241, 245, 249)
    private val muted = Color.rgb(145, 158, 176)
    private val green = Color.rgb(103, 220, 157)
    private val line = Color.rgb(48, 60, 77)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        page = savedInstanceState?.getString("page") ?: "linux"
        window.statusBarColor = dark
        window.navigationBarColor = dark
        window.decorView.systemUiVisibility = 0
        render()

        if (LinuxRuntimeManager.isInstalled(this)) {
            runtimeStatus = "Debian ARM64 đã sẵn sàng."
        } else if (LinuxRuntimeManager.isSupportedDevice() && !LinuxRuntimeManager.isInstalling()) {
            startRuntimeInstall()
        } else if (LinuxRuntimeManager.isInstalling()) {
            runtimeBusy = true
            runtimeStatus = "Linux Runtime đang được tải trong nền."
            updateRuntimeWidgets()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("page", page)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        // Keep the current view tree and scroll position; refresh only runtime state.
        if (::root.isInitialized && LinuxRuntimeManager.isInstalled(this)) {
            runtimeBusy = false
            runtimeStatus = "Debian ARM64 đã sẵn sàng."
            runtimeProgress = 100
            updateRuntimeWidgets()
        }
    }

    private fun render() {
        runtimeStatusView = null
        runtimeProgressBar = null
        runtimeInstallButton = null
        runtimeReadyDot = null

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(dark)
        }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(28))
            setBackgroundColor(dark)
        }
        scroll.addView(root)
        setContentView(scroll)

        buildHeader()
        buildTabs()
        root.addView(space(18))
        when (page) { "linux" -> renderLinux(); "components" -> renderComponents(); else -> renderDeck() }
        root.addView(space(12))
        val footer = text(
            "URK SYSTEMS  ·  Android host  ·  App-owned Linux runtime",
            10f, muted, true
        )
        footer.gravity = Gravity.CENTER
        footer.setPadding(0, dp(12), 0, dp(8))
        root.addView(footer)

        root.alpha = 0f
        root.translationY = dp(12).toFloat()
        root.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(360)
            .setInterpolator(DecelerateInterpolator())
            .start()
        animateCards()
        updateRuntimeWidgets()
    }

    private fun buildHeader() {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val mark = TextView(this).apply {
            text = "U"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(19, 24, 31))
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(amber, Color.rgb(255, 128, 92))
            ).apply { cornerRadius = dp(16).toFloat() }
        }
        header.addView(mark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val names = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        names.addView(text("UrikamiOS", 22f, white, true))
        names.addView(text("YOUR MOBILE LINUX WORKSPACE", 9f, muted, true))
        header.addView(names, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(chip("ARM64 · LOCAL", teal))
        root.addView(header)
        root.addView(space(18))
        root.addView(text(
            when (page) { "linux" -> "Your Linux space."; "components" -> "Your component center."; else -> "Your control deck." },
            27f, white, true
        ))
        root.addView(text(
            when (page) { "linux" -> "A desktop environment, ready when you are."; "components" -> "Install desktop and Windows compatibility layers."; else -> "Quick actions in a clean, tactile layout." },
            13f, muted
        ))
        root.addView(space(18))
    }

    private fun buildTabs() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(5), dp(5), dp(5), dp(5))
            background = rounded(panel, 17)
        }
        tab(bar, "LINUX", page == "linux", amber) { switchPage("linux") }
        tab(bar, "COMPONENTS", page == "components", teal) { switchPage("components") }
        tab(bar, "STREAM DECK", page == "deck", teal) { switchPage("deck") }
        root.addView(bar, LinearLayout.LayoutParams(-1, dp(52)))
    }

    private fun switchPage(next: String) {
        if (page == next) return
        root.animate().cancel()
        root.animate().alpha(0f).translationY(dp(8).toFloat()).setDuration(110)
            .withEndAction {
                page = next
                render()
            }.start()
    }

    private fun renderLinux() {
        val device = card("DEVICE OVERVIEW", "Live host information", teal)
        val soc = runCatching {
            listOf(DeviceInfo.socManufacturer(), DeviceInfo.socModel())
                .filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { Build.HARDWARE.ifBlank { "Unknown chipset" } }
        }.getOrDefault("Unknown chipset")
        val ram = runCatching { DeviceInfo.ramMb(this) }.getOrDefault(0L)
        val network = runCatching { DeviceInfo.networkSummary(this) }
            .getOrDefault("Network status unavailable")
        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        stats.addView(statBlock("PROCESSOR", soc, teal), LinearLayout.LayoutParams(0, -2, 1f))
        stats.addView(statBlock("MEMORY", if (ram > 0) "$ram MB" else "—", amber), LinearLayout.LayoutParams(0, -2, 1f))
        device.addView(stats)
        device.addView(space(12))
        device.addView(text("NETWORK  ·  $network", 11f, muted, true))

        val runtime = card("LINUX RUNTIME", "Debian Bookworm · ARM64", amber)
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        runtimeReadyDot = View(this).apply {
            background = rounded(if (LinuxRuntimeManager.isInstalled(this@MainActivity)) green else amber, 99)
        }
        statusRow.addView(runtimeReadyDot, LinearLayout.LayoutParams(dp(8), dp(8)))
        runtimeStatusView = text(runtimeStatus, 12f, white)
        statusRow.addView(runtimeStatusView, LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = dp(9)
        })
        runtime.addView(statusRow)
        runtimeProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = runtimeProgress == null
            progress = runtimeProgress ?: 0
            progressTintList = android.content.res.ColorStateList.valueOf(amber)
            indeterminateTintList = android.content.res.ColorStateList.valueOf(amber)
            visibility = if (runtimeBusy) View.VISIBLE else View.GONE
        }
        runtime.addView(runtimeProgressBar, LinearLayout.LayoutParams(-1, dp(5)).apply {
            topMargin = dp(14)
            bottomMargin = dp(4)
        })
        runtimeInstallButton = actionButton(
            runtime,
            if (runtimeBusy) "DOWNLOADING LINUX…" else if (LinuxRuntimeManager.isInstalled(this)) "RUNTIME INSTALLED" else "DOWNLOAD LINUX RUNTIME",
            amber,
            !runtimeBusy && !LinuxRuntimeManager.isInstalled(this)
        ) { startRuntimeInstall() }
        runtime.addView(text(
            "One-time setup. The Debian runtime is stored inside UrikamiOS; no Termux or GitHub app is required.",
            11f, muted
        ))

        val desktopReady = LinuxRuntimeManager.isKdeDesktopReady(this)
        val desktop = card("KDE PLASMA DESKTOP", "Runs inside UrikamiOS · no second app", teal)
        desktop.addView(text(
            if (desktopReady) "KDE packages are ready. Start the desktop directly in this app."
            else "Install KDE Plasma plus the private display backend once. Then this button opens the desktop in-app.",
            12f, muted
        ))
        actionButton(
            desktop,
            if (desktopReady) "RUN KDE PLASMA" else "INSTALL KDE PLASMA",
            teal,
            LinuxRuntimeManager.isInstalled(this)
        ) {
            if (desktopReady) {
                startActivity(Intent(this, LinuxDesktopActivity::class.java))
            } else {
                openComponentInstaller("kde")
            }
        }
    }

    private fun renderDeck() {
        val deck = card("Urikami Stream Deck · 15 phím", "Virtual keys · 5 × 3 layout", teal)
        deck.addView(text(
            "Tap a key to run its action. Press and hold to edit its label and action.",
            11f, muted
        ))
        deck.addView(space(12))
        for (rowIndex in 0 until 3) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (column in 0 until 5) {
                val index = rowIndex * 5 + column
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(2), dp(8), dp(2), dp(7))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        when (index) {
                            0 -> intArrayOf(Color.rgb(75, 89, 111), Color.rgb(44, 55, 73))
                            1 -> intArrayOf(Color.rgb(40, 119, 116), Color.rgb(28, 74, 79))
                            2 -> intArrayOf(Color.rgb(104, 79, 54), Color.rgb(65, 51, 42))
                            else -> intArrayOf(Color.rgb(39, 50, 67), Color.rgb(27, 35, 49))
                        }
                    ).apply {
                        cornerRadius = dp(13).toFloat()
                        setStroke(dp(1), line)
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        animatePress(this)
                        runDeckAction(index)
                    }
                    setOnLongClickListener {
                        editDeckKey(index)
                        true
                    }
                }
                val label = deckLabel(index)
                tile.addView(text(
                    when (index) { 0 -> "◈"; 1 -> "↓"; 2 -> "⌁"; else -> "%02d".format(index + 1) },
                    17f, if (index == 0) amber else if (index == 1) teal else white, true
                ))
                tile.addView(text(
                    label.uppercase().take(10),
                    8f, white, true
                ))
                row.addView(tile, LinearLayout.LayoutParams(0, dp(72), 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            }
            deck.addView(row)
        }

        val account = card("STEAM ACCOUNT", "Account connection", amber)
        account.addView(text(
            "Not connected. Steam sign-in will use the official authentication flow when account integration is enabled.",
            12f, muted
        ))
        val note = card("YOUR DECK", "Made for touch", teal)
        note.addView(text(
            "The virtual keypad runs in this app. No external Stream Deck app or USB hardware is required for this mode.",
            12f, muted
        ))
    }


    private fun renderComponents() {
        val kde = card("KDE PLASMA", "Desktop environment · Debian ARM64", amber)
        kde.addView(text(
            "Install the Plasma desktop, window manager, panel, settings and core KDE apps from Debian's signed repositories.",
            12f, muted
        ))
        actionButton(kde, "INSTALL KDE PLASMA PACKAGES", amber, LinuxRuntimeManager.isInstalled(this)) {
            openComponentInstaller("kde")
        }
        actionButton(kde, "LAUNCH DESKTOP · RENDERER PENDING", teal, false) { }

        val gaming = card("WINDOWS COMPATIBILITY STACK", "Optional · large download · experimental", teal)
        val stack = listOf(
            "Compatibility Layer  ·  Wine x86_64",
            "CPU Translator  ·  Box64",
            "GPU Driver  ·  Turnip (Adreno only; host integration pending)",
            "DirectX / Vulkan  ·  DXVK + VKD3D-Proton",
            "Windows Runtime  ·  Visual C++ 2022"
        )
        stack.forEach { gaming.addView(text("•  $it", 11f, white)) }
        gaming.addView(space(8))
        actionButton(gaming, "INSTALL WINDOWS COMPONENTS", teal, LinuxRuntimeManager.isInstalled(this)) {
            openComponentInstaller("gaming")
        }
        gaming.addView(text(
            "This compiles Box64 and downloads Wine and Windows runtimes. It can take a long time and needs substantial free storage. Turnip is not installed automatically.",
            11f, muted
        ))

        val gpu = card("GPU DRIVER COMPATIBILITY", "Safe hardware matching", amber)
        gpu.addView(text(
            "Your uploaded Android Turnip V32 is a host-side Android library. The A8xx Linux archive requires Adreno 8xx / Snapdragon 8 Elite and glibc 2.38+, while this Debian Bookworm runtime is glibc 2.36. Neither is installed automatically.",
            11f, muted
        ))

        val usb = card("ELGATO USB ACCESS", "Linux host vs Android", teal)
        usb.addView(text(
            "The udev rule with vendor ID 0fd9 is available for a full Linux PC. Android does not run udev inside this app; Android USB Host permission is the correct path. The virtual 15-key deck remains available in the Stream Deck tab.",
            11f, muted
        ))
    }

    private fun openComponentInstaller(component: String) {
        if (!LinuxRuntimeManager.isInstalled(this)) {
            toast("Hãy cài Linux Runtime trước.")
            return
        }
        startActivity(
            Intent(this, ComponentInstallerActivity::class.java)
                .putExtra(ComponentInstallerActivity.EXTRA_COMPONENT, component)
        )
    }

    private fun startRuntimeInstall() {
        if (runtimeBusy || LinuxRuntimeManager.isInstalling()) {
            runtimeBusy = true
            runtimeStatus = "Linux Runtime đang được tải trong nền."
            updateRuntimeWidgets()
            return
        }
        if (LinuxRuntimeManager.isInstalled(this)) {
            runtimeBusy = false
            runtimeStatus = "Debian ARM64 đã sẵn sàng."
            updateRuntimeWidgets()
            return
        }
        if (!LinuxRuntimeManager.isSupportedDevice()) {
            runtimeError = "Thiết bị này chưa được hỗ trợ; cần Android ARM64."
            runtimeStatus = runtimeError!!
            updateRuntimeWidgets()
            toast(runtimeStatus)
            return
        }

        runtimeBusy = true
        runtimeError = null
        runtimeStatus = "Đang chuẩn bị Linux Runtime…"
        runtimeProgress = null
        lastProgressKey = ""
        updateRuntimeWidgets()

        LinuxRuntimeManager.install(this, { progress ->
            // Network reads can emit hundreds of callbacks. Only redraw the tiny
            // status/progress widgets when the visible state actually changes.
            val key = "${progress.message}|${progress.percent}"
            if (key != lastProgressKey) {
                lastProgressKey = key
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    runtimeStatus = progress.message
                    runtimeProgress = progress.percent
                    updateRuntimeWidgets()
                }
            }
        }, { result ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                runtimeBusy = false
                runtimeProgress = null
                result.onSuccess {
                    runtimeStatus = "Debian ARM64 đã sẵn sàng."
                    runtimeError = null
                    toast("Linux Runtime đã cài đặt.")
                }.onFailure {
                    runtimeStatus = "Không thể cài Linux Runtime."
                    runtimeError = it.message ?: "Lỗi không xác định."
                    toast(runtimeError ?: runtimeStatus)
                }
                updateRuntimeWidgets()
            }
        })
    }

    private fun updateRuntimeWidgets() {
        if (!::root.isInitialized) return
        val installed = runCatching { LinuxRuntimeManager.isInstalled(this) }.getOrDefault(false)
        val status = when {
            installed -> "Debian ARM64 đã sẵn sàng."
            runtimeBusy -> runtimeStatus
            !LinuxRuntimeManager.isSupportedDevice() -> runtimeError ?: "Thiết bị cần Android ARM64."
            else -> runtimeError ?: runtimeStatus
        }
        runtimeStatusView?.text = status
        runtimeReadyDot?.background = rounded(
            if (installed) green else if (runtimeBusy) teal else amber, 99
        )
        runtimeProgressBar?.apply {
            visibility = if (runtimeBusy) View.VISIBLE else View.GONE
            isIndeterminate = runtimeProgress == null
            runtimeProgress?.let { progress = it }
        }
        runtimeInstallButton?.apply {
            text = when {
                runtimeBusy -> "DOWNLOADING LINUX…"
                installed -> "RUNTIME INSTALLED"
                else -> "DOWNLOAD LINUX RUNTIME"
            }
            isEnabled = !runtimeBusy && !installed && LinuxRuntimeManager.isSupportedDevice()
            alpha = if (isEnabled) 1f else .62f
        }
    }

    private fun openLinuxConsole() {
        if (!LinuxRuntimeManager.isInstalled(this)) {
            toast("Linux Runtime chưa sẵn sàng.")
            return
        }
        startActivity(Intent(this, LinuxTerminalActivity::class.java))
    }

    private fun deckLabel(index: Int): String =
        prefs.getString("deck_label_$index", when (index) {
            0 -> "Linux Console"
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
            "terminal" -> openLinuxConsole()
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
            "Không làm gì", "Mở Linux console", "Cài Linux Runtime", "Thông tin thiết bị"
        )
        val values = listOf("none", "terminal", "runtime", "status")
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                choices
            )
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
                val name = label.text.toString().trim().take(24)
                    .ifBlank { "Key ${index + 1}" }
                prefs.edit()
                    .putString("deck_label_$index", name)
                    .putString("deck_action_$index", values[spinner.selectedItemPosition])
                    .apply()
                render()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun card(title: String, subtitle: String, accent: Int): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(panelRaised, panel)
            ).apply {
                cornerRadius = dp(19).toFloat()
                setStroke(dp(1), line)
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(12)
            }
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBlock.addView(text(title, 11f, accent, true))
        titleBlock.addView(text(subtitle, 10f, muted))
        heading.addView(titleBlock, LinearLayout.LayoutParams(0, -2, 1f))
        val indicator = View(this).apply { background = rounded(accent, 99) }
        heading.addView(indicator, LinearLayout.LayoutParams(dp(7), dp(7)))
        c.addView(heading)
        c.addView(space(13))
        root.addView(c)
        return c
    }

    private fun statBlock(label: String, value: String, accent: Int): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(label, 9f, muted, true))
            addView(text(value.take(28), 12f, accent, true))
        }

    private fun chip(label: String, color: Int): TextView = text(label, 9f, color, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(9), dp(7), dp(9), dp(7))
        background = GradientDrawable().apply {
            setColor(Color.argb(25, Color.red(color), Color.green(color), Color.blue(color)))
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), Color.argb(90, Color.red(color), Color.green(color), Color.blue(color)))
        }
    }

    private fun tab(parent: LinearLayout, title: String, selected: Boolean, accent: Int, action: () -> Unit) {
        val item = TextView(this).apply {
            text = title
            gravity = Gravity.CENTER
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (selected) dark else muted)
            background = rounded(if (selected) accent else Color.TRANSPARENT, 13)
            setOnClickListener {
                animatePress(this)
                action()
            }
        }
        parent.addView(item, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
            setMargins(dp(2), 0, dp(2), 0)
        })
    }

    private fun actionButton(
        parent: LinearLayout,
        label: String,
        color: Int,
        enabled: Boolean = true,
        action: () -> Unit
    ): TextView {
        val b = TextView(this).apply {
            text = label
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minHeight = dp(46)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setTextColor(if (enabled) dark else muted)
            background = rounded(if (enabled) color else Color.rgb(47, 56, 69), 13)
            isClickable = enabled
            isFocusable = enabled
            alpha = if (enabled) 1f else .72f
            setOnClickListener {
                if (enabled) {
                    animatePress(this)
                    action()
                }
            }
        }
        parent.addView(b, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(12)
            bottomMargin = dp(10)
        })
        return b
    }

    private fun animatePress(view: View) {
        view.animate().cancel()
        view.animate().scaleX(.96f).scaleY(.96f).setDuration(75)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(150)
                    .setInterpolator(DecelerateInterpolator()).start()
            }.start()
    }

    private fun animateCards() {
        val host = root
        host.post {
            for (index in 0 until host.childCount) {
                val child = host.getChildAt(index)
                if (index == 0 || child.height == 0) continue
                child.alpha = 0f
                child.translationY = dp(10).toFloat()
                child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay((index * 28L).coerceAtMost(180L))
                    .setDuration(260)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            setTextSize(size)
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(2), 0, dp(2))
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(height))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun toast(value: String) =
        Toast.makeText(this, value, Toast.LENGTH_LONG).show()
}
