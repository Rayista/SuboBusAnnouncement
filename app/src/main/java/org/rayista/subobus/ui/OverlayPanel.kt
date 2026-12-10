package org.rayista.subobus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.rayista.subobus.i18n.AppStrings
import org.rayista.subobus.vm.UiState

/**
 * 悬浮窗内容：线路 + 终点、当前站/下一站。
 * 按钮顺序：报站、终止在左侧，上/下箭头在右侧；右上角是关闭。
 * 整块可以拖动（[onDrag] 把位移交给 Service 更新 WindowManager 的坐标）。
 */
@Composable
fun OverlayPanel(
    state: UiState,
    t: AppStrings,
    onAnnounce: () -> Unit,
    onStop: () -> Unit,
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
            .widthIn(min = 280.dp, max = 360.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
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

                Spacer(Modifier.height(2.dp))

                // 报站 / 终止 在左，▲ / ▼ 在右
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onAnnounce,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text(
                            t.announce,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = onStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text(
                            t.stopPlayback,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    FilledTonalButton(
                        onClick = onPrev,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.width(44.dp).height(44.dp)
                    ) { Text("▲", fontSize = 14.sp) }

                    FilledTonalButton(
                        onClick = onNext,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.width(44.dp).height(44.dp)
                    ) { Text("▼", fontSize = 14.sp) }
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
