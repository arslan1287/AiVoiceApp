@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.example.ai

import android.util.Log
import com.example.model.LanguageCatalog
import com.example.model.ProjectScene
import com.example.model.ReactionType
import com.example.model.VoiceCatalog
import com.example.model.VoiceCustomization
import com.example.model.VoicePersonality
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream

data class SynthesizedAudio(
    val pcmBytes: ByteArray,
    val sampleRate: Int = 24000,
    val durationSeconds: Double
)

class AiVoiceSynthesizer {

    private fun createTtsModel(modelName: String, geminiVoiceName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(geminiVoiceName))
            }
        )

    suspend fun synthesizeScene(
        scene: ProjectScene,
        languageName: String,
        category: String,
        exploringMode: Boolean,
        customization: VoiceCustomization
    ): SynthesizedAudio {
        val voice = VoiceCatalog.findById(customization.voiceId)
        val reaction = ReactionType.fromLabel(scene.reaction)
        val resolvedLang = LanguageCatalog.findByName(languageName)

        val prompt = buildDirectorialPrompt(
            spokenText = scene.annotatedText.ifBlank { scene.text },
            voice = voice,
            reaction = reaction,
            languageName = resolvedLang.name,
            bcp47 = resolvedLang.bcp47,
            category = category,
            exploringMode = exploringMode,
            customization = customization,
            sceneDirection = scene.voiceDirection,
            emphasisKeywords = scene.emphasisKeywords
        )

        return synthesizeWithFailover(voice.geminiVoiceName, prompt)
    }

    suspend fun synthesizeVoicePreview(
        voice: VoicePersonality,
        languageName: String,
        customization: VoiceCustomization
    ): SynthesizedAudio {
        val resolvedLang = LanguageCatalog.findByName(
            if (languageName == LanguageCatalog.AUTO_DETECT) "English" else languageName
        )
        val prompt = buildString {
            append("Perform the following line naturally as a ${voice.displayName} (${voice.roleTag}) ")
            append("in ${resolvedLang.name} (${resolvedLang.bcp47}) with ${customization.accent} accent, ")
            append("${customization.voiceStyle} style, natural human breathing and lifelike emotion. ")
            append("Speak ONLY the transcript below verbatim without adding extra words:\n\n")
            append(voice.sampleLine)
        }
        return synthesizeWithFailover(voice.geminiVoiceName, prompt)
    }

    private fun buildDirectorialPrompt(
        spokenText: String,
        voice: VoicePersonality,
        reaction: ReactionType,
        languageName: String,
        bcp47: String,
        category: String,
        exploringMode: Boolean,
        customization: VoiceCustomization,
        sceneDirection: String,
        emphasisKeywords: List<String>
    ): String {
        val intensityLabel = when {
            customization.emotionIntensity < 0.35f -> "subtle and restrained"
            customization.emotionIntensity < 0.7f -> "balanced and natural"
            customization.emotionIntensity < 0.9f -> "richly expressive"
            else -> "intense and theatrical"
        }
        val speedLabel = when {
            customization.speakingSpeed < 0.85f -> "deliberate, slower pacing"
            customization.speakingSpeed > 1.15f -> "brisk, energetic pacing"
            else -> "natural conversational pacing"
        }
        val pitchLabel = when {
            customization.voicePitch < 0.9f -> "deeper, grounded vocal register"
            customization.voicePitch > 1.1f -> "lighter, brighter vocal register"
            else -> "natural vocal register"
        }

        return buildString {
            appendLine("[VOICE ACTOR PERFORMANCE BRIEF]")
            appendLine("Persona: ${voice.displayName} (${voice.description})")
            appendLine("Category: $category | Language: $languageName ($bcp47) | Accent: ${customization.accent}")
            appendLine("Emotion & Reaction: ${reaction.displayName} — ${reaction.actingDirection}")
            if (exploringMode) {
                appendLine("Exploring & Documentary Mode: Sound curious, informative, subtly suspenseful, and genuinely fascinated by discoveries.")
            }
            if (sceneDirection.isNotBlank()) {
                appendLine("Scene Direction: $sceneDirection")
            }
            appendLine("Delivery Controls: Style=${customization.voiceStyle}, Intensity=$intensityLabel, Pacing=$speedLabel, Register=$pitchLabel, Pauses=${customization.pauseStyle}, Articulation=${customization.pronunciationStyle}, Expressiveness=${(customization.expressiveness * 100).toInt()}%.")
            if (emphasisKeywords.isNotEmpty()) {
                appendLine("Emphasize these key words naturally: ${emphasisKeywords.joinToString(", ")}.")
            }
            appendLine("Include natural human micro-breaths and smooth sentence transitions. Do not sound robotic. Speak ONLY the transcript below verbatim:")
            appendLine()
            append(spokenText)
        }
    }

    private suspend fun synthesizeWithFailover(
        geminiVoiceName: String,
        prompt: String
    ): SynthesizedAudio {
        val primaryModel = createTtsModel(PRIMARY_TTS_MODEL, geminiVoiceName)
        val fallbackModel = createTtsModel(FALLBACK_TTS_MODEL, geminiVoiceName)

        val pcmBytes = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectAudioBytes(primaryModel, prompt)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary TTS timed out; failing over to $FALLBACK_TTS_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectAudioBytes(fallbackModel, prompt)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!shouldFailoverTts(e)) {
                throw e
            }
            Log.w(TAG, "Primary TTS failed (${e.message}); failing over to $FALLBACK_TTS_MODEL", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectAudioBytes(fallbackModel, prompt)
            }
        }

        if (pcmBytes.isEmpty()) {
            throw IllegalStateException("AI Voice Generator returned empty audio. Please try regenerating.")
        }

        // 24 kHz, 16-bit (2 bytes/sample), mono -> 48,000 bytes per second
        val durationSeconds = pcmBytes.size.toDouble() / (SAMPLE_RATE * 2.0)
        return SynthesizedAudio(
            pcmBytes = pcmBytes,
            sampleRate = SAMPLE_RATE,
            durationSeconds = durationSeconds
        )
    }

    private suspend fun collectAudioBytes(model: GenerativeModel, prompt: String): ByteArray {
        val out = ByteArrayOutputStream()
        model.generateContentStream(prompt).collect { chunk ->
            val parts = chunk.candidates.firstOrNull()?.content?.parts.orEmpty()
            for (part in parts) {
                if (part is InlineDataPart) {
                    val mime = part.mimeType.lowercase()
                    if (mime.startsWith("audio/") || mime.contains("pcm") || mime.contains("l16")) {
                        out.write(part.inlineData)
                    }
                }
            }
        }
        return out.toByteArray()
    }

    private fun shouldFailoverTts(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:401|403)\\b").containsMatchIn(msg)) {
                return false
            }
            return Regex("\\b(?:404|429|503|504)\\b").containsMatchIn(msg) ||
                "not found" in msg || "unavailable" in msg || "overloaded" in msg || "quota" in msg
        }
        return false
    }

    private companion object {
        const val TAG = "AiVoiceSynthesizer"
        const val PRIMARY_TTS_MODEL = "gemini-3.1-flash-tts-preview"
        const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-tts"
        const val SAMPLE_RATE = 24000
        const val PRIMARY_TIMEOUT_MS = 30_000L
        const val FALLBACK_TIMEOUT_MS = 30_000L
    }
}
