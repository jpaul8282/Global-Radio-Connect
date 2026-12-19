package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AvatarPreset
import com.example.data.model.FavoriteStation
import com.example.data.model.RadioStation
import com.example.data.model.StreamQuality
import com.example.data.model.UserProfile
import com.example.data.model.WorldRadioCatalog
import com.example.ui.components.FoldablePostureInfo
import com.example.ui.components.SsfBadgeCard
import com.example.ui.components.SsfDocumentationDialog
import com.example.ui.components.UserAvatarBadge
import com.example.ui.state.UiState

@Composable
fun ProfileSettingsScreen(
    profileState: UiState<UserProfile?>,
    favoritesState: UiState<List<FavoriteStation>>,
    customAvatarPath: String?,
    posture: FoldablePostureInfo,
    onSaveProfile: (String, String, String, String, Boolean, StreamQuality) -> Unit,
    onPickAvatarPhoto: (Uri) -> Unit,
    onClearCustomAvatar: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSsfDocs by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickAvatarPhoto(uri)
        }
    }

    if (showSsfDocs) {
        SsfDocumentationDialog(onDismiss = { showSsfDocs = false })
    }

    when (profileState) {
        is UiState.Loading -> {
            Column(
                modifier = modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = profileState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            }
        }
        is UiState.Success -> {
            val profile = profileState.data
            var displayName by remember(profile?.displayName) {
                mutableStateOf(profile?.displayName ?: "World Listener")
            }
            var bio by remember(profile?.bio) {
                mutableStateOf(profile?.bio.orEmpty())
            }
            var selectedAvatarId by remember(profile?.avatarId) {
                mutableStateOf(profile?.avatarId ?: AvatarPreset.GLOBE_NEON.id)
            }
            var targetLanguage by remember(profile?.targetLanguage) {
                mutableStateOf(profile?.targetLanguage ?: "English")
            }
            var autoTranslate by remember(profile?.autoTranslate) {
                mutableStateOf(profile?.autoTranslate ?: true)
            }
            var streamQuality by remember(profile?.streamQuality) {
                mutableStateOf(StreamQuality.fromWire(profile?.streamQuality))
            }

            LaunchedEffect(customAvatarPath) {
                if (!customAvatarPath.isNullOrBlank() && profile?.avatarId == AvatarPreset.CUSTOM_PHOTO.id) {
                    selectedAvatarId = AvatarPreset.CUSTOM_PHOTO.id
                }
            }

            val favorites = (favoritesState as? UiState.Success)?.data.orEmpty()

            if (posture.isExpanded || posture.isBookPosture) {
                Row(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(posture.hingeThicknessDp.coerceAtLeast(16.dp))
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "profile_editor") {
                            ProfileEditorSection(
                                email = profile?.email,
                                displayName = displayName,
                                bio = bio,
                                selectedAvatarId = selectedAvatarId,
                                customAvatarPath = customAvatarPath,
                                targetLanguage = targetLanguage,
                                autoTranslate = autoTranslate,
                                streamQuality = streamQuality,
                                onDisplayNameChange = { displayName = it },
                                onBioChange = { bio = it },
                                onSelectAvatar = { selectedAvatarId = it },
                                onPickPhotoClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onClearPhotoClick = {
                                    onClearCustomAvatar()
                                    selectedAvatarId = AvatarPreset.GLOBE_NEON.id
                                },
                                onSelectLanguage = { targetLanguage = it },
                                onAutoTranslateChange = { autoTranslate = it },
                                onStreamQualityChange = { streamQuality = it },
                                onSaveClick = {
                                    onSaveProfile(
                                        displayName,
                                        bio,
                                        selectedAvatarId,
                                        targetLanguage,
                                        autoTranslate,
                                        streamQuality
                                    )
                                }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "favorites_strip") {
                            FavoritesSummaryCard(favorites = favorites, onPlayStation = onPlayStation)
                        }
                        item(key = "ssf_section") {
                            SsfComplianceSummaryCard(
                                onOpenDocs = { showSsfDocs = true },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "profile_editor") {
                        ProfileEditorSection(
                            email = profile?.email,
                            displayName = displayName,
                            bio = bio,
                            selectedAvatarId = selectedAvatarId,
                            customAvatarPath = customAvatarPath,
                            targetLanguage = targetLanguage,
                            autoTranslate = autoTranslate,
                            streamQuality = streamQuality,
                            onDisplayNameChange = { displayName = it },
                            onBioChange = { bio = it },
                            onSelectAvatar = { selectedAvatarId = it },
                            onPickPhotoClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClearPhotoClick = {
                                onClearCustomAvatar()
                                selectedAvatarId = AvatarPreset.GLOBE_NEON.id
                            },
                            onSelectLanguage = { targetLanguage = it },
                            onAutoTranslateChange = { autoTranslate = it },
                            onStreamQualityChange = { streamQuality = it },
                            onSaveClick = {
                                onSaveProfile(
                                    displayName,
                                    bio,
                                    selectedAvatarId,
                                    targetLanguage,
                                    autoTranslate,
                                    streamQuality
                                )
                            }
                        )
                    }
                    item(key = "favorites_strip") {
                        FavoritesSummaryCard(favorites = favorites, onPlayStation = onPlayStation)
                    }
                    item(key = "ssf_section") {
                        SsfComplianceSummaryCard(
                            onOpenDocs = { showSsfDocs = true },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileEditorSection(
    email: String?,
    displayName: String,
    bio: String,
    selectedAvatarId: String,
    customAvatarPath: String?,
    targetLanguage: String,
    autoTranslate: Boolean,
    streamQuality: StreamQuality,
    onDisplayNameChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onSelectAvatar: (String) -> Unit,
    onPickPhotoClick: () -> Unit,
    onClearPhotoClick: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onAutoTranslateChange: (Boolean) -> Unit,
    onStreamQualityChange: (StreamQuality) -> Unit,
    onSaveClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatarBadge(
                    avatarId = selectedAvatarId,
                    customAvatarPath = customAvatarPath,
                    size = 72.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "World Listener" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (!email.isNullOrBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onPickPhotoClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pick_avatar_photo_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Photo Picker", style = MaterialTheme.typography.labelSmall)
                        }
                        if (!customAvatarPath.isNullOrBlank()) {
                            TextButton(onClick = onClearPhotoClick) {
                                Text("Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "STUDIO AVATAR PRESETS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val presets = AvatarPreset.entries.filter {
                    it != AvatarPreset.CUSTOM_PHOTO || !customAvatarPath.isNullOrBlank()
                }
                items(presets, key = { it.id }) { preset ->
                    val selected = selectedAvatarId == preset.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.clickable { onSelectAvatar(preset.id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            UserAvatarBadge(
                                avatarId = preset.id,
                                customAvatarPath = customAvatarPath,
                                size = 38.dp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 60) onDisplayNameChange(it) },
                label = { Text("Display Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 240) onBioChange(it) },
                label = { Text("Listener Bio") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_bio_input")
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "DEFAULT TARGET TRANSLATION LANGUAGE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WorldRadioCatalog.supportedTargetLanguages, key = { it.code }) { option ->
                    FilterChip(
                        selected = targetLanguage.equals(option.name, ignoreCase = true),
                        onClick = { onSelectLanguage(option.name) },
                        label = { Text(option.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Translate ICY Metadata", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Automatically prime live broadcast lines when switching stations",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoTranslate,
                    onCheckedChange = onAutoTranslateChange
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "STREAM QUALITY TIER",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StreamQuality.entries.forEach { quality ->
                    FilterChip(
                        selected = streamQuality == quality,
                        onClick = { onStreamQualityChange(quality) },
                        label = { Text(quality.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onSaveClick,
                enabled = displayName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Account Settings")
            }
        }
    }
}

@Composable
private fun FavoritesSummaryCard(
    favorites: List<FavoriteStation>,
    onPlayStation: (RadioStation) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Saved Stations (${favorites.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (favorites.isEmpty()) {
                Text(
                    text = "Bookmark stations in Channels to sync them to your account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(favorites, key = { it.id }) { fav ->
                        FilterChip(
                            selected = false,
                            onClick = { onPlayStation(fav.toRadioStation()) },
                            label = { Text("${fav.name} (${fav.country})") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SsfComplianceSummaryCard(
    onOpenDocs: () -> Unit,
    onSignOut: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ssf_badges_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(
                    onClick = onOpenDocs,
                    modifier = Modifier.testTag("ssf_docs_button")
                ) {
                    Text("View Docs")
                }
            }

            WorldRadioCatalog.ssfBadges.take(3).forEach { badge ->
                SsfBadgeCard(badge = badge)
            }

            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }
}
