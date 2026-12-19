package com.example.data.repository

import android.util.Log
import com.example.data.model.RadioStation
import com.example.data.model.TranslationResult
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "TranslationAiRepo"
private const val MODEL_NAME = "gemini-3.8-flash"

class TranslationAiRepository {

    private val streamModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(
                    "You are World Radio Translator, a real-time broadcast linguist. " +
                        "Provide crisp, natural, accurate live translations of radio broadcasts, " +
                        "song titles, news announcements, and listener chat messages."
                )
            }
        )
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

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = structuredTranslationSchema
                temperature = 0.2f
            }
        )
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

        val accumulated = StringBuilder()
        withTimeout(45_000L) {
            streamModel.generateContentStream(prompt).collect { chunk ->
                val part = chunk.text.orEmpty()
                if (part.isNotEmpty()) {
                    accumulated.append(part)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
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
            val response = withTimeout(45_000L) {
                structuredModel.generateContent(prompt)
            }
            val jsonString = response.text
                ?: throw IllegalStateException("Translator returned an empty response.")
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
            Log.e(TAG, "Structured translation timed out", e)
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

        val accumulated = StringBuilder()
        withTimeout(45_000L) {
            streamModel.generateContentStream(prompt).collect { chunk ->
                val part = chunk.text.orEmpty()
                if (part.isNotEmpty()) {
                    accumulated.append(part)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("AI Radio Host returned an empty response.")
        }
    }
}
