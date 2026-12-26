package com.example.ui

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.app.AppContainer
import com.example.automation.JarvisAccessibilityService
import com.example.automation.JarvisNotificationListener
import com.example.automation.ReminderScheduler
import com.example.data.ai.AgentActionType
import com.example.data.ai.AgentStep
import com.example.data.ai.DeviceCapabilitiesSnapshot
import com.example.data.ai.JarvisDecision
import com.example.data.ai.PendingConfirmation
import com.example.data.ai.StepJsonCodec
import com.example.data.ai.StepStatus
import com.example.data.local.ChatMessageEntity
import com.example.data.local.JarvisSettings
import com.example.data.local.LanguageMode
import com.example.data.local.MemoryItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskExecutionEntity
import com.example.voice.TtsVoiceInfo
import com.example.voice.VoiceEngine
import com.example.voice.VoiceStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "JarvisViewModel"

enum class OrbPhase {
    IDLE,
    WAKE_STANDBY,
    LISTENING,
    THINKING,
    EXECUTING,
    SPEAKING,
    ERROR
}

private val STOP_PHRASES = listOf(
    "stop listening",
    "stop jarvis",
    "jarvis stop",
    "chup ho jao",
    "band karo",
    "sunna band karo",
    "ruko"
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val container = AppContainer(application)
    private val repository = container.repository
    private val actionExecutor = container.actionExecutor
    private val aiBrain = container.aiBrain

    private var activeTaskJob: Job? = null
    private var lastVoiceDrivenTurn = false
    private var awaitingWakeCommand = false

    val settings: StateFlow<JarvisSettings> = repository.settings

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<TaskExecutionEntity>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repository.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryItemEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accessibilityConnected: StateFlow<Boolean> = JarvisAccessibilityService.isConnected
    val notificationListenerConnected: StateFlow<Boolean> = JarvisNotificationListener.isConnected

    private val _capabilities = MutableStateFlow(actionExecutor.readCapabilities())
    val capabilities: StateFlow<DeviceCapabilitiesSnapshot> = _capabilities.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _currentTaskLabel = MutableStateFlow("")
    val currentTaskLabel: StateFlow<String> = _currentTaskLabel.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _errorState = MutableStateFlow<String?>(null)
    val errorState: StateFlow<String?> = _errorState.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _openSettingsPrompt = MutableStateFlow<String?>(null)
    val openSettingsPrompt: StateFlow<String?> = _openSettingsPrompt.asStateFlow()

    private val voiceEngine = VoiceEngine(
        context = application,
        onFinalTranscript = { transcript -> handleVoiceTranscript(transcript) },
        onSpeechError = { err ->
            _errorState.value = err
            _currentTaskLabel.value = ""
        },
        onSpeakCompleted = {
            if (settings.value.continuousMode && lastVoiceDrivenTurn && !_isBusy.value && _pendingConfirmation.value == null) {
                lastVoiceDrivenTurn = false
                if (actionExecutor.readCapabilities().micPermissionGranted) {
                    startVoiceCapture(isWakeStandby = false)
                }
            } else if (settings.value.wakeWordEnabled && !_isBusy.value && _pendingConfirmation.value == null) {
                if (actionExecutor.readCapabilities().micPermissionGranted) {
                    startVoiceCapture(isWakeStandby = true)
                }
            }
        }
    )

    val voiceStatus: StateFlow<VoiceStatus> = voiceEngine.voiceStatus
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val rmsLevel: StateFlow<Float> = voiceEngine.rmsLevel
    val availableVoices: StateFlow<List<TtsVoiceInfo>> = voiceEngine.availableVoices

    init {
        refreshCapabilities()
        viewModelScope.launch {
            if (repository.getRecentMessages(1).isEmpty()) {
                val name = settings.value.assistantName
                repository.addMessage(
                    ChatMessageEntity(
                        role = "assistant",
                        content = "Namaste! Main $name hoon — your personal AI phone assistant. Speak or type any command in Hindi, English, or Hinglish.",
                        languageTag = "en",
                        planTitle = "System Online",
                        planStepsJson = StepJsonCodec.encode(
                            listOf(
                                AgentStep("Voice & Text AI Brain ready", StepStatus.DONE),
                                AgentStep("Local Room storage initialized", StepStatus.DONE),
                                AgentStep("Safety guardrails enforced", StepStatus.DONE)
                            )
                        ),
                        statusBadge = "READY"
                    )
                )
            }
        }
    }

    fun refreshCapabilities() {
        _capabilities.value = actionExecutor.readCapabilities()
    }

    fun currentOrbPhase(): OrbPhase {
        return when {
            _isBusy.value && _currentTaskLabel.value.contains("Executing", ignoreCase = true) -> OrbPhase.EXECUTING
            _isBusy.value -> OrbPhase.THINKING
            voiceStatus.value == VoiceStatus.LISTENING -> OrbPhase.LISTENING
            voiceStatus.value == VoiceStatus.WAKE_STANDBY -> OrbPhase.WAKE_STANDBY
            voiceStatus.value == VoiceStatus.SPEAKING -> OrbPhase.SPEAKING
            _errorState.value != null -> OrbPhase.ERROR
            else -> OrbPhase.IDLE
        }
    }

    fun clearError() {
        _errorState.value = null
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun consumeSettingsPrompt() {
        _openSettingsPrompt.value = null
    }

    fun toggleMic() {
        _errorState.value = null
        when (voiceStatus.value) {
            VoiceStatus.LISTENING, VoiceStatus.WAKE_STANDBY -> {
                voiceEngine.stopListening()
                _currentTaskLabel.value = ""
            }
            VoiceStatus.SPEAKING -> {
                voiceEngine.stopSpeaking()
                startVoiceCapture(isWakeStandby = false)
            }
            VoiceStatus.IDLE -> {
                startVoiceCapture(isWakeStandby = false)
            }
        }
    }

    fun startVoiceCapture(isWakeStandby: Boolean) {
        refreshCapabilities()
        if (!_capabilities.value.micPermissionGranted) {
            _errorState.value = "Microphone permission is needed for voice commands."
            return
        }
        val localeTag = when (settings.value.languageMode) {
            LanguageMode.HINDI -> "hi-IN"
            LanguageMode.ENGLISH -> "en-IN"
            LanguageMode.AUTO -> "en-IN"
        }
        awaitingWakeCommand = isWakeStandby
        _currentTaskLabel.value = if (isWakeStandby) {
            "Listening for \"${settings.value.wakePhrase}\""
        } else {
            "Listening..."
        }
        voiceEngine.startListening(localeTag, isWakeStandby = isWakeStandby)
    }

    fun emergencyStop() {
        activeTaskJob?.cancel()
        activeTaskJob = null
        lastVoiceDrivenTurn = false
        awaitingWakeCommand = false
        _isBusy.value = false
        _pendingConfirmation.value = null
        _currentTaskLabel.value = ""
        voiceEngine.emergencyStopAll()
        _bannerMessage.value = "Emergency stop activated. Listening and active tasks halted."
        if (settings.value.wakeWordEnabled) {
            repository.updateSettings { it.copy(wakeWordEnabled = false) }
        }
    }

    private fun handleVoiceTranscript(rawTranscript: String) {
        val text = rawTranscript.trim()
        if (text.isBlank()) return
        val lower = text.lowercase()

        if (STOP_PHRASES.any { lower.contains(it) }) {
            emergencyStop()
            viewModelScope.launch {
                repository.addMessage(
                    ChatMessageEntity(
                        role = "assistant",
                        content = "Stopped listening. Tap the microphone whenever you need me.",
                        statusBadge = "STOPPED"
                    )
                )
            }
            return
        }

        if (awaitingWakeCommand) {
            val phrase = settings.value.wakePhrase.trim().lowercase()
            if (lower.contains(phrase)) {
                val remainder = text.substring(lower.indexOf(phrase) + phrase.length)
                    .trimStart(',', '.', ' ', '!', ':')
                    .trim()
                awaitingWakeCommand = false
                if (remainder.isBlank()) {
                    lastVoiceDrivenTurn = true
                    _currentTaskLabel.value = "Wake word detected — listening..."
                    voiceEngine.speak(
                        text = if (settings.value.languageMode == LanguageMode.HINDI) "Ji, boliye?" else "Yes, how can I help?",
                        languageTag = if (settings.value.languageMode == LanguageMode.HINDI) "hi" else "en",
                        voiceName = settings.value.selectedVoiceName,
                        rate = settings.value.speechRate,
                        pitch = settings.value.speechPitch
                    )
                    if (!settings.value.continuousMode) {
                        startVoiceCapture(isWakeStandby = false)
                    }
                    return
                } else {
                    submitCommand(remainder, isVoice = true)
                    return
                }
            } else {
                // Keep foreground wake standby running silently without sending background speech to AI
                if (settings.value.wakeWordEnabled) {
                    startVoiceCapture(isWakeStandby = true)
                }
                return
            }
        }

        submitCommand(text, isVoice = true)
    }

    fun submitCommand(rawInput: String, isVoice: Boolean = false) {
        val command = rawInput.trim()
        if (command.isBlank()) return

        _errorState.value = null
        _bannerMessage.value = null
        voiceEngine.stopSpeaking()
        lastVoiceDrivenTurn = isVoice

        val lower = command.lowercase()
        if (STOP_PHRASES.any { lower == it || lower == "stop" }) {
            emergencyStop()
            return
        }

        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            _isBusy.value = true
            _currentTaskLabel.value = "Understanding command..."
            refreshCapabilities()

            repository.addMessage(
                ChatMessageEntity(
                    role = "user",
                    content = command,
                    isVoiceInput = isVoice
                )
            )

            try {
                val recent = repository.getRecentMessages(12)
                val mems = if (settings.value.saveMemoryEnabled) repository.getAllMemories() else emptyList()

                val decision = aiBrain.planAndRespond(
                    userCommand = command,
                    assistantName = settings.value.assistantName,
                    languageMode = settings.value.languageMode,
                    recentMessages = recent,
                    memories = mems,
                    capabilities = _capabilities.value,
                    onProgress = { progress -> _currentTaskLabel.value = progress }
                )

                val shouldConfirm = when {
                    decision.action == AgentActionType.SHARE_CONTENT && !settings.value.confirmShareActions -> false
                    else -> decision.requiresConfirmation && decision.action != AgentActionType.NONE && decision.action != AgentActionType.BLOCKED_SECURITY
                }

                if (shouldConfirm) {
                    val prompt = decision.confirmationPrompt.ifBlank {
                        "Confirm ${decision.action.displayLabel}?"
                    }
                    val steps = decision.steps.mapIndexed { idx, s ->
                        AgentStep(s, if (idx == 0) StepStatus.DONE else StepStatus.WAITING_CONFIRM)
                    }
                    _pendingConfirmation.value = PendingConfirmation(
                        id = UUID.randomUUID().toString(),
                        commandText = command,
                        decision = decision,
                        isVoiceInput = isVoice,
                        summary = prompt,
                        riskLabel = decision.action.displayLabel
                    )
                    repository.addMessage(
                        ChatMessageEntity(
                            role = "assistant",
                            content = "${decision.displayReply}\n\n⏳ Waiting for your confirmation: $prompt",
                            languageTag = decision.responseLanguage,
                            planTitle = decision.planTitle,
                            planStepsJson = StepJsonCodec.encode(steps),
                            toolName = decision.action.wireName,
                            statusBadge = "CONFIRM"
                        )
                    )
                    repository.logTask(
                        TaskExecutionEntity(
                            commandText = command,
                            planTitle = decision.planTitle,
                            stepsSummary = decision.steps.joinToString(" → "),
                            toolName = decision.action.wireName,
                            status = "PENDING_CONFIRM",
                            detail = prompt,
                            isVoiceInput = isVoice
                        )
                    )
                    speakIfEnabled(decision.spokenReply, decision.responseLanguage)
                    _currentTaskLabel.value = "Awaiting confirmation"
                    return@launch
                }

                executeAndRecord(command, decision, isVoice)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI planning timed out", e)
                val msg = "AI request timed out. Please check your internet connection and try again."
                _errorState.value = msg
                repository.addMessage(
                    ChatMessageEntity(
                        role = "assistant",
                        content = msg,
                        isError = true,
                        statusBadge = "TIMEOUT"
                    )
                )
                repository.logTask(
                    TaskExecutionEntity(
                        commandText = command,
                        planTitle = "Timeout",
                        stepsSummary = "AI inference exceeded timeout window",
                        toolName = "AI_BRAIN",
                        status = "FAILED",
                        detail = msg,
                        isVoiceInput = isVoice
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Jarvis command processing failed", e)
                val msg = e.localizedMessage ?: "Unable to process command right now."
                _errorState.value = msg
                repository.addMessage(
                    ChatMessageEntity(
                        role = "assistant",
                        content = "Error: $msg",
                        isError = true,
                        statusBadge = "ERROR"
                    )
                )
                repository.logTask(
                    TaskExecutionEntity(
                        commandText = command,
                        planTitle = "Execution Error",
                        stepsSummary = "Failed before completion",
                        toolName = "AI_BRAIN",
                        status = "FAILED",
                        detail = msg,
                        isVoiceInput = isVoice
                    )
                )
            } finally {
                _isBusy.value = false
                if (voiceStatus.value == VoiceStatus.IDLE && _pendingConfirmation.value == null) {
                    _currentTaskLabel.value = ""
                }
            }
        }
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        activeTaskJob = viewModelScope.launch {
            _isBusy.value = true
            try {
                executeAndRecord(pending.commandText, pending.decision, pending.isVoiceInput)
            } finally {
                _isBusy.value = false
                _currentTaskLabel.value = ""
            }
        }
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        _currentTaskLabel.value = ""
        viewModelScope.launch {
            repository.addMessage(
                ChatMessageEntity(
                    role = "assistant",
                    content = "Action cancelled by you. No changes were made.",
                    statusBadge = "CANCELLED"
                )
            )
            repository.logTask(
                TaskExecutionEntity(
                    commandText = pending.commandText,
                    planTitle = pending.decision.planTitle,
                    stepsSummary = pending.decision.steps.joinToString(" → "),
                    toolName = pending.decision.action.wireName,
                    status = "CANCELLED",
                    detail = "Cancelled by user at confirmation step.",
                    isVoiceInput = pending.isVoiceInput
                )
            )
        }
    }

    private suspend fun executeAndRecord(
        command: String,
        decision: JarvisDecision,
        isVoice: Boolean
    ) {
        if (decision.action == AgentActionType.STOP_LISTENING) {
            voiceEngine.stopListening()
            _currentTaskLabel.value = ""
        } else {
            _currentTaskLabel.value = "Executing ${decision.action.displayLabel}..."
        }

        val result = actionExecutor.execute(decision, command)

        val steps = decision.steps.mapIndexed { idx, title ->
            val st = when {
                decision.action == AgentActionType.BLOCKED_SECURITY -> StepStatus.FAILED
                result.success -> StepStatus.DONE
                idx == decision.steps.lastIndex -> StepStatus.FAILED
                else -> StepStatus.DONE
            }
            AgentStep(title = title, status = st)
        }

        val finalText = buildString {
            append(decision.displayReply)
            if (decision.clarifyingQuestion.isNotBlank()) {
                append("\n\n")
                append(decision.clarifyingQuestion)
            }
            if (decision.action != AgentActionType.NONE && decision.action != AgentActionType.BLOCKED_SECURITY) {
                append("\n\n")
                append(if (result.success) "✓ " else "⚠ ")
                append(result.summary)
            }
            if (!result.extraOutput.isNullOrBlank()) {
                append("\n\n")
                append(result.extraOutput)
            }
        }

        repository.addMessage(
            ChatMessageEntity(
                role = "assistant",
                content = finalText,
                languageTag = decision.responseLanguage,
                planTitle = decision.planTitle,
                planStepsJson = StepJsonCodec.encode(steps),
                toolName = decision.action.wireName,
                statusBadge = result.statusCode,
                isError = !result.success && decision.action != AgentActionType.NONE
            )
        )

        repository.logTask(
            TaskExecutionEntity(
                commandText = command,
                planTitle = decision.planTitle,
                stepsSummary = decision.steps.joinToString(" → "),
                toolName = decision.action.wireName,
                status = result.statusCode,
                detail = result.summary,
                isVoiceInput = isVoice
            )
        )

        if (!result.openSettingsAction.isNullOrBlank()) {
            _openSettingsPrompt.value = result.openSettingsAction
        }

        val speechText = when {
            result.extraOutput != null && decision.action == AgentActionType.CALCULATE ->
                "The answer is ${result.extraOutput}."
            result.extraOutput != null && decision.action == AgentActionType.GET_WEATHER ->
                result.extraOutput
            !result.success && decision.action != AgentActionType.BLOCKED_SECURITY ->
                result.summary
            else -> decision.spokenReply
        }
        speakIfEnabled(speechText, decision.responseLanguage)
    }

    private fun speakIfEnabled(text: String, languageTag: String) {
        if (!settings.value.autoSpeakReplies) {
            if (settings.value.continuousMode && lastVoiceDrivenTurn) {
                lastVoiceDrivenTurn = false
                startVoiceCapture(isWakeStandby = false)
            }
            return
        }
        voiceEngine.speak(
            text = text,
            languageTag = languageTag,
            voiceName = settings.value.selectedVoiceName,
            rate = settings.value.speechRate,
            pitch = settings.value.speechPitch
        )
    }

    // Personalization & Settings
    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        repository.updateSettings(transform)
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(wakeWordEnabled = enabled) }
        if (enabled) {
            if (actionExecutor.readCapabilities().micPermissionGranted) {
                startVoiceCapture(isWakeStandby = true)
            } else {
                _errorState.value = "Grant Microphone permission in Security tab before enabling wake word."
                repository.updateSettings { it.copy(wakeWordEnabled = false) }
            }
        } else {
            if (voiceStatus.value == VoiceStatus.WAKE_STANDBY) {
                voiceEngine.stopListening()
            }
        }
    }

    fun testVoice() {
        val lang = if (settings.value.languageMode == LanguageMode.HINDI) "hi" else "en"
        val sample = if (lang == "hi") {
            "Namaste! Main ${settings.value.assistantName} hoon, aapki madad ke liye taiyaar."
        } else {
            "Hello! I am ${settings.value.assistantName}, your personal AI assistant."
        }
        voiceEngine.speak(
            text = sample,
            languageTag = lang,
            voiceName = settings.value.selectedVoiceName,
            rate = settings.value.speechRate,
            pitch = settings.value.speechPitch
        )
    }

    // Workspace CRUD
    fun clearConversation() {
        viewModelScope.launch { repository.clearMessages() }
    }

    fun clearTaskHistory() {
        viewModelScope.launch { repository.clearTasks() }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch { repository.deleteTask(id) }
    }

    fun addManualReminder(title: String, minutesFromNow: Int) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + minutesFromNow.coerceAtLeast(1) * 60_000L
            val id = repository.addReminder(ReminderEntity(title = title.trim(), triggerAtMillis = triggerAt))
            val scheduled = ReminderScheduler.scheduleReminder(getApplication(), id, title.trim(), triggerAt)
            if (scheduled) {
                repository.updateReminder(ReminderEntity(id = id, title = title.trim(), triggerAtMillis = triggerAt, alarmScheduled = true))
            }
        }
    }

    fun toggleReminderDone(reminder: ReminderEntity) {
        viewModelScope.launch {
            val updated = reminder.copy(isDone = !reminder.isDone)
            repository.updateReminder(updated)
            if (updated.isDone) {
                ReminderScheduler.cancelReminder(getApplication(), reminder.id)
            }
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            ReminderScheduler.cancelReminder(getApplication(), id)
            repository.deleteReminder(id)
        }
    }

    fun addManualNote(title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        viewModelScope.launch {
            repository.addNote(
                NoteEntity(
                    title = title.trim().ifBlank { "Untitled Note" },
                    content = content.trim()
                )
            )
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { repository.deleteNote(id) }
    }

    fun addManualMemory(key: String, value: String) {
        viewModelScope.launch { repository.upsertMemory(key, value) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch { repository.clearMemories() }
    }

    fun openAndroidIntent(action: String) {
        runCatching {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            getApplication<Application>().startActivity(intent)
        }.onFailure {
            _errorState.value = "Could not open Android system settings screen."
        }
    }

    override fun onCleared() {
        activeTaskJob?.cancel()
        voiceEngine.release()
        super.onCleared()
    }
}
