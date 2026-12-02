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
        val collected = LinkedHashSet<String>()
        var visited = 0

        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > MAX_DEPTH || visited >= MAX_NODES ||
                collected.sumOf { it.length } >= MAX_CHARS) return
            visited++

            val className = node.className?.toString().orEmpty()
            val isTextInput = node.isEditable || className.contains("EditText", ignoreCase = true)
            if (node.isVisibleToUser && !node.isPassword && !isTextInput) {
                node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { collected.add(it) }
                node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { collected.add(it) }
            }

            for (index in 0 until node.childCount) {
                if (visited >= MAX_NODES || collected.sumOf { it.length } >= MAX_CHARS) break
                val child = node.getChild(index)
                if (child != null) {
                    try { walk(child, depth + 1) } finally { child.recycle() }
                }
            }
        }

        // Read every visible application window (including dialogs and app popups),
        // but never inspect FRIS ASIST's own overlay or system UI.
        var foundApplicationWindow = false
        for (window in windows) {
            if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = window.root ?: continue
            if (root.packageName?.toString() == packageName) {
                root.recycle()
                continue
            }
            foundApplicationWindow = true
            try { walk(root, 0) } finally { root.recycle() }
            if (visited >= MAX_NODES || collected.sumOf { it.length } >= MAX_CHARS) break
        }

        if (!foundApplicationWindow) {
            val root = rootInActiveWindow
            if (root != null && root.packageName?.toString() != packageName) {
                try { walk(root, 0) } finally { root.recycle() }
            } else {
                root?.recycle()
            }
        }

        return collected.joinToString("\n").take(MAX_CHARS)
    }

    companion object {
        private const val MAX_CHARS = 12000
        private const val MAX_DEPTH = 36
        private const val MAX_NODES = 1600
        @Volatile private var activeService: ScreenAssistAccessibilityService? = null

        fun readCurrentScreen(): String? = activeService?.readVisibleScreen()
    }
}
