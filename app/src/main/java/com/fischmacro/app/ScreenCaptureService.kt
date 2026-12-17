package com.fischmacro.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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

/** Mirrors the screen into small frames the macro can read. Always assumes Fisch is in landscape. */
class ScreenCaptureService : Service() {
    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val ACTION_STOP = "stop"

        @Volatile var latest: Frame? = null
        @Volatile var realW = 0   // landscape pixels of the real screen
        @Volatile var realH = 0
        @Volatile var running = false
    }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var lastMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { shutdown(); stopSelf(); return START_NOT_STICKY }
        startFg()
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>(EXTRA_DATA)
        val code = intent?.getIntExtra(EXTRA_CODE, 0) ?: 0
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        shutdown()
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mpm.getMediaProjection(code, data)
        projection = proj

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(m)
        realW = maxOf(m.widthPixels, m.heightPixels)
        realH = minOf(m.widthPixels, m.heightPixels)
        val scale = minOf(1f, 540f / realH)
        val vw = (realW * scale).toInt() and -2
        val vh = (realH * scale).toInt() and -2

        val t = HandlerThread("fm-capture").also { it.start() }
        thread = t
        val handler = Handler(t.looper)
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { shutdown() }
        }, handler)

        val rd = ImageReader.newInstance(vw, vh, PixelFormat.RGBA_8888, 2)
        reader = rd
        rd.setOnImageAvailableListener({ r ->
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                if (now - lastMs < 35) return@setOnImageAvailableListener
                lastMs = now
                val p = img.planes[0]
                val pad = p.rowStride - p.pixelStride * img.width
                val bmp = Bitmap.createBitmap(img.width + pad / p.pixelStride, img.height, Bitmap.Config.ARGB_8888)
                bmp.copyPixelsFromBuffer(p.buffer)
                val px = IntArray(img.width * img.height)
                bmp.getPixels(px, 0, img.width, 0, 0, img.width, img.height)
                bmp.recycle()
                latest = Frame(img.width, img.height, px)
            } finally {
                img.close()
            }
        }, handler)

        display = proj.createVirtualDisplay(
            "fisch-macro", vw, vh, m.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, rd.surface, null, handler
        )
        running = true
        return START_NOT_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("fm", "Fisch Macro", NotificationManager.IMPORTANCE_LOW))
        val n: Notification = Notification.Builder(this, "fm")
            .setContentTitle("Fisch Macro")
            .setContentText("Screen capture is running")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(1, n)
    }

    private fun shutdown() {
        running = false
        latest = null
        MacroEngine.stop("Screen capture stopped")
        display?.release(); display = null
        reader?.close(); reader = null
        projection?.stop(); projection = null
        thread?.quitSafely(); thread = null
    }

    override fun onDestroy() { shutdown(); super.onDestroy() }
}
