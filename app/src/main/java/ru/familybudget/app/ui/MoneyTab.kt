package ru.familybudget.app.ui

import ru.familybudget.core.balance.purchasePayments
import ru.familybudget.core.balance.canConvertReserve
import ru.familybudget.core.balance.reserveTab
import ru.familybudget.core.balance.spending

import ru.familybudget.core.money.editableAmount

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.ButtonShape
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.ui.theme.LocalButtonShape
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.category.CategoryRank
import ru.familybudget.core.category.Taxonomy
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.CapitalBucket
import ru.familybudget.core.money.AmountExpr
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.text.Ru
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class MoneyTabViewModel @Inject constructor(
    session: Session,
    private val repository: BudgetRepository,
    val settings: SettingsStore,
) : ViewModel() {
    val ledger = session.ledger
    fun choose(id: String, kind: OperationType) = viewModelScope.launch { settings.rememberEntryAccount(id, kind == OperationType.INCOME) }
    private var writing = false
    fun save(kind: OperationType, amount: Long, categoryId: String, accountId: String, comment: String, onDone: (String) -> Unit) {
        if (writing) return
        writing = true
        viewModelScope.launch {
            try {
                val id = repository.saveManual(null, kind, amount, null, categoryId, accountId, null, null, LocalDate.now(), comment, LocalDateTime.now())
                onDone(id)
                settings.rememberEntryAccount(accountId, kind == OperationType.INCOME)
            } finally {
                writing = false
            }
        }
    }
    fun buy(v: ValuationDraft, done: (String?) -> Unit) = viewModelScope.launch {
        val id = try {
            repository.valueAsset(v.asset, v.full, v.bp, v.date, v.payer, v.price)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { null }
        done(id)
    }
    fun reserve(original: Operation?, kind: OperationType, cash: String, fund: String, amount: Long,
        day: LocalDate, comment: String, done: (String?) -> Unit) {
        if (writing) { done(null); return }
        writing = true
        viewModelScope.launch {
            val result = try { repository.reserveTransfer(original, kind, cash, fund, amount, day, comment) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { null }
            finally { writing = false }
            done(result)
        }
    }
    fun createCategory(name: String, kind: CategoryKind) = viewModelScope.launch {
        repository.saveCategory(null, name, kind, null, IconCatalog.defaultIconFor(name), 0)
    }
    fun remove(id: String) = viewModelScope.launch { repository.deleteOperation(id) }
    fun restore(id: String) = viewModelScope.launch { repository.restoreOperation(id) }
    fun move(id: String, date: LocalDate, done: (Boolean) -> Unit) = viewModelScope.launch { done(repository.moveOperationDate(id, date)) }
    fun attach(operationId: String, path: String) = viewModelScope.launch { repository.addAttachment(operationId, path) }
    fun dropPhoto(id: String) = viewModelScope.launch { repository.deleteAttachment(id) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyTabRoute(
    kind: OperationType,
    onReports: () -> Unit,
    onOpen: (String) -> Unit,
    onMessage: (String) -> Unit,
    onBorrow: (Long, String) -> Unit = { _, _ -> },
) {
    val vm: MoneyTabViewModel = hiltViewModel(key = kind.name)
    val ledger by vm.ledger.collectAsState()
    var active by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    var expression by rememberSaveable(kind) { mutableStateOf("") }
    val comment = ""
    var repayment by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val loans = ledger.credits.filter { !it.closed && ru.familybudget.core.credit.Credits.outstanding(it, ledger.operations, LocalDate.now()) > 0 }
    var buying by rememberSaveable { mutableStateOf<CapitalBucket?>(null) }
    var purchaseId by rememberSaveable { mutableStateOf<String?>(null) }
    var reserveId by rememberSaveable { mutableStateOf<String?>(null) }
    var invest by rememberSaveable { mutableStateOf(false) }
    var photoFor by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val edited = LocalEditedOperation.current
    var dateFor by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    val visible = visibleAccounts(ledger)
    LaunchedEffect(ledger.ready, visible.map { it.id }) {
        if (ledger.ready && visible.none { it.id == active }) {
            val last = vm.settings.entryAccount(kind == OperationType.INCOME)
            if (visible.none { it.id == active }) active = last?.takeIf { id -> visible.any { it.id == id } } ?: visible.firstOrNull()?.id
        }
    }
    var evaluated by rememberSaveable(kind) { mutableStateOf(false) }
    val pick: (String) -> Unit = pick@{ categoryId ->
        if (expression.isBlank()) { onMessage("Сначала введите сумму"); return@pick }
        if (expression.trimEnd().lastOrNull() in listOf('+', '−', '×', '÷', ',')) {
            onMessage("Проверьте сумму перед сохранением")
            return@pick
        }
        val accountId = active?.takeIf { id -> visible.any { it.id == id } }
        if (accountId == null) {
            onMessage("Выберите доступный счёт в разделе «Счета»")
            return@pick
        }
        if (ledger.categories.none { it.id == categoryId && !it.archived }) {
            onMessage("Выберите доступную статью")
            return@pick
        }
        val amount = AmountExpr.evaluateKopecks(expression) ?: run { onMessage("Проверьте выражение"); return@pick }
        if (amount <= 0) { onMessage("Сумма должна быть больше нуля"); return@pick }
        if (kind == OperationType.EXPENSE && categoryId == Taxonomy.CREDIT_PAYMENT && loans.isNotEmpty()) {
            repayment = amount to accountId
            return@pick
        }
        if (kind == OperationType.INCOME && categoryId == Taxonomy.CREDIT_INCOME) {
            onBorrow(amount, accountId)
            expression = ""
            return@pick
        }
        if (kind == OperationType.INCOME && categoryId == Taxonomy.INVEST_WITHDRAW) {
            invest = true
        } else {
            vm.save(kind, amount, categoryId, accountId, comment) {
                expression = ""
                evaluated = false
            }
        }
    }
    MoneyTabBody(
        ledger, kind, active, expression,
        onReports = onReports,
        onActive = { active = it; vm.choose(it, kind) },
        onKey = { key ->
            val total = AmountExpr.evaluateKopecks(expression)
            if (key == "=") {
                evaluated = total != null && total >= 0 && expression.trimEnd().lastOrNull() !in listOf('+', '−', '×', '÷', ',')
            } else {
                val base = when {
                    !evaluated || key == "⌫" -> expression
                    key in listOf("+", "−", "×", "÷") && total != null -> editableAmount(total)
                    else -> ""
                }
                expression = AmountExpr.push(base, key)
                evaluated = false
            }
        },
        evaluated = evaluated,
        onCategory = pick,
        onOpen = onOpen,
        onDelete = { id -> deleting = id },
        onDate = { dateFor = it },
        onPhoto = { photoFor = it },
        onAll = { all = true },
        onSearch = { search = true },
        onPurchase = { purchaseId = it },
        onReserve = { reserveId = it },
    )
    buying?.let { bucket ->
        val source = active ?: return@let
        val home = bucket == CapitalBucket.PROPERTY
        AccountDialog(ledger = ledger, onCancelPurchase = {}, onSave = {},
            source = Account("", comment.trim(), CapitalGroup.PROPERTY, null, null, "RUB", 0, LocalDate.now(), null, false,
                showOnExpenses = false, iconKey = if (home) "home" else "car", colorIdx = if (home) 0 else 5, capitalBucket = bucket),
            buyFrom = source, buyAmount = AmountExpr.evaluateKopecks(expression)?.takeIf { it > 0 } ?: 0L,
            onDismiss = { buying = null }, onValue = { draft ->
                vm.buy(draft) { id ->
                    buying = null
                    if (id == null) onMessage("Покупка не сохранена. Проверьте счёт.")
                    else {
                        expression = ""
                        active = draft.payer
                        onMessage("Покупка сохранена · " + draft.asset.name)
                    }
                }
            })
    }
    purchaseId?.let { id ->
        val op = ledger.operations.find { it.id == id }
        val value = ledger.operations.find { it.id == op?.linkedOperationId }
        if (op != null && value != null) PurchaseConfirmation(ledger, value, op, { purchaseId = null }) {
            vm.remove(id)
            purchaseId = null
        }
    }
    repayment?.let { (amount, source) ->
        CreditPaymentDialog(ledger, loans, amount, source, comment, { repayment = null }) {
            expression = ""
        }
    }
    if (invest || reserveId != null) {
        val original = ledger.operations.firstOrNull { it.id == reserveId }
        if (reserveId != null && ledger.ready && (original == null ||
                (original.type != OperationType.TRANSFER && (!original.canConvertReserve() || original.type != kind)))) {
            LaunchedEffect(reserveId) { reserveId = null; onMessage("Запись изменилась. Откройте её заново.") }
        } else if (reserveId == null || (original != null && ledger.ready)) {
            ReserveDialog(ledger, kind, original, active, AmountExpr.evaluateKopecks(expression),
                dismiss = { invest = false; reserveId = null }) { cash, fund, amount, day, note, retry ->
                vm.reserve(original, kind, cash, fund, amount, day, note) { id ->
                    if (id == null) {
                        retry()
                        onMessage("Не удалось сохранить перевод. Проверьте счета и исходную запись.")
                    } else {
                        if (original == null) {
                            expression = ""
                            evaluated = false
                            active = cash
                            vm.choose(cash, kind)
                        }
                        edited.value = id
                        invest = false
                        reserveId = null
                        onMessage(reserveTitle(kind) + " · " + Kopecks(amount).formatRub())
                    }
                }
            }
        }
    }
    if (all) {
        AllCategoriesSheet(
            ledger, kind,
            onDismiss = { all = false },
            onPick = { all = false; pick(it) },
            onReserve = {
                all = false
                if (expression.isNotBlank() && (expression.trimEnd().lastOrNull() in listOf('+', '−', '×', '÷', ',') ||
                        AmountExpr.evaluateKopecks(expression) == null)) onMessage("Проверьте сумму перед сохранением")
                else invest = true
            },
            onBuy = { bucket ->
                all = false
                if (expression.isNotBlank() && (expression.trimEnd().lastOrNull() in listOf('+', '−', '×', '÷', ',') ||
                        AmountExpr.evaluateKopecks(expression) == null)) onMessage("Проверьте сумму перед сохранением")
                else if (active == null) onMessage("Сначала выберите денежный счёт") else buying = bucket
            },
            onCreate = { name, k -> vm.createCategory(name, k) },
        )
    }
    if (search) {
        SearchDialog(ledger, kind, { search = false }) { search = false; pick(it) }
    }
    photoFor?.let { opId ->
        PhotoSheet(ledger, opId, { photoFor = null }, { vm.dropPhoto(it) }) { path -> vm.attach(opId, path) }
    }
    deleting?.let { id ->
        val row = ledger.operations.firstOrNull { it.id == id }
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Удалить операцию?") },
            text = { Text(row?.let { Kopecks(it.amountKopecks).formatRub() + " · " + Ru.dayMonthYear(it.date) }.orEmpty()) },
            confirmButton = { TextButton(onClick = { deleting = null; vm.remove(id) }) { Text("Удалить", color = LocalPalette.current.negative) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена") } })
    }
    if (dateFor != null) {
        val originalDate = ledger.operations.firstOrNull { it.id == dateFor }?.date
        val state = rememberDatePickerState(initialSelectedDateMillis = originalDate?.atStartOfDay(ZoneId.of("UTC"))?.toInstant()?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { dateFor = null },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    val id = dateFor
                    if (millis != null && id != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                        if (originalDate != date) vm.move(id, date) { moved ->
                            if (moved) edited.value = id else onMessage("Проверьте даты кредита и платежей")
                        }
                    }
                    dateFor = null
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { dateFor = null }) { Text("Отмена") } },
        ) { DatePicker(state) }
    }
}

@Composable
fun MoneyTabPreview(kind: OperationType, negative: Boolean = false) {
    val base = previewLedger()
    val ledger = if (!negative) base else base.copy(
        accounts = base.accounts.mapIndexed { index, account ->
            if (index == 0) account.copy(openingBalanceKopecks = -48_497_00) else account
        },
    )
    MoneyTabBody(ledger, kind, ledger.accounts.firstOrNull()?.id, "", {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Composable
fun MoneyTabBody(
    ledger: Ledger,
    kind: OperationType,
    activeId: String?,
    expression: String,
    onReports: () -> Unit,
    onActive: (String) -> Unit,
    onKey: (String) -> Unit,
    onCategory: (String) -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDate: (String) -> Unit,
    onPhoto: (String) -> Unit,
    onAll: () -> Unit,
    onSearch: () -> Unit,
    onPurchase: (String) -> Unit = {},
    onReserve: (String) -> Unit = {},
    evaluated: Boolean = false,
) {
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val accounts = visibleAccounts(ledger)
    val amount = AmountExpr.evaluateKopecks(expression)
    val ck = if (kind == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val kindCategories = ledger.categories.filter { !it.archived && it.kind == ck }
    val quick = CategoryRank.quick(kindCategories, ledger.operations, ck, 8)
    val purchasesById = remember(ledger.operations) { ledger.operations.purchasePayments() }
    val accountsById = ledger.accounts.associateBy { it.id }
    val ops = ledger.operations.filter { op ->
        op.status == OperationStatus.POSTED && (op.type == kind || op.reserveTab(accountsById) == kind ||
            (kind == OperationType.EXPENSE && op.id in purchasesById))
    }
        .sortedWith(compareByDescending<Operation> { it.date }.thenByDescending { it.recordedAt })
    WorkspacePanels(primary = {
        val columns = LocalColumns.current
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (kind == OperationType.INCOME) "Доходы" else "Расходы", color = palette.ink, fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onSearch), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Search, "Поиск статей", tint = palette.ink)
            }
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(palette.calcOpKey)
                .clickable(onClick = onReports), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.PieChart, "Отчёты", tint = palette.ink)
            }
        }
        val accountColumns = if ((LocalSplit.current && columns <= 2) || LocalDensity.current.fontScale > 1.4f) 1 else 2
        if (ledger.ready && accounts.isEmpty()) {
            Text("Нет доступных счетов. Добавьте счёт или включите его показ в разделе «Счета».",
                color = palette.ink, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            val rows = accounts.chunked(accountColumns)
            val tiles = rememberScrollState()
            LaunchedEffect(activeId, accountColumns, tiles.maxValue) {
                val index = accounts.indexOfFirst { it.id == activeId }.coerceAtLeast(0) / accountColumns
                if (rows.size > 2) tiles.scrollTo(tiles.maxValue * (index - 1).coerceAtLeast(0) / (rows.size - 2))
            }
            Column(Modifier.fillMaxWidth().heightIn(max = 166.dp).verticalScroll(tiles)) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { account -> AccountTile(account, ledger, activeId == account.id, Modifier.weight(1f)) { onActive(account.id) } }
                        if (row.size < accountColumns) Box(Modifier.weight(1f))
                    }
                }
            }
        }
        val unfinished = expression.trimEnd().lastOrNull() in listOf('+', '−', '×', '÷', ',')
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val calculation = rememberScrollState()
            LaunchedEffect(expression, calculation.maxValue) { calculation.scrollTo(calculation.maxValue) }
            Text(expression.ifBlank { "0" }, color = palette.muted, fontSize = if (expression.length > 23) 15.sp else 17.sp,
                modifier = Modifier.weight(1f).heightIn(max = 112.dp).verticalScroll(calculation))
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable { onKey("⌫") },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Backspace, "Стереть последний символ", tint = palette.muted)
            }
        }
        if (expression.isNotBlank() && amount == null && !unfinished) {
            Text("Деление на ноль или слишком большая сумма", color = palette.negative)
        } else {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (evaluated) "= Итого" else "Итого", color = palette.muted, fontSize = 14.sp)
                Text(Kopecks(amount ?: 0L).formatRub(), color = palette.ink, fontSize = 27.sp,
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            }
        }
        Keypad(kind == OperationType.INCOME, onKey)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Выберите статью", color = palette.ink, fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onAll) { Text("Все статьи ›", color = palette.positive, fontSize = 14.sp) }
        }
        if (ledger.ready && quick.isEmpty()) Text("Добавьте статью в разделе «Все статьи».", color = palette.muted)
        quick.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { cat ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onCategory(cat.id) }
                        .padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CategoryIconBadge(cat.iconKey, cat.colorIdx, size = 38.dp)
                        Text(cat.name, color = palette.ink, fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }, secondary = {
        Text("История операций", color = palette.ink, fontWeight = FontWeight.SemiBold, fontSize = 19.sp,
            modifier = Modifier.padding(top = 12.dp))
        if (ops.isEmpty()) Text("Здесь появятся сохранённые операции", color = palette.muted, modifier = Modifier.padding(vertical = 16.dp))
        val grouped = ops.groupBy { it.date }
        grouped.forEach { (date, rows2) ->
            val spending = rows2.spending(purchasesById)
            val sum = if (kind == OperationType.EXPENSE) spending.total else rows2.filter { it.type == kind }.sumOf { it.amountKopecks }
            val purchases = spending.property
            val summaryColor = if (palette.dark) Color(0xFFA8C9EC) else Color(0xFF365B80)
            Text(
                "${dayTitle(date, today)} · ${if (kind == OperationType.INCOME) "Получено" else "Потрачено"} ${Kopecks(sum).formatRub()}",
                color = summaryColor, fontSize = 13.sp, lineHeight = 17.sp,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
            if (purchases > 0) Text("В том числе имущество · " + Kopecks(purchases).formatRub(), color = summaryColor,
                fontSize = 13.sp, lineHeight = 17.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            val reserveTotal = rows2.filter { it.reserveTab(accountsById) == kind }.sumOf { it.amountKopecks }
            if (reserveTotal > 0) Text(reserveTitle(kind) + " · " + Kopecks(reserveTotal).formatRub(), color = palette.muted, fontSize = 13.sp)
            rows2.forEach { op ->
                if (op.id in purchasesById) {
                    val asset = ledger.accounts.find { it.id == purchasesById[op.id]?.accountId }
                    val payer = ledger.accounts.find { it.id == op.accountId }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.card)
                        .clickable { onPurchase(op.id) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CategoryIconBadge(asset?.iconKey, asset?.colorIdx, size = 32.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(asset?.name ?: op.comment, color = palette.ink, fontWeight = FontWeight.Bold)
                            Text(payer?.name.orEmpty(), color = palette.muted, fontSize = 12.sp)
                            Text(Kopecks(op.amountKopecks).formatRub(), color = palette.ink)
                        }
                    Icon(Icons.Outlined.Delete, "Удалить покупку", tint = palette.negative, modifier = Modifier.padding(start = 8.dp))
                    }
                } else {
                    val transfer = op.type == OperationType.TRANSFER
                    val convertible = op.canConvertReserve() && accountsById[op.accountId]?.capitalBucket == CapitalBucket.CASH
                    MoneyRow(op, ledger, kind, if (transfer) onReserve else onOpen, onDelete, onDate, onPhoto,
                        if (convertible) onReserve else null)
                }
            }
        }
        SpacerBox()
    })
}

