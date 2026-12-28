package com.kang.pocketledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kang.pocketledger.R
import com.kang.pocketledger.data.*
import com.kang.pocketledger.widget.QuickEntryWidget
import com.kang.pocketledger.widget.WidgetDraft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun AppRoot(launchDraft: WidgetDraft?, onHandled: () -> Unit) {
    val state = Ledger.state
    val updateContext = LocalContext.current
    LaunchedEffect(Unit) { com.kang.pocketledger.update.Updates.check(updateContext) }
    UpdateDialog()
    val context = LocalContext.current
    val tabs = rememberSaveableStateHolder()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var today by remember { mutableStateOf(Dates.today()) }
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var budgetDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var defaultOnly by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var existingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var copyId by rememberSaveable { mutableStateOf<Long?>(null) }
    var token by rememberSaveable { mutableStateOf<String?>(null) }
    var initialAmount by rememberSaveable { mutableStateOf("") }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    fun edit(existing: Expense? = null, copy: Expense? = null, draft: WidgetDraft? = null) {
        existingId = existing?.id
        copyId = copy?.id
        token = draft?.token
        initialAmount = draft?.amount.orEmpty()
        confirmDelete = false
        settings = false
        budgetDate = null
        defaultOnly = false
        editing = true
    }

    LaunchedEffect(launchDraft) {
        if (launchDraft != null) {
            today = Dates.today()
            tab = 0
            edit(draft = launchDraft)
            onHandled()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val now = Dates.today()
            if (now != today) {
                if (monthKey == YearMonth.from(today).toString()) monthKey = YearMonth.from(now).toString()
                today = now
            }
            delay(20_000)
        }
    }

    if (settings) {
        SettingsScreen { settings = false }
        return
    }
    if (editing) {
        val existing = existingId?.let { id -> state.expenses.find { it.id == id } }
        val copy = copyId?.let { id -> state.expenses.find { it.id == id } }
        val widgetToken = token
        key(existingId, copyId, widgetToken) {
            AddExpenseScreen(
                existing = existing, copy = copy, initialAmount = initialAmount, fromWidget = widgetToken != null,
                onDismiss = { editing = false },
                onSave = { date, reason, fen ->
                    if (editing) {
                        val success = when {
                            widgetToken != null -> QuickEntryWidget.save(context, widgetToken, date, reason, fen)
                            existing != null -> { Ledger.updateExpense(existing.id, reason, fen, date); true }
                            existingId != null -> false
                            else -> Ledger.addExpense(date, reason, fen) != null
                        }
                        editing = false
                        if (!success || date != today) scope.launch {
                            snack.showSnackbar(if (!success) "原记录或桌面金额已变更，请重新打开"
                                else "已保存至 ${date.year}年${Dates.dayTitle(date)}")
                        }
                    }
                },
                onDelete = { confirmDelete = true },
                onCopy = { edit(copy = existing) },
            )
        }
        if (existing != null && confirmDelete) {
            DeleteExpenseDialog(existing, onDismiss = { confirmDelete = false }) {
                Ledger.deleteExpense(existing.id)
                editing = false
                confirmDelete = false
                scope.launch {
                    snack.currentSnackbarData?.dismiss()
                    if (snack.showSnackbar("已删除 ${Money.withSymbol(existing.amountFen)}", "撤销",
                            duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                        Ledger.restoreExpense(existing)
                    }
                }
            }
        }
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = { LedgerBottomBar(tab, onSelect = { tab = it }, onAdd = { edit() }) },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize().statusBarsPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                tabs.SaveableStateProvider(tab) {
                    when (tab) {
                        0 -> TodayScreen(state, today, { budgetDate = it }, { edit(it) },
                            { settings = true }, { monthKey = YearMonth.from(today).toString(); tab = 2 }, { edit() })
                        1 -> HistoryScreen(state, today) { edit(it) }
                        2 -> MonthScreen(state, today, YearMonth.parse(monthKey), { monthKey = it.toString() },
                            { budgetDate = it }, { defaultOnly = true })
                        3 -> StatisticsScreen(state, today) { edit(it) }
                    }
                }
            }
        }
    }

    if (defaultOnly) {
        BudgetDialog(today, state.defaultBudgetFen, false, state.defaultBudgetFen,
            onDismiss = { defaultOnly = false }, onConfirm = { amount, _ ->
                Ledger.setDefaultBudget(amount)
                defaultOnly = false
            }, onReset = {}, defaultOnly = true)
    }
    budgetDate?.let { date ->
        val key = Dates.key(date)
        BudgetDialog(date, state.budgetOn(key), key in state.budgets, state.defaultBudgetFen,
            onDismiss = { budgetDate = null },
            onConfirm = { fen, asDefault ->
                if (asDefault) Ledger.setDefaultBudget(fen, date)
                else Ledger.setBudget(date, fen.takeUnless { it == state.defaultBudgetFen })
                budgetDate = null
            }, onReset = { Ledger.setBudget(date, null); budgetDate = null })
    }
}

@Composable
private fun LedgerBottomBar(current: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val items = listOf("今日" to R.drawable.line_house, "历史" to R.drawable.line_book,
        "月度" to R.drawable.line_calendar, "统计" to R.drawable.line_trend)
    Surface(color = c.surface, shadowElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp)
            .selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, (label, icon) ->
                if (i == 2) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(21.dp)).background(c.primary)
                        .clickable(role = Role.Button, onClick = onAdd), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, "记一笔", Modifier.size(32.dp), tint = c.onPrimary)
                    }
                }
                val active = current == i
                val ink = if (active) c.primary else c.onSurfaceVariant
                Column(Modifier.weight(1f).clip(CircleShape)
                    .selectable(active, role = Role.Tab) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(50.dp).height(32.dp)
                        .then(if (active) Modifier.background(c.primaryContainer, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center) {
                        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = ink)
                    }
                    Text(label, color = ink, fontSize = 12.sp, lineHeight = 18.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}
