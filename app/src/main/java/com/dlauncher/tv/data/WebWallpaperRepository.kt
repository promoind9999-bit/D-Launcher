package com.dlauncher.tv.data

import android.content.Context
import android.graphics.Bitmap
import com.dlauncher.tv.util.BlurUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class WebFolderScanResult(
    val success: Boolean,
    val normalizedUrl: String,
    val imageUrls: List<String>,
    val statusMessage: String
)

/**
 * Fetches wallpaper image lists from web directories (HTML index, list.json/index.json fallback,
 * or single direct image URLs), caches full-quality images under cacheDir/web_wallpapers/
 * with a ~150 MB LRU cap, and preloads bitmaps off the main thread for zero-flash crossfades.
 */
class WebWallpaperRepository(private val context: Context) {

    private val cacheDir: File = File(context.cacheDir, "web_wallpapers").apply { mkdirs() }
    private val maxCacheBytes = 150L * 1024L * 1024L // 150 MB LRU cap

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp")
    private val userAgent =
        "Mozilla/5.0 (Linux; Android 10; TV Box) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 DLauncher/2.2"

    fun isRemoteUrl(source: String): Boolean =
        source.startsWith("http://", ignoreCase = true) || source.startsWith("https://", ignoreCase = true)

    fun isImageUrl(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        val ext = clean.substringAfterLast('.', "")
        return ext in imageExtensions
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) trimmed else "https://$trimmed"
        return if (!isImageUrl(withScheme) && !withScheme.endsWith("/") && !withScheme.contains("?")) {
            "$withScheme/"
        } else {
            withScheme
        }
    }

    suspend fun scanFolder(rawUrl: String): WebFolderScanResult = withContext(Dispatchers.IO) {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isBlank()) {
            return@withContext WebFolderScanResult(false, "", emptyList(), "Please enter a valid web folder URL")
        }

        // Case 1: URL itself points directly to an image
        if (isImageUrl(normalized)) {
            return@withContext WebFolderScanResult(
                success = true,
                normalizedUrl = normalized,
                imageUrls = listOf(normalized),
                statusMessage = "Found 1 direct wallpaper image"
            )
        }

        // Case 2: Fetch folder HTML directory listing
        val folderFetch = fetchText(normalized)
        if (folderFetch.isSuccess) {
            val html = folderFetch.getOrNull().orEmpty()
            val links = parseDirectoryHtml(normalized, html)
            if (links.isNotEmpty()) {
                return@withContext WebFolderScanResult(
                    success = true,
                    normalizedUrl = normalized,
                    imageUrls = links,
                    statusMessage = "Found ${links.size} wallpaper${if (links.size == 1) "" else "s"}"
                )
            }
        } else {
            val err = folderFetch.exceptionOrNull()?.message.orEmpty()
            // Still try JSON manifests even if directory root returns 403/404!
            val manifestUrls = tryJsonManifests(normalized)
            if (manifestUrls.isNotEmpty()) {
                return@withContext WebFolderScanResult(
                    success = true,
                    normalizedUrl = normalized,
                    imageUrls = manifestUrls,
                    statusMessage = "Found ${manifestUrls.size} wallpaper${if (manifestUrls.size == 1) "" else "s"} (manifest)"
                )
            }
            return@withContext WebFolderScanResult(
                success = false,
                normalizedUrl = normalized,
                imageUrls = emptyList(),
                statusMessage = err.ifBlank { "Unable to scan folder URL" }
            )
        }

        // Case 3: HTML succeeded with no image links -> try list.json / index.json
        val manifestUrls = tryJsonManifests(normalized)
        if (manifestUrls.isNotEmpty()) {
            return@withContext WebFolderScanResult(
                success = true,
                normalizedUrl = normalized,
                imageUrls = manifestUrls,
                statusMessage = "Found ${manifestUrls.size} wallpaper${if (manifestUrls.size == 1) "" else "s"} (manifest)"
            )
        }

        WebFolderScanResult(
            success = false,
            normalizedUrl = normalized,
            imageUrls = emptyList(),
            statusMessage = "No image links found (add list.json or enable directory listing)"
        )
    }

    private fun tryJsonManifests(folderUrl: String): List<String> {
        val base = if (folderUrl.endsWith("/")) folderUrl else "$folderUrl/"
        for (manifest in listOf("list.json", "index.json")) {
            val res = fetchText(base + manifest)
            val body = res.getOrNull()?.trim().orEmpty()
            if (body.startsWith("[")) {
                val parsed = parseJsonList(base, body)
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun parseDirectoryHtml(baseUrl: String, html: String): List<String> {
        val base = runCatching { URL(baseUrl) }.getOrNull() ?: return emptyList()
        val hrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val seen = linkedSetOf<String>()

        for (match in hrefRegex.findAll(html)) {
            val rawHref = match.groupValues[1].trim()
            if (rawHref.isBlank() || rawHref.startsWith("?") || rawHref.startsWith("#")) continue
            if (rawHref == "../" || rawHref.startsWith("javascript:") || rawHref.startsWith("mailto:")) continue
            val resolved = runCatching { URL(base, rawHref).toString() }.getOrNull() ?: continue
            if (isImageUrl(resolved)) {
                seen.add(resolved)
            }
        }
        return seen.toList()
    }

    private fun parseJsonList(baseUrl: String, jsonBody: String): List<String> {
        return try {
            val base = URL(baseUrl)
            val arr = JSONArray(jsonBody)
            val out = linkedSetOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isBlank()) continue
                val resolved = if (isRemoteUrl(item)) item else runCatching { URL(base, item).toString() }.getOrNull()
                if (resolved != null && isImageUrl(resolved)) {
                    out.add(resolved)
                }
            }
            out.toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchText(urlString: String): Result<String> {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", userAgent)
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return Result.failure(
                    IllegalStateException(
                        when (code) {
                            403 -> "HTTP 403 — Directory listing disabled on server"
                            404 -> "HTTP 404 — Folder or file not found"
                            else -> "HTTP $code from server"
                        }
                    )
                )
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            Result.success(text)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Network error"))
        }
    }

    fun getCachedFileIfExists(source: String): File? {
        if (!isRemoteUrl(source)) {
            val f = File(source)
            return if (f.exists() && f.length() > 0L) f else null
        }
        val file = cacheFileForUrl(source)
        return if (file.exists() && file.length() > 0L) {
            file.setLastModified(System.currentTimeMillis())
            file
        } else null
    }

    /**
     * Resolves a local path or remote URL to a cached local File, downloading if needed.
     */
    suspend fun ensureCachedFile(source: String): File? = withContext(Dispatchers.IO) {
        if (!isRemoteUrl(source)) {
            val f = File(source)
            return@withContext if (f.exists() && f.length() > 0L) f else null
        }
        val dest = cacheFileForUrl(source)
        if (dest.exists() && dest.length() > 0L) {
            dest.setLastModified(System.currentTimeMillis())
            return@withContext dest
        }

        return@withContext try {
            val conn = (URL(source).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", userAgent)
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@withContext null
            }
            val tmp = File(cacheDir, "${dest.name}.part")
            conn.inputStream.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            conn.disconnect()
            if (tmp.length() > 0L) {
                tmp.renameTo(dest)
                dest.setLastModified(System.currentTimeMillis())
                enforceLruCacheLimit()
                dest
            } else {
                tmp.delete()
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadCrispWallpaper(
        source: String,
        targetWidth: Int,
        targetHeight: Int,
        blur: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = ensureCachedFile(source) ?: return@withContext null
        BlurUtils.loadAmbientWallpaper(
            path = file.absolutePath,
            blur = blur,
            targetWidth = targetWidth,
            targetHeight = targetHeight
        )
    }

    suspend fun loadThumbnail(source: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = ensureCachedFile(source) ?: return@withContext null
        BlurUtils.decodeThumbnail(file.absolutePath, targetW = 360, targetH = 202)
    }

    private fun cacheFileForUrl(url: String): File {
        val ext = url.substringBefore('?').substringBefore('#')
            .substringAfterLast('.', "jpg")
            .lowercase(Locale.US)
            .takeIf { it in imageExtensions } ?: "jpg"
        val hash = sha256(url).take(24)
        return File(cacheDir, "$hash.$ext")
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return buildString {
            for (b in digest) append(String.format(Locale.US, "%02x", b))
        }
    }

    private fun enforceLruCacheLimit() {
        val files = cacheDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxCacheBytes) return
        val oldestFirst = files.sortedBy { it.lastModified() }
        for (f in oldestFirst) {
            if (total <= maxCacheBytes) break
            val size = f.length()
            if (f.delete()) total -= size
        }
    }
}
