package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowWidthSizeClass
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import coil.compose.AsyncImage
import com.example.data.model.AvatarPreset
import com.example.data.model.SsfSecurityBadge
import com.example.data.model.WorldRadioCatalog
import com.example.media.PlaybackState
import java.io.File
import kotlin.math.sin

data class FoldablePostureInfo(
    val widthClass: WindowWidthSizeClass,
    val isTabletop: Boolean,
    val isBookPosture: Boolean,
    val isExpanded: Boolean,
    val isMediumOrLarger: Boolean,
    val hingeThicknessDp: Dp
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun rememberFoldablePosture(): FoldablePostureInfo {
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val widthClass = adaptiveInfo.windowSizeClass.windowWidthSizeClass
    val context = LocalContext.current
    val activity = context.findActivity()
    val density = LocalDensity.current

    val foldingFeature by produceState<FoldingFeature?>(initialValue = null, key1 = activity) {
        if (activity != null) {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    value = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                }
        }
    }

    val isTabletop = foldingFeature?.let {
        it.state == FoldingFeature.State.HALF_OPENED &&
            it.orientation == FoldingFeature.Orientation.HORIZONTAL
    } ?: adaptiveInfo.windowPosture.isTabletop

    val isBookPosture = foldingFeature?.let {
        it.state == FoldingFeature.State.HALF_OPENED &&
            it.orientation == FoldingFeature.Orientation.VERTICAL
    } ?: false

    val hingeDp = foldingFeature?.let { feature ->
        val rawPx = if (feature.orientation == FoldingFeature.Orientation.HORIZONTAL) {
            feature.bounds.height()
        } else {
            feature.bounds.width()
        }
        with(density) { rawPx.coerceAtLeast(16).toDp() }
    } ?: 16.dp

    return FoldablePostureInfo(
        widthClass = widthClass,
        isTabletop = isTabletop,
        isBookPosture = isBookPosture,
        isExpanded = widthClass == WindowWidthSizeClass.EXPANDED,
        isMediumOrLarger = widthClass == WindowWidthSizeClass.MEDIUM ||
            widthClass == WindowWidthSizeClass.EXPANDED,
        hingeThicknessDp = hingeDp
    )
}

@Composable
fun UserAvatarBadge(
    avatarId: String,
    customAvatarPath: String?,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val preset = AvatarPreset.fromId(avatarId)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val container = MaterialTheme.colorScheme.surfaceContainerHigh

    val (icon, tint) = when (preset) {
        AvatarPreset.GLOBE_NEON -> Icons.Filled.Public to primary
        AvatarPreset.STUDIO_MIC -> Icons.Filled.Mic to secondary
        AvatarPreset.VINYL_WAVE -> Icons.Filled.Radio to primary
        AvatarPreset.SATELLITE -> Icons.Filled.SatelliteAlt to secondary
        AvatarPreset.RETRO_TUNER -> Icons.Filled.Tune to primary
        AvatarPreset.SYNTH_PHONES -> Icons.Filled.Headphones to secondary
        AvatarPreset.CUSTOM_PHOTO -> Icons.Filled.Public to primary
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(container, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(primary, secondary)),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (preset == AvatarPreset.CUSTOM_PHOTO && !customAvatarPath.isNullOrBlank() && File(customAvatarPath).exists()) {
            AsyncImage(
                model = File(customAvatarPath),
                contentDescription = "User profile avatar",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = preset.label,
                tint = tint,
                modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}

@Composable
fun SignalWaveformVisualizer(
    isPlaying: Boolean,
    isBuffering: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "signal_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val muted = MaterialTheme.colorScheme.outline

    Canvas(modifier = modifier) {
        val barCount = 28
        val totalWidth = size.width
        val height = size.height
        val slotWidth = totalWidth / barCount
        val barWidth = (slotWidth * 0.56f).coerceAtLeast(3f)

        for (i in 0 until barCount) {
            val norm = i.toFloat() / barCount
            val wave = if (isPlaying) {
                0.28f + 0.65f * ((sin(phase + i * 0.48f) + 1f) * 0.5f)
            } else if (isBuffering) {
                0.2f + 0.25f * ((sin(phase * 1.6f + i * 0.6f) + 1f) * 0.5f)
            } else {
                0.12f + 0.06f * ((sin(i * 0.7f) + 1f) * 0.5f)
            }

            val barHeight = (height * wave).coerceAtLeast(6f)
            val top = (height - barHeight) / 2f
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val color = when {
                !isPlaying && !isBuffering -> muted.copy(alpha = 0.5f)
                norm > 0.68f -> secondary
                else -> primary
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackState,
    onTogglePlayPause: () -> Unit,
    onOpenTranslator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val station = playbackState.currentStation
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTranslator)
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            if (playbackState.isPlaying) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = "Active station tuner",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "TLS secured stream",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = playbackState.liveIcyMetadata
                        ?: "${station.country} • ${station.language}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mini_player_toggle_button")
            ) {
                if (playbackState.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause radio" else "Play radio",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun SsfBadgeCard(
    badge: SsfSecurityBadge,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = badge.title,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = badge.title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = badge.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = badge.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SsfDocumentationDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = "SSF Security & Documentation",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "SSF Security & Architecture Docs",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "World Radio Translator adheres to Security, Safety & Foldables (SSF) hardening standards:",
                    style = MaterialTheme.typography.bodyMedium
                )
                WorldRadioCatalog.ssfBadges.forEach { badge ->
                    SsfBadgeCard(badge = badge)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "API & Persistence Architecture",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• Radio Browser HTTPS Discovery (de1/nl1/at1 mirrors) + Media3 ExoPlayer Foreground Service.\n" +
                                "• Gemini 3.8 Flash via Firebase AI Logic (App Check attested; zero hardcoded API keys).\n" +
                                "• Cloud Firestore Enterprise DB with Google Sign-In Credential Manager & strict owner rules.\n" +
                                "• R8/ProGuard rules strip debug logs while preserving @Keep Firestore & Moshi models.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
