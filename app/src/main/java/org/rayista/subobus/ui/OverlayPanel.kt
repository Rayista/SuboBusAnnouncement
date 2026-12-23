package org.rayista.subobus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.rayista.subobus.data.OverlayButton
import org.rayista.subobus.i18n.AppStrings
import org.rayista.subobus.vm.UiState

/**
 * 悬浮窗内容：线路 + 终点、当前站/下一站，以及按设置勾选显示的主界面按钮。
 *
 * 手势：单指拖动移动窗口（大小在设置里用百分比滑块调整，默认 100%）。
 * 右上角是关闭。
 */
@Composable
fun OverlayPanel(
    state: UiState,
    t: AppStrings,
    buttons: Set<String>,
    onAnnounce: () -> Unit,
    onStop: () -> Unit,
    onRepeat: () -> Unit,
    onSettings: () -> Unit,
    onDirection: () -> Unit,
    onKey: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    onDrag: (Float, Float) -> Unit
) {
    val cs = MaterialTheme.colorScheme

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerHigh,
        contentColor = cs.onSurface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .graphicsLayer { alpha = state.overlayAlpha.coerceIn(0.1f, 1f) }
            .widthIn(min = 280.dp, max = 360.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size > 1) {
                            // 多指触摸不拖动（保留给系统 / 未来扩展）
                            dragging = false
                            continue
                        }
                        val change = pressed[0]
                        // 超过触摸阈值才开始拖动，避免影响按钮点击
                        if (!dragging) {
                            dragging = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                        }
                        if (dragging) {
                            val delta: Offset = change.position - change.previousPosition
                            if (delta != Offset.Zero) {
                                change.consume()
                                onDrag(delta.x, delta.y)
                            }
                        }
                    }
                }
            }
    ) {
        Box {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // 线路 + 终点（末尾留出关闭按钮的位置）
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = routeLabel(state.route, t),
                        color = cs.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.endName.isBlank()) "" else "→ ${state.endName}",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(28.dp))
                }

                // 当前站
                Text(
                    text = state.currentName.ifBlank { t.notifNoRoute },
                    color = cs.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // 下一站
                Text(
                    text = "${t.nextStop}${state.nextName.ifBlank { "—" }}",
                    color = cs.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // 切换上下行
                if (OverlayButton.DIRECTION in buttons) {
                    FilledTonalButton(
                        onClick = onDirection,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    ) {
                        Text(
                            "⇅ ${state.routeMode}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // 主动作按钮：报站 / 终止 / 重复 / 设置，两两一行
                val mains = listOf(OverlayButton.ANNOUNCE, OverlayButton.STOP, OverlayButton.REPEAT, OverlayButton.SETTINGS)
                    .filter { it in buttons }
                mains.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowItems.forEach { id ->
                            when (id) {
                                OverlayButton.ANNOUNCE -> Button(
                                    onClick = onAnnounce,
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.weight(1f).height(42.dp)
                                ) {
                                    Text(t.announce, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                OverlayButton.STOP -> Button(
                                    onClick = onStop,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = cs.errorContainer,
                                        contentColor = cs.onErrorContainer
                                    ),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.weight(1f).height(42.dp)
                                ) {
                                    Text(t.stopPlayback, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                else -> FilledTonalButton(
                                    onClick = { if (id == OverlayButton.REPEAT) onRepeat() else onSettings() },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.weight(1f).height(42.dp)
                                ) {
                                    Text(
                                        if (id == OverlayButton.REPEAT) t.repeat else t.settings,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }

                // 上一站 / 下一站
                val navs = listOf(OverlayButton.PREV, OverlayButton.NEXT).filter { it in buttons }
                if (navs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        navs.forEach { id ->
                            FilledTonalButton(
                                onClick = { if (id == OverlayButton.PREV) onPrev() else onNext() },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text(
                                    if (id == OverlayButton.PREV) "▲" else "▼",
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                // 数字键盘（服务音 0-9）
                if (OverlayButton.KEYPAD in buttons) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9")
                    )
                    rows.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            line.forEach { key ->
                                FilledTonalButton(
                                    onClick = { onKey(key) },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.weight(1f).height(36.dp)
                                ) {
                                    Text(key, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onKey("0") },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Text("0", fontSize = 15.sp)
                        }
                    }
                }
            }

            // 关闭按钮贴在面板右上角
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceContainerHighest)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text("×", fontSize = 18.sp, color = cs.onSurfaceVariant)
            }
        }
    }
}
