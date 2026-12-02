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
    private lateinit var status: TextView
    private lateinit var opacityLabel: TextView
    private var pendingOverlayAfterNotification = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
    }

    private fun buildInterface() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(239, 245, 255), Color.rgb(247, 249, 253), Color.rgb(232, 241, 255))
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "FRIS ASIST"
            textSize = 25f
            setTextColor(Color.rgb(16, 33, 61))
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        val version = TextView(this).apply {
            text = "BETA"
            textSize = 10f
            letterSpacing = .12f
            setTextColor(Color.rgb(34, 104, 213))
            background = pill(Color.rgb(220, 234, 255))
            setPadding(dp(11), dp(7), dp(11), dp(7))
        }
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(version)

        val subtitle = text("Your space, always within reach.", 14f, 0xFF6D7D96.toInt()).apply {
            setPadding(0, dp(5), 0, dp(22))
        }

        val hero = glassCard().apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(18))
        }
        hero.addView(text("FLOATING ASSISTANT", 11f, 0xFF3977D8.toInt(), true).apply {
            letterSpacing = .12f
        })
        hero.addView(text("Bantuan cepat,\ndi mana saja.", 27f, 0xFF142746.toInt(), true).apply {
            setPadding(0, dp(9), 0, dp(7))
        })
        hero.addView(text("Aktifkan bubble untuk membuka alat bantu tanpa meninggalkan aplikasi yang sedang digunakan.", 13f, 0xFF687A95.toInt()))
        val activate = primaryButton("Aktifkan floating panel") {
            requestNotificationThenOverlay()
        }
        hero.addView(activate, matchWrap().apply { topMargin = dp(18) })

        val permissionCard = glassCard().apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(15))
        }
        permissionCard.addView(text("AKSES & PERIZINAN", 11f, 0xFF3977D8.toInt(), true))
        permissionCard.addView(text("Siapkan akses FRIS ASIST", 17f, 0xFF172B49.toInt(), true).apply {
            setPadding(0, dp(7), 0, dp(5))
        })
        permissionCard.addView(text("Android akan menampilkan dialog izin resminya. Setelah notifikasi diizinkan, halaman izin tampil di atas aplikasi akan terbuka.", 12f, 0xFF6B7B92.toInt()))
        val permissionButton = secondaryButton("Atur izin perangkat") { requestNotificationThenOverlay() }
        permissionCard.addView(permissionButton, matchWrap().apply { topMargin = dp(12) })

        val settingsCard = glassCard().apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(15))
        }
        settingsCard.addView(text("PREFERENSI PANEL", 11f, 0xFF3977D8.toInt(), true))
        opacityLabel = text("Transparansi panel     100%", 14f, 0xFF263B5A.toInt(), true).apply {
            setPadding(0, dp(12), 0, dp(4))
        }
        settingsCard.addView(opacityLabel)
        val opacity = SeekBar(this).apply {
            max = 100
            progress = getSharedPreferences("settings", MODE_PRIVATE).getInt("opacity", 100)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    opacityLabel.text = "Transparansi panel     $value%"
                    getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("opacity", value).apply()
                    sendBroadcast(Intent(FloatingPanelService.ACTION_OPACITY).setPackage(packageName).putExtra("opacity", value))
                }
                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        }
        settingsCard.addView(opacity)

        status = text("", 12f, 0xFF59708F.toInt()).apply {
            setPadding(dp(3), dp(12), dp(3), dp(4))
        }

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isFillViewport = true
            addView(page)
        }
        page.addView(header)
        page.addView(subtitle)
        page.addView(hero, matchWrap().apply { bottomMargin = dp(14) })
        page.addView(permissionCard, matchWrap().apply { bottomMargin = dp(14) })
        page.addView(settingsCard)
        page.addView(status)

        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(bottomBar())
        }
        setContentView(shell)
        updateStatus()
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

    @Deprecated("Use platform permission callback for broad Android compatibility")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (pendingOverlayAfterNotification && granted) {
                pendingOverlayAfterNotification = false
                openOverlaySettingsIfNeeded()
            } else {
                pendingOverlayAfterNotification = false
                status.text = "Izin notifikasi belum diberikan. Izin panel tetap bisa diatur dari tombol pengaturan."
            }
        }
    }

    private fun openOverlaySettingsIfNeeded() {
        if (!Settings.canDrawOverlays(this)) {
            status.text = "Aktifkan 'Tampil di atas aplikasi lain' untuk FRIS ASIST."
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } else {
            ContextCompat.startForegroundService(this, Intent(this, FloatingPanelService::class.java))
            status.text = "Panel FRIS ASIST sedang aktif."
        }
    }

    private fun updateStatus() {
        status.text = if (Settings.canDrawOverlays(this)) "Akses floating tersedia." else "Akses floating belum diaktifkan."
    }

    private fun bottomBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(25).toFloat()
                setColor(0xEFFFFFFF.toInt())
                setStroke(dp(1), 0x80FFFFFF.toInt())
            }
            elevation = dp(12).toFloat()
        }
        listOf("Home", "Panel", "Settings").forEachIndexed { index, label ->
            val item = TextView(this).apply {
                text = label
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(if (index == 0) 0xFF1769E8.toInt() else 0xFF71809A.toInt())
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(dp(10), dp(7), dp(10), dp(7))
            }
            bar.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        val wrapper = LinearLayout(this).apply {
            setPadding(dp(22), dp(4), dp(22), dp(12))
            addView(bar, LinearLayout.LayoutParams(-1, -2))
        }
        return wrapper
    }

    private fun glassCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xF7FFFFFF.toInt(), 0xDDF4F8FF.toInt())
        ).apply {
            cornerRadius = dp(25).toFloat()
            setStroke(dp(1), 0xBFFFFFFF.toInt())
        }
        elevation = dp(5).toFloat()
    }

    private fun primaryButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(Color.WHITE)
        background = pill(0xFF1769E8.toInt())
        setOnClickListener { animate().scaleX(.98f).scaleY(.98f).setDuration(80).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(150).start()
            action()
        }.start() }
    }

    private fun secondaryButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 13f
        setTextColor(0xFF1769E8.toInt())
        background = pill(0xFFEAF2FF.toInt())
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

    companion object { private const val REQUEST_NOTIFICATIONS = 701 }
}
