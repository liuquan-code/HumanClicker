package dev.local.humanclicker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.getSystemService
import dev.local.humanclicker.MainActivity
import dev.local.humanclicker.R
import dev.local.humanclicker.util.isAccessibilityServiceEnabled

class OverlayBallService : Service() {

    private var wm: WindowManager? = null
    private var ball: FrameLayout? = null
    private var doubleTapToStop = true
    private var armedStop = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val disarmStop = Runnable { armedStop = false }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        doubleTapToStop = intent?.getBooleanExtra(EXTRA_DOUBLE_TAP_TO_STOP, true) ?: true
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        ensureOverlay()
        return START_STICKY
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    private fun ensureOverlay() {
        if (ball != null) return
        if (!canDrawOverlaysCompat()) {
            Toast.makeText(this, "需要「显示在其他应用上层」权限才能显示悬浮球", Toast.LENGTH_LONG).show()
            return
        }

        val wm = getSystemService<WindowManager>() ?: return
        this.wm = wm

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val p = WindowManager.LayoutParams(
            dp(56),
            dp(56),
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 200
        }
        val view = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.overlay_ball_bg)
            setOnClickListener { onBallClick() }
        }
        ball = view
        wm.addView(view, p)
    }

    private fun removeOverlay() {
        val v = ball ?: return
        val w = wm ?: return
        runCatching { w.removeView(v) }
        ball = null
        wm = null
    }

    private fun onBallClick() {
        val profile = ClickSession.activeProfile
        if (profile == null) {
            toast("请先在应用内选择方案并启动一次")
            return
        }
        if (!isAccessibilityServiceEnabled(AutoClickAccessibilityService::class.java)) {
            toast("请先开启无障碍服务")
            return
        }
        val svc = AutoClickAccessibilityService.instanceOrNull()
        if (svc == null) {
            toast("无障碍服务未连接，请重新开关无障碍")
            return
        }
        if (!svc.isRunning) {
            armedStop = false
            mainHandler.removeCallbacks(disarmStop)
            AutoClickAccessibilityService.requestStart(profile)
            toast("已开始")
            return
        }
        if (!doubleTapToStop) {
            AutoClickAccessibilityService.requestStop()
            toast("已停止")
            armedStop = false
            mainHandler.removeCallbacks(disarmStop)
            return
        }
        if (!armedStop) {
            armedStop = true
            mainHandler.removeCallbacks(disarmStop)
            mainHandler.postDelayed(disarmStop, 2500L)
            toast("再点一次停止（2.5 秒内）")
        } else {
            armedStop = false
            mainHandler.removeCallbacks(disarmStop)
            AutoClickAccessibilityService.requestStop()
            toast("已停止")
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun dp(v: Int): Int {
        return (resources.displayMetrics.density * v).toInt()
    }

    private fun canDrawOverlaysCompat(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || android.provider.Settings.canDrawOverlays(this)
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService<NotificationManager>()!!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_overlay),
                NotificationManager.IMPORTANCE_LOW,
            )
            nm.createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_app_icon)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_running))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "overlay_control"
        private const val NOTIFICATION_ID = 42
        const val EXTRA_DOUBLE_TAP_TO_STOP = "double_tap_to_stop"

        fun start(context: Context, doubleTapToStop: Boolean) {
            val i = Intent(context, OverlayBallService::class.java).apply {
                putExtra(EXTRA_DOUBLE_TAP_TO_STOP, doubleTapToStop)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayBallService::class.java))
        }
    }
}
