package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.imePadding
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
import ru.familybudget.core.money.editableAmount
import ru.familybudget.core.money.positiveAmountOrNull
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
    fun pay(credit: Credit, amount: Long, principal: Long, accountId: String, date: LocalDate,
            comment: String, done: (String?) -> Unit) = viewModelScope.launch {
        val result = try {
            repository.saveCreditPayment(credit.id, amount, principal, accountId, date, comment)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        done(result)
    }
    fun penalty(creditId: String, accountId: String, amount: Long, date: LocalDate, comment: String) = viewModelScope.launch {
        repository.recordCreditPenalty(creditId, accountId, amount, date, comment)
    }
}

@Composable
fun CreditEditRoute(id: String?, initial: Long = 0, target: String? = null, onBack: () -> Unit) {
    val vm: CreditViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    if (!ledger.ready) return
    CreditEditBody(
        ledger, id, onBack,
        { credit, receive -> vm.save(credit, receive, onBack) },
        { vm.delete(it, onBack) },
        { creditId, accountId, amount, date, comment -> vm.penalty(creditId, accountId, amount, date, comment) },
        initial, target,
    )
}

@Composable
fun CreditEditPreview() {
    CreditEditBody(previewLedger(), null, {}, { _, _ -> }, {})
}

@Composable
fun CreditEditBody(
    ledger: Ledger,
    id: String?,
    onBack: () -> Unit,
    onSave: (Credit, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onPenalty: (String, String, Long, LocalDate, String) -> Unit = { _, _, _, _, _ -> },
    initial: Long = 0, target: String? = null,
) {
    val palette = LocalPalette.current
    val existing = ledger.credits.firstOrNull { it.id == id }
    val accounts = ledger.accounts.filter { !it.archived && it.capitalBucket == ru.familybudget.core.model.CapitalBucket.CASH }
    val operationalAccounts = accounts.filter { !it.isReserve }
    var name by remember(id) { mutableStateOf(existing?.name ?: "") }
    var accountId by remember(id) { mutableStateOf(existing?.accountId ?: target ?: accounts.firstOrNull()?.id.orEmpty()) }
    var principal by remember(id) { mutableStateOf(existing?.let { editableAmount(it.principalKopecks) } ?: initial.takeIf { it > 0 }?.let { editableAmount(it) }.orEmpty()) }
    var rate by remember(id) { mutableStateOf(existing?.let { (it.annualRateBp / 100.0).toString() } ?: "12.5") }
    var term by remember(id) { mutableStateOf(existing?.termMonths?.toString() ?: "12") }
    var payment by remember(id) { mutableStateOf(existing?.let { editableAmount(it.paymentKopecks) } ?: "") }
    var day by remember(id) { mutableStateOf(existing?.paymentDay?.toString() ?: "12") }
    var comment by remember(id) { mutableStateOf(existing?.comment ?: "") }
    var receive by remember(id) { mutableStateOf(existing == null) }
    var penaltyOpen by remember { mutableStateOf(false) }
    val principalValue = (exactAmount(principal) ?: 0L)
    val rateBp = ((rate.replace(',', '.').toDoubleOrNull() ?: 0.0) * 100).toInt()
    val termValue = term.toIntOrNull() ?: 0
    val outstanding = existing?.let { Credits.outstanding(it, ledger.operations) } ?: principalValue
    var start by remember(id) { mutableStateOf((existing?.startDate ?: LocalDate.now()).toString()) }
    val startDay = runCatching { LocalDate.parse(start) }.getOrNull()
    val paidBody = ledger.operations.filter { id != null && it.creditId == id && it.type == ru.familybudget.core.model.OperationType.EXPENSE }.sumOf { it.principalKopecks ?: 0L }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val valid = !busy && principalValue > 0 && principalValue >= paidBody && termValue in 1..1200 &&
        startDay != null && startDay <= LocalDate.now() && accounts.any { it.id == accountId } &&
        (payment.isBlank() || (exactAmount(payment) ?: -1) >= 0) && rateBp in 0..100000
    val doSaveCredit = save@{
        if (!valid || busy) return@save
        busy = true
        onSave(
            Credit(
                existing?.id ?: "",
                name.ifBlank { "Кредит" },
                accountId,
                principalValue,
                rateBp,
                startDay!!,
                termValue,
                (exactAmount(payment) ?: 0L),
                (day.toIntOrNull() ?: 12).coerceIn(1, 28),
                comment,
                existing?.closed ?: false,
            ),
            receive,
        )
    }
    var paying by remember { mutableStateOf(false) }
    if (paying && existing != null) CreditPaymentDialog(ledger, listOf(existing), existing.paymentKopecks,
        existing.accountId, "", { paying = false }, {})
    Column(Modifier.fillMaxSize().background(palette.page).imePadding()) {
        EditModalHeader(
            title = if (existing == null) "Новый кредит" else "Кредит",
            canSave = valid,
            onCancel = onBack,
            onSave = doSaveCredit,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (existing != null && !existing.closed && outstanding > 0) {
            Text("Остаток долга · " + Kopecks(outstanding).formatRub(), color = palette.ink, fontWeight = FontWeight.Bold)
            PrimaryButton("Внести платёж") { paying = true }
        }
        OutlinedTextField(name, { name = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Счёт зачисления: ${accounts.firstOrNull { it.id == accountId }?.name ?: "—"}", color = palette.ink, modifier = Modifier.padding(top = 8.dp).clickable {
            if (accounts.isNotEmpty()) accountId = accounts[(accounts.indexOfFirst { it.id == accountId } + 1).mod(accounts.size)].id
        })
        OutlinedTextField(principal, { principal = it }, label = { Text("Сумма кредита, ₽") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(rate, { rate = it }, label = { Text("Ставка, % годовых") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(start, { start = it }, enabled = existing == null, label = { Text("Дата начала · ГГГГ-ММ-ДД") })
        OutlinedTextField(term, { term = it.filter { ch -> ch.isDigit() } }, label = { Text("Срок, месяцев") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text(
            termKindLabel(termValue),
            color = if (termValue in 1..12) palette.positive else palette.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(palette.line.copy(alpha = 0.4f)).padding(horizontal = 8.dp, vertical = 4.dp),
        )
        OutlinedTextField(payment, { payment = it }, label = { Text("Платёж, ₽") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Рассчитать", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(14.dp)).background(palette.button).clickable {
            payment = editableAmount(Credits.annuityPayment(principalValue, rateBp, termValue))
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
        TextButton(enabled = valid, onClick = doSaveCredit) { Text("Сохранить") }
        if (existing != null) {
            if (!existing.closed) {
                Text(
                    "Начислить пени / штрафы",
                    color = palette.negative,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).clickable { penaltyOpen = true }.padding(14.dp),
                )
            }
            TextButton(onClick = { deleting = true }) { Text("Удалить кредит") }
            if (deleting) AlertDialog(onDismissRequest = { deleting = false },
                title = { Text("Удалить кредит и все связанные операции?") },
                text = { Text("Зачисление, платежи и пени будут отменены. Остатки изменятся.") },
                confirmButton = { TextButton(onClick = { deleting = false; onDelete(existing.id) }) { Text("Удалить") } },
                dismissButton = { TextButton(onClick = { deleting = false }) { Text("Назад") } })
            PaymentSection(existing, ledger)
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
                OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") }, singleLine = true)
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
                val value = (exactAmount(amount) ?: 0L)
                val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return@TextButton
                if (value > 0 && accountId.isNotBlank() && parsed in credit.startDate..LocalDate.now()) onConfirm(accountId, value, parsed, comment.ifBlank { "Пени / штрафы" })
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
internal fun CreditPaymentDialog(
    ledger: Ledger, choices: List<Credit>, initial: Long, source: String, note: String,
    dismiss: () -> Unit, onSaved: (String) -> Unit,
) {
    val vm: CreditViewModel = hiltViewModel()
    val palette = LocalPalette.current
    val accounts = ledger.accounts.filter { !it.archived && it.capitalBucket == ru.familybudget.core.model.CapitalBucket.CASH }
    var selected by remember { mutableStateOf(choices.singleOrNull()?.id) }
    val credit = choices.find { it.id == selected }
    val debt = credit?.let { Credits.outstanding(it, ledger.operations) } ?: 0L
    var amount by remember { mutableStateOf(editableAmount(initial)) }
    val value = positiveAmountOrNull(amount) ?: 0L
    var accountId by remember { mutableStateOf(source) }
    var day by remember { mutableStateOf(LocalDate.now().toString()) }
    val date = runCatching { LocalDate.parse(day) }.getOrNull()
    var principal by remember(value, selected) {
        mutableStateOf(editableAmount(Credits.split(debt, credit?.annualRateBp ?: 0, value).first))
    }
    val body = exactAmount(principal)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf<String?>(null) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    receipt?.let { message ->
        AlertDialog(onDismissRequest = dismiss, title = { Text("Платёж проведён") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = dismiss) { Text("Готово") } })
        return
    }
    val valid = credit != null && !credit.closed && date != null && date in credit.startDate..LocalDate.now() &&
        value > 0 && body != null && body in 0..minOf(value, debt) && accounts.any { it.id == accountId }
    FullScreenEditDialog("Платёж по кредиту", valid && !busy, { if (!busy) dismiss() }, save@{
        if (busy || !valid || credit == null || date == null || body == null) return@save
        busy = true
        focus.clearFocus()
        vm.pay(credit, value, body, accountId, date, note.ifBlank { credit.name }) { id ->
            busy = false
            error = id == null
            if (id != null) {
                receipt = credit.name + "\nСписано · " + Kopecks(value).formatRub() +
                    "\nОсновной долг · " + Kopecks(body).formatRub() +
                    "\nПроценты · " + Kopecks(value - body).formatRub() +
                    "\nОсталось погасить · " + Kopecks(debt - body).formatRub()
                onSaved(id)
            }
        }
    }) {
        if (error) Text("Не удалось сохранить платёж. Проверьте сумму и счёт.", color = palette.negative)
        if (busy) Text("Сохраняем платёж…", color = palette.ink)
        choices.forEach { c ->
            TextButton(onClick = { selected = c.id }) {
                Text((if (c.id == selected) "✓ " else "") + c.name + " · " + Kopecks(Credits.outstanding(c, ledger.operations)).formatRub())
            }
        }
        OutlinedTextField(amount, { amount = it }, label = { Text("Платёж, ₽") }, singleLine = true)
        OutlinedTextField(principal, { principal = it }, label = { Text("Из него основной долг, ₽") }, singleLine = true)
        if (body != null && body in 0..minOf(value, debt)) {
            Text("Проценты · " + Kopecks(value - body).formatRub(), color = palette.ink)
            Text("Долг после оплаты · " + Kopecks(debt - body).formatRub(), color = palette.ink)
        } else Text("Проверьте сумму основного долга", color = palette.negative)
        OutlinedTextField(day, { day = it }, label = { Text("Дата · ГГГГ-ММ-ДД") }, singleLine = true)
        Text("Счёт списания", color = palette.muted)
        accounts.forEach { a ->
            TextButton(onClick = { accountId = a.id }) { Text((if (a.id == accountId) "✓ " else "") + a.name) }
        }
    }
}

@Composable
private fun PaymentSection(credit: Credit, ledger: Ledger) {
    val palette = LocalPalette.current
    val debt = Credits.outstanding(credit, ledger.operations)
    Column(Modifier.padding(top = 16.dp)) {
        var expanded by remember { mutableStateOf(false) }
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Свернуть график" else "График · прогноз по ставке") }
        var rest = debt
        val today = LocalDate.now()
        val first = java.time.YearMonth.from(credit.startDate).plusMonths(1)
        for (i in 0 until credit.termMonths.coerceIn(0, 1200)) {
            val due = first.plusMonths(i.toLong()).atDay(credit.paymentDay.coerceIn(1, 28))
            if (due < today) continue
            if (rest <= 0 || credit.paymentKopecks <= 0) break
            val splitDue = Credits.split(rest, credit.annualRateBp, credit.paymentKopecks)
            val principalDue = if (i == credit.termMonths - 1) rest else splitDue.first
            rest -= principalDue
            Text("$due · " + Kopecks(principalDue + splitDue.second).formatRub() +
                " · тело " + Kopecks(principalDue).formatRub() + " · проценты " + Kopecks(splitDue.second).formatRub() +
                " · долг " + Kopecks(rest).formatRub(), color = palette.ink)
            if (!expanded) break
        }
        Text("Оплачено", color = palette.ink)
        var remaining = credit.principalKopecks
        ledger.operations.filter { it.creditId == credit.id && it.type == ru.familybudget.core.model.OperationType.EXPENSE }
            .sortedBy { it.recordedAt }.forEach { op ->
            remaining -= op.principalKopecks ?: 0L
            Text(ledger.accounts.find { it.id == op.accountId }?.name.orEmpty() + " · тело " +
                Kopecks(op.principalKopecks ?: 0).formatRub() + " · долг " + Kopecks(remaining).formatRub(), color = palette.muted)
            Text(
                "${op.date} · ${Kopecks(op.amountKopecks).formatRub()}${if (op.isPenalty) " · пени" else ""}",
                color = palette.ink,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
