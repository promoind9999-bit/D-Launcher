package com.dlauncher.tv.data

import kotlinx.serialization.Serializable

@Serializable
enum class IdleTimeoutOption(val label: String, val seconds: Int) {
    SEC_30("30s", 30),
    MIN_1("1m", 60),
    MIN_2("2m", 120),
    MIN_5("5m", 300),
    MIN_10("10m", 600),
    OFF("Off", 0)
}

@Serializable
enum class LauncherMode(val label: String) {
    DAY("Day"),
    NIGHT("Night"),
    GAMING("Gaming")
}

@Serializable
enum class WidgetType {
    WEB_URL,
    FAMILY_NOTICE,
    WORLD_CLOCK,
    SYSTEM_GAUGES
}

@Serializable
enum class WidgetRefreshOption(val label: String, val seconds: Int) {
    SEC_30("30s", 30),
    MIN_1("1m", 60),
    MIN_5("5m", 300),
    MANUAL("Manual", 0)
}

@Serializable
data class WebWidgetConfig(
    val id: String,
    val title: String,
    val type: WidgetType = WidgetType.WEB_URL,
    val url: String = "",
    val refreshInterval: WidgetRefreshOption = WidgetRefreshOption.MIN_1,
    val zoomPercent: Int = 100,
    val enabled: Boolean = true,
    val useMobileUserAgent: Boolean = true
)

@Serializable
data class DebloatRecord(
    val packageName: String,
    val appLabel: String,
    val action: String, // "UNINSTALLED" or "DISABLED"
    val timestampMs: Long
)

@Serializable
data class AdbMacro(
    val id: String,
    val name: String,
    val command: String
)

@Serializable
data class LauncherSettings(
    val use24HourClock: Boolean = false,
    val idleTimeout: IdleTimeoutOption = IdleTimeoutOption.MIN_2,
    val launcherMode: LauncherMode = LauncherMode.NIGHT,
    val autoNightEnabled: Boolean = true,
    val autoNightStartHour: Int = 20,
    val autoNightEndHour: Int = 6,
    val pinnedDockPackages: List<String> = emptyList(),
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: List<String> = emptyList(),
    val appLastUsedMs: Map<String, Long> = emptyMap(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val wallpaperPaths: List<String> = emptyList(),
    val activeWallpaperPath: String? = null,
    val slideshowEnabled: Boolean = false,
    val slideshowIntervalSeconds: Int = 45,
    val burnInShiftEnabled: Boolean = true,
    val familyNoticeText: String = "Welcome home! Scan the QR code to send messages, links, or APKs to your TV.",
    val widgets: List<WebWidgetConfig> = defaultWidgets(),
    val debloatHistory: List<DebloatRecord> = emptyList(),
    val savedMacros: List<AdbMacro> = defaultMacros(),
    val bootAutoBoost: Boolean = false,
    val autoFreezeIdleApps: Boolean = false,
    val storageGuardEnabled: Boolean = true,
    val companionServerEnabled: Boolean = true,
    val companionPort: Int = 8080,
    val adbHost: String = "127.0.0.1",
    val adbPort: Int = 5555,
    val virtualMouseShortcutEnabled: Boolean = true,
    val animationScale: Float = 0.5f,
    val forceLandscape: Boolean = false
)

fun defaultWidgets(): List<WebWidgetConfig> = listOf(
    WebWidgetConfig(
        id = "family_notice",
        title = "Family Notice Board",
        type = WidgetType.FAMILY_NOTICE,
        enabled = true
    ),
    WebWidgetConfig(
        id = "system_gauges",
        title = "System Gauges",
        type = WidgetType.SYSTEM_GAUGES,
        enabled = true
    ),
    WebWidgetConfig(
        id = "world_clock",
        title = "World Clock",
        type = WidgetType.WORLD_CLOCK,
        enabled = true
    ),
    WebWidgetConfig(
        id = "cricket_scores",
        title = "Cricket Live Score",
        type = WidgetType.WEB_URL,
        url = "https://m.cricbuzz.com/cricket-match/live-scores",
        refreshInterval = WidgetRefreshOption.SEC_30,
        zoomPercent = 95,
        enabled = false,
        useMobileUserAgent = true
    )
)

fun defaultMacros(): List<AdbMacro> = listOf(
    AdbMacro("m_mem", "Show Free RAM", "cat /proc/meminfo | head -n 6"),
    AdbMacro("m_top", "Top CPU Processes", "top -n 1 -b | head -n 15"),
    AdbMacro("m_temp", "CPU Temperature", "cat /sys/class/thermal/thermal_zone0/temp"),
    AdbMacro("m_ip", "Network Addresses", "ip -4 addr show | grep inet"),
    AdbMacro("m_uptime", "System Uptime", "uptime")
)

enum class AppTier(val label: String) {
    USER("Safe"),
    SYSTEM("Caution"),
    PROTECTED("Protected")
}

data class AppInfo(
    val packageName: String,
    val label: String,
    val activityName: String,
    val isLeanback: Boolean,
    val isSystemApp: Boolean,
    val isEnabled: Boolean,
    val tier: AppTier,
    val lastUsedMs: Long = 0L,
    val launchCount: Int = 0
) {
    val componentName: String get() = "$packageName/$activityName"
}

enum class PipCorner(val label: String) {
    TOP_LEFT("Top Left"),
    TOP_RIGHT("Top Right"),
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_RIGHT("Bottom Right")
}

enum class PipSize(val label: String, val widthFraction: Float, val heightFraction: Float) {
    SMALL("S", 0.24f, 0.24f),
    MEDIUM("M", 0.34f, 0.34f),
    LARGE("L", 0.46f, 0.46f)
}

data class PipState(
    val visible: Boolean = false,
    val url: String = "",
    val title: String = "Corner PiP",
    val corner: PipCorner = PipCorner.BOTTOM_RIGHT,
    val size: PipSize = PipSize.MEDIUM,
    val muted: Boolean = true,
    val expandedFullscreen: Boolean = false
)

data class SystemHealth(
    val freeRamPercent: Int = 0,
    val freeRamMb: Long = 0,
    val totalRamMb: Long = 0,
    val freeStorageGb: Float = 0f,
    val totalStorageGb: Float = 0f,
    val downloadKbps: Long = 0,
    val uploadKbps: Long = 0,
    val localIp: String = "Offline",
    val isLowStorage: Boolean = false
)

enum class ScreenRoute {
    HOME,
    APPS,
    POWER_HUB,
    SETTINGS
}
