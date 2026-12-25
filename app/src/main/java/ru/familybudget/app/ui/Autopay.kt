package ru.familybudget.app.ui

import ru.familybudget.core.money.editableAmount
import ru.familybudget.core.money.positiveAmountOrNull

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Frequency
import ru.familybudget.core.model.PlannedPayment
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

private val dayNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@HiltViewModel
class AutopayViewModel @Inject constructor(
    session: Session,
    private val repository: BudgetRepository,
) : ViewModel() {
    val ledger = session.ledger
    fun save(payment: PlannedPayment, onDone: () -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        if (!repository.savePlanned(payment)) {
            onError("Проверьте счёт, статью и даты платежа")
            return@launch
        }
        if (payment.autoPost) repository.runAutomations(LocalDate.now())
        onDone()
    }
    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        repository.deletePlanned(id)
        onDone()
    }
}

@Composable
fun AutopayRoute(onBack: () -> Unit, onEdit: (String?) -> Unit, onConfirm: (String) -> Unit) {
    val vm: AutopayViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    AutopayBody(ledger, onBack, onEdit, onConfirm)
}

@Composable
fun AutopayPreview() = AutopayBody(previewLedger().copy(planned = previewLedger().planned.map { it.copy(autoPost = true) }), {}, {})

@Composable
fun AutopayBody(ledger: Ledger, onBack: () -> Unit, onEdit: (String?) -> Unit, onConfirm: (String) -> Unit = {}) {
    val palette = LocalPalette.current
    val items = ledger.planned
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("‹ Автоплатежи", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
        items.forEach { payment ->
            val category = ledger.categories.firstOrNull { it.id == payment.categoryId }
            val account = ledger.accounts.firstOrNull { it.id == payment.accountId }
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(palette.card).clickable { onEdit(payment.id) }.padding(12.dp)) {
                Text(category?.name ?: "Платёж", color = palette.ink, fontWeight = FontWeight.SemiBold)
                Text(payment.comment, color = palette.muted, fontSize = 12.sp)
                Text("${Kopecks(payment.amountKopecks).formatRub()} · ${scheduleText(payment)}", color = palette.ink, fontSize = 13.sp)
                Text(account?.name ?: "", color = palette.muted, fontSize = 12.sp)
                if (category?.archived != false || account?.archived != false) {
                    Text("Приостановлен. Выберите действующие статью и счёт", color = palette.negative)
                } else if (!payment.autoPost) {
                    val due = ledger.occurrences.filter {
                        it.plannedPaymentId == payment.id && it.status == ru.familybudget.core.model.OccurrenceStatus.PENDING &&
                            it.operationId == null && !it.due.isAfter(LocalDate.now())
                    }.minByOrNull { it.due }
                    if (due == null) {
                        Text("С подтверждением", color = palette.muted)
                    } else {
                        TextButton(onClick = { onConfirm(due.id) }) {
                            Text("Подтвердить за ${due.due}", color = palette.ink)
                        }
                    }
                }
            }
        }
        Text("Добавить", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(palette.button).clickable { onEdit(null) }.padding(12.dp))
    }
}

