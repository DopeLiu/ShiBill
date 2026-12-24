package com.shibill.app.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import java.util.Locale

/**
 * 国产 ROM 兼容工具：自启动设置页跳转与电池优化豁免状态。
 * 各厂商设置页入口均为反射式显式 Intent，找不到时返回 false 由调用方提示用户手动设置。
 */
object RomCompat {

    data class ComponentSpec(val pkg: String, val cls: String)

    val XIAOMI: List<ComponentSpec> = listOf(
        ComponentSpec("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
    )

    val HUAWEI: List<ComponentSpec> = listOf(
        ComponentSpec("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentSpec("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
        ComponentSpec("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")
    )

    val HONOR: List<ComponentSpec> = listOf(
        ComponentSpec("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentSpec("com.hihonor.systemmanager", "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"),
        ComponentSpec("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")
    )

    val OPPO_SERIES: List<ComponentSpec> = listOf(
        ComponentSpec("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentSpec("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        ComponentSpec("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")
    )

    val VIVO: List<ComponentSpec> = listOf(
        ComponentSpec("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        ComponentSpec("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
        ComponentSpec("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")
    )

    val SAMSUNG: List<ComponentSpec> = listOf(
        ComponentSpec("com.samsung.android.sm_cn", "com.samsung.android.sm.ui.battery.BatteryActivity"),
        ComponentSpec("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity")
    )

    val MEIZU: List<ComponentSpec> = listOf(
        ComponentSpec("com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity")
    )

    fun autoStartCandidates(manufacturer: String, brand: String): List<ComponentSpec> {
        val m = manufacturer.lowercase(Locale.ROOT)
        val b = brand.lowercase(Locale.ROOT)
        return when {
            m.contains("honor") || b.contains("honor") -> HONOR
            listOf("xiaomi", "redmi", "poco").any { m.contains(it) } ||
                listOf("xiaomi", "redmi", "poco").any { b.contains(it) } -> XIAOMI
            m.contains("huawei") || b.contains("huawei") -> HUAWEI
            listOf("oppo", "oneplus", "realme").any { m.contains(it) } ||
                listOf("oppo", "oneplus", "realme").any { b.contains(it) } -> OPPO_SERIES
            listOf("vivo", "iqoo").any { m.contains(it) } ||
                listOf("vivo", "iqoo").any { b.contains(it) } -> VIVO
            m.contains("samsung") || b.contains("samsung") -> SAMSUNG
            m.contains("meizu") || b.contains("meizu") -> MEIZU
            else -> emptyList()
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openAppDetails(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    }

    /** 跳转到各厂商自启动管理页；找不到匹配入口时返回 false。 */
    fun openAutoStartSettings(context: Context): Boolean {
        val candidates = autoStartCandidates(Build.MANUFACTURER, Build.BRAND)
        for (spec in candidates) {
            val intent = Intent().apply {
                component = ComponentName(spec.pkg, spec.cls)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return true
            }
        }
        return false
    }

    /** 弹出系统「忽略电池优化」授权；请求页不可用时退回到电池优化列表页并返回 false。 */
    fun requestIgnoreBatteryOptimizations(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            false
        }
    }
}
