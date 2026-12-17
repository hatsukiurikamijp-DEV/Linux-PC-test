package com.urikami.os

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/** Small in-app console for the app-managed Debian root filesystem. */
class LinuxTerminalActivity : Activity() {
    private lateinit var output: TextView
    private lateinit var input: EditText
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!LinuxRuntimeManager.isInstalled(this)) {
            Toast.makeText(this, "Linux Runtime chưa sẵn sàng.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(14, 17, 22))
        }
        val title = TextView(this).apply {
            text = "UrikamiOS · Debian ARM64"
            setTextColor(Color.rgb(57, 197, 187))
            textSize = 17f
        }
        output = TextView(this).apply {
            text = "Đang khởi động Linux…\n"
            setTextColor(Color.rgb(226, 232, 240))
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(4, 8, 4, 8)
        }
        val scroll = ScrollView(this).apply {
            addView(output)
        }
        input = EditText(this).apply {
            hint = "Nhập lệnh Linux rồi nhấn Enter"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, _, _ -> sendCommand(); true }
        }
        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        val send = Button(this).apply {
            text = "Chạy"
            isAllCaps = false
            setOnClickListener { sendCommand() }
        }
        val stop = Button(this).apply {
            text = "Đóng Linux"
            isAllCaps = false
            setOnClickListener { finish() }
        }
        controls.addView(send, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(stop, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(title)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(input, LinearLayout.LayoutParams(-1, -2))
        root.addView(controls)
        setContentView(root)
        startLinux()
    }

    private fun startLinux() {
        try {
            process = LinuxRuntimeManager.startShell(this)
            writer = OutputStreamWriter(process!!.outputStream)
            val reader = BufferedReader(InputStreamReader(process!!.inputStream))
            Thread({
                try {
                    while (true) {
                        val line = reader.readLine() ?: break
                        mainHandler.post {
                            output.append(line + "\n")
                            (output.parent as? ScrollView)?.post {
                                (output.parent as ScrollView).fullScroll(ScrollView.FOCUS_DOWN)
                            }
                        }
                    }
                } catch (_: Exception) { }
            }, "Urikami-Linux-Console").apply { isDaemon = true; start() }
        } catch (error: Exception) {
            append("Không thể chạy Linux: ${error.message}\n")
        }
    }

    private fun sendCommand() {
        val command = input.text.toString()
        if (command.isBlank()) return
        input.text.clear()
        try {
            writer?.apply {
                write(command)
                write("\n")
                flush()
            } ?: append("Linux chưa nhận đầu vào.\n")
        } catch (error: Exception) {
            append("Lỗi gửi lệnh: ${error.message}\n")
        }
    }

    private fun append(value: String) {
        mainHandler.post { output.append(value) }
    }

    override fun onDestroy() {
        try { writer?.close() } catch (_: Exception) { }
        process?.destroy()
        process = null
        super.onDestroy()
    }
}
