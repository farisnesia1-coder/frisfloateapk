package id.friss.asist

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Reads the Accessibility tree and performs on-device OCR only after explicit user action. */
class ScreenAssistAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { super.onServiceConnected(); activeService = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* Event contents are ignored. */ }
    override fun onInterrupt() = Unit
    override fun onDestroy() { if (activeService === this) activeService = null; super.onDestroy() }

    fun readVisibleScreen(): String {
        val collected = LinkedHashSet<String>()
        var visited = 0
        var totalChars = 0
        fun addText(raw: CharSequence?) {
            if (totalChars >= MAX_CHARS) return
            val value = raw?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return
            if (collected.add(value)) totalChars += value.length
        }
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > MAX_DEPTH || visited >= MAX_NODES || totalChars >= MAX_CHARS) return
            visited++
            val className = node.className?.toString().orEmpty()
            val isInput = node.isEditable || className.contains("EditText", true)
            if (node.isVisibleToUser && !node.isPassword && !isInput) {
                addText(node.text); addText(node.contentDescription)
            }
            for (index in 0 until node.childCount) {
                if (visited >= MAX_NODES || totalChars >= MAX_CHARS) break
                val child = try { node.getChild(index) } catch (_: RuntimeException) { null } ?: continue
                try { walk(child, depth + 1) } finally { child.recycle() }
            }
        }
        var found = false
        val visibleWindows = try { windows } catch (_: RuntimeException) { emptyList() }
        for (window in visibleWindows) {
            try {
                if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val root = window.root ?: continue
                if (root.packageName?.toString() == packageName) { root.recycle(); continue }
                found = true
                try { walk(root, 0) } finally { root.recycle() }
            } catch (_: RuntimeException) {
            } finally { window.recycle() }
            if (visited >= MAX_NODES || totalChars >= MAX_CHARS) break
        }
        if (!found) {
            val root = try { rootInActiveWindow } catch (_: RuntimeException) { null }
            if (root != null && root.packageName?.toString() != packageName) {
                try { walk(root, 0) } finally { root.recycle() }
            } else root?.recycle()
        }
        return collected.joinToString("\n").take(MAX_CHARS)
    }

    private fun runOcr(bitmap: Bitmap, callback: (String?, String?) -> Unit) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { callback(it.text, null) }
            .addOnFailureListener { callback(null, it.localizedMessage ?: "OCR gagal membaca layar.") }
            .addOnCompleteListener { bitmap.recycle(); recognizer.close() }
    }

    companion object {
        private const val MAX_CHARS = 12000
        private const val MAX_DEPTH = 36
        private const val MAX_NODES = 1600
        @Volatile private var activeService: ScreenAssistAccessibilityService? = null
        fun readCurrentScreen(): String? = activeService?.readVisibleScreen()

        /** Android 11+ screenshot API belongs to Accessibility; no MediaProjection prompt. */
        fun scanCurrentScreen(callback: (String?, String?) -> Unit): Boolean {
            val service = activeService ?: return false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                callback(null, "OCR tanpa izin tambahan memerlukan Android 11+. Accessibility tetap tersedia.")
                return true
            }
            try {
                service.takeScreenshot(Display.DEFAULT_DISPLAY, service.mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(screenshot: ScreenshotResult) {
                            var bitmap: Bitmap? = null
                            try {
                                val buffer = screenshot.hardwareBuffer
                                try {
                                    val wrapped = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                                    bitmap = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                                    wrapped?.recycle()
                                } finally {
                                    buffer.close()
                                }
                                if (bitmap == null) callback(null, "Screenshot tidak bisa diproses. Coba lagi.")
                                else service.runOcr(bitmap!!, callback)
                            } catch (error: Throwable) {
                                bitmap?.recycle()
                                callback(null, "Gagal memproses screenshot: " + (error.localizedMessage ?: "kesalahan sistem"))
                            }
                        }
                        override fun onFailure(errorCode: Int) {
                            callback(null, "Android tidak mengizinkan pembacaan visual layar (kode " + errorCode + ").")
                        }
                    })
                return true
            } catch (error: Throwable) {
                callback(null, "Gagal mengambil screenshot: " + (error.localizedMessage ?: "kesalahan sistem"))
                return false
            }
        }
    }
}
