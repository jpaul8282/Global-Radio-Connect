package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FavoriteStation
import com.example.data.model.RadioStation
import com.example.data.model.StreamQuality
import com.example.data.remote.StationHealthRecord
import com.example.data.remote.StreamHealthStatus
import com.example.media.PlaybackState
import com.example.ui.components.FoldablePostureInfo
import com.example.ui.components.SignalWaveformVisualizer
import com.example.ui.state.UiState
import com.example.ui.theme.AmberDial
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive

@Composable
fun DiscoverStationsScreen(
    stationsState: UiState<List<RadioStation>>,
    favoritesState: UiState<List<FavoriteStation>>,
    playbackState: PlaybackState,
    searchQuery: String,
    selectedLanguage: String,
    posture: FoldablePostureInfo,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: (RadioStation, Boolean) -> Unit,
    onOpenTranslator: () -> Unit,
    onOpenChatbox: () -> Unit,
    onRefresh: () -> Unit,
    activeStreamQuality: StreamQuality = StreamQuality.HIGH,
    stationHealthMap: Map<String, StationHealthRecord> = emptyMap(),
    isShowingCachedData: Boolean = false,
    modifier: Modifier = Modifier
) {
    var favoritesOnly by remember { mutableStateOf(false) }
    val favoritesList = (favoritesState as? UiState.Success)?.data.orEmpty()
    val favoriteIds = remember(favoritesList) { favoritesList.map { it.id }.toSet() }
    val languageFilters = listOf("French", "German", "Spanish", "Dutch", "English", "Hindi", "Japanese")

    if (posture.isExpanded || posture.isBookPosture) {
        // Two-pane List-Detail layout optimized for unfolded screens & Book posture
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(posture.hingeThicknessDp.coerceAtLeast(16.dp))
        ) {
            StationListPane(
                stationsState = stationsState,
                favoritesList = favoritesList,
                favoriteIds = favoriteIds,
                favoritesOnly = favoritesOnly,
                onToggleFavoritesOnly = { favoritesOnly = !favoritesOnly },
                playbackState = playbackState,
                searchQuery = searchQuery,
                selectedLanguage = selectedLanguage,
                languageFilters = languageFilters,
                onSearchQueryChange = onSearchQueryChange,
                onSubmitSearch = onSubmitSearch,
                onSelectLanguage = onSelectLanguage,
                onPlayStation = onPlayStation,
                onToggleFavorite = onToggleFavorite,
                onRefresh = onRefresh,
                activeStreamQuality = activeStreamQuality,
                stationHealthMap = stationHealthMap,
                isShowingCachedData = isShowingCachedData,
                showHero = false,
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
            )
            StationDetailInspectorPane(
                playbackState = playbackState,
                isFavorite = favoriteIds.contains(playbackState.currentStation.id),
                onTogglePlayPause = onTogglePlayPause,
                onToggleFavorite = onToggleFavorite,
                onOpenTranslator = onOpenTranslator,
                onOpenChatbox = onOpenChatbox,
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp)
            )
        }
    } else {
        StationListPane(
            stationsState = stationsState,
            favoritesList = favoritesList,
            favoriteIds = favoriteIds,
            favoritesOnly = favoritesOnly,
            onToggleFavoritesOnly = { favoritesOnly = !favoritesOnly },
            playbackState = playbackState,
            searchQuery = searchQuery,
            selectedLanguage = selectedLanguage,
            languageFilters = languageFilters,
            onSearchQueryChange = onSearchQueryChange,
            onSubmitSearch = onSubmitSearch,
            onSelectLanguage = onSelectLanguage,
            onPlayStation = onPlayStation,
            onToggleFavorite = onToggleFavorite,
            onRefresh = onRefresh,
            activeStreamQuality = activeStreamQuality,
            stationHealthMap = stationHealthMap,
            isShowingCachedData = isShowingCachedData,
            showHero = !posture.isTabletop,
            modifier = modifier.fillMaxSize()
        )
    }
}

