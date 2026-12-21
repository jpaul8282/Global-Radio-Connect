package com.example

import com.example.data.model.RadioStation
import com.example.data.remote.StationHealthRecord
import com.example.data.remote.StreamHealthChecker
import com.example.data.remote.StreamHealthStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamHealthAndBackoffTest {

    private fun station(
        id: String,
        language: String,
        url: String = "https://stream.example.org/$id.mp3",
        isBuiltIn: Boolean = false
    ) = RadioStation(
        id = id,
        name = "Station $id",
        streamUrl = url,
        country = "Global",
        countryCode = "GL",
        language = language,
        tags = "news",
        codec = "MP3",
        bitrate = 128,
        faviconUrl = null,
        frequencyLabel = "FM",
        sampleBroadcastLine = "Hello",
        isBuiltIn = isBuiltIn
    )

    @Test
    fun `classifyLatency marks fast streams healthy and slow streams slow`() {
        assertEquals(StreamHealthStatus.HEALTHY, StreamHealthChecker.classifyLatency(420L))
        assertEquals(
            StreamHealthStatus.HEALTHY,
            StreamHealthChecker.classifyLatency(StreamHealthChecker.SLOW_THRESHOLD_MS)
        )
        assertEquals(
            StreamHealthStatus.SLOW,
            StreamHealthChecker.classifyLatency(StreamHealthChecker.SLOW_THRESHOLD_MS + 1L)
        )
    }

    @Test
    fun `computeReconnectDelayMs applies bounded exponential backoff`() {
        assertEquals(1_500L, StreamHealthChecker.computeReconnectDelayMs(attempt = 1))
        assertEquals(3_000L, StreamHealthChecker.computeReconnectDelayMs(attempt = 2))
        assertEquals(6_000L, StreamHealthChecker.computeReconnectDelayMs(attempt = 3))
        assertEquals(30_000L, StreamHealthChecker.computeReconnectDelayMs(attempt = 20))
        assertEquals(1_500L, StreamHealthChecker.computeReconnectDelayMs(attempt = 0))
    }

    @Test
    fun `pickFallbackStation prefers healthy same-language non-self station`() {
        val failed = station("fr_main", "French", isBuiltIn = true)
        val offlineSameLang = station("fr_down", "French", isBuiltIn = true)
        val slowSameLang = station("fr_slow", "French", isBuiltIn = true)
        val healthySameLang = station("fr_ok", "French", isBuiltIn = false)
        val healthyOtherLang = station("en_ok", "English", isBuiltIn = true)
        val insecureSameLang = station("fr_http", "French", url = "http://insecure.example.org/stream")

        val health = mapOf(
            "fr_down" to StationHealthRecord("fr_down", StreamHealthStatus.OFFLINE, 200L),
            "fr_slow" to StationHealthRecord("fr_slow", StreamHealthStatus.SLOW, 2_100L),
            "fr_ok" to StationHealthRecord("fr_ok", StreamHealthStatus.HEALTHY, 350L),
            "en_ok" to StationHealthRecord("en_ok", StreamHealthStatus.HEALTHY, 120L)
        )

        val picked = StreamHealthChecker.pickFallbackStation(
            failedStation = failed,
            candidates = listOf(failed, offlineSameLang, insecureSameLang, slowSameLang, healthyOtherLang, healthySameLang),
            healthMap = health
        )
        assertEquals("fr_ok", picked?.id)
    }

    @Test
    fun `pickFallbackStation returns null when only self offline or http candidates exist`() {
        val failed = station("only_one", "Japanese", isBuiltIn = true)
        val offline = station("jp_off", "Japanese")
        val httpOnly = station("jp_http", "Japanese", url = "http://example.org/jp.mp3")

        val health = mapOf(
            "jp_off" to StationHealthRecord("jp_off", StreamHealthStatus.OFFLINE, 100L)
        )

        val picked = StreamHealthChecker.pickFallbackStation(
            failedStation = failed,
            candidates = listOf(failed, offline, httpOnly),
            healthMap = health
        )
        assertNull(picked)
    }
}
