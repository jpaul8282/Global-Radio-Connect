package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AvatarPreset
import com.example.data.model.ChannelMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.FavoriteStation
import com.example.data.model.RadioStation
import com.example.data.model.SavedTranslation
import com.example.data.model.StreamQuality
import com.example.data.model.TranslationResult
import com.example.data.model.UserProfile
import com.example.security.UrlValidator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- User Profile & Account Settings ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        uid: String,
        defaultName: String,
        defaultEmail: String?
    ): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Authenticated user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = defaultName.trim().take(60).ifBlank { "World Listener" }
                val profile = UserProfile(
                    userId = uid,
                    displayName = safeName,
                    email = defaultEmail?.trim()?.take(254)?.takeIf { it.isNotBlank() },
                    bio = "Tuning into global broadcasts and live translations.",
                    avatarId = AvatarPreset.GLOBE_NEON.id,
                    targetLanguage = "English",
                    autoTranslate = true,
                    streamQuality = StreamQuality.HIGH.wireValue
                )
                docRef.set(profile.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        bio: String,
        avatarId: String,
        targetLanguage: String,
        autoTranslate: Boolean,
        streamQuality: StreamQuality
    ): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Authenticated user changed; refusing cross-user write." }
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotBlank()) { "Display name cannot be empty." }
            val cleanAvatar = AvatarPreset.fromId(avatarId).id
            val cleanLang = targetLanguage.trim().take(40)
            require(cleanLang.length >= 2) { "Select a valid target language." }

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "bio" to bio.trim().take(240),
                "avatarId" to cleanAvatar,
                "targetLanguage" to cleanLang,
                "autoTranslate" to autoTranslate,
                "streamQuality" to streamQuality.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Favorite Radio Stations ---

    fun observeFavorites(uid: String): Flow<List<FavoriteStation>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavoriteStation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleFavorite(uid: String, station: RadioStation, currentlyFavorite: Boolean): Result<Unit> {
        val safeStationId = UrlValidator.sanitizeId(station.id, fallback = "station_item")
        val docPath = "users/$uid/favorites/$safeStationId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Authenticated user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid)
                .collection("favorites").document(safeStationId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                require(UrlValidator.isSafeHttpsUrl(station.streamUrl)) {
                    "Only HTTPS radio streams can be saved."
                }
                val fav = FavoriteStation(
                    stationUuid = safeStationId,
                    name = station.name.take(120),
                    country = station.country.take(80),
                    language = station.language.take(80),
                    streamUrl = station.streamUrl.take(500),
                    faviconUrl = station.faviconUrl?.take(500),
                    tags = station.tags.take(200),
                    codec = station.codec.take(30),
                    bitrate = station.bitrate.toLong().coerceIn(0L, 2000L)
                )
                docRef.set(fav.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (currentlyFavorite) OperationType.DELETE else OperationType.CREATE,
                docPath
            )
            Result.failure(e)
        }
    }

    // --- Saved Broadcast Translations ---

    fun observeTranslations(uid: String): Flow<List<SavedTranslation>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/translations"
        emitAll(
            db.collection("users").document(uid).collection("translations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedTranslation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveTranslation(
        uid: String,
        station: RadioStation,
        result: TranslationResult
    ): Result<Unit> {
        val docPath = "users/$uid/translations"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Authenticated user changed; refusing cross-user write." }
            require(result.originalText.isNotBlank() && result.translatedText.isNotBlank()) {
                "Translation text cannot be empty."
            }
            val docRef = db.collection("users").document(uid)
                .collection("translations").document()
            val record = SavedTranslation(
                stationName = station.name,
                stationCountry = station.country,
                sourceLanguage = result.sourceLanguage,
                targetLanguage = result.targetLanguage,
                originalText = result.originalText,
                translatedText = result.translatedText,
                culturalNote = result.culturalNote,
                pronunciationGuide = result.pronunciationGuide
            )
            docRef.set(record.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTranslation(uid: String, translationId: String): Result<Unit> {
        val docPath = "users/$uid/translations/$translationId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Authenticated user changed; refusing cross-user write." }
            require(translationId.isNotBlank()) { "Translation ID must not be blank." }
            db.collection("users").document(uid)
                .collection("translations").document(translationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Interactive Station Chatbox ---

    fun observeChannelMessages(rawChannelId: String): Flow<List<ChannelMessage>> = flow {
        val uid = requireUserId()
        val channelId = UrlValidator.sanitizeId(rawChannelId)
        val path = "channels/$channelId/messages"
        emitAll(
            db.collection("channels").document(channelId).collection("messages")
                // Required to align with firestore.rules `allow list: if ... existing().channelId == channelId`
                .whereEqualTo("channelId", channelId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(80)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChannelMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendChannelMessage(
        rawChannelId: String,
        stationName: String,
        authorName: String,
        authorAvatarId: String,
        text: String,
        messageType: ChatMessageType = ChatMessageType.TEXT,
        translatedText: String? = null,
        targetLanguage: String? = null
    ): Result<Unit> {
        val channelId = UrlValidator.sanitizeId(rawChannelId)
        val docPath = "channels/$channelId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotBlank()) { "Message cannot be empty." }
            val docRef = db.collection("channels").document(channelId)
                .collection("messages").document()
            val message = ChannelMessage(
                channelId = channelId,
                authorId = uid,
                authorName = authorName.trim().take(60).ifBlank { "World Listener" },
                authorAvatarId = AvatarPreset.fromId(authorAvatarId).id,
                stationName = stationName.trim().take(120).ifBlank { "Global Lounge" },
                text = cleanText,
                messageType = messageType.wireValue,
                translatedText = translatedText?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
                targetLanguage = targetLanguage?.trim()?.take(40)?.takeIf { it.isNotBlank() }
            )
            docRef.set(message.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateChannelMessage(
        rawChannelId: String,
        messageId: String,
        newText: String
    ): Result<Unit> {
        val channelId = UrlValidator.sanitizeId(rawChannelId)
        val docPath = "channels/$channelId/messages/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Message ID cannot be blank." }
            val cleanText = newText.trim().take(1000)
            require(cleanText.isNotBlank()) { "Message cannot be empty." }
            // Matches firestore.rules affectedKeys().hasOnly(['text', 'translatedText', 'targetLanguage'])
            db.collection("channels").document(channelId)
                .collection("messages").document(messageId)
                .update(mapOf("text" to cleanText))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChannelMessage(rawChannelId: String, messageId: String): Result<Unit> {
        val channelId = UrlValidator.sanitizeId(rawChannelId)
        val docPath = "channels/$channelId/messages/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Message ID cannot be blank." }
            db.collection("channels").document(channelId)
                .collection("messages").document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
