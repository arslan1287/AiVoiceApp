package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ReactionType(
    val displayName: String,
    val shortLabel: String,
    val actingDirection: String
) {
    SHOCKING(
        displayName = "Shocking Reaction",
        shortLabel = "Shocking",
        actingDirection = "Deliver with sudden disbelief, sharp intake of breath, heightened urgency, and stunned emphasis on key revelations."
    ),
    SURPRISED(
        displayName = "Surprised Reaction",
        shortLabel = "Surprised",
        actingDirection = "Bright, animated upward inflection with genuine astonishment and lively energy."
    ),
    CURIOUS(
        displayName = "Curious Reaction",
        shortLabel = "Curious",
        actingDirection = "Inquisitive, leaning-in vocal tone with thoughtful questioning cadence and rising curiosity."
    ),
    EXCITED(
        displayName = "Excited Reaction",
        shortLabel = "Excited",
        actingDirection = "High-energy, enthusiastic, smiling vocal resonance with brisk, captivating momentum."
    ),
    FUNNY(
        displayName = "Funny Reaction",
        shortLabel = "Funny",
        actingDirection = "Playful comedic timing, warm chuckle undertone, expressive pauses before punchlines, and lighthearted delivery."
    ),
    EMOTIONAL(
        displayName = "Emotional Reaction",
        shortLabel = "Emotional",
        actingDirection = "Gentle, heartfelt, deeply empathetic warmth with subtle vulnerable breaths and tender phrasing."
    ),
    SUSPENSE(
        displayName = "Suspense Reaction",
        shortLabel = "Suspense",
        actingDirection = "Hushed, tense, mysterious pacing with deliberate pauses and gripping cinematic anticipation."
    ),
    SERIOUS(
        displayName = "Serious Reaction",
        shortLabel = "Serious",
        actingDirection = "Grounded, authoritative, steady, and composed tone conveying weight and credibility."
    ),
    EXPLORING(
        displayName = "Exploring Reaction",
        shortLabel = "Exploring",
        actingDirection = "Wonder-filled discovery narration blending curiosity, crisp clarity, and an awe-inspiring sense of exploration."
    ),
    DOCUMENTARY(
        displayName = "Documentary Reaction",
        shortLabel = "Documentary",
        actingDirection = "Polished broadcast documentary authority—informative, immersive, balanced, and deeply engaging."
    ),
    HAPPY(
        displayName = "Happy Reaction",
        shortLabel = "Happy",
        actingDirection = "Uplifting, cheerful, radiant smile in the voice with bright, welcoming rhythm."
    ),
    DRAMATIC(
        displayName = "Dramatic Reaction",
        shortLabel = "Dramatic",
        actingDirection = "Bold theatrical gravitas, sweeping dynamic range, intense focus, and powerful dramatic pauses."
    );

    companion object {
        const val AUTO_MODE_LABEL = "Auto (Smart AI)"

        fun fromLabel(raw: String): ReactionType {
            return entries.firstOrNull {
                it.displayName.equals(raw, ignoreCase = true) ||
                    it.shortLabel.equals(raw, ignoreCase = true) ||
                    it.name.equals(raw, ignoreCase = true)
            } ?: DOCUMENTARY
        }
    }
}

data class StudioLanguage(
    val name: String,
    val nativeName: String,
    val bcp47: String
)

object LanguageCatalog {
    const val AUTO_DETECT = "Auto-Detect"

    val supportedLanguages = listOf(
        StudioLanguage("English", "English", "en-US"),
        StudioLanguage("Urdu", "اردو", "ur-PK"),
        StudioLanguage("Hindi", "हिन्दी", "hi-IN"),
        StudioLanguage("Arabic", "العربية", "ar-XA"),
        StudioLanguage("Spanish", "Español", "es-ES"),
        StudioLanguage("Portuguese", "Português", "pt-BR"),
        StudioLanguage("French", "Français", "fr-FR"),
        StudioLanguage("German", "Deutsch", "de-DE"),
        StudioLanguage("Turkish", "Türkçe", "tr-TR"),
        StudioLanguage("Indonesian", "Bahasa Indonesia", "id-ID"),
        StudioLanguage("Bengali", "বাংলা", "bn-BD"),
        StudioLanguage("Chinese", "中文", "zh-CN"),
        StudioLanguage("Japanese", "日本語", "ja-JP"),
        StudioLanguage("Italian", "Italiano", "it-IT"),
        StudioLanguage("Russian", "Русский", "ru-RU"),
    )

