package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.VoiceCatalog
import com.example.model.VoiceCustomization
import com.example.model.VoiceGender
import com.example.model.VoiceOptionCatalog
import com.example.model.VoicePersonality
import com.example.ui.components.StudioDropdownField
import com.example.viewmodel.StudioUiState

@Composable
fun VoiceLibraryScreen(
    uiState: StudioUiState,
    onSelectGender: (VoiceGender) -> Unit,
    onSelectVoice: (VoicePersonality) -> Unit,
    onPreviewVoice: (VoicePersonality) -> Unit,
    onUpdateCustomization: ((VoiceCustomization) -> VoiceCustomization) -> Unit,
    modifier: Modifier = Modifier
) {
    val custom = uiState.customization
    val filteredVoices = VoiceCatalog.personalities.filter {
        custom.gender == VoiceGender.ANY || it.gender == custom.gender
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Advanced Voice Customization Panel (10 Controls)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Advanced Voice Customization",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // 1. Male / Female / Any Filter
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Voice Gender",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VoiceGender.entries.forEach { gender ->
                                    FilterChip(
                                        selected = custom.gender == gender,
                                        onClick = { onSelectGender(gender) },
                                        label = { Text(gender.label) },
                                        modifier = Modifier.testTag("gender_chip_${gender.label.lowercase()}")
                                    )
                                }
                            }
                        }

                        // 2. Speaking Speed
                        SliderControlRow(
                            label = "Speaking Speed",
                            valueDisplay = "${String.format("%.2fx", custom.speakingSpeed)}",
                            value = custom.speakingSpeed,
                            valueRange = 0.6f..1.5f,
                            onValueChange = { speed ->
                                onUpdateCustomization { it.copy(speakingSpeed = speed) }
                            },
                            testTag = "speed_slider"
                        )

                        // 3. Voice Pitch
                        SliderControlRow(
                            label = "Voice Pitch",
                            valueDisplay = "${String.format("%.2fx", custom.voicePitch)}",
                            value = custom.voicePitch,
                            valueRange = 0.75f..1.35f,
                            onValueChange = { pitch ->
                                onUpdateCustomization { it.copy(voicePitch = pitch) }
                            },
                            testTag = "pitch_slider"
                        )

                        // 4. Emotion Intensity
                        SliderControlRow(
                            label = "Emotion Intensity",
                            valueDisplay = "${(custom.emotionIntensity * 100).toInt()}%",
                            value = custom.emotionIntensity,
                            valueRange = 0.2f..1.0f,
                            onValueChange = { intensity ->
                                onUpdateCustomization { it.copy(emotionIntensity = intensity) }
                            },
                            testTag = "emotion_intensity_slider"
                        )

                        // 5. Expressiveness
                        SliderControlRow(
                            label = "Expressiveness",
                            valueDisplay = "${(custom.expressiveness * 100).toInt()}%",
                            value = custom.expressiveness,
                            valueRange = 0.2f..1.0f,
                            onValueChange = { expr ->
                                onUpdateCustomization { it.copy(expressiveness = expr) }
                            },
                            testTag = "expressiveness_slider"
                        )

                        // 6-9. Style, Pauses, Pronunciation, Accent
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudioDropdownField(
                                label = "Voice Style",
                                selectedValue = custom.voiceStyle,
                                options = VoiceOptionCatalog.voiceStyles,
                                onSelect = { style ->
                                    onUpdateCustomization { it.copy(voiceStyle = style) }
                                },
                                testTag = "voice_style_dropdown",
                                modifier = Modifier.weight(1f)
                            )
                            StudioDropdownField(
                                label = "Natural Pauses",
                                selectedValue = custom.pauseStyle,
                                options = VoiceOptionCatalog.pauseStyles,
                                onSelect = { pause ->
                                    onUpdateCustomization { it.copy(pauseStyle = pause) }
                                },
                                testTag = "pause_style_dropdown",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudioDropdownField(
                                label = "Pronunciation",
                                selectedValue = custom.pronunciationStyle,
                                options = VoiceOptionCatalog.pronunciationStyles,
                                onSelect = { pron ->
                                    onUpdateCustomization { it.copy(pronunciationStyle = pron) }
                                },
                                testTag = "pronunciation_dropdown",
                                modifier = Modifier.weight(1f)
                            )
                            StudioDropdownField(
                                label = "Accent Selection",
                                selectedValue = custom.accent,
                                options = VoiceOptionCatalog.accents,
                                onSelect = { acc ->
                                    onUpdateCustomization { it.copy(accent = acc) }
                                },
                                leadingIcon = Icons.Rounded.Public,
                                testTag = "accent_dropdown",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Section Header: Professional Voice Library
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Professional Voice Library (${filteredVoices.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // 12 Voice Personalities with Preview & Select
            items(filteredVoices, key = { it.id }) { voice ->
                val isSelected = custom.voiceId == voice.id
                val isPreviewing = uiState.previewingVoiceId == voice.id

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    onClick = { onSelectVoice(voice) },
                    modifier = Modifier.testTag("voice_card_${voice.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isSelected) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected voice",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${voice.gender.label} • ${voice.roleTag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }

                            OutlinedButton(
                                onClick = { onPreviewVoice(voice) },
                                enabled = uiState.previewingVoiceId == null,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("preview_voice_button_${voice.id}")
                            ) {
                                if (isPreviewing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Loading")
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Preview ${voice.displayName}",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Preview")
                                }
                            }
                        }

                        Text(
                            text = voice.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = "\"${voice.sampleLine}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderControlRow(
    label: String,
    valueDisplay: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueDisplay,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
