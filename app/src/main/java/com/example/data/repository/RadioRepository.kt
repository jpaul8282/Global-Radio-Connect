package com.example.data.repository

import android.util.Log
import com.example.data.model.RadioStation
import com.example.data.model.WorldRadioCatalog
import com.example.data.remote.RadioApiFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "RadioRepository"

class RadioRepository {
    suspend fun fetchStations(
        query: String = "",
        languageFilter: String = ""
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val builtIns = filterBuiltInChannels(query, languageFilter)
        var lastError: Exception? = null

        for (mirror in RadioApiFactory.mirrorBaseUrls) {
            try {
                val api = RadioApiFactory.createApi(mirror)
                val dtos = if (query.isBlank() && languageFilter.isBlank()) {
                    api.searchStations(
                        limit = 45,
                        order = "votes",
                        reverse = true,
                        hideBroken = true,
                        isHttps = true
                    )
                } else {
                    api.searchStations(
                        name = query.trim().takeIf { it.isNotBlank() },
                        language = languageFilter.trim().takeIf { it.isNotBlank() },
                        limit = 45,
                        order = "votes",
                        reverse = true,
                        hideBroken = true,
                        isHttps = true
                    )
                }
                val liveStations = dtos
                    .mapNotNull { WorldRadioCatalog.mapDtoToStation(it) }
                    .distinctBy { it.streamUrl }
                val merged = (builtIns + liveStations)
                    .distinctBy { it.streamUrl }
                return@withContext Result.success(merged)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Radio Browser mirror failed ($mirror): ${e.message}")
                lastError = e
            }
        }

        // Built-in HTTPS channels remain immediately playable even when discovery mirrors fail
        if (builtIns.isNotEmpty()) {
            Result.success(builtIns)
        } else {
            Result.failure(lastError ?: IllegalStateException("No matching stations available."))
        }
    }

    private fun filterBuiltInChannels(query: String, languageFilter: String): List<RadioStation> {
        val q = query.trim().lowercase()
        val lang = languageFilter.trim().lowercase()
        return WorldRadioCatalog.builtInChannels.filter { station ->
            val matchesQuery = q.isBlank() ||
                station.name.lowercase().contains(q) ||
                station.country.lowercase().contains(q) ||
                station.language.lowercase().contains(q) ||
                station.tags.lowercase().contains(q)
            val matchesLang = lang.isBlank() ||
                station.language.lowercase().contains(lang)
            matchesQuery && matchesLang
        }
    }
}
