package com.urikami.os

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedReader
import java.io.InputStreamReader

/** Runs an app-bundled Debian setup script and displays progress without a shell prompt. */
class ComponentInstallerActivity : Activity() {
    companion object {
        const val EXTRA_COMPONENT = "component"
    }

    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var process: Process? = null
    @Volatile private var running = false
    private lateinit var status: TextView
    private lateinit var log: TextView
    private lateinit var progress: ProgressBar
    private lateinit var close: Button
    private var component = "kde"

    private val background = Color.rgb(10, 13, 19)
    private val surface = Color.rgb(22, 28, 39)
    private val accent = Color.rgb(77, 220, 204)
    private val textColor = Color.rgb(241, 245, 249)
    private val muted = Color.rgb(145, 158, 176)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        component = intent.getStringExtra(EXTRA_COMPONENT) ?: "kde"
        if (component !in setOf("kde", "gaming")) {
            finish()
            return
        }
        window.statusBarColor = background
        window.navigationBarColor = background
        buildUi()
        startInstaller()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(18))
            setBackgroundColor(this@ComponentInstallerActivity.background)
        }
        val title = TextView(this).apply {
            text = if (component == "kde") "KDE Plasma setup" else "Windows components setup"
            textSize = 22f
            setTextColor(textColor)
            typeface = Typeface.DEFAULT_BOLD
        }
        status = TextView(this).apply {
            text = "Preparing installer…"
            textSize = 12f
            setTextColor(accent)
            setPadding(0, dp(10), 0, dp(10))
        }
        progress = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(accent)
        }
        log = TextView(this).apply {
            text = ""
            textSize = 11f
            setTextColor(textColor)
            typeface = Typeface.MONOSPACE
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                setColor(surface)
                cornerRadius = dp(15).toFloat()
            }
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = false
            addView(log)
        }
        close = Button(this).apply {
            text = "Cancel installation"
            isAllCaps = false
            setOnClickListener { requestClose() }
        }
        root.addView(title)
        root.addView(status)
        root.addView(progress, LinearLayout.LayoutParams(-1, dp(5)))
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(14)
            bottomMargin = dp(10)
        })
        root.addView(close, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    private fun startInstaller() {
        if (!LinuxRuntimeManager.isInstalled(this)) {
            status.text = "Linux Runtime is not installed."
            progress.visibility = View.GONE
            close.text = "Close"
            return
        }
        running = true
        Thread({
            try {
                val child = LinuxRuntimeManager.startBundledScript(this, component)
                process = child
                BufferedReader(InputStreamReader(child.inputStream)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        handler.post { appendLog(line) }
                    }
                }
                val exitCode = child.waitFor()
                handler.post {
                    running = false
                    progress.visibility = View.GONE
                    status.text = if (exitCode == 0) "Installation completed." else "Installer exited with code $exitCode."
                    status.setTextColor(if (exitCode == 0) Color.rgb(103, 220, 157) else Color.rgb(255, 150, 120))
                    close.text = "Done"
                    close.setOnClickListener { finish() }
                    if (exitCode != 0) Toast.makeText(this, "Component installation did not finish.", Toast.LENGTH_LONG).show()
                }
            } catch (error: Exception) {
                handler.post {
                    running = false
                    progress.visibility = View.GONE
                    status.text = "Could not start installer: ${error.message}"
                    close.text = "Close"
                }
            }
        }, "Urikami-Component-Installer").apply { isDaemon = true; start() }
    }

    private fun appendLog(line: String) {
        if (isFinishing || isDestroyed) return
        log.append(line + "\n")
        if (log.length() > 50000) {
            log.text = log.text.takeLast(30000)
        }
        (log.parent as? ScrollView)?.post {
            (log.parent as? ScrollView)?.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun requestClose() {
        if (!running) {
            finish()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Stop installation?")
            .setMessage("The package installation process will be stopped.")
            .setNegativeButton("Continue") { _, _ -> }
            .setPositiveButton("Stop") { _, _ ->
                process?.destroy()
                running = false
                finish()
            }
            .show()
    }

    override fun onDestroy() {
        if (isFinishing && running) process?.destroy()
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
