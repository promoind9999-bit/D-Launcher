package com.dlauncher.tv.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.dlauncher.tv.adb.AdbCommands
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class AppRepository(
    private val context: Context,
    private val preferencesStore: PreferencesStore
) {
    private val pm: PackageManager = context.packageManager

    private val _launchableApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val launchableApps: StateFlow<List<AppInfo>> = _launchableApps.asStateFlow()

    private val _allInstalledApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val allInstalledApps: StateFlow<List<AppInfo>> = _allInstalledApps.asStateFlow()

    // Memory-frugal icon cache tuned for 1GB-4GB RAM Android TV boxes.
    private val iconCache = object : LruCache<String, Bitmap>(64) {}

    private fun classifyTier(packageName: String, isSystem: Boolean): AppTier {
        return when {
            packageName in AdbCommands.PROTECTED_PACKAGES ||
                packageName.startsWith("com.android.providers.") -> AppTier.PROTECTED
            isSystem -> AppTier.SYSTEM
            else -> AppTier.USER
        }
    }

    suspend fun refreshApps() = withContext(Dispatchers.IO) {
        val settings = preferencesStore.settings.value
        val discovered = linkedMapOf<String, AppInfo>()

        // 1. Android TV Leanback apps
        val leanbackIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        }
        val leanbackResolved = pm.queryIntentActivities(leanbackIntent, 0)
        for (ri in leanbackResolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName
            if (pkg == context.packageName) continue
            val isSystem = (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            discovered[pkg] = AppInfo(
                packageName = pkg,
                label = ri.loadLabel(pm).toString().ifBlank { pkg },
                activityName = ai.name,
                isLeanback = true,
                isSystemApp = isSystem,
                isEnabled = ai.applicationInfo.enabled,
                tier = classifyTier(pkg, isSystem),
                lastUsedMs = settings.appLastUsedMs[pkg] ?: 0L,
                launchCount = settings.appLaunchCounts[pkg] ?: 0
            )
        }

        // 2. Standard mobile/phone APKs hidden from Leanback launchers
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val mobileResolved = pm.queryIntentActivities(launcherIntent, 0)
        for (ri in mobileResolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName
            if (pkg == context.packageName || pkg in discovered) continue
            val isSystem = (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            discovered[pkg] = AppInfo(
                packageName = pkg,
                label = ri.loadLabel(pm).toString().ifBlank { pkg },
                activityName = ai.name,
                isLeanback = false,
                isSystemApp = isSystem,
                isEnabled = ai.applicationInfo.enabled,
                tier = classifyTier(pkg, isSystem),
                lastUsedMs = settings.appLastUsedMs[pkg] ?: 0L,
                launchCount = settings.appLaunchCounts[pkg] ?: 0
            )
        }

        val sortedLaunchable = discovered.values.sortedBy { it.label.lowercase() }
        _launchableApps.value = sortedLaunchable

        // Auto-seed pinned dock on very first run with up to 6 popular apps.
        if (settings.pinnedDockPackages.isEmpty() && sortedLaunchable.isNotEmpty()) {
            val defaults = sortedLaunchable
                .sortedWith(compareByDescending<AppInfo> { it.isLeanback }.thenBy { it.isSystemApp }.thenBy { it.label })
                .take(6)
                .map { it.packageName }
            preferencesStore.update { it.copy(pinnedDockPackages = defaults) }
        }

        // 3. Full installed package inventory for Debloater tab
        val installed = pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS)
            .filter { it.packageName != context.packageName }
            .map { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val launchInfo = discovered[info.packageName]
                AppInfo(
                    packageName = info.packageName,
                    label = launchInfo?.label ?: runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName),
                    activityName = launchInfo?.activityName.orEmpty(),
                    isLeanback = launchInfo?.isLeanback ?: false,
                    isSystemApp = isSystem,
                    isEnabled = info.enabled,
                    tier = classifyTier(info.packageName, isSystem),
                    lastUsedMs = settings.appLastUsedMs[info.packageName] ?: 0L,
                    launchCount = settings.appLaunchCounts[info.packageName] ?: 0
                )
            }
            .sortedWith(compareBy<AppInfo> { it.tier.ordinal }.thenBy { it.label.lowercase() })

        _allInstalledApps.value = installed
    }

    fun getAppIconBitmap(packageName: String, sizePx: Int = 112): Bitmap? {
        iconCache.get(packageName)?.let { return it }
        return try {
            val drawable: Drawable = runCatching {
                pm.getApplicationBanner(packageName)
            }.getOrNull() ?: pm.getApplicationIcon(packageName)

            val bitmap = drawableToBitmap(drawable, sizePx)
            if (bitmap != null) {
                iconCache.put(packageName, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun getSquareAppIcon(packageName: String, sizePx: Int = 96): Bitmap? {
        val cacheKey = "sq_$packageName"
        iconCache.get(cacheKey)?.let { return it }
        return try {
            val drawable = pm.getApplicationIcon(packageName)
            val bitmap = drawableToBitmap(drawable, sizePx, keepAspect = false)
            if (bitmap != null) {
                iconCache.put(cacheKey, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int, keepAspect: Boolean = true): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val bmp = drawable.bitmap
                val maxDim = maxOf(bmp.width, bmp.height).coerceAtLeast(1)
                if (maxDim <= targetSize * 2) return bmp
                val scale = targetSize.toFloat() / maxDim.toFloat()
                return Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt().coerceAtLeast(1),
                    (bmp.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            }
            val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetSize
            val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetSize
            val (w, h) = if (keepAspect && intrinsicW != intrinsicH) {
                val ratio = intrinsicW.toFloat() / intrinsicH.toFloat()
                if (ratio > 1f) targetSize to (targetSize / ratio).toInt().coerceAtLeast(1)
                else (targetSize * ratio).toInt().coerceAtLeast(1) to targetSize
            } else {
                targetSize to targetSize
            }
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun launchApp(packageName: String): Boolean {
        return try {
            val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
                ?: pm.getLaunchIntentForPackage(packageName)
                ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            preferencesStore.recordAppLaunch(packageName)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppInfo(packageName: String) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
