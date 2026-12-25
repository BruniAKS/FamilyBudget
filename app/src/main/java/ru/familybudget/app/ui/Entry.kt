package ru.familybudget.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.balance.AccountPick
import ru.familybudget.core.balance.Balances
import ru.familybudget.core.category.CategoryRank
import ru.familybudget.core.model.CapitalGroup
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.TransferDirection
import ru.familybudget.core.money.AmountExpr
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.text.Ru
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class EntryViewModel @Inject constructor(
    session: Session,
    private val repository: BudgetRepository,
    private val settings: SettingsStore,
) : ViewModel() {
    val ledger = session.ledger

    suspend fun lastSpendAccount(): String? = settings.lastSpendAccount()

    suspend fun save(
        id: String?,
        type: OperationType,
        amount: Long,
        direction: TransferDirection?,
        categoryId: String?,
        accountId: String,
        toAccountId: String?,
        memberId: String?,
        date: LocalDate,
        comment: String,
        recordedAt: java.time.LocalDateTime = java.time.LocalDateTime.of(date, java.time.LocalTime.now()),
    ): String {
        val saved = repository.saveManual(id, type, amount, direction, categoryId, accountId, toAccountId, memberId, date, comment, recordedAt)
        val group = ledger.value.accounts.firstOrNull { it.id == accountId }?.group
        if ((type == OperationType.EXPENSE || type == OperationType.INCOME) && group == CapitalGroup.ACCOUNTS) {
            settings.setLastSpendAccount(accountId)
        }
        return saved
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.deleteOperation(id) }
    }

    suspend fun restore(id: String) = repository.restoreOperation(id)
}

private enum class EntrySheet { NONE, ACCOUNTS, TARGET, DATE, COMMENT, CATEGORIES }

private data class EntryState(
    val editing: Boolean = false,
    val type: OperationType = OperationType.EXPENSE,
    val expression: String = "",
    val categoryId: String? = null,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val memberId: String? = null,
    val date: LocalDate = LocalDate.now(),
    val comment: String = "",
    val directionIn: Boolean = true,
    val sheet: EntrySheet = EntrySheet.NONE,
)

enum class EntryShot { EMPTY, EXPRESSION, CATEGORIES, DATE, COMMENT, SAVED_EXPENSE, SAVED_INCOME }

private data class SaveNotice(
    val id: String,
    val type: OperationType,
    val label: String,
    val expression: String,
    val categoryId: String?,
)