    val allSelectableOptions: List<String> = listOf(AUTO_DETECT) + supportedLanguages.map { it.name }

    fun findByName(name: String): StudioLanguage {
        return supportedLanguages.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: supportedLanguages.first()
    }
}

enum class VoiceGender(val label: String) {
    ANY("Any"),
    MALE("Male"),
    FEMALE("Female")
}

data class VoicePersonality(
    val id: String,
    val displayName: String,
    val gender: VoiceGender,
    val geminiVoiceName: String,
    val roleTag: String,
    val description: String,
    val sampleLine: String
)

object VoiceCatalog {
    val personalities = listOf(
        VoicePersonality(
            id = "natural_male",
            displayName = "Natural Male Voice",
            gender = VoiceGender.MALE,
            geminiVoiceName = "Puck",
            roleTag = "Conversational",
            description = "Warm, authentic everyday male cadence with natural breathing.",
            sampleLine = "Wait until you hear what actually happened behind closed doors."
        ),
        VoicePersonality(
            id = "natural_female",
            displayName = "Natural Female Voice",
            gender = VoiceGender.FEMALE,
            geminiVoiceName = "Aoede",
            roleTag = "Conversational",
            description = "Clear, expressive, and lifelike female voice for modern storytelling.",
            sampleLine = "Let's slow down for a second and uncover the real story together."
        ),
        VoicePersonality(
            id = "deep_male",
            displayName = "Deep Male Voice",
            gender = VoiceGender.MALE,
            geminiVoiceName = "Fenrir",
            roleTag = "Resonant Bass",
            description = "Rich, commanding low-register timbre built for dramatic hooks.",
            sampleLine = "In the silence of the cosmos, one signal changed everything we knew."
        ),
        VoicePersonality(
            id = "soft_female",
            displayName = "Soft Female Voice",
            gender = VoiceGender.FEMALE,
            geminiVoiceName = "Leda",
            roleTag = "Gentle & Warm",
            description = "Soothing, empathetic delivery ideal for emotional and reflective scripts.",
            sampleLine = "Sometimes the smallest acts of kindness leave the deepest mark."
        ),
        VoicePersonality(
            id = "exploring_narrator",
            displayName = "Exploring Narrator",
            gender = VoiceGender.MALE,
            geminiVoiceName = "Charon",
            roleTag = "Discovery",
            description = "Curious, wonder-driven expedition voice for science, space, and mysteries.",
            sampleLine = "Scientists just spotted an impossible structure three billion light-years away."
        ),
        VoicePersonality(
            id = "curious_narrator",
            displayName = "Curious Narrator",
            gender = VoiceGender.FEMALE,
            geminiVoiceName = "Zephyr",
            roleTag = "Inquisitive",
            description = "Bright, inquisitive storyteller who pulls listeners into every question.",
            sampleLine = "Have you ever wondered why our oceans still hide more secrets than Mars?"
        ),
        VoicePersonality(
            id = "documentary_narrator",
            displayName = "Documentary Narrator",
            gender = VoiceGender.MALE,
            geminiVoiceName = "Orus",
            roleTag = "Broadcast Doc",
            description = "Measured, authoritative documentary tone with crisp fact emphasis.",
            sampleLine = "Across centuries of history, one overlooked clue held the answer."
        ),
        VoicePersonality(
            id = "cinematic_narrator",
            displayName = "Cinematic Narrator",
            gender = VoiceGender.MALE,
            geminiVoiceName = "Fenrir",
            roleTag = "Trailer Epic",
            description = "Widescreen theatrical intensity with dramatic pauses and gravitas.",
            sampleLine = "They thought the mission was over. They were wrong."
        ),
        VoicePersonality(
            id = "professional_storyteller",
            displayName = "Professional Storyteller",
            gender = VoiceGender.FEMALE,
            geminiVoiceName = "Kore",
            roleTag = "Narrative",
            description = "Captivating narrative flow balancing warmth, suspense, and emotional arcs.",
            sampleLine = "As night settled over the valley, every lantern went out one by one."
        ),
        VoicePersonality(
            id = "energetic_presenter",
            displayName = "Energetic Presenter",
            gender = VoiceGender.MALE,
            geminiVoiceName = "Puck",
            roleTag = "Shorts & Reels",
            description = "Punchy, high-retention pacing tailored for Shorts, TikTok, and Reels.",
            sampleLine = "Stop scrolling! You need to see these three mind-blowing facts right now."
        ),
        VoicePersonality(
            id = "news_reporter",
            displayName = "News Reporter",
            gender = VoiceGender.MALE,
            geminiVoiceName = "Orus",
            roleTag = "Live Desk",
            description = "Sharp, articulate journalism delivery with crisp pronunciation.",
            sampleLine = "Breaking developments tonight as researchers confirm a historic milestone."
        ),
        VoicePersonality(
            id = "educational_teacher",
            displayName = "Educational Teacher",
            gender = VoiceGender.FEMALE,
            geminiVoiceName = "Aoede",
            roleTag = "Clarity Coach",
            description = "Patient, crystal-clear educational phrasing designed for effortless learning.",
            sampleLine = "Think of gravity not as a pull, but as a gentle curve in space-time."
        )
    )

