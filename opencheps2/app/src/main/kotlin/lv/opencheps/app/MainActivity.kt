package lv.opencheps.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import lv.opencheps.app.capture.ScreenCaptureService
import lv.opencheps.chess.BoardPosition

class MainActivity : Activity() {
    private val captureRequest = 4102
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 24)
            setBackgroundColor(0xFF071D17.toInt())
        }
        val title = TextView(this).apply {
            text = "♞  OpenCheps 2.0"
            textSize = 28f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Android chess assistant · Alpha foundation"
            textSize = 14f
            setTextColor(0xFFB7D8C8.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "Ready. Screen recognition is not enabled yet."
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 36, 0, 24)
        }
        val fen = TextView(this).apply {
            text = "Starting position\n" + BoardPosition.initial().toFen()
            textSize = 13f
            setTextColor(0xFFB7D8C8.toInt())
            gravity = Gravity.CENTER
        }
        val start = Button(this).apply {
            text = "Enable screen capture"
            setOnClickListener { requestCapture() }
        }
        val stop = Button(this).apply {
            text = "Stop capture"
            setOnClickListener {
                startService(Intent(this@MainActivity, ScreenCaptureService::class.java)
                    .setAction(ScreenCaptureService.ACTION_STOP))
                status.text = "Capture stopped."
            }
        }
        root.addView(title, match())
        root.addView(subtitle, match())
        root.addView(status, match())
        root.addView(fen, match())
        root.addView(start, match())
        root.addView(stop, match())
        setContentView(root)
    }

    private fun requestCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }

    @Deprecated("Activity result kept simple for the alpha scaffold")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != captureRequest) return
        if (resultCode != RESULT_OK || data == null) {
            status.text = "Screen capture permission was not granted."
            return
        }
        val service = Intent(this, ScreenCaptureService::class.java).apply {
            putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
        }
        ContextCompat.startForegroundService(this, service)
        status.text = "Screen capture service started. Vision pipeline is next."
    }

    private fun match() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
}
