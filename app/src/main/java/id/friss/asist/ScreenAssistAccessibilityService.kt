package id.friss.asist

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Reserved for explicit, user-triggered screen assistance actions.
 * This first scaffold does not inspect window text or collect screen content.
 */
class ScreenAssistAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