    fun findById(id: String): VoicePersonality {
        return personalities.firstOrNull { it.id == id } ?: personalities[4] // Exploring Narrator default
    }
}

data class ContentCategory(
    val name: String,
    val defaultVoiceId: String,
    val defaultReaction: String,
    val defaultStyle: String,
    val defaultExploringMode: Boolean,
    val defaultSpeed: Float,
    val sampleScript: String
)

object CategoryCatalog {
    val categories = listOf(
        ContentCategory(
            name = "Science Facts",
            defaultVoiceId = "exploring_narrator",
            defaultReaction = ReactionType.EXPLORING.displayName,
            defaultStyle = "Documentary",
            defaultExploringMode = true,
            defaultSpeed = 1.0f,
            sampleScript = "Did you know a single teaspoon of a neutron star weighs around four billion tons? Even stranger, time actually ticks slower near massive objects! Imagine standing near one—your watch would crawl while the universe raced ahead."
        ),
        ContentCategory(
            name = "Space Exploration",
            defaultVoiceId = "exploring_narrator",
            defaultReaction = ReactionType.AUTO_MODE_LABEL,
            defaultStyle = "Cinematic",
            defaultExploringMode = true,
            defaultSpeed = 0.96f,
            sampleScript = "Fourteen billion miles from Earth, Voyager 1 is still whispering across interstellar space. Suddenly, mission engineers noticed a strange, impossible signal in its telemetry! What could be waiting in the dark between stars?"
        ),
        ContentCategory(
            name = "Mystery Stories",
            defaultVoiceId = "cinematic_narrator",
            defaultReaction = ReactionType.SUSPENSE.displayName,
            defaultStyle = "Investigative",
            defaultExploringMode = true,
            defaultSpeed = 0.94f,
            sampleScript = "On December 4th, 1872, a ship was found drifting in the Atlantic with warm tea still in the cups. Not a single soul was aboard. Where did the crew of the Mary Celeste vanish?"
        ),
        ContentCategory(
            name = "Documentary Videos",
            defaultVoiceId = "documentary_narrator",
            defaultReaction = ReactionType.DOCUMENTARY.displayName,
            defaultStyle = "Documentary",
            defaultExploringMode = true,
            defaultSpeed = 0.98f,
            sampleScript = "Beneath the Sahara desert lies evidence of a lost green paradise filled with rivers and ancient lakes. Satellites peering under the sand revealed hidden riverbeds that once sustained thriving civilizations."
        ),
        ContentCategory(
            name = "YouTube Shorts",
            defaultVoiceId = "energetic_presenter",
            defaultReaction = ReactionType.AUTO_MODE_LABEL,
            defaultStyle = "Broadcast",
            defaultExploringMode = false,
            defaultSpeed = 1.1f,
            sampleScript = "Wait—don't blink! This tiny octopus can change both its color AND skin texture in under half a second! Watch how it disappears into coral like pure magic."
        ),
        ContentCategory(
            name = "TikTok Videos",
            defaultVoiceId = "energetic_presenter",
            defaultReaction = ReactionType.AUTO_MODE_LABEL,
            defaultStyle = "Conversational",
            defaultExploringMode = false,
            defaultSpeed = 1.12f,
            sampleScript = "Okay, nobody talks about this weird brain trick, and it actually works! Try looking at a blank wall after staring at a spiral—your eyes will literally bend reality for five seconds."
        ),
        ContentCategory(
            name = "Facebook Reels",
            defaultVoiceId = "natural_female",
            defaultReaction = ReactionType.AUTO_MODE_LABEL,
            defaultStyle = "Conversational",
            defaultExploringMode = false,
            defaultSpeed = 1.06f,
            sampleScript = "Three everyday habits silently drain your focus every morning. Here is the one two-minute reset that instantly turns your day around!"
        ),
        ContentCategory(
            name = "Islamic Stories",
            defaultVoiceId = "professional_storyteller",
            defaultReaction = ReactionType.EMOTIONAL.displayName,
            defaultStyle = "Storytelling",
            defaultExploringMode = false,
            defaultSpeed = 0.95f,
            sampleScript = "In the quiet warmth of Madinah, a simple act of mercy taught generations the true meaning of compassion. Even in the hardest trials, patience illuminates the heart with peace."
        ),
        ContentCategory(
            name = "Educational Videos",
            defaultVoiceId = "educational_teacher",
            defaultReaction = ReactionType.CURIOUS.displayName,
            defaultStyle = "Broadcast",
            defaultExploringMode = true,
            defaultSpeed = 0.98f,
            sampleScript = "How do noise-canceling headphones create silence out of thin air? They listen to outside sound waves and instantly generate an exact opposite wave that cancels the noise out!"
        ),
        ContentCategory(
            name = "Funny Videos",
            defaultVoiceId = "natural_male",
            defaultReaction = ReactionType.FUNNY.displayName,
            defaultStyle = "Conversational",
            defaultExploringMode = false,
            defaultSpeed = 1.04f,
            sampleScript = "My cat just stared me dead in the eyes and slowly pushed my coffee mug off the desk. Honestly, I think he pays the rent here and I am just his unpaid roommate."
        ),
        ContentCategory(
            name = "Storytelling",
            defaultVoiceId = "professional_storyteller",
            defaultReaction = ReactionType.AUTO_MODE_LABEL,
            defaultStyle = "Storytelling",
            defaultExploringMode = false,
            defaultSpeed = 0.96f,
            sampleScript = "The old lighthouse keeper swore he never lit the lamp that stormy night. Yet every sailor on the bay saw a golden beam guiding them safely to shore."
        ),
        ContentCategory(
            name = "Motivational Videos",
            defaultVoiceId = "deep_male",
            defaultReaction = ReactionType.DRAMATIC.displayName,
            defaultStyle = "Inspirational",
            defaultExploringMode = false,
            defaultSpeed = 0.97f,
            sampleScript = "Every master was once a beginner who refused to quit when nobody was watching. Keep building in silence—your breakthrough is closer than you think."
        ),
        ContentCategory(
            name = "News and Information",
            defaultVoiceId = "news_reporter",
            defaultReaction = ReactionType.SERIOUS.displayName,
            defaultStyle = "Broadcast",
            defaultExploringMode = false,
            defaultSpeed = 1.02f,
            sampleScript = "Researchers today announced a major breakthrough in clean battery technology, promising faster charging and double the lifespan for next-generation electric vehicles."
        )
    )

