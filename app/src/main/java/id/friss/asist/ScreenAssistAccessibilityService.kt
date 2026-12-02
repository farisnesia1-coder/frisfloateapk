package id.friss.asist

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.accessibility.AccessibilityEvent

/**
 * Reads visible accessibility text only after the user taps "Baca layar".
 * It does not capture screenshots, monitor text changes, or upload/store content.
 */
class ScreenAssistAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally do not inspect or retain event content.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (activeService === this) activeService = null
        super.onDestroy()
    }

    fun readVisibleScreen(): String {
        // Prefer the underlying app window, not FRIS ASIST's own floating panel.
        var root: AccessibilityNodeInfo? = null
        for (window in windows) {
            val candidate = window.root
            if (candidate != null && candidate.packageName?.toString() != packageName &&
                window.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                root = candidate
                break
            }
            candidate?.recycle()
        }
        if (root == null) {
            val activeRoot = rootInActiveWindow
            if (activeRoot?.packageName?.toString() != packageName) root = activeRoot
            else activeRoot?.recycle()
        }
        val screenRoot = root ?: return ""
        val collected = LinkedHashSet<String>()
        var visited = 0

        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 28 || visited >= 600 || collected.sumOf { it.length } >= MAX_CHARS) return
            visited++

            val className = node.className?.toString().orEmpty()
            val isTextInput = node.isEditable || className.contains("EditText", ignoreCase = true)
            if (node.isVisibleToUser && !node.isPassword && !isTextInput) {
                node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { collected.add(it) }
                node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { collected.add(it) }
            }

            for (index in 0 until node.childCount) {
                if (visited >= 600 || collected.sumOf { it.length } >= MAX_CHARS) break
                val child = node.getChild(index)
                if (child != null) {
                    try { walk(child, depth + 1) } finally { child.recycle() }
                }
            }
        }

        try {
            walk(screenRoot, 0)
        } finally {
            screenRoot.recycle()
        }

        return collected.joinToString("\n").take(MAX_CHARS)
    }

    companion object {
        private const val MAX_CHARS = 6000
        @Volatile private var activeService: ScreenAssistAccessibilityService? = null

        fun readCurrentScreen(): String? = activeService?.readVisibleScreen()
    }
}
