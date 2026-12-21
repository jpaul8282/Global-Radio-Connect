package com.example

import com.example.data.remote.RadioApiFactory
import com.example.security.UrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlValidatorTest {

    @Test
    fun `isSafeHttpsUrl accepts valid public HTTPS streams`() {
        assertTrue(UrlValidator.isSafeHttpsUrl("https://icecast.radiofrance.fr/fip-midfi.mp3"))
        assertTrue(UrlValidator.isSafeHttpsUrl("https://stream.radioparadise.com/aac-128"))
        assertTrue(UrlValidator.isSafeHttpsUrl("  https://st01.sslstream.dlf.de/dlf/01/128/mp3/stream.mp3  "))
    }

    @Test
    fun `isSafeHttpsUrl rejects cleartext, blank, oversized, and malformed URLs`() {
        assertFalse(UrlValidator.isSafeHttpsUrl(null))
        assertFalse(UrlValidator.isSafeHttpsUrl(""))
        assertFalse(UrlValidator.isSafeHttpsUrl("   "))
        assertFalse(UrlValidator.isSafeHttpsUrl("http://icecast.radiofrance.fr/fip-midfi.mp3"))
        assertFalse(UrlValidator.isSafeHttpsUrl("ftp://example.com/stream.mp3"))
        assertFalse(UrlValidator.isSafeHttpsUrl("javascript:alert(1)"))
        assertFalse(UrlValidator.isSafeHttpsUrl("not a url"))
        val oversized = "https://example.com/" + "a".repeat(500)
        assertFalse(UrlValidator.isSafeHttpsUrl(oversized))
    }

    @Test
    fun `isSafeHttpsUrl blocks loopback, link-local, and RFC1918 SSRF targets`() {
        val blocked = listOf(
            "https://localhost/stream.mp3",
            "https://radio.local/stream.mp3",
            "https://127.0.0.1/stream.mp3",
            "https://0.0.0.0/stream.mp3",
            "https://10.0.0.5/stream.mp3",
            "https://192.168.1.25/stream.mp3",
            "https://169.254.169.254/latest/meta-data/",
            "https://172.16.0.1/stream.mp3",
            "https://172.31.255.254/stream.mp3"
        )
        blocked.forEach { url ->
            assertFalse("Expected blocked URL: $url", UrlValidator.isSafeHttpsUrl(url))
        }
        // Public 172.32.x.x must remain allowed
        assertTrue(UrlValidator.isSafeHttpsUrl("https://172.32.0.1/stream.mp3"))
    }

    @Test
    fun `sanitizeId normalizes special characters and falls back cleanly`() {
        assertEquals("fip_paris_fr", UrlValidator.sanitizeId("fip_paris_fr"))
        assertEquals("station_123_abc", UrlValidator.sanitizeId("station/123 abc!"))
        assertEquals("global_lounge", UrlValidator.sanitizeId("///   ///"))
        assertEquals("fallback_id", UrlValidator.sanitizeId("", fallback = "fallback_id"))
        assertTrue(UrlValidator.sanitizeId("a".repeat(120)).length == 64)
    }

    @Test
    fun `buildCertificatePinner returns null when empty or malformed and pins valid SPKI hashes`() {
        assertNull(RadioApiFactory.buildCertificatePinner(emptyMap()))
        assertNull(
            RadioApiFactory.buildCertificatePinner(
                mapOf("api.example.com" to listOf("md5/bad", "sha256/"))
            )
        )
        val pinner = RadioApiFactory.buildCertificatePinner(
            mapOf(
                "api.example.com" to listOf(
                    "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                    "sha256/BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB="
                )
            )
        )
        assertNotNull(pinner)
        assertEquals(2, pinner!!.pins.size)
    }
}
