package com.example.ui.state

import com.example.data.model.TranslationResult

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface TranslationUiState {
    data object Idle : TranslationUiState
    data object Loading : TranslationUiState
    data class Streaming(val partialText: String) : TranslationUiState
    data class Success(val result: TranslationResult) : TranslationUiState
    data class Error(val message: String) : TranslationUiState
}

sealed interface AiHostUiState {
    data object Idle : AiHostUiState
    data object Loading : AiHostUiState
    data class Streaming(val question: String, val partialReply: String) : AiHostUiState
    data class Success(val question: String, val reply: String) : AiHostUiState
    data class Error(val message: String) : AiHostUiState
}
