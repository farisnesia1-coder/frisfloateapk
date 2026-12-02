package id.friss.asist

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Requests Android's system consent for one explicit, one-shot screen capture.
 * Closes immediately after handing the approved token to the service so the
 * previously visible app can return before the frame is captured.
 */
class ScreenCaptureActivity : Activity() {
    private val requestCode = 912

    companion object { const val EXTRA_SELECT_REGION = "select_region" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        setContentView(TextView(this).apply {
            text = "FRIS ASIST\n\nAndroid akan meminta izin satu kali untuk menangkap layar agar teks dapat dibaca secara lokal. Tekan Izinkan pada dialog sistem untuk melanjutkan."
            textSize = 16f
            setPadding(32, 48, 32, 32)
        })
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), requestCode)
    }

    @Deprecated("Platform callback required for MediaProjection consent result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != this.requestCode) return
        val selectRegion = intent.getBooleanExtra(EXTRA_SELECT_REGION, false)
        if (resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                .putExtra(ScreenCaptureService.EXTRA_SELECT_REGION, selectRegion)
            try {
                ContextCompat.startForegroundService(this, service)
            } catch (_: Exception) {
                Toast.makeText(this, "Tidak dapat memulai pemindaian layar.", Toast.LENGTH_LONG).show()
                sendCaptureFeedback(selectRegion, "Pemindaian layar tidak dapat dimulai.")
            }
        } else {
            val message = "Izin tangkap layar dibatalkan. Pemindaian tidak dijalankan."
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            sendCaptureFeedback(selectRegion, message)
        }
        finish()

    private fun sendCaptureFeedback(selectRegion: Boolean, message: String) {
        val action = if (selectRegion) {
            ScreenCaptureService.ACTION_REGION_CAPTURE_FAILED
        } else {
            ScreenCaptureService.ACTION_OCR_RESULT
        }
        sendBroadcast(Intent(action).setPackage(packageName).apply {
            if (!selectRegion) putExtra(ScreenCaptureService.EXTRA_OCR_TEXT, message)
        })
    }
    }
}
