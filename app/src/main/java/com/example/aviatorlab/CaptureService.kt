package com.example.aviatorlab

import android.app.*
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

class CaptureService : Service() {
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vDisplay: android.hardware.display.VirtualDisplay? = null
    private var handler: Handler? = null
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private var busy = false
    private val seenSnapshots = ArrayDeque<String>()
    private val history = mutableListOf<String>()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotification()
        val code = intent?.getIntExtra("resultCode", Activity.RESULT_CANCELED) ?: return START_NOT_STICKY
        val data = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra<Intent>("projectionData")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mgr.getMediaProjection(code, data)
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopSelf()
            }
        }, Handler(mainLooper))
        startCapture()
        return START_NOT_STICKY
    }

    private fun createNotification() {
        val channel = "aviator_capture"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(channel, "Screen monitoring", NotificationManager.IMPORTANCE_LOW))
        }
        val n = Notification.Builder(this, channel)
            .setContentTitle("Aviator Research Lab is monitoring")
            .setContentText("Only visible screen text is analysed. Tap Stop in the app to end.")
            .setSmallIcon(android.R.drawable.ic_menu_view).build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(7, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(7, n)
        }
    }

    private fun startCapture() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(metrics)
        val w = metrics.widthPixels
        val h = metrics.heightPixels
        val dpi = metrics.densityDpi
        val thread = HandlerThread("AviatorOCR").apply { start() }
        handler = Handler(thread.looper)
        reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        vDisplay = projection?.createVirtualDisplay("AviatorResearchLab", w, h, dpi,
            android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader!!.surface, null, handler)
        handler?.post(scanRunnable)
    }

    private val scanRunnable = object : Runnable {
        override fun run() {
            if (busy) { handler?.postDelayed(this, 1300); return }
            val img = reader?.acquireLatestImage()
            if (img != null) {
                busy = true
                val bitmap = imageToBitmap(img)
                img.close()
                if (bitmap != null) {
                    // Crop the upper-middle portion where the expanded history panel appeared
                    // in the supplied HONOR X6c screenshot. UI layout can change; validate before use.
                    val top = (bitmap.height * 0.22).toInt()
                    val bottom = (bitmap.height * 0.44).toInt().coerceAtMost(bitmap.height)
                    val crop = Bitmap.createBitmap(bitmap, 0, top, bitmap.width, (bottom-top).coerceAtLeast(1))
                    recognizer.process(InputImage.fromBitmap(crop, 0))
                        .addOnSuccessListener { result -> acceptText(result.text) }
                        .addOnCompleteListener {
                            bitmap.recycle(); crop.recycle(); busy = false
                            handler?.postDelayed(this, 1300)
                        }
                } else {
                    busy = false
                    handler?.postDelayed(this, 1300)
                }
            } else handler?.postDelayed(this, 1300)
        }
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        val p = image.planes[0]
        val buffer = p.buffer
        val pixelStride = p.pixelStride
        val rowStride = p.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val full = Bitmap.createBitmap(image.width + rowPadding / pixelStride, image.height, Bitmap.Config.ARGB_8888)
        full.copyPixelsFromBuffer(buffer)
        val out = Bitmap.createBitmap(full, 0, 0, image.width, image.height)
        full.recycle()
        return out
    }

    private fun acceptText(text: String) {
        val pattern = Pattern.compile("(?<![0-9.])([0-9]{1,3}\\.[0-9]{2})\\s*x", Pattern.CASE_INSENSITIVE)
        val m = pattern.matcher(text.replace("\n", " "))
        val found = mutableListOf<String>()
        while (m.find()) found.add(m.group(1) + "x")
        if (found.isEmpty()) return
        val snapshot = found.joinToString("|")
        if (seenSnapshots.contains(snapshot)) return
        // Store a full new snapshot for later manual overlap checking; do not assume
        // every unseen item is a new round when multiple scans may have been missed.
        seenSnapshots.addLast(snapshot)
        while (seenSnapshots.size > 20) seenSnapshots.removeFirst()
        val file = File(getExternalFilesDir(null), "aviator_observations.csv")
        val isNew = !file.exists()
        file.appendText(buildString {
            if (isNew) append("observed_at,ocr_snapshot,review_status\n")
            append("\"").append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())).append("\",")
            append("\"").append(snapshot).append("\",")
            append("\"REVIEW_REQUIRED\n")
        })
    }

    override fun onDestroy() {
        handler?.removeCallbacksAndMessages(null)
        vDisplay?.release()
        reader?.close()
        projection?.stop()
        recognizer.close()
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
