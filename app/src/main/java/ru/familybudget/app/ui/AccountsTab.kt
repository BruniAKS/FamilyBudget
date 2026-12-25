package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalBucket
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
    fun archive(id: String) = viewModelScope.launch { repository.archiveAccount(id, true) }
    fun save(account: Account) = viewModelScope.launch {
        repository.saveAccount(
            account,
            iconKey = account.iconKey,
            colorIdx = account.colorIdx,
            isReserve = account.capitalBucket != CapitalBucket.CASH,
        )
    }
    fun transfer(from: String, to: String, amount: Long, date: LocalDate, comment: String) = viewModelScope.launch {
        repository.saveManual(null, OperationType.TRANSFER, amount, null, null, from, to, null, date, comment)
    }
}

@Composable
fun AccountsTabRoute(onMessage: (String) -> Unit) {
    val vm: AccountsTabViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    AccountsTabBody(
        ledger,
        onShow = { id, show -> vm.show(id, show) },
        onSave = { vm.save(it); onMessage("Счёт сохранён") },
        onTransfer = { from, to, amount, date, comment ->
            vm.transfer(from, to, amount, date, comment)
            onMessage("Перевод сохранён")
        },
        onArchive = { vm.archive(it); onMessage("Счёт скрыт в архив") },
    )
}

@Composable
fun AccountsTabPreview() = AccountsTabBody(previewLedger(), { _, _ -> }, {}, { _, _, _, _, _ -> })

@Composable
fun AccountsTabBody(
    ledger: Ledger,
    onShow: (String, Boolean) -> Unit,
    onSave: (Account) -> Unit,
    onTransfer: (String, String, Long, LocalDate, String) -> Unit,
    onArchive: (String) -> Unit = {},
) {
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val accounts = ledger.accounts.filter { !it.archived }
    fun balance(id: String) = Balances.balanceAt(id, today, ledger.accounts, ledger.snapshots, ledger.operations)
    val cashAccounts = accounts.filter { it.capitalBucket == CapitalBucket.CASH }
    val reserveAccounts = accounts.filter { it.capitalBucket == CapitalBucket.RESERVE }
    val propertyAccounts = accounts.filter { it.capitalBucket == CapitalBucket.PROPERTY }
    val reserveTotal = reserveAccounts.sumOf { balance(it.id) }
    val total = accounts.sumOf { balance(it.id) }
    var edit by remember { mutableStateOf<Account?>(null) }
    var transfer by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Счета", color = palette.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(Kopecks(total).formatRub(), color = if (total < 0) Color(0xFFC62828) else palette.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)

        if (reserveAccounts.isNotEmpty()) {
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
                    "${reserveAccounts.size} ${if (reserveAccounts.size == 1) "актив" else "актива"} · пополняется переводом между счетами",
                    color = palette.ink.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                )
            }
        }

        Text("Денежные средства", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        if (cashAccounts.isEmpty()) {
            Text("Нет счетов в разделе «Денежные средства»", color = palette.muted, fontSize = 13.sp)
        }
        cashAccounts.forEach { account -> AccountRow(account, balance(account.id), palette, { edit = account }, { onShow(account.id, it) }) }

        Text("Резервный фонд", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        if (reserveAccounts.isEmpty()) {
            Text("Нет активов в Резервном фонде", color = palette.muted, fontSize = 13.sp)
        }
        reserveAccounts.forEach { account -> AccountRow(account, balance(account.id), palette, { edit = account }, { onShow(account.id, it) }) }

        if (propertyAccounts.isNotEmpty()) {
            Text("Недвижимость", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            propertyAccounts.forEach { account -> AccountRow(account, balance(account.id), palette, { edit = account }, { onShow(account.id, it) }) }
        }

        Text("Добавить счёт / актив", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.button).clickable {
            edit = Account("", "", CapitalGroup.ACCOUNTS, null, null, "RUB", 0, Ru.earliestDay(), null, false, capitalBucket = CapitalBucket.CASH)
        }.padding(14.dp))
        Text("Перевод между счетами", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).clickable { transfer = true }.padding(14.dp))
        Spacer(Modifier.height(96.dp))
    }
    edit?.let { account ->
        AccountDialog(
            source = account,
            onDismiss = { edit = null },
            onSave = { onSave(it); edit = null },
            onArchive = { onArchive(account.id); edit = null },
        )
    }
    if (transfer) TransferDialog(ledger, { transfer = false }, onTransfer)
}

