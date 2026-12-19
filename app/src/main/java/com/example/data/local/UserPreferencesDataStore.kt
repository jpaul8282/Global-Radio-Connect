package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "world_radio_prefs")

class UserPreferencesDataStore(private val context: Context) {
    private val appContext = context.applicationContext

    private fun avatarFileKey(uid: String) = stringPreferencesKey("custom_avatar_path_$uid")
    private fun lastStationKey(uid: String) = stringPreferencesKey("last_station_id_$uid")

    fun observeCustomAvatarPath(uid: String): Flow<String?> =
        appContext.dataStore.data.map { prefs ->
            prefs[avatarFileKey(uid)]?.takeIf { File(it).exists() }
        }

    fun observeLastStationId(uid: String): Flow<String?> =
        appContext.dataStore.data.map { prefs -> prefs[lastStationKey(uid)] }

    suspend fun saveLastStationId(uid: String, stationId: String) {
        appContext.dataStore.edit { prefs ->
            prefs[lastStationKey(uid)] = stationId
        }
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
