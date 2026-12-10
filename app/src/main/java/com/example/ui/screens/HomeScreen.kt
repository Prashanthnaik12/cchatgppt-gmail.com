package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AssistantState
import com.example.service.vosk.VoskEngineState
import com.example.ui.components.GlassCard
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentRed
import com.example.ui.theme.AccentYellow
import com.example.ui.theme.FrostedBg
import com.example.ui.theme.FrostedBlue
import com.example.ui.theme.FrostedCardBorder
import com.example.ui.theme.FrostedGradientEnd
import com.example.ui.theme.FrostedGradientStart
import com.example.ui.theme.FrostedPurple
import com.example.ui.theme.FrostedSurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AssistantViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: AssistantViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by viewModel.assistantState.collectAsStateWithLifecycle()
    val spokenText by viewModel.currentSpokenText.collectAsStateWithLifecycle()
    val statusNotice by viewModel.statusNotice.collectAsStateWithLifecycle()
    val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
    val amplitude by viewModel.audioAmplitude.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val voskState by viewModel.voskEngineState.collectAsStateWithLifecycle()

    var manualQueryInput by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setStatusNotice(null)
            viewModel.triggerWakeWord()
        } else {
            viewModel.setStatusNotice("Microphone permission is needed for voice input. You can grant it anytime or type commands below.")
        }
    }

    val statusBadgeText = when {
        state == AssistantState.LISTENING -> "Listening..."
        state == AssistantState.SPEAKING -> "Speaking..."
        voskState is VoskEngineState.Ready && settings.voskEnabled -> "Vosk Offline"
        voskState is VoskEngineState.LoadingModel -> "Loading Model..."
        else -> "System STT"
    }

    val statusDotColor = when {
        state == AssistantState.LISTENING -> FrostedBlue
        state == AssistantState.SPEAKING -> AccentGreen
        voskState is VoskEngineState.Ready && settings.voskEnabled -> AccentGreen
        else -> AccentYellow
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FrostedBg)
    ) {
        // Ambient Mesh Glow Background Spots
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x402563EB), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.12f),
                    radius = size.width * 0.85f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x407E22CE), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.78f),
                    radius = size.width * 0.9f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Header & Active Engine Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hi Mama",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Offline Voice Assistant",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                }

                // Status Pill
                Surface(
                    shape = CircleShape,
                    color = FrostedSurfaceCard,
                    border = BorderStroke(1.dp, FrostedCardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Sound Waveform Visualizer
            VoiceWaveformVisualizer(
                state = state,
                amplitude = amplitude,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // 3. Status Text Banner
            Text(
                text = when (state) {
                    AssistantState.IDLE -> "Tap the mic and speak your command"
                    AssistantState.WAKE_WORD_DETECTED -> "Preparing microphone..."
                    AssistantState.LISTENING -> "Listening for voice command..."
                    AssistantState.PROCESSING -> "Processing command offline..."
                    AssistantState.SPEAKING -> "Hi Mama is responding..."
                },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = if (state == AssistantState.LISTENING) FrostedBlue else TextSecondary
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Large Glowing Floating Mic Activation Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    FrostedBlue.copy(alpha = 0.35f),
                                    FrostedPurple.copy(alpha = 0.15f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.linearGradient(
                                colors = if (state == AssistantState.LISTENING) {
                                    listOf(FrostedBlue, FrostedPurple)
                                } else {
                                    listOf(FrostedGradientStart, FrostedGradientEnd)
                                }
                            )
                        )
                        .border(1.5.dp, Color(0x66FFFFFF), CircleShape)
                        .clickable {
                            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING || state == AssistantState.WAKE_WORD_DETECTED) {
                                viewModel.cancelListening()
                            } else {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    viewModel.triggerWakeWord()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                        .testTag("floating_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state == AssistantState.LISTENING) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (state == AssistantState.LISTENING) "Stop Listening" else "Start Listening",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }

            // Optional Notice Banner (e.g. permission or recognizer feedback)
            if (!statusNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(
                    borderColor = AccentYellow.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_notice_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Status notice",
                            tint = AccentYellow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = statusNotice ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5. Spoken Command Transcript & Action Result Card
            if (spokenText.isNotBlank() || lastResult != null) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("result_card")
                ) {
                    Column {
                        if (spokenText.isNotBlank()) {
                            Text(
                                text = "YOU SAID:",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = FrostedBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "\"$spokenText\"",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
                            )
                        }

                        lastResult?.let { res ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (res.isSuccess) AccentGreen.copy(alpha = 0.2f) else AccentRed.copy(alpha = 0.2f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (res.isSuccess) AccentGreen else AccentRed
                                    )
                                ) {
                                    Text(
                                        text = res.category.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (res.isSuccess) AccentGreen else AccentRed,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.speakLastResult() },
                                    modifier = Modifier.testTag("repeat_speech_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = "Repeat Spoken Response",
                                        tint = FrostedBlue
                                    )
                                }
                            }

                            Text(
                                text = res.spokenResponse,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = TextPrimary,
                                    fontSize = 15.sp
                                ),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 6. Typed Voice Fallback Input
            val submitManualQuery = {
                if (manualQueryInput.isNotBlank()) {
                    viewModel.processVoiceInput(manualQueryInput)
                    manualQueryInput = ""
                }
            }
            GlassCard {
                Column {
                    Text(
                        text = "TYPE VOICE COMMAND:",
                        style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = manualQueryInput,
                            onValueChange = { manualQueryInput = it },
                            placeholder = { Text("e.g. Call Mom, Play music, Set alarm...", color = TextSecondary) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_command_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FrostedBlue,
                                unfocusedBorderColor = FrostedCardBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedContainerColor = Color(0x0AFFFFFF),
                                unfocusedContainerColor = Color(0x0AFFFFFF)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitManualQuery() })
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = submitManualQuery,
                            colors = ButtonDefaults.buttonColors(containerColor = FrostedPurple),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("send_command_button")
                        ) {
                            Text("Run", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 7. Quick Action Voice Command Shortcuts
            Text(
                text = "QUICK VOICE COMMANDS",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickCommandPill("Play music", Icons.Default.MusicNote) { viewModel.processVoiceInput("Play music") }
                QuickCommandPill("Call Mom", Icons.Default.Call) { viewModel.processVoiceInput("Call Mom") }
                QuickCommandPill("Send SMS to Dad", Icons.Default.Sms) { viewModel.processVoiceInput("Send SMS to Dad") }
                QuickCommandPill("Flashlight On", Icons.Default.FlashlightOn) { viewModel.processVoiceInput("Turn on flashlight") }
                QuickCommandPill("10 plus 20", Icons.Default.Calculate) { viewModel.processVoiceInput("10 plus 20") }
                QuickCommandPill("Open WhatsApp", Icons.Default.RecordVoiceOver) { viewModel.processVoiceInput("Open WhatsApp") }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 8. Emergency SOS Quick Action Card
            GlassCard(
                borderColor = AccentRed.copy(alpha = 0.5f),
                modifier = Modifier
                    .clickable { viewModel.processVoiceInput("Emergency SOS") }
                    .testTag("emergency_sos_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(AccentRed.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Emergency SOS",
                            tint = AccentRed
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "EMERGENCY SOS",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = AccentRed,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Tap or say 'Emergency' to immediately call your emergency contact",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun QuickCommandPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = FrostedSurfaceCard,
        border = BorderStroke(1.dp, FrostedCardBorder),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = FrostedBlue,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}
