package ru.familybudget.app.ui

import ru.familybudget.core.balance.purchasePayments
import ru.familybudget.core.balance.spending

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.balance.externalFunding
import ru.familybudget.core.balance.reserveTab
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.period.Periods
import ru.familybudget.core.text.Ru
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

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
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    var scale by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(1) }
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
    Column(Modifier.fillMaxSize().background(palette.page).padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = palette.ink, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 8.dp))
            listOf("Отчёт", "Бюджет").forEachIndexed { index, label ->
                Text(
                    label,
                    color = if (tab == index) palette.buttonInk else palette.ink,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (tab == index) palette.button else palette.card)
                        .clickable { onTab(index) }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        if (tab == 0) ReportPage(ledger, kind, month, startDay, scale, accountId, onScale, onShift, onAccount)
        else Column(Modifier.verticalScroll(rememberScrollState()).padding(8.dp)) { BudgetPage(ledger, kind, month, startDay, onShift, onLimit, onCopy) }
    }
}

internal data class Bucket(
    val key: String,
    val name: String,
    val iconKey: String,
    val colorIdx: Int,
    val groupId: String?,
    val amount: Long,
)

internal fun buildBuckets(ledger: Ledger, ops: List<Operation>, byGroup: Boolean): List<Bucket> {
    val map = LinkedHashMap<String, Bucket>()
    val purchases = ledger.operations.purchasePayments()
    ops.forEach { op ->
        val cat = ledger.categories.firstOrNull { it.id == op.categoryId }
        val grp = if (byGroup) cat?.groupId?.let { gid -> ledger.categoryGroups.firstOrNull { it.id == gid } } else null
        val asset = purchases[op.id]?.let { value -> ledger.accounts.find { it.id == value.accountId } }
        val b = when {
            op.id in purchases && asset?.capitalBucket == ru.familybudget.core.model.CapitalBucket.PROPERTY ->
                Bucket("asset:home", "Недвижимость", "home", 0, null, 0L)
            op.id in purchases -> Bucket("asset:movable", "Движимое имущество", "car", 5, null, 0L)
            grp != null -> Bucket("g:${grp.id}", grp.name, grp.iconKey, grp.colorIdx, grp.id, 0L)
            cat != null -> Bucket("c:${cat.id}", cat.name, cat.iconKey, cat.colorIdx, null, 0L)
            else -> Bucket("none", "—", "star", 0, null, 0L)
        }
        val prev = map[b.key] ?: b
        map[b.key] = prev.copy(amount = prev.amount + op.amountKopecks)
    }
    return map.values.sortedByDescending { it.amount }
}