@Composable
private fun AccountTile(account: Account, ledger: Ledger, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val balance = Balances.balanceAt(account.id, LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations)
    val bg = if (active) palette.button else palette.accountTile
    val ink = if (active) palette.buttonInk else palette.ink
    Column(modifier.heightIn(min = 58.dp).clip(RoundedCornerShape(15.dp)).background(bg)
        .semantics { selected = active }.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(account.name, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (active) Icon(Icons.Outlined.Check, null, tint = ink, modifier = Modifier.size(18.dp))
        }
        Text(Kopecks(balance).formatRub(), color = if (!active && balance < 0) palette.negative else ink,
            fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
    }
}

@Composable
internal fun CalcKey(key: String, modifier: Modifier, income: Boolean = false, onKey: ((String) -> Unit)? = null) {
    val palette = LocalPalette.current
    val op = key in listOf("+", "−", "×", "÷")
    val bg = when {
        key == "=" -> palette.button
        op -> palette.calcOpKey
        income -> palette.calcIncomeKey
        else -> palette.calcExpenseKey
    }
    val label = when (key) {
        "+" -> "Плюс"
        "−" -> "Минус"
        "×" -> "Умножить"
        "÷" -> "Разделить"
        "=" -> "Равно"
        "," -> "Запятая"
        else -> key
    }
    val shape = if (LocalButtonShape.current == ButtonShape.ROUND) CircleShape else RoundedCornerShape(14.dp)
    Box(modifier.heightIn(min = 48.dp).clip(shape).background(bg).then(
        if (onKey == null) Modifier else Modifier.semantics { contentDescription = label }.clickable { onKey(key) }
    ), contentAlignment = Alignment.Center) {
        Text(key, color = if (key == "=") palette.buttonInk else palette.ink, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Keypad(income: Boolean, onKey: (String) -> Unit) {
    Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("789÷", "456×", "123−", ",0=+").forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (LocalSplit.current) 3.dp else 7.dp)) {
                row.forEach { key -> CalcKey(key.toString(), Modifier.weight(1f), income, onKey) }
            }
        }
    }
}

