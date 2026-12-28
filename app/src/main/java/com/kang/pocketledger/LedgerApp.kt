package com.kang.pocketledger

import android.app.Application
import android.content.res.Configuration
import com.kang.pocketledger.ui.ThemePreset
import com.kang.pocketledger.data.Ledger
import com.kang.pocketledger.notify.AutoLog
import com.kang.pocketledger.ui.ThemePreferences
import com.kang.pocketledger.widget.QuickEntryWidget

/** 应用进程入口：尽早装载账本，避免 Activity 重建时出现空状态闪一下。 */
class LedgerApp : Application() {
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (ThemePreferences.current == ThemePreset.SYSTEM) QuickEntryWidget.refresh(this)
    }

    override fun onCreate() {
        super.onCreate()
        ThemePreferences.attach(this)
        com.kang.pocketledger.update.Updates.attach(this)
        Ledger.attach(this) { QuickEntryWidget.refresh(this) }
        AutoLog.attach(this)
    }
}
