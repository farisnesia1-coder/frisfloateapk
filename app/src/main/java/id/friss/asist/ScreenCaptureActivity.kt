package id.friss.asist

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.core.content.ContextCompat
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.widget.Toast

/**
 * Requests Android's system consent for one screen-capture session.
 * No capture begins until the user approves the system dialog.
 */
class ScreenCaptureActivity : Activity() {
    private val requestCode = 912
    private var receiverRegistered = false
    private lateinit var infoView: TextView
    private val mainHandler = Handler(Looper.getMainLooper())
    private val captureTimeout = Runnable {
        if (receiverRegistered) {
            Toast.makeText(this, "Pemindaian terlalu lama. Coba ulangi.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private val regionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ScreenCaptureService.ACTION_REGION_CAPTURE_READY -> {
                    mainHandler.removeCallbacks(captureTimeout)
                    val path = intent.getStringExtra(ScreenCaptureService.EXTRA_CAPTURE_PATH)
                    if (!path.isNullOrBlank()) {
                        startActivity(Intent(this@ScreenCaptureActivity, RegionSelectActivity::class.java)
                            .putExtra(RegionSelectActivity.EXTRA_IMAGE_PATH, path))
                    } else {
                        Toast.makeText(this@ScreenCaptureActivity, "Hasil tangkapan layar tidak tersedia.", Toast.LENGTH_SHORT).show()
                    }
                    finish()
                }
                ScreenCaptureService.ACTION_REGION_CAPTURE_FAILED -> {
                    mainHandler.removeCallbacks(captureTimeout)
                    Toast.makeText(this@ScreenCaptureActivity, "Gagal menyiapkan pemilihan area. Coba lagi.", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    companion object { const val EXTRA_SELECT_REGION = "select_region" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        infoView = TextView(this).apply {
            text = "FRIS ASIST\n\nAndroid akan meminta izin untuk menangkap layar satu kali agar teks dapat dibaca dengan OCR. Tekan Izinkan pada dialog sistem untuk melanjutkan."
            textSize = 16f
            setPadding(32, 48, 32, 32)
        }
        setContentView(infoView)
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), requestCode)
    }

    @Deprecated("Platform callback required for MediaProjection consent result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != this.requestCode) return
        if (resultCode == RESULT_OK && data != null) {
            val selectRegion = intent.getBooleanExtra(EXTRA_SELECT_REGION, false)
            if (selectRegion) {
                ContextCompat.registerReceiver(
                    this,
                    regionReceiver,
                    IntentFilter().apply {
                        addAction(ScreenCaptureService.ACTION_REGION_CAPTURE_READY)
                        addAction(ScreenCaptureService.ACTION_REGION_CAPTURE_FAILED)
                    },
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                receiverRegistered = true
                infoMessage("Menyiapkan layar untuk dipilih…")
            }
            val service = Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
                .putExtra(ScreenCaptureService.EXTRA_SELECT_REGION, selectRegion)
            try {
                ContextCompat.startForegroundService(this, service)
            } catch (_: Exception) {
                if (receiverRegistered) {
                    try { unregisterReceiver(regionReceiver) } catch (_: Exception) {}
                    receiverRegistered = false
                }
                Toast.makeText(this, "Tidak dapat memulai pemindaian layar.", Toast.LENGTH_LONG).show()
                finish()
                return
            }
            if (!selectRegion) finish() else mainHandler.postDelayed(captureTimeout, 15_000L)
        } else {
            finish()
        }
    }

    private fun infoMessage(message: String) {
        if (::infoView.isInitialized) infoView.text = message
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(captureTimeout)
        if (receiverRegistered) {
            try { unregisterReceiver(regionReceiver) } catch (_: Exception) {}
            receiverRegistered = false
        }
        super.onDestroy()
    }
}
