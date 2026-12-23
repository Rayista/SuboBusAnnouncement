package org.rayista.subobus.data

import android.content.Context
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * 全局设置（保存在 SharedPreferences，重启后仍然有效）。
 */
data class AppSettings(
    /** 是否用手动限速覆盖线路 CSV 的站点限速 */
    val limitOverride: Boolean = false,
    /** 手动限速值（1-999），覆盖开启时所有站点都用它 */
    val manualLimit: Int = 60,
    /** 是否用手动灵敏度覆盖线路 CSV 的站前里程 */
    val sensitivityOverride: Boolean = false,
    /** 进站灵敏度（米），覆盖开启时所有站点都用它 */
    val arrivalSensitivity: Int = 50,
    /** 重合灵敏度（米） */
    val overlapSensitivity: Int = 5,
    /** 出站灵敏度（米） */
    val departureSensitivity: Int = 50,
    /** 勾选后，主页面双击当前站会用当前经纬度覆写线路 CSV */
    val doubleTapOverwrite: Boolean = false,
    /** 是否用下面的开关覆写 audiolist.csv 的“是否播报” */
    val ruleOverride: Boolean = false,
    /** 21 类规则各自的覆写开关（键是 RULE_TYPES 里的中文类型名） */
    val ruleFlags: Map<String, Boolean> = emptyMap(),
    /** 实验性：外音走左声道、主播报走右声道 */
    val separateChannels: Boolean = false,
    /** 实验性：按站点角度校验方向，并在上下行设反时自动切换 */
    val angleCheck: Boolean = false,
    /** 主题模式：system 跟随系统 / light 亮色 / dark 暗色 */
    val themeMode: String = "system",
    /** 选中的配色 id（亮色/暗色共用同一套 8 种配色） */
    val themePalette: String = "blue",
    /** 是否在 App 切到后台时显示悬浮窗 */
    val overlayEnabled: Boolean = false,
    /** 悬浮窗缩放比例（0.20 ~ 1.20，默认 1.00） */
    val overlayScale: Float = 1f,
    /** 悬浮窗透明度（0.10 ~ 1.00，默认 1.00） */
    val overlayAlpha: Float = 1f,
    /** 悬浮窗上显示哪些按钮（键见 OverlayButtons） */
    val overlayButtons: Set<String> = DEFAULT_OVERLAY_BUTTONS,
    /** 是否播报超速提醒 */
    val overspeedEnabled: Boolean = true,
    /** 超速提醒播报次数（默认 2 次） */
    val overspeedRepeat: Int = 2,
    /** 超速提醒间隔时间（秒，默认 5 秒） */
    val overspeedInterval: Int = 5,
    /** 持续超速多久才播报（秒，默认 5 秒） */
    val overspeedDuration: Int = 5,
    /** 开启后台运行：显示常驻通知（含「报站 / 停止」）并允许后台定位报站 */
    val backgroundRun: Boolean = true,
    /** 前台是否保持屏幕常亮 */
    val keepScreenOn: Boolean = true,
    /** 按键是否震动 */
    val hapticEnabled: Boolean = true,
    /** 响度均衡：把小声的报站录音自动提上来 */
    val loudnessNormalization: Boolean = false,
    /** 界面语言 id：zh_cn / zh_tw / en */
    val language: String = "zh_cn"
)

class SettingsStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("subo_settings", Context.MODE_PRIVATE)

    /**
     * 用户还没在设置里选过语言时，跟随系统语言：
     * 繁体中文（台湾/香港/澳门或 Hant 脚本）→ zh_tw，其它中文 → zh_cn，其余 → en。
     */
    private fun systemLanguage(): String {
        val locale = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                LocaleList.getDefault()[0]
            } else {
                Locale.getDefault()
            }
        } catch (_: Exception) {
            Locale.getDefault()
        }
        if (locale.language.lowercase() != "zh") return "en"
        val script = try {
            locale.script
        } catch (_: Exception) {
            ""
        }
        val country = locale.country.uppercase()
        return if (script == "Hant" || country in setOf("TW", "HK", "MO")) "zh_tw" else "zh_cn"
    }

    /** 旧版本的配色 id 映射到新的 8 套配色。 */
    private fun legacyPalette(): String {
        val old = prefs.getString("theme_palette", null)
            ?: prefs.getString("theme_light", null)
            ?: prefs.getString("theme_id", null)
            ?: "blue"
        return when (old) {
            "light_blue", "dark_blue" -> "blue"
            "light_teal" -> "teal"
            "dark_forest" -> "green"
            "light_amber", "dark_coffee" -> "amber"
            "light_violet" -> "violet"
            "pure_black" -> "slate"
            else -> old
        }
    }

    /** 21 类规则的覆写开关：新格式存成 "类型=1;类型=0"；老版本只有 7 个 boolean 键，读不到新键时迁移。 */
    private fun loadRuleFlags(): Map<String, Boolean> {
        val raw = prefs.getString("rule_flags", null)
        val result = mutableMapOf<String, Boolean>()
        if (raw != null) {
            raw.split(";").forEach { item ->
                val i = item.indexOf('=')
                if (i > 0) result[item.substring(0, i)] = item.substring(i + 1) == "1"
            }
        } else {
            val legacy = listOf(
                "起点播报" to "rule_start",
                "终点播报" to "rule_end",
                "终点预报" to "rule_end_forecast",
                "进站播报" to "rule_arrival",
                "出站播报" to "rule_departure",
                "进站外音" to "rule_arrival_external",
                "出站外音" to "rule_departure_external"
            )
            legacy.forEach { (type, key) -> result[type] = prefs.getBoolean(key, true) }
        }
        // 没存过的类型用默认值（简体开、方言/英文关）
        RULE_TYPES.forEach { type -> result.putIfAbsent(type, defaultRuleEnabled(type)) }
        return result
    }

    private fun loadOverlayButtons(): Set<String> {
        val saved = prefs.getStringSet("overlay_buttons", null) ?: return DEFAULT_OVERLAY_BUTTONS
        // 清掉已经不认识的按钮 id，避免以后删按钮后残留
        return saved.filter { it in OVERLAY_BUTTON_IDS }.toSet()
    }

    fun load(): AppSettings = AppSettings(
        limitOverride = prefs.getBoolean("limit_override", false),
        manualLimit = prefs.getInt("manual_limit", 60).coerceIn(1, 999),
        sensitivityOverride = prefs.getBoolean("sensitivity_override", false),
        arrivalSensitivity = prefs.getInt("arrival_sensitivity", 50).coerceIn(1, 999),
        overlapSensitivity = prefs.getInt("overlap_sensitivity", 5).coerceIn(1, 999),
        departureSensitivity = prefs.getInt("departure_sensitivity", 50).coerceIn(1, 999),
        doubleTapOverwrite = prefs.getBoolean("double_tap_overwrite", false),
        ruleOverride = prefs.getBoolean("rule_override", false),
        ruleFlags = loadRuleFlags(),
        separateChannels = prefs.getBoolean("separate_channels", false),
        angleCheck = prefs.getBoolean("angle_check", false),
        themeMode = prefs.getString("theme_mode", "system") ?: "system",
        themePalette = prefs.getString("theme_palette", null) ?: legacyPalette(),
        overspeedEnabled = prefs.getBoolean("overspeed_enabled", true),
        overspeedRepeat = prefs.getInt("overspeed_repeat", 2).coerceIn(1, 20),
        overspeedInterval = prefs.getInt("overspeed_interval", 5).coerceIn(1, 999),
        overspeedDuration = prefs.getInt("overspeed_duration", 5).coerceIn(1, 999),
        backgroundRun = prefs.getBoolean("background_run", true),
        overlayEnabled = prefs.getBoolean("overlay_enabled", false),
        overlayScale = prefs.getFloat("overlay_scale", 1f).coerceIn(0.2f, 1.2f),
        overlayAlpha = prefs.getFloat("overlay_alpha", 1f).coerceIn(0.1f, 1f),
        overlayButtons = loadOverlayButtons(),
        keepScreenOn = prefs.getBoolean("keep_screen_on", true),
        hapticEnabled = prefs.getBoolean("haptic_enabled", true),
        loudnessNormalization = prefs.getBoolean("loudness_normalization", false),
        language = prefs.getString("language", null) ?: systemLanguage()
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putBoolean("limit_override", settings.limitOverride)
            .putInt("manual_limit", settings.manualLimit)
            .putBoolean("sensitivity_override", settings.sensitivityOverride)
            .putInt("arrival_sensitivity", settings.arrivalSensitivity)
            .putInt("overlap_sensitivity", settings.overlapSensitivity)
            .putInt("departure_sensitivity", settings.departureSensitivity)
            .putBoolean("double_tap_overwrite", settings.doubleTapOverwrite)
            .putBoolean("rule_override", settings.ruleOverride)
            .putString(
                "rule_flags",
                settings.ruleFlags.entries.joinToString(";") { "${it.key}=${if (it.value) 1 else 0}" }
            )
            .putBoolean("separate_channels", settings.separateChannels)
            .putBoolean("angle_check", settings.angleCheck)
            .putString("theme_mode", settings.themeMode)
            .putString("theme_palette", settings.themePalette)
            .putBoolean("overspeed_enabled", settings.overspeedEnabled)
            .putInt("overspeed_repeat", settings.overspeedRepeat)
            .putInt("overspeed_interval", settings.overspeedInterval)
            .putInt("overspeed_duration", settings.overspeedDuration)
            .putBoolean("background_run", settings.backgroundRun)
            .putBoolean("overlay_enabled", settings.overlayEnabled)
            .putFloat("overlay_scale", settings.overlayScale)
            .putFloat("overlay_alpha", settings.overlayAlpha)
            .putStringSet("overlay_buttons", settings.overlayButtons)
            .putBoolean("keep_screen_on", settings.keepScreenOn)
            .putBoolean("haptic_enabled", settings.hapticEnabled)
            .putBoolean("loudness_normalization", settings.loudnessNormalization)
            .putString("language", settings.language)
            .apply()
    }
}
