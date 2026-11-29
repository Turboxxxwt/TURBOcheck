package com.student.qujian.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.student.qujian.MainActivity
import com.student.qujian.R
import com.student.qujian.core.PickupStore

/**
 * 后台守护前台服务。
 *
 * 目的：国产 ROM（MIUI/EMUI/ColorOS/OriginOS 等）在进程退到后台后会冻结甚至杀死进程，
 * 导致通知监听服务与短信 ContentObserver 停止工作。前台服务持有常驻通知，可显著提升
 * 进程优先级，让「不打开 App 也能实时识别取件码」在多数机型上成立。
 *
 * 说明：
 * - 前台服务必须显示一条常驻通知，这是 Android 的硬性要求，也是对用户的透明告知。
 * - 服务本身不解析任何数据，只负责保活；真正的解析仍由 NotificationListenerService /
 *   SmsReceiver / SmsMonitor 完成，逻辑单一不重复。
 * - 用户可在「取件来源」页关闭守护并停止本服务。
 */
class GuardService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        // 前台服务起来后，补挂短信监听（若已授权），覆盖「开机后首次进入」场景
        SmsMonitor.start(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        // 仅停止服务自身；通知监听服务由系统管理，短信库数据已在本地持久化
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "取件守护",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持后台监听取件通知与短信"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, GuardService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationCompat.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            NotificationCompat.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.ic_stat_guard)
            .setContentTitle("取件助手正在守护")
            .setContentText("未打开应用也能识别取件通知与短信")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(R.drawable.ic_stat_guard, "停止守护", stop)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            PickupStore.setGuardEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    companion object {
        const val CHANNEL_ID = "qujian_guard"
        const val NOTIFICATION_ID = 2001
        const val ACTION_STOP = "com.student.qujian.action.STOP_GUARD"

        fun start(context: Context) {
            val intent = Intent(context, GuardService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GuardService::class.java))
        }
    }
}
