package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.vosk.ModelDownloadState
import com.example.service.vosk.VoskEngineState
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
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val downloadStates by viewModel.voskDownloadStates.collectAsStateWithLifecycle()
    val voskEngineState by viewModel.voskEngineState.collectAsStateWithLifecycle()
    val availableModels = viewModel.availableVoskModels

    var permissionRefreshTick by remember { mutableIntStateOf(0) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionRefreshTick++
    }

    val engineBadge = when {
        !settings.voskEnabled -> Triple("SYSTEM STT", AccentYellow, AccentYellow.copy(alpha = 0.2f))
        voskEngineState is VoskEngineState.Ready || voskEngineState is VoskEngineState.Listening ->
            Triple("VOSK READY", AccentGreen, AccentGreen.copy(alpha = 0.2f))
        voskEngineState is VoskEngineState.LoadingModel ->
            Triple("LOADING...", FrostedBlue, FrostedBlue.copy(alpha = 0.2f))
        voskEngineState is VoskEngineState.Error ->
            Triple("FALLBACK STT", AccentRed, AccentRed.copy(alpha = 0.2f))
        else ->
            Triple("SYSTEM STT", AccentYellow, AccentYellow.copy(alpha = 0.2f))
    }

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
                        text = "Download an offline Vosk acoustic model below for 100% local recognition, or use Android's built-in speech recognizer automatically.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Active Engine Status Banner
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x152563EB),
                        border = BorderStroke(1.dp, FrostedBlue.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SELECTED LANGUAGE MODEL",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                                )
                                val activeModelInfo = availableModels.find { it.id == settings.voskModelId }
                                Text(
                                    text = "${activeModelInfo?.flagEmoji ?: "🇺🇸"} ${activeModelInfo?.languageName ?: "English (US)"}",
                                    style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = when (voskEngineState) {
                                        is VoskEngineState.ModelNotDownloaded -> "Not downloaded — using system speech recognizer"
                                        is VoskEngineState.Error -> (voskEngineState as VoskEngineState.Error).message
                                        else -> activeModelInfo?.modelName ?: "vosk-model-small-en-us-0.15"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                shape = CircleShape,
                                color = engineBadge.third,
                                border = BorderStroke(1.dp, engineBadge.second)
                            ) {
                                Text(
                                    text = engineBadge.first,
                                    style = MaterialTheme.typography.labelSmall.copy(color = engineBadge.second, fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "DOWNLOADABLE LANGUAGE MODELS",
                        style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Download offline acoustic models (requires internet once during download).",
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
                        label = { Text("Assistant Name / Trigger Label", color = TextSecondary) },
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
                        Column(modifier = Modifier.weight(1f)) {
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
                        Text("Voice Speed: ${String.format(Locale.US, "%.1f", settings.voiceSpeed)}x", color = TextPrimary)
                        Slider(
                            value = settings.voiceSpeed,
                            onValueChange = { viewModel.updateSettings(settings.copy(voiceSpeed = it)) },
                            valueRange = 0.5f..2.0f,
                            colors = SliderDefaults.colors(thumbColor = FrostedBlue, activeTrackColor = FrostedPurple)
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Voice Pitch: ${String.format(Locale.US, "%.1f", settings.voicePitch)}x", color = TextPrimary)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Prefer Offline Recognition", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Request offline speech processing when available", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ready Notification on Boot", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Show quick-launch notification after device restarts", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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

            // 6. Permissions Status Card
            GlassCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = "Permissions", tint = FrostedBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DEVICE PERMISSIONS",
                            style = MaterialTheme.typography.labelMedium.copy(color = FrostedBlue, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    // Read permissionRefreshTick so rows recompose after user grants a permission
                    @Suppress("UNUSED_EXPRESSION")
                    permissionRefreshTick

                    PermissionRow(
                        label = "Microphone (Voice Commands)",
                        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
                        onGrant = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                    PermissionRow(
                        label = "Contacts (Voice Calling)",
                        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED,
                        onGrant = { permissionLauncher.launch(Manifest.permission.READ_CONTACTS) }
                    )
                    PermissionRow(
                        label = "Phone Calls (Direct Dial)",
                        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED,
                        onGrant = { permissionLauncher.launch(Manifest.permission.CALL_PHONE) }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionRow(
                            label = "Notifications (Listening Status)",
                            granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
                            onGrant = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary),
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Text(
                text = "Granted",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = AccentGreen,
                    fontWeight = FontWeight.Bold
                )
            )
        } else {
            Button(
                onClick = onGrant,
                colors = ButtonDefaults.buttonColors(containerColor = FrostedPurple),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Grant", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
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
        border = BorderStroke(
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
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

                Spacer(modifier = Modifier.width(8.dp))

                when (downloadState) {
                    is ModelDownloadState.Downloading -> {
                        Text(
                            text = "${downloadState.progressPercent}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = FrostedBlue,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    is ModelDownloadState.Installed -> {
                        if (isSelected) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = FrostedBlue.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, FrostedBlue)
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
                                IconButton(onClick = onDelete) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete model",
                                        tint = AccentRed.copy(alpha = 0.8f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = onSelect,
                                    colors = ButtonDefaults.buttonColors(containerColor = FrostedPurple),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.testTag("select_model_${model.id}")
                                ) {
                                    Text("Select", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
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
                    is ModelDownloadState.Error,
                    is ModelDownloadState.NotDownloaded -> {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = FrostedSurfaceCard),
                            border = BorderStroke(1.dp, FrostedBlue),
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
                            Text(
                                text = if (downloadState is ModelDownloadState.Error) "Retry" else "Download",
                                color = FrostedBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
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
            } else if (downloadState is ModelDownloadState.Error) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = downloadState.message,
                    style = MaterialTheme.typography.bodySmall.copy(color = AccentRed, fontSize = 11.sp)
                )
            }
        }
    }
}
