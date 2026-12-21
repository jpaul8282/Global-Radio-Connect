package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChannelMessage
import com.example.data.model.ChatMessageType
import com.example.data.model.RadioStation
import com.example.data.model.WorldRadioCatalog
import com.example.ui.components.FoldablePostureInfo
import com.example.ui.components.UserAvatarBadge
import com.example.ui.state.AiHostUiState
import com.example.ui.state.UiState
import com.example.ui.viewmodel.AiHostEntry

@Composable
fun ChatboxScreen(
    currentUserId: String,
    currentStation: RadioStation,
    messagesState: UiState<List<ChannelMessage>>,
    messageTranslations: Map<String, String>,
    translatingMessageIds: Set<String>,
    aiHostUiState: AiHostUiState,
    aiHostHistory: List<AiHostEntry>,
    customAvatarPath: String?,
    posture: FoldablePostureInfo,
    onSendChatMessage: (String) -> Unit,
    onDeleteChatMessage: (String) -> Unit,
    onTranslateMessage: (ChannelMessage) -> Unit,
    onAskAiHost: (String) -> Unit,
    tunedStation: RadioStation = currentStation,
    favoriteStations: List<RadioStation> = emptyList(),
    isFollowingTuner: Boolean = true,
    onSelectChatChannel: (RadioStation?) -> Unit = {},
    onEditChatMessage: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Listener Chat, 1 = AI Radio Host
    val availableChannels = remember(favoriteStations) {
        (favoriteStations + WorldRadioCatalog.builtInChannels).distinctBy { it.id }
    }

    if (posture.isBookPosture || posture.isExpanded) {
        // Unfolded / Book Posture: show Listener Chatroom and AI Radio Host side-by-side!
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(posture.hingeThicknessDp.coerceAtLeast(16.dp))
        ) {
            ListenerChatPane(
                currentUserId = currentUserId,
                currentStation = currentStation,
                tunedStation = tunedStation,
                availableChannels = availableChannels,
                isFollowingTuner = isFollowingTuner,
                messagesState = messagesState,
                messageTranslations = messageTranslations,
                translatingMessageIds = translatingMessageIds,
                customAvatarPath = customAvatarPath,
                onSelectChannel = onSelectChatChannel,
                onSendMessage = onSendChatMessage,
                onEditMessage = onEditChatMessage,
                onDeleteMessage = onDeleteChatMessage,
                onTranslateMessage = onTranslateMessage,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            AiHostPane(
                currentStation = currentStation,
                aiHostUiState = aiHostUiState,
                aiHostHistory = aiHostHistory,
                onAskAiHost = onAskAiHost,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(16.dp)) }
                ) {
                    Text("Listener Lounge")
                }
                SegmentedButton(
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                ) {
                    Text("AI Radio Host")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (selectedMode == 0) {
                ListenerChatPane(
                    currentUserId = currentUserId,
                    currentStation = currentStation,
                    tunedStation = tunedStation,
                    availableChannels = availableChannels,
                    isFollowingTuner = isFollowingTuner,
                    messagesState = messagesState,
                    messageTranslations = messageTranslations,
                    translatingMessageIds = translatingMessageIds,
                    customAvatarPath = customAvatarPath,
                    onSelectChannel = onSelectChatChannel,
                    onSendMessage = onSendChatMessage,
                    onEditMessage = onEditChatMessage,
                    onDeleteMessage = onDeleteChatMessage,
                    onTranslateMessage = onTranslateMessage,
                    modifier = Modifier.weight(1f)
                )
            } else {
                AiHostPane(
                    currentStation = currentStation,
                    aiHostUiState = aiHostUiState,
                    aiHostHistory = aiHostHistory,
                    onAskAiHost = onAskAiHost,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ListenerChatPane(
    currentUserId: String,
    currentStation: RadioStation,
    tunedStation: RadioStation,
    availableChannels: List<RadioStation>,
    isFollowingTuner: Boolean,
    messagesState: UiState<List<ChannelMessage>>,
    messageTranslations: Map<String, String>,
    translatingMessageIds: Set<String>,
    customAvatarPath: String?,
    onSelectChannel: (RadioStation?) -> Unit,
    onSendMessage: (String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onTranslateMessage: (ChannelMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    var editingMessage by remember { mutableStateOf<ChannelMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }

    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { if (it.length <= 1000) editDraft = it },
                    label = { Text("Message text") },
                    supportingText = { Text("${editDraft.length}/1000") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_chat_message_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEditMessage(msg.id, editDraft)
                        editingMessage = null
                    },
                    enabled = editDraft.isNotBlank(),
                    modifier = Modifier.testTag("confirm_edit_chat_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "${currentStation.name} • Live Chatbox",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (isFollowingTuner) {
                            "${currentStation.country} • Following active tuner"
                        } else {
                            "${currentStation.country} • Browsing channel room"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item(key = "follow_tuner") {
                FilterChip(
                    selected = isFollowingTuner,
                    onClick = { onSelectChannel(null) },
                    label = { Text("Tuner: ${tunedStation.name}") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Radio,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("chat_channel_follow_tuner")
                )
            }
            items(availableChannels.filter { it.id != tunedStation.id }, key = { it.id }) { station ->
                FilterChip(
                    selected = !isFollowingTuner && currentStation.id == station.id,
                    onClick = { onSelectChannel(station) },
                    label = { Text(station.name) },
                    modifier = Modifier.testTag("chat_channel_${station.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = messagesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val messages = messagesState.data
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Frequency chat is quiet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Say hello to other listeners tuned into ${currentStation.name}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatMessageCard(
                                    message = msg,
                                    isOwnMessage = msg.authorId == currentUserId,
                                    inlineTranslation = messageTranslations[msg.id],
                                    isTranslating = translatingMessageIds.contains(msg.id),
                                    customAvatarPath = if (msg.authorId == currentUserId) customAvatarPath else null,
                                    onTranslate = { onTranslateMessage(msg) },
                                    onEdit = {
                                        editingMessage = msg
                                        editDraft = msg.text
                                    },
                                    onDelete = { onDeleteMessage(msg.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (draft.isNotBlank()) {
                            onSendMessage(draft)
                            draft = ""
                        }
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSendMessage(draft)
                        draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send chat message",
                    tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChatMessageCard(
    message: ChannelMessage,
    isOwnMessage: Boolean,
    inlineTranslation: String?,
    isTranslating: Boolean,
    customAvatarPath: String?,
    onTranslate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isOwnMessage) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatarBadge(
                    avatarId = message.authorAvatarId,
                    customAvatarPath = customAvatarPath,
                    size = 34.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.authorName + if (isOwnMessage) " (You)" else "",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (ChatMessageType.fromWire(message.messageType) == ChatMessageType.TRANSLATION_SHARE) {
                        Text(
                            text = "Shared Live Broadcast Translation",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                if (isOwnMessage) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_message_button_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit message",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_message_button_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(text = message.text, style = MaterialTheme.typography.bodyMedium)

            if (!message.translatedText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "${message.targetLanguage ?: "Translated"}: ${message.translatedText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else if (!inlineTranslation.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = inlineTranslation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                TextButton(
                    onClick = onTranslate,
                    enabled = !isTranslating,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    if (isTranslating) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Translating…", style = MaterialTheme.typography.labelSmall)
                    } else {
                        Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Translate", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiHostPane(
    currentStation: RadioStation,
    aiHostUiState: AiHostUiState,
    aiHostHistory: List<AiHostEntry>,
    onAskAiHost: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var question by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "AI Radio Host • ${currentStation.name}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Ask about ${currentStation.country}'s music, idioms, or local news",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (aiHostHistory.isEmpty() && aiHostUiState is AiHostUiState.Idle) {
                item(key = "ai_host_intro") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Try asking:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            val suggestions = listOf(
                                "What kind of culture and music is ${currentStation.name} known for?",
                                "Teach me 3 common radio greeting phrases in ${currentStation.language}."
                            )
                            suggestions.forEach { s ->
                                TextButton(onClick = { onAskAiHost(s) }) {
                                    Text(s, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            items(aiHostHistory, key = { it.id }) { entry ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = entry.question,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = entry.answer, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            when (aiHostUiState) {
                is AiHostUiState.Loading -> {
                    item(key = "ai_loading") {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("AI Radio Host is tuning in…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is AiHostUiState.Streaming -> {
                    item(key = "ai_streaming") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = aiHostUiState.question,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(text = aiHostUiState.partialReply, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                is AiHostUiState.Error -> {
                    item(key = "ai_error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = aiHostUiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                else -> Unit
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                placeholder = { Text(stringResource(R.string.ai_host_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (question.isNotBlank()) {
                            onAskAiHost(question)
                            question = ""
                        }
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_host_input")
            )
            IconButton(
                onClick = {
                    if (question.isNotBlank()) {
                        onAskAiHost(question)
                        question = ""
                    }
                },
                enabled = question.isNotBlank(),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ai_host_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Ask AI Radio Host",
                    tint = if (question.isNotBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
