package id.friss.asist

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.File
import java.io.FileOutputStream
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * One-shot OCR fallback. It is started only with the result of Android's
 * MediaProjection consent dialog, captures once, processes locally, then stops.
 */
class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var worker: HandlerThread? = null
    private val mainHandler = Handler(android.os.Looper.getMainLooper())
    private var selectRegion = false
    private var regionCaptureFinished = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        createChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_fris_notification)
            .setContentTitle("FRIS ASIST membaca layar")
            .setContentText("Pemindaian satu kali sedang diproses di perangkat.")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        selectRegion = intent.getBooleanExtra(EXTRA_SELECT_REGION, false)
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultData == null || resultCode != android.app.Activity.RESULT_OK) {
            publishResult("Izin tangkap layar tidak tersedia.")
            if (selectRegion) sendRegionCaptureFailed()
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    if (selectRegion && !regionCaptureFinished) sendRegionCaptureFailed()
                    stopSelf()
                }
            }, mainHandler)
            captureOnce()
        } catch (_: Exception) {
            publishResult("Pemindaian layar gagal dimulai pada perangkat ini.")
            if (selectRegion) sendRegionCaptureFailed()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun captureOnce() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val density = metrics.densityDpi
        worker = HandlerThread("fris-screen-ocr").also { it.start() }
        val handler = Handler(worker!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection?.createVirtualDisplay(
            "FRIS-ASIST-OneShot",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, handler
        )
        val reader = imageReader ?: run {
            publishResult("Layar belum bisa disiapkan untuk ditangkap.")
            if (selectRegion) sendRegionCaptureFailed()
            stopSelf()
            return
        }
        var frameHandled = false
        reader.setOnImageAvailableListener({ source ->
            if (frameHandled) {
                source.acquireLatestImage()?.close()
                return@setOnImageAvailableListener
            }
            val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            frameHandled = true
            source.setOnImageAvailableListener(null, null)
            handleCapturedImage(image)
        }, handler)
        if (virtualDisplay == null) {
            reader.setOnImageAvailableListener(null, null)
            publishResult("Android tidak dapat membuat sesi tangkap layar.")
            if (selectRegion) sendRegionCaptureFailed()
            stopSelf()
        }
    }

    private fun handleCapturedImage(image: android.media.Image) {
        val width = image.width
        val height = image.height
        val bitmap = try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * width
            val padded = Bitmap.createBitmap(
                width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888
            )
            padded.copyPixelsFromBuffer(buffer)
            Bitmap.createBitmap(padded, 0, 0, width, height).also {
                if (it !== padded) padded.recycle()
            }
        } catch (_: Exception) {
            null
        } finally {
            image.close()
        }
        if (bitmap == null) {
            publishResult("Gagal memproses hasil tangkapan layar.")
            if (selectRegion) sendRegionCaptureFailed()
            stopSelf()
            return
        }
        if (selectRegion) {
            val imageFile = File(cacheDir, "fris_screen_selection_${System.currentTimeMillis()}.png")
            try {
                val compressed = FileOutputStream(imageFile).use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output).also { output.flush() }
                }
                if (!compressed || imageFile.length() == 0L) {
                    throw IllegalStateException("Screenshot cache file is empty")
                }
                bitmap.recycle()
                regionCaptureFinished = true
                startActivity(Intent(this, RegionSelectActivity::class.java)
                    .putExtra(RegionSelectActivity.EXTRA_IMAGE_PATH, imageFile.absolutePath)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                if (!bitmap.isRecycled) bitmap.recycle()
                imageFile.delete()
                publishResult("Tidak dapat menyiapkan pemilihan area layar.")
                sendRegionCaptureFailed()
            } finally {
                stopSelf()
            }
        } else {
            runOcr(bitmap)
        }
    }

    private fun runOcr    private fun runOcr(bitmap: Bitmap) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val text = result.text.trim()
                publishResult(if (text.isBlank()) "Tidak ada teks yang terdeteksi pada layar." else text.take(6000))
            }
            .addOnFailureListener {
                publishResult("OCR tidak berhasil membaca layar ini. Coba gunakan Baca layar biasa.")
            }
            .addOnCompleteListener {
                recognizer.close()
                bitmap.recycle()
                stopSelf()
            }
    }

    private fun publishResult(value: String) {
        sendBroadcast(Intent(ACTION_OCR_RESULT).setPackage(packageName).putExtra(EXTRA_OCR_TEXT, value))
    }

    private fun sendRegionCaptureFailed() {
        if (regionCaptureFinished) return
        regionCaptureFinished = true
        sendBroadcast(Intent(ACTION_REGION_CAPTURE_FAILED).setPackage(packageName))
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "FRIS ASIST screen reading", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        virtualDisplay?.release()
        imageReader?.close()
        projection?.stop()
        worker?.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_OCR_RESULT = "id.friss.asist.OCR_RESULT"
        const val EXTRA_OCR_TEXT = "ocr_text"
        const val ACTION_REGION_CAPTURE_READY = "id.friss.asist.REGION_CAPTURE_READY"
        const val ACTION_REGION_CAPTURE_FAILED = "id.friss.asist.REGION_CAPTURE_FAILED"
        const val ACTION_REGION_CAPTURE_CANCELLED = "id.friss.asist.REGION_CAPTURE_CANCELLED"
        const val EXTRA_CAPTURE_PATH = "capture_path"
        const val EXTRA_SELECT_REGION = "projection_select_region"
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_RESULT_DATA = "projection_result_data"
        private const val CHANNEL = "fris_screen_capture"
        private const val NOTIFICATION_ID = 42
    }
}
