package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Authorized Accessibility Service executed strictly on explicit user command.
 * Never monitors, logs, or uploads screen content in the background.
 */
class JarvisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        _isConnected.value = true
        Log.d(TAG, "JarvisAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no background screen monitoring or content scraping.
    }

    override fun onInterrupt() {
        Log.d(TAG, "JarvisAccessibilityService interrupted")
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun performRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun performScroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val targetAction = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        val scrollable = findNode(root) { node ->
            node.isScrollable && node.actionList.any { it.id == targetAction }
        }
        return scrollable?.performAction(targetAction) ?: false
    }

    fun performTypeIntoFocused(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: findNode(root) { it.isEditable && it.isVisibleToUser }
            ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun requestScreenshot(callback: (Boolean, String) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            callback(false, "Taking screenshots via Accessibility requires Android 9 (API 28) or higher.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            takeScreenshot(
                android.view.Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        screenshot.hardwareBuffer.close()
                        callback(true, "Screenshot captured with your permission.")
                    }

                    override fun onFailure(errorCode: Int) {
                        callback(false, "Screenshot failed (Android code $errorCode).")
                    }
                }
            )
        } else {
            val ok = performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            callback(ok, if (ok) "Screenshot requested." else "System declined screenshot request.")
        }
    }

    private fun findNode(
        root: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (root == null) return null
        if (predicate(root)) return root
        for (i in 0 until root.childCount) {
            val found = findNode(root.getChild(i), predicate)
            if (found != null) return found
        }
        return null
    }

    companion object {
        private const val TAG = "JarvisA11y"

        @Volatile
        var activeInstance: JarvisAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
