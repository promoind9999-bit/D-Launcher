package com.dlauncher.tv.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar
import java.util.UUID

class PreferencesStore(context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val settingsFile = File(context.filesDir, "dlauncher_settings.json")
    private val lock = Any()

    private val _settings = MutableStateFlow(loadInitial())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private fun loadInitial(): LauncherSettings {
        return try {
            if (settingsFile.exists()) {
                val raw = settingsFile.readText()
                if (raw.isNotBlank()) {
                    json.decodeFromString<LauncherSettings>(raw)
                } else {
                    LauncherSettings()
                }
            } else {
                LauncherSettings()
            }
        } catch (_: Exception) {
            LauncherSettings()
        }
    }

    private fun persistAsync(value: LauncherSettings) {
        ioScope.launch {
            synchronized(lock) {
                try {
                    settingsFile.parentFile?.mkdirs()
                    val temp = File(settingsFile.parentFile, "${settingsFile.name}.tmp")
                    temp.writeText(json.encodeToString(value))
                    temp.renameTo(settingsFile)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        val next = synchronized(lock) {
            val updated = transform(_settings.value)
            if (updated == _settings.value) return
            _settings.value = updated
            updated
        }
        persistAsync(next)
    }

    fun pruneMissingPackages(validLaunchablePkgs: Set<String>) {
        if (validLaunchablePkgs.isEmpty()) return
        update { s ->
            val newDock = s.pinnedDockPackages.filter { it in validLaunchablePkgs }
            val newFavs = s.favoritePackages.filter { it in validLaunchablePkgs }
            val newLastUsed = s.appLastUsedMs.filterKeys { it in validLaunchablePkgs }
            val newCounts = s.appLaunchCounts.filterKeys { it in validLaunchablePkgs }
            if (newDock.size == s.pinnedDockPackages.size &&
                newFavs.size == s.favoritePackages.size &&
                newLastUsed.size == s.appLastUsedMs.size &&
                newCounts.size == s.appLaunchCounts.size
            ) {
                s
            } else {
                s.copy(
                    pinnedDockPackages = newDock,
                    favoritePackages = newFavs,
                    appLastUsedMs = newLastUsed,
                    appLaunchCounts = newCounts
                )
            }
        }
    }

    fun removePackageReferences(packageName: String) {
        update { s ->
            val newDock = s.pinnedDockPackages.filterNot { it == packageName }
            val newFavs = s.favoritePackages.filterNot { it == packageName }
            val newLastUsed = s.appLastUsedMs - packageName
            val newCounts = s.appLaunchCounts - packageName
            if (newDock.size == s.pinnedDockPackages.size &&
                newFavs.size == s.favoritePackages.size &&
                newLastUsed.size == s.appLastUsedMs.size &&
                newCounts.size == s.appLaunchCounts.size
            ) {
                s
            } else {
                s.copy(
                    pinnedDockPackages = newDock,
                    favoritePackages = newFavs,
                    appLastUsedMs = newLastUsed,
                    appLaunchCounts = newCounts
                )
            }
        }
    }

    fun effectiveMode(current: LauncherSettings = _settings.value): LauncherMode {
        if (!current.autoNightEnabled || current.launcherMode == LauncherMode.GAMING) {
            return current.launcherMode
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val start = current.autoNightStartHour
        val end = current.autoNightEndHour
        val isNight = if (start > end) {
            hour >= start || hour < end
        } else {
            hour in start until end
        }
        return if (isNight) LauncherMode.NIGHT else LauncherMode.DAY
    }

    fun toggleDockPin(packageName: String) {
        update { s ->
            val next = s.pinnedDockPackages.toMutableList()
            if (packageName in next) next.remove(packageName) else next.add(packageName)
            s.copy(pinnedDockPackages = next)
        }
    }

    fun moveDockApp(packageName: String, delta: Int) {
        update { s ->
            val next = s.pinnedDockPackages.toMutableList()
            val index = next.indexOf(packageName)
            if (index == -1) return@update s
            val target = (index + delta).coerceIn(0, next.lastIndex)
            if (target == index) return@update s
            val item = next.removeAt(index)
            next.add(target, item)
            s.copy(pinnedDockPackages = next)
        }
    }

    fun toggleFavorite(packageName: String) {
        update { s ->
            val next = s.favoritePackages.toMutableList()
            if (packageName in next) next.remove(packageName) else next.add(packageName)
            s.copy(favoritePackages = next)
        }
    }

    fun toggleHidden(packageName: String) {
        update { s ->
            val next = s.hiddenPackages.toMutableList()
            if (packageName in next) next.remove(packageName) else next.add(packageName)
            s.copy(hiddenPackages = next)
        }
    }

    fun recordAppLaunch(packageName: String) {
        update { s ->
            val lastUsed = s.appLastUsedMs.toMutableMap().apply {
                put(packageName, System.currentTimeMillis())
            }
            val counts = s.appLaunchCounts.toMutableMap().apply {
                put(packageName, (this[packageName] ?: 0) + 1)
            }
            s.copy(appLastUsedMs = lastUsed, appLaunchCounts = counts)
        }
    }

    fun addWallpaper(path: String) {
        update { s ->
            val list = (s.wallpaperPaths + path).distinct()
            s.copy(wallpaperPaths = list, activeWallpaperPath = path)
        }
    }

    fun removeWallpaper(path: String) {
        update { s ->
            val list = s.wallpaperPaths.filterNot { it == path }
            val active = if (s.activeWallpaperPath == path) list.firstOrNull() else s.activeWallpaperPath
            s.copy(wallpaperPaths = list, activeWallpaperPath = active)
        }
    }

    fun setFamilyNotice(message: String) {
        update { s -> s.copy(familyNoticeText = message.take(400), showFamilyNoticePill = true) }
    }

    // --- Live Cricket Score Pills ---

    fun pinScoreMatch(match: LiveCricketMatch, corner: PipCorner = PipCorner.TOP_RIGHT) {
        update { s ->
            val existing = s.pinnedScorePills.any { it.matchId == match.id }
            val next = if (existing) {
                s.pinnedScorePills.map {
                    if (it.matchId == match.id) it.copy(fallbackMatch = match) else it
                }
            } else {
                s.pinnedScorePills + PinnedScorePill(
                    matchId = match.id,
                    corner = corner,
                    style = ScorePillStyle.GOOGLE_LIGHT,
                    fallbackMatch = match
                )
            }
            s.copy(pinnedScorePills = next)
        }
    }

    fun unpinScoreMatch(matchId: String) {
        update { s ->
            s.copy(pinnedScorePills = s.pinnedScorePills.filterNot { it.matchId == matchId })
        }
    }

    fun cycleScorePillCorner(matchId: String) {
        update { s ->
            s.copy(
                pinnedScorePills = s.pinnedScorePills.map { pill ->
                    if (pill.matchId == matchId) {
                        val corners = PipCorner.entries
                        val next = corners[(pill.corner.ordinal + 1) % corners.size]
                        pill.copy(corner = next)
                    } else pill
                }
            )
        }
    }

    fun toggleScorePillStyle(matchId: String) {
        update { s ->
            s.copy(
                pinnedScorePills = s.pinnedScorePills.map { pill ->
                    if (pill.matchId == matchId) {
                        val next = if (pill.style == ScorePillStyle.GOOGLE_LIGHT) {
                            ScorePillStyle.FROSTED_DARK
                        } else {
                            ScorePillStyle.GOOGLE_LIGHT
                        }
                        pill.copy(style = next)
                    } else pill
                }
            )
        }
    }

    // --- Real Android AppWidgetHost widgets ---

    fun addAndroidWidget(widget: PinnedAndroidWidget) {
        update { s ->
            val filtered = s.pinnedAndroidWidgets.filterNot { it.appWidgetId == widget.appWidgetId }
            s.copy(pinnedAndroidWidgets = filtered + widget)
        }
    }

    fun removeAndroidWidget(appWidgetId: Int) {
        update { s ->
            s.copy(pinnedAndroidWidgets = s.pinnedAndroidWidgets.filterNot { it.appWidgetId == appWidgetId })
        }
    }

    fun cycleAndroidWidgetSize(appWidgetId: Int) {
        update { s ->
            s.copy(
                pinnedAndroidWidgets = s.pinnedAndroidWidgets.map { w ->
                    if (w.appWidgetId == appWidgetId) {
                        val sizes = AndroidWidgetSize.entries
                        val next = sizes[(w.size.ordinal + 1) % sizes.size]
                        w.copy(size = next)
                    } else w
                }
            )
        }
    }

    // --- Legacy Web Widgets (kept for optional fallback / companion URL push) ---

    fun addOrUpdateWidget(widget: WebWidgetConfig) {
        update { s ->
            val existingIdx = s.widgets.indexOfFirst { it.id == widget.id }
            val next = s.widgets.toMutableList()
            if (existingIdx >= 0) next[existingIdx] = widget else next.add(widget)
            s.copy(widgets = next)
        }
    }

    fun addWebWidgetUrl(title: String, url: String) {
        val cleanUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        val cleanTitle = title.ifBlank {
            cleanUrl.removePrefix("https://").removePrefix("http://").substringBefore("/").take(26)
        }
        val widget = WebWidgetConfig(
            id = "web_${UUID.randomUUID().toString().take(8)}",
            title = cleanTitle,
            type = WidgetType.WEB_URL,
            url = cleanUrl,
            refreshInterval = WidgetRefreshOption.MIN_1,
            zoomPercent = 100,
            enabled = true,
            useMobileUserAgent = true
        )
        addOrUpdateWidget(widget)
    }

    fun removeWidget(id: String) {
        update { s -> s.copy(widgets = s.widgets.filterNot { it.id == id }) }
    }

    fun toggleWidget(id: String) {
        update { s ->
            s.copy(widgets = s.widgets.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
        }
    }

    fun recordDebloat(packageName: String, appLabel: String, action: String) {
        update { s ->
            val filtered = s.debloatHistory.filterNot { it.packageName == packageName }
            val entry = DebloatRecord(
                packageName = packageName,
                appLabel = appLabel,
                action = action,
                timestampMs = System.currentTimeMillis()
            )
            s.copy(debloatHistory = listOf(entry) + filtered)
        }
    }

    fun removeDebloatRecord(packageName: String) {
        update { s ->
            s.copy(debloatHistory = s.debloatHistory.filterNot { it.packageName == packageName })
        }
    }

    fun addMacro(name: String, command: String) {
        if (name.isBlank() || command.isBlank()) return
        update { s ->
            val macro = AdbMacro(
                id = "m_${UUID.randomUUID().toString().take(6)}",
                name = name.trim(),
                command = command.trim()
            )
            s.copy(savedMacros = s.savedMacros + macro)
        }
    }

    fun removeMacro(id: String) {
        update { s -> s.copy(savedMacros = s.savedMacros.filterNot { it.id == id }) }
    }

    fun exportJson(): String = json.encodeToString(_settings.value)

    fun importJson(rawJson: String): Result<LauncherSettings> {
        return try {
            val decoded = json.decodeFromString<LauncherSettings>(rawJson)
            synchronized(lock) {
                _settings.value = decoded
            }
            persistAsync(decoded)
            Result.success(decoded)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
