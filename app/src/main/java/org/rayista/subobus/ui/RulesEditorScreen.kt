package org.rayista.subobus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.rayista.subobus.i18n.LocalStrings

/**
 * audiolist.csv 的纯文本编辑器。
 *
 * 用户可以直接改内置规则文件的内容，保存时原样写回 filesDir/system/audiolist.csv，
 * 然后由 ViewModel 重新生成播报步骤。
 */
@Composable
fun RulesEditorScreen(
    initialText: String,
    onBack: () -> Unit,
    onSave: (String) -> Unit
) {
    val t = LocalStrings.current
    val cs = MaterialTheme.colorScheme

    var text by remember(initialText) { mutableStateOf(initialText) }
    var dirty by remember(initialText) { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    fun tryBack() {
        if (dirty) confirmExit = true else onBack()
    }

    BackHandler { tryBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 返回用文字按钮，避免和保存抢焦点
            TextButton(onClick = { tryBack() }) { Text(t.back) }
            Spacer(Modifier.weight(1f))
            Text(
                text = t.rulesEditorTitle,
                color = cs.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            Button(onClick = { onSave(text) }) { Text(t.save) }
        }

        Text(
            text = t.rulesEditorHint,
            color = cs.onSurfaceVariant,
            fontSize = 12.sp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(cs.surfaceVariant, MaterialTheme.shapes.small)
                .border(1.dp, cs.outlineVariant, MaterialTheme.shapes.small)
                .padding(10.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = {
                    text = it
                    dirty = true
                },
                textStyle = TextStyle(
                    color = cs.onSurface,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace
                ),
                cursorBrush = SolidColor(cs.primary),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            )
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(t.unsavedTitle) },
            text = { Text(t.rulesUnsaved) },
            confirmButton = {
                Button(onClick = { confirmExit = false }) { Text(t.stay) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmExit = false
                    onBack()
                }) { Text(t.discard, color = cs.error) }
            }
        )
    }
}
