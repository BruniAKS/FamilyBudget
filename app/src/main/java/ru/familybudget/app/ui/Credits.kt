package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
import ru.familybudget.core.credit.Credits
import ru.familybudget.core.credit.termKindLabel
import ru.familybudget.core.model.Credit
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class CreditViewModel @Inject constructor(
    session: Session,
    private val repository: BudgetRepository,
) : ViewModel() {
    val ledger = session.ledger
    fun save(credit: Credit, receive: Boolean, onDone: () -> Unit) = viewModelScope.launch {
        repository.saveCredit(credit, receive)
        onDone()
    }
    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        repository.deleteCredit(id)
        onDone()
    }
    fun pay(creditId: String, amount: Long, principal: Long, accountId: String, date: LocalDate, comment: String) = viewModelScope.launch {
        repository.saveCreditPayment(creditId, amount, principal, accountId, date, comment)
    }
    fun penalty(creditId: String, accountId: String, amount: Long, date: LocalDate, comment: String) = viewModelScope.launch {
        repository.recordCreditPenalty(creditId, accountId, amount, date, comment)
    }
}

@Composable
fun CreditEditRoute(id: String?, onBack: () -> Unit) {
    val vm: CreditViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    CreditEditBody(
        ledger, id, onBack,
        { credit, receive -> vm.save(credit, receive, onBack) },
        { vm.delete(it, onBack) },
        vm::pay,
        { creditId, accountId, amount, date, comment -> vm.penalty(creditId, accountId, amount, date, comment) },
    )
}

@Composable
fun CreditEditPreview() {
    CreditEditBody(previewLedger(), null, {}, { _, _ -> }, {}, { _, _, _, _, _, _ -> })
}

