package com.urikami.os

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.min

/** Full-screen KDE session hosted by the app-managed Debian runtime. */
class LinuxDesktopActivity : Activity() {
    private lateinit var surface: DesktopSurfaceView
    private lateinit var status: TextView
    private var desktopProcess: Process? = null
    @Volatile private var client: RfbClient? = null
    @Volatile private var stopping = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.statusBarColor = Color.rgb(8, 10, 15)
        window.navigationBarColor = Color.rgb(8, 10, 15)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        buildUi()
        startDesktopSession()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setBackgroundColor(Color.rgb(12, 16, 24))
        }
        val close = Button(this).apply {
            text = "←"
            isAllCaps = false
            setOnClickListener { finish() }
        }
        val title = TextView(this).apply {
            text = "KDE PLASMA"
            textSize = 13f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(10), 0, dp(8), 0)
        }
        status = TextView(this).apply {
            text = "Starting private Linux display…"
            textSize = 10f
            setTextColor(Color.rgb(112, 220, 199))
            maxLines = 1
        }
        val keyboard = Button(this).apply {
            text = "⌨"
            contentDescription = "Open keyboard"
            isAllCaps = false
            setOnClickListener { openKeyboard() }
        }
        toolbar.addView(close, LinearLayout.LayoutParams(dp(48), dp(42)))
        toolbar.addView(title)
        toolbar.addView(status, LinearLayout.LayoutParams(0, -2, 1f))
        toolbar.addView(keyboard, LinearLayout.LayoutParams(dp(52), dp(42)))
        surface = DesktopSurfaceView(this) { x, y, mask ->
            client?.sendPointerEvent(x, y, mask)
        }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, dp(50)))
        root.addView(surface, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        surface.isFocusable = true
        surface.isFocusableInTouchMode = true
        surface.requestFocus()
    }

    private fun startDesktopSession() {
        if (!LinuxRuntimeManager.isKdeDesktopReady(this)) {
            status.text = "KDE is not installed. Open Components first."
            return
        }
        Thread({
            try {
                setStatus("Starting Xvfb and KDE Plasma…")
                val process = LinuxRuntimeManager.startDesktop(this)
                if (stopping || isFinishing || isDestroyed) {
                    process.destroy()
                    return@Thread
                }
                desktopProcess = process
                Thread({
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            if (line.contains("error", ignoreCase = true) ||
                                line.contains("failed", ignoreCase = true)) {
                                setStatus(line.take(90))
                            }
                        }
                    }
                }, "Urikami-Desktop-Log").apply { isDaemon = true; start() }

                var connected: RfbClient? = null
                var lastError: Throwable? = null
                var attempt = 0
                while (attempt < 50 && !stopping && !isFinishing && !isDestroyed) {
                    if (!process.isAlive) {
                        throw IOException("KDE process exited before the display was ready.")
                    }
                    try {
                        connected = RfbClient.connect(
                            onFrame = { bitmap ->
                                mainHandler.post {
                                    if (!isFinishing && !isDestroyed) {
                                        surface.setBitmap(bitmap)
                                        status.text = "KDE Plasma · ${bitmap.width}×${bitmap.height}"
                                    }
                                }
                            },
                            onError = { error -> setStatus("Desktop display stopped: ${error.message}") }
                        )
                        break
                    } catch (error: Exception) {
                        lastError = error
                        attempt += 1
                        Thread.sleep(500)
                    }
                }
                if (connected == null) {
                    throw IOException("Cannot connect to the private desktop display.", lastError)
                }
                client = connected
                setStatus("Connected · touch to click · keyboard button to type")
                connected.start()
            } catch (error: Exception) {
                setStatus("Desktop failed: ${error.message ?: error.javaClass.simpleName}")
            }
        }, "Urikami-Desktop-Launch").apply { isDaemon = true; start() }
    }

    private fun setStatus(message: String) {
        mainHandler.post {
            if (!isFinishing && !isDestroyed) status.text = message
        }
    }

    private fun openKeyboard() {
        val edit = EditText(this).apply {
            hint = "Type text for KDE Plasma"
            minLines = 2
            maxLines = 5
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Linux keyboard")
            .setView(edit)
            .setNegativeButton("Close", null)
            .setPositiveButton("Send", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                client?.sendText(edit.text.toString())
                edit.text.clear()
            }
            edit.requestFocus()
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT)
        }
        dialog.show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val activeClient = client
        if (activeClient != null &&
            (event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP)) {
            val keysym = keySym(event)
            if (keysym != 0) {
                activeClient.sendKeyEvent(keysym, event.action == KeyEvent.ACTION_DOWN)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun keySym(event: KeyEvent): Int {
        when (event.keyCode) {
            KeyEvent.KEYCODE_ENTER -> return 0xff0d
            KeyEvent.KEYCODE_TAB -> return 0xff09
            KeyEvent.KEYCODE_DEL -> return 0xff08
            KeyEvent.KEYCODE_FORWARD_DEL -> return 0xffff
            KeyEvent.KEYCODE_ESCAPE -> return 0xff1b
            KeyEvent.KEYCODE_DPAD_LEFT -> return 0xff51
            KeyEvent.KEYCODE_DPAD_UP -> return 0xff52
            KeyEvent.KEYCODE_DPAD_RIGHT -> return 0xff53
            KeyEvent.KEYCODE_DPAD_DOWN -> return 0xff54
            KeyEvent.KEYCODE_MOVE_HOME -> return 0xff50
            KeyEvent.KEYCODE_MOVE_END -> return 0xff57
            KeyEvent.KEYCODE_PAGE_UP -> return 0xff55
            KeyEvent.KEYCODE_PAGE_DOWN -> return 0xff56
            KeyEvent.KEYCODE_SHIFT_LEFT -> return 0xffe1
            KeyEvent.KEYCODE_SHIFT_RIGHT -> return 0xffe2
            KeyEvent.KEYCODE_CTRL_LEFT -> return 0xffe3
            KeyEvent.KEYCODE_CTRL_RIGHT -> return 0xffe4
            KeyEvent.KEYCODE_ALT_LEFT -> return 0xffe9
            KeyEvent.KEYCODE_ALT_RIGHT -> return 0xffea
            KeyEvent.KEYCODE_META_LEFT -> return 0xffeb
            KeyEvent.KEYCODE_META_RIGHT -> return 0xffec
        }
        val unicode = event.unicodeChar
        if (unicode == 0) return 0
        return if (unicode <= 0xff) unicode else 0x01000000 or unicode
    }

    override fun onDestroy() {
        stopping = true
        client?.close()
        desktopProcess?.let { process ->
            process.destroy()
            Thread({
                try {
                    if (!process.waitFor(1500, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                        process.destroyForcibly()
                    }
                } catch (_: Exception) {
                    process.destroyForcibly()
                }
            }, "Urikami-Desktop-Stop").apply { isDaemon = true; start() }
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

/** Simple desktop canvas; input events are mapped to the remote framebuffer size. */
private class DesktopSurfaceView(
    context: Context,
    private val pointer: (Int, Int, Int) -> Unit
) : View(context) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    @Volatile private var frame: Bitmap? = null
    private var destination = RectF()
    private var buttonMask = 0

    fun setBitmap(bitmap: Bitmap) {
        frame = bitmap
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.BLACK)
        val bitmap = frame ?: return
        val scale = min(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        val drawWidth = bitmap.width * scale
        val drawHeight = bitmap.height * scale
        destination = RectF(
            (width - drawWidth) / 2f, (height - drawHeight) / 2f,
            (width + drawWidth) / 2f, (height + drawHeight) / 2f
        )
        synchronized(bitmap) {
            if (!bitmap.isRecycled) canvas.drawBitmap(bitmap, null, destination, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val bitmap = frame ?: return true
        val rect = destination
        if (rect.width() <= 0f || rect.height() <= 0f) return true
        val x = (((event.x - rect.left) / rect.width()) * bitmap.width)
            .toInt().coerceIn(0, bitmap.width - 1)
        val y = (((event.y - rect.top) / rect.height()) * bitmap.height)
            .toInt().coerceIn(0, bitmap.height - 1)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> buttonMask = 1
            MotionEvent.ACTION_POINTER_DOWN -> if (event.pointerCount >= 2) buttonMask = 4
            MotionEvent.ACTION_MOVE -> Unit
            MotionEvent.ACTION_POINTER_UP -> buttonMask = 1
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> buttonMask = 0
            else -> return true
        }
        pointer(x, y, buttonMask)
        return true
    }
}

/** Small RFB 3.8 client restricted to a loopback-only Raw framebuffer endpoint. */
private class RfbClient private constructor(
    private val socket: Socket,
    private val input: DataInputStream,
    private val output: DataOutputStream,
    width: Int,
    height: Int,
    private val onFrame: (Bitmap) -> Unit,
    private val onError: (Throwable) -> Unit
) {
    private val writeLock = Any()
    private val bitmapLock = Any()
    @Volatile private var closed = false
    @Volatile private var bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    fun start() {
        Thread({ receiveLoop() }, "Urikami-RFB-Receive").apply { isDaemon = true; start() }
    }

    private fun receiveLoop() {
        try {
            while (!closed) {
                when (input.readUnsignedByte()) {
                    0 -> {
                        input.readUnsignedByte()
                        val rectangles = input.readUnsignedShort()
                        repeat(rectangles) {
                            val x = input.readUnsignedShort()
                            val y = input.readUnsignedShort()
                            val width = input.readUnsignedShort()
                            val height = input.readUnsignedShort()
                            val encoding = input.readInt()
                            when (encoding) {
                                0 -> readRawRectangle(x, y, width, height)
                                -223 -> resizeFramebuffer(width, height)
                                -224 -> return
                                else -> throw IOException("Unsupported RFB rectangle encoding: $encoding")
                            }
                        }
                        requestFramebufferUpdate(true)
                    }
                    2 -> Unit // Bell
                    3 -> {
                        skipFully(3)
                        val length = input.readInt().toLong() and 0xffffffffL
                        if (length > 1_048_576L) throw IOException("RFB clipboard payload is too large.")
                        skipFully(length.toInt())
                    }
                    else -> throw IOException("Unknown RFB server message.")
                }
            }
        } catch (error: Exception) {
            if (!closed) onError(error)
        } finally {
            close()
        }
    }

    private fun readRawRectangle(x: Int, y: Int, width: Int, height: Int) {
        if (width <= 0 || height <= 0 || width.toLong() * height.toLong() > 16_000_000L) {
            throw IOException("Invalid framebuffer rectangle.")
        }
        val current = bitmap
        if (x + width > current.width || y + height > current.height) {
            throw IOException("Framebuffer rectangle is outside the display.")
        }
        val bytes = ByteArray(width * height * 4)
        input.readFully(bytes)
        val pixels = IntArray(width * height)
        for (index in pixels.indices) {
            val offset = index * 4
            val blue = bytes[offset].toInt() and 0xff
            val green = bytes[offset + 1].toInt() and 0xff
            val red = bytes[offset + 2].toInt() and 0xff
            pixels[index] = -0x1000000 or (red shl 16) or (green shl 8) or blue
        }
        synchronized(current) {
            current.setPixels(pixels, 0, width, x, y, width, height)
        }
        onFrame(current)
    }

    private fun resizeFramebuffer(width: Int, height: Int) {
        if (width <= 0 || height <= 0 || width.toLong() * height.toLong() > 16_000_000L) {
            throw IOException("Invalid desktop dimensions.")
        }
        synchronized(bitmapLock) {
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }
        onFrame(bitmap)
    }

    fun sendPointerEvent(x: Int, y: Int, buttons: Int) {
        send {
            writeByte(5)
            writeByte(buttons)
            writeShort(x)
            writeShort(y)
        }
    }

    fun sendKeyEvent(keysym: Int, down: Boolean) {
        send {
            writeByte(4)
            writeByte(if (down) 1 else 0)
            writeByte(0)
            writeByte(0)
            writeInt(keysym)
        }
    }

    fun sendText(text: String) {
        text.codePoints().forEach { codepoint ->
            val symbol = when (codepoint) {
                10, 13 -> 0xff0d
                9 -> 0xff09
                8 -> 0xff08
                else -> if (codepoint <= 0xff) codepoint else (0x01000000 or codepoint)
            }
            sendKeyEvent(symbol, true)
            sendKeyEvent(symbol, false)
        }
    }

    private fun requestFramebufferUpdate(incremental: Boolean) {
        val current = bitmap
        send {
            writeByte(3)
            writeByte(if (incremental) 1 else 0)
            writeShort(0)
            writeShort(0)
            writeShort(current.width)
            writeShort(current.height)
        }
    }

    private fun send(block: DataOutputStream.() -> Unit) {
        if (closed) return
        try {
            synchronized(writeLock) {
                output.block()
                output.flush()
            }
        } catch (error: Exception) {
            if (!closed) {
                onError(error)
                close()
            }
        }
    }

    private fun skipFully(length: Int) {
        var remaining = length
        val buffer = ByteArray(minOf(8192, maxOf(1, length)))
        while (remaining > 0) {
            val count = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (count < 0) throw IOException("Unexpected end of RFB stream.")
            remaining -= count
        }
    }

    fun close() {
        if (closed) return
        closed = true
        try { socket.close() } catch (_: Exception) { }
    }

    companion object {
        fun connect(
            onFrame: (Bitmap) -> Unit,
            onError: (Throwable) -> Unit
        ): RfbClient {
            val socket = Socket()
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress("127.0.0.1", 5901), 1200)
            socket.soTimeout = 6000
            val input = DataInputStream(socket.getInputStream())
            val output = DataOutputStream(socket.getOutputStream())

            try {
                val version = ByteArray(12)
                input.readFully(version)
                if (!String(version, Charsets.US_ASCII).startsWith("RFB 003.")) {
                    throw IOException("Invalid RFB server version.")
                }
                output.write("RFB 003.008\n".toByteArray(Charsets.US_ASCII))
                output.flush()

                val securityCount = input.readUnsignedByte()
                if (securityCount == 0) {
                    val reasonLength = input.readInt().coerceIn(0, 4096)
                    val reason = ByteArray(reasonLength)
                    input.readFully(reason)
                    throw IOException("RFB rejected the connection: ${String(reason, Charsets.UTF_8)}")
                }
                val securityTypes = ByteArray(securityCount)
                input.readFully(securityTypes)
                if (!securityTypes.contains(1.toByte())) {
                    throw IOException("The private RFB server did not offer local no-password mode.")
                }
                output.writeByte(1)
                output.flush()
                if (input.readInt() != 0) throw IOException("RFB security handshake failed.")

                output.writeByte(1) // Shared desktop.
                output.flush()
                val width = input.readUnsignedShort()
                val height = input.readUnsignedShort()
                val serverPixelFormat = ByteArray(16)
                input.readFully(serverPixelFormat)
                val nameLength = input.readInt().toLong() and 0xffffffffL
                if (nameLength > 1_048_576L) throw IOException("RFB desktop name is too large.")
                val name = ByteArray(nameLength.toInt())
                input.readFully(name)
                if (width <= 0 || height <= 0 || width.toLong() * height > 16_000_000L) {
                    throw IOException("The desktop has invalid dimensions.")
                }

                val client = RfbClient(socket, input, output, width, height, onFrame, onError)
                synchronized(client.writeLock) {
                    // 32-bit little-endian true-colour pixels: 0x00RRGGBB.
                    output.writeByte(0)
                    output.writeByte(0); output.writeByte(0); output.writeByte(0)
                    output.writeByte(32); output.writeByte(24); output.writeByte(0); output.writeByte(1)
                    output.writeShort(255); output.writeShort(255); output.writeShort(255)
                    output.writeByte(16); output.writeByte(8); output.writeByte(0)
                    output.writeByte(0); output.writeByte(0); output.writeByte(0)
                    // Request Raw rectangles plus DesktopSize notifications.
                    output.writeByte(2); output.writeByte(0); output.writeShort(2)
                    output.writeInt(0); output.writeInt(-223)
                    output.flush()
                }
                socket.soTimeout = 0
                client.requestFramebufferUpdate(false)
                return client
            } catch (error: Exception) {
                try { socket.close() } catch (_: Exception) { }
                throw error
            }
        }
    }
}