@Composable
private fun Donut(buckets: List<Bucket>, total: Long, centerText: String) {
    val palette = LocalPalette.current
    val colors = buckets.map { PaletteColors.colorFor(it.colorIdx) }
    val empty = palette.line
    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(160.dp)) {
            val w = 22.dp.toPx()
            val stroke = Stroke(w)
            val tl = Offset(w / 2, w / 2)
            val sz = Size(size.width - w, size.height - w)
            if (total <= 0L) drawArc(empty, 0f, 360f, false, topLeft = tl, size = sz, style = stroke)
            else {
                var start = -90f
                buckets.forEachIndexed { i, b ->
                    val sweep = 360f * b.amount / total
                    drawArc(colors[i], start, (sweep - 1f).coerceAtLeast(0.5f), false, topLeft = tl, size = sz, style = stroke)
                    start += sweep
                }
            }
        }
        Text(centerText, color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 50.dp))
    }
    // подписи крупных долей
    if (total > 0) {
        buckets.filter { it.amount * 100 / total >= 8 }.forEachIndexed { _, b ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(PaletteColors.colorFor(b.colorIdx)))
                Text("  ${b.name} · ${b.amount * 100 / total}%", color = palette.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun BucketList(buckets: List<Bucket>, total: Long, onOpen: (Bucket) -> Unit) {
    val palette = LocalPalette.current
    val max = buckets.maxOfOrNull { it.amount } ?: 1L
    buckets.forEach { b ->
        val pct = if (total == 0L) 0 else b.amount * 100 / total
        val isGroup = b.groupId != null
        Row(
            Modifier.fillMaxWidth().clickable(enabled = isGroup) { onOpen(b) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIconBadge(b.iconKey, b.colorIdx, isGroup = isGroup, size = 36.dp)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(b.name, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (isGroup) Text(" (группа)", color = palette.muted, fontSize = 11.sp)
                }
                Box(Modifier.padding(top = 4.dp).fillMaxWidth((b.amount.toFloat() / max).coerceIn(0.03f, 1f)).height(8.dp)
                    .clip(RoundedCornerShape(4.dp)).background(PaletteColors.colorFor(b.colorIdx)))
            }
            Text("$pct%", color = palette.muted, fontSize = 12.sp)
            Text(Kopecks(b.amount).formatRub(), color = palette.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
            if (isGroup) Icon(Icons.Outlined.ChevronRight, null, tint = palette.muted, modifier = Modifier.size(18.dp))
        }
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
    var drill by remember { mutableStateOf<String?>(null) }
    val range = when (scale) {
        0 -> LocalDate.now() to LocalDate.now()
        2 -> LocalDate.of(month.year, 1, 1) to LocalDate.of(month.year, 12, 31)
        else -> Periods.budgetMonth(month, startDay)
    }
    val purchases = remember(ledger.operations) { ledger.operations.purchasePayments() }
    val allOps = ledger.operations.filter {
        it.status == OperationStatus.POSTED && (it.type == kind || (kind == OperationType.EXPENSE && it.id in purchases)) && !it.externalFunding() && !it.date.isBefore(range.first) && !it.date.isAfter(range.second) &&
            (accountId == null || it.accountId == accountId)
    }
    val drillGroup = ledger.categoryGroups.firstOrNull { it.id == drill }
    val ops = if (drillGroup != null) {
        allOps.filter { op -> ledger.categories.firstOrNull { it.id == op.categoryId }?.groupId == drillGroup.id }
    } else allOps
    val spending = ops.spending(purchases)
    val total = if (kind == OperationType.EXPENSE) spending.total else ops.sumOf { it.amountKopecks }
    val days = java.time.temporal.ChronoUnit.DAYS.between(range.first, range.second) + 1L
    val buckets = buildBuckets(ledger, ops, drillGroup == null)

    WorkspacePanels(primary = {
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0 to "День", 1 to "Месяц", 2 to "Год").forEach { (value, label) ->
            Text(label, color = if (scale == value) palette.buttonInk else palette.ink,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (scale == value) palette.button else palette.card)
                    .clickable { onScale(value) }.padding(horizontal = 10.dp, vertical = 6.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.ChevronLeft, "Назад", tint = palette.ink, modifier = Modifier.clickable { onShift(if (scale == 2) -12 else -1) })
        Text(Ru.monthTitle(month), color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Icon(Icons.Outlined.ChevronRight, "Вперёд", tint = palette.ink, modifier = Modifier.clickable { onShift(if (scale == 2) 12 else 1) })
    }
    var pick by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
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
    if (drillGroup != null) {
        Row(Modifier.padding(top = 12.dp).clickable { drill = null }, verticalAlignment = Alignment.CenterVertically) {
            Text("← Все категории", color = palette.ink, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CategoryIconBadge(drillGroup.iconKey, drillGroup.colorIdx, isGroup = true, size = 36.dp)
            Text(drillGroup.name, color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
        }
    }
    val head = if (drillGroup != null) "Группа: " else if (kind == OperationType.INCOME) "Собственные доходы: " else "Всего потрачено: "
    AutoFitText(
        text = head + Kopecks(total).formatRub(),
        maxFontSize = 22.sp, minFontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp), scrollOverflow = true,
    )
    if (kind == OperationType.EXPENSE) {
        if (spending.property > 0) Text("В том числе имущество · " + Kopecks(spending.property).formatRub(), color = palette.ink)
        Text("В среднем за день без имущества · " + Kopecks(spending.average(days)).formatRub(), color = palette.muted, fontSize = 13.sp)
    } else Text("В среднем за день · " + Kopecks(total / days).formatRub(), color = palette.muted, fontSize = 13.sp)
    if (drillGroup == null) {
        val accountIndex = ledger.accounts.associateBy { it.id }
        val movement = ledger.operations.filter { op ->
            op.date in range.first..range.second && op.reserveTab(accountIndex) == kind &&
                (accountId == null || accountId == op.accountId || accountId == op.toAccountId)
        }.sumOf { it.amountKopecks }
        if (movement > 0) AutoFitText(reserveTitle(kind) + " · " + Kopecks(movement).formatRub() + " (отдельно)",
            color = palette.muted, scrollOverflow = true)
    }
    if (total > 0) Donut(buckets, total, buckets.firstOrNull()?.name ?: "")
    }, secondary = {
        if (LocalSplit.current) Text("По категориям", color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        if (buckets.isEmpty()) Text("Нет операций за этот период", color = palette.muted, modifier = Modifier.padding(12.dp))
        BucketList(buckets, total) { b -> drill = b.groupId }
    })
}

private data class LimitItem(
    val limitKey: String,
    val name: String,
    val iconKey: String,
    val colorIdx: Int,
    val isGroup: Boolean,
    val groupId: String?,
    val spent: Long,
)

@Composable
private fun BudgetPage(
    ledger: Ledger,
    kind: OperationType,
    month: YearMonth,
    startDay: Int,
    onShift: (Long) -> Unit,
    onLimit: (String, String) -> Unit,
    onCopy: () -> Unit,
) {
    val palette = LocalPalette.current
    var drill by remember { mutableStateOf<String?>(null) }
    val ck = if (kind == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val range = Periods.budgetMonth(month, startDay)
    val limits = ledger.limits.filter { it.yearMonth == month.toString() && it.limitKopecks > 0 }
    fun limitOf(key: String) = limits.firstOrNull { it.categoryId == key }?.limitKopecks ?: 0L
    val ops = ledger.operations.filter {
        it.status == OperationStatus.POSTED && it.type == kind && !it.externalFunding() && !it.date.isBefore(range.first) && !it.date.isAfter(range.second)
    }
    val groups = ledger.categoryGroups.filter { it.kind == ck && !it.archived }
    val groupIds = groups.map { it.id }.toSet()
    val cats = ledger.categories.filter { it.kind == ck && !it.archived }
    fun spentCat(id: String) = ops.filter { it.categoryId == id }.sumOf { it.amountKopecks }
    fun spentGroup(gid: String) = ledger.categories.filter { it.kind == ck && it.groupId == gid }.sumOf { spentCat(it.id) }

    val top = groups.map { g -> LimitItem("group:${g.id}", g.name, g.iconKey, g.colorIdx, true, g.id, spentGroup(g.id)) } +
        cats.filter { it.groupId == null || it.groupId !in groupIds }
            .map { c -> LimitItem(c.id, c.name, c.iconKey, c.colorIdx, false, null, spentCat(c.id)) }
    val drillGroup = groups.firstOrNull { it.id == drill }

    val cap = top.sumOf { limitOf(it.limitKey) }
    val spentLimited = top.filter { limitOf(it.limitKey) > 0 }.sumOf { it.spent }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Icon(Icons.Outlined.ChevronLeft, null, tint = palette.ink, modifier = Modifier.clickable { onShift(-1) })
        Text(Ru.monthTitle(month), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = palette.ink)
        Icon(Icons.Outlined.ChevronRight, null, tint = palette.ink, modifier = Modifier.clickable { onShift(1) })
    }
    Text("Бюджет ${Kopecks(cap).formatRub()} · Потрачено ${Kopecks(spentLimited).formatRub()} · Осталось ${Kopecks(cap - spentLimited).formatRub()}", color = palette.ink, modifier = Modifier.padding(top = 8.dp))

    if (drillGroup != null) {
        Text("← Все категории", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).clickable { drill = null })
        val self = LimitItem("group:${drillGroup.id}", drillGroup.name + " (всего)", drillGroup.iconKey, drillGroup.colorIdx, true, null, spentGroup(drillGroup.id))
        LimitRow(self, limitOf(self.limitKey), false, {}, onLimit)
        cats.filter { it.groupId == drillGroup.id }.forEach { c ->
            val item = LimitItem(c.id, c.name, c.iconKey, c.colorIdx, false, null, spentCat(c.id))
            LimitRow(item, limitOf(c.id), false, {}, onLimit)
        }
    } else {
        top.forEach { item ->
            LimitRow(item, limitOf(item.limitKey), item.isGroup, { drill = item.groupId }, onLimit)
        }
    }
    Text("Скопировать с прошлого месяца", color = palette.buttonInk, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(palette.button).clickable(onClick = onCopy).padding(12.dp))
}

@Composable
private fun LimitRow(item: LimitItem, limit: Long, chevron: Boolean, onOpen: () -> Unit, onLimit: (String, String) -> Unit) {
    val palette = LocalPalette.current
    var edit by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var raw by remember(limit) { mutableStateOf(if (limit == 0L) "" else (limit / 100).toString()) }
    val over = limit > 0 && item.spent > limit
    val ratio = if (limit == 0L) 0f else (item.spent.toFloat() / limit).coerceIn(0f, 1f)
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(palette.card)
            .clickable(enabled = chevron, onClick = onOpen).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIconBadge(item.iconKey, item.colorIdx, isGroup = item.isGroup, size = 40.dp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(item.name, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(palette.line)) {
                Box(Modifier.fillMaxWidth(ratio).height(6.dp).background(if (over) palette.negative else PaletteColors.colorFor(item.colorIdx)))
            }
            Text(
                if (limit == 0L) "Потрачено ${Kopecks(item.spent).formatRub()} · лимит не задан"
                else "${Kopecks(item.spent).formatRub()} из ${Kopecks(limit).formatRub()} · " + budgetPercent(item.spent, limit) + "%" +
                    (if (over) "\nПерерасход · " + Kopecks(item.spent - limit).formatRub() else ""),
                color = if (over) palette.negative else palette.muted, fontSize = 12.sp,
            )
        }
        Text(
            if (limit == 0L) "Задать" else "Изменить", color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(palette.page).clickable { edit = true }.padding(horizontal = 8.dp, vertical = 6.dp),
        )
        if (chevron) Icon(Icons.Outlined.ChevronRight, null, tint = palette.muted, modifier = Modifier.size(18.dp))
    }
    if (edit) {
        AlertDialog(
            onDismissRequest = { edit = false },
            title = { Text(item.name) },
            text = { OutlinedTextField(raw, { raw = it.filter { ch -> ch.isDigit() } }, label = { Text("Лимит, ₽") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { onLimit(item.limitKey, raw); edit = false }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { edit = false }) { Text("Отмена") } },
        )
    }
}

internal fun budgetPercent(spent: Long, limit: Long): Long =
    if (limit <= 0L) 0L else Math.round(spent.toDouble() * 100.0 / limit)
