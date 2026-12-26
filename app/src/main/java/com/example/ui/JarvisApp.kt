package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ConfirmationActionDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.AbyssBackground
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.ObsidianSurface
import com.example.voice.VoiceStatus

object JarvisRoutes {
    const val COMMAND = "command"
    const val HUB = "hub"
    const val SECURITY = "security"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(JarvisRoutes.COMMAND, R.string.nav_command, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    NavDestination(JarvisRoutes.HUB, R.string.nav_hub, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavDestination(JarvisRoutes.SECURITY, R.string.nav_security, Icons.Rounded.Security, Icons.Outlined.Security),
    NavDestination(JarvisRoutes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
)

@Composable
fun JarvisApp(vm: JarvisViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: JarvisRoutes.COMMAND

    val settings by vm.settings.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val capabilities by vm.capabilities.collectAsStateWithLifecycle()
    val voiceStatus by vm.voiceStatus.collectAsStateWithLifecycle()
    val partialTranscript by vm.partialTranscript.collectAsStateWithLifecycle()
    val rmsLevel by vm.rmsLevel.collectAsStateWithLifecycle()
    val availableVoices by vm.availableVoices.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val currentTaskLabel by vm.currentTaskLabel.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val errorState by vm.errorState.collectAsStateWithLifecycle()
    val pendingConfirmation by vm.pendingConfirmation.collectAsStateWithLifecycle()
    val settingsPromptAction by vm.openSettingsPrompt.collectAsStateWithLifecycle()

    // Refresh real Android permissions & service bindings whenever user returns from Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val orbPhase = when {
        isBusy && currentTaskLabel.contains("Executing", ignoreCase = true) -> OrbPhase.EXECUTING
        isBusy -> OrbPhase.THINKING
        voiceStatus == VoiceStatus.LISTENING -> OrbPhase.LISTENING
        voiceStatus == VoiceStatus.WAKE_STANDBY -> OrbPhase.WAKE_STANDBY
        voiceStatus == VoiceStatus.SPEAKING -> OrbPhase.SPEAKING
        errorState != null -> OrbPhase.ERROR
        else -> OrbPhase.IDLE
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = AbyssBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(JarvisRoutes.COMMAND) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = ArcCyanContainer,
                                    unselectedIconColor = HudTextMuted,
                                    unselectedTextColor = HudTextMuted
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(JarvisRoutes.COMMAND) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyan,
                                    indicatorColor = ArcCyanContainer,
                                    unselectedIconColor = HudTextMuted,
                                    unselectedTextColor = HudTextMuted
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = JarvisRoutes.COMMAND,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(JarvisRoutes.COMMAND) {
                        HomeScreen(
                            settings = settings,
                            messages = messages,
                            orbPhase = orbPhase,
                            voiceStatus = voiceStatus,
                            partialTranscript = partialTranscript,
                            rmsLevel = rmsLevel,
                            isBusy = isBusy,
                            currentTaskLabel = currentTaskLabel,
                            bannerMessage = bannerMessage,
                            errorState = errorState,
                            onMicClick = vm::toggleMic,
                            onSendCommand = { cmd -> vm.submitCommand(cmd, isVoice = false) },
                            onEmergencyStop = vm::emergencyStop,
                            onCycleLanguage = {
                                val next = when (settings.languageMode) {
                                    com.example.data.local.LanguageMode.AUTO -> com.example.data.local.LanguageMode.HINDI
                                    com.example.data.local.LanguageMode.HINDI -> com.example.data.local.LanguageMode.ENGLISH
                                    com.example.data.local.LanguageMode.ENGLISH -> com.example.data.local.LanguageMode.AUTO
                                }
                                vm.updateSettings { it.copy(languageMode = next) }
                            },
                            onClearChat = vm::clearConversation,
                            onDismissError = vm::clearError,
                            onDismissBanner = vm::clearBanner,
                            onOpenSettingsAction = { action ->
                                vm.openAndroidIntent(action)
                                vm.consumeSettingsPrompt()
                            },
                            settingsPromptAction = settingsPromptAction
                        )
                    }
                    composable(JarvisRoutes.HUB) {
                        WorkspaceScreen(
                            tasks = tasks,
                            reminders = reminders,
                            notes = notes,
                            memories = memories,
                            onDeleteTask = vm::deleteTask,
                            onClearTasks = vm::clearTaskHistory,
                            onAddReminder = vm::addManualReminder,
                            onToggleReminder = vm::toggleReminderDone,
                            onDeleteReminder = vm::deleteReminder,
                            onAddNote = vm::addManualNote,
                            onDeleteNote = vm::deleteNote,
                            onAddMemory = vm::addManualMemory,
                            onDeleteMemory = vm::deleteMemory,
                            onClearMemories = vm::clearAllMemories
                        )
                    }
                    composable(JarvisRoutes.SECURITY) {
                        PermissionsScreen(
                            capabilities = capabilities,
                            onRefresh = vm::refreshCapabilities,
                            onOpenSettingsAction = vm::openAndroidIntent
                        )
                    }
                    composable(JarvisRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            availableVoices = availableVoices,
                            onUpdateSettings = vm::updateSettings,
                            onSetWakeWordEnabled = vm::setWakeWordEnabled,
                            onTestVoice = vm::testVoice,
                            onClearAllData = {
                                vm.clearConversation()
                                vm.clearTaskHistory()
                                vm.clearAllMemories()
                            }
                        )
                    }
                }
            }
        }
    }

    pendingConfirmation?.let { pending ->
        ConfirmationActionDialog(
            pending = pending,
            onConfirm = vm::confirmPendingAction,
            onCancel = vm::cancelPendingAction
        )
    }
}
