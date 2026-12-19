package ru.familybudget.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.MonthStore
import ru.familybudget.app.data.Session
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.period.Periods
import ru.familybudget.core.text.Ru
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

private val Hues = listOf(0xFF2F6BFF, 0xFFFF8A1E, 0xFF21A35A, 0xFFE23B3B, 0xFF7A4DFF, 0xFF14B8C4, 0xFFE6C200, 0xFFE23D8C)

@HiltViewModel
class ReportsHubViewModel @Inject constructor(
    session: Session,
    val months: MonthStore,
    private val repository: BudgetRepository,
    settings: SettingsStore,
) : ViewModel() {
    val ledger = session.ledger
    val month = months.month
    val startDay = settings.monthStartDay
    fun setLimit(categoryId: String, month: YearMonth, raw: String) = viewModelScope.launch {
        val value = raw.filter { it.isDigit() }.toLongOrNull()?.times(100) ?: 0L
        repository.setLimit(categoryId, month, value)
    }
    fun copy(month: YearMonth) = viewModelScope.launch { repository.copyLimits(month.minusMonths(1), month) }
}

@Composable
fun ReportsHubRoute(kind: OperationType, onBack: () -> Unit) {
    val vm: ReportsHubViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val month by vm.month.collectAsState()
    val start by vm.startDay.collectAsState(1)
    var tab by remember { mutableStateOf(0) }
    var scale by remember { mutableStateOf(1) }
    var accountId by remember { mutableStateOf<String?>(null) }
    ReportsHubBody(
        ledger, kind, month, start, tab, scale, accountId, onBack,
        onTab = { tab = it },
        onScale = { scale = it },
        onShift = { vm.months.shift(it) },
        onAccount = { accountId = it },
        onLimit = { id, raw -> vm.setLimit(id, month, raw) },
        onCopy = { vm.copy(month) },
    )
}

@Composable
fun ReportsHubPreview(kind: OperationType, budget: Boolean) {
    ReportsHubBody(previewLedger(), kind, YearMonth.of(2027, 6), 1, if (budget) 1 else 0, 1, null, {}, {}, {}, {}, {}, { _, _ -> }, {})
}

@Composable
fun ReportsHubBody(
    ledger: Ledger,
    kind: OperationType,
    month: YearMonth,
    startDay: Int,
    tab: Int,
    scale: Int,
    accountId: String?,
    onBack: () -> Unit,
    onTab: (Int) -> Unit,
    onScale: (Int) -> Unit,
    onShift: (Long) -> Unit,
    onAccount: (String?) -> Unit,
    onLimit: (String, String) -> Unit,
    onCopy: () -> Unit,
) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = palette.ink, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 8.dp))
            val tabs = if (kind == OperationType.EXPENSE) listOf("Отчёт", "Бюджет") else listOf("Отчёт")
            tabs.forEachIndexed { index, label ->
                Text(
                    label,
                    color = if (tab == index) palette.buttonInk else palette.ink,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(14.dp)).background(if (tab == index) palette.button else palette.card).clickable { onTab(index) }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        if (tab == 0 || kind != OperationType.EXPENSE) ReportPage(ledger, kind, month, startDay, scale, accountId, onScale, onShift, onAccount)
        else BudgetPage(ledger, month, startDay, onShift, onLimit, onCopy)
    }
}

