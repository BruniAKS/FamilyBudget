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
import ru.familybudget.app.data.Session
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.text.Ru
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class AccountsTabViewModel @Inject constructor(
    session: Session,
    private val repository: BudgetRepository,
) : ViewModel() {
    val ledger = session.ledger
    fun show(id: String, value: Boolean) = viewModelScope.launch { repository.setShowOnExpenses(id, value) }
    fun save(account: Account) = viewModelScope.launch { repository.saveAccount(account) }
    fun transfer(from: String, to: String, amount: Long, date: LocalDate, comment: String) = viewModelScope.launch {
        repository.saveManual(null, OperationType.TRANSFER, amount, null, null, from, to, null, date, comment)
    }
}

@Composable
fun AccountsTabRoute(onMessage: (String) -> Unit) {
    val vm: AccountsTabViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    AccountsTabBody(ledger, { id, show -> vm.show(id, show) }, { vm.save(it); onMessage("Счёт сохранён") }, { from, to, amount, date, comment ->
        vm.transfer(from, to, amount, date, comment)
        onMessage("Перевод сохранён")
    })
}

@Composable
fun AccountsTabPreview() = AccountsTabBody(previewLedger(), { _, _ -> }, {}, { _, _, _, _, _ -> })

@Composable
fun AccountsTabBody(
    ledger: Ledger,
    onShow: (String, Boolean) -> Unit,
    onSave: (Account) -> Unit,
    onTransfer: (String, String, Long, LocalDate, String) -> Unit,
) {
    val palette = LocalPalette()
    val today = LocalDate.now()
    val accounts = ledger.accounts.filter { !it.archived }
    val total = accounts.sumOf { Balances.balanceAt(it.id, today, ledger.accounts, ledger.snapshots, ledger.operations) }
    var edit by remember { mutableStateOf<Account?>(null) }
    var transfer by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Счета", color = palette.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(Kopecks(total).formatRub(), color = if (total < 0) Color(0xFFC62828) else palette.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        CapitalGroup.entries.forEach { group ->
            val rows = accounts.filter { it.group == group }
            if (rows.isEmpty()) return@forEach
            Text(groupTitle(group), color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            rows.forEach { account ->
                val balance = Balances.balanceAt(account.id, today, ledger.accounts, ledger.snapshots, ledger.operations)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.card).clickable { edit = account }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(account.name, color = palette.ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("на экране Расходы", color = palette.muted, fontSize = 12.sp)
                    }
                    Checkbox(account.showOnExpenses, { onShow(account.id, it) })
                    Text(Kopecks(balance).formatRub(), color = if (balance < 0) Color(0xFFC62828) else palette.ink, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text("Добавить счёт", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.button).clickable {
            edit = Account("", "", CapitalGroup.ACCOUNTS, null, null, "RUB", 0, Ru.earliestDay(), null, false)
        }.padding(14.dp))
        Text("Перевод", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).clickable { transfer = true }.padding(14.dp))
    }
    edit?.let { account -> AccountDialog(account, { edit = null }, { onSave(it); edit = null }) }
    if (transfer) TransferDialog(ledger, { transfer = false }, onTransfer)
}

@Composable
private fun AccountDialog(source: Account, onDismiss: () -> Unit, onSave: (Account) -> Unit) {
    var name by remember { mutableStateOf(source.name) }
    var group by remember { mutableStateOf(source.group) }
    var bank by remember { mutableStateOf(source.bank.orEmpty()) }
    var opening by remember { mutableStateOf((source.openingBalanceKopecks / 100).toString()) }
    var archived by remember { mutableStateOf(source.archived) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (source.id.isBlank()) "Новый счёт" else "Счёт") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                Text(groupTitle(group), modifier = Modifier.padding(top = 8.dp).clickable {
                    val values = CapitalGroup.entries
                    group = values[(values.indexOf(group) + 1) % values.size]
                })
                OutlinedTextField(bank, { bank = it }, label = { Text("Банк") }, singleLine = true)
                OutlinedTextField(opening, { opening = it.filter { ch -> ch.isDigit() || ch == '-' } }, label = { Text("Начальный остаток, ₽") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(archived, { archived = it })
                    Text("В архиве")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kopecks = (opening.toLongOrNull() ?: 0L) * 100
                onSave(source.copy(name = name.ifBlank { "Счёт" }, group = group, bank = bank.ifBlank { null }, openingBalanceKopecks = kopecks, archived = archived, showOnExpenses = group != CapitalGroup.INVESTMENTS && group != CapitalGroup.PROPERTY || source.showOnExpenses))
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun TransferDialog(ledger: Ledger, onDismiss: () -> Unit, onTransfer: (String, String, Long, LocalDate, String) -> Unit) {
    val accounts = ledger.accounts.filter { !it.archived }
    var from by remember { mutableStateOf(accounts.getOrNull(0)?.id) }
    var to by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id) }
    var amount by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Перевод") },
        text = {
            Column {
                Text("Откуда: ${accounts.firstOrNull { it.id == from }?.name ?: "—"}", modifier = Modifier.clickable {
                    val ids = accounts.map { it.id }
                    from = ids.getOrElse((ids.indexOf(from) + 1).coerceAtLeast(0) % ids.size.coerceAtLeast(1)) { from }
                })
                Text("Куда: ${accounts.firstOrNull { it.id == to }?.name ?: "—"}", modifier = Modifier.padding(top = 8.dp).clickable {
                    val ids = accounts.map { it.id }
                    if (ids.isNotEmpty()) to = ids[(ids.indexOf(to) + 1).mod(ids.size)]
                })
                OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() } }, label = { Text("Сумма, ₽") }, singleLine = true)
                OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = amount.toLongOrNull()?.times(100) ?: 0L
                val source = from
                val target = to
                if (source != null && target != null && source != target && value > 0) onTransfer(source, target, value, LocalDate.now(), comment)
                onDismiss()
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

private fun groupTitle(group: CapitalGroup) = when (group) {
    CapitalGroup.RESERVE -> "Резерв"
    CapitalGroup.INVESTMENTS -> "Инвестиции"
    CapitalGroup.ACCOUNTS -> "Счета и карты"
    CapitalGroup.CASH -> "Наличные и валюта"
    CapitalGroup.PROPERTY -> "Недвижимость"
}

@Composable
private fun LocalPalette() = ru.familybudget.app.ui.theme.LocalPalette.current