private fun bucketLabel(bucket: CapitalBucket) = when (bucket) {
    CapitalBucket.CASH -> "Денежные средства"
    CapitalBucket.RESERVE -> "Резервный фонд"
    CapitalBucket.PROPERTY -> "Недвижимость"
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
            Text(bucketLabel(account.capitalBucket), color = palette.muted, fontSize = 12.sp)
        }
        Checkbox(account.showOnExpenses, onShow)
        Text(Kopecks(balance).formatRub(), color = if (balance < 0) Color(0xFFC62828) else palette.ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AccountDialog(source: Account, onDismiss: () -> Unit, onSave: (Account) -> Unit, onArchive: (() -> Unit)? = null) {
    val palette = LocalPalette.current
    var name by remember { mutableStateOf(source.name) }
    var bank by remember { mutableStateOf(source.bank.orEmpty()) }
    var opening by remember { mutableStateOf((source.openingBalanceKopecks / 100).toString()) }
    var archived by remember { mutableStateOf(source.archived) }
    var showOnExpenses by remember { mutableStateOf(source.showOnExpenses) }
    var bucket by remember { mutableStateOf(source.capitalBucket) }
    var iconKey by remember { mutableStateOf(source.iconKey.ifBlank { IconCatalog.defaultIconFor(name.ifBlank { "счёт" }) }) }
    var colorIdx by remember { mutableStateOf(source.colorIdx) }
    var pickIcon by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    FullScreenEditDialog(
        title = if (source.id.isBlank()) "Новый счёт / актив" else "Счёт / актив",
        canSave = name.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = if (source.id.isNotBlank() && onArchive != null) ({ confirmDelete = true }) else null,
        onSave = {
            val kopecks = (opening.toLongOrNull() ?: 0L) * 100
            val group = when (bucket) {
                CapitalBucket.PROPERTY -> CapitalGroup.PROPERTY
                CapitalBucket.RESERVE -> if (source.group == CapitalGroup.INVESTMENTS) CapitalGroup.INVESTMENTS else CapitalGroup.RESERVE
                CapitalBucket.CASH -> if (source.group == CapitalGroup.CASH) CapitalGroup.CASH else CapitalGroup.ACCOUNTS
            }
            onSave(
                source.copy(
                    name = name.trim().ifBlank { if (bucket == CapitalBucket.CASH) "Счёт" else "Актив" },
                    group = group,
                    bank = bank.ifBlank { null },
                    openingBalanceKopecks = kopecks,
                    archived = archived,
                    showOnExpenses = showOnExpenses,
                    iconKey = iconKey,
                    colorIdx = colorIdx,
                    isReserve = bucket != CapitalBucket.CASH,
                    capitalBucket = bucket,
                ),
            )
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Название (Депозит, Золото, Карта, Квартира…)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .clickable { pickIcon = true }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIconBadge(iconKey, colorIdx, size = 38.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Иконка и цвет", color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Нажмите, чтобы выбрать", color = palette.muted, fontSize = 12.sp)
            }
            Text("›", color = palette.muted, fontSize = 20.sp)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = bank,
            onValueChange = { bank = it },
            label = { Text("Банк (необязательно)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = opening,
            onValueChange = { opening = it.filter { ch -> ch.isDigit() || ch == '-' } },
            label = { Text("Начальный остаток, ₽") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        CapitalBucketSelector(selected = bucket, onSelect = { bucket = it })
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(showOnExpenses, { showOnExpenses = it })
            Text("Показывать плиткой на Расходах", color = palette.ink)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(archived, { archived = it })
            Text("В архиве", color = palette.ink)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить «${source.name}»?") },
            text = { Text("Счёт будет скрыт в архив, а прежние операции и история сохранятся.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onArchive?.invoke()
                    onDismiss()
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            },
        )
    }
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
    val palette = LocalPalette.current
    val accounts = ledger.accounts.filter { !it.archived }
    var from by remember { mutableStateOf(accounts.getOrNull(0)?.id) }
    var to by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id) }
    var amount by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    val amountValue = (amount.toLongOrNull() ?: 0L) * 100
    val canSave = from != null && to != null && from != to && amountValue > 0

    FullScreenEditDialog(
        title = "Перевод между счетами",
        canSave = canSave,
        onDismiss = onDismiss,
        onSave = {
            val f = from
            val t = to
            if (f != null && t != null && f != t && amountValue > 0) {
                onTransfer(f, t, amountValue, LocalDate.now(), comment)
                onDismiss()
            }
        },
    ) {
        Text(
            "Откуда: ${accounts.firstOrNull { it.id == from }?.name ?: "—"}",
            color = palette.ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.card)
                .clickable {
                    if (accounts.isNotEmpty()) from = accounts[(accounts.indexOfFirst { it.id == from } + 1).mod(accounts.size)].id
                }
                .padding(14.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Куда: ${accounts.firstOrNull { it.id == to }?.name ?: "—"}",
            color = palette.ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.card)
                .clickable {
                    if (accounts.isNotEmpty()) to = accounts[(accounts.indexOfFirst { it.id == to } + 1).mod(accounts.size)].id
                }
                .padding(14.dp),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it.filter { ch -> ch.isDigit() } },
            label = { Text("Сумма, ₽") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = comment,
            onValueChange = { comment = it },
            label = { Text("Комментарий") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
