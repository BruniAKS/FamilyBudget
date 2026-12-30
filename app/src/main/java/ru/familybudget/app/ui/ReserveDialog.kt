package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.balance.asReserveTransfer
import ru.familybudget.core.model.*
import ru.familybudget.core.money.*
import ru.familybudget.core.text.Ru
import java.time.LocalDate

internal fun reserveTitle(tab: OperationType) =
    if (tab == OperationType.INCOME) "Вывод из резерва" else "Пополнение резерва"

@Composable
internal fun ReserveDialog(ledger: Ledger, tab: OperationType, original: Operation?, active: String?,
    initial: Long?, dismiss: () -> Unit,
    save: (String, String, Long, LocalDate, String, () -> Unit) -> Unit) {
    val p = LocalPalette.current
    val withdrawal = tab == OperationType.INCOME
    val converting = original != null && original.type != OperationType.TRANSFER
    val day = original?.date ?: LocalDate.now()
    val available = ledger.accounts.filterNot { it.archived }
    val cash = available.filter { it.capitalBucket == CapitalBucket.CASH }
    val funds = available.filter { it.capitalBucket == CapitalBucket.RESERVE }
    var card by rememberSaveable { mutableStateOf(when {
        original == null -> active
        converting || !withdrawal -> original.accountId
        else -> original.toAccountId
    }) }
    var fund by rememberSaveable { mutableStateOf(when {
        original == null || converting -> funds.singleOrNull()?.id
        withdrawal -> original.accountId
        else -> original.toAccountId
    }) }
    var raw by rememberSaveable { mutableStateOf((original?.amountKopecks ?: initial)?.let { editableAmount(it) }.orEmpty()) }
    var comment by rememberSaveable { mutableStateOf(original?.comment.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val amount = if (converting) original!!.amountKopecks else positiveAmountOrNull(raw) ?: 0L
    val c = cash.find { it.id == card }
    val f = funds.find { it.id == fund }
    val valid = c != null && f != null && amount > 0 && !saving && (!converting || c.id == original?.accountId)
    FullScreenEditDialog(title = reserveTitle(tab), canSave = valid,
        onDismiss = { if (!saving) dismiss() }, onSave = {
            if (valid && !saving) {
                saving = true
                save(c!!.id, f!!.id, amount, day, comment) { saving = false }
            }
        }) {
        Text(Ru.dayMonthYear(day), color = p.muted)
        if (converting) {
            Text("Заменить запись на перевод · " + Kopecks(amount).formatRub(), color = p.ink, fontWeight = FontWeight.Bold)
            Text("Остаток денежного счёта не изменится. Дата, комментарий и фото сохранятся.", color = p.muted)
        } else FinanceField("Сумма, ₽", raw, true) { raw = it }
        for (isFund in listOf(withdrawal, !withdrawal)) {
            val source = isFund == withdrawal
            val list = if (isFund) funds else cash.filter { !converting || it.id == card }
            Text((if (source) "Откуда" else "Куда") + (if (isFund) " · Резервный фонд" else " · Денежные средства"),
                color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            if (list.isEmpty()) Text("Добавьте или восстановите счёт в разделе «Счета».", color = p.muted)
            list.forEach { a ->
                val selected = a.id == if (isFund) fund else card
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).background(if (selected) p.button else p.accountTile,
                    RoundedCornerShape(14.dp)).clickable(enabled = !saving) { if (isFund) fund = a.id else card = a.id }
                    .padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryIconBadge(a.iconKey, a.colorIdx)
                    Text((if (selected) "✓ " else "") + a.name, color = if (selected) p.buttonInk else p.ink,
                        modifier = Modifier.weight(1f).padding(start = 10.dp))
                }
            }
        }
        if (c != null && f != null && amount > 0 && (!converting || c.id == original?.accountId)) {
            val from = if (withdrawal) f else c
            val to = if (withdrawal) c else f
            val draft = original?.asReserveTransfer(tab, c.id, f.id, amount)
            val afterOps = if (draft == null) ledger.operations else ledger.operations.map { if (it.id == draft.id) draft else it }
            val accounts = ledger.accounts.map { if ((it.id == c.id || it.id == f.id) && it.openingDate > day) it.copy(openingDate = day) else it }
            Text("Остатки на конец дня", color = p.ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            for (a in listOf(from, to)) {
                val before = Balances.balanceAt(a.id, day, ledger.accounts, ledger.snapshots, ledger.operations)
                val after = if (draft != null) Balances.balanceAt(a.id, day, accounts, ledger.snapshots, afterOps)
                    else before + if (a == from) -amount else amount
                Text(a.name, color = p.muted, fontSize = 13.sp)
                AutoFitText(Kopecks(before).formatRub() + " → " + Kopecks(after).formatRub(),
                    color = if (after < 0) p.negative else p.ink, maxFontSize = 17.sp, minFontSize = 12.sp, scrollOverflow = true)
            }
            if (c.openingDate > day || f.openingDate > day)
                Text("Дата открытия более позднего счёта сдвинется на дату перевода.", color = p.muted)
            if (ledger.operations.any { it.id != original?.id && it.type == OperationType.TRANSFER &&
                it.accountId == from.id && it.toAccountId == to.id && it.date == day && it.amountKopecks == amount })
                Text("В этот день уже есть такой перевод. Проверьте, нет ли повтора.", color = p.negative)
        }
        if (!converting) FinanceField("Комментарий", comment) { comment = it }
        Text("Перевод между своими счетами не входит в заработок и расходы.", color = p.muted)
    }
}