@Composable
private fun ReportPage(
    ledger: Ledger,
    kind: OperationType,
    month: YearMonth,
    startDay: Int,
    scale: Int,
    accountId: String?,
    onScale: (Int) -> Unit,
    onShift: (Long) -> Unit,
    onAccount: (String?) -> Unit,
) {
    val palette = LocalPalette.current
    val range = when (scale) {
        0 -> LocalDate.now() to LocalDate.now()
        2 -> LocalDate.of(month.year, 1, 1) to LocalDate.of(month.year, 12, 31)
        else -> Periods.budgetMonth(month, startDay)
    }
    val ops = ledger.operations.filter {
        it.status == OperationStatus.POSTED && it.type == kind && !it.date.isBefore(range.first) && !it.date.isAfter(range.second) &&
            (accountId == null || it.accountId == accountId)
    }
    val total = ops.sumOf { it.amountKopecks }
    val days = java.time.temporal.ChronoUnit.DAYS.between(range.first, range.second).coerceAtLeast(1)
    val byCat = ops.groupBy { it.categoryId }.mapValues { it.value.sumOf { op -> op.amountKopecks } }.entries.sortedByDescending { it.value }
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0 to "День", 1 to "Месяц", 2 to "Год").forEach { (value, label) ->
            Text(label, color = if (scale == value) palette.buttonInk else palette.ink, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (scale == value) palette.button else palette.card).clickable { onScale(value) }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.ChevronLeft, "Назад", tint = palette.ink, modifier = Modifier.clickable { onShift(if (scale == 2) -12 else -1) })
        Text(Ru.monthTitle(month), color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Icon(Icons.Outlined.ChevronRight, "Вперёд", tint = palette.ink, modifier = Modifier.clickable { onShift(if (scale == 2) 12 else 1) })
    }
    var pick by remember { mutableStateOf(false) }
    val account = ledger.accounts.firstOrNull { it.id == accountId }
    Text(account?.name ?: "Все счета", color = palette.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp).clickable { pick = true })
    if (pick) {
        AlertDialog(onDismissRequest = { pick = false }, confirmButton = {}, text = {
            Column {
                Text("Все счета", modifier = Modifier.clickable { onAccount(null); pick = false }.padding(8.dp))
                ledger.accounts.filter { !it.archived }.forEach { item ->
                    Text(item.name, modifier = Modifier.clickable { onAccount(item.id); pick = false }.padding(8.dp))
                }
            }
        })
    }
    Text(if (kind == OperationType.INCOME) "Всего получено: ${Kopecks(total).formatRub()}" else "Всего потрачено: ${Kopecks(total).formatRub()}", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
    Text("среднее: ${Kopecks(total / days).formatRub()} в день", color = palette.muted, fontSize = 13.sp)
    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(160.dp)) {
            val stroke = Stroke(22.dp.toPx(), cap = StrokeCap.Butt)
            if (total == 0L) drawArc(Color(0xFFD9D3C8), 0f, 360f, false, style = stroke)
            else {
                var start = -90f
                byCat.forEachIndexed { index, entry ->
                    val sweep = 360f * entry.value / total
                    drawArc(Color(Hues[index % Hues.size]), start, sweep, false, style = stroke, size = Size(size.width, size.height))
                    start += sweep
                }
            }
        }
    }
    val max = byCat.maxOfOrNull { it.value } ?: 1L
    byCat.forEachIndexed { index, (id, value) ->
        val category = ledger.categories.firstOrNull { it.id == id }
        val pct = if (total == 0L) 0 else value * 100 / total
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(Hues[index % Hues.size])))
            Box(Modifier.padding(horizontal = 8.dp).weight(1f)) {
                Box(Modifier.fillMaxWidth((value.toFloat() / max).coerceIn(0.05f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(Hues[index % Hues.size])))
            }
            Text("${pct}%", color = palette.muted, fontSize = 12.sp)
            Text(category?.name ?: "—", color = palette.ink, modifier = Modifier.padding(start = 6.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Kopecks(value).formatRub(), color = palette.ink, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BudgetPage(ledger: Ledger, month: YearMonth, startDay: Int, onShift: (Long) -> Unit, onLimit: (String, String) -> Unit, onCopy: () -> Unit) {
    val palette = LocalPalette.current
    val range = Periods.budgetMonth(month, startDay)
    val limits = ledger.limits.filter { it.yearMonth == month.toString() && it.limitKopecks > 0 }
    val limited = limits.map { it.categoryId }.toSet()
    val ops = ledger.operations.filter { it.status == OperationStatus.POSTED && it.type == OperationType.EXPENSE && !it.date.isBefore(range.first) && !it.date.isAfter(range.second) }
    val spentLimited = ops.filter { it.categoryId in limited }.sumOf { it.amountKopecks }
    val open = ops.filter { it.categoryId !in limited }.sumOf { it.amountKopecks }
    val cap = limits.sumOf { it.limitKopecks }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Icon(Icons.Outlined.ChevronLeft, null, tint = palette.ink, modifier = Modifier.clickable { onShift(-1) })
        Text(Ru.monthTitle(month), modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold, color = palette.ink)
        Icon(Icons.Outlined.ChevronRight, null, tint = palette.ink, modifier = Modifier.clickable { onShift(1) })
    }
    Text("Бюджет ${Kopecks(cap).formatRub()} · Потрачено ${Kopecks(spentLimited).formatRub()} · Осталось ${Kopecks(cap - spentLimited).formatRub()}", color = palette.ink, modifier = Modifier.padding(top = 8.dp))
    if (open > 0) Text("без лимита: ${Kopecks(open).formatRub()}", color = palette.muted, fontSize = 13.sp)
    val categories = ledger.categories.filter { it.kind == ru.familybudget.core.model.CategoryKind.EXPENSE && !it.archived }
    categories.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { category ->
                val spent = ops.filter { it.categoryId == category.id }.sumOf { it.amountKopecks }
                val limit = limits.firstOrNull { it.categoryId == category.id }?.limitKopecks ?: 0L
                BudgetRing(category.name, category.icon, spent, limit, Modifier.weight(1f)) { raw -> onLimit(category.id, raw) }
            }
            repeat(3 - row.size) { Box(Modifier.weight(1f)) }
        }
    }
    Text("Скопировать с прошлого месяца", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(palette.button).clickable(onClick = onCopy).padding(12.dp))
}

