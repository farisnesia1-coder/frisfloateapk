package id.friss.asist

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.widget.Toast
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.content.Context.INPUT_METHOD_SERVICE
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.max

class FloatingPanelService : Service() {
    private lateinit var windowManager: WindowManager
    private var bubble: TextView? = null
    private var panel: View? = null
    private var opacity = 100
    private var screenResultView: TextView? = null
    private var lastScreenText: String = ""
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private var panelParams: WindowManager.LayoutParams? = null

    private val opacityReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            opacity = (intent?.getIntExtra("opacity", 100) ?: 100).coerceIn(0, 100)
            bubble?.alpha = visibleAlpha()
            panel?.alpha = visibleAlpha()
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            createChannel()
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(41, notification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(41, notification())
            }
            opacity = getSharedPreferences("settings", MODE_PRIVATE).getInt("opacity", 100).coerceIn(0, 100)
            ContextCompat.registerReceiver(
                this, opacityReceiver, IntentFilter(ACTION_OPACITY), ContextCompat.RECEIVER_NOT_EXPORTED
            )
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            showBubble()
        } catch (error: Throwable) {
            android.util.Log.e("FRIS_ASIST", "Floating service startup failed", error)
            try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (_: Throwable) {}
            stopSelf()
        }
    }

    private fun showBubble() {
        val view = TextView(this).apply {
            text = ""
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            background = getDrawable(R.drawable.ic_fris_asist)
            alpha = visibleAlpha()
            elevation = dp(12).toFloat()
            contentDescription = "Buka floating panel FRIS ASIST"
        }
        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        bubbleParams = WindowManager.LayoutParams(
            dp(58), dp(58), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(18)
            y = dp(220)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = bubbleParams.x
                    startY = bubbleParams.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    bubbleParams.x = startX - (event.rawX - downX).toInt()
                    bubbleParams.y = startY + (event.rawY - downY).toInt()
                    windowManager.updateViewLayout(view, bubbleParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(event.rawX - downX) < dp(8) && abs(event.rawY - downY) < dp(8)) {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }
        bubble = view
        try {
            windowManager.addView(view, bubbleParams)
        } catch (error: Throwable) {
            bubble = null
            android.util.Log.e("FRIS_ASIST", "Unable to attach floating bubble", error)
            throw error
        }
    }

    private fun togglePanel() {
        if (panel != null) {
            hidePanel()
        } else {
            showPanel()
        }
    }

    private fun showPanel() {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(15), dp(17), dp(16))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xF9FFFFFF.toInt(), 0xF0EAF2FF.toInt())
            ).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0xFFFFFFFF.toInt())
            }
            elevation = dp(18).toFloat()
            alpha = 1f
        }

        var panelWindow: View? = null
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "FRIS ASIST"
            textSize = 16f
            setTextColor(0xFF142744.toInt())
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        header.addView(title, LinearParams(0, -2, 1f))
        val close = TextView(this).apply {
            text = "×"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(0xFF73829A.toInt())
            setPadding(dp(10), 0, dp(2), dp(3))
            setOnClickListener { hidePanel() }
        }
        header.addView(close)
        var dragStartX = 0f
        var dragStartY = 0f
        var panelStartX = 0
        var panelStartY = 0
        header.setOnTouchListener { _, event ->
            val params = panelParams
            if (params == null) false else when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartX = event.rawX
                    dragStartY = event.rawY
                    panelStartX = params.x
                    panelStartY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = panelStartX - (event.rawX - dragStartX).toInt()
                    params.y = (panelStartY + event.rawY - dragStartY).toInt()
                    panelWindow?.let { try { windowManager.updateViewLayout(it, params) } catch (_: Exception) {} }
                    true
                }
                else -> true
            }
        }
        card.addView(header)
        card.addView(label("QUICK SEARCH").apply { setPadding(0, dp(13), 0, dp(7)) })

        val query = EditText(this).apply {
            hint = "Cari sesuatu di Google"
            textSize = 13f
            maxLines = 1
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(0xFF142744.toInt())
            setHintTextColor(0xFF8997AB.toInt())
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = rounded(0xFFFFFFFF.toInt(), 0xFFDCE7F7.toInt(), 14)
        }
        card.addView(query, LinearParams(-1, dp(48)))
        val search = actionButton("Cari di Google", true) {
            launchSearch(query.text?.toString().orEmpty())
        }
        card.addView(search, LinearParams(-1, dp(46)).apply { topMargin = dp(9) })
        card.addView(actionButton("Baca layar + OCR (otomatis)", false) {
            readScreenWithOcr()
        }, LinearParams(-1, dp(44)).apply { topMargin = dp(8) })
        card.addView(actionButton("Scan OCR layar", false) {
            scanScreenOcr()
        }, LinearParams(-1, dp(44)).apply { topMargin = dp(7) })
        val resultBox = TextView(this).apply {
            text = "Hasil pembacaan Accessibility akan muncul di sini. Tekan Baca layar untuk membaca konten aplikasi yang sedang terbuka."
            textSize = 11f
            setTextColor(0xFF536782.toInt())
            setPadding(dp(11), dp(10), dp(11), dp(10))
            background = rounded(0xFFF4F7FC.toInt(), 0xFFDCE7F7.toInt(), 13)
        }
        screenResultView = resultBox
        val resultScroll = android.widget.ScrollView(this).apply {
            isFillViewport = false
            addView(resultBox)
        }
        card.addView(resultScroll, LinearParams(-1, dp(128)).apply { topMargin = dp(8) })
        card.addView(TextView(this).apply {
            text = "Teks hanya dikirim ke Google jika lu menekan tombol pencarian atau Google AI."
            textSize = 10f
            setTextColor(0xFF73829A.toInt())
            setPadding(dp(2), dp(5), dp(2), 0)
        }, LinearParams(-1, -2))
        card.addView(actionButton("Cari teks layar di Google", false) {
            if (lastScreenText.isBlank()) {
                Toast.makeText(this, "Baca layar dulu.", Toast.LENGTH_SHORT).show()
            } else {
                launchSearch("Jelaskan isi halaman ini: ${lastScreenText.take(2500)}")
            }
        }, LinearParams(-1, dp(42)).apply { topMargin = dp(7) })
        card.addView(actionButton("Tanya Google AI", true) {
            if (lastScreenText.isBlank()) {
                Toast.makeText(this, "Baca layar dulu.", Toast.LENGTH_SHORT).show()
            } else {
                launchGoogleAi(lastScreenText)
            }
        }, LinearParams(-1, dp(42)).apply { topMargin = dp(7) })

        query.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                launchSearch(query.text?.toString().orEmpty())
                true
            } else false
        }

        card.addView(divider().apply { setPadding(0, dp(5), 0, dp(5)) })
        card.addView(actionButton("Buka aplikasi FRIS ASIST", false) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }, LinearParams(-1, dp(44)))
        card.addView(actionButton("Sembunyikan bubble", false) {
            stopSelf()
        }, LinearParams(-1, dp(44)))
        val resizeHandle = TextView(this).apply {
            text = "Tarik untuk ubah ukuran panel"
            textSize = 10f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setTextColor(0xFF73829A.toInt())
            setPadding(0, dp(7), dp(3), 0)
        }
        card.addView(resizeHandle, LinearParams(-1, dp(27)))
        var resizeStartX = 0f
        var resizeStartY = 0f
        var widthAtStart = dp(286)
        var heightAtStart = dp(540)
        resizeHandle.setOnTouchListener { _, event ->
            val params = panelParams
            if (params == null) false else when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    resizeStartX = event.rawX
                    resizeStartY = event.rawY
                    widthAtStart = params.width
                    heightAtStart = params.height
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.width = (widthAtStart + resizeStartX - event.rawX).toInt().coerceIn(dp(250), dp(420))
                    val maxHeight = maxOf(dp(360), resources.displayMetrics.heightPixels - dp(48))
                    params.height = (heightAtStart + event.rawY - resizeStartY).toInt().coerceIn(dp(360), maxHeight)
                    panelWindow?.let { try { windowManager.updateViewLayout(it, params) } catch (_: Exception) {} }
                    true
                }
                else -> true
            }
        }

        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            dp(286), dp(540), type,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(16)
            y = bubbleParams.y + dp(68)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        val panelScroll = android.widget.ScrollView(this).apply {
            isFillViewport = false
            clipToPadding = false
            addView(card)
        }
        panelWindow = panelScroll
        panel = panelScroll
        panelParams = params
        panelScroll.alpha = 0f
        panelScroll.scaleX = .96f
        panelScroll.scaleY = .96f
        windowManager.addView(panelScroll, params)
        panelScroll.animate().alpha(visibleAlpha()).scaleX(1f).scaleY(1f).setDuration(180).start()
        query.clearFocus()
        panelScroll.isFocusableInTouchMode = true
        panelScroll.requestFocus()
    }

    private fun readScreenText() {
        val result = ScreenAssistAccessibilityService.readCurrentScreen()
        if (result == null) {
            screenResultView?.text = "Aktifkan aksesibilitas FRIS ASIST terlebih dahulu. Setelah aktif, kembali ke aplikasi dan tekan Baca layar."
            Toast.makeText(this, "Aksesibilitas FRIS ASIST belum aktif", Toast.LENGTH_SHORT).show()
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(this, "Buka Pengaturan > Aksesibilitas secara manual.", Toast.LENGTH_LONG).show()
            }
            return
        }
        lastScreenText = result
        screenResultView?.text = if (result.isBlank()) {
            "Tidak ada teks yang bisa dibaca di layar ini. Beberapa aplikasi memang tidak mengekspos teksnya."
        } else {
            result
        }
    }

    private fun readScreenWithOcr() {
        val result = ScreenAssistAccessibilityService.readCurrentScreen()
        if (result == null) {
            readScreenText()
            return
        }
        lastScreenText = result
        screenResultView?.text = if (result.isBlank()) {
            "Accessibility belum menemukan teks. OCR visual sedang dicoba…"
        } else {
            result + "\n\nMemeriksa teks visual dengan OCR…"
        }
        scanScreenOcr()
    }

    private fun scanScreenOcr() {
        val started = ScreenAssistAccessibilityService.scanCurrentScreen { recognized, error ->
            val ocrText = recognized?.trim().orEmpty()
            val accessibilityText = lastScreenText.trim()
            val combined = listOf(accessibilityText, ocrText)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n")
                .take(12000)
            if (combined.isNotBlank()) {
                lastScreenText = combined
                screenResultView?.text = combined
                Toast.makeText(this, "OCR selesai. Teks digabung dengan Accessibility.", Toast.LENGTH_SHORT).show()
            } else {
                screenResultView?.text = error ?: "OCR tidak menemukan teks pada layar."
                Toast.makeText(this, error ?: "Tidak ada teks yang dikenali.", Toast.LENGTH_LONG).show()
            }
        }
        if (!started) {
            Toast.makeText(this, "Aktifkan Accessibility FRIS ASIST terlebih dahulu.", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) { }
        } else {
            screenResultView?.text = "Memindai teks visual layar secara lokal…"
        }
    }

    private fun launchGoogleAi(screenText: String) {
        val prompt = "Bantu jelaskan dan rangkum teks dari layar berikut. Jawab dalam bahasa Indonesia:\n\n" + screenText.take(3500)
        val url = "https://www.google.com/search?udm=50&hl=id&q=${Uri.encode(prompt)}"
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        hidePanel()
    }

    private fun launchSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        val keyboard = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        panel?.let { keyboard.hideSoftInputFromWindow(it.windowToken, 0) }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        hidePanel()
    }

    private fun hidePanel() {
        panel?.let { view ->
            try {
                val keyboard = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                keyboard.hideSoftInputFromWindow(view.windowToken, 0)
            } catch (_: Exception) {}
            view.animate().alpha(0f).scaleX(.97f).scaleY(.97f).setDuration(120).withEndAction {
                try { windowManager.removeView(view) } catch (_: Exception) {}
            }.start()
        }
        panel = null
        panelParams = null
    }

    private fun actionButton(title: String, primary: Boolean, action: () -> Unit) =
        TextView(this).apply {
            text = title
            textSize = 13f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (primary) Color.WHITE else 0xFF1769E8.toInt())
            background = rounded(if (primary) 0xFF1769E8.toInt() else 0xFFEAF2FF.toInt(), Color.TRANSPARENT, 14)
            setOnClickListener { action() }
        }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 10f
        letterSpacing = .12f
        setTextColor(0xFF3977D8.toInt())
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun divider() = View(this).apply {
        setBackgroundColor(0xFFE5ECF6.toInt())
        layoutParams = LinearParams(-1, dp(1)).apply { topMargin = dp(11); bottomMargin = dp(6) }
    }

    private fun rounded(color: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(color)
        if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
    }

    private fun visibleAlpha() = opacity.coerceIn(0, 100) / 100f
    private fun LinearParams(width: Int, height: Int, weight: Float = 0f) =
        LinearLayout.LayoutParams(width, height, weight)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("fris_panel", "FRIS ASIST panel", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification =
        NotificationCompat.Builder(this, "fris_panel")
            .setContentTitle("FRIS ASIST aktif")
            .setContentText("Ketuk bubble untuk membuka floating tools.")
            .setSmallIcon(R.drawable.ic_fris_notification)
            .setOngoing(true)
            .build()

    override fun onDestroy() {
        try { unregisterReceiver(opacityReceiver) } catch (_: Exception) {}
        panel?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        panel = null
        panelParams = null
        bubble?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object { const val ACTION_OPACITY = "id.friss.asist.OPACITY" }
}
