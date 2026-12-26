package com.example.automation

import android.Manifest
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.data.ai.ActionExecutionResult
import com.example.data.ai.AgentActionType
import com.example.data.ai.DeviceCapabilitiesSnapshot
import com.example.data.ai.JarvisDecision
import com.example.data.local.JarvisRepository
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.weather.WeatherService
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

class DeviceActionExecutor(
    private val context: Context,
    private val repository: JarvisRepository,
    private val weatherService: WeatherService
) {
    private var torchCameraId: String? = null
    private var torchStateKnown: Boolean = false

    fun readCapabilities(): DeviceCapabilitiesSnapshot {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val notifGranted = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val locationGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val a11yEnabled = JarvisAccessibilityService.isConnected.value || isAccessibilityServiceEnabledInSettings()
        val notifListenerEnabled = JarvisNotificationListener.isConnected.value || isNotificationListenerEnabledInSettings()
        val hasFlash = findTorchCameraId() != null

        return DeviceCapabilitiesSnapshot(
            micPermissionGranted = micGranted,
            notificationPermissionGranted = notifGranted,
            locationPermissionGranted = locationGranted,
            accessibilityEnabled = a11yEnabled,
            notificationListenerEnabled = notifListenerEnabled,
            hasFlashlight = hasFlash
        )
    }

    suspend fun execute(decision: JarvisDecision, userCommand: String): ActionExecutionResult {
        val p = decision.params
        return when (decision.action) {
            AgentActionType.NONE -> ActionExecutionResult(true, "Conversation response ready.", "SUCCESS")
            AgentActionType.STOP_LISTENING -> ActionExecutionResult(true, "Listening stopped.", "SUCCESS")
            AgentActionType.BLOCKED_SECURITY -> ActionExecutionResult(false, "Blocked by security policy.", "BLOCKED")

            AgentActionType.OPEN_APP -> openInstalledApp(p.target.ifBlank { userCommand })
            AgentActionType.YOUTUBE_SEARCH -> openYouTubeSearch(p.query.ifBlank { p.target })
            AgentActionType.WEB_SEARCH -> openWebSearch(p.query.ifBlank { p.target })
            AgentActionType.OPEN_URL -> openUrl(p.query.ifBlank { p.target })
            AgentActionType.OPEN_SETTINGS -> openSettingsScreen(p.target)
            AgentActionType.FLASHLIGHT -> toggleFlashlight(p.toggleOn)
            AgentActionType.SET_ALARM -> setAlarm(p.hour, p.minute, p.title)
            AgentActionType.SET_TIMER -> setTimer(p.seconds, p.title)
            AgentActionType.SET_REMINDER -> createReminder(p.title.ifBlank { userCommand }, p.minutesFromNow, p.hour, p.minute)
            AgentActionType.LIST_REMINDERS -> listReminders()
            AgentActionType.DELETE_REMINDER -> deleteReminders(p.query.ifBlank { p.title })
            AgentActionType.CREATE_CALENDAR_EVENT -> createCalendarEvent(p.title, p.body, p.minutesFromNow, p.hour, p.minute)
            AgentActionType.CREATE_NOTE -> createNote(p.title, p.body.ifBlank { userCommand })
            AgentActionType.LIST_NOTES -> listNotes()
            AgentActionType.DELETE_NOTE -> deleteNotes(p.query.ifBlank { p.title })
            AgentActionType.CONTROL_MEDIA -> controlMedia(p.mediaCommand)
            AgentActionType.OPEN_CAMERA -> launchIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Opened Camera.")
            AgentActionType.OPEN_CALCULATOR -> openCalculator()
            AgentActionType.OPEN_CONTACTS -> launchIntent(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI), "Opened Contacts.")
            AgentActionType.CALCULATE -> evaluateMath(p.query.ifBlank { userCommand })
            AgentActionType.GET_WEATHER -> fetchWeather(p.target.ifBlank { p.query })
            AgentActionType.NOTIFICATION_SUMMARY -> summarizeNotifications()
            AgentActionType.SHARE_CONTENT -> shareContent(p.body.ifBlank { p.query }, p.title)
            AgentActionType.COMPOSE_MESSAGE -> composeMessage(p.recipient, p.body)
            AgentActionType.DIAL_NUMBER -> openDialer(p.recipient)
            AgentActionType.SAVE_MEMORY -> saveMemory(p.memoryKey, p.memoryValue)
            AgentActionType.CLEAR_MEMORY -> clearMemory()

            AgentActionType.ACCESSIBILITY_BACK -> runA11y("Back") { it.performBack() }
            AgentActionType.ACCESSIBILITY_HOME -> runA11y("Home") { it.performHome() }
            AgentActionType.ACCESSIBILITY_RECENTS -> runA11y("Recents") { it.performRecents() }
            AgentActionType.ACCESSIBILITY_SCROLL_DOWN -> runA11y("Scroll down") { it.performScroll(forward = true) }
            AgentActionType.ACCESSIBILITY_SCROLL_UP -> runA11y("Scroll up") { it.performScroll(forward = false) }
            AgentActionType.ACCESSIBILITY_TYPE_TEXT -> runA11y("Type text") {
                if (p.query.isBlank()) false else it.performTypeIntoFocused(p.query)
            }
            AgentActionType.ACCESSIBILITY_TAKE_SCREENSHOT -> takeScreenshotViaA11y()
        }
    }

    private fun openInstalledApp(rawTarget: String): ActionExecutionResult {
        val target = rawTarget.trim().lowercase()
        val knownPackages = listOf(
            "youtube" to listOf("com.google.android.youtube"),
            "chrome" to listOf("com.android.chrome"),
            "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
            "instagram" to listOf("com.instagram.android"),
            "maps" to listOf("com.google.android.apps.maps"),
            "gmail" to listOf("com.google.android.gm"),
            "spotify" to listOf("com.spotify.music"),
            "telegram" to listOf("org.telegram.messenger"),
            "calendar" to listOf("com.google.android.calendar"),
            "clock" to listOf("com.google.android.deskclock", "com.android.deskclock"),
            "play store" to listOf("com.android.vending"),
            "gallery" to listOf("com.google.android.apps.photos"),
            "photos" to listOf("com.google.android.apps.photos"),
            "calculator" to listOf("com.google.android.calculator", "com.android.calculator2"),
            "contacts" to listOf("com.google.android.contacts", "com.android.contacts"),
            "camera" to listOf("com.android.camera", "com.google.android.GoogleCamera"),
            "settings" to listOf("com.android.settings")
        )

        if (target.contains("calculator")) return openCalculator()
        if (target.contains("camera")) return launchIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Opened Camera.")
        if (target.contains("contact")) return launchIntent(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI), "Opened Contacts.")
        if (target.contains("setting")) return openSettingsScreen("main")

        val pm = context.packageManager
        for ((keyword, pkgs) in knownPackages) {
            if (target.contains(keyword)) {
                for (pkg in pkgs) {
                    val launch = pm.getLaunchIntentForPackage(pkg)
                    if (launch != null) {
                        return launchIntent(launch, "Opened ${keyword.replaceFirstChar { it.uppercase() }}.")
                    }
                }
            }
        }

        // Dynamic search across installed launcher activities visible via <queries>
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label == target || label.contains(target) || target.contains(label)
        }
        if (match != null) {
            val pkg = match.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                val appLabel = match.loadLabel(pm).toString()
                return launchIntent(launch, "Opened $appLabel.")
            }
        }

        return ActionExecutionResult(
            success = false,
            summary = "Could not find '$rawTarget' installed on this device.",
            statusCode = "FAILED"
        )
    }

    private fun openYouTubeSearch(query: String): ActionExecutionResult {
        val cleanQuery = query.trim().ifBlank { "technology videos" }
        val appSearch = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra(SearchManager.QUERY, cleanQuery)
        }
        val appResult = launchIntent(appSearch, "Searching YouTube for '$cleanQuery'.")
        if (appResult.success) return appResult

        val webUri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(cleanQuery)}")
        return launchIntent(Intent(Intent.ACTION_VIEW, webUri), "Opened YouTube search for '$cleanQuery' in browser.")
    }

    private fun openWebSearch(query: String): ActionExecutionResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return ActionExecutionResult(false, "Please specify what you want to search.", "FAILED")
        }
        val searchUri = Uri.parse("https://www.google.com/search?q=${Uri.encode(cleanQuery)}")
        return launchIntent(Intent(Intent.ACTION_VIEW, searchUri), "Searched Google for '$cleanQuery'.")
    }

    private fun openUrl(rawUrl: String): ActionExecutionResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return ActionExecutionResult(false, "No valid website URL provided.", "FAILED")
        }
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = Uri.parse(normalized)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") {
            return ActionExecutionResult(false, "Blocked unsafe link scheme '$scheme'. Only HTTP/HTTPS links are allowed.", "BLOCKED")
        }
        return launchIntent(Intent(Intent.ACTION_VIEW, uri), "Opened $normalized.")
    }

    private fun openSettingsScreen(targetRaw: String): ActionExecutionResult {
        val key = targetRaw.trim().lowercase()
        val (action, label) = when {
            key.contains("wifi") || key.contains("wi-fi") || key.contains("internet") ->
                Settings.ACTION_WIFI_SETTINGS to "Wi-Fi settings"
            key.contains("bluetooth") -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth settings"
            key.contains("display") || key.contains("bright") -> Settings.ACTION_DISPLAY_SETTINGS to "Display settings"
            key.contains("sound") || key.contains("volume") -> Settings.ACTION_SOUND_SETTINGS to "Sound settings"
            key.contains("battery") -> Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery settings"
            key.contains("airplane") || key.contains("flight") -> Settings.ACTION_AIRPLANE_MODE_SETTINGS to "Airplane mode settings"
            key.contains("location") || key.contains("gps") -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location settings"
            key.contains("accessibility") -> Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility settings"
            key.contains("notif") -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS to "Notification access settings"
            key.contains("app") -> Settings.ACTION_APPLICATION_SETTINGS to "App settings"
            else -> Settings.ACTION_SETTINGS to "Phone settings"
        }
        return launchIntent(Intent(action), "Opened $label.")
    }

    private fun toggleFlashlight(turnOn: Boolean): ActionExecutionResult {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ActionExecutionResult(false, "Camera hardware manager unavailable.", "FAILED")
        val camId = findTorchCameraId()
            ?: return ActionExecutionResult(false, "This device does not expose a camera flashlight.", "FAILED")
        return runCatching {
            cm.setTorchMode(camId, turnOn)
            torchStateKnown = turnOn
            ActionExecutionResult(true, if (turnOn) "Flashlight turned ON." else "Flashlight turned OFF.", "SUCCESS")
        }.getOrElse { e ->
            ActionExecutionResult(false, "Could not toggle flashlight: ${e.localizedMessage ?: "hardware busy"}.", "FAILED")
        }
    }

    private fun findTorchCameraId(): String? {
        torchCameraId?.let { return it }
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
        val found = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
        torchCameraId = found
        return found
    }

    private fun setAlarm(hour: Int, minute: Int, label: String): ActionExecutionResult {
        if (hour !in 0..23) {
            return ActionExecutionResult(false, "Please tell me the exact hour and minute for the alarm.", "FAILED")
        }
        val safeMinute = if (minute in 0..59) minute else 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMinute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Jarvis Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        val formatted = String.format(Locale.US, "%02d:%02d", hour, safeMinute)
        return launchIntent(intent, "Setting alarm for $formatted.")
    }

    private fun setTimer(seconds: Int, label: String): ActionExecutionResult {
        if (seconds <= 0) {
            return ActionExecutionResult(false, "Please specify a valid timer duration.", "FAILED")
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Jarvis Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        val display = if (seconds >= 60) "${seconds / 60}m ${seconds % 60}s" else "${seconds}s"
        return launchIntent(intent, "Starting timer for $display.")
    }

    private suspend fun createReminder(
        title: String,
        minutesFromNow: Int,
        hour: Int,
        minute: Int
    ): ActionExecutionResult {
        val cal = Calendar.getInstance()
        val triggerMillis = when {
            minutesFromNow > 0 -> System.currentTimeMillis() + minutesFromNow * 60_000L
            hour in 0..23 -> {
                cal.set(Calendar.HOUR_OF_DAY, hour)
                cal.set(Calendar.MINUTE, if (minute in 0..59) minute else 0)
                cal.set(Calendar.SECOND, 0)
                if (cal.timeInMillis <= System.currentTimeMillis()) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                cal.timeInMillis
            }
            else -> System.currentTimeMillis() + 5 * 60_000L
        }
        val cleanTitle = title.trim().ifBlank { "Reminder" }
        val id = repository.addReminder(
            ReminderEntity(
                title = cleanTitle,
                triggerAtMillis = triggerMillis,
                alarmScheduled = false
            )
        )
        val scheduled = ReminderScheduler.scheduleReminder(context, id, cleanTitle, triggerMillis)
        if (scheduled) {
            repository.updateReminder(
                ReminderEntity(
                    id = id,
                    title = cleanTitle,
                    triggerAtMillis = triggerMillis,
                    alarmScheduled = true
                )
            )
        }
        val formattedTime = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(Date(triggerMillis))
        val detail = if (scheduled) {
            "Reminder saved and alert scheduled for $formattedTime."
        } else {
            "Reminder saved for $formattedTime (enable Notifications in Security tab for pop-up alerts)."
        }
        return ActionExecutionResult(true, detail, "SUCCESS", extraOutput = "$cleanTitle • $formattedTime")
    }

    private suspend fun listReminders(): ActionExecutionResult {
        val active = repository.getActiveReminders()
        if (active.isEmpty()) {
            return ActionExecutionResult(true, "You have no active reminders.", "SUCCESS")
        }
        val fmt = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
        val text = active.take(6).joinToString("\n") {
            "• ${it.title} (${fmt.format(Date(it.triggerAtMillis))})"
        }
        return ActionExecutionResult(true, "Found ${active.size} active reminder(s).", "SUCCESS", extraOutput = text)
    }

    private suspend fun deleteReminders(query: String): ActionExecutionResult {
        val clean = query.trim()
        if (clean.isBlank()) {
            return ActionExecutionResult(false, "Specify which reminder to delete.", "FAILED")
        }
        val count = repository.deleteRemindersMatching(clean)
        return if (count > 0) {
            ActionExecutionResult(true, "Deleted $count reminder(s) matching '$clean'.", "SUCCESS")
        } else {
            ActionExecutionResult(false, "No reminder matched '$clean'.", "FAILED")
        }
    }

    private fun createCalendarEvent(
        title: String,
        body: String,
        minutesFromNow: Int,
        hour: Int,
        minute: Int
    ): ActionExecutionResult {
        val cal = Calendar.getInstance()
        when {
            hour in 0..23 -> {
                cal.set(Calendar.HOUR_OF_DAY, hour)
                cal.set(Calendar.MINUTE, if (minute in 0..59) minute else 0)
                if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            minutesFromNow > 0 -> cal.add(Calendar.MINUTE, minutesFromNow)
            else -> cal.add(Calendar.HOUR_OF_DAY, 1)
        }
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.ifBlank { "Jarvis Event" })
            if (body.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, body)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, cal.timeInMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, cal.timeInMillis + 60 * 60_000L)
        }
        return launchIntent(intent, "Opened Calendar to review and save your event.")
    }

    private suspend fun createNote(title: String, body: String): ActionExecutionResult {
        val cleanBody = body.trim()
        val cleanTitle = title.trim().ifBlank {
            cleanBody.split(" ").take(5).joinToString(" ").ifBlank { "Quick Note" }
        }
        repository.addNote(NoteEntity(title = cleanTitle, content = cleanBody))
        return ActionExecutionResult(true, "Saved note '$cleanTitle' in Hub.", "SUCCESS", extraOutput = cleanBody)
    }

    private suspend fun listNotes(): ActionExecutionResult {
        val notes = repository.getRecentNotes()
        if (notes.isEmpty()) {
            return ActionExecutionResult(true, "You don't have any saved notes yet.", "SUCCESS")
        }
        val preview = notes.take(5).joinToString("\n") {
            "• ${it.title}: ${it.content.take(70)}"
        }
        return ActionExecutionResult(true, "Showing ${notes.size} note(s).", "SUCCESS", extraOutput = preview)
    }

    private suspend fun deleteNotes(query: String): ActionExecutionResult {
        val clean = query.trim()
        if (clean.isBlank()) {
            return ActionExecutionResult(false, "Specify which note to delete.", "FAILED")
        }
        val count = repository.deleteNotesMatching(clean)
        return if (count > 0) {
            ActionExecutionResult(true, "Deleted $count note(s) matching '$clean'.", "SUCCESS")
        } else {
            ActionExecutionResult(false, "No note matched '$clean'.", "FAILED")
        }
    }

    private fun controlMedia(commandRaw: String): ActionExecutionResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ActionExecutionResult(false, "Audio manager unavailable.", "FAILED")
        val cmd = commandRaw.trim().lowercase()
        return when {
            cmd.contains("volume_up") || cmd == "louder" -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                ActionExecutionResult(true, "Increased media volume.", "SUCCESS")
            }
            cmd.contains("volume_down") || cmd == "quieter" -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                ActionExecutionResult(true, "Lowered media volume.", "SUCCESS")
            }
            cmd.contains("mute") -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                ActionExecutionResult(true, "Muted media audio.", "SUCCESS")
            }
            cmd.contains("next") || cmd.contains("skip") -> {
                sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_NEXT)
                ActionExecutionResult(true, "Skipped to next track.", "SUCCESS")
            }
            cmd.contains("prev") || cmd.contains("back") -> {
                sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                ActionExecutionResult(true, "Returned to previous track.", "SUCCESS")
            }
            cmd.contains("pause") -> {
                sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_PAUSE)
                ActionExecutionResult(true, "Paused media playback.", "SUCCESS")
            }
            cmd.contains("play") || cmd.contains("resume") -> {
                sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_PLAY)
                ActionExecutionResult(true, "Resumed media playback.", "SUCCESS")
            }
            else -> {
                sendMediaKey(am, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                ActionExecutionResult(true, "Toggled media playback.", "SUCCESS")
            }
        }
    }

    private fun sendMediaKey(am: AudioManager, keyCode: Int) {
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun openCalculator(): ActionExecutionResult {
        val calcIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
        val result = launchIntent(calcIntent, "Opened Calculator.")
        if (result.success) return result
        return openInstalledApp("calculator")
    }

    private fun evaluateMath(expression: String): ActionExecutionResult {
        return MathEvaluator.evaluate(expression).fold(
            onSuccess = { value ->
                val formatted = DecimalFormat("#,##0.######").format(value)
                ActionExecutionResult(true, "$expression = $formatted", "SUCCESS", extraOutput = formatted)
            },
            onFailure = { err ->
                ActionExecutionResult(false, "Could not calculate '$expression': ${err.message}", "FAILED")
            }
        )
    }

    private suspend fun fetchWeather(cityQuery: String): ActionExecutionResult {
        val hasLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return weatherService.fetchWeather(cityQuery.ifBlank { null }, hasLocation).fold(
            onSuccess = { w ->
                val out = "${w.locationName}: ${String.format(Locale.US, "%.1f", w.temperatureC)}°C (${w.condition}), feels like ${String.format(Locale.US, "%.1f", w.feelsLikeC)}°C, humidity ${w.humidityPct}%, wind ${String.format(Locale.US, "%.1f", w.windKmh)} km/h"
                ActionExecutionResult(true, "Live weather fetched via Open-Meteo.", "SUCCESS", extraOutput = out)
            },
            onFailure = { err ->
                ActionExecutionResult(false, err.localizedMessage ?: "Failed to fetch live weather.", "FAILED")
            }
        )
    }

    private fun summarizeNotifications(): ActionExecutionResult {
        val listener = JarvisNotificationListener.instance
            ?: return ActionExecutionResult(
                success = false,
                summary = "Notification Access is not enabled. Open Security tab to grant Notification Reader access.",
                statusCode = "NEEDS_PERMISSION",
                openSettingsAction = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            )
        val snaps = listener.getCurrentSummarySnapshots(limit = 8)
        if (snaps.isEmpty()) {
            return ActionExecutionResult(true, "No active notifications right now.", "SUCCESS")
        }
        val formatted = snaps.joinToString("\n") {
            "• [${it.packageName}] ${it.title}${if (it.text.isNotBlank()) ": ${it.text}" else ""}"
        }
        return ActionExecutionResult(true, "Summarized ${snaps.size} active notification(s).", "SUCCESS", extraOutput = formatted)
    }

    private fun shareContent(body: String, title: String): ActionExecutionResult {
        val shareText = body.trim().ifBlank { title.trim() }
        if (shareText.isBlank()) {
            return ActionExecutionResult(false, "Nothing provided to share.", "FAILED")
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
        }
        val chooser = Intent.createChooser(sendIntent, "Share via")
        return launchIntent(chooser, "Opened Android share sheet.")
    }

    private fun composeMessage(recipient: String, body: String): ActionExecutionResult {
        val uri = Uri.parse("smsto:${Uri.encode(recipient.trim())}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
        }
        return launchIntent(intent, "Opened messaging app for your final review and send.")
    }

    private fun openDialer(recipient: String): ActionExecutionResult {
        val sanitized = recipient.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        val uri = if (sanitized.isNotBlank()) Uri.parse("tel:$sanitized") else Uri.parse("tel:")
        return launchIntent(Intent(Intent.ACTION_DIAL, uri), "Opened Phone dialer.")
    }

    private suspend fun saveMemory(key: String, value: String): ActionExecutionResult {
        if (!repository.settings.value.saveMemoryEnabled) {
            return ActionExecutionResult(false, "Conversation memory is turned off in Settings.", "BLOCKED")
        }
        if (key.isBlank() || value.isBlank()) {
            return ActionExecutionResult(false, "Missing detail to save in memory.", "FAILED")
        }
        repository.upsertMemory(key, value)
        return ActionExecutionResult(true, "Saved to memory: $key → $value", "SUCCESS")
    }

    private suspend fun clearMemory(): ActionExecutionResult {
        repository.clearMemories()
        return ActionExecutionResult(true, "Cleared all saved conversation memory.", "SUCCESS")
    }

    private fun runA11y(actionName: String, op: (JarvisAccessibilityService) -> Boolean): ActionExecutionResult {
        if (!repository.settings.value.allowAccessibilityActions) {
            return ActionExecutionResult(false, "Accessibility control is disabled in Jarvis Settings.", "BLOCKED")
        }
        val service = JarvisAccessibilityService.activeInstance
            ?: return ActionExecutionResult(
                success = false,
                summary = "Enable 'Jarvis Assistant Control' in Android Accessibility Settings to use $actionName.",
                statusCode = "NEEDS_PERMISSION",
                openSettingsAction = Settings.ACTION_ACCESSIBILITY_SETTINGS
            )
        val ok = op(service)
        return if (ok) {
            ActionExecutionResult(true, "Executed $actionName via Accessibility.", "SUCCESS")
        } else {
            ActionExecutionResult(false, "Could not perform $actionName on the current screen.", "FAILED")
        }
    }

    private suspend fun takeScreenshotViaA11y(): ActionExecutionResult {
        if (!repository.settings.value.allowAccessibilityActions) {
            return ActionExecutionResult(false, "Accessibility control is disabled in Jarvis Settings.", "BLOCKED")
        }
        val service = JarvisAccessibilityService.activeInstance
            ?: return ActionExecutionResult(
                success = false,
                summary = "Enable 'Jarvis Assistant Control' in Accessibility Settings to take a screenshot.",
                statusCode = "NEEDS_PERMISSION",
                openSettingsAction = Settings.ACTION_ACCESSIBILITY_SETTINGS
            )
        return suspendCancellableCoroutine { cont ->
            service.requestScreenshot { ok, msg ->
                if (cont.isActive) {
                    cont.resume(ActionExecutionResult(ok, msg, if (ok) "SUCCESS" else "FAILED"))
                }
            }
        }
    }

    private fun launchIntent(intent: Intent, successMessage: String): ActionExecutionResult {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ActionExecutionResult(true, successMessage, "SUCCESS")
        }.getOrElse { e ->
            ActionExecutionResult(false, "No supported app found (${e.localizedMessage ?: "Activity unavailable"}).", "FAILED")
        }
    }

    private fun isAccessibilityServiceEnabledInSettings(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains("${context.packageName}/${JarvisAccessibilityService::class.java.name}")
    }

    private fun isNotificationListenerEnabledInSettings(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.contains(context.packageName)
    }
}
