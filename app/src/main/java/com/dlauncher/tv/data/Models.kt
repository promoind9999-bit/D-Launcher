package com.dlauncher.tv.data

import androidx.compose.runtime.Immutable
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

@Immutable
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

@Immutable
@Serializable
data class DebloatRecord(
    val packageName: String,
    val appLabel: String,
    val action: String, // "UNINSTALLED" or "DISABLED"
    val timestampMs: Long
)

@Immutable
@Serializable
data class AdbMacro(
    val id: String,
    val name: String,
    val command: String
)

@Immutable
@Serializable
data class LiveCricketMatch(
    val id: String,
    val leagueName: String,
    val shortName: String,
    val state: String, // "in", "pre", "post"
    val stateLabel: String, // "Live", "Scheduled", "Final"
    val statusSummary: String,
    val team1Code: String,
    val team1Name: String,
    val team1Score: String,
    val team1ColorHex: String = "",
    val team1CountryCode: String = "",
    val team2Code: String,
    val team2Name: String,
    val team2Score: String,
    val team2ColorHex: String = "",
    val team2CountryCode: String = "",
    val updatedAtMs: Long = 0L
) {
    val isLive: Boolean get() = state.equals("in", ignoreCase = true)
    val isCompleted: Boolean get() = state.equals("post", ignoreCase = true)
}

@Serializable
enum class ScorePillStyle(val label: String) {
    GOOGLE_LIGHT("Light"),
    FROSTED_DARK("Dark")
}

@Immutable
@Serializable
data class PinnedScorePill(
    val matchId: String,
    val corner: PipCorner = PipCorner.TOP_RIGHT,
    val style: ScorePillStyle = ScorePillStyle.GOOGLE_LIGHT,
    val fallbackMatch: LiveCricketMatch? = null
)

@Serializable
enum class AndroidWidgetSize(val label: String, val widthFraction: Float, val heightDp: Int) {
    COMPACT("Compact", 0.30f, 150),
    MEDIUM("Medium", 0.44f, 185),
    WIDE("Wide", 0.62f, 210)
}

@Immutable
@Serializable
data class PinnedAndroidWidget(
    val appWidgetId: Int,
    val providerPackage: String,
    val providerClass: String,
    val label: String,
    val size: AndroidWidgetSize = AndroidWidgetSize.MEDIUM
)

@Serializable
enum class PipCorner(val label: String) {
    TOP_LEFT("Top Left"),
    TOP_RIGHT("Top Right"),
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_RIGHT("Bottom Right")
}

@Serializable
enum class PipSize(val label: String, val widthFraction: Float) {
    SMALL("S", 0.32f),
    MEDIUM("M", 0.40f),
    LARGE("L", 0.48f)
}

@Immutable
data class ActiveFreeformApp(
    val packageName: String,
    val label: String,
    val activityName: String,
    val corner: PipCorner = PipCorner.BOTTOM_RIGHT,
    val size: PipSize = PipSize.MEDIUM,
    val supportsNativePip: Boolean = false,
    val taskId: Int? = null,
    val windowingMode: Int? = null
)

@Immutable
data class PipDiagnostic(
    val packageName: String = "",
    val appLabel: String = "",
    val freeformFlag: String = "unknown",
    val justEnabledFreeform: Boolean = false,
    val taskId: Int? = null,
    val actualWindowingMode: Int? = null,
    val requestedBounds: String = "",
    val rawOutput: String = "",
    val forcedFullscreen: Boolean = false,
    val timestampMs: Long = 0L
)

@Serializable
enum class SlideshowIntervalOption(val label: String, val seconds: Int) {
    SEC_15("15s", 15),
    SEC_30("30s", 30),
    MIN_1("1m", 60),
    MIN_2("2m", 120),
    MIN_5("5m", 300),
    MIN_10("10m", 600),
    MIN_30("30m", 1800),
    HOUR_1("1h", 3600),
    OFF("Off", 0)
}

@Serializable
enum class WallpaperOrderMode(val label: String) {
    SEQUENTIAL("Sequential"),
    SHUFFLE("Shuffle")
}

@Immutable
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
    val webWallpaperFolderUrl: String = "",
    val webWallpaperUrls: List<String> = emptyList(),
    val wallpaperSlideshowInterval: SlideshowIntervalOption = SlideshowIntervalOption.OFF,
    val wallpaperOrderMode: WallpaperOrderMode = WallpaperOrderMode.SEQUENTIAL,
    val wallpaperDimPercent: Int = 0, // 0% to 60%, default 0% for exact vivid photo quality
    val slideshowEnabled: Boolean = false,
    val slideshowIntervalSeconds: Int = 60,
    val burnInShiftEnabled: Boolean = true,
    val familyNoticeText: String = "Welcome home! Scan the QR code to send messages, links, or APKs to your TV.",
    val showFamilyNoticePill: Boolean = false,
    val widgets: List<WebWidgetConfig> = defaultWidgets(),
    val pinnedScorePills: List<PinnedScorePill> = emptyList(),
    val pinnedAndroidWidgets: List<PinnedAndroidWidget> = emptyList(),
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
    val forceLandscape: Boolean = false,
    val dimLevel: Float = 0f,
    val defaultPipCorner: PipCorner = PipCorner.BOTTOM_RIGHT,
    val defaultPipSize: PipSize = PipSize.MEDIUM,
    val blurWallpaper: Boolean = false // Crisp original photo by default
)

fun defaultWidgets(): List<WebWidgetConfig> = listOf(
    WebWidgetConfig(
        id = "family_notice",
        title = "Family Notice Board",
        type = WidgetType.FAMILY_NOTICE,
        enabled = false
    ),
    WebWidgetConfig(
        id = "system_gauges",
        title = "System Gauges",
        type = WidgetType.SYSTEM_GAUGES,
        enabled = false
    ),
    WebWidgetConfig(
        id = "world_clock",
        title = "World Clock",
        type = WidgetType.WORLD_CLOCK,
        enabled = false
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

@Immutable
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

@Immutable
data class PipState(
    val visible: Boolean = false,
    val url: String = "",
    val title: String = "Web Stream Fallback",
    val corner: PipCorner = PipCorner.BOTTOM_RIGHT,
    val size: PipSize = PipSize.MEDIUM,
    val muted: Boolean = true,
    val expandedFullscreen: Boolean = false
)

@Immutable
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
