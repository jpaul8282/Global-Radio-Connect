package com.example.data.repository

import android.util.Log
import com.example.data.model.RadioStation
import com.example.data.model.StreamQuality
import com.example.data.model.WorldRadioCatalog
import com.example.data.remote.RadioApiFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "RadioRepository"

class RadioRepository {
    suspend fun fetchStations(
        query: String = "",
        languageFilter: String = "",
        streamQuality: StreamQuality = StreamQuality.HIGH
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
                return@withContext Result.success(applyStreamQualityOrdering(merged, streamQuality))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Radio Browser mirror failed ($mirror): ${e.message}")
                lastError = e
            }
        }

        // Built-in HTTPS channels remain immediately playable even when discovery mirrors fail
        if (builtIns.isNotEmpty()) {
            Result.success(applyStreamQualityOrdering(builtIns, streamQuality))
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

    companion object {
        /**
         * Orders stations according to the listener's [StreamQuality] preference while keeping
         * all HTTPS-verified stations accessible.
         *
         * - [StreamQuality.HIGH]: prefers 128–320 kbps AAC/MP3 streams first (higher bitrate wins).
         * - [StreamQuality.LOW_DATA]: prefers lower positive bitrates (<= 96 kbps first, then ascending).
         */
        fun applyStreamQualityOrdering(
            stations: List<RadioStation>,
            quality: StreamQuality
        ): List<RadioStation> {
            return when (quality) {
                StreamQuality.HIGH -> stations.sortedWith(
                    compareByDescending<RadioStation> { it.bitrate in 128..320 }
                        .thenByDescending { it.codec.contains("AAC", ignoreCase = true) }
                        .thenByDescending { it.bitrate }
                        .thenByDescending { it.isBuiltIn }
                )
                StreamQuality.LOW_DATA -> stations.sortedWith(
                    compareByDescending<RadioStation> { it.bitrate in 1..96 }
                        .thenBy { if (it.bitrate > 0) it.bitrate else Int.MAX_VALUE }
                        .thenByDescending { it.codec.contains("AAC", ignoreCase = true) }
                        .thenByDescending { it.isBuiltIn }
                )
            }
        }
    }
}
