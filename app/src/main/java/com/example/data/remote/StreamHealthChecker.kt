package com.example.data.remote

import com.example.data.model.RadioStation
import com.example.security.UrlValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.min

enum class StreamHealthStatus(val label: String) {
    UNKNOWN("UNCHECKED"),
    HEALTHY("HEALTHY"),
    SLOW("SLOW"),
    OFFLINE("OFFLINE")
}

data class StationHealthRecord(
    val stationId: String,
    val status: StreamHealthStatus,
    val latencyMs: Long? = null,
    val checkedAtMillis: Long = System.currentTimeMillis()
)

class StreamHealthChecker(
    private val cacheTtlMillis: Long = 120_000L,
    private val maxConcurrentProbes: Int = 3
) {
    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val semaphore = Semaphore(maxConcurrentProbes)
    private val cache = ConcurrentHashMap<String, StationHealthRecord>()

    fun getCachedSnapshot(): Map<String, StationHealthRecord> = cache.toMap()

    suspend fun probeStations(
        stations: List<RadioStation>,
        forceRefresh: Boolean = false
    ): Map<String, StationHealthRecord> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val targets = stations.take(12).filter { station ->
            val existing = cache[station.id]
            forceRefresh || existing == null || (now - existing.checkedAtMillis) >= cacheTtlMillis
        }
        if (targets.isEmpty()) return@withContext cache.toMap()

        coroutineScope {
            targets.map { station ->
                async {
                    semaphore.withPermit {
                        val record = probeSingle(station)
                        cache[station.id] = record
                        record
                    }
                }
            }.awaitAll()
        }
        cache.toMap()
    }

    suspend fun probeSingle(station: RadioStation): StationHealthRecord = withContext(Dispatchers.IO) {
        if (!UrlValidator.isSafeHttpsUrl(station.streamUrl)) {
            return@withContext StationHealthRecord(
                stationId = station.id,
                status = StreamHealthStatus.OFFLINE
            )
        }
        val started = System.nanoTime()
        try {
            val headRequest = Request.Builder()
                .url(station.streamUrl)
                .head()
                .header("User-Agent", "WorldRadioTranslatorAndroid/1.0")
                .build()
            val headCode = probeClient.newCall(headRequest).execute().use { resp -> resp.code }
            val elapsedMs = (System.nanoTime() - started) / 1_000_000L

            if (headCode in 200..399) {
                return@withContext StationHealthRecord(
                    stationId = station.id,
                    status = classifyLatency(elapsedMs),
                    latencyMs = elapsedMs
                )
            }

            // Many Icecast/Shoutcast servers reject HEAD with 405; verify with a 1-byte Range GET.
            if (headCode == 405 || headCode == 403 || headCode == 400) {
                val rangeStart = System.nanoTime()
                val rangeRequest = Request.Builder()
                    .url(station.streamUrl)
                    .get()
                    .header("Range", "bytes=0-0")
                    .header("Icy-MetaData", "1")
                    .header("User-Agent", "WorldRadioTranslatorAndroid/1.0")
                    .build()
                val rangeCode = probeClient.newCall(rangeRequest).execute().use { resp -> resp.code }
                val rangeElapsedMs = (System.nanoTime() - rangeStart) / 1_000_000L
                val status = if (rangeCode in 200..399 || rangeCode == 416) {
                    classifyLatency(rangeElapsedMs)
                } else {
                    StreamHealthStatus.OFFLINE
                }
                return@withContext StationHealthRecord(
                    stationId = station.id,
                    status = status,
                    latencyMs = rangeElapsedMs
                )
            }

            StationHealthRecord(
                stationId = station.id,
                status = StreamHealthStatus.OFFLINE,
                latencyMs = elapsedMs
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            StationHealthRecord(
                stationId = station.id,
                status = StreamHealthStatus.OFFLINE
            )
        }
    }

    companion object {
        const val SLOW_THRESHOLD_MS = 1_500L
        const val MAX_RECONNECT_ATTEMPTS = 3

        fun classifyLatency(latencyMs: Long): StreamHealthStatus =
            if (latencyMs <= SLOW_THRESHOLD_MS) StreamHealthStatus.HEALTHY else StreamHealthStatus.SLOW

        /**
         * Bounded exponential backoff for automatic live-stream reconnection.
         * Attempt 1 -> 1.5s, Attempt 2 -> 3.0s, Attempt 3 -> 6.0s (capped at [maxMs]).
         */
        fun computeReconnectDelayMs(
            attempt: Int,
            baseMs: Long = 1_500L,
            maxMs: Long = 30_000L
        ): Long {
            val safeAttempt = attempt.coerceAtLeast(1)
            val multiplier = 1L shl min(safeAttempt - 1, 10)
            return (baseMs * multiplier).coerceAtMost(maxMs)
        }

        /**
         * Selects the healthiest fallback station for a failed stream, preferring the same
         * broadcast language, then lower latency, then curated HTTPS built-in stations.
         */
        fun pickFallbackStation(
            failedStation: RadioStation,
            candidates: List<RadioStation>,
            healthMap: Map<String, StationHealthRecord>
        ): RadioStation? {
            val targetLang = failedStation.language.trim().lowercase()
            return candidates
                .asSequence()
                .filter { it.id != failedStation.id && UrlValidator.isSafeHttpsUrl(it.streamUrl) }
                .filter { healthMap[it.id]?.status != StreamHealthStatus.OFFLINE }
                .sortedWith(
                    compareByDescending<RadioStation> { candidate ->
                        val candLang = candidate.language.trim().lowercase()
                        candLang.isNotBlank() && (candLang == targetLang || candLang.contains(targetLang) || targetLang.contains(candLang))
                    }
                        .thenByDescending { healthMap[it.id]?.status == StreamHealthStatus.HEALTHY }
                        .thenByDescending { it.isBuiltIn }
                        .thenBy { healthMap[it.id]?.latencyMs ?: Long.MAX_VALUE }
                )
                .firstOrNull()
        }
    }
}
