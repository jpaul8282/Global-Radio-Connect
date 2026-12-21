package com.example

import com.example.data.model.AvatarPreset
import com.example.data.model.ChannelMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.FavoriteStation
import com.example.data.model.SavedTranslation
import com.example.data.model.StreamQuality
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies Kotlin Firestore `toCreateMap()` payloads align strictly with `firestore.rules`:
 * required keys present, optional blank values omitted, `@DocumentId` `id` excluded,
 * and `FieldValue.serverTimestamp()` used for immutable timestamps.
 */
class FirestoreModelsParityTest {

    @Test
    fun `UserProfile toCreateMap matches firestore rules contract`() {
        val profile = UserProfile(
            id = "should_not_appear",
            userId = "ignored",
            displayName = "  Alice Listener  ",
            email = "alice@example.com",
            bio = "   ",
            avatarId = AvatarPreset.STUDIO_MIC.id,
            targetLanguage = "Dutch",
            autoTranslate = true,
            streamQuality = "INVALID_QUALITY"
        )
        val map = profile.toCreateMap("uid_alice")
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("bio"))
        assertEquals("uid_alice", map["userId"])
        assertEquals("Alice Listener", map["displayName"])
        assertEquals(StreamQuality.HIGH.wireValue, map["streamQuality"])
        assertTrue(map["createdAt"] is FieldValue)
        assertTrue(map["updatedAt"] is FieldValue)
        val allowed = setOf(
            "userId", "displayName", "email", "bio", "avatarId",
            "targetLanguage", "autoTranslate", "streamQuality", "createdAt", "updatedAt"
        )
        assertTrue(allowed.containsAll(map.keys))
    }

    @Test
    fun `FavoriteStation toCreateMap matches firestore rules contract and clamps bitrate`() {
        val fav = FavoriteStation(
            id = "should_not_appear",
            stationUuid = "fip_paris_fr",
            name = "FIP Paris",
            country = "France",
            language = "French",
            streamUrl = "https://icecast.radiofrance.fr/fip-midfi.mp3",
            faviconUrl = "",
            tags = "jazz",
            codec = "MP3",
            bitrate = 99999L
        )
        val map = fav.toCreateMap()
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("faviconUrl"))
        assertEquals(2000L, map["bitrate"])
        assertTrue(map["createdAt"] is FieldValue)
        assertTrue(map["updatedAt"] is FieldValue)
    }

    @Test
    fun `SavedTranslation toCreateMap omits id and enforces defaults`() {
        val saved = SavedTranslation(
            id = "should_not_appear",
            stationName = "  ",
            stationCountry = "France",
            sourceLanguage = "  ",
            targetLanguage = "",
            originalText = "Bonjour",
            translatedText = "Hello",
            culturalNote = ""
        )
        val map = saved.toCreateMap()
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("culturalNote"))
        assertEquals("World Radio", map["stationName"])
        assertEquals("Auto", map["sourceLanguage"])
        assertEquals("English", map["targetLanguage"])
        assertTrue(map["createdAt"] is FieldValue)
    }

    @Test
    fun `ChannelMessage toCreateMap matches firestore rules contract`() {
        val msg = ChannelMessage(
            id = "should_not_appear",
            channelId = "fip_paris_fr",
            authorId = "uid_123",
            authorName = "",
            authorAvatarId = AvatarPreset.GLOBE_NEON.id,
            stationName = "FIP Paris",
            text = "  Great show!  ",
            messageType = "UNKNOWN_TYPE",
            translatedText = ""
        )
        val map = msg.toCreateMap()
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("translatedText"))
        assertEquals("Listener", map["authorName"])
        assertEquals("Great show!", map["text"])
        assertEquals(ChatMessageType.TEXT.wireValue, map["messageType"])
        assertTrue(map["createdAt"] is FieldValue)
        val allowed = setOf(
            "channelId", "authorId", "authorName", "authorAvatarId",
            "stationName", "text", "messageType", "translatedText",
            "targetLanguage", "createdAt"
        )
        assertTrue(allowed.containsAll(map.keys))
    }
}
