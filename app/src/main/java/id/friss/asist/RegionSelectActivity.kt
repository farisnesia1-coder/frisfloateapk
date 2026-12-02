package id.friss.asist

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

/** Lets the user select a rectangle from their one-time, system-approved screen capture. */
class RegionSelectActivity : Activity() {
    private lateinit var screenshot: Bitmap
    private lateinit var selection: SelectionOverlay
    private lateinit var imageFile: File
    private lateinit var readButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_IMAGE_PATH)
        if (path.isNullOrBlank()) {
            finish()
            return
        }
        imageFile = File(path)
        screenshot = android.graphics.BitmapFactory.decodeFile(path) ?: run {
            imageFile.delete()
            finish()
            return
        }

        window.statusBarColor = Color.rgb(14, 35, 66)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(14, 35, 66))
            setPadding(dp(14), dp(14), dp(14), dp(12))
        }
        root.addView(TextView(this).apply {
            text = "Pilih area yang mau dibaca"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(2), dp(2), dp(2), dp(6))
        })
        root.addView(TextView(this).apply {
            text = "Tarik jari di layar untuk menandai area. Hindari memilih informasi pribadi."
            textSize = 12f
            setTextColor(0xFFB9CBE4.toInt())
            setPadding(dp(2), 0, dp(2), dp(10))
        })

        val imageFrame = FrameLayout(this)
        val image = ImageView(this).apply {
            setImageBitmap(screenshot)
            scaleType = ImageView.ScaleType.FIT_XY
        }
        imageFrame.addView(image, FrameLayout.LayoutParams(-1, -1))
        selection = SelectionOverlay(this)
        imageFrame.addView(selection, FrameLayout.LayoutParams(-1, -1))
        root.addView(imageFrame, LinearLayout.LayoutParams(-1, 0, 1f))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        val cancel = Button(this).apply {
            text = "Batal"
            isAllCaps = false
            setOnClickListener {
                sendBroadcast(android.content.Intent(ScreenCaptureService.ACTION_REGION_CAPTURE_CANCELLED)
                    .setPackage(packageName))
                finish()
            }
        }
        readButton = Button(this).apply {
            text = "Baca area"
            isAllCaps = false
            setOnClickListener { readSelectedArea(imageFrame.width, imageFrame.height) }
        }
        actions.addView(cancel, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) })
        actions.addView(readButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(actions)
        setContentView(root)
    }

    private fun readSelectedArea(viewWidth: Int, viewHeight: Int) {
        val rect = selection.selectedRect()
        if (rect == null || rect.width() < dp(12) || rect.height() < dp(12) || viewWidth <= 0 || viewHeight <= 0) {
            android.widget.Toast.makeText(this, "Tandai area layar terlebih dahulu.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        readButton.isEnabled = false
        readButton.text = "Membaca..."
        val left = (rect.left * screenshot.width / viewWidth).toInt().coerceIn(0, screenshot.width - 1)
        val top = (rect.top * screenshot.height / viewHeight).toInt().coerceIn(0, screenshot.height - 1)
        val right = (rect.right * screenshot.width / viewWidth).toInt().coerceIn(left + 1, screenshot.width)
        val bottom = (rect.bottom * screenshot.height / viewHeight).toInt().coerceIn(top + 1, screenshot.height)
        val crop = Bitmap.createBitmap(screenshot, left, top, right - left, bottom - top)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(crop, 0))
            .addOnSuccessListener { result ->
                val recognized = result.text.trim().ifBlank { "Tidak ada teks yang terdeteksi di area pilihan." }
                sendResult(recognized)
            }
            .addOnFailureListener {
                sendResult("OCR area gagal membaca teks. Coba pilih area yang lebih jelas.")
            }
            .addOnCompleteListener {
                recognizer.close()
                crop.recycle()
                finish()
            }
    }

    private fun sendResult(value: String) {
        sendBroadcast(android.content.Intent(ScreenCaptureService.ACTION_OCR_RESULT)
            .setPackage(packageName)
            .putExtra(ScreenCaptureService.EXTRA_OCR_TEXT, value.take(6000)))
    }

    override fun onDestroy() {
        if (::screenshot.isInitialized && !screenshot.isRecycled) screenshot.recycle()
        if (::imageFile.isInitialized) imageFile.delete()
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private class SelectionOverlay(context: android.content.Context) : View(context) {
        private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() }
        private val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f * resources.displayMetrics.density
        }
        private var rect: RectF? = null
        private var startX = 0f
        private var startY = 0f

        fun selectedRect(): RectF? = rect?.let { RectF(it) }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val save = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shade)
            rect?.let {
                canvas.drawRect(it, clear)
                canvas.drawRect(it, border)
            }
            canvas.restoreToCount(save)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x.coerceIn(0f, width.toFloat())
                    startY = event.y.coerceIn(0f, height.toFloat())
                    rect = RectF(startX, startY, startX, startY)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    val x = event.x.coerceIn(0f, width.toFloat())
                    val y = event.y.coerceIn(0f, height.toFloat())
                    rect = RectF(minOf(startX, x), minOf(startY, y), maxOf(startX, x), maxOf(startY, y))
                    invalidate()
                    return true
                }
            }
            return true
        }
    }

    companion object { const val EXTRA_IMAGE_PATH = "selection_image_path" }
}
