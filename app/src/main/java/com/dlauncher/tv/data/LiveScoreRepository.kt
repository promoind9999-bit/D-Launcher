package com.dlauncher.tv.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lightweight zero-API-key live cricket score repository powered by ESPN's public
 * JSON scorepanel endpoint with persistent offline caching and graceful failure handling.
 */
class LiveScoreRepository(
    context: Context,
    private val scope: CoroutineScope
) {
    private val cacheFile = File(context.filesDir, "live_scores_cache.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _matches = MutableStateFlow<List<LiveCricketMatch>>(loadCache())
    val matches: StateFlow<List<LiveCricketMatch>> = _matches.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _lastUpdatedMs = MutableStateFlow(0L)
    val lastUpdatedMs: StateFlow<Long> = _lastUpdatedMs.asStateFlow()

    private var refreshJob: Job? = null

    fun startAutoRefresh(intervalMs: Long = 30_000L) {
        if (refreshJob?.isActive == true) return
        refreshJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                refreshNow()
                delay(intervalMs)
            }
        }
    }

    fun stopAutoRefresh() {
        refreshJob?.cancel()
        refreshJob = null
    }

    suspend fun refreshNow(): Boolean = withContext(Dispatchers.IO) {
        _isLoading.value = true
        return@withContext try {
            val conn = (URL(SCOREPANEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) DLauncher/2.0")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                _errorMessage.value = "Score server returned HTTP $code"
                return@withContext false
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val parsed = parseScorepanel(body)
            if (parsed.isNotEmpty()) {
                _matches.value = parsed
                _lastUpdatedMs.value = System.currentTimeMillis()
                _errorMessage.value = null
                saveCache(parsed)
                true
            } else {
                _errorMessage.value = "No active matches right now"
                false
            }
        } catch (e: Exception) {
            _errorMessage.value = if (_matches.value.isEmpty()) {
                "Offline — connect Wi-Fi to load live scores"
            } else {
                "Showing cached scores (offline)"
            }
            false
        } finally {
            _isLoading.value = false
        }
    }

    fun findMatch(matchId: String, fallback: LiveCricketMatch? = null): LiveCricketMatch? {
        return _matches.value.firstOrNull { it.id == matchId } ?: fallback
    }

    private fun parseScorepanel(raw: String): List<LiveCricketMatch> {
        val root = JSONObject(raw)
        val scoresArr = root.optJSONArray("scores") ?: return emptyList()
        val now = System.currentTimeMillis()
        val results = mutableListOf<LiveCricketMatch>()

        for (i in 0 until scoresArr.length()) {
            val group = scoresArr.optJSONObject(i) ?: continue
            val leagueName = group.optJSONArray("leagues")
                ?.optJSONObject(0)
                ?.optString("name")
                .orEmpty()
                .ifBlank { "Cricket" }
            val events = group.optJSONArray("events") ?: continue

            for (j in 0 until events.length()) {
                val ev = events.optJSONObject(j) ?: continue
                val id = ev.optString("id").takeIf { it.isNotBlank() } ?: continue
                val shortName = ev.optString("shortName").ifBlank { ev.optString("name") }
                val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                val statusObj = comp.optJSONObject("status")
                val statusType = statusObj?.optJSONObject("type")
                val state = statusType?.optString("state").orEmpty().ifBlank { "pre" }
                val stateLabel = when (state.lowercase()) {
                    "in" -> "Live"
                    "post" -> "Final"
                    else -> "Upcoming"
                }
                val summary = statusObj?.optString("summary")
                    ?.takeIf { it.isNotBlank() }
                    ?: statusType?.optString("shortDetail")
                    ?: ""

                val competitors = comp.optJSONArray("competitors") ?: continue
                if (competitors.length() < 2) continue
                val c1 = competitors.optJSONObject(0) ?: continue
                val c2 = competitors.optJSONObject(1) ?: continue

                val t1 = c1.optJSONObject("team") ?: continue
                val t2 = c2.optJSONObject("team") ?: continue

                results.add(
                    LiveCricketMatch(
                        id = id,
                        leagueName = leagueName,
                        shortName = shortName,
                        state = state,
                        stateLabel = stateLabel,
                        statusSummary = summary,
                        team1Code = t1.optString("abbreviation").ifBlank { t1.optString("shortDisplayName").take(4) },
                        team1Name = t1.optString("displayName").ifBlank { t1.optString("name") },
                        team1Score = c1.optString("score").orEmpty(),
                        team1ColorHex = t1.optString("color").orEmpty(),
                        team1CountryCode = cleanCountryCode(t1.optString("countryCode")),
                        team2Code = t2.optString("abbreviation").ifBlank { t2.optString("shortDisplayName").take(4) },
                        team2Name = t2.optString("displayName").ifBlank { t2.optString("name") },
                        team2Score = c2.optString("score").orEmpty(),
                        team2ColorHex = t2.optString("color").orEmpty(),
                        team2CountryCode = cleanCountryCode(t2.optString("countryCode")),
                        updatedAtMs = now
                    )
                )
            }
        }

        // Prioritize Live matches first, then Scheduled, then Completed
        return results.sortedBy {
            when (it.state.lowercase()) {
                "in" -> 0
                "pre" -> 1
                else -> 2
            }
        }
    }

    private fun cleanCountryCode(raw: String?): String {
        val code = raw?.trim()?.uppercase().orEmpty()
        return if (code.length == 2 && code.all { it in 'A'..'Z' }) code else ""
    }

    private fun loadCache(): List<LiveCricketMatch> {
        return try {
            if (cacheFile.exists()) {
                json.decodeFromString<List<LiveCricketMatch>>(cacheFile.readText())
            } else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCache(items: List<LiveCricketMatch>) {
        try {
            cacheFile.writeText(json.encodeToString(items.take(40)))
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val SCOREPANEL_URL =
            "https://site.api.espn.com/apis/site/v2/sports/cricket/scorepanel"

        fun countryFlagEmoji(countryCode: String): String {
            if (countryCode.length != 2) return ""
            val first = Character.codePointAt(countryCode, 0) - 0x41 + 0x1F1E6
            val second = Character.codePointAt(countryCode, 1) - 0x41 + 0x1F1E6
            return String(Character.toChars(first)) + String(Character.toChars(second))
        }
    }
}
