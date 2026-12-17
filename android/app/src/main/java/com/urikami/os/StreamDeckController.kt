package com.urikami.os

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.min

/**
 * Direct Android USB Host driver for the documented Stream Deck Classic 15-key
 * main protocol (2019 / Mk.2 family). Other models remain visible but are not
 * falsely reported as supported.
 */
class StreamDeckController {
    companion object {
        private const val VENDOR_ID = 0x0fd9
        private val SUPPORTED_PIDS = setOf(0x006d, 0x0080, 0x00a5, 0x00b9)
        private const val REPORT_SIZE = 1024
        private const val HEADER_SIZE = 8
        private const val CHUNK_SIZE = REPORT_SIZE - HEADER_SIZE
    }

    @Volatile private var connected = false
    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var input: UsbEndpoint? = null
    private var output: UsbEndpoint? = null
    private var reader: Thread? = null
    private val writeLock = Any()

    fun isSupported(device: UsbDevice): Boolean =
        device.vendorId == VENDOR_ID && device.productId in SUPPORTED_PIDS

    fun modelName(device: UsbDevice): String = when (device.productId) {
        0x006d -> "Stream Deck 2019 · 15 phím"
        0x0080 -> "Stream Deck Mk.2 · 15 phím"
        0x00a5 -> "Stream Deck Mk.2 Scissor · 15 phím"
        0x00b9 -> "Stream Deck 15-Key Module"
        0x0060 -> "Stream Deck đời đầu · giao thức khác"
        else -> "Elgato Stream Deck · chưa xác định giao thức"
    }

    @Synchronized
    fun connect(context: Context, device: UsbDevice, onKey: (Int, Boolean) -> Unit): String? {
        disconnect()
        if (!isSupported(device)) return "Mẫu Stream Deck này chưa có driver tương thích."
        val manager = context.getSystemService(Context.USB_SERVICE) as android.hardware.usb.UsbManager
        if (!manager.hasPermission(device)) return "Chưa được cấp quyền USB."
        val opened = manager.openDevice(device) ?: return "Android không mở được kết nối USB."
        var selected: UsbInterface? = null
        var inputEndpoint: UsbEndpoint? = null
        var outputEndpoint: UsbEndpoint? = null
        for (i in 0 until device.interfaceCount) {
            val candidate = device.getInterface(i)
            if (candidate.interfaceClass != 3) continue
            val inEp = (0 until candidate.endpointCount)
                .map { candidate.getEndpoint(it) }
                .firstOrNull { it.direction == UsbConstants.USB_DIR_IN }
            val outEp = (0 until candidate.endpointCount)
                .map { candidate.getEndpoint(it) }
                .firstOrNull { it.direction == UsbConstants.USB_DIR_OUT }
            if (inEp != null && outEp != null) {
                selected = candidate
                inputEndpoint = inEp
                outputEndpoint = outEp
                break
            }
        }
        if (selected == null || inputEndpoint == null || outputEndpoint == null) {
            opened.close()
            return "Không tìm thấy cặp endpoint HID đọc/ghi trên thiết bị."
        }
        if (!opened.claimInterface(selected, true)) {
            opened.close()
            return "Không chiếm được giao diện USB HID."
        }
        connection = opened
        usbInterface = selected
        input = inputEndpoint
        output = outputEndpoint
        connected = true
        reader = Thread({ readLoop(onKey) }, "Urikami-StreamDeck-USB").apply { isDaemon = true; start() }
        return null
    }

    fun updateAllKeys(labels: List<String>) {
        if (!connected) return
        for (index in 0 until min(15, labels.size)) {
            updateKeyImage(index, labels[index])
        }
    }

    fun updateKeyImage(index: Int, label: String) {
        if (!connected || index !in 0..14) return
        runCatching { sendJpeg(index, renderKey(label)) }
    }

    @Synchronized
    fun disconnect() {
        connected = false
        reader?.interrupt()
        reader = null
        val conn = connection
        val iface = usbInterface
        connection = null
        usbInterface = null
        input = null
        output = null
        if (conn != null) {
            try { if (iface != null) conn.releaseInterface(iface) } catch (_: Exception) { }
            try { conn.close() } catch (_: Exception) { }
        }
    }

    private fun readLoop(onKey: (Int, Boolean) -> Unit) {
        val buffer = ByteArray(512)
        while (connected) {
            val activeConnection = connection ?: break
            val inputEndpoint = input ?: break
            val count = try {
                activeConnection.bulkTransfer(inputEndpoint, buffer, buffer.size, 120)
            } catch (_: Exception) { -1 }
            if (count < 5 || (buffer[0].toInt() and 0xff) != 0x01 ||
                (buffer[1].toInt() and 0xff) != 0x00) continue
            val payloadSize = (buffer[2].toInt() and 0xff) or
                ((buffer[3].toInt() and 0xff) shl 8)
            val available = min(payloadSize, count - 4)
            for (index in 0 until min(15, available)) {
                val pressed = buffer[4 + index].toInt() != 0
                if (pressed) onKey(index, true)
            }
        }
    }

    private fun renderKey(label: String): ByteArray {
        val bitmap = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(28, 31, 38))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(57, 197, 187)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(3f, 3f, 69f, 69f, 8f, 8f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = if (label.length > 10) 9f else 12f
        val words = label.take(24).chunked(10)
        val startY = 36f - (words.size - 1) * 6f
        words.forEachIndexed { i, word ->
            canvas.drawText(word, 36f, startY + i * 13f, paint)
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, 72, 72, Matrix().apply {
            postRotate(180f)
        }, true)
        val stream = ByteArrayOutputStream()
        rotated.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        bitmap.recycle()
        rotated.recycle()
        return stream.toByteArray()
    }

    private fun sendJpeg(keyIndex: Int, jpeg: ByteArray) {
        val conn = connection ?: return
        val endpoint = output ?: return
        synchronized(writeLock) {
            var offset = 0
            var chunkIndex = 0
            do {
                val count = min(CHUNK_SIZE, jpeg.size - offset)
                val packet = ByteArray(REPORT_SIZE)
                packet[0] = 0x02
                packet[1] = 0x07
                packet[2] = keyIndex.toByte()
                packet[3] = if (offset + count >= jpeg.size) 0x01 else 0x00
                packet[4] = (count and 0xff).toByte()
                packet[5] = ((count ushr 8) and 0xff).toByte()
                packet[6] = (chunkIndex and 0xff).toByte()
                packet[7] = ((chunkIndex ushr 8) and 0xff).toByte()
                if (count > 0) System.arraycopy(jpeg, offset, packet, HEADER_SIZE, count)
                val sent = conn.bulkTransfer(endpoint, packet, packet.size, 3000)
                if (sent < 0) throw IOException("USB write failed for key $keyIndex.")
                offset += count
                chunkIndex++
            } while (offset < jpeg.size)
        }
    }
}
