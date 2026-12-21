package ru.familybudget.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BackupManager
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.data.YandexDisk
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.exporting.CsvExport
import ru.familybudget.core.exporting.ExportRow
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.text.Ru
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

@Composable
fun MenuRoute(
    onSettings: () -> Unit,
    onAppSettings: () -> Unit,
    onBackups: () -> Unit,
    onAutopay: () -> Unit,
    onCharts: () -> Unit,
    onCategories: () -> Unit,
    onStyle: () -> Unit = {},
) {
    MenuBody(onSettings, onAppSettings, onBackups, onAutopay, onCharts, onCategories, onStyle)
}

@Composable
fun MenuPreview() = MenuBody({}, {}, {}, {}, {}, {})

@Composable
fun MenuBody(
    onSettings: () -> Unit,
    onAppSettings: () -> Unit,
    onBackups: () -> Unit,
    onAutopay: () -> Unit,
    onCharts: () -> Unit,
    onCategories: () -> Unit,
    onStyle: () -> Unit = {},
) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.page)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Меню", color = palette.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
        listOf(
            "Настройки" to onSettings,
            "Параметры учёта" to onAppSettings,
            "Категории" to onCategories,
            "Автоплатежи" to onAutopay,
            "Графики" to onCharts,
            "Бэкапы" to onBackups,
        ).forEach { (title, action) ->
            Text(
                title,
                color = palette.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(palette.card).clickable(onClick = action).padding(16.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.card)
                .clickable(onClick = onStyle)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Palette, contentDescription = null, tint = palette.ink, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Стиль", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("Кнопки, тема, чёрный AMOLED", color = palette.muted, fontSize = 13.sp)
            }
        }
    }
}

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    session: Session,
    val settings: SettingsStore,
    private val yandex: YandexDisk,
    val repo: BudgetRepository,
) : ViewModel() {
    val ledger = session.ledger
    fun export(month: YearMonth, onMessage: (String) -> Unit) = viewModelScope.launch {
        val ledger = ledger.value
        val from = month.atDay(1)
        val to = month.atEndOfMonth()
        val rows = ledger.operations.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.map { op ->
            val signed = if (op.type == OperationType.EXPENSE) -op.amountKopecks else op.amountKopecks
            ExportRow(op.date, op.type, signed, "RUB", ledger.categories.firstOrNull { it.id == op.categoryId }?.name.orEmpty(), ledger.accounts.firstOrNull { it.id == op.accountId }?.name.orEmpty(), "", "", op.comment, "проведена", "вручную")
        }
        runCatching { yandex.upload("budget_$month.csv", CsvExport.render(rows).toByteArray()) }
            .onSuccess { onMessage("Файл на Диске: $it") }
            .onFailure { onMessage(it.message ?: "Не удалось выгрузить") }
    }
}

@Composable
fun AppSettingsRoute(onBack: () -> Unit, onCategories: () -> Unit, onStyle: () -> Unit = {}) {
    val vm: AppSettingsViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val scale by vm.settings.fontScale.collectAsState(1f)
    val expense by vm.settings.defaultExpenseAccount.collectAsState(null)
    val income by vm.settings.defaultIncomeAccount.collectAsState(null)
    val day by vm.settings.monthStartDay.collectAsState(1)
    val scope = rememberCoroutineScope()
    AppSettingsBody(
        ledger,
        scale,
        expense,
        income,
        day,
        onBack,
        onCategories,
        { scope.launch { vm.settings.setFontScale(it) } },
        { scope.launch { vm.settings.setDefaultExpenseAccount(it) } },
        { scope.launch { vm.settings.setDefaultIncomeAccount(it) } },
        { scope.launch { vm.settings.setMonthStartDay(it) } },
        { vm.export(YearMonth.now(), it) },
        onStyle,
        { id, checked -> scope.launch { vm.repo.setShowOnExpenses(id, checked) } },
    )
}

@Composable
fun AppSettingsPreview() = AppSettingsBody(previewLedger(), 1f, null, null, 1, {}, {}, {}, {}, {}, {}, {})

