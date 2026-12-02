package id.friss.asist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private lateinit var opacityLabel: TextView
    private var selectedTab = 0
    private var pendingOverlayAfterNotification = false
    private var pendingStartAfterOverlay = false

    private val ink = 0xFF142744.toInt()
    private val muted = 0xFF73829A.toInt()
    private val blue = 0xFF1769E8.toInt()
    private val paleBlue = 0xFFEAF2FF.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFFF5F8FE.toInt()
        window.navigationBarColor = Color.WHITE
        buildShell()
        showTab(0)
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) updateStatus()
        if (pendingStartAfterOverlay && Settings.canDrawOverlays(this)) {
            pendingStartAfterOverlay = false
            startFloatingService()
        }
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF5F8FE.toInt())
        }
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isFillViewport = true
            setPadding(0, 0, 0, dp(12))
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(12))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(bottomBar())
        setContentView(root)
    }

    private fun showTab(tab: Int) {
        selectedTab = tab
        content.removeAllViews()
        when (tab) {
            0 -> buildHome()
            1 -> buildPanelPage()
            else -> buildSettingsPage()
        }
        rebuildBottomBar()
    }

    private fun buildHome() {
        content.addView(header())
        content.addView(text("Your space, always within reach.", 14f, muted).apply {
            setPadding(0, dp(5), 0, dp(22))
        })

        val hero = glassCard(0xFFFFFFFF.toInt(), 0xFFEAF2FF.toInt()).apply {
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        hero.addView(text("FRIS ASIST / FLOATING TOOLS", 10f, blue, true).apply { letterSpacing = .13f })
        hero.addView(text("Bantuan cepat,\ndi mana saja.", 29f, ink, true).apply {
            setPadding(0, dp(12), 0, dp(8))
            setLineSpacing(dp(1).toFloat(), 1f)
        })
        hero.addView(text("Buka alat bantu dari atas aplikasi lain tanpa harus berpindah layar.", 13f, muted))
        hero.addView(primaryButton(if (Settings.canDrawOverlays(this)) "Tampilkan floating bubble" else "Aktifkan floating bubble") {
            requestNotificationThenOverlay()
        }, matchWrap().apply { topMargin = dp(20) })
        content.addView(hero, matchWrap().apply { bottomMargin = dp(16) })

        val quick = glassCard().apply { setPadding(dp(17), dp(16), dp(17), dp(16)) }
        quick.addView(sectionLabel("QUICK ACCESS"))
        quick.addView(text("Semua kontrol di satu tempat", 17f, ink, true).apply {
            setPadding(0, dp(7), 0, dp(12))
        })
        quick.addView(actionRow("Floating panel", "Kelola bubble dan transparansi", "Buka") { showTab(1) })
        quick.addView(separator())
        quick.addView(actionRow("Pengaturan", "Izin perangkat dan preferensi", "Atur") { showTab(2) })
        content.addView(quick, matchWrap().apply { bottomMargin = dp(16) })

        val info = glassCard(0xFFF7FAFF.toInt(), 0xFFE8F0FC.toInt()).apply {
            setPadding(dp(17), dp(15), dp(17), dp(15))
        }
        info.addView(text("DESIGNED TO STAY LIGHT", 10f, blue, true))
        info.addView(text("FRIS ASIST dibuat untuk akses cepat. Izin layar dan notifikasi tetap dikendalikan oleh Android.", 12f, muted).apply {
            setPadding(0, dp(7), 0, 0)
        })
        content.addView(info)
    }

    private fun buildPanelPage() {
        content.addView(pageHeading("Floating panel", "Atur tampilan bubble yang muncul di atas aplikasi lain."))
        val preview = glassCard(0xFFFFFFFF.toInt(), 0xFFEAF2FF.toInt()).apply {
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(22), dp(18), dp(22))
        }
        preview.addView(text("LIVE PREVIEW", 10f, blue, true).apply { gravity = Gravity.CENTER })
        val bubble = TextView(this).apply {
            text = ""
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            background = getDrawable(R.drawable.ic_fris_asist)
            elevation = dp(10).toFloat()
        }
        val bubbleWrap = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(17), 0, dp(14))
            addView(bubble, LinearLayout.LayoutParams(dp(66), dp(66)))
        }
        preview.addView(bubbleWrap)
        preview.addView(text("Drag bubble untuk memindahkan posisinya.", 12f, muted).apply { gravity = Gravity.CENTER })
        content.addView(preview, matchWrap().apply { bottomMargin = dp(16) })

        val controls = glassCard().apply { setPadding(dp(17), dp(17), dp(17), dp(16)) }
        controls.addView(sectionLabel("APPEARANCE"))
        opacityLabel = text("Transparansi bubble & panel     ${savedOpacity()}%", 14f, ink, true).apply {
            setPadding(0, dp(13), 0, dp(4))
        }
        controls.addView(opacityLabel)
        controls.addView(SeekBar(this).apply {
            max = 100
            progress = savedOpacity()
            progressTintList = android.content.res.ColorStateList.valueOf(blue)
            thumbTintList = android.content.res.ColorStateList.valueOf(blue)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    opacityLabel.text = "Transparansi bubble & panel     $value%"
                    saveOpacity(value)
                }
                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
        controls.addView(text("Nilai tersimpan otomatis dan diterapkan saat bubble aktif.", 11f, muted))
        content.addView(controls, matchWrap().apply { bottomMargin = dp(16) })

        val serviceCard = glassCard().apply { setPadding(dp(17), dp(16), dp(17), dp(16)) }
        serviceCard.addView(sectionLabel("PANEL STATUS"))
        status = text("", 13f, muted).apply { setPadding(0, dp(8), 0, dp(12)) }
        serviceCard.addView(status)
        serviceCard.addView(primaryButton("Aktifkan floating panel") { requestNotificationThenOverlay() }, matchWrap())
        serviceCard.addView(secondaryButton("Matikan floating panel") {
            stopService(Intent(this, FloatingPanelService::class.java))
            status.text = "Panel dimatikan."
        }, matchWrap().apply { topMargin = dp(9) })
        content.addView(serviceCard)
        updateStatus()
    }

    private fun buildSettingsPage() {
        content.addView(pageHeading("Settings", "Kontrol akses dan preferensi FRIS ASIST."))
        val access = glassCard().apply { setPadding(dp(17), dp(17), dp(17), dp(16)) }
        access.addView(sectionLabel("DEVICE ACCESS"))
        access.addView(text("Izin perangkat", 18f, ink, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        access.addView(text("Android mengelola izin notifikasi dan tampil di atas aplikasi melalui halaman sistem resmi.", 12f, muted))
        access.addView(secondaryButton("Atur izin perangkat") { requestNotificationThenOverlay() }, matchWrap().apply { topMargin = dp(14) })
        access.addView(secondaryButton("Aktifkan Baca Layar") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }, matchWrap().apply { topMargin = dp(9) })
        access.addView(text("Baca layar memakai Accessibility. Scan OCR memakai screenshot API bawaan Accessibility di Android 11+; tidak meminta izin MediaProjection terpisah. OCR diproses lokal saat lu menekan tombol.", 11f, muted).apply {
            setPadding(dp(2), dp(9), dp(2), 0)
        })
        content.addView(access, matchWrap().apply { bottomMargin = dp(15) })

        val about = glassCard().apply { setPadding(dp(17), dp(17), dp(17), dp(17)) }
        about.addView(sectionLabel("ABOUT"))
        about.addView(text("FRIS ASIST", 18f, ink, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        about.addView(text("Floating assistant • Ad-free • Android native", 12f, muted))
        about.addView(text("Versi 1.0.0 BETA", 11f, blue, true).apply { setPadding(0, dp(12), 0, 0) })
        content.addView(about)
    }

    private fun header(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val name = text("FRIS ASIST", 24f, ink, true)
        row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        val beta = TextView(this).apply {
            text = "BETA"
            textSize = 10f
            letterSpacing = .12f
            setTextColor(blue)
            background = pill(0xFFDCEAFF.toInt())
            setPadding(dp(11), dp(7), dp(11), dp(7))
        }
        row.addView(beta)
        return row
    }

    private fun pageHeading(title: String, subtitle: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(text(title, 27f, ink, true))
        addView(text(subtitle, 13f, muted).apply { setPadding(0, dp(6), 0, dp(22)) })
    }

    private fun bottomBar(): View = LinearLayout(this).apply {
        tag = "bottom_nav"
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(9), dp(12), dp(9))
        background = GradientDrawable().apply {
            cornerRadius = dp(25).toFloat()
            setColor(0xF7FFFFFF.toInt())
            setStroke(dp(1), 0xFFFFFFFF.toInt())
        }
        elevation = dp(12).toFloat()
        addView(navItem("Home", 0), LinearLayout.LayoutParams(0, dp(44), 1f))
        addView(navItem("Panel", 1), LinearLayout.LayoutParams(0, dp(44), 1f))
        addView(navItem("Settings", 2), LinearLayout.LayoutParams(0, dp(44), 1f))
    }.let { wrapper ->
        LinearLayout(this).apply {
            setPadding(dp(22), dp(4), dp(22), dp(12))
            addView(wrapper, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun rebuildBottomBar() {
        val root = findViewById<LinearLayout>(android.R.id.content).getChildAt(0) as? LinearLayout ?: return
        if (root.childCount > 1) {
            root.removeViewAt(1)
            root.addView(bottomBar())
        }
    }

    private fun navItem(label: String, tab: Int): View = TextView(this).apply {
        text = label
        textSize = 12f
        gravity = Gravity.CENTER
        setTextColor(if (selectedTab == tab) blue else muted)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        background = if (selectedTab == tab) pill(paleBlue) else null
        setOnClickListener { if (selectedTab != tab) showTab(tab) }
    }

    private fun actionRow(title: String, detail: String, action: String, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(text(title, 14f, ink, true))
        labels.addView(text(detail, 11f, muted).apply { setPadding(0, dp(3), 0, 0) })
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = action
            textSize = 12f
            setTextColor(blue)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(8), 0, dp(8))
        })
        row.setOnClickListener { onClick() }
        row.setPadding(0, dp(10), 0, dp(10))
        return row
    }

    private fun sectionLabel(value: String) = text(value, 10f, blue, true).apply { letterSpacing = .13f }

    private fun glassCard(top: Int = 0xF9FFFFFF.toInt(), bottom: Int = 0xEFFFFFFF.toInt()) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(top, bottom)).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(1), 0xD9FFFFFF.toInt())
            }
            elevation = dp(5).toFloat()
        }

    private fun separator() = View(this).apply {
        setBackgroundColor(0xFFEAF0F8.toInt())
        layoutParams = LinearLayout.LayoutParams(-1, dp(1))
    }

    private fun primaryButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(Color.WHITE)
        background = pill(blue)
        minHeight = dp(48)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        setOnClickListener {
            animate().scaleX(.985f).scaleY(.985f).setDuration(75).withEndAction {
                animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                action()
            }.start()
        }
    }

    private fun secondaryButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTextColor(blue)
        background = pill(paleBlue)
        minHeight = dp(46)
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun pill(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(18).toFloat()
        setColor(color)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun savedOpacity() = getSharedPreferences("settings", MODE_PRIVATE).getInt("opacity", 100)

    private fun saveOpacity(value: Int) {
        getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("opacity", value).apply()
        sendBroadcast(Intent(FloatingPanelService.ACTION_OPACITY).setPackage(packageName).putExtra("opacity", value))
    }

    private fun requestNotificationThenOverlay() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingOverlayAfterNotification = true
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        } else {
            openOverlaySettingsIfNeeded()
        }
    }

    @Deprecated("Platform callback retained for API compatibility")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            pendingOverlayAfterNotification = false
            if (granted) openOverlaySettingsIfNeeded()
            else {
                if (::status.isInitialized) status.text = "Notifikasi ditolak. Lu tetap bisa mengatur izin tampil di atas aplikasi secara terpisah."
                openOverlaySettingsIfNeeded()
            }
        }
    }

    private fun openOverlaySettingsIfNeeded() {
        if (!Settings.canDrawOverlays(this)) {
            if (::status.isInitialized) status.text = "Aktifkan 'Tampil di atas aplikasi lain' untuk FRIS ASIST."
            pendingStartAfterOverlay = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } else {
            startFloatingService()
        }
    }

    private fun startFloatingService() {
        if (!Settings.canDrawOverlays(this)) return
        ContextCompat.startForegroundService(this, Intent(this, FloatingPanelService::class.java))
        if (::status.isInitialized) status.text = "Panel FRIS ASIST sedang aktif."
    }

    private fun updateStatus() {
        if (::status.isInitialized) {
            status.text = if (Settings.canDrawOverlays(this)) "Akses floating tersedia di perangkat ini." else "Akses floating belum diaktifkan."
        }
    }

    companion object { private const val REQUEST_NOTIFICATIONS = 701 }
}
