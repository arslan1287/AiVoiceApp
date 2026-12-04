package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.PlaybackState
import com.example.model.ReactionType
import com.example.ui.components.AudioPlayerDeck
import com.example.ui.components.ReactionBadge
import com.example.ui.components.StudioDropdownField
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScenesDirectorScreen(
    uiState: StudioUiState,
    playbackState: PlaybackState,
    onAnalyzeText: () -> Unit,
    onGenerateAll: () -> Unit,
    onUpdateSceneText: (Int, String) -> Unit,
    onUpdateSceneReaction: (Int, String) -> Unit,
    onPlayScene: (Int) -> Unit,
    onRegenerateScene: (Int) -> Unit,
    onPlayMaster: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onDownloadMp3: () -> Unit,
    onShareMp3: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reactionChoices = ReactionType.entries.map { it.displayName }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (uiState.scenes.isEmpty()) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MovieFilter,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No Scenes Analyzed Yet",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tap Analyze Script to split your text into expressive scenes with automatic AI emotion detection and acting cues.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onAnalyzeText,
                    enabled = !uiState.isAnalyzing && uiState.scriptText.isNotBlank(),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("scenes_empty_analyze_button")
                ) {
                    if (uiState.isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analyzing Script...")
                    } else {
                        Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analyze Script Now")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Scene-by-Scene Voice Director",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${uiState.scenes.size} scenes • Language: ${uiState.detectedLanguage} • Ready: ${uiState.readySceneIndices.size}/${uiState.scenes.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (uiState.analysisSummary.isNotBlank()) {
                                Text(
                                    text = uiState.analysisSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Button(
                                onClick = onGenerateAll,
                                enabled = !uiState.isGeneratingAll && !uiState.isAnalyzing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("scenes_generate_all_button")
                            ) {
                                if (uiState.isGeneratingAll) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(uiState.generationProgressLabel.ifBlank { "Generating..." })
                                } else {
                                    Icon(imageVector = Icons.Rounded.GraphicEq, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate & Combine All Scenes")
                                }
                            }
                        }
                    }
                }

                itemsIndexed(uiState.scenes, key = { idx, _ -> idx }) { index, scene ->
                    val isAudioReady = index in uiState.readySceneIndices
                    val isGeneratingThis = uiState.generatingSceneIndex == index
                    val isPlayingThis = playbackState.isPlaying && playbackState.activeSceneIndex == index

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(
                            1.dp,
                            if (isPlayingThis) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "SCENE ${index + 1} • ${scene.sceneTitle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isAudioReady) {
                                            "Audio Ready (${String.format("%.1fs", scene.durationSeconds)})"
                                        } else {
                                            "Est. ${String.format("%.1fs", scene.durationSeconds)} • Not yet voiced"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAudioReady) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ReactionBadge(reactionLabel = scene.reaction)
                            }

                            OutlinedTextField(
                                value = scene.text,
                                onValueChange = { onUpdateSceneText(index, it) },
                                label = { Text("Scene Script (editable)") },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scene_text_input_$index")
                            )

                            StudioDropdownField(
                                label = "Scene Reaction Override",
                                selectedValue = scene.reaction,
                                options = reactionChoices,
                                onSelect = { onUpdateSceneReaction(index, it) },
                                testTag = "scene_reaction_dropdown_$index"
                            )

                            if (scene.voiceDirection.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = "Director Cue: ${scene.voiceDirection}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (scene.emphasisKeywords.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    scene.emphasisKeywords.forEach { kw ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                        ) {
                                            Text(
                                                text = "★ $kw",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onRegenerateScene(index) },
                                    enabled = !uiState.isGeneratingAll && uiState.generatingSceneIndex == null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("regenerate_scene_button_$index")
                                ) {
                                    if (isGeneratingThis) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Voicing...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isAudioReady) "Regenerate" else "Generate Scene")
                                    }
                                }

                                Button(
                                    onClick = { onPlayScene(index) },
                                    enabled = !uiState.isGeneratingAll && uiState.generatingSceneIndex == null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("play_scene_button_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isPlayingThis) "Playing..." else "Play Scene")
                                }
                            }
                        }
                    }
                }

                item {
                    AudioPlayerDeck(
                        playbackState = playbackState,
                        hasMasterAudio = uiState.combinedAudioReady,
                        isExporting = uiState.isExporting,
                        hasExportedShare = uiState.lastExportResult != null,
                        onPlayMaster = onPlayMaster,
                        onTogglePlayPause = onTogglePlayPause,
                        onSeek = onSeek,
                        onDownloadMp3 = onDownloadMp3,
                        onShareMp3 = onShareMp3
                    )
                }
            }
        }
    }
}
