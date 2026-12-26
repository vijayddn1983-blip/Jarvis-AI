package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatMessageEntity
import com.example.data.local.JarvisSettings
import com.example.data.local.LanguageMode
import com.example.ui.OrbPhase
import com.example.ui.components.ActiveMicPrivacyBanner
import com.example.ui.components.ArcWaveformOrb
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.statusLabelForPhase
import com.example.ui.theme.AbyssBackground
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudOutlineSubtle
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.NeuralBlue
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.SurfaceLayerLow
import com.example.ui.theme.SurfaceLayerMid
import com.example.voice.VoiceStatus

private data class QuickPromptItem(
    val label: String,
    val command: String,
    val icon: ImageVector
)

private val QUICK_PROMPTS = listOf(
    QuickPromptItem("YouTube Tech", "YouTube kholo aur technology videos search karo", Icons.Rounded.PlayArrow),
    QuickPromptItem("Wi-Fi Settings", "Wi-Fi settings kholo", Icons.Rounded.Wifi),
    QuickPromptItem("Flashlight On", "Flashlight on karo", Icons.Rounded.FlashlightOn),
    QuickPromptItem("5m Reminder", "Mujhe 5 minute baad paani peene ke liye yaad dilana", Icons.Rounded.NotificationsActive),
    QuickPromptItem("Weather", "Weather in Delhi", Icons.Rounded.WbSunny),
    QuickPromptItem("Calculate", "Calculate (45 * 18) + 250", Icons.Rounded.Bolt)
)

