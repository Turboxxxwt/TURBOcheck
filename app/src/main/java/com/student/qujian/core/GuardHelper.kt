package com.student.qujian.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import com.student.qujian.service.GuardService
import java.util.Locale

/**
 * 后台守护开关与电池优化引导。
 *
 * 国产 ROM 即使有前台服务，也可能因「电池优化 / 睡眠待机 / 后台高耗电限制」冻结进程。
 * 引导用户把本 App 加入电池优化白名单，是提升后台存活率的最后一环。
 *
 * 跳转策略（针对 ColorOS/一加重点修正）：
 * 1. 一个候选 = 一个 Intent + 可否启动的判定。优先用【显式组件】或【包名启动意图】，
 *    它们能真正打开设置界面；原生 ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS 在
 *    ColorOS 上常被静默消费（startActivity 不抛异常却不显示界面），因此降到靠后，
 *    且只在已有白名单权限未授予时才尝试。
 * 2. 判断成败用「resolveActivity 预检 + startActivity 兜底」组合：显式组件用
 *    resolveActivity 判定可靠；同时直接 try start，避免个别 ROM 误判。
 * 3. 每个候选都带用户可见的 Toast 反馈，绝不静默无响应。
 */
object GuardHelper {

    /** 是否已在电池优化白名单（或系统不支持/无需优化） */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** 打开电池优化白名单设置，适配主流安卓品牌（含一加 ColorOS 15） */
    fun requestIgnoreBatteryOptimizations(context: Context) {
        val pkg = context.packageName
        val pmgr = context.packageManager

        // 即时反馈：点击一定先有响应
        Toast.makeText(context, "正在打开电池设置…", Toast.LENGTH_SHORT).show()

        val targets = buildTargets(context, pkg)

        var opened = false
        for ((intent, _) in targets) {
            // 预检：仅对「显式 component」可靠判定；系统 action 交由 tryStart 判断
            if (intent.component != null && intent.resolveActivity(pmgr) == null) continue
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStart(context, intent)) {
                opened = true
                break
            }
        }

