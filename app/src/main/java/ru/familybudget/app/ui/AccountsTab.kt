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
import ru.familybudget.core.balance.*
import ru.familybudget.core.money.editableAmount
import ru.familybudget.core.money.positiveAmountOrNull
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
    fun valuation(v: ValuationDraft) = viewModelScope.launch {
        repository.valueAsset(v.asset, v.full, v.bp, v.date, v.payer, v.price)
    }
    fun toggle(id: String, restore: Boolean) = viewModelScope.launch {
        if (restore) repository.restoreOperation(id) else repository.deleteOperation(id)
    }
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
        onValue = { vm.valuation(it) },
        onToggle = { id, restore -> vm.toggle(id, restore) },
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
    onValue: (ValuationDraft) -> Unit = {},
    onToggle: (String, Boolean) -> Unit = { _, _ -> },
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

    var undo by remember { mutableStateOf<String?>(null) }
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

        val vehicles = accounts.filter { it.capitalBucket == CapitalBucket.MOVABLE }
        Text("Движимое имущество", color = palette.muted, modifier = Modifier.padding(top = 16.dp))
        vehicles.forEach { account -> AccountRow(account, balance(account.id), palette, { edit = account }, { onShow(account.id, it) }) }
        run {
            Text("Недвижимость", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            propertyAccounts.forEach { account -> AccountRow(account, balance(account.id), palette, { edit = account }, { onShow(account.id, it) }) }
        }

        Text("Добавить счёт / актив", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.button).clickable {
            edit = Account("", "", CapitalGroup.ACCOUNTS, null, null, "RUB", 0, Ru.earliestDay(), null, false, capitalBucket = CapitalBucket.CASH)
        }.padding(14.dp))
        Text("Перевод между счетами", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).clickable { transfer = true }.padding(14.dp))
        undo?.let { id ->
            TextButton(onClick = { onToggle(id, true); undo = null }) { Text("Восстановить операцию") }
        }
        val events = ledger.operations.filter { it.status == ru.familybudget.core.model.OperationStatus.POSTED &&
            (it.type == OperationType.TRANSFER || it.shareBp() != null) }
            .sortedByDescending { it.recordedAt }
        fun accountName(id: String?) = ledger.accounts.find { it.id == id }?.let { it.name + " · " + bucketLabel(it.capitalBucket) }
        if (events.isNotEmpty()) Text("Переводы и оценки", color = palette.ink, modifier = Modifier.padding(top = 18.dp))
        var limit by remember { mutableStateOf(30) }
        val byId = events.associateBy { it.id }
        events.take(limit).forEach { op ->
            val bp = op.shareBp()
            val dest = accountName(op.toAccountId)
            val linked = byId[op.linkedOperationId]
            if (linked?.shareBp() != null) return@forEach
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(palette.card).padding(12.dp)) {
                Text(Ru.dayMonthYear(op.date) + " · " + op.comment, color = palette.muted)
                Text(accountName(op.accountId).orEmpty() + (dest?.let { " → $it" } ?: ""), color = palette.ink)
                Text(Kopecks(op.amountKopecks).formatRub(), color = palette.ink, fontWeight = FontWeight.Bold)
                if (bp != null) Text("Доля " + editableAmount(bp.toLong()) + "% · " + Kopecks(shareValue(op.amountKopecks, bp)).formatRub(), color = palette.muted)
                if (linked != null) Text("Списано · " + accountName(linked.accountId) + " · " + Kopecks(linked.amountKopecks).formatRub(), color = palette.muted)
                if (bp != null || dest != null) TextButton(onClick = { onToggle(op.id, false); undo = op.id }) {
                    Text(if (linked != null) "Отменить покупку и оценку" else "Отменить операцию")
                }
            }
        }
        if (events.size > limit) TextButton(onClick = { limit += 30 }) { Text("Показать ещё") }
        Spacer(Modifier.height(96.dp))
    }
    edit?.let { account ->
        AccountDialog(
            source = account,
            onCancelPurchase = { id -> onToggle(id, false); undo = id; edit = null },
            ledger = ledger,
            onValue = { onValue(it); edit = null },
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
    CapitalBucket.MOVABLE -> "Движимое имущество"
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
        if (account.capitalBucket == CapitalBucket.CASH) Checkbox(account.showOnExpenses, onShow)
        Text(Kopecks(balance).formatRub(), color = if (balance < 0) Color(0xFFC62828) else palette.ink, fontWeight = FontWeight.Bold)
    }
}