@Composable
fun EntryRoute(
    operationId: String?,
    onClose: () -> Unit,
    onHistory: () -> Unit = {},
    onOpen: (String) -> Unit = {},
    embedded: Boolean = false,
) {
    if (operationId != null) {
        EditOperationScreen(operationId, onClose)
        return
    }
    val vm: EntryViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    var state by remember { mutableStateOf(EntryState(editing = operationId != null)) }
    var notice by remember { mutableStateOf<SaveNotice?>(null) }
    var flashId by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    if (!embedded) BackHandler(onBack = onClose)
    LaunchedEffect(notice?.id) {
        val id = notice?.id ?: return@LaunchedEffect
        delay(3_500)
        if (notice?.id == id) notice = null
    }
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val previous = window?.attributes?.softInputMode
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        onDispose {
            if (window != null && previous != null) window.setSoftInputMode(previous)
        }
    }
    LaunchedEffect(ledger.ready, operationId) {
        if (!ledger.ready || loaded) return@LaunchedEffect
        val lastSpend = vm.lastSpendAccount()
        val op = operationId?.let { id -> ledger.operations.firstOrNull { it.id == id } }
        state = if (op != null) {
            val rubles = op.amountKopecks / 100
            val kops = (op.amountKopecks % 100).toInt()
            val raw = if (kops == 0) rubles.toString() else "$rubles,${kops.toString().padStart(2, '0')}"
            EntryState(
                editing = true,
                type = op.type,
                expression = raw,
                categoryId = op.categoryId,
                accountId = op.accountId,
                toAccountId = op.toAccountId,
                memberId = op.memberId,
                date = op.date,
                comment = op.comment,
                directionIn = op.direction != TransferDirection.OUT,
            )
        } else {
            EntryState(
                accountId = AccountPick.spendAccount(ledger.accounts, lastSpend)?.id,
                memberId = ledger.members.firstOrNull()?.id,
                categoryId = null,
            )
        }
        loaded = true
    }
    Box(Modifier.fillMaxSize()) {
        QuickEntry(
            ledger = ledger,
            state = state,
            notice = notice?.label,
            flashId = flashId,
            onUndo = {
                val current = notice
                if (current != null) {
                    notice = null
                    vm.delete(current.id)
                    state = state.copy(type = current.type, expression = current.expression, categoryId = current.categoryId)
                }
            },
            onState = { next ->
                if (next.type != state.type) notice = null
                state = next
            },
            onKey = {
                notice = null
                state = state.copy(expression = AmountExpr.push(state.expression, it))
            },
            onCategory = { categoryId ->
                val amount = AmountExpr.evaluateKopecks(state.expression)
                val fast = !state.editing &&
                    (state.type == OperationType.EXPENSE || state.type == OperationType.INCOME) &&
                    amount != null && amount > 0 && state.accountId != null
                if (!fast) {
                    state = state.copy(categoryId = categoryId, sheet = EntrySheet.NONE)
                } else {
                    val snapshot = state.copy(categoryId = categoryId, sheet = EntrySheet.NONE)
                    val kopecks = amount
                    val name = shortCategoryName(ledger.categories.firstOrNull { it.id == categoryId }?.name ?: "Операция")
                    val signed = if (snapshot.type == OperationType.INCOME) {
                        "+${Kopecks(kopecks).formatRub()}"
                    } else {
                        "−${Kopecks(kopecks).formatRub()}"
                    }
                    state = snapshot.copy(expression = "")
                    flashId = categoryId
                    view.performHapticFeedback(
                        if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK,
                    )
                    scope.launch {
                        val id = vm.save(
                            null, snapshot.type, kopecks, null, categoryId, snapshot.accountId!!, null,
                            memberIdOf(ledger, snapshot), snapshot.date, snapshot.comment,
                        )
                        notice = SaveNotice(id, snapshot.type, "✓ $name $signed", snapshot.expression, categoryId)
                        delay(700)
                        if (flashId == categoryId) flashId = null
                    }
                }
            },
            onCommit = {
                val amount = AmountExpr.evaluateKopecks(state.expression) ?: return@QuickEntry
                val accountId = state.accountId ?: return@QuickEntry
                if (amount <= 0) return@QuickEntry
                if (state.type == OperationType.TRANSFER && (state.toAccountId == null || state.toAccountId == accountId)) return@QuickEntry
                if ((state.type == OperationType.EXPENSE || state.type == OperationType.INCOME) && state.categoryId == null) return@QuickEntry
                val direction = if (state.type == OperationType.CAPITAL) {
                    if (state.directionIn) TransferDirection.IN else TransferDirection.OUT
                } else {
                    null
                }
                scope.launch {
                    vm.save(
                        operationId, state.type, amount, direction,
                        if (state.type == OperationType.EXPENSE || state.type == OperationType.INCOME) state.categoryId else null,
                        accountId,
                        if (state.type == OperationType.TRANSFER) state.toAccountId else null,
                        memberIdOf(ledger, state), state.date, state.comment,
                    )
                    if (!embedded) onClose()
                }
            },
            onDelete = {
                if (operationId != null) {
                    vm.delete(operationId)
                    onClose()
                }
            },
            onClose = onClose,
            onHistory = onHistory,
            onOpen = onOpen,
            embedded = embedded,
        )
    }
}

