package com.example

import com.example.data.model.RadioBrowserStationDto
import com.example.data.model.RadioStation
import com.example.data.model.StreamQuality
import com.example.data.model.WorldRadioCatalog
import com.example.data.repository.RadioRepository
import com.example.security.UrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioCatalogAndQualityTest {

    @Test
    fun `all built-in channels use safe HTTPS URLs and unique IDs`() {
        val channels = WorldRadioCatalog.builtInChannels
        assertTrue(channels.isNotEmpty())
        assertEquals(channels.size, channels.map { it.id }.toSet().size)
        channels.forEach { station ->
            assertTrue("Built-in stream must be safe HTTPS: ${station.streamUrl}", UrlValidator.isSafeHttpsUrl(station.streamUrl))
            assertTrue("Built-in ID must be non-blank", station.id.isNotBlank())
            assertTrue("Built-in station must be marked isBuiltIn", station.isBuiltIn)
        }
    }

    @Test
    fun `mapDtoToStation rejects HTTP and blank names and sanitizes valid DTOs`() {
        val insecure = RadioBrowserStationDto(
            stationUuid = "uuid-1",
            name = "Insecure FM",
            urlResolved = "http://insecure.example.com/live.mp3"
        )
        assertNull(WorldRadioCatalog.mapDtoToStation(insecure))

        val blankName = RadioBrowserStationDto(
            stationUuid = "uuid-2",
            name = "   ",
            urlResolved = "https://secure.example.com/live.mp3"
        )
        assertNull(WorldRadioCatalog.mapDtoToStation(blankName))

        val valid = RadioBrowserStationDto(
            stationUuid = "uuid/3 abc",
            name = "  Tokyo Jazz Live  ",
            urlResolved = "https://stream.example.jp/jazz.aac",
            country = "Japan",
            countryCode = "jp",
            language = "japanese",
            codec = "aac",
            bitrate = 9999,
            favicon = "http://insecure.example.com/icon.png"
        )
        val mapped = WorldRadioCatalog.mapDtoToStation(valid)
        assertNotNull(mapped)
        assertEquals("uuid_3_abc", mapped!!.id)
        assertEquals("Tokyo Jazz Live", mapped.name)
        assertEquals("JP", mapped.countryCode)
        assertEquals("Japanese", mapped.language)
        assertEquals("AAC", mapped.codec)
        assertEquals(1500, mapped.bitrate) // clamped
        assertNull(mapped.faviconUrl) // insecure favicon dropped
    }

    @Test
    fun `applyStreamQualityOrdering prioritizes high bitrate AAC for HIGH and low bitrate for LOW_DATA`() {
        val lowMp3 = station("low_mp3", bitrate = 64, codec = "MP3")
        val medAac = station("med_aac", bitrate = 96, codec = "AAC")
        val hiMp3 = station("hi_mp3", bitrate = 192, codec = "MP3")
        val hiAac = station("hi_aac", bitrate = 256, codec = "AAC")
        val unknown = station("unknown", bitrate = 0, codec = "STREAM")
        val input = listOf(unknown, lowMp3, hiMp3, medAac, hiAac)

        val highOrdered = RadioRepository.applyStreamQualityOrdering(input, StreamQuality.HIGH)
        assertEquals(listOf("hi_aac", "hi_mp3", "med_aac", "low_mp3", "unknown"), highOrdered.map { it.id })

        val lowOrdered = RadioRepository.applyStreamQualityOrdering(input, StreamQuality.LOW_DATA)
        assertEquals(listOf("low_mp3", "med_aac", "hi_mp3", "hi_aac", "unknown"), lowOrdered.map { it.id })
    }

    private fun station(id: String, bitrate: Int, codec: String) = RadioStation(
        id = id,
        name = id,
        streamUrl = "https://example.com/$id",
        country = "Testland",
        countryCode = "TL",
        language = "English",
        tags = "",
        codec = codec,
        bitrate = bitrate,
        faviconUrl = null,
        frequencyLabel = "$codec • Test",
        sampleBroadcastLine = "Test broadcast"
    )
}