    fun findByName(name: String): ContentCategory {
        return categories.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: categories.first()
    }
}

object VoiceOptionCatalog {
    val voiceStyles = listOf(
        "Conversational",
        "Documentary",
        "Cinematic",
        "Storytelling",
        "Broadcast",
        "Investigative",
        "Inspirational"
    )
    val pauseStyles = listOf("Minimal", "Natural Breathing", "Dramatic Beats")
    val pronunciationStyles = listOf("Standard", "Crisp Articulation", "Slow Clarity")
    val accents = listOf(
        "Neutral International",
        "American",
        "British",
        "South Asian",
        "Middle Eastern",
        "Latin",
        "European"
    )
}

data class VoiceCustomization(
    val gender: VoiceGender = VoiceGender.ANY,
    val voiceId: String = "exploring_narrator",
    val speakingSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val emotionIntensity: Float = 0.78f,
    val expressiveness: Float = 0.82f,
    val voiceStyle: String = "Documentary",
    val pauseStyle: String = "Natural Breathing",
    val pronunciationStyle: String = "Crisp Articulation",
    val accent: String = "Neutral International"
)

@Keep
@IgnoreExtraProperties
data class ProjectScene(
    val sceneIndex: Long = 0L,
    val sceneTitle: String = "",
    val text: String = "",
    val reaction: String = ReactionType.DOCUMENTARY.displayName,
    val voiceDirection: String = "",
    val annotatedText: String = "",
    val emphasisKeywords: List<String> = emptyList(),
    val durationSeconds: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "sceneIndex" to sceneIndex,
        "sceneTitle" to sceneTitle.take(120),
        "text" to text.take(4000),
        "reaction" to reaction.take(40),
        "voiceDirection" to voiceDirection.take(500),
        "annotatedText" to annotatedText.take(4500),
        "emphasisKeywords" to emphasisKeywords.take(12),
        "durationSeconds" to durationSeconds.coerceAtLeast(0.0)
    )
}

