package com.dlauncher.tv.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.dlauncher.tv.adb.AdbCommands
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppRepository(
    private val context: Context,
    private val preferencesStore: PreferencesStore,
    private val scope: CoroutineScope
) {
    private val pm: PackageManager = context.packageManager

    private val _launchableApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val launchableApps: StateFlow<List<AppInfo>> = _launchableApps.asStateFlow()

    private val _allInstalledApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val allInstalledApps: StateFlow<List<AppInfo>> = _allInstalledApps.asStateFlow()

    // Memory-frugal pre-scaled ImageBitmap cache (128x128) tuned for Android 10 TV boxes.
    private val iconCache = object : LruCache<String, ImageBitmap>(96) {}

    private var packageReceiver: BroadcastReceiver? = null

    private fun classifyTier(packageName: String, isSystem: Boolean): AppTier {
        return when {
            packageName in AdbCommands.PROTECTED_PACKAGES ||
                packageName.startsWith("com.android.providers.") -> AppTier.PROTECTED
            isSystem -> AppTier.SYSTEM
            else -> AppTier.USER
        }
    }

    /**
     * Registers a lifecycle-safe package BroadcastReceiver listening for installs,
     * removals, replacements, and pm disable-user/enable events.
     */
    fun registerPackageReceiver(hostContext: Context) {
        if (packageReceiver != null) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val pkg = intent.data?.schemeSpecificPart
                val isReplacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                scope.launch(Dispatchers.IO) {
                    if (!pkg.isNullOrBlank()) {
                        evictIcon(pkg)
                        if ((action == Intent.ACTION_PACKAGE_REMOVED || action == Intent.ACTION_PACKAGE_FULLY_REMOVED) && !isReplacing) {
                            optimisticRemovePackage(pkg)
                        }
                    }
                    refreshApps(pruneStale = true)
                }
            }
        }
        packageReceiver = receiver
        ContextCompat.registerReceiver(
            hostContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    fun unregisterPackageReceiver(hostContext: Context) {
        val receiver = packageReceiver ?: return
        runCatching { hostContext.unregisterReceiver(receiver) }
        packageReceiver = null
    }

    fun evictIcon(packageName: String) {
        iconCache.remove(packageName)
        iconCache.remove("sq_$packageName")
    }

    /**
     * Optimistic instant UI removal immediately after ADB uninstall/disable succeeds.
     */
    fun optimisticRemovePackage(packageName: String) {
        evictIcon(packageName)
        _launchableApps.value = _launchableApps.value.filterNot { it.packageName == packageName }
        _allInstalledApps.value = _allInstalledApps.value.filterNot { it.packageName == packageName }
        preferencesStore.removePackageReferences(packageName)
    }

    fun optimisticMarkDisabled(packageName: String) {
        evictIcon(packageName)
        _launchableApps.value = _launchableApps.value.filterNot { it.packageName == packageName }
        _allInstalledApps.value = _allInstalledApps.value.map {
            if (it.packageName == packageName) it.copy(isEnabled = false) else it
        }
        preferencesStore.removePackageReferences(packageName)
    }

    suspend fun refreshApps(pruneStale: Boolean = true) = withContext(Dispatchers.IO) {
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
            if (pkg == context.packageName || !ai.applicationInfo.enabled) continue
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
            if (pkg == context.packageName || pkg in discovered || !ai.applicationInfo.enabled) continue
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
        // Only emit if changed (prevents useless recomposition/flicker on silent ON_RESUME diff)
        if (sortedLaunchable != _launchableApps.value) {
            _launchableApps.value = sortedLaunchable
        }

        // Auto-prune uninstalled or disabled apps from Dock, Favorites, and Recent lists
        if (pruneStale && sortedLaunchable.isNotEmpty()) {
            preferencesStore.pruneMissingPackages(discovered.keys)
        }

        // Auto-seed pinned dock on very first run only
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

        if (installed != _allInstalledApps.value) {
            _allInstalledApps.value = installed
        }
    }

    fun getCachedIcon(packageName: String, square: Boolean = true): ImageBitmap? {
        val key = if (square) "sq_$packageName" else packageName
        return iconCache.get(key)
    }

    /**
     * Loads and pre-scales an app icon strictly on Dispatchers.IO, caching a 128x128 ImageBitmap.
     */
    suspend fun loadIconAsync(packageName: String, square: Boolean = true, sizePx: Int = 128): ImageBitmap? {
        val key = if (square) "sq_$packageName" else packageName
        iconCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(key)?.let { return@withContext it }
            try {
                val drawable: Drawable = if (square) {
                    pm.getApplicationIcon(packageName)
                } else {
                    runCatching { pm.getApplicationBanner(packageName) }.getOrNull()
                        ?: pm.getApplicationIcon(packageName)
                }
                val bmp = drawableToBitmap(drawable, sizePx, keepAspect = !square) ?: return@withContext null
                val imageBitmap = bmp.asImageBitmap()
                iconCache.put(key, imageBitmap)
                imageBitmap
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int, keepAspect: Boolean = false): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val bmp = drawable.bitmap
                val maxDim = maxOf(bmp.width, bmp.height).coerceAtLeast(1)
                if (!keepAspect && bmp.width == targetSize && bmp.height == targetSize) return bmp
                if (keepAspect && maxDim <= targetSize) return bmp
                val (w, h) = if (keepAspect) {
                    val scale = targetSize.toFloat() / maxDim.toFloat()
                    (bmp.width * scale).toInt().coerceAtLeast(1) to (bmp.height * scale).toInt().coerceAtLeast(1)
                } else {
                    targetSize to targetSize
                }
                return Bitmap.createScaledBitmap(bmp, w, h, true)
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

    fun getLaunchIntent(packageName: String): Intent? {
        return pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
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
