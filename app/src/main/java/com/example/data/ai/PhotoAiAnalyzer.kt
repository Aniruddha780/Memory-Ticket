package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.data.PhotoExifMetadata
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "PhotoAiAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_AI_IMAGE_DIM = 1024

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

data class PhotoAiResult(
    val isVerified: Boolean,
    val title: String,
    val location: String,
    val dateText: String,
    val timeText: String,
    val verificationNote: String
)

sealed interface PhotoAiState {
    data object Idle : PhotoAiState
    data object Analyzing : PhotoAiState
    data class Verified(val result: PhotoAiResult) : PhotoAiState
    data class Error(val message: String) : PhotoAiState
}

class PhotoAiAnalyzer {

    private val photoAnalysisSchema = Schema.obj(
        properties = mapOf(
            "isVerified" to Schema.boolean(
                description = "True if the photo is a valid, clear image suitable for a memory ticket."
            ),
            "title" to Schema.string(
                description = "A concise, evocative ticket title (2 to 5 words) describing the main subject or moment in the image."
            ),
            "location" to Schema.string(
                description = "Best verified location where the picture was taken (use EXIF GPS place if provided, otherwise identifiable landmark, venue, signage, or concise setting description)."
            ),
            "dateText" to Schema.string(
                description = "Capture date formatted as 'MMM dd, yyyy'. Use exact EXIF date if provided."
            ),
            "timeText" to Schema.string(
                description = "Capture time formatted as 'hh:mm a'. Use exact EXIF time if provided, or best estimate from lighting/clocks if unknown."
            ),
            "verificationNote" to Schema.string(
                description = "One brief sentence confirming what was visually verified in the picture."
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = photoAnalysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzePhoto(
        photoPath: String,
        exifMetadata: PhotoExifMetadata
    ): PhotoAiResult {
        val bitmap = decodeScaledBitmap(photoPath)
            ?: throw IllegalStateException("Could not open the selected image for AI verification.")

        val fallbackDate = SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date())
        val fallbackTime = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
        val exifSummary = buildString {
            appendLine("Embedded EXIF metadata from the original photo:")
            appendLine("- Capture date: ${exifMetadata.dateText ?: "not embedded (use $fallbackDate if unknown)"}")
            appendLine("- Capture time: ${exifMetadata.timeText ?: "not embedded (estimate from lighting/clues, or use $fallbackTime if unclear)"}")
            appendLine("- GPS location hint: ${exifMetadata.locationHint ?: "not embedded (identify landmark, signage, venue, or scene setting from the image)"}")
        }

        val prompt = content {
            image(bitmap)
            text(
                """
                Verify this photograph and extract details for a vintage keepsake ticket.
                $exifSummary

                Rules:
                1. Set isVerified to true if the image is a real, recognizable photo suitable for a ticket memory.
                2. title: 2 to 5 words, tasteful and specific to what is actually shown.
                3. location: If GPS location hint is provided, use it (optionally refining with a landmark name visible in the image). Otherwise, identify the most accurate landmark, city, venue, or scene setting visible in the picture. Never invent a fake street address.
                4. dateText: Keep the exact EXIF capture date if provided. Otherwise use '$fallbackDate' formatted as 'MMM dd, yyyy'.
                5. timeText: Keep the exact EXIF capture time if provided. Otherwise estimate realistically from lighting/clocks in the image (e.g., '06:30 PM') formatted as 'hh:mm a'.
                6. verificationNote: One short sentence confirming what you verified in the photo.
                """.trimIndent()
            )
        }

        return try {
            val jsonText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                throw IllegalStateException("AI returned an empty response. Please retry.")
            }
            val json = JSONObject(jsonText)
            PhotoAiResult(
                isVerified = json.optBoolean("isVerified", true),
                title = json.optString("title").trim().ifBlank { "Captured Memory" },
                location = exifMetadata.locationHint?.takeIf { it.isNotBlank() && json.optString("location").isBlank() }
                    ?: json.optString("location").trim().ifBlank { "Verified Location" },
                dateText = exifMetadata.dateText?.takeIf { it.isNotBlank() }
                    ?: json.optString("dateText").trim().ifBlank { fallbackDate },
                timeText = exifMetadata.timeText?.takeIf { it.isNotBlank() }
                    ?: json.optString("timeText").trim().ifBlank { fallbackTime },
                verificationNote = json.optString("verificationNote").trim()
                    .ifBlank { "Photo verified automatically." }
            )
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun decodeScaledBitmap(path: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists()) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_AI_IMAGE_DIM || bounds.outHeight / sampleSize > MAX_AI_IMAGE_DIM) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(path, opts)
    }
}
