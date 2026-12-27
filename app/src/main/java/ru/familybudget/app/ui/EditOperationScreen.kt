package ru.familybudget.app.ui

import ru.familybudget.core.money.editableAmount

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import ru.familybudget.app.data.Session
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.money.AmountExpr
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.text.Ru
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class EditOperationViewModel @Inject constructor(
    session: Session,
    private val repo: BudgetRepository,
) : ViewModel() {
    val ledger = session.ledger

    fun save(op: Operation, amount: Long, categoryId: String?, accountId: String, date: LocalDate, time: LocalTime, comment: String, add: List<String>, remove: List<String>, onFailure: () -> Unit, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                repo.saveManual(
                op.id, op.type, amount, op.direction, categoryId, accountId, op.toAccountId, op.memberId,
                date, comment, LocalDateTime.of(date, time), addFiles = add, removeFiles = remove,
                )
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { onFailure(); return@launch }
            onDone()
        }
    }

    fun delete(id: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteOperation(id)
            onDone()
        }
    }


}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditOperationRoute(opId: String, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val vm: EditOperationViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val palette = LocalPalette.current
    val context = LocalContext.current
    val op = ledger.operations.firstOrNull { it.id == opId }

    var accountId by rememberSaveable(opId) { mutableStateOf<String?>(null) }
    var categoryId by rememberSaveable(opId) { mutableStateOf<String?>(null) }
    var amount by rememberSaveable(opId) { mutableStateOf<Long?>(null) }
    var date by rememberSaveable(opId) { mutableStateOf<LocalDate?>(null) }
    var time by rememberSaveable(opId) { mutableStateOf<LocalTime?>(null) }
    var comment by rememberSaveable(opId) { mutableStateOf<String?>(null) }
    var dialog by rememberSaveable { mutableStateOf("") }
    var submitting by remember(opId) { mutableStateOf(false) }

    var added by rememberSaveable(opId) { mutableStateOf(arrayListOf<String>()) }
    var removed by rememberSaveable(opId) { mutableStateOf(arrayListOf<String>()) }
    var discard by rememberSaveable(opId) { mutableStateOf(false) }
    val edited = LocalEditedOperation.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val file = File(context.filesDir, "receipts/$opId/" + java.util.UUID.randomUUID() + ".jpg")
            try {
                file.parentFile?.mkdirs()
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    file.outputStream().use { input.copyTo(it) }
                }
                added = ArrayList(added + file.absolutePath)
            } catch (_: Exception) {
                file.delete()
                onMessage("Не удалось добавить фото")
            }
        }
    }

    LaunchedEffect(ledger.ready, op == null) {
        if (ledger.ready && op == null && !submitting) onClose()
    }
    if (op == null) {
        Text(if (ledger.ready) "Операция недоступна" else "Загрузка операции…",
            color = palette.ink, modifier = Modifier.padding(24.dp))
        return
    }

    val curAccountId = accountId ?: op.accountId
    val curCategoryId = categoryId ?: op.categoryId
    val curAmount = amount ?: op.amountKopecks
    val curDate = date ?: op.date
    val curTime = time ?: op.recordedAt.toLocalTime()
    val curComment = comment ?: op.comment
    val account = ledger.accounts.firstOrNull { it.id == curAccountId }
    val category = ledger.categories.firstOrNull { it.id == curCategoryId }
    val isIncome = op.type == OperationType.INCOME
    val kind = if (isIncome) CategoryKind.INCOME else CategoryKind.EXPENSE
    val attachments = ledger.attachments[opId].orEmpty()

    val changed = curAccountId != op.accountId || curCategoryId != op.categoryId || curAmount != op.amountKopecks ||
        curComment != op.comment || curDate != op.date || curTime != op.recordedAt.toLocalTime() ||
        added.isNotEmpty() || removed.isNotEmpty()
    val cancel: () -> Unit = { if (!submitting) { if (changed) discard = true else onClose() } }
    androidx.activity.compose.BackHandler { cancel() }
    if (discard) AlertDialog(onDismissRequest = { discard = false },
        title = { Text("Отменить изменения?") }, text = { Text("Несохранённые правки будут потеряны.") },
        confirmButton = { TextButton(onClick = { added.forEach { File(it).delete() }; onClose() }) { Text("Не сохранять") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Продолжить") } })
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(palette.page).statusBarsPadding().navigationBarsPadding().imePadding()) {
        val split = canSplit(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale, maxHeight.value, LocalPanelMode.current)
        Row(Modifier.fillMaxSize()) {
            if (split) {
                val rows = remember(ledger.operations, opId) {
                    ledger.operations.filter { it.type == op.type && it.status == ru.familybudget.core.model.OperationStatus.POSTED }
                        .sortedWith(compareByDescending<Operation> { it.date }.thenByDescending { it.recordedAt })
                }
                val start = rows.indexOfFirst { it.id == opId }.coerceAtLeast(0)
                val list = androidx.compose.foundation.lazy.rememberLazyListState(start)
                Column(Modifier.weight(0.9f).padding(10.dp)) {
                    Text("История операций", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    androidx.compose.foundation.lazy.LazyColumn(state = list) {
                        items(rows.size, key = { rows[it].id }) { index ->
                            val item = rows[index]
                            Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (item.id == opId) palette.accountTile else palette.card).padding(10.dp)) {
                                Text(Ru.dayMonthYear(item.date), color = palette.muted, fontSize = 12.sp)
                                Text(ledger.categories.find { it.id == item.categoryId }?.name ?: "Операция", color = palette.ink)
                                Text(Kopecks(item.amountKopecks).formatRub(), color = palette.ink, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Column(Modifier.weight(1.1f)) {
                EditModalHeader(
                    title = "Редактирование",
                    canSave = !submitting && curAmount > 0L &&
                        (op.creditId == null || (curCategoryId == op.categoryId && curAmount >= (op.principalKopecks ?: 0L) &&
                            (if (isIncome) curAmount == op.amountKopecks && curAccountId == op.accountId && curDate == op.date
                            else ledger.credits.any { it.id == op.creditId && it.startDate <= curDate }))) &&
                        (op.linkedOperationId == null || curCategoryId == op.categoryId),
                    onCancel = cancel,
                    onSave = {
                        if (submitting) return@EditModalHeader
                        submitting = true
                        vm.save(op, curAmount, curCategoryId, curAccountId, curDate, curTime, curComment, added, removed, {
                            submitting = false; onMessage("Не удалось сохранить. Проверьте данные.")
                        }) {
                            if (changed) edited.value = opId
                            onClose()
                        }
                    },
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card)) {
                        EditRow("Счёт", account?.name ?: "—", changed = curAccountId != op.accountId) { dialog = "account" }
                        HorizontalDivider(color = palette.line)
                        EditRow("Статья", category?.name ?: "—", changed = curCategoryId != op.categoryId) { dialog = "category" }
                        HorizontalDivider(color = palette.line)
                        if (curAmount != op.amountKopecks) Text("Было · " + Kopecks(op.amountKopecks).formatRub(), color = palette.muted, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
                        EditRow("Сумма", Kopecks(curAmount).formatRub(), changed = curAmount != op.amountKopecks) { dialog = "amount" }
                        HorizontalDivider(color = palette.line)
                        EditRow("Дата", "${curDate.dayOfMonth} ${Ru.MONTHS_GEN[curDate.monthValue - 1]} ${curDate.year}", changed = curDate != op.date) { dialog = "date" }
                        HorizontalDivider(color = palette.line)
                        EditRow("Время", "%02d:%02d".format(curTime.hour, curTime.minute), changed = curTime != op.recordedAt.toLocalTime()) { dialog = "time" }
                        HorizontalDivider(color = palette.line)
                        EditRow("Заметка", curComment.takeIf { it.isNotBlank() } ?: "Добавить", changed = curComment != op.comment) { dialog = "comment" }
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)).background(palette.card)) {
                        attachments.filterNot { it.id in removed }.forEach { att ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(att.path.substringAfterLast('/'), color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text("Удалить", color = palette.negative, modifier = Modifier.clickable { removed = ArrayList(removed + att.id) }.padding(start = 8.dp))
                            }
                            HorizontalDivider(color = palette.line)
                        }
                        added.forEachIndexed { index, path ->
                            TextButton(onClick = { File(path).delete(); added = ArrayList(added - path) }) {
                                Text("Фото " + (index + 1) + " · убрать")
                            }
                        }
                        Text(
                            "Добавить фото", color = palette.ink, fontSize = 16.sp,
                            modifier = Modifier.fillMaxWidth().clickable { picker.launch("image/*") }.padding(16.dp),
                        )
                        HorizontalDivider(color = palette.line)
                        Text(
                            if (isIncome) "Удалить доход..." else "Удалить расход...", color = palette.negative, fontSize = 16.sp,
                            modifier = Modifier.fillMaxWidth().clickable { dialog = "delete" }.padding(16.dp),
                        )
                    }
                    Box(Modifier.height(32.dp))
                }
            }
        }
    }

    when (dialog) {
        "account" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Закрыть") } },
            title = { Text("Счёт") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ledger.accounts.filter { !it.archived && (it.capitalBucket == ru.familybudget.core.model.CapitalBucket.CASH || it.id == op.accountId) }.sortedWith(compareBy({ it.sort }, { it.name })).forEach { a ->
                        val bal = Balances.balanceAt(a.id, LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations)
                        Row(
                            Modifier.fillMaxWidth().clickable { accountId = a.id; dialog = "" }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryIconBadge(a.iconKey, a.colorIdx, size = 30.dp)
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(a.name, color = palette.ink, fontWeight = if (a.id == curAccountId) FontWeight.Bold else FontWeight.Normal)
                            }
                            Text(Kopecks(bal).formatRub(), color = palette.muted, fontSize = 13.sp)
                        }
                    }
                }
            },
        )
        "category" -> {
            val cats = ledger.categories.filter { !it.archived && it.kind == kind }
            val groups = ledger.categoryGroups.filter { !it.archived && it.kind == kind }
            var groupId by rememberSaveable { mutableStateOf<String?>(null) }
            val group = groups.find { it.id == groupId }
            val shown = if (group == null) cats.filter { c -> groups.none { it.id == c.groupId } }
                else cats.filter { it.groupId == group.id }
            val back: () -> Unit = { if (group == null) dialog = "" else groupId = null }
            AlertDialog(onDismissRequest = back,
                confirmButton = { TextButton(onClick = back) { Text(if (group == null) "Закрыть" else "Все статьи") } },
                title = { Text(group?.name ?: "Статья") },
                text = {
                    androidx.compose.runtime.key(groupId) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            if (group == null) groups.forEach { g ->
                                Row(Modifier.fillMaxWidth().clickable { groupId = g.id }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIconBadge(g.iconKey, g.colorIdx, isGroup = true, size = 28.dp)
                                    Text(g.name + "  ›", color = palette.ink, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                            if (group != null && shown.isEmpty()) Text("В группе пока нет статей")
                            shown.forEach { c ->
                                CategoryPickRow(c.name, c.iconKey, c.colorIdx, c.id == curCategoryId) { categoryId = c.id; dialog = "" }
                            }
                        }
                    }
                })
        }
        "amount" -> {
            var text by rememberSaveable { mutableStateOf(editableAmount(curAmount)) }
            val result = editAmount(text)
            OperationInput("Сумма", text, { text = it }, result != null,
                { dialog = "" }, { amount = result; dialog = "" },
                if (result == null) "Завершите расчёт. Итог должен быть больше нуля."
                else "Было · " + Kopecks(op.amountKopecks).formatRub() + "   →   " + Kopecks(result).formatRub())
        }
        "date" -> {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = curDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli(),
            )
            DatePickerDialog(
                onDismissRequest = { dialog = "" },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate() }
                        dialog = ""
                    }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Отмена") } },
            ) { DatePicker(state) }
        }
        "time" -> {
            val state = rememberTimePickerState(curTime.hour, curTime.minute, true)
            AlertDialog(
                onDismissRequest = { dialog = "" },
                title = { Text("Время") },
                text = { TimePicker(state) },
                confirmButton = {
                    TextButton(onClick = {
                        time = LocalTime.of(state.hour, state.minute)
                        dialog = ""
                    }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Отмена") } },
            )
        }
        "comment" -> {
            var draft by rememberSaveable { mutableStateOf(curComment) }
            OperationInput("Комментарий", draft, { draft = it }, true, { dialog = "" }, { comment = draft; dialog = "" })
        }
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(if (isIncome) "Удалить доход?" else "Удалить расход?") },
            text = { Text("Операция будет удалена.") },
            confirmButton = {
                TextButton(onClick = {
                    dialog = ""
                    submitting = true
                    vm.delete(opId) {
                        added.forEach { File(it).delete() }
                        onClose()
                    }
                }) { Text("Удалить", color = palette.negative) }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun CategoryPickRow(name: String, iconKey: String, colorIdx: Int, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryIconBadge(iconKey, colorIdx, size = 28.dp)
        Text(
            name, color = palette.ink, modifier = Modifier.padding(start = 10.dp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
internal fun EditRow(label: String, value: String, changed: Boolean = false, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(value, color = if (changed) palette.positive else palette.muted, fontSize = 16.sp, modifier = Modifier.weight(1.5f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        Icon(Icons.Outlined.ChevronRight, null, tint = palette.muted, modifier = Modifier.size(20.dp))
    }
}

internal fun editAmount(text: String): Long? {
    val norm = text.trim().replace('*', '×').replace('/', '÷').replace('-', '−').replace('.', ',')
    if (norm.lastOrNull()?.isDigit() != true || norm.any { it !in "0123456789 +−×÷," }) return null
    return AmountExpr.evaluateKopecks(norm)?.takeIf { it > 0 }
}

@Composable
private fun OperationInput(title: String, value: String, change: (String) -> Unit, valid: Boolean,
                           cancel: () -> Unit, save: () -> Unit, detail: String? = null) {
    val palette = LocalPalette.current
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.ui.window.Dialog(onDismissRequest = cancel, properties = androidx.compose.ui.window.DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val keyboard = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
            contentAlignment = if (keyboard) Alignment.TopCenter else Alignment.Center) {
            Column(Modifier.fillMaxWidth().background(palette.page, RoundedCornerShape(18.dp))) {
                EditModalHeader(title = title, canSave = valid, onCancel = cancel, onSave = save)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
                    OutlinedTextField(value, change, maxLines = if (keyboard) 2 else 4, isError = !valid,
                        modifier = Modifier.fillMaxWidth().focusRequester(focus))
                    if (detail != null) Text(detail, color = if (valid) palette.muted else palette.negative)
                    Box(Modifier.height(8.dp))
                }
            }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
