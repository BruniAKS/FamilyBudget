package ru.familybudget.app.ui

import ru.familybudget.core.balance.purchasePayments
import ru.familybudget.core.balance.spending

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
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
import ru.familybudget.app.data.YandexDisk
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.credit.Credits
import ru.familybudget.core.credit.termKindLabel
import ru.familybudget.core.balance.shareLabel
import ru.familybudget.core.exporting.CsvExport
import ru.familybudget.core.exporting.ExportRow
import ru.familybudget.core.model.CapitalBucket
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.CategoryLimit
import ru.familybudget.core.model.Credit
import ru.familybudget.core.model.termKind
import ru.familybudget.core.model.CreditTermKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.TransferDirection
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.money.parseAmount
import ru.familybudget.core.text.Ru
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import ru.familybudget.core.balance.ownFlow
import ru.familybudget.core.balance.externalFunding
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.abs

@HiltViewModel
class MoneyViewModel @Inject constructor(
    session: Session,
    private val months: MonthStore,
    private val repository: BudgetRepository,
    private val settings: SettingsStore,
    private val yandex: YandexDisk,
) : ViewModel() {
    val ledger = session.ledger
    val month = months.month
    fun shift(delta: Long) = months.shift(delta)
    fun setLimit(categoryId: String, month: YearMonth, raw: String) = viewModelScope.launch {
        repository.setLimit(categoryId, month, parseAmount(raw).value.coerceAtLeast(0))
    }
    fun copyLimits(month: YearMonth) = viewModelScope.launch {
        repository.copyLimits(month.minusMonths(1), month)
    }
    fun confirm(id: String) = viewModelScope.launch { repository.confirmOccurrence(id, null) }
    fun saveSnapshot(date: LocalDate, lines: Map<String, Long>) = viewModelScope.launch {
        repository.saveSnapshot(date, lines, "")
    }
    fun export(context: android.content.Context, ledger: Ledger, month: YearMonth, year: Boolean, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            val from = if (year) LocalDate.of(month.year, 1, 1) else month.atDay(1)
            val to = if (year) LocalDate.of(month.year, 12, 31) else month.atEndOfMonth()
            val name = if (year) "budget_${month.year}.csv" else "budget_$month.csv"
            val csv = renderCsv(ledger, from, to)
            val token = settings.token()
            if (token != null) {
                try {
                    val path = yandex.upload(name, csv.toByteArray(Charsets.UTF_8))
                    onMessage("Файл сохранён на Яндекс Диске: $path")
                    return@launch
                } catch (error: Exception) {
                    onMessage(error.message ?: "Не удалось загрузить на Диск")
                }
            } else {
                onMessage("Яндекс Диск не подключён — откроется окно «Поделиться»")
            }
            shareCsv(context, name, csv)
        }
    }
}

@Composable
fun LimitsPreview() {
    LimitsRouteBody(previewLedger(), java.time.YearMonth.of(2027, 6))
}

@Composable
fun CapitalPreview(
    series: List<Long> = listOf(930_000_000L, 945_000_000L, 952_000_000L, 964_000_000L, 973_039_800L),
    monthDelta: Long = 12_400_000L,
    withCredit: Boolean = false,
) {
    val palette = LocalPalette.current
    val ledger = previewLedger()
    val today = LocalDate.of(2027, 6, 4)
    val accounts = ledger.accounts.filter { !it.archived }
    fun bal(id: String) = Balances.balanceAt(id, today, ledger.accounts, ledger.snapshots, ledger.operations)
    val reserveAccounts = accounts.filter { it.capitalBucket == CapitalBucket.RESERVE }
    val cashAccounts = accounts.filter { it.capitalBucket == CapitalBucket.CASH }
    val propertyAccounts = accounts.filter { it.capitalBucket == CapitalBucket.PROPERTY }
    val creditsTotal = if (withCredit) 85_000_000L else ledger.credits.filter { !it.closed }.sumOf { Credits.outstanding(it, ledger.operations) }

    Column(Modifier.fillMaxSize().background(palette.page).padding(horizontal = 16.dp, vertical = 14.dp)) {
        CapitalContent(
            asOfLabel = Ru.dayMonth(today),
            net = Balances.netWorthWithDebt(today, accounts, ledger.snapshots, ledger.operations, ledger.credits),
            monthDelta = monthDelta,
            yearDelta = monthDelta,
            points = series,
            reserveAccounts = reserveAccounts,
            cashAccounts = cashAccounts,
            propertyAccounts = propertyAccounts,
            creditsTotal = creditsTotal,
            balanceOf = ::bal,
        )
    }
}