@Composable
fun EntryPreview(shot: EntryShot = EntryShot.EMPTY) {
    val ledger = previewLedger().copy(members = previewLedger().members.take(1))
    QuickEntry(
        ledger = ledger,
        state = EntryState(
            type = if (shot == EntryShot.SAVED_INCOME) OperationType.INCOME else OperationType.EXPENSE,
            expression = if (shot == EntryShot.EXPRESSION) "500 + 250" else "",
            accountId = ledger.accounts.firstOrNull()?.id,
            memberId = ledger.members.firstOrNull()?.id,
            sheet = when (shot) {
                EntryShot.CATEGORIES -> EntrySheet.CATEGORIES
                EntryShot.DATE -> EntrySheet.DATE
                EntryShot.COMMENT -> EntrySheet.COMMENT
                else -> EntrySheet.NONE
            },
            comment = if (shot == EntryShot.COMMENT) "Пятёрочка" else "",
        ),
        notice = when (shot) {
            EntryShot.SAVED_EXPENSE -> "✓ Питание −500 ₽"
            EntryShot.SAVED_INCOME -> "✓ Зарплата +2 000 ₽"
            else -> null
        },
        flashId = when (shot) {
            EntryShot.SAVED_EXPENSE -> "cat_food"
            EntryShot.SAVED_INCOME -> "cat_salary"
            else -> null
        },
        onUndo = {},
        onState = {},
        onKey = {},
        onCategory = {},
        onCommit = {},
        onDelete = {},
        onClose = {},
        embedded = true,
    )
}

@Composable
private fun QuickEntry(
    ledger: Ledger,
    state: EntryState,
    onState: (EntryState) -> Unit,
    onKey: (String) -> Unit,
    onCategory: (String) -> Unit,
    onCommit: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    onHistory: () -> Unit = {},
    onOpen: (String) -> Unit = {},
    embedded: Boolean = false,
    notice: String? = null,
    flashId: String? = null,
    onUndo: () -> Unit = {},
) {
    val palette = LocalPalette.current
    val kind = if (state.type == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val quick = CategoryRank.quick(ledger.categories, ledger.operations, kind)
    val amount = AmountExpr.evaluateKopecks(state.expression)
    val accounts = ledger.accounts.filter { !it.archived }
    val account = accounts.firstOrNull { it.id == state.accountId }
    val outgoing = when (state.type) {
        OperationType.EXPENSE, OperationType.TRANSFER -> true
        OperationType.INCOME -> false
        OperationType.CAPITAL -> !state.directionIn
    }
    val negative = account != null && amount != null && AccountPick.wouldGoNegative(
        Balances.balanceAt(account.id, state.date, ledger.accounts, ledger.snapshots, ledger.operations),
        state.type, amount, outgoing,
    )
    val showCheck = state.editing || state.type == OperationType.TRANSFER || state.type == OperationType.CAPITAL
    val recent = ledger.operations
        .filter { it.status == ru.familybudget.core.model.OperationStatus.POSTED }
        .sortedByDescending { it.recordedAt }
        .take(3)
    Box(Modifier.fillMaxSize().background(palette.page)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                if (embedded) {
                    Icon(Icons.Outlined.Settings, "Настройки", tint = palette.ink, modifier = Modifier.size(36.dp).clickable(onClick = onClose).padding(6.dp))
                } else {
                    Icon(Icons.Outlined.Close, "Закрыть", tint = palette.ink, modifier = Modifier.size(36.dp).clickable(onClick = onClose).padding(6.dp))
                }
                Text(
                    if (state.editing) "Операция" else "Новая операция",
                    color = palette.ink,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                if (state.editing) {
                    Icon(Icons.Outlined.Delete, "Удалить", tint = palette.negative, modifier = Modifier.size(36.dp).clickable(onClick = onDelete).padding(6.dp))
                }
                if (showCheck) {
                    Icon(
                        Icons.Outlined.Check,
                        "Сохранить",
                        tint = if (canCommit(state, amount)) palette.positive else palette.muted,
                        modifier = Modifier.size(36.dp).clickable(enabled = canCommit(state, amount), onClick = onCommit).padding(6.dp),
                    )
                } else {
                    Box(Modifier.size(36.dp))
                }
            }
            TypeTabs(state.type) { next ->
                val nextKind = if (next == OperationType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                val stillFits = ledger.categories.firstOrNull { it.id == state.categoryId }?.kind == nextKind
                onState(
                    state.copy(
                        type = next,
                        categoryId = if (stillFits) state.categoryId else null,
                        sheet = EntrySheet.NONE,
                    ),
                )
            }
            AmountBlock(state.expression, amount, negative) { onKey("C") }
            ChipRow(ledger, state, onState)
            if (notice != null) {
                SavedCard(notice, onUndo)
            }
            Keypad(Modifier.fillMaxWidth().padding(top = 6.dp), onKey)
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                val columns = when {
                    maxWidth >= 640.dp -> 6
                    maxWidth >= 480.dp -> 5
                    else -> 4
                }
                when (state.type) {
                    OperationType.TRANSFER -> Box(Modifier.fillMaxWidth().height(96.dp)) { TransferSlots(ledger, state, onState) }
                    OperationType.CAPITAL -> Box(Modifier.fillMaxWidth().height(72.dp)) { CapitalSlots(state) { onState(state.copy(directionIn = it)) } }
                    else -> CategoryGrid(quick, columns, state.categoryId, state.expression.isBlank(), flashId, palette.dark, onCategory) {
                        onState(state.copy(sheet = EntrySheet.CATEGORIES))
                    }
                }
            }
            if (state.type == OperationType.EXPENSE || state.type == OperationType.INCOME) {
                recent.forEach { op ->
                    RecentLine(op, ledger) { onOpen(op.id) }
                }
                Text(
                    "История",
                    color = if (palette.dark) Color(0xFF8EBEFF) else Color(0xFF1A56DB),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onHistory).padding(vertical = 12.dp),
                )
            }
        }
        when (state.sheet) {
            EntrySheet.ACCOUNTS, EntrySheet.TARGET -> AccountSheet(ledger, state, { onState(state.copy(sheet = EntrySheet.NONE)) }) { picked ->
                onState(
                    if (state.sheet == EntrySheet.TARGET) {
                        state.copy(toAccountId = picked, sheet = EntrySheet.NONE)
                    } else {
                        state.copy(accountId = picked, sheet = EntrySheet.NONE)
                    },
                )
            }
            EntrySheet.DATE -> DateSheet(state.date, { onState(state.copy(sheet = EntrySheet.NONE)) }) {
                onState(state.copy(date = it, sheet = EntrySheet.NONE))
            }
            EntrySheet.COMMENT -> CommentSheet(state.comment, { onState(state.copy(sheet = EntrySheet.NONE)) }) {
                onState(state.copy(comment = it, sheet = EntrySheet.NONE))
            }
            EntrySheet.CATEGORIES -> CategorySheet(ledger, kind, state.categoryId, { onState(state.copy(sheet = EntrySheet.NONE)) }, onCategory)
            EntrySheet.NONE -> Unit
        }
    }
}