@Composable
fun AutopayEditRoute(id: String?, onBack: () -> Unit) {
    val vm: AutopayViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    if (!ledger.ready) {
        Text("Загрузка…", color = LocalPalette.current.ink)
        return
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    AutopayEditBody(ledger, id, onBack, {
        if (!busy) {
            busy = true
            vm.save(it, onBack) { reason -> busy = false; error = reason }
        }
    }, { if (!busy) { busy = true; vm.delete(it, onBack) } }, error)
}

@Composable
fun AutopayEditPreview() = AutopayEditBody(previewLedger(), null, {}, {}, {})

@Composable
fun AutopayEditBody(ledger: Ledger, id: String?, onBack: () -> Unit, onSave: (PlannedPayment) -> Unit, onDelete: (String) -> Unit, saveError: String = "") {
    val palette = LocalPalette.current
    val existing = ledger.planned.firstOrNull { it.id == id }
    val kind = ledger.categories.firstOrNull { it.id == existing?.categoryId }?.kind ?: CategoryKind.EXPENSE
    val categories = ledger.categories.filter { !it.archived && it.kind == kind }
    var error by remember { mutableStateOf("") }
    var autoPost by rememberSaveable { mutableStateOf(existing?.autoPost ?: false) }
    val accounts = ledger.accounts.filter { !it.archived }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id.orEmpty()) }
    var comment by rememberSaveable { mutableStateOf(existing?.comment ?: "") }
    var amount by rememberSaveable { mutableStateOf(existing?.let { editableAmount(it.amountKopecks) } ?: "") }
    var accountId by rememberSaveable { mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id.orEmpty()) }
    var mode by rememberSaveable { mutableIntStateOf(when (existing?.frequency) { Frequency.WEEKLY -> 1; Frequency.QUARTERLY -> 2; Frequency.YEARLY -> 3; else -> 0 }) }
    var day by rememberSaveable { mutableStateOf(existing?.start?.dayOfMonth?.toString() ?: "10") }
    var weekDay by rememberSaveable { mutableStateOf(existing?.start?.dayOfWeek ?: LocalDate.now().dayOfWeek) }
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
        Text("‹ Автоплатёж", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
        PaymentChoice("Статья", categoryId, categories.map { category ->
            val group = ledger.categoryGroups.firstOrNull { !it.archived && it.id == category.groupId }
            category.id to listOfNotNull(group?.name, category.name).joinToString(" / ")
        }) { categoryId = it }
        OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        PaymentChoice("Счёт", accountId, accounts.map { it.id to it.name }) { accountId = it }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked = autoPost, onCheckedChange = { autoPost = it })
            Text("Проводить автоматически", color = palette.ink)
        }
        listOf("Каждый месяц, число N", "Каждую неделю, день недели", "Раз в квартал", "Раз в год").forEachIndexed { index, label ->
            Text(label, color = if (mode == index) palette.buttonInk else palette.ink, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (mode == index) palette.button else palette.card).clickable { mode = index }.padding(8.dp))
        }
        if (mode == 0) OutlinedTextField(day, { day = it.filter { ch -> ch.isDigit() } }, label = { Text("Число") }, singleLine = true)
        if (mode == 1) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayOfWeek.values().forEach { dow ->
                    Text(
                        dayNames[dow.value - 1],
                        color = if (weekDay == dow) palette.buttonInk else palette.ink,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (weekDay == dow) palette.button else palette.card).clickable { weekDay = dow }.padding(vertical = 8.dp),
                    )
                }
            }
        }
        if (error.isNotEmpty() || saveError.isNotEmpty()) Text(error.ifBlank { saveError }, color = palette.negative)
        Text("Сохранить", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(palette.button).clickable {
            val value = positiveAmountOrNull(amount)
            val number = day.toIntOrNull()
            val frequency = when (mode) {
                1 -> Frequency.WEEKLY
                2 -> Frequency.QUARTERLY
                3 -> Frequency.YEARLY
                else -> Frequency.MONTHLY
            }
            if (categories.none { it.id == categoryId } || accounts.none { it.id == accountId }) {
                error = "Выберите действующие статью и счёт"
            } else if (value == null) {
                error = "Введите сумму больше нуля с точностью до копеек"
            } else if (mode == 0 && (number == null || number !in 1..31)) {
                error = "Введите число от 1 до 31"
            } else {
                val today = LocalDate.now()
                val unchanged = existing != null && existing.frequency == frequency &&
                    when (frequency) {
                        Frequency.WEEKLY -> existing.start.dayOfWeek == weekDay
                        Frequency.MONTHLY -> existing.start.dayOfMonth == number
                        else -> true
                    }
                val start = if (existing != null && unchanged) existing.start else when (frequency) {
                    Frequency.WEEKLY -> today.with(java.time.temporal.TemporalAdjusters.nextOrSame(weekDay))
                    Frequency.MONTHLY -> {
                        var month = java.time.YearMonth.from(today)
                        val target = requireNotNull(number)
                        while (month.lengthOfMonth() < target || month.atDay(target) < today) month = month.plusMonths(1)
                        month.atDay(target)
                    }
                    else -> today
                }
                onSave(PlannedPayment(existing?.id ?: "", categoryId, value, frequency, accountId,
                    start, existing?.end, comment, autoPost, existing?.mandatory ?: true, existing?.memberId))
            }
        }.padding(12.dp))
        if (existing != null) Text("Удалить", color = palette.negative, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).clickable { onDelete(existing.id) })
    }
}

private fun scheduleText(payment: PlannedPayment) = when (payment.frequency) {
    Frequency.WEEKLY -> "каждую неделю, ${dayNames[payment.start.dayOfWeek.value - 1].lowercase()}"
    Frequency.MONTHLY -> "каждый месяц, ${payment.start.dayOfMonth} числа"
    Frequency.QUARTERLY -> "раз в квартал"
    Frequency.YEARLY -> "раз в год"
}

@Composable
private fun PaymentChoice(label: String, current: String, options: List<Pair<String, String>>, select: (String) -> Unit) {
    val palette = LocalPalette.current
    var open by rememberSaveable { mutableStateOf(false) }
    val name = options.firstOrNull { it.first == current }?.second
    Text("$label: ${name ?: "Выберите замену"}  ▾", color = palette.ink,
        modifier = Modifier.fillMaxWidth().clickable { open = true }.padding(vertical = 14.dp))
    if (!open) return
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(current) }
    val filtered = options.filter { it.second.contains(query.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Поиск") })
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (filtered.isEmpty()) Text("Нет доступных вариантов", modifier = Modifier.padding(12.dp))
                    filtered.forEach { (id, title) ->
                        Text(if (id == selected) "✓  $title" else title,
                            modifier = Modifier.fillMaxWidth().clickable { selected = id }.padding(vertical = 14.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = filtered.any { it.first == selected }, onClick = {
                select(selected)
                open = false
            }) { Text("Выбрать") }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Отмена") } },
    )
}