@Composable
private fun StationListPane(
    stationsState: UiState<List<RadioStation>>,
    favoritesList: List<FavoriteStation>,
    favoriteIds: Set<String>,
    favoritesOnly: Boolean,
    onToggleFavoritesOnly: () -> Unit,
    playbackState: PlaybackState,
    searchQuery: String,
    selectedLanguage: String,
    languageFilters: List<String>,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleFavorite: (RadioStation, Boolean) -> Unit,
    onRefresh: () -> Unit,
    activeStreamQuality: StreamQuality,
    stationHealthMap: Map<String, StationHealthRecord>,
    isShowingCachedData: Boolean,
    showHero: Boolean,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showHero) {
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_radio_studio_hero),
                        contentDescription = "World Radio Channels Banner",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.35f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "GLOBAL CHANNELS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tune Any Frequency",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "HTTPS-verified live streams + instant AI translation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isShowingCachedData) {
            item(key = "offline_banner") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_cached_banner")
                ) {
                    Text(
                        text = "Offline mode — showing cached stations. Live audio & AI require connectivity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        item(key = "search_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_stations_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = "Search")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("station_search_input")
                )
                IconButton(
                    onClick = onSubmitSearch,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .testTag("station_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Run station search",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        item(key = "language_chips") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "chip_quality") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (activeStreamQuality == StreamQuality.LOW_DATA) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier.testTag("stream_quality_indicator")
                    ) {
                        Text(
                            text = if (activeStreamQuality == StreamQuality.LOW_DATA) "DATA SAVER" else "HI-FI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeStreamQuality == StreamQuality.LOW_DATA) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
                item(key = "chip_favorites") {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = onToggleFavoritesOnly,
                        label = { Text("Saved (${favoritesList.size})") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (favoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                items(languageFilters, key = { it }) { lang ->
                    FilterChip(
                        selected = !favoritesOnly && selectedLanguage == lang,
                        onClick = {
                            if (favoritesOnly) onToggleFavoritesOnly()
                            onSelectLanguage(lang)
                        },
                        label = { Text(lang) }
                    )
                }
            }
        }

        if (favoritesOnly) {
            val favStations = favoritesList.map { it.toRadioStation() }
            if (favStations.isEmpty()) {
                item(key = "empty_favorites") {
                    EmptyStationNotice(
                        title = "No bookmarked channels yet",
                        subtitle = "Tap the heart icon on any live station to sync it to your cloud library."
                    )
                }
            } else {
                items(favStations, key = { "fav_${it.id}" }) { station ->
                    StationCard(
                        station = station,
                        isSelected = playbackState.currentStation.id == station.id,
                        isPlaying = playbackState.currentStation.id == station.id && playbackState.isPlaying,
                        isFavorite = true,
                        onPlay = { onPlayStation(station) },
                        onToggleFavorite = { onToggleFavorite(station, true) }
                    )
                }
            }
        } else {
            when (stationsState) {
                is UiState.Loading -> {
                    item(key = "loading_stations") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "error_stations") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stationsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = onRefresh) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry Discovery")
                                }
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    val stations = stationsState.data
                    if (stations.isEmpty()) {
                        item(key = "empty_search") {
                            EmptyStationNotice(
                                title = "No matching channels",
                                subtitle = "Try clearing filters or searching another country or language."
                            )
                        }
                    } else {
                        items(stations, key = { it.id }) { station ->
                            val isFav = favoriteIds.contains(station.id)
                            StationCard(
                                station = station,
                                isSelected = playbackState.currentStation.id == station.id,
                                isPlaying = playbackState.currentStation.id == station.id && playbackState.isPlaying,
                                isFavorite = isFav,
                                healthRecord = stationHealthMap[station.id],
                                onPlay = { onPlayStation(station) },
                                onToggleFavorite = { onToggleFavorite(station, isFav) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StationCard(
    station: RadioStation,
    isSelected: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    healthRecord: StationHealthRecord? = null,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("station_card_${station.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "Tune ${station.name}",
                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (station.isBuiltIn) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "CURATED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${station.country} • ${station.language}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "HTTPS encrypted stream",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = buildString {
                            append(station.codec)
                            if (station.bitrate > 0) append(" ${station.bitrate}kbps")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (healthRecord != null && healthRecord.status != StreamHealthStatus.UNKNOWN) {
                        val healthColor = when (healthRecord.status) {
                            StreamHealthStatus.HEALTHY -> EmeraldLive
                            StreamHealthStatus.SLOW -> AmberDial
                            StreamHealthStatus.OFFLINE -> CoralAlert
                            StreamHealthStatus.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(healthColor)
                        )
                        Text(
                            text = if (healthRecord.latencyMs != null && healthRecord.status != StreamHealthStatus.OFFLINE) {
                                "${healthRecord.latencyMs}ms"
                            } else {
                                healthRecord.status.label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = healthColor
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Bookmark station",
                    tint = if (isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StationDetailInspectorPane(
    playbackState: PlaybackState,
    isFavorite: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: (RadioStation, Boolean) -> Unit,
    onOpenTranslator: () -> Unit,
    onOpenChatbox: () -> Unit,
    modifier: Modifier = Modifier
) {
    val station = playbackState.currentStation
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = station.frequencyLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(station, isFavorite) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorite station",
                            tint = if (isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${station.country} • Broadcast in ${station.language}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(18.dp))
                SignalWaveformVisualizer(
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                )

                if (!playbackState.liveIcyMetadata.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "LIVE STREAM METADATA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = playbackState.liveIcyMetadata,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (playbackState.isPlaying) "Pause Stream" else "Play Live Radio")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenTranslator,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Translate")
                    }
                    OutlinedButton(
                        onClick = onOpenChatbox,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Radio, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chatbox")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStationNotice(title: String, subtitle: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Radio,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
