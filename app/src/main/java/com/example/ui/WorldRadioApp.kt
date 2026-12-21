package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.ConnectivityMonitor
import com.example.data.local.UserPreferencesDataStore
import com.example.data.remote.StreamHealthChecker
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.RadioRepository
import com.example.data.repository.TranslationAiRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutUser
import com.example.media.RadioPlayerController
import com.example.ui.components.FloatingSubtitleOverlayBar
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PipSubtitleSurface
import com.example.ui.components.SsfDocumentationDialog
import com.example.ui.components.SubtitleSettingsDialog
import com.example.ui.components.rememberFoldablePosture
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatboxScreen
import com.example.ui.screens.DiscoverStationsScreen
import com.example.ui.screens.LiveTranslatorScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.state.UiState
import com.example.ui.viewmodel.WorldRadioViewModel
import com.example.widget.WorldRadioWidgetProvider
import androidx.compose.material3.TextButton
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class WorldRadioDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DISCOVER("discover", R.string.nav_discover, Icons.Filled.Radio, Icons.Outlined.Radio, "nav_discover"),
    TRANSLATE("translate", R.string.nav_translate, Icons.Filled.Translate, Icons.Outlined.Translate, "nav_translate"),
    CHATBOX("chatbox", R.string.nav_chatbox, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_chatbox"),
    PROFILE("profile", R.string.nav_profile, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, "nav_profile")
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    isInPipMode: Boolean = false,
    onEnterPipSubtitleMode: () -> Unit = {}
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener drives recomposition */ })
    } else {
        key(user.uid) {
            AuthenticatedWorldRadioShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "World Listener",
                userEmail = user.email,
                isInPipMode = isInPipMode,
                onEnterPipSubtitleMode = onEnterPipSubtitleMode
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedWorldRadioShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    isInPipMode: Boolean,
    onEnterPipSubtitleMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: WorldRadioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                WorldRadioViewModel(
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    firestoreRepository = FirestoreRepository(db),
                    radioRepository = RadioRepository(),
                    aiRepository = TranslationAiRepository(),
                    preferencesDataStore = UserPreferencesDataStore(app),
                    playerController = RadioPlayerController(app),
                    streamHealthChecker = StreamHealthChecker(),
                    connectivityMonitor = ConnectivityMonitor(app),
                    onWidgetUpdated = { WorldRadioWidgetProvider.refreshAllWidgets(app) }
                )
            }
        }
    )

    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val stationsState by viewModel.stationsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguageFilter.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val savedTranslationsState by viewModel.savedTranslationsState.collectAsStateWithLifecycle()
    val customAvatarPath by viewModel.customAvatarPath.collectAsStateWithLifecycle()
    val translationUiState by viewModel.translationUiState.collectAsStateWithLifecycle()
    val translationInput by viewModel.translationInput.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeChannelMessagesState.collectAsStateWithLifecycle()
    val messageTranslations by viewModel.messageTranslations.collectAsStateWithLifecycle()
    val translatingMessageIds by viewModel.translatingMessageIds.collectAsStateWithLifecycle()
    val aiHostUiState by viewModel.aiHostUiState.collectAsStateWithLifecycle()
    val aiHostHistory by viewModel.aiHostHistory.collectAsStateWithLifecycle()
    val activeStreamQuality by viewModel.activeStreamQuality.collectAsStateWithLifecycle()
    val sleepTimerRemainingSeconds by viewModel.sleepTimerRemainingSeconds.collectAsStateWithLifecycle()
    val selectedChatChannel by viewModel.selectedChatChannel.collectAsStateWithLifecycle()
    val effectiveChatChannel by viewModel.effectiveChatChannel.collectAsStateWithLifecycle()
    val stationHealthMap by viewModel.stationHealthMap.collectAsStateWithLifecycle()
    val isShowingCachedData by viewModel.isShowingCachedData.collectAsStateWithLifecycle()
    val fallbackSuggestion by viewModel.fallbackSuggestion.collectAsStateWithLifecycle()
    val subtitleState by viewModel.subtitleState.collectAsStateWithLifecycle()

    val posture = rememberFoldablePosture()
    val navController = rememberNavController()
    var currentDestination by rememberSaveable { mutableStateOf(WorldRadioDestination.DISCOVER) }
    var showSsfDialog by remember { mutableStateOf(false) }
    var showSubtitleSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (isInPipMode) {
        PipSubtitleSurface(
            stationName = playbackState.currentStation.name,
            isPlaying = playbackState.isPlaying,
            subtitleState = subtitleState
        )
        return
    }

    if (showSsfDialog) {
        SsfDocumentationDialog(onDismiss = { showSsfDialog = false })
    }

    if (showSubtitleSettings) {
        SubtitleSettingsDialog(
            currentPrefs = subtitleState.preferences,
            primaryLanguage = subtitleState.primaryLanguage,
            onSave = viewModel::saveSubtitlePreferences,
            onDismiss = { showSubtitleSettings = false }
        )
    }

    val navigateTo: (WorldRadioDestination) -> Unit = { dest ->
        currentDestination = dest
        navController.navigate(dest.route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val targetLang = (profileState as? UiState.Success)?.data?.targetLanguage ?: "English"
    val favoriteStations = ((favoritesState as? UiState.Success)?.data.orEmpty()).map { it.toRadioStation() }
    val favoriteIds = favoriteStations.map { it.id }.toSet()

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            WorldRadioDestination.entries.forEach { dest ->
                val selected = currentDestination == dest
                item(
                    selected = selected,
                    onClick = { navigateTo(dest) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(dest.labelRes)
                        )
                    },
                    label = { Text(stringResource(dest.labelRes)) },
                    modifier = Modifier.testTag(dest.testTag)
                )
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (posture.isTabletop || posture.isBookPosture) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = if (posture.isTabletop) "TABLETOP" else "BOOK",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = viewModel::toggleSubtitleOverlay,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_subtitle_toggle")
                        ) {
                            Icon(
                                imageVector = if (subtitleState.preferences.enabled) {
                                    Icons.Filled.ClosedCaption
                                } else {
                                    Icons.Outlined.ClosedCaption
                                },
                                contentDescription = "Toggle live subtitle overlay",
                                tint = if (subtitleState.preferences.enabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        IconButton(
                            onClick = { showSsfDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("topbar_ssf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = "SSF Security Badges & Docs",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NavHost(
                        navController = navController,
                        startDestination = WorldRadioDestination.DISCOVER.route
                    ) {
                        composable(WorldRadioDestination.DISCOVER.route) {
                            DiscoverStationsScreen(
                                stationsState = stationsState,
                                favoritesState = favoritesState,
                                playbackState = playbackState,
                                searchQuery = searchQuery,
                                selectedLanguage = selectedLanguage,
                                posture = posture,
                                onSearchQueryChange = viewModel::onSearchQueryChanged,
                                onSubmitSearch = viewModel::submitSearch,
                                onSelectLanguage = viewModel::selectLanguageFilter,
                                onPlayStation = { station ->
                                    viewModel.playStation(station)
                                },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onOpenTranslator = { navigateTo(WorldRadioDestination.TRANSLATE) },
                                onOpenChatbox = { navigateTo(WorldRadioDestination.CHATBOX) },
                                onRefresh = {
                                    viewModel.loadStations()
                                    viewModel.refreshStreamHealth()
                                },
                                activeStreamQuality = activeStreamQuality,
                                stationHealthMap = stationHealthMap,
                                isShowingCachedData = isShowingCachedData
                            )
                        }
                        composable(WorldRadioDestination.TRANSLATE.route) {
                            LiveTranslatorScreen(
                                playbackState = playbackState,
                                translationUiState = translationUiState,
                                translationInput = translationInput,
                                targetLanguage = targetLang,
                                isFavorite = favoriteIds.contains(playbackState.currentStation.id),
                                savedTranslationsState = savedTranslationsState,
                                posture = posture,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onStopPlayback = viewModel::stopPlayback,
                                onVolumeChange = viewModel::setVolume,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onTranslationInputChange = viewModel::updateTranslationInput,
                                onTranslate = viewModel::translateCurrentInput,
                                onSelectTargetLanguage = viewModel::setQuickTargetLanguage,
                                onSaveTranslation = viewModel::saveTranslationResult,
                                onShareToChatbox = { res ->
                                    viewModel.shareTranslationToChatbox(res)
                                    navigateTo(WorldRadioDestination.CHATBOX)
                                },
                                onDeleteSavedTranslation = viewModel::deleteSavedTranslation,
                                sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                                onSetSleepTimer = viewModel::setSleepTimer
                            )
                        }
                        composable(WorldRadioDestination.CHATBOX.route) {
                            ChatboxScreen(
                                currentUserId = currentUserId,
                                currentStation = effectiveChatChannel,
                                messagesState = messagesState,
                                messageTranslations = messageTranslations,
                                translatingMessageIds = translatingMessageIds,
                                aiHostUiState = aiHostUiState,
                                aiHostHistory = aiHostHistory,
                                customAvatarPath = customAvatarPath,
                                posture = posture,
                                onSendChatMessage = viewModel::sendChatMessage,
                                onDeleteChatMessage = viewModel::deleteChatMessage,
                                onTranslateMessage = viewModel::translateChatMessageInline,
                                onAskAiHost = viewModel::askAiHost,
                                tunedStation = playbackState.currentStation,
                                favoriteStations = favoriteStations,
                                isFollowingTuner = selectedChatChannel == null,
                                onSelectChatChannel = viewModel::selectChatChannel,
                                onEditChatMessage = viewModel::editChatMessage
                            )
                        }
                        composable(WorldRadioDestination.PROFILE.route) {
                            ProfileSettingsScreen(
                                profileState = profileState,
                                favoritesState = favoritesState,
                                customAvatarPath = customAvatarPath,
                                posture = posture,
                                onSaveProfile = viewModel::updateAccountSettings,
                                onPickAvatarPhoto = viewModel::savePickedAvatarPhoto,
                                onClearCustomAvatar = viewModel::clearCustomAvatar,
                                onPlayStation = { station ->
                                    viewModel.playStation(station)
                                    navigateTo(WorldRadioDestination.TRANSLATE)
                                },
                                onSignOut = {
                                    viewModel.stopPlayback()
                                    signOutUser(credentialManager, scope)
                                }
                            )
                        }
                    }
                }

                fallbackSuggestion?.let { backup ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("fallback_station_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Stream dropped. Backup: ${backup.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::switchToFallbackStation) {
                                Text("Switch")
                            }
                            TextButton(onClick = viewModel::dismissFallbackSuggestion) {
                                Text("Dismiss")
                            }
                        }
                    }
                }

                FloatingSubtitleOverlayBar(
                    subtitleState = subtitleState,
                    stationName = playbackState.currentStation.name,
                    isPlaying = playbackState.isPlaying,
                    onOpenSettings = { showSubtitleSettings = true },
                    onEnterPip = onEnterPipSubtitleMode,
                    onDismiss = viewModel::toggleSubtitleOverlay,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                if (currentDestination != WorldRadioDestination.TRANSLATE && !posture.isTabletop) {
                    MiniPlayerBar(
                        playbackState = playbackState,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onOpenTranslator = { navigateTo(WorldRadioDestination.TRANSLATE) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    )
                }
            }
        }
    }
}
