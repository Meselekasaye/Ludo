package com.example.data

import android.util.Log
import com.example.localization.AppLanguage
import com.example.models.UserProfile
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HabeshaAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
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

class HabeshaAiService {

    private val icebreakerSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.string(description = "A warm, respectful, short conversation starter (under 110 characters)"),
                description = "Exactly 3 culturally authentic conversation starters"
            )
        )
    )

    private fun bioConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun icebreakerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = icebreakerSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBioModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = bioConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You write warm, authentic, respectful dating profile bios for Ethiopian and Eritrean singles on HabeshaLove. " +
                        "Output ONLY the final bio text (no quotes, no markdown, no labels), maximum 280 characters."
                )
            }
        )
    }

    private val fallbackBioModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = bioConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You write warm, authentic, respectful dating profile bios for Ethiopian and Eritrean singles on HabeshaLove. " +
                        "Output ONLY the final bio text (no quotes, no markdown, no labels), maximum 280 characters."
                )
            }
        )
    }

    private val primaryIcebreakerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = icebreakerConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You craft warm, respectful first messages for Ethiopian and Eritrean singles who just matched on HabeshaLove. " +
                        "Keep each message friendly, natural, culturally respectful, and under 110 characters."
                )
            }
        )
    }

    private val fallbackIcebreakerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = icebreakerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You craft warm, respectful first messages for Ethiopian and Eritrean singles who just matched on HabeshaLove. " +
                        "Keep each message friendly, natural, culturally respectful, and under 110 characters."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamBioSuggestion(
        name: String,
        city: String,
        interests: List<String>,
        existingBio: String,
        language: AppLanguage,
        onPartial: (String) -> Unit
    ): Result<String> {
        val langLabel = if (language == AppLanguage.AMHARIC) "Amharic (Ge'ez script)" else "English"
        val interestText = if (interests.isEmpty()) "culture, music, coffee" else interests.joinToString(", ")
        val prompt = buildString {
            append("Write a single warm, genuine dating profile bio in $langLabel (max 260 characters). ")
            if (name.isNotBlank()) append("Name: ${name.trim().take(40)}. ")
            if (city.isNotBlank()) append("City: ${city.trim().take(40)}. ")
            append("Interests: $interestText. ")
            if (existingBio.isNotBlank()) {
                append("Polish and keep the spirit of this draft: \"${existingBio.trim().take(200)}\".")
            }
        }
        return try {
            val fullText = runWithFallback(primaryBioModel, fallbackBioModel) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartial(accumulated.toString().trim().take(300))
                    }
                }
                accumulated.toString().trim().take(300)
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("AI returned an empty bio. Please try again."))
            } else {
                Result.success(fullText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Bio generation timed out after fallback", e)
            Result.failure(IllegalStateException("Request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Bio generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateIcebreakers(
        partnerName: String,
        partnerProfile: UserProfile?,
        language: AppLanguage
    ): Result<List<String>> {
        val langLabel = if (language == AppLanguage.AMHARIC) "Amharic (Ge'ez script)" else "English"
        val prompt = buildString {
            append("Suggest exactly 3 warm, respectful first messages in $langLabel to send to $partnerName")
            if (!partnerProfile?.city.isNullOrBlank()) append(" who lives in ${partnerProfile?.city}")
            append(". ")
            if (!partnerProfile?.bio.isNullOrBlank()) append("Their bio: \"${partnerProfile?.bio?.take(200)}\". ")
            if (!partnerProfile?.interests.isNullOrEmpty()) {
                append("Their interests: ${partnerProfile?.interests?.joinToString(", ")}. ")
            }
            append("Return raw JSON with a 'suggestions' array of 3 concise strings.")
        }
        return try {
            val jsonText = runWithFallback(primaryIcebreakerModel, fallbackIcebreakerModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned no suggestions. Please try again."))
            }
            val parsed = JSONObject(jsonText)
            val arr = parsed.getJSONArray("suggestions")
            val items = (0 until arr.length())
                .map { arr.getString(it).trim() }
                .filter { it.isNotEmpty() }
                .take(3)
            if (items.isEmpty()) {
                Result.failure(IllegalStateException("AI returned empty suggestions. Please try again."))
            } else {
                Result.success(items)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Icebreaker generation timed out after fallback", e)
            Result.failure(IllegalStateException("Request timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Icebreaker generation failed", e)
            Result.failure(e)
        }
    }
}
