package com.example.media

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.RadioStation
import com.example.data.model.WorldRadioCatalog
import com.example.security.UrlValidator
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private const val TAG = "RadioPlayerCtrl"

data class PlaybackState(
    val currentStation: RadioStation = WorldRadioCatalog.builtInChannels.first(),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val liveIcyMetadata: String? = null,
    val errorMessage: String? = null,
    val volume: Float = 1f
)

class RadioPlayerController(context: Context) {
    private val appContext = context.applicationContext
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingStationToPlay: RadioStation? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying, errorMessage = null) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _playbackState.update { it.copy(isBuffering = buffering) }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val rawTitle = mediaMetadata.title?.toString()?.trim()
                ?: mediaMetadata.displayTitle?.toString()?.trim()
            if (!rawTitle.isNullOrBlank() && rawTitle != _playbackState.value.currentStation.name) {
                _playbackState.update { it.copy(liveIcyMetadata = rawTitle) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Playback error on ${_playbackState.value.currentStation.name}", error)
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Stream unavailable (${error.errorCodeName}). Try another channel or check connectivity."
                )
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, RadioPlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    pendingStationToPlay?.let { pending ->
                        pendingStationToPlay = null
                        playStationInternal(controller, pending)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to connect MediaController", e)
                    _playbackState.update {
                        it.copy(errorMessage = "Audio engine unavailable: ${e.localizedMessage ?: "unknown error"}")
                    }
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    fun selectAndPlay(station: RadioStation) {
        if (!UrlValidator.isSafeHttpsUrl(station.streamUrl)) {
            _playbackState.update {
                it.copy(errorMessage = "Blocked insecure or invalid stream URL.")
            }
            return
        }
        _playbackState.update {
            it.copy(
                currentStation = station,
                isBuffering = true,
                liveIcyMetadata = null,
                errorMessage = null
            )
        }
        val controller = mediaController
        if (controller == null) {
            pendingStationToPlay = station
            connect()
        } else {
            playStationInternal(controller, station)
        }
    }

    fun selectWithoutPlaying(station: RadioStation) {
        _playbackState.update {
            it.copy(currentStation = station, liveIcyMetadata = null, errorMessage = null)
        }
    }

    private fun playStationInternal(controller: MediaController, station: RadioStation) {
        val extras = Bundle().apply {
            putString("country", station.country)
            putString("language", station.language)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist("${station.country} • ${station.language}")
            .setExtras(extras)
            .build()
        val mediaItem = MediaItem.Builder()
            .setMediaId(station.id)
            .setUri(station.streamUrl)
            .setMediaMetadata(metadata)
            .build()
        controller.setMediaItem(mediaItem)
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause() {
        val controller = mediaController
        val current = _playbackState.value.currentStation
        if (controller == null) {
            selectAndPlay(current)
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.currentMediaItem == null) {
            playStationInternal(controller, current)
        } else {
            controller.play()
        }
    }

    fun stopPlayback() {
        mediaController?.stop()
        _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        _playbackState.update { it.copy(volume = clamped) }
    }

    fun updateTranslatedMetadataSubtitle(headline: String) {
        val clean = headline.trim().take(120)
        if (clean.isBlank()) return
        val controller = mediaController ?: return
        val current = controller.currentMediaItem ?: return
        val updatedMetadata = current.mediaMetadata.buildUpon()
            .setSubtitle(clean)
            .build()
        val updatedItem = current.buildUpon()
            .setMediaMetadata(updatedMetadata)
            .build()
        controller.replaceMediaItem(controller.currentMediaItemIndex, updatedItem)
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    fun release() {
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
    }
}
