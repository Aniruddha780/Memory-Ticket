package com.example.data.ai

import android.util.Log
import com.example.model.TicketDraft
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val INK_TAG = "InkPaletteSuggester"
private const val INK_PRIMARY_TIMEOUT_MS = 20_000L
private const val INK_FALLBACK_TIMEOUT_MS = 25_000L

private val INK_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val INK_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val INK_HEX_REGEX = Regex("^[0-9A-Fa-f]{6}$")
private val INK_TRANSIENT_PHRASES = listOf(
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

/**
 * Fetches harmonious fountain-pen ink color hex swatches matched to a ticket's paper & theme.
 * Runs silently in the background via Firebase AI Logic with zero UI mentions of AI.
 */
object InkColorSuggester {

    private val schema = Schema.obj(
        properties = mapOf(
            "colors" to Schema.array(
                items = Schema.string(description = "6-digit uppercase hex RGB code without leading #, e.g. 5A3825"),
                description = "Exactly 5 harmonious ink colors with readable contrast on the ticket paper background."
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 2048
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

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || INK_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return INK_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                INK_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun runWithFallback(block: suspend (GenerativeModel) -> String): String {
        try {
            return withTimeout(INK_PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(INK_TAG, "Primary ink model timed out; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(INK_TAG, "Primary ink model transient failure; trying fallback", e)
        }
        return withTimeout(INK_FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun suggestColorsForTicket(draft: TicketDraft): List<String> {
        val bgHex = colorToHex(draft.colorTheme.background)
        val accentHex = colorToHex(draft.colorTheme.accent)
        val prompt = """
            Suggest exactly 5 rich, aesthetic pen ink RGB hex colors (without #, 6 hex chars each) for drawing a signature or small sketch on the back of this vintage keepsake ticket:
            - Title: ${draft.title.ifBlank { "Untitled Memory" }}
            - Style: ${draft.templateType.displayName}
            - Paper background hex: #$bgHex
            - Accent color hex: #$accentHex
            - Mood: ${draft.moodTag.label}
            Ensure every suggested ink color has strong, legible contrast against #$bgHex and feels tasteful and cohesive.
        """.trimIndent()

        return try {
            val jsonText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) return emptyList()
            val arr = JSONObject(jsonText).optJSONArray("colors") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val hex = arr.optString(i).trim().removePrefix("#").uppercase()
                    if (INK_HEX_REGEX.matches(hex) && hex !in this) {
                        add(hex)
                    }
                }
            }.take(5)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(INK_TAG, "Could not fetch ink palette suggestions", e)
            emptyList()
        }
    }

    private fun colorToHex(color: androidx.compose.ui.graphics.Color): String {
        val r = (color.red * 255f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f).toInt().coerceIn(0, 255)
        return "%02X%02X%02X".format(r, g, b)
    }
}
