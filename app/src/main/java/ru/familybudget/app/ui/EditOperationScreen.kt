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

    fun save(op: Operation, amount: Long, categoryId: String?, accountId: String, date: LocalDate, time: LocalTime, comment: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.saveManual(
                op.id, op.type, amount, op.direction, categoryId, accountId, op.toAccountId, op.memberId,
                date, comment, LocalDateTime.of(date, time),
            )
            onDone()
        }
    }

    fun delete(id: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteOperation(id)
            onDone()
        }
    }

    fun attach(opId: String, path: String) = viewModelScope.launch { repo.addAttachment(opId, path) }
    fun dropAttachment(id: String) = viewModelScope.launch { repo.deleteAttachment(id) }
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

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val dir = File(context.filesDir, "receipts/$opId").apply { mkdirs() }
            val file = File(dir, "${java.util.UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            vm.attach(opId, file.absolutePath)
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

    Column(Modifier.fillMaxSize().background(palette.page).statusBarsPadding()) {
        EditModalHeader(
            title = "Редактирование",
            canSave = !submitting && curAmount > 0L &&
                (op.creditId == null || (curCategoryId == op.categoryId && curAmount >= (op.principalKopecks ?: 0L) &&
                    (if (isIncome) curAmount == op.amountKopecks && curAccountId == op.accountId && curDate == op.date
                    else ledger.credits.any { it.id == op.creditId && it.startDate <= curDate }))) &&
                (op.linkedOperationId == null || curCategoryId == op.categoryId),
            onCancel = onClose,
            onSave = {
                if (submitting) return@EditModalHeader
                submitting = true
                vm.save(op, curAmount, curCategoryId, curAccountId, curDate, curTime, curComment) {
                    onMessage("Сохранено")
                    onClose()
                }
            },
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card)) {
                EditRow("Счёт", account?.name ?: "—") { dialog = "account" }
                HorizontalDivider(color = palette.line)
                EditRow("Статья", category?.name ?: "—") { dialog = "category" }
                HorizontalDivider(color = palette.line)
                EditRow("Сумма", Kopecks(curAmount).formatRub()) { dialog = "amount" }
                HorizontalDivider(color = palette.line)
                EditRow("Дата", "${curDate.dayOfMonth} ${Ru.MONTHS_GEN[curDate.monthValue - 1]} ${curDate.year}") { dialog = "date" }
                HorizontalDivider(color = palette.line)
                EditRow("Время", "%02d:%02d".format(curTime.hour, curTime.minute)) { dialog = "time" }
                HorizontalDivider(color = palette.line)
                EditRow("Комментарий", curComment.takeIf { !it.isNullOrBlank() } ?: "Добавить комментарий") { dialog = "comment" }
            }
            Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(18.dp)).background(palette.card)) {
                attachments.forEach { att ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(att.path.substringAfterLast('/'), color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("Удалить", color = palette.negative, modifier = Modifier.clickable { vm.dropAttachment(att.id) }.padding(start = 8.dp))
                    }
                    HorizontalDivider(color = palette.line)
                }
                Text(
                    "Добавить фото или файл", color = palette.ink, fontSize = 16.sp,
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

    when (dialog) {
        "account" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Закрыть") } },
            title = { Text("Счёт") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ledger.accounts.filter { !it.archived }.sortedWith(compareBy({ it.sort }, { it.name })).forEach { a ->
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
            val standalone = cats.filter { c -> c.groupId == null || groups.none { it.id == c.groupId } }
            AlertDialog(
                onDismissRequest = { dialog = "" },
                confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Закрыть") } },
                title = { Text("Статья") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        groups.forEach { g ->
                            val kids = cats.filter { it.groupId == g.id }
                            if (kids.isNotEmpty()) {
                                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIconBadge(g.iconKey, g.colorIdx, isGroup = true, size = 24.dp)
                                    Text(g.name, color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                                }
                                kids.forEach { c -> CategoryPickRow(c.name, c.iconKey, c.colorIdx, c.id == curCategoryId) { categoryId = c.id; dialog = "" } }
                            }
                        }
                        standalone.forEach { c -> CategoryPickRow(c.name, c.iconKey, c.colorIdx, c.id == curCategoryId) { categoryId = c.id; dialog = "" } }
                    }
                },
            )
        }
        "amount" -> {
            var text by rememberSaveable { mutableStateOf(editableAmount(curAmount)) }
            AlertDialog(
                onDismissRequest = { dialog = "" },
                title = { Text("Сумма") },
                text = {
                    OutlinedTextField(text, { text = it }, label = { Text("Например 500 + 250") }, singleLine = true)
                },
                confirmButton = {
                    TextButton(onClick = {
                        val norm = text.replace('*', '×').replace('/', '÷').replace('-', '−').replace('.', ',')
                        val v = AmountExpr.evaluateKopecks(norm)
                        if (v != null && v > 0) {
                            amount = v
                            dialog = ""
                        } else onMessage("Неверная сумма")
                    }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Отмена") } },
            )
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
            AlertDialog(
                onDismissRequest = { dialog = "" },
                title = { Text("Комментарий") },
                text = {
                    OutlinedTextField(
                        draft,
                        { draft = it },
                        label = { Text("Комментарий") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { comment = draft; dialog = "" }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Отмена") } },
            )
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
                        onMessage("Удалено")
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
internal fun EditRow(label: String, value: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(value, color = palette.muted, fontSize = 16.sp, modifier = Modifier.weight(1.5f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        Icon(Icons.Outlined.ChevronRight, null, tint = palette.muted, modifier = Modifier.size(20.dp))
    }
}
