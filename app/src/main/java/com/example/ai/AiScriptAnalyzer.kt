package com.example.ai

import android.util.Log
import com.example.model.LanguageCatalog
import com.example.model.ProjectScene
import com.example.model.ReactionType
import com.example.model.VoiceCustomization
import com.example.model.VoiceCatalog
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class ScriptAnalysisResult(
    val suggestedTitle: String,
    val detectedLanguage: String,
    val overallSummary: String,
    val scenes: List<ProjectScene>
)

class AiScriptAnalyzer {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string(description = "A concise 3-6 word title for this voiceover project."),
            "detectedLanguage" to Schema.string(
                description = "Exact English name of the primary language of the script (e.g. English, Urdu, Hindi, Arabic, Spanish, Portuguese, French, German, Turkish, Indonesian, Bengali, Chinese, Japanese, Italian, Russian)."
            ),
            "overallSummary" to Schema.string(description = "1-sentence summary of emotional arc and narration tone."),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneTitle" to Schema.string(description = "Short 2-4 word title for this scene."),
                        "text" to Schema.string(description = "Exact script sentences belonging to this scene without altering meaning or translating."),
                        "reaction" to Schema.enumeration(
                            values = ReactionType.entries.map { it.displayName },
                            description = "Most fitting voice reaction for this scene."
                        ),
                        "voiceDirection" to Schema.string(description = "Human voice actor acting cues: breathing, tempo, pitch curve, and emotion."),
                        "annotatedText" to Schema.string(description = "Scene text lightly enriched with natural pause ellipses (...) or emphasis cues while keeping original words."),
                        "emphasisKeywords" to Schema.array(
                            items = Schema.string(),
                            description = "2 to 5 key words or phrases to emphasize vocally."
                        ),
                        "estimatedDurationSeconds" to Schema.double(description = "Estimated spoken duration in seconds.")
                    )
                ),
                description = "Sequential scenes broken down from the full script (1 to 25 scenes)."
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are an elite AI Voice Director and Script Emotion Analyzer for AI Reaction Studio.
            Your job is to analyze written scripts in ANY of the 15 supported languages (English, Urdu, Hindi, Arabic, Spanish, Portuguese, French, German, Turkish, Indonesian, Bengali, Chinese, Japanese, Italian, Russian), preserve the original script language verbatim in every scene's 'text' field, divide the script into natural dramatic/narrative scenes (max 25 scenes), detect the true emotional intent of every sentence/scene, identify key words to emphasize, and assign the best Reaction from the allowed enum.
            Rules:
            - Shocking facts or plot twists -> Shocking Reaction or Surprised Reaction
            - Mysteries, secrets, unanswered questions -> Suspense Reaction or Curious Reaction
            - Science, space, history, discoveries -> Exploring Reaction or Documentary Reaction
            - Humor, jokes, irony -> Funny Reaction
            - Heartfelt, inspiring, sad, spiritual stories -> Emotional Reaction
            - Energetic hooks, viral Shorts/Reels -> Excited Reaction or Happy Reaction
            - Breaking news, warnings, serious truths -> Serious Reaction or Dramatic Reaction
            - Never translate the user's script into another language. Keep the original script words intact.
            - Always populate every required JSON property cleanly.
            """.trimIndent()
        )
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
                maxOutputTokens = 8192
                thinkingConfig = com.google.firebase.ai.type.thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    suspend fun analyzeScript(
        scriptText: String,
        category: String,
        selectedLanguage: String,
        selectedReactionMode: String,
        exploringMode: Boolean,
        customization: VoiceCustomization
    ): ScriptAnalysisResult {
        val voice = VoiceCatalog.findById(customization.voiceId)
        val prompt = buildString {
            appendLine("Analyze this script and segment it into scenes with expressive voice acting directions.")
            appendLine("Content Category: $category")
            appendLine("Language Setting: $selectedLanguage (if Auto-Detect, detect among the 15 supported languages)")
            appendLine("Reaction Mode Preference: $selectedReactionMode")
            appendLine("Exploring & Documentary Mode: ${if (exploringMode) "ENABLED (prioritize curiosity, discovery emphasis, informative suspense)" else "Standard"}")
            appendLine("Selected Voice Actor: ${voice.displayName} (${voice.roleTag}), Style: ${customization.voiceStyle}, Pauses: ${customization.pauseStyle}")
            if (selectedReactionMode != ReactionType.AUTO_MODE_LABEL) {
                appendLine("Note: The user manually prefers '$selectedReactionMode', so bias scenes toward that reaction unless a clear emotional shift occurs.")
            }
            appendLine()
            appendLine("SCRIPT:")
            appendLine(scriptText.trim())
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI analyzer returned an empty response. Please try again.")
        }

        return parseAnalysisJson(jsonString, selectedLanguage, selectedReactionMode)
    }

    private fun parseAnalysisJson(
        jsonString: String,
        selectedLanguage: String,
        selectedReactionMode: String
    ): ScriptAnalysisResult {
        val root = JSONObject(jsonString)
        val title = root.optString("suggestedTitle", "Studio Voiceover").ifBlank { "Studio Voiceover" }
        val detectedLangRaw = root.optString("detectedLanguage", "English")
        val resolvedLang = if (selectedLanguage != LanguageCatalog.AUTO_DETECT) {
            selectedLanguage
        } else {
            LanguageCatalog.supportedLanguages
                .firstOrNull { it.name.equals(detectedLangRaw, ignoreCase = true) }?.name
                ?: detectedLangRaw.ifBlank { "English" }
        }
        val summary = root.optString("overallSummary", "")
        val scenesArray = root.optJSONArray("scenes")
        val parsedScenes = mutableListOf<ProjectScene>()

        if (scenesArray != null) {
            val count = minOf(scenesArray.length(), 30)
            for (i in 0 until count) {
                val obj = scenesArray.optJSONObject(i) ?: continue
                val text = obj.optString("text").trim()
                if (text.isBlank()) continue

                val reactionRaw = obj.optString("reaction", ReactionType.DOCUMENTARY.displayName)
                val finalReaction = if (selectedReactionMode != ReactionType.AUTO_MODE_LABEL) {
                    ReactionType.fromLabel(selectedReactionMode).displayName
                } else {
                    ReactionType.fromLabel(reactionRaw).displayName
                }

                val keywordsJson = obj.optJSONArray("emphasisKeywords")
                val keywords = if (keywordsJson != null) {
                    (0 until minOf(keywordsJson.length(), 8)).mapNotNull { idx ->
                        keywordsJson.optString(idx).takeIf { it.isNotBlank() }
                    }
                } else {
                    emptyList()
                }

                val duration = obj.optDouble("estimatedDurationSeconds", 4.0)
                    .takeIf { !it.isNaN() && it > 0.0 } ?: 4.0

                parsedScenes.add(
                    ProjectScene(
                        sceneIndex = parsedScenes.size.toLong(),
                        sceneTitle = obj.optString("sceneTitle", "Scene ${parsedScenes.size + 1}")
                            .ifBlank { "Scene ${parsedScenes.size + 1}" },
                        text = text,
                        reaction = finalReaction,
                        voiceDirection = obj.optString("voiceDirection", "Natural expressive delivery"),
                        annotatedText = obj.optString("annotatedText", text).ifBlank { text },
                        emphasisKeywords = keywords,
                        durationSeconds = duration
                    )
                )
            }
        }

        if (parsedScenes.isEmpty()) {
            throw IllegalStateException("AI could not extract scenes from this script. Please check your text and try again.")
        }

        return ScriptAnalysisResult(
            suggestedTitle = title.take(120),
            detectedLanguage = resolvedLang,
            overallSummary = summary,
            scenes = parsedScenes
        )
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary analyzer timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary analyzer hit transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private companion object {
        const val TAG = "AiScriptAnalyzer"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand",
            "resource exhausted", "resource_exhausted", "quota",
            "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