@Composable
fun HomeScreen(
    settings: JarvisSettings,
    messages: List<ChatMessageEntity>,
    orbPhase: OrbPhase,
    voiceStatus: VoiceStatus,
    partialTranscript: String,
    rmsLevel: Float,
    isBusy: Boolean,
    currentTaskLabel: String,
    bannerMessage: String?,
    errorState: String?,
    onMicClick: () -> Unit,
    onSendCommand: (String) -> Unit,
    onEmergencyStop: () -> Unit,
    onCycleLanguage: () -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onDismissBanner: () -> Unit,
    onOpenSettingsAction: (String) -> Unit,
    settingsPromptAction: String?,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isBusy) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val isMicActive = voiceStatus == VoiceStatus.LISTENING || voiceStatus == VoiceStatus.WAKE_STANDBY
    val showEmergencyStop = isBusy || isMicActive || voiceStatus == VoiceStatus.SPEAKING

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        NeuralBlue.copy(alpha = 0.16f),
                        AbyssBackground
                    ),
                    radius = 900f
                )
            )
    ) {
        val isExpanded = maxWidth >= 700.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Futuristic HUD Bar
            TopHudHeader(
                assistantName = settings.assistantName,
                languageMode = settings.languageMode,
                orbPhase = orbPhase,
                showEmergencyStop = showEmergencyStop,
                onCycleLanguage = onCycleLanguage,
                onClearChat = { showClearDialog = true },
                onEmergencyStop = onEmergencyStop
            )

            // Prominent Mic Active Privacy Banner
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                ActiveMicPrivacyBanner(
                    visible = isMicActive,
                    isWakeStandby = voiceStatus == VoiceStatus.WAKE_STANDBY,
                    partialText = partialTranscript,
                    onStopClick = onEmergencyStop
                )
            }

            // Optional notification/error/banner strips
            AnimatedVisibility(visible = errorState != null) {
                errorState?.let { err ->
                    HudAlertStrip(
                        text = err,
                        isError = true,
                        actionLabel = if (settingsPromptAction != null) "Open Settings" else null,
                        onAction = {
                            settingsPromptAction?.let(onOpenSettingsAction)
                            onDismissError()
                        },
                        onDismiss = onDismissError
                    )
                }
            }
            AnimatedVisibility(visible = bannerMessage != null) {
                bannerMessage?.let { msg ->
                    HudAlertStrip(
                        text = msg,
                        isError = false,
                        actionLabel = null,
                        onAction = {},
                        onDismiss = onDismissBanner
                    )
                }
            }

            if (isExpanded) {
                // Canonical Tablet / Foldable Two-Pane Layout
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    ) {
                        OrbHeroSection(
                            orbPhase = orbPhase,
                            rmsLevel = rmsLevel,
                            currentTaskLabel = currentTaskLabel,
                            partialTranscript = partialTranscript,
                            wakeEnabled = settings.wakeWordEnabled,
                            wakePhrase = settings.wakePhrase,
                            continuousMode = settings.continuousMode,
                            orbSize = 230.dp,
                            onMicClick = onMicClick
                        )
                        if (settings.showQuickPrompts) {
                            Spacer(Modifier.height(14.dp))
                            QuickPromptsStrip(onSelect = onSendCommand)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    ) {
                        ChatFeed(
                            messages = messages,
                            assistantName = settings.assistantName,
                            isBusy = isBusy,
                            currentTaskLabel = currentTaskLabel,
                            listState = listState,
                            modifier = Modifier.weight(1f)
                        )
                        CommandComposer(
                            text = inputText,
                            isBusy = isBusy,
                            isMicActive = isMicActive,
                            onTextChange = { inputText = it },
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSendCommand(inputText)
                                    inputText = ""
                                }
                            },
                            onMicClick = onMicClick,
                            onStopClick = onEmergencyStop
                        )
                    }
                }
            } else {
                // Handheld Phone Balanced HUD Layout
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    OrbHeroSection(
                        orbPhase = orbPhase,
                        rmsLevel = rmsLevel,
                        currentTaskLabel = currentTaskLabel,
                        partialTranscript = partialTranscript,
                        wakeEnabled = settings.wakeWordEnabled,
                        wakePhrase = settings.wakePhrase,
                        continuousMode = settings.continuousMode,
                        orbSize = 156.dp,
                        onMicClick = onMicClick
                    )
                }

                if (settings.showQuickPrompts) {
                    QuickPromptsStrip(
                        onSelect = onSendCommand,
                        modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                    )
                }

                ChatFeed(
                    messages = messages,
                    assistantName = settings.assistantName,
                    isBusy = isBusy,
                    currentTaskLabel = currentTaskLabel,
                    listState = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                )

                CommandComposer(
                    text = inputText,
                    isBusy = isBusy,
                    isMicActive = isMicActive,
                    onTextChange = { inputText = it },
                    onSend = {
                        if (inputText.isNotBlank()) {
                            onSendCommand(inputText)
                            inputText = ""
                        }
                    },
                    onMicClick = onMicClick,
                    onStopClick = onEmergencyStop,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SurfaceLayerMid,
            title = { Text("Clear Conversation?", color = HudTextPrimary) },
            text = {
                Text(
                    "This removes chat messages from local storage. Your reminders, notes, and task history stay safe in the Hub.",
                    color = HudTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearChat()
                    },
                    modifier = Modifier.testTag("confirm_clear_chat_button")
                ) {
                    Text("Clear", color = StatusCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = HudTextPrimary)
                }
            }
        )
    }
}

