package org.rayista.subobus.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Material 3 Expressive 风格横向百分比滑块卡片：
 * - 外层无边框圆角卡片（20dp，surfaceContainerLow，内边距 16dp）；
 * - 头部左侧标题、右侧等宽数字实时显示当前值 + 重置 Chip（弹簧归位到锚点值）；
 * - 已选轨道 primary（16dp 厚），未选轨道 surfaceContainerHighest（8dp 薄）；
 * - 锚点位置有刻度，按压 / 拖动 Thumb 有 spring 缩放反馈，跨过档位触发轻微触觉反馈；
 * - 左右两端保留 labelSmall 边界文案，不换行、不挤压滑块宽度。
 *
 * 默认参数是悬浮窗大小（20% ~ 120%，默认 100%，步进 5%）。
 */
@Composable
fun PercentSliderCard(
    title: String,
    value: Float,
    onChange: (Float) -> Unit,
    resetLabel: String,
    hapticEnabled: Boolean,
    modifier: Modifier = Modifier,
    minValue: Float = 0.20f,
    maxValue: Float = 1.20f,
    step: Float = 0.05f,
    anchorValue: Float = 1.00f
) {
    val cs = MaterialTheme.colorScheme
    val clamped = value.coerceIn(minValue, maxValue)
    val percent = (clamped * 100f).roundToInt()
    val minLabel = "${(minValue * 100f).roundToInt()}%"
    val maxLabel = "${(maxValue * 100f).roundToInt()}%"
    val anchorLabel = "${(anchorValue * 100f).roundToInt()}%"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerLow,
        contentColor = cs.onSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = cs.primary
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { onChange(anchorValue) },
                    shape = RoundedCornerShape(50),
                    color = cs.surfaceContainerHighest,
                    contentColor = cs.onSurfaceVariant,
                    modifier = Modifier.semantics { contentDescription = resetLabel }
                ) {
                    Text(
                        text = anchorLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            ExpressivePercentSlider(
                value = clamped,
                onValueChange = onChange,
                minValue = minValue,
                maxValue = maxValue,
                step = step,
                anchorValue = anchorValue,
                hapticEnabled = hapticEnabled
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = minLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
                Text(
                    text = maxLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
            }
        }
    }
}

@Composable
private fun ExpressivePercentSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    minValue: Float,
    maxValue: Float,
    step: Float,
    anchorValue: Float,
    hapticEnabled: Boolean
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentHapticEnabled by rememberUpdatedState(hapticEnabled)

    // 拖动时直接跟手；非拖动状态（重置 / 外部改值）由 spring 平滑过渡
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    LaunchedEffect(value) {
        if (!dragging) dragValue = value
    }
    val animated by animateFloatAsState(
        targetValue = value,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "percentValue"
    )
    val shown = if (dragging) dragValue else animated
    val fraction = ((shown - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)

    // 按压 / 拖动 Thumb 的弹簧缩放反馈
    val press by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "percentThumbPress"
    )

    val handleRestPx = with(density) { 4.dp.toPx() }
    val handlePressedPx = with(density) { 18.dp.toPx() }
    val handleHeightPx = with(density) { 44.dp.toPx() }
    val trackActivePx = with(density) { 16.dp.toPx() }
    val trackInactivePx = with(density) { 8.dp.toPx() }
    val gapPx = with(density) { 4.dp.toPx() }
    val tickWidthPx = with(density) { 2.dp.toPx() }
    val tickHeightPx = with(density) { 5.dp.toPx() }
    val tickGapPx = with(density) { 4.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .pointerInput(minValue, maxValue, step) {
                fun snap(raw: Float): Float {
                    val clamped = raw.coerceIn(minValue, maxValue)
                    val steps = ((clamped - minValue) / step).roundToInt()
                    return (minValue + steps * step).coerceIn(minValue, maxValue)
                }

                awaitEachGesture {
                    fun valueAt(x: Float): Float {
                        val inset = handlePressedPx / 2f
                        val usable = (size.width - handlePressedPx).coerceAtLeast(1f)
                        val f = ((x - inset) / usable).coerceIn(0f, 1f)
                        return snap(minValue + f * (maxValue - minValue))
                    }

                    val down = awaitFirstDown()
                    dragging = true
                    var last = valueAt(down.position.x)
                    dragValue = last
                    currentOnChange(last)
                    if (currentHapticEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.pressed } ?: break
                        change.consume()
                        val next = valueAt(change.position.x)
                        if (next != last) {
                            last = next
                            dragValue = next
                            currentOnChange(next)
                            if (currentHapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                    dragging = false
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val cy = size.height / 2f
            val inset = handlePressedPx / 2f
            val trackStart = inset
            val trackEnd = w - inset
            val usable = (trackEnd - trackStart).coerceAtLeast(1f)
            val span = (maxValue - minValue).coerceAtLeast(0.0001f)
            val thumbX = trackStart + usable * fraction

            // 未选轨道：细、surfaceContainerHighest
            drawRoundRect(
                color = cs.surfaceContainerHighest,
                topLeft = Offset(trackStart, cy - trackInactivePx / 2f),
                size = Size((trackEnd - trackStart).coerceAtLeast(0f), trackInactivePx),
                cornerRadius = CornerRadius(trackInactivePx / 2f)
            )

            // 已选轨道：粗、primary，右侧给 Thumb 留 4dp 间隙
            val handleWidth = handleRestPx + (handlePressedPx - handleRestPx) * press
            val activeEnd = (thumbX - handleWidth / 2f - gapPx).coerceIn(trackStart, trackEnd)
            if (activeEnd > trackStart) {
                drawRoundRect(
                    color = cs.primary,
                    topLeft = Offset(trackStart, cy - trackActivePx / 2f),
                    size = Size(activeEnd - trackStart, trackActivePx),
                    cornerRadius = CornerRadius(trackActivePx / 2f)
                )
            }

            // 锚点刻度（大小滑块在 100%，透明度滑块在 100%）
            val anchorFraction = ((anchorValue - minValue) / span).coerceIn(0f, 1f)
            val tickX = trackStart + usable * anchorFraction
            drawRoundRect(
                color = cs.outline,
                topLeft = Offset(
                    tickX - tickWidthPx / 2f,
                    cy + trackActivePx / 2f + tickGapPx
                ),
                size = Size(tickWidthPx, tickHeightPx),
                cornerRadius = CornerRadius(tickWidthPx / 2f)
            )

            // Thumb：Expressive 竖向胶囊，按压时由 4dp 展开到 18dp
            drawRoundRect(
                color = cs.primary,
                topLeft = Offset(thumbX - handleWidth / 2f, cy - handleHeightPx / 2f),
                size = Size(handleWidth, handleHeightPx),
                cornerRadius = CornerRadius(handleWidth / 2f)
            )
        }
    }
}