@Composable
private fun TypeTabs(type: OperationType, onPick: (OperationType) -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(17.dp)).background(palette.card).padding(3.dp),
    ) {
        listOf(
            OperationType.EXPENSE to "Расход",
            OperationType.INCOME to "Доход",
            OperationType.TRANSFER to "Перевод",
            OperationType.CAPITAL to "Капитал",
        ).forEach { (value, label) ->
            val selected = type == value
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(if (selected) palette.button else Color.Transparent).clickable { onPick(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (selected) palette.buttonInk else palette.muted, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SavedCard(text: String, onUndo: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.button)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = palette.buttonInk,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            "Отменить",
            color = palette.buttonInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onUndo).padding(vertical = 8.dp, horizontal = 4.dp),
        )
    }
}

@Composable
private fun AmountBlock(
    expression: String,
    amount: Long?,
    negative: Boolean,
    onClear: () -> Unit,
) {
    val palette = LocalPalette.current
    val hint = when {
        AmountExpr.hasOperator(expression) -> expression
        else -> "Сумма"
    }
    val result = when {
        expression.isBlank() -> "0 ₽"
        amount == null -> "—"
        else -> Kopecks(amount).formatRub()
    }
    Row(
        Modifier.fillMaxWidth().height(58.dp).padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                hint,
                color = palette.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(result, color = palette.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (expression.isNotBlank()) {
            Icon(Icons.Outlined.Close, "Стереть", tint = palette.muted, modifier = Modifier.size(32.dp).clickable(onClick = onClear).padding(4.dp))
        } else {
            Box(Modifier.size(32.dp))
        }
    }
}

@Composable
private fun ChipRow(ledger: Ledger, state: EntryState, onState: (EntryState) -> Unit) {
    val accounts = ledger.accounts.filter { !it.archived }
    val account = accounts.firstOrNull { it.id == state.accountId }
    val target = accounts.firstOrNull { it.id == state.toAccountId }
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MetaChip(account?.name ?: "Счёт", true, Modifier.weight(1.2f)) { onState(state.copy(sheet = EntrySheet.ACCOUNTS)) }
        if (state.type == OperationType.TRANSFER) {
            MetaChip(target?.let { "→ ${it.name}" } ?: "Куда", target != null, Modifier.weight(1.1f)) {
                onState(state.copy(sheet = EntrySheet.TARGET))
            }
        }
        if (ledger.members.size > 1 && state.type != OperationType.TRANSFER) {
            val member = ledger.members.firstOrNull { it.id == state.memberId }
            MetaChip(member?.displayName ?: "Кто", member != null, Modifier.weight(0.8f)) {
                val ids = ledger.members.map { it.id }
                if (ids.isNotEmpty()) {
                    val index = ids.indexOf(state.memberId).let { if (it < 0) 0 else (it + 1) % ids.size }
                    onState(state.copy(memberId = ids[index]))
                }
            }
        }
        val dateLabel = when (state.date) {
            LocalDate.now() -> "Сегодня"
            LocalDate.now().minusDays(1) -> "Вчера"
            else -> Ru.dayMonth(state.date).replaceFirstChar { it.titlecase() }
        }
        MetaChip(dateLabel, true, Modifier.weight(0.9f)) { onState(state.copy(sheet = EntrySheet.DATE)) }
        MetaChip(
            state.comment.ifBlank { "Заметка" },
            state.comment.isNotBlank(),
            Modifier.weight(1.15f),
        ) { onState(state.copy(sheet = EntrySheet.COMMENT)) }
    }
}