data class ValuationDraft(val asset: Account, val full: Long, val bp: Int, val date: LocalDate, val payer: String?, val price: Long)

internal fun exactAmount(raw: String): Long? = if (raw.matches(Regex("-?[0-9]{1,17}([.,][0-9]{1,2})?")))
    runCatching { raw.replace(',', '.').toBigDecimal().movePointRight(2).longValueExact() }.getOrNull() else null

@Composable
internal fun AccountDialog(ledger: Ledger, onCancelPurchase: (String) -> Unit, onValue: (ValuationDraft) -> Unit, source: Account, onDismiss: () -> Unit, onSave: (Account) -> Unit, onArchive: (() -> Unit)? = null) {
    val palette = LocalPalette.current
    var name by remember { mutableStateOf(source.name) }
    var bank by remember { mutableStateOf(source.bank.orEmpty()) }
    var opening by remember { mutableStateOf(editableAmount(source.openingBalanceKopecks)) }
    var archived by remember { mutableStateOf(source.archived) }
    var showOnExpenses by remember { mutableStateOf(source.showOnExpenses) }
    var bucket by remember { mutableStateOf(source.capitalBucket) }
    var iconKey by remember { mutableStateOf(source.iconKey.ifBlank { IconCatalog.defaultIconFor(name.ifBlank { "счёт" }) }) }
    var colorIdx by remember { mutableStateOf(source.colorIdx) }
    var pickIcon by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val fresh = source.id.isBlank()
    val asset = bucket != CapitalBucket.CASH
    val previous = ledger.operations.filter { it.accountId == source.id && it.shareBp() != null }.maxByOrNull { it.recordedAt }
    var update by remember { mutableStateOf(false) }
    val valuing = asset && (fresh || update)
    var full by remember { mutableStateOf(editableAmount(previous?.amountKopecks ?: Balances.balanceAt(source.id, LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations))) }
    var share by remember { mutableStateOf(editableAmount((previous?.shareBp() ?: 10000).toLong())) }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val bp = if (bucket == CapitalBucket.RESERVE) 10000 else exactAmount(share)?.takeIf { it in 1..10000 }?.toInt()
    val price = exactAmount(full)?.takeIf { it >= 0 }
    val part = if (price != null && bp != null) shareValue(price, bp) else null
    var payer by remember { mutableStateOf<String?>(null) }
    var cost by remember { mutableStateOf("") }
    val paid = if (cost.isBlank()) part else positiveAmountOrNull(cost)
    val locked = date != null && ledger.snapshots.any { it.date == date && source.id in it.lines }
    val validDate = date != null && date <= LocalDate.now() && (fresh || date >= source.openingDate) && !locked
    FullScreenEditDialog(
        title = if (source.id.isBlank()) "Новый счёт / актив" else "Счёт / актив",
        canSave = name.isNotBlank() && (!fresh && !valuing || validDate) &&
            (if (valuing) part != null && (payer == null || (paid ?: 0) > 0) else exactAmount(opening) != null),
        onDismiss = onDismiss,
        onDelete = if (source.id.isNotBlank() && onArchive != null) ({ confirmDelete = true }) else null,
        onSave = {
            val kopecks = exactAmount(opening) ?: 0L
            val group = when (bucket) {
                CapitalBucket.MOVABLE, CapitalBucket.PROPERTY -> CapitalGroup.PROPERTY
                CapitalBucket.RESERVE -> if (source.group == CapitalGroup.INVESTMENTS) CapitalGroup.INVESTMENTS else CapitalGroup.RESERVE
                CapitalBucket.CASH -> if (source.group == CapitalGroup.CASH) CapitalGroup.CASH else CapitalGroup.ACCOUNTS
            }
            val result = source.copy(
                    openingDate = if (fresh) date!! else source.openingDate,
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
                )
            if (valuing) onValue(ValuationDraft(result, price!!, bp!!, date!!, payer, paid ?: 0))
            else onSave(result)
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
        CapitalBucketSelector(selected = bucket, onSelect = { bucket = it })
        if (asset && !fresh) {
            previous?.let { Text("Полная оценка " + Kopecks(it.amountKopecks).formatRub() + " · " + editableAmount(it.shareBp()!!.toLong()) + "% · " + it.date, color = palette.ink) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(update, { update = it })
                Text("Новая оценка", color = palette.ink)
            }
        }
        if (fresh || valuing) OutlinedTextField(dateText, { dateText = it }, label = { Text("Дата · ГГГГ-ММ-ДД") }, isError = !validDate)
        if (locked && valuing) Text("На эту дату остаток зафиксирован. Выберите другой день.", color = palette.negative)
        if (valuing) {
            OutlinedTextField(full, { full = it }, label = { Text("Полная стоимость, ₽") })
            if (bucket != CapitalBucket.RESERVE) OutlinedTextField(share, { share = it }, label = { Text("Моя доля, %") })
            part?.let { Text("В капитале · " + Kopecks(it).formatRub(), color = palette.ink) }
            if (fresh) {
                TextButton(onClick = { payer = null }) { Text((if (payer == null) "✓ " else "") + "Уже есть · без списания") }
                ledger.accounts.filter { !it.archived && it.capitalBucket == CapitalBucket.CASH }.forEach { a ->
                    TextButton(onClick = { payer = a.id }) { Text((if (payer == a.id) "✓ " else "") + "Купить со счёта · " + a.name) }
                }
                if (payer != null) OutlinedTextField(cost, { cost = it }, label = { Text("Списать, ₽") }, placeholder = { Text(editableAmount(part ?: 0)) })
            }
        } else if (!asset || previous == null) OutlinedTextField(
            value = opening,
            onValueChange = { opening = it },
            label = { Text("Начальный остаток, ₽") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        if (!asset) Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(showOnExpenses, { showOnExpenses = it })
            Text("Показывать плиткой на Расходах", color = palette.ink)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(archived, { archived = it })
            Text("В архиве", color = palette.ink)
        }
    }
    if (confirmDelete) {
        val pair = ru.familybudget.core.balance.purchaseFor(source.id, ledger.operations)
        val purchase = pair?.first
        val charge = pair?.second
        val payerName = ledger.accounts.find { it.id == charge?.accountId }?.name
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(source.name) },
            text = {
                Column {
                    if (charge != null && purchase != null) {
                        Text("Отмена покупки уберёт исходную оценку и списание " +
                            Kopecks(charge.amountKopecks).formatRub() + " со счёта «$payerName».")
                        if (ledger.operations.any { it.accountId == source.id && it.id != purchase.id && it.shareBp() != null })
                            Text("Отдельные переоценки сохранятся.")
                        if (ledger.snapshots.any { charge.accountId in it.lines && it.date >= charge.date })
                            Text("Зафиксированные остатки не изменятся.")
                        TextButton(onClick = { confirmDelete = false; onCancelPurchase(purchase.id) }) {
                            Text("Отменить покупку · " + Kopecks(charge.amountKopecks).formatRub())
                        }
                    }
                    Text("Архив скрывает карточку. Деньги на счёт не возвращаются.")
                }
            },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onArchive?.invoke() }) { Text("В архив") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Назад") } },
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
    val accounts = ledger.accounts.filter { !it.archived && it.group != CapitalGroup.PROPERTY }
    var from by remember { mutableStateOf(accounts.getOrNull(0)?.id) }
    var to by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id) }
    var amount by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    val amountValue = positiveAmountOrNull(amount) ?: 0L
    var day by remember { mutableStateOf(LocalDate.now().toString()) }
    val date = runCatching { LocalDate.parse(day) }.getOrNull()
    val canSave = from != null && to != null && from != to && amountValue > 0 && date != null && date <= LocalDate.now()

    FullScreenEditDialog(
        title = "Перевод между счетами",
        canSave = canSave,
        onDismiss = onDismiss,
        onSave = {
            val f = from
            val t = to
            if (f != null && t != null && f != t && amountValue > 0) {
                onTransfer(f, t, amountValue, date!!, comment)
                onDismiss()
            }
        },
    ) {
        OutlinedTextField(day, { day = it }, label = { Text("Дата · ГГГГ-ММ-ДД") })
        accounts.forEach { a ->
            val current = Balances.balanceAt(a.id, date ?: LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations)
            val after = current + when (a.id) { from -> -amountValue; to -> amountValue; else -> 0L }
            Text(a.name + " · " + bucketLabel(a.capitalBucket), color = palette.ink)
            Text(Kopecks(current).formatRub() + " → " + Kopecks(after).formatRub(), color = palette.muted)
            Row {
                TextButton(onClick = { from = a.id }) { Text(if (from == a.id) "✓ Откуда" else "Откуда") }
                TextButton(onClick = { to = a.id }) { Text(if (to == a.id) "✓ Куда" else "Куда") }
            }
        }
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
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
