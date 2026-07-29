package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.AssistantState
import com.example.ui.theme.FrostedBlue
import com.example.ui.theme.FrostedPurple
import kotlin.math.sin

@Composable
fun VoiceWaveformVisualizer(
    state: AssistantState,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave_anim")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val phaseShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase_shift"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.height * 0.42f

            // 1. Concentric Ripple Rings
            val ringColor = when (state) {
                AssistantState.LISTENING -> FrostedBlue
                AssistantState.WAKE_WORD_DETECTED -> FrostedPurple
                AssistantState.SPEAKING -> Color(0xFF10B981)
                AssistantState.PROCESSING -> Color(0xFFF59E0B)
                AssistantState.IDLE -> FrostedPurple.copy(alpha = 0.3f)
            }

            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                for (i in 1..3) {
                    val radius = maxRadius * (0.3f + 0.25f * i) * (1f + amplitude * 0.3f * pulseScale)
                    drawCircle(
                        color = ringColor.copy(alpha = (0.35f / i) * (0.5f + amplitude * 0.5f)),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
            }

            // 2. Center Glowing Core
            val coreRadius = maxRadius * 0.35f * (1f + amplitude * 0.2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor, ringColor.copy(alpha = 0.1f), Color.Transparent),
                    center = center,
                    radius = coreRadius * 1.8f
                ),
                radius = coreRadius * 1.8f,
                center = center
            )

            drawCircle(
                color = ringColor,
                radius = coreRadius,
                center = center
            )

            // 3. Frequency Waveform Bars across the Canvas
            val barCount = 32
            val barWidth = size.width / (barCount * 1.6f)
            val startX = (size.width - (barCount * barWidth * 1.4f)) / 2f

            for (i in 0 until barCount) {
                val x = startX + i * barWidth * 1.4f
                val sineValue = sin(i * 0.3f + phaseShift)
                val barHeight = if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                    (size.height * 0.35f) * (0.15f + amplitude * 0.85f * (0.5f + 0.5f * sineValue))
                } else {
                    (size.height * 0.08f) * (0.3f + 0.7f * sineValue)
                }

                val topY = center.y - barHeight / 2f
                val bottomY = center.y + barHeight / 2f

                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(FrostedBlue, FrostedPurple)
                    ),
                    start = Offset(x, topY),
                    end = Offset(x, bottomY),
                    strokeWidth = barWidth * 0.7f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

