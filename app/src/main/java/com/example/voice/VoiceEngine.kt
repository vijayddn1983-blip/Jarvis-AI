package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class TtsVoiceInfo(
    val name: String,
    val label: String,
    val localeTag: String
)

enum class VoiceStatus {
    IDLE,
    LISTENING,
    WAKE_STANDBY,
    SPEAKING
}

class VoiceEngine(
    context: Context,
    private val onFinalTranscript: (String) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onSpeakCompleted: () -> Unit
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var wakeModeActive = false
    private var activeLocaleTag = "en-IN"

    private val _voiceStatus = MutableStateFlow(VoiceStatus.IDLE)
    val voiceStatus: StateFlow<VoiceStatus> = _voiceStatus.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f) // Normalized 0f..1f
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<TtsVoiceInfo>>(emptyList())
    val availableVoices: StateFlow<List<TtsVoiceInfo>> = _availableVoices.asStateFlow()

    val isRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(appContext)

    init {
        mainHandler.post {
            tts = TextToSpeech(appContext, this)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _voiceStatus.value = VoiceStatus.SPEAKING
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        if (_voiceStatus.value == VoiceStatus.SPEAKING) {
                            _voiceStatus.value = VoiceStatus.IDLE
                        }
                        onSpeakCompleted()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        if (_voiceStatus.value == VoiceStatus.SPEAKING) {
                            _voiceStatus.value = VoiceStatus.IDLE
                        }
                        onSpeakCompleted()
                    }
                }
            })
            refreshVoices()
        }
    }

    private fun refreshVoices() {
        val list = tts?.voices
            ?.filter { voice ->
                val lang = voice.locale.language.lowercase()
                lang == "en" || lang == "hi"
            }
            ?.sortedWith(compareBy({ it.locale.language }, { it.locale.country }, { it.name }))
            ?.take(24)
            ?.map { v: Voice ->
                val langDisplay = v.locale.displayLanguage.ifBlank { v.locale.language }
                val country = v.locale.displayCountry.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                val shortName = v.name.substringAfterLast("-").take(14)
                TtsVoiceInfo(
                    name = v.name,
                    label = "$langDisplay$country • $shortName",
                    localeTag = v.locale.toLanguageTag()
                )
            }
            .orEmpty()
        _availableVoices.value = list
    }

    fun startListening(localeTag: String, isWakeStandby: Boolean = false) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                onSpeechError("Speech recognition service is not available on this device.")
                return@post
            }
            stopSpeaking()
            activeLocaleTag = localeTag
            wakeModeActive = isWakeStandby
            _partialTranscript.value = ""
            _rmsLevel.value = 0f

            ensureRecognizer()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            }

            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.startListening(intent)
                _voiceStatus.value = if (isWakeStandby) VoiceStatus.WAKE_STANDBY else VoiceStatus.LISTENING
            }.onFailure { err ->
                _voiceStatus.value = VoiceStatus.IDLE
                onSpeechError("Could not start microphone: ${err.localizedMessage ?: "Recognizer error"}")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            wakeModeActive = false
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            }
            if (_voiceStatus.value != VoiceStatus.SPEAKING) {
                _voiceStatus.value = VoiceStatus.IDLE
            }
        }
    }

    fun speak(
        text: String,
        languageTag: String,
        voiceName: String?,
        rate: Float,
        pitch: Float
    ) {
        val clean = text.trim()
        if (clean.isBlank()) {
            onSpeakCompleted()
            return
        }
        mainHandler.post {
            if (!isTtsReady || tts == null) {
                onSpeakCompleted()
                return@post
            }
            val targetLocale = when (languageTag.lowercase()) {
                "hi" -> Locale.forLanguageTag("hi-IN")
                else -> Locale.forLanguageTag("en-IN")
            }
            val chosenVoice = if (!voiceName.isNullOrBlank()) {
                tts?.voices?.firstOrNull { it.name == voiceName }
            } else {
                null
            }
            if (chosenVoice != null) {
                tts?.voice = chosenVoice
            } else {
                val res = tts?.setLanguage(targetLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.US)
                }
            }
            tts?.setSpeechRate(rate.coerceIn(0.6f, 1.6f))
            tts?.setPitch(pitch.coerceIn(0.6f, 1.5f))
            _voiceStatus.value = VoiceStatus.SPEAKING
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            runCatching { tts?.stop() }
            if (_voiceStatus.value == VoiceStatus.SPEAKING) {
                _voiceStatus.value = VoiceStatus.IDLE
            }
        }
    }

    fun emergencyStopAll() {
        stopListening()
        stopSpeaking()
        _voiceStatus.value = VoiceStatus.IDLE
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _voiceStatus.value = if (wakeModeActive) VoiceStatus.WAKE_STANDBY else VoiceStatus.LISTENING
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _rmsLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _rmsLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _rmsLevel.value = 0f
                    if (wakeModeActive && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                        // Gentle restart while user explicitly keeps foreground wake standby ON
                        mainHandler.postDelayed({
                            if (wakeModeActive) {
                                startListening(activeLocaleTag, isWakeStandby = true)
                            }
                        }, 350L)
                        return
                    }
                    _voiceStatus.value = VoiceStatus.IDLE
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network issue during speech recognition."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment."
                        else -> "Voice input error ($error)."
                    }
                    if (error != SpeechRecognizer.ERROR_CLIENT) {
                        onSpeechError(message)
                    }
                }

                override fun onResults(results: Bundle?) {
                    _rmsLevel.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    _partialTranscript.value = ""
                    val wasWake = wakeModeActive
                    _voiceStatus.value = VoiceStatus.IDLE
                    if (text.isNotBlank()) {
                        onFinalTranscript(text)
                    } else if (wasWake) {
                        startListening(activeLocaleTag, isWakeStandby = true)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    fun release() {
        mainHandler.post {
            wakeModeActive = false
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
        }
    }
}
