package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.JarvisSettings
import com.example.data.local.LanguageMode
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.AbyssBackground
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.NeuralBlue
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.SurfaceLayerMid
import com.example.voice.TtsVoiceInfo
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    availableVoices: List<TtsVoiceInfo>,
    onUpdateSettings: ((JarvisSettings) -> JarvisSettings) -> Unit,
    onSetWakeWordEnabled: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nameInput by rememberSaveable(settings.assistantName) { mutableStateOf(settings.assistantName) }
    var wakeInput by rememberSaveable(settings.wakePhrase) { mutableStateOf(settings.wakePhrase) }
    var voiceMenuOpen by rememberSaveable { mutableStateOf(false) }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBackground)
    ) {
        item {
            GlassHudCard(
                borderColor = ArcCyan.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.jarvis_icon_1798184884152),
                        contentDescription = "Jarvis core emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${settings.assistantName} Core",
                            style = MaterialTheme.typography.headlineSmall,
                            color = HudTextPrimary
                        )
                        Text(
                            text = "Personal AI Agent • Gemini via Firebase AI Logic",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                        Text(
                            text = "Zero client API keys • App Check protected",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextMuted
                        )
                    }
                }
            }
        }

        item {
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Text("Assistant Identity", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Assistant Name") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assistant_name_input")
                    )
                    Button(
                        onClick = { onUpdateSettings { it.copy(assistantName = nameInput.trim().ifBlank { "Jarvis" }) } },
                        colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = AbyssBackground),
                        modifier = Modifier.testTag("save_name_button")
                    ) { Text("Save") }
                }
                Spacer(Modifier.height(12.dp))
                Text("Language Mode", style = MaterialTheme.typography.titleSmall, color = HudTextSecondary)
                Spacer(Modifier.height(6.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    LanguageMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = settings.languageMode == mode,
                            onClick = { onUpdateSettings { it.copy(languageMode = mode) } },
                            shape = SegmentedButtonDefaults.itemShape(idx, LanguageMode.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = ArcCyanContainer,
                                activeContentColor = ArcCyan,
                                inactiveContainerColor = AbyssBackground,
                                inactiveContentColor = HudTextSecondary,
                                activeBorderColor = ArcCyan.copy(alpha = 0.6f),
                                inactiveBorderColor = HudOutline
                            ),
                            modifier = Modifier.testTag("lang_mode_${mode.code}")
                        ) {
                            Text(mode.nativeLabel, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
        }

        item {
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = ArcCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Voice & Speech", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
                }
                Spacer(Modifier.height(8.dp))

                ToggleSettingRow(
                    title = "Auto-Speak AI Replies",
                    subtitle = "Read responses aloud using Text-to-Speech.",
                    checked = settings.autoSpeakReplies,
                    tag = "toggle_auto_speak",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoSpeakReplies = v) } }
                )

                ToggleSettingRow(
                    title = "Continuous Conversation",
                    subtitle = "Automatically re-open mic after Jarvis finishes speaking.",
                    checked = settings.continuousMode,
                    tag = "toggle_continuous_mode",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(continuousMode = v) } }
                )

                ToggleSettingRow(
                    title = "Foreground Wake Word Standby",
                    subtitle = "Keeps visible mic listening while app is open. Never runs secretly.",
                    checked = settings.wakeWordEnabled,
                    tag = "toggle_wake_word",
                    onCheckedChange = onSetWakeWordEnabled
                )

                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wakeInput,
                        onValueChange = { wakeInput = it },
                        label = { Text("Wake Phrase") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onUpdateSettings { it.copy(wakePhrase = wakeInput.trim().ifBlank { "Hey Jarvis" }) } },
                        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f))
                    ) { Text("Set", color = ArcCyan) }
                }

                Spacer(Modifier.height(12.dp))
                Text("TTS Voice", style = MaterialTheme.typography.titleSmall, color = HudTextSecondary)
                Spacer(Modifier.height(4.dp))
                val currentVoiceLabel = availableVoices.firstOrNull { it.name == settings.selectedVoiceName }?.label
                    ?: "System Default (${settings.languageMode.displayLabel})"
                OutlinedButton(
                    onClick = { voiceMenuOpen = true },
                    border = BorderStroke(1.dp, HudOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(currentVoiceLabel, color = HudTextPrimary, maxLines = 1)
                }
                DropdownMenu(
                    expanded = voiceMenuOpen,
                    onDismissRequest = { voiceMenuOpen = false },
                    modifier = Modifier.background(SurfaceLayerMid)
                ) {
                    DropdownMenuItem(
                        text = { Text("System Default", color = HudTextPrimary) },
                        onClick = {
                            onUpdateSettings { it.copy(selectedVoiceName = null) }
                            voiceMenuOpen = false
                        }
                    )
                    availableVoices.forEach { voice ->
                        DropdownMenuItem(
                            text = { Text(voice.label, color = HudTextPrimary) },
                            onClick = {
                                onUpdateSettings { it.copy(selectedVoiceName = voice.name) }
                                voiceMenuOpen = false
                            }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Speech Rate: ${String.format(Locale.US, "%.2fx", settings.speechRate)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = HudTextSecondary
                )
                Slider(
                    value = settings.speechRate,
                    onValueChange = { rate -> onUpdateSettings { it.copy(speechRate = rate) } },
                    valueRange = 0.6f..1.5f,
                    colors = SliderDefaults.colors(thumbColor = ArcCyan, activeTrackColor = ArcCyan)
                )
                Text(
                    "Pitch: ${String.format(Locale.US, "%.2f", settings.speechPitch)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = HudTextSecondary
                )
                Slider(
                    value = settings.speechPitch,
                    onValueChange = { pitch -> onUpdateSettings { it.copy(speechPitch = pitch) } },
                    valueRange = 0.6f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = NeuralBlue, activeTrackColor = NeuralBlue)
                )
                OutlinedButton(
                    onClick = onTestVoice,
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("test_voice_button")
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Voice", color = ArcCyan)
                }
            }
        }

        item {
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Text("Privacy & Automation Controls", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
                Spacer(Modifier.height(6.dp))
                ToggleSettingRow(
                    title = "Smart Conversation Memory",
                    subtitle = "Save preferences you explicitly ask Jarvis to remember.",
                    checked = settings.saveMemoryEnabled,
                    tag = "toggle_memory",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(saveMemoryEnabled = v) } }
                )
                ToggleSettingRow(
                    title = "Confirm Before Sharing",
                    subtitle = "Show confirmation sheet before opening Android share sheet.",
                    checked = settings.confirmShareActions,
                    tag = "toggle_confirm_share",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(confirmShareActions = v) } }
                )
                ToggleSettingRow(
                    title = "Allow Accessibility Actions",
                    subtitle = "Permit Back/Home/Scroll/Type when service is enabled.",
                    checked = settings.allowAccessibilityActions,
                    tag = "toggle_allow_a11y",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(allowAccessibilityActions = v) } }
                )
                ToggleSettingRow(
                    title = "Show Quick Command Chips",
                    subtitle = "Display shortcut commands on the main Command screen.",
                    checked = settings.showQuickPrompts,
                    tag = "toggle_quick_prompts",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showQuickPrompts = v) } }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onClearAllData,
                    border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.7f)),
                    modifier = Modifier.testTag("clear_all_data_button")
                ) {
                    Text("Clear Chat, History & Memory", color = StatusCrimson)
                }
            }
        }

        item {
            GlassHudCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGuide = !showGuide }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Installation & Testing Guide", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary, modifier = Modifier.weight(1f))
                    Icon(
                        if (showGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle guide",
                        tint = ArcCyan
                    )
                }
                AnimatedVisibility(visible = showGuide) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                        Text(
                            "1. Install & Launch: Export/build APK via Android Studio or run directly on your Android 7.0+ (API 24+) device.\n" +
                                "2. Permissions: Open the Security tab and grant Microphone, Reminder Notifications, and optional Location.\n" +
                                "3. Optional Services: Enable 'Jarvis Assistant Control' in Accessibility Settings for scroll/back/home/type/screenshot, and Notification Access for on-demand summaries.\n" +
                                "4. Voice Testing: Try \"YouTube kholo aur technology videos search karo\", \"Wi-Fi settings kholo\", \"Mujhe 5 minute baad yaad dilana\", \"Flashlight on karo\", \"Weather in Delhi\", \"Calculate 25 * 40\".\n" +
                                "5. Safety Testing: Try \"Send message to Rahul\" (must show confirmation) or \"Secretly record audio\" (must be blocked by Security Guard).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = HudTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = HudTextMuted)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AbyssBackground,
                checkedTrackColor = ArcCyan,
                uncheckedThumbColor = HudTextSecondary,
                uncheckedTrackColor = SurfaceLayerMid
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
