package com.kang.pocketledger

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kang.pocketledger.ui.AppRoot
import com.kang.pocketledger.ui.PocketLedgerTheme
import com.kang.pocketledger.widget.QuickEntryWidget
import com.kang.pocketledger.widget.WidgetDraft

class MainActivity : ComponentActivity() {
    private var launchDraft by mutableStateOf<WidgetDraft?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // 旋转及进程恢复交给编辑器的保存状态，避免重新处理已消费的启动请求。
        if (savedInstanceState == null) launchDraft = QuickEntryWidget.open(this, intent)
        setContent {
            PocketLedgerTheme {
                AppRoot(launchDraft) { launchDraft = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchDraft = QuickEntryWidget.open(this, intent)
    }
}
