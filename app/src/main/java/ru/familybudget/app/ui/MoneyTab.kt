package ru.familybudget.app.ui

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import android.graphics.BitmapFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.category.CategoryRank
import ru.familybudget.core.category.Taxonomy
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Operation
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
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
    fun save(kind: OperationType, amount: Long, categoryId: String, accountId: String, comment: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val id = repository.saveManual(null, kind, amount, null, categoryId, accountId, null, null, LocalDate.now(), comment, LocalDateTime.now())
            settings.setLastSpendAccount(accountId)
            onDone(id)
        }
    }
    fun withdraw(amount: Long, investmentId: String, targetId: String, comment: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val id = repository.saveInvestmentWithdrawal(null, amount, investmentId, targetId, null, LocalDate.now(), comment, LocalDateTime.now())
            onDone(id)
        }
    }
    fun remove(id: String) = viewModelScope.launch { repository.deleteOperation(id) }
    fun restore(id: String) = viewModelScope.launch { repository.restoreOperation(id) }
    fun move(id: String, date: LocalDate) = viewModelScope.launch { repository.moveOperationDate(id, date) }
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
) {
    val vm: MoneyTabViewModel = hiltViewModel(key = kind.name)
    val ledger by vm.ledger.collectAsState()
    val expenseDefault by vm.settings.defaultExpenseAccount.collectAsState(null)
    val incomeDefault by vm.settings.defaultIncomeAccount.collectAsState(null)
    val preferred = if (kind == OperationType.INCOME) incomeDefault else expenseDefault
    var active by remember(kind) { mutableStateOf<String?>(null) }
    var expression by remember(kind) { mutableStateOf("") }
    var comment by remember(kind) { mutableStateOf("") }
    var saved by remember(kind) { mutableStateOf<String?>(null) }
    var invest by remember { mutableStateOf(false) }
    var photoFor by remember { mutableStateOf<String?>(null) }
    var dateFor by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(false) }
    LaunchedEffect(ledger.ready, preferred) {
        if (active == null && ledger.ready) {
            val visible = visibleAccounts(ledger)
            active = preferred?.takeIf { id -> visible.any { it.id == id } }
                ?: run {
                    val last = vm.settings.lastSpendAccount()
                    last?.takeIf { id -> visible.any { it.id == id } }
                }
                ?: visible.firstOrNull()?.id
        }
    }
    MoneyTabBody(
        ledger, kind, active, expression, comment, saved,
        onReports = onReports,
        onActive = { active = it },
        onKey = { expression = AmountExpr.push(expression, it) },
        onComment = { comment = it },
        onCategory = { categoryId ->
            val accountId = active ?: return@MoneyTabBody
            val amount = AmountExpr.evaluateKopecks(expression) ?: return@MoneyTabBody
            if (amount <= 0) return@MoneyTabBody
            if (kind == OperationType.INCOME && categoryId == Taxonomy.INVEST_WITHDRAW) {
                invest = true
            } else {
                vm.save(kind, amount, categoryId, accountId, comment) {
                    saved = it
                    expression = ""
                    comment = ""
                }
            }
        },
        onUndo = { saved?.let { vm.remove(it) }; saved = null },
        onOpen = onOpen,
        onDelete = { id -> vm.remove(id); onMessage("Удалено") },
        onDate = { dateFor = it },
        onPhoto = { photoFor = it },
        onAll = { all = true },
        onSearch = { search = true },
    )
    if (invest) {
        val investments = ledger.accounts.filter { !it.archived && it.group == CapitalGroup.INVESTMENTS }
        var chosen by remember { mutableStateOf(investments.firstOrNull()?.id) }
        AlertDialog(
            onDismissRequest = { invest = false },
            title = { Text("Откуда вывод") },
            text = {
                Column {
                    investments.forEach { account ->
                        Text(
                            account.name,
                            modifier = Modifier.fillMaxWidth().clickable { chosen = account.id }.padding(vertical = 8.dp),
                            fontWeight = if (chosen == account.id) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                    if (investments.isEmpty()) Text("Нет инвестиционных счетов")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val from = chosen
                    val to = active
                    val amount = AmountExpr.evaluateKopecks(expression)
                    if (from != null && to != null && amount != null && amount > 0) {
                        vm.withdraw(amount, from, to, comment) {
                            saved = it
                            expression = ""
                            comment = ""
                        }
                    }
                    invest = false
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { invest = false }) { Text("Отмена") } },
        )
    }
    if (search || all) {
        CategorySheet(ledger, kind, search, { search = false; all = false }) { categoryId ->
            search = false
            all = false
            val accountId = active ?: return@CategorySheet
            val amount = AmountExpr.evaluateKopecks(expression) ?: return@CategorySheet
            if (amount <= 0) return@CategorySheet
            if (kind == OperationType.INCOME && categoryId == Taxonomy.INVEST_WITHDRAW) invest = true
            else vm.save(kind, amount, categoryId, accountId, comment) { saved = it; expression = ""; comment = "" }
        }
    }
    photoFor?.let { opId ->
        PhotoSheet(ledger, opId, { photoFor = null }, { vm.dropPhoto(it) }) { path -> vm.attach(opId, path) }
    }
    if (dateFor != null) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { dateFor = null },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    val id = dateFor
                    if (millis != null && id != null) {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                        vm.move(id, date)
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
    MoneyTabBody(ledger, kind, ledger.accounts.firstOrNull()?.id, "", "", null, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Composable
fun MoneyTabBody(
    ledger: Ledger,
    kind: OperationType,
    activeId: String?,
    expression: String,
    comment: String,
    savedId: String?,
    onReports: () -> Unit,
    onActive: (String) -> Unit,
    onKey: (String) -> Unit,
    onComment: (String) -> Unit,
    onCategory: (String) -> Unit,
    onUndo: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDate: (String) -> Unit,
    onPhoto: (String) -> Unit,
    onAll: () -> Unit,
    onSearch: () -> Unit,
) {
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val accounts = visibleAccounts(ledger)
    val amount = AmountExpr.evaluateKopecks(expression)
    val ready = amount != null && amount > 0
    val kindCategories = ledger.categories.filter { !it.archived && it.kind == if (kind == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE }
    val quick = CategoryRank.quick(kindCategories, ledger.operations, if (kind == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE, 6)
    val ops = ledger.operations.filter { it.status == OperationStatus.POSTED && it.type == kind }
        .sortedWith(compareByDescending<Operation> { it.date }.thenByDescending { it.recordedAt })
    val green = if (palette.dark) Color(0xFF2FA866) else Color(0xFF1E8E4E)
    val blue = Color(0xFF2F6BFF)
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (kind == OperationType.INCOME) "Доходы" else "Расходы", color = palette.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(18.dp)).background(palette.button).clickable(onClick = onReports).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.PieChart, null, tint = palette.buttonInk, modifier = Modifier.size(16.dp))
                Text(" Отчёты", color = palette.buttonInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        if (accounts.size <= 4) {
            accounts.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { account -> AccountTile(account, ledger, activeId == account.id, Modifier.weight(1f)) { onActive(account.id) } }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        } else {
            LazyRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.id }) { account ->
                    AccountTile(account, ledger, activeId == account.id, Modifier.size(width = 150.dp, height = 72.dp)) { onActive(account.id) }
                }
            }
        }
        val shown = if (expression.isBlank()) "0 ₽" else AmountExpr.evaluateKopecks(expression)?.let { Kopecks(it).formatRub() } ?: expression
        Text(shown, color = palette.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center, maxLines = 1)
        Keypad(if (kind == OperationType.INCOME) green else blue, onKey)
        if (ready) {
            OutlinedTextField(comment, onComment, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true)
            val tiles = listOf<Pair<String, String?>>("Все категории" to null, "Быстрый поиск" to null) + quick.map { it.name to it.id }
            tiles.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (label, id) ->
                        val category = quick.firstOrNull { it.id == id }
                        Column(
                            Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(14.dp)).background(Color(category?.container ?: 0xFFECE7E0)).clickable {
                                when (label) {
                                    "Все категории" -> onAll()
                                    "Быстрый поиск" -> onSearch()
                                    else -> id?.let(onCategory)
                                }
                            }.padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (category != null) Icon(iconFor(category.icon), null, tint = Color(category.color), modifier = Modifier.size(16.dp))
                            FitLabel(shortCategoryName(label), color = Color(0xFF1A1816))
                        }
                    }
                    repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        if (savedId != null) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(palette.amountBg).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Сохранено", color = palette.ink, fontWeight = FontWeight.Bold)
                Text("Отменить", color = palette.ink, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onUndo))
            }
        }
        val grouped = ops.groupBy { it.date }
        grouped.forEach { (date, rows) ->
            val sum = rows.sumOf { it.amountKopecks }
            Text(
                "${dayTitle(date, today)} · ${if (kind == OperationType.INCOME) "Получено" else "Потрачено"} ${Kopecks(sum).formatRub()}",
                color = palette.muted,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
            rows.forEach { op ->
                MoneyRow(op, ledger, kind, onOpen, onDelete, onDate, onPhoto)
            }
        }
        SpacerBox()
    }
}

