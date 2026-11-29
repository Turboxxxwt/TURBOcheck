package com.student.qujian.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.student.qujian.core.PickupStore

/**
 * 开机自启：手机重启后，若用户此前开启了「后台守护」，自动重新拉起前台服务。
 *
 * 注意 Android 8+ 对后台启动有限制，但从 BOOT_COMPLETED 广播启动前台服务是允许的，
 * 用 GuardService.start（内部走 startForegroundService）即可。
 * 若守护关闭则什么都不做，尊重用户选择。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        // Application.onCreate 会在 receiver 之前执行，PickupStore 已初始化
        if (!PickupStore.guardEnabled.value) return
        runCatching { GuardService.start(context.applicationContext) }
    }
}
