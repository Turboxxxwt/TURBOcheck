package com.student.qujian.core

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.student.qujian.R

/**
 * 桌面长按快捷入口：静态 shortcuts.xml + 动态 ShortcutManager 双通道，覆盖所有品牌安卓。
 *
 * 为什么要动态注册：
 *  - 静态 shortcuts.xml 安装后即可用，但国产 ROM（MIUI / EMUI / ColorOS / OriginOS 等）
 *    的桌面启动器对静态声明支持参差不齐，常见症状是长按不弹菜单或图标显示异常；
 *  - 动态注册与静态使用相同 ID，会覆盖静态条目，让排序（rank）与文案可控；
 *  - 动态快捷方式在进程被杀 / ROM 清理后可能丢失，因此 MainActivity.onResume 会重新注册。
 *
 * 已做的兼容性处理：
 *  - 图标改用 PNG 位图（vector drawable 在部分启动器上显示为默认灰色块）；
 *  - 注册数量在系统上限内（超出会抛 IllegalArgumentException）；
 *  - 所有调用都用 runCatching 兜底，任何 ROM 上都不会因快捷方式注册失败影响 App 启动。
 */
object ShortcutHelper {

    /** 与 shortcuts.xml、MainActivity 中的 action 保持一致 */
    const val ACTION_PDD = "com.student.qujian.SHORTCUT_PDD"
    const val ACTION_TAOBAO = "com.student.qujian.SHORTCUT_TAOBAO"
    const val ACTION_SCAN = "com.student.qujian.SHORTCUT_SCAN"

    private const val ID_PDD = "pdd_identity"
    private const val ID_TAOBAO = "taobao_identity"
    private const val ID_SCAN = "wechat_scan"

    /** 在 Application.onCreate 与 MainActivity.onResume 调用，幂等，可重复执行 */
    fun register(context: Context) {
        try {
            // 系统对每个 Activity 的快捷方式数量有上限（通常 3~5），超出会抛异常。
            // 这里固定 3 个核心入口，先读取上限做保护，避免个别 ROM 上上限更低时崩溃。
            val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)
            if (max < 3) return

            val shortcuts = listOf(
                build(context, ID_PDD, 0, "拼多多身份码", "打开拼多多取件身份码", R.drawable.ic_shortcut_pdd, ACTION_PDD),
                build(context, ID_TAOBAO, 1, "淘宝身份码", "打开淘宝菜鸟驿站身份码", R.drawable.ic_shortcut_taobao, ACTION_TAOBAO),
                build(context, ID_SCAN, 2, "微信扫一扫", "打开微信扫一扫取件", R.drawable.ic_shortcut_scan, ACTION_SCAN)
            )

            // API 25+ 走系统 ShortcutManager，低版本由 Compat 降级处理；
            // 这里统一用 Compat，避免直接调用新 API 在部分 ROM 上的兼容性问题。
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        } catch (_: Throwable) {
            // 任何 ROM 上注册失败都不能影响 App 正常启动；静态声明仍会兜底显示。
        }
    }

    /**
     * 用户点击某个快捷入口时上报，让系统提升该入口的排序与保活优先级。
     * 在 MainActivity.handleShortcut 中调用。
     */
    fun reportUsed(context: Context, action: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        val id = when (action) {
            ACTION_PDD -> ID_PDD
            ACTION_TAOBAO -> ID_TAOBAO
            ACTION_SCAN -> ID_SCAN
            else -> return
        }
        runCatching { ShortcutManagerCompat.reportShortcutUsed(context, id) }
    }

    private fun build(
        context: Context,
        id: String,
        rank: Int,
        shortLabel: String,
        longLabel: String,
        iconRes: Int,
        action: String
    ): ShortcutInfoCompat {
        val intent = Intent(context, com.student.qujian.MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(IconCompat.createWithResource(context, iconRes))
            .setIntent(intent)
            .setRank(rank)
            .build()
    }
}