@Composable
fun CapitalPreviewLarge(
    netAmountKopecks: Long = 1006744660L,
    monthDeltaKopecks: Long = -3455340L,
    yearDeltaKopecks: Long = -3455340L,
) {
    val palette = LocalPalette.current
    val ledger = previewLedger()
    val today = LocalDate.of(2026, 12, 1)
    val accounts = ledger.accounts.filter { !it.archived }
    fun bal(id: String) = Balances.balanceAt(id, today, ledger.accounts, ledger.snapshots, ledger.operations)
    val reserveAccounts = accounts.filter { it.capitalBucket == CapitalBucket.RESERVE }
    val cashAccounts = accounts.filter { it.capitalBucket == CapitalBucket.CASH }
    val propertyAccounts = accounts.filter { it.capitalBucket == CapitalBucket.PROPERTY }
    val creditsTotal = ledger.credits.filter { !it.closed }.sumOf { Credits.outstanding(it, ledger.operations) }

    Column(Modifier.fillMaxSize().background(palette.page).padding(horizontal = 16.dp, vertical = 14.dp)) {
        CapitalContent(
            asOfLabel = Ru.dayMonth(today),
            net = netAmountKopecks,
            monthDelta = monthDeltaKopecks,
            yearDelta = yearDeltaKopecks,
            points = listOf(
                netAmountKopecks - monthDeltaKopecks * 4,
                netAmountKopecks - monthDeltaKopecks * 3,
                netAmountKopecks - monthDeltaKopecks * 2,
                netAmountKopecks - monthDeltaKopecks,
                netAmountKopecks,
            ),
            reserveAccounts = reserveAccounts,
            cashAccounts = cashAccounts,
            propertyAccounts = propertyAccounts,
            creditsTotal = creditsTotal,
            balanceOf = ::bal,
        )
    }
}

@Composable
fun ReportsPreview() {
    var year by remember { mutableStateOf(false) }
    ReportsColumn(previewLedger(), java.time.YearMonth.of(2027, 6), year, { year = it }, {}, {}, {})
}

