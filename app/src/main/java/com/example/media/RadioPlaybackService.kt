package com.example.media

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.example.MainActivity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.WidgetSnapshot
import com.example.data.model.RadioStation
import com.example.data.model.WorldRadioCatalog
import com.example.security.UrlValidator
import com.example.widget.WorldRadioWidgetProvider
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Background Media3 [MediaLibraryService] supporting phone playback, lock-screen controls,
 * home screen widget intents, and driver-safe Android Auto browsing.
 */
@OptIn(UnstableApi::class)
class RadioPlaybackService : MediaLibraryService() {
    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private lateinit var preferencesDataStore: UserPreferencesDataStore
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var cachedStations: List<RadioStation> = WorldRadioCatalog.builtInChannels

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("World Radio")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items = when {
                parentId == ROOT_ID -> listOf(
                    folderItem(CURATED_ID, "Curated Channels"),
                    folderItem(RECENT_ID, "Cached & Recent"),
                    folderItem(LANGUAGES_ID, "By Language")
                )
                parentId == CURATED_ID -> WorldRadioCatalog.builtInChannels.map { stationToMediaItem(it) }
                parentId == RECENT_ID -> cachedStations.map { stationToMediaItem(it) }
                parentId == LANGUAGES_ID -> {
                    allKnownStations()
                        .map { it.language.substringBefore("/").trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                        .map { lang -> folderItem("$LANGUAGE_PREFIX$lang", lang) }
                }
                parentId.startsWith(LANGUAGE_PREFIX) -> {
                    val lang = parentId.removePrefix(LANGUAGE_PREFIX)
                    allKnownStations()
                        .filter { it.language.contains(lang, ignoreCase = true) }
                        .map { stationToMediaItem(it) }
                }
                else -> emptyList()
            }
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
            )
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val station = findStationById(mediaId)
            return if (station != null) {
                Futures.immediateFuture(LibraryResult.ofItem(stationToMediaItem(station), null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.mapNotNull { requested ->
                val known = findStationById(requested.mediaId)
                when {
                    known != null && UrlValidator.isSafeHttpsUrl(known.streamUrl) ->
                        stationToMediaItem(known)
                    requested.localConfiguration?.uri?.toString()
                        ?.let { UrlValidator.isSafeHttpsUrl(it) } == true -> requested
                    else -> null
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferencesDataStore = UserPreferencesDataStore(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncWidgetFromPlayer(isPlaying)
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                syncWidgetFromPlayer(player.isPlaying)
            }
        })

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(sessionActivity)
            .build()

        serviceScope.launch {
            runCatching { preferencesDataStore.observeCachedStations().first() }
                .onSuccess { cached ->
                    if (cached.isNotEmpty()) cachedStations = cached
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> handleWidgetTogglePlayPause()
            ACTION_NEXT_STATION -> handleWidgetNextStation()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun handleWidgetTogglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else if (player.currentMediaItem == null) {
            val first = allKnownStations().firstOrNull() ?: return
            player.setMediaItem(stationToMediaItem(first))
            player.prepare()
            player.play()
        } else {
            player.play()
        }
    }

    private fun handleWidgetNextStation() {
        val list = allKnownStations()
        if (list.isEmpty()) return
        val currentId = player.currentMediaItem?.mediaId
        val nextIndex = (list.indexOfFirst { it.id == currentId } + 1) % list.size
        val next = list[nextIndex]
        if (!UrlValidator.isSafeHttpsUrl(next.streamUrl)) return
        player.setMediaItem(stationToMediaItem(next))
        player.prepare()
        player.play()
    }

    private fun syncWidgetFromPlayer(isPlaying: Boolean) {
        val item = player.currentMediaItem
        val station = item?.mediaId?.let { findStationById(it) }
        val meta = item?.mediaMetadata
        val title = station?.name ?: meta?.title?.toString() ?: "World Radio"
        val subtitle = meta?.subtitle?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: station?.sampleBroadcastLine.orEmpty()
        val infoLine = station?.let { "${it.country} • ${it.language}" } ?: "Live Stream"
        serviceScope.launch {
            preferencesDataStore.saveWidgetSnapshot(
                WidgetSnapshot(
                    stationId = station?.id ?: item?.mediaId.orEmpty(),
                    stationName = title,
                    stationMeta = infoLine,
                    subtitleLine = subtitle,
                    isPlaying = isPlaying,
                    healthLabel = if (isPlaying) "ON AIR" else "STANDBY"
                )
            )
            WorldRadioWidgetProvider.refreshAllWidgets(applicationContext)
        }
    }

    private fun allKnownStations(): List<RadioStation> =
        (WorldRadioCatalog.builtInChannels + cachedStations).distinctBy { it.id }

    private fun findStationById(id: String): RadioStation? =
        allKnownStations().firstOrNull { it.id == id }

    private fun folderItem(id: String, title: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                    .build()
            )
            .build()

    private fun stationToMediaItem(station: RadioStation): MediaItem {
        val extras = Bundle().apply {
            putString("country", station.country)
            putString("language", station.language)
        }
        return MediaItem.Builder()
            .setMediaId(station.id)
            .setUri(Uri.parse(station.streamUrl))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(station.name)
                    .setArtist("${station.country} • ${station.language}")
                    .setSubtitle(station.sampleBroadcastLine)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    companion object {
        const val ROOT_ID = "wr_root"
        const val CURATED_ID = "wr_curated"
        const val RECENT_ID = "wr_recent"
        const val LANGUAGES_ID = "wr_languages"
        const val LANGUAGE_PREFIX = "wr_lang_"

        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.media.ACTION_TOGGLE_PLAY_PAUSE"
        const val ACTION_NEXT_STATION = "com.example.media.ACTION_NEXT_STATION"
    }
}
