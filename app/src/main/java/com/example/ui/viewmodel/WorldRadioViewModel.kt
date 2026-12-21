package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConnectivityMonitor
import com.example.data.local.SubtitlePreferences
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.WidgetSnapshot
import com.example.data.model.ChannelMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.FavoriteStation
import com.example.data.model.RadioStation
import com.example.data.model.SavedTranslation
import com.example.data.model.StreamQuality
import com.example.data.model.TranslationResult
import com.example.data.model.UserProfile
import com.example.data.model.WorldRadioCatalog
import com.example.data.remote.StationHealthRecord
import com.example.data.remote.StreamHealthChecker
import com.example.data.remote.StreamHealthStatus
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.RadioRepository
import com.example.data.repository.TranslationAiRepository
import com.example.media.PlaybackState
import com.example.media.RadioPlayerController
import com.example.security.UrlValidator
import com.example.ui.components.LiveSubtitleState
import com.example.ui.state.AiHostUiState
import com.example.ui.state.TranslationUiState
import com.example.ui.state.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "WorldRadioVM"

data class AiHostEntry(
    val id: Long,
    val question: String,
    val answer: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorldRadioViewModel(
    private val currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    private val firestoreRepository: FirestoreRepository,
    private val radioRepository: RadioRepository,
    private val aiRepository: TranslationAiRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val playerController: RadioPlayerController,
    private val streamHealthChecker: StreamHealthChecker = StreamHealthChecker(),
    private val connectivityMonitor: ConnectivityMonitor? = null,
    private val onWidgetUpdated: (() -> Unit)? = null
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    private val _stationsState = MutableStateFlow<UiState<List<RadioStation>>>(UiState.Loading)
    val stationsState: StateFlow<UiState<List<RadioStation>>> = _stationsState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedLanguageFilter = MutableStateFlow("")
    val selectedLanguageFilter: StateFlow<String> = _selectedLanguageFilter.asStateFlow()

    private val _translationUiState = MutableStateFlow<TranslationUiState>(TranslationUiState.Idle)
    val translationUiState: StateFlow<TranslationUiState> = _translationUiState.asStateFlow()

    private val _translationInput = MutableStateFlow(
        WorldRadioCatalog.builtInChannels.first().sampleBroadcastLine
    )
    val translationInput: StateFlow<String> = _translationInput.asStateFlow()

    private val _aiHostUiState = MutableStateFlow<AiHostUiState>(AiHostUiState.Idle)
    val aiHostUiState: StateFlow<AiHostUiState> = _aiHostUiState.asStateFlow()

    private val _aiHostHistory = MutableStateFlow<List<AiHostEntry>>(emptyList())
    val aiHostHistory: StateFlow<List<AiHostEntry>> = _aiHostHistory.asStateFlow()

    private val _messageTranslations = MutableStateFlow<Map<String, String>>(emptyMap())
    val messageTranslations: StateFlow<Map<String, String>> = _messageTranslations.asStateFlow()

    private val _translatingMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val translatingMessageIds: StateFlow<Set<String>> = _translatingMessageIds.asStateFlow()

    private val _selectedChatChannel = MutableStateFlow<RadioStation?>(null)
    val selectedChatChannel: StateFlow<RadioStation?> = _selectedChatChannel.asStateFlow()

    val effectiveChatChannel: StateFlow<RadioStation> =
        combine(_selectedChatChannel, playbackState) { overrideStation, playback ->
            overrideStation ?: playback.currentStation
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = playbackState.value.currentStation
        )

    private val _sleepTimerRemainingSeconds = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSeconds: StateFlow<Int?> = _sleepTimerRemainingSeconds.asStateFlow()

    private val _stationHealthMap = MutableStateFlow<Map<String, StationHealthRecord>>(emptyMap())
    val stationHealthMap: StateFlow<Map<String, StationHealthRecord>> = _stationHealthMap.asStateFlow()

    private val _isOnline = MutableStateFlow(connectivityMonitor?.isCurrentlyOnline() ?: true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isShowingCachedData = MutableStateFlow(false)
    val isShowingCachedData: StateFlow<Boolean> = _isShowingCachedData.asStateFlow()

    private val _fallbackSuggestion = MutableStateFlow<RadioStation?>(null)
    val fallbackSuggestion: StateFlow<RadioStation?> = _fallbackSuggestion.asStateFlow()

    private val _subtitleState = MutableStateFlow(LiveSubtitleState())
    val subtitleState: StateFlow<LiveSubtitleState> = _subtitleState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var translationJob: Job? = null
    private var secondarySubtitleJob: Job? = null
    private var aiHostJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var reconnectJob: Job? = null
    private var healthProbeJob: Job? = null
    private var lastAutoTranslatedKey: Pair<String, String>? = null
    private var pendingRestoreStationId: String? = null
    private var reconnectAttempts = 0

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        firestoreRepository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val favoritesState: StateFlow<UiState<List<FavoriteStation>>> =
        firestoreRepository.observeFavorites(currentUserId)
            .map<List<FavoriteStation>, UiState<List<FavoriteStation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing favorites", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load favorites"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val savedTranslationsState: StateFlow<UiState<List<SavedTranslation>>> =
        firestoreRepository.observeTranslations(currentUserId)
            .map<List<SavedTranslation>, UiState<List<SavedTranslation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved translations", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load translation log"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val customAvatarPath: StateFlow<String?> =
        preferencesDataStore.observeCustomAvatarPath(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    val activeChannelMessagesState: StateFlow<UiState<List<ChannelMessage>>> =
        effectiveChatChannel
            .map { UrlValidator.sanitizeId(it.id) }
            .distinctUntilChanged()
            .flatMapLatest { channelId ->
                firestoreRepository.observeChannelMessages(channelId)
                    .map<List<ChannelMessage>, UiState<List<ChannelMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing chat messages", rootError)
                        emit(UiState.Error(rootError.message ?: "Failed to load chatbox"))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val activeStreamQuality: StateFlow<StreamQuality> =
        userProfileState
            .map { state ->
                val raw = (state as? UiState.Success)?.data?.streamQuality
                StreamQuality.fromWire(raw)
            }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = StreamQuality.HIGH
            )

    init {
        playerController.connect()
        viewModelScope.launch {
            firestoreRepository.ensureUserProfile(
                uid = currentUserId,
                defaultName = userDisplayName,
                defaultEmail = userEmail
            )
        }
        viewModelScope.launch {
            restoreLastTunedStation()
        }
        viewModelScope.launch {
            observeIcyMetadataForAutoTranslate()
        }
        viewModelScope.launch {
            activeStreamQuality.collect { quality ->
                val current = _stationsState.value
                if (current is UiState.Success) {
                    _stationsState.value = UiState.Success(
                        RadioRepository.applyStreamQualityOrdering(current.data, quality)
                    )
                }
            }
        }
        viewModelScope.launch {
            preferencesDataStore.observeSubtitlePreferences(currentUserId).collect { prefs ->
                _subtitleState.value = _subtitleState.value.copy(
                    preferences = prefs,
                    primaryLanguage = currentTargetLanguage()
                )
            }
        }
        viewModelScope.launch {
            connectivityMonitor?.observeOnlineStatus()?.collect { online ->
                val wasOffline = !_isOnline.value
                _isOnline.value = online
                if (!online) {
                    _events.tryEmit("Offline — showing cached stations and history")
                } else if (wasOffline) {
                    _events.tryEmit("Back online — refreshing live channels")
                    loadStations()
                }
            }
        }
        viewModelScope.launch {
            playbackState
                .map { Triple(it.currentStation.id, it.isPlaying, it.errorMessage) }
                .distinctUntilChanged()
                .collect { (_, isPlaying, errorMessage) ->
                    if (isPlaying) {
                        reconnectAttempts = 0
                        reconnectJob?.cancel()
                        _fallbackSuggestion.value = null
                    }
                    syncWidgetSnapshot(
                        subtitleLine = _subtitleState.value.primaryText
                            .ifBlank { playbackState.value.liveIcyMetadata.orEmpty() }
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        handleStreamPlaybackFailure()
                    }
                }
        }
        loadStations()
    }

    private suspend fun restoreLastTunedStation() {
        val lastId = try {
            preferencesDataStore.observeLastStationId(currentUserId).first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not read last station preference", e)
            null
        } ?: return

        val builtInMatch = WorldRadioCatalog.builtInChannels.firstOrNull { it.id == lastId }
        if (builtInMatch != null) {
            playerController.selectWithoutPlaying(builtInMatch)
            _translationInput.value = builtInMatch.sampleBroadcastLine
            pendingRestoreStationId = null
        } else {
            pendingRestoreStationId = lastId
        }
    }

    private suspend fun observeIcyMetadataForAutoTranslate() {
        playbackState
            .map { it.currentStation.id to it.liveIcyMetadata?.trim().orEmpty() }
            .distinctUntilChanged()
            .collect { (stationId, metadata) ->
                if (metadata.isBlank()) return@collect
                val key = stationId to metadata
                if (key == lastAutoTranslatedKey) return@collect
                val profile = (userProfileState.value as? UiState.Success)?.data
                val shouldAutoTranslate = profile?.autoTranslate ?: true
                if (!shouldAutoTranslate) return@collect
                lastAutoTranslatedKey = key
                translateCurrentInput(overrideText = metadata)
                _events.tryEmit("Auto-translated live broadcast metadata")
            }
    }

    fun loadStations(
        query: String = _searchQuery.value,
        languageFilter: String = _selectedLanguageFilter.value
    ) {
        viewModelScope.launch {
            _stationsState.value = UiState.Loading
            if (!_isOnline.value) {
                val cached = preferencesDataStore.observeCachedStations().first()
                    .ifEmpty { WorldRadioCatalog.builtInChannels }
                _isShowingCachedData.value = true
                _stationsState.value = UiState.Success(
                    RadioRepository.applyStreamQualityOrdering(cached, activeStreamQuality.value)
                )
                return@launch
            }

            radioRepository.fetchStations(
                query = query,
                languageFilter = languageFilter,
                streamQuality = activeStreamQuality.value
            )
                .onSuccess { stations ->
                    _isShowingCachedData.value = false
                    _stationsState.value = UiState.Success(stations)
                    preferencesDataStore.cacheStationsForOffline(stations)
                    probeVisibleStations(stations)
                    val restoreId = pendingRestoreStationId
                    if (restoreId != null) {
                        val match = stations.firstOrNull { it.id == restoreId }
                        if (match != null && !playbackState.value.isPlaying) {
                            playerController.selectWithoutPlaying(match)
                            _translationInput.value = match.sampleBroadcastLine
                        }
                        pendingRestoreStationId = null
                    }
                }
                .onFailure { error ->
                    val cached = preferencesDataStore.observeCachedStations().first()
                    if (cached.isNotEmpty()) {
                        _isShowingCachedData.value = true
                        _stationsState.value = UiState.Success(
                            RadioRepository.applyStreamQualityOrdering(cached, activeStreamQuality.value)
                        )
                        _events.tryEmit("Discovery unreachable — showing cached stations")
                    } else {
                        _stationsState.value = UiState.Error(
                            error.localizedMessage ?: "Failed to fetch live stations."
                        )
                    }
                }
        }
    }

    fun refreshStreamHealth() {
        val current = (_stationsState.value as? UiState.Success)?.data ?: return
        probeVisibleStations(current, forceRefresh = true)
    }

    private fun probeVisibleStations(stations: List<RadioStation>, forceRefresh: Boolean = false) {
        healthProbeJob?.cancel()
        healthProbeJob = viewModelScope.launch {
            val snapshot = streamHealthChecker.probeStations(stations, forceRefresh = forceRefresh)
            _stationHealthMap.value = snapshot
        }
    }

    private fun handleStreamPlaybackFailure() {
        val failed = playbackState.value.currentStation
        val updatedHealth = _stationHealthMap.value.toMutableMap()
        updatedHealth[failed.id] = StationHealthRecord(
            stationId = failed.id,
            status = StreamHealthStatus.OFFLINE
        )
        _stationHealthMap.value = updatedHealth

        val candidates = (_stationsState.value as? UiState.Success)?.data
            ?.ifEmpty { WorldRadioCatalog.builtInChannels }
            ?: WorldRadioCatalog.builtInChannels
        _fallbackSuggestion.value = StreamHealthChecker.pickFallbackStation(
            failedStation = failed,
            candidates = candidates,
            healthMap = updatedHealth
        )

        if (!_isOnline.value || reconnectAttempts >= StreamHealthChecker.MAX_RECONNECT_ATTEMPTS) {
            return
        }
        reconnectAttempts += 1
        val delayMs = StreamHealthChecker.computeReconnectDelayMs(reconnectAttempts)
        reconnectJob?.cancel()
        reconnectJob = viewModelScope.launch {
            _events.tryEmit("Stream interrupted — retrying in ${delayMs / 1000}s (attempt $reconnectAttempts)")
            delay(delayMs)
            if (_isOnline.value && !playbackState.value.isPlaying) {
                playerController.selectAndPlay(failed)
            }
        }
    }

    fun switchToFallbackStation() {
        val target = _fallbackSuggestion.value ?: return
        _fallbackSuggestion.value = null
        playStation(target)
        _events.tryEmit("Switched to healthy backup: ${target.name}")
    }

    fun dismissFallbackSuggestion() {
        _fallbackSuggestion.value = null
    }

    fun saveSubtitlePreferences(preferences: SubtitlePreferences) {
        viewModelScope.launch {
            preferencesDataStore.saveSubtitlePreferences(currentUserId, preferences)
            _subtitleState.value = _subtitleState.value.copy(
                preferences = preferences,
                primaryLanguage = currentTargetLanguage(),
                secondaryText = if (preferences.secondaryLanguage.isBlank()) "" else _subtitleState.value.secondaryText
            )
            if (preferences.enabled && preferences.secondaryLanguage.isNotBlank()) {
                val source = _translationInput.value.trim()
                if (source.isNotBlank()) {
                    translateSecondarySubtitle(source, preferences.secondaryLanguage, playbackState.value.currentStation)
                }
            }
        }
    }

    fun toggleSubtitleOverlay() {
        val current = _subtitleState.value.preferences
        saveSubtitlePreferences(current.copy(enabled = !current.enabled))
    }

    private fun translateSecondarySubtitle(
        sourceText: String,
        secondaryLanguage: String,
        station: RadioStation
    ) {
        secondarySubtitleJob?.cancel()
        secondarySubtitleJob = viewModelScope.launch {
            aiRepository.translateStructured(sourceText, secondaryLanguage, station)
                .onSuccess { res ->
                    _subtitleState.value = _subtitleState.value.copy(secondaryText = res.translatedText)
                }
                .onFailure { err ->
                    Log.w(TAG, "Secondary subtitle failed for $secondaryLanguage", err)
                }
        }
    }

    private fun syncWidgetSnapshot(subtitleLine: String) {
        val playback = playbackState.value
        val station = playback.currentStation
        val health = _stationHealthMap.value[station.id]?.status ?: StreamHealthStatus.UNKNOWN
        val label = when {
            playback.isPlaying -> "ON AIR"
            health == StreamHealthStatus.OFFLINE -> "OFFLINE"
            !_isOnline.value -> "OFFLINE"
            else -> "STANDBY"
        }
        viewModelScope.launch {
            preferencesDataStore.saveWidgetSnapshot(
                WidgetSnapshot(
                    stationId = station.id,
                    stationName = station.name,
                    stationMeta = "${station.country} • ${station.language}",
                    subtitleLine = subtitleLine,
                    isPlaying = playback.isPlaying,
                    healthLabel = label
                )
            )
            onWidgetUpdated?.invoke()
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun submitSearch() {
        loadStations(_searchQuery.value, _selectedLanguageFilter.value)
    }

    fun selectLanguageFilter(language: String) {
        val next = if (_selectedLanguageFilter.value == language) "" else language
        _selectedLanguageFilter.value = next
        loadStations(_searchQuery.value, next)
    }

    fun playStation(station: RadioStation) {
        pendingRestoreStationId = null
        playerController.selectAndPlay(station)
        _translationInput.value = station.sampleBroadcastLine
        viewModelScope.launch {
            preferencesDataStore.saveLastStationId(currentUserId, station.id)
        }
    }

    fun togglePlayPause() {
        playerController.togglePlayPause()
    }

    fun stopPlayback() {
        cancelSleepTimer()
        playerController.stopPlayback()
    }

    fun setSleepTimer(minutes: Int?) {
        cancelSleepTimer()
        if (minutes == null || minutes <= 0) {
            _events.tryEmit("Sleep timer turned off")
            return
        }
        val totalSeconds = minutes * 60
        _sleepTimerRemainingSeconds.value = totalSeconds
        _events.tryEmit("Sleep timer set for $minutes min")
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _sleepTimerRemainingSeconds.value = remaining
            }
            _sleepTimerRemainingSeconds.value = null
            playerController.stopPlayback()
            _events.tryEmit("Sleep timer ended — radio paused")
        }
    }

    private fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerRemainingSeconds.value = null
    }

    fun selectChatChannel(station: RadioStation?) {
        _selectedChatChannel.value = station
    }

    fun setVolume(volume: Float) {
        playerController.setVolume(volume)
    }

    fun clearPlaybackError() {
        playerController.clearError()
    }

    fun updateTranslationInput(text: String) {
        _translationInput.value = text
    }

    fun translateCurrentInput(overrideText: String? = null) {
        val input = (overrideText ?: _translationInput.value).trim()
        if (input.isBlank()) {
            _translationUiState.value = TranslationUiState.Error(
                "Enter, paste, or speak a broadcast phrase first."
            )
            return
        }
        if (overrideText != null) {
            _translationInput.value = input
        }
        val targetLang = currentTargetLanguage()
        val station = playbackState.value.currentStation

        translationJob?.cancel()
        translationJob = viewModelScope.launch {
            _translationUiState.value = TranslationUiState.Loading
            _subtitleState.value = _subtitleState.value.copy(
                primaryLanguage = targetLang,
                isTranslating = true,
                errorMessage = null
            )
            val secondaryLang = _subtitleState.value.preferences.secondaryLanguage
            if (_subtitleState.value.preferences.enabled &&
                secondaryLang.isNotBlank() &&
                !secondaryLang.equals(targetLang, ignoreCase = true)
            ) {
                translateSecondarySubtitle(input, secondaryLang, station)
            }
            try {
                // Phase 1: stream quick preview for sub-2s TTFT
                aiRepository.streamQuickTranslation(input, targetLang, station)
                    .collect { partial ->
                        _translationUiState.value = TranslationUiState.Streaming(partial)
                        _subtitleState.value = _subtitleState.value.copy(
                            primaryLanguage = targetLang,
                            primaryText = partial,
                            isTranslating = true,
                            errorMessage = null
                        )
                    }

                // Phase 2: resolve structured result (detected language + cultural note + pronunciation)
                aiRepository.translateStructured(input, targetLang, station)
                    .onSuccess { result ->
                        _translationUiState.value = TranslationUiState.Success(result)
                        _subtitleState.value = _subtitleState.value.copy(
                            primaryLanguage = result.targetLanguage,
                            primaryText = result.translatedText,
                            isTranslating = false,
                            errorMessage = null
                        )
                        playerController.updateTranslatedMetadataSubtitle(result.translatedText)
                        syncWidgetSnapshot(result.translatedText)
                    }
                    .onFailure { error ->
                        val fallbackText = (_translationUiState.value as? TranslationUiState.Streaming)?.partialText
                        if (!fallbackText.isNullOrBlank()) {
                            _translationUiState.value = TranslationUiState.Success(
                                TranslationResult(
                                    sourceLanguage = station.language,
                                    targetLanguage = targetLang,
                                    originalText = input,
                                    translatedText = fallbackText,
                                    culturalNote = "",
                                    pronunciationGuide = ""
                                )
                            )
                            _subtitleState.value = _subtitleState.value.copy(
                                primaryText = fallbackText,
                                isTranslating = false,
                                errorMessage = null
                            )
                            playerController.updateTranslatedMetadataSubtitle(fallbackText)
                            syncWidgetSnapshot(fallbackText)
                        } else {
                            val msg = error.localizedMessage ?: "Translation failed."
                            _translationUiState.value = TranslationUiState.Error(msg)
                            _subtitleState.value = _subtitleState.value.copy(
                                isTranslating = false,
                                errorMessage = msg
                            )
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Real-time translation error", e)
                val msg = e.localizedMessage ?: "Real-time translation failed."
                _translationUiState.value = TranslationUiState.Error(msg)
                _subtitleState.value = _subtitleState.value.copy(
                    isTranslating = false,
                    errorMessage = msg
                )
            }
        }
    }

    fun saveTranslationResult(result: TranslationResult) {
        viewModelScope.launch {
            val station = playbackState.value.currentStation
            firestoreRepository.saveTranslation(currentUserId, station, result)
                .onSuccess { _events.tryEmit("Saved translation to your cloud log") }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Could not save translation")
                }
        }
    }

    fun deleteSavedTranslation(translationId: String) {
        viewModelScope.launch {
            firestoreRepository.deleteTranslation(currentUserId, translationId)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Could not delete translation")
                }
        }
    }

    fun shareTranslationToChatbox(result: TranslationResult) {
        viewModelScope.launch {
            val station = playbackState.value.currentStation
            val profile = (userProfileState.value as? UiState.Success)?.data
            firestoreRepository.sendChannelMessage(
                rawChannelId = station.id,
                stationName = station.name,
                authorName = profile?.displayName ?: "World Listener",
                authorAvatarId = profile?.avatarId ?: "globe_neon",
                text = result.originalText,
                messageType = ChatMessageType.TRANSLATION_SHARE,
                translatedText = result.translatedText,
                targetLanguage = result.targetLanguage
            ).onSuccess {
                _events.tryEmit("Shared translation to ${station.name} chatbox")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to share to chatbox")
            }
        }
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val station = effectiveChatChannel.value
            val profile = (userProfileState.value as? UiState.Success)?.data
            firestoreRepository.sendChannelMessage(
                rawChannelId = station.id,
                stationName = station.name,
                authorName = profile?.displayName ?: "World Listener",
                authorAvatarId = profile?.avatarId ?: "globe_neon",
                text = clean,
                messageType = ChatMessageType.TEXT
            ).onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to send message")
            }
        }
    }

    fun editChatMessage(messageId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isBlank()) {
            _events.tryEmit("Message cannot be empty")
            return
        }
        viewModelScope.launch {
            val station = effectiveChatChannel.value
            firestoreRepository.updateChannelMessage(station.id, messageId, clean)
                .onSuccess { _events.tryEmit("Message updated") }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to edit message")
                }
        }
    }

    fun deleteChatMessage(messageId: String) {
        viewModelScope.launch {
            val station = effectiveChatChannel.value
            firestoreRepository.deleteChannelMessage(station.id, messageId)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to delete message")
                }
        }
    }

    fun translateChatMessageInline(message: ChannelMessage) {
        if (_translatingMessageIds.value.contains(message.id)) return
        val targetLang = currentTargetLanguage()
        viewModelScope.launch {
            _translatingMessageIds.value = _translatingMessageIds.value + message.id
            aiRepository.translateStructured(
                text = message.text,
                targetLanguage = targetLang,
                station = effectiveChatChannel.value
            ).onSuccess { res ->
                _messageTranslations.value = _messageTranslations.value + (message.id to "${res.translatedText} ($targetLang)")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not translate message")
            }
            _translatingMessageIds.value = _translatingMessageIds.value - message.id
        }
    }

    fun askAiHost(question: String) {
        val clean = question.trim()
        if (clean.isBlank()) return
        val station = playbackState.value.currentStation
        val targetLang = currentTargetLanguage()

        aiHostJob?.cancel()
        aiHostJob = viewModelScope.launch {
            _aiHostUiState.value = AiHostUiState.Loading
            var finalReply = ""
            try {
                aiRepository.askRadioHostStream(clean, station, targetLang)
                    .collect { partial ->
                        finalReply = partial
                        _aiHostUiState.value = AiHostUiState.Streaming(clean, partial)
                    }
                _aiHostUiState.value = AiHostUiState.Success(clean, finalReply)
                _aiHostHistory.value = _aiHostHistory.value + AiHostEntry(
                    id = System.currentTimeMillis(),
                    question = clean,
                    answer = finalReply
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Radio Host failed", e)
                _aiHostUiState.value = AiHostUiState.Error(
                    e.localizedMessage ?: "AI Host unavailable right now."
                )
            }
        }
    }

    fun toggleFavorite(station: RadioStation, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            firestoreRepository.toggleFavorite(currentUserId, station, currentlyFavorite)
                .onSuccess {
                    _events.tryEmit(
                        if (currentlyFavorite) "Removed ${station.name} from favorites"
                        else "Bookmarked ${station.name}"
                    )
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Could not update favorite")
                }
        }
    }

    fun updateAccountSettings(
        displayName: String,
        bio: String,
        avatarId: String,
        targetLanguage: String,
        autoTranslate: Boolean,
        streamQuality: StreamQuality
    ) {
        viewModelScope.launch {
            firestoreRepository.updateUserProfile(
                uid = currentUserId,
                displayName = displayName,
                bio = bio,
                avatarId = avatarId,
                targetLanguage = targetLanguage,
                autoTranslate = autoTranslate,
                streamQuality = streamQuality
            ).onSuccess {
                _events.tryEmit("Account profile & preferences saved")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to update account")
            }
        }
    }

    fun savePickedAvatarPhoto(uri: Uri) {
        viewModelScope.launch {
            preferencesDataStore.savePickedAvatar(currentUserId, uri)
                .onSuccess {
                    val profile = (userProfileState.value as? UiState.Success)?.data
                    if (profile != null) {
                        firestoreRepository.updateUserProfile(
                            uid = currentUserId,
                            displayName = profile.displayName,
                            bio = profile.bio.orEmpty(),
                            avatarId = "custom_photo",
                            targetLanguage = profile.targetLanguage,
                            autoTranslate = profile.autoTranslate,
                            streamQuality = StreamQuality.fromWire(profile.streamQuality)
                        )
                    }
                    _events.tryEmit("Custom avatar updated via Android Photo Picker")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Could not save avatar image")
                }
        }
    }

    fun clearCustomAvatar() {
        viewModelScope.launch {
            preferencesDataStore.clearCustomAvatar(currentUserId)
            val profile = (userProfileState.value as? UiState.Success)?.data
            if (profile != null && profile.avatarId == "custom_photo") {
                firestoreRepository.updateUserProfile(
                    uid = currentUserId,
                    displayName = profile.displayName,
                    bio = profile.bio.orEmpty(),
                    avatarId = "globe_neon",
                    targetLanguage = profile.targetLanguage,
                    autoTranslate = profile.autoTranslate,
                    streamQuality = StreamQuality.fromWire(profile.streamQuality)
                )
            }
        }
    }

    fun setQuickTargetLanguage(language: String) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: return
        updateAccountSettings(
            displayName = profile.displayName,
            bio = profile.bio.orEmpty(),
            avatarId = profile.avatarId,
            targetLanguage = language,
            autoTranslate = profile.autoTranslate,
            streamQuality = StreamQuality.fromWire(profile.streamQuality)
        )
    }

    private fun currentTargetLanguage(): String {
        val profile = (userProfileState.value as? UiState.Success)?.data
        return profile?.targetLanguage?.takeIf { it.isNotBlank() } ?: "English"
    }

    override fun onCleared() {
        super.onCleared()
        cancelSleepTimer()
        reconnectJob?.cancel()
        healthProbeJob?.cancel()
        secondarySubtitleJob?.cancel()
        playerController.release()
    }
}