@Composable
private fun TopHudHeader(
    assistantName: String,
    languageMode: LanguageMode,
    orbPhase: OrbPhase,
    showEmergencyStop: Boolean,
    onCycleLanguage: () -> Unit,
    onClearChat: () -> Unit,
    onEmergencyStop: () -> Unit
) {
    val (statusText, statusColor) = statusLabelForPhase(orbPhase)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = assistantName.uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = HudTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor
            )
        }

        // Language quick toggle (>= 48dp height touch target)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SurfaceLayerLow,
            border = BorderStroke(1.dp, HudOutline),
            modifier = Modifier
                .clickable(onClick = onCycleLanguage)
                .testTag("language_cycle_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = "Switch language mode",
                    tint = ArcCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = languageMode.nativeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = HudTextPrimary
                )
            }
        }

        if (showEmergencyStop) {
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = onEmergencyStop,
                modifier = Modifier.testTag("emergency_stop_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Emergency stop",
                    tint = StatusCrimson,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else {
            IconButton(
                onClick = onClearChat,
                modifier = Modifier.testTag("clear_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "Clear conversation",
                    tint = HudTextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun OrbHeroSection(
    orbPhase: OrbPhase,
    rmsLevel: Float,
    currentTaskLabel: String,
    partialTranscript: String,
    wakeEnabled: Boolean,
    wakePhrase: String,
    continuousMode: Boolean,
    orbSize: androidx.compose.ui.unit.Dp,
    onMicClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ArcWaveformOrb(
            phase = orbPhase,
            rmsLevel = rmsLevel,
            orbSize = orbSize,
            onMicClick = onMicClick
        )
        Spacer(Modifier.height(6.dp))
        val caption = when {
            partialTranscript.isNotBlank() -> "\"$partialTranscript\""
            currentTaskLabel.isNotBlank() -> currentTaskLabel
            wakeEnabled -> "Say \"$wakePhrase\" or tap mic"
            continuousMode -> "Continuous mode ON • Tap mic to talk"
            else -> "Tap mic to speak Hindi, English or Hinglish"
        }
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = if (partialTranscript.isNotBlank()) ArcCyan else HudTextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun QuickPromptsStrip(
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
    ) {
        QUICK_PROMPTS.forEach { item ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceLayerLow,
                border = BorderStroke(1.dp, HudOutlineSubtle),
                modifier = Modifier
                    .clickable { onSelect(item.command) }
                    .testTag("quick_prompt_${item.label.lowercase().replace(" ", "_")}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = ArcCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = HudTextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatFeed(
    messages: List<ChatMessageEntity>,
    assistantName: String,
    isBusy: Boolean,
    currentTaskLabel: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = modifier
    ) {
        items(messages, key = { it.id }) { message ->
            ChatMessageBubble(
                message = message,
                assistantName = assistantName
            )
        }
        if (isBusy) {
            item(key = "thinking_indicator") {
                ThinkingBubble(
                    assistantName = assistantName,
                    label = currentTaskLabel.ifBlank { "Thinking..." }
                )
            }
        }
    }
}

@Composable
private fun ThinkingBubble(assistantName: String, label: String) {
    val infinite = rememberInfiniteTransition(label = "typing_dots")
    val alpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "typing_alpha"
    )
    Surface(
        shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
        color = ArcCyanContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = ArcCyan,
                modifier = Modifier
                    .size(16.dp)
                    .alpha(alpha)
            )
            Column {
                Text(
                    text = "${assistantName.uppercase()} • ACTIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcCyan
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextPrimary
                )
            }
        }
    }
}

@Composable
private fun CommandComposer(
    text: String,
    isBusy: Boolean,
    isMicActive: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onMicClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceLayerLow,
        border = BorderStroke(1.dp, if (isMicActive) StatusCrimson.copy(alpha = 0.7f) else HudOutline),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            IconButton(
                onClick = onMicClick,
                modifier = Modifier.testTag("composer_mic_button")
            ) {
                Icon(
                    imageVector = if (isMicActive) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isMicActive) "Stop listening" else "Voice input",
                    tint = if (isMicActive) StatusCrimson else ArcCyan
                )
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        "Ask Jarvis in Hindi or English...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = HudTextPrimary,
                    unfocusedTextColor = HudTextPrimary,
                    cursorColor = ArcCyan
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("command_text_input")
            )

            if (isBusy) {
                IconButton(
                    onClick = onStopClick,
                    modifier = Modifier.testTag("composer_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop action",
                        tint = StatusCrimson
                    )
                }
            } else {
                IconButton(
                    onClick = onSend,
                    enabled = text.isNotBlank(),
                    modifier = Modifier.testTag("send_command_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send instruction",
                        tint = if (text.isNotBlank()) ArcCyan else HudTextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun HudAlertStrip(
    text: String,
    isError: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) Color(0xFF2E1219) else ArcCyanContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (isError) StatusCrimson.copy(alpha = 0.6f) else ArcCyan.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = HudTextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (actionLabel != null) {
                OutlinedButton(
                    onClick = onAction,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ArcCyan),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f))
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelSmall)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = HudTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