@Keep
@IgnoreExtraProperties
data class ReactionProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val scriptText: String = "",
    val category: String = ContentCategoryCatalogDefault.NAME,
    val language: String = LanguageCatalog.AUTO_DETECT,
    val detectedLanguage: String = "English",
    val voiceId: String = "exploring_narrator",
    val voiceGender: String = VoiceGender.ANY.label,
    val reactionMode: String = ReactionType.AUTO_MODE_LABEL,
    val exploringMode: Boolean = true,
    val speakingSpeed: Double = 1.0,
    val voicePitch: Double = 1.0,
    val emotionIntensity: Double = 0.78,
    val expressiveness: Double = 0.82,
    val voiceStyle: String = "Documentary",
    val pauseStyle: String = "Natural Breathing",
    val pronunciationStyle: String = "Crisp Articulation",
    val accent: String = "Neutral International",
    val scenes: List<ProjectScene> = emptyList(),
    val totalDurationSeconds: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "title" to title.trim().ifBlank { "Untitled Studio Project" }.take(120),
        "scriptText" to scriptText.trim().take(15000),
        "category" to category.take(60),
        "language" to language.take(40),
        "detectedLanguage" to detectedLanguage.take(40),
        "voiceId" to voiceId.take(50),
        "voiceGender" to voiceGender.take(20),
        "reactionMode" to reactionMode.take(40),
        "exploringMode" to exploringMode,
        "speakingSpeed" to speakingSpeed.coerceIn(0.5, 2.0),
        "voicePitch" to voicePitch.coerceIn(0.5, 2.0),
        "emotionIntensity" to emotionIntensity.coerceIn(0.0, 1.0),
        "expressiveness" to expressiveness.coerceIn(0.0, 1.0),
        "voiceStyle" to voiceStyle.take(40),
        "pauseStyle" to pauseStylesSafe(pauseStyle),
        "pronunciationStyle" to pronunciationStyle.take(40),
        "accent" to accent.take(40),
        "scenes" to scenes.take(30).map { it.toMap() },
        "totalDurationSeconds" to totalDurationSeconds.coerceAtLeast(0.0),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().ifBlank { "Untitled Studio Project" }.take(120),
        "scriptText" to scriptText.trim().take(15000),
        "category" to category.take(60),
        "language" to language.take(40),
        "detectedLanguage" to detectedLanguage.take(40),
        "voiceId" to voiceId.take(50),
        "voiceGender" to voiceGender.take(20),
        "reactionMode" to reactionMode.take(40),
        "exploringMode" to exploringMode,
        "speakingSpeed" to speakingSpeed.coerceIn(0.5, 2.0),
        "voicePitch" to voicePitch.coerceIn(0.5, 2.0),
        "emotionIntensity" to emotionIntensity.coerceIn(0.0, 1.0),
        "expressiveness" to expressiveness.coerceIn(0.0, 1.0),
        "voiceStyle" to voiceStyle.take(40),
        "pauseStyle" to pauseStylesSafe(pauseStyle),
        "pronunciationStyle" to pronunciationStyle.take(40),
        "accent" to accent.take(40),
        "scenes" to scenes.take(30).map { it.toMap() },
        "totalDurationSeconds" to totalDurationSeconds.coerceAtLeast(0.0),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun pauseStylesSafe(value: String): String =
        value.ifBlank { "Natural Breathing" }.take(40)
}

private object ContentCategoryCatalogDefault {
    const val NAME = "Science Facts"
}
