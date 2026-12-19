package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val bio: String? = null,
    val avatarId: String = AvatarPreset.GLOBE_NEON.id,
    val targetLanguage: String = "English",
    val autoTranslate: Boolean = true,
    val streamQuality: String = StreamQuality.HIGH.wireValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "displayName" to displayName.trim().take(60).ifBlank { "World Listener" },
            "email" to email?.trim()?.take(254)?.takeIf { it.isNotBlank() },
            "bio" to bio?.trim()?.take(240)?.takeIf { it.isNotBlank() },
            "avatarId" to avatarId.trim().take(40).ifBlank { AvatarPreset.GLOBE_NEON.id },
            "targetLanguage" to targetLanguage.trim().take(40).ifBlank { "English" },
            "autoTranslate" to autoTranslate,
            "streamQuality" to StreamQuality.fromWire(streamQuality).wireValue,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FavoriteStation(
    @DocumentId val id: String = "",
    val stationUuid: String = "",
    val name: String = "",
    val country: String = "",
    val language: String = "",
    val streamUrl: String = "",
    val faviconUrl: String? = null,
    val tags: String? = null,
    val codec: String? = null,
    val bitrate: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "stationUuid" to stationUuid.trim().take(128),
            "name" to name.trim().take(120),
            "country" to country.trim().take(80),
            "language" to language.trim().take(80),
            "streamUrl" to streamUrl.trim().take(500),
            "faviconUrl" to faviconUrl?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "tags" to tags?.trim()?.take(200)?.takeIf { it.isNotBlank() },
            "codec" to codec?.trim()?.take(30)?.takeIf { it.isNotBlank() },
            "bitrate" to bitrate.coerceIn(0L, 2000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toRadioStation(): RadioStation = RadioStation(
        id = id.ifBlank { stationUuid },
        name = name,
        streamUrl = streamUrl,
        country = country.ifBlank { "Global" },
        countryCode = country.take(2).uppercase().ifBlank { "GL" },
        language = language.ifBlank { "Global" },
        tags = tags.orEmpty(),
        codec = codec.orEmpty().ifBlank { "STREAM" },
        bitrate = bitrate.toInt(),
        faviconUrl = faviconUrl,
        frequencyLabel = "${codec.orEmpty().ifBlank { "FAV" }} • ${country.take(20)}",
        sampleBroadcastLine = "Saved favorite broadcast from $name ($country).",
        isBuiltIn = false
    )
}

@Keep
@IgnoreExtraProperties
data class SavedTranslation(
    @DocumentId val id: String = "",
    val stationName: String = "",
    val stationCountry: String = "",
    val sourceLanguage: String = "",
    val targetLanguage: String = "",
    val originalText: String = "",
    val translatedText: String = "",
    val culturalNote: String? = null,
    val pronunciationGuide: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "stationName" to stationName.trim().take(120).ifBlank { "World Radio" },
            "stationCountry" to stationCountry.trim().take(80),
            "sourceLanguage" to sourceLanguage.trim().take(60).ifBlank { "Auto" },
            "targetLanguage" to targetLanguage.trim().take(60).ifBlank { "English" },
            "originalText" to originalText.trim().take(2000),
            "translatedText" to translatedText.trim().take(2000),
            "culturalNote" to culturalNote?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "pronunciationGuide" to pronunciationGuide?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

enum class ChatMessageType(val wireValue: String) {
    TEXT("TEXT"),
    TRANSLATION_SHARE("TRANSLATION_SHARE");

    companion object {
        fun fromWire(raw: String?): ChatMessageType {
            return entries.firstOrNull { it.wireValue == raw } ?: TEXT
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChannelMessage(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarId: String = AvatarPreset.GLOBE_NEON.id,
    val stationName: String = "",
    val text: String = "",
    val messageType: String = ChatMessageType.TEXT.wireValue,
    val translatedText: String? = null,
    val targetLanguage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "channelId" to channelId.trim().take(128),
            "authorId" to authorId.trim().take(128),
            "authorName" to authorName.trim().take(60).ifBlank { "Listener" },
            "authorAvatarId" to authorAvatarId.trim().take(40).ifBlank { AvatarPreset.GLOBE_NEON.id },
            "stationName" to stationName.trim().take(120).ifBlank { "Global Lounge" },
            "text" to text.trim().take(1000),
            "messageType" to ChatMessageType.fromWire(messageType).wireValue,
            "translatedText" to translatedText?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "targetLanguage" to targetLanguage?.trim()?.take(40)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}
