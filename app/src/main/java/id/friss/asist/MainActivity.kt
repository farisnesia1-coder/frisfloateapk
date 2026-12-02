package id.friss.asist

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(0xFFF7F9FC.toInt())
        }
        val title = TextView(this).apply {
            text = "FRIS ASIST"
            textSize = 28f
            setTextColor(0xFF10213D.toInt())
        }
        val subtitle = TextView(this).apply {
            text = "Floating assistant • Tanpa iklan"
            textSize = 14f
            setTextColor(0xFF63718A.toInt())
            setPadding(0, 6, 0, 24)
        }
        status = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFF263650.toInt())
            setPadding(0, 12, 0, 18)
        }
        val permission = Button(this).apply {
            text = "Izinkan tampil di atas aplikasi lain"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")))
                } else updateStatus()
            }
        }
        val start = Button(this).apply {
            text = "Aktifkan panel"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    status.text = "Izinkan overlay terlebih dahulu."
                } else {
                    ContextCompat.startForegroundService(this@MainActivity,
                        Intent(this@MainActivity, FloatingPanelService::class.java))
                    status.text = "Panel FRIS ASIST aktif."
                }
            }
        }
        val stop = Button(this).apply {
            text = "Matikan panel"
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingPanelService::class.java))
                status.text = "Panel dimatikan."
            }
        }
        val opacityLabel = TextView(this).apply { text = "Transparansi panel: 100%" }
        val opacity = SeekBar(this).apply {
            max = 100
            progress = 100
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    opacityLabel.text = "Transparansi panel: $value%"
                    getSharedPreferences("settings", MODE_PRIVATE).edit()
                        .putInt("opacity", value).apply()
                    sendBroadcast(Intent(FloatingPanelService.ACTION_OPACITY)
                        .setPackage(packageName).putExtra("opacity", value))
                }
                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        }
        root.addView(title); root.addView(subtitle); root.addView(permission)
        root.addView(start); root.addView(stop); root.addView(opacityLabel); root.addView(opacity)
        root.addView(status)
        setContentView(root)
        updateStatus()
    }

    override fun onResume() { super.onResume(); updateStatus() }

    private fun updateStatus() {
        status.text = if (Settings.canDrawOverlays(this))
            "Izin overlay sudah aktif." else "Izin overlay belum diberikan."
    }
}
