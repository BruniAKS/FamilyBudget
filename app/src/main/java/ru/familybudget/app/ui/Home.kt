package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.OccurrenceStatus
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.computeSpendable
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.text.Ru
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    session: Session,
    private val months: MonthStore,
    private val repository: BudgetRepository,
) : ViewModel() {
    val ledger = session.ledger
    val month = months.month
    fun shift(delta: Long) = months.shift(delta)
    fun confirm(id: String) = viewModelScope.launch { repository.confirmOccurrence(id, null) }
}

@Composable
fun HomeRoute(
    onAdd: () -> Unit,
    onAll: () -> Unit,
    onReview: () -> Unit,
    onEditPlanned: (String) -> Unit,
    onPlanned: () -> Unit,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val vm: HomeViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val month by vm.month.collectAsState()
    HomeScreen(ledger, month, { vm.shift(-1) }, { vm.shift(1) }, onAdd, onAll, onReview, onEditPlanned, onPlanned, onOpen, vm::confirm, onSettings)
}

@Composable
fun MonthDigest(
    ledger: Ledger,
    month: YearMonth,
    onReview: () -> Unit,
    onConfirm: (String) -> Unit,
    onPlanned: () -> Unit,
    onEditPlanned: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val monthOps = ledger.operations.filter { YearMonth.from(it.date) == month && it.status == OperationStatus.POSTED }
    val spent = Kopecks(monthOps.filter { it.type == OperationType.EXPENSE }.sumOf { it.amountKopecks })
    val income = Kopecks(monthOps.filter { it.type == OperationType.INCOME }.sumOf { it.amountKopecks })
    val limitValues = ledger.limits.filter { it.yearMonth == month.toString() && it.limitKopecks > 0 }
    val limitedIds = limitValues.map { it.categoryId }.toSet()
    val spentOnLimits = Kopecks(
        monthOps.filter { it.type == OperationType.EXPENSE && it.categoryId in limitedIds }.sumOf { it.amountKopecks },
    )
    val limit = Kopecks(limitValues.sumOf { it.limitKopecks })
    val plannedById = ledger.planned.associateBy { it.id }
    val pending = ledger.occurrences.filter { occ ->
        occ.status == OccurrenceStatus.PENDING && YearMonth.from(occ.due) == month &&
            plannedById[occ.plannedPaymentId]?.mandatory != false && plannedById[occ.plannedPaymentId] != null
    }
    val pendingSum = Kopecks(pending.sumOf { plannedById[it.plannedPaymentId]?.amountKopecks ?: 0L })
    val hasLimits = limitValues.isNotEmpty()
    val spendable = computeSpendable(limit, if (hasLimits) spentOnLimits else spent, income, pendingSum, hasLimits)
    val review = ledger.operations.count { it.status == OperationStatus.REVIEW }
    val accounts = ledger.accounts.filter { !it.archived }.take(3)
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(palette.card).padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Можно потратить", color = palette.muted, fontSize = 13.sp)
                Text("Настройки", color = palette.ink, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onSettings))
            }
            Text(
                spendable.amount.formatRub(),
                color = if (spendable.amount.isNegative) palette.negative else palette.ink,
                fontSize = 32.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "доходы ${income.formatRub()} · расходы ${spent.formatRub()}",
                color = palette.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (accounts.isNotEmpty()) {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { account ->
                    val balance = Kopecks(Balances.balanceAt(account.id, today, ledger.accounts, ledger.snapshots, ledger.operations))
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(palette.card).padding(10.dp)) {
                        Text(account.name, color = palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(balance.formatRub(), color = palette.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (review > 0) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(palette.amountBg).clickable(onClick = onReview).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("На разбор", color = palette.ink)
                Text(review.toString(), color = palette.ink)
            }
        }
        if (pending.isNotEmpty()) {
            SectionTitle("Обязательные платежи", "Все", onPlanned)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(palette.card).padding(vertical = 4.dp)) {
                pending.sortedBy { it.due }.forEach { occ ->
                    val payment = plannedById[occ.plannedPaymentId] ?: return@forEach
                    val category = ledger.categories.firstOrNull { it.id == payment.categoryId }
                    Row(
                        Modifier.fillMaxWidth().clickable { onEditPlanned(occ.id) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(category?.name ?: "Платёж", color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Ru.dayMonth(occ.due, today), color = palette.muted, fontSize = 12.sp)
                        }
                        Text(Kopecks(payment.amountKopecks).formatRub(), color = palette.ink, fontSize = 14.sp)
                        Text(
                            "Ок",
                            color = palette.buttonInk,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(14.dp)).background(palette.button).clickable { onConfirm(occ.id) }.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    ledger: Ledger,
    month: YearMonth,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onAdd: () -> Unit,
    onAll: () -> Unit,
    onReview: () -> Unit,
    onEditPlanned: (String) -> Unit,
    onPlanned: () -> Unit,
    onOpen: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val monthOps = ledger.operations.filter { YearMonth.from(it.date) == month && it.status == OperationStatus.POSTED }
    val spent = Kopecks(monthOps.filter { it.type == OperationType.EXPENSE }.sumOf { it.amountKopecks })
    val income = Kopecks(monthOps.filter { it.type == OperationType.INCOME }.sumOf { it.amountKopecks })
    val limitValues = ledger.limits.filter { it.yearMonth == month.toString() }
    val limit = Kopecks(limitValues.sumOf { it.limitKopecks })
    val plannedById = ledger.planned.associateBy { it.id }
    val pending = ledger.occurrences.filter { occ ->
        occ.status == OccurrenceStatus.PENDING && YearMonth.from(occ.due) == month &&
            plannedById[occ.plannedPaymentId]?.mandatory != false && plannedById[occ.plannedPaymentId] != null
    }
    val pendingSum = Kopecks(pending.sumOf { plannedById[it.plannedPaymentId]?.amountKopecks ?: 0L })
    val hasLimits = limitValues.any { it.limitKopecks > 0 }
    val spendable = computeSpendable(limit, spent, income, pendingSum, hasLimits)
    val progress = if (hasLimits && limit.value > 0) (spent.value.toFloat() / limit.value).coerceIn(0f, 1f) else 0f
    val review = ledger.operations.count { it.status == OperationStatus.REVIEW }
    val pin = ru.familybudget.app.data.Ids.lastSavedId
    val recent = monthOps.sortedWith(
        compareByDescending<ru.familybudget.core.model.Operation> { it.id == pin }
            .thenByDescending { it.date }
            .thenByDescending { it.id },
    ).take(6)
    Column(Modifier.fillMaxSize().background(palette.page)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
        MonthHeader(month, ledger, onPrev, onNext, onSettings)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(palette.card)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text("Можно потратить до конца месяца", color = palette.muted, fontSize = 13.sp)
            Text(
                spendable.amount.formatRub(),
                color = if (spendable.amount.isNegative) palette.negative else palette.ink,
                fontSize = 40.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.line),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(8.dp)
                        .background(palette.ink),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Потрачено ${spent.formatRub()}", color = palette.muted, fontSize = 12.sp)
                val right = if (spendable.basedOnLimit) "лимит ${limit.formatRub()}" else "по доходам ${income.formatRub()}"
                Text(right, color = palette.muted, fontSize = 12.sp)
            }
            if (pendingSum.value > 0) {
                Text("ещё плановые ${pendingSum.formatRub()}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Доходы", income.formatRub(), palette.incomeBg, Modifier.weight(1f))
            StatCard("Расходы", spent.formatRub(), palette.expenseBg, Modifier.weight(1f))
        }
        if (review > 0) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.amountBg)
                    .clickable(onClick = onReview)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("На разбор", color = palette.ink)
                Text(review.toString(), color = palette.ink)
            }
        }
        if (pending.isNotEmpty()) {
            SectionTitle("Обязательные платежи", "Все", onPlanned)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.card)
                    .padding(vertical = 6.dp),
            ) {
                pending.sortedBy { it.due }.forEach { occ ->
                    val payment = plannedById[occ.plannedPaymentId] ?: return@forEach
                    val category = ledger.categories.firstOrNull { it.id == payment.categoryId }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onEditPlanned(occ.id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryIconBadge(category?.iconKey ?: "star", category?.colorIdx ?: 0, size = 36.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(category?.name ?: "Платёж", color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Ru.dayMonth(occ.due, today), color = palette.muted, fontSize = 12.sp)
                        }
                        Text(Kopecks(payment.amountKopecks).formatRub(), color = palette.ink, fontSize = 14.sp)
                        Text(
                            "Ок",
                            color = palette.buttonInk,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.button)
                                .clickable { onConfirm(occ.id) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        SectionTitle("Последние операции", "Все", onAll)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.card),
        ) {
            if (recent.isEmpty()) {
                Text(
                    "Пока нет операций за ${Ru.monthTitle(month).lowercase()}",
                    color = palette.muted,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                recent.forEach { op -> OperationRow(op, ledger, today) { onOpen(op.id) } }
            }
        }
        Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .height(50.dp)
                .clip(RoundedCornerShape(25.dp))
                .background(palette.button)
                .clickable(onClick = onAdd),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(26.dp).clip(androidx.compose.foundation.shape.CircleShape).background(palette.buttonInk),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, null, tint = palette.button, modifier = Modifier.size(16.dp))
            }
            Text("  Добавить операцию", color = palette.buttonInk, fontSize = 15.sp)
        }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, ledger: Ledger, onPrev: () -> Unit, onNext: () -> Unit, onSettings: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.clickable(onClick = onSettings), verticalAlignment = Alignment.CenterVertically) {
            if (ledger.members.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    ledger.members.take(3).forEach { Initials(it.displayName, it.color) }
                }
            } else {
                Box(
                    Modifier.size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).background(palette.card),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Settings, "Настройки", tint = palette.muted, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(palette.card)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.ChevronLeft, "Предыдущий месяц", tint = palette.ink, modifier = Modifier.clickable(onClick = onPrev))
            Text(Ru.monthTitle(month), color = palette.ink, modifier = Modifier.padding(horizontal = 8.dp))
            Icon(Icons.Outlined.ChevronRight, "Следующий месяц", tint = palette.ink, modifier = Modifier.clickable(onClick = onNext))
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, bg: Color, modifier: Modifier) {
    val palette = LocalPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Text(title, color = palette.ink.copy(alpha = 0.72f), fontSize = 12.sp)
        Text(value, color = palette.ink, fontSize = 20.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun OperationRow(op: ru.familybudget.core.model.Operation, ledger: Ledger, today: LocalDate, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val category = ledger.categories.firstOrNull { it.id == op.categoryId }
    val account = ledger.accounts.firstOrNull { it.id == op.accountId }
    val member = ledger.members.firstOrNull { it.id == op.memberId }
    val title = when (op.type) {
        OperationType.TRANSFER -> "Перевод"
        OperationType.CAPITAL -> "Капитал"
        else -> category?.name ?: op.comment.ifBlank { "Операция" }
    }
    val subtitle = listOfNotNull(
        op.comment.takeIf { it.isNotBlank() && it != title },
        account?.name,
    ).joinToString(" · ")
    val meta = listOfNotNull(
        member?.displayName.takeIf { ledger.members.size > 1 },
        Ru.dayMonth(op.date, today).replaceFirstChar { it.titlecase() },
    ).joinToString(" · ")
    val amount = when (op.type) {
        OperationType.EXPENSE -> Kopecks(-op.amountKopecks).formatRub()
        OperationType.INCOME -> Kopecks(op.amountKopecks).formatRub(withSign = true)
        else -> Kopecks(op.amountKopecks).formatRub()
    }
    val color = if (op.type == OperationType.INCOME) palette.positive else palette.ink
    Row(
        Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIconBadge(
            iconKey = category?.iconKey ?: if (op.type == OperationType.TRANSFER) "swap" else "star",
            colorIdx = category?.colorIdx ?: 0,
            size = 40.dp,
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = palette.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = palette.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(amount, color = color, fontSize = 15.sp)
            Text(meta, color = palette.muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun CalculatorExpressionDisplay(expr: String, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val exprFontSize = when {
        expr.length <= 14 -> 30.sp
        expr.length <= 22 -> 24.sp
        expr.length <= 32 -> 19.sp
        else -> 16.sp
    }
    Text(
        text = expr,
        color = palette.ink,
        fontSize = exprFontSize,
        lineHeight = (exprFontSize.value * 1.15f).sp,
        softWrap = true,
        maxLines = 4,
        overflow = TextOverflow.Clip,
        modifier = modifier,
    )
}

private fun darken(argb: Long): Color {
    val color = Color(argb)
    return Color(color.red * 0.32f, color.green * 0.32f, color.blue * 0.32f)
}
