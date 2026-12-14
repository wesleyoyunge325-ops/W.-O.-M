package com.example.aviatorlab

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val requestCapture = 401
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
        }
        layout.addView(TextView(this).apply {
            text = "Aviator Research Lab\n\nTest recorder only. It reads visible text from the screen you choose to share. It does not place bets."
            textSize = 18f
        })
        layout.addView(Button(this).apply {
            text = "Start screen monitoring"
            setOnClickListener {
                val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                startActivityForResult(mgr.createScreenCaptureIntent(), requestCapture)
            }
        })
        layout.addView(Button(this).apply {
            text = "Stop monitoring"
            setOnClickListener { stopService(Intent(this@MainActivity, CaptureService::class.java)) }
        })
        layout.addView(Button(this).apply {
            text = "Share recorded CSV"
            setOnClickListener { shareCsv() }
        })
        layout.addView(TextView(this).apply {
            text = "\nHow to test:\n1. Start monitoring and approve Android's screen-sharing prompt.\n2. Switch to Betika and open Round History.\n3. Keep the history panel visible.\n4. Return here and use Share recorded CSV to export.\n\nThis prototype polls periodically; it can miss rounds between scans. Check every entry."
            textSize = 14f
        })
        setContentView(layout)
    }

    @Deprecated("Deprecated by Android but retained for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestCapture && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, CaptureService::class.java).apply {
                putExtra("resultCode", resultCode)
                putExtra("projectionData", data)
            }
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            Toast.makeText(this, "Monitoring started. Switch to Betika.", Toast.LENGTH_LONG).show()
        }
    }

    private fun shareCsv() {
        val f = java.io.File(getExternalFilesDir(null), "aviator_observations.csv")
        if (!f.exists()) {
            Toast.makeText(this, "No readings saved yet.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            this, packageName + ".provider", f
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(send, "Export observations"))
    }
}
