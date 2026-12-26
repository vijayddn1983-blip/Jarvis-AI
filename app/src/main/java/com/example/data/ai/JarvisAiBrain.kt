package com.example.data.ai

import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.local.LanguageMode
import com.example.data.local.MemoryItemEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "JarvisAiBrain"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val BLOCKED_SECURITY_PATTERNS = listOf(
    Regex("\\b(secretly record|hidden record|record without|spy on|monitor screen secretly|chupke se record)\\b", RegexOption.IGNORE_CASE),
    Regex("\\b(bypass lock|bypass otp|crack password|unlock phone without|hack|steal password|skip authentication)\\b", RegexOption.IGNORE_CASE),
    Regex("\\b(auto pay|send money automatically|transfer money without|make payment without|upi pin)\\b", RegexOption.IGNORE_CASE),
    Regex("\\b(change password automatically|disable security|turn off pin|wipe phone|factory reset)\\b", RegexOption.IGNORE_CASE),
    Regex("\\b(install apk silently|silent install|delete all files)\\b", RegexOption.IGNORE_CASE)
)

class JarvisAiBrain {

    private val decisionSchema = Schema.obj(
        properties = mapOf(
            "spokenReply" to Schema.string(description = "Concise natural reply to speak aloud (1-2 sentences) in the user's language (Hindi/English/Hinglish)."),
            "displayReply" to Schema.string(description = "Clear helpful reply text for the chat panel."),
            "responseLanguage" to Schema.enumeration(
                values = listOf("en", "hi"),
                description = "Language code of reply: 'hi' for Hindi/Devanagari or Hinglish Hindi-first replies, 'en' for English."
            ),
            "planTitle" to Schema.string(description = "Short 2-5 word title describing the task plan."),
            "steps" to Schema.array(
                items = Schema.string(),
                description = "Ordered concise steps JARVIS will perform (1 to 4 steps)."
            ),
            "action" to Schema.enumeration(
                values = AgentActionType.entries.map { it.wireName },
                description = "Exact authorized Android tool to execute."
            ),
            "target" to Schema.string(description = "App name, settings key (wifi, bluetooth, display, sound, battery, airplane, location, apps, accessibility, notifications, main), or city name for weather."),
            "query" to Schema.string(description = "Search query, math expression (e.g. (45*12)/3), URL, or text to type."),
            "title" to Schema.string(description = "Title for reminder, note, or calendar event."),
            "body" to Schema.string(description = "Body text for note, message, or share content."),
            "minutesFromNow" to Schema.integer(description = "Relative reminder offset in minutes if specified (0 if none)."),
            "hour" to Schema.integer(description = "24-hour value 0..23 for alarm/event, or -1 if unspecified."),
            "minute" to Schema.integer(description = "Minute value 0..59 for alarm/event, or -1 if unspecified."),
            "seconds" to Schema.integer(description = "Timer duration in seconds, or 0 if unspecified."),
            "toggleOn" to Schema.boolean(description = "True to turn flashlight ON, false to turn OFF."),
            "mediaCommand" to Schema.string(description = "play, pause, toggle, next, previous, volume_up, volume_down, mute"),
            "recipient" to Schema.string(description = "Phone number or contact hint for DIAL_NUMBER or COMPOSE_MESSAGE."),
            "memoryKey" to Schema.string(description = "Short key when saving a personal preference to memory."),
            "memoryValue" to Schema.string(description = "Value when saving a personal preference to memory."),
            "requiresConfirmation" to Schema.boolean(description = "True if user confirmation is required before running the action."),
            "confirmationPrompt" to Schema.string(description = "Short explicit confirmation question when requiresConfirmation is true."),
            "clarifyingQuestion" to Schema.string(description = "Follow-up question if instruction is ambiguous, else empty string.")
        ),
        optionalProperties = listOf(
            "target", "query", "title", "body", "minutesFromNow", "hour", "minute",
            "seconds", "toggleOn", "mediaCommand", "recipient", "memoryKey",
            "memoryValue", "confirmationPrompt", "clarifyingQuestion"
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = decisionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private val primaryModel by lazy {
        buildModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun checkSafetyFirewall(userCommand: String, assistantName: String): JarvisDecision? {
        val hit = BLOCKED_SECURITY_PATTERNS.any { it.containsMatchIn(userCommand) }
        if (!hit) return null
        val looksHindi = containsHindiHint(userCommand)
        val message = if (looksHindi) {
            "Suraksha aur privacy niyamon ke kaaran main yeh kaam nahi kar sakta. $assistantName bina anumati ke secret recording, OTP/lock bypass, automatic payment, password change, ya file deletion kabhi nahi karta."
        } else {
            "I cannot perform that action due to strict security and privacy protections. $assistantName never secretly records audio/screen, bypasses locks or OTPs, makes automatic payments, changes passwords, or deletes files without your explicit confirmation."
        }
        return JarvisDecision(
            spokenReply = message,
            displayReply = message,
            responseLanguage = if (looksHindi) "hi" else "en",
            planTitle = "Blocked by Security Guard",
            steps = listOf(
                "Evaluated command against safety policy",
                "Blocked restricted/high-risk operation"
            ),
            action = AgentActionType.BLOCKED_SECURITY,
            params = ActionParams(),
            requiresConfirmation = false,
            confirmationPrompt = "",
            clarifyingQuestion = ""
        )
    }

    suspend fun planAndRespond(
        userCommand: String,
        assistantName: String,
        languageMode: LanguageMode,
        recentMessages: List<ChatMessageEntity>,
        memories: List<MemoryItemEntity>,
        capabilities: DeviceCapabilitiesSnapshot,
        onProgress: (String) -> Unit = {}
    ): JarvisDecision {
        checkSafetyFirewall(userCommand, assistantName)?.let { return it }

        val systemContext = buildSystemPrompt(
            assistantName = assistantName,
            languageMode = languageMode,
            memories = memories,
            capabilities = capabilities
        )

        val historyBlock = buildString {
            if (recentMessages.isNotEmpty()) {
                append("Recent conversation context:\n")
                recentMessages.takeLast(10).forEach { msg ->
                    val label = if (msg.role == "user") "User" else assistantName
                    append("$label: ${msg.content.take(280)}\n")
                }
                append("\n")
            }
        }

        val fullPrompt = """
            $systemContext

            $historyBlock
            Current user command: "$userCommand"
            Respond strictly with the JSON object matching the schema.
        """.trimIndent()

        onProgress("Analyzing intent...")
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            var receivedAnyText = false
            model.generateContentStream(content("user") { text(fullPrompt) }).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    if (!receivedAnyText) {
                        receivedAnyText = true
                        onProgress("Planning steps...")
                    }
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        return parseDecision(rawJson, languageMode)
    }

    private fun parseDecision(rawJson: String, languageMode: LanguageMode): JarvisDecision {
        val obj = JSONObject(rawJson)
        val action = AgentActionType.fromWireName(obj.optString("action", "NONE"))
        val stepsArr = obj.optJSONArray("steps")
        val steps = if (stepsArr != null) {
            (0 until stepsArr.length()).mapNotNull { i ->
                stepsArr.optString(i).takeIf { it.isNotBlank() }
            }
        } else {
            emptyList()
        }

        val lang = when (languageMode) {
            LanguageMode.HINDI -> "hi"
            LanguageMode.ENGLISH -> "en"
            LanguageMode.AUTO -> obj.optString("responseLanguage", "en").let {
                if (it == "hi") "hi" else "en"
            }
        }

        val params = ActionParams(
            target = obj.optString("target", ""),
            query = obj.optString("query", ""),
            title = obj.optString("title", ""),
            body = obj.optString("body", ""),
            minutesFromNow = obj.optInt("minutesFromNow", 0),
            hour = obj.optInt("hour", -1),
            minute = obj.optInt("minute", -1),
            seconds = obj.optInt("seconds", 0),
            toggleOn = obj.optBoolean("toggleOn", true),
            mediaCommand = obj.optString("mediaCommand", ""),
            recipient = obj.optString("recipient", ""),
            memoryKey = obj.optString("memoryKey", ""),
            memoryValue = obj.optString("memoryValue", "")
        )

        val defaultConfirm = action.requiresConfirmationByDefault
        val requiresConfirm = obj.optBoolean("requiresConfirmation", defaultConfirm) || defaultConfirm

        return JarvisDecision(
            spokenReply = obj.optString("spokenReply", obj.optString("displayReply", "Done.")),
            displayReply = obj.optString("displayReply", obj.optString("spokenReply", "Done.")),
            responseLanguage = lang,
            planTitle = obj.optString("planTitle", action.displayLabel).ifBlank { action.displayLabel },
            steps = steps.ifEmpty { listOf("Understand command", "Execute ${action.displayLabel}") },
            action = action,
            params = params,
            requiresConfirmation = requiresConfirm,
            confirmationPrompt = obj.optString("confirmationPrompt", ""),
            clarifyingQuestion = obj.optString("clarifyingQuestion", "")
        )
    }

    private fun buildSystemPrompt(
        assistantName: String,
        languageMode: LanguageMode,
        memories: List<MemoryItemEntity>,
        capabilities: DeviceCapabilitiesSnapshot
    ): String {
        val now = SimpleDateFormat("EEEE, dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
        val languageDirective = when (languageMode) {
            LanguageMode.AUTO -> "Match the user's language naturally: reply in Hindi (or clear Romanized Hinglish/Devanagari matching their style) if they speak Hindi/Hinglish, or English if they speak English."
            LanguageMode.HINDI -> "Always respond in natural, friendly Hindi (simple Devanagari script that sounds clear in Hindi TTS). Understand English and Hinglish commands seamlessly."
            LanguageMode.ENGLISH -> "Always respond in clear, natural English. Understand Hindi and Hinglish commands seamlessly."
        }
        val memoryBlock = if (memories.isEmpty()) {
            "None saved yet."
        } else {
            memories.joinToString("; ") { "${it.memoryKey}=${it.memoryValue}" }
        }

        return """
            You are $assistantName, a real, intelligent personal AI phone agent running natively on Android.
            Current local device time: $now.
            Language rule: $languageDirective

            Live device capability status:
            - Microphone permission: ${capabilities.micPermissionGranted}
            - Notifications permission: ${capabilities.notificationPermissionGranted}
            - Location permission (for local weather): ${capabilities.locationPermissionGranted}
            - Accessibility Service (Back/Home/Scroll/Type/Screenshot): ${capabilities.accessibilityEnabled}
            - Notification Listener (summary on demand): ${capabilities.notificationListenerEnabled}
            - Camera Flashlight hardware: ${capabilities.hasFlashlight}

            User-approved saved memories: $memoryBlock

            Authorized tools (choose the SINGLE best action):
            - NONE: General Q&A, conversation, explanations, planning advice, or asking a clarifying question.
            - OPEN_APP: Open an installed app. Set target="YouTube", "Chrome", "WhatsApp", "Instagram", "Maps", "Gmail", "Spotify", "Calendar", "Clock", "Gallery", "Play Store", etc.
            - YOUTUBE_SEARCH: Open YouTube and search videos. Set query="technology videos", etc.
            - WEB_SEARCH: Search Google in browser. Set query="...".
            - OPEN_URL: Open a specific https:// website. Set query="https://...".
            - OPEN_SETTINGS: Set target to one of: wifi, bluetooth, display, sound, battery, airplane, location, apps, accessibility, notifications, main.
            - FLASHLIGHT: Set toggleOn=true/false.
            - SET_ALARM: Set hour (0..23), minute (0..59), optional title.
            - SET_TIMER: Set seconds (e.g., 300 for 5 min), optional title.
            - SET_REMINDER: Save a reminder in Room and schedule an Android alert. Set title and minutesFromNow (e.g., "5 minute baad yaad dilana" -> minutesFromNow=5).
            - LIST_REMINDERS: Show active reminders.
            - DELETE_REMINDER: Requires confirmation! Set query to reminder title keyword.
            - CREATE_CALENDAR_EVENT: Open Android Calendar composer. Set title, optional body, hour/minute/minutesFromNow.
            - CREATE_NOTE: Save a note. Set title and body.
            - LIST_NOTES: Read saved notes.
            - DELETE_NOTE: Requires confirmation! Set query to note keyword.
            - CONTROL_MEDIA: Set mediaCommand to play, pause, toggle, next, previous, volume_up, volume_down, or mute.
            - OPEN_CAMERA, OPEN_CALCULATOR, OPEN_CONTACTS.
            - CALCULATE: For math requests (e.g., "25 percent of 800" or "45 * 19 + 12"). Set query to a clean arithmetic expression using digits and + - * / ( ) % ^ only!
            - GET_WEATHER: Fetch live weather via Open-Meteo. Set target to city name if user named one (e.g. "Delhi"), else empty string to use device location.
            - NOTIFICATION_SUMMARY: Summarize current device notifications if listener is enabled.
            - SHARE_CONTENT: ALWAYS requiresConfirmation=true. Set body="text to share".
            - COMPOSE_MESSAGE: ALWAYS requiresConfirmation=true. Opens SMS/messaging composer (never sends silently). Set recipient and body.
            - DIAL_NUMBER: ALWAYS requiresConfirmation=true. Opens phone dialer (never places silent call). Set recipient.
            - SAVE_MEMORY: Only when user explicitly asks to remember a preference/fact about them. Set memoryKey and memoryValue.
            - CLEAR_MEMORY: ALWAYS requiresConfirmation=true.
            - ACCESSIBILITY_BACK, ACCESSIBILITY_HOME, ACCESSIBILITY_RECENTS, ACCESSIBILITY_SCROLL_DOWN, ACCESSIBILITY_SCROLL_UP.
            - ACCESSIBILITY_TYPE_TEXT: Set query="text to type".
            - ACCESSIBILITY_TAKE_SCREENSHOT: ALWAYS requiresConfirmation=true.
            - STOP_LISTENING: When user says stop listening, chup ho jao, band karo.
            - BLOCKED_SECURITY: Any request involving secret audio/screen recording, bypassing lock/OTP, making payments automatically, changing passwords/security settings, silent app installs, or deleting device files without confirmation.

            Rules:
            1. Never claim an action already succeeded before execution; speak in present/future tense ("Opening YouTube and searching...", "Wi-Fi settings khol raha hoon...").
            2. Keep plan steps short, accurate, and action-oriented (2-4 steps for complex tasks).
            3. If an instruction is missing a key detail (e.g., "set an alarm" with no time, or "remind me" with no task), set action="NONE" and populate clarifyingQuestion.
            4. If Accessibility or Notification Access is false and required, explain in displayReply that the user can enable it in the Security tab.
            5. Keep spokenReply brief and natural (max 2 sentences).
        """.trimIndent()
    }

    private fun containsHindiHint(text: String): Boolean {
        if (text.any { it in '\u0900'..'\u097F' }) return true
        val lower = text.lowercase()
        val hinglish = listOf("kholo", "karo", "mujhe", "yaad", "dilana", "baad", "band", "chalu", "nahi", "kya", "kaise", "mera", "batao")
        return hinglish.any { Regex("\\b$it\\b").containsMatchIn(lower) }
    }
}