@Composable
private fun AccountTile(account: Account, ledger: Ledger, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val balance = Balances.balanceAt(account.id, LocalDate.now(), ledger.accounts, ledger.snapshots, ledger.operations)
    val red = active && balance < 0
    val bg = if (red) Color(0xFFC62828) else if (active) palette.button else palette.card
    val ink = if (red) Color.White else if (active) palette.buttonInk else palette.ink
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(bg).clickable(onClick = onClick).padding(10.dp)) {
        Text(account.name, color = ink, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
        Text(Kopecks(balance).formatRub(), color = ink, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 14.sp)
    }
}

@Composable
private fun Keypad(accent: Color, onKey: (String) -> Unit) {
    val rows = listOf(listOf("1", "2", "3", "⌫"), listOf("4", "5", "6", "+"), listOf("7", "8", "9", "−"), listOf(",", "0", "×", "÷"))
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).background(accent).clickable { onKey(key) },
                        contentAlignment = Alignment.Center,
                    ) { Text(key, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                }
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
) {
    val palette = LocalPalette.current
    var open by remember(op.id) { mutableStateOf(false) }
    val shift by androidx.compose.animation.core.animateDpAsState(if (open) (-220).dp else 0.dp, label = "swipe")
    val category = ledger.categories.firstOrNull { it.id == op.categoryId }
    val account = ledger.accounts.firstOrNull { it.id == op.accountId }
    val photos = ledger.attachments[op.id].orEmpty()
    Box(Modifier.fillMaxWidth().height(72.dp).padding(bottom = 4.dp)) {
        Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ActionBubble(Color(0xFFF0C14A), Icons.Outlined.PhotoCamera, "Фото") { onPhoto(op.id) }
            ActionBubble(Color(0xFF1E8E4E), Icons.Outlined.Edit, "Править") { onOpen(op.id) }
            ActionBubble(Color(0xFF2F6BFF), Icons.Outlined.CalendarMonth, "Дата") { onDate(op.id) }
            ActionBubble(Color(0xFFC62828), Icons.Outlined.Delete, "Удалить") { onDelete(op.id) }
        }
        Row(
            Modifier.fillMaxSize().offset(x = shift).background(palette.page).pointerInput(op.id) {
                detectHorizontalDragGestures { _, drag ->
                    if (drag < -12f) open = true
                    if (drag > 12f) open = false
                }
            }.clickable { if (open) open = false else onOpen(op.id) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(iconFor(category?.icon ?: "other"), null, tint = Color(category?.color ?: 0xFF5C564C), modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(category?.name ?: "Операция", color = palette.ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(account?.name.orEmpty(), color = palette.muted, fontSize = 12.sp, maxLines = 1)
                if (op.comment.isNotBlank()) Text(op.comment, color = palette.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (photos.isNotEmpty()) Icon(Icons.Outlined.AttachFile, null, tint = palette.muted, modifier = Modifier.size(16.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Kopecks(op.amountKopecks).formatRub(),
                    color = if (kind == OperationType.INCOME) Color(0xFF1E8E4E) else Color(0xFFE06A3A),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text("%02d:%02d".format(op.recordedAt.hour, op.recordedAt.minute), color = palette.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ActionBubble(color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Color.White)
    }
}

@Composable
private fun CategorySheet(ledger: Ledger, kind: OperationType, search: Boolean, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val wanted = if (kind == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val pool = ledger.categories.filter {
        !it.archived && it.kind == wanted && (!search || it.name.contains(query, ignoreCase = true))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
        title = { Text(if (search) "Быстрый поиск" else "Все категории") },
        text = {
            Column {
                if (search) OutlinedTextField(query, { query = it }, label = { Text("Название") }, singleLine = true)
                pool.forEach { category ->
                    Text(category.name, modifier = Modifier.fillMaxWidth().clickable { onPick(category.id) }.padding(vertical = 8.dp))
                }
            }
        },
    )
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
    ledger.accounts.filter { !it.archived && it.showOnExpenses }.sortedWith(compareBy({ it.sort }, { it.name }))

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
