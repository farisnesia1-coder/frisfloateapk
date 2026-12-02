package id.friss.asist

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * Requests Android's system consent for one screen-capture session.
 * No capture begins until the user approves the system dialog.
 */
class ScreenCaptureActivity : Activity() {
    private val requestCode = 912
    companion object { const val EXTRA_SELECT_REGION = "select_region" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val info = TextView(this).apply {
            text = "FRIS ASIST\n\nAndroid akan meminta izin untuk menangkap layar satu kali agar teks dapat dibaca dengan OCR. Tekan Izinkan pada dialog sistem untuk melanjutkan."
            textSize = 16f
            setPadding(32, 48, 32, 32)
        }
        setContentView(info)
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), requestCode)
    }

    @Deprecated("Platform callback required for MediaProjection consent result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == this.requestCode && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                .putExtra(ScreenCaptureService.EXTRA_SELECT_REGION, intent.getBooleanExtra(EXTRA_SELECT_REGION, false))
            ContextCompat.startForegroundService(this, service)
        }
        finish()
    }
}
