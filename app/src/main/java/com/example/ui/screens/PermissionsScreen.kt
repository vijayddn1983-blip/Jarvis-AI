package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ai.DeviceCapabilitiesSnapshot
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.AbyssBackground
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald

@Composable
fun PermissionsScreen(
    capabilities: DeviceCapabilitiesSnapshot,
    onRefresh: () -> Unit,
    onOpenSettingsAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onRefresh()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onRefresh()
    }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onRefresh()
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBackground)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Security & Permissions",
                        style = MaterialTheme.typography.headlineSmall,
                        color = HudTextPrimary
                    )
                    Text(
                        text = "Transparent Android controls • Least privilege",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudTextMuted
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_permissions_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh status", tint = ArcCyan)
                }
            }
        }

        item {
            PermissionControlCard(
                icon = Icons.Rounded.Mic,
                title = "Microphone (Voice Input)",
                description = "Required for speech-to-text commands in Hindi & English. Shows a red banner whenever active.",
                granted = capabilities.micPermissionGranted,
                buttonLabel = if (capabilities.micPermissionGranted) "Granted" else "Grant Mic",
                tag = "grant_mic_button",
                onAction = {
                    if (!capabilities.micPermissionGranted) {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            )
        }

        item {
            PermissionControlCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "Reminder Notifications",
                description = "Allows scheduled voice/text reminders to pop up as alerts on Android 13+.",
                granted = capabilities.notificationPermissionGranted,
                buttonLabel = if (capabilities.notificationPermissionGranted) "Granted" else "Allow Alerts",
                tag = "grant_notifications_button",
                onAction = {
                    if (!capabilities.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onOpenSettingsAction(Settings.ACTION_APPLICATION_SETTINGS)
                    }
                }
            )
        }

        item {
            PermissionControlCard(
                icon = Icons.Rounded.LocationOn,
                title = "Coarse Location (Weather)",
                description = "Optional. Used only when you ask for local weather without specifying a city.",
                granted = capabilities.locationPermissionGranted,
                buttonLabel = if (capabilities.locationPermissionGranted) "Granted" else "Allow",
                tag = "grant_location_button",
                onAction = {
                    if (!capabilities.locationPermissionGranted) {
                        locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
            )
        }

        item {
            PermissionControlCard(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Service (Optional)",
                description = "Enables Back, Home, Recents, scrolling, assisted typing, and confirmation-gated screenshots. Zero background screen monitoring.",
                granted = capabilities.accessibilityEnabled,
                buttonLabel = if (capabilities.accessibilityEnabled) "Manage" else "Open Settings",
                tag = "open_accessibility_settings_button",
                alwaysClickable = true,
                onAction = { onOpenSettingsAction(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
            )
        }

        item {
            PermissionControlCard(
                icon = Icons.Rounded.Notifications,
                title = "Notification Access (Optional)",
                description = "Reads active notification summaries strictly when you ask. Never logged or uploaded automatically.",
                granted = capabilities.notificationListenerEnabled,
                buttonLabel = if (capabilities.notificationListenerEnabled) "Manage" else "Open Settings",
                tag = "open_notification_listener_button",
                alwaysClickable = true,
                onAction = { onOpenSettingsAction(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }
            )
        }

        item {
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FlashlightOn, contentDescription = null, tint = if (capabilities.hasFlashlight) StatusEmerald else StatusAmber)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Camera Flashlight Hardware", style = MaterialTheme.typography.titleSmall, color = HudTextPrimary)
                        Text(
                            text = if (capabilities.hasFlashlight) "Available via CameraManager.setTorchMode()" else "Not reported on this device/emulator.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HudTextSecondary
                        )
                    }
                }
            }
        }

        item {
            GlassHudCard(
                borderColor = ArcCyan.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = ArcCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Hard Security Guarantees", style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                val rules = listOf(
                    "Never secretly records audio or monitors your screen.",
                    "Never sends SMS, places calls, or shares content without confirmation.",
                    "Never makes payments, installs apps, or deletes files automatically.",
                    "Never bypasses PIN, biometrics, OTP, or Android security locks.",
                    "Uses Firebase AI Logic App Check — no hardcoded API keys in APK."
                )
                rules.forEach { rule ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(vertical = 3.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = StatusEmerald,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(rule, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
                    }
                }
            }
        }

        item {
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Text("Android System Limitations", style = MaterialTheme.typography.titleSmall, color = StatusAmber)
                Spacer(Modifier.height(6.dp))
                Text(
                    "• Direct Wi-Fi / Airplane toggles are restricted by Android 10+. Jarvis opens the official settings panel instead.\n" +
                        "• Always-on background hotword requires privileged system access; Jarvis provides visible foreground wake-word standby while open.\n" +
                        "• SMS and Phone Calls always open the composer/dialer after confirmation so you stay in control.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = HudTextSecondary
                )
            }
        }
    }
}

@Composable
private fun PermissionControlCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    tag: String,
    alwaysClickable: Boolean = false,
    onAction: () -> Unit
) {
    GlassHudCard(
        borderColor = if (granted) StatusEmerald.copy(alpha = 0.45f) else HudOutline,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) StatusEmerald else ArcCyan,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = HudTextPrimary)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (granted) StatusEmerald else StatusAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (granted) "Enabled" else "Action needed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (granted) StatusEmerald else StatusAmber
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAction,
            enabled = alwaysClickable || !granted,
            border = BorderStroke(1.dp, if (granted) StatusEmerald.copy(alpha = 0.5f) else ArcCyan.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = if (granted) StatusEmerald else ArcCyan
            ),
            modifier = Modifier.testTag(tag)
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}
