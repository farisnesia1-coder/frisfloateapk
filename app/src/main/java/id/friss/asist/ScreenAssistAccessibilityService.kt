package id.friss.asist

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Reads text exposed by Android Accessibility only after the user taps
 * "Baca layar". No screenshots, OCR, event-content monitoring, storage or upload.
 */
class ScreenAssistAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Events are deliberately ignored. Screen content is read only on user action.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (activeService === this) activeService = null
        super.onDestroy()
    }

    fun readVisibleScreen(): String {
        val collected = LinkedHashSet<String>()
        var visited = 0
        var totalChars = 0

        fun addText(raw: CharSequence?) {
            if (totalChars >= MAX_CHARS) return
            val value = raw?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return
            if (collected.add(value)) {
                totalChars += value.length
            }
        }

        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > MAX_DEPTH || visited >= MAX_NODES ||
                totalChars >= MAX_CHARS) return

            visited++
            val className = node.className?.toString().orEmpty()
            val isTextInput = node.isEditable ||
                className.contains("EditText", ignoreCase = true)

            if (node.isVisibleToUser && !node.isPassword && !isTextInput) {
                addText(node.text)
                addText(node.contentDescription)
            }

            for (index in 0 until node.childCount) {
                if (visited >= MAX_NODES || totalChars >= MAX_CHARS) break
                val child = try {
                    node.getChild(index)
                } catch (_: RuntimeException) {
                    null
                } ?: continue
                try {
                    walk(child, depth + 1)
                } finally {
                    child.recycle()
                }
            }
        }

        // TYPE_APPLICATION includes app content and app dialogs. The FRIS ASIST
        // overlay is a system overlay and is intentionally not traversed.
        var foundApplicationWindow = false
        val visibleWindows = try {
            windows
        } catch (_: RuntimeException) {
            emptyList()
        }

        for (window in visibleWindows) {
            try {
                if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val root = window.root ?: continue
                if (root.packageName?.toString() == packageName) {
                    root.recycle()
                    continue
                }
                foundApplicationWindow = true
                try {
                    walk(root, 0)
                } finally {
                    root.recycle()
                }
            } catch (_: RuntimeException) {
                // A window can disappear while the user is switching apps.
            } finally {
                window.recycle()
            }

            if (visited >= MAX_NODES || totalChars >= MAX_CHARS) break
        }

        // Compatibility fallback for devices that do not expose app windows.
        if (!foundApplicationWindow) {
            val root = try {
                rootInActiveWindow
            } catch (_: RuntimeException) {
                null
            }
            if (root != null && root.packageName?.toString() != packageName) {
                try {
                    walk(root, 0)
                } finally {
                    root.recycle()
                }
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

        @Volatile
        private var activeService: ScreenAssistAccessibilityService? = null

        fun readCurrentScreen(): String? = activeService?.readVisibleScreen()
    }
}
