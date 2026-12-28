package com.kang.pocketledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kang.pocketledger.update.UpdateStatus
import com.kang.pocketledger.update.Updates
import kotlinx.coroutines.launch

@Composable
internal fun UpdateCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = Updates.status
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SettingsHeading("版本更新")
                SettingsNote("当前 v${Updates.version(context)}")
            }
            TextButton(onClick={scope.launch { Updates.check(context,true) }},
                enabled=state !is UpdateStatus.Checking && state !is UpdateStatus.Downloading) {
                Text(if (state is UpdateStatus.Checking) "检查中…" else "检查更新")
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("启动时自动检查")
                SettingsNote("每天最多一次，仅访问官方 GitHub；不上传账本、标签或通知。")
            }
            Switch(checked=Updates.autoCheck,onCheckedChange={Updates.selectAuto(context,it)})
        }
        if (state is UpdateStatus.Available || state is UpdateStatus.Ready || state is UpdateStatus.Downloading) {
            OutlinedButton(onClick={Updates.open()}) { Text("查看新版本") }
        }
        TextButton(onClick={Updates.releases(context)}) { Text("GitHub 开源与发行记录") }
    }
}

@Composable
internal fun UpdateDialog() {
    if (!Updates.showDialog) return
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val state=Updates.status
    val title=when(state) {
        is UpdateStatus.Available -> "发现 v${state.release.version}"
        is UpdateStatus.Downloading -> "下载更新中"
        is UpdateStatus.Ready -> "安装包校验通过"
        is UpdateStatus.Current -> "已是最新版本"
        is UpdateStatus.Failed -> "检查更新失败"
        else -> "版本更新"
    }
    val message=when(state) {
        is UpdateStatus.Available -> "从官方 GitHub Releases 下载并校验签名。覆盖更新会保留已有账本。"
        is UpdateStatus.Downloading -> "正在下载并校验 SHA-256、包名、版本和签名。"
        is UpdateStatus.Ready -> "v${state.release.version} 已下载。系统会要求你确认安装；不会静默安装。"
        is UpdateStatus.Current -> "当前 v${Updates.version(context)}。"
        is UpdateStatus.Failed -> state.message
        else -> "请稍候"
    }
    AlertDialog(onDismissRequest={Updates.dismiss()},title={Text(title)},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(message)
            if (state is UpdateStatus.Downloading || state is UpdateStatus.Checking) LinearProgressIndicator(Modifier.fillMaxWidth())
            Updates.downloadError?.let { if (state is UpdateStatus.Available || state is UpdateStatus.Ready) Text(it,color=MaterialTheme.colorScheme.error) }
        }
    },confirmButton={
        when(state) {
            is UpdateStatus.Available -> TextButton(onClick={scope.launch { Updates.download(context,state.release) }}) { Text("下载更新") }
            is UpdateStatus.Ready -> TextButton(onClick={Updates.install(context,state)}) { Text("安装更新") }
            is UpdateStatus.Failed -> TextButton(onClick={scope.launch { Updates.check(context,true) }}) { Text("重试") }
            else -> TextButton(onClick={Updates.dismiss()}) { Text("关闭") }
        }
    },dismissButton={TextButton(onClick={Updates.dismiss()}) { Text("稍后") }})
}
