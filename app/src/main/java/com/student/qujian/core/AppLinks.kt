package com.student.qujian.core

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 外部跳转集中管理。
 *
 * 这些 scheme 是平台私有的，不是官方 API，可能随 App 版本变动而失效。
 * 集中放在这里，失效时只改对应常量即可。
 * 跳转失败返回 false / NOT_INSTALLED，由调用方给出反馈。
 */
object AppLinks {
    /** 拼多多「取快递-扫码亮灯」身份码页 */
    private const val PDD = "pinduoduo://com.xunmeng.pinduoduo/mdkd/package"

    /** 淘宝内菜鸟驿站身份码页（当前登录账号的动态码） */
    private const val TAOBAO_CAINIAO =
        "taobao://m.taobao.com/tbopen/index.html?h5Url=" +
            "https://pages-fast.m.taobao.com/wow/z/uniapp/1011717/" +
            "last-mile-fe/end-collect-platform/identity-code"

    /** 微信包名与扫一扫入口 */
    private const val WECHAT_PKG = "com.tencent.mm"
    private const val WECHAT_LAUNCHER = "com.tencent.mm.ui.LauncherUI"

    /**
     * 微信「扫一扫」桌面快捷方式使用的私有 extra。
     * 显式启动 LauncherUI 并带此 extra，可绕过被拦截的 weixin:// scheme，
     * 直接进入扫一扫界面（这是微信自家快捷入口用的机制，不是 URL 协议）。
     * 注意拼写就是 Scaner（微信源码里的写法），不是 Scanner。
     */
    private const val WECHAT_SCAN_EXTRA = "LauncherUI.From.Scaner.Shortcut"

    fun openPdd(context: Context): Boolean = open(context, PDD)

    fun openTaobaoCainiao(context: Context): Boolean = open(context, TAOBAO_CAINIAO)

    /**
     * 打开微信扫一扫。
     *
     * 不用 weixin:// 协议（会被微信拦截跳 noaccess 错误页），改走微信桌面「扫一扫」
     * 快捷入口的机制：显式启动 LauncherUI 并带 Scaner.Shortcut extra，可一步直达扫一扫。
     * 若微信版本变化导致该入口失效，则退回打开微信主界面，由用户点「+ → 扫一扫」兜底。
     *
     * @return OPENED_SCAN 已尝试直达扫一扫（无需额外提示）；OPENED_WECHAT 只打开了主界面；
     *         NOT_INSTALLED 未安装微信。
     */
    fun openWeChatScan(context: Context): WeChatScanResult {
        val scanIntent = Intent(Intent.ACTION_VIEW).apply {
            component = ComponentName(WECHAT_PKG, WECHAT_LAUNCHER)
            putExtra(WECHAT_SCAN_EXTRA, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (tryStart(context, scanIntent)) return WeChatScanResult.OPENED_SCAN
        if (launchPackage(context, WECHAT_PKG)) return WeChatScanResult.OPENED_WECHAT
        return WeChatScanResult.NOT_INSTALLED
    }

    enum class WeChatScanResult { OPENED_SCAN, OPENED_WECHAT, NOT_INSTALLED }

    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        // 显式组件不存在或被系统拒绝时，交给上层兜底
        false
    }

    private fun open(context: Context, url: String): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    private fun launchPackage(context: Context, pkg: String): Boolean = try {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}