@Composable
private fun BudgetRing(name: String, icon: String, spent: Long, limit: Long, modifier: Modifier, onSet: (String) -> Unit) {
    val palette = LocalPalette.current
    val over = limit > 0 && spent > limit
    val left = limit - spent
    val ratio = if (limit == 0L) 0f else (spent.toFloat() / limit).coerceIn(0f, 1f)
    var edit by remember { mutableStateOf(false) }
    var raw by remember { mutableStateOf(if (limit == 0L) "" else (limit / 100).toString()) }
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFF6E7D4)).clickable { edit = true }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (limit == 0L) "—" else Kopecks(spent).formatRub(), color = Color(0xFFE06A3A), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(if (limit == 0L) "задать" else Kopecks(left).formatRub(), color = if (over) Color(0xFFC62828) else Color(0xFF1E8E4E), fontSize = 11.sp, maxLines = 1)
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(60.dp)) {
                drawArc(Color(0xFF1A1816).copy(alpha = 0.25f), 0f, 360f, false, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
                drawArc(if (over) Color(0xFFC62828) else Color(0xFF2F6BFF), -90f, 360f * ratio, false, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(iconFor(icon), null, tint = Color(0xFF1A1816), modifier = Modifier.size(14.dp))
                Text(if (limit == 0L) "0%" else "${(spent * 100 / limit)}%", color = Color(0xFF1A1816), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        FitLabel(shortCategoryName(name), color = Color(0xFF1A1816))
        Text(if (limit == 0L) "лимит не задан" else Kopecks(limit).formatRub(), color = Color(0xFF1A1816), fontSize = 11.sp, maxLines = 1)
    }
    if (edit) {
        AlertDialog(
            onDismissRequest = { edit = false },
            title = { Text(name) },
            text = { OutlinedTextField(raw, { raw = it.filter { ch -> ch.isDigit() } }, label = { Text("Лимит, ₽") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { onSet(raw); edit = false }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { edit = false }) { Text("Отмена") } },
        )
    }
}
