package com.example.data.ai

import org.json.JSONArray
import org.json.JSONObject

enum class AgentActionType(val wireName: String, val displayLabel: String, val requiresConfirmationByDefault: Boolean = false) {
    NONE("NONE", "Conversation"),
    OPEN_APP("OPEN_APP", "Open App"),
    YOUTUBE_SEARCH("YOUTUBE_SEARCH", "YouTube Search"),
    WEB_SEARCH("WEB_SEARCH", "Web Search"),
    OPEN_URL("OPEN_URL", "Open Link"),
    OPEN_SETTINGS("OPEN_SETTINGS", "Open Settings"),
    FLASHLIGHT("FLASHLIGHT", "Flashlight"),
    SET_ALARM("SET_ALARM", "Set Alarm"),
    SET_TIMER("SET_TIMER", "Set Timer"),
    SET_REMINDER("SET_REMINDER", "Set Reminder"),
    LIST_REMINDERS("LIST_REMINDERS", "Check Reminders"),
    DELETE_REMINDER("DELETE_REMINDER", "Delete Reminder", true),
    CREATE_CALENDAR_EVENT("CREATE_CALENDAR_EVENT", "Calendar Event"),
    CREATE_NOTE("CREATE_NOTE", "Save Note"),
    LIST_NOTES("LIST_NOTES", "Read Notes"),
    DELETE_NOTE("DELETE_NOTE", "Delete Note", true),
    CONTROL_MEDIA("CONTROL_MEDIA", "Media Control"),
    OPEN_CAMERA("OPEN_CAMERA", "Open Camera"),
    OPEN_CALCULATOR("OPEN_CALCULATOR", "Open Calculator"),
    OPEN_CONTACTS("OPEN_CONTACTS", "Open Contacts"),
    CALCULATE("CALCULATE", "Calculate"),
    GET_WEATHER("GET_WEATHER", "Weather Check"),
    NOTIFICATION_SUMMARY("NOTIFICATION_SUMMARY", "Notifications"),
    SHARE_CONTENT("SHARE_CONTENT", "Share Content", true),
    COMPOSE_MESSAGE("COMPOSE_MESSAGE", "Compose Message", true),
    DIAL_NUMBER("DIAL_NUMBER", "Dial Call", true),
    SAVE_MEMORY("SAVE_MEMORY", "Save Memory"),
    CLEAR_MEMORY("CLEAR_MEMORY", "Clear Memory", true),
    ACCESSIBILITY_BACK("ACCESSIBILITY_BACK", "Navigate Back"),
    ACCESSIBILITY_HOME("ACCESSIBILITY_HOME", "Go Home"),
    ACCESSIBILITY_RECENTS("ACCESSIBILITY_RECENTS", "Recent Apps"),
    ACCESSIBILITY_SCROLL_DOWN("ACCESSIBILITY_SCROLL_DOWN", "Scroll Down"),
    ACCESSIBILITY_SCROLL_UP("ACCESSIBILITY_SCROLL_UP", "Scroll Up"),
    ACCESSIBILITY_TYPE_TEXT("ACCESSIBILITY_TYPE_TEXT", "Type Text"),
    ACCESSIBILITY_TAKE_SCREENSHOT("ACCESSIBILITY_TAKE_SCREENSHOT", "Take Screenshot", true),
    STOP_LISTENING("STOP_LISTENING", "Stop Listening"),
    BLOCKED_SECURITY("BLOCKED_SECURITY", "Security Guard");

    companion object {
        fun fromWireName(value: String): AgentActionType {
            val normalized = value.trim().uppercase()
            return entries.firstOrNull { it.wireName == normalized } ?: NONE
        }
    }
}

enum class StepStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED,
    SKIPPED,
    WAITING_CONFIRM
}

data class AgentStep(
    val title: String,
    val status: StepStatus = StepStatus.PENDING,
    val detail: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("title", title)
        put("status", status.name)
        put("detail", detail)
    }

    companion object {
        fun fromJson(obj: JSONObject): AgentStep {
            val status = StepStatus.entries.firstOrNull {
                it.name == obj.optString("status", StepStatus.PENDING.name)
            } ?: StepStatus.PENDING
            return AgentStep(
                title = obj.optString("title", ""),
                status = status,
                detail = obj.optString("detail", "")
            )
        }
    }
}

object StepJsonCodec {
    fun encode(steps: List<AgentStep>): String {
        val arr = JSONArray()
        steps.forEach { arr.put(it.toJson()) }
        return arr.toString()
    }

    fun decode(raw: String?): List<AgentStep> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { index -> AgentStep.fromJson(arr.getJSONObject(index)) }
        }.getOrDefault(emptyList())
    }
}

data class ActionParams(
    val target: String = "",
    val query: String = "",
    val title: String = "",
    val body: String = "",
    val minutesFromNow: Int = 0,
    val hour: Int = -1,
    val minute: Int = -1,
    val seconds: Int = 0,
    val toggleOn: Boolean = true,
    val mediaCommand: String = "",
    val recipient: String = "",
    val memoryKey: String = "",
    val memoryValue: String = ""
)

data class JarvisDecision(
    val spokenReply: String,
    val displayReply: String,
    val responseLanguage: String,
    val planTitle: String,
    val steps: List<String>,
    val action: AgentActionType,
    val params: ActionParams,
    val requiresConfirmation: Boolean,
    val confirmationPrompt: String,
    val clarifyingQuestion: String
)

data class DeviceCapabilitiesSnapshot(
    val micPermissionGranted: Boolean,
    val notificationPermissionGranted: Boolean,
    val locationPermissionGranted: Boolean,
    val accessibilityEnabled: Boolean,
    val notificationListenerEnabled: Boolean,
    val hasFlashlight: Boolean
)

data class ActionExecutionResult(
    val success: Boolean,
    val summary: String,
    val statusCode: String, // "SUCCESS", "FAILED", "BLOCKED", "NEEDS_PERMISSION", "CANCELLED"
    val extraOutput: String? = null,
    val openSettingsAction: String? = null
)

data class PendingConfirmation(
    val id: String,
    val commandText: String,
    val decision: JarvisDecision,
    val isVoiceInput: Boolean,
    val summary: String,
    val riskLabel: String
)
