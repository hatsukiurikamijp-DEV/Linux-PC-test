package com.urikami.os

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build

/** Android USB Host discovery and permission handling for Elgato hardware. */
object UsbDevices {
    const val STREAM_DECK_VENDOR_ID = 0x0fd9

    fun manager(context: Context): UsbManager =
        context.getSystemService(Context.USB_SERVICE) as UsbManager

    fun streamDeckDevices(context: Context): List<UsbDevice> =
        manager(context).deviceList.values
            .filter { it.vendorId == STREAM_DECK_VENDOR_ID }
            .sortedBy { it.productId }

    fun isStreamDeck(device: UsbDevice): Boolean =
        device.vendorId == STREAM_DECK_VENDOR_ID

    fun hasPermission(context: Context, device: UsbDevice): Boolean =
        manager(context).hasPermission(device)

    fun displayName(device: UsbDevice): String {
        val vendor = try {
            if (Build.VERSION.SDK_INT >= 21) device.manufacturerName.orEmpty() else ""
        } catch (_: SecurityException) { "" }
        val product = try {
            if (Build.VERSION.SDK_INT >= 21) device.productName.orEmpty() else ""
        } catch (_: SecurityException) { "" }
        return listOf(vendor, product).filter { it.isNotBlank() }
            .joinToString(" ").ifBlank { "Elgato Stream Deck" }
    }

    fun identity(device: UsbDevice): String =
        "VID:%04X PID:%04X · USB #%d".format(device.vendorId, device.productId, device.deviceId)

    fun requestPermission(context: Context, device: UsbDevice, action: String) {
        val mutableFlag = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
        val intent = Intent(action).setPackage(context.packageName)
        val permissionIntent = PendingIntent.getBroadcast(context, device.deviceId, intent, flags)
        manager(context).requestPermission(device, permissionIntent)
    }
}
