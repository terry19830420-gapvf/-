package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun AnimatedWaveformBar(
    rmsLevel: Float,
    color: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 18,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform_phase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "waveform_phase_val",
    )

    Canvas(modifier = modifier) {
        val gap = size.width / (barCount * 2f)
        val barWidth = gap.coerceAtLeast(4f)
        val totalWidth = barCount * barWidth + (barCount - 1) * gap
        val startX = (size.width - totalWidth) / 2f
        val centerY = size.height / 2f
        val energy = (0.28f + rmsLevel * 0.72f).coerceIn(0.28f, 1f)

        for (i in 0 until barCount) {
            val positionFactor = sin((i.toFloat() / (barCount - 1)) * PI).toFloat()
            val wave = (sin(phase + i * 0.55f) * 0.5f + 0.5f)
            val heightFraction = (0.18f + wave * energy * positionFactor * 0.82f).coerceIn(0.14f, 0.96f)
            val barHeight = size.height * heightFraction
            val x = startX + i * (barWidth + gap)
            drawRoundRect(
                color = color.copy(alpha = 0.55f + 0.45f * positionFactor),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
