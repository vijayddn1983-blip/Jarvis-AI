package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.OrbPhase
import com.example.ui.theme.AbyssBackground
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.NeuralBlue
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcWaveformOrb(
    phase: OrbPhase,
    rmsLevel: Float,
    orbSize: Dp,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "jarvis_orb_anim")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    OrbPhase.THINKING, OrbPhase.EXECUTING -> 3400
                    OrbPhase.LISTENING, OrbPhase.SPEAKING -> 6500
                    else -> 14000
                },
                easing = LinearEasing
            )
        ),
        label = "outer_angle"
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    OrbPhase.THINKING, OrbPhase.EXECUTING -> 2800
                    else -> 9500
                },
                easing = LinearEasing
            )
        ),
        label = "inner_angle"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    OrbPhase.LISTENING, OrbPhase.SPEAKING -> 650
                    OrbPhase.THINKING -> 900
                    else -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing)
        ),
        label = "wave_phase"
    )

    val smoothRms by animateFloatAsState(
        targetValue = when (phase) {
            OrbPhase.LISTENING -> (0.28f + rmsLevel * 0.72f).coerceIn(0f, 1f)
            OrbPhase.SPEAKING -> 0.55f
            OrbPhase.THINKING, OrbPhase.EXECUTING -> 0.42f
            OrbPhase.WAKE_STANDBY -> 0.22f
            else -> 0.12f
        },
        animationSpec = spring(stiffness = 280f),
        label = "smooth_rms"
    )

    val primaryGlow by animateColorAsState(
        targetValue = when (phase) {
            OrbPhase.LISTENING -> ArcCyan
            OrbPhase.WAKE_STANDBY -> NeuralBlue
            OrbPhase.THINKING -> Color(0xFF38BDF8)
            OrbPhase.EXECUTING -> StatusAmber
            OrbPhase.SPEAKING -> StatusEmerald
            OrbPhase.ERROR -> StatusCrimson
            OrbPhase.IDLE -> ArcCyan
        },
        animationSpec = tween(300),
        label = "primary_glow"
    )

    val buttonScale by animateFloatAsState(
        targetValue = if (phase == OrbPhase.LISTENING) 1.04f + (rmsLevel * 0.08f) else 1f,
        animationSpec = spring(stiffness = 320f),
        label = "mic_scale"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val description = when (phase) {
        OrbPhase.LISTENING -> "Stop voice listening"
        OrbPhase.WAKE_STANDBY -> "Stop wake word standby"
        OrbPhase.SPEAKING -> "Interrupt speech and listen"
        else -> "Start voice command microphone"
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(orbSize)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = minDim * 0.45f

            // Ambient radial holographic glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.24f * pulse),
                        NeuralBlue.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.18f
                ),
                radius = baseRadius * 1.18f,
                center = center
            )

            // Outer tick reticle ring
            val tickCount = 48
            val tickOuter = baseRadius * 0.99f
            for (i in 0 until tickCount) {
                val angleRad = Math.toRadians((i * (360.0 / tickCount)) + outerAngle * 0.2)
                val major = i % 6 == 0
                val innerR = baseRadius * if (major) 0.90f else 0.94f
                val start = Offset(
                    center.x + (cos(angleRad) * innerR).toFloat(),
                    center.y + (sin(angleRad) * innerR).toFloat()
                )
                val end = Offset(
                    center.x + (cos(angleRad) * tickOuter).toFloat(),
                    center.y + (sin(angleRad) * tickOuter).toFloat()
                )
                drawLine(
                    color = primaryGlow.copy(alpha = if (major) 0.65f else 0.24f),
                    start = start,
                    end = end,
                    strokeWidth = if (major) 2.6f else 1.3f,
                    cap = StrokeCap.Round
                )
            }

            // Counter-rotating segmented arc ring
            val arcRadius = baseRadius * 0.80f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            val arcStroke = Stroke(width = minDim * 0.018f, cap = StrokeCap.Round)
            for (seg in 0 until 3) {
                drawArc(
                    color = if (seg == 0) primaryGlow else NeuralBlue.copy(alpha = 0.72f),
                    startAngle = outerAngle + seg * 120f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = arcStroke
                )
            }

            // Inner fast arc ring
            val innerArcR = baseRadius * 0.64f
            val innerTopLeft = Offset(center.x - innerArcR, center.y - innerArcR)
            val innerSize = Size(innerArcR * 2f, innerArcR * 2f)
            drawArc(
                color = primaryGlow.copy(alpha = 0.55f),
                startAngle = innerAngle,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = innerTopLeft,
                size = innerSize,
                style = Stroke(width = minDim * 0.012f, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF67F0FF).copy(alpha = 0.35f),
                startAngle = innerAngle + 195f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = innerTopLeft,
                size = innerSize,
                style = Stroke(width = minDim * 0.012f, cap = StrokeCap.Round)
            )

            // Dynamic circular audio waveform bars
            val barCount = 36
            val waveBaseR = baseRadius * 0.54f
            val maxBarLen = baseRadius * 0.24f * (0.35f + smoothRms)
            for (i in 0 until barCount) {
                val theta = (i.toFloat() / barCount) * 2f * PI.toFloat()
                val harmonic = (
                    0.5f +
                        0.32f * sin(theta * 4f + wavePhase * 2f) +
                        0.18f * cos(theta * 7f - wavePhase * 1.4f)
                    ).coerceIn(0.15f, 1.0f)
                val barLen = maxBarLen * harmonic * pulse
                val start = Offset(
                    center.x + cos(theta) * waveBaseR,
                    center.y + sin(theta) * waveBaseR
                )
                val end = Offset(
                    center.x + cos(theta) * (waveBaseR + barLen),
                    center.y + sin(theta) * (waveBaseR + barLen)
                )
                drawLine(
                    color = primaryGlow.copy(alpha = 0.45f + 0.5f * harmonic),
                    start = start,
                    end = end,
                    strokeWidth = minDim * 0.012f,
                    cap = StrokeCap.Round
                )
            }

            // Inner reactor halo
            drawCircle(
                color = primaryGlow.copy(alpha = 0.16f),
                radius = baseRadius * 0.44f * pulse,
                center = center
            )
        }

        // Centered glowing microphone control (>= 48dp touch target)
        val buttonSize = (orbSize * 0.36f).coerceIn(56.dp, 82.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .scale(buttonScale)
                .size(buttonSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.96f),
                            if (phase == OrbPhase.ERROR) StatusCrimson else NeuralBlue.copy(alpha = 0.92f)
                        )
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.38f), CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = Color.White),
                    onClick = onMicClick
                )
                .testTag("center_mic_button")
                .semantics { contentDescription = description }
        ) {
            Icon(
                imageVector = when (phase) {
                    OrbPhase.LISTENING, OrbPhase.WAKE_STANDBY -> Icons.Rounded.Stop
                    OrbPhase.SPEAKING -> Icons.Rounded.GraphicEq
                    else -> Icons.Rounded.Mic
                },
                contentDescription = description,
                tint = if (phase == OrbPhase.ERROR) Color.White else AbyssBackground,
                modifier = Modifier.size(buttonSize * 0.46f)
            )
        }
    }
}

@Composable
fun statusLabelForPhase(phase: OrbPhase): Pair<String, Color> = when (phase) {
    OrbPhase.IDLE -> "CORE ONLINE" to ArcCyan
    OrbPhase.WAKE_STANDBY -> "WAKE STANDBY" to NeuralBlue
    OrbPhase.LISTENING -> "MIC ACTIVE • LISTENING" to ArcCyan
    OrbPhase.THINKING -> "AI THINKING" to Color(0xFF38BDF8)
    OrbPhase.EXECUTING -> "EXECUTING ACTION" to StatusAmber
    OrbPhase.SPEAKING -> "SPEAKING" to StatusEmerald
    OrbPhase.ERROR -> "ATTENTION NEEDED" to StatusCrimson
}
