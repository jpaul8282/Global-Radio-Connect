package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.RadioStation
import com.example.data.model.SavedTranslation
import com.example.data.model.TranslationResult
import com.example.data.model.WorldRadioCatalog
import com.example.media.PlaybackState
import com.example.ui.components.FoldablePostureInfo
import com.example.ui.components.SignalWaveformVisualizer
import com.example.ui.state.TranslationUiState
import com.example.ui.state.UiState
import java.util.Locale

@Composable
fun LiveTranslatorScreen(
    playbackState: PlaybackState,
    translationUiState: TranslationUiState,
    translationInput: String,
    targetLanguage: String,
    isFavorite: Boolean,
    savedTranslationsState: UiState<List<SavedTranslation>>,
    posture: FoldablePostureInfo,
    onTogglePlayPause: () -> Unit,
    onStopPlayback: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleFavorite: (RadioStation, Boolean) -> Unit,
    onTranslationInputChange: (String) -> Unit,
    onTranslate: (String?) -> Unit,
    onSelectTargetLanguage: (String) -> Unit,
    onSaveTranslation: (TranslationResult) -> Unit,
    onShareToChatbox: (TranslationResult) -> Unit,
    onDeleteSavedTranslation: (String) -> Unit,
    sleepTimerRemainingSeconds: Int? = null,
    onSetSleepTimer: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isListeningMic by remember { mutableStateOf(false) }
    var micStatusNote by remember { mutableStateOf<String?>(null) }
    var askedNotificationPermission by remember { mutableStateOf(false) }
    var historySearchQuery by remember { mutableStateOf("") }
    var historyLanguageFilter by remember { mutableStateOf("") }

    // Text-to-Speech engine for speaking translated broadcast aloud
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose { tts.shutdown() }
    }

    // SpeechRecognizer for live speaker capture -> AI translation
    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }
    DisposableEffect(speechRecognizer) {
        onDispose { speechRecognizer?.destroy() }
    }

    val startSpeechCapture: () -> Unit = remember(speechRecognizer, playbackState.currentStation) {
        {
            if (speechRecognizer == null) {
                micStatusNote = "On-device speech recognition is unavailable on this device. Type or paste text below."
            } else {
                micStatusNote = "Listening to speaker audio…"
                isListeningMic = true
                speechRecognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { isListeningMic = false }
                    override fun onError(error: Int) {
                        isListeningMic = false
                        micStatusNote = "Mic capture ended (code $error). Try again or translate live metadata."
                    }
                    override fun onResults(results: Bundle?) {
                        isListeningMic = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val captured = matches?.firstOrNull().orEmpty()
                        if (captured.isNotBlank()) {
                            micStatusNote = null
                            onTranslate(captured)
                        } else {
                            micStatusNote = "No speech detected. Try again closer to the speaker."
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!partial.isNullOrBlank()) {
                            onTranslationInputChange(partial)
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                speechRecognizer.startListening(intent)
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechCapture()
        } else {
            micStatusNote = context.getString(R.string.mic_permission_rationale)
        }
    }

    val onMicTap: () -> Unit = {
        if (isListeningMic) {
            speechRecognizer?.stopListening()
            isListeningMic = false
            micStatusNote = null
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startSpeechCapture()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val speakTranslation: (String, String) -> Unit = { text, langName ->
        if (ttsReady) {
            val code = WorldRadioCatalog.supportedTargetLanguages
                .firstOrNull { it.name.equals(langName, ignoreCase = true) }?.code ?: "en"
            tts.language = Locale.forLanguageTag(code)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wr_tts_${System.currentTimeMillis()}")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Playback proceeds regardless of notification permission decision */ }

    val handlePlayPauseTap: () -> Unit = {
        val startingPlayback = !playbackState.isPlaying
        if (startingPlayback && !askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotificationPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        onTogglePlayPause()
    }

    val savedList = (savedTranslationsState as? UiState.Success)?.data.orEmpty()
    val historyLanguages = remember(savedList) {
        savedList
            .flatMap { listOf(it.targetLanguage.trim(), it.sourceLanguage.trim()) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val filteredSavedList = remember(savedList, historySearchQuery, historyLanguageFilter) {
        val q = historySearchQuery.trim().lowercase()
        savedList.filter { item ->
            val matchesQuery = q.isBlank() ||
                item.translatedText.lowercase().contains(q) ||
                item.originalText.lowercase().contains(q) ||
                item.stationName.lowercase().contains(q)
            val matchesLang = historyLanguageFilter.isBlank() ||
                item.targetLanguage.equals(historyLanguageFilter, ignoreCase = true) ||
                item.sourceLanguage.equals(historyLanguageFilter, ignoreCase = true)
            matchesQuery && matchesLang
        }
    }

    when {
        // Foldable Tabletop Posture: Top half = Visual Tuner + Live Translation Result; Bottom half = Controls + Input Dock
        posture.isTabletop -> {
            Column(modifier = modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TunerDisplayCard(
                        playbackState = playbackState,
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onTranslateMetadata = { meta -> onTranslate(meta) }
                    )
                    TranslationOutputCard(
                        translationUiState = translationUiState,
                        onSave = onSaveTranslation,
                        onShareToChatbox = onShareToChatbox,
                        onSpeak = speakTranslation
                    )
                }

                // Hinge safe spacing
                Spacer(modifier = Modifier.height(posture.hingeThicknessDp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlaybackTransportPanel(
                        playbackState = playbackState,
                        sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                        onSetSleepTimer = onSetSleepTimer,
                        onTogglePlayPause = handlePlayPauseTap,
                        onStop = onStopPlayback,
                        onVolumeChange = onVolumeChange
                    )
                    TranslationControlsDeck(
                        translationInput = translationInput,
                        targetLanguage = targetLanguage,
                        isListeningMic = isListeningMic,
                        micStatusNote = micStatusNote,
                        onInputChange = onTranslationInputChange,
                        onSelectTargetLanguage = onSelectTargetLanguage,
                        onMicTap = onMicTap,
                        onTranslateClick = { onTranslate(null) }
                    )
                }
            }
        }

        // Foldable Book Posture or Expanded Screen: Left Pane = Tuner & Controls; Right Pane = AI Studio & Saved Log
        posture.isBookPosture || posture.isExpanded -> {
            Row(
                modifier = modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(posture.hingeThicknessDp.coerceAtLeast(16.dp))
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TunerDisplayCard(
                        playbackState = playbackState,
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onTranslateMetadata = { meta -> onTranslate(meta) }
                    )
                    PlaybackTransportPanel(
                        playbackState = playbackState,
                        sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                        onSetSleepTimer = onSetSleepTimer,
                        onTogglePlayPause = handlePlayPauseTap,
                        onStop = onStopPlayback,
                        onVolumeChange = onVolumeChange
                    )
                    TranslationControlsDeck(
                        translationInput = translationInput,
                        targetLanguage = targetLanguage,
                        isListeningMic = isListeningMic,
                        micStatusNote = micStatusNote,
                        onInputChange = onTranslationInputChange,
                        onSelectTargetLanguage = onSelectTargetLanguage,
                        onMicTap = onMicTap,
                        onTranslateClick = { onTranslate(null) }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "output_card") {
                        TranslationOutputCard(
                            translationUiState = translationUiState,
                            onSave = onSaveTranslation,
                            onShareToChatbox = onShareToChatbox,
                            onSpeak = speakTranslation
                        )
                    }
                    item(key = "history_header") {
                        Text(
                            text = "Saved Translation Log (${filteredSavedList.size}/${savedList.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    item(key = "history_filters") {
                        SavedHistoryFilterBar(
                            query = historySearchQuery,
                            selectedLanguage = historyLanguageFilter,
                            availableLanguages = historyLanguages,
                            onQueryChange = { historySearchQuery = it },
                            onSelectLanguage = { lang ->
                                historyLanguageFilter = if (historyLanguageFilter == lang) "" else lang
                            }
                        )
                    }
                    if (savedList.isEmpty()) {
                        item(key = "history_empty") {
                            Text(
                                text = "Translations you save appear here across all your devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (filteredSavedList.isEmpty()) {
                        item(key = "history_no_match") {
                            Text(
                                text = "No saved translations match your search or language filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(filteredSavedList, key = { it.id }) { saved ->
                            SavedTranslationCard(
                                item = saved,
                                onDelete = { onDeleteSavedTranslation(saved.id) }
                            )
                        }
                    }
                }
            }
        }

        // Standard Compact / Medium Single-Column Layout
        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "tuner_card") {
                    TunerDisplayCard(
                        playbackState = playbackState,
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        onTranslateMetadata = { meta -> onTranslate(meta) }
                    )
                }
                item(key = "transport") {
                    PlaybackTransportPanel(
                        playbackState = playbackState,
                        sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                        onSetSleepTimer = onSetSleepTimer,
                        onTogglePlayPause = handlePlayPauseTap,
                        onStop = onStopPlayback,
                        onVolumeChange = onVolumeChange
                    )
                }
                item(key = "controls_deck") {
                    TranslationControlsDeck(
                        translationInput = translationInput,
                        targetLanguage = targetLanguage,
                        isListeningMic = isListeningMic,
                        micStatusNote = micStatusNote,
                        onInputChange = onTranslationInputChange,
                        onSelectTargetLanguage = onSelectTargetLanguage,
                        onMicTap = onMicTap,
                        onTranslateClick = { onTranslate(null) }
                    )
                }
                item(key = "output") {
                    TranslationOutputCard(
                        translationUiState = translationUiState,
                        onSave = onSaveTranslation,
                        onShareToChatbox = onShareToChatbox,
                        onSpeak = speakTranslation
                    )
                }
                item(key = "saved_header") {
                    Text(
                        text = "Saved Translation Log (${filteredSavedList.size}/${savedList.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                item(key = "saved_filters") {
                    SavedHistoryFilterBar(
                        query = historySearchQuery,
                        selectedLanguage = historyLanguageFilter,
                        availableLanguages = historyLanguages,
                        onQueryChange = { historySearchQuery = it },
                        onSelectLanguage = { lang ->
                            historyLanguageFilter = if (historyLanguageFilter == lang) "" else lang
                        }
                    )
                }
                if (savedList.isEmpty()) {
                    item(key = "saved_empty") {
                        Text(
                            text = "Translations you save appear here across all your devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                } else if (filteredSavedList.isEmpty()) {
                    item(key = "saved_no_match") {
                        Text(
                            text = "No saved translations match your search or language filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                } else {
                    items(filteredSavedList, key = { it.id }) { saved ->
                        SavedTranslationCard(
                            item = saved,
                            onDelete = { onDeleteSavedTranslation(saved.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TunerDisplayCard(
    playbackState: PlaybackState,
    isFavorite: Boolean,
    onToggleFavorite: (RadioStation, Boolean) -> Unit,
    onTranslateMetadata: (String) -> Unit
) {
    val station = playbackState.currentStation
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (playbackState.isPlaying) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = when {
                                playbackState.isBuffering -> "TUNING…"
                                playbackState.isPlaying -> "ON AIR"
                                else -> "STANDBY"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (playbackState.isPlaying) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "HTTPS encrypted stream",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = station.frequencyLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { onToggleFavorite(station, isFavorite) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Bookmark station",
                        tint = if (isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = station.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${station.country} • Broadcast language: ${station.language}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))
            SignalWaveformVisualizer(
                isPlaying = playbackState.isPlaying,
                isBuffering = playbackState.isBuffering,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            )

            if (!playbackState.liveIcyMetadata.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = playbackState.liveIcyMetadata,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = { onTranslateMetadata(playbackState.liveIcyMetadata) }
                        ) {
                            Text("Translate")
                        }
                    }
                }
            }

            if (!playbackState.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = playbackState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackTransportPanel(
    playbackState: PlaybackState,
    sleepTimerRemainingSeconds: Int?,
    onSetSleepTimer: (Int?) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tuner_play_pause_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (playbackState.isPlaying) "Pause Radio" else "Tune Live")
                }

                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = "Stop radio")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Stream volume",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = playbackState.volume,
                    onValueChange = onVolumeChange,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = "Sleep timer",
                        tint = if (sleepTimerRemainingSeconds != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (sleepTimerRemainingSeconds != null) {
                            "SLEEP IN ${formatTimerCountdown(sleepTimerRemainingSeconds)}"
                        } else {
                            "SLEEP TIMER"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sleepTimerRemainingSeconds != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("sleep_timer_status")
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "sleep_off") {
                    FilterChip(
                        selected = sleepTimerRemainingSeconds == null,
                        onClick = { onSetSleepTimer(null) },
                        label = { Text("Off") },
                        modifier = Modifier.testTag("sleep_timer_chip_off")
                    )
                }
                items(listOf(15, 30, 60), key = { it }) { minutes ->
                    val isApproxSelected = sleepTimerRemainingSeconds != null &&
                        sleepTimerRemainingSeconds > (minutes - 15) * 60 &&
                        sleepTimerRemainingSeconds <= minutes * 60
                    FilterChip(
                        selected = isApproxSelected,
                        onClick = { onSetSleepTimer(minutes) },
                        label = { Text("${minutes}m") },
                        modifier = Modifier.testTag("sleep_timer_chip_${minutes}m")
                    )
                }
            }
        }
    }
}

private fun formatTimerCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}

@Composable
private fun TranslationControlsDeck(
    translationInput: String,
    targetLanguage: String,
    isListeningMic: Boolean,
    micStatusNote: String?,
    onInputChange: (String) -> Unit,
    onSelectTargetLanguage: (String) -> Unit,
    onMicTap: () -> Unit,
    onTranslateClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "TRANSLATE INTO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WorldRadioCatalog.supportedTargetLanguages, key = { it.code }) { option ->
                    FilterChip(
                        selected = targetLanguage.equals(option.name, ignoreCase = true),
                        onClick = { onSelectTargetLanguage(option.name) },
                        label = { Text(option.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = translationInput,
                onValueChange = onInputChange,
                label = { Text("Broadcast phrase or transcript") },
                placeholder = { Text(stringResource(R.string.translate_input_hint)) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("translation_phrase_input")
            )

            if (!micStatusNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = micStatusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onMicTap,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mic_listen_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = "Listen & Translate",
                        tint = if (isListeningMic) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isListeningMic) "Listening…" else "Listen")
                }

                Button(
                    onClick = onTranslateClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("translate_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Translate, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Translate Live")
                }
            }
        }
    }
}

@Composable
private fun TranslationOutputCard(
    translationUiState: TranslationUiState,
    onSave: (TranslationResult) -> Unit,
    onShareToChatbox: (TranslationResult) -> Unit,
    onSpeak: (String, String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("translation_output_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE AI TRANSLATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Gemini 4 Hydrogen",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            when (translationUiState) {
                is TranslationUiState.Idle -> {
                    Text(
                        text = "Tap Translate Live or Listen to decode the active radio broadcast in real time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is TranslationUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Translating broadcast stream…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is TranslationUiState.Streaming -> {
                    Text(
                        text = translationUiState.partialText,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                is TranslationUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = translationUiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is TranslationUiState.Success -> {
                    val result = translationUiState.result
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${result.sourceLanguage} → ${result.targetLanguage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = result.translatedText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (result.pronunciationGuide.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Pronunciation: ${result.pronunciationGuide}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (result.culturalNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = result.culturalNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSpeak(result.translatedText, result.targetLanguage) },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = "Speak translation", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Speak")
                        }
                        OutlinedButton(
                            onClick = { onSave(result) },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save translation", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save")
                        }
                        Button(
                            onClick = { onShareToChatbox(result) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Forum, contentDescription = "Share to chatbox", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedHistoryFilterBar(
    query: String,
    selectedLanguage: String,
    availableLanguages: List<String>,
    onQueryChange: (String) -> Unit,
    onSelectLanguage: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search saved phrases or stations…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search history") },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )
        if (availableLanguages.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "lang_all") {
                    FilterChip(
                        selected = selectedLanguage.isBlank(),
                        onClick = { if (selectedLanguage.isNotBlank()) onSelectLanguage(selectedLanguage) },
                        label = { Text("All Languages") },
                        modifier = Modifier.testTag("history_filter_all")
                    )
                }
                items(availableLanguages, key = { it }) { lang ->
                    FilterChip(
                        selected = selectedLanguage.equals(lang, ignoreCase = true),
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang) },
                        modifier = Modifier.testTag("history_filter_$lang")
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedTranslationCard(
    item: SavedTranslation,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.stationName} • ${item.sourceLanguage} → ${item.targetLanguage}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.translatedText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.originalText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete saved translation",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
