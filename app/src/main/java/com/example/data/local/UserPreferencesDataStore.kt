package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "world_radio_prefs")

enum class SubtitleFontScale(val wireValue: String, val label: String, val scaleFactor: Float) {
    COMPACT("COMPACT", "Compact", 0.9f),
    STANDARD("STANDARD", "Standard", 1.0f),
    LARGE("LARGE", "Large", 1.2f);

    companion object {
        fun fromWire(raw: String?): SubtitleFontScale =
            entries.firstOrNull { it.wireValue == raw } ?: STANDARD
    }
}

data class SubtitlePreferences(
    val enabled: Boolean = false,
    val secondaryLanguage: String = "",
    val fontScale: SubtitleFontScale = SubtitleFontScale.STANDARD
)

data class WidgetSnapshot(
    val stationId: String = "",
    val stationName: String = "World Radio",
    val stationMeta: String = "Ready to tune",
    val subtitleLine: String = "",
    val isPlaying: Boolean = false,
    val healthLabel: String = "STANDBY"
)

class UserPreferencesDataStore(private val context: Context) {
    private val appContext = context.applicationContext

    private fun avatarFileKey(uid: String) = stringPreferencesKey("custom_avatar_path_$uid")
    private fun lastStationKey(uid: String) = stringPreferencesKey("last_station_id_$uid")
    private fun subtitleEnabledKey(uid: String) = booleanPreferencesKey("subtitle_enabled_$uid")
    private fun subtitleSecondaryLangKey(uid: String) = stringPreferencesKey("subtitle_secondary_lang_$uid")
    private fun subtitleFontScaleKey(uid: String) = stringPreferencesKey("subtitle_font_scale_$uid")
    private val cachedStationsKey = stringPreferencesKey("offline_cached_stations_json")
    private val widgetStationIdKey = stringPreferencesKey("widget_station_id")
    private val widgetStationNameKey = stringPreferencesKey("widget_station_name")
    private val widgetStationMetaKey = stringPreferencesKey("widget_station_meta")
    private val widgetSubtitleLineKey = stringPreferencesKey("widget_subtitle_line")
    private val widgetIsPlayingKey = booleanPreferencesKey("widget_is_playing")
    private val widgetHealthLabelKey = stringPreferencesKey("widget_health_label")
    private val lastSignedInUidKey = stringPreferencesKey("last_signed_in_uid")

    fun observeCustomAvatarPath(uid: String): Flow<String?> =
        appContext.dataStore.data.map { prefs ->
            prefs[avatarFileKey(uid)]?.takeIf { File(it).exists() }
        }

    fun observeLastStationId(uid: String): Flow<String?> =
        appContext.dataStore.data.map { prefs -> prefs[lastStationKey(uid)] }

    suspend fun saveLastStationId(uid: String, stationId: String) {
        appContext.dataStore.edit { prefs ->
            prefs[lastStationKey(uid)] = stationId
            prefs[lastSignedInUidKey] = uid
        }
    }

    fun observeSubtitlePreferences(uid: String): Flow<SubtitlePreferences> =
        appContext.dataStore.data.map { prefs ->
            SubtitlePreferences(
                enabled = prefs[subtitleEnabledKey(uid)] ?: false,
                secondaryLanguage = prefs[subtitleSecondaryLangKey(uid)].orEmpty(),
                fontScale = SubtitleFontScale.fromWire(prefs[subtitleFontScaleKey(uid)])
            )
        }

    suspend fun saveSubtitlePreferences(uid: String, preferences: SubtitlePreferences) {
        appContext.dataStore.edit { prefs ->
            prefs[subtitleEnabledKey(uid)] = preferences.enabled
            prefs[subtitleSecondaryLangKey(uid)] = preferences.secondaryLanguage.trim().take(40)
            prefs[subtitleFontScaleKey(uid)] = preferences.fontScale.wireValue
        }
    }