@Composable
private fun MoneyRow(
    op: Operation,
    ledger: Ledger,
    kind: OperationType,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDate: (String) -> Unit,
    onPhoto: (String) -> Unit,
    convert: ((String) -> Unit)? = null,
) {
    val palette = LocalPalette.current
    var menu by remember(op.id) { mutableStateOf(false) }
    val highlighted = LocalEditedOperation.current.value == op.id
    var open by remember(op.id) { mutableStateOf(false) }
    val shift by androidx.compose.animation.core.animateDpAsState(if (open) (-204).dp else 0.dp, label = "swipe")
    val category = ledger.categories.firstOrNull { it.id == op.categoryId }
    val transfer = op.type == OperationType.TRANSFER
    val title = if (transfer) reserveTitle(kind) else category?.name ?: "Операция"
    val photos = ledger.attachments[op.id].orEmpty()
    val large = LocalSplit.current || LocalDensity.current.fontScale >= 1.4f
    if (menu) AlertDialog(onDismissRequest = { menu = false },
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (convert != null) {
                    TextButton(modifier = Modifier.fillMaxWidth(), onClick = { menu = false; open = false; convert(op.id) }) {
                        Text("Преобразовать в перевод · " + reserveTitle(kind), color = palette.ink)
                    }
                }
                listOf("Изменить" to onOpen, "Фото" to onPhoto, "Дата" to onDate, "Удалить" to onDelete).forEach { (label, action) ->
                    TextButton(modifier = Modifier.fillMaxWidth(), onClick = { menu = false; open = false; action(op.id) }) {
                        Text(label, color = if (label == "Удалить") palette.negative else palette.ink)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { menu = false }) { Text("Назад") } })
    Box(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(bottom = 4.dp).clip(RoundedCornerShape(0.dp))) {
        Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ActionBubble(Color(0xFFF0C14A), Icons.Outlined.PhotoCamera, "Фото") { open = false; onPhoto(op.id) }
            ActionBubble(Color(0xFF1E8E4E), Icons.Outlined.Edit, "Править") { open = false; onOpen(op.id) }
            ActionBubble(Color(0xFF2F6BFF), Icons.Outlined.CalendarMonth, "Дата") { open = false; onDate(op.id) }
            ActionBubble(Color(0xFFC62828), Icons.Outlined.Delete, "Удалить") { open = false; onDelete(op.id) }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).offset(x = shift).background(if (highlighted) palette.accountTile else palette.page)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction("Фото") { onPhoto(op.id); true },
                        CustomAccessibilityAction("Изменить дату") { onDate(op.id); true },
                        CustomAccessibilityAction("Удалить") { onDelete(op.id); true })
                }.pointerInput(op.id) {
                detectHorizontalDragGestures { _, drag ->
                    if (drag < -12f) open = true
                    if (drag > 12f) open = false
                }
            }.clickable { if (open) open = false else onOpen(op.id) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (transfer) CategoryIconBadge("safe", 5, size = 38.dp)
            else CategoryIconBadge(category?.iconKey, category?.colorIdx, size = 38.dp)
            val sum = Kopecks(op.amountKopecks).formatRub()
            val time = "%02d:%02d".format(op.recordedAt.hour, op.recordedAt.minute)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(title, color = palette.ink, fontWeight = FontWeight.SemiBold)
                if (transfer) Text(ledger.accounts.find { it.id == op.accountId }?.name.orEmpty() + " → " +
                    ledger.accounts.find { it.id == op.toAccountId }?.name.orEmpty(), color = palette.muted, fontSize = 12.sp)
                if (op.comment.isNotBlank() && op.comment != title) Text(op.comment, color = palette.muted, fontSize = 12.sp)
                if (large) Text("$sum · $time", color = palette.ink)
                if (highlighted) Text("Изменено", color = palette.positive, fontSize = 12.sp)
            }
            if (photos.isNotEmpty()) Icon(Icons.Outlined.AttachFile, "Вложение", tint = palette.muted, modifier = Modifier.size(16.dp))
            if (!large) Column(Modifier.widthIn(max = 156.dp), horizontalAlignment = Alignment.End) {
                Text(sum, color = if (kind == OperationType.INCOME) palette.positive else palette.ink, fontWeight = FontWeight.SemiBold)
                Text(time, color = palette.muted, fontSize = 12.sp)
            }
            androidx.compose.material3.IconButton(onClick = { menu = true }) { Text("⋮", color = palette.ink, fontSize = 24.sp, modifier = Modifier.semantics { contentDescription = "Действия с операцией" }) }
        }
    }
}

