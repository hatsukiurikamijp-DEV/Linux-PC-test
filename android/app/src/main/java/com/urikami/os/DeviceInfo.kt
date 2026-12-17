package com.urikami.os

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

enum class Support { OK, UNKNOWN, NO }

data class GamingSupport(val level: Support, val reason: String)

object DeviceInfo {
    const val DROIDDECK_PKG = "com.droiddeck.launcher"
    const val DROIDDECK_RELEASES = "https://github.com/Droid-Deck/DroidDeck/releases"

    fun socManufacturer(): String =
        if (Build.VERSION.SDK_INT >= 31) Build.SOC_MANUFACTURER.orEmpty() else ""

    fun socModel(): String =
        if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.orEmpty() else ""

    fun ramMb(context: Context): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem / (1024L * 1024L)
    }

    fun networkSummary(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        return when {
            caps == null -> "Chưa có kết nối mạng"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi (Android chia sẻ cho Debian)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mạng di động (Android chia sẻ cho Debian)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Có mạng, loại kết nối chưa xác định"
        }
    }

    @Suppress("DEPRECATION")
    fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    fun gamingSupport(): GamingSupport {
        val model = socModel().uppercase()
        val man = socManufacturer()
        val name = listOf(man, model).filter { it.isNotBlank() }.joinToString(" ")
        return if (name.isBlank()) {
            GamingSupport(Support.UNKNOWN, "Không đọc được thông tin SoC; khả năng tương thích game chưa xác minh.")
        } else {
            GamingSupport(Support.UNKNOWN, "Đã nhận diện $name; cần kiểm thử ứng dụng và driver trên thiết bị thật.")
        }
    }

    fun termuxInstalled(context: Context) = isInstalled(context, TermuxBridge.PKG)

    fun termuxPermissionGranted(context: Context): Boolean =
        context.checkSelfPermission(TermuxBridge.PERM) == PackageManager.PERMISSION_GRANTED
}