@Composable
private fun MetaChip(text: String, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(palette.card).clickable(onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (filled) palette.ink else palette.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CategoryGrid(
    quick: List<Category>,
    columns: Int,
    selectedId: String?,
    showSelection: Boolean,
    flashId: String?,
    dark: Boolean,
    onCategory: (String) -> Unit,
    onAll: () -> Unit,
) {
    val shown = quick.take(columns * 2 - 1)
    Column(Modifier.fillMaxWidth().height(116.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(2) { row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(columns) { column ->
                    val index = row * columns + column
                    val category = shown.getOrNull(index)
                    when {
                        category != null -> CategoryTile(
                            category,
                            selected = showSelection && category.id == selectedId,
                            flashed = category.id == flashId,
                            dark = dark,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onCategory(category.id) },
                        )
                        index == shown.size -> AllTile(Modifier.weight(1f).fillMaxHeight(), onAll)
                        else -> Box(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(category: Category, selected: Boolean, flashed: Boolean, dark: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val catColor = PaletteColors.colorFor(category.colorIdx)
    val tileBg = if (flashed) palette.button else catColor.copy(alpha = if (dark) 0.28f else 0.16f)
    Box(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(tileBg)
                .then(if (selected && !flashed) Modifier.border(2.dp, catColor, RoundedCornerShape(16.dp)) else Modifier)
                .clickable(onClick = onClick)
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(IconCatalog.resFor(category.iconKey)),
                contentDescription = category.name,
                tint = if (flashed) palette.buttonInk else catColor,
                modifier = Modifier.size(17.dp),
            )
            FitLabel(
                shortCategoryName(category.name),
                color = if (flashed) palette.buttonInk else palette.ink,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun AllTile(modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(palette.card).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.Apps, "Все статьи", tint = palette.ink, modifier = Modifier.size(20.dp))
        Text("Все\nстатьи", color = palette.ink, fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TransferSlots(ledger: Ledger, state: EntryState, onState: (EntryState) -> Unit) {
    val palette = LocalPalette.current
    val accounts = ledger.accounts.filter { !it.archived }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(false to "Откуда", true to "Куда").forEach { (target, title) ->
            val id = if (target) state.toAccountId else state.accountId
            val name = accounts.firstOrNull { it.id == id }?.name ?: "Выберите счёт"
            Column(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(palette.card).clickable {
                    onState(state.copy(sheet = if (target) EntrySheet.TARGET else EntrySheet.ACCOUNTS))
                }.padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(title, color = palette.muted, fontSize = 11.sp)
                Text(name, color = palette.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CapitalSlots(state: EntryState, onDirection: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(true to "Пополнить", false to "Уменьшить").forEach { (incoming, title) ->
            val selected = state.directionIn == incoming
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(if (selected) palette.button else palette.card).clickable { onDirection(incoming) },
                contentAlignment = Alignment.Center,
            ) {
                Text(title, color = if (selected) palette.buttonInk else palette.ink, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun RecentLine(op: ru.familybudget.core.model.Operation, ledger: Ledger, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val category = ledger.categories.firstOrNull { it.id == op.categoryId }
    val sign = if (op.type == OperationType.INCOME) "+" else "−"
    Row(
        Modifier.fillMaxWidth().height(44.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(shortCategoryName(category?.name ?: "Операция"), color = palette.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
        Text("$sign${Kopecks(op.amountKopecks).formatRub()}", color = if (op.type == OperationType.INCOME) palette.positive else palette.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
            "  ${op.recordedAt.hour.toString().padStart(2, '0')}:${op.recordedAt.minute.toString().padStart(2, '0')}",
            color = palette.muted,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun Keypad(modifier: Modifier, onKey: (String) -> Unit) {
    val palette = LocalPalette.current
    val rows = listOf(
        listOf("+", "1", "2", "3"),
        listOf("−", "4", "5", "6"),
        listOf("×", "7", "8", "9"),
        listOf("÷", ",", "0", "⌫"),
    )
    Column(modifier) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(46.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val op = key.length == 1 && key[0] in setOf('+', '−', '×', '÷')
                    Box(
                        Modifier.weight(1f).fillMaxHeight().padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp)).background(palette.card).clickable { onKey(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(key, color = if (op) palette.muted else palette.ink, fontSize = 20.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySheet(ledger: Ledger, kind: CategoryKind, selectedId: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val palette = LocalPalette.current
    var query by remember { mutableStateOf("") }
    val categories = ledger.categories.filter {
        !it.archived && it.kind == kind && (query.isBlank() || it.name.contains(query, ignoreCase = true))
    }
    SheetScrim(onDismiss) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.9f).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(palette.page).padding(12.dp),
        ) {
            Text("Все статьи", color = palette.ink, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
            OutlinedTextField(
                query,
                { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Поиск", color = palette.muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(categories, key = { it.id }) { category ->
                    CategoryTile(category, category.id == selectedId, false, palette.dark, Modifier.height(64.dp)) { onPick(category.id) }
                }
            }
        }
    }
}

@Composable
private fun AccountSheet(ledger: Ledger, state: EntryState, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val palette = LocalPalette.current
    val spend = state.type == OperationType.EXPENSE || state.type == OperationType.INCOME
    val accounts = ledger.accounts.filter { !it.archived }.sortedBy { if (it.group == CapitalGroup.ACCOUNTS) 0 else 1 }
    SheetScrim(onDismiss) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(palette.page).padding(16.dp),
        ) {
            Text(if (state.sheet == EntrySheet.TARGET) "Куда" else "Счёт", color = palette.ink, fontSize = 16.sp)
            accounts.forEach { account ->
                val unusual = spend && account.group != CapitalGroup.ACCOUNTS
                Text(
                    account.name + if (unusual) " · не для повседневных трат" else "",
                    color = if (account.id == state.accountId || account.id == state.toAccountId) palette.positive else palette.ink,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(account.id) }.padding(vertical = 10.dp),
                    fontSize = 15.sp,
                )
            }
            Text("Закрыть", color = palette.muted, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp).clickable(onClick = onDismiss))
        }
    }
}

@Composable
private fun DateSheet(selected: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val palette = LocalPalette.current
    var month by remember(selected) { mutableStateOf(YearMonth.from(selected)) }
    val today = LocalDate.now()
    SheetScrim(onDismiss) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(palette.page).padding(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetaChip("Сегодня", selected == today, Modifier) { onPick(today) }
                MetaChip("Вчера", selected == today.minusDays(1), Modifier) { onPick(today.minusDays(1)) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = palette.ink, fontSize = 22.sp, modifier = Modifier.clickable { month = month.minusMonths(1) }.padding(8.dp))
                Text(Ru.monthTitle(month), color = palette.ink, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("›", color = palette.ink, fontSize = 22.sp, modifier = Modifier.clickable { month = month.plusMonths(1) }.padding(8.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс").forEach { label ->
                    Text(label, color = palette.muted, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
            val offset = month.atDay(1).dayOfWeek.value - 1
            val days = month.lengthOfMonth()
            val rows = (offset + days + 6) / 7
            for (row in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (column in 0 until 7) {
                        val day = row * 7 + column - offset + 1
                        if (day !in 1..days) {
                            Box(Modifier.weight(1f).height(36.dp))
                        } else {
                            val date = month.atDay(day)
                            Box(
                                Modifier.weight(1f).height(36.dp).clip(CircleShape).background(if (date == selected) palette.button else Color.Transparent).clickable { onPick(date) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(day.toString(), color = if (date == selected) palette.buttonInk else palette.ink, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
            Text("Закрыть", color = palette.muted, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp).clickable(onClick = onDismiss))
        }
    }
}

@Composable
private fun CommentSheet(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val palette = LocalPalette.current
    var text by remember { mutableStateOf(initial) }
    SheetScrim(onDismiss) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .padding(12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.card)
                .padding(16.dp),
        ) {
            Text("Комментарий", color = palette.ink, fontSize = 16.sp)
            OutlinedTextField(
                text,
                { text = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text("Магазин, заметка", color = palette.muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                Text("Отмена", color = palette.muted, modifier = Modifier.clickable(onClick = onDismiss).padding(12.dp))
                Text("Готово", color = palette.ink, modifier = Modifier.clickable { onSave(text.trim()) }.padding(12.dp))
            }
        }
    }
}

@Composable
private fun SheetScrim(onDismiss: () -> Unit, sheet: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onDismiss))
        sheet()
    }
}

private fun tileColor(container: Long, dark: Boolean): Color = Color(container)

private fun iconTint(color: Long, dark: Boolean): Color = Color(color)

private fun canCommit(state: EntryState, amount: Long?): Boolean {
    if (amount == null || amount <= 0 || state.accountId == null) return false
    return when (state.type) {
        OperationType.TRANSFER -> state.toAccountId != null && state.toAccountId != state.accountId
        OperationType.CAPITAL -> true
        else -> state.categoryId != null
    }
}

private fun memberIdOf(ledger: Ledger, state: EntryState): String? =
    if (ledger.members.size > 1) state.memberId else ledger.members.firstOrNull()?.id

private fun savedLabel(type: OperationType): String = when (type) {
    OperationType.EXPENSE -> "Расход добавлен"
    OperationType.INCOME -> "Доход добавлен"
    OperationType.TRANSFER -> "Перевод добавлен"
    OperationType.CAPITAL -> "Капитал обновлён"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditOperationScreen(operationId: String, onClose: () -> Unit) {
    val vm: EntryViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val op = ledger.operations.firstOrNull { it.id == operationId }
    BackHandler(onBack = onClose)
    if (op == null) {
        Box(Modifier.fillMaxSize().background(LocalPalette.current.page))
        return
    }
    val scope = rememberCoroutineScope()
    EditOperationBody(op, ledger, onClose, onSave = { type, amount, categoryId, accountId, date, time, comment ->
        scope.launch {
            vm.save(op.id, type, amount, op.direction, categoryId, accountId, op.toAccountId, op.memberId, date, comment, LocalDateTime.of(date, time))
            onClose()
        }
    }, onDelete = { done ->
        vm.delete(op.id)
        done()
    }, onRestore = { vm.restore(op.id) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditOperationBody(
    op: ru.familybudget.core.model.Operation,
    ledger: Ledger,
    onClose: () -> Unit,
    onSave: (OperationType, Long, String?, String, LocalDate, LocalTime, String) -> Unit,
    onDelete: (() -> Unit) -> Unit,
    onRestore: suspend () -> Unit,
) {
    val palette = LocalPalette.current
    var raw by remember(op.id) { mutableStateOf((op.amountKopecks / 100).toString()) }
    var categoryId by remember(op.id) { mutableStateOf(op.categoryId) }
    var accountId by remember(op.id) { mutableStateOf(op.accountId) }
    var date by remember(op.id) { mutableStateOf(op.date) }
    var time by remember(op.id) { mutableStateOf(op.recordedAt.toLocalTime()) }
    var comment by remember(op.id) { mutableStateOf(op.comment) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val timeState = rememberTimePickerState(time.hour, time.minute, true)
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(palette.page)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Close, "Закрыть", tint = palette.ink, modifier = Modifier.clickable(onClick = onClose).padding(8.dp))
                Text("Операция", color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Box(Modifier.size(40.dp))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    raw,
                    { raw = it.filter { ch -> ch.isDigit() || ch == ',' } },
                    label = { Text("Сумма, ₽") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                Column(
                    Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.card)
                        .clickable { showDate = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Outlined.CalendarMonth, "Дата и время", tint = palette.ink)
                    Text(
                        "${date.dayOfMonth} ${ru.familybudget.core.text.Ru.MONTHS_GEN[date.monthValue - 1].take(3)}",
                        color = palette.ink,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                    Text(
                        "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}",
                        color = palette.ink,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
            OutlinedTextField(comment, { comment = it }, label = { Text("Заметка") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true)
            Text("Статья", color = palette.muted, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            ledger.categories.filter { !it.archived && it.kind == if (op.type == OperationType.INCOME) ru.familybudget.core.model.CategoryKind.INCOME else ru.familybudget.core.model.CategoryKind.EXPENSE }.forEach { category ->
                Text(
                    category.name,
                    color = if (category.id == categoryId) palette.buttonInk else palette.ink,
                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (category.id == categoryId) palette.button else palette.card).clickable { categoryId = category.id }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Text("Счёт", color = palette.muted, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            ledger.accounts.filter { !it.archived }.forEach { account ->
                Text(
                    account.name,
                    color = if (account.id == accountId) palette.buttonInk else palette.ink,
                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (account.id == accountId) palette.button else palette.card).clickable { accountId = account.id }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            PrimaryButton("Сохранить", modifier = Modifier.padding(top = 16.dp)) {
                val account = accountId
                val amount = ru.familybudget.core.money.parseAmount(raw).value
                if (account != null && amount > 0) onSave(op.type, amount, categoryId, account, date, time, comment)
            }
            Text(
                "Удалить",
                color = palette.negative,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 16.dp).clickable {
                    onDelete {
                        scope.launch {
                            val result = snack.showSnackbar("Операция удалена", actionLabel = "Отменить")
                            if (result == SnackbarResult.ActionPerformed) onRestore() else onClose()
                        }
                    }
                },
            )
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
    if (showDate) {
        DateSheet(date, { showDate = false }) {
            date = it
            showDate = false
            showTime = true
        }
    }
    if (showTime) {
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(timeState.hour, timeState.minute)
                    showTime = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Отмена") } },
            text = { TimePicker(timeState) },
        )
    }
}

@Composable
fun EditOperationPreview() {
    val ledger = previewLedger()
    val op = ledger.operations.first().copy(recordedAt = java.time.LocalDateTime.of(2027, 6, 4, 20, 47))
    EditOperationBody(op, ledger, {}, { _, _, _, _, _, _, _ -> }, {}, {})
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