@Composable
fun CreditEditBody(
    ledger: Ledger,
    id: String?,
    onBack: () -> Unit,
    onSave: (Credit, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onPay: (String, Long, Long, String, LocalDate, String) -> Unit,
    onPenalty: (String, String, Long, LocalDate, String) -> Unit = { _, _, _, _, _ -> },
) {
    val palette = LocalPalette.current
    val existing = ledger.credits.firstOrNull { it.id == id }
    val accounts = ledger.accounts.filter { !it.archived }
    val operationalAccounts = accounts.filter { !it.isReserve }
    var name by remember(id) { mutableStateOf(existing?.name ?: "") }
    var accountId by remember(id) { mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id.orEmpty()) }
    var principal by remember(id) { mutableStateOf(existing?.let { (it.principalKopecks / 100).toString() } ?: "") }
    var rate by remember(id) { mutableStateOf(existing?.let { (it.annualRateBp / 100.0).toString() } ?: "12.5") }
    var term by remember(id) { mutableStateOf(existing?.termMonths?.toString() ?: "12") }
    var payment by remember(id) { mutableStateOf(existing?.let { (it.paymentKopecks / 100).toString() } ?: "") }
    var day by remember(id) { mutableStateOf(existing?.paymentDay?.toString() ?: "12") }
    var comment by remember(id) { mutableStateOf(existing?.comment ?: "") }
    var receive by remember(id) { mutableStateOf(existing == null) }
    var penaltyOpen by remember { mutableStateOf(false) }
    val principalValue = (principal.toLongOrNull() ?: 0L) * 100
    val rateBp = ((rate.replace(',', '.').toDoubleOrNull() ?: 0.0) * 100).toInt()
    val termValue = term.toIntOrNull() ?: 0
    val outstanding = existing?.let { Credits.outstanding(it, ledger.operations) } ?: principalValue
    val doSaveCredit = {
        onSave(
            Credit(
                existing?.id ?: "",
                name.ifBlank { "Кредит" },
                accountId,
                principalValue,
                rateBp,
                existing?.startDate ?: LocalDate.now(),
                termValue,
                (payment.toLongOrNull() ?: 0L) * 100,
                (day.toIntOrNull() ?: 12).coerceIn(1, 28),
                comment,
                existing?.closed ?: false,
            ),
            receive,
        )
    }
    Column(Modifier.fillMaxSize().background(palette.page)) {
        EditModalHeader(
            title = if (existing == null) "Новый кредит" else "Кредит",
            canSave = name.isNotBlank() || principalValue > 0L,
            onCancel = onBack,
            onSave = doSaveCredit,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
        OutlinedTextField(name, { name = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Счёт зачисления: ${accounts.firstOrNull { it.id == accountId }?.name ?: "—"}", color = palette.ink, modifier = Modifier.padding(top = 8.dp).clickable {
            if (accounts.isNotEmpty()) accountId = accounts[(accounts.indexOfFirst { it.id == accountId } + 1).mod(accounts.size)].id
        })
        OutlinedTextField(principal, { principal = it.filter { ch -> ch.isDigit() } }, label = { Text("Сумма кредита, ₽") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(rate, { rate = it }, label = { Text("Ставка, % годовых") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Дата начала: сегодня", color = palette.muted, fontSize = 13.sp)
        OutlinedTextField(term, { term = it.filter { ch -> ch.isDigit() } }, label = { Text("Срок, месяцев") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text(
            termKindLabel(termValue),
            color = if (termValue in 1..12) palette.positive else palette.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(palette.line.copy(alpha = 0.4f)).padding(horizontal = 8.dp, vertical = 4.dp),
        )
        OutlinedTextField(payment, { payment = it.filter { ch -> ch.isDigit() } }, label = { Text("Платёж, ₽") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Рассчитать", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(14.dp)).background(palette.button).clickable {
            payment = (Credits.annuityPayment(principalValue, rateBp, termValue) / 100).toString()
        }.padding(horizontal = 12.dp, vertical = 8.dp))
        OutlinedTextField(day, { day = it.filter { ch -> ch.isDigit() } }, label = { Text("Число платежа") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        if (existing == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(receive, { receive = it })
                Text("Зачислить сумму на счёт", color = palette.ink)
            }
        }
        Text("Остаток долга ${Kopecks(outstanding).formatRub()}", color = Color(0xFFC62828), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Text("Сохранить", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.button).clickable {
            onSave(
                Credit(
                    existing?.id ?: "",
                    name.ifBlank { "Кредит" },
                    accountId,
                    principalValue,
                    rateBp,
                    existing?.startDate ?: LocalDate.now(),
                    termValue,
                    (payment.toLongOrNull() ?: 0L) * 100,
                    day.toIntOrNull()?.coerceIn(1, 28) ?: 1,
                    comment,
                    existing?.closed ?: false,
                ),
                receive && existing == null,
            )
        }.padding(14.dp))
        if (existing != null) {
            if (!existing.closed) {
                Text(
                    "Начислить пени / штрафы",
                    color = palette.negative,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).clickable { penaltyOpen = true }.padding(14.dp),
                )
            }
            Text("Удалить", color = Color(0xFFC62828), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).clickable { onDelete(existing.id) })
            PaymentSection(existing, ledger, accounts.map { it.id to it.name }, onPay)
        }
    }
        }
    if (penaltyOpen && existing != null) {
        PenaltyDialog(
            existing,
            if (operationalAccounts.isNotEmpty()) operationalAccounts else accounts,
            { penaltyOpen = false },
            { accountIdPenalty, amount, date, commentPenalty ->
                onPenalty(existing.id, accountIdPenalty, amount, date, commentPenalty)
                penaltyOpen = false
            },
        )
    }
}

@Composable
private fun PenaltyDialog(
    credit: Credit,
    accounts: List<ru.familybudget.core.model.Account>,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, LocalDate, String) -> Unit,
) {
    val palette = LocalPalette.current
    var amount by remember { mutableStateOf("") }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var comment by remember { mutableStateOf("Пени / штрафы") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Начислить пени / штрафы") },
        text = {
            Column {
                OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() } }, label = { Text("Сумма, ₽") }, singleLine = true)
                Text(
                    "Счёт списания: ${accounts.firstOrNull { it.id == accountId }?.name ?: "—"}",
                    color = palette.ink,
                    modifier = Modifier.padding(top = 8.dp).clickable {
                        if (accounts.isNotEmpty()) accountId = accounts[(accounts.indexOfFirst { it.id == accountId } + 1).mod(accounts.size)].id
                    },
                )
                OutlinedTextField(date, { date = it }, label = { Text("Дата (ГГГГ-ММ-ДД)") }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
                Text(
                    "Пени записываются как расход и НЕ уменьшают основной долг по кредиту.",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = (amount.toLongOrNull() ?: 0L) * 100
                val parsed = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
                if (value > 0 && accountId.isNotBlank()) onConfirm(accountId, value, parsed, comment.ifBlank { "Пени / штрафы" })
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun PaymentSection(credit: Credit, ledger: Ledger, accounts: List<Pair<String, String>>, onPay: (String, Long, Long, String, LocalDate, String) -> Unit) {
    val palette = LocalPalette.current
    var amount by remember { mutableStateOf((credit.paymentKopecks / 100).toString()) }
    var accountId by remember { mutableStateOf(credit.accountId) }
    val value = (amount.toLongOrNull() ?: 0L) * 100
    val split = Credits.split(Credits.outstanding(credit, ledger.operations), credit.annualRateBp, value)
    var principal by remember(split) { mutableStateOf((split.first / 100).toString()) }
    Column(Modifier.padding(top = 16.dp)) {
        Text("Внести платёж", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() } }, label = { Text("Сумма, ₽") }, singleLine = true)
        OutlinedTextField(principal, { principal = it.filter { ch -> ch.isDigit() } }, label = { Text("В том числе основной долг, ₽") }, singleLine = true)
        Text("проценты ${Kopecks((value - (principal.toLongOrNull() ?: 0L) * 100).coerceAtLeast(0)).formatRub()}", color = palette.muted, fontSize = 12.sp)
        Text("Счёт: ${accounts.firstOrNull { it.first == accountId }?.second ?: "—"}", modifier = Modifier.clickable {
            if (accounts.isNotEmpty()) accountId = accounts[(accounts.indexOfFirst { it.first == accountId } + 1).mod(accounts.size)].first
        }.padding(vertical = 6.dp), color = palette.ink)
        Text("Сохранить платёж", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(palette.button).clickable {
            onPay(credit.id, value, (principal.toLongOrNull() ?: 0L) * 100, accountId, LocalDate.now(), credit.name)
        }.padding(horizontal = 12.dp, vertical = 8.dp))
        ledger.operations.filter { it.creditId == credit.id && it.type == ru.familybudget.core.model.OperationType.EXPENSE }.forEach { op ->
            Text(
                "${op.date} · ${Kopecks(op.amountKopecks).formatRub()}${if (op.isPenalty) " · пени" else ""}",
                color = palette.ink,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
