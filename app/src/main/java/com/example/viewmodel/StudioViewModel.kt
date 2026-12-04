package com.example.viewmodel

import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiScriptAnalyzer
import com.example.ai.AiVoiceSynthesizer
import com.example.audio.AudioEngine
import com.example.audio.ExportResult
import com.example.audio.PlaybackState
import com.example.data.ProjectRepository
import com.example.model.CategoryCatalog
import com.example.model.LanguageCatalog
import com.example.model.ProjectScene
import com.example.model.ReactionProject
import com.example.model.ReactionType
import com.example.model.VoiceCatalog
import com.example.model.VoiceCustomization
import com.example.model.VoiceGender
import com.example.model.VoicePersonality
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StudioUiState(
    val projectId: String = "",
    val title: String = "Cosmic Neutron Star Mystery",
    val scriptText: String = CategoryCatalog.categories.first().sampleScript,
    val selectedCategory: String = CategoryCatalog.categories.first().name,
    val selectedLanguage: String = LanguageCatalog.AUTO_DETECT,
    val detectedLanguage: String = "English",
    val selectedReactionMode: String = ReactionType.AUTO_MODE_LABEL,
    val exploringMode: Boolean = true,
    val customization: VoiceCustomization = VoiceCustomization(),
    val scenes: List<ProjectScene> = emptyList(),
    val readySceneIndices: Set<Int> = emptySet(),
    val combinedAudioReady: Boolean = false,
    val totalAudioDurationSeconds: Double = 0.0,
    val analysisSummary: String = "",
    val isAnalyzing: Boolean = false,
    val isGeneratingAll: Boolean = false,
    val generationProgressLabel: String = "",
    val generatingSceneIndex: Int? = null,
    val previewingVoiceId: String? = null,
    val isSaving: Boolean = false,
    val isExporting: Boolean = false,
    val lastExportResult: ExportResult? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class StudioViewModel(
    private val repository: ProjectRepository,
    private val analyzer: AiScriptAnalyzer,
    private val synthesizer: AiVoiceSynthesizer,
    private val audioEngine: AudioEngine,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = audioEngine.playbackState

    val savedProjectsState: StateFlow<UiState<List<ReactionProject>>> =
        repository.observeProjects(currentUserId)
            .map<List<ReactionProject>, UiState<List<ReactionProject>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing projects", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load saved projects."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun activeAudioKey(): String =
        _uiState.value.projectId.ifBlank { "draft_${currentUserId.take(8)}" }

    fun updateTitle(newTitle: String) {
        _uiState.update { it.copy(title = newTitle.take(120)) }
    }

    fun updateScriptText(newText: String) {
        _uiState.update { it.copy(scriptText = newText.take(15000)) }
    }

    fun selectCategory(categoryName: String, replaceScriptIfSampleOrEmpty: Boolean = false) {
        val cat = CategoryCatalog.findByName(categoryName)
        val currentText = _uiState.value.scriptText.trim()
        val isCurrentlySample = currentText.isBlank() ||
            CategoryCatalog.categories.any { it.sampleScript.trim() == currentText }

        _uiState.update { state ->
            state.copy(
                selectedCategory = cat.name,
                exploringMode = cat.defaultExploringMode,
                selectedReactionMode = cat.defaultReaction,
                customization = state.customization.copy(
                    voiceId = cat.defaultVoiceId,
                    voiceStyle = cat.defaultStyle,
                    speakingSpeed = cat.defaultSpeed
                ),
                scriptText = if (replaceScriptIfSampleOrEmpty || isCurrentlySample) cat.sampleScript else state.scriptText,
                title = if (state.projectId.isBlank() && (isCurrentlySample || replaceScriptIfSampleOrEmpty)) {
                    "${cat.name} Voiceover"
                } else {
                    state.title
                }
            )
        }
    }

    fun loadCategorySampleScript() {
        val cat = CategoryCatalog.findByName(_uiState.value.selectedCategory)
        _uiState.update {
            it.copy(
                scriptText = cat.sampleScript,
                title = if (it.title.isBlank() || it.projectId.isBlank()) "${cat.name} Voiceover" else it.title,
                scenes = emptyList(),
                readySceneIndices = emptySet(),
                combinedAudioReady = false
            )
        }
    }

    fun selectLanguage(language: String) {
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun selectReactionMode(reactionMode: String) {
        _uiState.update { it.copy(selectedReactionMode = reactionMode) }
    }

    fun toggleExploringMode(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                exploringMode = enabled,
                customization = if (enabled && state.customization.voiceStyle == "Conversational") {
                    state.customization.copy(voiceStyle = "Documentary")
                } else {
                    state.customization
                }
            )
        }
    }

    fun updateCustomization(transform: (VoiceCustomization) -> VoiceCustomization) {
        _uiState.update { state ->
            val updated = transform(state.customization)
            audioEngine.updateLiveSpeedPitch(updated.speakingSpeed, updated.voicePitch)
            state.copy(customization = updated)
        }
    }

    fun selectVoiceGender(gender: VoiceGender) {
        _uiState.update { state ->
            val currentVoice = VoiceCatalog.findById(state.customization.voiceId)
            val nextVoiceId = if (gender == VoiceGender.ANY || currentVoice.gender == gender) {
                currentVoice.id
            } else {
                VoiceCatalog.personalities.firstOrNull { it.gender == gender }?.id ?: currentVoice.id
            }
            state.copy(
                customization = state.customization.copy(
                    gender = gender,
                    voiceId = nextVoiceId
                )
            )
        }
    }

    fun selectVoice(voice: VoicePersonality) {
        _uiState.update { state ->
            state.copy(
                customization = state.customization.copy(voiceId = voice.id),
                statusMessage = "Selected ${voice.displayName}"
            )
        }
    }

    fun analyzeScript(onAnalyzed: (() -> Unit)? = null) {
        val current = _uiState.value
        if (current.scriptText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter or paste a script before analyzing.") }
            return
        }
        if (current.isAnalyzing || current.isGeneratingAll) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAnalyzing = true,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val result = analyzer.analyzeScript(
                    scriptText = current.scriptText,
                    category = current.selectedCategory,
                    selectedLanguage = current.selectedLanguage,
                    selectedReactionMode = current.selectedReactionMode,
                    exploringMode = current.exploringMode,
                    customization = current.customization
                )
                _uiState.update { state ->
                    state.copy(
                        isAnalyzing = false,
                        title = if (state.projectId.isBlank() && result.suggestedTitle.isNotBlank()) {
                            result.suggestedTitle
                        } else {
                            state.title
                        },
                        detectedLanguage = result.detectedLanguage,
                        analysisSummary = result.overallSummary,
                        scenes = result.scenes,
                        readySceneIndices = emptySet(),
                        combinedAudioReady = false,
                        totalAudioDurationSeconds = result.scenes.sumOf { it.durationSeconds },
                        statusMessage = "Analyzed ${result.scenes.size} scenes (${result.detectedLanguage})"
                    )
                }
                onAnalyzed?.invoke()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script analysis timed out", e)
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "Script analysis timed out. Please try again with a shorter script or check connection."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script analysis failed", e)
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = e.localizedMessage ?: "Failed to analyze script."
                    )
                }
            }
        }
    }

    fun generateFullVoiceover() {
        val current = _uiState.value
        if (current.scriptText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a script first.") }
            return
        }
        if (current.isGeneratingAll || current.isAnalyzing) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingAll = true,
                    generationProgressLabel = "Preparing AI Director...",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                // Step 1: Analyze if scenes are not yet generated
                var scenesToRender = _uiState.value.scenes
                var activeLang = if (_uiState.value.selectedLanguage == LanguageCatalog.AUTO_DETECT) {
                    _uiState.value.detectedLanguage
                } else {
                    _uiState.value.selectedLanguage
                }

                if (scenesToRender.isEmpty()) {
                    _uiState.update { it.copy(generationProgressLabel = "Analyzing script emotions & scenes...") }
                    val analysis = analyzer.analyzeScript(
                        scriptText = _uiState.value.scriptText,
                        category = _uiState.value.selectedCategory,
                        selectedLanguage = _uiState.value.selectedLanguage,
                        selectedReactionMode = _uiState.value.selectedReactionMode,
                        exploringMode = _uiState.value.exploringMode,
                        customization = _uiState.value.customization
                    )
                    scenesToRender = analysis.scenes
                    activeLang = analysis.detectedLanguage
                    _uiState.update { state ->
                        state.copy(
                            title = if (state.projectId.isBlank()) analysis.suggestedTitle else state.title,
                            detectedLanguage = analysis.detectedLanguage,
                            analysisSummary = analysis.overallSummary,
                            scenes = scenesToRender
                        )
                    }
                }

                // Step 2: Synthesize each scene sequentially for consistent voice & progress
                val key = activeAudioKey()
                val pcmChunks = mutableListOf<ByteArray>()
                val updatedScenes = scenesToRender.toMutableList()
                val readySet = mutableSetOf<Int>()

                for (index in scenesToRender.indices) {
                    val scene = updatedScenes[index]
                    _uiState.update {
                        it.copy(
                            generatingSceneIndex = index,
                            generationProgressLabel = "Voicing Scene ${index + 1} of ${scenesToRender.size} (${scene.reaction})..."
                        )
                    }
                    val synthesized = synthesizer.synthesizeScene(
                        scene = scene,
                        languageName = activeLang,
                        category = _uiState.value.selectedCategory,
                        exploringMode = _uiState.value.exploringMode,
                        customization = _uiState.value.customization
                    )
                    audioEngine.savePcm(audioEngine.scenePcmFile(key, index), synthesized.pcmBytes)
                    pcmChunks.add(synthesized.pcmBytes)
                    readySet.add(index)
                    updatedScenes[index] = scene.copy(durationSeconds = synthesized.durationSeconds)
                    _uiState.update {
                        it.copy(
                            scenes = updatedScenes.toList(),
                            readySceneIndices = readySet.toSet()
                        )
                    }
                }

                // Step 3: Stitch all scenes into combined master audio
                _uiState.update { it.copy(generationProgressLabel = "Mastering combined voiceover...") }
                val combinedPcm = audioEngine.stitchScenePcm(
                    scenePcmList = pcmChunks,
                    pauseStyle = _uiState.value.customization.pauseStyle
                )
                audioEngine.savePcm(audioEngine.combinedPcmFile(key), combinedPcm)
                val totalSeconds = combinedPcm.size.toDouble() / (24000.0 * 2.0)

                _uiState.update {
                    it.copy(
                        isGeneratingAll = false,
                        generatingSceneIndex = null,
                        generationProgressLabel = "",
                        combinedAudioReady = true,
                        totalAudioDurationSeconds = totalSeconds,
                        statusMessage = "Voiceover ready! ${updatedScenes.size} scenes mastered."
                    )
                }

                // Auto-start playback so user immediately hears the generated AI actor
                audioEngine.playPcm(
                    pcmBytes = combinedPcm,
                    title = _uiState.value.title.ifBlank { "Master Voiceover" },
                    activeSceneIndex = null,
                    speed = _uiState.value.customization.speakingSpeed,
                    pitch = _uiState.value.customization.voicePitch,
                    scope = viewModelScope
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Full voiceover generation timed out", e)
                _uiState.update {
                    it.copy(
                        isGeneratingAll = false,
                        generatingSceneIndex = null,
                        generationProgressLabel = "",
                        errorMessage = "Voice generation timed out. Some scenes may already be saved—try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voiceover generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingAll = false,
                        generatingSceneIndex = null,
                        generationProgressLabel = "",
                        errorMessage = e.localizedMessage ?: "AI voice generation failed."
                    )
                }
            }
        }
    }

    fun regenerateScene(index: Int) {
        val current = _uiState.value
        val scene = current.scenes.getOrNull(index) ?: return
        if (current.isGeneratingAll || current.generatingSceneIndex != null) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    generatingSceneIndex = index,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            try {
                val activeLang = if (current.selectedLanguage == LanguageCatalog.AUTO_DETECT) {
                    current.detectedLanguage
                } else {
                    current.selectedLanguage
                }
                val synthesized = synthesizer.synthesizeScene(
                    scene = scene,
                    languageName = activeLang,
                    category = current.selectedCategory,
                    exploringMode = current.exploringMode,
                    customization = current.customization
                )
                val key = activeAudioKey()
                audioEngine.savePcm(audioEngine.scenePcmFile(key, index), synthesized.pcmBytes)

                val updatedScenes = current.scenes.toMutableList()
                updatedScenes[index] = scene.copy(durationSeconds = synthesized.durationSeconds)
                val readySet = current.readySceneIndices + index

                // Re-stitch combined master if all scenes are ready
                var combinedReady = current.combinedAudioReady
                var totalDur = updatedScenes.sumOf { it.durationSeconds }
                if (readySet.size == updatedScenes.size) {
                    val chunks = updatedScenes.indices.mapNotNull { idx ->
                        audioEngine.loadPcmIfExists(audioEngine.scenePcmFile(key, idx))
                    }
                    if (chunks.size == updatedScenes.size) {
                        val combinedPcm = audioEngine.stitchScenePcm(
                            chunks,
                            current.customization.pauseStyle
                        )
                        audioEngine.savePcm(audioEngine.combinedPcmFile(key), combinedPcm)
                        combinedReady = true
                        totalDur = combinedPcm.size.toDouble() / (24000.0 * 2.0)
                    }
                }

                _uiState.update {
                    it.copy(
                        scenes = updatedScenes,
                        readySceneIndices = readySet,
                        combinedAudioReady = combinedReady,
                        totalAudioDurationSeconds = totalDur,
                        generatingSceneIndex = null,
                        statusMessage = "Scene ${index + 1} regenerated"
                    )
                }

                audioEngine.playPcm(
                    pcmBytes = synthesized.pcmBytes,
                    title = "Scene ${index + 1}: ${scene.sceneTitle}",
                    activeSceneIndex = index,
                    speed = current.customization.speakingSpeed,
                    pitch = current.customization.voicePitch,
                    scope = viewModelScope
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene regeneration failed", e)
                _uiState.update {
                    it.copy(
                        generatingSceneIndex = null,
                        errorMessage = e.localizedMessage ?: "Failed to regenerate Scene ${index + 1}."
                    )
                }
            }
        }
    }

    fun playScene(index: Int) {
        val current = _uiState.value
        val scene = current.scenes.getOrNull(index) ?: return
        viewModelScope.launch {
            val pcm = audioEngine.loadPcmIfExists(audioEngine.scenePcmFile(activeAudioKey(), index))
            if (pcm == null) {
                regenerateScene(index)
                return@launch
            }
            audioEngine.playPcm(
                pcmBytes = pcm,
                title = "Scene ${index + 1}: ${scene.sceneTitle}",
                activeSceneIndex = index,
                speed = current.customization.speakingSpeed,
                pitch = current.customization.voicePitch,
                scope = viewModelScope
            )
        }
    }

    fun playCombinedMaster() {
        val current = _uiState.value
        viewModelScope.launch {
            val pcm = audioEngine.loadPcmIfExists(audioEngine.combinedPcmFile(activeAudioKey()))
            if (pcm == null) {
                _uiState.update { it.copy(errorMessage = "Generate the AI voiceover first to preview audio.") }
                return@launch
            }
            audioEngine.playPcm(
                pcmBytes = pcm,
                title = current.title.ifBlank { "Master Voiceover" },
                activeSceneIndex = null,
                speed = current.customization.speakingSpeed,
                pitch = current.customization.voicePitch,
                scope = viewModelScope
            )
        }
    }

    fun togglePlayPause() {
        if (!playbackState.value.isLoaded && _uiState.value.combinedAudioReady) {
            playCombinedMaster()
        } else {
            audioEngine.togglePlayPause(viewModelScope)
        }
    }

    fun seekTo(positionMs: Long) {
        audioEngine.seekTo(positionMs)
    }

    fun previewVoice(voice: VoicePersonality) {
        if (_uiState.value.previewingVoiceId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(previewingVoiceId = voice.id, errorMessage = null) }
            try {
                val cached = audioEngine.loadPcmIfExists(audioEngine.previewPcmFile(voice.id))
                val pcm = cached ?: synthesizer.synthesizeVoicePreview(
                    voice = voice,
                    languageName = _uiState.value.selectedLanguage,
                    customization = _uiState.value.customization
                ).pcmBytes.also { fresh ->
                    audioEngine.savePcm(audioEngine.previewPcmFile(voice.id), fresh)
                }

                audioEngine.playPcm(
                    pcmBytes = pcm,
                    title = "Preview: ${voice.displayName}",
                    activeSceneIndex = null,
                    speed = _uiState.value.customization.speakingSpeed,
                    pitch = _uiState.value.customization.voicePitch,
                    scope = viewModelScope
                )
                _uiState.update { it.copy(previewingVoiceId = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice preview failed", e)
                _uiState.update {
                    it.copy(
                        previewingVoiceId = null,
                        errorMessage = e.localizedMessage ?: "Voice preview failed."
                    )
                }
            }
        }
    }

    fun updateSceneText(index: Int, newText: String) {
        _uiState.update { state ->
            val list = state.scenes.toMutableList()
            if (index in list.indices) {
                list[index] = list[index].copy(text = newText, annotatedText = newText)
            }
            state.copy(scenes = list)
        }
    }

    fun updateSceneReaction(index: Int, reactionLabel: String) {
        _uiState.update { state ->
            val list = state.scenes.toMutableList()
            if (index in list.indices) {
                list[index] = list[index].copy(reaction = reactionLabel)
            }
            state.copy(scenes = list)
        }
    }

    fun saveCurrentProject() {
        val current = _uiState.value
        if (current.scriptText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Write a script before saving the project.") }
            return
        }
        if (current.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val oldKey = activeAudioKey()
            val model = ReactionProject(
                id = current.projectId,
                userId = currentUserId,
                title = current.title.ifBlank { "Studio Project" },
                scriptText = current.scriptText,
                category = current.selectedCategory,
                language = current.selectedLanguage,
                detectedLanguage = current.detectedLanguage,
                voiceId = current.customization.voiceId,
                voiceGender = current.customization.gender.label,
                reactionMode = current.selectedReactionMode,
                exploringMode = current.exploringMode,
                speakingSpeed = current.customization.speakingSpeed.toDouble(),
                voicePitch = current.customization.voicePitch.toDouble(),
                emotionIntensity = current.customization.emotionIntensity.toDouble(),
                expressiveness = current.customization.expressiveness.toDouble(),
                voiceStyle = current.customization.voiceStyle,
                pauseStyle = current.customization.pauseStyle,
                pronunciationStyle = current.customization.pronunciationStyle,
                accent = current.customization.accent,
                scenes = current.scenes,
                totalDurationSeconds = current.totalAudioDurationSeconds
            )

            val result = repository.saveProject(model)
            result.fold(
                onSuccess = { savedId ->
                    if (current.projectId.isBlank() && savedId.isNotBlank()) {
                        // Migrate cached draft PCM files to the saved project ID folder
                        migrateCachedAudio(oldKey, savedId, current.scenes.size)
                    }
                    _uiState.update {
                        it.copy(
                            projectId = savedId,
                            isSaving = false,
                            statusMessage = "Project saved to cloud"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.localizedMessage ?: "Failed to save project."
                        )
                    }
                }
            )
        }
    }

    private suspend fun migrateCachedAudio(oldKey: String, newKey: String, sceneCount: Int) {
        if (oldKey == newKey) return
        for (i in 0 until sceneCount) {
            val bytes = audioEngine.loadPcmIfExists(audioEngine.scenePcmFile(oldKey, i))
            if (bytes != null) {
                audioEngine.savePcm(audioEngine.scenePcmFile(newKey, i), bytes)
            }
        }
        val master = audioEngine.loadPcmIfExists(audioEngine.combinedPcmFile(oldKey))
        if (master != null) {
            audioEngine.savePcm(audioEngine.combinedPcmFile(newKey), master)
        }
    }

    fun loadProject(project: ReactionProject, onLoaded: () -> Unit) {
        audioEngine.stop()
        val gender = VoiceGender.entries.firstOrNull {
            it.label.equals(project.voiceGender, ignoreCase = true)
        } ?: VoiceGender.ANY

        _uiState.update {
            StudioUiState(
                projectId = project.id,
                title = project.title,
                scriptText = project.scriptText,
                selectedCategory = project.category,
                selectedLanguage = project.language,
                detectedLanguage = project.detectedLanguage,
                selectedReactionMode = project.reactionMode,
                exploringMode = project.exploringMode,
                customization = VoiceCustomization(
                    gender = gender,
                    voiceId = project.voiceId,
                    speakingSpeed = project.speakingSpeed.toFloat().coerceIn(0.6f, 1.5f),
                    voicePitch = project.voicePitch.toFloat().coerceIn(0.75f, 1.35f),
                    emotionIntensity = project.emotionIntensity.toFloat().coerceIn(0f, 1f),
                    expressiveness = project.expressiveness.toFloat().coerceIn(0f, 1f),
                    voiceStyle = project.voiceStyle,
                    pauseStyle = project.pauseStyle,
                    pronunciationStyle = project.pronunciationStyle,
                    accent = project.accent
                ),
                scenes = project.scenes,
                totalAudioDurationSeconds = project.totalDurationSeconds,
                statusMessage = "Loaded '${project.title}'"
            )
        }

        // Check local audio availability for this project ID
        viewModelScope.launch {
            val key = project.id
            val ready = mutableSetOf<Int>()
            project.scenes.indices.forEach { idx ->
                if (audioEngine.scenePcmFile(key, idx).exists()) ready.add(idx)
            }
            val combinedExists = audioEngine.combinedPcmFile(key).exists()
            _uiState.update {
                it.copy(
                    readySceneIndices = ready,
                    combinedAudioReady = combinedExists
                )
            }
        }
        onLoaded()
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val result = repository.deleteProject(projectId)
            result.fold(
                onSuccess = {
                    if (_uiState.value.projectId == projectId) {
                        _uiState.update { it.copy(projectId = "") }
                    }
                    _uiState.update { it.copy(statusMessage = "Project deleted") }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Failed to delete project.")
                    }
                }
            )
        }
    }

    fun startNewProject() {
        audioEngine.stop()
        _uiState.value = StudioUiState(
            title = "New Studio Voiceover",
            scriptText = "",
            statusMessage = "Started blank project"
        )
    }

    fun exportMp3(onShareIntentReady: ((Intent) -> Unit)? = null) {
        val current = _uiState.value
        if (current.isExporting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            try {
                val key = activeAudioKey()
                val pcm = audioEngine.loadPcmIfExists(audioEngine.combinedPcmFile(key))
                    ?: throw IllegalStateException("Please generate AI voiceover before downloading MP3.")
                val exportResult = audioEngine.exportMp3(
                    pcmBytes = pcm,
                    title = current.title
                )
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        lastExportResult = exportResult,
                        statusMessage = if (exportResult.savedToMediaStore) {
                            "Saved ${exportResult.fileName} to Music/AI Reaction Studio"
                        } else {
                            "MP3 ready: ${exportResult.fileName}"
                        }
                    )
                }
                if (onShareIntentReady != null) {
                    onShareIntentReady(audioEngine.buildShareMp3Intent(exportResult))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MP3 export failed", e)
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        errorMessage = e.localizedMessage ?: "Failed to export MP3."
                    )
                }
            }
        }
    }

    fun shareLastExport(): Intent? {
        val last = _uiState.value.lastExportResult ?: return null
        return audioEngine.buildShareMp3Intent(last)
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.stop()
    }

    private companion object {
        const val TAG = "StudioViewModel"
    }
}
