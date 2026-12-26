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
import androidx.compose.runtime.saveable.rememberSaveable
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
fun AccountsTabRoute(onMessage: (String) -> Unit, onCredit: (String?) -> Unit) {
    val vm: AccountsTabViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    AccountsTabBody(
        ledger,
        onCredit = onCredit,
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
    onCredit: (String?) -> Unit = {},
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
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var transfer by rememberSaveable { mutableStateOf(false) }

    var undo by remember { mutableStateOf<String?>(null) }
    WorkspacePanels(primary = {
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
        cashAccounts.forEach { account -> AccountRow(account, balance(account.id), palette, { editId = account.id }, { onShow(account.id, it) }) }

        Text("Резервный фонд", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        if (reserveAccounts.isEmpty()) {
            Text("Нет активов в Резервном фонде", color = palette.muted, fontSize = 13.sp)
        }
        reserveAccounts.forEach { account -> AccountRow(account, balance(account.id), palette, { editId = account.id }, { onShow(account.id, it) }) }

        val vehicles = accounts.filter { it.capitalBucket == CapitalBucket.MOVABLE }
        Text("Движимое имущество", color = palette.muted, modifier = Modifier.padding(top = 16.dp))
        vehicles.forEach { account -> AccountRow(account, balance(account.id), palette, { editId = account.id }, { onShow(account.id, it) }) }
        run {
            Text("Недвижимость", color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            propertyAccounts.forEach { account -> AccountRow(account, balance(account.id), palette, { editId = account.id }, { onShow(account.id, it) }) }
        }

        Text("Добавить счёт / актив", color = palette.buttonInk, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.button).clickable {
            editId = ""
        }.padding(14.dp))
        Text("Перевод между счетами", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).clickable { transfer = true }.padding(14.dp))
        Text("Кредиты", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 12.dp))
        ledger.credits.filterNot { it.closed }.forEach { credit ->
            val debt = ru.familybudget.core.credit.Credits.outstanding(credit, ledger.operations, today)
            Column(Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(RoundedCornerShape(16.dp)).background(palette.card)) {
                EditRow(credit.name, Kopecks(debt).formatRub()) { onCredit(credit.id) }
            }
        }
        TextButton(onClick = { onCredit(null) }) { Text("Добавить кредит") }
        val archivedAccounts = ledger.accounts.filter { it.archived }
        if (archivedAccounts.isNotEmpty()) {
            var showArchive by rememberSaveable { mutableStateOf(false) }
            TextButton(onClick = { showArchive = !showArchive }) { Text("Архив (" + archivedAccounts.size + ")") }
            if (showArchive) archivedAccounts.forEach { row ->
                TextButton(onClick = { onSave(row.copy(archived = false)) }) { Text("Восстановить · " + row.name) }
            }
        }
    }, secondary = {
        Text("Переводы и оценки", color = palette.ink, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
            modifier = Modifier.padding(vertical = 12.dp))
        undo?.let { id ->
            TextButton(onClick = { onToggle(id, true); undo = null }) { Text("Восстановить операцию") }
        }
        val events = ledger.operations.filter { it.status == ru.familybudget.core.model.OperationStatus.POSTED &&
            (it.type == OperationType.TRANSFER || (it.shareBp() != null && ledger.accounts.any { a -> a.id == it.accountId })) }
            .sortedByDescending { it.recordedAt }
        fun accountName(id: String?) = ledger.accounts.find { it.id == id }?.let { it.name + " · " + bucketLabel(it.capitalBucket) }
        if (events.isEmpty()) Text("Здесь появятся переводы и изменения стоимости активов.", color = palette.muted)
        var limit by rememberSaveable { mutableStateOf(30) }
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
        Spacer(Modifier.height(24.dp))
    })
    val edit = if (editId == "") Account("", "", CapitalGroup.ACCOUNTS, null, null, "RUB", 0,
        Ru.earliestDay(), null, false, capitalBucket = CapitalBucket.CASH) else accounts.find { it.id == editId }
    edit?.let { account ->
        AccountDialog(
            source = account,
            onCancelPurchase = { id -> onToggle(id, false); undo = id; editId = null },
            ledger = ledger,
            onValue = { onValue(it); editId = null },
            onDismiss = { editId = null },
            onSave = { onSave(it); editId = null },
            onArchive = { onArchive(account.id); editId = null },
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
internal fun AccountDialog(ledger: Ledger, onCancelPurchase: (String) -> Unit, onValue: (ValuationDraft) -> Unit, source: Account, onDismiss: () -> Unit, onSave: (Account) -> Unit, onArchive: (() -> Unit)? = null, buyFrom: String? = null, buyAmount: Long = 0L) {
    val palette = LocalPalette.current
    var name by rememberSaveable { mutableStateOf(source.name) }
    var bank by rememberSaveable { mutableStateOf(source.bank.orEmpty()) }
    var opening by rememberSaveable { mutableStateOf(editableAmount(source.openingBalanceKopecks)) }
    val archived = source.archived
    var showOnExpenses by rememberSaveable { mutableStateOf(source.showOnExpenses) }
    var bucket by rememberSaveable { mutableStateOf(source.capitalBucket) }
    var iconKey by rememberSaveable { mutableStateOf(source.iconKey.ifBlank { IconCatalog.defaultIconFor(name.ifBlank { "счёт" }) }) }
    var colorIdx by rememberSaveable { mutableStateOf(source.colorIdx) }
    var pickIcon by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val fresh = source.id.isBlank()
    val asset = bucket != CapitalBucket.CASH
    val buying = buyFrom != null
    val previous = ledger.operations.filter { it.accountId == source.id && it.shareBp() != null }.maxWithOrNull(compareBy({ it.date }, { it.recordedAt }, { it.id }))
    var update by rememberSaveable { mutableStateOf(false) }
    val valuing = asset && (fresh || update)
    var full by rememberSaveable { mutableStateOf(editableAmount(if (buying) buyAmount else previous?.amountKopecks ?: Balances.balanceAt(source.id, LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations))) }
    var share by rememberSaveable { mutableStateOf(editableAmount((previous?.shareBp() ?: 10000).toLong())) }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val bp = if (bucket == CapitalBucket.RESERVE) 10000 else exactAmount(share)?.takeIf { it in 1..10000 }?.toInt()
    val price = exactAmount(full)?.takeIf { it >= 0 }
    val part = if (price != null && bp != null) shareValue(price, bp) else null
    var payer by rememberSaveable { mutableStateOf(buyFrom) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var cost by rememberSaveable { mutableStateOf(if (buyAmount > 0) editableAmount(buyAmount) else "") }
    val paid = positiveAmountOrNull(cost)
    val locked = date != null && ledger.snapshots.any { it.date == date && source.id in it.lines }
    val validDate = date != null && date <= LocalDate.now() && (fresh || date >= source.openingDate) && !locked
    FullScreenEditDialog(
        sidePanel = !buying,
        title = if (buying) "Покупка" else if (source.id.isBlank()) "Новый счёт / актив" else "Счёт / актив",
        canSave = !submitted && name.isNotBlank() && (!buying || (part ?: 0) > 0) && (!fresh && !valuing || validDate) &&
            (if (valuing) part != null && (payer == null || (paid ?: 0) > 0) else exactAmount(opening) != null),
        onDismiss = onDismiss,
        onDelete = if (source.id.isNotBlank() && onArchive != null) ({ confirmDelete = true }) else null,
        onSave = {
            if (submitted) return@FullScreenEditDialog
            submitted = true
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
        if (buying) Text(bucketLabel(bucket), color = palette.positive, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        FinanceField("Название", name, hint = if (buying) "Что купили?" else "Указать") { name = it }
        if (!buying && fresh) {
            var groups by rememberSaveable { mutableStateOf(false) }
            EditRow("Раздел", bucketLabel(bucket)) { groups = !groups }
            if (groups) CapitalBucketSelector(selected = bucket, onSelect = { bucket = it; groups = false })
        }
        if (buying) {
            val cash = ledger.accounts.filter { !it.archived && it.capitalBucket == CapitalBucket.CASH }
            val selected = cash.find { it.id == payer }
            EditRow("Списать со счёта", selected?.name ?: "Выбрать") { choosing = !choosing }
            if (choosing) cash.forEach { a ->
                val available = Balances.balanceAt(a.id, LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations)
                TextButton(onClick = { payer = a.id; choosing = false }) { Text(a.name + " · " + Kopecks(available).formatRub()) }
            }
            FinanceField("Сумма покупки, ₽", cost, true, "Введите сумму") {
                full = it
                cost = it
            }
            if (selected != null && paid != null) {
                val balance = Balances.balanceAt(selected.id, LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations)
                Text("После покупки · " + Kopecks(balance - paid).formatRub(), color = palette.ink, modifier = Modifier.padding(12.dp))
            }
        }
        if (fresh || valuing) FinanceField("Дата", dateText) { dateText = it }
        if ((fresh || valuing) && !validDate) Text("Проверьте дату и зафиксированные остатки", color = palette.negative)
        if (asset && !fresh) {
            previous?.let { Text("Полная оценка " + Kopecks(it.amountKopecks).formatRub() + " · " + editableAmount(it.shareBp()!!.toLong()) + "% · " + it.date, color = palette.ink) }
            TextButton(onClick = { update = !update }) { Text(if (update) "Отменить изменения оценки" else if (bucket == CapitalBucket.RESERVE) "Новая оценка" else "Изменить стоимость и долю") }
        }
        if (valuing && !buying) {
            FinanceField("Полная стоимость, ₽", full, true) { full = it }
            if (bucket != CapitalBucket.RESERVE) FinanceField("Моя доля, %", share, true) { share = it }
            if (part != null) Text("В капитале · " + Kopecks(part).formatRub(), color = palette.positive, modifier = Modifier.padding(12.dp))
            else Text("Проверьте стоимость и долю от 0,01 до 100%", color = palette.negative)
            if (fresh && !buying) Text("Без списания. Для покупки откройте «Расходы».", color = palette.muted)
        } else if (!buying && (!asset || previous == null)) {
            FinanceField("Начальный остаток, ₽", opening, true) { opening = it.ifBlank { "0" } }
        }
        if (!asset) FinanceField("Банк", bank, hint = "Необязательно") { bank = it }
        if (!buying) Row(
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
        if (!asset) Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(showOnExpenses, { showOnExpenses = it })
            Text("Показывать плиткой на Расходах", color = palette.ink)
        }
        if (!fresh) TextButton(onClick = { confirmDelete = true }) {
            Text(if (purchaseFor(source.id, ledger.operations) != null) "Удалить покупку…" else "В архив…", color = palette.negative)
        }
        Spacer(Modifier.height(48.dp))
    }
    if (confirmDelete) {
        val pair = purchaseFor(source.id, ledger.operations)
        if (pair != null) PurchaseConfirmation(ledger, pair.first, pair.second,
            { confirmDelete = false }, { onCancelPurchase(pair.first.id) })
        else AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Скрыть «" + source.name + "»?") },
            text = { Text("История сохранится. Вернуть карточку можно в разделе «Счета → Архив».") },
            confirmButton = { TextButton(onClick = { onArchive?.invoke() }) { Text("В архив") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Назад") } })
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
    var from by rememberSaveable { mutableStateOf(accounts.getOrNull(0)?.id) }
    var to by rememberSaveable { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id) }
    var amount by rememberSaveable { mutableStateOf("") }
    var comment by rememberSaveable { mutableStateOf("") }
    val amountValue = positiveAmountOrNull(amount) ?: 0L
    var day by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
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
        FinanceField("Дата", day) { day = it }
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
        FinanceField("Сумма, ₽", amount, true) { amount = it }
        FinanceField("Комментарий", comment) { comment = it }
    }
}

@Composable
internal fun PurchaseConfirmation(ledger: Ledger, valuation: ru.familybudget.core.model.Operation,
    payment: ru.familybudget.core.model.Operation, dismiss: () -> Unit, confirm: () -> Unit) {
    val asset = ledger.accounts.find { it.id == valuation.accountId }
    val payer = ledger.accounts.find { it.id == payment.accountId }
    val locked = ledger.snapshots.any { payment.accountId in it.lines && it.date >= payment.date }
    val revised = ledger.operations.any { it.id != valuation.id && it.accountId == valuation.accountId && it.shareBp() == null }
    AlertDialog(onDismissRequest = dismiss,
        title = { Text("Удалить покупку «" + asset?.name.orEmpty() + "»?") },
        text = { Text("Отменится списание " + Kopecks(payment.amountKopecks).formatRub() +
            " со счёта «" + payer?.name.orEmpty() + "» и исходная оценка." +
            (if (locked) " Зафиксированные остатки не изменятся." else "") +
            (if (revised) " Другие записи актива сохранятся." else "")) },
        confirmButton = { TextButton(onClick = confirm) { Text(if (locked) "Удалить покупку" else "Вернуть " + Kopecks(payment.amountKopecks).formatRub()) } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Назад") } })
}
