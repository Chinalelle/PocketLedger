# 混淆已经由 AGP 的默认规则覆盖；本应用只用 Compose + org.json，无需额外规则

# 通知监听服务：系统按 ComponentName 绑定，类名和组件名必须保持稳定，
# 否则 release 包混淆后用户已经授过权的“通知使用权”会失效，得重新授权。
-keep class com.kang.pocketledger.notify.PayNotificationListener { *; }

# 桌面保存了 AppWidgetProvider 的组件名，覆盖更新后保持原绑定。
-keep class com.kang.pocketledger.widget.QuickEntryProvider { *; }
