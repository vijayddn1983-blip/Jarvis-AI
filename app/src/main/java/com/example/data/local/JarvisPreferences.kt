package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LanguageMode(val code: String, val displayLabel: String, val nativeLabel: String) {
    AUTO("auto", "Auto / Hinglish", "Auto"),
    ENGLISH("en", "English", "EN"),
    HINDI("hi", "Hindi", "हिं")
}

data class JarvisSettings(
    val assistantName: String = "Jarvis",
    val languageMode: LanguageMode = LanguageMode.AUTO,
    val wakePhrase: String = "Hey Jarvis",
    val wakeWordEnabled: Boolean = false,
    val continuousMode: Boolean = false,
    val autoSpeakReplies: Boolean = true,
    val selectedVoiceName: String? = null,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val saveMemoryEnabled: Boolean = true,
    val confirmShareActions: Boolean = true,
    val allowAccessibilityActions: Boolean = true,
    val showQuickPrompts: Boolean = true
)

class JarvisPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<JarvisSettings> = _settings.asStateFlow()

    private fun readSettings(): JarvisSettings {
        val langCode = prefs.getString(KEY_LANGUAGE, LanguageMode.AUTO.code) ?: LanguageMode.AUTO.code
        val langMode = LanguageMode.entries.firstOrNull { it.code == langCode } ?: LanguageMode.AUTO
        val savedName = prefs.getString(KEY_ASSISTANT_NAME, "Jarvis")?.trim().orEmpty()
        val savedWake = prefs.getString(KEY_WAKE_PHRASE, "Hey Jarvis")?.trim().orEmpty()
        return JarvisSettings(
            assistantName = savedName.ifBlank { "Jarvis" },
            languageMode = langMode,
            wakePhrase = savedWake.ifBlank { "Hey Jarvis" },
            wakeWordEnabled = prefs.getBoolean(KEY_WAKE_ENABLED, false),
            continuousMode = prefs.getBoolean(KEY_CONTINUOUS_MODE, false),
            autoSpeakReplies = prefs.getBoolean(KEY_AUTO_SPEAK, true),
            selectedVoiceName = prefs.getString(KEY_VOICE_NAME, null)?.takeIf { it.isNotBlank() },
            speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f).coerceIn(0.6f, 1.6f),
            speechPitch = prefs.getFloat(KEY_SPEECH_PITCH, 1.0f).coerceIn(0.6f, 1.5f),
            saveMemoryEnabled = prefs.getBoolean(KEY_SAVE_MEMORY, true),
            confirmShareActions = prefs.getBoolean(KEY_CONFIRM_SHARE, true),
            allowAccessibilityActions = prefs.getBoolean(KEY_ALLOW_A11Y, true),
            showQuickPrompts = prefs.getBoolean(KEY_SHOW_QUICK_PROMPTS, true)
        )
    }

    fun update(transform: (JarvisSettings) -> JarvisSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_ASSISTANT_NAME, updated.assistantName.trim().ifBlank { "Jarvis" })
            .putString(KEY_LANGUAGE, updated.languageMode.code)
            .putString(KEY_WAKE_PHRASE, updated.wakePhrase.trim().ifBlank { "Hey Jarvis" })
            .putBoolean(KEY_WAKE_ENABLED, updated.wakeWordEnabled)
            .putBoolean(KEY_CONTINUOUS_MODE, updated.continuousMode)
            .putBoolean(KEY_AUTO_SPEAK, updated.autoSpeakReplies)
            .putString(KEY_VOICE_NAME, updated.selectedVoiceName.orEmpty())
            .putFloat(KEY_SPEECH_RATE, updated.speechRate.coerceIn(0.6f, 1.6f))
            .putFloat(KEY_SPEECH_PITCH, updated.speechPitch.coerceIn(0.6f, 1.5f))
            .putBoolean(KEY_SAVE_MEMORY, updated.saveMemoryEnabled)
            .putBoolean(KEY_CONFIRM_SHARE, updated.confirmShareActions)
            .putBoolean(KEY_ALLOW_A11Y, updated.allowAccessibilityActions)
            .putBoolean(KEY_SHOW_QUICK_PROMPTS, updated.showQuickPrompts)
            .apply()
        _settings.value = updated
    }

    companion object {
        private const val PREFS_NAME = "jarvis_preferences"
        private const val KEY_ASSISTANT_NAME = "assistant_name"
        private const val KEY_LANGUAGE = "language_mode"
        private const val KEY_WAKE_PHRASE = "wake_phrase"
        private const val KEY_WAKE_ENABLED = "wake_word_enabled"
        private const val KEY_CONTINUOUS_MODE = "continuous_mode"
        private const val KEY_AUTO_SPEAK = "auto_speak_replies"
        private const val KEY_VOICE_NAME = "selected_voice_name"
        private const val KEY_SPEECH_RATE = "speech_rate"
        private const val KEY_SPEECH_PITCH = "speech_pitch"
        private const val KEY_SAVE_MEMORY = "save_memory_enabled"
        private const val KEY_CONFIRM_SHARE = "confirm_share_actions"
        private const val KEY_ALLOW_A11Y = "allow_accessibility_actions"
        private const val KEY_SHOW_QUICK_PROMPTS = "show_quick_prompts"
    }
}
