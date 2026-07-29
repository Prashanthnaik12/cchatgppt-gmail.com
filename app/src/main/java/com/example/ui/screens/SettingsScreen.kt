package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.vosk.ModelDownloadState
import com.example.service.vosk.VoskModelInfo
import com.example.ui.components.GlassCard
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentRed
import com.example.ui.theme.AccentYellow
import com.example.ui.theme.FrostedBg
import com.example.ui.theme.FrostedBlue
import com.example.ui.theme.FrostedCardBorder
import com.example.ui.theme.FrostedPurple
import com.example.ui.theme.FrostedSurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AssistantViewModel

@Composable
fun SettingsScreen(
    viewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val downloadStates by viewModel.voskDownloadStates.collectAsStateWithLifecycle()
    val availableModels = viewModel.availableVoskModels

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FrostedBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x352563EB), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.1f),
                    radius = size.width * 0.85f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x357E22CE), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.8f),
                    radius = size.width * 0.9f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Assistant Settings",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = "Configure wake word, Vosk STT models, & permissions",
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Vosk Speech-to-Text Engine & Language Model Downloader Card
            GlassCard {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Vosk STT Engine",
                                tint = FrostedBlue
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "VOSK OFFLINE SPEECH ENGINE",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = FrostedBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Switch(
                            checked = settings.voskEnabled,
                            onCheckedChange = { viewModel.updateSettings(settings.copy(voskEnabled = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = FrostedBlue, checkedTrackColor = FrostedPurple),
                            modifier = Modifier.testTag("vosk_enable_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "High-accuracy, 100% offline speech recognition powered by Alphacephei Vosk neural engine.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Active Engine Status Banner
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x152563EB),
                        border = androidx.compose.foundation.BorderStroke(1.dp, FrostedBlue.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "ACTIVE STT LANGUAGE MODEL",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                                )
                                val activeModelInfo = availableModels.find { it.id == settings.voskModelId }
                                Text(
                                    text = "${activeModelInfo?.flagEmoji ?: "🇺🇸"} ${activeModelInfo?.languageName ?: "English (US)"}",
                                    style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = activeModelInfo?.modelName ?: "vosk-model-small-en-us-0.15",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = AccentGreen.copy(alpha = 0.2f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AccentGreen)
                            ) {
                                Text(
                                    text = "READY",
                                    style = MaterialTheme.typography.labelSmall.copy(color = AccentGreen, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Downloadable Language Models List
                    Text(
                        text = "DOWNLOADABLE LANGUAGE MODELS",
                        style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Download offline acoustic models for additional languages.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableModels.forEach { model ->
                            val downloadState = downloadStates[model.id] ?: ModelDownloadState.NotDownloaded
                            val isSelected = settings.voskModelId == model.id

                            VoskModelItemCard(
                                model = model,
                                isSelected = isSelected,
                                downloadState = downloadState,
                                onSelect = { viewModel.selectVoskLanguageModel(model.id) },
                                onDownload = { viewModel.downloadVoskModel(model.id) },
                                onDelete = { viewModel.deleteVoskModel(model.id) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Wake Word Settings
            GlassCard {
                Column {
                    Text(
                        text = "WAKE WORD CONFIGURATION",
                        style = MaterialTheme.typography.labelMedium.copy(color = FrostedBlue, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.wakeWord,
                        onValueChange = { viewModel.updateSettings(settings.copy(wakeWord = it)) },
                        label = { Text("Offline Wake Word", color = TextSecondary) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wake_word_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FrostedBlue,
                            unfocusedBorderColor = FrostedCardBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = Color(0x0AFFFFFF),
                            unfocusedContainerColor = Color(0x0AFFFFFF)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Detection Sensitivity: ${(settings.wakeWordSensitivity * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                    )
                    Slider(
                        value = settings.wakeWordSensitivity,
                        onValueChange = { viewModel.updateSettings(settings.copy(wakeWordSensitivity = it)) },
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = FrostedBlue,
                            activeTrackColor = FrostedPurple
                        ),
                        modifier = Modifier.testTag("sensitivity_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Voice Feedback & Speed/Pitch
            GlassCard {
                Column {
                    Text(
                        text = "VOICE FEEDBACK (TTS)",
                        style = MaterialTheme.typography.labelMedium.copy(color = FrostedBlue, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Spoken Voice Feedback", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Speak offline responses using TTS", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.voiceFeedbackEnabled,
                            onCheckedChange = { viewModel.updateSettings(settings.copy(voiceFeedbackEnabled = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = FrostedBlue, checkedTrackColor = FrostedPurple),
                            modifier = Modifier.testTag("voice_feedback_switch")
                        )
                    }

                    if (settings.voiceFeedbackEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Voice Speed: ${String.format("%.1f", settings.voiceSpeed)}x", color = TextPrimary)
                        Slider(
                            value = settings.voiceSpeed,
                            onValueChange = { viewModel.updateSettings(settings.copy(voiceSpeed = it)) },
                            valueRange = 0.5f..2.0f,
                            colors = SliderDefaults.colors(thumbColor = FrostedBlue, activeTrackColor = FrostedPurple)
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Voice Pitch: ${String.format("%.1f", settings.voicePitch)}x", color = TextPrimary)
                        Slider(
                            value = settings.voicePitch,
                            onValueChange = { viewModel.updateSettings(settings.copy(voicePitch = it)) },
                            valueRange = 0.5f..1.8f,
                            colors = SliderDefaults.colors(thumbColor = FrostedBlue, activeTrackColor = FrostedPurple)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. System & Privacy Controls
            GlassCard {
                Column {
                    Text(
                        text = "SYSTEM & PRIVACY CONTROLS",
                        style = MaterialTheme.typography.labelMedium.copy(color = FrostedBlue, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("100% Offline Mode Only", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Block cloud tracking & network requests", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.offlineOnlyMode,
                            onCheckedChange = { viewModel.updateSettings(settings.copy(offlineOnlyMode = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = AccentGreen, checkedTrackColor = FrostedPurple)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Auto Start on Device Boot", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Launch listener when phone powers on", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = settings.autoStartOnBoot,
                            onCheckedChange = { viewModel.updateSettings(settings.copy(autoStartOnBoot = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = FrostedBlue, checkedTrackColor = FrostedPurple)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Emergency Contacts
            GlassCard {
                Column {
                    Text(
                        text = "EMERGENCY SOS CONTACT",
                        style = MaterialTheme.typography.labelMedium.copy(color = FrostedBlue, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.emergencyContactName,
                        onValueChange = { viewModel.updateSettings(settings.copy(emergencyContactName = it)) },
                        label = { Text("Emergency Contact Name (e.g. Mom)", color = TextSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FrostedBlue,
                            unfocusedBorderColor = FrostedCardBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = Color(0x0AFFFFFF),
                            unfocusedContainerColor = Color(0x0AFFFFFF)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.emergencyContactNumber,
                        onValueChange = { viewModel.updateSettings(settings.copy(emergencyContactNumber = it)) },
                        label = { Text("Emergency Phone Number (e.g. 911)", color = TextSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FrostedBlue,
                            unfocusedBorderColor = FrostedCardBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = Color(0x0AFFFFFF),
                            unfocusedContainerColor = Color(0x0AFFFFFF)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 6. Optional Services & Permissions Guide
            GlassCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Accessibility, contentDescription = "Accessibility", tint = AccentYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "OPTIONAL ACCESSIBILITY SERVICE",
                            style = MaterialTheme.typography.labelMedium.copy(color = AccentYellow, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Enable Accessibility Service to allow Hi Mama to perform hands-free device actions like clicking buttons or answering calls automatically.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = FrostedSurfaceCard),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, FrostedCardBorder)
                    ) {
                        Text("Open Accessibility Settings", color = TextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun VoskModelItemCard(
    model: VoskModelInfo,
    isSelected: Boolean,
    downloadState: ModelDownloadState,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color(0x202563EB) else FrostedSurfaceCard,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isSelected) FrostedBlue else FrostedCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vosk_model_card_${model.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = model.flagEmoji, fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = model.languageName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            if (model.isDefault) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "(Default)",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                                )
                            }
                        }
                        Text(
                            text = "${model.modelName} • ~${model.sizeMb} MB",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        )
                    }
                }

                when {
                    isSelected -> {
                        Surface(
                            shape = CircleShape,
                            color = FrostedBlue.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, FrostedBlue)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Active Model",
                                    tint = FrostedBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Active",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = FrostedBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                    downloadState is ModelDownloadState.Installed -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = onSelect,
                                colors = ButtonDefaults.buttonColors(containerColor = FrostedPurple),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("select_model_${model.id}")
                            ) {
                                Text("Select", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (!model.isDefault) {
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(onClick = onDelete) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete model",
                                        tint = AccentRed.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    downloadState is ModelDownloadState.Downloading -> {
                        Text(
                            text = "${downloadState.progressPercent}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = FrostedBlue,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    else -> {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = FrostedSurfaceCard),
                            border = androidx.compose.foundation.BorderStroke(1.dp, FrostedBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("download_model_${model.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = "Download Model",
                                tint = FrostedBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download", color = FrostedBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (downloadState is ModelDownloadState.Downloading) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { downloadState.progressPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = FrostedBlue,
                    trackColor = Color(0x332563EB)
                )
            }
        }
    }
}
