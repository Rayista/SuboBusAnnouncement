package org.rayista.subobus.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * 8 套配色：每套只定义一个主色（seed），亮色版和暗色版都由它推导出来，
 * 所以同一套配色在亮色、暗色下都能用。
 * 暗色版背景固定为纯黑（OLED），符合「月亮 = 纯黑」的要求。
 */
data class AppPalette(
    val id: String,
    val seed: Color
) {
    val lightScheme: ColorScheme by lazy { buildLightScheme(seed) }
    val darkScheme: ColorScheme by lazy { buildDarkScheme(seed) }
}

data class AppTheme(
    val palette: AppPalette,
    val dark: Boolean
) {
    val scheme: ColorScheme get() = if (dark) palette.darkScheme else palette.lightScheme
}

val appPalettes: List<AppPalette> = listOf(
    AppPalette("blue", Color(0xFF0061A4)),      // 天空蓝
    AppPalette("teal", Color(0xFF00696E)),      // 青碧
    AppPalette("green", Color(0xFF2E6B32)),     // 森林绿
    AppPalette("amber", Color(0xFF8A5300)),     // 暖阳
    AppPalette("orange", Color(0xFFA03A20)),    // 橙霞
    AppPalette("rose", Color(0xFF9C4058)),      // 玫瑰
    AppPalette("violet", Color(0xFF6B4E9B)),    // 紫罗兰
    AppPalette("slate", Color(0xFF4F5459))      // 石墨
)

val LocalAppTheme = staticCompositionLocalOf { AppTheme(appPalettes[0], false) }

/** 按“跟随系统 / 亮色 / 暗色”决定是否使用暗色。 */
fun isDarkTheme(mode: String, systemDark: Boolean): Boolean = when (mode) {
    "light" -> false
    "dark" -> true
    else -> systemDark
}

@Composable
fun SuboTheme(
    paletteId: String = "blue",
    dark: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = appPalettes.firstOrNull { it.id == paletteId } ?: appPalettes[0]
    val theme = AppTheme(palette, dark)
    CompositionLocalProvider(LocalAppTheme provides theme) {
        MaterialTheme(colorScheme = theme.scheme, content = content)
    }
}

/* ---------------- 亮色：浅底 + 主色 ---------------- */

private fun buildLightScheme(seed: Color): ColorScheme {
    val white = Color.White
    val ink = Color(0xFF1B1B1F)
    return lightColorScheme(
        primary = seed,
        onPrimary = white,
        primaryContainer = lerp(white, seed, 0.16f),
        onPrimaryContainer = lerp(Color.Black, seed, 0.55f),
        inversePrimary = lerp(white, seed, 0.70f),
        secondary = lerp(seed, Color(0xFF5B5D72), 0.55f),
        onSecondary = white,
        secondaryContainer = lerp(white, seed, 0.14f),
        onSecondaryContainer = lerp(Color.Black, seed, 0.45f),
        tertiary = lerp(seed, Color(0xFF7A5900), 0.45f),
        onTertiary = white,
        tertiaryContainer = lerp(white, lerp(seed, Color(0xFF7A5900), 0.45f), 0.18f),
        onTertiaryContainer = lerp(Color.Black, seed, 0.50f),
        error = Color(0xFFBA1A1A),
        onError = white,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = lerp(white, seed, 0.03f),
        onBackground = ink,
        surface = lerp(white, seed, 0.03f),
        onSurface = ink,
        surfaceVariant = lerp(white, seed, 0.09f),
        onSurfaceVariant = lerp(Color(0xFF2F3036), seed, 0.18f),
        surfaceTint = seed,
        inverseSurface = Color(0xFF303034),
        inverseOnSurface = Color(0xFFF3F0F4),
        outline = lerp(Color(0xFF6F7278), seed, 0.25f),
        outlineVariant = lerp(Color(0xFFC7C8CE), seed, 0.30f),
        surfaceContainerLowest = white,
        surfaceContainerLow = lerp(white, seed, 0.05f),
        surfaceContainer = lerp(white, seed, 0.07f),
        surfaceContainerHigh = lerp(white, seed, 0.10f),
        surfaceContainerHighest = lerp(white, seed, 0.13f)
    )
}

/* ---------------- 暗色：纯黑 + 提亮后的主色 ---------------- */

private fun buildDarkScheme(seed: Color): ColorScheme {
    val black = Color.Black
    val primary = lerp(Color.White, seed, 0.58f)
    return darkColorScheme(
        primary = primary,
        onPrimary = lerp(black, seed, 0.30f),
        primaryContainer = lerp(black, seed, 0.55f),
        onPrimaryContainer = lerp(Color.White, seed, 0.85f),
        inversePrimary = seed,
        secondary = lerp(Color.White, seed, 0.45f),
        onSecondary = lerp(black, seed, 0.30f),
        secondaryContainer = lerp(black, seed, 0.40f),
        onSecondaryContainer = lerp(Color.White, seed, 0.80f),
        tertiary = lerp(Color.White, Color(0xFFE7C46A), 0.60f),
        onTertiary = Color(0xFF2A1D00),
        tertiaryContainer = lerp(black, Color(0xFF7A5900), 0.60f),
        onTertiaryContainer = Color(0xFFFFE7B0),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        // 背景与 surface 纯黑，容器层级用极深灰，兼顾 OLED 与卡片区分
        background = black,
        onBackground = Color(0xFFE6E1E9),
        surface = black,
        onSurface = Color(0xFFE6E1E9),
        surfaceVariant = Color(0xFF141418),
        onSurfaceVariant = Color(0xFFC9C4CF),
        surfaceTint = primary,
        inverseSurface = Color(0xFFE6E1E9),
        inverseOnSurface = Color(0xFF303034),
        outline = Color(0xFF938F99),
        outlineVariant = Color(0xFF2C2C31),
        surfaceContainerLowest = black,
        surfaceContainerLow = Color(0xFF0A0A0C),
        surfaceContainer = Color(0xFF111114),
        surfaceContainerHigh = Color(0xFF18181C),
        surfaceContainerHighest = Color(0xFF1F1F24)
    )
}

/* ---------------- 界面语义色：全部从 ColorScheme 角色取 ---------------- */
val ColorScheme.appTopBar: Color get() = primaryContainer
val ColorScheme.appOnTopBar: Color get() = onPrimaryContainer
val ColorScheme.appPanel: Color get() = surfaceVariant
val ColorScheme.appPanelBorder: Color get() = outlineVariant
val ColorScheme.appAccent: Color get() = primary
val ColorScheme.appMuted: Color get() = onSurfaceVariant
val ColorScheme.appText: Color get() = onSurface
val ColorScheme.appDistance: Color get() = primary
val ColorScheme.appButtonPrimary: Color get() = primary
val ColorScheme.appOnButtonPrimary: Color get() = onPrimary
val ColorScheme.appButtonStop: Color get() = error
val ColorScheme.appOnButtonStop: Color get() = onError
val ColorScheme.appButtonNormal: Color get() = secondaryContainer
val ColorScheme.appOnButtonNormal: Color get() = onSecondaryContainer
val ColorScheme.appKey: Color get() = surface
val ColorScheme.appOnKey: Color get() = onSurface
val ColorScheme.appKeyPressed: Color get() = primaryContainer
val ColorScheme.appOnKeyPressed: Color get() = onPrimaryContainer
