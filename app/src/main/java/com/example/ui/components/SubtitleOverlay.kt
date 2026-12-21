package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SubtitleFontScale
import com.example.data.local.SubtitlePreferences
import com.example.data.model.WorldRadioCatalog
import com.example.ui.theme.EmeraldLive

data class LiveSubtitleState(
    val preferences: SubtitlePreferences = SubtitlePreferences(),
    val primaryLanguage: String = "English",
    val primaryText: String = "",
    val secondaryText: String = "",
    val isTranslating: Boolean = false,
    val errorMessage: String? = null
)

@Composable
fun FloatingSubtitleOverlayBar(
    subtitleState: LiveSubtitleState,
    stationName: String,
    isPlaying: Boolean,
    onOpenSettings: () -> Unit,
    onEnterPip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = subtitleState.preferences.enabled,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val scale = subtitleState.preferences.fontScale.scaleFactor
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("floating_subtitle_overlay"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPlaying) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            append("LIVE CC • ")
                            append(subtitleState.primaryLanguage.uppercase())
                            if (subtitleState.preferences.secondaryLanguage.isNotBlank()) {
                                append(" + ")
                                append(subtitleState.preferences.secondaryLanguage.uppercase())
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("subtitle_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Subtitle settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onEnterPip,
                        modifier = Modifier.testTag("subtitle_pip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureInPictureAlt,
                            contentDescription = "Open picture-in-picture subtitles",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("subtitle_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close live subtitles",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                val primaryDisplay = when {
                    !subtitleState.errorMessage.isNullOrBlank() -> subtitleState.errorMessage
                    subtitleState.primaryText.isNotBlank() -> subtitleState.primaryText
                    subtitleState.isTranslating -> "Translating live broadcast from $stationName…"
                    else -> "Waiting for live metadata or broadcast phrase on $stationName…"
                }
                AnimatedContent(
                    targetState = primaryDisplay,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "primary_subtitle_anim"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize * scale,
                            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * scale
                        ),
                        color = if (!subtitleState.errorMessage.isNullOrBlank()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }

                if (subtitleState.preferences.secondaryLanguage.isNotBlank() &&
                    subtitleState.secondaryText.isNotBlank()
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${subtitleState.preferences.secondaryLanguage}: ${subtitleState.secondaryText}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = MaterialTheme.typography.bodySmall.fontSize * scale,
                            lineHeight = MaterialTheme.typography.bodySmall.lineHeight * scale
                        ),
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PipSubtitleSurface(
    stationName: String,
    isPlaying: Boolean,
    subtitleState: LiveSubtitleState,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("pip_subtitle_surface"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) EmeraldLive else MaterialTheme.colorScheme.secondary)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stationName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitleState.primaryText.ifBlank { "Live audio • ${subtitleState.primaryLanguage}" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitleState.preferences.secondaryLanguage.isNotBlank() &&
                subtitleState.secondaryText.isNotBlank()
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitleState.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SubtitleSettingsDialog(
    currentPrefs: SubtitlePreferences,
    primaryLanguage: String,
    onSave: (SubtitlePreferences) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember(currentPrefs) { mutableStateOf(currentPrefs.enabled) }
    var secondaryLang by remember(currentPrefs) { mutableStateOf(currentPrefs.secondaryLanguage) }
    var fontScale by remember(currentPrefs) { mutableStateOf(currentPrefs.fontScale) }

    val secondaryOptions = remember(primaryLanguage) {
        WorldRadioCatalog.supportedTargetLanguages
            .map { it.name }
            .filterNot { it.equals(primaryLanguage, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ClosedCaption, contentDescription = null) },
        title = { Text("Live Subtitle Overlay") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Floating Subtitle Bar", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Primary language: $primaryLanguage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        modifier = Modifier.testTag("subtitle_enabled_switch")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "SECOND SUBTITLE LANGUAGE (OPTIONAL)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "sec_none") {
                            FilterChip(
                                selected = secondaryLang.isBlank(),
                                onClick = { secondaryLang = "" },
                                label = { Text("None") }
                            )
                        }
                        items(secondaryOptions, key = { it }) { lang ->
                            FilterChip(
                                selected = secondaryLang.equals(lang, ignoreCase = true),
                                onClick = { secondaryLang = lang },
                                label = { Text(lang) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "SUBTITLE TEXT SIZE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SubtitleFontScale.entries, key = { it.wireValue }) { option ->
                            FilterChip(
                                selected = fontScale == option,
                                onClick = { fontScale = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        SubtitlePreferences(
                            enabled = enabled,
                            secondaryLanguage = secondaryLang,
                            fontScale = fontScale
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("subtitle_settings_save_button")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
