package com.example.data.repository

import android.util.Log
import com.example.data.model.RadioStation
import com.example.data.model.TranslationResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "TranslationAiRepo"
internal const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
internal const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

internal fun isTransientServerMessage(rawMessage: String?): Boolean {
    val message = rawMessage.orEmpty().lowercase()
    if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
    }
    return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
}

internal fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
        return true
    }
    if (e is ServerException) {
        return isTransientServerMessage(e.message)
    }
    return false
}

class TranslationAiRepository {

    private val broadcastSystemInstruction = content {
        text(
            "You are World Radio Translator, a real-time broadcast linguist. " +
                "Provide crisp, natural, accurate live translations of radio broadcasts, " +
                "song titles, news announcements, and listener chat messages."
        )
    }

    private fun createStreamModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = broadcastSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryStreamModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        createStreamModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackStreamModel by lazy {
        createStreamModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val structuredTranslationSchema = Schema.obj(
        properties = mapOf(
            "sourceLanguage" to Schema.string(description = "Detected source language name in English"),
            "translatedText" to Schema.string(description = "Natural translation in the target language"),
            "culturalNote" to Schema.string(description = "Concise 1-sentence cultural or broadcast context note"),
            "pronunciationGuide" to Schema.string(description = "Short phonetic guide for key phrase or empty string")
        ),
        optionalProperties = listOf("culturalNote", "pronunciationGuide")
    )

    private fun createStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = broadcastSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = structuredTranslationSchema
                temperature = 0.2f
                // Shared with internal thinking tokens; exceeding it throws ResponseStoppedException.
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryStructuredModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackStructuredModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamQuickTranslation(
        text: String,
        targetLanguage: String,
        station: RadioStation?
    ): Flow<String> = flow {
        val cleanText = text.trim()
        require(cleanText.isNotBlank()) { "Please enter or speak broadcast text to translate." }

        val stationContext = if (station != null) {
            "Station: ${station.name} (${station.country}, language: ${station.language})."
        } else {
            "Global live radio stream."
        }

        val prompt = """
            $stationContext
            Translate the following broadcast phrase naturally into $targetLanguage.
            Keep the response concise and immediately readable for a live radio listener:
            "$cleanText"
        """.trimIndent()

        val finalText = runWithFallback(primaryStreamModel, fallbackStreamModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    accumulated.append(part)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (finalText.isBlank()) {
            throw IllegalStateException("AI translator returned an empty response.")
        }
    }

    suspend fun translateStructured(
        text: String,
        targetLanguage: String,
        station: RadioStation?
    ): Result<TranslationResult> {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Broadcast phrase cannot be empty."))
        }

        val stationContext = if (station != null) {
            "Radio station: ${station.name} from ${station.country} (declared language: ${station.language})."
        } else {
            "Live world radio broadcast."
        }

        val prompt = """
            $stationContext
            Detect the source language and translate the following phrase into $targetLanguage:
            "$cleanText"
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                throw IllegalStateException("Translator returned an empty response.")
            }
            // Structured schema responses emit raw valid JSON without code fences.
            val json = JSONObject(jsonString)
            val result = TranslationResult(
                sourceLanguage = json.optString("sourceLanguage", station?.language ?: "Detected")
                    .ifBlank { "Detected" },
                targetLanguage = targetLanguage,
                originalText = cleanText,
                translatedText = json.getString("translatedText"),
                culturalNote = json.optString("culturalNote", ""),
                pronunciationGuide = json.optString("pronunciationGuide", "")
            )
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Structured translation timed out after fallback", e)
            Result.failure(IllegalStateException("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structured translation failed", e)
            Result.failure(e)
        }
    }

    fun askRadioHostStream(
        question: String,
        station: RadioStation?,
        targetLanguage: String
    ): Flow<String> = flow {
        val cleanQuestion = question.trim()
        require(cleanQuestion.isNotBlank()) { "Ask a question about the broadcast." }

        val stationInfo = if (station != null) {
            "Current station: ${station.name}, Country: ${station.country}, Language: ${station.language}, Tags: ${station.tags}."
        } else {
            "No station tuned yet."
        }

        val prompt = """
            You are a friendly bilingual Radio Host & Cultural Guide inside World Radio.
            $stationInfo
            Respond in $targetLanguage in 2-4 helpful, engaging sentences.
            Listener asks: "$cleanQuestion"
        """.trimIndent()

        val finalText = runWithFallback(primaryStreamModel, fallbackStreamModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    accumulated.append(part)
                    emit(accumulated.toString())
                }
            }
            accumulated.toString()
        }
        if (finalText.isBlank()) {
            throw IllegalStateException("AI Radio Host returned an empty response.")
        }
    }
}