@Composable
private fun ActionBubble(color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Color.White)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllCategoriesSheet(
    ledger: Ledger,
    kind: OperationType,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    onReserve: () -> Unit,
    onBuy: (CapitalBucket) -> Unit,
    onCreate: (String, CategoryKind) -> Unit,
) {
    val palette = LocalPalette.current
    val ck = if (kind == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val cats = ledger.categories.filter { !it.archived && it.kind == ck }
    val groups = ledger.categoryGroups.filter { !it.archived && it.kind == ck }
    val standalone = cats.filter { c -> c.groupId == null || groups.none { it.id == c.groupId } }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    // элементы: (id, name, iconKey, colorIdx, isGroup)
    val groupedTiles = groups.map { listOf(it.id, it.name, it.iconKey, it.colorIdx, true) }
    val singles = standalone.map { listOf(it.id, it.name, it.iconKey, it.colorIdx, false) } +
        listOf(listOf("+", "Добавить", "", 0, false))
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
            Text("Все статьи", color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
            val cols = if (LocalDensity.current.fontScale > 1.4f) 2 else 4
            listOf("Группы" to groupedTiles, "Отдельные статьи" to singles).forEach { (title, items) ->
                if (items.isNotEmpty() && groupedTiles.isNotEmpty()) {
                    Text(title, color = palette.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                }
                items.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { it0 ->
                            val id = it0[0] as String
                            val isGroup = it0[4] as Boolean
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (isGroup) palette.page else palette.card).clickable {
                                    when {
                                        id == "+" -> creating = true
                                        isGroup -> expanded = if (expanded == id) null else id
                                        else -> onPick(id)
                                    }
                                }.padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (id == "+") Icon(Icons.Outlined.Add, null, tint = palette.ink, modifier = Modifier.size(34.dp))
                                else CategoryIconBadge(it0[2] as String, it0[3] as Int, isGroup = isGroup, size = 34.dp)
                                Text(it0[1] as String, color = palette.ink, fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                        }
                        repeat(cols - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(palette.page)
                .clickable(onClick = onReserve).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryIconBadge("safe", 5)
                Text(reserveTitle(kind), color = palette.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
            }
            if (kind == OperationType.EXPENSE) {
                Text("Покупка имущества", color = palette.muted, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                listOf(CapitalBucket.PROPERTY, CapitalBucket.MOVABLE).forEach { bucket ->
                    val home = bucket == CapitalBucket.PROPERTY
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(14.dp))
                            .background(palette.page).clickable { onBuy(bucket) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryIconBadge(if (home) "home" else "car", if (home) 0 else 5, size = 28.dp)
                        Text(if (home) "Недвижимость" else "Движимое имущество", color = palette.ink,
                            modifier = Modifier.padding(start = 10.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    groups.firstOrNull { it.id == expanded }?.let { group ->
        val children = cats.filter { it.groupId == group.id }.sortedBy { it.sort }
        AlertDialog(onDismissRequest = { expanded = null },
            title = { Text(group.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    if (children.isEmpty()) Text("Пока нет статей. Добавьте их в меню «Статьи расходов и доходов».")
                    children.forEach { child ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { onPick(child.id) }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            CategoryIconBadge(child.iconKey, child.colorIdx, size = 32.dp)
                            Text(child.name, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { expanded = null }) { Text("Ко всем статьям") } })
    }
    if (creating) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("Новая статья") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onCreate(name, ck)
                    creating = false
                }) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun SearchDialog(ledger: Ledger, kind: OperationType, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val palette = LocalPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    val ck = if (kind == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val pool = ledger.categories.filter { !it.archived && it.kind == ck && it.name.contains(query, ignoreCase = true) }
    val groups = ledger.categoryGroups.filter { !it.archived && it.kind == ck && it.name.contains(query, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
        title = { Text("Быстрый поиск") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(query, { query = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                groups.forEach { g ->
                    Text(g.name, color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    ledger.categories.filter { !it.archived && it.kind == ck && it.groupId == g.id }.forEach { c ->
                        SearchRow(c, onPick)
                    }
                }
                val matches = pool.filter { c -> groups.none { it.id == c.groupId } }
                matches.forEach { c -> SearchRow(c, onPick) }
                if (groups.isEmpty() && matches.isEmpty()) Text("Статьи не найдены", color = palette.muted)
            }
        },
    )
}

@Composable
private fun SearchRow(c: Category, onPick: (String) -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable { onPick(c.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryIconBadge(c.iconKey, c.colorIdx, size = 28.dp)
        Text(c.name, color = palette.ink, modifier = Modifier.padding(start = 10.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSheet(ledger: Ledger, operationId: String, onDismiss: () -> Unit, onDelete: (String) -> Unit, onAdded: (String) -> Unit) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<File?>(null) }
    var full by remember { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) pending?.absolutePath?.let(onAdded)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAdded(copyReceipt(context, uri, operationId))
    }
    val photos = ledger.attachments[operationId].orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
        title = { Text("Фото") },
        text = {
            Column {
                photos.forEach { photo ->
                    val bitmap = remember(photo.path) { BitmapFactory.decodeFile(photo.path)?.asImageBitmap() }
                    if (bitmap != null) {
                        Image(
                            bitmap, null,
                            Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(8.dp)).clickable { full = photo.path },
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Text("Удалить", color = Color(0xFFC62828), modifier = Modifier.clickable { onDelete(photo.id) }.padding(vertical = 4.dp))
                }
                Text("Камера", fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                    val file = receiptFile(context, operationId)
                    pending = file
                    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                    camera.launch(uri)
                }.padding(vertical = 8.dp))
                Text("Галерея", fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.padding(vertical = 8.dp))
            }
        },
    )
    if (full != null) {
        val bitmap = remember(full) { BitmapFactory.decodeFile(full)?.asImageBitmap() }
        AlertDialog(onDismissRequest = { full = null }, confirmButton = { TextButton(onClick = { full = null }) { Text("Закрыть") } }, text = {
            if (bitmap != null) Image(bitmap, null, Modifier.fillMaxWidth().height(240.dp))
        })
    }
}

private fun visibleAccounts(ledger: Ledger) =
    ledger.accounts.filter { !it.archived && it.showOnExpenses && it.capitalBucket == ru.familybudget.core.model.CapitalBucket.CASH }.sortedWith(compareBy({ it.sort }, { it.name }))

private fun dayTitle(date: LocalDate, today: LocalDate) = when (date) {
    today -> "Сегодня"
    today.minusDays(1) -> "Вчера"
    else -> "${date.dayOfMonth} ${Ru.MONTHS_GEN[date.monthValue - 1]}"
}

private fun receiptFile(context: android.content.Context, operationId: String): File {
    val dir = File(context.filesDir, "receipts/$operationId").apply { mkdirs() }
    return File(dir, "${java.util.UUID.randomUUID()}.jpg")
}

private fun copyReceipt(context: android.content.Context, uri: Uri, operationId: String): String {
    val file = receiptFile(context, operationId)
    context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
    return file.absolutePath
}

@Composable
private fun SpacerBox() { Box(Modifier.height(24.dp)) }