        if (!opened) {
            // 全部失败：明确告知手动路径，绝不静默
            Toast.makeText(
                context,
                "未能自动打开，请到「设置 → 应用 → $pkg → 耗电管理/电池」中关闭优化",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /** 直接用 startActivity 判断成败：失败抛 ActivityNotFoundException */
    private fun tryStart(context: Context, intent: Intent): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }

    /**
     * 构造跳转候选（按命中概率排序）。
     * Pair<Intent, 备注> —— 备注仅用于代码可读性，不展示给用户。
     */
    private fun buildTargets(context: Context, pkg: String): List<Pair<Intent, String>> {
        val out = mutableListOf<Pair<Intent, String>>()
        val maker = (Build.MANUFACTURER ?: "").lowercase(Locale.ROOT)
        val brand = (Build.BRAND ?: "").lowercase(Locale.ROOT)
        val hint = "$maker $brand"

        // ── 一加 / OPPO / realme（ColorOS）—— 重点适配 ──
        if (hint.contains("oneplus") || hint.contains("oppo") || hint.contains("realme")) {
            // 1) 一加/OPPO 独立电池应用主页：ColorOS 13+ 的耗电管理在这里，
            //    用包名启动意图动态解析，避免组件名随版本变化而失效。
            launchIntentFor(context, "com.oplus.battery")?.let { out += it to "oplus.battery 主页" }
            launchIntentFor(context, "com.oplus.safecenter")?.let { out += it to "oplus.safecenter 主页" }
            // 2) 显式组件兜底（老版本 ColorOS）
            addComponents(out, "com.coloros.safecenter",
                "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.coloros.safecenter.startupapp.StartupAppListActivity",
                "com.coloros.safecenter.syspower.PowerControlActivity")
            addComponents(out, "com.oppo.safe",
                "com.oppo.safe.permission.startup.StartupAppListActivity")
            launchIntentFor(context, "com.coloros.safecenter")?.let { out += it to "coloros.safecenter 主页" }
        }
        // ── 华为 / 荣耀 ──
        else if (hint.contains("huawei") || hint.contains("honor")) {
            addComponents(out, "com.huawei.systemmanager",
                "com.huawei.systemmanager.optimize.process.ProtectActivity",
                "com.huawei.systemmanager.power.ui.HwPowerManagerActivity",
                "com.huawei.systemmanager.power.ui.PowerManagerActivity",
                "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")
            addComponents(out, "com.hihonor.systemmanager",
                "com.hihonor.systemmanager.optimize.process.ProtectActivity",
                "com.hihonor.systemmanager.power.ui.HwPowerManagerActivity")
            launchIntentFor(context, "com.huawei.systemmanager")?.let { out += it to "华为手机管家主页" }
        }
        // ── 小米 / 红米 ──
        else if (hint.contains("xiaomi") || hint.contains("redmi") || hint.contains("miui")) {
            addComponents(out, "com.miui.securitycenter",
                "com.miui.powerkeeper.ui.HiddenAppsContainerActivity",
                "com.miui.permcenter.autostart.AutoStartManagementActivity")
            addComponents(out, "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
            launchIntentFor(context, "com.miui.securitycenter")?.let { out += it to "小米安全中心主页" }
        }
        // ── vivo / iQOO ──
        else if (hint.contains("vivo") || hint.contains("iqoo")) {
            addComponents(out, "com.vivo.permissionmanager",
                "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")
            addComponents(out, "com.iqoo.secure",
                "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")
            launchIntentFor(context, "com.vivo.permissionmanager")?.let { out += it to "vivo 权限管理主页" }
        }
        // ── 三星 ──
        else if (hint.contains("samsung")) {
            addComponents(out, "com.samsung.android.lool",
                "com.samsung.android.lool.battery.BatteryActivity",
                "com.samsung.android.sm.ui.battery.BatteryActivity")
        }
        // ── 魅族 ──
        else if (hint.contains("meizu")) {
            addComponents(out, "com.meizu.safe",
                "com.meizu.safe.security.AppSecurityActivity")
        }

        // ── 通用系统页（所有品牌兜底）──

        // 系统电池优化列表：能真正打开「电池优化」列表页（可手动找到本 App）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            out += Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) to "系统电池优化列表"
        }

        // 原生「忽略电池优化」授权弹窗：放末尾。ColorOS 上常静默消费，
        // 且若已在白名单也无需弹；仅当未加入白名单时尝试。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !isIgnoringBatteryOptimizations(context)) {
            out += Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$pkg")
            } to "系统忽略电池优化弹窗"
        }

        // 应用详情页 → 用户可从这里进「耗电管理 / 电池」（ColorOS 白名单真正入口）
        out += Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$pkg")
        } to "应用详情页"

        return out
    }

    /** 通过包名拿到应用启动意图（主页 Activity），组件名随 ROM 版本变化时最稳 */
    private fun launchIntentFor(context: Context, packageName: String): Intent? =
        try {
            context.packageManager.getLaunchIntentForPackage(packageName)
        } catch (e: Exception) {
            null
        }

    /** 批量添加显式组件候选 */
    private fun addComponents(out: MutableList<Pair<Intent, String>>, pkg: String, vararg classes: String) {
        classes.forEach { cls ->
            out += Intent().apply { component = ComponentName(pkg, cls) } to "$pkg/$cls"
        }
    }

    /** 兼容旧调用：打开电池优化设置 */
    fun openBatterySettings(context: Context) = requestIgnoreBatteryOptimizations(context)

    /** 统一入口：开启守护并拉起前台服务 */
    fun enable(context: Context) {
        PickupStore.setGuardEnabled(true)
        GuardService.start(context)
    }

    /** 统一入口：关闭守护并停止前台服务 */
    fun disable(context: Context) {
        PickupStore.setGuardEnabled(false)
        GuardService.stop(context)
    }
}
