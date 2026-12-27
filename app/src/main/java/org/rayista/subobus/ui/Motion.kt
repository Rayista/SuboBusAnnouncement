package org.rayista.subobus.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * Material 3 Expressive 动效基准：
 * - 空间动效（位移/缩放）：允许轻微回弹，LowBouncy + MediumLow；
 * - 效果动效（透明度/颜色）：临界阻尼无回弹，NoBouncy + Medium。
 */
fun <T> spatialSpring(): SpringSpec<T> = spring(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow
)

fun <T> effectsSpring(): SpringSpec<T> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMedium
)

/**
 * Shared Axis X 转场（Material 3 Expressive 的页面层级钻取 / 返回标准动效）：
 * - 前进：新页从右侧微移 15% 屏宽并淡入（空间 LowBouncy 弹簧），旧页向左微移 15% 并淡出；
 * - 返回：完全反向播放。
 * 全部使用 spring()，不使用固定时长的 tween 曲线。
 */
fun sharedAxisX(forward: Boolean): ContentTransform {
    return if (forward) {
        (
            slideInHorizontally(animationSpec = spatialSpring()) { (it * 0.15f).toInt() } +
                fadeIn(animationSpec = effectsSpring())
        ) togetherWith (
            slideOutHorizontally(animationSpec = effectsSpring()) { (-it * 0.15f).toInt() } +
                fadeOut(animationSpec = effectsSpring())
        )
    } else {
        (
            slideInHorizontally(animationSpec = spatialSpring()) { (-it * 0.15f).toInt() } +
                fadeIn(animationSpec = effectsSpring())
        ) togetherWith (
            slideOutHorizontally(animationSpec = effectsSpring()) { (it * 0.15f).toInt() } +
                fadeOut(animationSpec = effectsSpring())
        )
    }
}