@Composable
fun AppSettingsBody(
    ledger: Ledger,
    scale: Float,
    expenseId: String?,
    incomeId: String?,
    day: Int,
    onBack: () -> Unit,
    onCategories: () -> Unit,
    onScale: (Float) -> Unit,
    onExpense: (String?) -> Unit,
    onIncome: (String?) -> Unit,
    onDay: (Int) -> Unit,
    onExport: ((String) -> Unit) -> Unit,
    onStyle: () -> Unit = {},
    onAccountShow: (String, Boolean) -> Unit = { _, _ -> },
) {
    val palette = LocalPalette.current
    val active = ledger.accounts.filter { !it.archived }
    var picker by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.page)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("‹ Параметры учёта", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
        Spacer(Modifier.height(16.dp))

        // Card 1: Размер шрифта
        SettingsCard {
            Text("Размер шрифта", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.9f to "Мелкий", 1f to "Обычный", 1.15f to "Крупный", 1.3f to "Очень").forEach { (value, label) ->
                    Text(
                        label,
                        color = if (scale == value) palette.buttonInk else palette.ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (scale == value) palette.button else palette.page)
                            .clickable { onScale(value) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        fontSize = 12.sp,
                    )
                }
            }
        }

        // Card 2: Счета для расходов и доходов
        SettingsCard {
            Text("Счета для расходов и доходов", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            val shown = active.count { it.showOnExpenses }
            Text("Выбрано счетов: $shown из ${active.size}", color = palette.muted, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "Выбрать счета...",
                color = palette.buttonInk,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.button)
                    .clickable { picker = true }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        // Card: значения по умолчанию
        SettingsCard {
            Text("Значения по умолчанию", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Счёт расходов: ${active.firstOrNull { it.id == expenseId }?.name ?: "первый"}",
                color = palette.ink,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().clickable {
                    val ids = active.map { it.id }
                    if (ids.isNotEmpty()) onExpense(ids[(ids.indexOf(expenseId) + 1).mod(ids.size)])
                }.padding(vertical = 4.dp),
            )
            Text(
                "Счёт доходов: ${active.firstOrNull { it.id == incomeId }?.name ?: "первый"}",
                color = palette.ink,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().clickable {
                    val ids = active.map { it.id }
                    if (ids.isNotEmpty()) onIncome(ids[(ids.indexOf(incomeId) + 1).mod(ids.size)])
                }.padding(vertical = 4.dp),
            )
            Text(
                "Бюджетный месяц с $day числа",
                color = palette.ink,
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth().clickable { onDay(if (day >= 28) 1 else day + 1) }.padding(vertical = 4.dp),
            )
        }

        // Card 3: Статьи и категории
        SettingsCard {
            NavRow("Статьи и категории", "Управление статьями и группами", onCategories)
        }

        // Card 4: Стиль и оформление
        SettingsCard {
            NavRow("Стиль и оформление", "Кнопки, тема, чёрный AMOLED", onStyle)
        }

        // Card: Экспорт
        SettingsCard {
            Text(
                "Экспорт CSV за ${Ru.monthTitle(YearMonth.now())}",
                color = palette.ink,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().clickable { onExport { } }.padding(vertical = 4.dp),
            )
        }
    }
    if (picker) {
        AccountShowPickerDialog(active, onAccountShow) { picker = false }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .padding(16.dp),
        content = content,
    )
}

@Composable
private fun NavRow(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = palette.muted, fontSize = 12.sp)
        }
        Text("›", color = palette.muted, fontSize = 20.sp)
    }
}

@Composable
private fun AccountShowPickerDialog(
    accounts: List<Account>,
    onToggle: (String, Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val palette = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Счета для расходов и доходов") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                accounts.forEach { acc ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggle(acc.id, !acc.showOnExpenses) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = acc.showOnExpenses,
                            onCheckedChange = { onToggle(acc.id, it) },
                        )
                        Text(acc.name, color = palette.ink, fontSize = 15.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Готово") } },
    )
}

@HiltViewModel
class BackupsViewModel @Inject constructor(private val backups: BackupManager) : ViewModel() {
    fun create(onReady: (File) -> Unit) = viewModelScope.launch { onReady(backups.create()) }
    fun upload(file: File, onMessage: (String) -> Unit) = viewModelScope.launch {
        runCatching { backups.upload(file) }.onSuccess { onMessage("Бэкап на Диске: $it") }.onFailure { onMessage(it.message ?: "Не удалось загрузить") }
    }
    fun restore(uri: android.net.Uri, onMessage: (String) -> Unit) = viewModelScope.launch {
        runCatching { backups.restore(uri) }.onSuccess { onMessage("Бэкап восстановлен") }.onFailure { onMessage(it.message ?: "Не удалось восстановить") }
    }
}

@Composable
fun BackupsRoute(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm: BackupsViewModel = hiltViewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<File?>(null) }
    var confirm by remember { mutableStateOf<android.net.Uri?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val file = pending
        if (uri != null && file != null) context.contentResolver.openOutputStream(uri)?.use { it.write(file.readBytes()) }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> confirm = uri }
    BackupsBody(onBack, {
        vm.create { file -> pending = file; save.launch(file.name) }
    }, {
        pending?.let { file ->
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, "Поделиться"))
        } ?: onMessage("Сначала создайте бэкап")
    }, {
        pending?.let { vm.upload(it, onMessage) } ?: vm.create { file -> pending = file; vm.upload(file, onMessage) }
    }, { open.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) })
    confirm?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Восстановить бэкап?") },
            text = { Text("Текущие данные будут заменены.") },
            confirmButton = { TextButton(onClick = { vm.restore(uri, onMessage); confirm = null }) { Text("Восстановить") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Отмена") } },
        )
    }
}

@Composable
fun BackupsPreview() = BackupsBody({}, {}, {}, {}, {})

@Composable
fun BackupsBody(onBack: () -> Unit, onSave: () -> Unit, onShare: () -> Unit, onYandex: () -> Unit, onRestore: () -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().background(palette.page).padding(16.dp)) {
        Text("‹ Бэкапы", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack))
        listOf("Сохранить в файл" to onSave, "Поделиться" to onShare, "Загрузить на Яндекс Диск" to onYandex, "Восстановить из файла" to onRestore).forEach { (title, action) ->
            Text(title, color = palette.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(palette.card).clickable(onClick = action).padding(16.dp))
        }
        Text("Папка на Диске: ${SettingsStore.BACKUP_FOLDER}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
    }
}