@Composable
private fun LimitsRouteBody(ledger: ru.familybudget.app.data.Ledger, month: java.time.YearMonth) {
    val palette = LocalPalette.current
    val categories = ledger.categories.filter { it.kind == ru.familybudget.core.model.CategoryKind.EXPENSE && !it.archived }.take(8)
    val ops = ledger.operations.filter { java.time.YearMonth.from(it.date) == month && it.status == ru.familybudget.core.model.OperationStatus.POSTED && it.type == ru.familybudget.core.model.OperationType.EXPENSE }
    val limits = ledger.limits.filter { it.yearMonth == month.toString() }
    val totals = limitRollup(ops, limits)
    val totalSpent = totals.spentLimited
    val totalLimit = totals.limit
    Column(Modifier.fillMaxSize().background(palette.page)) {
        TitleMonth("Лимиты", month, {}, {})
        Column(Modifier.padding(horizontal = 16.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(palette.card).padding(14.dp, 12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Всего по лимитам", color = palette.muted, fontSize = 13.sp)
                    val pct = if (totalLimit == 0L) 0 else (totalSpent * 100 / totalLimit).toInt()
                    Text("$pct%", color = palette.ink, fontSize = 13.sp)
                }
                Text(
                    "${Kopecks(totalSpent).formatRub().removeSuffix(" ₽")} из ${Kopecks(totalLimit).formatRub()}",
                    color = palette.ink,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (totals.spentOpen > 0) {
                    Text("без лимита ${Kopecks(totals.spentOpen).formatRub()}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
                val overTotal = totalLimit > 0 && totalSpent > totalLimit
                LinearProgressIndicator(
                    progress = { if (totalLimit == 0L) 0f else (totalSpent.toFloat() / totalLimit).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = if (overTotal) palette.negative else palette.ink,
                    trackColor = palette.line,
                )
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        val cols = if (maxWidth < 360.dp) 3 else 4
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories, key = { it.id }) { category ->
                val spent = ops.filter { it.categoryId == category.id }.sumOf { it.amountKopecks }
                val limit = limits.firstOrNull { it.categoryId == category.id }?.limitKopecks ?: 0L
                LimitCard(category.name, category.iconKey, category.colorIdx, spent, limit) {}
            }
        }
        }
    }
}

@Composable
fun LimitsRoute(onAccounts: () -> Unit) {
    val vm: MoneyViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val month by vm.month.collectAsState()
    var edit by remember { mutableStateOf<String?>(null) }
    var raw by remember { mutableStateOf("") }
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().background(palette.page)) {
        TitleMonth("Лимиты", month, { vm.shift(-1) }, { vm.shift(1) })
        val categories = ledger.categories.filter { it.kind == CategoryKind.EXPENSE && !it.archived }
        val ops = ledger.operations.filter { YearMonth.from(it.date) == month && it.status == OperationStatus.POSTED && it.type == OperationType.EXPENSE }
        val limits = ledger.limits.filter { it.yearMonth == month.toString() }
        val totals = limitRollup(ops, limits)
        val totalSpent = totals.spentLimited
        val totalLimit = totals.limit
        Column(Modifier.padding(horizontal = 16.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(palette.card).padding(16.dp)) {
                Text("Всего по лимитам", color = palette.muted, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text("${Kopecks(totalSpent).formatRub()} из ${Kopecks(totalLimit).formatRub()}", color = palette.ink, fontSize = 18.sp)
                    val pct = if (totalLimit == 0L) 0 else (totalSpent * 100 / totalLimit).toInt()
                    val overTotal = totalLimit > 0 && totalSpent > totalLimit
                    Text("$pct%", color = if (overTotal) palette.negative else palette.ink, fontWeight = FontWeight.Bold)
                }
                if (totals.spentOpen > 0) {
                    Text("без лимита ${Kopecks(totals.spentOpen).formatRub()}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
                val overTotal = totalLimit > 0 && totalSpent > totalLimit
                LinearProgressIndicator(
                    progress = { if (totalLimit == 0L) 0f else (totalSpent.toFloat() / totalLimit).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp).clip(RoundedCornerShape(8.dp)),
                    color = if (overTotal) palette.negative else palette.ink,
                    trackColor = palette.line,
                )
            }
            Text(
                "Скопировать с прошлого месяца",
                color = palette.ink,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(palette.card).clickable { vm.copyLimits(month) }.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        val cols = if (maxWidth < 360.dp) 3 else 4
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories, key = { it.id }) { category ->
                val spent = ops.filter { it.categoryId == category.id }.sumOf { it.amountKopecks }
                val limit = limits.firstOrNull { it.categoryId == category.id }?.limitKopecks ?: 0L
                LimitCard(category.name, category.iconKey, category.colorIdx, spent, limit) {
                    val current = limits.firstOrNull { it.categoryId == category.id }?.limitKopecks ?: 0L
                    raw = if (current == 0L) "" else (current / 100).toString()
                    edit = category.id
                }
            }
        }
        }
    }
    if (edit != null) {
        FullScreenEditDialog(
            title = ledger.categories.firstOrNull { it.id == edit }?.name ?: "Лимит",
            onDismiss = { edit = null },
            onSave = { vm.setLimit(edit!!, month, raw); edit = null },
        ) {
            OutlinedTextField(
                value = raw,
                onValueChange = { raw = it.filter { ch -> ch.isDigit() } },
                label = { Text("Лимит, ₽") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LimitCard(name: String, iconKey: String, colorIdx: Int, spent: Long, limit: Long, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val accent = PaletteColors.colorFor(colorIdx)
    val bg = accent.copy(alpha = if (palette.dark) 0.22f else 0.15f)
    val tileInk = if (palette.dark) palette.ink else Color(0xFF1A1816)
    val ratio = if (limit == 0L) 0f else spent.toFloat() / limit
    val over = limit > 0 && spent > limit
    val pct = if (limit == 0L) 0 else (spent * 100 / limit).toInt()
    val amount = when {
        limit == 0L -> "задать"
        over -> "сверх ${Kopecks(spent - limit).formatRub()}"
        else -> Kopecks(spent).formatRub()
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Ring(ratio.coerceIn(0f, 1f), if (over) palette.negative else accent)
            Text("$pct%", color = if (over) palette.negative else tileInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        FitLabel(shortCategoryName(name), color = tileInk, modifier = Modifier.padding(top = 2.dp))
        Text(
            amount,
            color = if (over) palette.negative else tileInk,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TermBadge(credit: Credit) {
    val palette = LocalPalette.current
    val short = credit.termKind == CreditTermKind.SHORT_TERM
    val tint = if (short) palette.positive else palette.muted
    Text(
        if (short) "Краткосрочный (≤12 мес)" else "Долгосрочный (>12 мес)",
        color = tint,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(8.dp)).background(tint.copy(alpha = 0.14f)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun ObligationsBlock(ledger: Ledger, month: YearMonth, onCredit: (String?) -> Unit) {
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val asOf = if (month == YearMonth.from(today) && today.dayOfMonth < month.lengthOfMonth()) today else month.atEndOfMonth()
    val active = ledger.credits.filter { !it.closed && !it.startDate.isAfter(asOf) }
    val debt = Credits.totalOutstanding(ledger.credits, ledger.operations, asOf)
    val from = month.atDay(1)
    val paid = Credits.paidInPeriod(null, ledger.operations, from, asOf)
    val interest = Credits.interestInPeriod(null, ledger.operations, from, asOf)
    val penalties = Credits.penaltiesInPeriod(null, ledger.operations, from, asOf)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(palette.card).padding(16.dp)) {
        var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 6.dp)) {
            Text(if (expanded) "Обязательства  ▴" else "Обязательства  ▾", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(Kopecks(debt).formatRub(), color = palette.negative, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        if (!expanded) return@Column
        val events = ledger.operations.filter { it.date in from..asOf && it.status == OperationStatus.POSTED }
        val earned = events.filter { it.type == OperationType.INCOME }.sumOf { it.ownFlow() }
        val spending = events.spending(ledger.operations.purchasePayments())
        val free = earned - spending.total
        val borrowed = events.filter { it.externalFunding() && (it.creditId != null || it.categoryId == ru.familybudget.core.category.Taxonomy.CREDIT_INCOME) }.sumOf { it.amountKopecks }
        val reserve = events.filter { op ->
            op.categoryId == ru.familybudget.core.category.Taxonomy.INVEST_WITHDRAW ||
                (op.type == OperationType.TRANSFER && ledger.accounts.any { it.id == op.accountId && it.capitalBucket == CapitalBucket.RESERVE } &&
                    ledger.accounts.any { it.id == op.toAccountId && it.capitalBucket == CapitalBucket.CASH })
        }.sumOf { it.amountKopecks }
        val load = if (earned <= 0) "Нет данных" else paid.toBigDecimal().movePointRight(2)
            .divide(earned.toBigDecimal(), 1, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',') + "%"
        Text("Свои доходы · " + Kopecks(earned).formatRub(), color = palette.ink)
        AutoFitText("Всего потрачено · " + Kopecks(spending.total).formatRub(), maxFontSize = 16.sp, minFontSize = 12.sp, scrollOverflow = true)
        if (spending.property > 0) Text("В том числе имущество · " + Kopecks(spending.property).formatRub(), color = palette.muted)
        Text("От доходов осталось · " + Kopecks(free).formatRub(), color = palette.ink)
        Text("Из резерва · " + Kopecks(reserve).formatRub(), color = palette.muted)
        Text("Получено в кредит · " + Kopecks(borrowed).formatRub(), color = palette.muted)
        Text("Платежи / свои доходы · $load", color = palette.ink)
        if (events.any { it.externalFunding() && it.creditId == null && it.linkedOperationId == null })
            Text("Проверьте старые поступления без связи с кредитом или резервом в разделе «Доходы».", color = palette.negative)
        Text(
            "Платежи по кредитам за месяц: ${Kopecks(paid).formatRub()} (проценты ${Kopecks(interest).formatRub()})" +
                if (penalties > 0) ", пени ${Kopecks(penalties).formatRub()}" else "",
            color = palette.muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        active.forEach { credit ->
            val left = Credits.outstanding(credit, ledger.operations, asOf)
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clickable { onCredit(credit.id) },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(credit.name, color = palette.ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("платёж ${Kopecks(credit.paymentKopecks).formatRub()} · ${credit.paymentDay} числа", color = palette.muted, fontSize = 12.sp)
                    TermBadge(credit)
                }
                Text(Kopecks(left).formatRub(), color = palette.negative, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            "Добавить кредит",
            color = palette.buttonInk,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(palette.button).clickable { onCredit(null) }.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Ring(progress: Float, color: Color) {
    Canvas(Modifier.size(42.dp)) {
        val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
        drawArc(Color(0xFF1A1816).copy(alpha = 0.28f), 0f, 360f, false, style = stroke, size = Size(size.width, size.height))
        drawArc(color, -90f, 360f * progress, false, style = stroke)
    }
}

@Composable
fun CapitalRoute(onAccounts: () -> Unit, onCredit: (String?) -> Unit = {}) {
    val vm: MoneyViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val month by vm.month.collectAsState()
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val asOf = if (month == YearMonth.from(today) && today.dayOfMonth < month.lengthOfMonth()) today else month.atEndOfMonth()
    val accounts = ledger.accounts.filter { !it.archived }
    fun balance(id: String, date: LocalDate) = Balances.balanceAt(id, date, ledger.accounts, ledger.snapshots, ledger.operations)
    val modes = listOf("Активы", "Долги", "Чистый капитал")
    var mode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    fun metric(date: LocalDate): Long = when (mode) {
        0 -> Balances.netWorth(date, accounts, ledger.snapshots, ledger.operations)
        1 -> Credits.totalOutstanding(ledger.credits, ledger.operations, date)
        else -> Balances.netWorthWithDebt(date, accounts, ledger.snapshots, ledger.operations, ledger.credits)
    }
    val net = metric(asOf)
    val prev = metric(month.atDay(1).minusDays(1))
    val start = metric(asOf.withDayOfYear(1).minusDays(1))
    val points = Balances.netWorthSeries(month.atDay(1), asOf, accounts, ledger.snapshots, ledger.operations, ::metric)
    var snapshot by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val staleProperty = accounts.any {
        it.group == CapitalGroup.PROPERTY && it.valuationDate != null && ChronoUnit.DAYS.between(it.valuationDate, today) >= 90
    }
    val reserveAccounts = accounts.filter { it.capitalBucket == CapitalBucket.RESERVE }
    val cashAccounts = accounts.filter { it.capitalBucket == CapitalBucket.CASH }
    val propertyAccounts = accounts.filter { it.capitalBucket == CapitalBucket.PROPERTY }
    val creditsTotal = Credits.totalOutstanding(ledger.credits, ledger.operations, asOf)

    WorkspacePanels(primary = {
        if (LocalSplit.current) Text("Капитал", color = LocalPalette.current.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        TitleMonth(if (LocalSplit.current) "" else "Капитал", month, { vm.shift(-1) }, { vm.shift(1) })
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            modes.forEachIndexed { index, label ->
                TextButton(onClick = { mode = index }) { Text(if (mode == index) "✓ $label" else label) }
            }
        }
        CapitalContent(
            metricLabel = modes[mode],
            movableAccounts = accounts.filter { it.capitalBucket == CapitalBucket.MOVABLE },
            asOfLabel = Ru.dayMonth(asOf),
            net = net,
            monthDelta = net - prev,
            yearDelta = net - start,
            points = points,
            reserveAccounts = reserveAccounts,
            cashAccounts = cashAccounts,
            propertyAccounts = propertyAccounts,
            creditsTotal = creditsTotal,
            balanceOf = { balance(it, asOf) },
            onEdit = onAccounts,
            staleProperty = staleProperty,
        )
        Spacer(Modifier.height(8.dp))
    }, secondary = {
        ObligationsBlock(ledger, month, onCredit)
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.incomeBg)
                .clickable {
                    draft = accounts.associate { it.id to ru.familybudget.core.money.editableAmount(balance(it.id, asOf)) }
                    snapshot = true
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Зафиксировать остатки", color = palette.positive, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
            Text(Ru.dayMonthYear(asOf), color = palette.positive, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
        }
        Spacer(Modifier.height(96.dp))
    })
    if (snapshot) {
        FullScreenEditDialog(
            title = "Остатки на ${Ru.dayMonthYear(asOf)}",
            canSave = draft.isNotEmpty() && draft.values.all { exactAmount(it) != null },
            onDismiss = { snapshot = false },
            onSave = {
                vm.saveSnapshot(asOf, draft.mapValues { parseAmount(it.value).value })
                snapshot = false
            },
        ) {
            accounts.forEach { account ->
                OutlinedTextField(
                    draft[account.id].orEmpty(),
                    { value -> draft = draft + (account.id to value) },
                    label = { Text(account.name) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CapitalContent(
    asOfLabel: String,
    net: Long,
    monthDelta: Long,
    yearDelta: Long,
    points: List<Long>,
    reserveAccounts: List<ru.familybudget.core.model.Account>,
    cashAccounts: List<ru.familybudget.core.model.Account>,
    propertyAccounts: List<ru.familybudget.core.model.Account>,
    creditsTotal: Long,
    balanceOf: (String) -> Long,
    onEdit: () -> Unit = {},
    staleProperty: Boolean = false,
    metricLabel: String = "Чистый капитал",
    movableAccounts: List<ru.familybudget.core.model.Account> = emptyList(),
) {
    val palette = LocalPalette.current
    val reserveTotal = reserveAccounts.sumOf { balanceOf(it.id) }
    val cashTotal = cashAccounts.sumOf { balanceOf(it.id) }
    val propertyTotal = propertyAccounts.sumOf { balanceOf(it.id) }
    val movableTotal = movableAccounts.sumOf { balanceOf(it.id) }
    val positiveTotal = (movableTotal.coerceAtLeast(0) + reserveTotal.coerceAtLeast(0) + cashTotal.coerceAtLeast(0) + propertyTotal.coerceAtLeast(0))

    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(palette.capitalBg).padding(top = 18.dp, bottom = 8.dp)) {
            Column(Modifier.padding(horizontal = 18.dp)) {
                Text("$metricLabel · на $asOfLabel", color = palette.ink.copy(alpha = 0.7f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                AutoFitText(
                    text = Kopecks(net).formatRub(),
                    color = palette.ink,
                    maxFontSize = 38.sp,
                    minFontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                )
                val deltaColor = if ((monthDelta >= 0) != (metricLabel == "Долги")) palette.positive else palette.negative
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "${Kopecks(monthDelta).formatRub(withSign = true)} за месяц",
                        color = deltaColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(deltaColor.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Text(
                        "${Kopecks(yearDelta).formatRub(withSign = true)} с января",
                        color = palette.ink.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
            if (points.isNotEmpty()) {
                Sparkline(points, palette.ink, Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp))
            }
        }
        if (staleProperty) {
            Text(
                "Пора обновить оценку нежилого помещения — раз в квартал.",
                color = palette.expenseFg,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        CapitalStructureSection(
            reserveTotal = reserveTotal,
            cashTotal = cashTotal,
            propertyTotal = propertyTotal,
            movableTotal = movableTotal,
            creditsTotal = creditsTotal,
            positiveTotal = positiveTotal,
        )
        CapitalBucketCard("Резервный фонд", reserveTotal, reserveAccounts, palette.capitalBg, balanceOf, onEdit)
        CapitalBucketCard("Денежные средства", cashTotal, cashAccounts, palette.card, balanceOf, onEdit)
        if (movableAccounts.isNotEmpty()) CapitalBucketCard("Движимое имущество", movableTotal, movableAccounts, palette.card, balanceOf, onEdit)
        if (propertyAccounts.isNotEmpty()) {
            CapitalBucketCard("Недвижимость", propertyTotal, propertyAccounts, palette.card, balanceOf, onEdit)
        }
    }
}

@Composable
private fun CapitalStructureSection(
    reserveTotal: Long,
    cashTotal: Long,
    propertyTotal: Long,
    movableTotal: Long,
    creditsTotal: Long,
    positiveTotal: Long,
) {
    val palette = LocalPalette.current
    fun portion(value: Long) = when {
        value < 0 -> "Отрицательный остаток"
        positiveTotal <= 0 -> "Нет положительных активов"
        else -> shareLabel(value, positiveTotal) + " активов"
    }
    SectionTitle("Структура капитала")
    val barItems = listOf(
        PaletteColors.colorFor(4) to reserveTotal,
        PaletteColors.colorFor(2) to cashTotal,
        PaletteColors.colorFor(0) to propertyTotal,
        PaletteColors.colorFor(5) to movableTotal,
    ).filter { it.second > 0L }
    if (barItems.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            barItems.forEach { (color, sum) ->
                Box(Modifier.weight(sum.coerceAtLeast(1L).toFloat()).fillMaxSize().clip(RoundedCornerShape(7.dp)).background(color))
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        StructureRow("Резервный фонд", "safe", 4, reserveTotal, portion(reserveTotal))
        StructureRow("Денежные средства", "wallet", 2, cashTotal, portion(cashTotal))
        StructureRow("Движимое имущество", "car", 5, movableTotal, portion(movableTotal))
        StructureRow("Недвижимость", "building", 0, propertyTotal, portion(propertyTotal))
        StructureRow(
            title = "Кредиты",
            iconKey = "percent",
            colorIdx = 7,
            amount = -creditsTotal,
            subtitle = if (creditsTotal > 0L) "обязательства" else "нет задолженности",
            amountColor = if (creditsTotal > 0L) palette.negative else palette.muted,
        )
    }
}

@Composable
private fun StructureRow(
    title: String,
    iconKey: String,
    colorIdx: Int,
    amount: Long,
    subtitle: String,
    amountColor: Color? = null,
) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIconBadge(iconKey, colorIdx, size = 36.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            AutoFitText(
                text = title,
                modifier = Modifier.fillMaxWidth(),
                color = palette.ink,
                maxFontSize = 14.sp,
                minFontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(subtitle, color = palette.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AutoFitText(
            text = Kopecks(amount).formatRub(),
            color = amountColor ?: palette.ink,
            maxFontSize = 14.sp,
            minFontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun CapitalBucketCard(
    title: String,
    total: Long,
    accounts: List<ru.familybudget.core.model.Account>,
    cardBg: Color,
    balanceOf: (String) -> Long,
    onEdit: () -> Unit,
) {
    val palette = LocalPalette.current
    SectionTitle(title, "Изменить", onEdit)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cardBg).padding(16.dp)) {
        AutoFitText(
            text = Kopecks(total).formatRub(),
            color = palette.ink,
            maxFontSize = 24.sp,
            minFontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
        if (accounts.isEmpty()) {
            Text("Нет счетов в этом разделе", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            accounts.forEach { account ->
                val bal = balanceOf(account.id)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryIconBadge(account.iconKey, account.colorIdx, size = 30.dp)
                    AutoFitText(
                        text = account.name,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        color = palette.ink,
                        maxFontSize = 14.sp,
                        minFontSize = 10.sp,
                        maxLines = 1,
                    )
                    AutoFitText(
                        text = Kopecks(bal).formatRub(),
                        color = palette.ink,
                        maxFontSize = 14.sp,
                        minFontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TitleMonth(title: String, month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (title == "Лимиты" || title == "Капитал") {
            AutoFitText(
                title,
                modifier = Modifier.weight(1f),
                color = palette.ink,
                maxFontSize = 24.sp,
                minFontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        } else Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ChevronLeft, null, tint = palette.ink, modifier = Modifier.clickable(onClick = onPrev))
            Text(if (title.toIntOrNull() != null) title else Ru.monthTitle(month), color = palette.ink, modifier = Modifier.padding(horizontal = 4.dp))
            Icon(Icons.Outlined.ChevronRight, null, tint = palette.ink, modifier = Modifier.clickable(onClick = onNext))
        }
    }
}

@Composable
private fun Sparkline(points: List<Long>, color: Color, modifier: Modifier) {
    if (points.isEmpty()) return
    Canvas(modifier) {
        val min = points.min()
        val max = points.max()
        val span = (max - min).coerceAtLeast(1L)
        fun yOf(value: Long): Float {
            val pad = size.height * 0.16f
            if (max == min) return size.height * 0.55f
            val t = (value - min).toFloat() / span
            return size.height - pad - t * (size.height - pad * 2)
        }
        val coords = points.mapIndexed { index, value ->
            val x = if (points.size == 1) size.width / 2f else index * size.width / (points.size - 1)
            Offset(x, yOf(value))
        }
        val grid = color.copy(alpha = 0.16f)
        listOf(0.22f, 0.55f, 0.84f).forEach { fraction ->
            val y = size.height * fraction
            val dash = 5.dp.toPx()
            val gap = 5.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(grid, Offset(x, y), Offset((x + dash).coerceAtMost(size.width), y), strokeWidth = 1.dp.toPx())
                x += dash + gap
            }
        }
        if (coords.size == 1) {
            drawLine(color, Offset(0f, coords[0].y), Offset(size.width, coords[0].y), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        } else {
            val fill = Path().apply {
                moveTo(coords.first().x, size.height)
                coords.forEach { lineTo(it.x, it.y) }
                lineTo(coords.last().x, size.height)
                close()
            }
            drawPath(fill, color.copy(alpha = 0.14f))
            for (i in 0 until coords.lastIndex) {
                drawLine(color, coords[i], coords[i + 1], strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        coords.forEachIndexed { index, point ->
            val radius = if (index == coords.lastIndex) 5.dp.toPx() else 3.dp.toPx()
            drawCircle(color, radius, point)
        }
    }
}

@Composable
fun ReportsRoute(
    onImport: () -> Unit,
    onMessage: (String) -> Unit,
    onReview: () -> Unit = {},
    onPlanned: () -> Unit = {},
    onEditPlanned: (String) -> Unit = {},
    onSettings: () -> Unit = {},
) {
    val vm: MoneyViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val month by vm.month.collectAsState()
    val context = LocalContext.current
    var year by remember { mutableStateOf(false) }
    ReportsColumn(
        ledger, month, year, { year = it }, { vm.shift(it) },
        { vm.export(context, ledger, month, year, onMessage) }, onImport,
        onReview, vm::confirm, onPlanned, onEditPlanned, onSettings,
    )
}

@Composable
private fun ReportsColumn(
    ledger: Ledger,
    month: YearMonth,
    year: Boolean,
    onYear: (Boolean) -> Unit,
    onShift: (Long) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onReview: () -> Unit = {},
    onConfirm: (String) -> Unit = {},
    onPlanned: () -> Unit = {},
    onEditPlanned: (String) -> Unit = {},
    onSettings: () -> Unit = {},
) {
    val palette = LocalPalette.current
    val from = if (year) YearMonth.of(month.year, 1) else month
    val to = if (year) YearMonth.of(month.year, 12) else month
    val ops = ledger.operations.filter {
        val m = YearMonth.from(it.date)
        !m.isBefore(from) && !m.isAfter(to) && it.status == OperationStatus.POSTED && it.type == OperationType.EXPENSE
    }
    val byCat = ops.groupBy { it.categoryId }.mapValues { it.value.sumOf { op -> op.amountKopecks } }.filter { it.value > 0 }
    val total = byCat.values.sum()
    val ranked = byCat.entries.sortedByDescending { it.value }
    val prevFrom = from.minusMonths(if (year) 12 else 1)
    val prevTo = to.minusMonths(if (year) 12 else 1)
    val prevOps = ledger.operations.filter {
        val m = YearMonth.from(it.date)
        !m.isBefore(prevFrom) && !m.isAfter(prevTo) && it.status == OperationStatus.POSTED && it.type == OperationType.EXPENSE
    }.groupBy { it.categoryId }.mapValues { it.value.sumOf { op -> op.amountKopecks } }
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Отчёты", color = palette.ink, fontSize = 28.sp, modifier = Modifier.weight(1f))
            Row(Modifier.clip(RoundedCornerShape(16.dp)).background(palette.card).padding(4.dp)) {
                listOf(false to "Месяц", true to "Год").forEach { (value, label) ->
                    Text(
                        label,
                        color = if (year == value) palette.buttonInk else palette.muted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (year == value) palette.button else Color.Transparent)
                            .clickable { onYear(value) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 13.sp,
                    )
                }
            }
        }
        TitleMonth(if (year) month.year.toString() else Ru.monthTitle(month), month, { onShift(if (year) -12L else -1L) }, { onShift(if (year) 12L else 1L) })
        MonthDigest(ledger, month, onReview, onConfirm, onPlanned, onEditPlanned, onSettings)
        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            Donut(ranked.map { it.key to it.value })
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Kopecks(total).formatRub(), color = palette.ink, fontSize = 22.sp)
                Text("расходы", color = palette.muted, fontSize = 12.sp)
            }
        }
        ranked.forEachIndexed { index, (id, value) ->
            val category = ledger.categories.firstOrNull { it.id == id }
            val pct = if (total == 0L) 0 else value * 100 / total
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(reportHue(index)))
                Text(category?.name ?: "Без категории", modifier = Modifier.weight(1f).padding(horizontal = 8.dp), color = palette.ink)
                Text("$pct%", color = palette.muted)
            }
        }
        SectionTitle(if (year) "${month.year} и ${month.year - 1}" else "${Ru.MONTHS_NOM[month.monthValue - 1]} и ${Ru.MONTHS_NOM[month.minusMonths(1).monthValue - 1]}")
        val keys = (byCat.keys + prevOps.keys).distinct()
        val maxBar = (byCat.values + prevOps.values).maxOrNull()?.coerceAtLeast(1L) ?: 1L
        keys.sortedByDescending { byCat[it] ?: 0L }.take(6).forEach { id ->
            val category = ledger.categories.firstOrNull { it.id == id }
            val now = byCat[id] ?: 0L
            val was = prevOps[id] ?: 0L
            val delta = now - was
            val tint = reportHue(ranked.indexOfFirst { it.key == id }.let { if (it < 0) 0 else it })
            Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(category?.name ?: "—", modifier = Modifier.width(80.dp), color = palette.ink, fontSize = 12.sp, maxLines = 1)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.fillMaxWidth((now.toFloat() / maxBar).coerceIn(0.04f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(tint))
                    Box(Modifier.fillMaxWidth((was.toFloat() / maxBar).coerceIn(0.04f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(tint.copy(alpha = 0.45f)))
                }
                Text(
                    Kopecks(delta).formatRub(withSign = true).removeSuffix(" ₽"),
                    color = if (delta > 0) palette.negative else palette.positive,
                    fontSize = 12.sp,
                    modifier = Modifier.width(64.dp),
                    textAlign = TextAlign.End,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Экспорт CSV на Яндекс Диск") { onExport() }
        Spacer(Modifier.height(8.dp))
        SoftButton("Импорт выписки") { onImport() }
        Text(
            "Экспорт — вручную, по итогам месяца. Если Диск не подключён, файл уйдёт через меню «Поделиться».",
            color = palette.muted,
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }
}

private val ReportHues = listOf(
    0xFF2F6BFF,
    0xFFFF8A1E,
    0xFF21A35A,
    0xFFE23D8C,
    0xFFE6C200,
    0xFF14B8C4,
    0xFF7A4DFF,
    0xFFE23B3B,
)

private fun reportHue(index: Int) = Color(ReportHues[index % ReportHues.size])

@Composable
private fun Donut(parts: List<Pair<String?, Long>>) {
    val total = parts.sumOf { it.second }
    Canvas(Modifier.size(210.dp)) {
        val stroke = Stroke(width = 28.dp.toPx(), cap = StrokeCap.Butt)
        if (total == 0L) {
            drawArc(Color(0xFFD9D3C8), 0f, 360f, false, style = stroke)
            return@Canvas
        }
        var start = -90f
        parts.forEachIndexed { index, (_, value) ->
            val sweep = 360f * value / total
            drawArc(reportHue(index), start, sweep.coerceAtLeast(1f), false, style = stroke)
            start += sweep
        }
    }
}

private data class LimitRollup(val spentLimited: Long, val limit: Long, val spentOpen: Long)

private fun limitRollup(ops: List<Operation>, limits: List<CategoryLimit>): LimitRollup {
    val capped = limits.filter { it.limitKopecks > 0 }.map { it.categoryId }.toSet()
    return LimitRollup(
        spentLimited = ops.filter { it.categoryId in capped }.sumOf { it.amountKopecks },
        limit = limits.filter { it.limitKopecks > 0 }.sumOf { it.limitKopecks },
        spentOpen = ops.filter { it.categoryId !in capped }.sumOf { it.amountKopecks },
    )
}

@Composable

private fun groupTitle(group: CapitalGroup) = when (group) {
    CapitalGroup.RESERVE -> "Резервный фонд"
    CapitalGroup.INVESTMENTS -> "Инвестиции"
    CapitalGroup.ACCOUNTS -> "Счета и карты"
    CapitalGroup.CASH -> "Наличные и валюта"
    CapitalGroup.PROPERTY -> "Недвижимость"
}

private fun groupColor(group: CapitalGroup) = when (group) {
    CapitalGroup.RESERVE -> Color(0xFF6BC49A)
    CapitalGroup.INVESTMENTS -> Color(0xFFA090E8)
    CapitalGroup.ACCOUNTS -> Color(0xFF6AADDC)
    CapitalGroup.CASH -> Color(0xFFE8C45A)
    CapitalGroup.PROPERTY -> Color(0xFFE8A080)
}

private fun groupIcon(group: CapitalGroup) = when (group) {
    CapitalGroup.RESERVE -> "reserve"
    CapitalGroup.INVESTMENTS -> "invest"
    CapitalGroup.ACCOUNTS -> "accounts"
    CapitalGroup.CASH -> "cash"
    CapitalGroup.PROPERTY -> "property"
}

private fun renderCsv(ledger: Ledger, from: LocalDate, to: LocalDate): String {
    val rows = ledger.operations.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.map { op ->
        val signed = when (op.type) {
            OperationType.EXPENSE -> -op.amountKopecks
            OperationType.INCOME -> op.amountKopecks
            OperationType.TRANSFER -> -op.amountKopecks
            OperationType.CAPITAL -> if (op.direction == TransferDirection.IN) op.amountKopecks else -op.amountKopecks
        }
        ExportRow(
            op.date,
            op.type,
            signed,
            "RUB",
            ledger.categories.firstOrNull { it.id == op.categoryId }?.name.orEmpty(),
            ledger.accounts.firstOrNull { it.id == op.accountId }?.name.orEmpty(),
            ledger.accounts.firstOrNull { it.id == op.toAccountId }?.name.orEmpty(),
            ledger.members.firstOrNull { it.id == op.memberId }?.displayName.orEmpty(),
            op.comment,
            CsvExport.statusName(op.status.name.lowercase()),
            CsvExport.sourceName(op.source.name.lowercase()),
        )
    }
    return CsvExport.render(rows)
}

private fun shareCsv(context: android.content.Context, name: String, csv: String) {
    val dir = File(context.cacheDir, "export").apply { mkdirs() }
    val file = File(dir, name)
    file.writeText(csv)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, name)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Экспорт CSV"))
}
