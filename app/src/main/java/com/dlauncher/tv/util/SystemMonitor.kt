package com.dlauncher.tv.util

import android.app.ActivityManager
import android.content.Context
import android.net.TrafficStats
import android.os.Environment
import android.os.StatFs
import com.dlauncher.tv.data.SystemHealth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.NetworkInterface

class SystemMonitor(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _health = MutableStateFlow(SystemHealth())
    val health: StateFlow<SystemHealth> = _health.asStateFlow()

    private var job: Job? = null
    private var prevRxBytes = -1L
    private var prevTxBytes = -1L
    private var prevTimeMs = 0L

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            while (isActive) {
                _health.value = sample()
                delay(2000L)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    fun refreshNow() {
        _health.value = sample()
    }

    private fun sample(): SystemHealth {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val freeRamMb = mi.availMem / (1024L * 1024L)
        val freeRamPercent = ((freeRamMb.toFloat() / totalRamMb.toFloat()) * 100f).toInt().coerceIn(0, 100)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeStorageBytes = stat.availableBytes
        val totalStorageBytes = stat.totalBytes.coerceAtLeast(1L)
        val freeStorageGb = freeStorageBytes / (1024f * 1024f * 1024f)
        val totalStorageGb = totalStorageBytes / (1024f * 1024f * 1024f)

        val now = System.currentTimeMillis()
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        var downKbps = 0L
        var upKbps = 0L
        if (rx >= 0 && tx >= 0 && prevRxBytes >= 0 && prevTimeMs > 0 && now > prevTimeMs) {
            val dtSec = ((now - prevTimeMs) / 1000.0).coerceAtLeast(0.5)
            downKbps = (((rx - prevRxBytes).coerceAtLeast(0L) / 1024.0) / dtSec).toLong()
            upKbps = (((tx - prevTxBytes).coerceAtLeast(0L) / 1024.0) / dtSec).toLong()
        }
        if (rx >= 0 && tx >= 0) {
            prevRxBytes = rx
            prevTxBytes = tx
            prevTimeMs = now
        }

        val ip = findLocalIpv4()
        return SystemHealth(
            freeRamPercent = freeRamPercent,
            freeRamMb = freeRamMb,
            totalRamMb = totalRamMb,
            freeStorageGb = freeStorageGb,
            totalStorageGb = totalStorageGb,
            downloadKbps = downKbps,
            uploadKbps = upKbps,
            localIp = ip,
            isLowStorage = freeStorageGb < 1.0f
        )
    }

    companion object {
        fun findLocalIpv4(): String {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "Offline"
                for (intf in interfaces) {
                    if (!intf.isUp || intf.isLoopback) continue
                    for (addr in intf.inetAddresses) {
                        if (!addr.isLoopbackAddress && addr is Inet4Address && addr.isSiteLocalAddress) {
                            return addr.hostAddress ?: continue
                        }
                    }
                }
                "Offline"
            } catch (_: Exception) {
                "Offline"
            }
        }
    }
}
