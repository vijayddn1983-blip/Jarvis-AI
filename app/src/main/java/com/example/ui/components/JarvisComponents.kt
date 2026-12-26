package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AgentStep
import com.example.data.ai.PendingConfirmation
import com.example.data.ai.StepJsonCodec
import com.example.data.ai.StepStatus
import com.example.data.local.ChatMessageEntity
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudOutlineSubtle
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.NeuralBlue
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SurfaceLayerLow
import com.example.ui.theme.SurfaceLayerMid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlassHudCard(
    modifier: Modifier = Modifier,
    borderColor: Color = HudOutlineSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = SurfaceLayerLow.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content
        )
    }
}

@Composable
fun ActiveMicPrivacyBanner(
    visible: Boolean,
    isWakeStandby: Boolean,
    partialText: String,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val pulse by rememberInfiniteTransition(label = "mic_dot").animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "dot_alpha"
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF331018),
            border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(pulse)
                        .clip(CircleShape)
                        .background(StatusCrimson)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Microphone active",
                    tint = StatusCrimson,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isWakeStandby) "MIC ON • WAKE STANDBY" else "MIC ACTIVE • LISTENING",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFFFD0D6)
                    )
                    if (partialText.isNotBlank()) {
                        Text(
                            text = partialText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudTextPrimary,
                            maxLines = 1
                        )
                    }
                }
                OutlinedButton(
                    onClick = onStopClick,
                    border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFC4CC)),
                    modifier = Modifier.testTag("mic_banner_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.StopCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Stop", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun ChatMessageBubble(
    message: ChatMessageEntity,
    assistantName: String,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == "user"
    val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    val steps = if (!isUser) StepJsonCodec.decode(message.planStepsJson) else emptyList()

    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> Color.Transparent
                message.isError -> Color(0xFF2B1219)
                else -> SurfaceLayerLow
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isUser -> ArcCyan.copy(alpha = 0.45f)
                    message.isError -> StatusCrimson.copy(alpha = 0.5f)
                    else -> HudOutlineSubtle
                }
            ),
            modifier = Modifier
                .fillMaxWidth(if (isUser) 0.86f else 0.96f)
                .then(
                    if (isUser) {
                        Modifier.background(
                            brush = Brush.linearGradient(
                                listOf(
                                    NeuralBlue.copy(alpha = 0.38f),
                                    ArcCyan.copy(alpha = 0.22f)
                                )
                            ),
                            shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isUser) {
                        Icon(
                            imageVector = if (message.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (message.isError) StatusCrimson else ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (isUser) {
                            if (message.isVoiceInput) "YOU • VOICE" else "YOU"
                        } else {
                            assistantName.uppercase()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) ArcCyan else HudTextSecondary
                    )
                    Spacer(Modifier.weight(1f))
                    message.statusBadge?.takeIf { it.isNotBlank() }?.let { badge ->
                        StatusPill(badge = badge)
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = HudTextMuted
                    )
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = HudTextPrimary
                )

                if (steps.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    PlanTimelineBlock(
                        planTitle = message.planTitle.orEmpty(),
                        steps = steps
                    )
                }
            }
        }
    }
}

@Composable
fun PlanTimelineBlock(
    planTitle: String,
    steps: List<AgentStep>
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface.copy(alpha = 0.72f))
            .border(1.dp, HudOutlineSubtle, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        if (planTitle.isNotBlank()) {
            Text(
                text = planTitle.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyan,
                fontWeight = FontWeight.SemiBold
            )
        }
        steps.forEach { step ->
            val (icon, tint) = when (step.status) {
                StepStatus.DONE -> Icons.Rounded.CheckCircle to StatusEmerald
                StepStatus.FAILED -> Icons.Rounded.ErrorOutline to StatusCrimson
                StepStatus.WAITING_CONFIRM -> Icons.Rounded.HourglassTop to StatusAmber
                StepStatus.RUNNING -> Icons.Rounded.HourglassTop to ArcCyan
                else -> Icons.Rounded.RadioButtonUnchecked to HudTextMuted
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = step.status.name,
                    tint = tint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSecondary
                )
            }
        }
    }
}

@Composable
fun StatusPill(badge: String) {
    val upper = badge.uppercase()
    val tint = when {
        upper == "SUCCESS" || upper == "READY" -> StatusEmerald
        upper == "CONFIRM" || upper == "PENDING_CONFIRM" -> StatusAmber
        upper == "FAILED" || upper == "ERROR" || upper == "BLOCKED" || upper == "TIMEOUT" -> StatusCrimson
        else -> ArcCyan
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(0.75.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = upper.replace("_", " "),
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
fun ConfirmationActionDialog(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = SurfaceLayerMid,
        titleContentColor = HudTextPrimary,
        textContentColor = HudTextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = "Confirmation required",
                tint = StatusAmber,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Confirm ${pending.riskLabel}",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = pending.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = HudTextPrimary
                )
                val p = pending.decision.params
                if (p.recipient.isNotBlank()) {
                    Text("Target: ${p.recipient}", style = MaterialTheme.typography.labelMedium, color = ArcCyan)
                }
                if (p.body.isNotBlank()) {
                    Text("Content: \"${p.body.take(180)}\"", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = "Jarvis never completes sensitive actions without your explicit approval.",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudTextMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcCyan,
                    contentColor = ObsidianSurface
                ),
                modifier = Modifier.testTag("confirm_action_button")
            ) {
                Text("Confirm & Run")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, HudOutline),
                modifier = Modifier.testTag("cancel_action_button")
            ) {
                Text("Cancel", color = HudTextPrimary)
            }
        }
    )
}
