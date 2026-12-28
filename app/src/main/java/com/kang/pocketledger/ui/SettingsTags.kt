package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kang.pocketledger.data.Ledger

@Composable
internal fun SettingsTags() {
    val tags = Ledger.state.tags
    val colors = MaterialTheme.colorScheme
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SettingsHeading("标签顺序")
                    SettingsNote("已用 ${tags.size} / ${Ledger.MAX_TAGS}")
                }
                Button(
                    enabled = tags.size < Ledger.MAX_TAGS,
                    onClick = { editing = "" },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Text("添加标签", Modifier.padding(start = 4.dp))
                }
            }
            SettingsNote(
                if (tags.isEmpty()) "先加一个常用标签，比如「午饭」。"
                else "前三个标签也会显示在桌面小组件。点名称可改名，用箭头调整顺序。",
            )
        }
        if (tags.isNotEmpty()) {
            PaperCard {
                tags.forEachIndexed { index, tag ->
                    if (index > 0) {
                        HorizontalDivider(
                            Modifier.padding(start = 54.dp, end = 16.dp),
                            color = colors.outlineVariant.copy(alpha = 0.55f),
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val pinned = index < 3
                        Box(
                            modifier = Modifier.size(28.dp).background(
                                if (pinned) colors.primaryContainer else colors.surfaceContainer,
                                CircleShape,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${index + 1}", style = MaterialTheme.typography.labelMedium,
                                color = if (pinned) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            )
                        }
                        Text(
                            tag, modifier = Modifier.weight(1f)
                                .clickable(onClickLabel = "重命名") { editing = tag }
                                .padding(horizontal = 10.dp, vertical = 16.dp),
                            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                        )
                        IconButton(enabled = index > 0, onClick = { Ledger.moveTag(index, index - 1) }) {
                            Icon(Icons.Default.KeyboardArrowUp, "上移$tag")
                        }
                        IconButton(enabled = index < tags.lastIndex, onClick = { Ledger.moveTag(index, index + 1) }) {
                            Icon(Icons.Default.KeyboardArrowDown, "下移$tag")
                        }
                        IconButton(onClick = { deleting = tag }) {
                            Icon(Icons.Default.Delete, "删除$tag", Modifier.size(19.dp), tint = colors.error)
                        }
                    }
                }
            }
        }
    }

    editing?.let { name ->
        TagEditor(name, tags, onDismiss = { editing = null })
    }
    deleting?.let { name ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除「$name」？") },
            text = { Text("已记的支出会保留原来的标签。") },
            confirmButton = {
                TextButton(onClick = {
                    Ledger.removeTag(name)
                    deleting = null
                }) { Text("删除", color = colors.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun TagEditor(name: String, tags: List<String>, onDismiss: () -> Unit) {
    val new = name.isEmpty()
    var text by rememberSaveable(name) { mutableStateOf(name) }
    val focus = remember { FocusRequester() }
    val normalized = Ledger.normalizeTag(text)
    val duplicate = normalized != null && normalized != name && normalized in tags
    val valid = normalized != null && !duplicate && normalized != name
    val save = {
        if (valid) {
            if (new) Ledger.addTag(text) else Ledger.renameTag(name, text)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (new) "添加标签" else "重命名标签") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= Ledger.TAG_MAX_LEN) text = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text("标签名称") },
                placeholder = { Text("例如，午饭") },
                singleLine = true,
                isError = duplicate,
                supportingText = {
                    Text(if (duplicate) "已有同名标签" else "最多 ${Ledger.TAG_MAX_LEN} 个字，自动去除空格")
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                shape = RoundedCornerShape(14.dp),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = {
            TextButton(onClick = save, enabled = valid) { Text(if (new) "添加" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
