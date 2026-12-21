package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
    fun save(account: Account) = viewModelScope.launch {
        repository.saveAccount(account, iconKey = account.iconKey, colorIdx = account.colorIdx, isReserve = account.isReserve)
    }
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
    fun balance(id: String) = Balances.balanceAt(id, today, ledger.accounts, ledger.snapshots, ledger.operations)
    val operational = accounts.filter { !it.isReserve }
    val reserve = accounts.filter { it.isReserve }
    val reserveTotal = reserve.sumOf { balance(it.id) }
    val total = accounts.sumOf { balance(it.id) }
    var edit by remember { mutableStateOf<Account?>(null) }
    var transfer by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Счета", color = palette.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(Kopecks(total).formatRub(), color = if (total < 0) Color(0xFFC62828) else palette.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)

        if (reserve.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(24.dp)).background(palette.capitalBg).padding(16.dp),
            ) {
                Text("Резервный фонд", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    Kopecks(reserveTotal).formatRub(),
                    color = palette.ink,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    "${reserve.size} ${if (reserve.size == 1) "актив" else "актива"} · пополняется переводом между счетами",
                    color = palette.ink.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                )
            }
        }

        Text("Оперативные счета", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        if (operational.isEmpty()) {
            Text("Нет оперативных счетов", color = palette.muted, fontSize = 13.sp)
        }
        operational.forEach { account -> AccountRow(account, balance(account.id), palette, { edit = account }, { onShow(account.id, it) }) }

        Text("Резервный фонд / активы", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        if (reserve.isEmpty()) {
            Text("Нет активов резервного фонда", color = palette.muted, fontSize = 13.sp)
        }
        reserve.forEach { account -> AccountRow(account, balance(account.id), palette, { edit = account }, { onShow(account.id, it) }) }

        Text("Добавить счёт / актив", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.button).clickable {
            edit = Account("", "", CapitalGroup.ACCOUNTS, null, null, "RUB", 0, Ru.earliestDay(), null, false)
        }.padding(14.dp))
        Text("Перевод между счетами", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).clickable { transfer = true }.padding(14.dp))
        Spacer(Modifier.height(16.dp))
    }
    edit?.let { account -> AccountDialog(account, { edit = null }, { onSave(it); edit = null }) }
    if (transfer) TransferDialog(ledger, { transfer = false }, onTransfer)
}

@Composable
private fun AccountRow(account: Account, balance: Long, palette: ru.familybudget.app.ui.theme.BudgetPalette, onEdit: () -> Unit, onShow: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(16.dp)).background(palette.card).clickable(onClick = onEdit).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryIconBadge(account.iconKey, account.colorIdx, size = 34.dp)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(account.name, color = palette.ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (account.isReserve) "резервный фонд" else "на экране Расходы", color = palette.muted, fontSize = 12.sp)
        }
        Checkbox(account.showOnExpenses, onShow)
        Text(Kopecks(balance).formatRub(), color = if (balance < 0) Color(0xFFC62828) else palette.ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AccountDialog(source: Account, onDismiss: () -> Unit, onSave: (Account) -> Unit) {
    val palette = LocalPalette()
    var name by remember { mutableStateOf(source.name) }
    var bank by remember { mutableStateOf(source.bank.orEmpty()) }
    var opening by remember { mutableStateOf((source.openingBalanceKopecks / 100).toString()) }
    var archived by remember { mutableStateOf(source.archived) }
    var showOnExpenses by remember { mutableStateOf(source.showOnExpenses) }
    var isReserve by remember { mutableStateOf(source.isReserve) }
    var iconKey by remember { mutableStateOf(source.iconKey.ifBlank { IconCatalog.defaultIconFor(name.ifBlank { "счёт" }) }) }
    var colorIdx by remember { mutableStateOf(source.colorIdx) }
    var pickIcon by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (source.id.isBlank()) "Новый счёт / актив" else "Счёт") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Название (любой актив: Депозит, Золото, Валюта, Крипта…)") }, singleLine = true)
                Row(
                    Modifier.padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(palette.page).clickable { pickIcon = true }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryIconBadge(iconKey, colorIdx, size = 34.dp)
                    Text("Иконка и цвет", color = palette.ink, modifier = Modifier.padding(start = 10.dp))
                }
                OutlinedTextField(bank, { bank = it }, label = { Text("Банк (необязательно)") }, singleLine = true)
                OutlinedTextField(opening, { opening = it.filter { ch -> ch.isDigit() || ch == '-' } }, label = { Text("Начальный остаток, ₽") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(isReserve, { isReserve = it })
                    Text("Входит в Резервный фонд", color = palette.ink)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(showOnExpenses, { showOnExpenses = it })
                    Text("Показывать плиткой на Расходах", color = palette.ink)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(archived, { archived = it })
                    Text("В архиве")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kopecks = (opening.toLongOrNull() ?: 0L) * 100
                val group = if (isReserve && source.group == CapitalGroup.ACCOUNTS) CapitalGroup.RESERVE else source.group
                onSave(
                    source.copy(
                        name = name.ifBlank { if (isReserve) "Актив" else "Счёт" },
                        group = group,
                        bank = bank.ifBlank { null },
                        openingBalanceKopecks = kopecks,
                        archived = archived,
                        showOnExpenses = showOnExpenses,
                        iconKey = iconKey,
                        colorIdx = colorIdx,
                        isReserve = isReserve,
                    )
                )
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
    if (pickIcon) {
        IconAndColorPickerDialog(iconKey, colorIdx, { pickIcon = false }) { key, idx ->
            iconKey = key
            colorIdx = idx
            pickIcon = false
        }
    }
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
                Text("Можно вывести деньги из любого актива Резервного фонда на оперативный счёт.", fontSize = 12.sp, color = androidx.compose.ui.graphics.Color(0xFF8C8796))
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

@Composable
private fun LocalPalette() = ru.familybudget.app.ui.theme.LocalPalette.current