    suspend fun cacheStationsForOffline(stations: List<RadioStation>) {
        withContext(Dispatchers.IO) {
            val array = JSONArray()
            stations.take(40).forEach { s ->
                array.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("streamUrl", s.streamUrl)
                        put("country", s.country)
                        put("countryCode", s.countryCode)
                        put("language", s.language)
                        put("tags", s.tags)
                        put("codec", s.codec)
                        put("bitrate", s.bitrate)
                        put("frequencyLabel", s.frequencyLabel)
                        put("sampleBroadcastLine", s.sampleBroadcastLine)
                        put("isBuiltIn", s.isBuiltIn)
                    }
                )
            }
            appContext.dataStore.edit { prefs ->
                prefs[cachedStationsKey] = array.toString()
            }
        }
    }

    fun observeCachedStations(): Flow<List<RadioStation>> =
        appContext.dataStore.data.map { prefs ->
            val raw = prefs[cachedStationsKey].orEmpty()
            if (raw.isBlank()) return@map emptyList()
            runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            RadioStation(
                                id = obj.optString("id"),
                                name = obj.optString("name"),
                                streamUrl = obj.optString("streamUrl"),
                                country = obj.optString("country"),
                                countryCode = obj.optString("countryCode", "GL"),
                                language = obj.optString("language", "Global"),
                                tags = obj.optString("tags"),
                                codec = obj.optString("codec", "MP3"),
                                bitrate = obj.optInt("bitrate", 0),
                                faviconUrl = null,
                                frequencyLabel = obj.optString("frequencyLabel"),
                                sampleBroadcastLine = obj.optString("sampleBroadcastLine"),
                                isBuiltIn = obj.optBoolean("isBuiltIn", false)
                            )
                        )
                    }
                }.filter { it.id.isNotBlank() && it.streamUrl.startsWith("https://") }
            }.getOrDefault(emptyList())
        }

    suspend fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        appContext.dataStore.edit { prefs ->
            prefs[widgetStationIdKey] = snapshot.stationId
            prefs[widgetStationNameKey] = snapshot.stationName.take(80)
            prefs[widgetStationMetaKey] = snapshot.stationMeta.take(80)
            prefs[widgetSubtitleLineKey] = snapshot.subtitleLine.take(180)
            prefs[widgetIsPlayingKey] = snapshot.isPlaying
            prefs[widgetHealthLabelKey] = snapshot.healthLabel.take(24)
        }
    }

    fun observeWidgetSnapshot(): Flow<WidgetSnapshot> =
        appContext.dataStore.data.map { prefs ->
            WidgetSnapshot(
                stationId = prefs[widgetStationIdKey].orEmpty(),
                stationName = prefs[widgetStationNameKey] ?: "World Radio",
                stationMeta = prefs[widgetStationMetaKey] ?: "Ready to tune",
                subtitleLine = prefs[widgetSubtitleLineKey].orEmpty(),
                isPlaying = prefs[widgetIsPlayingKey] ?: false,
                healthLabel = prefs[widgetHealthLabelKey] ?: "STANDBY"
            )
        }

    /**
     * Copies a Photo Picker URI into app-private storage, safely downscaling to max 512px JPEG.
     * Requires zero storage permissions (uses Android PickVisualMedia URI stream).
     */
    suspend fun savePickedAvatar(uid: String, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val avatarsDir = File(appContext.filesDir, "avatars").apply { mkdirs() }
                val destFile = File(avatarsDir, "avatar_${uid.take(32)}.jpg")

                val bitmap = appContext.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: error("Unable to decode selected image.")

                val maxDim = 512
                val scale = minOf(
                    maxDim.toFloat() / bitmap.width.coerceAtLeast(1),
                    maxDim.toFloat() / bitmap.height.coerceAtLeast(1),
                    1f
                )
                val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
                } else {
                    bitmap
                }

                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                if (scaled !== bitmap) scaled.recycle()
                bitmap.recycle()

                appContext.dataStore.edit { prefs ->
                    prefs[avatarFileKey(uid)] = destFile.absolutePath
                }
                destFile.absolutePath
            }
        }

    suspend fun clearCustomAvatar(uid: String) {
        withContext(Dispatchers.IO) {
            val file = File(File(appContext.filesDir, "avatars"), "avatar_${uid.take(32)}.jpg")
            if (file.exists()) file.delete()
            appContext.dataStore.edit { prefs ->
                prefs.remove(avatarFileKey(uid))
            }
        }
    }
}
