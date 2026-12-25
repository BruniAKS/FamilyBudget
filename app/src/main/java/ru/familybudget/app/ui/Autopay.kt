package ru.familybudget.app.ui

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
    fun save(payment: PlannedPayment, onDone: () -> Unit) = viewModelScope.launch {
        repository.savePlanned(payment.copy(autoPost = true, mandatory = true))
        repository.runAutomations(LocalDate.now())
        onDone()
    }
    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        repository.deletePlanned(id)
        onDone()
    }
}

@Composable
fun AutopayRoute(onBack: () -> Unit, onEdit: (String?) -> Unit) {
    val vm: AutopayViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    AutopayBody(ledger, onBack, onEdit)
}

@Composable
fun AutopayPreview() = AutopayBody(previewLedger().copy(planned = previewLedger().planned.map { it.copy(autoPost = true) }), {}, {})

@Composable
fun AutopayBody(ledger: Ledger, onBack: () -> Unit, onEdit: (String?) -> Unit) {
    val palette = LocalPalette.current
    val items = ledger.planned.filter { it.autoPost }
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
            }
        }
        Text("Добавить", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(palette.button).clickable { onEdit(null) }.padding(12.dp))
    }
}

@Composable
fun AutopayEditRoute(id: String?, onBack: () -> Unit) {
    val vm: AutopayViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    AutopayEditBody(ledger, id, onBack, { vm.save(it, onBack) }, { vm.delete(it, onBack) })
}

@Composable
fun AutopayEditPreview() = AutopayEditBody(previewLedger(), null, {}, {}, {})

@Composable
fun AutopayEditBody(ledger: Ledger, id: String?, onBack: () -> Unit, onSave: (PlannedPayment) -> Unit, onDelete: (String) -> Unit) {
    val palette = LocalPalette.current
    val existing = ledger.planned.firstOrNull { it.id == id }
    val categories = ledger.categories.filter { !it.archived && it.kind == CategoryKind.EXPENSE }
    val accounts = ledger.accounts.filter { !it.archived }
    var categoryId by remember { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id.orEmpty()) }
    var comment by remember { mutableStateOf(existing?.comment ?: "") }
    var amount by remember { mutableStateOf(existing?.let { (it.amountKopecks / 100).toString() } ?: "") }
    var accountId by remember { mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id.orEmpty()) }
    var mode by remember { mutableIntStateOf(when (existing?.frequency) { Frequency.WEEKLY -> 1; Frequency.QUARTERLY -> 2; Frequency.YEARLY -> 3; else -> 0 }) }
    var day by remember { mutableStateOf(existing?.start?.dayOfMonth?.toString() ?: "10") }
    var weekDay by remember { mutableStateOf(existing?.start?.dayOfWeek ?: LocalDate.now().dayOfWeek) }
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
        Text("‹ Автоплатёж", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
        Text("Статья: ${categories.firstOrNull { it.id == categoryId }?.name ?: "—"}", color = palette.ink, modifier = Modifier.padding(top = 8.dp).clickable {
            if (categories.isNotEmpty()) categoryId = categories[(categories.indexOfFirst { it.id == categoryId } + 1).mod(categories.size)].id
        })
        OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() } }, label = { Text("Сумма, ₽") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Счёт: ${accounts.firstOrNull { it.id == accountId }?.name ?: "—"}", color = palette.ink, modifier = Modifier.padding(vertical = 8.dp).clickable {
            if (accounts.isNotEmpty()) accountId = accounts[(accounts.indexOfFirst { it.id == accountId } + 1).mod(accounts.size)].id
        })
        listOf("Каждый месяц, число N", "Каждую неделю, день недели", "Раз в квартал", "Раз в год").forEachIndexed { index, label ->
            Text(label, color = if (mode == index) palette.buttonInk else palette.ink, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (mode == index) palette.button else palette.card).clickable { mode = index }.padding(8.dp))
        }
        if (mode == 0) OutlinedTextField(day, { day = it.filter { ch -> ch.isDigit() } }, label = { Text("Число") }, singleLine = true)
        if (mode == 1) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayOfWeek.entries.forEach { dow ->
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
        Text("Сохранить", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).clip(RoundedCornerShape(16.dp)).background(palette.button).clickable {
            val number = day.toIntOrNull()?.coerceIn(1, 28) ?: 1
            val start = when (mode) {
                1 -> LocalDate.now().with(weekDay)
                else -> LocalDate.now().withDayOfMonth(number.coerceAtMost(LocalDate.now().lengthOfMonth()))
            }
            val frequency = when (mode) { 1 -> Frequency.WEEKLY; 2 -> Frequency.QUARTERLY; 3 -> Frequency.YEARLY; else -> Frequency.MONTHLY }
            onSave(PlannedPayment(existing?.id ?: "", categoryId, (amount.toLongOrNull() ?: 0L) * 100, frequency, accountId, start, existing?.end, comment, true, true, existing?.memberId))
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
